package com.tttt.subtitler

/**
 * (v1730 — المرحلة 2a) مالك القسم والمصدر: القسم (صوتي/بصري) مشتق من المصدر المخزّن (tr_src) — مفيش قيمة تانية.
 * الكاتب الوحيد لـtr_src هنا (setSource). tr_section اتشالت (كانت ذاكرة تفضيل بتخالف المصدر) وبتتمسح بهجرة لمرة واحدة.
 * القرارات النقية في TrPure (متختبرة في CI)، وده الغلاف اللي بيقرا/يكتب الإعدادات.
 */
object TrState {
    const val SRC_KEY = "tr_src"

    /** المصدر الفعلي دلوقتي: audio أو visual (hardsub القديم بيتطبّع بصري عند القراءة) */
    fun source(): String = SourceMode.get()

    /** القسم الظاهر = المصدر الفعلي (مشتق بس) */
    fun section(): String = TrPure.sectionOf(source())

    /** الكاتب الوحيد لـtr_src. القيمة بتتطبّع قبل الكتابة (hardsub/غريب ما بيتكتبوش) */
    fun setSource(src: String) { Cfg.put(SRC_KEY, TrPure.normSrc(src)) }

    /** تبديل القسم: بيظبط المصدر الفعلي على القسم (من غير أي مفتاح قسم منفصل). أي قيمة غير «visual» = صوتي */
    fun setSection(sec: String) { TrPure.srcForSection(sec, source())?.let { setSource(it) } }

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

    /** هجرة لمرة واحدة (idempotent بعلم): مسح tr_section ونسخته في البروفايل — القسم بقى مشتق من tr_src */
    fun migrate() {
        try {
            if (Cfg.bool("mig_trstate_2a", false)) return
            Cfg.p.edit().remove("tr_section").remove("trp_tr_section").apply()
            Cfg.put("mig_trstate_2a", "1")
        } catch (e: Throwable) { LogStore.err("TrState:migrate", e) }
    }
}
