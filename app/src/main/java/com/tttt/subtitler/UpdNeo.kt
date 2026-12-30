package com.tttt.subtitler

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadStatus

/** (v2341) مركز التحديث (نيو، موبايل) حسب الرسم المعتمد docs/refs/redesign/update-center-v1.html — نافذة من تحت زي صفحة الداتا */
object UpdNeo {
    private const val TEAL = 0xFF4FBFB0.toInt()

    fun show(a: Activity, auto: Boolean, onClosed: () -> Unit): Dialog {
        val th = Themes.current(); val ui = Ui(a, th)
        val dn = a.resources.displayMetrics.density
        var dlg: Dialog? = null
        var acted = false
        fun alive() = dlg?.isShowing == true && !a.isFinishing && !a.isDestroyed
        fun vbox() = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir }
        fun hbox() = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
        fun round(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = ui.dp(r).toFloat() }
        fun lp(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(top) }
        fun tap(v: View, f: () -> Unit) { v.isClickable = true; v.isFocusable = true; Glass.pressable(v); v.setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("UpdNeo:tap", e) } } }
        fun card() = vbox().apply { background = round(th.card, 22); setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14)) }
        fun rise(v: View, i: Int) {
            v.alpha = 0f; v.translationY = 28 * dn; v.scaleX = 0.96f; v.scaleY = 0.96f
            v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setStartDelay(i * 80L).setDuration(500L).setInterpolator(PathInterpolator(0.2f, 1.3f, 0.4f, 1f)).start()
        }
        fun line() = View(a).apply { setBackgroundColor(th.border) }

        val page = vbox().apply { setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(20)) }

        // ── الرأس ──
        val head = hbox()
        val titles = vbox()
        titles.addView(ui.text("مركز التحديث", 20f, th.text, true))
        titles.addView(ui.text("نسختك v" + Upd.installedName(a).replace(".", ""), 12f, th.muted))
        head.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        fun circle(t: String) = ui.text(t, 20f, th.text).apply { gravity = Gravity.CENTER; background = round(th.card, 22) }
        val again = circle("↻"); val gear = circle("⚙")
        head.addView(again, LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)).apply { marginEnd = ui.dp(8) })
        head.addView(gear, LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)))
        page.addView(head)

        // ── الإعدادات (بتفتح وتقفل) ──
        val sets = card().apply { visibility = View.GONE }
        fun switchLine(label: String, key: String, def: Boolean) {
            val r = hbox().apply { setPadding(0, ui.dp(8), 0, ui.dp(8)) }
            val sw = Toggle(a, Cfg.bool(key, def), TEAL, th.border)
            r.addView(ui.text(label, 14f, th.text), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(sw, LinearLayout.LayoutParams(ui.dp(46), ui.dp(26)))
            tap(r) { sw.flip(); Cfg.put(key, if (sw.on) "1" else "0") }
            sets.addView(r)
        }
        switchLine("تحديث تلقائي", "upd_auto", false)
        switchLine("ابعت للتلفزيون أول ما يتصل", "gh_tv_auto", true)
        sets.addView(line(), LinearLayout.LayoutParams(-1, 1))
        val filesHead = ui.text("", 14f, th.text).apply { setPadding(0, ui.dp(12), 0, ui.dp(12)) }
        val filesBox = vbox().apply { visibility = View.GONE }
        sets.addView(filesHead); sets.addView(filesBox)
        fun paintFiles() {
            val list = Upd.stored(a)
            filesHead.text = "ملفات التحديث المخزنة · " + (if (list.isEmpty()) "مفيش" else list.size.toString() + " · " + Upd.mb(list.sumOf { it.bytes }))
            filesBox.removeAllViews()
            for (f in list) {
                val r = hbox().apply { setPadding(0, ui.dp(8), 0, ui.dp(8)) }
                r.addView(ui.text(f.label + " · " + Upd.mb(f.bytes), 13f, th.muted), LinearLayout.LayoutParams(0, -2, 1f))
                val x = ui.text("مسح", 13f, th.danger, true).apply { setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4)) }
                tap(x) { f.delete(); r.animate().alpha(0f).translationX(-40 * dn).setDuration(220L).withEndAction { paintFiles() }.start() }
                r.addView(x); filesBox.addView(r)
            }
            if (list.size > 1) {
                val all = ui.text("مسح الكل", 13.5f, th.danger, true).apply { setPadding(0, ui.dp(8), 0, ui.dp(8)) }
                tap(all) { list.forEach { it.delete() }; Notice.show(a, "اتمسحت ملفات التحديث", 1800L); filesBox.postDelayed({ paintFiles() }, 300L) }
                filesBox.addView(all)
            }
        }
        tap(filesHead) { paintFiles(); filesBox.visibility = if (filesBox.visibility == View.VISIBLE) View.GONE else View.VISIBLE; if (filesBox.visibility == View.VISIBLE) rise(filesBox, 0) }
        sets.addView(line(), LinearLayout.LayoutParams(-1, 1))
        val log = ui.text("سجل التغييرات كامل", 14f, th.text).apply { setPadding(0, ui.dp(12), 0, ui.dp(4)) }
        tap(log) { Changelog.show(a) }
        sets.addView(log)
        page.addView(sets, lp(12))
        tap(gear) {
            val open = sets.visibility != View.VISIBLE
            if (open) paintFiles()
            android.transition.TransitionManager.beginDelayedTransition(page, android.transition.AutoTransition().setDuration(350L))
            sets.visibility = if (open) View.VISIBLE else View.GONE
        }

        // ── كارت النسخة ──
        val top = vbox()
        page.addView(top, lp(12))
        var key = ""
        var logOpen = false
        var btn: FillButton? = null
        var action: () -> Unit = {}
        fun buildTop(ap: Upd.AppInfo?, sub: String) {
            top.removeAllViews(); btn = null
            val c = card()
            if (ap == null) {
                c.addView(CheckMark(a, TEAL), LinearLayout.LayoutParams(ui.dp(88), ui.dp(88)).apply { gravity = Gravity.CENTER_HORIZONTAL })
                c.addView(ui.text(sub, 14f, th.text).apply { gravity = Gravity.CENTER }, lp(6))
            } else {
                c.addView(ui.text("الجديد" + (if (ap.size > 0) " · " + Upd.mb(ap.size) else ""), 12f, th.muted))
                val v = ui.text("v" + Upd.shortVer(ap.name).removePrefix("v").replace(".", ""), 40f, th.primary, true)
                c.addView(v)
                v.cameraDistance = 8000 * dn; v.rotationX = 90f; v.alpha = 0f
                v.animate().rotationX(0f).alpha(1f).setDuration(600L).start()
                var sec = ""; var n = 0; var more = 0
                val notes = vbox().apply { visibility = if (logOpen) View.VISIBLE else View.GONE }
                val logHead = ui.text(if (logOpen) "سجل التغييرات  ▴" else "سجل التغييرات  ▾", 15f, th.text, true).apply { setPadding(0, ui.dp(12), 0, ui.dp(12)) }
                tap(logHead) {
                    logOpen = !logOpen
                    android.transition.TransitionManager.beginDelayedTransition(c, android.transition.AutoTransition().setDuration(300L))
                    notes.visibility = if (logOpen) View.VISIBLE else View.GONE
                    logHead.text = if (logOpen) "سجل التغييرات  ▴" else "سجل التغييرات  ▾"
                }
                for (raw in ap.notes.lines()) {
                    val s = raw.trim()
                    if (s.isEmpty()) continue
                    if (s.startsWith("▌")) { sec = s.removePrefix("▌").trim(); continue }
                    if (n >= 8) { more++; continue }
                    val txt = s.replace(Regex("^\\d+\\.\\s*"), "").replace(Regex("\\s*\\(v[\\d.]+\\)$"), "")
                    val tag = sec.replace(Regex("[^\\p{L} ]"), "").trim()
                    val sp = android.text.SpannableStringBuilder()
                    if (tag.isNotEmpty()) { sp.append(tag).setSpan(android.text.style.ForegroundColorSpan(TEAL), 0, tag.length, 33); sp.append("  ") }
                    sp.append(txt)
                    val t = ui.text("", 13.5f, th.text).apply { text = sp; setPadding(0, ui.dp(8), 0, ui.dp(8)) }
                    notes.addView(line(), LinearLayout.LayoutParams(-1, 1)); notes.addView(t)
                    t.alpha = 0f; t.translationX = -30 * dn
                    t.animate().alpha(1f).translationX(0f).setStartDelay(250L + n * 70L).setDuration(400L).start()
                    n++
                }
                if (more > 0) { val m = ui.text("وكمان " + more + " — اعرض الكل", 13f, th.primary).apply { setPadding(0, ui.dp(8), 0, ui.dp(4)) }; tap(m) { Changelog.show(a) }; notes.addView(m) }
                val b = FillButton(a, th.primary)
                tap(b) { action() }
                c.addView(b, lp(4)); btn = b
                if (notes.childCount > 0) { c.addView(logHead, lp(2)); c.addView(notes) }
            }
            top.addView(c); rise(c, 0)
        }

        // ── نسخة قديمة + البيلدات + التلفزيون ──
        val stale = OldPkg.stale(a)
        if (stale != null) {
            val c = card()
            c.addView(ui.text("⚠ في نسخة قديمة («" + stale + "») مش بتتحدّث", 13f, th.danger))
            c.addView(ui.button("🧹 امسح النسخة القديمة") { OldPkg.uninstall(a, stale) })
            page.addView(c, lp(12))
        }
        val runsCard = card()
        runsCard.addView(ui.text("آخر البيلدات", 15f, th.text, true))
        val runBox = vbox(); runsCard.addView(runBox)
        page.addView(runsCard, lp(12)); rise(runsCard, 1)
        val tvCard = card()
        val tvRow = hbox()
        val tvCol = vbox()
        tvCol.addView(ui.text("التلفزيون", 15f, th.text, true))
        val tvLine = ui.text("", 12f, th.muted); tvCol.addView(tvLine)
        tvRow.addView(tvCol, LinearLayout.LayoutParams(0, -2, 1f))
        val send = ui.text("ابعت التحديث", 13.5f, th.text, true).apply { gravity = Gravity.CENTER; background = round(th.surface, 22); setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12)) }
        tap(send) { RemoteClient.forcePushFlow(a) }
        tvRow.addView(send); tvCard.addView(tvRow)
        page.addView(tvCard, lp(12)); rise(tvCard, 2)

        var running: GhCi.Run? = null
        var avgMs = 10 * 60_000L
        var loading = false
        var loadedAt = 0L
        var bar: MiniBar? = null
        var runInfo: TextView? = null
        var runSig = ""
        fun loadRuns() {
            if (loading) return
            loading = true; loadedAt = System.currentTimeMillis()
            Thread {
                var all: List<GhCi.Run> = emptyList(); var err = ""
                try { all = GhCi.runs().filter { it.name == "Build APK" && (it.branch == "main" || it.branch == "work") } } catch (e: Throwable) { LogStore.err("UpdNeo:runs", e); err = GhCi.explain(e) }
                a.runOnUiThread {
                    loading = false
                    if (!alive()) return@runOnUiThread
                    running = all.firstOrNull { it.status != "completed" }
                    val times = all.filter { it.conclusion == "success" && it.endedMs > it.startedMs }.map { it.endedMs - it.startedMs }.take(6).sorted()
                    if (times.isNotEmpty()) avgMs = times[times.size / 2]
                    val sig = all.take(3).joinToString { it.id.toString() + it.status + it.conclusion } + err
                    if (sig == runSig) return@runOnUiThread
                    runSig = sig; runBox.removeAllViews(); bar = null; runInfo = null
                    if (all.isEmpty()) runBox.addView(ui.text("⚠ " + err, 13f, th.muted))
                    all.take(3).forEach { r ->
                        val failed = GhCi.isFailed(r); val done = r.status == "completed"; val ok = r.conclusion == "success"
                        val ship = Regex("\\[ship v(\\d+)]").find(r.title)?.groupValues?.get(1)
                        val name = (if (ship != null) "v" + ship else "بيلد " + r.num)
                        val item = vbox().apply { setPadding(0, ui.dp(10), 0, ui.dp(10)) }
                        val text = if (!done) "▶ " + name + " · بيتبني" else if (ok) "✔ " + name + " · نجح · " + YtAge.ageOf(r.startedMs)
                            else if (failed) "✘ " + name + " · وقع — نزّل اللوج" else "– " + name + " · اتوقف"
                        val t = ui.text(text, 13.5f, if (failed) th.danger else th.text)
                        item.addView(t)
                        if (!done && bar == null) { val m = MiniBar(a, TEAL, th.border); item.addView(BuildFx(a, TEAL, th.primary), LinearLayout.LayoutParams(-1, ui.dp(56)).apply { topMargin = ui.dp(8) }); item.addView(m, LinearLayout.LayoutParams(-1, ui.dp(5)).apply { topMargin = ui.dp(6) }); bar = m; runInfo = t; t.tag = text }
                        if (failed) tap(item) { GhCi.downloadLogUi(a, r.id) }
                        runBox.addView(line(), LinearLayout.LayoutParams(-1, 1)); runBox.addView(item)
                    }
                }
            }.apply { isDaemon = true }.start()
        }

        var checkedAt = System.currentTimeMillis()
        fun check(say: Boolean) {
            checkedAt = System.currentTimeMillis(); loadedAt = 0L
            if (say) again.animate().rotationBy(360f * 3).setDuration(2400L).setInterpolator(LinearInterpolator()).start()
            Thread {
                try { Upd.refreshNow(a, true) } catch (e: Throwable) { LogStore.err("UpdNeo:check", e) }
                a.runOnUiThread { if (say && alive()) { again.animate().cancel(); again.rotation = 0f; Notice.show(a, if (Upd.wasCheckOk()) "اتفحص دلوقتي" else "الفحص ما تمّش", 1800L) } }
            }.apply { isDaemon = true }.start()
        }
        tap(again) { check(true) }

        var ready = false
        var readyAt = 0L
        var startedAt = 0L
        var tvAt = 0L
        fun paint() {
            val now = System.currentTimeMillis()
            if (now - checkedAt > 45_000L) check(false)
            if (now - loadedAt > (if (running != null) 12_000L else 45_000L)) loadRuns()
            if (now - tvAt > 3000L) { tvAt = now; tvLine.text = try { RemoteClient.tvStatus(a) } catch (_: Throwable) { "" } }
            running?.let { r ->
                val el = now - r.startedMs
                bar?.set((el * 100L / avgMs).toInt().coerceIn(1, 97))
                val rest = (avgMs - el) / 1000L
                runInfo?.let { t -> t.text = (t.tag as String) + (if (rest > 0) " · فاضل " + (rest / 60) + ":" + (rest % 60).toString().padStart(2, '0') else " · قرّب يخلص") }
            }
            val ap = Upd.app
            val sub = if (Upd.isChecking()) "بيفحص…" else if (!Upd.wasCheckOk()) "الفحص ما تمّش" else "أنت على آخر تحديث"
            val k = ap?.tag ?: sub
            if (k != key) { key = k; buildTop(ap, sub); readyAt = 0L }
            val b = btn ?: return
            if (ap == null) return
            if (now - readyAt > 2000L) { readyAt = now; ready = Upd.readyApk(a) != null }
            val item = ClintDownloadManager.downloadsFlow.value.firstOrNull { d -> d.url == ap.url && d.status in DownloadStatus.NOT_FINISHED }
            val pct = if (item != null && item.totalBytes > 0L) (item.bytesDownloaded * 100L / item.totalBytes).toInt() else 0
            when {
                ready -> { b.set("ثبّت التحديث", 100, true); action = { acted = true; Upd.startApp(a) } }
                item != null && (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) -> {
                    b.set("كمّل التنزيل " + pct + "%", pct, false); action = { ClintDownloadManager.resume(a.applicationContext, item.id) }
                }
                item != null -> { startedAt = 0L; b.set(pct.toString() + "% · دوس للإيقاف", pct, false); action = { ClintDownloadManager.pause(a.applicationContext, item.id) } }
                now - startedAt < 8000L -> { b.set("بيجهّز الملف…", 0, false); action = {} }
                else -> { b.set("نزّل التحديث", 100, true); action = { acted = true; startedAt = System.currentTimeMillis(); Upd.startQuiet(a) } }
            }
        }

        val tick = object : Runnable {
            override fun run() {
                if (!alive()) return
                try { paint() } catch (e: Throwable) { LogStore.err("UpdNeo:paint", e) }
                page.postDelayed(this, 500L)
            }
        }
        val sheet = JbSheet.show(a, page, 0.85f)
        dlg = sheet
        sheet.setOnDismissListener {
            page.removeCallbacks(tick)
            val ap = Upd.app
            if (auto && !acted && ap != null) Cfg.put("upd_skip", ap.tag)
            onClosed()
        }
        page.post(tick)
        Thread { try { Upd.refreshNow(a) } catch (e: Throwable) { LogStore.err("UpdNeo:open", e) } }.apply { isDaemon = true }.start()
        return sheet
    }

    /** زرار بيتملي من اليمين، ونصه بيتلوّن حسب المليان، وبينبض وهو مستني دوسة */
    private class FillButton(a: Activity, private val accent: Int) : View(a) {
        private val d = resources.displayMetrics.density
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val box = RectF()
        private val clip = Path()
        private var label = ""
        private var pct = 100f
        private var goal = 100
        private var pulsing = false
        private var move: ValueAnimator? = null
        private var wave = 0f
        private val pulse = ValueAnimator.ofFloat(0f, 1f).apply { duration = 1400L; repeatCount = -1; addUpdateListener { wave = it.animatedValue as Float; invalidate() } }

        fun set(t: String, to: Int, beat: Boolean) {
            if (t != label) { label = t; contentDescription = t; invalidate() }
            if (to != goal) {
                goal = to; move?.cancel()
                move = ValueAnimator.ofFloat(pct, to.toFloat()).apply { duration = 250L; addUpdateListener { pct = it.animatedValue as Float; invalidate() }; start() }
            }
            if (beat != pulsing) { pulsing = beat; if (beat) pulse.start() else { pulse.cancel(); wave = 0f; invalidate() } }
        }

        override fun onDetachedFromWindow() { pulse.cancel(); move?.cancel(); pulsing = false; super.onDetachedFromWindow() }
        override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(MeasureSpec.getSize(w), (72 * d).toInt()) }

        override fun onDraw(c: Canvas) {
            val m = 8 * d
            box.set(m, m, width - m, height - m)
            val r = box.height() / 2f
            if (pulsing) {
                val s = m * wave
                p.style = Paint.Style.STROKE; p.strokeWidth = s.coerceAtLeast(1f); p.color = (accent and 0x00FFFFFF) or (((1f - wave) * 0x66).toInt() shl 24)
                c.drawRoundRect(box.left - s / 2f, box.top - s / 2f, box.right + s / 2f, box.bottom + s / 2f, r + s / 2f, r + s / 2f, p)
            }
            p.style = Paint.Style.FILL; p.color = 0xFF1C1C1C.toInt()
            c.drawRoundRect(box, r, r, p)
            clip.reset(); clip.addRoundRect(box, r, r, Path.Direction.CW)
            val edge = box.right - box.width() * pct / 100f
            c.save(); c.clipPath(clip); p.color = accent; c.drawRect(edge, box.top, box.right, box.bottom, p); c.restore()
            p.textSize = 16 * d; p.textAlign = Paint.Align.CENTER; p.typeface = android.graphics.Typeface.DEFAULT_BOLD
            val y = box.centerY() - (p.ascent() + p.descent()) / 2f
            c.save(); c.clipRect(0f, 0f, edge, height.toFloat()); p.color = android.graphics.Color.WHITE; c.drawText(label, box.centerX(), y, p); c.restore()
            val lum = (android.graphics.Color.red(accent) * 3 + android.graphics.Color.green(accent) * 6 + android.graphics.Color.blue(accent)) / 10
            c.save(); c.clipRect(edge, 0f, width.toFloat(), height.toFloat()); p.color = if (lum > 140) 0xFF111111.toInt() else android.graphics.Color.WHITE; c.drawText(label, box.centerX(), y, p); c.restore()
        }
    }

    /** (v2357) طوب بيقع ويترص صف فوق صف طول ما البيلد شغال */
    private class BuildFx(a: Activity, private val c1: Int, private val c2: Int) : View(a) {
        private val d = resources.displayMetrics.density
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private var t = 0f
        private val anim = ValueAnimator.ofFloat(0f, 1f).apply { duration = 2600L; repeatCount = -1; interpolator = LinearInterpolator(); addUpdateListener { t = it.animatedValue as Float; invalidate() } }
        override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
        override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
        override fun onDraw(c: Canvas) {
            val cols = 8; val rows = 3
            val w = width / cols.toFloat(); val h = height / rows.toFloat()
            val now = t * (cols * rows + 4)
            for (i in 0 until cols * rows) {
                val k = (now - i).coerceIn(0f, 1f)
                if (k <= 0f) break
                val row = i / cols; val col = i % cols
                val y = height - (row + 1) * h - (1f - k) * (1f - k) * height
                p.color = if ((row + col) % 2 == 0) c1 else c2
                p.alpha = (k * 220).toInt()
                c.drawRoundRect(col * w + d, y + d, (col + 1) * w - d, y + h - d, 4 * d, 4 * d, p)
            }
        }
    }

    /** علامة صح بتترسم */
    private class CheckMark(a: Activity, color: Int) : View(a) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; this.color = color }
        private val full = arrayOf(Path().apply { addCircle(45f, 45f, 40f, Path.Direction.CW) }, Path().apply { moveTo(28f, 46f); lineTo(40f, 58f); lineTo(63f, 33f) })
        private val part = Path()
        private var t = 0f
        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            ValueAnimator.ofFloat(0f, 1f).apply { duration = 900L; addUpdateListener { t = it.animatedValue as Float; invalidate() }; start() }
        }
        override fun onDraw(c: Canvas) {
            c.scale(width / 90f, height / 90f); p.strokeWidth = 5f
            for (x in full) { val m = PathMeasure(x, false); part.reset(); m.getSegment(0f, m.length * t, part, true); c.drawPath(part, p) }
        }
    }

    private class Toggle(a: Activity, start: Boolean, private val onColor: Int, private val offColor: Int) : View(a) {
        var on = start; private set
        private var knob = if (start) 1f else 0f
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun flip() {
            on = !on
            ValueAnimator.ofFloat(knob, if (on) 1f else 0f).apply { duration = 300L; interpolator = PathInterpolator(0.2f, 1.7f, 0.4f, 1f); addUpdateListener { knob = it.animatedValue as Float; invalidate() }; start() }
        }
        override fun onDraw(c: Canvas) {
            val h = height.toFloat()
            p.color = if (on) onColor else offColor
            c.drawRoundRect(0f, 0f, width.toFloat(), h, h / 2f, h / 2f, p)
            p.color = android.graphics.Color.WHITE
            val r = h / 2f - h * 0.115f
            c.drawCircle(width - h / 2f - (width - h) * knob, h / 2f, r, p)   // مقفول يمين، شغّال شمال (زي الرسم)
        }
    }

    private class MiniBar(a: Activity, private val color: Int, private val track: Int) : View(a) {
        private var pct = 0f
        private var goal = -1
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun set(to: Int) {
            if (to == goal) return
            goal = to
            ValueAnimator.ofFloat(pct, to.toFloat()).apply { duration = 1200L; addUpdateListener { pct = it.animatedValue as Float; invalidate() }; start() }
        }
        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            p.color = track; c.drawRoundRect(0f, 0f, w, h, h / 2f, h / 2f, p)
            p.color = color; c.drawRoundRect(w - w * pct / 100f, 0f, w, h, h / 2f, h / 2f, p)
        }
    }
}
