package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.Animatable
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ImageView

/** (v2267) سبلاش الدخول: صورة + علامة تحميل فوق الشاشة لحد ما تجهز. مرة واحدة كل تشغيل. */
object SplashArt {
    private var done = false
    private var whenReady: (() -> Unit)? = null

    /** (v2268) الرئيسية خلصت بناء: ابدأ الخروج */
    fun ready() { val f = whenReady; whenReady = null; f?.invoke() }

    /** (v2268) شغّل [build] بعد ما أول فريم يترسم وحركة الدخول تخلص — مرة واحدة */
    fun afterFirstFrame(v: View, build: Runnable) {
        var ran = false
        val once = Runnable { if (!ran) { ran = true; build.run() } }
        v.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                v.viewTreeObserver.removeOnPreDrawListener(this); v.postDelayed(once, 400L); return true
            }
        })
        v.postDelayed(once, 3000L)
    }

    fun show(act: Activity, savedState: Any?, t0: Long = 0L, wait: Boolean = false): Boolean {
        if (done || savedState != null) return false
        done = true
        try {
            val root = act.window.decorView as? ViewGroup ?: return false
            val tv = DeviceUi.isTv(act)
            val dm = act.resources.displayMetrics
            fun dp(v: Int) = (v * dm.density).toInt()
            val land = dm.widthPixels > dm.heightPixels
            val box = FrameLayout(act).apply { setBackgroundColor(Color.BLACK); isClickable = true; elevation = dp(100).toFloat() }
            val img = ImageView(act).apply {
                setImageResource(if (tv) R.drawable.joy_splash_tv else R.drawable.joy_splash_phone)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val w = if (tv) 480 else if (land) 180 else 260
            val h = if (tv) 338 else if (land) 260 else 376
            box.addView(img, FrameLayout.LayoutParams(dp(w), dp(h), Gravity.CENTER))
            val ring = ImageView(act).apply { setImageResource(R.drawable.joy_spin) }
            box.addView(ring, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(28) })
            root.addView(box, ViewGroup.LayoutParams(-1, -1))
            (ring.drawable as? Animatable)?.start()
            if (tv) act.window.setBackgroundDrawable(ColorDrawable(Color.BLACK))

            // دخول: على أندرويد 12+ الصورة بتظهر بتلاشي (قبلها النافذة كانت بتعرضها خلاص)
            if (Build.VERSION.SDK_INT >= 31) img.alpha = 0f
            img.scaleX = 0.95f; img.scaleY = 0.95f
            img.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(380).start()

            val start = if (t0 > 0L) t0 else SystemClock.uptimeMillis()
            var leaving = false
            val leave = Runnable {
                if (!leaving) {
                    leaving = true
                    img.animate().scaleX(1.08f).scaleY(1.08f).setDuration(320).start()
                    box.animate().alpha(0f).setDuration(320).withEndAction { try { root.removeView(box) } catch (_: Throwable) {} }.start()
                }
            }
            // خروج: لما خيط الواجهة يفضى (الشاشة اتبنت فعلًا)، وأقل حاجة ٩٠٠ms
            val watch = {
                box.post {
                    Looper.myQueue().addIdleHandler {
                        val left = 900L - (SystemClock.uptimeMillis() - start)
                        box.postDelayed(leave, if (left > 0L) left else 0L)
                        false
                    }
                }
                Unit
            }
            if (wait) whenReady = watch else watch()
            box.postDelayed(leave, if (wait) 20000L else 8000L)
            return true
        } catch (e: Throwable) { LogStore.err("SplashArt:show", e); return false }
    }
}
