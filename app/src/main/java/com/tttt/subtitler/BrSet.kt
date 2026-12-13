package com.tttt.subtitler

import android.app.Activity
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebStorage

/**
 * (v1888) تبويب «المتصفح» في الإعدادات.
 * المتصفح القديم اتشال، وإعداداته (الحماية · البوب-أب · الصفحة الرئيسية · الزوم · محرك البحث · جودة الفيديو)
 * بقت جوّه المتصفح نفسه (Clint) — فمبقى هنا غير إجراءات البيانات اللي بتخص التطبيق كله.
 */
object BrSet {
    fun views(a: Activity, ui: Ui, th: Theme): List<View> {
        val data = ui.section("🌐 المتصفح", true,
            ui.text("إعدادات المتصفح (الحماية · الصفحة الرئيسية · محرك البحث · جودة الفيديو) بقت جوّه المتصفح نفسه: افتح المتصفح ← ☰ ← الإعدادات.", 11f, th.muted),
            ui.button("🍪 امسح الكوكيز وبيانات المواقع (هتتسجّل خروج من المواقع)") {
                try { CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush(); WebStorage.getInstance().deleteAllData() } catch (_: Throwable) {}
                Notice.show(a, "الكوكيز وبيانات المواقع اتمسحت", 2000L) },
            ui.button("🕘 امسح سجل المتصفح") { BrowserStore.clearHistory(a); PlayTarget.clearTvHistory(a, "browser"); Notice.show(a, "السجل اتمسح", 1800L) })
        return listOf(ui.noHint(), data)
    }
}
