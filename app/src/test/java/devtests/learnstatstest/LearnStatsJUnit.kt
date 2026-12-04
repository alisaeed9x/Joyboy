package devtests.learnstatstest

import com.tttt.subtitler.LearnStats
import com.tttt.subtitler.WordBook
import org.junit.Assert.assertEquals
import java.util.Calendar

/** (v1626) اختبار توزيع الكلمات على الأيام: تأكيدات محتوى قاطعة — مش عدّادات. */
class LearnStatsJUnit {
    private fun tsOf(day: String): Long {   // "yyyy-MM-dd" → منتصف نهار اليوم ده بالتوقيت المحلي
        val p = day.split("-")
        val c = Calendar.getInstance(); c.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt(), 12, 0, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    @org.junit.Test
    fun wordsGroupByDay() {
        val e = listOf(
            WordBook.Entry("hello", "أهلا", "", tsOf("2026-12-04")),
            WordBook.Entry("world", "عالم", "", tsOf("2026-12-04")),
            WordBook.Entry("cat", "قطة", "", tsOf("2026-12-02")),
            WordBook.Entry("old", "قديم", "", 0L)   // ts بايظ بيتجاهل
        )
        val s = LearnStats.wordsByDay(e, "2026-12-04", 4)
        assertEquals(4, s.size)
        assertEquals("2026-12-01", s[0].first)
        assertEquals(1L, s[1].second)   // 12-02: قطة
        assertEquals(0L, s[2].second)   // 12-03: فاضي
        assertEquals(2L, s[3].second)   // 12-04: hello+world
    }

    @org.junit.Test
    fun recentWindow() {
        val now = tsOf("2026-12-04")
        val e = listOf(
            WordBook.Entry("a", "أ", "", now - 3 * 86_400_000L),    // جوّه الأسبوع
            WordBook.Entry("b", "ب", "", now - 10 * 86_400_000L)    // برّه
        )
        assertEquals(1, LearnStats.wordsRecent(e, 7, now))
        assertEquals(2, LearnStats.wordsRecent(e, 30, now))
    }
}
