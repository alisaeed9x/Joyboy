package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadStatus

/** (v2290 — تصميم اعتمده علي) صفحة التحديث: خط من نسختك للنسخة الجديدة، وزرار واحد: نزّل ← شريط تحميل ← ثبّت. */
object UpdPage {
    private var shown: Dialog? = null

    /** auto = فتحت لوحدها: لو اتقفلت من غير تنزيل، النسخة دي ماتفتحش لوحدها تاني */
    fun show(a: Activity, auto: Boolean = false) {
        if (shown?.isShowing == true) return
        try { open(a, auto) } catch (e: Throwable) { LogStore.err("UpdPage:show", e) }
    }

    private fun open(a: Activity, auto: Boolean) {
        val th = Themes.current(); val ui = Ui(a, th)
        val tv = DeviceUi.isTv(a)
        val dir = I18n.pageDir
        var dlg: Dialog? = null
        val ver = Upd.installedName(a)
        var acted = false

        fun vbox() = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = dir }
        fun hbox() = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = dir; gravity = Gravity.CENTER_VERTICAL }
        fun dot(fill: Int, stroke: Int) = View(a).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(fill); setStroke(ui.dp(2), stroke) } }
        fun tap(t: TextView, f: () -> Unit): TextView { t.isClickable = true; t.isFocusable = true; Glass.pressable(t); t.setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("UpdPage:tap", e) } }; return t }

        val page = vbox().apply { setPadding(ui.dp(18), ui.dp(14), ui.dp(18), ui.dp(28)) }

        // الرأس
        val head = hbox()
        head.addView(ui.text("التحديث", 20f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        val again = ui.text("↻", 24f, th.muted).apply { setPadding(ui.dp(12), 0, ui.dp(12), 0) }
        val close = ui.text("✕", 20f, th.muted).apply { setPadding(ui.dp(12), 0, ui.dp(4), 0) }
        head.addView(again); head.addView(close)
        page.addView(head, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(16) })

        // الخط: الجديدة فوق، نسختك تحت
        val track = hbox().apply { gravity = Gravity.TOP }
        val rail = vbox().apply { gravity = Gravity.CENTER_HORIZONTAL }
        val topDot = dot(th.primary, th.primary)
        val line = View(a).apply { setBackgroundColor(th.primary) }
        rail.addView(topDot, LinearLayout.LayoutParams(ui.dp(14), ui.dp(14)).apply { topMargin = ui.dp(20) })
        rail.addView(line, LinearLayout.LayoutParams(ui.dp(2), 0, 1f))
        rail.addView(dot(th.bg, th.muted), LinearLayout.LayoutParams(ui.dp(10), ui.dp(10)).apply { bottomMargin = ui.dp(6) })
        track.addView(rail, LinearLayout.LayoutParams(ui.dp(14), -1).apply { marginEnd = ui.dp(14) })

        val side = vbox()
        val numRow = hbox().apply { gravity = Gravity.BOTTOM }
        val num = ui.text("", 40f, th.primary, true)
        val numSub = ui.text("", 13f, th.muted).apply { setPadding(ui.dp(10), 0, ui.dp(10), ui.dp(8)) }
        numRow.addView(num); numRow.addView(numSub)
        side.addView(numRow)
        val notesBox = vbox().apply { setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12)); background = ui.box(th.card, th.card, 16) }
        side.addView(notesBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8); bottomMargin = ui.dp(18) })
        val mine = ui.text("نسختك v" + ver, 13f, th.muted)
        side.addView(mine)
        track.addView(side, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(track, LinearLayout.LayoutParams(-1, -2))

        // الزرار الواحد
        val hero = FrameLayout(a).apply {
            layoutDirection = dir; isClickable = true; isFocusable = true
            background = ui.box(th.card, th.border, 28); clipToOutline = true
        }
        val fill = View(a).apply { setBackgroundColor(th.primary) }
        val label = ui.text("", 16f, th.onPrimary, true).apply { gravity = Gravity.CENTER }
        hero.addView(fill, FrameLayout.LayoutParams(0, -1, Gravity.START))
        hero.addView(label, FrameLayout.LayoutParams(-1, -1))
        Glass.pressable(hero)
        page.addView(hero, LinearLayout.LayoutParams(-1, ui.dp(56)).apply { topMargin = ui.dp(18) })
        val info = ui.text("", 12f, th.muted).apply { gravity = Gravity.CENTER }
        page.addView(info, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })

        val stale = OldPkg.stale(a)
        if (stale != null) {
            page.addView(ui.text("⚠ في نسخة قديمة («" + stale + "») مش بتتحدّث. امسحها مرة واحدة.", 13f, th.danger), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(12) })
            page.addView(ui.button("🧹 امسح النسخة القديمة") { OldPkg.uninstall(a, stale) })
        }

        if (!tv) page.addView(ui.switchRow("ينزّل لوحده", Upd.autoOn()) { v -> Cfg.put("upd_auto", if (v) "1" else "0") }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(16) })

        var tvLine: TextView? = null
        var tvAt = 0L
        if (!tv) {
            page.addView(ui.button("📺 تحديث التلفزيون") { RemoteClient.forcePushFlow(a); tvAt = 0L }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(12) })
            tvLine = ui.text("", 12f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(4), 0, 0) }
            page.addView(tvLine, LinearLayout.LayoutParams(-1, -2))
        }

        page.addView(ui.text("آخر البيلدات", 14f, th.text, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(16) })
        val runBox = vbox()
        page.addView(runBox)
        page.addView(tap(ui.text("كل التغييرات القديمة", 14f, th.primary).apply { setPadding(0, ui.dp(14), 0, ui.dp(8)) }) { Changelog.show(a) })

        fun alive() = dlg?.isShowing == true && !a.isFinishing && !a.isDestroyed

        var notesFor = "?"
        // رقم البيلد ← رقم النسخة (من أسماء الريليزات على main)
        var verOfBuild: Map<String, String> = emptyMap()
        fun buildOf(v: String): String = verOfBuild.entries.firstOrNull { UpdateSheet.verParts(it.value) == UpdateSheet.verParts(v) }?.key ?: ""
        fun releaseVersions(): Map<String, String> {
            val c = java.net.URL("https://api.github.com/repos/alisaeed9x/Joyboy/releases?per_page=30").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 12000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            val arr = org.json.JSONArray(c.inputStream.bufferedReader().use { it.readText() })
            val out = LinkedHashMap<String, String>()
            val re = Regex("v(\\d+\\.\\d+) \\(build (\\d+)\\) · main")
            for (i in 0 until arr.length()) {
                val m = re.find(arr.getJSONObject(i).optString("name")) ?: continue
                out[m.groupValues[2]] = m.groupValues[1]
            }
            return out
        }
        fun loadNotes() {
            val want = Upd.app?.name ?: ""
            notesFor = want
            notesBox.removeAllViews()
            notesBox.addView(ui.text("بنجيب التغييرات…", 13f, th.muted))
            Thread {
                val txt = try {
                    UpdateSheet.cumulative(if (want.isBlank()) "0" else ver, want.isBlank()).ifBlank { UpdateSheet.clean(Upd.app?.notes ?: "") }
                } catch (e: Throwable) { LogStore.err("UpdPage:notes", e); "" }
                a.runOnUiThread {
                    if (alive() && notesFor == want) {
                        notesBox.removeAllViews()
                        notesBox.addView(Notes.render(a, ui, th, txt.ifBlank { "مفيش ملاحظات للنسخة دي." }))
                    }
                }
            }.apply { isDaemon = true }.start()
        }
        fun loadRuns() {
            runBox.removeAllViews()
            runBox.addView(ui.text("…", 13f, th.muted))
            Thread {
                try { val m = releaseVersions(); a.runOnUiThread { verOfBuild = m } } catch (e: Throwable) { LogStore.err("UpdPage:versions", e) }
                var err = ""
                val rs = try { GhCi.runs().filter { it.name == "Build APK" && (it.branch == "main" || it.branch == "work") && it.conclusion != "cancelled" }.take(3) } catch (e: Throwable) { LogStore.err("UpdPage:runs", e); err = GhCi.explain(e); emptyList<GhCi.Run>() }
                a.runOnUiThread {
                    if (alive()) {
                        runBox.removeAllViews()
                        if (rs.isEmpty()) runBox.addView(ui.text(if (err.isBlank()) "مفيش بيلدات" else "⚠ " + err, 13f, th.muted))
                        for (r in rs) {
                            val failed = GhCi.isFailed(r)
                            val row = hbox().apply { setPadding(0, ui.dp(6), 0, ui.dp(2)) }
                            val mark = if (r.status != "completed") "…" else if (failed) "✕" else if (r.conclusion == "success") "✓" else "–"
                            val v = verOfBuild[r.num.toString()]
                            val what = (if (v != null) "v" + v + " · " else "") + "بيلد " + r.num + (if (failed) " وقع" else if (r.status != "completed") " · شغال" else "") + (if (r.branch == "work") " · work" else " · main")
                            row.addView(ui.text(mark + "  " + what, 14f, if (failed) th.danger else th.text), LinearLayout.LayoutParams(0, -2, 1f))
                            row.addView(ui.text(if (failed) "نزّل اللوج" else YtAge.ageOf(r.startedMs), 13f, if (failed) th.danger else th.muted))
                            if (failed) { row.isClickable = true; row.isFocusable = true; row.setOnClickListener { GhCi.downloadLogUi(a, r.id) } }
                            runBox.addView(row)
                        }
                    }
                }
            }.apply { isDaemon = true }.start()
        }

        var ready = false
        var readyAt = 0L
        var wasRunning = 0L
        var action: () -> Unit = {}

        fun paintHero(text: String, pct: Int, f: () -> Unit) {
            label.text = text
            label.setTextColor(if (pct >= 50) th.onPrimary else th.text)
            val w = hero.width * pct.coerceIn(0, 100) / 100
            val lp = fill.layoutParams
            if (lp.width != w) { lp.width = w; fill.layoutParams = lp }
            action = f
        }
        hero.setOnClickListener { try { action() } catch (e: Throwable) { LogStore.err("UpdPage:hero", e) } }

        fun paint() {
            val ap = Upd.app
            if ((ap?.name ?: "") != notesFor) loadNotes()
            info.text = ""
            val line2 = tvLine
            if (line2 != null && System.currentTimeMillis() - tvAt > 3000L) { tvAt = System.currentTimeMillis(); line2.text = try { RemoteClient.tvStatus(a) } catch (_: Throwable) { "" } }
            if (ap == null) {
                num.text = ver
                topDot.visibility = View.INVISIBLE; line.visibility = View.INVISIBLE; mine.visibility = View.GONE
                numSub.text = "نسختك" + buildOf(ver).let { b -> if (b.isEmpty()) "" else " · بيلد " + b }
                when {
                    Upd.isChecking() -> paintHero("بيفحص…", 0) {}
                    !Upd.wasCheckOk() -> paintHero("الفحص ما تمّش، جرّب تاني", 0) { again.performClick() }
                    else -> paintHero("أنت على آخر تحديث", 0) { dlg?.dismiss() }
                }
                return
            }
            mine.text = "نسختك v" + ver + buildOf(ver).let { b -> if (b.isEmpty()) "" else " · بيلد " + b }
            topDot.visibility = View.VISIBLE; line.visibility = View.VISIBLE; mine.visibility = View.VISIBLE
            num.text = Upd.shortVer(ap.name).removePrefix("v")
            numSub.text = "جديدة" + (if (ap.tag.startsWith("build-")) " · بيلد " + ap.tag.removePrefix("build-") else "") + (if (ap.size > 0) " · " + Upd.mb(ap.size) else "")
            if (tv) { paintHero("نزّل وثبّت", 100) { Upd.startApp(a) }; return }
            val now = System.currentTimeMillis()
            if (now - readyAt > 2000L) { readyAt = now; ready = Upd.readyApk(a) != null }
            val items = ClintDownloadManager.downloadsFlow.value
            val it = items.firstOrNull { d -> d.url == ap.url && d.status in DownloadStatus.NOT_FINISHED }
            val pct = if (it != null && it.totalBytes > 0L) (it.bytesDownloaded * 100L / it.totalBytes).toInt() else 0
            when {
                ready -> paintHero("ثبّت التحديث", 100) { acted = true; Upd.startApp(a) }
                it != null && (it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED) -> {
                    paintHero("كمّل التنزيل " + pct + "%", pct) { ClintDownloadManager.resume(a.applicationContext, it.id) }
                    if (it.status == DownloadStatus.FAILED) info.text = it.errorMessage ?: "التنزيل وقف"
                }
                it != null -> {
                    wasRunning = now
                    paintHero("بينزّل " + pct + "%  ⏸", pct) { ClintDownloadManager.pause(a.applicationContext, it.id) }
                    val sp = it.speedBytesPerSec
                    if (sp > 0L && it.totalBytes > 0L) {
                        val left = (it.totalBytes - it.bytesDownloaded) / sp
                        info.text = "\u200F" + Upd.mb(sp) + "/ث · باقي " + (left / 60) + ":" + (left % 60).toString().padStart(2, '0')
                    }
                }
                now - wasRunning < 8000L -> paintHero("بيجهّز الملف…", 100) {}
                else -> paintHero("نزّل التحديث", 100) { acted = true; Upd.startQuiet(a) }
            }
        }

        hero.addOnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ -> if (r - l != orr - ol) hero.post { if (alive()) paint() } }
        again.isClickable = true; again.isFocusable = true
        again.setOnClickListener {
            Thread { try { Upd.refreshNow(a, true) } catch (e: Throwable) { LogStore.err("UpdPage:refresh", e) } }.apply { isDaemon = true }.start()
            notesFor = "?"; loadRuns()
        }
        tap(close) { dlg?.dismiss() }

        // الجزء الأساسي ظاهر، والباقي (التلفزيون والبيلدات) بيتفتح بسحب لفوق
        val more = vbox()
        while (page.childCount > page.indexOfChild(info) + 1) {
            val v = page.getChildAt(page.indexOfChild(info) + 1); page.removeView(v); more.addView(v)
        }
        val hint = ui.text("⌃ اسحب لفوق للبيلدات والتلفزيون", 12f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(12), 0, 0) }
        page.addView(hint, LinearLayout.LayoutParams(-1, -2))
        page.addView(more, LinearLayout.LayoutParams(-1, -2))
        fun expand() { hint.visibility = View.GONE; more.visibility = View.VISIBLE }
        if (tv) expand() else more.visibility = View.GONE
        tap(hint) { expand() }
        page.setPadding(ui.dp(18), 0, ui.dp(18), ui.dp(24))
        val tick = object : Runnable {
            override fun run() {
                if (!alive()) return
                try { paint() } catch (e: Throwable) { LogStore.err("UpdPage:paint", e) }
                page.postDelayed(this, 500L)
            }
        }
        val sheet = JbSheet.show(a, page, 0.88f) { expand() }
        dlg = sheet
        sheet.setOnDismissListener {
            page.removeCallbacks(tick)
            if (shown === sheet) shown = null
            val ap = Upd.app
            if (auto && !acted && ap != null) Cfg.put("upd_skip", ap.tag)
        }
        shown = sheet
        page.post(tick)
        loadRuns()
        Thread { try { Upd.refreshNow(a) } catch (e: Throwable) { LogStore.err("UpdPage:check", e) } }.apply { isDaemon = true }.start()
    }
}
