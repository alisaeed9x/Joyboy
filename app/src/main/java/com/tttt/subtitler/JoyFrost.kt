package com.tttt.subtitler

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.webkit.WebView

/** (v1954 — طلب علي) بلور كبسولتي المتصفح من غير رعشة: بدل البلور الحي (اللي كان بيسجّل الـWebView جوه RenderNode كل فريم)،
 *  بناخد لقطة صغيرة للصفحة اللي تحت الكبسولة ونبلّرها صورة ثابتة. أثناء سكرول الصفحة البلور بيخفت (الكبسولة تبان بلونها بس)،
 *  ولما السكرول يقف ~0.25ث بياخد لقطة جديدة ويظهر تاني بهدوء. مفيش أي حاجة بتتحسب مع كل فريم. */
class JoyFrost(ctx: Context, private val tint: Int) : View(ctx) {
    companion object {
        const val TAG = "joy_frost"
        /** بيربط كل كبسولة (فيها JoyFrost) بصفحة المتصفح اللي تحتها. Cfg browser_frost=false بيقفله */
        fun attach(content: View, bars: List<View>) {
            try { if (!Cfg.bool("browser_frost", true)) return } catch (_: Throwable) {}
            for (b in bars) { try { (b.findViewWithTag<View>(TAG) as? JoyFrost)?.bind(content) } catch (_: Throwable) {} }
        }
        private fun webOf(v: View?): WebView? {
            if (v == null) return null
            if (v is WebView) return v
            if (v is ViewGroup) for (i in 0 until v.childCount) { val w = webOf(v.getChildAt(i)); if (w != null) return w }
            return null
        }
    }
    private var src: View? = null
    private var bmp: Bitmap? = null
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val tintPaint = Paint().apply { color = tint }
    private val dst = Rect()
    private val h = Handler(Looper.getMainLooper())
    private var lastY = Int.MIN_VALUE
    private var attached = false
    private var listening = false
    private val idle = Runnable { snapshot(); animate().alpha(1f).setDuration(220L).start() }
    private val poll = object : Runnable {
        override fun run() { if (!attached) return; if (alpha > 0.9f) snapshot(); h.postDelayed(this, 3000L) }
    }
    private val scrollL = ViewTreeObserver.OnScrollChangedListener { onScroll() }

    init {
        alpha = 0f
        tag = TAG
        if (Build.VERSION.SDK_INT >= 31) { try { setRenderEffect(RenderEffect.createBlurEffect(16f, 16f, Shader.TileMode.CLAMP)) } catch (_: Throwable) {} }
    }

    fun bind(content: View) {
        unlisten()
        src = content
        listen()
        h.removeCallbacks(idle); h.postDelayed(idle, 700L)
    }

    private fun listen() {
        val s = src ?: return
        if (listening) return
        try { val o = s.viewTreeObserver; if (o.isAlive) { o.addOnScrollChangedListener(scrollL); listening = true } } catch (_: Throwable) {}
    }
    private fun unlisten() {
        val s = src
        if (listening && s != null) { try { val o = s.viewTreeObserver; if (o.isAlive) o.removeOnScrollChangedListener(scrollL) } catch (_: Throwable) {} }
        listening = false
    }

    private fun onScroll() {
        val y = webOf(src)?.scrollY ?: return
        if (y == lastY) return
        lastY = y
        h.removeCallbacks(idle)
        if (alpha > 0f) { animate().cancel(); animate().alpha(0f).setDuration(120L).start() }
        h.postDelayed(idle, 260L)
    }

    private fun snapshot() {
        val s = src ?: return
        if (width <= 0 || height <= 0 || s.width <= 0 || s.height <= 0) return
        try {
            val a = IntArray(2); val b = IntArray(2)
            getLocationInWindow(a); s.getLocationInWindow(b)
            val sc = 0.2f
            val w = maxOf(1, (width * sc).toInt()); val hh = maxOf(1, (height * sc).toInt())
            var bm = bmp
            if (bm == null || bm.width != w || bm.height != hh) { bm = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888); bmp = bm }
            val c = Canvas(bm!!)
            c.drawColor(0, PorterDuff.Mode.CLEAR)
            c.scale(sc, sc)
            c.translate(-(a[0] - b[0]).toFloat(), -(a[1] - b[1]).toFloat())
            s.draw(c)
            invalidate()
        } catch (t: Throwable) { try { LogStore.err("JoyFrost:snapshot", t) } catch (_: Throwable) {} }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true; listen()
        h.removeCallbacks(poll); h.postDelayed(poll, 3000L)
    }
    override fun onDetachedFromWindow() {
        attached = false; unlisten()
        h.removeCallbacks(poll); h.removeCallbacks(idle)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val b = bmp
        if (b != null) { dst.set(0, 0, width, height); canvas.drawBitmap(b, null, dst, paint) }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tintPaint)
    }
}
