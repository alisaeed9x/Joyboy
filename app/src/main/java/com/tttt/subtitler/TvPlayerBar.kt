package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * (v477 م4) شريط تحكم المشغّل على التلفزيون بنمط MX/VLC: شريط تقدّم + صف أزرار بالريموت.
 * ظاهر بـ OK / فوق / تحت / Menu، بيختفي لوحده بعد 5 ثواني من آخر زرار، وBack بيقفله.
 * أي أمر بيتنفّذ عن طريق Actions (المشغّل نفسه) — الشريط مالوش منطق تشغيل خاص.
 */
class TvPlayerBar(private val act: Activity, private val ui: Ui, private val th: Theme, private val a: Actions) {
    interface Actions {
        fun pos(): Long; fun dur(): Long; fun playing(): Boolean
        fun toggle(); fun seekBy(ms: Long); fun seekTo(ms: Long)
        fun prev(); fun next()
        fun speedLabel(): String; fun cycleSpeed()
        fun fitLabel(): String; fun cycleFit()
        fun ccOn(): Boolean; fun toggleCc()
        fun subScale(d: Int); fun subShift(dMs: Long)
        fun hasAudio(): Boolean; fun audio(anchor: View)
        // (v517) الشريط المبسّط للتلفزيون
        fun slim(): Boolean
        fun trLabel(): String; fun trColor(): Int; fun translate(anchor: View)
        fun hasQuality(): Boolean; fun quality(anchor: View)
        fun subDialog(); fun more(anchor: View)
        fun subTracks(anchor: View)   // (v521) 🌐 اختيار مسار/لغة الترجمة (الأصلية اللي في الفيديو + لغة ترجمة البرنامج)
        fun scrubPos(): Long = -1L    // (v569) مكان التقديم المعلّق (لسه ما اتنفّذش) أو -1
        // (v640) شريط التلفزيون الذكي: كل زرار يظهر بس لما يكون ليه لازمة
        fun hasPrevNext(): Boolean = true            // ⏮ ⏭ بس لو الفيديو من مكتبة فيها حلقة قبل/بعد
        fun pickSpeed(anchor: View) { cycleSpeed() } // ⏩ قايمة السرعات بدوسة واحدة
        fun subsAvailable(): Boolean = true          // 💬 و🔤⏱ بس لو في ترجمة (برنامج / جوه الفيديو / نسخ محفوظة)
        fun subSourcesMulti(): Boolean = false       // 🌐 بس لو في أكتر من مصدر ترجمة
        fun subSources(anchor: View) { subTracks(anchor) }
        fun hasSentences(): Boolean = false          // 📝 بس لو في جمل مترجمة
        fun sentences() {}
        fun sleepLabel(): String = ""                // 😴 بس لو المؤقت شغّال
        fun sleepPick(anchor: View) {}
        /** (v2308) كروت التبويب (شاهد أيضاً · اشتراكاتك · أكمل · القناة) — بتتنده من خيط خلفي · null = فشل */
        fun tabRows(i: Int): List<PlayerRail.Row>? = emptyList()
        fun hasSubs(): Boolean = true          // (v2374) تبويب اشتراكاتك
        fun hasChannel(): Boolean = true       // (v2374) تبويب القناة (يوتيوب بس)
        fun qualityLabel(): String = "HD"      // (v2374) «480p» / «720p»
        fun subPage() { subDialog() }                // (v676) صفحة واحدة لكل أدوات الترجمة (مصادر · شكل وتوقيت · جمل · باتشات · إعدادات…)
        // (v693) خطوط الترجمة على شريط التقدّم: أخضر = مترجم · كهرماني = لسه هيتغيّر · أزرق = بيتنقّح (مجالات [بداية,نهاية] بالثواني)
        fun covSegs(): List<DoubleArray> = emptyList()
        fun pendSegs(): List<DoubleArray> = emptyList()
        fun refineSegs(): List<DoubleArray> = emptyList()
        fun sentSegs(): List<DoubleArray> = emptyList()   // (دمج v1081)
    }

