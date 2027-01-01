package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.*
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.*
import java.util.WeakHashMap

/** (v2253) شكل iOS للمفاتيح والسلايدرات وعلامات الصح والخانات والزوايا. المتصفح والتلفزيون برا. */
object IosKit {
    private val done = WeakHashMap<View, Boolean>()
    private val roots = WeakHashMap<View, Boolean>()
    @Volatile private var tv: Boolean? = null

    fun on(c: Context): Boolean = !(tv ?: (try { DeviceUi.isTv(c) || TvFocus.onCtx(c) } catch (_: Throwable) { false }).also { tv = it })

    /** رمادي iOS الشفاف (systemFill) */
    fun fill(th: Theme): Int = if (th.isLight) 0x1F787880 else 0x52787880
    private fun d(v: View) = v.resources.displayMetrics.density

    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(a: Activity) {
                try { if (a.javaClass.name.startsWith("com.tttt.subtitler") && !a.javaClass.simpleName.startsWith("Tv")) attach(a.window.decorView) } catch (_: Throwable) {}
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    /** بيعدّي على الشاشة دلوقتي، وكمان كل ما حاجة جديدة تظهر (مرة كل ربع ثانية بالكتير) */
    fun attach(root: View) {
        if (!on(root.context)) return
        walk(root)
        if (roots.put(root, true) != null) return
        var waiting = false
        root.viewTreeObserver.addOnGlobalLayoutListener(ViewTreeObserver.OnGlobalLayoutListener {
            if (!waiting) {
                waiting = true
                root.postDelayed({ waiting = false; walk(root) }, 250L)
            }
        })
    }

    private fun walk(v: View) {
        val name = v.javaClass.name
        if (v is android.webkit.WebView || name.startsWith("com.jhaiian") || name.startsWith("androidx.compose")) return
        if (!done.containsKey(v)) {
            try { style(v) } catch (_: Throwable) {}
            if (v.height > 0) done[v] = true
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
    }

    private fun style(v: View) {
        when {
            v is Switch -> switch(v)
            v is CheckBox -> check(v)
            v is RadioButton -> check(v)
            v.javaClass == SeekBar::class.java -> slider(v as SeekBar)
            v.javaClass == ProgressBar::class.java -> bar(v as ProgressBar)
            v is EditText -> field(v)
            else -> { radius(v); pressed(v) }
        }
    }

    private abstract class Flat : Drawable() {
        protected val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private var a = 255
        override fun setAlpha(alpha: Int) { a = alpha; invalidateSelf() }
        protected fun paint(color: Int, dim: Boolean = false) { p.color = color; p.alpha = Color.alpha(color) * a / 255 / (if (dim) 2 else 1) }
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    fun switch(sw: Switch) {
        if (!on(sw.context)) return
        if (done.put(sw, true) != null) return
        val dn = d(sw)
        val off = if (Glass.theme().isLight) 0x3D787880 else 0x66787880
        val track = object : Flat() {
            override fun getIntrinsicHeight() = (31 * dn).toInt()
            override fun getPadding(padding: Rect): Boolean { val s = (5.5f * dn).toInt(); padding.set(s, 0, s, 0); return true }
            override fun isStateful() = true
            override fun onStateChange(state: IntArray): Boolean { invalidateSelf(); return true }
            override fun draw(c: Canvas) {
                paint(if (state.contains(android.R.attr.state_checked)) 0xFF34C759.toInt() else off, !state.contains(android.R.attr.state_enabled))
                val b = RectF(bounds); c.drawRoundRect(b, b.height() / 2f, b.height() / 2f, p)
            }
        }
        val knob = object : Flat() {
            override fun getIntrinsicWidth() = (20 * dn).toInt()
            override fun getIntrinsicHeight() = (31 * dn).toInt()
            override fun draw(c: Canvas) {
                val x = bounds.exactCenterX(); val y = bounds.exactCenterY()
                paint(0x26000000); c.drawCircle(x, y + 1.5f * dn, 13.8f * dn, p)
                paint(Color.WHITE); c.drawCircle(x, y, 13.5f * dn, p)
            }
        }
        sw.thumbTintList = null; sw.trackTintList = null
        sw.showText = false; sw.splitTrack = false; sw.thumbTextPadding = 0
        sw.switchMinWidth = (51 * dn).toInt()
        sw.thumbDrawable = knob; sw.trackDrawable = track
        sw.background = null
        sw.refreshDrawableState()
    }

    fun check(b: CompoundButton) {
        if (!on(b.context)) return
        val dn = d(b); val th = Glass.theme()
        fun mark(on: Boolean, dim: Boolean = false) = object : Flat() {
            override fun getIntrinsicWidth() = (30 * dn).toInt()
            override fun getIntrinsicHeight() = (30 * dn).toInt()
            override fun draw(c: Canvas) {
                val x = bounds.exactCenterX(); val y = bounds.exactCenterY()
                if (on) {
                    p.style = Paint.Style.FILL; paint(th.primary, dim); c.drawCircle(x, y, 11 * dn, p)
                    p.style = Paint.Style.STROKE; paint(th.onPrimary, dim); p.strokeWidth = 2.2f * dn
                    p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
                    val path = Path(); path.moveTo(x - 5 * dn, y); path.lineTo(x - 1.5f * dn, y + 3.5f * dn); path.lineTo(x + 5 * dn, y - 3.5f * dn)
                    c.drawPath(path, p)
                } else {
                    p.style = Paint.Style.STROKE; paint(0xB0787880.toInt(), dim); p.strokeWidth = 1.5f * dn; c.drawCircle(x, y, 10.5f * dn, p)
                }
            }
        }
        b.minHeight = maxOf(b.minHeight, (44 * dn).toInt())
        b.buttonTintList = null
        b.buttonDrawable = StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled, android.R.attr.state_checked), mark(true, true))
            addState(intArrayOf(-android.R.attr.state_enabled), mark(false, true))
            addState(intArrayOf(android.R.attr.state_checked), mark(true))
            addState(intArrayOf(), mark(false))
        }
    }

