package com.tttt.subtitler

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.jhaiian.clint.app.JoyHost

/** (v1941) شريط الأدوات السفلي جوه المتصفح (Clint): نفس شريط الميديا ويوتيوب، والمتصفح هو الخلية النشطة
 *  (v1944) + شريط أدوات المتصفح (buildBrowser) فوقه — (v1945) بقى بيتزحلق وفيه كمان 🛡 مانع الإعلانات · 🚫 مانع النوافذ المنبثقة · 📺 التلفزيون */
object JoyboyBrowserBar {
    /** (v1971) active: بوابة الشريط النشطة — 2 = المتصفح (الافتراضي زي الأول) · -1 = مفيش بوابة نشطة (شاشة التنزيلات) */
    fun build(act: Activity, active: Int = 2): View? {
        val th = Themes.current(); val ui = Ui(act, th)
        val nav = BottomNav(act, ui, th, active) { i ->
            if (i == 2) {
                // (v1978) من أي شاشة تانية (مركز التنزيلات مثلًا) زرار «المتصفح» لازم يرجّع للمتصفح اللي كان مفتوح
                // بنفس تبويباته — قبل كده كان مابيعملش حاجة (كان مفترض إننا جوه المتصفح أصلاً) فيفضل المستخدم في التنزيلات.
                if (act !is com.jhaiian.clint.browser.MainActivity) {
                    try { act.startActivity(TabNav.front(Intent(act, com.jhaiian.clint.browser.MainActivity::class.java))) } catch (e: Throwable) { LogStore.err("browserBar:toBrowser", e) }
                }
            } else {
                NavAnim.set(2, i)
                val tab = when (i) { 0 -> "videos"; 1 -> "music"; 4 -> "youtube"; 7 -> "settings"; BottomNav.HIST -> "hist"; else -> "tasks" }
                act.startActivity(TabNav.main(act, tab))
                NavAnim.peek(act)
            }
        }
        // (v2041) الشاشة بقت بتفضل حيّة: لما ترجعلها المؤشر كان لسه واقف على التبويب اللي دوسته (يوتيوب مثلًا)
        val refocus = android.view.ViewTreeObserver.OnWindowFocusChangeListener { has -> if (has) nav.snapTo(active) else nav.view.postDelayed({ nav.snapTo(active) }, 450L) }
        nav.view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { v.viewTreeObserver.addOnWindowFocusChangeListener(refocus) }
            override fun onViewDetachedFromWindow(v: View) { v.viewTreeObserver.removeOnWindowFocusChangeListener(refocus) }
        })
        return capsule(act, ui, th, nav.view, nav, 0xFF)   // (v2286) مصمت زي باقي الصفحات
    }

    /** (v1976) كبسولة شفافة من غير أي بلور (طبقة JoyFrost اتشالت: كانت بتتمدّد على الشاشة كلها وتطلّع الشريط فوق) */
    private fun capsule(act: Activity, ui: Ui, th: Theme, inner: View, nav: BottomNav? = null, fill: Int = 0x8C, bottomDp: Int = 26): View {
        nav?.floatGlass()   // صف الشريط الأساسي من غير خلفيته الصلبة
        val r = ui.dp(26).toFloat()
        try { JoyHost.capsuleFill = Glass.alpha(th.card, 0x8C); JoyHost.capsuleStroke = if (MtGlass.on()) MtGlass.rim(th) else th.border } catch (_: Throwable) {}   // (v2081) كبسولة العنوان بنفس لون كبسولتين الأدوات
        return FrameLayout(act).apply {
            background = GradientDrawable().apply {
                setColor(Glass.alpha(th.card, fill)); val b = ui.dp(bottomDp).toFloat(); cornerRadii = floatArrayOf(r, r, r, r, b, b, b, b)
                setStroke(1, if (MtGlass.on()) MtGlass.rim(th) else th.border)
            }
            clipToOutline = bottomDp == 26
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, r) }
            }
            addView(inner, FrameLayout.LayoutParams(-1, -2))
        }
    }

    private class Cell(val id: String, val res: Int, val label: String, val tap: () -> Unit)
    private class CellV(val c: Cell, val root: FrameLayout, val icon: android.widget.ImageView, val label: android.widget.TextView)

    /** (v2072) الترتيب الافتراضي من اليمين. الطوارئ مش هنا: ثابتة لوحدها في أول الشريط */
    private val DEFAULT_ORDER = listOf("forward", "capture", "incog", "newtab", "adblock", "popup", "find", "back", "reload", "desktop", "mirror", "tv", "settings", "exit")
    private const val ORDER_KEY = "br_bar_order"

    /** (v2072) الترتيب المحفوظ: اللي اتحفظ بالترتيب، وأي زرار جديد بيتضاف في الآخر، وأي زرار اتشال بيتشال */
    private fun savedOrder(): List<String> {
        val saved = try { Cfg.str(ORDER_KEY, "").split(',').map { it.trim() }.filter { it in DEFAULT_ORDER }.distinct() } catch (_: Throwable) { emptyList() }
        val out = ArrayList(saved + DEFAULT_ORDER.filter { it !in saved })
        if ("mirror" !in saved) { out.remove("mirror"); out.add(out.indexOf("desktop") + 1, "mirror") }   // (v2426) جنب سطح المكتب حتى مع ترتيب محفوظ
        return out
    }

    fun buildBrowser(act: Activity, ops: JoyHost.BrowserOps): View? {
        val th = Themes.current(); val ui = Ui(act, th)
        fun tryTap(name: String, f: () -> Unit) { try { f() } catch (t: Throwable) { LogStore.err("browserBar:" + name, t) } }
        val cells = listOf(
            Cell("forward", R.drawable.jb_br_forward, "قدّام") { ops.forward() },
            Cell("capture", R.drawable.jb_br_capture, "التقاط") { ops.openCapture() },
            Cell("incog", R.drawable.jb_br_incog, "خفي") { ops.toggleIncognito() },
            Cell("newtab", R.drawable.jb_br_newtab, "تبويب جديد") { ops.newTab() },
            Cell("adblock", R.drawable.jb_br_adblock, "إعلانات") { ops.toggleAdblock() },
            Cell("popup", R.drawable.jb_br_popup, "بوب أب") { ops.togglePopup() },
            Cell("find", R.drawable.jb_br_find, "بحث بالصفحة") { ops.find() },
            Cell("back", R.drawable.jb_br_back, "رجوع") { ops.back() },
            Cell("reload", R.drawable.jb_br_reload, "تحديث") { ops.reload() },
            Cell("desktop", R.drawable.jb_br_desktop, "ديسكتوب") { ops.toggleDesktop() },
            Cell("mirror", R.drawable.jb_br_mirror, "عرض الشاشة") { MirrorService.toggle(act) },
            Cell("tv", R.drawable.jb_br_tv, "تلفزيون") { TvModeFab.toggle(act) },
            Cell("settings", R.drawable.jb_br_settings, "إعدادات") { ops.openSettings() },
            Cell("exit", R.drawable.jb_br_exit, "خروج") {
                android.app.AlertDialog.Builder(act).setTitle("الخروج من البرنامج").setMessage("تقفل Joyboy بالكامل؟")
                    .setPositiveButton("خروج") { _, _ -> ops.exit() }.setNegativeButton("لأ", null).show()
            }
        )
        NavPop.register(2, act) {
            listOf(
                NavPop.Item(R.drawable.jb_br_panic, "طوارئ", color = 0xFFFF6B60.toInt()) { ops.panic() },
                NavPop.Item(R.drawable.jb_br_capture, "فيديوهات", on = { ops.captureCount() > 0 }, badge = { ops.captureCount() }) { ops.openCapture() },
                NavPop.Item(R.drawable.jb_br_find, "بحث") { ops.openSearch() },
                NavPop.Item(R.drawable.jb_br_newtab, "تبويب") { ops.newTab() },
                NavPop.Item(R.drawable.jb_br_desktop, "مكتب", keep = true, on = { ops.isDesktop() }) { ops.toggleDesktop() },
                NavPop.Item(R.drawable.jb_br_popup, "النوافذ", keep = true, on = { ops.popupOn() }) { ops.togglePopup() },
                NavPop.Item(R.drawable.jb_br_adblock, "الإعلانات", keep = true, on = { ops.adblockOn() }) { ops.toggleAdblock() }
            )
        }
        val byId = cells.associateBy { it.id }
        val dir = com.tttt.subtitler.I18n.pageDir
        val cw = ui.dp(42); val ch = ui.dp(40)   // (v2078 — طلب علي) أصغر: أيقونات بس من غير كتابة

        fun makeCell(c: Cell, onClick: () -> Unit): CellV {
            val ic = android.widget.ImageView(act).apply { setImageResource(c.res); setColorFilter(if (c.id == "panic") 0xFFFF6B60.toInt() else th.text) }
            val lb = ui.text(c.label, 9.5f, th.text, true).apply { gravity = Gravity.CENTER; maxLines = 1; visibility = View.GONE }   // الكتابة مخفية (الأيقونة بس)
            val inner = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                addView(ic, LinearLayout.LayoutParams(ui.dp(20), ui.dp(20))); addView(lb, LinearLayout.LayoutParams(-2, -2))
            }
            val root = FrameLayout(act).apply {
                addView(inner, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
                isClickable = true; contentDescription = c.label
                setOnClickListener { tryTap(c.label, onClick) }
            }
            return CellV(c, root, ic, lb)
        }
        val views = cells.associate { it.id to makeCell(it) { it.tap() } }
        val badges = HashMap<String, android.widget.TextView>()
        for (id in listOf("capture", "popup")) {
            val b = ui.text("", 9f, 0xFFFFFFFF.toInt(), true).apply {
                gravity = Gravity.CENTER; visibility = View.GONE
                background = GradientDrawable().apply { setColor(0xFFE53935.toInt()); cornerRadius = ui.dp(8).toFloat() }
                setPadding(ui.dp(4), 0, ui.dp(4), 0)
            }
            badges[id] = b
            views[id]!!.root.addView(b, FrameLayout.LayoutParams(-2, ui.dp(15), Gravity.TOP or Gravity.END).apply { topMargin = ui.dp(1); rightMargin = ui.dp(4) })
        }
        // (v2072 — طلب علي) الطوارئ زرار لوحده ثابت في أول الشريط (مش جوه السكرول) عشان تدوس عليه بسرعة
        val panic = makeCell(Cell("panic", R.drawable.jb_br_panic, "طوارئ") { ops.panic() }) { ops.panic() }
        panic.root.background = GradientDrawable().apply { setColor(Glass.alpha(0xFFE53935.toInt(), 0x44)); cornerRadius = ui.dp(12).toFloat() }
        val reorder = makeCell(Cell("reorder", R.drawable.jb_br_reorder, "ترتيب") {}) { showReorder(act, th, ui, cells) { relayoutRef?.invoke() } }

        // (v2078 — طلب علي) صف واحد: الطوارئ ثابتة في الأول، والباقي سكرول أفقي زي زمان (مفيش «المزيد/أقل»)
        val host = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = dir; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        val strip = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = dir }
        val hs = android.widget.HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; layoutDirection = dir
            addView(strip, FrameLayout.LayoutParams(-2, -1))
        }
        val scroller = host
        fun relayout() {
            val all = ArrayList<CellV>().apply { add(panic); addAll(views.values); add(reorder) }
            all.forEach { (it.root.parent as? ViewGroup)?.removeView(it.root) }
            host.removeAllViews(); strip.removeAllViews()
            host.addView(panic.root, LinearLayout.LayoutParams(cw, ch))
            host.addView(View(act).apply { setBackgroundColor(th.border) }, LinearLayout.LayoutParams(ui.dp(1), ui.dp(24)).apply { marginStart = ui.dp(4); marginEnd = ui.dp(4) })
            host.addView(hs, LinearLayout.LayoutParams(-2, ch, 1f))
            savedOrder().mapNotNull { views[it] }.forEach { strip.addView(it.root, LinearLayout.LayoutParams(cw, ch)) }
            strip.addView(reorder.root, LinearLayout.LayoutParams(cw, ch))
        }
        relayoutRef = { try { relayout() } catch (t: Throwable) { LogStore.err("browserBar:relayout", t) } }
        relayout()

        fun lit(id: String, on: Boolean) {
            val v = views[id] ?: return
            v.icon.alpha = if (on) 1f else 0.4f; v.label.alpha = if (on) 1f else 0.55f
            v.label.setTextColor(if (on) th.primary else th.text)
            v.icon.setColorFilter(if (on) th.primary else th.text)
            v.root.background = if (on) GradientDrawable().apply { setColor(Glass.alpha(th.primary, 0x33)); cornerRadius = ui.dp(10).toFloat() } else null
        }
        fun refresh() {
            val n = try { ops.captureCount() } catch (_: Throwable) { 0 }
            badges["capture"]?.let { it.visibility = if (n > 0) View.VISIBLE else View.GONE; it.text = n.toString() }
            val pb = try { ops.popupBlockedCount() } catch (_: Throwable) { 0 }
            badges["popup"]?.let { it.visibility = if (pb > 0) View.VISIBLE else View.GONE; it.text = if (pb > 99) "99+" else pb.toString() }
            val bk = try { ops.canGoBack() } catch (_: Throwable) { false }
            val fw = try { ops.canGoForward() } catch (_: Throwable) { false }
            views["back"]!!.let { it.icon.alpha = if (bk) 1f else 0.35f; it.label.alpha = it.icon.alpha }
            views["forward"]!!.let { it.icon.alpha = if (fw) 1f else 0.35f; it.label.alpha = it.icon.alpha }
            // (v2072) الأزرار اللي بتشتغل/تقفل: منوّرة (خلفية + لون) لو شغّالة، ومطفية لو لأ
            lit("capture", n > 0)
            lit("incog", try { ops.isIncognito() } catch (_: Throwable) { false })
            lit("adblock", try { ops.adblockOn() } catch (_: Throwable) { false })
            lit("popup", try { ops.popupOn() } catch (_: Throwable) { false })
            lit("desktop", try { ops.isDesktop() } catch (_: Throwable) { false })
            lit("tv", try { PlayTarget.enabled() } catch (_: Throwable) { false })
            lit("mirror", MirrorService.running)
        }
        val tick = object : Runnable {
            override fun run() { try { if (host.windowVisibility == View.VISIBLE) refresh() } catch (_: Throwable) {}; if (host.isAttachedToWindow) host.postDelayed(this, 700L) }
        }
        host.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { v.post(tick) }
            override fun onViewDetachedFromWindow(v: View) { v.removeCallbacks(tick) }
        })
        return capsule(act, ui, th, scroller, null, 0xFF, 8).also { it.tag = TvMiniBar.BAR_TAG }   // معتم، وأسفله شبه مستقيم كأنه طالع من الشريط اللي تحت
    }

    /** (v2072) بيتركّب في buildBrowser: بيعيد رسم الصفوف بعد فرد/لمّ «المزيد» أو تغيير الترتيب */
    private var relayoutRef: (() -> Unit)? = null

    /** (v2072) إعادة ترتيب الأزرار: ▲▼ لكل زرار، «حفظ» بيحفظ الترتيب ويفضل بعد تحديث البرنامج */
    private fun showReorder(act: Activity, th: Theme, ui: Ui, cells: List<Cell>, done: () -> Unit) {
        val cur = ArrayList(savedOrder())
        val byId = cells.associateBy { it.id }
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)) }
        fun render() {
            box.removeAllViews()
            cur.forEachIndexed { i, id ->
                val c = byId[id] ?: return@forEachIndexed
                val r = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                r.addView(android.widget.TextView(act).apply { text = (i + 1).toString() + "  " + c.label; textSize = 15f }, LinearLayout.LayoutParams(0, -2, 1f))
                fun arrow(t: String, enabled: Boolean, f: () -> Unit) = android.widget.TextView(act).apply {
                    text = t; textSize = 20f; gravity = Gravity.CENTER; alpha = if (enabled) 1f else 0.25f
                    setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(8))
                    if (enabled) setOnClickListener { f() }
                }
                r.addView(arrow("▲", i > 0) { cur.removeAt(i); cur.add(i - 1, id); render() })
                r.addView(arrow("▼", i < cur.size - 1) { cur.removeAt(i); cur.add(i + 1, id); render() })
                box.addView(r, LinearLayout.LayoutParams(-1, -2))
            }
        }
        render()
        android.app.AlertDialog.Builder(act).setTitle("ترتيب الأزرار")
            .setView(android.widget.ScrollView(act).apply { addView(box) })
            .setPositiveButton("حفظ") { _, _ -> try { Cfg.put(ORDER_KEY, cur.joinToString(",")) } catch (t: Throwable) { LogStore.err("browserBar:order", t) }; done() }
            .setNeutralButton("الترتيب الأصلي") { _, _ -> try { Cfg.put(ORDER_KEY, "") } catch (t: Throwable) { LogStore.err("browserBar:order", t) }; done() }
            .setNegativeButton("إلغاء", null).show()
    }
}
