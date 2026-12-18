package com.tttt.subtitler

/**
 * (v1519) خطة الفصل W5: قايمة المحركات المركّبة — التسجيل هنا بس.
 * إضافة/إزالة/إخفاء محرك = تعديل الملف ده بس؛ EngineRegistry مابيذكرش اسم أي محرك.
 */
object EngineList {
    /** كل المحركات المركّبة */
    val BASE: List<EnginePlug> by lazy {   // (v1543) كل محرك بيتهيأ لوحده جوه صيد: محرك ميت مايوقفش الباقي ولا فتح البرنامج
        val l = ArrayList<EnginePlug>(6)
        try { l.add(GemPlug) } catch (_: Throwable) {}
        try { l.add(GroqPlug) } catch (_: Throwable) {}
        try { l.add(FrameTextPlug) } catch (_: Throwable) {}   // (v1761) قراءة الهاردسب بـ ML Kit (بديل OCR) — ترجمتها عبر TrRouter
        try { if (SensePlug.available()) l.add(SensePlug) } catch (_: Throwable) {}   // (v1570) سينس فويس: متعدد اللغات، مكتباته بتتنزّل من المركز
        try { if (SysAsrPlug.available()) l.add(SysAsrPlug) } catch (_: Throwable) {}   // (v2067) تعرّف النظام: خدمة التعرّف المدمجة في أندرويد 13+، مجاني من غير مفتاح
        try { l.add(GtransPlug) } catch (_: Throwable) {}
        try { l.add(YtPlug) } catch (_: Throwable) {}   // (v2069) محرك اليوتيوب: بيبعت رابط الفيديو لجوجل — بيظهر لما فيديو يوتيوب يكون مفتوح   // (v1904) جي ترانس: تفريغ بموديل التفريغ المخصوص + ترجمة بسياق
        l
    }
    /** المحرك التجريبي مخفي: بيظهر بس لما dev_engines = 1 */
    val ALL: List<EnginePlug> get() = if (Cfg.bool("dev_engines", false)) BASE + EchoPlug else BASE

    /** (v2032 — طلب علي) جي ترانس بيشتغل على قايمة مفاتيح جيميناي نفسها: نفس الـAPI ونفس الهيدر ونفس الكوتة.
     *  الحقن هنا (مش جوه ملف المحرك) عشان بوابة فصل المحركات تفضل شغالة: Eng*.kt مايذكرش محرك تاني. */
    init { try { KeysSource.put("gtrans", GemPlug.keys); KeysSource.put("ytgem", GemPlug.keys) } catch (_: Throwable) {} }
}
