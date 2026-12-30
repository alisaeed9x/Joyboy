package com.tttt.subtitler

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** (v2260) شكل المشغّل المصغّر: كارت زجاجي. الدوسة على الأيقونة أو العنوان بس = الريموت؛ باقي الكارت ما بيفتحش حاجة. */
class TvMiniCard(private val act: Activity) {
    private val th = Themes.current()
    private val ui = Ui(act, th)
    fun dp(v: Int) = ui.dp(v)
    var shown = false
        private set
    private val rail = th.muted and 0x00FFFFFF or 0x55000000
    private var lastVol = 30
    private var kind = TvMiniBar.TV
    private val am = act.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    private fun tvKind() = kind == TvMiniBar.TV || kind == TvMiniBar.TV_MUSIC
    private fun level(): Int = if (tvKind()) RemoteClient.tvVol else am.getStreamVolume(3) * 100 / am.getStreamMaxVolume(3).coerceAtLeast(1)
    private fun setLevel(p: Int) { if (tvKind()) RemoteClient.setVolume(p) else am.setStreamVolume(3, Math.round(p * am.getStreamMaxVolume(3) / 100f), 0) }

    private fun label(size: Float, color: Int, bold: Boolean = false) = ui.text("", size, color, bold).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
    private fun icon(sym: String, desc: String, size: Float = 18f, f: () -> Unit) = IconTextView(act).apply {
        text = sym; textSize = size; gravity = Gravity.CENTER; includeFontPadding = false; setTextColor(th.text)
        contentDescription = desc; isFocusable = true; Glass.pressable(this); setOnClickListener { f() }
    }
    private fun open() {
        try {
            when (kind) {
                TvMiniBar.MUSIC -> act.startActivity(android.content.Intent(act, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("fullmusic", true))
                TvMiniBar.YT -> YtDock.current()?.openFull()
                else -> ControllerPad.show(act)
            }
        } catch (e: Throwable) { LogStore.err("TvMiniCard:open", e) }
    }

    private val title = label(13.5f, th.text, true).apply { textDirection = View.TEXT_DIRECTION_FIRST_STRONG; setOnClickListener { open() } }
    private val badge = label(10f, th.text, true).apply { text = "📺 TV"; setPadding(dp(8), dp(1), dp(8), dp(1)); background = ui.box(th.surface, th.border, 12) }
    private val seek = MiniTrack(act, rail).apply { contentDescription = "التقديم" }
    private val timeL = label(11f, th.muted)
    private val timeR = label(11f, th.muted)
    private val vol = MiniTrack(act, rail, true).apply { contentDescription = "الصوت" }
    // (v2333) 🔊 بيظهر شريط الصوت مكان شريط التقدّم
    private val mute: IconTextView = icon("🔊", "الصوت") { toggleVol() }
    private fun toggleVol() {
        val on = vol.visibility != View.VISIBLE
        vol.visibility = if (on) View.VISIBLE else View.GONE
        line.visibility = if (on) View.GONE else View.VISIBLE
    }
    // (v2309) ⋯ أوامر التلفزيون من المشغّل المصغّر
    private val menuB = icon("⋯", "تحكم في التلفزيون") { tvMenu() }

    private val play = icon("⏸", "تشغيل / إيقاف", 20f) { TvMiniBar.send("toggle") }.apply { background = ui.box(th.surface, th.border, 22) }
    private var dur = 0L
    private val prev = icon("⏮", "السابق") { TvMiniBar.send("prev") }
    private val next = icon("⏭", "التالي") { TvMiniBar.send("next") }

    private fun row() = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun cell(w: Int, h: Int = 40) = LinearLayout.LayoutParams(dp(w), dp(h))

    // (v2333) الشكل الموحّد: التحكم شمال، الصورة/الأسطوانة يمين، ✕ و❯ دايرتين على الركنين
    private fun circle(sym: String, desc: String, f: () -> Unit) = icon(sym, desc, 17f, f).apply { background = ui.box(th.card, th.primary, 20, 2); elevation = dp(16).toFloat() }
    private val minBtn = circle("❯", "تصغير لدايرة") { minimize() }
    private val closeBtn = circle("✕", "إغلاق") { closeAnim() }
    private val dlBtn = icon("⬇", "تحميل", 17f) { YtDock.current()?.download() }
    private val tex = android.view.TextureView(act)
    private val disc = TextView(act).apply {
        text = "♪"; textSize = 26f; gravity = Gravity.CENTER; setTextColor(th.text)
        background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0xFF15171C.toInt()); setStroke(dp(9), 0xFF2B2F39.toInt()) }
    }
    private val spin = android.animation.ObjectAnimator.ofFloat(disc, "rotation", 0f, 360f).apply { duration = 4000L; repeatCount = android.animation.ValueAnimator.INFINITE; interpolator = android.view.animation.LinearInterpolator() }
    private val media = FrameLayout(act).apply {
        contentDescription = "تكبير"; isFocusable = true
        background = ui.box(th.surface, th.border, 12); clipToOutline = true
        addView(tex, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        addView(disc, FrameLayout.LayoutParams(dp(78), dp(78), Gravity.CENTER))
        setOnClickListener { expandAnim() }
    }
    private val line = row().apply {
        addView(timeL, LinearLayout.LayoutParams(-2, -2))
        addView(seek, LinearLayout.LayoutParams(0, dp(28), 1f))
        addView(timeR, LinearLayout.LayoutParams(-2, -2))
    }

    val view = FrameLayout(act).apply {
        layoutDirection = View.LAYOUT_DIRECTION_LTR; visibility = View.GONE
        val head = row().apply {
            layoutDirection = I18n.pageDir; setPadding(dp(14), 0, dp(4), 0)
            addView(title, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
            addView(badge, LinearLayout.LayoutParams(-2, -2))
            addView(menuB, cell(30, 30))
        }
        val controls = row().apply {
            for (b in listOf(mute, prev, play, next, dlBtn, icon("⛶", "تكبير") { if (kind == TvMiniBar.TV) TvMiniBar.send("fit") else expandAnim() }))
                addView(b, LinearLayout.LayoutParams(0, dp(36), 1f))
        }
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
            addView(head, LinearLayout.LayoutParams(-1, dp(32)))
            addView(line, LinearLayout.LayoutParams(-1, dp(30)))
            addView(vol, LinearLayout.LayoutParams(-1, dp(30)))
            addView(controls, LinearLayout.LayoutParams(-1, -2))
        }
        vol.visibility = View.GONE
        val card = row().apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(dp(8), dp(6), dp(8), dp(6)); elevation = dp(13).toFloat()
            background = ui.box(Glass.alpha(th.card, 0xEE), th.border, 18)
            isClickable = true   // اللمس ما يعدّيش للي تحت الكارت
            addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8) })
            addView(media, LinearLayout.LayoutParams(dp(128), dp(100)))
        }
        addView(card, FrameLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        addView(minBtn, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.LEFT))
        addView(closeBtn, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP or Gravity.RIGHT))
    }

    private val ease = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    private fun minimize() {
        view.pivotX = view.width.toFloat(); view.pivotY = view.height.toFloat()
        view.animate().scaleX(0.16f).scaleY(0.16f).alpha(0f).setDuration(320L).setInterpolator(ease)
            .withEndAction { Cfg.put("mini_min", "true"); TvMiniBar.kick() }.start()
    }
    private fun closeAnim() {
        view.animate().translationY(dp(60).toFloat()).scaleX(0.9f).scaleY(0.9f).alpha(0f).setDuration(260L).setInterpolator(ease)
            .withEndAction { TvMiniBar.close(act) }.start()
    }
    private fun expandAnim() {
        view.pivotX = view.width.toFloat(); view.pivotY = view.height.toFloat()
        view.animate().scaleX(1.12f).scaleY(1.12f).translationY(-dp(40).toFloat()).alpha(0f).setDuration(220L).setInterpolator(ease)
            .withEndAction { open(); view.postDelayed({ view.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f).setDuration(200L).start() }, 400L) }.start()
    }
    /** صورة يوتيوب لو موجودة، وإلا أسطوانة بتلف وقت التشغيل */
    private fun paintMedia(k: Int, playing: Boolean) {
        val d = if (k == TvMiniBar.YT) YtDock.current() else null
        dlBtn.visibility = if (d != null) View.VISIBLE else View.GONE
        tex.visibility = if (d != null) View.VISIBLE else View.GONE
        disc.visibility = if (d != null) View.GONE else View.VISIBLE
        disc.text = if (k == TvMiniBar.TV) "📺" else "♪"
        if (d != null) {
            d.lend(tex)
            val lp = tex.layoutParams as FrameLayout.LayoutParams
            val r = d.ratio(); val w = minOf(dp(128), (dp(100) * r).toInt()); val h = (w / r).toInt()
            if (lp.width != w || lp.height != h) { lp.width = w; lp.height = h; tex.layoutParams = lp }
        }
        if (d == null && playing && k != TvMiniBar.TV) { if (spin.isPaused) spin.resume() else if (!spin.isStarted) spin.start() }
        else if (spin.isStarted) spin.pause()
    }

    // (v2279) الدايرة المصغّرة: سحب لأي حافة، دوسة تكبّر، وسحبها على ✕ الحمرا يقفل التشغيل
    private var trash: DragTrash? = null
    private var dragging = false
    private val bubble = IconTextView(act).apply {
        textSize = 22f; gravity = Gravity.CENTER; includeFontPadding = false; setTextColor(th.text)
        contentDescription = "المشغّل المصغّر"; elevation = dp(14).toFloat(); visibility = View.GONE
        background = ui.box(Glass.alpha(th.card, 0xF4), th.primary, 28, 2)
        var x0 = 0f; var y0 = 0f; var tx = 0f; var ty = 0f
        val slop = dp(8)
        setOnTouchListener { v, e ->
            val root = v.parent as? ViewGroup
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; tx = v.translationX; ty = v.translationY; dragging = false; root?.requestDisallowInterceptTouchEvent(true) }
                android.view.MotionEvent.ACTION_MOVE -> if (root != null) {
                    if (!dragging && Math.abs(e.rawX - x0) + Math.abs(e.rawY - y0) > slop) { dragging = true; trash?.show() }
                    if (dragging) {
                        v.translationX = (tx + e.rawX - x0).coerceIn(0f, (root.width - v.width).coerceAtLeast(0).toFloat())
                        v.translationY = (ty + e.rawY - y0).coerceIn(0f, (root.height - v.height).coerceAtLeast(0).toFloat())
                        trash?.update(v)
                    }
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        val hit = e.actionMasked == android.view.MotionEvent.ACTION_UP && trash?.near(v) == true
                        trash?.hide(); dragging = false
                        if (hit) TvMiniBar.close(act) else if (root != null) {
                            Cfg.put("mini_right", (v.translationX + v.width / 2f > root.width / 2f).toString())
                            Cfg.put("mini_fy", (v.translationY / (root.height - v.height).coerceAtLeast(1)).coerceIn(0f, 1f).toString())
                            placeBubble(true)
                        }
                    } else if (e.actionMasked == android.view.MotionEvent.ACTION_UP) { Cfg.put("mini_min", "false"); TvMiniBar.kick() }
                }
            }
            true
        }
    }

    private fun placeBubble(animate: Boolean = false) {
        val root = bubble.parent as? ViewGroup ?: return
        if (dragging || root.width <= 0) return
        val right = Cfg.bool("mini_right", true)
        val x = (if (right) root.width - dp(56) - dp(4) else dp(4)).toFloat()
        val y = Cfg.flt("mini_fy", 0.5f) * (root.height - dp(56)).coerceAtLeast(0)
        minBtn.text = if (right) "❯" else "❮"
        if (animate) bubble.animate().translationX(x).translationY(y).setDuration(180L).start()
        else { bubble.translationX = x; bubble.translationY = y }
    }

    init {
        seek.onPreview = { f -> timeL.text = PlayerLogic.clock((f * dur).toLong()) }
        seek.onCommit = { f -> if (dur > 0L) TvMiniBar.send("seekto", (f * dur).toLong()) }
        vol.onCommit = { f -> setLevel(Math.round(f * 100)) }
    }

    fun attach() {
        val root = act.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        if (view.parent == null) root.addView(view, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(10), 0, dp(10), dp(8)) })
        if (bubble.parent == null) {
            root.addView(bubble, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.TOP or Gravity.LEFT))
            trash = DragTrash(act, root, ui, true)
        }
    }

    private fun tvMenu() {
        val music = kind == TvMiniBar.TV_MUSIC
        val items: List<Triple<String, String, Long>> = if (music) listOf(
            Triple("⏪ ارجع 10 ثواني", "seek", -10_000L), Triple("⏩ قدّم 10 ثواني", "seek", 10_000L),
            Triple("🔁 التكرار", "mode", 0L), Triple("🔀 العشوائي", "shuffle", 0L)
        ) else listOf(
            Triple("▶ ابدأ الترجمة", "tr_cont", 0L), Triple("💬 إظهار / إخفاء الترجمة", "cc", 0L),
            Triple("أ+ كبّر الترجمة", "scale", 1L), Triple("أ− صغّر الترجمة", "scale", -1L),
            Triple("⏱ الترجمة أبدر", "shift", -500L), Triple("⏱ الترجمة أخّر", "shift", 500L),
            Triple("⏪ ارجع 10 ثواني", "seek", -10_000L), Triple("⏩ قدّم 10 ثواني", "seek", 10_000L),
            Triple("⏩ السرعة", "speed", 0L), Triple("⛶ حجم الصورة", "fit", 0L)
        )
        GAlert(act).setTitle("📺 تحكم في التلفزيون").setItems(items.map { it.first }.toTypedArray(), android.content.DialogInterface.OnClickListener { _, i ->
            val (_, a, v) = items[i]
            Thread { try { if (music) RemoteClient.music(a, v) else RemoteClient.player(a, v) } catch (e: Throwable) { LogStore.err("TvMiniCard:menu", e) } }.start()
        }).show()
    }

    fun bind(k: Int, name: String, pos: Long, d: Long, playing: Boolean) {
        menuB.visibility = if (k == TvMiniBar.TV || k == TvMiniBar.TV_MUSIC) View.VISIBLE else View.GONE
        dur = d; kind = k
        val music = k == TvMiniBar.MUSIC || k == TvMiniBar.TV_MUSIC
        badge.text = if (tvKind()) "📺 TV" else "📱 موبايل"
        val skip = if (k == TvMiniBar.YT) View.GONE else View.VISIBLE
        prev.visibility = skip; next.visibility = skip
        val t = name.ifBlank { "بدون عنوان" }
        if (title.text.toString() != t) { title.text = t; title.alpha = 0.2f; title.animate().alpha(1f).setDuration(200L).start() }
        bubble.text = if (music) "🎵" else "🎞"
        play.text = if (playing) "⏸" else "▶"
        paintMedia(k, playing)
        seek.isEnabled = d > 0L
        if (!seek.dragging) { seek.frac = if (d > 0L) pos.toFloat() / d else 0f; timeL.text = PlayerLogic.clock(pos) }
        timeR.text = if (d > 0L) PlayerLogic.clock(d) else "--:--"
        val v = level()
        vol.isEnabled = v >= 0; mute.isEnabled = v >= 0
        if (!vol.dragging) vol.frac = v.coerceAtLeast(0) / 100f
        mute.text = if (v == 0) "🔇" else "🔊"
    }

    /** يقعد فوق أعلى شريط ظاهر في النص التحتاني: الشريط الرئيسي · فيديوهات/موسيقى · أدوات المتصفح · يوتيوب */
    fun place() {
        val root = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        val lp = view.layoutParams as? FrameLayout.LayoutParams ?: return
        if (root.height <= 0) return
        val at = IntArray(2); root.getLocationOnScreen(at)
        val rootTop = at[1]
        var top = rootTop + root.height
        fun check(v: View) {
            if (v === view || !v.isShown || v.height <= 0) return
            v.getLocationOnScreen(at)
            if (at[1] > rootTop + root.height / 2 && at[1] < top) top = at[1]
        }
        fun walk(v: View) {
            val tag = v.tag
            if (tag == "tvfab_nav" || tag == "joy_yt_rail" || tag == TvMiniBar.BAR_TAG) check(v)
            if (v is ViewGroup && v !is android.widget.AbsListView) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        MtFloat.barOf(act)?.let { check(it) }
        if (act is com.jhaiian.clint.browser.MainActivity) {   // (v2279) خانة اللينك لو تحت: المصغّر يقعد فوقها
            val addr = com.jhaiian.clint.app.JoyHost.addrBarTop
            if (addr > 0 && addr < top) top = addr
        }
        val bm = (rootTop + root.height - top - root.paddingBottom).coerceAtLeast(0) + dp(8)
        val side = if (DeviceUi.isTablet(act)) ((root.width - dp(460)) / 2).coerceAtLeast(dp(10)) else dp(10)
        if (lp.bottomMargin != bm || lp.leftMargin != side) { lp.bottomMargin = bm; lp.leftMargin = side; lp.rightMargin = side; view.layoutParams = lp }
    }

    private fun relayout() { MtFloat.barOf(act)?.requestLayout(); YtDock.current()?.reinset() }

    fun show(on: Boolean) {
        if (on && Cfg.bool("mini_min", false)) {
            if (shown) { shown = false; view.animate().cancel(); view.visibility = View.GONE; relayout() }
            if (bubble.visibility != View.VISIBLE) { bubble.visibility = View.VISIBLE; bubble.bringToFront() }
            placeBubble()
            return
        }
        bubble.visibility = View.GONE
        placeBubble()
        if (on == shown) return
        shown = on
        view.animate().cancel()
        if (on) {
            view.visibility = View.VISIBLE; view.alpha = 0f; view.translationY = dp(18).toFloat(); view.scaleX = 0.96f; view.scaleY = 0.96f
            view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(400L).setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f)).withEndAction { relayout() }.start()
        } else {
            view.animate().alpha(0f).translationY(dp(14).toFloat()).scaleX(0.97f).scaleY(0.97f).setDuration(250L).setInterpolator(PathInterpolator(0.4f, 0f, 1f, 1f))
                .withEndAction { view.visibility = View.GONE; relayout() }.start()
        }
    }
}
