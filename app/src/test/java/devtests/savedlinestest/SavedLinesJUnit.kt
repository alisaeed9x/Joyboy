package devtests.savedlinestest

import com.tttt.subtitler.SavedLines

/** (v1664) savedlinestest — منطق الجمل المحفوظة: الإضافة والتحديث والجولة JSON والتصدير. */
class SavedLinesJUnit {

    private fun line(o: String, ms: Long = 1000L) = SavedLines.Line("content://v", "فيلم", ms, o, "ترجمة", 5L)

    @org.junit.Test
    fun putDedupAndReject() {
        val l = ArrayList<SavedLines.Line>()
        org.junit.Assert.assertTrue(SavedLines.put(l, line("Hello world")))
        org.junit.Assert.assertTrue(SavedLines.put(l, line("Second one")))
        org.junit.Assert.assertEquals("Second one", l[0].original)   // الأحدث فوق
        org.junit.Assert.assertFalse(SavedLines.put(l, line("Hello world", 1500L)))   // نفس الجملة ±ثانية ← تحديث
        org.junit.Assert.assertEquals(2, l.size)
        org.junit.Assert.assertEquals(1500L, l[1].startMs)
        org.junit.Assert.assertFalse(SavedLines.put(l, line("  ")))   // فاضي مرفوض
    }

    @org.junit.Test
    fun jsonRoundTripAndExport() {
        val src = arrayListOf(line("«Hello» world & كلام"))
        val back = SavedLines.fromJson(SavedLines.toJson(src))
        org.junit.Assert.assertEquals(src, back)
        val exp = SavedLines.exportText(back)
        org.junit.Assert.assertTrue(exp.contains("📌 جمل محفوظة (1)"))
        org.junit.Assert.assertTrue(exp.contains("«Hello» world & كلام"))
        org.junit.Assert.assertTrue(exp.contains("🎬 فيلم · 00:01"))
        org.junit.Assert.assertTrue(SavedLines.fromJson("[]").isEmpty())
    }
}
