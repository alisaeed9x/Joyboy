package devtests.silskiptest

import com.tttt.subtitler.SilenceSkip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

/** (v1610) اختبار منطق تخطّي الصمت: تأكيدات محتوى قاطعة على gapEnd وsilencePct — مش عدّادات. */
class SilenceSkipJUnit {
    // مقاطع كلام: 10-20 · 35-50 · 80-90 (فجوات: 0→10، 20→35، 50→80، وبعد 90)
    private val SEGS = doubleArrayOf(10.0, 20.0, 35.0, 50.0, 80.0, 90.0)

    @org.junit.Test
    fun skipsLongGapsOnly() {
        // جوه فجوة 15ث (20→35) بعد أول 0.3ث منها ← يتخطّى لبداية الكلام الجاي
        assertEquals(35.0, SilenceSkip.gapEnd(SEGS, 25.0, 2.0)!!, 0.0001)
        assertEquals(35.0, SilenceSkip.gapEnd(SEGS, 34.9, 2.0)!!, 0.0001)
        // جوه الكلام ← مفيش تخطّي
        assertNull(SilenceSkip.gapEnd(SEGS, 15.0, 2.0))
        assertNull(SilenceSkip.gapEnd(SEGS, 85.0, 2.0))
        // بعد آخر كلام ← مفيش تخطّي (سيب الفيديو يخلص عادي)
        assertNull(SilenceSkip.gapEnd(SEGS, 95.0, 2.0))
    }

    @org.junit.Test
    fun respectsMinGapAndSettleTime() {
        // فجوة 1.5ث بس (أقل من الحد) ← ماتتخطّاش
        val tight = doubleArrayOf(0.0, 10.0, 11.5, 20.0)
        assertNull(SilenceSkip.gapEnd(tight, 10.5, 2.0))
        // أول 0.3ث من الفجوة بتتعزم (وقفة طبيعية بين جملتين) — التخطّي يبدأ بعدها
        assertNull(SilenceSkip.gapEnd(SEGS, 20.1, 2.0))
        assertEquals(35.0, SilenceSkip.gapEnd(SEGS, 20.4, 2.0)!!, 0.0001)
        // حد أعلى (5ث): الفجوة 15ث لسه بتتخطّى، بس فجوة 4ث لأ
        val four = doubleArrayOf(0.0, 10.0, 14.0, 20.0)
        assertNull(SilenceSkip.gapEnd(four, 12.0, 5.0))
        assertEquals(35.0, SilenceSkip.gapEnd(SEGS, 25.0, 5.0)!!, 0.0001)
    }

    @org.junit.Test
    fun leadingSilenceAndEmpty() {
        // صمت 10ث قبل أول كلمة ← يتخطّى لبداية أول كلام
        assertEquals(10.0, SilenceSkip.gapEnd(SEGS, 5.0, 2.0)!!, 0.0001)
        // بس مش من أول 0.3ث (بداية التشغيل الطبيعية)
        assertNull(SilenceSkip.gapEnd(SEGS, 0.1, 2.0))
        // مفيش مقاطع أصلًا ← null دايمًا
        assertNull(SilenceSkip.gapEnd(DoubleArray(0), 5.0, 2.0))
    }

    @org.junit.Test
    fun silencePctComputes() {
        // كلام = 10 + 15 + 10 = 35ث من فيديو 100ث ← صمت 65٪
        assertEquals(65, SilenceSkip.silencePct(SEGS, 100.0))
        assertEquals(0, SilenceSkip.silencePct(SEGS, 35.0))
        assertEquals(0, SilenceSkip.silencePct(SEGS, 0.0))
    }
}
