package com.tttt.subtitler

/**
 * (v1491) ريجستري المحركات: المشغّل بيسأله بس. يحل محل EngineBlocks.
 * المحرك المختار في الإعدادات (engine_id) والافتراضي أول محرك مركّب. التوسعة = إضافة EnginePlug في EngineList.kt (W5). ما اتجرّبش على جهاز.
 */
object EngineRegistry {
    const val KEY = "engine_id"

    /** كل المحركات المركّبة — التسجيل في EngineList.kt بس (خطة الفصل W5) */
    val ALL: List<EnginePlug> get() = EngineList.ALL

    fun byId(id: String): EnginePlug? = ALL.firstOrNull { it.id == id }

    /** المحرك الحالي: من engine_id، ولو فاضي أو غير معروف أول محرك مركّب */
    fun current(): EnginePlug = byId(Cfg.str(KEY, "")) ?: ALL[0]

    /** (R7) جلسة جديدة للمحرك الحالي بمضيف موسوم [id] */
    fun session(a: EngineSessionArgs): EngineBackend {
        val p = current()
        try { return p.createSession(EngineSessionArgs(a.conf, a.openSource, a.store, TaggedHost(a.host, p.id), a.readAsset)) }
        catch (t: Throwable) {   // (v1764) بناء الجلسة ممنوع يقفل فتح المشغّل: نرجع لأول محرك تاني ونكتب السبب
            LogStore.err("Engine:session:" + p.id, t)
            val q = ALL.firstOrNull { it.id != p.id } ?: throw t
            Cfg.put(KEY, q.id)
            return q.createSession(EngineSessionArgs(a.conf, a.openSource, a.store, TaggedHost(a.host, q.id), a.readAsset))
        }
    }
    fun tag(h: Host): Host = TaggedHost(h, current().id)

    /** اسم المحرك المختار للنصوص العامة (آمن قبل تهيئة الإعدادات) */
    val nm: String get() = try { current().nameAr } catch (_: Throwable) { "المحرك" }

    /** ربط كل المحركات المركّبة بحالتها (مع Cfg.init) */
    fun attach() { for (e in ALL) try { e.attach() } catch (t: Throwable) { LogStore.err("Engine:attach:" + e.id, t) } }

    /** قيمة إعداد اختيار المحرك الحالي */
    fun choiceValue(c: EngineChoice): Int = cfg().int(c.key, c.default).coerceIn(0, c.labels.size - 1)
    /** كتابة اختيار بالمفتاح؛ بيرجّع رسالة التأكيد أو null لو المفتاح مش إعداد اختيار عند المحرك الحالي */
    fun setChoice(key: String, n: Int): String? {
        val c = current().choices.firstOrNull { it.key == key } ?: return null
        val i = n.coerceIn(0, c.labels.size - 1); cfg().put(c.key, i.toString()); return c.said[i]
    }

    /** إعدادات المحرك الحالي (مساحة e.<id>.) */
    fun cfg(): EngineCfg = EngineCfg(current().id)

    /** (v1517) خريطة حقول مزامنة المفاتيح لكل المحركات المركّبة: اسم السلك ← مفتاح الإعداد الفعلي.
     *  (v1519) W1: اسم السلك المشترك بين محركين بيروح للمالك القديم (LEGACY_OWNER) — الحمولات المحددة المحرك بتتوجّه بمخطط محركها مباشرة */
    fun syncFieldMap(): Map<String, String> {
        val m = LinkedHashMap<String, String>()
        for (e in ALL) if (e.id != EngineCfg.LEGACY_OWNER) m.putAll(e.syncKeyFields)
        byId(EngineCfg.LEGACY_OWNER)?.let { m.putAll(it.syncKeyFields) }
        return m
    }

    /** (v1517) R4: كتابة إعداد باسم قديم/سلك بتوصّل لمساحة المحرك المالك لو متعلنة في syncKeyFields، وإلا بتفضل عامة زي ما هي */
    fun putOwned(k: String, v: String) = Cfg.put(syncFieldMap()[k] ?: k, v)

