package com.tttt.subtitler

import android.app.Activity
import android.os.Looper

/** (v1954 — طلب علي) تجهيز مسبق في الخلفية عشان الدخول على المتصفح مايهنّجش: تحميل كلاسات المتصفح وقاعدة السجل على خيط خلفي،
 *  وتشغيل محرك الـWebView (Chromium) وقت فراغ الواجهة. بيتنفّذ مرة واحدة بعد ما الرئيسية تفتح. (يوتيوب بيتجهّز من Main.) */
object Prewarm {
    @Volatile private var done = false

    /** (v2044 — طلب علي) شاشة اللودنج: صورة Joyboy القديمة (صغيّرة ≈25KB) بتفتح من أول لحظة وتغطّي التهيئة (WebView · Compose · يوتيوب)
     *  وبتفضل لحد ما الفيديوهات تظهر في المكتبة ([ready]) — بحد أقصى 5 ثواني. مفيش علامة تحميل تانية ظاهرة تحتها. */
    fun splash(act: Activity, bg: Int, youtube: () -> Unit, ready: () -> Boolean) {
        val root = act.window.decorView as? android.view.ViewGroup ?: return
        val box = android.widget.FrameLayout(act).apply { setBackgroundColor(0xFF2E1609.toInt()); isClickable = true; elevation = 1000f }
        val land = act.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        try {
            box.addView(android.widget.ImageView(act).apply {
                setImageResource(R.drawable.splash_joy_small)
                scaleType = if (land) android.widget.ImageView.ScaleType.FIT_CENTER else android.widget.ImageView.ScaleType.CENTER_CROP
            }, android.widget.FrameLayout.LayoutParams(-1, -1))
        } catch (e: Throwable) { LogStore.err("Prewarm:splashImg", e) }
        root.addView(box, android.view.ViewGroup.LayoutParams(-1, -1))
        val t0 = android.os.SystemClock.uptimeMillis()
        var closed = false
        fun close() {
            if (closed) return
            closed = true
            box.isClickable = false
            try { act.window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bg)) } catch (_: Throwable) {}   // نافذة سادة بلون الثيم بعد ما الصورة تتشال
            box.animate().alpha(0f).setDuration(200L).start()
            box.postDelayed({ try { root.removeView(box) } catch (_: Throwable) {} }, 260L)
            try { LogStore.add("⏱ شاشة اللودنج اتقفلت بعد " + (android.os.SystemClock.uptimeMillis() - t0) + "ms") } catch (_: Throwable) {}
        }
        fun alive() = !act.isFinishing && !act.isDestroyed
        fun waitReady() {
            if (closed) return
            val spent = android.os.SystemClock.uptimeMillis() - t0
            if (!alive() || spent >= 5000L || (spent >= 700L && (try { ready() } catch (_: Throwable) { true }))) close()
            else box.postDelayed({ waitReady() }, 100L)
        }
        box.postDelayed({
            if (alive()) try { android.webkit.WebView(act.applicationContext).destroy() } catch (_: Throwable) {}
            box.postDelayed({
                if (alive()) try { com.jhaiian.clint.app.ComposeWarm.run(act) } catch (e: Throwable) { LogStore.err("Prewarm:compose", e) }
                box.postDelayed({
                    if (alive()) try { youtube() } catch (e: Throwable) { LogStore.err("Prewarm:yt", e) }
                    box.postDelayed({ waitReady() }, 150L)
                }, 350L)
            }, 50L)
        }, 200L)
        box.postDelayed({ close() }, 5200L)   // أمان: مهما حصل ما تفضلش أكتر من كده
    }

    fun run(act: Activity) {
        if (done) return
        done = true
        val app = act.applicationContext
        Thread {
            try { Class.forName("com.jhaiian.clint.browser.MainActivity", false, app.classLoader) } catch (_: Throwable) {}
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
