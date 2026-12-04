package devtests.vidstatstest

import com.tttt.subtitler.VidStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** (v1614) اختبار إحصائيات المشاهدة: تأكيدات محتوى قاطعة على التجميع/الأسبوع/الأكثر مشاهدة/التنسيق — مش عدّادات. */
class VidStatsJUnit {
    @org.junit.Test
    fun addAndSpan() {
        val st = VidStats.Store()
        VidStats.addSec(st, "2026-12-04", "a", "فيلم أ", 100)
        VidStats.addSec(st, "2026-12-04", "a", "فيلم أ", 50)
        VidStats.addSec(st, "2026-12-03", "b", "فيلم ب", 200)
        VidStats.addSec(st, "2026-11-20", "c", "", 999)
        assertEquals(150L, VidStats.spanSec(st, "2026-12-04", 1))
        assertEquals(350L, VidStats.spanSec(st, "2026-12-04", 7))
        assertEquals(1349L, st.days.values.sum())
        // مدخلات صفر/سالبة ماتتحسبش
        VidStats.addSec(st, "2026-12-04", "a", "فيلم أ", 0)
        VidStats.addSec(st, "2026-12-04", "a", "فيلم أ", -5)
        assertEquals(150L, VidStats.spanSec(st, "2026-12-04", 1))
    }

    @org.junit.Test
    fun topAndTitles() {
        val st = VidStats.Store()
        VidStats.addSec(st, "2026-12-04", "k1", "الأول", 10)
        VidStats.addSec(st, "2026-12-04", "k2", "التاني", 300)
        VidStats.addSec(st, "2026-12-04", "k3", "", 100)
        val top = VidStats.topVids(st, 2)
        assertEquals(2, top.size)
        assertEquals("التاني" to 300L, top[0])
        assertEquals("k3" to 100L, top[1])   // مفيش عنوان ← المفتاح
    }

    @org.junit.Test
    fun fmtDurShapes() {
        assertEquals("أقل من دقيقة", VidStats.fmtDur(59))
        assertEquals("45 د", VidStats.fmtDur(2700))
        assertEquals("2 س", VidStats.fmtDur(7200))
        assertEquals("2 س 15 د", VidStats.fmtDur(8100))
    }

    @org.junit.Test
    fun jsonRoundTrip() {
        val st = VidStats.Store()
        VidStats.addSec(st, "2026-12-04", "file:///فيلم.mp4", "فيلم «عربي»", 77)
        val back = VidStats.Store()
        VidStats.fromJson(VidStats.toJson(st), back)
        assertEquals(77L, VidStats.spanSec(back, "2026-12-04", 1))
        assertEquals(listOf("فيلم «عربي»" to 77L), VidStats.topVids(back, 5))
        assertTrue(VidStats.toJson(back).contains("2026-12-04"))
    }
}