    /** (v1503) LLM المحرك المختار للميزات الجانبية لو قدراته تكفي، وإلا null (من غير رجوع لمحرك تاني، R6) */
    fun llm(audio: Boolean = false, search: Boolean = false): EngineLlm? {
        val p = current(); val c = p.caps
        if ((audio && !c.audioIn) || (search && !c.search)) return null
        return p.llm
    }
    /** (v1519) خطة الفصل W3: الوضع البصري = المحرك المختار صراحة في visual_engine_id لو مسجّل وبيدعم الصور، وإلا المحرك الحالي لو بيدعمها (الافتراضي بس لما مفيش اختيار صريح). مفيش رجوع صامت لأي محرك تاني */
    class Vision(val plug: EnginePlug, val llm: EngineLlm)
    /** المحرك البصري الفعلي دلوقتي، أو null لو مفيش متاح (السبب في visionErr) */
    fun vision(): Vision? {
        if (SourceMode.get() == SourceMode.BOTH) {   // (v1766 — بطلب علي) هجين: المحرك البصري المعلَّم مستقل عن الصوتي
            val hv = TrState.hyRawV()
            if (hv.isNotEmpty() && hv != "-") { val hp = byId(hv); val hl = hp?.llm; if (hp != null && hp.caps.imageIn && hl != null) return Vision(hp, hl) }
        }
        val cur = current()   // (v1765 — بطلب علي) مدخل واحد للمحرك: المحرك الحالي لو بيدعم الصور هو البصري دايمًا (كان visual_engine_id بيعمل مسار تاني بسرعة ونتيجة مختلفة)
        if (cur.caps.imageIn) { val l = cur.llm; if (l != null) return Vision(cur, l) }
        val x = Cfg.str("visual_engine_id", "")
        if (x.isNotEmpty()) {
            val p = byId(x)
            if (p != null && p.caps.imageIn) { val l = p.llm; if (l != null) return Vision(p, l) }
            return null   // اختيار صريح غير معروف/محذوف/غير داعم = خطأ واضح، ممنوع السقوط للمحرك الحالي
        }
        val p = current(); val l = if (p.caps.imageIn) p.llm else null
        return if (l != null) Vision(p, l) else null
    }
    /** (v1561) اختيار القراءة من الصورة عند المحرك البصري الشغّال: index في visualScopes، أو -1 = المحرك مالوش اختيارات (السلوك القديم) */
    fun visionScope(): Int = try { val p = vision()?.plug; if (p == null || p.visualScopes.isEmpty()) -1 else p.visualScope().coerceIn(0, p.visualScopes.size - 1) } catch (_: Throwable) { -1 }
    /** (v1556) لغة الهاردسب المحددة من المستخدم عند المحرك البصري الشغّال (فاضي = كشف تلقائي) */
    fun visionHardLang(): String = try { vision()?.plug?.textVal("hlang")?.trim() ?: "" } catch (_: Throwable) { "" }
    /** رسالة الخطأ الواضحة لما مفيش محرك بصري متاح — بتوضح لو الاختيار الصريح غير معروف أو غير داعم */
    fun visionErr(): String {
        val x = Cfg.str("visual_engine_id", "")
        if (x.isNotEmpty()) {
            val p = byId(x) ?: return "👁 المحرك البصري المختار (" + x + ") مش موجود أو اتحذف — اختار غيره من ⚙ الترجمة ← 👁 المحرك البصري"
            return "👁 المحرك البصري المختار (" + p.nameAr + ") مابيدعمش قراءة الصور — اختار غيره من ⚙ الترجمة ← 👁 المحرك البصري"
        }
        return "👁 الوضع البصري محتاج محرك بيقرا الصور — المحرك الحالي (" + current().nameAr + ") مابيدعمهاش. اختار محرك بصري من ⚙ الترجمة ← 👁 المحرك البصري"
    }
    /** (v1519) طلب صورة: على المحرك البصري المختار بس — أي فشل بيطلع زي ما هو (ممنوع تجربة محرك تاني) */
    fun visionCall(v: Vision, key: String, r: LlmReq): LlmRes = v.llm.call(key, r)
    /** رسالة موحّدة لما المحرك المختار مايقدرش يعمل الميزة */
    fun noLlmMsg(): String = "المحرك الحالي (" + current().nameAr + ") مش بيدعم الميزة دي"

