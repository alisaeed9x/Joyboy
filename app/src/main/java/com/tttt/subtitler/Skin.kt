package com.tttt.subtitler

import android.view.animation.Interpolator

/**
 * (v907) السكنات اتمسحت (الأصلي · ويندوز 11 · فقاعي · حاد · هادئ · iOS · XP · أموليد + أصواتها).
 * فاضل شكل واحد ثابت = حركة MeeTube (MtGlass). الأدوات دي مجرد pass-through عشان نقط الاستدعاء القديمة تفضل شغّالة؛
 * مفيش لا اختيار سكن ولا سكن مخزّن. (تخطيطات التلفزيون TvSkin ملهاش علاقة — لسه زي ما هي.)
 */
object Skins {
    /**
     * (v1869 — هوية علي) كل مدد الحركة في التطبيق بتعدّي من هنا، فده المكان الوحيد اللي بيحكم الحركة:
     * - «تقليل الحركة» في الإعدادات = صفر (مفيش أنيميشن غير ضروري).
     * - المدد القصيرة بتتقص على مدى السبيك: ضغط 100–140 · إفلات 160–200 · تبويب/حوار 220–260 · كارت/صفحة 280–320 · شيت/ميني 320–380.
     * - أي حركة طويلة (أكتر من 400) بتسيب زي ما هي (مؤشرات/خلفيات متحركة).
     */
    fun dur(ms: Long): Long {
        if (JT.reduce()) return 0L
        val d = ms.coerceAtLeast(60L)
        return when {
            d <= 140L -> d.coerceIn(100L, 140L)
            d <= 200L -> d.coerceIn(160L, 200L)
            d <= 260L -> d.coerceIn(220L, 260L)
            d <= 320L -> d.coerceIn(280L, 320L)
            d <= 400L -> d.coerceIn(320L, 380L)
            else -> d
        }
    }
    fun rad(r: Int): Int = r
    /** (v1203) من غير ارتداد (Overshoot) — منحنى ease-out طويل: بيبدأ سريع ويهدى لحد ما يستقر. الـtension متساب عشان نقط الاستدعاء القديمة. */
    @Suppress("UNUSED_PARAMETER")
    fun interp(tension: Float): Interpolator = MtGlass.EXPO_OUT
    fun icon(name: String): String = name
}
