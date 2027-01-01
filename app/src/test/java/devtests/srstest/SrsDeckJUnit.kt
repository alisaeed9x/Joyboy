package devtests.srstest

import com.tttt.subtitler.SrsDeck

/** (v1653) srstest — منطق التكرار المتباعد النقي: الخطوات والاستحقاق والتسميات وجولة JSON. */
class SrsDeckJUnit {

    @org.junit.Test
    fun stepProgression() {
        val t0 = 1_000_000L
        var st = SrsDeck.step(null, true, t0)   // أول «عارفها» ← مستوى 0، بعد 10 دقايق
        org.junit.Assert.assertEquals(0, st.level)
        org.junit.Assert.assertEquals(t0 + 600_000L, st.due)
        st = SrsDeck.step(st, true, st.due)     // مستوى 1 ← يوم
        org.junit.Assert.assertEquals(1, st.level)
        st = SrsDeck.step(st, true, st.due)     // مستوى 2 ← 3 أيام
        org.junit.Assert.assertEquals(2, st.level)
        val fail = SrsDeck.step(st, false, st.due)   // «لسه» ← يرجع للصفر
        org.junit.Assert.assertEquals(0, fail.level)
        org.junit.Assert.assertEquals(st.due + 600_000L, fail.due)
    }

    @org.junit.Test
    fun stepCapsAtTopLevel() {
        var st = SrsDeck.State(5, 0L)
        st = SrsDeck.step(st, true, 1000L)
        org.junit.Assert.assertEquals(5, st.level)
        org.junit.Assert.assertEquals(1000L + 30L * 86_400_000L, st.due)
    }

    @org.junit.Test
    fun dueOrderingAndLabels() {
        val now = 10_000_000L
        val m = mapOf(
            "old" to SrsDeck.State(1, now - 5_000L),
            "newer" to SrsDeck.State(0, now - 1_000L),
            "future" to SrsDeck.State(2, now + 86_400_000L)
        )
        org.junit.Assert.assertEquals(listOf("old", "newer"), SrsDeck.dueWords(m, now))
        org.junit.Assert.assertEquals(2, SrsDeck.dueCount(m, now))
        org.junit.Assert.assertEquals("مستحقة دلوقتي", SrsDeck.dueLabel(SrsDeck.State(0, now), now))
        org.junit.Assert.assertEquals("بعد 30 دقيقة", SrsDeck.dueLabel(SrsDeck.State(0, now + 1_800_000L), now))
        org.junit.Assert.assertEquals("بعد 5 ساعة", SrsDeck.dueLabel(SrsDeck.State(0, now + 5L * 3_600_000L), now))
        org.junit.Assert.assertEquals("بعد 3 يوم", SrsDeck.dueLabel(SrsDeck.State(0, now + 3L * 86_400_000L), now))
    }

    @org.junit.Test
    fun jsonRoundTrip() {
        val m = mapOf("hello" to SrsDeck.State(2, 123L), "مرحبا" to SrsDeck.State(0, 456L))
        org.junit.Assert.assertEquals(m, SrsDeck.fromJson(SrsDeck.toJson(m)))
        val clamped = SrsDeck.fromJson("{\"x\":{\"level\":99,\"due\":7}}")
        org.junit.Assert.assertEquals(5, clamped.getValue("x").level)
    }
}
