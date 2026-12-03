package com.tttt.subtitler

/**
 * (v1532) ⚡ محرك Groq: تفريغ Whisper السحابي + ترجمة gpt-oss. مستقل بالكامل: مفاتيحه e.groq.keys وموديلاته e.groq.model / e.groq.chat_model
 * وطول مقطعه e.groq.batch وملف تقدمه الخاص. (v1567) مرحلتين بمفاتيح منفصلة: e.groq.tkeys للترجمة (لو فاضية بترجع لمفاتيح التفريغ) — حدود الاستهلاك المجانية بتتقسّم. مفيش رجوع صامت لأي محرك تاني: أي فشل بيظهر في اللوج بوسم [groq]. ما اتجرّبش على جهاز.
 */
object GroqPlug : EnginePlug {
    override val id = "groq"
    override val nameAr = "جروك"
    override val icon = "⚡"
    override val color: Int get() = 0xFFF57C00.toInt()
    override val modeWav = "q_wav"
    override val modeAac = "q_aac"
    override val modeTxOnly = "q_only"
    override val caps = EngineCaps(dialect = true, tone = true, translates = true, transcribeOnly = true, json = true)
    override val speedPresets = emptyList<SpeedPreset>()
    val cfg: EngineCfg = EngineCfg("groq")
    val kit = KitKeys(cfg)
    val tkit = KitKeys(cfg, "tkeys")   // (v1567) مفاتيح الترجمة المنفصلة (مرحلة ٢) — فاضية = نفس مفاتيح التفريغ
    override val keys: EngineKeys = kit
    override val keyHint: String get() = "gsk_… مفتاح Groq (مجاني من console.groq.com)"
    override val netHost: String get() = "api.groq.com"
    override fun modelName(): String = cfg.str("model", GroqApi.ASR_MODEL).trim().ifEmpty { GroqApi.ASR_MODEL }
    override val modelDefault: String get() = GroqApi.ASR_MODEL
    override fun modelNote(): String = "🧠 تفريغ: " + modelName() + " · ترجمة: " + cfg.str("chat_model", GroqApi.CHAT_MODEL).ifBlank { GroqApi.CHAT_MODEL }
    override fun keysReady(): Boolean = kit.count() > 0
    override fun engineLabel(c: Conf): String = "جروك " + modelName().removePrefix("whisper-").take(18)
    override val syncKeyFields = mapOf("groq_keys" to "e.groq.keys", "groq_tkeys" to "e.groq.tkeys", "groq_model" to "e.groq.model", "groq_chat_model" to "e.groq.chat_model")
    override val choices = listOf(
        EngineChoice("batch", "⏱ طول المقطع", "كل مقطع بيتبعت لجروك مرة واحدة", "المقطع الأطول = طلبات أقل وحصة أوفى (فوق الدقيقة: AAC 32kbps عشان حد ٢٥MB) لكن الترجمة بتبان أبطأ", 1,
            listOf("٣٠ ثانية", "٦٠ ثانية", "دقيقتين", "٥ دقايق", "١٠ دقايق"), listOf("٣٠ث", "٦٠ث", "٢د", "٥د", "١٠د"),
            listOf("⏱ مقطع جروك: ٣٠ ثانية", "⏱ مقطع جروك: ٦٠ ثانية", "⏱ مقطع جروك: دقيقتين", "⏱ مقطع جروك: ٥ دقايق", "⏱ مقطع جروك: ١٠ دقايق")),
        // (v1587 — أفكار علي ٢:٣٣م بند ٧) المترجم اختيار: gpt-oss (الافتراضي الحالي من v1532) أو جوجل المجاني من غير حصة
        EngineChoice("translator", "🌍 المترجم", "بيترجم النص المفرّغ للعربي", "gpt-oss أدق لكن بيحرق من حصة جروك · جوجل مجاني من غير حصة (جودة أقل)", 0,
            listOf("gpt-oss (من حصة جروك)", "جوجل المجاني"), listOf("gpt-oss", "جوجل"),
            listOf("🌍 المترجم: gpt-oss (من حصة جروك)", "🌍 المترجم: جوجل المجاني")))
    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi = GroqSettings(act, ui, th)   // (v1549) قسم مخصوص: منتقي موديلات بدل النص الحر
    override val hasModelChoice: Boolean get() = true   // (v1549) منتقي موديل التفريغ من قايمة جروك (زرار 🔄 «دوّر على موديل» في شيت المشغّل)
    override fun modelIds(): List<String> = GroqApi.ASR_MODELS
    override fun listModels(key: String): List<ModelRow> = GroqApi.listModels(key).filter { it.contains("whis" + "per", ignoreCase = true) }.map { ModelRow(it, "") }
    override fun currentModel(): String = cfg.str("model", GroqApi.ASR_MODEL)
    override fun setModel(id: String) { cfg.put("model", id) }
    override fun needKey(act: android.app.Activity, onSaved: () -> Unit): Boolean {
        if (keysReady()) return false
        KitKeyAsk.ask(act, this, kit, "محرك جروك محتاج مفتاح Groq (مجاني من console.groq.com ← API Keys).", onSaved); return true
    }
    override fun ensureKeys(act: android.app.Activity, onDone: () -> Unit) { if (!needKey(act, onDone)) onDone() }
    override fun keyGuide(act: android.app.Activity, onKey: (String) -> Unit) { KitKeyAsk.ask(act, this, kit, "الصق مفتاح Groq (gsk_…).") { onKey(kit.list().lastOrNull() ?: "") } }
    override val llm: EngineLlm = object : EngineLlm {
        override fun keys(wide: Boolean): List<String> = tkit.list().ifEmpty { kit.list() }   // (v1567) شات/ترجمة على مفاتيح الترجمة لو موجودة
        override fun call(key: String, r: LlmReq): LlmRes {
            if (r.audio != null || r.image != null) throw LlmErr(0, "جروك مابيقبلش صوت/صورة هنا")
            try { return LlmRes(GroqApi.chat(key, cfg.str("chat_model", GroqApi.CHAT_MODEL).ifBlank { GroqApi.CHAT_MODEL }, r.prompt, r.system, r.maxTokens, r.temp, r.json)) }
            catch (e: FatalEngineErr) { throw LlmErr(401, e.message ?: "") }
            catch (e: java.io.IOException) { throw LlmErr(0, e.message ?: "") }
        }
    }
    /** هجرة مرة واحدة (idempotent): مفاتيح جروك القديمة العامة ← مساحة المحرك e.groq.*. المفتاح القديم بيفضل زي ما هو (مابنمسحش حاجة) */
    override fun attach() {
        try {
            val p = Cfg.p
            fun mv(old: String, nw: String) { val v = p.getString(old, "") ?: ""; if (v.isNotBlank() && (p.getString(nw, "") ?: "").isBlank()) p.edit().putString(nw, v.trim()).apply() }
            mv("groq_key", "e.groq.keys"); mv("groq_model", "e.groq.model"); mv("groq_chat_model", "e.groq.chat_model")
            // (v1556) مرة واحدة: موديل التفريغ المحفوظ turbo ← large-v3 الكامل (turbo ماكانش بيفرّغ). لو المستخدم رجّعه turbo بعد كده بإيده مابيتغيّرش تاني
            if (!p.getBoolean("mig_groq_asr_v3_v1556", false)) {
                val e = p.edit().putBoolean("mig_groq_asr_v3_v1556", true)
                if ((p.getString("e.groq.model", "") ?: "").trim() == "whisper-large-v3-turbo") e.putString("e.groq.model", GroqApi.ASR_MODEL)
                e.apply()
            }
        } catch (t: Throwable) { LogStore.err("Groq:attach", t) }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = GroqEngine(a.conf, a.openSource, a.store, a.host)
}

class GroqEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "groq") {
    private val cfg = GroqPlug.cfg
    private val kit = GroqPlug.kit
    private val tkit = GroqPlug.tkit
    @Volatile private var aacBad = false
    @Volatile private var lastTail = ""   // (v1587 — بند ٦) آخر جملتين — برومبت سياق للمقطع الجاي
    override fun chunkSec(): Int = when (cfg.int("batch", 1)) { 0 -> 30; 2 -> 120; 3 -> 300; 4 -> 600; else -> 60 }   // (v1587) خيارات الباتشات الطويلة
    override fun notReady(): String? = if (kit.count() == 0) "محرك جروك: مفيش مفتاح — حطّه من إعدادات المحرك" else null