    private fun line(color: Int, dn: Float): Drawable = GradientDrawable().apply { setColor(color); cornerRadius = 2 * dn }

    private fun layers(dn: Float, second: Boolean): LayerDrawable {
        val th = Glass.theme()
        val clip = { c: Int -> ClipDrawable(line(c, dn), Gravity.LEFT, ClipDrawable.HORIZONTAL) }
        val list = if (second) arrayOf(line(fill(th), dn), clip(0x66999999), clip(th.primary)) else arrayOf(line(fill(th), dn), clip(th.primary))
        val l = LayerDrawable(list)
        l.setId(0, android.R.id.background)
        if (second) { l.setId(1, android.R.id.secondaryProgress); l.setId(2, android.R.id.progress) } else l.setId(1, android.R.id.progress)
        val h = (4 * dn).toInt()
        if (Build.VERSION.SDK_INT >= 23) for (i in 0 until l.numberOfLayers) { l.setLayerHeight(i, h); l.setLayerGravity(i, Gravity.CENTER_VERTICAL or Gravity.FILL_HORIZONTAL) }
        return l
    }

    fun slider(sb: SeekBar) {
        if (!on(sb.context) || Build.VERSION.SDK_INT < 23) return
        if (done.put(sb, true) != null) return
        val dn = d(sb)
        val p0 = sb.progress; val p1 = sb.secondaryProgress
        sb.progressTintList = null; sb.progressBackgroundTintList = null; sb.secondaryProgressTintList = null
        sb.progressDrawable = layers(dn, true)
        sb.progress = 0; sb.progress = p0; sb.secondaryProgress = 0; sb.secondaryProgress = p1
        if (sb.thumb != null) {
            val knob = object : Flat() {
                override fun getIntrinsicWidth() = (30 * dn).toInt()
                override fun getIntrinsicHeight() = (30 * dn).toInt()
                override fun draw(c: Canvas) {
                    val x = bounds.exactCenterX(); val y = bounds.exactCenterY()
                    paint(0x26000000); c.drawCircle(x, y + 1.5f * dn, 13.5f * dn, p)
                    paint(Color.WHITE); c.drawCircle(x, y, 13 * dn, p)
                }
            }
            sb.thumbTintList = null; sb.splitTrack = false
            sb.thumb = knob; sb.thumbOffset = (15 * dn).toInt()
            val side = maxOf(sb.paddingLeft, (16 * dn).toInt())
            sb.setPadding(side, sb.paddingTop, side, sb.paddingBottom)
        }
        sb.background = null
        sb.minimumHeight = maxOf(sb.minimumHeight, (44 * dn).toInt())
    }

