package devtests.lyricstest

import com.tttt.subtitler.Lyrics
import com.tttt.subtitler.Sub
import org.junit.Assert.assertEquals

/** (v1629) اختبار تجميع كلمات الأغاني: تأكيدات محتوى قاطعة — مش عدّادات. */
class LyricsJUnit {
    private fun sub(orig: String, tr: String, song: Boolean) = Sub(0.0, 1.0, orig, tr, "", "", "", emptyList(), emptyList(), song, false)

    @org.junit.Test
    fun collectsOnlySongsInOrder() {
        val subs = listOf(sub("talk", "كلام", false), sub("la la", "لا لا", true), sub("more talk", "كلام تاني", false), sub("hey oh", "", true))
        assertEquals(listOf("لا لا", "hey oh"), Lyrics.lines(subs))   // الأصل بيستخدم لو الترجمة فاضية
    }

    @org.junit.Test
    fun skipsEmptyAndConsecutiveDuplicates() {
        val subs = listOf(sub("  ", " ", true), sub("chorus", "لازمة", true), sub("chorus", "لازمة", true), sub("chorus", "لازمة", true))
        assertEquals(listOf("لازمة"), Lyrics.lines(subs))
    }

    @org.junit.Test
    fun sheetFormat() {
        assertEquals("🎵 «فيلم»\n\nسطر أول\nسطر تاني", Lyrics.text("فيلم", listOf("سطر أول", "سطر تاني")))
    }
}
