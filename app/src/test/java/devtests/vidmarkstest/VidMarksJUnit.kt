package devtests.vidmarkstest

import com.tttt.subtitler.VidMarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** (v1613) اختبار علامات الفيديو: تأكيدات محتوى قاطعة على الدمج/الترتيب/التسلسل — مش عدّادات. */
class VidMarksJUnit {
    @org.junit.Test
    fun mergeReplacesNearbyAndSorts() {
        val list = ArrayList<VidMarks.Mark>()
        assertTrue(VidMarks.merge(list, VidMarks.Mark(60_000L, "أول", 1L)))
        assertTrue(VidMarks.merge(list, VidMarks.Mark(10_000L, "تاني", 2L)))
        // 61.5ث أقرب من ٥ ثواني للـ60ث ← تحديث مش إضافة
        assertFalse(VidMarks.merge(list, VidMarks.Mark(61_500L, "محدّثة", 3L)))
        assertEquals(2, list.size)
        // مرتبة بالزمن، والعلامة القريبة اتبدلت بالجديدة
        assertEquals(listOf(10_000L, 61_500L), list.map { it.ms })
        assertEquals("محدّثة", list[1].label)
        // 66.6ث أبعد من ٥ ثواني عن 61.5ث ← إضافة جديدة
        assertTrue(VidMarks.merge(list, VidMarks.Mark(66_600L, "تالتة", 4L)))
        assertEquals(3, list.size)
    }

    @org.junit.Test
    fun jsonRoundTrip() {
        val src = mapOf(
            "file:///a.mp4" to listOf(VidMarks.Mark(5_000L, "جملة «مهم»", 100L), VidMarks.Mark(90_000L, "تانية", 200L)),
            "content://b" to listOf(VidMarks.Mark(1_000L, "", 300L))
        )
        val back = VidMarks.fromJson(VidMarks.toJson(src))
        assertEquals(2, back.size)
        assertEquals(listOf(5_000L, 90_000L), back["file:///a.mp4"]!!.map { it.ms })
        assertEquals("جملة «مهم»", back["file:///a.mp4"]!![0].label)
        assertEquals(300L, back["content://b"]!![0].ts)
        assertTrue(back["content://b"]!![0].label.isEmpty())
    }

    @org.junit.Test
    fun exportTextContent() {   // (v1627) نص المشاركة: عنوان + سطر لكل علامة بالوقت والوصف
        val txt = VidMarks.exportText("فيلم", listOf(VidMarks.Mark(65_000, "جملة مهمة", 1L), VidMarks.Mark(9_000, "البداية", 2L)))
        org.junit.Assert.assertEquals("🔖 علامات «فيلم»\n01:05  ·  جملة مهمة\n00:09  ·  البداية", txt)
    }

    @org.junit.Test
    fun noteRoundTripAndOldJson() {   // (v1650) الملاحظة: بتتخزن وبتتصدّر، والـJSON القديم من غيرها بيفتح عادي
        val m = VidMarks.Mark(65000L, "جملة مهمة", 7L, "فتكرار 3 مرات")
        val txt = VidMarks.toJson(mapOf("k" to listOf(m)))
        val back = VidMarks.fromJson(txt).getValue("k")[0]
        org.junit.Assert.assertEquals(m, back)   // data class equality على note كمان
        val old = VidMarks.fromJson("{\"k\":[{\"ms\":1000,\"label\":\"قديمة\",\"ts\":1}]}").getValue("k")[0]
        org.junit.Assert.assertEquals("", old.note)
        val exp = VidMarks.exportText("فيلم", listOf(m))
        org.junit.Assert.assertTrue(exp.contains("01:05  ·  جملة مهمة"))
        org.junit.Assert.assertTrue(exp.contains("📝 فتكرار 3 مرات"))
        val noNote = VidMarks.exportText("فيلم", listOf(m.copy(note = "")))
        org.junit.Assert.assertFalse(noNote.contains("📝"))
    }
}
