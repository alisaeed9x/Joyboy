package devtests.clozetest

import com.tttt.subtitler.ClozeQuiz
import com.tttt.subtitler.WordBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

/** (v1634) اختبار اختبار الكلمة الناقصة: تأكيدات محتوى قاطعة — مش عدّادات. */
class ClozeQuizJUnit {
    private fun e(w: String) = WordBook.Entry(w, "معنى_$w", "", 1L)

    @org.junit.Test
    fun blankRespectsWordBoundaries() {
        assertEquals("I ـــــ you", ClozeQuiz.blank("I love you", "love"))
        assertEquals("ـــــ، قالها بهدوء", ClozeQuiz.blank("Love، قالها بهدوء", "love"))   // حالة الأحرف مش مؤثرة
        assertNull(ClozeQuiz.blank("I loved you", "love"))   // جزء من كلمة أطول ≠ ظهور
        assertNull(ClozeQuiz.blank("no match here", "love"))
    }

    @org.junit.Test
    fun itemsPickLinesWithAnswer() {
        val lines = listOf("the cat sat down", "a dog ran fast", "birds fly high")
        val entries = listOf(e("cat"), e("dog"), e("birds"))
        val qs = ClozeQuiz.items(lines, entries, 5, 7L)
        assertEquals(3, qs.size)
        for (q in qs) {
            assertTrue(q.line.contains("ـــــ"))
            assertEquals(3, q.choices.size)
            assertTrue(q.answer in q.choices)
            assertEquals(q.choices.distinct().size, q.choices.size)   // مفيش اختيار مكرر
        }
    }

    @org.junit.Test
    fun itemsNeedThreeWordsAndSkipMissingLines() {
        assertTrue(ClozeQuiz.items(listOf("x y z"), listOf(e("a"), e("b")), 5, 1L).isEmpty())   // أقل من ٣ كلمات
        val qs = ClozeQuiz.items(listOf("only cat here"), listOf(e("cat"), e("dog"), e("fish")), 5, 2L)
        assertEquals(1, qs.size)   // dog و fish ملهمش جملة → بيتخطّوا
        assertEquals("cat", qs[0].answer)
    }
}
