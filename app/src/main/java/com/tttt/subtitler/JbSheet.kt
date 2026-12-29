package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout

/** (v2297 — تصميم اعتمده علي) نافذة بتطلع من تحت: مقبض، ارتفاع على قد المحتوى، سحب لتحت يقفل وسحب لفوق يوسّع. */
object JbSheet {
    fun show(a: Activity, content: View, maxFraction: Float = 0.9f, onUp: (() -> Unit)? = null): Dialog {
        val th = Themes.current(); val ui = Ui(a, th)
        val d = Dialog(a)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val r = ui.dp(28).toFloat()
        val panel = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir
            background = GradientDrawable().apply { setColor(th.surface); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
        }
        val grab = FrameLayout(a).apply {
            addView(View(a).apply { background = GradientDrawable().apply { setColor(th.border); cornerRadius = ui.dp(3).toFloat() } },
                FrameLayout.LayoutParams(ui.dp(42), ui.dp(5), Gravity.CENTER))
        }
        var downY = 0f
        grab.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> downY = e.rawY
                MotionEvent.ACTION_MOVE -> panel.translationY = (e.rawY - downY).coerceAtLeast(0f)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = e.rawY - downY
                    if (dy > ui.dp(70)) d.dismiss() else {
                        panel.animate().translationY(0f).setDuration(160L).start()
                        if (dy < -ui.dp(30)) onUp?.invoke()
                    }
                }
            }
            true
        }
        panel.addView(grab, LinearLayout.LayoutParams(-1, ui.dp(28)))
        val scroll = MaxHeightScroll(a, (a.resources.displayMetrics.heightPixels * maxFraction).toInt()).apply {
            isVerticalScrollBarEnabled = false; addView(content)
        }
        panel.addView(scroll, LinearLayout.LayoutParams(-1, -2))
        d.setContentView(panel)
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)); setGravity(Gravity.BOTTOM)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.6f); setWindowAnimations(0)
        }
        d.show()
        JoyFx.hook(d.window)
        panel.post { JoyFx.cascade(content) }
        panel.translationY = a.resources.displayMetrics.heightPixels * 0.6f
        panel.animate().translationY(0f).setDuration(Skins.dur(380L)).setInterpolator(android.view.animation.PathInterpolator(0.3f, 0f, 0.2f, 1.04f)).start()
        return d
    }
}
