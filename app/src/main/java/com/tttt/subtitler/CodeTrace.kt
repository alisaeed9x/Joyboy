package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.os.StrictMode
import android.util.Printer
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import java.util.WeakHashMap
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * (v1977 — طلب علي) لوج على مستوى الكود، آلي بالكامل: أي ميزة أو زرار أو شاشة جديدة بتظهر في اللوج لوحدها من غير ما حد يعدّل اللوج.
 * بيعتمد على نقط التقاط عامة (مش على سطور مكتوبة بالإيد):
 *  1) الدوسة: بتتسجل مع الكلاس بتاع الـlistener اللي اتنفّذ (اسم الكود نفسه) — من CheckLog.autoTap.
 *  2) أي رسالة على الخيط الرئيسي أخدت وقت طويل: بتتسجل باسم الكلاس/اللامبدا اللي اتنفّذ (Looper).
 *  3) أي شاشة (Activity) بتتفتح: بتتسجل وقت onCreate وأول فريم، وكام ms من آخر دوسة.
 *  4) أي وقوف للواجهة: UiWatchdog بيعمل عينات للـstack ويطلّع أكتر سطر كود عندنا اتلاقى (مش بس Compose الداخلي).
 *  5) أي قراءة/كتابة قرص على الخيط الرئيسي: بتتسجل بسطر الكود اللي عملها (StrictMode، أندرويد 9+).
 * المفتاح Cfg codetrace_on=false بيقفل الكل · codetrace_strict=false بيقفل مراقبة القرص بس.
 */
object CodeTrace {
    private val started = AtomicBoolean(false)
    @Volatile private var tapLabel = ""
    @Volatile private var tapCode = ""
    @Volatile private var tapAt = 0L
    private const val SLOW_MS = 200L
    private val created = WeakHashMap<Activity, Long>()
    private val strictSeen = HashMap<String, Long>()
    private var strictCount = 0

    fun on(): Boolean = try { Cfg.bool("codetrace_on", true) && CheckLog.on() } catch (_: Throwable) { true }

    private fun log(s: String) { try { LogStore.add(s) } catch (_: Throwable) {} }

    fun isApp(c: String): Boolean = c.startsWith("com.tttt.") || c.startsWith("com.jhaiian.") || c.startsWith("com.liskovsoft.") || c.startsWith("org.schabi.")

    /** «بعد دوسة X من N ث» لو فيه دوسة قريبة (٨ ثواني) — بيتحط على أي سطر بطيء/شاشة */
    fun ctx(): String {
        val t = tapAt
        if (t <= 0L) return ""
        val ago = SystemClock.uptimeMillis() - t
        if (ago > 8000L) return ""
        return " · بعد دوسة «" + tapLabel + "» من " + ago + "ms" + (if (tapCode.isEmpty()) "" else " (" + tapCode + ")")
    }

    /** بيتنادى من CheckLog.autoTap: آخر دوسة + الكود اللي اتنفّذ */
    fun tap(label: String, code: String) {
        tapLabel = label; tapCode = code; tapAt = SystemClock.uptimeMillis()
        try { startSettle(label, tapAt) } catch (_: Throwable) {}
    }

