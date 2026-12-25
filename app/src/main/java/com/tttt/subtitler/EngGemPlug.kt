package com.tttt.subtitler

/** (v1491) ☁ جيميناي: أول EnginePlug. معرّفاته وأوضاعه وبريستات سرعته هنا (كانت في EngineBlocks) */
object GemPlug : EnginePlug {
    /** (v1517) R1: جذر ملفات المحرك في assets — القوالب والحزمة تحته (assets/engines/gemini/) */
    const val ASSETS = "engines/gemini/"
    override val id = "gemini"
    override val accurateDub = true
    override val tvOk = true   // (v1710 — بطلب علي) جيميناي أونلاين = متاح على التلفزيون (v1739: وكل محرك أونلاين زيه)
    override val nameAr = "جيميناي"
    override val icon = "☁"
    override val modeWav = "g_wav"
    override val modeAac = "g_aac"
    override val modeTxOnly = "ai_only"
    override val caps = EngineCaps(dialect = true, tone = true, visual = true, translates = true, transcribeOnly = true, balanced = true, fileTranslate = true, audioIn = true, imageIn = true, search = true, json = true, audioTools = true)
    override val llm: EngineLlm = GemLlm
    override fun dubSpeechKeys(): List<String> = GemLlm.keys()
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
    override fun setModel(id: String) { Cfg.put("e.gemini.model", id) }
    override fun quotaText(model: String): String = "كوتة ${Quota.used(model)}/${Models.quotaOf(model)}"
    override fun applyKeyMode(n: Int): String { val m = KeyMode.SPLIT_A; Cfg.put("e.gemini.kmode", m.toString()); return KeyMode.name(m) }
    override fun keyModeIndex(): Int = KeyMode.clamp(Cfg.int("e.gemini.kmode", 3))
    override fun keyGuide(act: android.app.Activity, onKey: (String) -> Unit) = act.gemKeyGuide(onKey)
    override fun ensureKeysSoft(act: android.app.Activity, onDone: () -> Unit) = act.gemEnsureKeysSoft(onDone)
    override fun ensureKeys(act: android.app.Activity, onDone: () -> Unit) = act.gemEnsureKeys(onDone)
    override fun needKey(act: android.app.Activity, onSaved: () -> Unit): Boolean = act.gemNeedKey(onSaved)
    override fun overloaded(): Boolean = overload.active()
    override fun keysReady(): Boolean = GemKeys.all().isNotEmpty()   // (v1564) من مساحة جيميناي نفسها — كان بيمرّ على TrWizard.hasKeys اللي بيقرا المحرك الحالي (ويرجع true لو الحالي محلي)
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
        "keymodes" to "e.gemini.keymodes", "nmain" to "e.gemini.nmain", "nback" to "e.gemini.nback", "model" to "e.gemini.model", "kmode" to "e.gemini.kmode", "vkeys" to "e.gemini.vkeys", "vmodel" to "e.gemini.vmodel",
        "hard_mode" to "e.gemini.hardsub")   // (v1530) ٩ حقول: viskeys/vis_auto اتلغوا — مفاتيح موحدة والمصدر بقى tr_src (سلك الهاردسب بيفضل للخانة)
    // (v1780 — قرار علي) المسار البصري: مفاتيح وموديل منفصلين
    override fun vkeys(): List<String> = GemKeys.visualAll()
    override fun vkeysReady(): Boolean = GemKeys.visualAll().isNotEmpty()
    override fun vkeysSummary(): String = GemKeys.visualAll().size.toString() + " مفتاح"
    override fun keyLane(k: String): Int = if (GemKeys.visualAll().contains(k)) 2 else if (GemKeys.all().contains(k)) 1 else 0
    override fun moveKey(k: String, toVisual: Boolean): Boolean {
        if (k.length <= 10) return false
        if (toVisual) { GemKeys.removeAudio(k); GemKeys.addVisual(k) } else { GemKeys.removeVisual(k); keys.add(k) }
        return true
    }
    override fun visualModel(): String = Cfg.str("e.gemini.vmodel", "").trim()
    override fun setVisualModel(id: String) { Cfg.put("e.gemini.vmodel", id.trim()) }
    override fun needVKey(act: android.app.Activity, onSaved: () -> Unit): Boolean = act.gemNeedVKey(onSaved)
    override fun addVKey(act: android.app.Activity, onSaved: () -> Unit) { act.gemNeedVKey(onSaved, true) }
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
        // (v1561) مرة واحدة: وضع «هاردسب بس» القديم ← «بصري بس» باختيار هاردسب بس · خانة «ترجمة الهاردسب كمان» المقفولة ← ترجمة بصرية عادية
        if (!p.getBoolean("mig_vscope_v1561", false)) {
            val e = p.edit().putBoolean("mig_vscope_v1561", true)
            when (p.getString("tr_src", "") ?: "") {
                "hardsub" -> e.putString("tr_src", "visual").putString("e.gemini.vscope", "2")
                else -> if ((p.getString("e.gemini.hardsub", "") ?: "") == "0") e.putString("e.gemini.vscope", "0")
            }
            e.apply()
        }
        // (v1711 — بطلب علي) مرة واحدة: الوضع المشطوب والقيم الوسيطة بتتنضف — المصدر يرجع صوتي، واختيارات البصري بقت اتنين (0 عادية · 1 هاردسب بس): الكومبو القديم (1) ← عادية، والقديم 2 ← 1
        if (!p.getBoolean("mig_modes_v1711", false)) {
            val e = p.edit().putBoolean("mig_modes_v1711", true)
            val src = p.getString("tr_src", "") ?: ""
            if (src != "audio" && src != "visual" && src != "hardsub") e.putString("tr_src", "audio")
            when (p.getString("e.gemini.vscope", "") ?: "") { "2" -> e.putString("e.gemini.vscope", "1"); "1" -> e.putString("e.gemini.vscope", "0"); else -> {} }
            e.apply()
        }
        // (v1730 — 2a) مرة واحدة: tr_src=hardsub (عضو قديم) ← بصري بس + نطاق «هاردسب بس» (vscope=1). بعدها مفيش حاجة بتكتب hardsub والقراءة بتطبّعه
        if (!p.getBoolean("mig_nohardsub_v1730", false)) {
            val e = p.edit().putBoolean("mig_nohardsub_v1730", true)
            if ((p.getString("tr_src", "") ?: "") == "hardsub") e.putString("tr_src", "visual").putString("e.gemini.vscope", "1")
            e.apply()
        }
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
    /** (v1561 — قرار علي) اختيارات البصري: 0 ترجمة بصرية عادية (من غير هاردسب) · 1 هاردسب بس. التخزين e.gemini.vscope والافتراضي 0 · (v1711) الكومبو اتشال — الاختياران بقوا كارتين في تاب البصري */
    override val visualLabel: String get() = "جيميناي هاردسب"
    override val visualModes = listOf("الكلاسيكي: فريم كل ثانية", "🧩 الجديد: شبكات ١٨ ثانية (٣ مفاتيح)")
    override fun visualMode(): Int = try { Cfg.int("e.gemini.vmode", 0).coerceIn(0, 1) } catch (_: Throwable) { 0 }
    override fun setVisualMode(i: Int) { Cfg.put("e.gemini.vmode", i.coerceIn(0, 1).toString()) }
    override val visualScopes = listOf("👁 جيميناي بصري بس", "📝 هاردسب بس", "👁+📝 الاتنين مع بعض")
    override fun visualScope(): Int = try { Cfg.int("e.gemini.vscope", 0).coerceIn(0, 2) } catch (_: Throwable) { 0 }
    override fun setVisualScope(i: Int) { Cfg.put("e.gemini.vscope", i.coerceIn(0, 2).toString()) }
    /** (v1561) خانة الهاردسب القديمة (عقد v1530 واختباراته) بقت وش تاني لنفس الاختيار: مفعّلة = أي اختيار غير «عادية». مستخبية من الواجهة — الاختيارات التلاتة هي الظاهرة */
    override val toggles = listOf(EngineToggle("hardsub", "📝 ترجمة الهاردسب كمان", "نفس اختيارات القراءة من الصورة"))
    override val audioToggles = listOf(EngineToggle("precise", "🎯 ترجمة دقيقة لأقصى حد", "أبطأ بكتير: مفتاحين بيترجموا وتالت بيسمع ويراجع · ٣ طلبات لكل مقطع"))
    /** وقت الدبلجة اختيار «سريعة/دقيقة» هو اللي بيحكم، ومن غير دبلجة خانة الترجمة */
    fun precise(): Boolean = if (DubSet.live) DubSet.accurate() else toggleSaved()
    private fun toggleSaved(): Boolean = Cfg.str("e.gemini.precise", "0") == "1"
    override fun toggleOn(key: String): Boolean = when (key) { "hardsub" -> visualScope() != 0; "precise" -> toggleSaved(); else -> false }
    override fun setToggle(key: String, on: Boolean) {
        if (key == "hardsub") setVisualScope(if (on) 1 else 0)
        if (key == "precise") Cfg.put("e.gemini.precise", if (on) "1" else "0")
    }
    override fun textVisible(key: String): Boolean = if (key == "hlang") try { SourceMode.startPlan().visual } catch (_: Throwable) { true } else true
    /** (v1560) لغة الهاردسب (زي الـHTML): فاضية = كشف تلقائي من أول سطر محروق ظاهر؛ محددة = بيقرا السطور بنفس اللغة دي بس */
    override val textSettings = listOf(
        EngineText("hlang", "🔤 لغة الهاردسب", "لغة الترجمة المحروقة في الفيديو (مثلًا: إنجليزي). سيبها فاضية للكشف التلقائي من أول سطر ظاهر", "تلقائي"))
    override fun textVal(key: String): String = if (key == "hlang") try { Cfg.str("e.gemini.hlang", "") } catch (_: Throwable) { "" } else ""
    override fun setText(key: String, v: String) { if (key == "hlang") Cfg.put("e.gemini.hlang", v.trim()) }
    override val speedPresets = listOf(
        SpeedPreset("tr_gem_acc", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "2", "fastmode" to "0")),   // 🎯 دقيق
        SpeedPreset("tr_gem_fast", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "0", "fastmode" to "0")),
        SpeedPreset("tr_gem_quick", mapOf("tr_bal" to "0", "tr_one" to "0", "fastmode" to "1")),                       // ⚡ سريع
        SpeedPreset("tr_gem_bal", mapOf("tr_bal" to "1", "tr_one" to "0", "fastmode" to "0"))                          // ⚖ متوازن
    )
}
