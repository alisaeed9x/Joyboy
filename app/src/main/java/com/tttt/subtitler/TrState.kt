package com.tttt.subtitler

/**
 * (v1730 — المرحلة 2a) مالك القسم والمصدر: القسم (صوتي/بصري) مشتق من المصدر المخزّن (tr_src) — مفيش قيمة تانية.
 * الكاتب الوحيد لـtr_src هنا (setSource). tr_section اتشالت (كانت ذاكرة تفضيل بتخالف المصدر) وبتتمسح بهجرة لمرة واحدة.
 * القرارات النقية في TrPure (متختبرة في CI)، وده الغلاف اللي بيقرا/يكتب الإعدادات.
 */
object TrState {
    const val SRC_KEY = "tr_src"

    // ===== (v1736 — المرحلة 4ج) مفاتيح اتغيّرت بقرار في الجلسة دي (من غير ما البروفايل يتحفظ) — الاستعادة بتسيبها =====
    private val touchedKeys: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    @Volatile var restoring = false
    fun touch(vararg ks: String) { if (!restoring) for (k in ks) touchedKeys.add(k) }
    fun isTouched(k: String): Boolean = TrPure.restoreSkips(touchedKeys.contains(k))
    /** البروفايل اتحفظ = بقى مطابق للحالي، فمفيش اختيار أحدث منه */
    fun clearTouched() { touchedKeys.clear() }

    // ===== (v1739) مفاتيح «🚀 يلا ابدا»: قايمة واحدة (كانت منسوخة في الشيت الطولي والأفقي) =====
    /** كل مفتاح تغييره بيفعّل «يلا ابدا»: ثوابت الترجمة + مفاتيح كل محرك من السجل (خيارات ونصوص) */
    fun armKeys(): List<String> {
        val c = EngineRegistry.cfg()
        return listOf("lang", "style", c.key("model"), "conv_dialect", "tone_style", "tone_strength", EngineRegistry.KEY, "tr_method", c.key("fastmode"), c.key("tr_bal"), "tr_kind", SRC_KEY, "songskip") + EngineRegistry.ALL.flatMap { pl -> pl.choices.map { EngineCfg(pl.id).key(it.key) } + pl.textSettings.map { EngineCfg(pl.id).key(it.key) } }
    }
    /** لقطة نصية لكل المفاتيح دي: المقارنة قبل/بعد شاشة الإعدادات بتقول فيه تغيير ولا لأ */
    fun settingsSnapshot(): String = armKeys().joinToString("|") { k -> try { Cfg.str(k, "\uFFFD") } catch (_: Throwable) { "\uFFFD" } }

    /** المصدر الفعلي دلوقتي: audio أو visual (hardsub القديم بيتطبّع بصري عند القراءة) */
    fun source(): String = SourceMode.get()

    /** القسم الظاهر = المصدر الفعلي (مشتق بس) */
    fun section(): String = TrPure.sectionOf(source())

    /** الكاتب الوحيد لـtr_src. القيمة بتتطبّع قبل الكتابة (hardsub/غريب ما بيتكتبوش) · (v1744) أي تغيير فعلي بيتسجّل بمصدره — الزرار بيتصرّف حسب المصدر المحفوظ والتغيير كان بيحصل بصمت */
    fun setSource(src: String, from: String = "") {
        val nv = TrPure.normSrc(src)
        val old = try { Cfg.str(SRC_KEY, "audio") } catch (_: Throwable) { "audio" }
        Cfg.put(SRC_KEY, nv); touch(SRC_KEY)
        if (nv != old) try { LogStore.add("🔀 مصدر الترجمة اتغيّر (" + old + " ← " + nv + ")" + (if (from.isNotBlank()) " · من " + from else "")) } catch (_: Throwable) {}
    }

    /** تبديل القسم: بيظبط المصدر الفعلي على القسم (من غير أي مفتاح قسم منفصل). أي قيمة غير «visual» = صوتي */
    fun setSection(sec: String) { TrPure.srcForSection(sec, source())?.let { setSource(it, "تبديل القسم ← " + sec) } }

    // ===== (v1766 — بطلب علي) اختيار الهجين: محرك صوتي واحد + محرك بصري واحد، «-» = اتشال العلامة صراحة =====
    private const val HY_A = "hy_a"
    private const val HY_V = "hy_v"
    /** المخزّن خام: فاضي = لسه ما اتحددش · «-» = بدون */
    fun hyRawV(): String = try { Cfg.str(HY_V, "") } catch (_: Throwable) { "" }
    /** المحرك الصوتي المعلَّم: الافتراضي = المحرك الحالي لو صوتي، وإلا أول صوتي. بيرجّع فاضي لو اتشالت العلامة */
    fun hyA(audioIds: List<String>, curId: String): String {
        val r = try { Cfg.str(HY_A, "") } catch (_: Throwable) { "" }
        return if (r == "-") "" else if (r.isNotEmpty() && r in audioIds) r else if (curId in audioIds) curId else audioIds.firstOrNull() ?: ""
    }
    /** المحرك البصري المعلَّم: الافتراضي = المحرك الحالي لو بياخد صورة، وإلا أول بصري */
    fun hyV(visualIds: List<String>, curId: String): String {
        val r = hyRawV()
        return if (r == "-") "" else if (r.isNotEmpty() && r in visualIds) r else if (curId in visualIds) curId else visualIds.firstOrNull() ?: ""
    }
    fun setHyA(id: String) { Cfg.put(HY_A, id.ifEmpty { "-" }); touch(HY_A) }
    fun setHyV(id: String) { Cfg.put(HY_V, id.ifEmpty { "-" }); touch(HY_V) }

