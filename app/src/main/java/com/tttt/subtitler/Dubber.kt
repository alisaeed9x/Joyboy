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
 * اللي مش هنا (بترتيب الخطة): ASR وتحديد المتكلمين (بناخد مقاطع المشغّل)، فصل الصوت الحقيقي (Ducking دلوقتي)،
 * والوضع الأوفلاين. العقود موجودة والتنفيذ بعد أول إصدار Online.
 */
class Dubber(
    private val act: Activity,
    private val player: () -> PlaybackBackend?,
    private val subs: () -> List<Sub>,
    /** مفتاح الفيديو (رابط/معرّف) — بيتحوّل لهاش قبل التخزين، مفيش رابط بيتحفظ */
    private val vidKey: () -> String = { "" },
    /** (v2163) مسار الفيديو/الصوت اللي بنفصل منه الصوت — فاضي = مفيش فصل، خفض بس */
    private val srcPath: () -> String = { "" }
) {
    private val main = Handler(Looper.getMainLooper())

    var on = false
        private set

    /** مقاطع اتولّد لها صوت — النقط الحمرا على شريط التقدم */
    private val doneMarks = ArrayList<DoubleArray>()
    private val lock = Any()

    private var segs: List<DubSeg> = emptyList()
    private var speakers: MutableMap<String, DubSpeaker> = LinkedHashMap()
    private var tts: DubTtsPlugin? = null
    private var trans: DubTransPlugin? = null
    private var tashk: DubTashkPlugin? = null
    private var work: Thread? = null
    @Volatile private var cancel = false
    @Volatile private var readyCount = 0
    @Volatile private var failCount = 0
    @Volatile private var firstAudioAt = 0L
    @Volatile private var startedAt = 0L
    private var dir: File? = null
    private var vkey = "novideo"

    // (v2163) فصل الصوت الحقيقي: مسار الخلفية لو الفصل نفع + سرير موسيقى بيتشغّل تحت الدبلجة
    private var sepBed: MediaPlayer? = null
    @Volatile private var sepOk = false
    @Volatile private var sepNote = ""

    /** مشغّلات صوت المقاطع (MediaPlayer لكل مقطع — مفيش QUEUE_FLUSH) */
    private class Voice(val segId: String, val mp: MediaPlayer)
    private val voices = ArrayList<Voice>()
    private val spoken = HashSet<String>()
    private var lastPos = -1L
    private var volSaved = -1f
    private var volNow = -1f

    fun marks(): List<DoubleArray> = synchronized(lock) { ArrayList(doneMarks) }

    /** سطر حالة قصير للشيت واللوج */
    fun status(): String {
        val t = tts ?: return "الدبلجة متوقفة"
        return when {
            !on -> "الدبلجة متوقفة"
            segs.isEmpty() -> "مستنية الترجمة"
            failCount > 0 && readyCount == 0 -> "تعذّر — شوف اللوج"
            readyCount < segs.size -> "جاري التوليد " + readyCount + "/" + segs.size + " · " + t.label
            else -> "جاهزة · " + segs.size + " جملة · " + t.label
        }
    }

    fun toggle(): Boolean { if (on) stop() else start(); return on }

    // ═══════════════════ التشغيل ═══════════════════
    private fun start() {
        if (on) return
        try { DubModels.attach() } catch (_: Throwable) {}
        val list = try { subs() } catch (_: Throwable) { emptyList() }
        if (list.isEmpty()) {
            LogStore.add("🎙 دبلجة: مفيش جمل لسه — لازم ترجمة الأول")
            Notice.show(act, "الدبلجة مستنية الترجمة — دوس «ترجم» الأول", 3000L)
            return
        }
        vkey = DubSet.videoKey(vidKey())
        dir = File(File(act.filesDir, "dub"), vkey).apply { try { mkdirs() } catch (_: Throwable) {} }
        val built = buildSegments(list)
        if (built.isEmpty()) {
            Notice.show(act, "مفيش جمل كلام للدبلجة في الفيديو ده", 3000L)
            LogStore.add("🎙 دبلجة: كل الجمل موسيقى/أصوات خلفية — مفيش كلام يتدبلج")
            return
        }
        segs = built
        loadSpeakers()
        cancel = false
        readyCount = 0; failCount = 0; firstAudioAt = 0L; startedAt = System.currentTimeMillis()
        synchronized(lock) { doneMarks.clear() }
        on = true
        DubSet.setLastOn(true)
        LogStore.add("🎙 دبلجة: بدأت · " + segs.size + " جملة · شخصيات: " + speakers.size + " · " + DubSet.summary())
        pickEngines()
        startSeparation()
        work = Thread { runPipeline() }.apply { isDaemon = true; name = "dub-pipeline" }
        work?.start()
        main.post(ticker)
        Notice.show(act, "🎙 بدأت الدبلجة — " + (tts?.label ?: ""), 2200L)
    }

    fun stop() {
        if (!on) return
        on = false
        cancel = true
        DubSet.setLastOn(false)
        main.removeCallbacks(ticker)
        stopVoices()
        try { sepBed?.stop() } catch (_: Throwable) {}
        try { sepBed?.release() } catch (_: Throwable) {}
        sepBed = null
        restoreVolume()
        LogStore.add("🎙 دبلجة: وقفت · اتدبلج " + readyCount + "/" + segs.size)
        if (segs.isNotEmpty()) try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
    }

    fun release() {
        try { stop() } catch (_: Throwable) {}
        try { tts?.close() } catch (_: Throwable) {}
        tts = null
    }

    /** إعادة توليد جملة واحدة بالصوت المحفوظ نفسه (القسم ٣.٤.٢) — من الإعدادات */
    fun regen(segId: String) {
        val s = segs.firstOrNull { it.id == segId } ?: return
        val d = dir ?: return
        Thread {
            val f = File(d, s.id + ".wav")
            try { if (f.exists()) f.delete() } catch (_: Throwable) {}
            s.generatedAudioId = null
            speakTo(s)
        }.apply { isDaemon = true }.start()
    }

    // ═══════════════════ بناء المقاطع ═══════════════════
    private fun buildSegments(list: List<Sub>): List<DubSeg> {
        val out = ArrayList<DubSeg>()
        var i = 0
        for (s in list) {
            if (s.isSound || s.isSong) continue
            val src = s.original.trim().ifBlank { s.translated.trim() }
            if (src.isBlank()) continue
            val start = (s.start * 1000.0).toLong().coerceAtLeast(0L)
            val end = (s.end * 1000.0).toLong().let { if (it > start) it else start + 900L }
            val seg = DubSeg(
                id = "s" + (i++),
                startMs = start,
                endMs = end,
                sourceText = src,
                translatedText = s.translated.trim().ifBlank { null },
                speakerId = speakerKey(s),
                overlapGroup = if (s.overlap) "g" + (start / 1000L) else null
            )
            val g = s.gender.trim().lowercase()
            val hint = when {
                g.startsWith("f") || g.startsWith("أنث") || g.startsWith("انث") || g.startsWith("مؤنث") -> "f"
                g.startsWith("m") || g.startsWith("ذكر") -> "m"
                else -> ""
            }
            if (hint.isNotEmpty() && !genderMap.containsKey(seg.speakerId)) genderMap[seg.speakerId ?: "main"] = hint
            out.add(seg)
        }
        return out
    }

    /** هوية المتحدث: بصمة الصوت ← الاسم ← وسم المتكلم ← الجنس. مش بنخلط النوع بالهوية (القسم ٤) */
    private fun speakerKey(s: Sub): String {
        val k = s.voice.ifBlank { s.speakerName }.ifBlank { s.speakerTag }.ifBlank { s.gender }
        return if (k.isBlank()) "main" else k.take(40)
    }

    private fun genderOf(key: String): String = genderMap[key] ?: ""

    private val genderMap = HashMap<String, String>()

    /** مكتبة الشخصيات: المحفوظ للفيديو الأول، وبعدين إسناد ثابت لأي شخصية جديدة (٨ أصوات) */
    private fun loadSpeakers() {
        val saved = DubSet.speakers(vkey)
        val out = LinkedHashMap<String, DubSpeaker>()
        val used = HashSet<Int>()
        for ((_, sp) in saved) if (sp.voiceIndex in 0..7) used.add(sp.voiceIndex)
        for (s in segs) {
            val id = s.speakerId ?: "main"
            if (out.containsKey(id)) continue
            val prev = saved[id]
            if (prev != null && prev.voiceIndex in 0..7) { out[id] = prev; continue }
            val g = genderOf(id)
            val pick = assignVoice(used, g == "f")
            val sp = DubSpeaker(id = id, voiceIndex = pick, voiceId = DubArabic.VOICES.getOrNull(pick)?.first, genderHint = g.ifBlank { null }, rate = 1f)
            out[id] = sp
            LogStore.add("🎙 دبلجة: شخصية «" + id + "» ← صوت " + pick + " (" + (DubArabic.VOICES.getOrNull(pick)?.second ?: "?") + ")")
        }
        if (out.size > 8) LogStore.add("🎙 دبلجة: ⚠ عدد الشخصيات (" + out.size + ") أكبر من ٨ أصوات — فيه أصوات بتتشارك بين شخصيات")
        speakers = out
    }

    /** إسناد ثابت: أنثى تاخد الأصوات الزوجية وذكر ياخد الفردية لحد ما تخلص، بعدها أول صوت فاضي، وبعدها توزيع دوري */
    private fun assignVoice(used: MutableSet<Int>, female: Boolean): Int {
        val order = if (female) listOf(0, 2, 4, 6) else listOf(1, 3, 5, 7)
        for (v in order) if (!used.contains(v)) { used.add(v); return v }
        for (v in 0..7) if (!used.contains(v)) { used.add(v); return v }
        return used.size % 8
    }

    // ═══════════════════ اختيار المحركات ═══════════════════
    private fun pickEngines() {
        // الترجمة: محرك مسجّل واحد بس — مفيش تبديل صامت (القسم ٣.٢)
        val tid = DubSet.transId().ifBlank { EngineRegistry.current().id }
        trans = EngineDubTrans(tid)
        // التشكيل: مرحلة مستقلة
        tashk = if (DubSet.tashkeel() == DubSet.TASHK_CLOUD) LlmTashkeel() else NoTashkeel()
        // الصوت: Tiny-Voca أساسي، والاحتياطي بيتفتح لو ملفاته مش موجودة وبإعلان صريح
        val want: DubTtsPlugin = if (DubSet.tts() == DubSet.TTS_ANDROID) AndroidTts(act) else TinyVocaTts()
        tts = if (want.ready()) want else {
            val why = want.whyNot()
            LogStore.add("🎙 دبلجة: ⚠ " + want.label + " مش جاهز (" + why + ") — بستخدم صوت الموبايل مؤقتًا (مش المحرك الأساسي)")
            Notice.show(act, "Tiny-Voca مش متنزّل — الدبلجة شغالة بصوت الموبايل مؤقتًا", 4000L)
            AndroidTts(act)
        }
        LogStore.add("🎙 دبلجة: الصوت = " + (tts?.label ?: "-") + " · الترجمة = " + (trans?.label ?: "-") + " · التشكيل = " + (tashk?.label ?: "-"))
    }

    // ═══════════════════ خط الإنتاج (خيط خلفي) ═══════════════════
    private fun runPipeline() {
        val t0 = System.currentTimeMillis()
        try {
            stageTranslate()
            if (cancel) return
            stageTashkeel()
            if (cancel) return
            stageTts()
        } catch (e: Throwable) {
            LogStore.err("Dub:pipe", e)
            LogStore.add("🎙 دبلجة: ✗ توقفت — " + (e.message ?: e.javaClass.simpleName).take(160))
            main.post { Notice.show(act, "الدبلجة وقفت: " + (e.message ?: "").take(70), 4000L) }
        } finally {
            if (on) LogStore.add("🎙 دبلجة: خلصت المراحل في " + ((System.currentTimeMillis() - t0) / 1000.0).toString().take(5) + "ث · نجح " + readyCount + "/" + segs.size)
            try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
        }
    }

    private fun stageTranslate() {
        val tr = trans ?: return
        val todo = if (DubSet.retranslate()) segs else segs.filter { it.translatedText.isNullOrBlank() }
        if (todo.isEmpty()) { LogStore.add("🎙 دبلجة: الترجمة موجودة من المشغّل — مش هعيدها"); return }
        val t = System.currentTimeMillis()
        for (s in todo) s.status = DubSegStatus.TRANSLATING
        val ok = try { tr.translate(todo, "ar", { m -> LogStore.add("🌐 " + m) }) } catch (e: Throwable) {
            LogStore.err("Dub:translate", e); false
        }
        LogStore.add("🎙 دبلجة: ترجمة " + todo.size + " جملة · " + (if (ok) "تم" else "فشل") + " · " + (System.currentTimeMillis() - t) + "م.ث")
    }

    private fun stageTashkeel() {
        val tk = tashk ?: return
        val todo = segs.filter { !it.translatedText.isNullOrBlank() }
        if (todo.isEmpty()) return
        val t = System.currentTimeMillis()
        for (s in todo) s.status = DubSegStatus.TASHKEEL
        val ok = try { tk.tashkeel(todo, { m -> LogStore.add("✍ " + m) }) } catch (e: Throwable) {
            LogStore.err("Dub:tashkeel", e); false
        }
        LogStore.add("🎙 دبلجة: تشكيل " + todo.size + " جملة · " + (if (ok) "تم" else "اتخطى (النص زي ما هو)") + " · " + (System.currentTimeMillis() - t) + "م.ث")
    }

    private fun stageTts() {
        val engine = tts ?: return
        if (!engine.open()) {
            LogStore.add("🎙 دبلجة: ✗ محرك الصوت مش جاهز — " + engine.lastError.take(160))
            main.post { Notice.show(act, "الصوت مش جاهز: " + engine.lastError.take(80), 4500L) }
            return
        }
        val total = segs.size
        var n = 0
        for (s in segs) {
            if (cancel || !on) return
            n++
            if (s.spoken.isBlank()) { s.status = DubSegStatus.FAILED; s.error = "مفيش نص"; failCount++; continue }
            speakTo(s)
            if (n % 5 == 0) main.post { Notice.show(act, "🎙 دبلجة " + n + "/" + total, 900L) }
        }
    }

    /** توليد صوت مقطع واحد + قياس مدته + ضبط السرعة لو أطول من نافذته */
    private fun speakTo(s: DubSeg) {
        val engine = tts ?: return
        val d = dir ?: return
        val sp = speakers[s.speakerId] ?: DubSpeaker(s.speakerId ?: "main", voiceIndex = 0)
        val f = File(d, s.id + ".wav")
        if (f.isFile && f.length() > 1024L && s.generatedAudioId == null) {
            val (rate, _c, ms) = DubWav.info(f)
            if (ms > 0) {
                s.generatedAudioId = f.absolutePath; s.audioDurMs = ms; s.playbackRate = 1f; s.status = DubSegStatus.READY
                readyCount++; markDone(s); return
            }
        }
        var speed = 1f
        var asset = try { engine.synth(s.spoken, sp, speed, f) } catch (e: Throwable) { LogStore.err("Dub:tts", e); null }
        if (asset == null) {
            s.status = DubSegStatus.FAILED; s.error = engine.lastError.take(120); failCount++
            return
        }
        // مدة أطول من نافذة الجملة: نرفع السرعة في حدود الجودة قبل ما نمد النافذة (القسم ٥)
        val win = s.windowMs
        if (asset.durationMs > win + 120 && win > 400) {
            val need = (asset.durationMs.toFloat() / win).coerceIn(1.05f, 1.45f)
            val f2 = File(d, s.id + "-f.wav")
            val fast = try { engine.synth(s.spoken, sp, need, f2) } catch (_: Throwable) { null }
            if (fast != null && fast.durationMs < asset.durationMs) {
                asset = fast; speed = need
                try { f.delete() } catch (_: Throwable) {}
                try { f2.renameTo(f) } catch (_: Throwable) {}
                asset = DubAsset(asset.segmentId, f.absolutePath, asset.durationMs, asset.sampleRate, asset.speakerId, asset.providerId, asset.modelId)
            } else try { f2.delete() } catch (_: Throwable) {}
        }
        s.generatedAudioId = asset.localPath
        s.audioDurMs = asset.durationMs
        s.playbackRate = speed
        s.status = DubSegStatus.READY
        readyCount++
        markDone(s)
        if (firstAudioAt == 0L) {
            firstAudioAt = System.currentTimeMillis()
            LogStore.add("🎙 دبلجة: أول جملة صوت بعد " + ((firstAudioAt - startedAt) / 1000.0).toString().take(5) + "ث من البداية")
        }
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
        if (!p.isPlaying) {
            if (voices.isNotEmpty()) { stopVoices(); spoken.clear() }
            try { sepBed?.pause() } catch (_: Throwable) {}
            restoreVolume(p)
            lastPos = -1L
            return
        }
        val pos = p.currentPosition
        if (lastPos >= 0 && kotlin.math.abs(pos - lastPos) > 1200) {
            // قفزة في الفيديو (seek): ممنوع يفضل صوت قديم
            stopVoices()
            spoken.clear()
        }
        lastPos = pos
        var speaking = false
        for (s in segs) {
            if (s.status != DubSegStatus.READY) continue
            val path = s.generatedAudioId ?: continue
            val end = s.startMs + maxOf(s.windowMs, s.audioDurMs)
            if (pos < s.startMs || pos >= end) continue
            if (spoken.contains(s.id)) { if (voices.any { it.segId == s.id }) speaking = true; continue }
            if (voices.size >= 3) continue
            if (startVoice(s, path)) { spoken.add(s.id); speaking = true }
        }
        // مشغّل انتهى من غير ما نلمسه؟ نشيله
        val it = voices.iterator()
        while (it.hasNext()) {
            val v = it.next()
            val alive = try { v.mp.isPlaying } catch (_: Throwable) { false }
            if (!alive) { try { v.mp.release() } catch (_: Throwable) {}; it.remove() } else speaking = true
        }
        // (v2163) فصل حقيقي: الخلفية بتشتغل لوحدها وصوت الفيديو الأصلي بيتكتم — مش خفض
        if (sepOk) {
            val bed = ensureBed(pos)
            if (bed != null) { try { p.volume = 0f } catch (_: Throwable) {} }
            else { if (speaking) duck(p) else restoreVolume(p) }
        } else if (speaking) duck(p) else restoreVolume(p)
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
        if (DubSet.sep() != DubSet.SEP_MODEL) { sepNote = "خفض بس"; sepOk = false; DubSet.setSepState(vkey, ""); return }
        val d = dir ?: return
        val path = try { srcPath() } catch (_: Throwable) { "" }
        if (path.isBlank()) { sepNote = "مفيش مسار للفيديو"; DubSet.setSepState(vkey, "fail"); LogStore.add("🎙 دبلجة: فصل الصوت متاح بس مفيش مسار للفيديو — خفض بس"); return }
        val p = DubSep(act)
        if (!p.ready()) {
            sepNote = p.whyNot(); DubSet.setSepState(vkey, "fail")
            LogStore.add("🎙 دبلجة: فصل الصوت مش جاهز (" + p.whyNot() + ") — خفض بس")
            return
        }
        Thread {
            val ok = try { p.separate(path, d, { m -> LogStore.add("🎚 " + m) }) } catch (e: Throwable) { LogStore.err("Dub:sep", e); false }
            sepOk = ok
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
        if (from == into || from.isBlank() || into.isBlank()) return
        val keep = speakers[into] ?: speakers[from] ?: return
        val moved = ArrayList<DubSeg>()
        for (s in segs) if (s.speakerId == from) { s.speakerId = into; s.generatedAudioId = null; s.audioDurMs = 0L; s.status = DubSegStatus.PENDING; moved.add(s) }
        speakers.remove(from)
        speakers[into] = keep
        try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
        LogStore.add("🎙 دبلجة: دمج «" + from + "» في «" + into + "» · " + moved.size + " جملة · الصوت " + keep.voiceIndex)
        regenSegs(moved)
    }

    /** فصل جمل من شخصية لشخصية جديدة بصوت ثابت جديد */
    fun splitSpeaker(from: String, segIds: List<String>): String {
        if (segIds.isEmpty()) return ""
        val base = (from.ifBlank { "main" }) + "-b"
        var id = base
        var n = 2
        while (speakers.containsKey(id)) { id = base + n; n++ }
        val used = HashSet<Int>()
        for ((_, sp) in speakers) if (sp.voiceIndex in 0..7) used.add(sp.voiceIndex)
        val pick = assignVoice(used, false)
        speakers[id] = DubSpeaker(id = id, voiceIndex = pick, voiceId = DubArabic.VOICES.getOrNull(pick)?.first, rate = 1f)
        val moved = ArrayList<DubSeg>()
        for (s in segs) if (segIds.contains(s.id)) { s.speakerId = id; s.generatedAudioId = null; s.audioDurMs = 0L; s.status = DubSegStatus.PENDING; moved.add(s) }
        try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
        LogStore.add("🎙 دبلجة: فصل " + moved.size + " جملة من «" + from + "» لشخصية «" + id + "» بصوت " + pick)
        regenSegs(moved)
        return id
    }

    /** إعادة توليد الجمل المتأثرة بس — الباقي بيفضل زي ما هو */
    private fun regenSegs(list: List<DubSeg>) {
        if (!on || list.isEmpty()) return
        Thread {
            for (s in list) { if (cancel || !on) return@Thread; try { speakTo(s) } catch (e: Throwable) { LogStore.err("Dub:regen", e) } }
            try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
        }.apply { isDaemon = true; name = "dub-regen" }.start()
    }

    private fun startVoice(s: DubSeg, path: String): Boolean {
        return try {
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.prepare()
            mp.setVolume(s.gain, s.gain)
            mp.setOnCompletionListener { m -> try { m.release() } catch (_: Throwable) {} }
            mp.start()
            voices.add(Voice(s.id, mp))
            true
        } catch (e: Throwable) {
            spoken.add(s.id)   // ممنوع نحاول تاني كل ٨٠ مللي — مقطع واحد بايظ مايقفلش الخط
            LogStore.add("🎙 دبلجة: ✗ تشغيل مقطع فشل — " + (e.message ?: "").take(90))
            false
        }
    }

    private fun stopVoices() {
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
    fun speakerList(): List<DubSpeaker> = speakers.values.toList()

    fun setVoice(speakerId: String, voiceIndex: Int) {
        val sp = speakers[speakerId] ?: return
        sp.voiceIndex = voiceIndex.coerceIn(0, 7)
        sp.voiceId = DubArabic.VOICES.getOrNull(sp.voiceIndex)?.first
        try { DubSet.saveSpeakers(vkey, speakers.values) } catch (_: Throwable) {}
        LogStore.add("🎙 دبلجة: صوت «" + speakerId + "» ← " + sp.voiceIndex + " (" + (sp.voiceId ?: "") + ")")
        if (!on) return
        for (s in segs) if (s.speakerId == speakerId) { s.generatedAudioId = null; s.audioDurMs = 0L; s.status = DubSegStatus.PENDING }
        synchronized(lock) { doneMarks.clear() }
        readyCount = 0; failCount = 0
        cancel = false
        work = Thread { runPipeline() }.apply { isDaemon = true; name = "dub-pipeline" }
        work?.start()
    }
}
