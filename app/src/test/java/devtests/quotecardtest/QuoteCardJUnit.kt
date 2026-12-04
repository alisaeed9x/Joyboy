package devtests.quotecardtest

import com.tttt.subtitler.QuoteCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** (v1615) اختبار تقسيم أسطر كارت المشاركة: تأكيدات محتوى قاطعة — مش عدّادات. */
class QuoteCardJUnit {
    @org.junit.Test
    fun wrapsGreedyByWords() {
        // كل سطر ≤ ١٠ حروف، والكلمات مابتتكسرش
        val ls = QuoteCard.wrap("aa bb cc dd ee", 10)
        assertEquals(listOf("aa bb cc", "dd ee"), ls)
        assertTrue(ls.all { it.length <= 10 })
        // عربي بنفس القواعد
        assertEquals(listOf("مرحبا يا", "عالم"), QuoteCard.wrap("مرحبا يا عالم", 9))
        // نص قصير = سطر واحد
        assertEquals(listOf("قصير"), QuoteCard.wrap("قصير", 10))
        // فاضي = قايمة فاضية
        assertTrue(QuoteCard.wrap("   ", 10).isEmpty())
    }

    @org.junit.Test
    fun splitsOverlongWordByChars() {
        // كلمة أطول من الحد بتتقسم حرفيًا، وباقي الكلمات على سطورها
        val ls = QuoteCard.wrap("ok abcdefghijkl end", 5)
        assertEquals(listOf("ok", "abcde", "fghij", "kl", "end"), ls)
        assertTrue(ls.all { it.length <= 5 })
    }
}
