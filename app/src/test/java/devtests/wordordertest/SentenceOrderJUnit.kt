package devtests.wordordertest

import com.tttt.subtitler.SentenceOrder
import com.tttt.subtitler.DictationQuiz

/** (v1652) wordordertest — منطق لغز ترتيب الجملة: الخلط المضمون الاختلاف والتحقق. */
class SentenceOrderJUnit {

    @org.junit.Test
    fun shuffleDiffersFromOriginal() {
        for (seed in 0L..50L) {
            val out = SentenceOrder.shuffledWords("the quick brown fox jumps over", seed)
            org.junit.Assert.assertEquals(DictationQuiz.words("the quick brown fox jumps over").sorted(), out.sorted())   // نفس الكلمات
            org.junit.Assert.assertTrue(out != DictationQuiz.words("the quick brown fox jumps over"))   // بس مش نفس الترتيب
        }
        org.junit.Assert.assertEquals(listOf("alone"), SentenceOrder.shuffledWords("alone", 1L))
        org.junit.Assert.assertEquals(emptyList<String>(), SentenceOrder.shuffledWords("!!!", 1L))
    }

    @org.junit.Test
    fun checkOrder() {
        org.junit.Assert.assertTrue(SentenceOrder.check("I love this", listOf("i", "love", "this")))
        org.junit.Assert.assertFalse(SentenceOrder.check("I love this", listOf("love", "i", "this")))
        org.junit.Assert.assertFalse(SentenceOrder.check("I love this", listOf("i", "love")))
    }
}
