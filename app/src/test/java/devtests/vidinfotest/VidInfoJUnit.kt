package devtests.vidinfotest

import com.tttt.subtitler.VidInfo
import org.junit.Assert.assertEquals

/** (v1616) اختبار منسّقات معلومات الفيديو: تأكيدات محتوى قاطعة على الحجم/المعدل/الساعة. */
class VidInfoJUnit {
    @org.junit.Test
    fun sizeFormats() {
        assertEquals("؟", VidInfo.fmtSize(-1))
        assertEquals("512 بايت", VidInfo.fmtSize(512))
        assertEquals("1.5 كيلو", VidInfo.fmtSize(1536))
        assertEquals("2.5 ميجا", VidInfo.fmtSize(2621440))
        assertEquals("1.50 جيجا", VidInfo.fmtSize(1610612736L))
    }

    @org.junit.Test
    fun rateFormats() {
        assertEquals("؟", VidInfo.fmtRate(0))
        assertEquals("800 كيلوبت/ث", VidInfo.fmtRate(800_000))
        assertEquals("2.5 ميجابت/ث", VidInfo.fmtRate(2_500_000))
    }

    @org.junit.Test
    fun clockFormats() {
        assertEquals("0:00", VidInfo.fmtClock(0))
        assertEquals("3:05", VidInfo.fmtClock(185_000))
        assertEquals("1:02:03", VidInfo.fmtClock(3_723_000))
    }
}
