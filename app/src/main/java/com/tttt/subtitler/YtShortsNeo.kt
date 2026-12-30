package com.tttt.subtitler

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource

/** أيقونة بنفس مسارات رسم يوتيوب المعتمد (مربع 24) */
private class ShortIcon(a: Activity, private val kind: String) : View(a) {
    var filled = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path().apply {
        when (kind) {
            "like" -> { moveTo(7f, 11f); lineTo(7f, 21f); lineTo(3f, 21f); lineTo(3f, 11f); close(); moveTo(7f, 11f); lineTo(12f, 3f); cubicTo(14f, 3f, 15f, 5f, 14f, 9f); lineTo(20f, 9f); lineTo(18f, 21f); lineTo(7f, 21f) }
            "com" -> { moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(9f, 16f); lineTo(4f, 20f); close() }
            "share" -> { moveTo(14f, 5f); lineTo(21f, 12f); lineTo(14f, 19f); lineTo(14f, 15f); cubicTo(8f, 15f, 5f, 17f, 3f, 20f); cubicTo(3f, 13f, 7f, 9f, 14f, 9f); close() }
            "dl" -> { moveTo(12f, 4f); lineTo(12f, 16f); moveTo(7f, 11f); lineTo(12f, 16f); lineTo(17f, 11f); moveTo(4f, 20f); lineTo(20f, 20f) }
            else -> { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) }
        }
    }
    override fun onDraw(c: Canvas) {
        val s = 22f * resources.displayMetrics.density / 24f
        c.translate((width - 24f * s) / 2f, (height - 24f * s) / 2f); c.scale(s, s)
        p.color = if (filled) 0xFFFF0033.toInt() else Color.WHITE
        p.strokeWidth = 1.8f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        p.style = if (filled) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
        c.drawPath(path, p)
    }
}

