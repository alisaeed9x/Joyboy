package devtests.listeningtest

import com.tttt.subtitler.ListeningQuiz
import com.tttt.subtitler.Sub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** (v1641) اختبار اختبار السماع: تأكيدات محتوى قاطعة — مش عدّادات. */
class ListeningQuizJUnit {
    private fun sub(orig: String, song: Boolean = false) = Sub(1.0, 3.0, orig, "", "", "", "", emptyList(), emptyList(), song, false)

    @org.junit.Test
    fun itemsFilterAndBuild() {
        val subs = listOf(
            sub("short"),                                     // قصير أوي → خارج
            sub("the cat sat on the mat today"),
            sub("a dog ran across the big field"),
            sub("birds are singing in the trees now"),
            sub("la la la la la la la la", true),             // أغنية → خارج
            sub("fish swim deep under the water")
        )
        val qs = ListeningQuiz.items(subs, 10, 5L)
        assertEquals(4, qs.size)   // ٤ جمل صالحة بس
        for (q in qs) {
            assertEquals(3, q.choices.size)
            assertTrue(q.answer in q.choices)
            assertEquals(3, q.choices.distinct().size)
            assertEquals(1000L, q.startMs); assertEquals(3000L, q.endMs)   // تحويل الثواني لمللي
            assertTrue(q.answer.length in 10..80)
        }
    }

    @org.junit.Test
    fun needsThreeGoodLines() {
        assertTrue(ListeningQuiz.items(listOf(sub("tiny"), sub("also tiny")), 5, 1L).isEmpty())
    }
}
