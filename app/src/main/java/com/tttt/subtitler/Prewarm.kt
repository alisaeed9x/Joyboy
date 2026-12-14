package com.tttt.subtitler

import android.app.Activity
import android.os.Looper

/** (v1954 — طلب علي) تجهيز مسبق في الخلفية عشان الدخول على المتصفح مايهنّجش: تحميل كلاسات المتصفح وقاعدة السجل على خيط خلفي،
 *  وتشغيل محرك الـWebView (Chromium) وقت فراغ الواجهة. بيتنفّذ مرة واحدة بعد ما الرئيسية تفتح. (يوتيوب بيتجهّز من Main.) */
object Prewarm {
    @Volatile private var done = false

    fun run(act: Activity) {
        if (done) return
        done = true
        val app = act.applicationContext
        Thread {
            try { Class.forName("com.jhaiian.clint.browser.MainActivity", false, app.classLoader) } catch (_: Throwable) {}
            try { com.jhaiian.clint.history.SearchHistoryManager.getRecent(app) } catch (_: Throwable) {}
        }.also { it.isDaemon = true; it.priority = Thread.MIN_PRIORITY }.start()
        try {
            act.window.decorView.postDelayed({
                if (act.isFinishing || act.isDestroyed) return@postDelayed
                try {
                    Looper.myQueue().addIdleHandler {
                        try { android.webkit.WebView(app).destroy() } catch (_: Throwable) {}
                        false
                    }
                } catch (_: Throwable) {}
            }, 2500L)
        } catch (_: Throwable) {}
    }
}
