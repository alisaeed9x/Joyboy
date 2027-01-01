package com.tttt.subtitler

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference

/**
 * (v2377) المشغّل المصغّر على التلفزيون نفسه — مش نسخة الموبايل (TvMiniBar/TvMiniCard اللي فاتوا).
 *
 * طلب علي (31/12): ميني بلاير فوق اللانشر، بيتحكم فيه الريموت بالكامل: وقف حقيقي · تشغيل/إيقاف ·
 * التالي/السابق · دايرة صوت · دايرة فيديو · علامة تكبير. ومكانه مش مكان قايمة الـ⋯.
 *
 * ليه كارت عايم في جذر TvActivity مش جوه السكِن: كل سكِن بيرسم صفحته بنفسه، فأي عنصر جوه الصفحة
 * بيتغيّر مكانه أو يختفي مع السكِن. الكارت هنا فوق السكِن كله، فمفيش سكِن بيقدر يغطّيه أو يزحزحه،
 * واللانشر بيسيب مساحة تحته (floatPad) عشان ما يغطّيش آخر صف.
 *
 * مصدر الحقيقة هو MusicEngine (نفس محرّك الموبايل) — سواء الأغنية محلية على التلفزيون أو مبعوتة من الموبايل.
 */
object TvMiniPlay {
    private const val TICK_MS = 700L

    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var ref: WeakReference<Activity>? = null
    private var hostRef: WeakReference<FrameLayout>? = null
    private var card: FrameLayout? = null
    private var tTitle: TextView? = null
    private var tSub: TextView? = null
    private var bPlay: TextView? = null
    private var onAudio: (() -> Unit)? = null
    private var onVideo: (() -> Unit)? = null
    private var onPad: ((Int) -> Unit)? = null
    private var shown = false
    private var padNow = -1
    private var ticking = false

    /** يتركّب مرة واحدة مع TvActivity. audio = مشغّل الصوت الكامل · video = مشغّل الفيديو · pad = مساحة تتحجز تحت الكارت */
    fun attach(a: Activity, host: FrameLayout, audio: () -> Unit, video: () -> Unit, pad: (Int) -> Unit) {
        if (ref?.get() === a && card != null) return
        detach(ref?.get())
        ref = WeakReference(a)
        hostRef = WeakReference(host)
        onAudio = audio
        onVideo = video
        onPad = pad
        card = build(a)
        shown = false
        padNow = -1
        if (!ticking) { ticking = true; h.post(tick) }
    }

    fun detach(a: Activity?) {
        if (a == null || ref?.get() !== a) return
        h.removeCallbacks(tick)
        ticking = false
        try { card?.let { c -> (c.parent as? FrameLayout)?.removeView(c) } } catch (_: Throwable) {}
        card = null
        hostRef = null
        ref = null
        tTitle = null
        tSub = null
        bPlay = null
        shown = false
        padNow = -1
        try { onPad?.invoke(0) } catch (_: Throwable) {}
        onAudio = null
        onVideo = null
        onPad = null
    }

    /** الأغنية وقفت/خلصت أو الشاشة اتغيّرت: الكارت يستخبّى فورًا من غير ما يستنى التكة الجاية */
    fun refresh() { try { ref?.get()?.let { paint(it) } } catch (_: Throwable) {} }

    private fun build(a: Activity): FrameLayout {
        val th = Themes.current()
        val ui = Ui(a, th)
        val d = a.resources.displayMetrics.density
        val root = FrameLayout(a).apply {
            visibility = View.GONE
            background = ui.box(Glass.alpha(th.card, 0xEE), th.border, 18)
            elevation = ui.dp(14).toFloat()
            isClickable = true   // اللمس ما يعدّيش للّي تحته
            clipChildren = false
        }
        val head = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = I18n.pageDir
        }
        val title = ui.text("", 13.5f, th.text, true).apply {
            setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
        }
        val sub = ui.text("", 13f, th.muted).apply {
            setSingleLine(); layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        head.addView(title, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = ui.dp(8) })
        head.addView(sub, LinearLayout.LayoutParams(-2, -2))

