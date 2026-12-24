package com.tttt.subtitler

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/** (v2220) صفحتين جنب بعض بالسحب: التانية يمين أو شمال حسب اتجاه اللغة */
class SwipePages(ctx: Context, private val pages: List<View>, private val rtl: Boolean, private val onPage: (Int) -> Unit) : FrameLayout(ctx) {
    var page = 0
        private set
    private var x0 = 0f
    private var y0 = 0f
    private var drag = false
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    init {
        for (p in pages) addView(p, LayoutParams(-1, -1))
        show(0)
    }

    fun show(i: Int) {
        page = i.coerceIn(0, pages.size - 1)
        for ((k, p) in pages.withIndex()) p.visibility = if (k == page) View.VISIBLE else View.GONE
        onPage(page)
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x0 = e.x; y0 = e.y; drag = false }
            MotionEvent.ACTION_MOVE -> if (!drag && abs(e.x - x0) > slop * 2 && abs(e.x - x0) > abs(e.y - y0) * 1.5f) {
                drag = true
                parent?.requestDisallowInterceptTouchEvent(true)
            }
        }
        return drag
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { x0 = e.x; y0 = e.y }
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val dx = e.x - x0
            if (abs(dx) > slop * 3) show(page + if ((dx > 0) == rtl) 1 else -1)
            drag = false
        }
        return true
    }
}
