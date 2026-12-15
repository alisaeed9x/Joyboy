package com.tttt.subtitler

/**
 * (v1904) 🎙 محرك G-Trans: تفريغ بموديل التفريغ المخصوص (صوت ← جمل بتوقيتها ومتكلميها) + ترجمة بسياق كل اللي فات.
 * مستقل بالكامل: مفاتيحه e.gtrans.keys (تفريغ) وe.gtrans.tkeys (ترجمة، اختياري) وموديلاته e.gtrans.model / e.gtrans.tr_model.
 * توزيع المفاتيح: كل مفتاح بياخد مقطع تفريغ لوحده (بالتوازي)، ومفتاح واحد للترجمة (آخر مفتاح لو مفيش مفاتيح ترجمة منفصلة).
 * مفيش رجوع صامت لأي محرك تاني: أي فشل بيظهر في اللوج بوسم [gtrans]. ما اتجرّبش على جهاز.
 */
object GtransPlug : EnginePlug {
    override val id = "gtrans"
    override val nameAr = "جي ترانس"
    override val icon = "🎙"
    override val color: Int get() = 0xFF5C7CFA.toInt()
    override val modeWav = "gt_wav"
    override val modeAac = "gt_aac"
    override val modeTxOnly = "gt_only"
    override val caps = EngineCaps(dialect = true, tone = true, translates = true, transcribeOnly = true, audioIn = true, json = true)   // (v1909) audioIn: من غيرها شيت «الصوت» كان بيخبّي المحرك (TrState.isAudioEngine)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("gtrans")
    val kit = KitKeys(cfg)
    val tkit = KitKeys(cfg, "tkeys")   // مفاتيح الترجمة المنفصلة — فاضية = آخر مفتاح من مفاتيح التفريغ
    override val keys: EngineKeys = kit
    override val keyHint: String get() = "AIza… مفتاح (مجاني من aistudio.google.com)"
    override val keysHintTr: String get() = "كل مفتاح بياخد مقطع تفريغ، وآخر مفتاح (أو مفاتيح الترجمة المنفصلة) بيترجم"
    override val netHost: String get() = "generativelanguage.googleapis.com"
    /** (v2029) خزنة المفاتيح: مفاتيح جي ترانس تتخزن وتترجع زي مفاتيح جيميناي بالظبط — قبل كده ما كانتش في خريطة الخزنة فكانت بتضيع مع مسح بيانات التطبيق */
    override val syncKeyFields = mapOf("gtrans_keys" to "e.gtrans.keys", "gtrans_tkeys" to "e.gtrans.tkeys")
    override fun modelName(): String = cfg.str("model", GtransApi.ASR_MODEL).trim().ifEmpty { GtransApi.ASR_MODEL }
    override val modelDefault: String get() = GtransApi.ASR_MODEL
    override fun modelNote(): String = "🧠 تفريغ: " + modelName() + " · ترجمة: " + cfg.str("tr_model", GtransApi.TR_MODEL).ifBlank { GtransApi.TR_MODEL }
    override fun keysReady(): Boolean = kit.count() > 0
    override fun engineLabel(c: Conf): String = "جي ترانس"

    /** مفاتيح التفريغ: كلهم لو فيه مفاتيح ترجمة منفصلة أو مفتاح واحد بس، وإلا كلهم ما عدا آخر واحد */
    fun txKeys(): List<String> { val a = kit.list(); return if (tkit.count() > 0 || a.size < 2) a else a.dropLast(1) }
    /** مفاتيح الترجمة: المنفصلة لو موجودة، وإلا آخر مفتاح (أو الوحيد) */
    fun trKeys(): List<String> { val t = tkit.list(); if (t.isNotEmpty()) return t; val a = kit.list(); return if (a.size >= 2) listOf(a.last()) else a }

