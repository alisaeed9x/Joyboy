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

    /** close = اقفل فورًا · leave = رايحين لشاشة تانية: اقفل بعد ما هي تغطّينا */
    fun build(act: Activity, ui: Ui, th: Theme, close: () -> Unit, leave: () -> Unit, onOpen: (String, String, String, String) -> Unit, onNav: ((Int) -> Unit)? = null) {
        fun gone() = act.isFinishing || act.isDestroyed
        val root = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setBackgroundColor(th.bg) }
        val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(24)) }
        val neo = Design.isNeo() && !TvFocus.onCtx(act)
        val cw = ui.dp(150)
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

        /** كارت: thumbSetup بيحمّل الصورة · pct < 0 = من غير شريط */
        fun card(title: String, meta: String, durTxt: String, pct: Int, emoji: String, bad: Boolean, setup: (ImageView) -> Unit,
                 click: () -> Unit, long: () -> Unit): View {
            val thumb = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            val ph = ui.text(emoji, 26f, th.muted, false).apply { gravity = Gravity.CENTER }
            val tbox = FrameLayout(act).apply {
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = ui.dp(8).toFloat(); setColor(th.surface); if (bad) setStroke(ui.dp(1), th.danger) }
            }
            tbox.addView(ph, FrameLayout.LayoutParams(-1, -1))
            tbox.addView(thumb, FrameLayout.LayoutParams(-1, -1))
            if (durTxt.isNotEmpty()) {
                val dur = ui.text(durTxt, 10.5f, Color.WHITE, true).apply {
                    setPadding(ui.dp(4), 0, ui.dp(4), ui.dp(1))
                    background = GradientDrawable().apply { setColor(0xCC000000.toInt()); cornerRadius = ui.dp(4).toFloat() }
                }
                tbox.addView(dur, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(6)) })
            }
            if (pct >= 0) {
                val p = pct.coerceIn(0, 100)
                val bar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setBackgroundColor(0x55FFFFFF) }
                if (p > 0) bar.addView(View(act).apply { setBackgroundColor(YtSkin.accent) }, LinearLayout.LayoutParams(0, -1, p.toFloat()))
                if (p < 100) bar.addView(View(act), LinearLayout.LayoutParams(0, -1, (100 - p).toFloat()))
                tbox.addView(bar, FrameLayout.LayoutParams(-1, ui.dp(3), Gravity.BOTTOM))
            }
            val tt = ui.text(title, 11.5f, th.text, false).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
            val mt = ui.text(meta, 10f, if (bad) th.danger else th.muted, false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END; setHorizontallyScrolling(false); setPadding(0, 0, 0, ui.dp(2)) }
            val cell = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; foreground = YtSkin.ripple(true) }
            cell.addView(tbox, LinearLayout.LayoutParams(cw, chh))
            cell.addView(tt, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
            cell.addView(mt, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(1) })
            try { setup(thumb) } catch (_: Throwable) {}
            cell.setOnClickListener { click() }
            cell.setOnLongClickListener { long(); true }
            return cell
        }

        var renderGen = 0   // (v1528) جيل الرسم: دفعات قديمة بتقف لو اتعمل render جديد
        val mainH = android.os.Handler(android.os.Looper.getMainLooper())

        /** (v1528) الكروت بتتبني على دفعات 4 (v2059) بعد ما الشاشة تظهر — بناء مئات الكروت (4 رفوف × 60) مرة واحدة على خيط الواجهة كان بيهنّج فتح الشاشة */
        fun rail(label: String, total: Int, empty: String, make: (Int) -> View): View {
            val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(0, ui.dp(8), 0, ui.dp(8)) }
            box.addView(ui.text(label + (if (total > 0) "  ($total)" else ""), 15f, th.text, true), LinearLayout.LayoutParams(-1, -2))
            if (neo) {   // كل رف في كارت لوحده
                box.background = JbUi.surface(th, ui.dp(18).toFloat(), act.resources.displayMetrics.density)
                box.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            }
            if (total <= 0) { box.addView(ui.text(empty, 12f, th.muted), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) }); return box }
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            val sc = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; addView(row, FrameLayout.LayoutParams(-2, -2)) }
            box.addView(sc, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
            val gen = renderGen
            var next = 0
            fun batch() {
                var n = 0
                while (next < total && n < 4) { try { row.addView(make(next), LinearLayout.LayoutParams(cw, -2).apply { marginEnd = ui.dp(8) }) } catch (_: Throwable) {}; next++; n++ }
            }
            val step = object : Runnable { override fun run() {
                if (gen != renderGen || gone()) return
                batch()
                if (next < total) mainH.postDelayed(this, 16L)
            } }
            batch()   // أول كروت فورًا: الصف ياخد ارتفاعه من الأول والصفحة ما تتنطّطش
            if (next < total) mainH.postDelayed(step, 16L)
            return box
        }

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
            val yid = Recents.ytIdOf(r)
            val pct = if (r.durSec > 0.0 && r.posSec > 0.0) (r.posSec * 100.0 / r.durSec).toInt() else 0
            val emoji = if (yid != null) "▶" else if (r.uri.isNotEmpty()) "🎬" else "🌐"
            // (v1696 — بطلب علي) سطر الـ«% اتشاف» كان بيتقص/يتداخل تحت اسم من سطرين — النسبة بقت في الشريط بس، والسطر: كام دقيقة + من إمتى
            val meta = listOf(AllRail.minutesTxt(r.durSec).removePrefix("⏱ "), ago(r.ts)).filter { it.isNotEmpty() }.joinToString(" · ")
            return card(r.title.ifBlank { Recents.titleOf(r.id) }, meta, fmtT(r.durSec), pct, emoji, false, { iv -> phoneThumb(r, iv) },
                { openRecent(r) },
                { menu(r.title, listOf("▶ تشغيل" to { openRecent(r) }, "🗑 شيله من السجل" to { Recents.drop(act, r.id); render() })) })
        }

        fun renderWatch() {
            val all = readRecents().sortedByDescending { it.ts }
            val media = all.filter { it.uri.isNotEmpty() }
            val yt = all.filter { it.uri.isEmpty() && Recents.ytIdOf(it) != null }
            val web = all.filter { it.uri.isEmpty() && Recents.ytIdOf(it) == null && it.url.isNotEmpty() }
            val allC = all.take(CAP); val mediaC = media.take(CAP); val ytC = yt.take(CAP); val webC = web.take(CAP)   // (v1528)
            body.addView(rail("🕘 الكل", allC.size, "لسه مفيش حاجة اتشافت") { i -> recentCard(allC[i]) }, LinearLayout.LayoutParams(-1, -2).apply { if (neo) topMargin = ui.dp(8) })
            body.addView(rail("📂 ميديا", mediaC.size, "مفيش ميديا اتشغّلت") { i -> recentCard(mediaC[i]) }, LinearLayout.LayoutParams(-1, -2).apply { if (neo) topMargin = ui.dp(8) })
            body.addView(rail("▶ يوتيوب", ytC.size, "مفيش يوتيوب اتشاف") { i -> recentCard(ytC[i]) }, LinearLayout.LayoutParams(-1, -2).apply { if (neo) topMargin = ui.dp(8) })
            body.addView(rail("🌐 المتصفح", webC.size, "مفيش فيديوهات من المتصفح") { i -> recentCard(webC[i]) }, LinearLayout.LayoutParams(-1, -2).apply { if (neo) topMargin = ui.dp(8) })
            body.addView(ui.text("فيديوهات المتصفح المخفي مش بتتسجّل هنا. الفيديو اللي خلصت مشاهدته بيظهر «من الأول».", 11f, th.muted).apply { setPadding(0, ui.dp(8), 0, 0) })
            val connected = try { RemoteClient.state == RemoteClient.St.CONNECTED } catch (_: Throwable) { false }
            if (connected) {
                val slot = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; minimumHeight = ui.dp(180) }   // مكان محجوز لحد ما قايمة التلفزيون توصل
                slot.addView(ui.text("📺 التلفزيون: بجيب القايمة…", 12f, th.muted).apply { setPadding(0, ui.dp(8), 0, ui.dp(8)) })
                body.addView(slot, 4, LinearLayout.LayoutParams(-1, -2))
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
                        if (gone()) return@runOnUiThread
                        slot.removeAllViews()
                        if (res == null) { slot.addView(ui.text("📺 ما قدرتش أجيب قايمة التلفزيون", 12f, th.muted).apply { setPadding(0, ui.dp(8), 0, ui.dp(8)) }); return@runOnUiThread }
                        val cs = res.take(CAP).map { x ->
                            val pct = if (x.dur > 0.0 && x.pos > 0.0) (x.pos * 100.0 / x.dur).toInt() else 0
                            val meta = AllRail.minutesTxt(x.dur).removePrefix("⏱ ")
                            card(x.title, meta, fmtT(x.dur), pct, "📺", false, { iv ->
                                if (x.ytid.isNotEmpty()) Glide.with(act).load(LinkThumb.ytThumb(x.ytid)).centerCrop().into(iv)
                                else Thread {
                                    val bmp = try {
                                        val (c2, b2) = RemoteClient.getBytes("/recent/thumb?id=" + java.net.URLEncoder.encode(x.id, "UTF-8"), 9000)
                                        if (c2 == 200 && b2.isNotEmpty()) android.graphics.BitmapFactory.decodeByteArray(b2, 0, b2.size) else null
                                    } catch (_: Throwable) { null }
                                    if (bmp != null) act.runOnUiThread { try { iv.setImageBitmap(bmp) } catch (_: Throwable) {} }
                                }.also { it.isDaemon = true }.start()
                            }, {
                                if (x.ytid.isNotEmpty()) { if (PlayTarget.force(act, MediaSpec(ytid = x.ytid, title = x.title, how = Links.VIDEO))) close() else Notice.show(act, "📺 ما اتبعتش للتلفزيون", 2500L) }
                                else Notice.show(act, "شغّله من التلفزيون نفسه", 2200L)
                            }, {})
                        }
                        slot.addView(rail("📺 التلفزيون", cs.size, "مفيش فيديوهات على التلفزيون") { i -> cs[i] }, LinearLayout.LayoutParams(-1, -2))   // (v1528)
                    }
                }.also { it.isDaemon = true }.start()
            }
        }

        render = {
            renderGen++   // (v1528) وقّف دفعات الرسم القديمة
            body.removeAllViews()
            renderWatch()
        }

        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(14), ui.dp(14), ui.dp(8), ui.dp(6)) }
        head.addView(ui.text("🕘 السجل", 19f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(ui.text("🗑 مسح", 12f, th.muted, true).apply {
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            setOnClickListener {
                confirm("🗑 مسح سجل المشاهدة", "هيتمسح سجل آخر المشغّلة كله (مش بيمس الملفات).") { Recents.clearAll(act); render() }
            }
        })
        if (neo) (head.getChildAt(head.childCount - 1) as android.widget.TextView).apply {
            minHeight = ui.dp(44); gravity = Gravity.CENTER; setPadding(ui.dp(16), 0, ui.dp(16), 0); isFocusable = true
            background = JbUi.surface(th, ui.dp(16).toFloat(), act.resources.displayMetrics.density)
        }
        head.addView(ui.text("✕", 18f, th.text, true).apply { setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)); setOnClickListener { close() } })
        root.addView(head, LinearLayout.LayoutParams(-1, -2))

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
        act.setContentView(root)
        render()
        TvFocus.attach(act, th.primary)
    }

    private class TvItem(val id: String, val title: String, val pos: Double, val dur: Double, val ytid: String)
}
