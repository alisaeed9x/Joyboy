package com.tttt.subtitler

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.jhaiian.clint.app.JoyHost

/** (v1941) شريط الأدوات السفلي جوه المتصفح (Clint): نفس شريط الميديا ويوتيوب، والمتصفح هو الخلية النشطة
 *  (v1944) + شريط أدوات المتصفح (buildBrowser) فوقه: التقاط الفيديو · طوارئ · رجوع · قدّام · تحديث · تصفح خفي · سطح المكتب · بحث · خروج */
object JoyboyBrowserBar {
    fun build(act: Activity): View? {
        val th = Themes.current(); val ui = Ui(act, th)
        val nav = BottomNav(act, ui, th, 2) { i ->
            if (i != 2) {
                NavAnim.set(2, i)
                val tab = when (i) { 0 -> "videos"; 1 -> "music"; 4 -> "youtube"; 7 -> "settings"; BottomNav.HIST -> "hist"; else -> "tasks" }
                act.startActivity(TabNav.main(act, tab))
                NavAnim.peek(act)
            }
        }
        return nav.view
    }

    private class Cell(val emoji: String, val label: String, val tap: () -> Unit)

    fun buildBrowser(act: Activity, ops: JoyHost.BrowserOps): View? {
        val th = Themes.current(); val ui = Ui(act, th)
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(if (MtGlass.on()) MtGlass.barSolid(th) else th.card)
            setPadding(ui.dp(2), ui.dp(3), ui.dp(2), ui.dp(3))
        }
        val line = View(act).apply { setBackgroundColor(if (MtGlass.on()) MtGlass.rim(th) else th.border) }
        val cells = listOf(
            Cell("🎞", "التقاط") { ops.openCapture() },
            Cell("🚨", "طوارئ") { ops.panic() },
            Cell("◀", "رجوع") { ops.back() },
            Cell("▶", "قدّام") { ops.forward() },
            Cell("🔄", "تحديث") { ops.reload() },
            Cell("🕶", "خفي") { ops.toggleIncognito() },
            Cell("🖥", "ديسكتوب") { ops.toggleDesktop() },
            Cell("🔍", "بحث") { ops.find() },
            Cell("⏻", "خروج") {
                android.app.AlertDialog.Builder(act).setTitle("الخروج من البرنامج").setMessage("تقفل Joyboy بالكامل؟")
                    .setPositiveButton("خروج") { _, _ -> ops.exit() }.setNegativeButton("لأ", null).show()
            }
        )
        val iconV = ArrayList<android.widget.TextView>()
        val labelV = ArrayList<android.widget.TextView>()
        var badge: android.widget.TextView? = null
        cells.forEachIndexed { idx, c ->
            val ic = ui.text(c.emoji, 18f, th.text, false).apply { gravity = Gravity.CENTER }
            val lb = ui.text(c.label, 9.5f, th.text, true).apply { gravity = Gravity.CENTER; maxLines = 1 }
            iconV.add(ic); labelV.add(lb)
            val inner = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                addView(ic, LinearLayout.LayoutParams(-2, -2))
                addView(lb, LinearLayout.LayoutParams(-2, -2))
            }
            val cell = FrameLayout(act).apply {
                addView(inner, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
                if (idx == 1) background = GradientDrawable().apply { setColor(Glass.alpha(0xFFE53935.toInt(), 0x33)); cornerRadius = ui.dp(12).toFloat() }
                isClickable = true
                setOnClickListener { try { c.tap() } catch (t: Throwable) { LogStore.err("browserBar:" + c.label, t) } }
            }
            if (idx == 0) {
                val b = ui.text("", 9f, 0xFFFFFFFF.toInt(), true).apply {
                    gravity = Gravity.CENTER; visibility = View.GONE
                    background = GradientDrawable().apply { setColor(0xFFE53935.toInt()); cornerRadius = ui.dp(8).toFloat() }
                    setPadding(ui.dp(4), 0, ui.dp(4), 0)
                }
                badge = b
                cell.addView(b, FrameLayout.LayoutParams(-2, ui.dp(15), Gravity.TOP or Gravity.END).apply { topMargin = ui.dp(1); rightMargin = ui.dp(4) })
            }
            row.addView(cell, LinearLayout.LayoutParams(0, ui.dp(46), 1f))
        }
        fun refresh() {
            val n = try { ops.captureCount() } catch (_: Throwable) { 0 }
            badge?.let { it.visibility = if (n > 0) View.VISIBLE else View.GONE; it.text = n.toString() }
            val bk = try { ops.canGoBack() } catch (_: Throwable) { false }
            val fw = try { ops.canGoForward() } catch (_: Throwable) { false }
            val inc = try { ops.isIncognito() } catch (_: Throwable) { false }
            val dsk = try { ops.isDesktop() } catch (_: Throwable) { false }
            iconV[2].alpha = if (bk) 1f else 0.35f; iconV[3].alpha = if (fw) 1f else 0.35f
            labelV[2].alpha = iconV[2].alpha; labelV[3].alpha = iconV[3].alpha
            labelV[0].setTextColor(if (n > 0) th.primary else th.text)
            labelV[5].setTextColor(if (inc) th.primary else th.text)
            labelV[6].setTextColor(if (dsk) th.primary else th.text)
        }
        val tick = object : Runnable {
            override fun run() { try { refresh() } catch (_: Throwable) {}; if (row.isAttachedToWindow) row.postDelayed(this, 700L) }
        }
        row.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { v.post(tick) }
            override fun onViewDetachedFromWindow(v: View) { v.removeCallbacks(tick) }
        })
        return LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(line, LinearLayout.LayoutParams(-1, ui.dp(1)))
            addView(row, LinearLayout.LayoutParams(-1, -2))
        }
    }
}
