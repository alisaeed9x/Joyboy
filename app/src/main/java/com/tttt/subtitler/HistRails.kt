package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.bumptech.glide.Glide
import java.io.File

/**
 * (v1480) صفحة «السجل» بالرفوف (نفس شكل رفوف صفحة «أنت» في يوتيوب). (v2059) تاب «التحميلات» اتشال من هنا — التحميلات في شاشة التحميل بتاعة المتصفح بس (مصدر واحد).
 * المشاهدة: الكل · ميديا · يوتيوب · متصفح (مش المخفي) · تلفزيون (بس لو متصل). كل كارت: صورة + الاسم تحته + شريط نسبة المشاهدة.
 */
object HistRails {
    private const val CAP = 30   // (v2059) كان 60 × 4 رفوف = مئات الكروت بتتبني مرة واحدة وبتهنّج

    /** (v2291) السجل بقى شاشة مستقلة (HistActivity) بدل دايالوج ملء الشاشة: من غير رعشة، ومن غير ما اللي تحته يبان وإحنا بنتنقل */
    fun open(act: Activity) {
        act.startActivity(android.content.Intent(act, HistActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
        try { act.overridePendingTransition(R.anim.page_in_left, R.anim.page_out) } catch (_: Throwable) {}
    }

    private var overlay: java.lang.ref.WeakReference<View>? = null

    /** (v2365) السجل صفحة فوق الشاشة الرئيسية (من غير Activity جديدة) */
    fun showOver(act: Activity, ui: Ui, th: Theme, onOpen: (String, String, String) -> Unit) {
        if (overlay?.get()?.parent != null) return
        val content = act.findViewById<ViewGroup>(android.R.id.content) ?: return open(act)
        val goMain: (String) -> Unit = { tab -> act.startActivity(TabNav.main(act, tab)) }
        val onNav: (Int) -> Unit = { n ->
            when (n) {
                2 -> act.startActivity(TabNav.front(android.content.Intent(act, com.jhaiian.clint.browser.MainActivity::class.java)))
                3 -> act.startActivity(TabNav.front(FilesHub.intent(act)))
                else -> goMain(when (n) { 0 -> "videos"; 1 -> "music"; 4 -> "youtube"; 7 -> "settings"; else -> "tasks" })
            }
        }
        // (v2436) السكلتون يظهر فورًا، والصفحة تتبني وراه؛ الشريط السفلي اللي تحت يفضل باين وثابت
        val shell = FrameLayout(act).apply { fitsSystemWindows = true }
        val skel = skeletonOver(shell, th, ui)
        overlay = java.lang.ref.WeakReference(shell)
        content.addView(shell, FrameLayout.LayoutParams(-1, -1))
        shell.requestApplyInsets()
        skel?.startAnimation(android.view.animation.AnimationUtils.loadAnimation(act, R.anim.page_in_left))
        shell.postDelayed({
            if (overlay?.get() !== shell || act.isFinishing || act.isDestroyed) return@postDelayed
            try {
                build(act, ui, th, { closeOverlay() }, { closeOverlay() }, { _, src, ref, title -> onOpen(src, ref, title) }, onNav) { root ->
                    root.isClickable = true
                    shell.addView(root, FrameLayout.LayoutParams(-1, -1))
                    Skeleton.hide(skel)
                }
            } catch (e: Throwable) { LogStore.err("HistRails:showOver", e); closeOverlay() }
        }, 200L)
    }

    /** (v2436) سكلتون فوق الصفحة كلها ما عدا مكان الشريط السفلي */
    fun skeletonOver(host: FrameLayout, th: Theme, ui: Ui): View? {
        val box = FrameLayout(host.context)
        host.addView(box, FrameLayout.LayoutParams(-1, -1).apply { bottomMargin = ui.dp(84) })
        Skeleton.show(box, 9, th.bg, th.card)
        return box
    }

    /** (v2427) السجل صفحة فوق المتصفح بدل HistActivity؛ التشغيل بيروح لـMain زي ما كان */
    fun overBrowser(act: androidx.activity.ComponentActivity) {
        val th = Themes.current()
        showOver(act, Ui(act, th), th) { src, ref, title ->
            TabNav.pendingHistOpen = arrayOf(src, ref, title)
            act.startActivity(android.content.Intent(act, MainActivity::class.java).addFlags(TabNav.F))
        }
        act.onBackPressedDispatcher.addCallback(act, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val closed = closeOverlay()
                remove()
                if (!closed) act.onBackPressedDispatcher.onBackPressed()
            }
        })
    }