    override val choices = listOf(
        EngineChoice("batch", "⏱ طول المقطع", "كل مقطع بيتبعت للتفريغ مرة واحدة (الحد الأقصى للطلب ٣٠ دقيقة)", "المقطع الأطول = طلبات أقل لكن بياخد رام أكتر وأول ترجمة بتتأخر. ٢٢ دقيقة ونص = ٧٥٪ من الحد", 3,
            listOf("٥ دقايق", "١٠ دقايق", "١٥ دقيقة", "٢٢ دقيقة ونص"), listOf("٥د", "١٠د", "١٥د", "٢٢د"),
            listOf("⏱ مقطع جي ترانس: ٥ دقايق", "⏱ مقطع جي ترانس: ١٠ دقايق", "⏱ مقطع جي ترانس: ١٥ دقيقة", "⏱ مقطع جي ترانس: ٢٢ دقيقة ونص")),
        EngineChoice("speakers", "🗣 المتكلمين", "تمييز المتكلمين: بيقطع الجملة عند تغيّر المتكلم", "بيشتغل مع التوقيت بالكلمة. الدقة بتقل لما يبقوا أكتر من ٣ متكلمين", 0,
            listOf("شغّال", "مقفول"), listOf("شغّال", "مقفول"), listOf("🗣 المتكلمين: شغّال", "🗣 المتكلمين: مقفول")),
        EngineChoice("context", "🧩 سياق الترجمة", "كل مرة بيتبعت للمترجم اللي اتفرّغ قبل كده عشان الأسماء والضمائر", "الكل من الأول أدق لكنه بيستهلك توكنز أكتر مع طول الفيديو · آخر ٥٠٠ جملة أخف · من غير سياق أرخص", 0,
            listOf("كل اللي فات من الأول", "آخر ٥٠٠ جملة", "من غير سياق"), listOf("الكل", "٥٠٠", "بدون"),
            listOf("🧩 السياق: كل اللي فات", "🧩 السياق: آخر ٥٠٠ جملة", "🧩 السياق: من غير سياق"), needsTranslate = true))
    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi = GtransSettings(act, ui, th)
    override fun needKey(act: android.app.Activity, onSaved: () -> Unit): Boolean {
        if (keysReady()) return false
        KitKeyAsk.ask(act, this, kit, "محرك جي ترانس محتاج مفتاح (مجاني من aistudio.google.com). حط أكتر من مفتاح من إعدادات المحرك: كل مفتاح بياخد مقطع، وآخر مفتاح بيترجم.", onSaved); return true
    }
    override fun ensureKeys(act: android.app.Activity, onDone: () -> Unit) { if (!needKey(act, onDone)) onDone() }
    override fun keyGuide(act: android.app.Activity, onKey: (String) -> Unit) { KitKeyAsk.ask(act, this, kit, "الصق المفتاح (AIza…).") { onKey(kit.list().lastOrNull() ?: "") } }
    override fun createSession(a: EngineSessionArgs): EngineBackend = GtransEngine(a.conf, a.openSource, a.store, a.host)
}

class GtransEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "gtrans") {
    private val cfg = GtransPlug.cfg
    private val openFn = openSource

    /** خانة نتيجة تفريغ مقطع واحد: بتتملي من خيط التفريغ (الأساسي أو المسبق) وبتتقرا من الحلقة */
    private class Slot { @Volatile var res: Pair<String, List<SimpleEngine.Seg>>? = null; @Volatile var err: Throwable? = null; val done = java.util.concurrent.CountDownLatch(1) }
    private val slots = java.util.concurrent.ConcurrentHashMap<Int, Slot>()
    private val extractLock = Any()
    @Volatile private var pre: AudioSource? = null
    @Volatile private var dead = false
    private val trRr = java.util.concurrent.atomic.AtomicInteger(0)
    /** سياق الترجمة: مقطع ← (جملة أصلية ← ترجمتها) بترتيب الدخول */
    private val hist = java.util.TreeMap<Int, LinkedHashMap<String, String?>>()

    override fun chunkSec(): Int = when (cfg.int("batch", 3)) { 0 -> 300; 1 -> 600; 2 -> 900; else -> 1350 }
    override fun audioTools(): Boolean = false   // الموديل بيرقّم ويفصل المتكلمين بنفسه — أدوات الصوت المحلية مابتتطبقش
    override fun notReady(): String? = if (GtransPlug.kit.count() == 0) "محرك جي ترانس: مفيش مفتاح — حطّه من إعدادات المحرك" else null
    override fun onClose() { dead = true; try { synchronized(extractLock) { pre?.close(); pre = null } } catch (_: Throwable) {} }

    override fun redoAll(keep: Boolean) { slots.clear(); synchronized(hist) { hist.clear() }; super.redoAll(keep) }
    override fun redoFrom(i: Int, keep: Boolean) { for (k in slots.keys.toList()) if (k >= i) slots.remove(k); synchronized(hist) { hist.tailMap(i, true).clear() }; super.redoFrom(i, keep) }
    override fun redoOnly(i: Int, keep: Boolean) { slots.remove(i); synchronized(hist) { hist.remove(i) }; super.redoOnly(i, keep) }

