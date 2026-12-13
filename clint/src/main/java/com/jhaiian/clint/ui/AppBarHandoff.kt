package com.jhaiian.clint.ui

import android.content.Context
import android.view.View

/**
 * (v1911) جسر الشريط السفلي: التطبيق بيركّب بار Joyboy الرئيسي جوه تبويب المتصفح.
 *
 * المتصفح ما يعرفش أي حاجة عن كلاسات التطبيق (Clint موديول مستقل)، فالتطبيق بيحط هنا مصنع
 * بيرجّع الـView بتاع الشريط، والمتصفح بيرسمه تحت فوق حافة نظام الأندرويد وبيزوّد ارتفاعه على
 * مساحة المحتوى عشان الصفحة وأزرار المتصفح ما يتغطّوش.
 */
object AppBarHandoff {

    /** مصنع الشريط — null يعني مفيش شريط (التطبيق ما ركّبهوش). */
    @Volatile
    var factory: ((Context) -> View?)? = null

    /** ارتفاع الشريط اللي اتقاس آخر مرة، بالبكسل. */
    @Volatile
    var heightPx: Int = 0

    fun build(ctx: Context): View? {
        val f = factory ?: return null
        val v = try { f(ctx) } catch (_: Throwable) { null } ?: return null
        try {
            val w = ctx.resources.displayMetrics.widthPixels
            v.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            if (v.measuredHeight > 0) heightPx = v.measuredHeight
        } catch (_: Throwable) {}
        return v
    }
}
