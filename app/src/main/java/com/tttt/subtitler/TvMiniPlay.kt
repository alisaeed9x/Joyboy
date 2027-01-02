package com.tttt.subtitler

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference

/**
 * (v2377) شريط «أغنية شغالة» على التلفزيون — سطر واحد فوق اللانشر.
 *
 * طلب علي (1/1): بدل كارت كبير، سطر واحد بيقول إيه اللي شغال، وضغطة مطوّلة على OK بتفتح
 * أربع أزرار (السابق · تشغيل/إيقاف · التالي · المشغّل الكامل) + الوقف الحقيقي.
 *
 * ليه في جذر TvActivity مش جوه السكِن: كل سكِن بيرسم صفحته بنفسه، فأي عنصر جوه الصفحة بيتغيّر
 * مكانه أو يختفي مع السكِن. الشريط هنا فوق السكِن كله، واللانشر بيسيب مساحة تحته عشان ما يغطّيش آخر صف.
 *
 * مصدر الحقيقة هو MusicEngine (نفس محرّك الموبايل) — سواء الأغنية محلية على التلفزيون أو مبعوتة من الموبايل.
 */
object TvMiniPlay {
    private const val TICK_MS = 700L
    private const val LONG_PRESS_MS = 550L
    private const val BANNER_MS = 6500L   // (v2403) البانر يظهر ٦.٥ ثانية وبعدها يستخبّى — مش شريط دايم
    private const val COLLAPSE_MS = 9000L

    private val h = Handler(Looper.getMainLooper())
    private var ref: WeakReference<Activity>? = null
    private var hostRef: WeakReference<FrameLayout>? = null
    private var card: FrameLayout? = null
    private var line: TextView? = null
    private var row: LinearLayout? = null
    private var bPlay: TextView? = null
    private var bPrev: TextView? = null
    private var bNext: TextView? = null
    private var onAudio: (() -> Unit)? = null
    private var onVideo: (() -> Unit)? = null
    private var onPad: ((Int) -> Unit)? = null
    private var shown = false
    private var expanded = false
    private var padNow = -1
    private var ticking = false
    private var okDown = false
    private var lastSongKey = ""

    /** يتركّب مرة واحدة مع TvActivity. audio = مشغّل الصوت الكامل · video = مشغّل الفيديو · pad = مساحة تتحجز تحت الشريط */
    fun attach(a: Activity, host: FrameLayout, audio: () -> Unit, video: () -> Unit, pad: (Int) -> Unit) {
        try { hook(a) } catch (e: Throwable) { LogStore.err("TvMiniPlay:hook", e) }
        if (ref?.get() === a && card != null) return
        detach(ref?.get())
        ref = WeakReference(a)
        hostRef = WeakReference(host)
        onAudio = audio
        onVideo = video
        onPad = pad
        card = build(a)
        shown = false
        expanded = false
        padNow = -1
        if (!ticking) { ticking = true; h.post(tick) }
    }

    fun detach(a: Activity?) {
        if (a == null || ref?.get() !== a) return
        h.removeCallbacks(tick)
        h.removeCallbacks(collapseRun)
        ticking = false
        try { card?.let { c -> (c.parent as? FrameLayout)?.removeView(c) } } catch (_: Throwable) {}
        card = null
        hostRef = null
        ref = null
        line = null
        row = null
        bPlay = null
        shown = false
        expanded = false
        padNow = -1
        try { onPad?.invoke(0) } catch (_: Throwable) {}
        onAudio = null
        onVideo = null
        onPad = null
    }

    /** (v2405) البانر على أي شاشة تلفزيون (مشغّل، متصفح، إعدادات…): بيتركّب فوق ديكور الشاشة نفسها */
    fun attachAny(a: Activity) {
        if (ref?.get() === a && card != null) return
        val deco = try { a.window?.decorView as? FrameLayout } catch (_: Throwable) { null } ?: return
        detach(ref?.get())
        ref = WeakReference(a)
        hostRef = WeakReference(deco)
        hook(a)
        onAudio = { openMusic(a) }
        onVideo = null
        onPad = null
        card = build(a)
        shown = false
        expanded = false
        padNow = -1
        lastSongKey = ""
        if (!ticking) { ticking = true; h.post(tick) }
    }

