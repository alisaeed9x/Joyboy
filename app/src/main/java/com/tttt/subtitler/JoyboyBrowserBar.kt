package com.tttt.subtitler

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.jhaiian.clint.app.JoyHost

/** (v1941) شريط الأدوات السفلي جوه المتصفح (Clint): نفس شريط الميديا ويوتيوب، والمتصفح هو الخلية النشطة
 *  (v1944) + شريط أدوات المتصفح (buildBrowser) فوقه — (v1945) بقى بيتزحلق وفيه كمان 🛡 مانع الإعلانات · 🚫 مانع النوافذ المنبثقة · 📺 التلفزيون */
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
        return capsule(act, ui, th, nav.view)
    }

    /** (v1946) كبسولة عايمة زي صفحة الميديا: أطراف مدوّرة + حافة زجاجية + قص المحتوى جوه الكبسولة (من غير خط مسطّح ولا حافة لحافة) */
    private fun capsule(act: Activity, ui: Ui, th: Theme, inner: View): View {
        val r = ui.dp(26).toFloat()
        return FrameLayout(act).apply {
            background = GradientDrawable().apply {
                setColor(if (MtGlass.on()) MtGlass.barSolid(th) else th.card); cornerRadius = r
                setStroke(1, if (MtGlass.on()) MtGlass.rim(th) else th.border)
            }
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, r) }
            }
            elevation = ui.dp(3).toFloat()
            addView(inner, FrameLayout.LayoutParams(-1, -2))
        }
    }

    private class Cell(val emoji: String, val label: String, val tap: () -> Unit)

    fun buildBrowser(act: Activity, ops: JoyHost.BrowserOps): View? {
        val th = Themes.current(); val ui = Ui(act, th)
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(ui.dp(2), ui.dp(3), ui.dp(2), ui.dp(3))
        }
        val scroller = android.widget.HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(0)   // (v1946) الخلفية من الكبسولة
            addView(row, FrameLayout.LayoutParams(-2, -2))
        }
        val cells = listOf(
            Cell("🎞", "التقاط") { ops.openCapture() },                                  // 0
            Cell("🚨", "طوارئ") { ops.panic() },                                          // 1
            Cell("◀", "رجوع") { ops.back() },                                             // 2
            Cell("▶", "قدّام") { ops.forward() },                                         // 3
            Cell("🕶", "خفي") { ops.toggleIncognito() },                                  // 4
            Cell("⏻", "خروج") {                                                           // 5
                android.app.AlertDialog.Builder(act).setTitle("الخروج من البرنامج").setMessage("تقفل Joyboy بالكامل؟")
                    .setPositiveButton("خروج") { _, _ -> ops.exit() }.setNegativeButton("لأ", null).show()
            },
            Cell("🛡", "إعلانات") { ops.toggleAdblock() },                                // 6
            Cell("🚫", "بوب أب") { ops.togglePopup() },                                   // 7
            Cell("📺", "تلفزيون") { TvModeFab.toggle(act) },                              // 8
            Cell("🔄", "تحديث") { ops.reload() },                                         // 9
            Cell("🖥", "ديسكتوب") { ops.toggleDesktop() },                                // 10
            Cell("🔍", "بحث") { ops.find() }                                              // 11
        )
        val iconV = ArrayList<android.widget.TextView>()
        val labelV = ArrayList<android.widget.TextView>()
        val badges = HashMap<Int, android.widget.TextView>()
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
            if (idx == 0 || idx == 7) {
                val b = ui.text("", 9f, 0xFFFFFFFF.toInt(), true).apply {
                    gravity = Gravity.CENTER; visibility = View.GONE
                    background = GradientDrawable().apply { setColor(0xFFE53935.toInt()); cornerRadius = ui.dp(8).toFloat() }
                    setPadding(ui.dp(4), 0, ui.dp(4), 0)
                }
                badges[idx] = b
                cell.addView(b, FrameLayout.LayoutParams(-2, ui.dp(15), Gravity.TOP or Gravity.END).apply { topMargin = ui.dp(1); rightMargin = ui.dp(4) })
            }
            row.addView(cell, LinearLayout.LayoutParams(ui.dp(56), ui.dp(46)))
        }
        fun mark(i: Int, active: Boolean) { labelV[i].setTextColor(if (active) th.primary else th.text) }
        fun refresh() {
            val n = try { ops.captureCount() } catch (_: Throwable) { 0 }
            badges[0]?.let { it.visibility = if (n > 0) View.VISIBLE else View.GONE; it.text = n.toString() }
            val pb = try { ops.popupBlockedCount() } catch (_: Throwable) { 0 }
            badges[7]?.let { it.visibility = if (pb > 0) View.VISIBLE else View.GONE; it.text = if (pb > 99) "99+" else pb.toString() }
            val bk = try { ops.canGoBack() } catch (_: Throwable) { false }
            val fw = try { ops.canGoForward() } catch (_: Throwable) { false }
            iconV[2].alpha = if (bk) 1f else 0.35f; iconV[3].alpha = if (fw) 1f else 0.35f
            labelV[2].alpha = iconV[2].alpha; labelV[3].alpha = iconV[3].alpha
            mark(0, n > 0)
            mark(4, try { ops.isIncognito() } catch (_: Throwable) { false })
            mark(6, try { ops.adblockOn() } catch (_: Throwable) { false })
            mark(7, try { ops.popupOn() } catch (_: Throwable) { false })
            mark(8, try { PlayTarget.enabled() } catch (_: Throwable) { false })
            mark(10, try { ops.isDesktop() } catch (_: Throwable) { false })
        }
        val tick = object : Runnable {
            override fun run() { try { refresh() } catch (_: Throwable) {}; if (row.isAttachedToWindow) row.postDelayed(this, 700L) }
        }
        row.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { v.post(tick) }
            override fun onViewDetachedFromWindow(v: View) { v.removeCallbacks(tick) }
        })
        return capsule(act, ui, th, scroller)
    }
}