    private fun preSrc(): AudioSource { pre?.let { return it }; val s = openFn(); pre = s; return s }
    private fun total(): Int {
        val d = maxOf(host.playerDuration(), try { synchronized(extractLock) { preSrc().durationSec() } } catch (_: Throwable) { 0.0 })
        if (d <= 0) return 0
        return Math.ceil(d / chunkSec()).toInt()
    }

    /** كلمات ← جمل (Seg) مع تنضيف الهلوسة */
    private fun build(text: String, words: List<GtransApi.Word>, durSec: Double, log: (String) -> Unit): List<SimpleEngine.Seg> {
        val sents = if (words.isNotEmpty()) GtransApi.sentences(words) else GtransApi.sentencesFromText(text, durSec)
        if (words.isEmpty() && text.isNotBlank()) log("⚠ الرد جه من غير توقيت بالكلمة — التوقيت تقريبي")
        val spk = sents.map { it.spk }.filter { it.isNotEmpty() }.distinct().size
        log("🎙 جي ترانس: " + words.size + " كلمة ← " + sents.size + " جملة" + (if (spk > 1) " · " + spk + " متكلمين" else ""))
        val out = ArrayList<SimpleEngine.Seg>()
        for (s in sents) {
            val t = s.text.trim()
            if (t.isEmpty() || AsrClean.isHallucination(t)) continue
            if ((t.startsWith("[") && t.endsWith("]")) || (t.startsWith("(") && t.endsWith(")"))) continue
            out.add(SimpleEngine.Seg(s.start, s.end, t))
        }
        if (out.isEmpty()) log("🔇 مفيش كلام واضح في المقطع ده (غالبًا موسيقى أو صمت) — اتخطّى")
        return out
    }

    /** تفريغ مقطع واحد: wavIn جاهز (المقطع الأساسي) أو null = استخراج من مصدر الصوت (مقطع مسبق) */
    private fun work(i: Int, wavIn: ByteArray?, durIn: Double, lang: String, log: (String) -> Unit): Pair<String, List<SimpleEngine.Seg>> {
        if (dead) throw java.io.IOException("الجلسة اتقفلت")
        val wv: ByteArray; val dv: Double
        if (wavIn != null) { wv = wavIn; dv = durIn }
        else {
            val ch = chunkSec().toDouble()
            val w = synchronized(extractLock) { val s = preSrc(); val d = maxOf(host.playerDuration(), s.durationSec()); s.wav(i * ch, if (d > 0) minOf((i + 1) * ch, d) else (i + 1) * ch) }
            if (w == null || w.silent) return "" to emptyList()
            wv = w.bytes; dv = w.durSec
        }
        val packed = try { AudioEnc.packAac(wv) } catch (_: Throwable) { AudioEnc.Packed(wv, "audio/wav", wv.size) }   // (v1929) جي ترانس: صوت AAC دايمًا مش WAV كامل
        val keys = GtransPlug.txKeys()
        if (keys.isEmpty()) throw FatalEngineErr("محرك جي ترانس: مفيش مفتاح")
        val model = GtransPlug.modelName()
        val speakers = cfg.int("speakers", 0) == 0
        var last: Exception? = null
        for (a in keys.indices) {
            val key = keys[(i + a) % keys.size]
            var fname = ""
            try {
                log("🔑 مقطع " + (i + 1) + " ← مفتاح …" + key.takeLast(4))
                val up = GtransApi.upload(key, packed.mime, packed.bytes, log); fname = up.second
                val r = GtransApi.transcribe(key, model, up.first, packed.mime, lang, speakers, log)
                return "" to build(r.first, r.second, dv, log)
            }
            catch (e: GtransBadRequest) { throw e }
            catch (e: FatalEngineErr) { last = e; log("⚠ مفتاح مرفوض — بجرّب اللي بعده") }
            catch (e: java.io.IOException) { last = e; log("⚠ تفريغ مقطع " + (i + 1) + " فشل بمفتاح (" + (e.message ?: "").take(60) + ") — بجرّب اللي بعده") }
            finally { GtransApi.deleteFile(key, fname) }
        }
        throw last ?: java.io.IOException("التفريغ فشل")
    }

