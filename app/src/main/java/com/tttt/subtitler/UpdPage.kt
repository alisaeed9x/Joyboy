package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadStatus

/** (v2290 — تصميم اعتمده علي) صفحة التحديث: حلقة بحالة البيلد والتنزيل، زرار واحد للبحث/التنزيل/التثبيت، وآخر البيلدات بعلامات. */
object UpdPage {
    private var shown: Dialog? = null

    /** auto = فتحت لوحدها: لو اتقفلت من غير تنزيل، النسخة دي ماتفتحش لوحدها تاني */
    fun show(a: Activity, auto: Boolean = false) {
        if (shown?.isShowing == true) return
        try { open(a, auto) } catch (e: Throwable) { LogStore.err("UpdPage:show", e) }
    }

    private val OK_GREEN = 0xFF4CAF50.toInt()

    private fun open(a: Activity, auto: Boolean) {
        if (!Design.isNeo()) return openClassic(a, auto)
        if (!DeviceUi.isTv(a)) { var d: Dialog? = null; d = UpdNeo.show(a, auto) { if (shown === d) shown = null }; shown = d; return }   // (v2341) التلفزيون فاضل على الصفحة اللي تحت
        val th = Themes.current(); val ui = Ui(a, th)
        val tv = DeviceUi.isTv(a)
        val dir = I18n.pageDir
        var dlg: Dialog? = null
        val ver = Upd.installedName(a)
        var acted = false

        fun vbox() = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = dir }
        fun hbox() = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = dir; gravity = Gravity.CENTER_VERTICAL }
        fun tap(v: View, f: () -> Unit) { v.isClickable = true; v.isFocusable = true; Glass.pressable(v); v.setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("UpdPage:tap", e) } } }
        fun alive() = dlg?.isShowing == true && !a.isFinishing && !a.isDestroyed

        val page = vbox().apply { setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(22)) }

        val head = hbox()
        head.addView(ui.text("مركز التحديث", 17f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        val mine = ui.text("نسختك v" + ver, 12.5f, th.muted)
        head.addView(mine)
        page.addView(head)

        val ring = UpdRing(a, th)
        page.addView(ring, LinearLayout.LayoutParams(-1, ui.dp(222)))
        val stepRow = hbox()
        val step = ui.text("", 12f, th.primary)
        val left = ui.text("", 12f, th.muted)
        stepRow.addView(step, LinearLayout.LayoutParams(0, -2, 1f)); stepRow.addView(left)
        page.addView(stepRow)

        val main = ui.text("", 15f, th.onPrimary, true).apply { gravity = Gravity.CENTER; background = ui.box(th.primary, th.primary, 26) }
        page.addView(main, LinearLayout.LayoutParams(-1, ui.dp(50)).apply { topMargin = ui.dp(10) })

        val stale = OldPkg.stale(a)
        if (stale != null) {
            page.addView(ui.text("⚠ في نسخة قديمة («" + stale + "») مش بتتحدّث. امسحها مرة واحدة.", 13f, th.danger), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
            page.addView(ui.button("🧹 امسح النسخة القديمة") { OldPkg.uninstall(a, stale) })
        }

        // آخر البيلدات · تحديث تلقائي · ريفريش
        val bh = hbox()
        bh.addView(ui.text("آخر 3 بيلدات", 14f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (!tv) bh.addView(ui.switchRow("تحديث تلقائي", Upd.autoOn()) { v -> Cfg.put("upd_auto", if (v) "1" else "0") }, LinearLayout.LayoutParams(-2, -2))
        val again = ui.text("↻", 24f, th.primary).apply { setPadding(ui.dp(12), 0, ui.dp(4), 0) }
        bh.addView(again)
        page.addView(bh, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
        val runBox = vbox().apply { background = ui.box(th.card, th.border, 16); setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4)) }
        page.addView(runBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })

        val tools = hbox()
        fun tool(label: String, f: () -> Unit) {
            val t = ui.text(label, 13f, th.text).apply { gravity = Gravity.CENTER; background = ui.box(th.card, th.border, 14); setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(10)) }
            tap(t, f)
            tools.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) })
        }
        tool("📄 التغييرات") { Changelog.show(a) }
        if (!tv) tool("📺 التلفزيون") { RemoteClient.forcePushFlow(a) }
        page.addView(tools, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
        val tvLine = ui.text("", 12f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(4), 0, 0) }
        if (!tv) page.addView(tvLine, LinearLayout.LayoutParams(-1, -2))

        // ── البيلدات (بتتحدّث لوحدها والنافذة مفتوحة) ──
        var verOfBuild: Map<String, String> = emptyMap()
        var running: GhCi.Run? = null
        var steps = Triple(0, 0, "")
        var avgMs = 10 * 60_000L
        var loading = false
        var loadedAt = 0L
        fun buildOf(v: String): String = verOfBuild.entries.firstOrNull { UpdateSheet.verParts(it.value) == UpdateSheet.verParts(v) }?.key ?: ""
        fun releaseVersions(): Map<String, String> {
            val arr = org.json.JSONArray(GhCi.releasesJson(30))
            val out = LinkedHashMap<String, String>()
            val re = Regex("v(\\d+\\.\\d+) \\(build (\\d+)\\)")
            for (i in 0 until arr.length()) {
                val m = re.find(arr.getJSONObject(i).optString("name")) ?: continue
                out[m.groupValues[2]] = m.groupValues[1]
            }
            return out
        }
        fun shipNo(r: GhCi.Run): Int = Regex("\\[ship v(\\d+)]").find(r.title)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        fun row(r: GhCi.Run, first: Boolean, newer: GhCi.Run?) {
            val failed = GhCi.isFailed(r)
            val done = r.status == "completed"
            val ok = r.conclusion == "success"
            fun sinceText(ms: Long): String { val m = (System.currentTimeMillis() - ms) / 60_000L; return if (m < 1L) "لسه بادئ" else "بقاله " + m + " د" }
            val line = hbox().apply { setPadding(0, ui.dp(9), 0, ui.dp(9)) }
            val old = !done && newer != null
            val mark = if (old) "–" else if (!done) "▶" else if (ok) "✔" else if (failed) "✘" else "–"
            line.addView(ui.text(mark, 16f, if (old) th.muted else if (!done) th.primary else if (ok) OK_GREEN else if (failed) th.danger else th.muted, true).apply { setPaddingRelative(0, 0, ui.dp(10), 0) })
            if (!done && !old) line.getChildAt(0).startAnimation(android.view.animation.AlphaAnimation(1f, 0.2f).apply { duration = 700L; repeatCount = -1; repeatMode = android.view.animation.Animation.REVERSE })
            val v = verOfBuild[r.num.toString()] ?: shipNo(r).takeIf { it > 0 }?.toString()
            val what = (if (v != null) "v" + v.replace(".", "") + " · " else "") + "بيلد " + r.num + (if (failed) " وقع" else "") + " · " + r.branch
            line.addView(ui.text(what, 13f, if (failed) th.danger else th.text), LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(ui.text(if (failed) "نزّل اللوج" else if (old) "أقدم · فيه بيلد " + newer?.num + " أحدث" else if (!done) "شغال · " + sinceText(r.startedMs) else if (r.conclusion == "cancelled") "اتوقف" else YtAge.ageOf(r.startedMs), 12f, if (failed) th.danger else th.muted))
            if (failed) tap(line) { GhCi.downloadLogUi(a, r.id) }
            if (!first) runBox.addView(View(a).apply { setBackgroundColor(th.border) }, LinearLayout.LayoutParams(-1, 1))
            runBox.addView(line)
        }
        fun loadRuns() {
            if (loading) return
            loading = true; loadedAt = System.currentTimeMillis()
            again.startAnimation(android.view.animation.RotateAnimation(0f, 360f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply { duration = 800L; repeatCount = -1; interpolator = android.view.animation.LinearInterpolator() })
            if (runBox.childCount == 0) runBox.addView(ui.text("…", 13f, th.muted))
            Thread {
                try { val m = releaseVersions(); a.runOnUiThread { verOfBuild = m } } catch (e: Throwable) { LogStore.err("UpdPage:versions", e) }
                var err = ""
                var all: List<GhCi.Run> = emptyList()
                try { all = GhCi.runs().filter { it.name == "Build APK" && (it.branch == "main" || it.branch == "work") } } catch (e: Throwable) { LogStore.err("UpdPage:runs", e); err = GhCi.explain(e) }
                val run = all.firstOrNull { it.status != "completed" }
                val st = if (run != null) try { GhCi.steps(run.id) } catch (_: Throwable) { Triple(0, 0, "") } else Triple(0, 0, "")
                val times = all.filter { it.conclusion == "success" && it.endedMs > it.startedMs }.map { it.endedMs - it.startedMs }.take(6).sorted()
                a.runOnUiThread {
                    loading = false
                    again.postDelayed({ if (!loading) again.clearAnimation() }, 800L)
                    if (alive()) {
                        running = run; steps = st
                        if (times.isNotEmpty()) avgMs = times[times.size / 2]
                        if (all.isNotEmpty() || err.isNotBlank()) {
                            runBox.removeAllViews()
                            if (all.isEmpty()) runBox.addView(ui.text("⚠ " + err, 13f, th.muted))
                            all.take(3).forEachIndexed { i, r -> row(r, i == 0, all.firstOrNull { n -> n.status != "completed" && n.num > r.num && shipNo(n) > 0 }) }
                        }
                    }
                }
            }.apply { isDaemon = true }.start()
        }
        fun check() {
            Thread { try { Upd.refreshNow(a, true) } catch (e: Throwable) { LogStore.err("UpdPage:refresh", e) } }.apply { isDaemon = true }.start()
            loadedAt = 0L; loadRuns()
        }
        tap(again) { check() }

        // ── الحلقة والزرار ──
        var ready = false
        var readyAt = 0L
        var wasRunning = 0L
        var tvAt = 0L
        var checkedAt = System.currentTimeMillis()
        var action: () -> Unit = {}
        tap(main) { action() }
        fun show(pct: Int, big: String, small: String, live: Boolean, button: String, f: () -> Unit) {
            ring.pct = pct; ring.big = big; ring.small = small; ring.live = live; ring.invalidate()
            main.text = button; action = f
        }

        fun paint() {
            val now = System.currentTimeMillis()
            val run = running
            if (now - checkedAt > 45_000L) { checkedAt = now; Thread { try { Upd.refreshNow(a, true) } catch (e: Throwable) { LogStore.err("UpdPage:recheck", e) } }.apply { isDaemon = true }.start() }   // (v2340) نسخة أحدث نزلت والصفحة مفتوحة
            if (now - loadedAt > (if (run != null) 12_000L else 45_000L)) loadRuns()
            if (!tv && now - tvAt > 3000L) { tvAt = now; tvLine.text = try { RemoteClient.tvStatus(a) } catch (_: Throwable) { "" } }
            mine.text = "نسختك v" + ver.replace(".", "") + buildOf(ver).let { b -> if (b.isEmpty()) "" else " · بيلد " + b }
            step.text = ""; left.text = ""
            val buildPct = if (run != null) ((now - run.startedMs) * 100L / avgMs).toInt().coerceIn(1, 97) else 0
            if (run != null) {
                val mins = (now - run.startedMs) / 60_000L
                step.text = (if (mins < 1L) "" else "بقاله " + mins + " د · ") + if (steps.second > 0) "خطوة " + (steps.first + 1).coerceAtMost(steps.second) + " من " + steps.second + " · " + steps.third else "البيلد بيبدأ…"
                val rest = (avgMs - (now - run.startedMs)) / 1000L
                left.text = if (rest > 0) "فاضل تقريبًا " + (rest / 60) + ":" + (rest % 60).toString().padStart(2, '0') else "قرّب يخلص"
            }
            val ap = Upd.app
            if (ap == null) {
                val button = if (Upd.isChecking()) "بيفحص…" else "🔍 ابحث عن آخر تحديث"
                if (run != null) show(buildPct, buildPct.toString() + "%", "بيلد " + run.num + " بيتبني", true, button) { check() }
                else if (!Upd.wasCheckOk() && !Upd.isChecking()) show(0, "؟", "الفحص ما تمّش", false, button) { check() }
                else show(100, "✔", "أنت على آخر تحديث", false, button) { check() }
                return
            }
            val name = Upd.shortVer(ap.name).removePrefix("v")
            if (tv) { show(100, name, "نسخة جديدة", false, "نزّل وثبّت") { Upd.startApp(a) }; return }
            if (now - readyAt > 2000L) { readyAt = now; ready = Upd.readyApk(a) != null }
            val item = ClintDownloadManager.downloadsFlow.value.firstOrNull { d -> d.url == ap.url && d.status in DownloadStatus.NOT_FINISHED }
            val pct = if (item != null && item.totalBytes > 0L) (item.bytesDownloaded * 100L / item.totalBytes).toInt() else 0
            when {
                ready -> show(100, name, "جاهزة للتثبيت", false, "ثبّت التحديث") { acted = true; Upd.startApp(a) }
                item != null && (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) -> {
                    show(pct, pct.toString() + "%", "التنزيل واقف", false, "كمّل التنزيل") { ClintDownloadManager.resume(a.applicationContext, item.id) }
                    if (item.status == DownloadStatus.FAILED) step.text = item.errorMessage ?: "التنزيل وقف"
                }
                item != null -> {
                    wasRunning = now
                    show(pct, pct.toString() + "%", "بينزّل " + name, true, "⏸ وقّف التنزيل") { ClintDownloadManager.pause(a.applicationContext, item.id) }
                    val sp = item.speedBytesPerSec
                    if (sp > 0L && item.totalBytes > 0L) {
                        val rest = (item.totalBytes - item.bytesDownloaded) / sp
                        step.text = "\u200F" + Upd.mb(sp) + "/ث"; left.text = "باقي " + (rest / 60) + ":" + (rest % 60).toString().padStart(2, '0')
                    }
                }
                now - wasRunning < 8000L -> show(100, name, "بيجهّز الملف…", true, "استنى…") {}
                run != null -> show(buildPct, buildPct.toString() + "%", "أحدث بيتبني · المتاح " + name, true, "نزّل " + name) { acted = true; Upd.startQuiet(a) }
                else -> show(100, name, "نسخة جديدة" + (if (ap.size > 0) " · " + Upd.mb(ap.size) else ""), false, "نزّل التحديث") { acted = true; Upd.startQuiet(a) }
            }
        }

        val tick = object : Runnable {
            override fun run() {
                if (!alive()) return
                try { paint() } catch (e: Throwable) { LogStore.err("UpdPage:paint", e) }
                page.postDelayed(this, 500L)
            }
        }
        val sheet = JbSheet.show(a, page, 0.92f)
        dlg = sheet
        sheet.setOnDismissListener {
            page.removeCallbacks(tick)
            ring.live = false
            if (shown === sheet) shown = null
            val ap = Upd.app
            if (auto && !acted && ap != null) Cfg.put("upd_skip", ap.tag)
        }
        shown = sheet
        TvFocus.attachDialog(a, sheet, th.primary)
        page.post(tick)
        Thread { try { Upd.refreshNow(a) } catch (e: Throwable) { LogStore.err("UpdPage:check", e) } }.apply { isDaemon = true }.start()
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun openClassic(a: Activity, auto: Boolean) {
        val th = Themes.current(); val ui = Ui(a, th)
        val tv = DeviceUi.isTv(a)
        val dir = I18n.pageDir
        var dlg: Dialog? = null
        val ver = Upd.installedName(a)
        var acted = false

        fun vbox() = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = dir }
        fun hbox() = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = dir; gravity = Gravity.CENTER_VERTICAL }
        fun tap(v: View, f: () -> Unit) { v.isClickable = true; v.isFocusable = true; Glass.pressable(v); v.setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("UpdPage:tap", e) } } }
        fun alive() = dlg?.isShowing == true && !a.isFinishing && !a.isDestroyed

        val page = vbox().apply { setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(22)) }

        val head = hbox()
        head.addView(ui.text("مركز التحديث", 17f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        val mine = ui.text("نسختك v" + ver, 12.5f, th.muted)
        head.addView(mine)
        page.addView(head)

        val ring = UpdRing(a, th)
        page.addView(ring, LinearLayout.LayoutParams(-1, ui.dp(222)))
        val stepRow = hbox()
        val step = ui.text("", 12f, th.primary)
        val left = ui.text("", 12f, th.muted)
        stepRow.addView(step, LinearLayout.LayoutParams(0, -2, 1f)); stepRow.addView(left)
        page.addView(stepRow)

        val main = ui.text("", 15f, th.onPrimary, true).apply { gravity = Gravity.CENTER; background = ui.box(th.primary, th.primary, 26) }
        page.addView(main, LinearLayout.LayoutParams(-1, ui.dp(50)).apply { topMargin = ui.dp(10) })

        val stale = OldPkg.stale(a)
        if (stale != null) {
            page.addView(ui.text("⚠ في نسخة قديمة («" + stale + "») مش بتتحدّث. امسحها مرة واحدة.", 13f, th.danger), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
            page.addView(ui.button("🧹 امسح النسخة القديمة") { OldPkg.uninstall(a, stale) })
        }

        // آخر البيلدات · تحديث تلقائي · ريفريش
        val bh = hbox()
        bh.addView(ui.text("آخر 3 بيلدات", 14f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (!tv) bh.addView(ui.switchRow("تحديث تلقائي", Upd.autoOn()) { v -> Cfg.put("upd_auto", if (v) "1" else "0") }, LinearLayout.LayoutParams(-2, -2))
        val again = ui.text("↻", 24f, th.primary).apply { setPadding(ui.dp(12), 0, ui.dp(4), 0) }
        bh.addView(again)
        page.addView(bh, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(14) })
        val runBox = vbox().apply { background = ui.box(th.card, th.border, 16); setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4)) }
        page.addView(runBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })

        val tools = hbox()
        fun tool(label: String, f: () -> Unit) {
            val t = ui.text(label, 13f, th.text).apply { gravity = Gravity.CENTER; background = ui.box(th.card, th.border, 14); setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(10)) }
            tap(t, f)
            tools.addView(t, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) })
        }
        tool("📄 التغييرات") { Changelog.show(a) }
        if (!tv) tool("📺 التلفزيون") { RemoteClient.forcePushFlow(a) }
        page.addView(tools, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
        val tvLine = ui.text("", 12f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(4), 0, 0) }
        if (!tv) page.addView(tvLine, LinearLayout.LayoutParams(-1, -2))

        // ── البيلدات (بتتحدّث لوحدها والنافذة مفتوحة) ──
        var verOfBuild: Map<String, String> = emptyMap()
        var running: GhCi.Run? = null
        var steps = Triple(0, 0, "")
        var avgMs = 10 * 60_000L
        var loading = false
        var loadedAt = 0L
        fun buildOf(v: String): String = verOfBuild.entries.firstOrNull { UpdateSheet.verParts(it.value) == UpdateSheet.verParts(v) }?.key ?: ""
        fun releaseVersions(): Map<String, String> {
            val arr = org.json.JSONArray(GhCi.releasesJson(30))
            val out = LinkedHashMap<String, String>()
            val re = Regex("v(\\d+\\.\\d+) \\(build (\\d+)\\)")
            for (i in 0 until arr.length()) {
                val m = re.find(arr.getJSONObject(i).optString("name")) ?: continue
                out[m.groupValues[2]] = m.groupValues[1]
            }
            return out
        }
        fun row(r: GhCi.Run, first: Boolean) {
            val failed = GhCi.isFailed(r)
            val done = r.status == "completed"
            val ok = r.conclusion == "success"
            val line = hbox().apply { setPadding(0, ui.dp(9), 0, ui.dp(9)) }
            val mark = if (!done) "▶" else if (ok) "✔" else if (failed) "✘" else "–"
            line.addView(ui.text(mark, 16f, if (!done) th.primary else if (ok) OK_GREEN else if (failed) th.danger else th.muted, true).apply { setPaddingRelative(0, 0, ui.dp(10), 0) })
            val v = verOfBuild[r.num.toString()]
            val what = (if (v != null) "v" + v + " · " else "") + "بيلد " + r.num + (if (failed) " وقع" else "") + " · " + r.branch
            line.addView(ui.text(what, 13f, if (failed) th.danger else th.text), LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(ui.text(if (failed) "نزّل اللوج" else if (!done) "شغال" else YtAge.ageOf(r.startedMs), 12f, if (failed) th.danger else th.muted))
            if (failed) tap(line) { GhCi.downloadLogUi(a, r.id) }
            if (!first) runBox.addView(View(a).apply { setBackgroundColor(th.border) }, LinearLayout.LayoutParams(-1, 1))
            runBox.addView(line)
        }
        fun loadRuns() {
            if (loading) return
            loading = true; loadedAt = System.currentTimeMillis()
            if (runBox.childCount == 0) runBox.addView(ui.text("…", 13f, th.muted))
            Thread {
                try { val m = releaseVersions(); a.runOnUiThread { verOfBuild = m } } catch (e: Throwable) { LogStore.err("UpdPage:versions", e) }
                var err = ""
                var all: List<GhCi.Run> = emptyList()
                try { all = GhCi.runs().filter { it.name == "Build APK" && (it.branch == "main" || it.branch == "work") && it.conclusion != "cancelled" } } catch (e: Throwable) { LogStore.err("UpdPage:runs", e); err = GhCi.explain(e) }
                val run = all.firstOrNull { it.status != "completed" }
                val st = if (run != null) try { GhCi.steps(run.id) } catch (_: Throwable) { Triple(0, 0, "") } else Triple(0, 0, "")
                val times = all.filter { it.conclusion == "success" && it.endedMs > it.startedMs }.map { it.endedMs - it.startedMs }.take(6).sorted()
                a.runOnUiThread {
                    loading = false
                    if (alive()) {
                        running = run; steps = st
                        if (times.isNotEmpty()) avgMs = times[times.size / 2]
                        if (all.isNotEmpty() || err.isNotBlank()) {
                            runBox.removeAllViews()
                            if (all.isEmpty()) runBox.addView(ui.text("⚠ " + err, 13f, th.muted))
                            all.take(3).forEachIndexed { i, r -> row(r, i == 0) }
                        }
                    }
                }
            }.apply { isDaemon = true }.start()
        }
        fun check() {
            Thread { try { Upd.refreshNow(a, true) } catch (e: Throwable) { LogStore.err("UpdPage:refresh", e) } }.apply { isDaemon = true }.start()
            loadedAt = 0L; loadRuns()
        }
        tap(again) { check() }

        // ── الحلقة والزرار ──
        var ready = false
        var readyAt = 0L
        var wasRunning = 0L
        var tvAt = 0L
        var checkedAt = System.currentTimeMillis()
        var action: () -> Unit = {}
        tap(main) { action() }
        fun show(pct: Int, big: String, small: String, live: Boolean, button: String, f: () -> Unit) {
            ring.pct = pct; ring.big = big; ring.small = small; ring.live = live; ring.invalidate()
            main.text = button; action = f
        }

        fun paint() {
            val now = System.currentTimeMillis()
            val run = running
            if (now - checkedAt > 45_000L) { checkedAt = now; Thread { try { Upd.refreshNow(a, true) } catch (e: Throwable) { LogStore.err("UpdPage:recheck", e) } }.apply { isDaemon = true }.start() }   // (v2340) نسخة أحدث نزلت والصفحة مفتوحة
            if (now - loadedAt > (if (run != null) 12_000L else 45_000L)) loadRuns()
            if (!tv && now - tvAt > 3000L) { tvAt = now; tvLine.text = try { RemoteClient.tvStatus(a) } catch (_: Throwable) { "" } }
            mine.text = "نسختك v" + ver + buildOf(ver).let { b -> if (b.isEmpty()) "" else " · بيلد " + b }
            step.text = ""; left.text = ""
            val buildPct = if (run != null) ((now - run.startedMs) * 100L / avgMs).toInt().coerceIn(1, 97) else 0
            if (run != null) {
                step.text = if (steps.second > 0) "خطوة " + (steps.first + 1).coerceAtMost(steps.second) + " من " + steps.second + " · " + steps.third else "البيلد بيبدأ…"
                val rest = (avgMs - (now - run.startedMs)) / 1000L
                left.text = if (rest > 0) "فاضل تقريبًا " + (rest / 60) + ":" + (rest % 60).toString().padStart(2, '0') else "قرّب يخلص"
            }
            val ap = Upd.app
            if (ap == null) {
                val button = if (Upd.isChecking()) "بيفحص…" else "🔍 ابحث عن آخر تحديث"
                if (run != null) show(buildPct, buildPct.toString() + "%", "بيلد " + run.num + " بيتبني", true, button) { check() }
                else if (!Upd.wasCheckOk() && !Upd.isChecking()) show(0, "؟", "الفحص ما تمّش", false, button) { check() }
                else show(100, "✔", "أنت على آخر تحديث", false, button) { check() }
                return
            }
            val name = Upd.shortVer(ap.name).removePrefix("v")
            if (tv) { show(100, name, "نسخة جديدة", false, "نزّل وثبّت") { Upd.startApp(a) }; return }
            if (now - readyAt > 2000L) { readyAt = now; ready = Upd.readyApk(a) != null }
            val item = ClintDownloadManager.downloadsFlow.value.firstOrNull { d -> d.url == ap.url && d.status in DownloadStatus.NOT_FINISHED }
            val pct = if (item != null && item.totalBytes > 0L) (item.bytesDownloaded * 100L / item.totalBytes).toInt() else 0
            when {
                ready -> show(100, name, "جاهزة للتثبيت", false, "ثبّت التحديث") { acted = true; Upd.startApp(a) }
                item != null && (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) -> {
                    show(pct, pct.toString() + "%", "التنزيل واقف", false, "كمّل التنزيل") { ClintDownloadManager.resume(a.applicationContext, item.id) }
                    if (item.status == DownloadStatus.FAILED) step.text = item.errorMessage ?: "التنزيل وقف"
                }
                item != null -> {
                    wasRunning = now
                    show(pct, pct.toString() + "%", "بينزّل " + name, true, "⏸ وقّف التنزيل") { ClintDownloadManager.pause(a.applicationContext, item.id) }
                    val sp = item.speedBytesPerSec
                    if (sp > 0L && item.totalBytes > 0L) {
                        val rest = (item.totalBytes - item.bytesDownloaded) / sp
                        step.text = "\u200F" + Upd.mb(sp) + "/ث"; left.text = "باقي " + (rest / 60) + ":" + (rest % 60).toString().padStart(2, '0')
                    }
                }
                now - wasRunning < 8000L -> show(100, name, "بيجهّز الملف…", true, "استنى…") {}
                run != null -> show(buildPct, buildPct.toString() + "%", "أحدث بيتبني · المتاح " + name, true, "نزّل " + name) { acted = true; Upd.startQuiet(a) }
                else -> show(100, name, "نسخة جديدة" + (if (ap.size > 0) " · " + Upd.mb(ap.size) else ""), false, "نزّل التحديث") { acted = true; Upd.startQuiet(a) }
            }
        }

        val tick = object : Runnable {
            override fun run() {
                if (!alive()) return
                try { paint() } catch (e: Throwable) { LogStore.err("UpdPage:paint", e) }
                page.postDelayed(this, 500L)
            }
        }
        val sheet = JbSheet.show(a, page, 0.92f)
        dlg = sheet
        sheet.setOnDismissListener {
            page.removeCallbacks(tick)
            ring.live = false
            if (shown === sheet) shown = null
            val ap = Upd.app
            if (auto && !acted && ap != null) Cfg.put("upd_skip", ap.tag)
        }
        shown = sheet
        TvFocus.attachDialog(a, sheet, th.primary)
        page.post(tick)
        Thread { try { Upd.refreshNow(a) } catch (e: Throwable) { LogStore.err("UpdPage:check", e) } }.apply { isDaemon = true }.start()
    }
}
