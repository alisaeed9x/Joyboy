package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference

/** (v2285 — طلب علي) قايمة منبثقة من زرار «يوتيوب» أو «المتصفح» في الشريط السفلي، بحركة دخول وخروج. */
object NavPop {
    class Item(val res: Int, val label: String, val color: Int = 0, val keep: Boolean = false, val on: () -> Boolean = { false }, val badge: () -> Int = { 0 }, val tap: () -> Unit)

    private class Src(val act: WeakReference<Activity>, val items: () -> List<Item>)
    private val sources = HashMap<Int, Src>()
    private var shown: View? = null
    private var closer: (() -> Unit)? = null

    fun register(id: Int, act: Activity, items: () -> List<Item>) { sources[id] = Src(WeakReference(act), items) }

    /** بيرجّع true لو القايمة فتحت أو قفلت؛ false = مفيش قايمة للزرار ده في الشاشة دي */
    fun toggle(act: Activity, id: Int, anchor: View): Boolean {
        closer?.let { c -> if (shown?.isAttachedToWindow == true) { c(); return true } }
        val src = sources[id] ?: return false
        if (src.act.get() !== act) return false
        return try { open(act, src.items(), anchor); true } catch (e: Throwable) { LogStore.err("NavPop:open", e); false }
    }

    private fun ms(v: Long): Long = try { Skins.dur(v) } catch (_: Throwable) { v }

    private fun open(act: Activity, items: List<Item>, anchor: View) {
        val root = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        val th = Themes.current(); val ui = Ui(act, th)
        val rootAt = IntArray(2); root.getLocationInWindow(rootAt)
        val at = IntArray(2); anchor.getLocationInWindow(at)
        val overlay = FrameLayout(act).apply { isClickable = true; isFocusableInTouchMode = true; elevation = ui.dp(24).toFloat() }
        val bar = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(2), ui.dp(5), ui.dp(2), ui.dp(3))
            background = GradientDrawable().apply { setColor(Glass.alpha(th.card, 0xFF)); cornerRadius = ui.dp(18).toFloat(); setStroke(ui.dp(1), th.border) }
            isClickable = true
        }
        var closing = false
        val cells = ArrayList<View>()
        fun close() {
            if (closing) return
            closing = true
            cells.asReversed().forEachIndexed { i, c ->
                c.animate().cancel()
                c.animate().alpha(0f).translationY(ui.dp(12).toFloat()).setStartDelay(ms(i * 18L)).setDuration(ms(110L)).start()
            }
            bar.animate().cancel()
            bar.animate().alpha(0f).scaleX(0.15f).scaleY(0.15f).translationY(ui.dp(20).toFloat())
                .setStartDelay(ms(60L)).setDuration(ms(200L)).setInterpolator(AccelerateInterpolator(1.4f))
                .withEndAction { root.removeView(overlay); if (shown === overlay) { shown = null; closer = null } }.start()
        }
        for (it in items) {
            val icon = ImageView(act).apply { setImageResource(it.res) }
            val label = ui.text(it.label, 10.5f, th.muted, true).apply { gravity = Gravity.CENTER; maxLines = 1; setSingleLine() }
            val dash = View(act).apply { background = GradientDrawable().apply { setColor(th.primary); cornerRadius = ui.dp(2).toFloat() } }
            fun paint() {
                val lit = it.on()
                val c = if (it.color != 0) it.color else if (lit) th.primary else th.muted
                icon.setColorFilter(c); label.setTextColor(c)
                dash.visibility = if (lit) View.VISIBLE else View.INVISIBLE
            }
            val cell = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; contentDescription = it.label
                val n = it.badge()
                val box = FrameLayout(act)
                box.addView(icon, FrameLayout.LayoutParams(ui.dp(22), ui.dp(22), Gravity.CENTER))
                if (n > 0) box.addView(TextView(act).apply {
                    text = if (n > 99) "99+" else n.toString(); textSize = 8.5f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; includeFontPadding = false
                    setPadding(ui.dp(3), 0, ui.dp(3), 0); minWidth = ui.dp(14)
                    background = GradientDrawable().apply { setColor(th.danger); cornerRadius = ui.dp(8).toFloat() }
                }, FrameLayout.LayoutParams(-2, ui.dp(14), Gravity.TOP or Gravity.END))
                addView(box, LinearLayout.LayoutParams(ui.dp(40), ui.dp(22)))
                addView(label, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(3) })
                addView(dash, LinearLayout.LayoutParams(ui.dp(16), ui.dp(3)).apply { topMargin = ui.dp(3) })
                Glass.pressable(this)
                setOnClickListener { _ ->
                    if (closing) return@setOnClickListener
                    try { it.tap() } catch (e: Throwable) { LogStore.err("NavPop:tap", e) }
                    if (it.keep) postDelayed({ paint() }, 120L) else close()
                }
            }
            paint()
            cells.add(cell)
            bar.addView(cell, LinearLayout.LayoutParams(0, ui.dp(48), 1f))
        }
        val screenW = root.width
        val wantW = minOf(screenW - ui.dp(16), ui.dp(66) * items.size)
        val center = at[0] - rootAt[0] + anchor.width / 2
        val left = (center - wantW / 2).coerceIn(ui.dp(8), maxOf(ui.dp(8), screenW - wantW - ui.dp(8)))
        val top = at[1] - rootAt[1]
        val bottom = maxOf(ui.dp(12), root.height - top + ui.dp(8))
        overlay.addView(bar, FrameLayout.LayoutParams(wantW, -2, Gravity.BOTTOM or Gravity.LEFT).apply { leftMargin = left; bottomMargin = bottom })
        overlay.setOnClickListener { close() }
        overlay.setOnKeyListener { _, code, ev -> if (code == KeyEvent.KEYCODE_BACK) { if (ev.action == KeyEvent.ACTION_UP) close(); true } else false }
        root.addView(overlay, ViewGroup.LayoutParams(-1, -1))
        overlay.requestFocus()
        shown = overlay; closer = { close() }
        bar.alpha = 0f
        bar.post {
            bar.pivotX = (center - left).toFloat(); bar.pivotY = bar.height + ui.dp(30).toFloat()
            bar.scaleX = 0.15f; bar.scaleY = 0.15f; bar.translationY = ui.dp(20).toFloat()
            bar.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(ms(340L)).setInterpolator(OvershootInterpolator(1.3f)).start()
            cells.forEachIndexed { i, c ->
                c.alpha = 0f; c.translationY = ui.dp(14).toFloat()
                c.animate().alpha(1f).translationY(0f).setStartDelay(ms(50L + i * 30L)).setDuration(ms(260L)).setInterpolator(OvershootInterpolator(1.6f)).start()
            }
        }
    }
}
