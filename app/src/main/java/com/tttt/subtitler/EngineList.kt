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
        try { l.add(PaddlePlug) } catch (_: Throwable) {}   // (v1768) قراءة PP-OCR على الجهاز (ONNX): سريعة/دقيقة من مركز الموديلات — محرك بصري تالت
        try { if (SensePlug.available()) l.add(SensePlug) } catch (_: Throwable) {}   // (v1570) سينس فويس: متعدد اللغات، مكتباته بتتنزّل من المركز
        try { l.add(GtransPlug) } catch (_: Throwable) {}   // (v1904) جي ترانس: تفريغ بموديل التفريغ المخصوص + ترجمة بسياق
        l
    }
    /** المحرك التجريبي مخفي: بيظهر بس لما dev_engines = 1 */
    val ALL: List<EnginePlug> get() = if (Cfg.bool("dev_engines", false)) BASE + EchoPlug else BASE
}