    private fun runInto(s: Slot, i: Int, wav: ByteArray?, dur: Double, lang: String, log: (String) -> Unit) {
        try { s.res = work(i, wav, dur, lang, log) } catch (t: Throwable) { s.err = t } finally { s.done.countDown() }
    }

    /** بيبدأ تفريغ المقاطع الجاية بالمفاتيح التانية (لحد ٣ مقاطع بالتوازي مع الحالي) */
    private fun launchAhead(i: Int, lang: String, log: (String) -> Unit) {
        val n = minOf(GtransPlug.txKeys().size, 3)
        if (n <= 1) return
        val tot = total()
        for (j in i + 1 until minOf(i + n, tot)) {
            val s = Slot()
            if (slots.putIfAbsent(j, s) != null) continue
            Thread { runInto(s, j, null, 0.0, lang, log) }.apply { isDaemon = true; name = "gtrans-pre-" + j }.start()
        }
    }

    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<SimpleEngine.Seg>> {
        val i = curChunk.coerceAtLeast(0)
        val mine = Slot()
        val ex = slots.putIfAbsent(i, mine)
        val slot: Slot
        if (ex == null) { slot = mine; launchAhead(i, lang, log); runInto(slot, i, wav, durSec, lang, log) }
        else { slot = ex; launchAhead(i, lang, log); if (!slot.done.await(25, java.util.concurrent.TimeUnit.MINUTES)) throw java.io.IOException("التفريغ اتأخر أكتر من ٢٥ دقيقة") }
        val e = slot.err
        if (e != null) { slots.remove(i, slot); throw e }
        val r = slot.res
        if (r == null) { slots.remove(i, slot); throw java.io.IOException("التفريغ ما رجّعش نتيجة") }
        return r
    }

    private fun <T> withKeys(keys: List<String>, op: (String) -> T): T {
        var last: Exception? = null
        for (k in keys.indices) {
            val key = keys[Math.floorMod(trRr.getAndIncrement(), keys.size)]
            try { return op(key) }
            catch (e: GtransBadRequest) { throw e }
            catch (e: FatalEngineErr) { last = e; host.log("⚠ مفتاح الترجمة مرفوض — بجرّب اللي بعده") }
            catch (e: java.io.IOException) { last = e; host.log("⚠ الترجمة فشلت بمفتاح (" + (e.message ?: "").take(60) + ") — بجرّب اللي بعده") }
        }
        throw last ?: java.io.IOException("الترجمة فشلت")
    }

    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        val d = dialect.ifBlank { try { TrWizard.dialectWanted() } catch (_: Throwable) { "" } }
        val model = cfg.str("tr_model", GtransApi.TR_MODEL).trim().ifEmpty { GtransApi.TR_MODEL }
        val keys = GtransPlug.trKeys()
        if (keys.isEmpty()) throw FatalEngineErr("محرك جي ترانس: مفيش مفتاح ترجمة")
        val i = curChunk.coerceAtLeast(0)
        val mode = cfg.int("context", 0)
        var base: List<Pair<String, String?>> = emptyList()
        if (mode != 2) {
            val all = ArrayList<Pair<String, String?>>()
            synchronized(hist) { for ((k, m) in hist) { if (k >= i) break; for ((o, t) in m) all.add(o to t) } }
            var c: List<Pair<String, String?>> = if (mode == 1) all.takeLast(500) else all
            var chars = c.sumOf { it.first.length + (it.second?.length ?: 0) }
            var drop = 0
            while (chars > 120_000 && drop < c.size) { chars -= c[drop].first.length + (c[drop].second?.length ?: 0); drop++ }
            if (drop > 0) c = c.drop(drop)
            base = c
        }
        if (base.isNotEmpty()) log("🧩 سياق الترجمة: " + base.size + " جملة من اللي فات")
        val out = arrayOfNulls<String>(texts.size)
        val local = ArrayList<Pair<String, String?>>()
        var idx = 0
        for (part in texts.chunked(120)) {
            val ctx = base + local
            val res = withKeys(keys) { key -> GtransApi.translate(key, model, ctx, part, srcLang, d, log) }
            for (k in part.indices) { out[idx + k] = res.getOrNull(k); local.add(part[k] to res.getOrNull(k)) }
            idx += part.size
        }
        synchronized(hist) { val m = hist.getOrPut(i) { LinkedHashMap() }; for (k in texts.indices) m[texts[k]] = out[k] }
        return out.toList()
    }
}