    /** اختيار محرك: بيكتب engine_id لو المحرك مركّب، ويرجّع الاختيار الفعلي */
    fun select(id: String): EnginePlug {
        val p = byId(id) ?: return current()
        Cfg.put(KEY, p.id)
        return p
    }

    /** (v1710 → v1739 — بطلب علي) التلفزيون: المحركات الأونلاين بس (tvOk = مش على الجهاز: جيميناي وجروك) — مفيش محركات بتنزّل موديلات على التلفزيون. محرك التحويل الافتراضي = أول محرك tvOk */
    fun tvPlug(): EnginePlug = ALL.firstOrNull { it.tvOk } ?: ALL[0]
    fun enginesFor(tv: Boolean): List<EnginePlug> = if (tv) ALL.filter { it.tvOk }.ifEmpty { ALL } else ALL

    /** مفاتيح وضع الإعدادات (بروتوكول موبايل/تلفزيون): tr = ترجمة · tx = تفريغ بس. القيم القديمة alias دايم */
    const val MK_TR = "tr"
    const val MK_TX = "tx"
    fun normMk(mk: String): String = when (mk) { "gem", "fgem", "free", MK_TR -> MK_TR; "txg", MK_TX -> MK_TX; else -> mk }
    /** هل المعرّف ده وضع «تفريغ بس» عند أي محرك مركّب */
    fun isTxOnlyId(id: String): Boolean = ALL.any { it.modeTxOnly == id }

    /** (v1515) R8: توكنز بروتوكول الريموت القديمة (tr_*) — تعريفها وفكها وإنشاؤها هنا بس؛ المشغّل والباد بيستخدموا الثوابت والدوال دي ومابيعرفوش نصها */
    const val REMOTE_TR = "tr_gem"
    const val REMOTE_TR_FREE = "tr_free"
    const val REMOTE_TR_AUDIO = "tr_gem_audio"
    /** هل الأمر بريست سرعة عند أي محرك مركّب (أسماء الأكشن مملوكة للبلوكات) */
    fun isRemotePreset(a: String): Boolean = ALL.any { e -> e.speedPresets.any { it.action == a } }
    /** هل الأمر من أوامر الترجمة القديمة (tr_gem*) */
    fun isRemoteTrCmd(a: String): Boolean = a == REMOTE_TR || a == REMOTE_TR_FREE || a == REMOTE_TR_AUDIO || a.startsWith("tr_gem_")

    /** خطة ترجمة بالمحرك الحالي */
    fun translatePlan(dia: String): TrWizard.Plan = TrWizard.Plan("online", TrWizard.CURRENT, "", "", current().id, dia = dia)

    /** خطة «تفريغ بس» بالمحرك الحالي */
    fun transcribePlan(): TrWizard.Plan = TrWizard.Plan("online", "transcript", "", "", current().id, only = true)

    /** تطبيق بريست سرعة بالاسم (أسماء الأكشن القديمة tr_gem_* alias دايم هنا) — false لو الاسم مش بريست عند أي محرك مركّب */
    fun applySpeedPreset(action: String): Boolean {
        val owner = ALL.firstOrNull { e -> e.speedPresets.any { it.action == action } } ?: return false
        val p = owner.speedPresets.first { it.action == action }
        val oc = EngineCfg(owner.id)   // (v1550) إصلاح ربط: القيم بتتكتب في مساحة المحرك صاحب البريست مش المحرك الحالي
        for ((k, v) in p.values) oc.put(k, v)
        return true
    }

    /** (v1555 — بطلب علي/الرئيسي) بوابة البدء الموحدة — نقطة الفحص الوحيدة: «key» = مفتاح ناقص · «model» = موديل محلي مش منزّل · null = يقدر يبدأ. startEngine وbeginTranslate واختبارات CI بيسألوا هنا كلهم بدل فحوص متناثرة */
    fun startBlockReason(pl: EnginePlug = current()): String? = try {
        TrPure.blockReason(pl.needsKey, pl.keys.count()) { pl.modelMissing() }   // (v1728) القرار النقي في TrPure
    } catch (_: Throwable) { null }
}
