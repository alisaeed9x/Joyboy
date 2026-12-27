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

    private val art = icon("🎞", "فتح الريموت", 24f) { open() }.apply { background = ui.box(th.surface, th.border, 14) }
    private val title = label(15f, th.text, true).apply { textDirection = View.TEXT_DIRECTION_FIRST_STRONG; setOnClickListener { open() } }
    private val source = label(11.5f, th.muted)
    private val badge = label(11f, th.text, true).apply { text = "📺 TV"; setPadding(dp(10), dp(3), dp(10), dp(3)); background = ui.box(th.surface, th.border, 12) }
    private val seek = MiniTrack(act, rail).apply { contentDescription = "التقديم" }
    private val timeL = label(11f, th.muted)
    private val timeR = label(11f, th.muted)
    private val vol = MiniTrack(act, rail, true).apply { contentDescription = "الصوت" }
    private val mute = icon("🔊", "كتم الصوت") {
        val v = level()
        if (v > 0) { lastVol = v; setLevel(0) } else setLevel(lastVol)
        TvMiniBar.kick()
    }
    private val play = icon("⏸", "تشغيل / إيقاف", 20f) { TvMiniBar.send("toggle") }.apply { background = ui.box(th.surface, th.border, 22) }
    private var dur = 0L
    private val prev = icon("⏮", "السابق") { TvMiniBar.send("prev") }
    private val next = icon("⏭", "التالي") { TvMiniBar.send("next") }

    private fun row() = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun cell(w: Int, h: Int = 40) = LinearLayout.LayoutParams(dp(w), dp(h))

    val view = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR
        setPadding(dp(12), dp(10), dp(12), dp(6)); elevation = dp(13).toFloat(); visibility = View.GONE
        background = ui.box(Glass.alpha(th.card, 0xEE), th.border, 22)
        isClickable = true   // اللمس ما يعدّيش للي تحت الكارت
        val names = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir; addView(title); addView(source) }
        val head = row().apply {
            layoutDirection = I18n.pageDir
            addView(art, cell(52, 52))
            addView(names, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10); marginEnd = dp(8) })
            addView(badge, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.TOP })
            addView(icon("✕", "إغلاق", 16f) { TvMiniBar.close(act) }, cell(34, 34))
        }
        val times = row().apply { addView(timeL, LinearLayout.LayoutParams(0, -2, 1f)); addView(timeR, LinearLayout.LayoutParams(-2, -2)) }
        val controls = row().apply {
            addView(mute, cell(36))
            addView(vol, LinearLayout.LayoutParams(0, dp(30), 1f))
            addView(prev, cell(40))
            addView(play, cell(44, 44))
            addView(next, cell(40))
            addView(icon("⛶", "تكبير") { if (kind == TvMiniBar.TV) TvMiniBar.send("fit") else open() }, cell(36))   // فيديو التلفزيون: يغيّر حجم الصورة هناك
        }
        addView(head); addView(seek, LinearLayout.LayoutParams(-1, dp(28))); addView(times); addView(controls)
    }

    init {
        seek.onPreview = { f -> timeL.text = PlayerLogic.clock((f * dur).toLong()) }
        seek.onCommit = { f -> if (dur > 0L) TvMiniBar.send("seekto", (f * dur).toLong()) }
        vol.onCommit = { f -> setLevel(Math.round(f * 100)) }
    }

    fun attach() {
        val root = act.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        if (view.parent == null) root.addView(view, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(10), 0, dp(10), dp(8)) })
    }

    fun bind(k: Int, name: String, pos: Long, d: Long, playing: Boolean) {
        dur = d; kind = k
        val music = k == TvMiniBar.MUSIC || k == TvMiniBar.TV_MUSIC
        badge.text = if (tvKind()) "📺 TV" else "📱 موبايل"
        val skip = if (k == TvMiniBar.YT) View.GONE else View.VISIBLE
        prev.visibility = skip; next.visibility = skip
        val t = name.ifBlank { "بدون عنوان" }
        if (title.text.toString() != t) { title.text = t; title.alpha = 0.2f; title.animate().alpha(1f).setDuration(200L).start() }
        val src = PlayTarget.nowSrc.orEmpty()
        source.text = when {
            music -> "🎵 موسيقى"
            k == TvMiniBar.YT -> "▶ يوتيوب"
            src.contains("youtu") -> "▶ يوتيوب"
            src.startsWith("content:") || src.startsWith("file:") || src.startsWith("/") -> "🎞 ملف من الموبايل"
            src.startsWith("http") -> "🌐 لينك"
            else -> "🎞 فيديو"
        }
        art.text = if (music) "🎵" else "🎞"
        play.text = if (playing) "⏸" else "▶"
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
        val bm = (rootTop + root.height - top - root.paddingBottom).coerceAtLeast(0) + dp(8)
        val side = if (DeviceUi.isTablet(act)) ((root.width - dp(460)) / 2).coerceAtLeast(dp(10)) else dp(10)
        if (lp.bottomMargin != bm || lp.leftMargin != side) { lp.bottomMargin = bm; lp.leftMargin = side; lp.rightMargin = side; view.layoutParams = lp }
    }

    private fun relayout() { MtFloat.barOf(act)?.requestLayout(); YtDock.current()?.reinset() }

    fun show(on: Boolean) {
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
