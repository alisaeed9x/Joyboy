package com.jhaiian.clint.app

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * (v1941) نقطة ربط Joyboy بالمتصفح: التطبيق بيسجّل هنا (من JoyApp):
 *  - bar: شريط الأدوات السفلي بتاع Joyboy (نفس شريط الميديا ويوتيوب) — بيتحط تحت صفحة المتصفح
 *  - onPanic: إجراء إضافي لما زرار الطوارئ الأحمر يتدوس (جانب Joyboy)
 */
object JoyHost {
    @JvmField var bar: ((Activity) -> View?)? = null
    @JvmField var onPanic: ((Activity) -> Unit)? = null

    private fun dp(a: Activity, v: Int): Int = (v * a.resources.displayMetrics.density + 0.5f).toInt()

    /** بيلف صفحة المتصفح: [المحتوى] فوق [شريط Joyboy] + زرار الطوارئ الأحمر عايم */
    fun wrap(act: Activity, content: View, panic: () -> Unit): View {
        val joyBar = try { bar?.invoke(act) } catch (_: Throwable) { null }
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            if (joyBar != null) addView(joyBar, LinearLayout.LayoutParams(-1, -2))
        }
        val root = FrameLayout(act)
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        val sos = TextView(act).apply {
            text = "🚨"; textSize = 19f; gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#E53935")); setStroke(dp(act, 2), Color.WHITE) }
            elevation = dp(act, 6).toFloat(); alpha = 0.92f
            contentDescription = "طوارئ"
            setOnClickListener { try { panic() } catch (_: Throwable) {} }
        }
        root.addView(sos, FrameLayout.LayoutParams(dp(act, 44), dp(act, 44), Gravity.END or Gravity.CENTER_VERTICAL).apply { rightMargin = dp(act, 10); topMargin = dp(act, 150) })
        return root
    }

    /** زرار الطوارئ: وقّف أي ميديا في الصفحة، ارجع لجوجل، وبلّغ Joyboy */
    fun panic(act: Activity, webView: android.webkit.WebView?) {
        try { webView?.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){try{m.pause()}catch(e){}})", null) } catch (_: Throwable) {}
        try { webView?.loadUrl("https://www.google.com") } catch (_: Throwable) {}
        try { onPanic?.invoke(act) } catch (_: Throwable) {}
    }
}
