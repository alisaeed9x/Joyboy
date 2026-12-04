package devtests.vidloopstest

import com.tttt.subtitler.VidLoops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** (v1631) اختبار حلقات A-B المحفوظة: تأكيدات محتوى قاطعة — مش عدّادات. */
class VidLoopsJUnit {
    @org.junit.Test
    fun mergeRejectsBadAndDedupes() {
        val list = ArrayList<VidLoops.Loop>()
        assertFalse(VidLoops.merge(list, VidLoops.Loop(5000, 4000, "مقلوبة", 1)))   // b <= a مرفوضة
        assertTrue(VidLoops.merge(list, VidLoops.Loop(10_000, 20_000, "أولى", 1)))
        assertFalse(VidLoops.merge(list, VidLoops.Loop(10_900, 25_000, "تحديث", 2)))   // أقرب من ثانيتين = تحديث
        assertEquals(1, list.size)
        assertEquals("تحديث", list[0].label)
        assertEquals(25_000L, list[0].b)
        assertTrue(VidLoops.merge(list, VidLoops.Loop(30_000, 40_000, "تانية", 3)))
        assertEquals(listOf(10_900L, 30_000L), list.map { it.a })   // مرتبة بالزمن
    }

    @org.junit.Test
    fun jsonRoundTripSkipsBad() {
        val m = VidLoops.fromJson(VidLoops.toJson(mapOf("v1" to listOf(VidLoops.Loop(1000, 9000, "مشهد", 5L)))))
        assertEquals(listOf(VidLoops.Loop(1000, 9000, "مشهد", 5L)), m["v1"])
        val bad = VidLoops.fromJson("""{"v2":[{"a":9000,"b":1000,"label":"x","ts":1},{"a":5,"b":50,"label":"ok","ts":2}]}""")
        assertEquals(1, bad["v2"]?.size)   // المقلوبة اتشالت
        assertEquals("ok", bad["v2"]?.get(0)?.label)
    }
}
