package devtests.subtoolstest

import com.tttt.subtitler.SubTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** (v1605) اختبار أدوات ملفات الترجمة: تأكيدات محتوى قاطعة (تحويل/إزاحة/تنضيف/دمج/ترميز) — مش عدّادات. */
class SubToolsJUnit {
    private val S1 = "1\n00:00:01,000 --> 00:00:03,500\nHello world\n\n2\n00:00:04,000 --> 00:00:06,000\n<i>Second</i> line\n\n"

    @org.junit.Test
    fun parseRoundTrip() {
        val ls = SubTools.parse(S1)
        assertEquals(2, ls.size)
        assertEquals(1.0, ls[0].start, 0.0001)
        assertEquals(3.5, ls[0].end, 0.0001)
        assertEquals("Hello world", ls[0].text)
        assertEquals("<i>Second</i> line", ls[1].text)
        val back = SubTools.parse(SubTools.toSrt(ls))
        assertEquals(ls.size, back.size)
        assertEquals(ls[0].text, back[0].text)
        assertEquals(ls[1].start, back[1].start, 0.0001)
        assertTrue(SubTools.toSrt(ls).contains("00:00:01,000 --> 00:00:03,500"))
    }

    @org.junit.Test
    fun shiftClampsAndDrops() {
        val ls = SubTools.parse(S1)
        val fwd = SubTools.shift(ls, 1.25)
        assertEquals(2.25, fwd[0].start, 0.0001)
        assertEquals(4.75, fwd[0].end, 0.0001)
        val back = SubTools.shift(ls, -5.0)
        // الجملة الأولى مدتها كانت 2.5ث ← بـ -5ث بتبقى سالبة فبتتشال؛ التانية بتتثبّت على الصفر
        assertEquals(1, back.size)
        assertEquals(0.0, back[0].start, 0.0001)
        assertEquals(1.0, back[0].end, 0.0001)
        assertEquals("<i>Second</i> line", back[0].text)
    }

    @org.junit.Test
    fun cleanStripsTagsAndHi() {
        val ls = listOf(
            SubTools.Line(0.0, 1.0, "<b>Bold</b> [APPLAUSE] ♪ text ♪"),
            SubTools.Line(1.0, 2.0, "[MUSIC PLAYING]"),
            SubTools.Line(2.0, 3.0, "   spaced   out  ")
        )
        val (c, removed) = SubTools.clean(ls)
        assertEquals(1, removed)
        assertEquals(2, c.size)
        assertEquals("Bold text", c[0].text)
        assertEquals("spaced out", c[1].text)
        assertFalse(c.any { it.text.contains("[") || it.text.contains("♪") || it.text.contains("<") })
    }

    @org.junit.Test
    fun mergeSortsAndDedups() {
        val a = listOf(SubTools.Line(1.0, 2.0, "أول"), SubTools.Line(5.0, 6.0, "تالت"))
        val b = listOf(SubTools.Line(3.0, 4.0, "تاني"), SubTools.Line(1.05, 2.0, "أول"))
        val m = SubTools.merge(a, b)
        assertEquals(3, m.size)
        assertEquals(listOf("أول", "تاني", "تالت"), m.map { it.text })
        assertEquals(listOf(1.0, 3.0, 5.0), m.map { it.start })
    }

    @org.junit.Test
    fun decodeSmartFixesCp1256() {
        val ar = "مرحبا بالعالم"
        val cp = ar.toByteArray(charset("windows-1256"))
        val (txt, fixed) = SubTools.decodeSmart(cp)
        assertTrue(fixed)
        assertEquals(ar, txt.lines().first { it.isNotBlank() }.trim())
        val utf = ar.toByteArray(Charsets.UTF_8)
        val (t2, f2) = SubTools.decodeSmart(utf)
        assertFalse(f2)
        assertTrue(t2.contains(ar))
    }
}
