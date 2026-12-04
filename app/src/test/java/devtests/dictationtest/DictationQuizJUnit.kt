package devtests.dictationtest

import com.tttt.subtitler.DictationQuiz

/** (v1651) dictationtest — منطق تمرين الإملاء النقي: التطبيع والمطابقة متعددة التكرار والنسب والكلمات الناقصة/الزيادة. */
class DictationQuizJUnit {

    @org.junit.Test
    fun wordsNormalize() {
        org.junit.Assert.assertEquals(listOf("hello", "world"), DictationQuiz.words("Hello,  WORLD!"))
        org.junit.Assert.assertEquals(emptyList<String>(), DictationQuiz.words("... !!!"))
        org.junit.Assert.assertEquals(listOf("don't", "stop"), DictationQuiz.words("Don't stop"))
    }

    @org.junit.Test
    fun scoreExactAndPartial() {
        val full = DictationQuiz.score("the quick brown fox", "The quick brown fox.")
        org.junit.Assert.assertEquals(100, full.pct)
        org.junit.Assert.assertTrue(full.missing.isEmpty() && full.extra.isEmpty())

        val half = DictationQuiz.score("one two three four", "one two")
        org.junit.Assert.assertEquals(50, half.pct)
        org.junit.Assert.assertEquals(listOf("three", "four"), half.missing.sorted())
        org.junit.Assert.assertTrue(half.extra.isEmpty())

        val ex = DictationQuiz.score("one two", "one two three")
        org.junit.Assert.assertEquals(100, ex.pct)
        org.junit.Assert.assertEquals(listOf("three"), ex.extra)
    }

    @org.junit.Test
    fun scoreMultiSet() {   // التكرار بيتحسب: كلمة مكررة في الهدف محتاجة تكرارها في الكتابة
        val s = DictationQuiz.score("go go go", "go")
        org.junit.Assert.assertEquals(33, s.pct)
        org.junit.Assert.assertEquals(listOf("go"), s.missing)   // distinct — ناقص منها اتنين لكن بتتعرض مرة
        val s2 = DictationQuiz.score("go", "go go go")
        org.junit.Assert.assertEquals(100, s2.pct)
        org.junit.Assert.assertEquals(listOf("go"), s2.extra)
    }

    @org.junit.Test
    fun edgeAndGrade() {
        org.junit.Assert.assertEquals(100, DictationQuiz.score("...", "!!").pct)   // الاتنين بلا كلمات
        org.junit.Assert.assertEquals(0, DictationQuiz.score("...", "hello").pct)
        org.junit.Assert.assertEquals(0, DictationQuiz.score("a b c", "x y z").pct)
        org.junit.Assert.assertTrue(DictationQuiz.grade(96).startsWith("🏆"))
        org.junit.Assert.assertTrue(DictationQuiz.grade(85).startsWith("🌟"))
        org.junit.Assert.assertTrue(DictationQuiz.grade(70).startsWith("💪"))
        org.junit.Assert.assertTrue(DictationQuiz.grade(10).startsWith("🎧"))
    }
}