/** قسم إعدادات جي ترانس: مفاتيح التفريغ + مفاتيح الترجمة (اختياري) + اسم موديل التفريغ والترجمة يدوي */
class GtransSettings(act: android.app.Activity, ui: Ui, th: Theme) : EngineSettingsUi {
    private val cfg = GtransPlug.cfg
    private val keysIn = ui.input("مفاتيح جوجل (مفتاح في كل سطر) — كل مفتاح بياخد مقطع تفريغ، وآخر مفتاح بيترجم", cfg.str("keys", ""), 3)
    private val tkeysIn = ui.input("مفاتيح الترجمة (اختياري — لو اتحطت بتترجم بيها بدل آخر مفتاح فوق)", cfg.str("tkeys", ""), 2)
    private val modelIn = ui.input("اسم موديل التفريغ (متقدم)", cfg.str("model", GtransApi.ASR_MODEL), 1)
    private val trIn = ui.input("اسم موديل الترجمة (متقدم)", cfg.str("tr_model", GtransApi.TR_MODEL), 1)
    // ما يتحفظش إلا اللي المستخدم لمّسه فعلًا — حماية من مسح المفاتيح بحفظ تلقائي
    private val dirtyF = HashSet<android.widget.EditText>()
    private var loadingF = false
    private fun trackF(et: android.widget.EditText) { et.addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(s: android.text.Editable?) { if (!loadingF) dirtyF.add(et) }; override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {} }) }
    init { trackF(keysIn); trackF(tkeysIn); trackF(modelIn); trackF(trIn) }
    override val modelSection: android.view.View = ui.section("🎙 جي ترانس — الموديلات", false,
        ui.text("التفريغ بموديل التفريغ المخصوص من جوجل (جمل بتوقيتها وتمييز متكلمين)، والترجمة بموديل نص منفصل.", 12f, th.muted, false),
        ui.text("موديل التفريغ (صوت ← جمل):", 13f, th.text, true),
        ui.chips(GtransApi.ASR_MODELS, { modelIn.text.toString() }) { n -> modelIn.setText(n) }, modelIn,
        ui.text("موديل الترجمة (نص ← نص):", 13f, th.text, true),
        ui.chips(GtransApi.TR_MODELS, { trIn.text.toString() }) { n -> trIn.setText(n) }, trIn)
    override val keyTabViews: List<android.view.View> = listOf(ui.section("🎙 جي ترانس", false,
        ui.text("تفريغ بجمل وتوقيت ومتكلمين + ترجمة بسياق. المفاتيح مجانية من aistudio.google.com. على المجاني جوجل بتستخدم المحتوى لتحسين منتجاتها.", 12f, th.muted, false), keysIn,
        ui.text("التوزيع: كل مفتاح بياخد مقطع تفريغ بالتوازي، وآخر مفتاح بيترجم. لو حطيت مفاتيح ترجمة منفصلة تحت، كل المفاتيح فوق بتفرّغ وهي بتترجم. ملحوظة: حدود جوجل بتتحسب لكل مشروع مش لكل مفتاح، فالمفاتيح من مشاريع مختلفة هي اللي بتوسّع الكوتة.", 12f, th.muted, false), tkeysIn))
    override fun save(e: android.content.SharedPreferences.Editor) {
        if (dirtyF.contains(keysIn)) e.putString(cfg.key("keys"), keysIn.text.toString().trim())
        if (dirtyF.contains(tkeysIn)) e.putString(cfg.key("tkeys"), tkeysIn.text.toString().trim())
        if (dirtyF.contains(modelIn)) e.putString(cfg.key("model"), modelIn.text.toString().trim().ifBlank { GtransApi.ASR_MODEL })
        if (dirtyF.contains(trIn)) e.putString(cfg.key("tr_model"), trIn.text.toString().trim().ifBlank { GtransApi.TR_MODEL })
    }
    override fun refresh() {}
    override fun reload() { loadingF = true; keysIn.setText(cfg.str("keys", "")); tkeysIn.setText(cfg.str("tkeys", "")); modelIn.setText(cfg.str("model", GtransApi.ASR_MODEL)); trIn.setText(cfg.str("tr_model", GtransApi.TR_MODEL)); loadingF = false; dirtyF.clear() }
}
