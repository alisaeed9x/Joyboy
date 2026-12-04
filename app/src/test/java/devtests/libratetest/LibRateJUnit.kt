package devtests.libratetest

import com.tttt.subtitler.LibRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse

/** (v1617) اختبار مخزن تقييم النجوم: تأكيدات محتوى قاطعة على parse/format/set — مش عدّادات. */
class LibRateJUnit {
    @org.junit.Test
    fun parseSkipsGarbage() {
        val m = LibRate.parse("f:a.mp4:100=5\nسطر بايظ\nf:b.mp4:200=x\nf:c.mp4:300=9\n=4\nf:d.mp4:400=3")
        assertEquals(2, m.size)   // بس الصحيح وفي المجال 1..5
        assertEquals(5, m["f:a.mp4:100"])
        assertEquals(3, m["f:d.mp4:400"])
        assertFalse(m.containsKey("f:c.mp4:300"))   // 9 بره المجال
    }

    @org.junit.Test
    fun roundTripKeepsOrder() {
        val m = linkedMapOf("f:a.mp4:100" to 4, "yt:abcdefghijk" to 2)
        val txt = LibRate.format(m)
        assertEquals("f:a.mp4:100=4\nyt:abcdefghijk=2", txt)
        assertEquals(m, LibRate.parse(txt))
    }

    @org.junit.Test
    fun setOverwriteClampRemove() {
        val m = LibRate.parse("f:a=3")
        LibRate.set(m, "f:a", 5)          // تحديث
        LibRate.set(m, "f:b", 9)          // بيتثبّت على 5
        LibRate.set(m, "f:a", 0)          // 0 = إزالة
        assertEquals(linkedMapOf("f:b" to 5), m)
    }
}
