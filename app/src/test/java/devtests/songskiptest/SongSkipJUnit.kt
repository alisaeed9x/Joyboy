package devtests.songskiptest

import com.tttt.subtitler.SongSkip
import com.tttt.subtitler.Sub

/** (v1663) songskiptest — منطق تخطي الأغاني: الاستهداف والأغاني المتتالية والحواف. */
class SongSkipJUnit {

    private fun sub(s: Double, e: Double, song: Boolean) = Sub(s, e, if (song) "♪" else "talk", "", "", "", "", emptyList(), emptyList(), song, false)

    private val subs = listOf(
        sub(0.0, 5.0, false),
        sub(5.0, 10.0, true),
        sub(10.0, 15.0, true),      // أغنيتين ورا بعض
        sub(15.0, 20.0, false)
    )

    @org.junit.Test
    fun targets() {
        org.junit.Assert.assertNull(SongSkip.skipTarget(subs, 2.0))      // كلام عادي
        org.junit.Assert.assertEquals(15.0, SongSkip.skipTarget(subs, 7.0)!!, 0.0001)   // جوّه أول أغنية ← أول كلام بعد الاتنين
        org.junit.Assert.assertEquals(15.0, SongSkip.skipTarget(subs, 12.0)!!, 0.0001)  // جوّه تاني أغنية
        org.junit.Assert.assertNull(SongSkip.skipTarget(subs, 17.0))     // بعد الأغاني
        org.junit.Assert.assertNull(SongSkip.skipTarget(subs, 100.0))    // برّه كل الجمل
    }

    @org.junit.Test
    fun songToEndStays() {
        val tail = listOf(sub(0.0, 5.0, false), sub(5.0, 10.0, true))
        org.junit.Assert.assertNull(SongSkip.skipTarget(tail, 7.0))   // أغنية لآخر الفيديو ← ما تقفزش لفاضي
    }
}