    /** (v2405) مشغّل الموسيقى الكامل من أي شاشة — نفس مسار اللانشر */
    private fun openMusic(a: Activity) {
        try {
            a.startActivity(android.content.Intent(a, MainActivity::class.java).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("force_phone", true); putExtra("from_tv", true)
                putExtra("tab", "music"); putExtra("fullmusic", true); putExtra("tv_music", true)
            })
        } catch (e: Throwable) { LogStore.err("TvMiniPlay:openMusic", e) }
    }

    /** الأغنية وقفت/خلصت أو الشاشة اتغيّرت: الشريط يستخبّى فورًا من غير ما يستنى التكة الجاية */
    fun refresh() { try { ref?.get()?.let { paint(it) } } catch (_: Throwable) {} }

    private fun build(a: Activity): FrameLayout {
        val th = Themes.current()
        val ui = Ui(a, th)
        val d = a.resources.displayMetrics.density
        val root = FrameLayout(a).apply {
            visibility = View.GONE
            background = ui.box(Glass.alpha(th.card, 0xEE), th.border, 16)
            elevation = ui.dp(12).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = "الأغنية الشغالة"
            clipChildren = false
        }
        TvFocus.selfRing(root, th.primary, d)   // حلقة تركيز على السطر نفسه (الريموت واقف عليه)
        val text = ui.text("", 13f, th.text, true).apply {
            setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10))
        }
        val btns = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
            visibility = View.GONE
        }
        val chain = ArrayList<View>()
        fun add(glyph: String, desc: String, size: Float, f: () -> Unit): TextView {
            val v = ui.text(glyph, size, th.text, true).apply {
                gravity = Gravity.CENTER
                contentDescription = desc
                isFocusable = true
                isClickable = true
                background = ui.box(th.surface, th.border, 18)
                setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("TvMiniPlay:click", e) } }
            }
            TvFocus.selfRing(v, th.primary, d)
            v.id = View.generateViewId()
            chain.add(v)
            btns.addView(v, LinearLayout.LayoutParams(ui.dp(44), ui.dp(34)).apply { marginEnd = ui.dp(5) })
            return v
        }
        // الأربع أزرار + الوقف الحقيقي
        val prev = add("⏮", "الأغنية السابقة", 16f) { MusicEngine.step(-1) }
        val play = add("⏸", "تشغيل / إيقاف", 18f) { MusicEngine.toggle() }
        val next = add("⏭", "الأغنية التالية", 16f) { MusicEngine.step(1) }
        add("⏹", "وقف الأغنية نهائي", 16f) { stopNow(a) }
        add("⤢", "المشغّل الكامل", 16f) { full(a) }
        for (i in chain.indices) {
            val v = chain[i]
            if (i > 0) v.nextFocusLeftId = chain[i - 1].id
            if (i < chain.size - 1) v.nextFocusRightId = chain[i + 1].id
        }
        // (v2430 — طلب علي) OK على الزرار العايم = لوحة التحكم
        root.setOnClickListener { try { menu(a) } catch (e: Throwable) { LogStore.err("TvMiniPlay:menu", e) } }
        root.addView(text, FrameLayout.LayoutParams(-1, -2))
        root.addView(btns, FrameLayout.LayoutParams(-2, -2))
        line = text
        row = btns
        bPlay = play
        bPrev = prev
        bNext = next
        return root
    }

    /** (v2431 — طلب علي) OK مطوّلة من أي شاشة والموسيقى شغالة = لوحة التحكم (الشريط بيختفي ومابيتوصلش بالريموت) */
    private class OkHold(val orig: android.view.Window.Callback, val act: WeakReference<Activity>) : android.view.Window.Callback by orig {
        private var fired = false
        override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean {
            val ok = e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == android.view.KeyEvent.KEYCODE_ENTER
            val a = act.get()
            if (ok && a != null) {
                if (e.action == android.view.KeyEvent.ACTION_DOWN) {
                    if (e.repeatCount == 0) fired = false
                    else if (fired) return true
                    else if (e.eventTime - e.downTime >= LONG_PRESS_MS && MusicEngine.current != null &&
                        a.intent?.getBooleanExtra("tv_music", false) != true && a.currentFocus?.isLongClickable != true) {
                        fired = true; menu(a); return true
                    }
                } else if (fired) {
                    fired = false
                    return orig.dispatchKeyEvent(android.view.KeyEvent.changeFlags(e, e.flags or android.view.KeyEvent.FLAG_CANCELED))
                }
            }
            return orig.dispatchKeyEvent(e)
        }
    }

    private fun hook(a: Activity) {
        val w = a.window ?: return
        val cb = w.callback ?: return
        if (cb !is OkHold) w.callback = OkHold(cb, WeakReference(a))
    }

    private fun menu(a: Activity) {
        TvMusicMenu.controls(a, { full(a) }) {
            stopNow(a)
            if (a.intent?.getBooleanExtra("tv_music", false) == true) a.finish()
        }
    }

    private val expandRun = Runnable { expand() }

    private val collapseRun = object : Runnable {
        override fun run() { collapse() }
    }

    private fun expand() {
        val c = card ?: return
        if (expanded) return
        expanded = true
        okDown = false
        row?.visibility = View.VISIBLE
        c.isFocusable = false
        try { (row?.getChildAt(1) ?: row?.getChildAt(0))?.requestFocus() } catch (_: Throwable) {}
        h.removeCallbacks(collapseRun)
        h.postDelayed(collapseRun, COLLAPSE_MS)
        c.post { pad(if (c.height > 0) c.height + dp(c, 22) else dp(c, 96)) }
    }

    private fun collapse() {
        val c = card ?: return
        if (!expanded) return
        expanded = false
        row?.visibility = View.GONE
        c.isFocusable = true
        h.removeCallbacks(collapseRun)
        try { c.requestFocus() } catch (_: Throwable) {}
        c.post { pad(if (c.height > 0) c.height + dp(c, 22) else dp(c, 62)) }
    }

    private fun place(a: Activity, c: FrameLayout, host: FrameLayout) {
        val ui = Ui(a, Themes.current())
        val lp = FrameLayout.LayoutParams(ui.dp(430), -2, Gravity.BOTTOM or Gravity.START).apply {
            marginStart = ui.dp(24)
            bottomMargin = ui.dp(16)
        }
        try { host.addView(c, lp) } catch (e: Throwable) { LogStore.err("TvMiniPlay:place", e) }
    }

    private val tick = object : Runnable {
        override fun run() {
            val a = ref?.get()
            if (a == null || a.isFinishing || a.isDestroyed) { ticking = false; return }
            try { paint(a) } catch (e: Throwable) { LogStore.err("TvMiniPlay:paint", e) }
            h.postDelayed(this, TICK_MS)
        }
    }

    private fun paint(a: Activity) {
        val c = card ?: return
        val t = MusicEngine.current
        if (t == null) { if (expanded) collapse(); show(c, false); return }
        if (c.parent == null) hostRef?.get()?.let { place(a, c, it) }
        // (v2377) أغنية مبعوتة من الموبايل والاتصال فصل: نقولها بدل ما التلفزيون يفضل ساكت
        val lost = try { TvLink.phoneLost && CastCache.isCast(t.uri) } catch (_: Throwable) { false }
        val artist = try { t.artist } catch (_: Throwable) { "" }
        val txt = when {
            lost -> "⚠ الاتصال فصل · " + t.title
            MusicEngine.isPlaying -> "🎵 الآن يتم تشغيل: " + t.title + (if (artist.isNotBlank()) " – " + artist else "") + " · OK مطوّلة للتحكم"
            else -> "⏸ واقفة: " + t.title + (if (artist.isNotBlank()) " – " + artist else "")
        }
        if (line?.text?.toString() != txt) line?.text = txt
        val g = if (MusicEngine.isPlaying) "⏸" else "▶"
        if (bPlay?.text?.toString() != g) bPlay?.text = g
        // (v2403) البانر بيظهر مع تغيّر الأغنية، ومش بيفضل عايم على الشاشة طول الوقت
        val key = t.uri + "|" + MusicEngine.isPlaying
        if (key != lastSongKey) { lastSongKey = key; recall() }
        // (v2401) الأغنية جاية من الموبايل والاتصال فصل: التالي/السابق محتاجين الموبايل — نعطّلهم ونوضّح
        val cast = try { CastCache.isCast(t.uri) } catch (_: Throwable) { false }
        val up = try { TvLink.phoneUp() } catch (_: Throwable) { true }
        val off = cast && !up
        for (b in listOf(bPrev, bNext)) {
            if (b == null) continue
            if (b.isEnabled == off) { b.isEnabled = !off; b.alpha = if (off) 0.35f else 1f }
        }
        show(c, true)
    }

    /** (v2403) البانر بيظهر لما الأغنية تتغيّر أو لما تطلبه من زرار الميديا، وبيستخبّى لوحده */
    private fun show(c: FrameLayout, on: Boolean) {
        if (on == shown) return
        shown = on
        c.visibility = if (on) View.VISIBLE else View.GONE
        pad(0)   // مفيش مساحة محجوزة: البانر فوق المحتوى ومابيزحش حاجة
        if (on) armHide()
    }

    private fun armHide() {
        h.removeCallbacks(hideRun)
        if (!expanded) h.postDelayed(hideRun, BANNER_MS)
    }

    private val hideRun = Runnable { if (!expanded) card?.let { c -> shown = false; c.visibility = View.GONE } }

    /** تطلبه من أي صفحة بزرار الميديا في الريموت (أو من مشغّل الموسيقى) */
    fun recall() {
        val a = ref?.get() ?: return
        try { paint(a) } catch (_: Throwable) {}
        card?.let { c -> if (!shown) { shown = true; c.visibility = View.VISIBLE }; armHide() }
    }

    private fun dp(c: View, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    /** اللانشر بيسيب مساحة تحت الشريط عشان ما يغطّيش آخر صف */
    private fun pad(px: Int) {
        if (px == padNow) return
        padNow = px
        try { onPad?.invoke(px) } catch (_: Throwable) {}
    }

    /** وقف حقيقي: المحرّك يقفل الأغنية والخدمة — مش مجرد إخفاء الشريط */
    private fun stopNow(a: Activity) {
        try { MusicEngine.stopAll() } catch (e: Throwable) { LogStore.err("TvMiniPlay:stop", e) }
        try { MusicService.stop(a) } catch (e: Throwable) { LogStore.err("TvMiniPlay:stopSvc", e) }
        if (expanded) collapse()
        card?.let { show(it, false) }
        try { Notice.show(a, "⏹ الموسيقى وقفت", 1600L) } catch (_: Throwable) {}
    }

    /** المشغّل الكامل (موسيقى) — ولو مفيش أغنية، مشغّل الفيديو */
    private fun full(a: Activity) {
        if (MusicEngine.current != null) { onAudio?.invoke(); return }
        onVideo?.invoke()
    }
}
