package com.tttt.subtitler

import android.app.Activity

/**
 * (v313) انتقال أفقي بين الشاشات الأربعة (الفيديوهات/الموسيقى · المتصفح · الملفات · المهام).
 * الشريط السفلي RTL: رقم أكبر = ناحية الشمال، فالشاشة الجديدة بتدخل من الشمال والقديمة بتروح يمين (والعكس).
 */
object NavAnim {
    private var has = false
    private var smooth = false   // (v2371) المتصفح: من غير ارتداد
    /** (v1096) اتجاه الحركة لـNavSnap: +1 الجديدة جاية من الشمال · -1 من اليمين */
    @Volatile var dir = 1

    /** (v336) مكان البوابة في الشريط (يوتيوب بقى قبل الملفات): الأرقام الداخلية 3=ملفات و4=يوتيوب */
    fun pos(i: Int): Int = when (i) { 4 -> 3; 3 -> 4; 6 -> 5; 5 -> 6; else -> i }

    fun set(from: Int, to: Int) {
        if (from == to) return
        has = true
        smooth = to == 2
        // (v1096) T1: أنيميشن النافذة اتقفل (0,0) — الشريط السفلي جزء من كل نافذة وكان بيترعش معاها. الحركة بقت على لقطة المحتوى بس (NavSnap) والشريط ثابت.
        dir = if (pos(to) > pos(from)) 1 else -1
    }

    /** (v1990 — تصميم علي) انتقال الشاشات اللي أكتيفيتي لوحدها (المتصفح · التحميلات): نفس السبيك — الداخلة alpha + 12dp من ناحية الحركة، والخارجة تلاشي بس. */
    // (v2014 — بطلب علي) حركة دخول واحدة لكل الصفحات: تلاشي + ١٢dp من ناحية واحدة. مفيش اتجاهين ومفيش انزلاق شاشة.
    private fun inAnim(): Int = if (smooth) R.anim.page_in_smooth else R.anim.page_in_left

    /** (v321) بتطبّق الانتقال فورًا من غير ما تمسحه — بتتنده بعد startActivity مباشرة (قبل finish) عشان الشاشة الجديدة هي اللي تاخده */
    fun peek(act: Activity) {
        if (!has) return
        try { act.overridePendingTransition(inAnim(), R.anim.page_out) } catch (_: Throwable) {}
    }

    /** بتتنده بعد startActivity/finish؛ true لو طبّقت الانتقال الاتجاهي */
    fun take(act: Activity): Boolean {
        if (!has) return false
        has = false
        try { act.overridePendingTransition(inAnim(), R.anim.page_out) } catch (_: Throwable) {}
        return true
    }
}
