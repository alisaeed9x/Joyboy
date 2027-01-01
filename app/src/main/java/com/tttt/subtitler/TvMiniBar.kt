package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/** (v2260) شريط سحب (تقدّم/صوت): دوسة أو سحب، والقيمة بتتبعت لما تسيب صباعك. دايمًا من الشمال لليمين. */
class MiniTrack(ctx: Context, private val track: Int, private val live: Boolean = false) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var dragging = false
        private set
    var frac = 0f
        set(v) { val n = v.coerceIn(0f, 1f); if (n != field) { field = n; invalidate() } }
    var onPreview: (Float) -> Unit = {}
    var onCommit: (Float) -> Unit = {}
    private var before = 0f

    override fun onDraw(c: Canvas) {
        val pad = 8 * d; val y = height / 2f; val w = width - 2 * pad; val x = pad + w * frac
        paint.strokeCap = Paint.Cap.ROUND; paint.strokeWidth = 5 * d
        paint.color = track; c.drawLine(pad, y, pad + w, y, paint)
        if (!isEnabled) return
        paint.color = 0xFF0A7CFF.toInt(); c.drawLine(pad, y, x, y, paint)
        paint.color = -1; c.drawCircle(x, y, 7 * d, paint)
    }

    private fun at(e: MotionEvent): Float { val pad = 8 * d; return ((e.x - pad) / (width - 2 * pad).coerceAtLeast(1f)).coerceIn(0f, 1f) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { before = frac; dragging = true; parent?.requestDisallowInterceptTouchEvent(true); frac = at(e); onPreview(frac) }
            MotionEvent.ACTION_MOVE -> { frac = at(e); onPreview(frac); if (live) onCommit(frac) }
            MotionEvent.ACTION_UP -> { frac = at(e); dragging = false; onCommit(frac) }
            MotionEvent.ACTION_CANCEL -> { dragging = false; frac = before }
        }
        return true
    }
}

/** (v2260) المشغّل المصغّر للي شغّال على التلفزيون (فيديو أو موسيقى): فوق أعلى شريط سفلي في كل شاشة. التلفزيون هو مصدر الحقيقة. */
object TvMiniBar {
    const val BAR_TAG = "joy_bottom_chrome"
    private class St(val kind: Int, val title: String, val pos: Long, val dur: Long, val playing: Boolean, val at: Long)
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val cards = java.util.WeakHashMap<Activity, TvMiniCard>()
    private var cur: java.lang.ref.WeakReference<Activity>? = null
    @Volatile private var st: St? = null
    @Volatile private var active = false
    @Volatile private var polling = false
    @Volatile private var holdUntil = 0L   // بعد أي أمر: ما ناخدش حالة قديمة ترجّع الزرار
    private var misses = 0
    const val TV = 0; const val TV_MUSIC = 1; const val MUSIC = 2; const val YT = 3; const val LOCAL = 4
    @Volatile private var shownKind = TV
    /** المشغّل الكامل للموسيقى فاتح: الكارت يستخبّى */
    var hidden = false
        set(v) { field = v; kick() }

    /** اللي شغّال على الموبايل نفسه: دوك يوتيوب ثم الموسيقى */
    private fun phone(): St? {
        val y = YtDock.current()
        if (y != null) return St(YT, y.nowTitle(), y.posMs(), y.durMs(), y.playing(), now())
        if (MusicEngine.isPlaying) LocalDock.close()
        if (LocalDock.has()) return St(LOCAL, LocalDock.title, LocalDock.posMs(), LocalDock.durMs(), LocalDock.playing(), now())
        val t = MusicEngine.current ?: return null
        return St(MUSIC, t.title, MusicEngine.posMs.toLong(), MusicEngine.durMs.toLong(), MusicEngine.isPlaying, now())
    }

    private fun now() = android.os.SystemClock.elapsedRealtime()
    private fun connected() = RemoteClient.state == RemoteClient.St.CONNECTED

    fun resume(a: Activity) { cur = java.lang.ref.WeakReference(a); active = true; main.removeCallbacks(tick); main.post(tick) }
    fun pause(a: Activity) { if (cur?.get() === a) { active = false; main.removeCallbacks(tick); main.postDelayed({ if (!active) LocalDock.pause() }, 1500L) } }
    fun drop(a: Activity) { pause(a); cards.remove(a) }
    fun activity(): Activity? = cur?.get()?.takeIf { !it.isDestroyed && !it.isFinishing }   // (v2387)
    fun kick() { if (active) { main.removeCallbacks(tick); main.post(tick) } }
    /** المساحة اللي الليستات لازم تسيبها تحت عشان المشغّل ما يغطّيش آخر صف */
    fun floatPad(a: Activity): Int { val c = cards[a] ?: return 0; return if (c.shown && c.view.visibility == android.view.View.VISIBLE && c.view.height > 0) c.view.height + c.dp(8) else 0 }

    private val tick = object : Runnable {
        override fun run() {
            if (!active) return
            val a = cur?.get() ?: return
            try { paint(a) } catch (e: Throwable) { LogStore.err("TvMiniBar:paint", e) }
            if (connected()) poll()
            main.postDelayed(this, 500L)
        }
    }

