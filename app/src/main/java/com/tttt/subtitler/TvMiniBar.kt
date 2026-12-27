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
    private class St(val music: Boolean, val title: String, val pos: Long, val dur: Long, val playing: Boolean, val at: Long)
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val cards = java.util.WeakHashMap<Activity, TvMiniCard>()
    private var cur: java.lang.ref.WeakReference<Activity>? = null
    @Volatile private var st: St? = null
    @Volatile private var active = false
    @Volatile private var polling = false
    @Volatile private var holdUntil = 0L   // بعد أي أمر: ما ناخدش حالة قديمة ترجّع الزرار
    private var misses = 0

    private fun now() = android.os.SystemClock.elapsedRealtime()
    private fun connected() = RemoteClient.state == RemoteClient.St.CONNECTED

    fun resume(a: Activity) { if (a is RemoteActivity) return; cur = java.lang.ref.WeakReference(a); active = true; main.removeCallbacks(tick); main.post(tick) }
    fun pause(a: Activity) { if (cur?.get() === a) { active = false; main.removeCallbacks(tick) } }
    fun drop(a: Activity) { pause(a); cards.remove(a) }
    fun kick() { if (active) { main.removeCallbacks(tick); main.post(tick) } }
    /** المساحة اللي الليستات لازم تسيبها تحت عشان المشغّل ما يغطّيش آخر صف */
    fun floatPad(a: Activity): Int { val c = cards[a] ?: return 0; return if (c.shown && c.view.height > 0) c.view.height + c.dp(8) else 0 }

    private val tick = object : Runnable {
        override fun run() {
            if (!active) return
            val a = cur?.get() ?: return
            try { paint(a) } catch (e: Throwable) { LogStore.err("TvMiniBar:paint", e) }
            if (connected()) poll()
            main.postDelayed(this, 500L)
        }
    }

    private fun paint(a: Activity) {
        val s = if (connected()) st else null
        var c = cards[a]
        if (s == null) { c?.show(false); return }
        if (c == null) { c = TvMiniCard(a); cards[a] = c }
        c.attach()
        val pos = s.pos + (if (s.playing) now() - s.at else 0L)
        c.bind(s.music, s.title, if (s.dur > 0L) pos.coerceIn(0L, s.dur) else pos, s.dur, s.playing)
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
                    return St(music, t, j.optLong("pos"), j.optLong("dur"), j.optBoolean("playing"), now())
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

    /** أمر للتلفزيون: a = toggle / next / prev / seekto */
    fun send(a: String, v: Long = 0L) {
        val s = st ?: return
        holdUntil = now() + 900L
        val pos = s.pos + (if (s.playing) now() - s.at else 0L)
        if (a == "toggle") st = St(s.music, s.title, pos, s.dur, !s.playing, now())
        if (a == "seekto") st = St(s.music, s.title, v, s.dur, s.playing, now())
        kick()
        Thread { try { if (s.music) RemoteClient.music(a, v) else RemoteClient.player(a, v) } catch (e: Throwable) { LogStore.err("TvMiniBar:send", e) } }.also { it.isDaemon = true }.start()
    }
}