    // ===== (v1731 — المرحلة 2b) المحرك =====
    private const val AUDIO_MEM = "tr_audio_engine_id"
    private const val VISUAL_ENG = "visual_engine_id"

    /** مين طلب تغيير المحرك: الاختيار الصريح (USER/REMOTE/DEFAULTS) بيمسح ذاكرة المحرك الصوتي، والباقي (SECTION/GUARD/RESTORE) لأ */
    enum class Origin(val explicit: Boolean) { USER(true), REMOTE(true), DEFAULTS(true), SECTION(false), GUARD(false), RESTORE(false) }

    /** محرك بياخد صوت (تفريغ): كان منسوخ في الشيت الطولي والأفقي */
    fun isAudioEngine(p: EnginePlug): Boolean = p.caps.audioIn || p.caps.onDevice || p.caps.cloudAsr

    /** الكاتب الوحيد لاختيار المحرك: بيكتب engine_id (عن طريق EngineRegistry) ويحدّث ذاكرة المحرك الصوتي. mt_tr_mode ما بتتكتبش تاني (مفيش حد بيقراها). مابيبنيش جلسة — المشغّل هو اللي بيزامن */
    fun setEngine(id: String, origin: Origin): EnginePlug {
        val b = EngineRegistry.select(id)
        if (origin.explicit) touch(EngineRegistry.KEY)
        if (TrPure.clearsAudioMemory(origin.explicit, isAudioEngine(b))) Cfg.put(AUDIO_MEM, "")
        return b
    }

    /** فتح القسم البصري والمحرك صوتي بس ← افتكره عشان يرجع لما القسم يرجع صوتي */
    fun rememberAudioEngine(curId: String, audioIds: Collection<String>, visualIds: Collection<String>) {
        if (TrPure.shouldRememberAudio(curId, audioIds, visualIds)) Cfg.put(AUDIO_MEM, curId)
    }

    /** رجوع القسم لصوتي: المحرك المحفوظ اللي لازم يرجع (والذاكرة بتتمسح)، أو null */
    fun takeSavedAudioEngine(curId: String, audioIds: Collection<String>): String? {
        val sv = TrPure.audioEngineToRestore(Cfg.str(AUDIO_MEM, ""), curId, audioIds) ?: return null
        Cfg.put(AUDIO_MEM, ""); return sv
    }

    /** اختيار المحرك البصري الصريح ("" = تلقائي) */
    fun setVisualEngine(id: String) { Cfg.put(VISUAL_ENG, id) }
    fun clearVisualEngine() { setVisualEngine("") }

    // ===== (v1732 — المرحلة 2c) السرعة واللهجة =====
    /** مفتاح ذاكرة سرعة/لهجة كل محرك (n = spd أو dia) */
    fun engKey(id: String, n: String): String = "eng_" + id + "_" + n

    /** السرعة على المفاتيح الشغّالة للمحرك الحالي (fastmode + tr_bal) — 0 سريع · 1 متوازن · 2 دقيق */
    fun setSpeedLive(st: Int) { val f = TrPure.speedFlags(st); val c = EngineRegistry.cfg(); c.put("fastmode", f.first); c.put("tr_bal", f.second); touch("fastmode", "tr_bal") }

    /** ذاكرة سرعة محرك معيّن (بتتطبّق لما المحرك ده يتختار تاني) */
    fun rememberSpeed(id: String, st: Int) { Cfg.put(engKey(id, "spd"), st.toString()) }

    /** ذاكرة لهجة محرك معيّن ("فصحى" أو اسم اللهجة) */
    fun rememberDialect(id: String, dl: String) { Cfg.put(engKey(id, "dia"), dl) }

    /** اختيار اللهجة على الإعدادات الشغّالة: فصحى ← MSA، غيره ← لهجة (applyDialect + DIA). كان منسوخ ٨ مرات في Player */
    fun applyDialectChoice(dl: String) {
        if (TrPure.isMsaChoice(dl)) TrProfile.setMode(TrProfile.MSA) else { TrProfile.applyDialect(dl); TrProfile.setMode(TrProfile.DIA) }
    }

