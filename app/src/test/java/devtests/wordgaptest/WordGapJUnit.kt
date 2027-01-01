package devtests.wordgaptest

import com.tttt.subtitler.WordGap
import com.tttt.subtitler.Sub

/** (v1662) wordgaptest — منطق الكلمات الجديدة: الفلترة (STOP/قصير/معروف/أغاني) والترتيب والتغطية. */
class WordGapJUnit {

    private fun sub(t: String, song: Boolean = false) = Sub(0.0, 2.0, t, "", "", "", "", emptyList(), emptyList(), song, false)

    @org.junit.Test
    fun topNewFilters() {
        val subs = listOf(
            sub("The river flows under the bridge"),
            sub("The river runs fast near the bridge"),
            sub("I know you said the river is wide"),
            sub("♪ river river river ♪", song = true)   // أغاني ما تتحسبش
        )
        val top = WordGap.topNew(subs, setOf("bridge"), 10)
        // river ×3 (الأغنية مرفوضة) ثم الباقي ×1 أبجديًا؛ bridge معروفة فمش موجودة، وthe/i/is/know/you/said في STOP
        org.junit.Assert.assertEquals(listOf("river" to 3, "fast" to 1, "flows" to 1, "near" to 1, "runs" to 1, "under" to 1, "wide" to 1), top)
        org.junit.Assert.assertEquals(listOf("river" to 3, "fast" to 1), WordGap.topNew(subs, setOf("bridge"), 2))   // حد العدد
    }

    @org.junit.Test
    fun orderingStable() {
        val subs = listOf(sub("zebra mango zebra apple mango zebra"))
        val top = WordGap.topNew(subs, emptySet(), 10)
        org.junit.Assert.assertEquals(listOf("zebra" to 3, "mango" to 2, "apple" to 1), top)
    }

    @org.junit.Test
    fun coverageCalc() {
        val subs = listOf(sub("zebra mango apple banana"))
        org.junit.Assert.assertEquals(50, WordGap.coverage(subs, setOf("zebra", "mango")))
        org.junit.Assert.assertEquals(0, WordGap.coverage(subs, emptySet()))
        org.junit.Assert.assertEquals(0, WordGap.coverage(emptyList(), setOf("zebra")))
    }
}
