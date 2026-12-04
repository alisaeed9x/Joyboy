package devtests.transquiztest

import com.tttt.subtitler.TransQuiz
import com.tttt.subtitler.Sub

/** (v1659) transquiztest — منطق اختبار الترجمة: الفلترة والمشتتات والإجابة داخل الاختيارات. */
class TransQuizJUnit {

    private fun sub(o: String, t: String, song: Boolean = false) =
        Sub(0.0, 2.0, o, t, "", "", "", emptyList(), emptyList(), song, false)

    private val pool = listOf(
        sub("The rain falls softly tonight", "المطر بينزل بهدوء الليلة"),
        sub("She opened the little wooden door", "فتحت الباب الخشبي الصغير"),
        sub("Nobody knew where he had gone", "محدش كان عارف راح فين"),
        sub("♪ la la la music line ♪", "♪ ميوزيك ♪", song = true),
        sub("Short", "قصير"),                                   // أصل قصير → مرفوض
        sub("Same same same same same", "Same same same same same")   // ترجمة = أصل → مرفوض
    )

    @org.junit.Test
    fun itemsBuilt() {
        val qs = TransQuiz.items(pool, 5, 42L)
        org.junit.Assert.assertEquals(3, qs.size)   // الـ3 الصالحين بس
        for (q in qs) {
            org.junit.Assert.assertEquals(3, q.choices.size)
            org.junit.Assert.assertTrue(q.answer in q.choices)
            org.junit.Assert.assertEquals(q.choices.distinct().size, q.choices.size)   // من غير تكرار
            org.junit.Assert.assertNotEquals(q.answer, q.original)
        }
    }

    @org.junit.Test
    fun tooFewValid() {
        org.junit.Assert.assertTrue(TransQuiz.items(listOf(sub("hello there friend", "أهلا يا صاحبي")), 5, 1L).isEmpty())
        org.junit.Assert.assertTrue(TransQuiz.items(emptyList(), 5, 1L).isEmpty())
    }
}
