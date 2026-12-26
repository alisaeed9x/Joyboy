package com.tttt.subtitler

import android.app.Activity
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** (v2251) شريط زجاجي نسخة من الشريط السفلي: نفس الرسمة (GlassNavBar)، الفقاعة، الحركة، والسحب بالصباع. شريط يوتيوب (رئيسية · بحث · الاشتراكات · أنا) */
class GlassRail(act: Activity, private val ui: Ui, th: Theme, items: List<Pair<String, String>>, private val onTap: (Int) -> Unit) : LinearLayout(act) {
    private val bar = GlassNavBar(act.resources.displayMetrics.density, th.primary)
    private val cells = ArrayList<LinearLayout>()
    private val icons = ArrayList<IconTextView>()
    private val labels = ArrayList<TextView>()
    private val badges = ArrayList<TextView>()
    private var active = 0
    private var moving = false
    private var drag = false
    private var downX = 0f
    private var downY = 0f
    private var lastNear = -1
    private var iconDy = 0f
    private var anim: android.animation.ValueAnimator? = null
    private val doneMoving = Runnable { moving = false }
    private val slop = android.view.ViewConfiguration.get(act).scaledTouchSlop

    init {
        orientation = HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL
        background = bar
        setPadding(ui.dp(10), bar.lift, ui.dp(10), 0)
        clipChildren = false; clipToPadding = false
        items.forEachIndexed { i, d ->
            val icon = IconTextView(act).apply { text = d.first; textSize = 16f; gravity = Gravity.CENTER; includeFontPadding = false; setTextColor(-1) }
            val lab = ui.text(d.second, 11f, -1, true).apply { gravity = Gravity.CENTER; maxLines = 1; setSingleLine() }
            val badge = TextView(act).apply {
                textSize = 8.5f; setTextColor(-1); gravity = Gravity.CENTER; includeFontPadding = false
                setPadding(ui.dp(3), 0, ui.dp(3), 0); minWidth = ui.dp(14)
                background = GradientDrawable().apply { setColor(th.danger); cornerRadius = ui.dp(8).toFloat() }
                visibility = View.GONE
            }
            val box = FrameLayout(act).apply {
                clipChildren = false
                addView(icon, FrameLayout.LayoutParams(ui.dp(24), ui.dp(20), Gravity.CENTER))
                addView(badge, FrameLayout.LayoutParams(-2, ui.dp(14), Gravity.TOP or Gravity.END))
            }
            val cell = LinearLayout(act).apply {
                orientation = VERTICAL; gravity = Gravity.CENTER; setPadding(0, ui.dp(3), 0, ui.dp(2))
                clipChildren = false
                addView(box, LinearLayout.LayoutParams(ui.dp(38), ui.dp(20)))
                addView(lab, LinearLayout.LayoutParams(-2, -2))
                Glass.pressable(this)
                setOnClickListener { select(i); postOnAnimation { onTap(i) } }
            }
            icons.add(icon); labels.add(lab); badges.add(badge); cells.add(cell)
            addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
        paint()
    }

    fun select(i: Int) {
        if (i < 0 || i >= cells.size) return
        val changed = i != active
        active = i; paint()
        if (changed || !moving) place(changed)
    }

    fun badge(i: Int, n: Int) {
        val b = badges.getOrNull(i) ?: return
        b.text = if (n > 99) "99+" else n.toString()
        b.visibility = if (n > 0) View.VISIBLE else View.GONE
    }

    private fun paint() {
        for (i in labels.indices) labels[i].setTextColor(if (i == active) -1 else 0xD9FFFFFF.toInt())
    }

    /** الفقاعة في x: أقرب أيقونة تطلع جوهها وتكبر */
    private fun moveTo(x: Float) {
        bar.cx = x
        val near = nearest(x)
        for (i in icons.indices) {
            val o = icons[i]; val c = cells[i]
            if (c.width <= 0) continue
            val q = Math.abs(c.left + c.width / 2f - x) / c.width
            if (i == near) {
                val a = (1f - q * 2.4f).coerceIn(0f, 1f)
                o.translationY = iconDy; o.scaleX = 0.5f + 0.65f * a; o.scaleY = 0.5f + 0.65f * a; o.alpha = a
            } else {
                o.translationY = 0f; o.scaleX = 1f; o.scaleY = 1f; o.alpha = (q * 2f - 0.7f).coerceIn(0f, 1f)
            }
        }
    }

    private fun nearest(x: Float): Int {
        var best = -1; var bd = Float.MAX_VALUE
        cells.forEachIndexed { i, c -> if (c.width > 0) { val q = Math.abs(c.left + c.width / 2f - x); if (q < bd) { bd = q; best = i } } }
        return best
    }

    private fun place(animate: Boolean) {
        val c = cells.getOrNull(active) ?: return
        val icon = icons[active]
        if (c.width <= 0 || icon.height <= 0) return
        val box = Rect()
        icon.getDrawingRect(box); offsetDescendantRectToMyCoords(icon, box)
        iconDy = bar.lift + (height - bar.lift) * 0.05f - box.exactCenterY()
        bar.step = c.width.toFloat()
        val x = c.left + c.width / 2f
        anim?.cancel()
        for (o in icons) o.animate().cancel()
        if (animate && isShown && bar.cx >= 0 && Math.abs(bar.cx - x) > 0.5f) {
            moving = true
            anim = android.animation.ValueAnimator.ofFloat(bar.cx, x).apply {
                duration = 270L; interpolator = android.view.animation.PathInterpolator(0.65f, 0f, 0.35f, 1f)
                addUpdateListener { moveTo(it.animatedValue as Float) }
                start()
            }
            removeCallbacks(doneMoving); postDelayed(doneMoving, 300L)
        } else { moving = false; moveTo(x) }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (!moving && !drag) place(false)
    }

    private fun follow(x: Float) {
        if (cells.isEmpty()) return
        anim?.cancel()
        moveTo(x.coerceIn(cells.minOf { it.left + it.width / 2f }, cells.maxOf { it.left + it.width / 2f }))
        val near = nearest(x)
        if (near != lastNear) { if (lastNear >= 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); lastNear = near }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; drag = false }
            MotionEvent.ACTION_MOVE -> if (!drag && Math.abs(e.x - downX) > slop * 1.5f && Math.abs(e.x - downX) > Math.abs(e.y - downY) * 1.3f) {
                drag = true; lastNear = -1; parent?.requestDisallowInterceptTouchEvent(true); follow(e.x); return true
            }
        }
        return false
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!drag) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> follow(e.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                drag = false
                val i = if (e.actionMasked == MotionEvent.ACTION_UP) nearest(e.x) else -1
                if (i >= 0) cells[i].performClick() else place(true)
            }
        }
        return true
    }
}
