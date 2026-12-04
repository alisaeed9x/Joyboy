package devtests.clipaudiotest

import com.tttt.subtitler.ClipAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

/** (v1618) اختبار حدود مقطع صوت الجملة: تأكيدات محتوى قاطعة — مش عدّادات. */
class ClipAudioJUnit {
    @org.junit.Test
    fun clampExpandsAndPads() {
        assertEquals(9_750L to 12_750L, ClipAudio.clamp(10_000, 12_500, 120_000))   // 250ms قبل/بعد
    }

    @org.junit.Test
    fun clampStaysInsideVideo() {
        assertEquals(0L to 3_250L, ClipAudio.clamp(100, 3_000, 60_000))        // البداية ما تنزلش تحت الصفر
        assertEquals(54_950L to 60_000L, ClipAudio.clamp(55_200, 60_500, 60_000)) // النهاية ما تعدّش مدة الفيديو
    }

    @org.junit.Test
    fun clampRejectsTinyAndCapsLong() {
        assertNull(ClipAudio.clamp(59_900, 60_000, 60_000))  // 350ms بس على حافة النهاية → مرفوض
        assertEquals(4_750L to 5_250L, ClipAudio.clamp(5_000, 5_000, 120_000))   // جملة صفرية → 500ms بعد الحشو (مقبولة)
        assertEquals(10_000L to 70_000L, ClipAudio.clamp(10_250, 200_000, 300_000))   // سقف الدقيقة
    }

    @org.junit.Test
    fun fileNameIsSafe() {
        assertEquals("clip_01-05.wav", ClipAudio.fileName("***", 65_000))
        assertEquals("clip_فيلم12_00-07.wav", ClipAudio.fileName("فيلم 12!!", 7_000))
    }
}
