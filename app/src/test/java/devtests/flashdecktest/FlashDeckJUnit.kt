package devtests.flashdecktest

import com.tttt.subtitler.FlashDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** (v1624) اختبار خلط البطاقات ونصوص التقدم: تأكيدات محتوى قاطعة — مش عدّادات. */
class FlashDeckJUnit {
    @org.junit.Test
    fun orderIsDeterministicPermutation() {
        val a = FlashDeck.order(10, 42L)
        assertEquals(FlashDeck.order(10, 42L), a)                 // نفس البذرة = نفس الترتيب
        assertEquals((0 until 10).toSet(), a.toSet())             // كل الأرقام مرة واحدة
        assertTrue(FlashDeck.order(10, 1L) != a || FlashDeck.order(10, 2L) != a)   // بذور مختلفة بتخلط مختلف
    }

    @org.junit.Test
    fun progressAndSummary() {
        assertEquals("البطاقة 3 من 20", FlashDeck.progress(2, 20))
        assertEquals("خلّصت المراجعة! عارف 7 من 10 — ممتاز 🎉", FlashDeck.summary(7, 10))
        assertEquals("خلّصت المراجعة! عارف 2 من 10 — راجعهم تاني 💪", FlashDeck.summary(2, 10))
    }
}
