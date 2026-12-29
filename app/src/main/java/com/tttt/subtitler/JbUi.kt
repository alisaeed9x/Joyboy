package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.View

/** (v2299 — تصميم اعتمده علي) المكوّنات المشتركة للتصميم الجديد: سطح معدني بحبيبات، وأرضية النقط، وحلقة الاستهلاك. */
object JbUi {
    /** التوهّج والانعكاس: مقفولين في Lite والتلفزيون */
    fun fx(a: Activity): Boolean =
        !a.packageName.endsWith(".lite") && !(try { DeviceUi.isTv(a) } catch (_: Throwable) { false })

    val grain: Bitmap by lazy {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); val q = Paint(); val r = java.util.Random(7)
        repeat(900) {
            q.color = if (r.nextBoolean()) 0x14FFE6D7 else 0x26000000
            val x = r.nextInt(96).toFloat(); val y = r.nextInt(96).toFloat()
            cv.drawRect(x, y, x + 1 + r.nextInt(5), y + 1, q)
        }
        b
    }

    fun alpha(color: Int, a: Float): Int = (color and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

    fun mix(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())

    /** لون تقسيمة مشتق من لون الثيم (مفيش ألوان ثابتة) */
    fun shade(th: Theme, turn: Float): Int {
        val h = FloatArray(3); Color.colorToHSV(th.primary, h)
        h[0] = (h[0] + turn) % 360f; h[1] = h[1].coerceAtLeast(0.35f)
        return Color.HSVToColor(h)
    }

    fun surface(th: Theme, radius: Float, density: Float, on: Boolean = false): Drawable = JbSurface(th, radius, density, on)

    /** (v2329) كارت صفحة: سطح نيو على الموبايل، وأي حاجة تانية بترجّع الخلفية القديمة */
    fun card(ui: Ui, th: Theme, radiusDp: Int, on: Boolean, old: Drawable): Drawable =
        if (Design.isNeo() && !TvFocus.onCtx(ui.ctx)) surface(th, ui.dp(radiusDp).toFloat(), ui.ctx.resources.displayMetrics.density, on) else old

    /** (v2330) أزرار وكروت يوتيوب: المختار (on) بيفضل مليان زي ما هو */
    fun yt(ui: Ui, radiusDp: Int, on: Boolean, old: Drawable): Drawable =
        if (!on && Design.isNeo() && !TvFocus.onCtx(ui.ctx)) surface(Themes.current(), ui.dp(radiusDp).toFloat(), ui.ctx.resources.displayMetrics.density) else old

    /** (v2330) كارت فيديو: سطح وحشوة حواليه (نيو موبايل بس) */
    fun frame(ui: Ui, v: View) {
        if (!Design.isNeo() || TvFocus.onCtx(ui.ctx)) return
        v.background = surface(Themes.current(), ui.dp(18).toFloat(), ui.ctx.resources.displayMetrics.density)
        v.setPadding(ui.dp(7), ui.dp(7), ui.dp(7), ui.dp(7))
    }

    /** (v2330) صف قايمة: كارت جوه الصف بمسافة بين كل صفين (نيو موبايل بس) */
    fun frameRow(ui: Ui, v: View) {
        if (!Design.isNeo() || TvFocus.onCtx(ui.ctx)) return
        v.background = android.graphics.drawable.InsetDrawable(surface(Themes.current(), ui.dp(16).toFloat(), ui.ctx.resources.displayMetrics.density), ui.dp(8), ui.dp(3), ui.dp(8), ui.dp(3))
        v.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
    }

    /** خلفية لوح من تحت. InsetDrawable عشان Glass.restyle مايغيّرش أركانها */
    fun sheetBg(th: Theme, d: Float): Drawable {
        val r = 28 * d
        return android.graphics.drawable.InsetDrawable(android.graphics.drawable.GradientDrawable().apply {
            setColor(th.surface or 0xFF000000.toInt()); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }, 0)
    }

    /** (v2319) عنوان النافذة */
    fun title(ui: Ui, th: Theme, t: String) = ui.text(t, 20f, th.text, true)

    /** (v2319) كارت بسطرين بيتداس، المختار بإطار. بيشتغل بالريموت */
    fun row(a: Activity, ui: Ui, th: Theme, main: String, sub: String = "", on: Boolean = false, click: (() -> Unit)? = null): android.widget.LinearLayout {
        val d = a.resources.displayMetrics.density
        return android.widget.LinearLayout(a).apply {
            orientation = android.widget.LinearLayout.VERTICAL; layoutDirection = I18n.pageDir
            gravity = android.view.Gravity.CENTER_VERTICAL; minimumHeight = ui.dp(50)
            background = surface(th, 16 * d, d, on); setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
            addView(ui.text(main, 13.5f, if (on) th.primary else th.text, true))
            if (sub.isNotEmpty()) addView(ui.text(sub, 12f, th.muted))
            if (click != null) { isClickable = true; isFocusable = true; setOnClickListener { click() } }
        }
    }

    /** زرار بعرض النافذة كله: main = مليان بلون الثيم. بيشتغل بالريموت */
    fun action(a: Activity, ui: Ui, th: Theme, t: String, main: Boolean, click: () -> Unit): View = IconTextView(a).apply {
        val d = a.resources.displayMetrics.density
        text = t; textSize = 15f; gravity = android.view.Gravity.CENTER; minHeight = ui.dp(50)
        if (main) typeface = Typeface.DEFAULT_BOLD
        setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10))
        setTextColor(if (main) onFill(th.primary) else th.text)
        background = if (main) android.graphics.drawable.GradientDrawable().apply { setColor(th.primary); cornerRadius = ui.dp(17).toFloat() }
                     else surface(th, 17 * d, d)
        isClickable = true; isFocusable = true; setOnClickListener { click() }
    }

    /** صف أعمدة متساوية بين كل اتنين ٨ (الأزرار بتملا العرض كله) */
    fun cols(a: Activity, ui: Ui, views: List<View>): android.widget.LinearLayout = android.widget.LinearLayout(a).apply {
        orientation = android.widget.LinearLayout.HORIZONTAL; layoutDirection = I18n.pageDir
        views.forEachIndexed { i, v -> addView(v, android.widget.LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = ui.dp(8) }) }
    }

    /** عنوان اليوم في القوايم اللي بالتاريخ */
    fun day(ts: Long): String {
        val f = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
        val d = f.format(java.util.Date(ts)); val now = System.currentTimeMillis()
        return when (d) {
            f.format(java.util.Date(now)) -> "النهارده"
            f.format(java.util.Date(now - 86_400_000L)) -> "امبارح"
            else -> java.text.SimpleDateFormat("d/M/yyyy", java.util.Locale.US).format(java.util.Date(ts))
        }
    }

    /** لون الكتابة فوق زرار مليان */
    fun onFill(c: Int): Int = if (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c) > 140) 0xFF1D1513.toInt() else Color.WHITE

    /** المقبض: سحب لتحت يقفل اللوح */
    fun handle(c: Context, th: Theme, panel: View, canClose: Boolean, close: () -> Unit): View {
        val d = c.resources.displayMetrics.density
        val grab = android.widget.FrameLayout(c)
        grab.addView(View(c).apply { background = android.graphics.drawable.GradientDrawable().apply { setColor(th.border); cornerRadius = 3 * d } },
            android.widget.FrameLayout.LayoutParams((42 * d).toInt(), (5 * d).toInt(), android.view.Gravity.CENTER))
        var downY = 0f
        grab.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> downY = e.rawY
                android.view.MotionEvent.ACTION_MOVE -> if (canClose) panel.translationY = (e.rawY - downY).coerceAtLeast(0f)
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                    if (canClose && e.rawY - downY > 70 * d) close() else panel.animate().translationY(0f).setDuration(160L).start()
            }
            true
        }
        return grab
    }
}

