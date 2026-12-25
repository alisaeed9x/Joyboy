package com.tttt.subtitler

import android.app.Activity
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * (v2155) خط الدبلجة — خطة JOYBOY_DUBBING_PIPELINE_PLAN v1.1.
 *
 * بياخد جمل الترجمة الموجودة في المشغّل وبيعدّيها على مراحل مستقلة:
 *   مقاطع → ترجمة (Plugin) → تشكيل (Plugin) → Tiny-Voca TTS (Plugin) → مزامنة ومكساج مع خفض صوت الفيديو.
 * كل مرحلة ليها عقد في DubCore.kt ومزوّدين قابلين للتبديل من الإعدادات (DubSet).
 * مفيش منطق دبلجة جوه Player.kt: المشغّل بيكلّم نفس الواجهة القديمة (toggle/stop/release/marks).
 *
 * اللي مش هنا: ASR (بناخد مقاطع المشغّل) والوضع الأوفلاين. تحديد المتكلمين في DubDiar (v2172).
 */
class Dubber(
    private val act: Activity,
    private val player: () -> PlaybackBackend?,
    private val subs: () -> List<Sub>,
    /** مفتاح الفيديو (رابط/معرّف) — بيتحوّل لهاش قبل التخزين، مفيش رابط بيتحفظ */
    private val vidKey: () -> String = { "" },
    /** (v2163) مسار الفيديو/الصوت اللي بنفصل منه الصوت — فاضي = مفيش فصل، خفض بس */
    private val srcPath: () -> String = { "" },
    /** (v2172) رابط الصوت وهيدرزه للفيديو الأونلاين — لتحديد المتكلمين */
    private val srcUrl: () -> String? = { null },
    private val srcHdr: () -> Map<String, String> = { emptyMap() }
) {
    private val main = Handler(Looper.getMainLooper())

    var on = false
        private set

    /** مقاطع اتولّد لها صوت — النقط الحمرا على شريط التقدم */
    private val doneMarks = ArrayList<DoubleArray>()
    private val lock = Any()

    @Volatile private var segs: List<DubSeg> = emptyList()
    private val speakers: MutableMap<String, DubSpeaker> = LinkedHashMap()   // تحت lock
    /** مقاطع الخط بمفتاح ثابت — بتتحدّث مع وصول جمل جديدة من الترجمة */
    private val cache = java.util.concurrent.ConcurrentHashMap<String, DubSeg>()
    @Volatile private var epoch = 0
    /** (v2179) «ابدأ من مكاني»: الجمل قبل الموضع ده مابتتعادش لحد ما ترجع لها */
    @Volatile private var minMs = 0L

    /** (v2220) المشغّل بيحطها: إعادة الترجمة والدبلجة مع بعض */
    var onFreshTr: (() -> Unit)? = null
    var onSelfStop: (() -> Unit)? = null

    /** تبديل محرك الصوت: لو الدبلجة شغّالة بنسأل (إعادة من الأول | من مكاني)، وإلا بيتبدّل على طول */
    fun changeEngine(newId: String, then: () -> Unit) {
        if (!on || newId == DubSet.tts()) { DubSet.setTts(newId); then(); return }
        val pos = curPos
        val items = ArrayList<String>()
        items.add("🔁 إعادة الدبلجة من الأول (الترجمة زي ما هي)")
        items.add("▶ ابدأ من المكان اللي أنا فيه")
        if (onFreshTr != null) items.add("🆕 من الأول بترجمة جديدة")
        items.add("إلغاء")
        val freshAt = if (onFreshTr != null) 2 else -1
        val dlg = android.app.AlertDialog.Builder(act).setTitle("تبديل صوت الدبلجة → " + DubSet.ttsName(newId))
            .setItems(items.toTypedArray()) { _, w ->
                if (w == freshAt) { minMs = 0L; DubSet.setTts(newId); LogStore.add("🎙 دبلجة: تبديل الصوت ← من الأول بترجمة جديدة"); DubUi.close(); onFreshTr?.invoke() }
                else when (w) {
                    0 -> { minMs = 0L; DubSet.setTts(newId); LogStore.add("🎙 دبلجة: تبديل الصوت ← إعادة من الأول"); then() }
                    1 -> { minMs = pos; DubSet.setTts(newId); LogStore.add("🎙 دبلجة: تبديل الصوت ← من " + (pos / 1000) + "ث"); then() }
                    else -> then()
                }
            }.create()
        dlg.show()
    }
    @Volatile private var curPos = 0L
    private var tts: DubTtsPlugin? = null
    /** الصوت المطلوب في الإعدادات وقت آخر اختيار — لو اتغيّر والدبلجة شغالة بنبدّل */
    @Volatile private var wantId = ""
    private var trans: DubTransPlugin? = null
    private var tashk: DubTashkPlugin? = null
    private var work: Thread? = null
    private var live: DubLive? = null
    private var liveFailed = false

    private fun startLive() {
        val path = try { srcPath() } catch (_: Throwable) { "" }
        val l = DubLive(act, player, path, try { srcUrl() } catch (_: Throwable) { null }, try { HashMap(srcHdr()) } catch (_: Throwable) { HashMap<String, String>() }) { why ->
            stop()
            liveFailed = true
            Notice.show(act, "الدبلجة المباشرة: " + why + " — رجعنا للعادية", 4000L)
            start()
        }
        live = l
        l.start()
        Notice.show(act, "⚡ بدأت الدبلجة المباشرة", 2200L)
    }
    @Volatile private var readyCount = 0
    @Volatile private var failCount = 0
    @Volatile private var firstAudioAt = 0L
    @Volatile private var startedAt = 0L
    private var dir: File? = null
    private var vkey = "novideo"

    // (v2172) المتكلمين: resolved = الجمل اللي هويتها اتحددت خلاص
    @Volatile private var diar: DubDiar? = null
    private val resolved: MutableSet<String> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())
    private val genderVotes = HashMap<String, IntArray>()
    @Volatile private var sepRunning = false

    // (v2163) فصل الصوت الحقيقي: مسار الخلفية لو الفصل نفع + سرير موسيقى بيتشغّل تحت الدبلجة
    private var sepBed: MediaPlayer? = null
    private var sepTried = false
    @Volatile private var sepOk = false
    @Volatile private var sepNote = ""

    /** مشغّلات صوت المقاطع (MediaPlayer لكل مقطع — مفيش QUEUE_FLUSH) */
    private class Voice(val segId: String, val mp: MediaPlayer)
    private val voices = ArrayList<Voice>()
    private val spoken = HashSet<String>()
    private var lastPos = -1L
    private var pausedAt = -1L   // (v2195)
    /** (v2182) سجل الجمل والدبلجة */
    var trace: SentenceTrace? = null
    private val heard = HashSet<String>()
    fun voweledAt(startMs: Long): String? = segs.firstOrNull { it.startMs == startMs }?.diacritizedText
    private var trLast = -1L
    private var trFrom = 0L
    private fun engineName(): String = tts?.label ?: "-"
    private var volSaved = -1f
    private var volNow = -1f

    /** (v2175) نقط الشريط = كل جملة صوتها جاهز (مش بس اللي اتنطقت) — فتفضل ظاهرة بعد الرجوع والتخطي */
    fun marks(): List<DoubleArray> = segs.filter { it.status == DubSegStatus.READY }.map { doubleArrayOf(it.startMs / 1000.0, it.endMs / 1000.0) }

    /** (v2185) الجمل اللي صوتها جاهز (لتبويب «المدبلجة») */
    fun readySegs(): List<DubSeg> = segs.filter { it.status == DubSegStatus.READY }

    /** (v2175) قايمة الجمل المدبلجة — لمسة على جملة تنقلك لمكانها */
    fun openList() {
        val ready = segs.filter { it.status == DubSegStatus.READY }
        val box = android.widget.LinearLayout(act).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(24, 16, 24, 16) }
        val dlg = android.app.AlertDialog.Builder(act).setTitle("🎙 الجمل المدبلجة (" + ready.size + ")").setView(android.widget.ScrollView(act).apply { addView(box) }).setNegativeButton("قفل", null).create()
        if (ready.isEmpty()) box.addView(android.widget.TextView(act).apply { text = "لسه مفيش جمل اتدبلجت — دوس «دبلج» وانتظر الباتش الأول."; textSize = 15f; setPadding(0, 16, 0, 16) })
        for (s in ready) box.addView(android.widget.TextView(act).apply {
            val t = s.startMs / 1000
            text = String.format("%d:%02d  %s", t / 60, t % 60, s.spoken.take(140)); textSize = 15f; setPadding(0, 14, 0, 14)
            setOnClickListener { try { player()?.seekTo(s.startMs) } catch (_: Throwable) {}; dlg.dismiss() }
        })
        dlg.show()
    }

    /** سطر حالة قصير للشيت واللوج */
    fun status(): String {
        val t = tts ?: return "الدبلجة متوقفة"
        val list = segs
        val done = readyCount + list.count { it.status == DubSegStatus.SKIPPED }   // (v2208)
        return when {
            !on -> "الدبلجة متوقفة"
            list.isEmpty() -> "مستنية الترجمة"
            diar?.active == true && readyCount == 0 && list.none { it.id in resolved } -> "بيحدد المتكلمين… " + (diar?.note ?: "")
            failCount > 0 && readyCount == 0 -> "تعذّر — شوف اللوج"
            done < list.size -> "جاري التوليد " + done + "/" + list.size + " · " + t.label
            else -> "جاهزة · " + list.size + " جملة · " + t.label
        }
    }

    fun toggle(): Boolean { if (on) stop() else start(); return on }

    // ═══════════════════ التشغيل ═══════════════════
    private fun start() {
        if (on) return
        try { DubModels.attach() } catch (_: Throwable) {}
        vkey = DubSet.videoKey(vidKey())
        dir = File(File(act.filesDir, "dub"), vkey).apply { try { mkdirs() } catch (_: Throwable) {} }
        dir?.let { markUsed(it) }   // (v2244)
        synchronized(lock) { doneMarks.clear(); speakers.clear(); speakers.putAll(DubSet.speakers(vkey)) }
        minMs = 0L; waitSince.clear(); diarSlowSaid = false; cache.clear(); genderMap.clear(); spoken.clear(); heard.clear(); inherited.clear(); trLast = -1L; resolved.clear(); retries.clear(); provisional.clear(); sepTried = false; fallbackAt = 0L; fallbacks = 0; genderVotes.clear(); nameDia.clear(); sepOk = false
        ModelReport.dub { LogStore.add(it) }
        loadIndex()
        segs = emptyList()
        manySaid = false; readyCount = 0; failCount = 0; firstAudioAt = 0L; startedAt = System.currentTimeMillis(); lastPos = -1L
        curPos = try { player()?.currentPosition ?: 0L } catch (_: Throwable) { 0L }
        on = true
        dir?.let { DubCast.open(it) }   // (v2222) جدول الشخصيات بتاع الفيديو ده
        DubSet.live = true
        val my = ++epoch
        DubSet.setLastOn(true)
        LogStore.add("🎙 دبلجة: بدأت · " + DubSet.summary())
        if (DubSet.liveDirect() && !liveFailed) { startLive(); return }
        pickEngines()
        val d = dir
        diar = if (DubSet.diar() && d != null) {
            val p = try { srcPath() } catch (_: Throwable) { "" }
            DubDiar(act.applicationContext, d, if (p.isBlank()) null else android.net.Uri.parse(p),
                try { srcUrl() } catch (_: Throwable) { null }, try { HashMap(srcHdr()) } catch (_: Throwable) { HashMap<String, String>() })
        } else null
        // الأصوات القديمة المتسجّلة بالاسم/راجل وست مابتحجزش أصوات من المتكلمين الحقيقيين
        if (diar != null && ToolBox.diaWhyNot().isEmpty()) synchronized(lock) { speakers.entries.removeAll { !it.key.startsWith("dia") && it.value.genderHint != "manual" } }
        startSeparation()
        startDiar(my)
        DubMorph.autoFetch(act.applicationContext)
        work = Thread { runPipeline(my) }.apply { isDaemon = true; name = "dub-pipeline" }
        work?.start()
        main.post(ticker)
        Notice.show(act, "🎙 بدأت الدبلجة — " + (tts?.label ?: ""), 2200L)
    }

    /** (v2172) بيستنى الفصل (لو شغال) عشان يحلّل الكلام المعزول، وبعدين يمشي على الفيديو دفعة دفعة */
    private fun startDiar(my: Int) {
        val di = diar ?: return
        val d = dir ?: return
        Thread {
            // (v2194) ما بنستناش الفصل: لو الكلام المعزول جاهز من قبل بنستخدمه، وإلا صوت الفيديو
            val voc = if (DubSet.sep() == DubSet.SEP_MODEL && !sepRunning) File(d, DubSep.VOC) else null
            di.run({ on && my == epoch }, { curPos }, voc, { m -> LogStore.add("👥 " + m) })
            if (!di.active && on && my == epoch) main.post { Notice.show(act, "تحديد المتكلمين مش متاح: " + di.note, 4000L) }
        }.apply { isDaemon = true; name = "dub-diar" }.start()
    }

    fun stop() {
        if (!on) return
        on = false
        DubSet.live = false
        morphSaid = false
        Thread { try { DubMorph.close() } catch (_: Throwable) {}; try { DubGender.close() } catch (_: Throwable) {} }.start()
        DubCast.close()
        epoch++
        DubSet.setLastOn(false)
        main.removeCallbacks(ticker)
        live?.stop()
        live = null
        liveFailed = false
        stopVoices()
        try { sepBed?.stop() } catch (_: Throwable) {}
        try { sepBed?.release() } catch (_: Throwable) {}
        sepBed = null
        restoreVolume()
        LogStore.add("🎙 دبلجة: وقفت · اتدبلج " + readyCount + "/" + segs.size)
        LogStore.add("🧩 الموديلات: ملخص الدبلجة — جمل اتحدد متكلمها ببصمة الصوت " + segs.count { it.speakerId?.startsWith("dia") == true } + "/" + segs.size + " · الفصل: " + sepStatus())
        saveSpeakersNow()
    }

    fun release() {
        try { stop() } catch (_: Throwable) {}
        val w = work
        val t = tts
        tts = null
        // الإغلاق بعد ما خيط التوليد يخلص الجملة اللي في إيده
        Thread { try { w?.join(30000L) } catch (_: Throwable) {}; try { t?.close() } catch (_: Throwable) {} }.apply { isDaemon = true }.start()
    }

    private fun saveSpeakersNow() {
        val list = synchronized(lock) { ArrayList(speakers.values) }
        if (list.isNotEmpty()) try { DubSet.saveSpeakers(vkey, list) } catch (_: Throwable) {}
    }

    private fun reset(s: DubSeg) {
        forget(s.id)
        s.generatedAudioId?.let { try { File(it).delete() } catch (_: Throwable) {} }
        s.generatedAudioId = null; s.audioDurMs = 0L
        if (s.status == DubSegStatus.READY) { readyCount = (readyCount - 1).coerceAtLeast(0) }
        s.status = DubSegStatus.PENDING
        spoken.remove(s.id)
    }

    /** إعادة توليد أول جملة للشخصية بصوتها المحفوظ (تجربة الصوت من الإعدادات) */
    fun regen(speakerId: String) {
        val s = segs.firstOrNull { it.speakerId == speakerId } ?: return
        reset(s)
    }

    // ═══════════════════ الدبلجة المحفوظة مع الفيديو ═══════════════════
    // فهرس في نفس مجلد الفيديو (filesDir — بيعيش بعد تحديث التطبيق): الجملة + المحرك ← ملف الصوت والنص المشكول
    private var index = org.json.JSONObject()

    private fun loadIndex() {
        synchronized(lock) {
            index = try { org.json.JSONObject(File(dir, "index.json").readText()) } catch (_: Throwable) { org.json.JSONObject() }
        }
    }

    private fun writeIndex() {
        val d = dir ?: return
        try {
            val tmp = File(d, "index.tmp")
            tmp.writeText(index.toString())
            tmp.renameTo(File(d, "index.json"))
        } catch (e: Throwable) { LogStore.err("Dub:index", e) }
    }

    private fun remember(s: DubSeg, engineId: String) {
        val path = s.generatedAudioId ?: return
        synchronized(lock) {
            index.put(s.id + "|" + engineId, org.json.JSONObject().put("f", File(path).name).put("d", s.spoken)
                .put("sid", s.speakerId ?: "main").put("vi", speakers[s.speakerId ?: "main"]?.voiceIndex ?: -1)
                .put("ms", s.audioDurMs).put("g", s.gain.toDouble()).put("sp", s.playSpeed.toDouble()).put("pt", s.playPitch.toDouble()).put("rt", s.playbackRate.toDouble()))
            writeIndex()
        }
    }

    private fun forget(segId: String) {
        synchronized(lock) {
            val gone = index.keys().asSequence().filter { it.startsWith(segId + "|") }.toList()
            if (gone.isEmpty()) return@synchronized
            for (k in gone) index.remove(k)
            writeIndex()
        }
    }

    /** (v2194) سرعة التوليد المحفوظة. المقاطع القديمة مالهاش «rt»: أصوات الجهاز بنفترض إنها متسرّعة على الآخر */
    private fun savedRate(o: org.json.JSONObject?, engineId: String): Float =
        o?.optDouble("rt", Double.NaN)?.takeIf { !it.isNaN() }?.toFloat() ?: if (GeminiTts.isGemini(engineId)) 1f else 1.45f

    /** الجملة دي متدبلجة قبل كده؟ ترجع جاهزة من غير توليد ولا طلب تشكيل */
    private fun restore(s: DubSeg): Boolean {
        val d = dir ?: return false
        val o = synchronized(lock) { index.optJSONObject(s.id + "|" + DubSet.tts()) ?: index.optJSONObject(s.id + "|" + (tts?.id ?: "")) } ?: return false
        val f = File(d, o.optString("f"))
        if (!f.isFile || f.length() < 1024L) return false
        // (v2209) المحفوظ يرجع بس لو لنفس الشخصية ونفس صوتها (بتحديد متكلمين أو من غيره)
        val sid = s.speakerId ?: "main"
        val vi = synchronized(lock) { speakers[sid]?.voiceIndex }
        if (o.optString("sid") != sid || vi == null || o.optInt("vi", -1) != vi) return false
        // (v2236) التلبيس اتغيّر: يتولّد من جديد. صوت جيميناي بيتساب (كل توليد = طلب من الحصة) إلا لو التلبيس اتقفل
        val tag = DubSet.morphTag()
        val have = if (f.name.contains("-mo-")) "-mo" else if (f.name.contains("-mf-")) "-mf" else ""
        if (have != tag && !(tag.isNotEmpty() && f.name.contains("-gtts"))) return false
        // (v2209) صوت جيميناي القديم (اتعمل بطبقة إحساس بتغيّر الصوت) يتولّد من جديد
        if (f.name.contains("-gtts") && !f.name.contains("-f4")) return false
        if (DubVocal.words(o.optString("d")).isBlank()) return false   // (v2208) صوت «ممم» متحفظ من قبل
        s.diacritizedText = o.optString("d")
        s.generatedAudioId = f.absolutePath
        s.audioDurMs = o.optLong("ms")
        s.gain = o.optDouble("g", 0.9).toFloat()
        s.playSpeed = o.optDouble("sp", 1.0).toFloat()
        s.playPitch = o.optDouble("pt", 1.0).toFloat()
        s.playbackRate = savedRate(o, DubSet.tts())
        s.status = DubSegStatus.READY
        markDone(s)
        return true
    }

    // ═══════════════════ بناء المقاطع ═══════════════════
    private fun buildSegments(list: List<Sub>): List<DubSeg> {
        val out = ArrayList<DubSeg>()
        val keys = HashSet<String>()
        for (s in list) {
            if (s.isSound || s.isSong) continue
            val src = s.original.trim().ifBlank { s.translated.trim() }
            if (src.isBlank()) continue
            // لسه ما اترجمتش؟ نستنى الترجمة بدل ما ننطق اللغة الأصلية
            val arabic: String? = s.translated.trim().takeIf { hasAr(it) } ?: s.original.trim().takeIf { hasAr(it) }
            if (arabic == null && !DubSet.retranslate() && !DubSet.offline()) continue
            val start = (s.start * 1000.0).toLong().coerceAtLeast(0L)
            val end = (s.end * 1000.0).toLong().let { if (it > start) it else start + 900L }
            var key = "s" + start + "-" + Integer.toHexString((src + "|" + s.translated).hashCode())
            // (v2195) اتنين بيقولوا نفس الكلمة في نفس اللحظة = جملتين مش واحدة
            while (!keys.add(key)) key += "-2"
            val old = cache[key]
            if (old != null) { resolveSpeaker(old, s); out.add(old); continue }
            val seg = DubSeg(
                id = key,
                startMs = start,
                endMs = end,
                sourceText = src,
                translatedText = arabic,
                speakerId = fallbackKey(s, ""),
                overlapGroup = if (s.overlap) "g" + (start / 1000L) else null
            )
            seg.emotion = s.emotion.trim().lowercase()
            if (arabic != null && !DubSet.redoTr() && diacritized(arabic)) seg.diacritizedText = arabic
            cache[key] = seg
            resolveSpeaker(seg, s)
            out.add(seg)
        }
        out.sortBy { it.startMs }
        return out
    }

    /** هوية الجملة: من تحديد المتكلمين لو شغال (وبتستنى دفعتها)، وإلا من بيانات الترجمة */
    private val waitSince = java.util.concurrent.ConcurrentHashMap<String, Long>()
    @Volatile private var diarSlowSaid = false

    private fun resolveSpeaker(seg: DubSeg, s: Sub) {
        if (seg.id in resolved) return
        val g0 = s.gender.trim().lowercase()
        val hint0 = when {
            g0.startsWith("f") || g0.startsWith("أنث") || g0.startsWith("انث") || g0.startsWith("مؤنث") -> "f"
            g0.startsWith("m") || g0.startsWith("ذكر") -> "m"
            else -> ""
        }
        // (v2240) تحديد المتكلمين على الموبايل (بصمة الصوت) هو الأساس · رقم المترجم (castN) احتياطي بس
        val cn = DubCast.number(s.speakerTag)
        val di = diar?.takeIf { it.active }
        var real = false
        var useDi = di != null
        if (di != null && !di.covered(seg.startMs, seg.endMs)) {
            // (v2178) تحديد المتكلمين ممكن يتأخر أو يعلّق على أول دفعة — الدبلجة ماتستناهوش أكتر من ١٠ ثواني للجملة
            val now = System.currentTimeMillis()
            val t0 = waitSince.getOrPut(seg.id) { now }
            // (v2198) جملة لسه بعيدة عن التشغيل: نستنى تحديد المتكلمين بدل ما ناخد صوت مؤقت يتغيّر بعدين
            if (now - t0 < 10_000L || seg.startMs > curPos + 20_000L) return
            useDi = false
            provisional.add(seg.id)
            if (!diarSlowSaid) { diarSlowSaid = true; LogStore.add("🎙 دبلجة: ⚠ تحديد المتكلمين بطيء (" + di.note + ") — الجمل اللي مستنياه بتتدبلج بالاسم/راجل وست") }
        }
        if (di != null && useDi) {
            val id = di.speakerFor(seg.id, seg.startMs, seg.endMs)
            if (id != null) { seg.speakerId = id; real = true }
            else if (cn > 0) { castSpeaker(seg, cn, hint0); return }
            else seg.speakerId = knownSpeaker(s, hint0) ?: fallbackKey(s, hint0)
        } else if (cn > 0) { castSpeaker(seg, cn, hint0); return }
        else seg.speakerId = (if (di != null) knownSpeaker(s, hint0) else null) ?: fallbackKey(s, hint0)
        val g = s.gender.trim().lowercase()
        val hint = when {
            g.startsWith("f") || g.startsWith("أنث") || g.startsWith("انث") || g.startsWith("مؤنث") -> "f"
            g.startsWith("m") || g.startsWith("ذكر") -> "m"
            else -> ""
        }
        // (v2195) تحديد المتكلمين إدى الجملتين المتداخلتين نفس الشخص؟ علامة الترجمة إنهم اتنين بتكسب
        if (real && s.overlap && cache.values.any { it !== seg && it.id in resolved && it.speakerId == seg.speakerId && it.startMs < seg.endMs && seg.startMs < it.endMs }) {
            val alt = fallbackKey(s, hint0)
            if (alt != seg.speakerId) { seg.speakerId = alt; real = false }
        }
        val sid = seg.speakerId ?: "main"
        val heardG = if (real) di!!.genderOf(sid) else ""
        if (real) {
            // (v2210) أغلبية اللي المترجم سمعه هي الأساس. طبقة الصوت لوحدها كانت بتقلب الراجل اللي صوته عالي ست، فبقت للتعادل بس
            val v = genderVotes.getOrPut(sid) { IntArray(2) }
            if (hint.isNotEmpty()) v[if (hint == "f") 0 else 1]++
            // (v2241) الترتيب: موديل الصوت ← طبقة واضحة ← أغلبية المترجم ← طبقة ضعيفة
            val sure = DubGender.of(vkey + ":" + sid) { di!!.refOf(sid) }.ifEmpty { di!!.sureGenderOf(sid) }
            if (sure.isNotEmpty()) { v[0] = if (sure == "f") 9 else 0; v[1] = if (sure == "m") 9 else 0 }
            val g2 = if (v[0] > v[1]) "f" else if (v[1] > v[0]) "m" else heardG
            if (g2.isNotEmpty()) genderMap[sid] = g2
        } else if (hint.isNotEmpty() && !sid.startsWith("dia")) genderMap[sid] = hint   // (v2176) النوع جزء من هوية الشخصية، فمفيش تعارض
        if (real && s.speakerName.isNotBlank()) nameDia[s.speakerName.trim()] = sid
        resolved.add(seg.id)
    }

    /** (v2240) رقم المترجم: لو نوع الجملة عكس نوع الرقم يبقى شخص تاني — الست ماتاخدش صوت راجل والعكس */
    private fun castSpeaker(seg: DubSeg, cn: Int, hint: String) {
        val main = DubCast.genderOf(cn).ifEmpty { genderMap["cast$cn"] ?: hint }
        val g = hint.ifEmpty { main }
        val id = if (g == main) "cast$cn" else genderKey("cast$cn", g)
        seg.speakerId = id
        if (g.isNotEmpty()) {
            genderMap[id] = g
            val v = genderVotes.getOrPut(id) { IntArray(2) }
            v[if (g == "f") 0 else 1]++
        }
        resolved.add(seg.id)
    }

    /** (v2216) تحديد المتكلمين متأخر: بدل شخصية مؤقتة بصوت جديد، ناخد شخصية معروفة (بالاسم، وإلا أكتر واحدة اتكلمت من نفس النوع) */
    /** (v2243) جمل اتحددت مؤقتًا لأن تحديد المتكلمين اتأخر: بنراجعها لما نتيجته توصل */
    private val provisional: MutableSet<String> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())

    private fun reopenProvisional(): List<Pair<DubSeg, String?>> {
        val di = diar?.takeIf { it.active } ?: return emptyList()
        val due = cache.values.filter { it.id in provisional && it.startMs > curPos + 3000L && di.covered(it.startMs, it.endMs) }
        for (s in due) { provisional.remove(s.id); resolved.remove(s.id) }
        return due.map { it to it.speakerId }
    }

    private val nameDia = java.util.concurrent.ConcurrentHashMap<String, String>()
    private fun knownSpeaker(s: Sub, g: String): String? {
        nameDia[s.speakerName.trim()]?.let { if (g.isEmpty() || genderMap[it] == g) return it }
        if (g.isEmpty()) return null
        return cache.values.filter { it.id in resolved }.mapNotNull { it.speakerId }.filter { it.startsWith("dia") && genderMap[it] == g }
            .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    }

    private fun hasAr(t: String): Boolean = t.any { it in '\u0621'..'\u064A' }

    /** النص جاي مشكول من برومبت الدبلجة؟ (حركة لكل ٣ حروف على الأقل) */
    private fun diacritized(t: String): Boolean {
        val letters = t.count { it in '\u0621'..'\u064A' }
        val marks = t.count { it in '\u064B'..'\u0652' }
        return letters > 0 && marks * 3 >= letters
    }

    /** الحالة الشعورية ← (سرعة، طبقة، مدى الطبقة، علو) */
    private fun mood(e: String): FloatArray = when (e) {
        "happy" -> floatArrayOf(1.04f, 0.06f, 1.20f, 0.95f)
        "excited" -> floatArrayOf(1.10f, 0.09f, 1.35f, 1f)
        "sad" -> floatArrayOf(0.90f, -0.07f, 0.75f, 0.80f)
        "cry" -> floatArrayOf(0.88f, 0.04f, 1.25f, 0.80f)
        "angry" -> floatArrayOf(1.08f, -0.04f, 1.35f, 1f)
        "shout" -> floatArrayOf(1.06f, 0.11f, 1.40f, 1f)
        "fear" -> floatArrayOf(1.10f, 0.08f, 1.20f, 0.90f)
        "surprise" -> floatArrayOf(1.02f, 0.11f, 1.45f, 0.95f)
        "whisper" -> floatArrayOf(0.94f, -0.02f, 0.65f, 0.50f)
        "tender" -> floatArrayOf(0.93f, 0.01f, 0.90f, 0.75f)
        "sarcastic" -> floatArrayOf(0.94f, -0.02f, 1.30f, 0.90f)
        "serious" -> floatArrayOf(0.96f, -0.05f, 0.80f, 0.90f)
        else -> floatArrayOf(1f, 0f, 1f, 0.90f)
    }

    /** هوية المتحدث: بصمة الصوت ← الاسم ← وسم المتكلم ← الجنس. مش بنخلط النوع بالهوية (القسم ٤) */
    /** (v2198) من غير تحديد متكلمين: الاسم لو معروف، وإلا صوت ثابت للراجل وصوت للست.
     *  أرقام وسوم الترجمة (1، 2، A…) بتتغيّر من باتش للتاني فكانت بتدّي نفس الشخص كذا صوت. */
    private fun fallbackKey(s: Sub, g: String): String {
        // (v2210) الاسم أولًا. أكواد البصمة: V# ثابتة بس بيتضاف لها النوع، و new# بتتغيّر كل دفعة فمابتتحسبش شخصية
        val name = s.speakerName.trim()
        if (name.isNotBlank()) return name.take(40)
        val code = s.voice.trim()
        if (code.isNotBlank() && !code.startsWith("new", true)) return genderKey(code.take(40), g)
        val tag = s.speakerTag.trim().lowercase()
        val base = when {
            tag in DEVICE_TAGS -> tag
            s.overlap && tag.isNotBlank() -> "o$tag"   // متكلمين فوق بعض: لازم يفضلوا صوتين
            else -> "main"
        }
        return genderKey(base, g)
    }
    private val DEVICE_TAGS = setOf("tv", "radio", "phone", "mic", "intercom", "loudspeaker", "crowd")
    private val inherited = HashSet<String>()

    /** أول متكلم حقيقي من كل نوع بياخد نفس الصوت المؤقت اللي كان شغال، عشان الصوت ما يتغيّرش في النص */
    private fun inheritVoice(g: String): Int? {
        val k = when (g) { "f" -> "main·ست"; "m" -> "main·راجل"; else -> return null }
        val v = speakers[k]?.voiceIndex ?: return null
        return if (v >= 0 && (!DubVoices.isPool(wantId) || v in DubVoices.pool(wantId)) && inherited.add(k)) v else null
    }

    /** (v2176) وسوم جيميناي (A/B/S1…) بتتغيّر من باتش للتاني: نفس الوسم ممكن يبقى راجل في باتش وست في اللي بعده.
     *  فالنوع بيتضاف للهوية، وكده الست عمرها ما تاخد صوت راجل والعكس مهما اتبدّل الوسم. */
    private fun genderKey(k: String, g: String): String = if (g.isEmpty()) k else k.take(36) + (if (g == "f") "·ست" else "·راجل")

    private fun genderOf(key: String): String = genderMap[key] ?: ""

    private val genderMap = java.util.concurrent.ConcurrentHashMap<String, String>()

    @Volatile private var manySaid = false

    /** مكتبة الشخصيات: المحفوظ للفيديو الأول، وبعدين إسناد ثابت لأي شخصية جديدة (على قد الأصوات المتنزّلة) */
    private fun loadSpeakers(list: List<DubSeg>) {
        synchronized(lock) {
            val used = HashSet<Int>()
            for (sp in speakers.values) if (sp.voiceIndex >= 0) used.add(sp.voiceIndex)
            val pooled = DubVoices.isPool(wantId)
            val pool = if (pooled) DubVoices.pool(wantId) else emptyList<Int>()
            // (v2242) الأصوات اللي assignVoice ممكن يطلّعها فعلًا: المجموعة + بديل النوع الناقص (من غيرها كان بيتبدّل الصوت للأبد)
            val allowed = if (pooled) (pool + DubVoices.order(wantId, true) + DubVoices.order(wantId, false)).toSet() else emptySet<Int>()
            for (s in list) {
                val id = s.speakerId ?: "main"
                val prev = speakers[id]
                val g = genderOf(id)
                var female = g == "f"
                // (v2234) صوت مش في تركيبة المحرك الحالي (ومش متختار بالإيد) بيتبدّل بصوت من نفس النوع
                val stale = prev != null && pooled && prev.genderHint != "manual" && pool.isNotEmpty() && prev.voiceIndex >= 0 && prev.voiceIndex !in allowed
                if (stale && prev != null) {
                    if (g.isEmpty()) female = prev.voiceIndex % 2 == 0
                    for (x in list) if (x.speakerId == id && x.status == DubSegStatus.READY) {
                        x.generatedAudioId = null; x.audioDurMs = 0L; x.status = DubSegStatus.PENDING; spoken.remove(x.id)
                    }
                }
                if (!stale && prev != null && prev.voiceIndex >= 0) {
                    // (v2210) الصوت اتحدد قبل ما النوع يبان (أو طلع غلط): يتصلّح، إلا لو المستخدم اختاره بإيده
                    if (g.isEmpty() || !(id.startsWith("dia") || id.startsWith("cast")) || prev.genderHint == "manual" || (prev.voiceIndex % 2 == 0) == (g == "f")) continue
                    val v = genderVotes[id]
                    if (prev.genderHint != null && (v == null || kotlin.math.abs(v[0] - v[1]) < 2)) continue
                    for (x in list) if (x.speakerId == id) reset(x)
                }
                val cap = if (pooled && pool.isNotEmpty()) pool.size else 8   // (v2241)
                if (used.size >= cap && !manySaid) {
                    manySaid = true
                    LogStore.add("🎙 دبلجة: ⚠ الشخصيات أكتر من " + cap + " — الأصوات هتتكرر")
                    main.post { Notice.show(act, "الشخصيات أكتر من " + cap + " صوت — فيه أصوات هتتكرر (نزّل أصوات أكتر واختار «ميكس أصوات»)", 4500L) }
                }
                val pick = (if (id.startsWith("dia")) inheritVoice(g) else null) ?: assignVoice(used, female, if (DubSet.pitchMatch()) diar?.pitchOf(id) ?: 0 else 0)
                speakers[id] = DubSpeaker(id = id, voiceIndex = pick, voiceId = DubArabic.VOICES.getOrNull(pick)?.first, genderHint = g.ifBlank { null }, rate = 1f)
                LogStore.add("🎙 دبلجة: شخصية «" + id + "» ← صوت " + pick + " (" + DubSet.voiceName(pick) + ")")
            }
        }
    }

    /** إسناد ثابت: أنثى تاخد الأصوات الزوجية وذكر ياخد الفردية لحد ما تخلص، بعدها أول صوت فاضي، وبعدها توزيع دوري */
    private fun assignVoice(used: MutableSet<Int>, female: Boolean, target: Int = 0): Int {
        val order = if (DubVoices.isPool(wantId)) DubVoices.order(wantId, female) else if (female) listOf(0, 2, 4, 6) else listOf(1, 3, 5, 7)
        val free = order.filter { !used.contains(it) }
        if (free.isNotEmpty()) {
            // (v2235) لو طبقة كل الأصوات الفاضية معروفة: أقربها للمتكلم
            val hz = free.map { DubSet.voicePitch(wantId + "_" + it) }
            val v = if (target > 0 && hz.all { it > 0 }) free[hz.indices.minByOrNull { kotlin.math.abs(hz[it] - target) } ?: 0] else free[0]
            used.add(v); return v
        }
        // (v2209) الأصوات خلصت: نكرر صوت من نفس النوع — الأنثى ماتاخدش صوت ذكر أبدًا
        return order[used.size % order.size]
    }

    // ═══════════════════ اختيار المحركات ═══════════════════
    private fun pickEngines() {
        // الترجمة: محرك مسجّل واحد بس — مفيش تبديل صامت (القسم ٣.٢)
        val tid = DubSet.transId().ifBlank { EngineRegistry.current().id }
        trans = if (DubSet.offline()) MlKitDubTrans() else if (tid == XaiDubTrans.ID) XaiDubTrans() else EngineDubTrans(tid)
        // التشكيل: مرحلة مستقلة
        tashk = when (DubSet.tashkeelNow()) { DubSet.TASHK_CLOUD -> LlmTashkeel(); DubSet.TASHK_LOCAL -> LocalTashkeel(); else -> NoTashkeel() }
        LogStore.add("🎙 دبلجة: الترجمة = " + (trans?.label ?: "-") + " · التشكيل = " + (tashk?.label ?: "-"))
        // الصوت: Tiny-Voca أساسي، والاحتياطي بيتفتح لو ملفاته مش موجودة وبإعلان صريح
        wantId = DubSet.tts()
        // من غير نت وصوت سحابي مختار: أول صوت جاهز على الجهاز، وإلا صوت الموبايل (ومعلن في اللوج)
        val want: DubTtsPlugin = if (DubSet.offline() && GeminiTts.isGemini(DubSet.tts())) {
            LogStore.add("🎙 دبلجة: صوت جيميناي محتاج نت — بستخدم صوت على الجهاز")
            if (DubModels.ready()) TinyVocaTts() else AndroidTts(act)
        } else if (DubVoices.isPool(DubSet.tts())) DubPoolTts(DubSet.tts()) else if (DubSet.tts() == KemeToneTts.ID) KemeToneTts() else if (DubSet.tts() == KemeMixTts.ID) KemeMixTts() else if (DubSet.tts() == DubSet.TTS_ANDROID) AndroidTts(act) else if (GeminiTts.isGemini(DubSet.tts())) GeminiTts(DubSet.tts()) else TinyVocaTts(DubSet.tts())
        val cur = tts
        if (cur != null && cur.id == want.id) return
        if (cur != null) Thread { try { cur.close() } catch (_: Throwable) {} }.start()
        tts = if (want.ready()) want else {
            val why = want.whyNot()
            LogStore.add("🎙 دبلجة: ⚠ " + want.label + " مش جاهز (" + why + ") — بستخدم صوت الموبايل مؤقتًا (مش المحرك الأساسي)")
            main.post { Notice.show(act, want.label + " مش جاهز — الدبلجة بصوت الموبايل مؤقتًا", 4000L) }
            AndroidTts(act)
        }
        LogStore.add("🎙 دبلجة: الصوت = " + (tts?.label ?: "-"))
    }

    // ═══════════════════ خط الإنتاج (خيط خلفي) ═══════════════════
    /**
     * الخط شغال طول ما الدبلجة شغالة: كل لفة بتاخد الجمل الجديدة من الترجمة،
     * وتبدأ بالأقرب لموضع التشغيل في دفعات صغيرة عشان أول صوت يطلع بسرعة.
     */
    private fun sec(ms: Long): String = String.format(java.util.Locale.US, "%.1fث", ms / 1000.0)

    /** (v2242) الجملة اللي فشلت (قطع نت لحظي) بتتحاول تاني ٣ مرات بفاصل بيزيد: [عدد المحاولات، ميعاد الجاية] */
    private val retries = java.util.concurrent.ConcurrentHashMap<String, LongArray>()
    private fun reviveFailed(list: List<DubSeg>, pos: Long) {
        val now = System.currentTimeMillis()
        for (s in list) {
            if (s.status != DubSegStatus.FAILED || s.endMs < pos) continue
            val r = retries.getOrPut(s.id) { longArrayOf(0L, now + 10_000L) }
            if (r[0] >= 3L || now < r[1]) continue
            r[0] = r[0] + 1L
            r[1] = now + 20_000L * r[0]
            s.status = DubSegStatus.PENDING
        }
    }

    private fun runPipeline(my: Int) {
        var streak = 0
        var saidDone = false
        var waitedFrom = System.currentTimeMillis()
        var limitWaits = 0
        while (on && my == epoch) {
            try {
                if (DubSet.tts() != wantId) { switchVoice(); saidDone = false; streak = 0 }
                tryPrimary()
                val reopened = reopenProvisional()
                val all = buildSegments(try { subs() } catch (_: Throwable) { emptyList<Sub>() })
                segs = all
                for ((s, old) in reopened) if (s.id in resolved && s.speakerId != old) reset(s)   // (v2243) المتكلم طلع غير: صوت جديد
                // (v2209) دفعة ترجمة رجعت قبل اللي قبلها: تحديد المتكلمين يروح لها بدل ما يمشي بالترتيب
                diar?.want(all.filter { it.id !in resolved && it.endMs >= curPos }.map { it.startMs to it.endMs })
                readyCount = all.count { it.status == DubSegStatus.READY }
                failCount = all.count { it.status == DubSegStatus.FAILED }
                val known = all.filter { it.id in resolved }
                loadSpeakers(known)
                reviveFailed(known, curPos)
                failCount = all.count { it.status == DubSegStatus.FAILED }
                // المحفوظ من مرة قبل كده بيرجع بعد ما صوت الشخصية يتحدد
                for (s in known) if (s.status == DubSegStatus.PENDING && restore(s)) readyCount++
                val pos = curPos
                if (minMs > 0L && curPos + 1500L < minMs) minMs = 0L   // رجع لورا: كمّل الدبلجة من الأول
                val todo = known.filter { it.status != DubSegStatus.READY && it.status != DubSegStatus.FAILED && it.status != DubSegStatus.SKIPPED && it.endMs >= minMs }
                val batch = if (tts is GeminiTts) todo.filter { it.endMs >= pos && it.startMs < pos + 240_000L }.take(8)
                    else (todo.filter { it.endMs >= pos } + todo.filter { it.endMs < pos }).take(8)
                if (batch.isEmpty()) {
                    if (all.isEmpty() && waitedFrom > 0L && System.currentTimeMillis() - waitedFrom > 60000L) {
                        waitedFrom = 0L
                        LogStore.add("🎙 دبلجة: ⚠ دقيقة من غير ولا جملة مترجمة — راجع مفتاح الترجمة")
                        main.post { Notice.show(act, "الدبلجة لسه مستنية الترجمة — راجع المفتاح/النت", 4000L) }
                    }
                    if (all.isNotEmpty() && known.size == all.size && !saidDone) {
                        saidDone = true
                        LogStore.add("🎙 دبلجة: الجمل الموجودة جاهزة · نجح " + readyCount + "/" + all.size)
                        saveSpeakersNow()
                    }
                    Thread.sleep(700L)
                    continue
                }
                saidDone = false
                val t0 = System.currentTimeMillis()
                stageTranslate(batch)
                if (!on || my != epoch) break
                val t1 = System.currentTimeMillis()
                stageTashkeel(batch)
                val t2 = System.currentTimeMillis()
                if (!openTts()) { giveUp(my); return }
                var made = 0
                val t3 = System.currentTimeMillis()
                for (s in batch) {
                    if (!on || my != epoch) break
                    if (DubSet.tts() != wantId) break
                    if (kotlin.math.abs(curPos - pos) > 20000L) break   // المستخدم نط: نرتّب من جديد
                    if (s.spoken.isBlank()) { s.status = DubSegStatus.FAILED; s.error = "مفيش نص"; continue }
                    speakTo(s)
                    // (v2210) حد جيميناي (429) مؤقت: نستنى ونعيد بنفس الصوت بدل ما نقلب لصوت تاني
                    if (s.status == DubSegStatus.FAILED && tts is GeminiTts && limitWaits < 10 && (tts?.lastError ?: "").let { it.isEmpty() || it.contains("429") }) {
                        limitWaits++
                        s.status = DubSegStatus.PENDING; failCount--
                        LogStore.add("🎙 دبلجة: حد صوت جيميناي — مستني ٢٠ث من غير تغيير الصوت")
                        Thread.sleep(20_000L)
                        break
                    }
                    if (s.status == DubSegStatus.READY) { made++; limitWaits = 0 }
                    if (s.status == DubSegStatus.READY || s.status == DubSegStatus.SKIPPED) streak = 0 else streak++
                    if (streak >= 3 && tts !is AndroidTts) {
                        fallbackAndroid("٣ جمل ورا بعض فشلت: " + (tts?.lastError ?: ""))
                        for (x in segs) if (x.status == DubSegStatus.FAILED) x.status = DubSegStatus.PENDING
                        streak = 0
                        if (!openTts()) { giveUp(my); return }
                        break
                    }
                }
                LogStore.add("⏱ دبلجة: دفعة " + batch.size + " · ترجمة " + sec(t1 - t0) + " · تشكيل " + sec(t2 - t1) + " · صوت " + sec(System.currentTimeMillis() - t3) + " (" + made + " جاهزة)")
            } catch (e: InterruptedException) {
                break
            } catch (e: Throwable) {
                LogStore.err("Dub:pipe", e)
                LogStore.add("🎙 دبلجة: ✗ " + (e.message ?: e.javaClass.simpleName).take(160))
                try { Thread.sleep(2000L) } catch (_: Throwable) { break }
            }
        }
        saveSpeakersNow()
    }

    /** تبديل المدبلج والدبلجة شغالة: كل الجمل تتولّد بالصوت الجديد (أو ترجع من المحفوظ بيه) */
    @Volatile private var fallbackAt = 0L
    @Volatile private var fallbacks = 0

    /** (v2242) بعد دقيقتين على الصوت الاحتياطي نجرّب الأساسي تاني (٣ مرات بالكتير عشان ما نفضلش نلف) */
    private fun tryPrimary() {
        if (fallbackAt == 0L || fallbacks > 3 || System.currentTimeMillis() - fallbackAt < 120_000L) return
        fallbackAt = 0L
        LogStore.add("🎙 دبلجة: بجرّب أرجع للصوت الأساسي")
        pickEngines()
    }

    private fun switchVoice() {
        fallbackAt = 0L; fallbacks = 0
        pickEngines()
        readyCount = 0; failCount = 0
        for (s in cache.values) {
            if (s.id !in resolved) continue
            s.generatedAudioId = null; s.audioDurMs = 0L; s.status = DubSegStatus.PENDING
            s.gain = 1f; s.playSpeed = 1f; s.playPitch = 1f
            restore(s)
            if (s.status == DubSegStatus.READY) readyCount++
        }
        main.post { stopVoices(); spoken.clear() }
        LogStore.add("🎙 دبلجة: اتبدّل الصوت → " + (tts?.label ?: "-"))
    }

    /** (v2242) مفيش أي صوت شغال: نقفل الدبلجة بدل ما الزرار يفضل «وقّف» ومفيش حاجة بتحصل */
    private fun giveUp(my: Int) {
        main.post { if (on && my == epoch) { stop(); onSelfStop?.invoke() } }
    }

    private fun openTts(): Boolean {
        val e = tts ?: return false
        if (e.open()) return true
        if (e !is AndroidTts) {
            fallbackAndroid(e.lastError)
            if (tts?.open() == true) return true
        }
        val why = tts?.lastError ?: ""
        LogStore.add("🎙 دبلجة: ✗ محرك الصوت مش جاهز — " + why.take(160))
        main.post { Notice.show(act, "الصوت مش جاهز: " + why.take(80), 4500L) }
        return false
    }

    /** احتياطي معلن لو Tiny-Voca مااشتغلش على الجهاز */
    private fun fallbackAndroid(why: String) {
        val old = tts
        // صوت جيميناي وقف؟ نجرّب صوت على الجهاز لو متنزّل قبل صوت الموبايل
        val next: DubTtsPlugin = if (old is GeminiTts && DubModels.ready()) TinyVocaTts() else AndroidTts(act)
        tts = next
        fallbackAt = System.currentTimeMillis(); fallbacks++
        LogStore.add("🎙 دبلجة: ⚠ " + (old?.label ?: "") + " مااشتغلش (" + why.take(160) + ") — هكمّل بـ" + next.label)
        try { old?.close() } catch (_: Throwable) {}
        main.post { Notice.show(act, (old?.label ?: "الصوت") + " مااشتغلش — مكمّل بـ" + next.label, 4500L) }
    }

    private fun stageTranslate(batch: List<DubSeg>) {
        val tr = trans ?: return
        val redo = DubSet.redoTr()
        val todo = batch.filter { it.status == DubSegStatus.PENDING && it.diacritizedText == null && (redo || it.translatedText.isNullOrBlank()) }
        if (todo.isEmpty()) return
        val t = System.currentTimeMillis()
        for (s in todo) s.status = DubSegStatus.TRANSLATING
        val ok = try { tr.translate(todo, "ar", { m -> LogStore.add("🌐 " + m) }) } catch (e: Throwable) {
            LogStore.err("Dub:translate", e); false
        }
        LogStore.add("🎙 دبلجة: ترجمة " + todo.size + " جملة · " + (if (ok) "تم" else "فشل") + " · " + (System.currentTimeMillis() - t) + "م.ث")
    }

    private fun stageTashkeel(batch: List<DubSeg>) {
        val tk = tashk ?: return
        val todo = batch.filter { it.diacritizedText.isNullOrBlank() && !it.translatedText.isNullOrBlank() }
        if (todo.isEmpty()) return
        val t = System.currentTimeMillis()
        for (s in todo) s.status = DubSegStatus.TASHKEEL
        val ok = try { tk.tashkeel(todo, { m -> LogStore.add("✍ " + m) }) } catch (e: Throwable) {
            LogStore.err("Dub:tashkeel", e); false
        }
        for (s in todo) if (s.diacritizedText.isNullOrBlank()) s.diacritizedText = s.translatedText
        LogStore.add("🎙 دبلجة: تشكيل " + todo.size + " جملة · " + (if (ok) "تم" else "اتخطى (النص زي ما هو)") + " · " + (System.currentTimeMillis() - t) + "م.ث")
    }

    /** توليد صوت مقطع واحد + قياس مدته + ضبط السرعة لو أطول من نافذته */
    /** (v2179) محركات الجهاز كانت بتنطق النقط والفواصل والأقواس — بنشيل أي علامة غير حروف/تشكيل/أرقام */
    private fun speakable(t: String): String = t.replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]+"), " ").replace(Regex("\\s+"), " ").trim().ifEmpty { t }

    private var morphSaid = false

    /** (v2236) تلبيس صوت الأصل — بيرجّع علامة اللي اتطبّق فعلاً ("-mo" أدق · "-mf" أسرع · "" ولا حاجة) */
    private fun morphVoice(s: DubSeg, f: File, engineId: String, vi: Int): String {
        if (DubSet.morphMode() == DubSet.MORPH_OFF) return ""
        val sid = s.speakerId ?: "main"
        val ref = diar?.refOf(sid)
        if (ref == null) {
            if (!morphSaid) { morphSaid = true; LogStore.add("🎭 دبلجة: التلبيس مستني عيّنة المتكلم (تحديد المتكلمين)") }
            return ""
        }
        val t = System.currentTimeMillis()
        val tag = when {
            DubSet.morphMode() == DubSet.MORPH_ACC && DubMorph.ready() && DubMorph.morph(f, ref, engineId + ":" + vi, vkey + ":" + sid) -> "-mo"
            DubMorph.morphFast(f, ref, engineId + ":" + vi, vkey + ":" + sid) -> "-mf"
            else -> ""
        }
        if (tag.isNotEmpty()) LogStore.add("🎭 دبلجة: اتلبّس صوت «" + sid + "» (" + (if (tag == "-mo") "أدق" else "أسرع") + ") · " + (System.currentTimeMillis() - t) + "م.ث")
        return tag
    }

    /** (v2235) طبقة التشغيل تقرّب من طبقة المتكلم الأصلي */
    private fun matchPitch(s: DubSeg, f: File, engineId: String, vi: Int) {
        if (!DubSet.pitchMatch()) return
        val target = diar?.pitchOf(s.speakerId ?: "main") ?: 0
        if (target <= 0) return
        val own = try { DubMorph.pitchOf(f) } catch (_: Throwable) { 0 }
        if (own <= 0) return
        DubSet.setVoicePitch(engineId + "_" + vi, own)
        s.playPitch *= DubMorph.ratio(target, own)
    }

    private fun speakTo(s: DubSeg) {
        val engine = tts ?: return
        val d = dir ?: return
        val spokenWords = DubVocal.words(s.spoken)   // (v2208)
        if (spokenWords.isBlank()) { s.status = DubSegStatus.SKIPPED; return }
        val sp = synchronized(lock) { speakers[s.speakerId ?: "main"] } ?: DubSpeaker(s.speakerId ?: "main", voiceIndex = 0)
        // (v2194) المشاعر من الأصل: الجملة اللي من غير إحساس وصوتها عالي/واطي أوي (على الكلام المعزول بس)
        val di = diar
        if (di != null && di.isolated && (s.emotion.isBlank() || s.emotion == "neutral")) {
            val l = di.loudness(s.startMs, s.endMs)
            if (l > 1.7f) s.emotion = "shout" else if (l < 0.45f) s.emotion = "whisper"
        }
        val md = mood(s.emotion)
        s.gain = md[3]
        val voice = sp.copyOf()
        voice.pitch += md[1]
        voice.pitchRange *= md[2]
        val base = s.id + "-" + Integer.toHexString(s.spoken.hashCode()) + "-v" + sp.voiceIndex + DubSet.morphTag() + "-" + engine.id + (if (engine is GeminiTts) "-f4" else "-f3") + s.emotion.filter { it in 'a'..'z' }
        val f = File(d, base + ".wav")
        // (v2196) قبل فحص الملف المحفوظ: عشان الطبقة ما تضيعش. FastPitch بيعلّى/يوطّوا مع الإحساس وقت التشغيل
        s.playPitch = when (engine) {
            is KemeToneTts -> 1f + md[1]
            is DubPoolTts -> if (sp.voiceIndex in 0..7) 1f else 1f + md[1]
            is KemeMixTts -> if (sp.voiceIndex % 2 == 0) 1f + md[1] else 1f   // (v2219) الراجل (Tiny-Voca) طبقته من الموديل نفسه
            else -> 1f
        }
        if (f.isFile && f.length() > 1024L) {
            val (rate, _c, ms) = DubWav.info(f)
            if (ms > 0) {
                s.generatedAudioId = f.absolutePath; s.audioDurMs = ms; s.playbackRate = savedRate(synchronized(lock) { index.optJSONObject(s.id + "|" + engine.id) }, engine.id); s.status = DubSegStatus.READY
                matchPitch(s, f, engine.id, sp.voiceIndex)
                readyCount++; markDone(s); remember(s, engine.id); return
            }
        }
        var speed = md[0]
        val cloud = engine as? GeminiTts
        if (cloud != null) { cloud.style = s.emotion; s.gain = 1f; speed = 1f }
        s.playSpeed = 1f
        val say = if (cloud != null) spokenWords else speakable(spokenWords)
        var asset = try { engine.synth(say, voice, speed, f) } catch (e: Throwable) { LogStore.err("Dub:tts", e); null }
        if (asset == null) {
            s.status = DubSegStatus.FAILED; s.error = engine.lastError.take(120); failCount++
            return
        }
        // مدة أطول من نافذة الجملة: نرفع السرعة في حدود الجودة قبل ما نمد النافذة (القسم ٥)
        val win = s.windowMs
        if (cloud != null) {
            if (win > 400 && asset.durationMs > win + 120) s.playSpeed = (asset.durationMs.toFloat() / win).coerceIn(1f, 1.35f)
        } else if (asset.durationMs > win + 120 && win > 400) {
            val need = (speed * asset.durationMs.toFloat() / win).coerceIn(1.05f, 1.45f)
            val f2 = File(d, base + "-f.wav")
            val fast = try { engine.synth(say, voice, need, f2) } catch (_: Throwable) { null }
            if (fast != null && fast.durationMs < asset.durationMs) {
                asset = fast; speed = need
                try { f.delete() } catch (_: Throwable) {}
                try { f2.renameTo(f) } catch (_: Throwable) {}
                asset = DubAsset(asset.segmentId, f.absolutePath, asset.durationMs, asset.sampleRate, asset.speakerId, asset.providerId, asset.modelId)
            } else try { f2.delete() } catch (_: Throwable) {}
        }
        // (v2191) لسه أطول من وقتها: صيغة أقصر بنفس المعنى (اختياري من الإعدادات)
        val fit = if (cloud != null) (win * 1.35f).toLong() else win + 400
        if (DubSet.shorten() && win > 400 && asset.durationMs > fit) {
            val short = shortenText(spokenWords, win.toFloat() * (if (cloud != null) 1.2f else 1f) / asset.durationMs)
            if (short != null) {
                val f3 = File(d, base + "-s.wav")
                val a3 = try { engine.synth(if (cloud != null) short else speakable(short), voice, speed, f3) } catch (e: Throwable) { LogStore.err("Dub:short", e); null }
                if (a3 != null && a3.durationMs < asset.durationMs) {
                    LogStore.add("🎙 دبلجة: اتختصرت جملة " + sec(asset.durationMs) + " ← " + sec(a3.durationMs) + " (وقتها " + sec(win) + ")")
                    try { File(asset.localPath).delete() } catch (_: Throwable) {}
                    asset = a3; s.diacritizedText = short
                    if (cloud != null) s.playSpeed = (a3.durationMs.toFloat() / win).coerceIn(1f, 1.35f)
                } else try { f3.delete() } catch (_: Throwable) {}
            }
        }
        // اسم الملف لازم يقول اللي اتطبّق فعلاً، عشان اللي ما اتلبّسش يتلبّس المرة الجاية
        val wantTag = DubSet.morphTag()
        val gotTag = morphVoice(s, File(asset.localPath), engine.id, sp.voiceIndex)
        if (wantTag != gotTag && wantTag.isNotEmpty()) {
            val old = File(asset.localPath)
            val renamed = File(d, old.name.replace(wantTag + "-" + engine.id, gotTag + "-" + engine.id))
            if (renamed.path != old.path && old.renameTo(renamed)) asset = DubAsset(asset.segmentId, renamed.absolutePath, asset.durationMs, asset.sampleRate, asset.speakerId, asset.providerId, asset.modelId)
        }
        matchPitch(s, File(asset.localPath), engine.id, sp.voiceIndex)
        s.generatedAudioId = asset.localPath
        s.audioDurMs = asset.durationMs
        s.playbackRate = speed
        s.status = DubSegStatus.READY
        readyCount++
        markDone(s)
        remember(s, engine.id)
        if (firstAudioAt == 0L) {
            firstAudioAt = System.currentTimeMillis()
            LogStore.add("🎙 دبلجة: أول جملة صوت بعد " + ((firstAudioAt - startedAt) / 1000.0).toString().take(5) + "ث من البداية")
        }
    }

    /** (v2191) صيغة أقصر من محرك النص. null = مقدرناش (بنسيب الأصلية) */
    private fun shortenText(text: String, ratio: Float): String? {
        val llm = try { EngineRegistry.llm() } catch (_: Throwable) { null } ?: return null
        val keys = try { llm.keys() } catch (_: Throwable) { emptyList() }
        val pct = (ratio * 100).toInt().coerceIn(45, 85)
        val prompt = "اختصر الجملة العربية الجاية لحوالي " + pct + "٪ من طولها عشان تتقال في وقت أقل. " +
            "حافظ على المعنى واللهجة والأسماء والأرقام، وشكّلها زي الأصل، ورجّع الجملة بس في سطر واحد من غير شرح.\n\n" + text
        for (key in keys.take(2)) {
            val out = try { llm.call(key, LlmReq(prompt, maxTokens = 2048, temp = 0.3)).text }
                catch (e: Throwable) { LogStore.add("🎙 دبلجة: ⚠ الاختصار — " + (e.message ?: "").take(90)); "" }
            val line = out.lines().map { it.trim() }.firstOrNull { it.isNotBlank() && !it.startsWith("```") } ?: continue
            return line.takeIf { it.length < text.length }
        }
        return null
    }

    private fun markDone(s: DubSeg) {
        synchronized(lock) {
            if (doneMarks.none { it[0] == s.startMs / 1000.0 }) doneMarks.add(doubleArrayOf(s.startMs / 1000.0, s.endMs / 1000.0))
        }
    }

    // ═══════════════════ المزامنة والصوت (خيط الواجهة) ═══════════════════
    private val ticker = object : Runnable {
        override fun run() {
            if (!on) return
            try { step() } catch (e: Throwable) { LogStore.err("Dub:tick", e) }
            if (on) main.postDelayed(this, 80L)
        }
    }

    private fun step() {
        val p = player() ?: return
        curPos = p.currentPosition
        if (!p.isPlaying) {
            if (voices.isNotEmpty()) { for (v in voices) spoken.remove(v.segId); stopVoices("إيقاف مؤقت") }
            try { sepBed?.pause() } catch (_: Throwable) {}
            restoreVolume(p)
            if (lastPos >= 0) pausedAt = lastPos
            lastPos = -1L
            return
        }
        val pos = p.currentPosition
        val vs = p.playbackSpeed
        if (kotlin.math.abs(vs - videoSpeed) > 0.01f) {   // (v2188) السرعة اتغيّرت في نص جملة
            videoSpeed = vs
            for (v in voices) segs.firstOrNull { it.id == v.segId }?.let { x -> try { applyRate(v.mp, x.fitSpeed, x.playPitch) } catch (_: Throwable) {} }
        }
        if (lastPos >= 0 && kotlin.math.abs(pos - lastPos) > 1200) {
            // قفزة في الفيديو (seek): ممنوع يفضل صوت قديم
            stopVoices("قفزة في الفيديو", lastPos)
            spoken.clear()
            lastPos = -1L
        }
        // بداية/قفزة/رجوع من الوقف: الجمل اللي وقتها خلص ماتتعادش
        // (v2175) من غير clear القديم كانت الجملة اللي اتخطيتها تفضل «اتنطقت» وماتتعادش بعد الرجوع لها (خصوصًا لو الـseek حصل وهو واقف)
        // رجوع من الإيقاف في نفس المكان: اللي اتقال ما يتعادش (الجمل المقطوعة بس)
        if (lastPos < 0 && pausedAt >= 0 && kotlin.math.abs(pos - pausedAt) < 600) lastPos = pos
        pausedAt = -1L
        if (lastPos < 0) { spoken.clear(); for (s in segs) if (s.startMs + s.windowMs < pos) spoken.add(s.id) }
        lastPos = pos
        // (v2182) جملة فات آخر ميعاد ليها من غير ما تتنطق
        if (trLast < 0 || pos < trLast - 300 || pos - trLast > 1500) { trFrom = pos; heard.clear() }
        else for (s in segs) {
            val lim = s.startMs + maxOf(s.windowMs, s.audioDurMs) + 4000L
            if (lim <= trLast || lim > pos || s.startMs < trFrom - 200 || s.id in heard || s.status == DubSegStatus.SKIPPED) continue
            trace?.dubMissed(s.startMs, s.windowMs, s.sourceText, s.spoken, engineName(),
                if (s.status == DubSegStatus.READY) "الجمل اللي قبلها أخدت وقتها"
                else if (s.status == DubSegStatus.FAILED) "توليد الصوت فشل " + s.error
                else "الصوت ما كانش جاهز في وقتها")
        }
        trLast = pos
        var speaking = false
        for (s in segs) {
            if (s.status != DubSegStatus.READY) continue
            val path = s.generatedAudioId ?: continue
            val end = s.startMs + maxOf(s.windowMs, s.audioDurMs) + 4000L   // مهلة للجملة المتأخرة
            if (pos < s.startMs || pos >= end) continue
            // الجملة تستنى اللي قبلها تخلص، إلا لو المتكلمين فعلاً فوق بعض
            if (!spoken.contains(s.id) && voices.any { v -> (try { v.mp.isPlaying } catch (_: Throwable) { false }) && !together(s, v.segId) }) continue
            if (spoken.contains(s.id)) { if (voices.any { it.segId == s.id }) speaking = true; continue }
            if (voices.size >= 3) continue
            if (startVoice(s, path)) { spoken.add(s.id); speaking = true }
        }
        // مشغّل انتهى من غير ما نلمسه؟ نشيله
        val it = voices.iterator()
        while (it.hasNext()) {
            val v = it.next()
            val alive = try { v.mp.isPlaying } catch (_: Throwable) { false }
            if (!alive) { trace?.dubEnd(v.segId, pos); try { v.mp.release() } catch (_: Throwable) {}; it.remove() } else speaking = true
        }
        // (v2163) فصل حقيقي: الخلفية بتشتغل لوحدها وصوت الفيديو الأصلي بيتكتم — مش خفض
        val wantSep = DubSet.sep() == DubSet.SEP_MODEL
        if (wantSep && !sepTried) startSeparation()   // (v2243) اتفتح الفصل والدبلجة شغالة
        if (!wantSep) try { sepBed?.let { if (it.isPlaying) it.pause() } } catch (_: Throwable) {}
        if (sepOk && wantSep) {
            val bed = ensureBed(pos)
            if (bed != null) {
                // (v2194) الأصل بيتكتم وقت الجمل المدبلجة بس — الأغاني والجمل اللي لسه ما جهزتش بتتسمع
                val need = speaking || segs.any { it.status == DubSegStatus.READY && pos >= it.startMs - 150L && pos <= it.endMs }
                try { val b = if (need) DubSet.bgVol() / 100f else 0f; bed.setVolume(b, b); applyRate(bed, 1f, 1f) } catch (_: Throwable) {}
                if (need) {
                    if (volSaved < 0f) volSaved = try { p.volume } catch (_: Throwable) { 1f }
                    volNow = 0f
                    try { p.volume = 0f } catch (_: Throwable) {}
                } else restoreVolume(p)
            }
            else { if (speaking) duck(p) else restoreVolume(p) }
        } else if (speaking) duck(p) else restoreVolume(p)
    }

    /** (v2195) متكلمين فوق بعض في الأصل؟ (بالتوقيت، مش بعلامة الترجمة بس) = الصوتين يشتغلوا مع بعض */
    private fun together(s: DubSeg, otherId: String): Boolean {
        val x = segs.firstOrNull { it.id == otherId } ?: return false
        val flagged = s.overlapGroup != null || x.overlapGroup != null
        val margin = if (flagged) 0L else 250L   // تلامس بسيط في التوقيت مش تداخل
        return s.startMs < x.endMs - margin && x.startMs < s.endMs - margin && (flagged || s.speakerId != x.speakerId)
    }

    /** (v2163) سرير الخلفية: بيتشغّل من مكان الفيديو وبيتزامن معاه لو فارق أكتر من ٠.٩ث */
    private fun ensureBed(pos: Long): MediaPlayer? {
        val d = dir ?: return null
        val f = File(d, DubSep.BG)
        if (!f.isFile || f.length() < 1024L) return null
        var mp = sepBed
        if (mp == null) {
            mp = try {
                MediaPlayer().apply {
                    setDataSource(f.absolutePath)
                    isLooping = true
                    prepare()
                    seekTo(pos.toInt().coerceAtLeast(0))
                    start()
                }
            } catch (e: Throwable) { LogStore.err("Dub:bed", e); null }
            sepBed = mp
            return mp
        }
        val cur = try { mp.currentPosition.toLong() } catch (_: Throwable) { -1L }
        if (cur >= 0 && kotlin.math.abs(cur - pos) > 900) try { mp.seekTo(pos.toInt().coerceAtLeast(0)) } catch (_: Throwable) {}
        try { if (!mp.isPlaying) mp.start() } catch (_: Throwable) {}
        return mp
    }

    // ═══════════════════ فصل الصوت (v2163) ═══════════════════
    /** بيبدأ في الخلفية مع بداية الدبلجة — الترجمة والتوليد بيكمّلوا في نفس الوقت (القسم ٥) */
    private fun startSeparation() {
        sepRunning = false
        if (DubSet.sep() != DubSet.SEP_MODEL) { sepNote = "خفض بس"; sepOk = false; DubSet.setSepState(vkey, ""); return }
        sepTried = true
        val d = dir ?: return
        if (File(d, DubSep.BG).length() > 1024L && File(d, DubSep.VOC).length() > 1024L) {
            sepOk = true; sepNote = "فصل حقيقي"
            LogStore.add("🎙 دبلجة: الفصل محفوظ من قبل — مش هيتعاد")
            return
        }
        val path = try { srcPath() } catch (_: Throwable) { "" }
        if (path.isBlank() && srcUrl().isNullOrBlank()) { sepNote = "مفيش مسار للفيديو"; DubSet.setSepState(vkey, "fail"); LogStore.add("🎙 دبلجة: فصل الصوت متاح بس مفيش مسار للفيديو — خفض بس"); return }
        val p = DubSep(act)
        if (!p.ready()) {
            sepNote = p.whyNot(); DubSet.setSepState(vkey, "fail")
            LogStore.add("🎙 دبلجة: فصل الصوت مش جاهز (" + p.whyNot() + ") — خفض بس")
            return
        }
        p.url = try { srcUrl() } catch (_: Throwable) { null }
        p.hdr = try { HashMap(srcHdr()) } catch (_: Throwable) { HashMap<String, String>() }
        val cur = epoch
        p.alive = { on && cur == epoch }
        sepRunning = true
        Thread {
            val ok = try { p.separate(path, d, { m -> LogStore.add("🎚 " + m) }) } catch (e: Throwable) { LogStore.err("Dub:sep", e); false }
            if (cur != epoch) return@Thread   // الدبلجة اتقفلت أو اتبدّل الفيديو
            sepOk = ok
            sepRunning = false
            sepNote = if (ok) "فصل حقيقي" else "خفض بس"
            DubSet.setSepState(vkey, if (ok) "ok" else "weak")
            LogStore.add("🎙 دبلجة: " + (if (ok) "فصل الصوت تم — الخلفية لوحدها والدبلجة فوقها" else "الفصل ما نفعش — خفض صوت الفيديو بس (التطبيق مش بيدّعي فصل)"))
        }.apply { isDaemon = true; name = "dub-sep" }.start()
    }

    /** سطر حالة الفصل للعرض في الإعدادات */
    fun sepStatus(): String = when {
        DubSet.sep() != DubSet.SEP_MODEL -> "خفض بس (Ducking)"
        sepOk -> "فصل حقيقي — الخلفية لوحدها"
        sepNote.isNotBlank() -> "خفض بس — " + sepNote
        DubSet.sepState(vkey) == "ok" -> "فصل حقيقي (متخزّن من مرة قبل كده)"
        DubSet.sepState(vkey) == "weak" -> "خفض بس — الفصل كان ضعيف المرة اللي فاتت"
        else -> "مستني بداية الدبلجة"
    }

    // ═══════════════════ دمج وفصل المتكلمين (v2163) ═══════════════════
    /** جمل شخصية معيّنة — للعرض والاختيار في الإعدادات */
    fun segsOf(speakerId: String): List<DubSeg> = segs.filter { it.speakerId == speakerId }

    /** دمج شخصيتين: كل جمل «from» تروح لـ«into» بصوتها هي — الهوية المدمجة هي اللي بتحدد الصوت */
    fun mergeSpeakers(from: String, into: String) {
        synchronized(lock) {
        if (from == into || from.isBlank() || into.isBlank()) return@synchronized
        val keep = speakers[into] ?: speakers[from] ?: return@synchronized
        val moved = ArrayList<DubSeg>()
        for (s in segs) if (s.speakerId == from) { s.speakerId = into; forget(s.id); s.generatedAudioId = null; s.audioDurMs = 0L; s.status = DubSegStatus.PENDING; moved.add(s) }
        speakers.remove(from)
        speakers[into] = keep
        diar?.merge(from, into)
        try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
        LogStore.add("🎙 دبلجة: دمج «" + from + "» في «" + into + "» · " + moved.size + " جملة · الصوت " + keep.voiceIndex)
        regenSegs(moved)
        Unit
        }
    }

    /** فصل جمل من شخصية لشخصية جديدة بصوت ثابت جديد */
    fun splitSpeaker(from: String, segIds: List<String>): String {
        return synchronized(lock) {
        if (segIds.isEmpty()) return@synchronized ""
        val base = (from.ifBlank { "main" }) + "-b"
        var id = base
        var n = 2
        while (speakers.containsKey(id)) { id = base + n; n++ }
        val used = HashSet<Int>()
        for ((_, sp) in speakers) if (sp.voiceIndex >= 0) used.add(sp.voiceIndex)
        val pick = assignVoice(used, false)
        speakers[id] = DubSpeaker(id = id, voiceIndex = pick, voiceId = DubArabic.VOICES.getOrNull(pick)?.first, genderHint = "manual", rate = 1f)
        val moved = ArrayList<DubSeg>()
        for (s in segs) if (segIds.contains(s.id)) { s.speakerId = id; forget(s.id); s.generatedAudioId = null; s.audioDurMs = 0L; s.status = DubSegStatus.PENDING; moved.add(s) }
        diar?.override(moved.map { it.id }, id)
        try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
        LogStore.add("🎙 دبلجة: فصل " + moved.size + " جملة من «" + from + "» لشخصية «" + id + "» بصوت " + pick)
        regenSegs(moved)
        id
        }
    }

    /** إعادة توليد الجمل المتأثرة بس — خط التوليد الواحد بياخدها في لفته الجاية */
    private fun regenSegs(list: List<DubSeg>) {
        for (s in list) reset(s)
    }

    /** (v2188) سرعة الفيديو الحالية: صوت الدبلجة والخلفية بيمشوا معاها */
    private var videoSpeed = 1f
    private fun applyRate(mp: MediaPlayer, own: Float, pitch: Float) {
        val r = ((if (own > 1.01f) own else 1f) * videoSpeed).coerceIn(0.25f, 4f)
        if (kotlin.math.abs(r - mp.playbackParams.speed) > 0.01f || kotlin.math.abs(pitch - 1f) > 0.01f)
            try { mp.playbackParams = mp.playbackParams.setSpeed(r).setPitch(pitch) } catch (_: Throwable) {}
    }

    /** (v2188) اسمع صوت شخصية من جملة جاهزة. false = لسه مفيش */
    private var previewMp: MediaPlayer? = null
    fun preview(speakerId: String): Boolean {
        val path = segs.firstOrNull { it.speakerId == speakerId && it.status == DubSegStatus.READY }?.generatedAudioId ?: return false
        return try {
            previewMp?.release()
            previewMp = MediaPlayer().apply { setDataSource(path); prepare(); start() }
            true
        } catch (e: Throwable) { LogStore.err("Dub:preview", e); false }
    }

    /** (v2193) وقت الجملة = من بدايتها لنهايتها، و«مرونة المزامنة» بتحدد تاخد قد إيه من السكوت اللي بعدها */
    private fun fitRate(s: DubSeg): Float {
        val base = if (s.playSpeed > 1.01f) s.playSpeed else 1f
        val next = segs.firstOrNull { it.startMs > s.startMs + 100L && it.startMs >= s.endMs - 200L }?.startMs
        val gap = if (next != null) (next - s.endMs).coerceAtLeast(0L) else 1500L
        val slotEnd = s.endMs + gap * DubSet.syncFlex() / 100L
        val remain = slotEnd - curPos   // لو بدأت متأخر بتسرّع أكتر عشان تلحق
        val max = (1.6f / s.playbackRate.coerceAtLeast(1f)).coerceAtLeast(base)
        if (remain <= 0L) return max
        return (s.audioDurMs.toFloat() / remain).coerceIn(base, max)
    }

    private fun startVoice(s: DubSeg, path: String): Boolean {
        return try {
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.prepare()
            // (v2194) علو الدبلجة بيمشي مع علو الأصل
            val loud = (diar?.loudness(s.startMs, s.endMs) ?: 1f).coerceIn(0.6f, 1.25f)
            val dv = (s.gain * loud * DubSet.dubVol() / 100f).coerceIn(0f, 1f)
            mp.setVolume(dv, dv)
            mp.setOnCompletionListener { m -> try { m.release() } catch (_: Throwable) {} }
            mp.start()
            s.fitSpeed = fitRate(s)
            applyRate(mp, s.fitSpeed, s.playPitch)
            voices.add(Voice(s.id, mp))
            heard.add(s.id)
            val ps = if (s.fitSpeed > 1.01f) s.fitSpeed else 1f   // (v2197) المدة بتوقيت الفيديو عشان تتقارن بوقت الجملة حتى على 2x
            trace?.dubStart(s.id, s.startMs, s.windowMs, (s.audioDurMs / ps).toLong(), s.playbackRate * ps * videoSpeed, s.sourceText, s.translatedText ?: "", s.spoken, engineName(), curPos)
            true
        } catch (e: Throwable) {
            heard.add(s.id); trace?.dubMissed(s.startMs, s.windowMs, s.sourceText, s.spoken, engineName(), "تشغيل المقطع فشل")
            spoken.add(s.id)   // ممنوع نحاول تاني كل ٨٠ مللي — مقطع واحد بايظ مايقفلش الخط
            LogStore.add("🎙 دبلجة: ✗ تشغيل مقطع فشل — " + (e.message ?: "").take(90))
            false
        }
    }

    private fun stopVoices(why: String = "الدبلجة وقفت", at: Long = curPos) {
        for (v in voices) { trace?.dubEnd(v.segId, at, why) }
        for (v in voices) { try { v.mp.stop() } catch (_: Throwable) {}; try { v.mp.release() } catch (_: Throwable) {} }
        voices.clear()
    }

    /** خفض صوت الفيديو أثناء الكلام (Ducking) بتدرّج ناعم — مفيش كتم للمسار (القسم ٦) */
    private fun duck(p: PlaybackBackend) {
        val target = (DubSet.duckPct() / 100f).coerceIn(0f, 1f)
        if (volSaved < 0f) volSaved = try { p.volume } catch (_: Throwable) { 1f }
        if (volNow < 0f) volNow = volSaved
        val t = if (target < volSaved) target * volSaved else volSaved
        volNow = if (volNow > t) (volNow - 0.10f).coerceAtLeast(t) else (volNow + 0.10f).coerceAtMost(t)
        try { p.volume = volNow } catch (_: Throwable) {}
    }

    private fun restoreVolume(p: PlaybackBackend? = null) {
        if (volSaved < 0f) { volNow = -1f; return }
        val pl = p ?: try { player() } catch (_: Throwable) { null }
        if (pl != null) {
            if (volNow < volSaved) { volNow = (volNow + 0.12f).coerceAtMost(volSaved); try { pl.volume = volNow } catch (_: Throwable) {}; return }
            try { pl.volume = volSaved } catch (_: Throwable) {}
        }
        volNow = -1f
        volSaved = -1f
    }

    // ═══════════════════ الإعدادات ═══════════════════
    fun openSettings() {
        try { DubUi.open(act, this) } catch (e: Throwable) { LogStore.err("Dub:settings", e) }
    }

    /** قايمة الشخصيات للعرض في الإعدادات */
    fun speakerList(): List<DubSpeaker> = synchronized(lock) { ArrayList(speakers.values) }

    /** (v2244) ملفات الفصل كبيرة: بتتمسح للفيديو اللي ماتفتحش من ٧ أيام. صوت الدبلجة والفهرس بيفضلوا */
    private fun markUsed(d: File) {
        try { if (d.isDirectory) File(d, "used").writeText(System.currentTimeMillis().toString()) } catch (_: Throwable) {}
    }

    private fun cleanOldSeparation(keep: String) {
        try {
            val root = File(act.filesDir, "dub")
            markUsed(File(root, keep))
            val old = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            var freed = 0L
            for (d in root.listFiles() ?: return) {
                if (!d.isDirectory || d.name == keep) continue
                val files = d.listFiles() ?: continue
                if (files.any { it.lastModified() >= old }) continue
                val big = files.filter { it.name.startsWith(DubSep.BG) || it.name.startsWith(DubSep.VOC) }
                if (big.isEmpty()) continue
                for (f in big) { val n = f.length(); if (f.delete()) freed += n }
                DubSet.setSepState(d.name, "")
            }
            if (freed > 0L) LogStore.add("🎙 دبلجة: اتمسحت ملفات فصل قديمة · " + (freed / 1_000_000L) + " ميجا")
        } catch (e: Throwable) { LogStore.err("Dub:clean", e) }
    }

    /** بعد ما المشغّل يعرف الفيديو: نعلّمه «اتفتح» وننضّف الباقي */
    init {
        main.postDelayed({
            val keep = try { DubSet.videoKey(vidKey()) } catch (_: Throwable) { "" }
            if (keep.isNotEmpty()) Thread { cleanOldSeparation(keep) }.apply { isDaemon = true; name = "dub-clean" }.start()
        }, 3000L)
    }

    fun setVoice(speakerId: String, voiceIndex: Int) {
        val sp = synchronized(lock) { speakers[speakerId] } ?: return
        sp.voiceIndex = voiceIndex.coerceIn(0, 15)
        sp.voiceId = DubArabic.VOICES.getOrNull(sp.voiceIndex)?.first
        sp.genderHint = "manual"
        saveSpeakersNow()
        LogStore.add("🎙 دبلجة: صوت «" + speakerId + "» ← " + sp.voiceIndex + " (" + (sp.voiceId ?: "") + ")")
        if (!on) return
        stopVoices()
        synchronized(lock) { doneMarks.clear() }
        for (x in segs) if (x.speakerId == speakerId) reset(x)
    }
}
