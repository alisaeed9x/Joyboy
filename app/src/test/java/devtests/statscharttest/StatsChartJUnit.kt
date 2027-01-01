package devtests.statscharttest

import com.tttt.subtitler.StatsChart
import com.tttt.subtitler.VidStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** (v1619) اختبار سلسلة الأيام ومقياس الأعمدة: تأكيدات محتوى قاطعة — مش عدّادات. */
class StatsChartJUnit {
    @org.junit.Test
    fun seriesOrderedOldestFirst() {
        val st = VidStats.Store()
        st.days["2026-12-04"] = 600; st.days["2026-12-01"] = 120
        val s = VidStats.series(st, "2026-12-04", 4)
        assertEquals(4, s.size)
        assertEquals("2026-12-01", s[0].first)   // الأقدم أولًا
        assertEquals("2026-12-04", s[3].first)   // endDay آخر عنصر
        assertEquals(120L, s[0].second)
        assertEquals(0L, s[1].second)            // يوم مفقود = صفر مش بيتخطّى
        assertEquals(600L, s[3].second)
    }

    @org.junit.Test
    fun seriesAcrossMonthBoundary() {
        val s = VidStats.series(VidStats.Store(), "2026-03-02", 3)
        assertEquals(listOf("2026-02-28", "2026-03-01", "2026-03-02"), s.map { it.first })   // 2026 مش كبيسة
    }

    @org.junit.Test
    fun barHeightsScale() {
        val h = StatsChart.barHeights(listOf(0L, 50L, 100L, 1L), 100)
        assertEquals(0, h[0])
        assertEquals(50, h[1])
        assertEquals(100, h[2])      // الأعلى = maxPx
        assertTrue(h[3] >= 3)        // قيمة صغيرة غير صفرية لسه بتبان
        val z = StatsChart.barHeights(listOf(0L, 0L), 100)
        assertTrue(z.all { it == 0 })   // مفيش قسمة على صفر
    }
}
