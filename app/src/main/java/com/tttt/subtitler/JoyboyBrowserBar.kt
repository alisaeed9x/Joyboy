package com.tttt.subtitler

import android.content.Context
import android.view.View
import com.jhaiian.clint.ui.AppBarHandoff

/**
 * (v1911) شريط Joyboy السفلي جوه تبويب المتصفح.
 *
 * المتصفح بيسأل الجسر عن الـView، والجسر بيرجّع نفس `BottomNav` بتاع التطبيق (نفس الأيقونات ونفس
 * الاختيارات) وهو شغّال على نسخة Joyboy الحيّة، فالدوسة على أي تبويب بترجّع التطبيق قدام على
 * التبويب المطلوب بدل ما تفتح شاشة تانية.
 */
internal object JoyboyBrowserBar {

    private const val BROWSER_TAB = 2   // نفس رقم تبويب المتصفح في BottomNav بتاع التطبيق

    fun install() {
        AppBarHandoff.factory = { ctx -> build(ctx) }
    }

    private fun build(ctx: Context): View? = try {
        val app = MainActivity.live
        if (app == null || app.isFinishing || app.isDestroyed) {
            null
        } else {
            val th = Themes.current()
            BottomNav(app, Ui(app, th), th, BROWSER_TAB, false) { i -> app.browserNavPick(i) }.view
        }
    } catch (t: Throwable) {
        LogStore.err("joyboyBar", t)
        null
    }
}
