package com.tttt.subtitler

import android.app.Activity

/** (v2374 — طلب علي) التلفزيون مافيهوش متصفح: الدوسة بتطلب من الموبايل المتوصل يفتح متصفحه. */
object TvBrowserGate {
    private const val WAIT_MS = 5 * 60_000L
    @Volatile private var wantUntil = 0L
    const val CAUGHT = "🌐 تم التقاط المتصفح — ابحث على الموبايل، ومن هناك شغّل على التلفزيون"

    fun open(a: Activity?) {
        wantUntil = System.currentTimeMillis() + WAIT_MS
        if (a == null) return
        try {
            if (TvRelated.phoneOn()) GAlert(a).setTitle("🌐 المتصفح على الموبايل").setMessage(CAUGHT).setPositiveButton("تمام", null).show()
            else { Notice.show(a, "🌐 المتصفح بيشتغل من الموبايل — وصّل التلفزيون الأول", 6000L); TvLinkUi.show(a) }
        } catch (e: Throwable) { LogStore.err("TvBrowserGate:open", e) }
    }

    /** نبضة الموبايل: true مرة واحدة لو التلفزيون طالب المتصفح */
    @Synchronized fun take(): Boolean {
        if (System.currentTimeMillis() >= wantUntil) return false
        wantUntil = 0L
        return true
    }
}
