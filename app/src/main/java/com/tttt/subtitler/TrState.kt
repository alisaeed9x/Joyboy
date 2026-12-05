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

    /** هجرة لمرة واحدة (idempotent بعلم): مسح tr_section ونسخته في البروفايل — القسم بقى مشتق من tr_src */
    fun migrate() {
        try {
            if (Cfg.bool("mig_trstate_2a", false)) return
            Cfg.p.edit().remove("tr_section").remove("trp_tr_section").apply()
            Cfg.put("mig_trstate_2a", "1")
        } catch (e: Throwable) { LogStore.err("TrState:migrate", e) }
    }
}
