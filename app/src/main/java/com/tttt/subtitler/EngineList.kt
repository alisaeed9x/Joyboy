package com.tttt.subtitler

/**
 * (v1519) خطة الفصل W5: قايمة المحركات المركّبة — التسجيل هنا بس.
 * إضافة/إزالة/إخفاء محرك = تعديل الملف ده بس؛ EngineRegistry مابيذكرش اسم أي محرك.
 */
object EngineList {
    /** كل المحركات المركّبة */
    val BASE: List<EnginePlug> = listOf(GemPlug, GroqPlug)
    /** المحرك التجريبي مخفي: بيظهر بس لما dev_engines = 1 */
    val ALL: List<EnginePlug> get() = if (Cfg.bool("dev_engines", false)) BASE + EchoPlug else BASE
}