        val row = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(0, ui.dp(8), 0, 0)
        }
        val btns = ArrayList<View>()
        fun add(glyph: String, desc: String, size: Float, f: () -> Unit): TextView {
            val v = ui.text(glyph, size, th.text, true).apply {
                gravity = Gravity.CENTER
                contentDescription = desc
                isFocusable = true
                isClickable = true
                background = ui.box(th.surface, th.border, 22)
                setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("TvMiniPlay:click", e) } }
            }
            TvFocus.selfRing(v, th.primary, d)   // حلقة تركيز واضحة زي باقي اللانشر
            v.id = View.generateViewId()
            btns.add(v)
            row.addView(v, LinearLayout.LayoutParams(ui.dp(46), ui.dp(40)).apply { marginEnd = ui.dp(6) })
            return v
        }
        add("⏮", "الأغنية السابقة", 18f) { MusicEngine.step(-1) }
        val play = add("⏸", "تشغيل / إيقاف", 20f) { MusicEngine.toggle() }
        add("⏭", "الأغنية التالية", 18f) { MusicEngine.step(1) }
        add("⏹", "وقف الأغنية نهائي", 18f) { stopNow(a) }
        add("⏺", "مشغّل الصوت", 18f) { onAudio?.invoke() }
        add("🎬", "مشغّل الفيديو", 18f) { onVideo?.invoke() }
        add("⤢", "المشغّل الكامل", 18f) { full(a) }
        // ترتيب التركيز بالريموت ثابت (يمين/شمال بالترتيب اللي فوق) — مفيش تركيز بيضيع بين الأزرار
        for (i in btns.indices) {
            val v = btns[i]
            if (i > 0) v.nextFocusLeftId = btns[i - 1].id
            if (i < btns.size - 1) v.nextFocusRightId = btns[i + 1].id
        }

        val col = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(12))
        }
        col.addView(head, LinearLayout.LayoutParams(-1, -2))
        col.addView(row, LinearLayout.LayoutParams(-1, -2))
        root.addView(col, FrameLayout.LayoutParams(-1, -2))
        tTitle = title
        tSub = sub
        bPlay = play
        return root
    }

    /** كارت عايم تحت شمال (مش مكان قايمة الـ⋯ اللي فوق) */
    private fun place(a: Activity, c: FrameLayout, host: FrameLayout) {
        val ui = Ui(a, Themes.current())
        val lp = FrameLayout.LayoutParams(ui.dp(460), -2, Gravity.BOTTOM or Gravity.START).apply {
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
        if (t == null) { show(c, false); return }
        if (c.parent == null) hostRef?.get()?.let { place(a, c, it) }
        if (tTitle?.text?.toString() != t.title) tTitle?.text = t.title
        val pos = MusicEngine.posMs.toLong()
        val dur = MusicEngine.durMs.toLong()
        // (v2377) أغنية مبعوتة من الموبايل والاتصال فصل: نقولها هنا بدل ما التلفزيون يفضل ساكت
        val lost = try { TvLink.phoneLost && CastCache.isCast(t.uri) } catch (_: Throwable) { false }
        val sub = when {
            lost -> "⚠ الاتصال فصل"
            dur > 0L -> VideoLib.fmtDur(pos) + " · " + VideoLib.fmtDur(dur)
            else -> ""
        }
        if (tSub?.text?.toString() != sub) tSub?.text = sub
        val g = if (MusicEngine.isPlaying) "⏸" else "▶"
        if (bPlay?.text?.toString() != g) bPlay?.text = g
        show(c, true)
    }

    private fun show(c: FrameLayout, on: Boolean) {
        if (on == shown) return
        shown = on
        c.visibility = if (on) View.VISIBLE else View.GONE
        if (!on) { pad(0); return }
        c.post { pad(if (c.height > 0) c.height + dp(c, 26) else dp(c, 120)) }
    }

    private fun dp(c: View, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    /** اللانشر بيسيب مساحة تحت الكارت عشان ما يغطّيش آخر صف */
    private fun pad(px: Int) {
        if (px == padNow) return
        padNow = px
        try { onPad?.invoke(px) } catch (_: Throwable) {}
    }

    /** وقف حقيقي: المحرّك يقفل الأغنية والخدمة — مش مجرد إخفاء الكارت */
    private fun stopNow(a: Activity) {
        try { MusicEngine.stopAll() } catch (e: Throwable) { LogStore.err("TvMiniPlay:stop", e) }
        try { MusicService.stop(a) } catch (e: Throwable) { LogStore.err("TvMiniPlay:stopSvc", e) }
        card?.let { show(it, false) }
        try { Notice.show(a, "⏹ الموسيقى وقفت", 1600L) } catch (_: Throwable) {}
    }

    /** علامة التكبير: المشغّل الكامل (موسيقى → مشغّل الموسيقى، وإلا مشغّل الفيديو) */
    private fun full(a: Activity) {
        if (MusicEngine.current != null) { onAudio?.invoke(); return }
        onVideo?.invoke()
    }
}
