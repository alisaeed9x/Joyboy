package com.tttt.subtitler

/**
 * (v2126 — مرحلة 3أ) الجلسة: المخ اللي بيعيش برّه شاشة المشغّل. الشريحة الأولى = لقطة الإعدادات (Conf).
 * المالك الوحيد لـCfg.snapshot() بتاع المشغّل. المشغّل (أي مشغّل) بيقرا اللقطة من هنا، فتفضل واحدة وقت التبديل بين المشغّلات.
 * الشرايح الجاية (الجمل والترجمة الحالية · lanes وبوابة البدء · آخر المشاهدات والأرشيف) هتتضاف هنا.
 */
object PlaySession {
    @Volatile private var snap: Conf? = null
    @Volatile private var at = 0L

    /** يبني لقطة إعدادات جديدة ويحفظها. ممكن يرمي استثناء (المنادي بيلتقطه) */
    fun refresh(): Conf {
        val nc = Cfg.snapshot()
        snap = nc; at = android.os.SystemClock.uptimeMillis()
        return nc
    }

    /** آخر لقطة (أو يبني واحدة لو لسه مفيش) */
    fun conf(): Conf = snap ?: refresh()

    /** عمر اللقطة بالمللي ثانية (كبير جدًا لو لسه مفيش لقطة) */
    fun ageMs(): Long = if (snap == null) Long.MAX_VALUE else android.os.SystemClock.uptimeMillis() - at
}
