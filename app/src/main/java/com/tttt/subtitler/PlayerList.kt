package com.tttt.subtitler

/**
 * (v2124) قايمة المشغّلات المركّبة — التسجيل هنا بس (زي EngineList).
 * إضافة/إزالة/إخفاء مشغّل = تعديل الملف ده بس؛ PlayerRegistry مابيذكرش اسم أي مشغّل.
 */
object PlayerList {
    /** (v2129) المشغّل الافتراضي لما إعداد player_id مايكونش اتحدد (بيتغيّر من 🎬 المشغّلات) */
    const val DEFAULT_ID = "nvlite"

    val BASE: List<PlayerPlug> by lazy {
        val l = ArrayList<PlayerPlug>(4)
        try { l.add(ClassicPlayerPlug) } catch (_: Throwable) {}   // المشغّل الأساسي لازم يفضل أول واحد (هو الاحتياطي)
        try { l.add(NvLitePlug) } catch (_: Throwable) {}   // (v2129) مشغّل Lite
        l
    }
}