    private fun <T> withKeys(pool: KitKeys, op: (String) -> T): T {
        val n = pool.count().coerceAtLeast(1)
        var last: Exception? = null
        for (k in 0 until n) {
            val key = pool.next() ?: throw FatalEngineErr("محرك جروك: مفيش مفتاح")
            try { return op(key) }
            catch (e: GroqBadRequest) { throw e }
            catch (e: FatalEngineErr) { last = e; host.log("⚠ مفتاح جروك مرفوض — بجرّب اللي بعده") }
            catch (e: java.io.IOException) { last = e; host.log("⚠ جروك فشل بمفتاح (" + (e.message ?: "").take(60) + ") — بجرّب اللي بعده") }
        }
        throw last ?: java.io.IOException("جروك فشل")
    }

    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val model = GroqPlug.modelName()
        val isWav = wav.size > 4 && wav[0] == 'R'.code.toByte() && wav[1] == 'I'.code.toByte() && wav[2] == 'F'.code.toByte() && wav[3] == 'F'.code.toByte()
        val pk0 = if (isWav && !aacBad) try { AudioEnc.packM4a(wav, if (durSec > 65) 32000 else 0) ?: AudioEnc.pack(wav).takeIf { !it.mime.endsWith("wav") }?.let { AudioEnc.Packed(AudioEnc.toM4a(it.bytes) ?: return@let null, "audio/mp4", it.srcSize) } } catch (_: Throwable) { null } else null   // (v1582) ترميز m4a مباشر أولًا — (v1587) 32kbps فوق الدقيقة (حد ٢٥MB)
        val m4 = pk0?.bytes
        // (v1587 — بند ٦) برومبت السياق: آخر جملتين من المقطع اللي فات
        val prompt = listOf(if (lang == "ar") GroqApi.AR_PROMPT else "", lastTail).filter { it.isNotBlank() }.joinToString(" ").take(400)
        val (dl, raw) = withKeys(kit) { key ->
            if (m4 != null) {
                try { GroqApi.transcribe(key, model, lang, "chunk.m4a", "audio/mp4", m4, prompt, log) }
                catch (e: GroqBadRequest) { aacBad = true; log("⚠ جروك رفض m4a (" + (e.message ?: "").take(200) + ") — رجعت لـ WAV للجلسة دي"); GroqApi.transcribe(key, model, lang, "chunk.wav", "audio/wav", wav, prompt, log) }
            } else GroqApi.transcribe(key, model, lang, if (isWav) "chunk.wav" else "chunk.m4a", if (isWav) "audio/wav" else "audio/mp4", wav, prompt, log)
        }
        log("⚡ جروك (" + model + "): " + raw.size + " مقطع" + (if (dl.isNotEmpty()) " · اللغة: " + dl else ""))
        // (v1587 — بند ٦) فلتر التكرار المنفجر: نفس الجملة ٥+ مرات = انهيار — بيسيب أول واحدة بس
        val counts = HashMap<String, Int>()
        for (g in raw) { val tn0 = g.third.trim().lowercase().replace(Regex("[\\p{P}\\p{S}\\s]+"), " ").trim(); if (tn0.isNotEmpty()) counts[tn0] = (counts[tn0] ?: 0) + 1 }
        val exploded = counts.filterValues { it >= 5 }.keys
        if (exploded.isNotEmpty()) log("🧹 تكرار منفجر اتشال (" + exploded.size + " جملة اتكررت ٥+ مرات) — فاضت أول نسخة بس")
        val seenExploded = HashSet<String>()
        var lastKept = ""
        val out = ArrayList<Seg>()
        for (g in raw) {
            val t = g.third.trim()
            if (AsrClean.isHallucination(t)) { log("🧹 هلوسة اتشالت: " + t.take(40)); continue }
            val tn = t.lowercase().replace(Regex("[\\p{P}\\p{S}\\s]+"), " ").trim()
            // (v1547) انهيار الموديل على الموسيقى/الصمت: مقطع طويل (10+ث) بـ 3 كلمات أو أقل = هلوسة شبه مؤكدة — بيتشال بدل ما يطلع سطر وحيد لكل دقيقة
            val span = g.second - g.first
            if (span >= 10.0 && tn.isNotEmpty() && tn.split(' ').filter { it.isNotEmpty() }.size <= 3) { log("🧹 مقطع مشتبه اتشال (" + span.toInt() + "ث · كلمات قليلة): " + t.take(40)); continue }
            if (tn.isNotEmpty() && tn == lastKept) continue
            if (tn.isNotEmpty()) lastKept = tn
            if (exploded.contains(tn) && !seenExploded.add(tn)) continue   // (v1587) أول نسخة بس من المتكرر المنفجر
            if (t.isEmpty() || (t.startsWith("[") && t.endsWith("]")) || (t.startsWith("(") && t.endsWith(")"))) continue
            out.add(Seg(g.first, g.second, t))
        }
        if (out.isEmpty()) log("🔇 مفيش كلام واضح في المقطع ده (غالبًا موسيقى أو صمت) — اتخطّى")   // (v1548) بدل الصفر الصامت
        lastTail = out.takeLast(2).joinToString(". ") { it.text }.take(220)   // (v1587 — بند ٦) ذيل السياق للمقطع الجاي
        return GroqApi.isoOf(dl) to out
    }

    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> {
        if (cfg.int("translator", 0) == 1) {   // (v1587 — بند ٧) جوجل المجاني من غير حصة جروك
            log("🌍 ترجمة جوجل المجانية (فصحى): " + texts.size + " جملة")
            return GFreeTr.translate(texts, "ar", srcLang.ifBlank { "auto" })
        }
        val d = dialect.ifBlank { try { TrWizard.dialectWanted() } catch (_: Throwable) { "" } }
        val cm = cfg.str("chat_model", GroqApi.CHAT_MODEL).trim()
        val tpool = if (tkit.count() > 0) tkit else kit   // (v1567) مرحلة الترجمة على مفاتيحها لو متحطّت
        if (tpool === tkit) log("🔑 الترجمة شغّالة بمفاتيح الترجمة المنفصلة (" + tkit.count() + ")")
        val out = ArrayList<String?>()
        for (part in texts.chunked(40)) out.addAll(withKeys(tpool) { key -> GroqApi.translate(key, cm, part, srcLang, d, log) })
        return out
    }
}


