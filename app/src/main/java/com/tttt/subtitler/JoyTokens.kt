package com.tttt.subtitler

/**
 * (v1869 — بطلب علي) هوية Joyboy الواحدة: مصدر واحد للألوان والمسافات والأنصاف والشفافية ومدد الحركة.
 *
 * القاعدة: AMOLED أسود + أسطح فحمية + كريمي/شامبين. ممنوع أزرق/سيان/بنفسجي/نيون.
 * أي شاشة أو مكوّن محتاج لون أو مسافة أو مدة حركة يقراها من هنا — مش من رقم مكتوب في مكانه.
 */
object JT {
    // ===== ألوان الهوية =====
    const val BG = 0xFF000000.toInt()          // خلفية AMOLED سوداء حقيقية
    const val SURF1 = 0xFF171717.toInt()       // سطح أساسي
    const val SURF2 = 0xFF222222.toInt()       // سطح ثانوي (كروت)
    const val SURF3 = 0xFF292929.toInt()       // سطح مرتفع (حوارات/شيتس)
    const val TEXT = 0xFFF4EFE6.toInt()        // نص أساسي
    const val TEXT2 = 0xFFB8B1A6.toInt()       // نص ثانوي
    const val CREAM = 0xFFE9D9BE.toInt()       // أكسنت كريمي
    const val CHAMP = 0xFFC9AE82.toInt()       // أكسنت شامبين
    const val DIVIDER = 0xFF38332D.toInt()     // فواصل وحدود
    const val DANGER = 0xFFD9806E.toInt()
    const val SUCCESS = 0xFF8FBF9F.toInt()

    // ===== مسافات (dp) =====
    const val S1 = 4; const val S2 = 8; const val S3 = 12; const val S4 = 16; const val S5 = 20; const val S6 = 24; const val S8 = 32

    // ===== أنصاف أقطار (dp) =====
    const val R_SM = 10; const val R_MD = 14; const val R_LG = 18; const val R_XL = 24

    // ===== شفافية الزجاج (0..255) =====
    const val A_GLASS = 0x1A          // تعبئة زجاجية خفيفة
    const val A_GLASS_STRONG = 0x2E   // تعبئة زجاجية أوضح (كبسولات/شيتس)
    const val A_BORDER = 0x26         // حدود زجاجية
    const val A_SCRIM = 0x99          // خلفية معتمة خلف الحوارات

    // ===== مدد الحركة (ms) — من السبيك =====
    const val M_PRESS = 120           // ضغط الزرار
    const val M_RELEASE = 180         // إفلات الزرار
    const val M_TAB = 250             // انتقال بين تبويبين
    const val M_CARD = 280            // ظهور كارت
    const val M_SHEET = 320           // قائمة سفلية
    const val M_DIALOG = 230          // حوار
    const val M_MINI = 340            // فتح/قفل الميني بلاير
    const val M_PAGE = 290            // انتقال صفحة

    /** (v1869) إعداد «تقليل الحركة» — لما يتشغّل مدد الحركة تبقى صفر (مفيش حركة غير ضرورية) */
    fun reduce(): Boolean = try { Cfg.bool("reduce_motion", false) } catch (_: Throwable) { false }   // نفس مفتاح «تقليل الحركة» الموجود في المظهر (v1409)

    /** مدة الحركة الفعلية بعد احترام «تقليل الحركة» */
    fun dur(ms: Int): Long = if (reduce()) 0L else ms.toLong()

    /** لون زجاجي فوق خلفية سوداء: تعبئة + حدود من نفس الهوية */
    fun glassFill(alpha: Int = A_GLASS): Int = (SURF2 and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)
    fun glassStroke(alpha: Int = A_BORDER, base: Int = TEXT): Int = (base and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)
}
