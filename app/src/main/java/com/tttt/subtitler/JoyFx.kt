package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.webkit.WebView
import android.widget.AbsListView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.WeakHashMap

/**
 * (v2311 — طلب علي) حركات عامة من مكان واحد: شلال لبنود الصفحات والنوافذ، ونطّة للأيقونة عند الدوسة.
 * مقفولة على التلفزيون (ليه هالة الفوكس) ومع «تقليل الحركة».
 */
object JoyFx {
    private val seen = WeakHashMap<Activity, Boolean>()
    private val windows = WeakHashMap<View, Boolean>()

    private fun off(v: View): Boolean = try { Skins.dur(300L) <= 0L || DeviceUi.isTv(v.context) } catch (_: Throwable) { true }

    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(a: Activity) {
                if (seen.put(a, true) != null) return
                try {
                    hook(a.window)
                    val decor = a.window.decorView
                    if (!a.javaClass.simpleName.contains("Player")) decor.postDelayed({
                        try { a.findViewById<View>(android.R.id.content)?.let { if (!cascade(it)) rise(it) } } catch (_: Throwable) {}
                    }, 30L)
                } catch (_: Throwable) {}
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    /** بيراقب الدوسات في نافذة من غير ما يعترضها */
    fun hook(w: Window?) {
        val win = w ?: return
        val orig = win.callback ?: return
        val tap = Tap()
        win.callback = object : Window.Callback by orig {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                try { tap.feed(win.decorView, event) } catch (_: Throwable) {}
                return orig.dispatchTouchEvent(event)
            }
        }
    }

    class Tap {
        private var x = 0f
        private var y = 0f
        fun feed(root: View, e: MotionEvent) {
            if (e.actionMasked == MotionEvent.ACTION_DOWN) { x = e.x; y = e.y; remember(); return }
            if (e.actionMasked != MotionEvent.ACTION_UP || off(root)) return
            val slop = ViewConfiguration.get(root.context).scaledTouchSlop
            if (Math.abs(e.x - x) > slop || Math.abs(e.y - y) > slop || e.eventTime - e.downTime > 450L) return
            hit(root, e.x.toInt(), e.y.toInt())?.let { target -> iconIn(target)?.let { wiggle(it) } }
            root.postDelayed({ scanWindows() }, 60L)
        }
    }

    /** النوافذ المفتوحة قبل الدوسة: مابتتحركش تاني */
    private fun remember() {
        if (Build.VERSION.SDK_INT < 29) return
        try { for (r in android.view.inspector.WindowInspector.getGlobalWindowViews()) windows[r] = true } catch (_: Throwable) {}
    }

    /** النوافذ الجديدة اللي ظهرت بعد الدوسة (أي Dialog أو قايمة) — أندرويد 10+ */
    private fun scanWindows() {
        if (Build.VERSION.SDK_INT < 29) return
        try {
            for (r in android.view.inspector.WindowInspector.getGlobalWindowViews()) {
                if (windows.put(r, true) == null) cascade(r)
            }
        } catch (_: Throwable) {}
    }

    private fun hit(v: View, x: Int, y: Int): View? {
        if (v.visibility != View.VISIBLE) return null
        val r = android.graphics.Rect()
        if (!v.getGlobalVisibleRect(r) || !r.contains(x, y)) return null
        if (v is ViewGroup) for (i in v.childCount - 1 downTo 0) hit(v.getChildAt(i), x, y)?.let { return it }
        return if (v.isClickable) v else null
    }

    private fun iconIn(v: View): View? {
        val max = 96 * v.resources.displayMetrics.density
        val small = v.width > 0 && v.width <= max && v.height <= max
        if (small && v is ImageView) return v
        if (small && v is TextView && v.text.length in 1..3) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) iconIn(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun wiggle(v: View) {
        val base = v.rotation
        val sx = v.scaleX
        val sy = v.scaleY
        val a = android.animation.ValueAnimator.ofFloat(0f, 1f)
        a.duration = Skins.dur(420L)
        a.addUpdateListener { an ->
            val t = an.animatedValue as Float
            val wave = Math.sin(t * Math.PI * 3).toFloat() * (1f - t)
            v.rotation = base + 16f * wave
            val pop = 1f + 0.22f * Math.sin(t * Math.PI).toFloat()
            v.scaleX = sx * pop
            v.scaleY = sy * pop
        }
        a.start()
    }

    /** أول قايمة/عمود فيه بنود: يدخلوا ورا بعض من تحت */
    fun cascade(root: View): Boolean {
        if (off(root)) return true
        val group = list(root, 0) ?: return false
        val kids = (0 until group.childCount).map { group.getChildAt(it) }.filter { it.visibility == View.VISIBLE }.take(10)
        if (kids.any { it.alpha < 1f || it.translationY != 0f || it is WebView || it is SurfaceView || it is TextureView }) return true
        val dy = 36 * root.resources.displayMetrics.density
        kids.forEachIndexed { i, k ->
            k.alpha = 0f
            k.translationY = dy
            k.animate().setStartDelay(i * 45L).alpha(1f).translationY(0f).setDuration(Skins.dur(380L)).setInterpolator(Motion.BOUNCE)
                .withEndAction { k.animate().setStartDelay(0L) }.start()
        }
        root.postDelayed({ kids.forEach { it.alpha = 1f; it.translationY = 0f } }, 1400L)
        return true
    }

    /** صفحة من غير قايمة (زي صفحات المتصفح): تطلع كلها من تحت */
    private fun rise(v: View) {
        if (off(v) || v.translationY != 0f) return
        v.translationY = 48 * v.resources.displayMetrics.density
        v.animate().setStartDelay(0L).translationY(0f).setDuration(Skins.dur(380L)).setInterpolator(Motion.BOUNCE).start()
    }

    /** ستارة جانبية */
    fun side(v: View) {
        if (off(v)) return
        v.post {
            val fromRight = v.left > 0
            v.translationX = if (fromRight) v.width.toFloat() else -v.width.toFloat()
            v.animate().setStartDelay(0L).translationX(0f).setDuration(Skins.dur(320L)).setInterpolator(Motion.BOUNCE_CLOSE).start()
        }
    }

    private fun list(v: View, depth: Int): ViewGroup? {
        if (v !is ViewGroup || v.visibility != View.VISIBLE || v is WebView || depth > 8) return null
        val isList = v is AbsListView || v.javaClass.name.endsWith("RecyclerView") || (v is LinearLayout && v.orientation == LinearLayout.VERTICAL)
        if (isList && v.childCount >= 3) return v
        for (i in 0 until v.childCount) list(v.getChildAt(i), depth + 1)?.let { return it }
        return null
    }
}
