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

/**
 * (v2127 — مرحلة 3ب) حالة الجمل الحالية (القايمة ومصفوفات البحث الثنائي وفصل الحوار عن الأصوات والجملة الظاهرة).
 * كلاس مستقل عن شاشة المشغّل: الشاشة بتمسك نسخة منه وبتقرا وتكتب فيه، فمسك النسخة دي لمشغّل تاني (تسليم عند التبديل — مرحلة 11) بقى ممكن.
 */
class SentenceState {
    @Volatile var list: List<Sub> = emptyList()
    @Volatile var starts = LongArray(0)
    @Volatile var ends = LongArray(0)
    @Volatile var spMap = IntArray(0)
    @Volatile var spStarts = LongArray(0)
    @Volatile var spEnds = LongArray(0)
    @Volatile var sdMap = IntArray(0)
    @Volatile var sdStarts = LongArray(0)
    @Volatile var sdEnds = LongArray(0)
    @Volatile var curIdx = -1
    @Volatile var curKey = ""
    @Volatile var lastRefresh = 0L
}
