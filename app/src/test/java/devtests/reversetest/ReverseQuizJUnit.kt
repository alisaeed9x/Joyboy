package devtests.reversetest

import com.tttt.subtitler.ReverseQuiz
import com.tttt.subtitler.WordBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** (v1635) اختبار الاختبار العكسي: تأكيدات محتوى قاطعة — مش عدّادات. */
class ReverseQuizJUnit {
    private fun e(w: String, m: String) = WordBook.Entry(w, m, "", 1L)

    @org.junit.Test
    fun itemsHaveAnswerAmongFour() {
        val entries = listOf(e("cat", "قطة"), e("dog", "كلب"), e("bird", "عصفورة"), e("fish", "سمكة"), e("lion", "أسد"))
        val qs = ReverseQuiz.items(entries, 10, 9L)
        assertEquals(5, qs.size)
        for (q in qs) {
            assertEquals(4, q.choices.size)
            assertTrue(q.answer in q.choices)
            assertEquals(4, q.choices.distinct().size)   // مفيش اختيار مكرر
        }
    }

    @org.junit.Test
    fun needsFourWords() {
        assertTrue(ReverseQuiz.items(listOf(e("a", "أ"), e("b", "ب"), e("c", "ج")), 5, 1L).isEmpty())
    }
}
