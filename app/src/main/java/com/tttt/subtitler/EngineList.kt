package com.tttt.subtitler

/**
 * (v1519) خطة الفصل W5: قايمة المحركات المركّبة — التسجيل هنا بس.
 * إضافة/إزالة/إخفاء محرك = تعديل الملف ده بس؛ EngineRegistry مابيذكرش اسم أي محرك.
 */
object EngineList {
    /** كل المحركات المركّبة */
    val BASE: List<EnginePlug> by lazy {   // (v1543) كل محرك بيتهيأ لوحده جوه صيد: محرك ميت مايوقفش الباقي ولا فتح البرنامج (ويشبر مخفي لو مش arm64 زي v1532)
        val l = ArrayList<EnginePlug>(6)
        try { l.add(GemPlug) } catch (_: Throwable) {}
        try { l.add(GemVisPlug) } catch (_: Throwable) {}   // (v1556) 👁 جيميناي الوضع البصري
        try { l.add(GemHybPlug) } catch (_: Throwable) {}   // (v1556) 🎙+👁 جيميناي الوضع الهجين
        try { l.add(GroqPlug) } catch (_: Throwable) {}
        try { l.add(MoonPlug) } catch (_: Throwable) {}
        try { if (WhisperPlug.available()) l.add(WhisperPlug) } catch (_: Throwable) {}
        l
    }
    /** المحرك التجريبي مخفي: بيظهر بس لما dev_engines = 1 */
    val ALL: List<EnginePlug> get() = if (Cfg.bool("dev_engines", false)) BASE + EchoPlug else BASE
}
