package com.tttt.subtitler

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout

/**
 * (v1991 — تصميم علي) سكلتون رمادي **ساكن** (من غير لمعة ولا أنيميشن) بيغطي وقت انتظار الداتا،
 * بدل ما المستخدم يشوف شاشة فاضية أو «⏳ …» لوحدها.
 * الاستخدام: `Skeleton.show(host, rows, bg, block)` وبعدها `Skeleton.hide(v)` لما الداتا توصل.
 */
object Skeleton {

    private fun rr(radiusDp: Float, color: Int): GradientDrawable =
        GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = radiusDp; setColor(color) }

    /** بيفتح نسخة سكلتون جوه `host` (فوق كل حاجة) وبيرجّعها عشان تتشال بـhide */
    fun show(host: ViewGroup, rows: Int = 6, bg: Int = 0xFF101014.toInt(), block: Int = 0xFF2A2A31.toInt()): View? {
        return try {
            val c: Context = host.context
            val d = c.resources.displayMetrics.density
            val col = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(bg)
                isClickable = true   // بيمنع اللمس يوصل لقايمة فاضية تحت
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                tag = "skeleton"
            }
            val pad = (12 * d).toInt()
            for (i in 0 until rows) {
                val row = LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(pad, (6 * d).toInt(), pad, (6 * d).toInt())
                }
                val thumb = View(c).apply { background = rr(8 * d, block) }
                row.addView(thumb, LinearLayout.LayoutParams((96 * d).toInt(), (54 * d).toInt()))
                val lines = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
                val l1 = View(c).apply { background = rr(4 * d, block) }
                val l2 = View(c).apply { background = rr(4 * d, block) }
                val gap = (8 * d).toInt()
                lines.addView(l1, LinearLayout.LayoutParams(0, (12 * d).toInt(), 0.9f).apply { leftMargin = gap })
                lines.addView(l2, LinearLayout.LayoutParams(0, (10 * d).toInt(), 0.6f).apply { leftMargin = gap; topMargin = (7 * d).toInt() })
                row.addView(lines, LinearLayout.LayoutParams(0, -2, 1f))
                col.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
            host.addView(col, ViewGroup.LayoutParams(-1, -1))
            col
        } catch (_: Throwable) { null }
    }

    fun hide(v: View?) {
        if (v == null) return
        try { (v.parent as? ViewGroup)?.removeView(v) } catch (_: Throwable) {}
    }
}