    /** نتيجة تحميل ذاكرة المحرك: اتطبّقت سرعة؟ اتطبّقت لهجة؟ (المشغّل بيعمل التحديثات اللي بتخص الشاشة بناءً عليها) */
    class Loaded(val speed: Boolean, val dialect: Boolean)

    /** (v1440) سرعة ولهجة كل محرك محفوظين لوحدهم؛ المحرك المختار بس هو اللي بيتطبّق على المفاتيح الشغّالة */
    fun loadEngineMemory(id: String): Loaded {
        var sp = false; var dia = false
        val s = Cfg.str(engKey(id, "spd"), "")
        if (s.isNotBlank()) { setSpeedLive(s.toIntOrNull() ?: 1); sp = true }
        val dl = Cfg.str(engKey(id, "dia"), "")
        if (dl.isNotBlank() && TrProfile.uiMode() != TrProfile.TX && EngineRegistry.byId(id)?.caps?.dialect == true) { applyDialectChoice(dl); dia = true }
        return Loaded(sp, dia)
    }

    /** السرعة الحالية للمحرك الحالي بتتسجّل في ذاكرته (بعد بريست/استعادة بروفايل) — كانت بتفضل قديمة فلو بدّلت المحرك ترجع سرعة قديمة */
    fun rememberCurrentSpeed() {
        val c = EngineRegistry.cfg()
        rememberSpeed(EngineRegistry.current().id, TrPure.speedStOf(c.bool("fastmode", false), c.bool("tr_bal", false)))
    }

    /** بريست سرعة بالاسم (من الريموت): بيطبّقه على محرك البريست ويسجّل السرعة في ذاكرته. false لو الاسم مش بريست */
    fun applySpeedPreset(action: String): Boolean {
        val owner = EngineRegistry.ALL.firstOrNull { e -> e.speedPresets.any { it.action == action } } ?: return false
        if (!EngineRegistry.applySpeedPreset(action)) return false
        try { val c = EngineCfg(owner.id); rememberSpeed(owner.id, TrPure.speedStOf(c.bool("fastmode", false), c.bool("tr_bal", false))) } catch (_: Throwable) {}
        return true
    }

    // ===== (v1733 — المرحلة 2d) النوع: تفريغ / ترجمة =====
    private const val KIND_KEY = "tr_kind"
    private const val ONLY_KEY = "tr_s_only"

    /** النوع الحالي: tr_kind لو متحدد، وإلا من الخطة المحفوظة (only=true ← تفريغ). المرجع الوحيد — الباقي مشتق منه */
    fun kind(): String = try { TrPure.kindOf(Cfg.str(KIND_KEY, ""), TrWizard.savedPlan()?.only) } catch (_: Throwable) { "translate" }

    /** تفريغ بس؟ */
    fun tx(): Boolean = TrPure.isTx(kind())

    /** الكاتب الوحيد للنوع: بيكتب tr_kind وبيزامن نسخته في الخطة المحفوظة (tr_s_only) عشان الاتنين ما يتعاكسوش */
    fun setKind(k: String) {
        val n = TrPure.normKind(k)
        Cfg.put(KIND_KEY, n); touch(KIND_KEY)
        try { TrWizard.syncSaved(ONLY_KEY, if (TrPure.isTx(n)) "1" else "0") } catch (_: Throwable) {}
    }

    /** الكاتب الوحيد لـtr_s_only (نسخة النوع جوه الخطة المحفوظة): TrWizard.save وsyncSaved بينادوه */
    fun setSavedOnly(only: Boolean) { Cfg.put(ONLY_KEY, if (only) "1" else "0") }

    /** علم التفريغ اللي المحرك المفروض يكون عليه دلوقتي (النوع الحالي) بعد ما نراعي «لغة الفيديو هي لغتك». المشغّل بيطبّقه على المحركين */
    fun applyToRuntime(had: Boolean, baseSkipped: Boolean): Boolean = TrPure.txSync(tx(), had, baseSkipped)

    // ===== (v1733 — المرحلة 2e) اللهجة: الكاتب الوحيد لمفتاحَي lang + conv_dialect =====
    /** فصحى ← lang=«فصحى» وconv_dialect فاضي · لهجة ← الاتنين بنفس الاسم */
    fun writeDialect(d: String) { val n = TrPure.normDialect(d); Cfg.put("lang", n.ifBlank { "فصحى" }); Cfg.put("conv_dialect", n); touch("lang", "conv_dialect") }

    /** هجرة لمرة واحدة (idempotent بعلم): مسح tr_section ونسخته في البروفايل — القسم بقى مشتق من tr_src */
    fun migrate() {
        try {
            if (Cfg.bool("mig_trstate_2a", false)) return
            Cfg.p.edit().remove("tr_section").remove("trp_tr_section").apply()
            Cfg.put("mig_trstate_2a", "1")
        } catch (e: Throwable) { LogStore.err("TrState:migrate", e) }
    }
}
