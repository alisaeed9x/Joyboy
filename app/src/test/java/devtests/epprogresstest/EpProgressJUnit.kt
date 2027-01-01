package devtests.epprogresstest

import com.tttt.subtitler.EpProgress

/** (v1669) epprogresstest — منطق شارات تقدم الحلقات: العتبات والخريطة. */
class EpProgressJUnit {

    @org.junit.Test
    fun badgeThresholds() {
        org.junit.Assert.assertEquals("", EpProgress.badge(0.0, 100.0))
        org.junit.Assert.assertEquals("", EpProgress.badge(4.0, 100.0))     // أقل من 5% = لسه في الأول
        org.junit.Assert.assertEquals(" ▶ 45%", EpProgress.badge(45.0, 100.0))
        org.junit.Assert.assertEquals(" ✅", EpProgress.badge(90.0, 100.0))
        org.junit.Assert.assertEquals(" ✅", EpProgress.badge(150.0, 100.0))
        org.junit.Assert.assertEquals("", EpProgress.badge(50.0, 0.0))      // مدة مجهولة
    }
}
