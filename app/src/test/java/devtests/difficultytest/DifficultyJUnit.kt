package devtests.difficultytest

import com.tttt.subtitler.Difficulty
import com.tttt.subtitler.Sub

/** (v1656) difficultytest — منطق مقياس الصعوبة: wpm والتنوّع والمعروف والمستويات. */
class DifficultyJUnit {

    private fun sub(s: Double, e: Double, t: String, song: Boolean = false) =
        Sub(s, e, t, "", "", "", "", emptyList(), emptyList(), song, false)

    @org.junit.Test
    fun slowEasyVideo() {
        // 20 كلمة في 60 ثانية = 20 wpm ← سهل جدًا
        val subs = (0 until 10).map { sub(it * 6.0, it * 6.0 + 6.0, "word one") }
        val sc = Difficulty.analyze(subs, setOf("word", "one"))
        org.junit.Assert.assertEquals(20, sc.wpm)
        org.junit.Assert.assertEquals(100, sc.knownPct)
        org.junit.Assert.assertEquals(1, sc.level)
        org.junit.Assert.assertTrue(sc.label.startsWith("🟢"))
    }

    @org.junit.Test
    fun fastHardVideo() {
        // 30 كلمة مختلفة في 10 ثواني = 180 wpm + تنوّع 100% ← صعب
        val words = (1..30).joinToString(" ") { "w" + it }
        val sc = Difficulty.analyze(listOf(sub(0.0, 10.0, words)), emptySet())
        org.junit.Assert.assertEquals(180, sc.wpm)
        org.junit.Assert.assertEquals(100, sc.uniqRatio)
        org.junit.Assert.assertEquals(5, sc.level)
        org.junit.Assert.assertTrue(sc.label.startsWith("🔴"))
        org.junit.Assert.assertTrue(Difficulty.details(sc).contains("180 كلمة/دقيقة"))
    }

    @org.junit.Test
    fun knownWordsLowerLevel() {
        // نفس السرعة (120 wpm ← 3 نقاط): معرفة 60%+ من الكلمات بترجّح المستوى أقل
        val subs = (0 until 10).map { sub(it * 1.0, it * 1.0 + 1.0, "alpha beta") }   // 20 كلمة/10ث = 120 wpm
        val unknown = Difficulty.analyze(subs, emptySet())
        val known = Difficulty.analyze(subs, setOf("alpha", "beta"))
        org.junit.Assert.assertEquals(100, known.knownPct)
        org.junit.Assert.assertTrue(known.level < unknown.level)
    }

    @org.junit.Test
    fun emptyAndSongs() {
        org.junit.Assert.assertEquals(0, Difficulty.analyze(emptyList(), emptySet()).level)
        org.junit.Assert.assertEquals(0, Difficulty.analyze(listOf(sub(0.0, 1.0, "♪ music ♪", song = true)), emptySet()).level)
    }
}
