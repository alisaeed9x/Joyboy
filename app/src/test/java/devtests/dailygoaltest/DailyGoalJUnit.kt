package devtests.dailygoaltest

import com.tttt.subtitler.DailyGoal

/** (v1655) dailygoaltest — منطق هدف المشاهدة اليومي: النسبة والسطر والشريط والتسميات. */
class DailyGoalJUnit {

    @org.junit.Test
    fun pctCalc() {
        org.junit.Assert.assertEquals(0, DailyGoal.pct(0L, 30))
        org.junit.Assert.assertEquals(50, DailyGoal.pct(15L * 60L, 30))
        org.junit.Assert.assertEquals(100, DailyGoal.pct(45L * 60L, 30))   // فوق الهدف ← سقف 100
        org.junit.Assert.assertEquals(0, DailyGoal.pct(999L, 0))           // بلا هدف
    }

    @org.junit.Test
    fun labelContent() {
        org.junit.Assert.assertEquals("🎯 هدف اليوم: 12 من 30 د (40%)", DailyGoal.label(12L * 60L, 30))
        org.junit.Assert.assertEquals("🎉 وصلت هدف اليوم (30 دقيقة)!", DailyGoal.label(31L * 60L, 30))
        org.junit.Assert.assertEquals("", DailyGoal.label(60L, 0))
    }

    @org.junit.Test
    fun barContent() {
        org.junit.Assert.assertEquals("░░░░░░░░░░", DailyGoal.bar(0L, 30))
        org.junit.Assert.assertEquals("▓▓▓▓▓░░░░░", DailyGoal.bar(15L * 60L, 30))
        org.junit.Assert.assertEquals("▓▓▓▓▓▓▓▓▓▓", DailyGoal.bar(60L * 60L, 30))
        org.junit.Assert.assertEquals("", DailyGoal.bar(60L, 0))
        org.junit.Assert.assertEquals("✖ بلا هدف", DailyGoal.optionLabel(0))
        org.junit.Assert.assertEquals("🎯 20 دقيقة يوميًا", DailyGoal.optionLabel(20))
    }
}
