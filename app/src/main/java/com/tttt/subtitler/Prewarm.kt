package com.tttt.subtitler

import android.app.Activity
import android.os.Looper

/** (v1954 — طلب علي) تجهيز مسبق في الخلفية عشان الدخول على المتصفح مايهنّجش: تحميل كلاسات المتصفح وقاعدة السجل على خيط خلفي،
 *  وتشغيل محرك الـWebView (Chromium) وقت فراغ الواجهة. بيتنفّذ مرة واحدة بعد ما الرئيسية تفتح. (يوتيوب بيتجهّز من Main.) */
object Prewarm {
    @Volatile private var done = false

    /** (v2047 — طلب علي) شاشة اللودنج اتشالت خالص: التسخين (WebView · Compose) بقى في وقت فراغ الواجهة بعد ما الشاشة تظهر بـ١٫٢ و١٫٨ ثانية،
     *  من غير أي طبقة فوق الواجهة ومن غير ما يتأخّر ظهور الفيديوهات. (يوتيوب بيتجهّز من Main في وقت فراغ بعد ٣٫٥ ثواني.) */
    fun warm(act: Activity) {
        val root = act.window.decorView
        fun alive() = !act.isFinishing && !act.isDestroyed
        fun idle(delay: Long, step: () -> Unit) {
            root.postDelayed({
                android.os.Looper.myQueue().addIdleHandler {
                    try { if (alive()) step() } catch (e: Throwable) { LogStore.err("Prewarm:warm", e) }
                    false
                }
            }, delay)
        }
        idle(1200L) { android.webkit.WebView(act.applicationContext).destroy() }
        idle(1800L) { com.jhaiian.clint.app.ComposeWarm.run(act) }
    }

    fun run(act: Activity) {
        if (done) return
        done = true
        val app = act.applicationContext
        Thread {
            try { Class.forName("com.jhaiian.clint.browser.MainActivity", false, app.classLoader) } catch (_: Throwable) {}
            try { Class.forName("com.jhaiian.clint.downloads.DownloadsActivity", false, app.classLoader) } catch (_: Throwable) {}   // (v2366) صفحة التحميل
            try { com.jhaiian.clint.history.SearchHistoryManager.getRecent(app) } catch (_: Throwable) {}
            // (v2040) قراءات القرص اللي كانت بتحصل على الواجهة وقت فتح المتصفح/يوتيوب: بنقراها هنا مرة في الخلفية فتبقى في الذاكرة
            try {
                val dir = java.io.File(app.applicationInfo.dataDir, "shared_prefs")
                dir.list()?.filter { it.endsWith(".xml") }?.forEach { n -> try { app.getSharedPreferences(n.removeSuffix(".xml"), android.content.Context.MODE_PRIVATE).all } catch (_: Throwable) {} }
            } catch (_: Throwable) {}
            try { com.jhaiian.clint.shortcuts.ShortcutStore.framelessIds(app) } catch (_: Throwable) {}
            try { com.jhaiian.clint.bookmarks.BookmarkManager.isBookmarked(app, "") } catch (_: Throwable) {}
            try { com.jhaiian.clint.profiles.ProfileRepository.all(app) } catch (_: Throwable) {}
            try { WebVideos.load(app) } catch (_: Throwable) {}
            try { for (t in 0..3) YtSnap.load(app, t) } catch (_: Throwable) {}
            // (v2001) تسخين الخطوط: أول رسم Compose (مركز التحميل) كان بيستنى 800ms في getTypefaceNative على الواجهة
            try {
                val p = android.graphics.Paint()
                for (w in intArrayOf(400, 500, 600, 700)) {
                    p.typeface = if (android.os.Build.VERSION.SDK_INT >= 28) android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, w, false) else android.graphics.Typeface.DEFAULT
                    p.textSize = 16f; p.measureText("ابحث باسم الفيديو Abc 0123")
                }
            } catch (_: Throwable) {}
        }.also { it.isDaemon = true; it.priority = Thread.MIN_PRIORITY }.start()
        try {
            act.window.decorView.postDelayed({
                if (act.isFinishing || act.isDestroyed) return@postDelayed
                try {
                    Looper.myQueue().addIdleHandler {
                        try { android.webkit.WebView(app).destroy() } catch (_: Throwable) {}
                        // (v1986) ذاكرة: كاش Glide الافتراضي = 25% من largeMemoryClass (التطبيق largeHeap) ومحدش كان بيحدده خالص.
                        // بنحدده LOW في وقت فاضي (مش في onCreate عشان ما نضيفش وقت للبداية) — نصّ الكاش و pool أصغر، والشكل زي ما هو.
                        try { com.bumptech.glide.Glide.get(app).setMemoryCategory(com.bumptech.glide.MemoryCategory.LOW) } catch (_: Throwable) {}
                        false
                    }
                } catch (_: Throwable) {}
            }, 2500L)
        } catch (_: Throwable) {}
    }
}
// (v2043) إعادة بناء: بيلد v2042 اشتغل على الكوميت اللي قبل التعديل
