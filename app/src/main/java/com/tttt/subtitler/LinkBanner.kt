package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import java.lang.ref.WeakReference

/** (v2421 — طلب علي) رسالة ثابتة على الموبايل والتلفزيون طول ما الاتصال مفصول، وتختفي لوحدها لما يرجع */
object LinkBanner {
    private const val TAG = "link_banner"
    private val h = Handler(Looper.getMainLooper())
    private var top: WeakReference<Activity>? = null
    private var installed = false

    private val tick = object : Runnable {
        override fun run() {
            val a = top?.get() ?: return
            try { paint(a) } catch (e: Throwable) { LogStore.err("LinkBanner", e) }
            h.postDelayed(this, 1000L)
        }
    }

    fun install(app: Application) {
        if (installed) return
        installed = true
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(a: Activity) { top = WeakReference(a); h.removeCallbacks(tick); h.post(tick) }
            override fun onActivityPaused(a: Activity) { if (top?.get() === a) { h.removeCallbacks(tick); top = null } }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    private fun message(a: Activity): String? = if (DeviceUi.isTv(a)) {
        if (TvLink.phoneLost && !TvLink.phoneOn()) "📱 الموبايل مفصول — مستني الاتصال يرجع" else null
    } else {
        if (RemoteClient.state == RemoteClient.St.LOST) "📺 التلفزيون مفصول — بحاول أرجّع الاتصال" else null
    }

    private fun paint(a: Activity) {
        val root = a.window?.decorView as? ViewGroup ?: return
        var v = root.findViewWithTag<View>(TAG) as? TextView
        val pip = Build.VERSION.SDK_INT >= 24 && a.isInPictureInPictureMode
        val msg = if (pip) null else message(a)
        if (msg == null) { if (v != null) root.removeView(v); return }
        if (v == null) {
            val d = a.resources.displayMetrics.density
            fun dp(x: Int) = (x * d).toInt()
            v = TextView(a).apply {
                tag = TAG
                textSize = 13f
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(dp(14), dp(7), dp(14), dp(7))
                background = GradientDrawable().apply { setColor(0xF0B3261E.toInt()); cornerRadius = dp(18).toFloat() }
                isFocusable = false; isClickable = false
                elevation = dp(20).toFloat()
            }
            root.addView(v, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(34) })
        }
        if (v.text.toString() != msg) v.text = msg
    }
}