    private val h = Handler(Looper.getMainLooper())
    val view = LinearLayout(act)
    var visible = false; private set
    var onVis: ((Boolean) -> Unit)? = null   // (v509) Player يظهر/يخفي العدّادات مع الشريط
    fun focusMain() { try { playB.requestFocus() } catch (_: Throwable) {} }
    /** (v569) الريموت يوصل لشريط التقدم (فوق من الأزرار) ويسحب عليه يمين/شمال */
    fun focusTrack() { try { track.requestFocus() } catch (_: Throwable) {} }
    fun onTrack(v: View?): Boolean = v === track
    private val hideRun = Runnable { hide() }
    // (v2308) صف الكروت تحت التبويبات
    private val tabViews = ArrayList<View>()
    private val cardRow = LinearLayout(act)
    private val cardScroll = HorizontalScrollView(act)
    private var openTab = -1
    private var loadGen = 0
    private var loading = false   // (v2345) الشريط مايستخباش والقايمة لسه بتتحمّل
    private val tickRun = object : Runnable { override fun run() { if (visible) { refresh(); h.postDelayed(this, 400L) } } }

    private val cur = TextView(act); private val total = TextView(act)
    private val track = SeekTrack(act, th.primary)
    private lateinit var playB: TextView; private lateinit var speedB: TextView; private lateinit var fitB: TextView
    private lateinit var ccB: TextView; private lateinit var audB: TextView
    private lateinit var trB: TextView; private lateinit var qB: TextView
    private lateinit var prevB: TextView; private lateinit var nextB: TextView   // (v640)
    private lateinit var aaB: TextView
    private lateinit var sleepB: TextView
    private val slim: Boolean = try { a.slim() } catch (_: Throwable) { false }
    /** (v1537) مفهوم التصميم الجديد على الموبايل: شريط بسيط — ⏮ ▶ ⏭ بس مع شريط التقدّم؛ باقي الأدوات من صفحة الترجمة وقوائم المشغّل */
    private val concept: Boolean = try { MtGlass.on() && !DeviceUi.isTv(act) } catch (_: Throwable) { false }

