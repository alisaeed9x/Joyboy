package devtests.tvconntest

import com.tttt.subtitler.TvConn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (v2411) جدول قرار حالة الاتصال: سبب الانقطاع + إيقاع إعادة الاتصال */
class TvConnTest {
    @Test fun why_prefers_bye_then_network_then_silence() {
        assertEquals(TvConn.BYE, TvConn.why(true, true, 60000L, 15000L))
        assertEquals(TvConn.BYE, TvConn.why(true, false, 0L, 15000L))
        assertEquals(TvConn.NET, TvConn.why(false, false, 60000L, 15000L))
        assertEquals(TvConn.SILENT, TvConn.why(false, true, 15000L, 15000L))
        assertEquals(TvConn.NONE, TvConn.why(false, true, 14999L, 15000L))
    }

    @Test fun text_is_empty_only_when_connected() {
        assertEquals("", TvConn.text(TvConn.NONE, "موبايل علي"))
        for (w in intArrayOf(TvConn.BYE, TvConn.NET, TvConn.SILENT)) {
            assertTrue(TvConn.text(w, "موبايل علي").isNotBlank())
        }
        assertTrue(TvConn.text(TvConn.NET, "موبايل علي").contains("الشبكة"))
        assertTrue(TvConn.text(TvConn.SILENT, "موبايل علي").contains("موبايل علي"))
    }

    @Test fun ping_gap_is_fast_when_connected_and_slows_down_when_lost() {
        assertEquals(1000L, TvConn.pingGapMs(true, 40))
        assertEquals(1000L, TvConn.pingGapMs(false, 0))
        assertEquals(2000L, TvConn.pingGapMs(false, 4))
        assertEquals(3000L, TvConn.pingGapMs(false, 10))
        assertEquals(5000L, TvConn.pingGapMs(false, 40))
        // التدريج: كل ما الفشل يزيد الإيقاع ما ينزلش
        var prev = 0L
        for (f in 0..40) {
            val g = TvConn.pingGapMs(false, f)
            assertTrue(g >= prev)
            prev = g
        }
    }

    @Test fun announce_back_only_on_a_real_return() {
        assertTrue(TvConn.shouldAnnounceBack(true, true))
        assertFalse(TvConn.shouldAnnounceBack(true, false))
        assertFalse(TvConn.shouldAnnounceBack(false, true))
    }
}
