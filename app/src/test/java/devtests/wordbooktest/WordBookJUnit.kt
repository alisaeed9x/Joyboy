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
    @org.junit.Test
    fun freqTopOrdersExcludesCaps() {
        val lines = listOf("The cat sat", "the cat ran", "CAT slept", "and the dog")
        val top = WordBook.freqTop(lines, setOf("dog"), 10)
        assertEquals(6, top.size)   // dog اتستبعد (موجود في الدفتر)
        assertEquals("the" to 3, top[0])   // الأكثر تكرارًا الأول، بصيغة الحرف الصغير
        assertEquals("cat" to 3, top[1])
        assertEquals(0, top.count { it.first.equals("dog", ignoreCase = true) })
        // cap بيتحترم
        assertEquals(2, WordBook.freqTop(lines, emptySet(), 2).size)
        // صيغة الحرف الصغير بتتفضّل حتى لو الكلمة ظهرت كبيرة الأول
        assertEquals("apple" to 2, WordBook.freqTop(listOf("Apple pie apple"), emptySet(), 5)[0])
        // قايمة فاضية ← قايمة فاضية
        assertTrue(WordBook.freqTop(emptyList(), emptySet(), 10).isEmpty())
    }


    @org.junit.Test
    fun srcTaggingAndFilter() {   // (v1630) علامة الفيديو المصدر: افتراضي فاضي + فلترة بالمصدر
        val a = com.tttt.subtitler.WordBook.Entry("hello", "أهلا", "", 1L)
        org.junit.Assert.assertEquals("", a.src)   // المدخلات القديمة من غير مصدر
        val b = a.copy(src = "فيلم")
        val list = listOf(a, b, b.copy(word = "cat"))
        val f = com.tttt.subtitler.WordBook.bySrc(list, "فيلم")
        org.junit.Assert.assertEquals(2, f.size)
        org.junit.Assert.assertTrue(f.all { it.src == "فيلم" })
    }

    @org.junit.Test
    fun csvExportCleansSemicolons() {   // (v1640) سطر لكل كلمة بأربع خانات، والفواصل المنقوطة جوه النص بتتعقّم
        val list = listOf(com.tttt.subtitler.WordBook.Entry("hello", "أهلا; سلام", "said: hi; bye", 1L, "فيلم"))
        org.junit.Assert.assertEquals("hello;أهلا؛ سلام;said: hi؛ bye;فيلم", com.tttt.subtitler.WordBook.exportCsv(list))
        org.junit.Assert.assertEquals("", com.tttt.subtitler.WordBook.exportCsv(emptyList()))
    }
}
