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
    @org.junit.Test
    fun parseVttSkipsHeadersAndNotes() {
        val vtt = "WEBVTT - title\n\nNOTE this is a note\nspanning two lines\n\nSTYLE\n::cue { color: #fff }\n\ncue-1\n00:00:01.000 --> 00:00:03.500 align:center\nHello <b>world</b>\n\n00:01:04.25 --> 00:01:06.000\nSecond line\n"
        val ls = SubTools.parse(vtt)
        assertEquals(2, ls.size)
        assertEquals(1.0, ls[0].start, 0.0001)
        assertEquals(3.5, ls[0].end, 0.0001)
        assertEquals("Hello <b>world</b>", ls[0].text)
        assertEquals(64.25, ls[1].start, 0.0001)
        assertEquals("Second line", ls[1].text)
        assertFalse(ls.any { it.text.contains("NOTE") || it.text.contains("STYLE") || it.text.contains("cue-1") })
    }

    @org.junit.Test
    fun parseAssStripsTagsAndSplits() {
        val ass = "[Script Info]\nTitle: test\n\n[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:01.00,0:00:03.50,Default,,0,0,0,,Hello{\\i1} world{\\i0}\nDialogue: 0,0:01:04.25,0:01:06.00,Default,,0,0,0,,First\\NSecond\nComment: 0,0:00:00.00,0:00:00.00,Default,,0,0,0,,ignored\n"
        val ls = SubTools.parse(ass)
        assertEquals(2, ls.size)
        assertEquals(1.0, ls[0].start, 0.0001)
        assertEquals(3.5, ls[0].end, 0.0001)
        assertEquals("Hello world", ls[0].text)
        assertEquals(64.25, ls[1].start, 0.0001)
        assertEquals("First\nSecond", ls[1].text)
        assertFalse(ls.any { it.text.contains("{") || it.text.contains("ignored") })
    }


    @org.junit.Test
    fun stretchScalesAndDrops() {   // (v1642) المطّ الزمني: كل الأزمنة × النسبة، الجمل الصفرية بتتشال، النسب الشاذة مرفوضة
        val l = listOf(SubTools.Line(10.0, 12.0, "أ"), SubTools.Line(0.1, 0.2, "ب"))
        val out = SubTools.stretch(l, 0.5)
        org.junit.Assert.assertEquals(2, out.size)
        org.junit.Assert.assertEquals(5.0, out[0].start, 0.0001)
        org.junit.Assert.assertEquals(6.0, out[0].end, 0.0001)
        org.junit.Assert.assertEquals("أ", out[0].text)
        org.junit.Assert.assertEquals(0.05, out[1].start, 0.0001)
        val same = SubTools.stretch(l, 3.0)   // بره المجال → يرجع زي ما هو
        org.junit.Assert.assertTrue(same === l)
        val dead = SubTools.stretch(listOf(SubTools.Line(-2.0, -1.0, "ق")), 1.0)   // كلها سالبة
        org.junit.Assert.assertTrue(dead.isEmpty())
    }

    @org.junit.Test
    fun reportContent() {   // (v1643) تقرير الجودة: الأرقام والتنبيهات مضبوطة
        val lines = listOf(
            SubTools.Line(0.0, 1.0, "abcdefghijabcdefghij"),      // 20 حرف/ث
            SubTools.Line(0.8, 1.4, "abcdefghijabcdefghijabcdefghij"),   // 50 حرف/ث ⚠ + متداخلة مع اللي قبلها
            SubTools.Line(20.0, 22.0, "سطر عادي")
        )
        val r = SubTools.report(lines).toMap()
        org.junit.Assert.assertEquals("3", r["عدد الجمل"])
        org.junit.Assert.assertEquals("00:22", r["بيمتد على"])
        org.junit.Assert.assertTrue(r.getValue("أسرع جملة (حرف/ثانية)").startsWith("50.0 ⚠"))
        org.junit.Assert.assertEquals("1 ⚠", r["جمل متداخلة زمنيًا"])
        org.junit.Assert.assertTrue(r.getValue("أكبر فجوة بلا كلام").contains("18.6 ث عند 00:20"))
        org.junit.Assert.assertEquals(listOf("الملف" to "فاضي"), SubTools.report(emptyList()))
    }

    @org.junit.Test
    fun mergeShortContent() {   // (v1644) الدمج: اللاصق بيتلم، البعيد/الطويل بيفضل
        val (out, n) = SubTools.mergeShort(listOf(
            SubTools.Line(0.0, 1.0, "أهلًا"),
            SubTools.Line(1.2, 2.0, "بيك"),                     // فجوة 0.2 → دمج
            SubTools.Line(5.0, 6.0, "سطر لوحده بعيد"),          // فجوة 3 → لأ
            SubTools.Line(6.1, 6.6, "t".repeat(70))              // طويل أوي → لأ
        ))
        org.junit.Assert.assertEquals(1, n)
        org.junit.Assert.assertEquals(3, out.size)
        org.junit.Assert.assertEquals("أهلًا بيك", out[0].text)
        org.junit.Assert.assertEquals(2.0, out[0].end, 0.0001)
        org.junit.Assert.assertEquals("سطر لوحده بعيد", out[1].text)
        org.junit.Assert.assertEquals(0, SubTools.mergeShort(emptyList()).second)
        val zero = SubTools.mergeShort(listOf(SubTools.Line(0.0, 7.0, "a"), SubTools.Line(7.1, 7.5, "b")))   // عرض مدمج > 6ث → لأ
        org.junit.Assert.assertEquals(0, zero.second)
    }

    @org.junit.Test
    fun toTextContent() {   // (v1645) النص المقروء: متصل، مرتّب، من غير تكرار متتالي
        val txt = SubTools.toText(listOf(
            SubTools.Line(2.0, 3.0, "التالت"),
            SubTools.Line(0.0, 1.0, "الأول"),
            SubTools.Line(1.0, 1.5, "الأول"),      // مكرر ورا نفسه → مرة واحدة
            SubTools.Line(1.6, 2.0, "  ")           // فاضي → بيتخطى
        ))
        org.junit.Assert.assertEquals("الأول التالت", txt)
        org.junit.Assert.assertEquals("", SubTools.toText(emptyList()))
        org.junit.Assert.assertEquals("سطر\nسطرين؟", SubTools.toText(listOf(SubTools.Line(0.0, 1.0, "سطر\nسطرين؟"))).replace(" ", " ", 1))
    }

    @org.junit.Test
    fun splitLongContent() {   // (v1646) التقسيم: الطويل بيتقسم عند الترقيم، القصير بيفضل، الزمن متناسب
        val long = SubTools.Line(0.0, 10.0, "a".repeat(40) + ". " + "b".repeat(40))   // 82 حرف → تقسيم
        val (out, n) = SubTools.splitLong(listOf(long, SubTools.Line(20.0, 22.0, "قصير")))
        org.junit.Assert.assertEquals(1, n)
        org.junit.Assert.assertEquals(3, out.size)
        org.junit.Assert.assertEquals("a".repeat(40) + ".", out[0].text)
        org.junit.Assert.assertEquals("b".repeat(40), out[1].text)
        org.junit.Assert.assertEquals(0.0, out[0].start, 0.0001)
        org.junit.Assert.assertEquals(10.0, out[1].end, 0.0001)
        org.junit.Assert.assertTrue(out[0].end in 4.5..5.5)   // النصين شبه متساويين → قسمة قريبة من النص
        org.junit.Assert.assertEquals("قصير", out[2].text)
        org.junit.Assert.assertEquals(0, SubTools.splitLong(listOf(SubTools.Line(0.0, 3.0, "قصير"))).second)
        val wide = SubTools.splitLong(listOf(SubTools.Line(0.0, 7.0, "ab")))   // قصير حروفًا لكن طويل زمنًا بلا ترقيم/مسافة → يفضل
        org.junit.Assert.assertEquals(0, wide.second)
    }

    @org.junit.Test
    fun replaceTextContent() {   // (v1647) الاستبدال: كل الضربات في الجملة الواحدة، العدّ بالجمل المتأثرة، والفاضي/المتطابق مرفوض
        val (out, n) = SubTools.replaceText(listOf(
            SubTools.Line(0.0, 1.0, "John و John أخوات"),
            SubTools.Line(1.0, 2.0, "مفيهوش حاجة")
        ), "John", "جون")
        org.junit.Assert.assertEquals(1, n)
        org.junit.Assert.assertEquals("جون و جون أخوات", out[0].text)
        org.junit.Assert.assertEquals("مفيهوش حاجة", out[1].text)
        org.junit.Assert.assertEquals(0, SubTools.replaceText(listOf(SubTools.Line(0.0, 1.0, "x")), "", "y").second)
        org.junit.Assert.assertEquals(0, SubTools.replaceText(listOf(SubTools.Line(0.0, 1.0, "x")), "q", "q").second)
    }
}
