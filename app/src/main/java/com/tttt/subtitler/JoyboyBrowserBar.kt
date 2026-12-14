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
        return capsule(act, ui, th, nav.view, nav)
    }

    /** (v1946) كبسولة عايمة زي صفحة الميديا: أطراف مدوّرة + حافة زجاجية + قص المحتوى جوه الكبسولة (من غير خط مسطّح ولا حافة لحافة) */
    /** (v1948 — بطلب علي) بلور حي حقيقي: كبسولة GlassView بتاع MeeTube (نفس شريط الميديا) والمصدر بيتربط من glassHost. لو مش متاح (تابلت/تلفزيون/أندرويد أقدم) أو اتقفل: الكبسولة الشفافة القديمة. */
    private fun liveBlur(act: Activity): Boolean = try { MtFloat.eligible(act) && Cfg.bool("browser_live_blur", true) } catch (_: Throwable) { false }

    /** بيلف محتوى المتصفح في مصدر زجاج ويربط كل GlassView في الشريطين بيه. بيرجع null = كمّل من غير بلور */
    fun glassHost(act: Activity, content: View, bars: List<View>): View? {
        if (!liveBlur(act)) return null
        val glasses = ArrayList<com.tttt.subtitler.mtui.GlassView>()
        fun find(v: View) { if (v is com.tttt.subtitler.mtui.GlassView) glasses.add(v) else if (v is android.view.ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i)) }
        bars.forEach { find(it) }
        if (glasses.isEmpty()) return null
        val src = JoyGlassSource(act)
        glasses.forEach { g -> try { g.setSource(src) } catch (t: Throwable) { LogStore.err("browserGlass", t) } }
        src.addView(content, FrameLayout.LayoutParams(-1, -1))
        return src
    }

    private fun capsule(act: Activity, ui: Ui, th: Theme, inner: View, nav: BottomNav? = null): View {
        if (liveBlur(act)) {
            try {
                nav?.floatGlass()
                val g = MeeGlass.bar(act, th)
                g.addView(inner, FrameLayout.LayoutParams(-1, -2))
                return g
            } catch (t: Throwable) { LogStore.err("browserGlass:bar", t); (inner.parent as? android.view.ViewGroup)?.removeView(inner) }
        }
        val r = ui.dp(26).toFloat()
        return FrameLayout(act).apply {
            background = GradientDrawable().apply {
                setColor(if (MtGlass.on()) Glass.alpha(MtGlass.barSolid(th), 0xCC) else th.card); cornerRadius = r   // (v1948) شفاف زجاجي فوق الصفحة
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
        // (v1947 — طلب علي) الترتيب من اليمين: قدّام · التقاط · خفي · إعلانات · بوب أب · طوارئ · رجوع · الباقي
        val cells = listOf(
            Cell("▶", "قدّام") { ops.forward() },                                         // 0
            Cell("🎞", "التقاط") { ops.openCapture() },                                  // 1
            Cell("🕶", "خفي") { ops.toggleIncognito() },                                  // 2
            Cell("🛡", "إعلانات") { ops.toggleAdblock() },                                // 3
            Cell("🚫", "بوب أب") { ops.togglePopup() },                                   // 4
            Cell("🚨", "طوارئ") { ops.panic() },                                          // 5
            Cell("◀", "رجوع") { ops.back() },                                             // 6
            Cell("🔄", "تحديث") { ops.reload() },                                         // 7
            Cell("🖥", "ديسكتوب") { ops.toggleDesktop() },                                // 8
            Cell("📺", "تلفزيون") { TvModeFab.toggle(act) },                              // 9
            Cell("🔍", "بحث") { ops.find() },                                             // 10
            Cell("⏻", "خروج") {                                                           // 11
                android.app.AlertDialog.Builder(act).setTitle("الخروج من البرنامج").setMessage("تقفل Joyboy بالكامل؟")
                    .setPositiveButton("خروج") { _, _ -> ops.exit() }.setNegativeButton("لأ", null).show()
            }
        )
        row.layoutDirection = View.LAYOUT_DIRECTION_RTL
        scroller.layoutDirection = View.LAYOUT_DIRECTION_RTL
        scroller.post { scroller.fullScroll(View.FOCUS_RIGHT) }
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
                if (idx == 5) background = GradientDrawable().apply { setColor(Glass.alpha(0xFFE53935.toInt(), 0x33)); cornerRadius = ui.dp(12).toFloat() }
                isClickable = true
                setOnClickListener { try { c.tap() } catch (t: Throwable) { LogStore.err("browserBar:" + c.label, t) } }
            }
            if (idx == 1 || idx == 4) {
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
            badges[1]?.let { it.visibility = if (n > 0) View.VISIBLE else View.GONE; it.text = n.toString() }
            val pb = try { ops.popupBlockedCount() } catch (_: Throwable) { 0 }
            badges[4]?.let { it.visibility = if (pb > 0) View.VISIBLE else View.GONE; it.text = if (pb > 99) "99+" else pb.toString() }
            val bk = try { ops.canGoBack() } catch (_: Throwable) { false }
            val fw = try { ops.canGoForward() } catch (_: Throwable) { false }
            iconV[6].alpha = if (bk) 1f else 0.35f; iconV[0].alpha = if (fw) 1f else 0.35f
            labelV[6].alpha = iconV[6].alpha; labelV[0].alpha = iconV[0].alpha
            mark(1, n > 0)
            mark(2, try { ops.isIncognito() } catch (_: Throwable) { false })
            mark(3, try { ops.adblockOn() } catch (_: Throwable) { false })
            mark(4, try { ops.popupOn() } catch (_: Throwable) { false })
            mark(9, try { PlayTarget.enabled() } catch (_: Throwable) { false })
            mark(8, try { ops.isDesktop() } catch (_: Throwable) { false })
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