/** الشورتس بملء الشاشة: سحب لفوق = التالي، لتحت = السابق (نيو، موبايل) */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class YtShortsNeo(
    private val act: Activity, items: List<NpItem>,
    private val onChannel: (NpItem) -> Unit, private val onDownload: (NpItem) -> Unit,
    private val onClosed: () -> Unit, startId: String = ""
) : FrameLayout(act) {
    private var list = usable(items)
    private fun usable(x: List<NpItem>) = x.filter { it.kind == 0 && it.id.length == 11 && !Protected.hide(it.title, it.url, "", it.id) }
    private val spin = WinSpinnerDrawable()
    private val spinV = View(act).apply { foreground = spin }
    private fun loading(on: Boolean) { spinV.visibility = if (on) View.VISIBLE else View.GONE; if (on) spin.start() else spin.stop() }
    /** الشاشة بتفتح على طول بعلامة التحميل، والفيديوهات بتتحط أول ما توصل */
    fun fill(items: List<NpItem>) {
        if (closed) return
        list = usable(items); index = 0
        if (list.isEmpty()) { Notice.show(act, "ما لقيتش شورتس دلوقتي", 2500L); close(); return }
        post { if (!closed) { rebind(); play() } }
    }
    val isEmpty: Boolean get() = list.isEmpty()
    private val d = resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private var index = list.indexOfFirst { it.id == startId }.coerceAtLeast(0)
    private var gen = 0
    private var player: ExoPlayer? = null
    private val PRE_AHEAD = 4   // (v2353) كام شورت قدّام يتحمّل أولهم
    private val tex = TextureView(act)
    private var pages = arrayOf(Page(), Page(), Page())
    private var downY = 0f
    private var downX = 0f
    private var drag = 0f
    private var dragging = false
    private var settling: ValueAnimator? = null
    private var closed = false

    private inner class Page {
        val root = FrameLayout(act).apply { setBackgroundColor(Color.BLACK) }
        val thumb = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val side = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val info = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.START }
        val channel = label(14f, true)
        val title = label(14f, false).apply { maxLines = 3 }
        val count = label(12f, false).apply { setTextColor(0xFFA5A5A5.toInt()) }
        val like = ShortIcon(act, "like")
        var item: NpItem? = null
        init {
            root.addView(thumb, FrameLayout.LayoutParams(-1, -1))
            side.addView(action(like, "لايك") { toggleLike() })
            side.addView(action(ShortIcon(act, "com"), "التعليقات") { comments() })
            side.addView(action(ShortIcon(act, "share"), "شارك") { share() })
            side.addView(action(ShortIcon(act, "dl"), "تحميل") { item?.let { pause(); onDownload(it) } })
            info.addView(channel); info.addView(title); info.addView(count)
            channel.setOnClickListener { val x = item ?: return@setOnClickListener; close(); onChannel(x) }
            root.addView(side, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.LEFT).apply { leftMargin = dp(8); bottomMargin = dp(24) })
            root.addView(info, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { rightMargin = dp(16); leftMargin = dp(80); bottomMargin = dp(24) })
        }
        fun bind(i: Int) {
            val x = list.getOrNull(i)
            item = x
            root.visibility = if (x == null) View.INVISIBLE else View.VISIBLE
            if (x == null) return
            channel.text = "@" + x.channel; title.text = x.title; count.text = "${i + 1} من ${list.size} · اسحب لفوق أو لتحت"
            like.filled = liked().contains(x.id)
            thumb.visibility = View.VISIBLE; thumb.setImageBitmap(null); thumb.tag = x.id
            Thread {
                val b = try { java.net.URL("https://i.ytimg.com/vi/" + x.id + "/hqdefault.jpg").openStream().use { BitmapFactory.decodeStream(it) } } catch (_: Throwable) { null }
                thumb.post { if (b != null && thumb.tag == x.id) thumb.setImageBitmap(b) }
            }.apply { isDaemon = true }.start()
        }
    }

    private fun label(sp: Float, bold: Boolean) = TextView(act).apply {
        textSize = sp; setTextColor(Color.WHITE); setShadowLayer(6f, 0f, 1f, 0xCC000000.toInt()); setPadding(0, dp(3), 0, dp(3))
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private fun press(v: View) {
        v.setOnTouchListener { x, e ->
            if (e.action == MotionEvent.ACTION_DOWN) x.animate().scaleX(0.92f).scaleY(0.92f).setDuration(150).start()
            if (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) x.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
            false
        }
    }

    private fun circle(icon: View) = FrameLayout(act).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF161616.toInt()) }
        addView(icon, FrameLayout.LayoutParams(-1, -1))
    }

    private fun action(icon: View, text: String, run: () -> Unit) = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; minimumWidth = dp(58); setPadding(0, dp(6), 0, dp(6))
        addView(circle(icon), LinearLayout.LayoutParams(dp(44), dp(44)))
        addView(label(11f, false).apply { this.text = text })
        isClickable = true; contentDescription = text; setOnClickListener { run() }; press(this)
    }

    init {
        setBackgroundColor(Color.BLACK); isClickable = true; elevation = 100f * d
        for (p in pages) addView(p.root, FrameLayout.LayoutParams(-1, -1))
        addView(spinV, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
        loading(true)
        val back = circle(ShortIcon(act, "back")).apply { contentDescription = "رجوع"; isClickable = true; setOnClickListener { close() }; press(this) }
        addView(back, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.RIGHT).apply { topMargin = dp(36); rightMargin = dp(12) })
    }

    fun open() {
        val host = act.findViewById<ViewGroup>(android.R.id.content) ?: return
        host.addView(this, ViewGroup.LayoutParams(-1, -1))
        act.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        alpha = 0f; translationY = 40 * d
        animate().alpha(1f).translationY(0f).setDuration(350).start()
        post { rebind(); play() }
    }

    private fun rebind() {
        (tex.parent as? ViewGroup)?.removeView(tex)
        val h = height.toFloat()
        for (k in 0..2) { pages[k].bind(index + k - 1); pages[k].root.translationY = (k - 1) * h }
        tex.alpha = 0f
        pages[1].root.addView(tex, 1, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
    }

    private fun release() { player?.release(); player = null }

    // ===== (v2353) تحميل مسبق: روابط وأول جزء من الشورتس الجاية، والسابق فاضل في كاش القرص =====
    private val picks = java.util.concurrent.ConcurrentHashMap<String, com.tttt.subtitler.YtPick>()
    private val preIo = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r).also { it.isDaemon = true } }
    @Volatile private var preGen = 0
    @Volatile private var writer: androidx.media3.datasource.cache.CacheWriter? = null

    private fun headers(ua: String) = mapOf("User-Agent" to ua, "Referer" to "https://www.youtube.com/")

    private fun stopPreload() { preGen++; try { writer?.cancel() } catch (_: Throwable) {} }

    private fun preload() {
        stopPreload()
        if (closed) return
        val mine = preGen
        val ids = (1..PRE_AHEAD).mapNotNull { list.getOrNull(index + it)?.id }
        val app = act.applicationContext
        preIo.execute {
            for (id in ids) {
                if (mine != preGen) return@execute
                try {
                    val p = picks[id] ?: MtYt.pick(id, 720)?.also { picks[id] = it } ?: continue
                    cacheHead(app, p.url, p.ua, 1_500_000L, mine)
                    p.audio?.takeIf { it.isNotBlank() }?.let { cacheHead(app, it, p.ua, 256_000L, mine) }
                } catch (e: Throwable) { if (mine == preGen) LogStore.err("Shorts:preload", e) }
            }
        }
    }

    private fun cacheHead(app: android.content.Context, url: String, ua: String, bytes: Long, mine: Int) {
        if (mine != preGen || url.contains(".m3u8", true)) return
        val spec = androidx.media3.datasource.DataSpec.Builder().setUri(Uri.parse(url)).setPosition(0).setLength(bytes).build()
        val w = androidx.media3.datasource.cache.CacheWriter(NetCache.single(app, headers(ua)), spec, null, null)
        writer = w
        if (mine == preGen) w.cache()
    }

    private fun play() {
        release()
        val x = list.getOrNull(index) ?: return
        val my = ++gen
        loading(true)
        val page = pages[1]
        Thread {
            val pick = picks[x.id] ?: try { MtYt.pick(x.id, 720)?.also { picks[x.id] = it } } catch (_: Throwable) { null }
            act.runOnUiThread {
                if (closed || my != gen) return@runOnUiThread
                if (pick == null) { loading(false); Notice.show(act, "الفيديو ده ما اشتغلش، اسحب للي بعده", 2200L); return@runOnUiThread }
                try {
                    val up = DefaultHttpDataSource.Factory().setUserAgent(pick.ua)
                        .setDefaultRequestProperties(mapOf("Referer" to "https://www.youtube.com/")).setAllowCrossProtocolRedirects(true)
                    val f = NetCache.factory(act, up)
                    // (v2353) يبدأ أول ما يبقى معاه نص ثانية
                    val pl = ExoPlayer.Builder(act).setLoadControl(androidx.media3.exoplayer.DefaultLoadControl.Builder()
                        .setBufferDurationsMs(15_000, 40_000, 500, 1_500).build()).build()
                    val au = pick.audio
                    val src = if (!au.isNullOrBlank()) {
                        val pf = ProgressiveMediaSource.Factory(f)
                        MergingMediaSource(pf.createMediaSource(MediaItem.fromUri(Uri.parse(pick.url))), pf.createMediaSource(MediaItem.fromUri(Uri.parse(au))))
                    } else DefaultMediaSourceFactory(f).createMediaSource(MediaItem.fromUri(Uri.parse(pick.url)))
                    pl.setVideoTextureView(tex)
                    pl.repeatMode = Player.REPEAT_MODE_ONE
                    pl.addListener(object : Player.Listener {
                        override fun onVideoSizeChanged(s: VideoSize) { fit(s.width, s.height) }
                        override fun onPlaybackStateChanged(state: Int) { loading(state == Player.STATE_BUFFERING) }
                        override fun onRenderedFirstFrame() { loading(false); tex.animate().alpha(1f).setDuration(150).start(); page.thumb.visibility = View.INVISIBLE; if (my == gen) preload() }
                        override fun onPlayerError(error: PlaybackException) { picks.remove(x.id); loading(false); Notice.show(act, "الفيديو ده ما اشتغلش، اسحب للي بعده", 2200L) }
                    })
                    pl.setMediaSource(src); pl.prepare(); pl.playWhenReady = true
                    player = pl
                } catch (e: Throwable) { LogStore.err("Shorts:play", e) }
            }
        }.apply { isDaemon = true }.start()
    }

    /** الفيديو يظهر كامل من غير مطّ */
    private fun fit(w: Int, h: Int) {
        if (w <= 0 || h <= 0 || width <= 0 || height <= 0) return
        val k = minOf(width.toFloat() / w, height.toFloat() / h)
        tex.layoutParams = FrameLayout.LayoutParams((w * k).toInt(), (h * k).toInt(), Gravity.CENTER)
    }

    fun pause() { player?.playWhenReady = false }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { downY = e.rawY; downX = e.rawX; dragging = false }
        if (e.actionMasked == MotionEvent.ACTION_MOVE && Math.abs(e.rawY - downY) > dp(10) && Math.abs(e.rawY - downY) > Math.abs(e.rawX - downX)) dragging = true
        return dragging
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (settling?.isRunning == true) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downY = e.rawY; downX = e.rawX; dragging = false }
            MotionEvent.ACTION_MOVE -> {
                var dy = e.rawY - downY
                if (Math.abs(dy) > dp(10)) dragging = true
                if (!dragging) return true
                if ((dy > 0 && index == 0) || (dy < 0 && index == list.size - 1)) dy /= 4f
                place(dy)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) { player?.let { it.playWhenReady = !it.playWhenReady }; return true }
                val step = if (drag < -height / 7f && index < list.size - 1) 1 else if (drag > height / 7f && index > 0) -1 else 0
                settle(step)
                dragging = false
            }
        }
        return true
    }

    private fun place(dy: Float) {
        drag = dy
        for (k in 0..2) pages[k].root.translationY = (k - 1) * height + dy
    }

    private fun settle(step: Int) {
        val a = ValueAnimator.ofFloat(drag, -step * height.toFloat())
        a.duration = 260; a.interpolator = DecelerateInterpolator()
        a.addUpdateListener { place(it.animatedValue as Float) }
        a.addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
                drag = 0f
                if (closed) return
                if (step != 0) { gen++; stopPreload(); release(); index += step; rebind(); play() }
            }
        })
        settling = a; a.start()
    }

    private fun liked(): HashSet<String> = HashSet(Cfg.str("ytp_liked", "").split("\n").filter { it.isNotBlank() })

    private fun toggleLike() {
        val p = pages[1]; val v = p.item ?: return
        if (!YtAccount.loggedIn()) { Notice.show(act, "سجّل الدخول من تبويب «أنت» عشان اللايك يتسجّل", 3200L); return }
        val now = !p.like.filled
        fun keep(on: Boolean) { val ls = liked(); if (on) ls.add(v.id) else ls.remove(v.id); Cfg.put("ytp_liked", ls.toList().takeLast(500).joinToString("\n")) }
        p.like.filled = now; keep(now)
        Thread {
            try { YtAccount.setLiked(v.id, now) } catch (_: Throwable) {
                act.runOnUiThread { keep(!now); if (p.item?.id == v.id) p.like.filled = !now; Notice.show(act, "اللايك ما اتسجّلش", 2500L) }
            }
        }.start()
    }

    private fun comments() {
        val v = pages[1].item ?: return
        val my = gen
        Notice.show(act, "بيحمّل التعليقات…", 1500L)
        Thread {
            val r = try { YtNp.comments(v.id).first.items } catch (_: Throwable) { null }
            act.runOnUiThread {
                if (closed || my != gen) return@runOnUiThread
                if (r.isNullOrEmpty()) { Notice.show(act, if (r == null) "ما قدرتش أجيب التعليقات" else "مفيش تعليقات", 2200L); return@runOnUiThread }
                GAlert(act).setTitle("التعليقات").setItems(r.map { it.channel + "\n" + it.title }.toTypedArray()) { _, _ -> }.setNegativeButton("إغلاق", null).show()
            }
        }.start()
    }

    private fun share() {
        val v = pages[1].item ?: return
        try { act.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://youtube.com/shorts/" + v.id), "شارك")) } catch (e: Throwable) { LogStore.err("Shorts:share", e) }
    }

    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); if (visibility != View.VISIBLE) pause() }

    fun close() {
        if (closed) return
        closed = true; gen++
        stopPreload(); preIo.shutdown()
        spin.stop()
        release()
        act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        animate().alpha(0f).translationY(40 * d).setDuration(220).withEndAction { (parent as? ViewGroup)?.removeView(this) }.start()
        onClosed()
    }
}