    private fun bar(pb: ProgressBar) {
        if (pb.isIndeterminate || Build.VERSION.SDK_INT < 23) return
        val p0 = pb.progress
        pb.progressTintList = null; pb.progressBackgroundTintList = null
        pb.progressDrawable = layers(d(pb), false)
        pb.progress = 0; pb.progress = p0
    }

    private fun field(e: EditText) {
        val dn = d(e); val bg = e.background
        if (bg is GradientDrawable) { (bg.mutate() as GradientDrawable).cornerRadius = 10 * dn; return }
        if (bg is InsetDrawable || bg is StateListDrawable) {
            val s = (12 * dn).toInt(); val t = (9 * dn).toInt()
            e.background = GradientDrawable().apply { setColor(fill(Glass.theme())); cornerRadius = 10 * dn }
            e.setPadding(s, t, s, t)
        }
    }

    /** الكروت والأزرار المعمولة يدوي: الزوايا الكبيرة بتنزل لـ 12 (الكبسولة والدايرة زي ما هما) */
    private fun radius(v: View) {
        if (Build.VERSION.SDK_INT < 24 || v.height <= 0) return
        val g = v.background as? GradientDrawable ?: return
        if (g.shape != GradientDrawable.RECTANGLE) return
        val arr = try { g.cornerRadii } catch (_: Throwable) { null }
        if (arr != null) return
        val r = g.cornerRadius; val dn = d(v)
        if (r > 13 * dn && r < 40 * dn && r < v.height * 0.42f) (g.mutate() as GradientDrawable).cornerRadius = 12 * dn
    }

    /** أي حاجة بتتداس ولها خلفية: بتغمق وانت دايس. طبقة فوقها، من غير ما تلمس اللمس أو الشفافية */
    private fun pressed(v: View) {
        if (!v.isClickable || v.foreground != null || v.height <= 0) return
        val g = v.background as? GradientDrawable ?: return
        val shade = GradientDrawable().apply {
            setColor(0x2E808080)
            if (g.shape == GradientDrawable.OVAL) shape = GradientDrawable.OVAL
            else {
                val arr = try { g.cornerRadii } catch (_: Throwable) { null }
                if (arr != null) cornerRadii = arr else cornerRadius = g.cornerRadius
            }
        }
        v.foreground = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shade)
            addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
        }
    }

    fun box(th: Theme, fillColor: Int, stroke: Int, r0: Int, sw: Int, dn: Float): GradientDrawable = GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = (if (r0 in 10..18) 12 else r0) * dn
        val plain = stroke == th.border
        if (!plain) setStroke(maxOf(1, (sw * dn).toInt()), stroke)
        else if (Color.alpha(fillColor) == 0 || fillColor == th.bg) setStroke(maxOf(1, (dn * 0.5f).toInt()), stroke)
    }

    fun tint(c: Int): ColorStateList = ColorStateList.valueOf(c)
}
