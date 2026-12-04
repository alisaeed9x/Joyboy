package devtests.marathontest

import com.tttt.subtitler.Marathon
import com.tttt.subtitler.Sub
import com.tttt.subtitler.WordBook

/** (v1670) marathontest — منطق الماراثون: التنويع والتناوب والملخص. */
class MarathonJUnit {

    private fun sub(o: String, t: String) = Sub(0.0, 3.0, o, t, "", "", "", emptyList(), emptyList(), false, false)

    private val subs = (1..20).map { sub("sentence number " + it + " with word" + it + " inside it", "جملة رقم " + it + " فيها كلمة" + it) }
    private val entries = (1..12).map { WordBook.Entry("word" + it, "كلمة" + it, "", it.toLong()) }

    @org.junit.Test
    fun mixesKinds() {
        val qs = Marathon.build(subs, entries, 12, 42L)
        org.junit.Assert.assertEquals(12, qs.size)
        val kinds = qs.map { it.kind }.toSet()
        org.junit.Assert.assertTrue(kinds.size >= 3)   // على الأقل 3 أنواع في الخلطة
        for (q in qs) {
            org.junit.Assert.assertTrue(q.answer in q.choices)
            org.junit.Assert.assertEquals(q.choices.distinct().size, q.choices.size)
            if (q.kind == Marathon.KIND_LISTEN) org.junit.Assert.assertTrue(q.segStartMs >= 0)
        }
    }

    @org.junit.Test
    fun emptyData() {
        org.junit.Assert.assertTrue(Marathon.build(emptyList(), emptyList(), 10, 1L).isEmpty())
        // دفتر فاضي ← بس السماع والترجمة
        val noBook = Marathon.build(subs, emptyList(), 8, 2L)
        org.junit.Assert.assertTrue(noBook.isNotEmpty())
        org.junit.Assert.assertTrue(noBook.all { it.kind == Marathon.KIND_LISTEN || it.kind == Marathon.KIND_TRANS })
    }

    @org.junit.Test
    fun labelsAndSummary() {
        org.junit.Assert.assertEquals("🎯 أكمّل الجملة", Marathon.kindLabel(0))
        org.junit.Assert.assertEquals("🎧 سمعت إيه؟", Marathon.kindLabel(2))
        org.junit.Assert.assertTrue(Marathon.summary(10, 10).contains("🏆"))
        org.junit.Assert.assertTrue(Marathon.summary(2, 10).contains("💪"))
    }
}
