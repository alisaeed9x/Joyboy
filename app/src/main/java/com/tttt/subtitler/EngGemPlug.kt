package com.tttt.subtitler

/** (v1491) ☁ جيميناي: أول EnginePlug. معرّفاته وأوضاعه وبريستات سرعته هنا (كانت في EngineBlocks) */
object GemPlug : EnginePlug {
    /** (v1517) R1: جذر ملفات المحرك في assets — القوالب والحزمة تحته (assets/engines/gemini/) */
    const val ASSETS = "engines/gemini/"
    override val id = "gemini"
    override val nameAr = "جيميناي"
    override val icon = "☁"
    override val modeWav = "g_wav"
    override val modeAac = "g_aac"
    override val modeTxOnly = "ai_only"
    override val caps = EngineCaps(dialect = true, tone = true, visual = true, translates = true, transcribeOnly = true, balanced = true, fileTranslate = true, audioIn = true, imageIn = true, search = true, json = true)
    override val llm: EngineLlm = GemLlm
    override val hardsub: HardsubPlug get() = GemHardsub   // (v1519) W3: عقد الهاردسب ملك المحرك
    override fun promptLangs() = EngGemCatalog.langs   // (v1519) W2: كتالوج البرومبتات من ملف المحرك
    override fun promptStyles() = EngGemCatalog.styles
    override fun promptTemplates(readAsset: (String) -> String, lang: String, style: String) = EngGemCatalog.templates(readAsset, lang, style)
    override fun promptGroups(readAsset: (String) -> String) = EngGemCatalog.groups(readAsset)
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
    override fun currentModel(): String = Cfg.str("e.gemini.model", Models.DEFAULT)
    override fun setModel(id: String) { Cfg.put("e.gemini.model", id) }
    override fun quotaText(model: String): String = "كوتة ${Quota.used(model)}/${Models.quotaOf(model)}"
    override fun applyKeyMode(n: Int): String { val m = KeyMode.SPLIT_A; Cfg.put("e.gemini.kmode", m.toString()); return KeyMode.name(m) }
    override fun keyModeIndex(): Int = KeyMode.clamp(Cfg.int("e.gemini.kmode", 3))
    override fun keyGuide(act: android.app.Activity, onKey: (String) -> Unit) = act.gemKeyGuide(onKey)
    override fun ensureKeysSoft(act: android.app.Activity, onDone: () -> Unit) = act.gemEnsureKeysSoft(onDone)
    override fun ensureKeys(act: android.app.Activity, onDone: () -> Unit) = act.gemEnsureKeys(onDone)
    override fun needKey(act: android.app.Activity, onSaved: () -> Unit): Boolean = act.gemNeedKey(onSaved)
    override fun overloaded(): Boolean = overload.active()
    override fun keysReady(): Boolean = TrWizard.hasKeys()
    override fun modelName(): String = Cfg.str("e.gemini.model", Models.DEFAULT).trim().ifEmpty { Models.DEFAULT }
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
    /** (v1517) R4: حقول مزامنة/خزنة المفاتيح مملوكة لجيميناي: اسم السلك (ثابت للتوافق مع النسخ القديمة والتلفزيون) ← مفتاح الإعداد */
    override val syncKeyFields = mapOf("keys" to "e.gemini.keys", "extra" to "e.gemini.extra", "backup" to "e.gemini.backup",
        "viskeys" to "e.gemini.viskeys", "keymodes" to "e.gemini.keymodes", "nmain" to "e.gemini.nmain", "nback" to "e.gemini.nback", "model" to "e.gemini.model", "kmode" to "e.gemini.kmode",
        "vis_auto" to "e.gemini.visual_on", "hard_mode" to "e.gemini.hardsub")   // (v1518) + سلك الوضع البصري/الهاردسب (أسماء السلك ثابتة R8)
    override val keys = object : EngineKeys {
        override fun all(): List<String> = GemKeys.all()
        override fun roles() = GemKeys.roles()
        override fun add(k: String): Boolean {
            if (has(k)) return false
            Cfg.p.edit().putString("e.gemini.keys", (GemKeys.list("keys") + k).joinToString("\n")).apply(); return true
        }
        override fun summary(): String = "أساسي: " + GemKeys.list("keys").size + " · إضافي: " + GemKeys.list("extra").size + " · احتياطي: " + GemKeys.list("backup").size
    }
    override val choices = listOf(
        EngineChoice("dual_listen", "🎯 تدقيق السماع بمفتاحين", "مفتاح تاني بيسمع نفس الباتش، والجمل اللي اختلفوا فيها بتتسمع تالت على الجملة", "بيستهلك طلبات جيميناي أكتر (باتش واحد = طلبين + سماعات قصيرة للخلافات). محتاج مفتاحين على الأقل.", 1,
            listOf("⛔ مقفول", "🌍 ذكي (غير الإنجليزي)", "🔁 دايمًا"), listOf("⛔ مقفول", "🌍 ذكي", "🔁 دايمًا"),
            listOf("🎯 التسميع المزدوج: مقفول", "🎯 التسميع المزدوج: شغّال للغات غير الإنجليزي", "🎯 التسميع المزدوج: شغّال لكل الباتشات")))
    override fun modelNote(): String = "🧠 الموديل: " + Cfg.str("e.gemini.model", Models.DEFAULT).ifBlank { Models.DEFAULT } + " (ثابت)"
    override fun attach() {
        val p = Cfg.p
        Quota.load = { p.getString("quota", "") ?: "" }
        Quota.save = { p.edit().putString("quota", it).apply() }
        try { if (Cfg.int("e.gemini.kmode", 0) != KeyMode.SPLIT_A) Cfg.put("e.gemini.kmode", KeyMode.SPLIT_A.toString()) } catch (_: Throwable) {}   // (v425) وضع المفاتيح ثابت ٧٥/٢٥ — (v459) اتأكد بطلب صريح من صاحب التطبيق إنه يفضل كده
        // (v158) مرة واحدة: كل المفاتيح (أساسي/إضافي/احتياطي) تتجمّع في قايمة واحدة والبرنامج بيوزّعها لوحده
        if (!p.getBoolean("keys_unified_v158", false)) {
            val all = GemKeys.all()
            val e = p.edit().putBoolean("keys_unified_v158", true)
            if (all.isNotEmpty()) e.putString("e.gemini.keys", all.joinToString("\n")).putString("e.gemini.extra", "").putString("e.gemini.backup", "").putString("e.gemini.keymodes", "[]")
            e.apply()
        }
        // (v141) مرة واحدة: الاسم المتحرك gemini-flash-lite-latest بقى موديل ثابت (3.1)
        if (!p.getBoolean("model_pin_v141", false)) {
            val e = p.edit().putBoolean("model_pin_v141", true)
            if ((p.getString("e.gemini.model", "") ?: "").trim() == Models.OLD_ALIAS) e.putString("e.gemini.model", Models.DEFAULT)
            e.apply()
        }
        // (v224) مرة واحدة: الموديل الأساسي بقى الاسم المتحرك (لو كان فاضي أو الافتراضي القديم 3.1)
        if (!p.getBoolean("model_alias_v224", false)) {
            val e = p.edit().putBoolean("model_alias_v224", true)
            val cur = (p.getString("e.gemini.model", "") ?: "").trim()
            if (cur.isEmpty() || cur == "gemini-3.1-flash-lite") e.putString("e.gemini.model", Models.DEFAULT)
            e.apply()
        }
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = LocalEngine(Engine(a.conf, a.openSource, a.store, a.host, a.readAsset))
    /** (v1518) الوضعان البصريان كإعدادات معلنة للمشغّل (R2): التخزين e.gemini.* — والهاردسب بيتغلب على البصري العادي (ممنوع الاتنين مع بعض) */
    override val toggles = listOf(
        EngineToggle("visual_on", "👁 تشغيل الوضع البصري", "بيقرا النصوص المكتوبة في الصورة (لافتات · عناوين · كروت) ويترجمها جنب الترجمة الصوتية"),
        EngineToggle("hardsub", "📝 جيميناي هارد سب", "بيترجم الترجمة المحروقة على الفيديو بس — الترجمة الصوتية بتقف خالص (مفيش باتشات ولا تفريغ)"))
    override val textSettings = listOf(
        EngineText("hardsub_lang", "🌐 لغة الهاردسب", "لغة الترجمة المحروقة على الفيديو — سيبها فاضية للكشف التلقائي من أول دفعة", "كشف تلقائي"))
    override fun toggleOn(key: String): Boolean = when (key) {
        "visual_on" -> try { Cfg.bool("e.gemini.visual_on", true) } catch (_: Throwable) { true }
        "hardsub" -> try { Cfg.bool("e.gemini.hardsub", false) } catch (_: Throwable) { false }
        else -> false
    }
    override fun setToggle(key: String, on: Boolean) {
        when (key) {
            "visual_on" -> { Cfg.put("e.gemini.visual_on", if (on) "1" else "0"); if (on) Cfg.put("e.gemini.hardsub", "0") }
            "hardsub" -> { Cfg.put("e.gemini.hardsub", if (on) "1" else "0"); if (on) Cfg.put("e.gemini.visual_on", "0") }
        }
    }
    override fun textVal(key: String): String = if (key == "hardsub_lang") try { Cfg.str("e.gemini.hardsub_lang", "").trim() } catch (_: Throwable) { "" } else ""
    override fun setText(key: String, v: String) { if (key == "hardsub_lang") Cfg.put("e.gemini.hardsub_lang", v.trim()) }
    /** (v1518) الهاردسب شغّال ← الترجمة الصوتية واقفة بالكامل */
    override fun audioBlocked(): Boolean = toggleOn("hardsub")
    override val speedPresets = listOf(
        SpeedPreset("tr_gem_acc", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "2", "fastmode" to "0")),   // 🎯 دقيق
        SpeedPreset("tr_gem_fast", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "0", "fastmode" to "0")),
        SpeedPreset("tr_gem_quick", mapOf("tr_bal" to "0", "tr_one" to "0", "fastmode" to "1")),                       // ⚡ سريع
        SpeedPreset("tr_gem_bal", mapOf("tr_bal" to "1", "tr_one" to "0", "fastmode" to "0"))                          // ⚖ متوازن
    )
}