    /** true لو كان فيه سجل مفتوح واتقفل */
    fun closeOverlay(): Boolean {
        val v = overlay?.get() ?: return false
        overlay = null
        val p = v.parent as? ViewGroup ?: return false
        if (!v.isAttachedToWindow) return false
        v.animate().alpha(0f).translationY(v.height * 0.03f).setDuration(160).withEndAction { p.removeView(v) }.start()
        return true
    }

    /** close = اقفل فورًا · leave = رايحين لشاشة تانية: اقفل بعد ما هي تغطّينا */
    fun build(act: Activity, ui: Ui, th: Theme, close: () -> Unit, leave: () -> Unit, onOpen: (String, String, String, String) -> Unit, onNav: ((Int) -> Unit)? = null, host: ((View) -> Unit)? = null) {
        fun gone() = act.isFinishing || act.isDestroyed
        val root = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setBackgroundColor(th.bg) }
        val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(24)) }
        val neo = Design.isNeo() && !TvFocus.onCtx(act)
        val cw = ui.dp(132)
        val chh = cw * 9 / 16

        fun ago(ts: Long): String {
            if (ts <= 0L) return ""
            val m = (System.currentTimeMillis() - ts) / 60000L
            return when {
                m < 1 -> "دلوقتي"
                m < 60 -> "من $m د"
                m < 1440 -> "من " + (m / 60) + " س"
                else -> "من " + (m / 1440) + " يوم"
            }
        }

        fun fmtT(s: Double): String {
            val t = s.toLong(); if (t <= 0L) return ""
            return if (t >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", t / 3600, t % 3600 / 60, t % 60) else String.format(java.util.Locale.US, "%d:%02d", t / 60, t % 60)
        }

        fun menu(title: String, items: List<Pair<String, () -> Unit>>) {
            var d: Dialog? = null
            val views: List<View> = items.map { (n, a) ->
                ui.text(n, 15f, th.text, true).apply {
                    setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12))
                    setOnClickListener { d?.dismiss(); a() }
                } as View
            }
            val dd = ui.sheet(act, title, views, false)
            d = dd
            dd.show()
        }

        fun confirm(title: String, msg: String, go: () -> Unit) {
            GAlert(act).setTitle(title).setMessage(msg).setPositiveButton("مسح") { _, _ -> go() }.setNegativeButton("إلغاء", null).show()
        }

        /** (v2365) صف واحد: صورة + اسم + سطر + ⋮ */
        fun card(title: String, meta: String, durTxt: String, pct: Int, emoji: String, bad: Boolean, setup: (ImageView) -> Unit,
                 click: () -> Unit, long: () -> Unit): View {
            val thumb = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            val tbox = FrameLayout(act).apply { clipToOutline = true; background = GradientDrawable().apply { cornerRadius = ui.dp(8).toFloat(); setColor(th.surface) } }
            tbox.addView(thumb, FrameLayout.LayoutParams(-1, -1))
            if (durTxt.isNotEmpty()) tbox.addView(ui.text(durTxt, 11f, Color.WHITE, true).apply {
                setPadding(ui.dp(4), 0, ui.dp(4), 0); background = GradientDrawable().apply { setColor(0xCC000000.toInt()); cornerRadius = ui.dp(4).toFloat() }
            }, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(ui.dp(4), 0, ui.dp(4), ui.dp(7)) })
            if (pct > 0) {
                val p = pct.coerceIn(0, 100)
                val bar = LinearLayout(act).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; setBackgroundColor(0x55FFFFFF) }
                bar.addView(View(act).apply { setBackgroundColor(YtSkin.accent) }, LinearLayout.LayoutParams(0, -1, p.toFloat()))
                if (p < 100) bar.addView(View(act), LinearLayout.LayoutParams(0, -1, (100 - p).toFloat()))
                tbox.addView(bar, FrameLayout.LayoutParams(-1, ui.dp(3), Gravity.BOTTOM))
            }
            val txt = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            txt.addView(ui.text(title, 14f, th.text, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
            txt.addView(ui.text(meta, 12f, th.muted, false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            val row = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(0, ui.dp(6), 0, ui.dp(6)); foreground = YtSkin.ripple(true); isFocusable = true }
            row.addView(tbox, LinearLayout.LayoutParams(cw, chh))
            row.addView(txt, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(12) })
            row.addView(ui.text("⋮", 20f, th.muted, true).apply { gravity = Gravity.CENTER; setOnClickListener { long() } }, LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)))
            try { setup(thumb) } catch (_: Throwable) {}
            row.setOnClickListener { click() }
            row.setOnLongClickListener { long(); true }
            return row
        }

        var renderGen = 0
        var filter = 0
        var query = ""
        val mainH = android.os.Handler(android.os.Looper.getMainLooper())
        /** (v2371) من غير حركة لكل كارت: حركة دخول الصفحة هي الوحيدة */
        fun enter(v: View, i: Int) {}

        fun readRecents(): List<Recent> = try { Recents.parse(File(act.filesDir, "recent.json").readText()) } catch (_: Throwable) { emptyList() }

        lateinit var render: () -> Unit

        fun phoneThumb(r: Recent, iv: ImageView) {
            LinkThumb.into(act, r, iv)
            if (Recents.ytIdOf(r) == null && r.uri.isNotEmpty() && !LinkThumb.fileFor(act, r.id).exists()) {
                LinkThumb.forRecent(act, r) { b -> try { iv.setImageBitmap(b) } catch (_: Throwable) {} }
            }
        }

        fun openRecent(r: Recent) {
            val yid = Recents.ytIdOf(r)
            leave()
            when {
                yid != null -> onOpen("v", "youtube", yid, r.title)
                r.uri.isNotEmpty() -> onOpen("v", "local", r.uri, r.title)
                else -> onOpen("v", "browser", r.url, r.title)
            }
        }

        fun recentCard(r: Recent): View {
            val pct = if (r.durSec > 0.0 && r.posSec > 0.0) (r.posSec * 100.0 / r.durSec).toInt() else 0
            val src = if (Recents.ytIdOf(r) != null) "يوتيوب" else if (r.uri.isNotEmpty()) "ميديا" else "المتصفح"
            val more = { menu(r.title, listOf("تشغيل" to { openRecent(r) }, "شيله من السجل" to { Recents.drop(act, r.id); render() })) }
            return card(r.title.ifBlank { Recents.titleOf(r.id) }, listOf(src, ago(r.ts)).filter { it.isNotEmpty() }.joinToString(" · "), fmtT(r.durSec), pct, "", false, { iv -> phoneThumb(r, iv) }, { openRecent(r) }, more)
        }

        fun note(t: String) = ui.text(t, 13f, th.muted).apply { setPadding(0, ui.dp(16), 0, ui.dp(8)) }

        fun dayOf(ts: Long): String {
            val c = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
            val today = c.timeInMillis
            return if (ts >= today) "النهارده" else if (ts >= today - 86400000L) "امبارح" else "أقدم"
        }

        fun renderPhone() {
            val q = query.trim()
            val list = readRecents().sortedByDescending { it.ts }.filter { r ->
                val yt = Recents.ytIdOf(r) != null
                (filter == 0 || (filter == 1 && r.uri.isNotEmpty()) || (filter == 2 && r.uri.isEmpty() && yt) || (filter == 3 && r.uri.isEmpty() && !yt)) &&
                    (q.isEmpty() || r.title.contains(q, true))
            }.take(120)
            if (list.isEmpty()) { body.addView(note(if (q.isNotEmpty()) "مفيش نتيجة" else "لسه مفيش حاجة اتشافت")); return }
            val gen = renderGen
            var next = 0
            var day = ""
            val step = object : Runnable { override fun run() {
                if (gen != renderGen || gone()) return
                var n = 0
                while (next < list.size && n < 6) {
                    val r = list[next]
                    val d = dayOf(r.ts)
                    if (d != day) { day = d; body.addView(ui.text(d, 15f, th.text, true).apply { setPadding(0, ui.dp(10), 0, ui.dp(2)) }) }
                    try { val v = recentCard(r); body.addView(v, LinearLayout.LayoutParams(-1, -2)); if (next < 10) enter(v, next) } catch (_: Throwable) {}
                    next++; n++
                }
                if (next < list.size) mainH.postDelayed(this, 16L)
            } }
            step.run()
        }

        fun renderTv() {
            val gen = renderGen
            val wait = note("بجيب قايمة التلفزيون…")
            body.addView(wait)
            Thread {
                var cards: List<TvItem>? = null
                try {
                    val (c, b) = RemoteClient.getText("/recent", 10000)
                    if (c == 200) {
                        val a = org.json.JSONObject(b).optJSONArray("items") ?: org.json.JSONArray()
                        cards = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                            TvItem(it.optString("id"), it.optString("title"), it.optDouble("pos", 0.0), it.optDouble("dur", 0.0), it.optString("ytid"))
                        }.filter { it.id.isNotEmpty() }
                    }
                } catch (e: Throwable) { LogStore.err("HistRails:tv", e) }
                val res = cards
                act.runOnUiThread {
                    if (gone() || gen != renderGen) return@runOnUiThread
                    body.removeView(wait)
                    if (res == null) { body.addView(note("ما قدرتش أجيب قايمة التلفزيون")); return@runOnUiThread }
                    val shown = res.filter { query.isBlank() || it.title.contains(query.trim(), true) }.take(CAP)
                    if (shown.isEmpty()) body.addView(note("مفيش فيديوهات على التلفزيون"))
                    shown.forEachIndexed { i, x ->
                        val pct = if (x.dur > 0.0 && x.pos > 0.0) (x.pos * 100.0 / x.dur).toInt() else 0
                        val play = {
                            if (x.ytid.isNotEmpty()) { if (PlayTarget.force(act, MediaSpec(ytid = x.ytid, title = x.title, how = Links.VIDEO))) close() else Notice.show(act, "📺 ما اتبعتش للتلفزيون", 2500L) }
                            else Notice.show(act, "شغّله من التلفزيون نفسه", 2200L)
                        }
                        val v = card(x.title, "التلفزيون", fmtT(x.dur), pct, "", false, { iv ->
                            if (x.ytid.isNotEmpty()) Glide.with(act).load(LinkThumb.ytThumb(x.ytid)).centerCrop().into(iv)
                            else Thread {
                                val bmp = try {
                                    val (c2, b2) = RemoteClient.getBytes("/recent/thumb?id=" + java.net.URLEncoder.encode(x.id, "UTF-8"), 9000)
                                    if (c2 == 200 && b2.isNotEmpty()) android.graphics.BitmapFactory.decodeByteArray(b2, 0, b2.size) else null
                                } catch (_: Throwable) { null }
                                if (bmp != null) act.runOnUiThread { try { iv.setImageBitmap(bmp) } catch (_: Throwable) {} }
                            }.also { it.isDaemon = true }.start()
                        }, play, play)
                        body.addView(v, LinearLayout.LayoutParams(-1, -2)); enter(v, i)
                    }
                }
            }.also { it.isDaemon = true }.start()
        }

        render = {
            renderGen++
            body.removeAllViews()
            if (filter == 4) renderTv() else renderPhone()
        }

        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(14), ui.dp(14), ui.dp(8), ui.dp(6)) }
        head.addView(ui.text("السجل", 24f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(ui.text("مسح السجل", 13f, th.muted, true).apply {
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            setOnClickListener {
                confirm("مسح سجل المشاهدة", "هيتمسح سجل آخر المشغّلة كله (مش بيمس الملفات).") { Recents.clearAll(act); render() }
            }
        })
        if (neo) (head.getChildAt(head.childCount - 1) as android.widget.TextView).apply {
            minHeight = ui.dp(44); gravity = Gravity.CENTER; setPadding(ui.dp(16), 0, ui.dp(16), 0); isFocusable = true
            background = JbUi.surface(th, ui.dp(16).toFloat(), act.resources.displayMetrics.density)
        }
        head.addView(ui.text("✕", 18f, th.text, true).apply { setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)); setOnClickListener { close() } })
        root.addView(head, LinearLayout.LayoutParams(-1, -2))
        val search = android.widget.EditText(act).apply {
            hint = "دوّر في السجل"; textSize = 15f; setSingleLine(); setTextColor(th.text); setHintTextColor(th.muted)
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10)); background = GradientDrawable().apply { cornerRadius = ui.dp(12).toFloat(); setColor(th.surface) }
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(c: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun onTextChanged(c: CharSequence?, a: Int, b: Int, d: Int) { query = c?.toString() ?: ""; render() }
                override fun afterTextChanged(e: android.text.Editable?) {}
            })
        }
        root.addView(search, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(12), 0, ui.dp(12), ui.dp(8)) })
        val chips = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val tvOn = try { RemoteClient.state == RemoteClient.St.CONNECTED } catch (_: Throwable) { false }
        val names = listOf("الكل", "ميديا", "يوتيوب", "المتصفح") + if (tvOn) listOf("التلفزيون") else emptyList()
        val chipViews = ArrayList<android.widget.TextView>()
        fun paintChips() = chipViews.forEachIndexed { i, c ->
            c.setTextColor(if (i == filter) th.bg else th.text)
            c.background = GradientDrawable().apply { cornerRadius = ui.dp(12).toFloat(); setColor(if (i == filter) th.text else th.surface) }
        }
        names.forEachIndexed { i, n ->
            val c = ui.text(n, 13f, th.text, true).apply { gravity = Gravity.CENTER; setPadding(ui.dp(14), 0, ui.dp(14), 0); isFocusable = true; setOnClickListener { filter = i; paintChips(); render() } }
            chipViews.add(c); chips.addView(c, LinearLayout.LayoutParams(-2, ui.dp(40)).apply { marginEnd = ui.dp(8) })
        }
        paintChips()
        root.addView(HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), 0, ui.dp(12), ui.dp(4)); addView(chips) }, LinearLayout.LayoutParams(-1, -2))

        val histScroll = ScrollView(act).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }
        val histFrame = FrameLayout(act)   // (v1948) الشريط السفلي بيطفو فوق القايمة (مش صف مصمت تحتها)
        val histSrc = JoyGlassSource(act).apply { setBackgroundColor(th.bg) }   // (v1948) مصدر بلور حي للشريط
        histSrc.addView(histScroll, FrameLayout.LayoutParams(-1, -1))
        histFrame.addView(histSrc, FrameLayout.LayoutParams(-1, -1))
        root.addView(histFrame, LinearLayout.LayoutParams(-1, 0, 1f))
        if (onNav != null) {
            // (v1528) الشريط السفلي جوه شاشة السجل: الدايلوج ملء الشاشة كان بيغطّي شريط Main — دوسة أي زرار بتقفل السجل وبتنفّذ نفس التنقّل
            try {
                val navBar = BottomNav(act, ui, th, BottomNav.HIST, false) { i -> leave(); onNav(i) }
                navBar.onHist = {}
                navBar.onDl = { leave() }
                histScroll.clipToPadding = false
                histScroll.setPadding(0, 0, 0, ui.dp(96))
                val histCap = MtFloat.capsule(act, th, ui, navBar)
                histFrame.addView(histCap, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            } catch (e: Throwable) { LogStore.err("Hist:bar", e) }
        }
        if (host != null) host(root) else act.setContentView(root)
        render()
        if (host == null) TvFocus.attach(act, th.primary)
    }

    private class TvItem(val id: String, val title: String, val pos: Double, val dur: Double, val ytid: String)
}
