package com.tttt.subtitler

import android.app.Application
import android.content.ComponentCallbacks
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView

fun Theme.tokens() = ColorTokens(bg, surface, card, border, primary, accent, text, muted, danger, success, isLight)

/**
 * الربط الحي: العنصر المربوط بيتلوّن من جديد وهو ظاهر، من غير recreate.
 * قاعدة الأمان: بنغيّر بس القيمة اللي إحنا حطيناها؛ لو الشاشة غيّرتها بنفسها (اختيار/فوكس) بنسيبها.
 */
object ThemeEngine {
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val store: ThemeStore by lazy { ThemeStore(read()) }
    private var modePrefs: SharedPreferences.OnSharedPreferenceChangeListener? = null   // مرجع قوي: أندرويد بيمسكه ضعيف

    private fun read() = ThemeSnapshot(Themes.current().tokens())
    val snapshot: ThemeSnapshot get() = store.state

    /** ناديها بعد أي تغيير في مصدر الثيم */
    fun refresh() {
        if (Looper.myLooper() != Looper.getMainLooper()) { main.post { refresh() }; return }
        try { store.publish(read()) } catch (e: Throwable) { LogStore.err("ThemeEngine:refresh", e) }
    }

    fun install(app: Application) {
        app.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(c: Configuration) { main.post { refresh() } }   // فاتح/داكن من النظام
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onLowMemory() {}
        })
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> main.post { refresh() } }
        modePrefs = l
        app.getSharedPreferences("newtube_theme", Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(l)
    }

    /** apply بتتنادى فورًا، ومع كل تغيير طول ما العنصر على الشاشة. الاشتراك بيتلغى لما يتشال (مفيش تسريب) */
    fun bind(v: View, apply: (ThemeSnapshot) -> Unit) {
        var off: (() -> Unit)? = null
        fun on() {
            if (off != null) return
            store.publish(read())   // لو مصدر اتغيّر من غير تبليغ: مانلوّنش بقيمة قديمة
            off = store.subscribe(apply)
            apply(store.state)
        }
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) { on() }
            override fun onViewDetachedFromWindow(x: View) { off?.invoke(); off = null }
        })
        if (v.isAttachedToWindow) on() else apply(store.state)
    }

    fun textColor(v: TextView, role: ColorRole) {
        if (v.textColors.isStateful) return   // ألوان بحالات (متعطّل/مضغوط) مانفردهاش
        var mine = v.currentTextColor
        bind(v) {
            val next = role.of(it.colors)
            if (v.currentTextColor == mine && next != mine) { v.setTextColor(next); mine = next }
        }
    }

    /** made = الألوان اللي اتبنت بيها الخلفية الحالية */
    fun background(v: View, made: ColorTokens, make: (Theme) -> Drawable) {
        var mine: Drawable? = v.background
        var seen = made
        bind(v) {
            if (it.colors != seen && v.background === mine) {
                val l = v.paddingLeft; val t = v.paddingTop; val r = v.paddingRight; val b = v.paddingBottom
                val d = make(Themes.current())
                v.background = d; v.setPadding(l, t, r, b)
                mine = d; seen = it.colors
            }
        }
    }
}
