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

    private fun off(v: View): Boolean = !Design.isNeo() || try { Skins.dur(300L) <= 0L } catch (_: Throwable) { true }
    private fun isTv(v: View): Boolean = try { DeviceUi.isTv(v.context) } catch (_: Throwable) { false }

    fun install(app: Application) {
        com.jhaiian.clint.ui.joyNeo = Design.isNeo()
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
            override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
                try { key(win.currentFocus, event) } catch (_: Throwable) {}
                return orig.dispatchKeyEvent(event)
            }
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
            if (Math.abs(e.x - x) > slop || Math.abs(e.y - y) > slop) return
            tapX = e.rawX.toInt(); tapY = e.rawY.toInt()
            if (e.eventTime - e.downTime > 450L) { hit(root, e.x.toInt(), e.y.toInt())?.let { lift(it) }; return }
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
                if (windows.put(r, true) == null && !cascade(r)) rise(r)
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

    private val shown = WeakHashMap<View, Boolean>()
    private val groups = WeakHashMap<ViewGroup, Int>()
    private val watched = WeakHashMap<View, Boolean>()
    @Volatile var tapX = -1
    @Volatile var tapY = -1
    private var turn = 0

    /** كل القوايم في الصفحة: بنودها تدخل ورا بعض، واللي يظهر مع السكرول يتحرك هو كمان */
    fun cascade(root: View): Boolean {
        if (off(root)) return true
        val found = ArrayList<ViewGroup>()
        lists(root, 0, found)
        if (found.isEmpty()) return false
        val tv = isTv(root)
        var i = 0
        for (g in found) {
            val style = groups[g] ?: (if (tv) 0 else turn++ % 5)
            groups[g] = style
            for (n in 0 until g.childCount) {
                val k = g.getChildAt(n)
                if (!onScreen(k) || shown[k] == true) continue
                enter(k, style, minOf(i++, 14) * 45L)
                if (n == 0 && !tv) shine(k)
            }
        }
        watch(root)
        return true
    }

    private fun watch(root: View) {
        if (watched.put(root, true) != null) return
        root.viewTreeObserver.addOnScrollChangedListener {
            try {
                for ((g, style) in groups.entries.toList()) {
                    if (!g.isAttachedToWindow || g.rootView !== root.rootView) continue
                    for (n in 0 until g.childCount) {
                        val k = g.getChildAt(n)
                        if (shown[k] != true && onScreen(k)) enter(k, style, 0L)
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun onScreen(v: View): Boolean = v.visibility == View.VISIBLE && v.getGlobalVisibleRect(android.graphics.Rect())

    /** ٠ من تحت · ١ تكبير · ٢ قلبة · ٣ وقعة · ٤ من الجنب */
    private fun enter(k: View, style: Int, delay: Long) {
        shown[k] = true
        if (k is WebView || k is SurfaceView || k is TextureView) return
        if (k.alpha < 1f || k.translationX != 0f || k.translationY != 0f) return
        val d = k.resources.displayMetrics.density
        k.alpha = 0f
        when (style) {
            1 -> { k.scaleX = 0.7f; k.scaleY = 0.7f }
            2 -> { k.cameraDistance = 8000f * d; k.rotationX = -70f }
            3 -> k.translationY = -50f * d
            4 -> k.translationX = 90f * d
            else -> k.translationY = 36f * d
        }
        k.animate().setStartDelay(delay).alpha(1f).translationX(0f).translationY(0f).rotationX(0f).scaleX(1f).scaleY(1f)
            .setDuration(Skins.dur(380L)).setInterpolator(Motion.BOUNCE).withEndAction { k.animate().setStartDelay(0L) }.start()
        k.postDelayed({ k.alpha = 1f; k.translationX = 0f; k.translationY = 0f; k.rotationX = 0f; k.scaleX = 1f; k.scaleY = 1f }, delay + 1200L)
    }

    /** لمعة بتعدّي مرة واحدة على أول كارت */
    private fun shine(v: View) {
        if (Build.VERSION.SDK_INT < 23 || v.foreground != null) return
        v.post {
            if (v.width <= 0 || v.foreground != null) return@post
            val band = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0, 0x33FFFFFF, 0))
            val w = v.width
            band.setBounds(-w / 3, 0, 0, v.height)
            v.overlay.add(band)
            val a = android.animation.ValueAnimator.ofInt(-w / 3, w)
            a.startDelay = 350L
            a.duration = 700L
            a.addUpdateListener { x -> val l = x.animatedValue as Int; band.setBounds(l, 0, l + w / 3, v.height); v.invalidate() }
            a.addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) { v.overlay.remove(band) }
            })
            a.start()
        }
    }

    private fun lists(v: View, depth: Int, out: ArrayList<ViewGroup>) {
        if (v !is ViewGroup || v.visibility != View.VISIBLE || v is WebView || depth > 12) return
        val recycler = v is AbsListView || v.javaClass.name.endsWith("RecyclerView")
        if ((recycler || (v is LinearLayout && v.orientation == LinearLayout.VERTICAL)) && v.childCount >= 3) {
            out.add(v)
            return
        }
        for (i in 0 until v.childCount) lists(v.getChildAt(i), depth + 1, out)
    }

    /** رفعة مع الدوسة المطوّلة */
    private fun lift(v: View) {
        val sx = v.scaleX
        val sy = v.scaleY
        v.animate().setStartDelay(0L).scaleX(sx * 1.06f).scaleY(sy * 1.06f).setDuration(Skins.dur(140L))
            .withEndAction { v.animate().scaleX(sx).scaleY(sy).setDuration(Skins.dur(220L)).start() }.start()
    }

    /** دوسة OK من الريموت: أيقونة العنصر المختار تتهز */
    fun key(focused: View?, e: android.view.KeyEvent) {
        val ok = e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == android.view.KeyEvent.KEYCODE_ENTER
        if (!ok || e.action != android.view.KeyEvent.ACTION_UP || focused == null || off(focused)) return
        iconIn(focused)?.let { wiggle(it) }
        focused.rootView.postDelayed({ scanWindows() }, 60L)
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
}
