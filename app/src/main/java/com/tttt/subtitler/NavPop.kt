package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference

/** (v2289 — طلب علي) الصف التاني الثابت لـ«يوتيوب» و«المتصفح»: بيظهر من أول دوسة فوق الشريط الأساسي ومايختفيش بأي دوسة. */
object NavPop {
    class Item(val res: Int, val label: String, val color: Int = 0, val keep: Boolean = false, val on: () -> Boolean = { false }, val badge: () -> Int = { 0 }, val tap: () -> Unit)

    private class Src(val id: Int, val act: WeakReference<Activity>, val items: () -> List<Item>)
    private val sources = ArrayList<Src>()
    /** الشرايط الظاهرة: الشاشة ممكن تسجّل أزرارها بعد ما الشريط يتبني */
    val listeners = ArrayList<() -> Unit>()

    fun register(id: Int, act: Activity, items: () -> List<Item>) {
        sources.removeAll { val a = it.act.get(); a == null || a.isDestroyed || (a === act && it.id == id) }
        sources.add(Src(id, WeakReference(act), items))
        for (l in ArrayList(listeners)) try { l() } catch (e: Throwable) { LogStore.err("NavPop:listener", e) }
    }

    fun has(act: Activity, id: Int): Boolean = sources.any { it.id == id && it.act.get() === act }

    /** بيملى الصف بأزرار الشاشة دي؛ بيرجّع دالة تحدّث الألوان والعدّادات، أو null لو مفيش أزرار */
    fun fill(act: Activity, box: LinearLayout, id: Int): (() -> Unit)? {
        val src = sources.lastOrNull { it.id == id && it.act.get() === act } ?: return null
        val items = try { src.items() } catch (e: Throwable) { LogStore.err("NavPop:items", e); return null }
        val th = Themes.current(); val ui = Ui(act, th)
        box.removeAllViews()
        val paints = ArrayList<() -> Unit>()
        for (it in items) {
            val icon = ImageView(act).apply { setImageResource(it.res) }
            val label = ui.text(it.label, 10.5f, th.muted, true).apply { gravity = Gravity.CENTER; maxLines = 1; setSingleLine() }
            val badge = TextView(act).apply {
                textSize = 8.5f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; includeFontPadding = false
                setPadding(ui.dp(3), 0, ui.dp(3), 0); minWidth = ui.dp(14); visibility = View.GONE
                background = GradientDrawable().apply { setColor(th.danger); cornerRadius = ui.dp(8).toFloat() }
            }
            fun paint() {
                val lit = it.on()
                val c = if (it.color != 0) it.color else if (lit) th.primary else th.muted
                icon.setColorFilter(c); label.setTextColor(c)
                val n = it.badge()
                badge.visibility = if (n > 0) View.VISIBLE else View.GONE
                if (n > 0) badge.text = if (n > 99) "99+" else n.toString()
            }
            val cell = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; contentDescription = it.label
                val top = FrameLayout(act)
                top.addView(icon, FrameLayout.LayoutParams(ui.dp(22), ui.dp(22), Gravity.CENTER))
                top.addView(badge, FrameLayout.LayoutParams(-2, ui.dp(14), Gravity.TOP or Gravity.END))
                addView(top, LinearLayout.LayoutParams(ui.dp(40), ui.dp(22)))
                addView(label, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(2) })
                Glass.pressable(this)
                setOnClickListener { _ ->
                    try { it.tap() } catch (e: Throwable) { LogStore.err("NavPop:tap", e) }
                    postDelayed({ for (p in paints) p() }, 150L)
                }
            }
            paints.add { try { paint() } catch (_: Throwable) {} }
            box.addView(cell, LinearLayout.LayoutParams(0, ui.dp(48), 1f))
        }
        val all: () -> Unit = { for (p in paints) p() }
        all()
        return all
    }
}
