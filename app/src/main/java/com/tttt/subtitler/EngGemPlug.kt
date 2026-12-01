package com.tttt.subtitler

/** (v1491) ☁ جيميناي: أول EnginePlug. معرّفاته وأوضاعه وبريستات سرعته هنا (كانت في EngineBlocks) */
object GemPlug : EnginePlug {
    override val id = "gemini"
    override val nameAr = "جيميناي"
    override val icon = "☁"
    override val modeWav = "g_wav"
    override val modeAac = "g_aac"
    override val modeTxOnly = "ai_only"
    override val caps = EngineCaps(dialect = true, tone = true, visual = true, translates = true, transcribeOnly = true, balanced = true, fileTranslate = true, audioIn = true, imageIn = true, search = true, json = true)
    override val llm: EngineLlm = GemLlm
    /** (v1515) R5: سياق المحرك — ترقيم طلبات اللوج وحالة الضغط وتعلّم الميزات الجانبية مملوكة لجيميناي نفسه، مش عامة على العملية */
    private val reqSeq = java.util.concurrent.atomic.AtomicInteger(0)
    fun nextReq(): Int = reqSeq.incrementAndGet()
    val overload = Overload()
    /** سياق محاولة الميزات الجانبية (LLM/بصري) — مستوى المحرك */
    val llmTuning = GemTuning()
    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi = GemSettings(act, ui, th)
    override fun balancedRun(conf: Conf, openSource: () -> AudioSource, eng: EngineBackend, host: Host, dialect: String): BalancedRun? = GemFastTr(conf, openSource, eng, host, dialect)
    override val keyHint: String get() = "AIza… مفتاح Gemini (مجاني من aistudio.google.com)"
    override val hasModelChoice: Boolean get() = true
    override fun listModels(key: String): List<ModelRow> =
        Api.listModels(key).filter { Models.KEEP.containsMatchIn(it.id) && !Models.JUNK.containsMatchIn(it.id) && !Models.JUNK.containsMatchIn(it.display) }
            .sortedWith(compareBy({ !it.id.startsWith(id) }, { it.id })).map { ModelRow(it.id, it.display) }
    override fun modelIds(): List<String> = Models.quota.keys.toList().distinct()
    override fun currentModel(): String = Cfg.str("model", Models.DEFAULT)
    override fun setModel(id: String) { Cfg.put("model", id) }
    override fun quotaText(model: String): String = "كوتة ${Quota.used(model)}/${Models.quotaOf(model)}"
    override fun applyKeyMode(n: Int): String { val m = KeyMode.SPLIT_A; Cfg.put("kmode", m.toString()); return KeyMode.name(m) }
    override fun keyModeIndex(): Int = KeyMode.clamp(Cfg.int("kmode", 3))
    override fun keyGuide(act: android.app.Activity, onKey: (String) -> Unit) = act.gemKeyGuide(onKey)
    override fun ensureKeysSoft(act: android.app.Activity, onDone: () -> Unit) = act.gemEnsureKeysSoft(onDone)
    override fun ensureKeys(act: android.app.Activity, onDone: () -> Unit) = act.gemEnsureKeys(onDone)
    override fun needKey(act: android.app.Activity, onSaved: () -> Unit): Boolean = act.gemNeedKey(onSaved)
    override fun overloaded(): Boolean = overload.active()
    override fun keysReady(): Boolean = TrWizard.hasKeys()
    override fun modelName(): String = Cfg.str("model", Models.DEFAULT).trim().ifEmpty { Models.DEFAULT }
    override val modelDefault: String get() = Models.DEFAULT
    override fun quotaRows(extra: Collection<String>): List<QuotaRow> =
        (listOf(modelName()) + extra).distinct().map { QuotaRow(it, Quota.used(it), Models.quotaOf(it)) }
    override val netHost: String get() = Api.base
    override fun engineLabel(c: Conf): String {
        val m = c.model.removePrefix("gemini-").removeSuffix("-latest")
        val pr = try { TrPresets.byId(Cfg.str("preset_last", ""))?.name } catch (_: Throwable) { null }
        return "جيميناي $m" + (if (pr != null) " · $pr" else "") + " · " + KeyMode.short(c.keyMode)
    }
    override val defaultKeyMode: Int get() = KeyMode.SPLIT_A
    override val keysHintTr = " · ٧٥٪ بتنسخ و٢٥٪ بتترجم بالسياق"
    override val keys = object : EngineKeys {
        override fun all(): List<String> = GemKeys.all()
        override fun roles() = GemKeys.roles()
        override fun add(k: String): Boolean {
            if (has(k)) return false
            Cfg.p.edit().putString("keys", (Cfg.keys("keys") + k).joinToString("\n")).apply(); return true
        }
        override fun summary(): String = "أساسي: " + Cfg.keys("keys").size + " · إضافي: " + Cfg.keys("extra").size + " · احتياطي: " + Cfg.keys("backup").size
    }
    override val choices = listOf(
        EngineChoice("dual_listen", "🎯 تدقيق السماع بمفتاحين", "مفتاح تاني بيسمع نفس الباتش، والجمل اللي اختلفوا فيها بتتسمع تالت على الجملة", "بيستهلك طلبات جيميناي أكتر (باتش واحد = طلبين + سماعات قصيرة للخلافات). محتاج مفتاحين على الأقل.", 1,
            listOf("⛔ مقفول", "🌍 ذكي (غير الإنجليزي)", "🔁 دايمًا"), listOf("⛔ مقفول", "🌍 ذكي", "🔁 دايمًا"),
            listOf("🎯 التسميع المزدوج: مقفول", "🎯 التسميع المزدوج: شغّال للغات غير الإنجليزي", "🎯 التسميع المزدوج: شغّال لكل الباتشات")))
    override fun modelNote(): String = "🧠 الموديل: " + Cfg.str("model", Models.DEFAULT).ifBlank { Models.DEFAULT } + " (ثابت)"
    override fun attach() {
        val p = Cfg.p
        Quota.load = { p.getString("quota", "") ?: "" }
        Quota.save = { p.edit().putString("quota", it).apply() }
        try { if (Cfg.int("kmode", 0) != KeyMode.SPLIT_A) Cfg.put("kmode", KeyMode.SPLIT_A.toString()) } catch (_: Throwable) {}   // (v425) وضع المفاتيح ثابت ٧٥/٢٥ — (v459) اتأكد بطلب صريح من صاحب التطبيق إنه يفضل كده
        // (v158) مرة واحدة: كل المفاتيح (أساسي/إضافي/احتياطي) تتجمّع في قايمة واحدة والبرنامج بيوزّعها لوحده
        if (!p.getBoolean("keys_unified_v158", false)) {
            val all = GemKeys.all()
            val e = p.edit().putBoolean("keys_unified_v158", true)
            if (all.isNotEmpty()) e.putString("keys", all.joinToString("\n")).putString("extra", "").putString("backup", "").putString("keymodes", "[]")
            e.apply()
        }
        // (v141) مرة واحدة: الاسم المتحرك gemini-flash-lite-latest بقى موديل ثابت (3.1)
        if (!p.getBoolean("model_pin_v141", false)) {
            val e = p.edit().putBoolean("model_pin_v141", true)
            if ((p.getString("model", "") ?: "").trim() == Models.OLD_ALIAS) e.putString("model", Models.DEFAULT)
            e.apply()
        }
        // (v224) مرة واحدة: الموديل الأساسي بقى الاسم المتحرك (لو كان فاضي أو الافتراضي القديم 3.1)
        if (!p.getBoolean("model_alias_v224", false)) {
            val e = p.edit().putBoolean("model_alias_v224", true)
            val cur = (p.getString("model", "") ?: "").trim()
            if (cur.isEmpty() || cur == "gemini-3.1-flash-lite") e.putString("model", Models.DEFAULT)
            e.apply()
        }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = LocalEngine(Engine(a.conf, a.openSource, a.store, a.host, a.pb))
    override val speedPresets = listOf(
        SpeedPreset("tr_gem_acc", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "2", "fastmode" to "0")),   // 🎯 دقيق
        SpeedPreset("tr_gem_fast", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "0", "fastmode" to "0")),
        SpeedPreset("tr_gem_quick", mapOf("tr_bal" to "0", "tr_one" to "0", "fastmode" to "1")),                       // ⚡ سريع
        SpeedPreset("tr_gem_bal", mapOf("tr_bal" to "1", "tr_one" to "0", "fastmode" to "0"))                          // ⚖ متوازن
    )
}
