package devtests.wordbooktest

import com.tttt.subtitler.WordBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/** (v1611) اختبار القاموس الفوري ودفتر الكلمات: تأكيدات محتوى قاطعة على تنضيف الكلمات والتصدير — مش عدّادات. */
class WordBookJUnit {
    @org.junit.Test
    fun cleanWordStripsPunctuation() {
        assertEquals("hello", WordBook.cleanWord("  hello, "))
        assertEquals("it's", WordBook.cleanWord("«it's»"))
        assertEquals("مرحبا", WordBook.cleanWord("مرحبا!"))
        assertEquals("", WordBook.cleanWord("42"))
        assertEquals("", WordBook.cleanWord("a"))
        assertEquals("", WordBook.cleanWord("..."))
    }

    @org.junit.Test
    fun wordsOfDedupesCaseInsensitiveKeepsFirst() {
        val ws = WordBook.wordsOf("The cat, and THE dog! the end.")
        assertEquals(listOf("The", "cat", "and", "dog", "end"), ws)   // THE وthe اتشالوا (تكرار بحالة أحرف مختلفة — أول ظهور بس اللي بيفضل)
        // عربي بيشتغل برضه
        assertEquals(listOf("مرحبا", "يا", "عالم"), WordBook.wordsOf("مرحبا يا عالم"))
        // سطر فاضي ← قايمة فاضية
        assertTrue(WordBook.wordsOf("   ").isEmpty())
    }

    @org.junit.Test
    fun wordsOfCapsAtForty() {
        val line = (1..60).joinToString(" ") { "word$it" }
        assertEquals(40, WordBook.wordsOf(line).size)
        assertEquals("word1", WordBook.wordsOf(line).first())
    }

    @org.junit.Test
    fun exportTextFormat() {
        val list = listOf(
            WordBook.Entry("hello", "أهلا", "Hello world", 1L),
            WordBook.Entry("cat", "قطة", "", 2L)
        )
        val txt = WordBook.exportText(list)
        assertEquals("hello = أهلا   ·   «Hello world»\ncat = قطة", txt)
    }
}