/** (v1549) قسم إعدادات جروك: مفاتيح + شيبس اختيار لموديل التفريغ والترجمة + خانة نص حر متقدمة لكل واحد */
class GroqSettings(act: android.app.Activity, ui: Ui, th: Theme) : EngineSettingsUi {
    private val cfg = GroqPlug.cfg
    private val keysIn = ui.input("مفاتيح التفريغ Groq (مفتاح في كل سطر)", cfg.str("keys", ""), 3)
    private val tkeysIn = ui.input("مفاتيح الترجمة (اختياري — مفتاح في كل سطر؛ سيبها فاضية هتستخدم مفاتيح التفريغ)", cfg.str("tkeys", ""), 2)
    private val modelIn = ui.input("اسم موديل تفريغ يدوي (متقدم)", cfg.str("model", GroqApi.ASR_MODEL), 1)
    private val chatIn = ui.input("اسم موديل ترجمة يدوي (متقدم)", cfg.str("chat_model", GroqApi.CHAT_MODEL), 1)
    // (v1550) ما يتحفظش إلا اللي المستخدم لمّسه فعلًا — حماية من مسح المفاتيح بحفظ تلقائي وحقول قديمة
    private val dirtyF = HashSet<android.widget.EditText>()
    private var loadingF = false
    private fun trackF(et: android.widget.EditText) { et.addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(s: android.text.Editable?) { if (!loadingF) dirtyF.add(et) }; override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {} }) }
    init { trackF(keysIn); trackF(tkeysIn); trackF(modelIn); trackF(chatIn) }
    override val modelSection: android.view.View = ui.section("⚡ جروك — الموديلات", false,
        ui.text("اختار من القايمة أو اكتب اسم موديل يدوي في الخانة المتقدمة. زرار «🔄 دوّر على موديل» في شيت الترجمة على المشغّل بيجيب القايمة الكاملة من حسابك.", 12f, th.muted, false),
        ui.text("موديل التفريغ (صوت ← نص):", 13f, th.text, true),
        ui.chips(GroqApi.ASR_MODELS, { modelIn.text.toString() }) { n -> modelIn.setText(n) }, modelIn,
        ui.text("موديل الترجمة (نص ← نص):", 13f, th.text, true),
        ui.chips(GroqApi.CHAT_MODELS, { chatIn.text.toString() }) { n -> chatIn.setText(n) }, chatIn)
    override val keyTabViews: List<android.view.View> = listOf(ui.section("⚡ جروك", false,
        ui.text("تفريغ سحابي سريع + ترجمة على Groq. محتاج مفتاح (مجاني من console.groq.com ← API Keys). بيشتغل لوحده من غير أي محرك تاني.", 12f, th.muted, false), keysIn,
        ui.text("مرحلتين: التفريغ بيحرق من حد مفاتيحه والترجمة من حد مفاتيحها — حط مفاتيح تانية للترجمة عشان توسّع الكوتا المجانية. وللترجمة الأرخص اختار موديل زي llama-3.1-8b-instant من تاب الموديلات.", 12f, th.muted, false), tkeysIn))
    override fun save(e: android.content.SharedPreferences.Editor) {
        if (dirtyF.contains(keysIn)) e.putString(cfg.key("keys"), keysIn.text.toString().trim())
        if (dirtyF.contains(tkeysIn)) e.putString(cfg.key("tkeys"), tkeysIn.text.toString().trim())
        if (dirtyF.contains(modelIn)) e.putString(cfg.key("model"), modelIn.text.toString().trim().ifBlank { GroqApi.ASR_MODEL })
        if (dirtyF.contains(chatIn)) e.putString(cfg.key("chat_model"), chatIn.text.toString().trim().ifBlank { GroqApi.CHAT_MODEL })
    }
    override fun refresh() {}
    override fun reload() { loadingF = true; keysIn.setText(cfg.str("keys", "")); tkeysIn.setText(cfg.str("tkeys", "")); modelIn.setText(cfg.str("model", GroqApi.ASR_MODEL)); chatIn.setText(cfg.str("chat_model", GroqApi.CHAT_MODEL)); loadingF = false; dirtyF.clear() }
}
