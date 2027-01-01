package com.tttt.subtitler

import android.app.Activity
import android.content.Intent
import android.view.View

/**
 * (v1888) تبويب «المتصفح» في الإعدادات.
 * (v2072) بقى هو شاشة إعدادات المتصفح: زرار «الإعدادات» جوه المتصفح بيفتحه، وفيه أزرار لأقسام إعدادات المتصفح
 * (كلينت) كل واحد لوحده، ومسح الكوكيز بقى بيمسح فعلًا (كان بيقول اتمسحت من غير ما يمسح).
 */
object BrSet {
    private fun openClint(a: Activity, page: String?) {
        try {
            val i = Intent(a, com.jhaiian.clint.settings.SettingsActivity::class.java)
            if (page != null) i.putExtra(com.jhaiian.clint.settings.SettingsActivity.EXTRA_OPEN_FRAGMENT, page)
            a.startActivity(i)
        } catch (t: Throwable) {
            LogStore.err("BrSet:open:" + page, t)
            Notice.show(a, "الشاشة دي ما فتحتش — اتسجّل السبب في اللوج", 2500L)
        }
    }

    fun views(a: Activity, ui: Ui, th: Theme): List<View> {
        val data = ui.section("🌐 المتصفح", true,
            ui.text("إعدادات المتصفح: الصفحة الرئيسية · محرك البحث · الحماية · المواقع · التنزيلات.", 11f, th.muted),
            ui.button("⚙ كل إعدادات المتصفح") { openClint(a, null) },
            ui.button("🔒 الخصوصية والمواقع") { openClint(a, "site_settings") },
            ui.button("⬇ إعدادات التنزيل") { openClint(a, "download_settings") },
            ui.button("🍪 امسح الكوكيز وبيانات المواقع (هتتسجّل خروج من المواقع)") { sureAsk(a, "هتتسجّل خروج من كل المواقع. تكمّل؟", "امسح") {
                try {
                    android.webkit.CookieManager.getInstance().apply { removeAllCookies(null); flush() }
                    android.webkit.WebStorage.getInstance().deleteAllData()
                    Notice.show(a, "الكوكيز وبيانات المواقع اتمسحت", 2000L)
                } catch (t: Throwable) { LogStore.err("BrSet:cookies", t); Notice.show(a, "ما قدرتش أمسح الكوكيز", 2000L) }
            } })
        return listOf(ui.noHint(), data)
    }
}