/** إضاءة من فوق يمين (اتجاه واحد في البرنامج كله) + حبيبات + لمعة على الحافة */
private class JbSurface(private val th: Theme, private val radius: Float, private val d: Float, private val on: Boolean) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tex = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(JbUi.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val box = RectF()

    override fun onBoundsChange(b: Rect) {
        box.set(b); box.inset(d, d)
        fill.shader = LinearGradient(box.right, box.top, box.left, box.bottom,
            intArrayOf(JbUi.mix(th.card, th.text, 0.10f), th.card, JbUi.mix(th.card, th.bg, 0.6f)),
            floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
    }

    override fun draw(c: Canvas) {
        c.drawRoundRect(box, radius, radius, fill)
        c.drawRoundRect(box, radius, radius, tex)
        line.strokeWidth = if (on) 2 * d else d
        line.color = if (on) th.primary else th.border
        c.drawRoundRect(box, radius, radius, line)
        line.strokeWidth = d; line.color = JbUi.alpha(th.text, 0.14f)
        c.drawLine(box.left + radius, box.top + d, box.right - radius, box.top + d, line)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** نقطة واحدة متكررة بمنظور، بتنوّر كل ما تقرب من العنصر المضيء */
private fun floorDots(cv: Canvas, p: Paint, th: Theme, d: Float, cx: Float, top: Float, bottom: Float, rows: Int) {
    p.style = Paint.Style.FILL; p.shader = null
    for (row in 0 until rows) {
        val z = row / (rows - 1f); val y = top + z * z * (bottom - top - 4 * d); val count = 12 + row
        for (k in 0..count) {
            val x = cx + (k - count / 2f) * (17 * d + z * 16 * d)
            val lit = (1f - kotlin.math.hypot((x - cx) / (150 * d), (y - top) / (80 * d))).coerceAtLeast(0f)
            p.color = JbUi.alpha(if (lit > 0.35f) th.primary else th.muted, 0.18f + 0.6f * lit)
            cv.drawOval(x - (2 + z * 4) * d, y - (1 + z * 1.5f) * d, x + (2 + z * 4) * d, y + (1 + z * 1.5f) * d, p)
        }
    }
}

/** بطل صفحة «المزيد»: خط مضيء وتحته أرضية النقط (من غير مؤثرات: خط رفيع بس) */
class JbFloor(c: Context, private val th: Theme, private val fx: Boolean) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val y = 8 * d; val pad = 12 * d
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.shader = null
        if (fx) for (i in 0 until 3) {
            p.strokeWidth = (14 - i * 4) * d; p.color = JbUi.alpha(th.primary, 0.08f + i * 0.08f)
            cv.drawLine(pad, y, w - pad, y, p)
        }
        p.strokeWidth = 1.5f * d; p.color = th.primary
        cv.drawLine(pad, y, w - pad, y, p)
        if (fx) floorDots(cv, p, th, d, w / 2f, y + 8 * d, height.toFloat(), 4)
    }
}

/** حلقة الاستهلاك: معدن بحبيبات، تقسيمات متوهّجة، وانعكاس على الأرضية. ثابتة (مفيش حركة). */
class JbNetRing(c: Context, private val th: Theme, private val fx: Boolean,
                private val fracs: FloatArray, private val colors: IntArray,
                private val big: String, private val small: String) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var metal: Shader? = null
    private val grain: Shader = BitmapShader(JbUi.grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)

    /** ارتفاع العنصر المطلوب بالـdp */
    val heightDp: Int get() = if (fx) 224 else 160

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        metal = LinearGradient(w / 2f + 80 * d, 0f, w / 2f - 80 * d, 160 * d,
            intArrayOf(th.border, th.card, th.muted, th.card), floatArrayOf(0f, 0.35f, 0.6f, 1f), Shader.TileMode.CLAMP)
    }

    private fun ring(cv: Canvas, cx: Float, cy: Float, r: Float, a: Float) {
        box.set(cx - r, cy - r, cx + r, cy + r)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 12 * d; p.shader = metal; p.alpha = (255 * a).toInt()
        cv.drawOval(box, p)
        var from = -90f
        for (i in fracs.indices) {
            val sweep = 360f * fracs[i]
            if (sweep > 0f) {
                val gap = if (sweep > 10f) 4f else 0f
                p.shader = null
                if (fx) {
                    p.strokeWidth = 22 * d; p.color = JbUi.alpha(colors[i], 0.10f * a); cv.drawArc(box, from + gap, sweep - gap * 2, false, p)
                    p.strokeWidth = 15 * d; p.color = JbUi.alpha(colors[i], 0.20f * a); cv.drawArc(box, from + gap, sweep - gap * 2, false, p)
                }
                p.strokeWidth = 7 * d; p.color = JbUi.alpha(colors[i], a); cv.drawArc(box, from + gap, (sweep - gap * 2).coerceAtLeast(1f), false, p)
            }
            from += sweep
        }
        p.strokeWidth = 12 * d; p.shader = grain; p.alpha = (255 * a).toInt(); cv.drawOval(box, p)
        p.shader = null; p.alpha = 255
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = 80 * d; val r = 64 * d; val floor = 156 * d
        if (fx) {
            floorDots(cv, p, th, d, cx, floor, h, 8)
            cv.save(); cv.clipRect(0f, floor, w, h); cv.scale(1f, -1f, 0f, floor); ring(cv, cx, cy, r, 0.22f); cv.restore()
        }
        ring(cv, cx, cy, r, 1f)
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        p.color = th.text; p.textSize = (if (big.length > 5) 24f else 34f) * d
        cv.drawText(big, cx, cy + 6 * d, p)
        p.typeface = Typeface.DEFAULT; p.color = th.muted; p.textSize = 12.5f * d
        cv.drawText(small, cx, cy + 28 * d, p)
    }
}

/** بطل الحوارات: دايرة فيها أيقونة وتحتها أرضية النقط */
class JbHero(c: Context, private val th: Theme, private val fx: Boolean, icon: String, color: Int) : android.widget.FrameLayout(c) {
    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val disc = IconTextView(c).apply { text = icon; textSize = 24f; gravity = android.view.Gravity.CENTER }

    init {
        setWillNotDraw(false)
        addView(disc, LayoutParams((64 * d).toInt(), (64 * d).toInt(), android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL))
        tint(color)
    }

    fun tint(color: Int) {
        disc.setTextColor(color)
        disc.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(th.card); setStroke((2 * d).toInt(), color) }
        invalidate()
    }

    override fun onDraw(cv: Canvas) {
        if (fx) floorDots(cv, p, th, d, width / 2f, 72 * d, height.toFloat(), 4)
    }
}
