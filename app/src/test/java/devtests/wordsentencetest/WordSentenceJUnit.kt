package devtests.wordsentencetest

import com.tttt.subtitler.WordSentence

/** (v1654) wordsentencetest — منطق «كوّن جملة من كلماتك»: الاقتراح والتحقق والنِسب. */
class WordSentenceJUnit {

    @org.junit.Test
    fun promptPicks() {
        val p = WordSentence.prompt(listOf("ab", "apple", "banana", "apple", "cherry", "averyveryverylongword"), 3, 7L)
        org.junit.Assert.assertEquals(3, p.size)
        org.junit.Assert.assertTrue(p.all { it.length in 3..12 })
        org.junit.Assert.assertEquals(p.distinct().size, p.size)
        org.junit.Assert.assertEquals(emptyList<String>(), WordSentence.prompt(listOf("solo"), 3, 1L))
    }

    @org.junit.Test
    fun checkMatching() {
        val r = WordSentence.check(listOf("apple", "banana", "cherry"), "I ate an Apple and a cherry.")
        org.junit.Assert.assertEquals(listOf("apple", "cherry"), r.used)
        org.junit.Assert.assertEquals(listOf("banana"), r.missed)
        org.junit.Assert.assertEquals(66, r.pct)
        val none = WordSentence.check(listOf("apple"), "nothing here")
        org.junit.Assert.assertEquals(0, none.pct)
        val all = WordSentence.check(listOf("apple"), "apple pie")
        org.junit.Assert.assertEquals(100, all.pct)
        org.junit.Assert.assertEquals(0, WordSentence.check(emptyList(), "x").pct)
        // مطابقة كلمة كاملة: «cat» ما يتحسبش جوّه «category»
        val part = WordSentence.check(listOf("cat"), "the category is big")
        org.junit.Assert.assertEquals(0, part.pct)
    }

    @org.junit.Test
    fun grades() {
        org.junit.Assert.assertTrue(WordSentence.grade(100).startsWith("🏆"))
        org.junit.Assert.assertTrue(WordSentence.grade(66).startsWith("🌟"))
        org.junit.Assert.assertTrue(WordSentence.grade(50).startsWith("💪"))
        org.junit.Assert.assertTrue(WordSentence.grade(0).startsWith("✍"))
    }
}
