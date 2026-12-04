package devtests.readertest

import com.tttt.subtitler.ReaderPage
import com.tttt.subtitler.Sub

/** (v1658) readertest — منطق صفحات وضع القراءة: الحدود والقص والتسميات. */
class ReaderPageJUnit {

    @org.junit.Test
    fun paging() {
        org.junit.Assert.assertEquals(0, ReaderPage.pageOf(0))
        org.junit.Assert.assertEquals(0, ReaderPage.pageOf(59))
        org.junit.Assert.assertEquals(1, ReaderPage.pageOf(60))
        org.junit.Assert.assertEquals(2, ReaderPage.pageOf(120))
        org.junit.Assert.assertEquals(0, ReaderPage.pageOf(-5))
        org.junit.Assert.assertEquals(0, ReaderPage.pageCount(0))
        org.junit.Assert.assertEquals(1, ReaderPage.pageCount(1))
        org.junit.Assert.assertEquals(1, ReaderPage.pageCount(60))
        org.junit.Assert.assertEquals(2, ReaderPage.pageCount(61))
        org.junit.Assert.assertEquals(25, ReaderPage.pageCount(1500))
    }

    @org.junit.Test
    fun ranges() {
        org.junit.Assert.assertEquals(0..59, ReaderPage.range(1500, 0))
        org.junit.Assert.assertEquals(60..119, ReaderPage.range(1500, 1))
        org.junit.Assert.assertEquals(1440..1499, ReaderPage.range(1500, 24))
        org.junit.Assert.assertEquals(1440..1499, ReaderPage.range(1500, 99))   // قص للآخر
        org.junit.Assert.assertEquals(0..59, ReaderPage.range(1500, -3))         // قص للأول
        org.junit.Assert.assertEquals(0..4, ReaderPage.range(5, 0))
        org.junit.Assert.assertTrue(ReaderPage.range(0, 0).isEmpty())
    }

    @org.junit.Test
    fun labels() {
        org.junit.Assert.assertEquals("صفحة 1 من 25", ReaderPage.label(1500, 0))
        org.junit.Assert.assertEquals("صفحة 25 من 25", ReaderPage.label(1500, 24))
        org.junit.Assert.assertEquals("", ReaderPage.label(0, 0))
    }

    @org.junit.Test
    fun searchContent() {   // (v1668) البحث: أصلي ومترجم، حالة-غير-حساسة، الحد
        val subs = listOf(
            Sub(0.0, 1.0, "Hello World", "أهلا بالعالم", "", "", "", emptyList(), emptyList(), false, false),
            Sub(1.0, 2.0, "goodbye", "مع السلامة", "", "", "", emptyList(), emptyList(), false, false),
            Sub(2.0, 3.0, "world again", "العالم تاني", "", "", "", emptyList(), emptyList(), false, false)
        )
        org.junit.Assert.assertEquals(listOf(0, 2), ReaderPage.search(subs, "WORLD"))
        org.junit.Assert.assertEquals(listOf(0), ReaderPage.search(subs, "أهلا"))
        org.junit.Assert.assertEquals(listOf(0, 2), ReaderPage.search(subs, "العالم"))   // في الترجمة كمان
        org.junit.Assert.assertEquals(emptyList<Int>(), ReaderPage.search(subs, ""))
        org.junit.Assert.assertEquals(listOf(0), ReaderPage.search(subs, "o", 1))   // الحد بيشتغل
    }
}
