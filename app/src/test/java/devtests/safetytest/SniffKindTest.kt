package devtests.safetytest

import com.tttt.subtitler.Sniff
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * (v1871) اختبارات على [Sniff.kindOf] — تصنيف نوع الميديا من الرابط. السلوك الحالي كما هو.
 * KI-20 (تصنيف اللينكات اللي فيها '#') مسجّل ومش بيتصلح هنا.
 */
class SniffKindTest {

    @Test fun امتداد_ام_ثري_يو_ثمانية_بيطلع_HLS() {
        assertEquals("HLS", Sniff.kindOf("https://cdn.example.com/live/index.m3u8"))
    }

    @Test fun امتداد_ام_بي_دي_بيطلع_DASH() {
        assertEquals("DASH", Sniff.kindOf("https://cdn.example.com/v/manifest.mpd"))
    }

    @Test fun امتداد_ويب_ام_بيطلع_WEBM() {
        assertEquals("WEBM", Sniff.kindOf("https://cdn.example.com/v/clip.webm"))
    }

    @Test fun امتداد_ام_كيه_في_بيطلع_MKV() {
        assertEquals("MKV", Sniff.kindOf("https://cdn.example.com/v/movie.mkv"))
    }

    @Test fun رابط_فيديو_بلاي_باك_بيطلع_YT() {
        assertEquals("YT", Sniff.kindOf("https://rr1---sn-x.googlevideo.com/videoplayback?itag=18"))
    }

    @Test fun أي_امتداد_تاني_بيطلع_MP4_افتراضي() {
        assertEquals("MP4", Sniff.kindOf("https://cdn.example.com/v/clip.mp4"))
        assertEquals("MP4", Sniff.kindOf("نص مش رابط"))
    }
}
