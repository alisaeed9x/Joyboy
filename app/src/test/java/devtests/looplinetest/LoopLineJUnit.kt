package devtests.looplinetest

import com.tttt.subtitler.LoopLine
import org.junit.Assert.assertEquals

/** (v1620) اختبار عدّاد تكرار الجملة: تأكيدات محتوى قاطعة — مش عدّادات. */
class LoopLineJUnit {
    @org.junit.Test
    fun countdownSeeksUntilLastRep() {
        assertEquals(2 to true, LoopLine.onCross(3))    // أول عبور: رجع للبداية وفاضل 2
        assertEquals(1 to true, LoopLine.onCross(2))    // تاني عبور: رجع وفاضل 1
        assertEquals(0 to false, LoopLine.onCross(1))   // آخر مرة: كمّل تشغيل عادي
        assertEquals(0 to false, LoopLine.onCross(0))   // دفاع: مفيش عدّاد أصلًا
    }
}
