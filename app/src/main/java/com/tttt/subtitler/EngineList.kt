package com.tttt.subtitler

/**
 * (v1519) خطة الفصل W5: قايمة المحركات المركّبة — التسجيل هنا بس.
 * إضافة/إزالة/إخفاء محرك = تعديل الملف ده بس؛ EngineRegistry مابيذكرش اسم أي محرك.
 */
object EngineList {
    /** (bisect-C) نسخة اختبار bisect */
    val BASE: List<EnginePlug> by lazy {
        val l = ArrayList<EnginePlug>(4)
        try { l.add(GemPlug) } catch (_: Throwable) {}
        try { l.add(GroqPlug) } catch (_: Throwable) {}
        try { if (WhisperPlug.available()) l.add(WhisperPlug) } catch (_: Throwable) {}
        l
    }
    /** المحرك التجريبي مخفي: بيظهر بس لما dev_engines = 1 */
    val ALL: List<EnginePlug> get() = if (Cfg.bool("dev_engines", false)) BASE + EchoPlug else BASE
}