    /** (v2386) أغنية شغالة على التلفزيون دلوقتي (والموبايل مش بيشغّل) ← مشغّل الموبايل يبقى تحكم فيها */
    class TvNow(val title: String, val pos: Long, val dur: Long, val playing: Boolean)
    fun tvNow(): TvNow? {
        val s = st ?: return null
        if (!connected() || s.kind != TV_MUSIC || MusicEngine.isPlaying) return null
        val pos = s.pos + (if (s.playing) now() - s.at else 0L)
        return TvNow(s.title, if (s.dur > 0L) pos.coerceIn(0L, s.dur) else pos, s.dur, s.playing)
    }
    fun tvMusic(a: String, v: Long = 0L) { shownKind = TV_MUSIC; send(a, v) }

    private var played: String? = null
    private fun paint(a: Activity) {
        val full = a is PlayerYtActivity && a.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE   // (v2333) ملء الشاشة: من غير مصغّر
        val s = if (hidden || full) null else (if (connected()) st else null) ?: phone()
        var c = cards[a]
        // (v2278) ما يظهرش من نفسه: لازم الحاجة دي تكون اشتغلت فعلًا من ساعة فتح البرنامج (ومن بعد آخر ✕)
        if (s != null && (s.playing || s.kind == YT || s.kind == LOCAL)) played = s.title
        if (s == null || s.title != played) { c?.show(false); return }
        if (c == null) { c = TvMiniCard(a); cards[a] = c }
        shownKind = s.kind
        c.attach()
        val pos = s.pos + (if (s.playing) now() - s.at else 0L)
        c.bind(s.kind, s.title, if (s.dur > 0L) pos.coerceIn(0L, s.dur) else pos, s.dur, s.playing)
        c.place()
        c.show(true)
    }

    private var lastPoll = 0L
    private fun poll() {
        if (polling || now() - lastPoll < 1500L || now() < holdUntil) return
        polling = true; lastPoll = now()
        Thread {
            try {
                fun read(music: Boolean): St? {
                    val j = (if (music) RemoteClient.music("state") else RemoteClient.player("state")) ?: return null
                    val t = j.optString("title").ifBlank { PlayTarget.nowTitle ?: "" }
                    return St(if (music) TV_MUSIC else TV, t, j.optLong("pos"), j.optLong("dur"), j.optBoolean("playing"), now())
                }
                val inPlayer = RemoteClient.tvCtx == "player"
                val v = if (inPlayer) read(false) else null
                val m = if (v == null) read(true) else null
                val n = v ?: (if (m != null && m.playing) m else read(false) ?: m)
                if (now() >= holdUntil) {
                    if (n != null) { st = n; misses = 0 } else if (++misses >= 3) st = null
                }
            } catch (e: Throwable) { LogStore.err("TvMiniBar:poll", e) } finally { polling = false }
        }.also { it.isDaemon = true }.start()
    }

    /** أمر للي ظاهر في الكارت: a = toggle / next / prev / seekto */
    fun send(a: String, v: Long = 0L) {
        when (shownKind) {
            MUSIC -> when (a) { "toggle" -> MusicEngine.toggle(); "next" -> MusicEngine.step(1); "prev" -> MusicEngine.step(-1); "seekto" -> MusicEngine.seekTo(v.toInt()) }
            YT -> { val d = YtDock.current(); if (d != null && a == "toggle") d.flip(); if (d != null && a == "seekto") d.seek(v) }
            LOCAL -> { if (a == "toggle") LocalDock.toggle(); if (a == "seekto") LocalDock.seek(v) }
            else -> tv(a, v)
        }
        kick()
    }

    private fun tv(a: String, v: Long) {
        val s = st ?: return
        holdUntil = now() + 900L
        val pos = s.pos + (if (s.playing) now() - s.at else 0L)
        if (a == "toggle") st = St(s.kind, s.title, pos, s.dur, !s.playing, now())
        if (a == "seekto") st = St(s.kind, s.title, v, s.dur, s.playing, now())
        Thread { try { if (s.kind == TV_MUSIC) RemoteClient.music(a, v) else RemoteClient.player(a, v) } catch (e: Throwable) { LogStore.err("TvMiniBar:send", e) } }.also { it.isDaemon = true }.start()
    }

    /** ✕ : بيقفل التشغيل نفسه */
    fun close(a: Activity) {
        played = null
        when (shownKind) {
            MUSIC -> MusicEngine.stopAll()
            YT -> YtDock.current()?.dismiss()
            LOCAL -> LocalDock.close()
            TV -> { PlayTarget.closeOnTv(a) { ok -> if (!ok) a.runOnUiThread { Notice.show(a, "⚠ ما قدرتش أوصل للتلفزيون", 2600L) } }; st = null; holdUntil = now() + 3000L }
            else -> { if (st?.playing == true) tv("toggle", 0L); st = null; holdUntil = now() + 3000L }
        }
        kick()
    }
}