    private fun btn(label: String, onClick: (View) -> Unit): TextView = IconTextView(act).apply {   // (v527) IconTextView: ⏸ ▶ ⏮ ⏭ بتترسم أيقونة (خطين متوازيين) بدل رمز الخط اللي على TCL كان بيطلع شكل «i»
        text = label; textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
        setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10))
        background = TvBlur.frostDrawable(12f, resources.displayMetrics.density)
        isFocusable = true; isClickable = true
        id = View.generateViewId(); nextFocusUpId = id; nextFocusDownId = id
        setOnClickListener { poke(); onClick(it); refresh() }
    }

    init {
        view.apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; visibility = View.GONE
            setPadding(ui.dp(28), ui.dp(40), ui.dp(28), ui.dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xEE000000.toInt(), 0x00000000))
        }
        for (t in listOf(cur, total)) t.apply { textSize = 15f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; text = "0:00" }
        val tr = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        tr.addView(cur, LinearLayout.LayoutParams(ui.dp(64), -2))
        tr.addView(track, LinearLayout.LayoutParams(0, ui.dp(36), 1f))   // (v693) أطول شوية عشان خطوط الترجمة
        tr.addView(total, LinearLayout.LayoutParams(ui.dp(64), -2).apply { marginStart = ui.dp(8) })
        track.id = View.generateViewId(); track.nextFocusUpId = track.id
        track.onKey = { dir, rep -> a.seekBy(dir * (if (rep > 12) 60_000L else if (rep > 4) 30_000L else 10_000L)); poke(); refresh() }
        view.addView(tr, LinearLayout.LayoutParams(-1, -2))

        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        fun add(b: View) { row.addView(b, LinearLayout.LayoutParams(-2, -2).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) }) }
        if (slim) {
            // (v640) تلفزيون: ⏮ ▶ ⏭ · ⏩ سرعة (قايمة) · ⬛ حجم الشاشة · ترجم (بنسبتها) · 💬 · 🌐 مصادر الترجمة · 🔤⏱ شكل/ذكاء · 📝 · HD · 🔊 · 😴 (لو شغّال) · ⋯
            // كل زرار بيظهر/بيختفي في refresh() حسب حالة الفيديو (ترجمة؟ مسارات؟ نسخ؟) — الباقي كله في ⋯
            // (v2304) ترتيب الرسم المعتمد: ⋯ · الحجم · السرعة · الجودة — ⏮ ▶ ⏭ — الترجمة · ترجم
            fun gap() { row.addView(View(act), LinearLayout.LayoutParams(ui.dp(28), 1)) }
            add(btn("⋯") { v -> a.more(v) })
            fitB = btn("⛶") { a.cycleFit() }; add(fitB)
            speedB = btn("1x") { a.cycleSpeed() }; add(speedB)
            qB = btn("HD") { v -> a.quality(v) }; add(qB)
            gap()
            prevB = btn("⏮") { a.prev() }; add(prevB)
            playB = btn("⏸") { a.toggle() }; add(playB)
            nextB = btn("⏭") { a.next() }; add(nextB)
            gap()
            aaB = btn("Aa الترجمة") { a.subDialog() }; add(aaB)
            trB = btn("▶ ترجم") { v -> a.translate(v) }; add(trB)
            for (x in listOf(speedB, fitB)) { x.textSize = 13f; x.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6)) }
            // مش على الشريط (بقوا في ⋯) — بيتعملوا بس عشان refresh
            ccB = btn("💬") { a.toggleCc() }; audB = btn("🔊") { v -> a.audio(v) }; sleepB = btn("😴") { v -> a.sleepPick(v) }
        } else {
        add(btn("⏮") { a.prev() })
        add(btn("⏪ 10") { a.seekBy(-10_000L) })
        playB = btn("⏸") { a.toggle() }; add(playB)
        add(btn("10 ⏩") { a.seekBy(10_000L) })
        add(btn("⏭") { a.next() })
        speedB = btn("⏩ 1x") { a.cycleSpeed() }; add(speedB)
        fitB = btn("⬛") { a.cycleFit() }; add(fitB)
        ccB = btn("💬") { a.toggleCc() }; add(ccB)
        add(btn("🌐") { v -> a.subTracks(v) })
        add(btn("🔤 ⏱") { a.subDialog() })
        audB = btn("🔊") { v -> a.audio(v) }; add(audB)
        val sleepMins = intArrayOf(0, 15, 30, 60)
        val sleepPos = intArrayOf(0)
        add(btn("😴") { v ->
            sleepPos[0] = (sleepPos[0] + 1) % sleepMins.size
            val mins = sleepMins[sleepPos[0]]
            TvLink.setSleep(mins)
            (v as TextView).text = if (mins == 0) "😴" else "😴 $mins"
        })
        }
        val hs = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; isFillViewport = true; addView(row, FrameLayout.LayoutParams(-1, -2)) }
        view.addView(hs, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        if (concept && !slim) conceptTrim(row)   // (v1537)
        if (slim) {
            val tabs = LinearLayout(act).apply { gravity = Gravity.CENTER; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            var first: View? = null
            for ((i, t) in listOf("👀 شاهد أيضاً", "📺 اشتراكاتك", "▶ أكمل المشاهدة", "🎬 فيديوهات القناة").withIndex()) {
                val tb = btn(t) { openCards(i) }.apply { textSize = 13f; nextFocusUpId = playB.id }
                if (first == null) first = tb
                tabViews.add(tb)
                tabs.addView(tb, LinearLayout.LayoutParams(-2, -2).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
            }
            for (k in 0 until row.childCount) row.getChildAt(k).nextFocusDownId = first!!.id
            view.addView(tabs, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
            cardRow.layoutDirection = com.tttt.subtitler.I18n.pageDir
            cardScroll.isHorizontalScrollBarEnabled = false; cardScroll.visibility = View.GONE
            cardScroll.addView(cardRow, FrameLayout.LayoutParams(-2, -2))
            view.addView(cardScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        }
    }

    /** (v1537) المفهوم: نخلي ⏮ ▶ ⏭ بس في الشريط السفلي (بقية الأزرار بتفضل موجودة في صفحة الترجمة وقوائم المشغّل) */
    private fun conceptTrim(row: LinearLayout) {
        try {
            for (i in 0 until row.childCount) { val v = row.getChildAt(i); v.visibility = if (i == 0 || i == 2 || i == 4) View.VISIBLE else View.GONE }
        } catch (_: Throwable) {}
    }

    private fun note(t: String) {
        cardRow.removeAllViews()
        cardRow.addView(TextView(act).apply { text = t; textSize = 14f; setTextColor(Color.WHITE); setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12)) })
    }

    private fun openCards(i: Int) {
        openTab = i; val gen = ++loadGen; loading = true
        h.postDelayed({ if (gen == loadGen && loading) { loading = false; loadGen++; note("⚠ التحميل طوّل — دوس على التبويب تاني"); poke() } }, 35_000L)
        note("⏳ بحمّل…"); cardScroll.visibility = View.VISIBLE; poke()
        Thread {
            val rows = try { a.tabRows(i) } catch (e: Throwable) { LogStore.err("TvPlayerBar:cards", e); null }
            h.post {
                if (gen != loadGen || !visible || act.isFinishing) return@post
                loading = false
                val list = rows.orEmpty().filter { !it.header }
                if (list.isEmpty()) note(if (rows == null) "⚠ ما قدرتش أجيب القايمة — جرّب تاني" else when (i) {
                    1 -> "مفيش اشتراكات على التلفزيون — وصّل الموبايل بيه عشان تتنقل"
                    3 -> "مفيش فيديوهات للقناة (بتشتغل مع يوتيوب بس)"
                    else -> "مفيش حاجة تتعرض هنا"
                })
                else {
                    cardRow.removeAllViews()
                    for (r in list.take(30)) addCard(r)
                    // التركيز ينزل للكروت لو لسه على التبويب اللي فتحها
                    if (tabViews.getOrNull(i)?.isFocused == true) cardRow.getChildAt(0)?.requestFocus()
                }
                poke()
            }
        }.apply { isDaemon = true }.start()
    }

    private fun addCard(r: PlayerRail.Row) {
        val w = ui.dp(160); val ih = ui.dp(90)
        val img = android.widget.ImageView(act).apply { scaleType = android.widget.ImageView.ScaleType.CENTER_CROP; setBackgroundColor(0x33FFFFFF) }
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; isFocusable = true; isClickable = true
            setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
            setOnFocusChangeListener { v, f -> v.setBackgroundColor(if (f) 0x66FFFFFF else 0) }
            setOnClickListener { hide(); r.onPick() }
        }
        card.addView(img, LinearLayout.LayoutParams(w, ih))
        card.addView(TextView(act).apply { text = r.title; textSize = 13f; setTextColor(Color.WHITE); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(w, -2))
        cardRow.addView(card, LinearLayout.LayoutParams(-2, -2).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) })
        fun showImg(src: Any) { try { com.bumptech.glide.Glide.with(act).load(src).override(w, ih).centerCrop().into(img) } catch (_: Throwable) {} }
        if (r.thumb.isNotBlank()) showImg(r.thumb)
        else if (r.localUri.isNotBlank()) Thread {
            val p = PlayerRail.LocalThumb.get(act, r.localUri, r.durMs)
            if (p.isNotBlank()) h.post { if (!act.isFinishing && !act.isDestroyed) showImg(java.io.File(p)) }
        }.apply { isDaemon = true }.start()
    }

    /** رجوع: لو الكروت مفتوحة اقفلها وارجع للتبويب */
    fun closeCards(): Boolean {
        if (cardScroll.visibility != View.VISIBLE) return false
        loadGen++; loading = false; cardScroll.visibility = View.GONE; cardRow.removeAllViews()
        tabViews.getOrNull(openTab)?.requestFocus(); poke()
        return true
    }

    private fun inCards(): Boolean = cardScroll.visibility == View.VISIBLE && cardRow.findFocus() != null

    /** (v2308) فوق بالريموت من تحت الأزرار: الكروت ← التبويب ← الأزرار · false = مش تحت الأزرار */
    fun moveUp(): Boolean {
        if (inCards()) { tabViews.getOrNull(openTab)?.requestFocus(); return true }
        if (tabViews.any { it.isFocused }) { focusMain(); return true }
        return false
    }

    /** تحت بالريموت: الشريط ← الأزرار ← التبويبات ← الكروت */
    fun moveDown() {
        if (track.isFocused) { focusMain(); return }
        if (inCards()) return
        val t = tabViews.indexOfFirst { it.isFocused }
        if (t < 0) { tabViews.firstOrNull()?.requestFocus(); return }
        if (cardScroll.visibility == View.VISIBLE) cardRow.getChildAt(0)?.let { if (it.isFocusable) it.requestFocus() }
    }

    fun poke() { h.removeCallbacks(hideRun); if (visible && !loading) h.postDelayed(hideRun, 5000L) }

    fun show() {
        if (visible) { poke(); return }
        visible = true; view.visibility = View.VISIBLE; refresh()
        h.removeCallbacks(tickRun); h.postDelayed(tickRun, 400L); poke()
        playB.requestFocus()
        onVis?.invoke(true)
    }

    fun hide() {
        visible = false; h.removeCallbacks(hideRun); h.removeCallbacks(tickRun)
        loadGen++; loading = false; cardScroll.visibility = View.GONE; cardRow.removeAllViews()
        view.clearFocus(); view.visibility = View.GONE
        onVis?.invoke(false)
    }

    fun refresh() {
        try {
            val d = a.dur(); val sp = a.scrubPos(); val p = if (sp >= 0) sp else a.pos()
            cur.text = PlayerLogic.clock(p); total.text = if (d > 0) PlayerLogic.clock(d) else "--:--"
            track.frac = if (d > 0) (p.toFloat() / d).coerceIn(0f, 1f) else 0f
            track.durSec = d / 1000.0; track.cov = a.covSegs(); track.pend = a.pendSegs(); track.refine = a.refineSegs(); track.sent = a.sentSegs()   // (v693) · (دمج v1081)
            track.invalidate()
            playB.text = if (a.playing()) "⏸" else "▶"
            if (slim) {
                trB.text = a.trLabel(); trB.background = GradientDrawable().apply { setColor(a.trColor()); cornerRadius = ui.dp(12).toFloat() }
                speedB.text = "⏩ " + a.speedLabel()
                fitB.text = "⛶ " + a.fitLabel()
                fun vis(v: View, on: Boolean) { val n = if (on) View.VISIBLE else View.GONE; if (v.visibility != n) v.visibility = n }
                val pn = a.hasPrevNext(); vis(prevB, pn); vis(nextB, pn)
                val subs = a.subsAvailable(); vis(ccB, subs); vis(aaB, subs || a.hasSentences())
                vis(qB, a.hasQuality())
                qB.text = a.qualityLabel()
                tabViews.getOrNull(1)?.let { vis(it, a.hasSubs()) }
                tabViews.getOrNull(3)?.let { vis(it, a.hasChannel()) }
                val sl = a.sleepLabel(); vis(sleepB, sl.isNotEmpty()); if (sl.isNotEmpty()) sleepB.text = sl
                // لو الزرار اللي عليه التركيز اختفى → التركيز يرجع لـ ▶
                try { val f = view.findFocus(); if (f != null && !f.isShown) playB.requestFocus() } catch (_: Throwable) {}
            } else { speedB.text = "⏩ " + a.speedLabel(); fitB.text = "⬛ " + a.fitLabel() }
            ccB.alpha = if (a.ccOn()) 1f else 0.4f
            audB.visibility = if (a.hasAudio()) View.VISIBLE else View.GONE
            if (concept && !slim) try { val row = audB.parent as? LinearLayout; if (row != null) conceptTrim(row) } catch (_: Throwable) {}   // (v1537)
        } catch (_: Throwable) {}
    }

    /** شريط التقدّم: يمين/شمال وهو متركّز = تقديم/تأخير (والضغط المستمر بيزوّد الخطوة) */
    private class SeekTrack(ctx: Context, private val accent: Int) : View(ctx) {
        var frac = 0f
        var onKey: ((Int, Int) -> Unit)? = null
        /** (v693) مدة الفيديو + مجالات الترجمة (ثواني): أخضر = مترجم · كهرماني = لسه هيتغيّر · أزرق = بيتنقّح */
        var durSec = 0.0
        var cov: List<DoubleArray> = emptyList()
        var pend: List<DoubleArray> = emptyList()
        var refine: List<DoubleArray> = emptyList()
        var sent: List<DoubleArray> = emptyList()   // (دمج v1081) أزرق فاتح = اتبعت ولسه ما رجعش
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private fun strip(c: Canvas, w: Float, y: Float, hh: Float, segs: List<DoubleArray>, color: Int, trackColor: Int?) {
            val rad = hh / 2f
            if (trackColor != null) { p.color = trackColor; c.drawRoundRect(RectF(0f, y, w, y + hh), rad, rad, p) }
            if (durSec <= 0.0) return
            val dimC = (color and 0x00FFFFFF) or 0x66000000   // (v1139) لسه ما اتبعتش: شفاف
            for (s in segs) {
                p.color = if (s.size > 2 && s[2] < 0.5) dimC else color
                val a = (w * (s[0] / durSec)).toFloat().coerceIn(0f, w)
                val b = (w * (s[1] / durSec)).toFloat().coerceIn(0f, w)
                c.drawRoundRect(RectF(a, y, maxOf(b, a + 2f).coerceAtMost(w), y + hh), rad, rad, p)
            }
        }
        init { isFocusable = true; isClickable = true }
        override fun onKeyDown(k: Int, e: KeyEvent): Boolean {
            if (k == KeyEvent.KEYCODE_DPAD_LEFT) { onKey?.invoke(-1, e.repeatCount); return true }
            if (k == KeyEvent.KEYCODE_DPAD_RIGHT) { onKey?.invoke(1, e.repeatCount); return true }
            return super.onKeyDown(k, e)
        }
        override fun onDraw(c: Canvas) {
            val d = resources.displayMetrics.density
            val th = (if (isFocused) 10f else 6f) * d; val cy = height / 2f; val w = width.toFloat()
            p.color = 0x55FFFFFF; c.drawRoundRect(RectF(0f, cy - th / 2, w, cy + th / 2), th / 2, th / 2, p)
            p.color = accent; c.drawRoundRect(RectF(0f, cy - th / 2, w * frac, cy + th / 2), th / 2, th / 2, p)
            if (durSec > 0.0) {   // (v693) علامات الترجمة: تحت الخط أخضر = مترجم، وفوقه كهرماني/أزرق = لسه هيتغيّر / بيتنقّح
                strip(c, w, cy + th / 2 + 3f * d, 4f * d, cov, 0xFF22C55E.toInt(), 0x33FFFFFF)
                if (pend.isNotEmpty()) strip(c, w, cy - th / 2 - 7f * d, 3f * d, pend, 0xFFF59E0B.toInt(), null)
                if (refine.isNotEmpty()) strip(c, w, cy - th / 2 - 7f * d, 3f * d, refine, JT.CHAMP.toInt(), null)
                if (sent.isNotEmpty()) strip(c, w, cy - th / 2 - 11f * d, 3f * d, sent, JT.CHAMP.toInt(), null)   // (دمج v1081)
            }
            if (isFocused) { p.color = Color.WHITE; c.drawCircle((w * frac).coerceIn(th, w - th), cy, 9f * d, p) }
        }
    }
}