    /**
     * (v2000 — تنبيه علي) «ظهر» مش معناها «اشتغل»: الصفحة ممكن تظهر وبعدها ثانيتين تلاتة وهي لسه بتتحمّل وتهنّج.
     * بنقيس لحد ما الواجهة تستقر فعلًا = ١٥ فريم ورا بعض كل واحد ≤ 40ms، ونسجّل «✅ استقرت بعد Xms من دوسة …» (لو أطول من 300ms).
     */
    private var settleSeq = 0
    private fun startSettle(label: String, t0: Long) {
        val seq = ++settleSeq
        val ch = android.view.Choreographer.getInstance()
        var last = 0L; var good = 0; var goodSince = 0L
        ch.postFrameCallback(object : android.view.Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (seq != settleSeq) return
                val now = SystemClock.uptimeMillis()
                if (last != 0L) { if (now - last <= 40L) { if (good == 0) goodSince = last; good++ } else good = 0 }
                last = now
                if (good >= 15) {
                    val took = goodSince - t0
                    if (took >= 300L) log("✅ استقرت الواجهة (قابلة للاستخدام) بعد " + took + "ms من " + label)
                    return
                }
                if (now - t0 > 12000L) { log("⚠ الواجهة ما استقرتش في 12 ثانية بعد " + label); return }
                ch.postFrameCallback(this)
            }
        })
    }

    /** أعمق View ظاهر تحت النقطة، وبعدين أول واحد فوقه ليه listener للدوس ← اسم كلاس الـlistener (اسم الكود) */
    fun codeAt(root: View, x: Float, y: Float): String {
        try {
            val hit = deepest(root, x, y) ?: return ""
            var v: View? = hit
            var n = 0
            while (v != null && n < 12) {
                if (v.hasOnClickListeners()) {
                    val l = listenerOf(v)
                    val id = idName(v)
                    return v.javaClass.simpleName + (if (id.isEmpty()) "" else "#$id") + (if (l.isEmpty()) "" else " ← $l")
                }
                v = v.parent as? View
                n++
            }
            return hit.javaClass.simpleName + (idName(hit).let { if (it.isEmpty()) "" else "#$it" })
        } catch (_: Throwable) { return "" }
    }

    private fun idName(v: View): String = try { if (v.id != View.NO_ID && v.id > 0) v.resources.getResourceEntryName(v.id) else "" } catch (_: Throwable) { "" }

    private fun deepest(v: View, x: Float, y: Float): View? {
        if (v.visibility != View.VISIBLE) return null
        val loc = IntArray(2); v.getLocationOnScreen(loc)
        if (x < loc[0] || y < loc[1] || x > loc[0] + v.width || y > loc[1] + v.height) return null
        if (v is ViewGroup) {
            var i = v.childCount - 1
            while (i >= 0) { val r = deepest(v.getChildAt(i), x, y); if (r != null) return r; i-- }
        }
        return v
    }

    private fun listenerOf(v: View): String {
        try {
            val gi = View::class.java.getDeclaredMethod("getListenerInfo"); gi.isAccessible = true
            val info = gi.invoke(v) ?: return ""
            val f = info.javaClass.getDeclaredField("mOnClickListener"); f.isAccessible = true
            val l = f.get(info) ?: return ""
            return l.javaClass.name.removePrefix("com.tttt.subtitler.").removePrefix("com.jhaiian.clint.").take(100)
        } catch (_: Throwable) { return "" }
    }

    fun install(app: Application) {
        if (!started.compareAndSet(false, true)) return
        if (!on()) return
        try { startSettle("بداية التشغيل", android.os.Process.getStartUptimeMillis()) } catch (_: Throwable) {}
        try { hookLooper() } catch (_: Throwable) {}
        try { hookLifecycle(app) } catch (_: Throwable) {}
        try { if (Cfg.bool("codetrace_strict", true)) hookStrict() } catch (_: Throwable) {}
    }

    // ===== 2) رسائل الخيط الرئيسي البطيئة =====
    private fun hookLooper() {
        var startNs = 0L
        var what = ""
        Looper.getMainLooper().setMessageLogging(Printer { s ->
            if (s.startsWith(">")) { startNs = System.nanoTime(); what = s }
            else if (s.startsWith("<")) {
                val ms = (System.nanoTime() - startNs) / 1_000_000L
                if (ms >= SLOW_MS && startNs > 0L) {
                    val clean = what.removePrefix(">>>>> Dispatching to ").replace(Regex("\\{[0-9a-f]+\\}"), "").replace("com.tttt.subtitler.", "").trim().take(160)
                    log(if (ms > 60_000L) "💤 التطبيق كان متجمّد في الخلفية " + ms + "ms" else "🐢 رسالة على الخيط الرئيسي خدت " + ms + "ms · " + clean + ctx())
                }
            }
        })
    }

    // ===== 3) الشاشات =====
    private fun hookLifecycle(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityPreCreated(a: Activity, b: Bundle?) { created[a] = SystemClock.uptimeMillis() }
            override fun onActivityCreated(a: Activity, b: Bundle?) {
                val t = created[a]
                log("🪟 " + a.javaClass.simpleName + " اتبنت" + (if (t != null) " (onCreate " + (SystemClock.uptimeMillis() - t) + "ms)" else "") + ctx())
            }
            override fun onActivityResumed(a: Activity) {
                val r0 = SystemClock.uptimeMillis()
                try {
                    val d = a.window?.decorView ?: return
                    d.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                        override fun onPreDraw(): Boolean {
                            try { val o = d.viewTreeObserver; if (o.isAlive) o.removeOnPreDrawListener(this) } catch (_: Throwable) {}
                            log("🎬 " + a.javaClass.simpleName + " ظهر أول فريم بعد " + (SystemClock.uptimeMillis() - r0) + "ms من onResume" + ctx())
                            return true
                        }
                    })
                } catch (_: Throwable) {}
            }
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) { created.remove(a) }
        })
    }

    // ===== 5) قرص على الخيط الرئيسي =====
    private fun hookStrict() {
        if (Build.VERSION.SDK_INT < 28) return
        val direct = Executor { r -> r.run() }
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites()
                .penaltyListener(direct, StrictMode.OnThreadViolationListener { v ->
                    try {
                        if (strictCount >= 60) return@OnThreadViolationListener
                        val f = v.stackTrace.firstOrNull { isApp(it.className) } ?: return@OnThreadViolationListener
                        val key = f.className.substringAfterLast('.') + "." + f.methodName + ":" + f.lineNumber
                        val now = SystemClock.uptimeMillis()
                        val last = strictSeen[key]
                        if (last != null && now - last < 30000L) return@OnThreadViolationListener
                        strictSeen[key] = now; strictCount++
                        val kind = if (v.javaClass.simpleName.contains("Write")) "كتابة" else "قراءة"
                        log("💾 $kind قرص على الخيط الرئيسي · $key" + ctx())
                    } catch (_: Throwable) {}
                }).build()
        )
    }
}
