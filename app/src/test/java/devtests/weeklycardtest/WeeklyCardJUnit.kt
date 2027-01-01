package devtests.weeklycardtest

import com.tttt.subtitler.VidStats
import com.tttt.subtitler.WeeklyCard
import org.junit.Assert.assertEquals

/** (v1636) اختبار أسطر الكارت الأسبوعي وسلسلة الأيام: تأكيدات محتوى قاطعة — مش عدّادات. */
class WeeklyCardJUnit {
    @org.junit.Test
    fun linesContent() {
        val l = WeeklyCard.lines(2 * 3600L + 30 * 60L, 23, 150, 4)
        assertEquals(listOf("🏆 أسبوعي مع Subtitler", "🎬 2 س 30 د مشاهدة", "📒 +23 كلمة جديدة (الدفتر: 150)", "🔥 4 أيام ورا بعض"), l)
        val one = WeeklyCard.lines(30 * 60L, 0, 5, 1)
        assertEquals(3, one.size)   // يوم واحد = مفيش سطر سلسلة
    }

    @org.junit.Test
    fun streakCountsBackwards() {
        val st = VidStats.Store()
        st.days["2026-12-04"] = 10; st.days["2026-12-03"] = 5; st.days["2026-12-02"] = 7; st.days["2026-12-01"] = 0L; st.days["2026-11-30"] = 9L
        assertEquals(3, VidStats.streak(st, "2026-12-04"))   // الصفر بيكسر السلسلة
        st.days["2026-12-04"] = 0L
        assertEquals(2, VidStats.streak(st, "2026-12-04"))   // النهاردة لسه صفر → العد من مبارح
        assertEquals(1, VidStats.streak(st, "2026-12-01"))   // يوم صفري بيبدأ العد من اللي قبله (٩ ثواني) = ١
    }
}
