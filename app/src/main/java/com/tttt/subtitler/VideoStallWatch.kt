@file:OptIn(androidx.media3.common.util.UnstableApi::class)
package com.tttt.subtitler

import android.app.Activity
import android.os.Handler
import android.view.SurfaceView
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * (v1483) مراقب الشاشة السودا: الصوت ماشي والصورة واقفة (وده بيحصل بعد استئناف من موضع محفوظ أو بعد فترة، على التلفزيون خصوصًا).
 * كل ثانية: لو المشغّل بيشتغل وموضعه بيتحرك لكن عدّاد الفريمات المرسومة ما زادش 3 ثواني ورا بعض ← محاولة إصلاح:
 *  1) seekTo لنفس الموضع (بيفلش الديكودر)  2) فك وإعادة ربط سطح الفيديو  3) الاتنين مع بعض. حد أقصى 3 محاولات للفيديو الواحد + لوج.
 * وكمان: بث من الموبايل (cast) واقف في تحميل أكتر من 20 ثانية ← رسالة «الموبايل فصل أو الشبكة وقعت» بدل شاشة سودا من غير تفسير.
 * بيشتغل على كل مسارات التشغيل (محلي · لينك · كاست · سجل التلفزيون) لأنه راكب على المشغّل الموحد. ما اتجرّبش على جهاز.
 */
class VideoStallWatch(
    private val act: Activity,
    private val h: Handler,
    private val exo: () -> ExoPlayer?,
    private val surface: () -> SurfaceView?,
    private val cast: Boolean
) {
    private var running = false
    private var lastRendered = -1L
    private var lastPos = 0L
    private var stuck = 0
    private var tries = 0
    private var grace = 0
    private var bufSince = 0L
    private var bufNoted = false
    private var bufKicks = 0   // (v1527) محاولات الـseek التلقائي في نوبة التوقف الحالية
    private var netBuffered = -1L   // (v2344)
    private var netSince = 0L
    private var netKicks = 0
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            try { check() } catch (e: Throwable) { LogStore.err("VideoStallWatch", e) }
            if (running) h.postDelayed(this, 1000L)
        }
    }

    fun start() { if (running) return; running = true; h.postDelayed(tick, 1000L) }
    fun stop() { running = false; h.removeCallbacks(tick) }

    private fun check() {
        if (act.isFinishing || act.isDestroyed) { stop(); return }
        val p = exo() ?: return
        // بث الموبايل واقف في التحميل
        if (cast) {
            if (p.playbackState == Player.STATE_BUFFERING && p.playWhenReady) {
                val now = android.os.SystemClock.elapsedRealtime()
                if (bufSince == 0L) bufSince = now
                // (v1527) الحل اللي علي بيعمله بإيده (seek صغير ← التلفزيون يفتح طلب جديد للموبايل فيرجع يحمّل قدّام) بقى تلقائي:
                // seek للخلف 1.5ث بعد 10/20/30 ثانية توقف — بيكسر الطلب المعلّق ويفتح اتصال Range جديد. حد أقصى 3 للنوبة، وبيترصفّر لما التشغيل يرجع.
                if (bufKicks < 3 && now - bufSince > 10_000L * (bufKicks + 1)) {
                    bufKicks++
                    val back = maxOf(0L, p.currentPosition - 1500L)
                    LogStore.add("📱 البث واقف في التحميل — seek تلقائي صغير لإعادة فتح الطلب ($bufKicks/3)")
                    try { p.seekTo(back) } catch (_: Throwable) {}
                }
                if (!bufNoted && now - bufSince > 20_000L) {
                    bufNoted = true
                    LogStore.add("📱 البث واقف في التحميل بقاله 20 ثانية — الموبايل فصل أو الشبكة وقعت")
                    try { Notice.show(act, "📱 الموبايل فصل أو الشبكة وقعت — لسه بحاول أكمّل", 5000L) } catch (_: Throwable) {}
                }
            } else { bufSince = 0L; bufNoted = false; if (p.playbackState == Player.STATE_READY) bufKicks = 0 }
        }
        // (v2344) فيديو نت واقف في التحميل ومفيش ولا جزء جديد 15ث ← نفتح التحميل من جديد من نفس المكان (stop بيحتفظ بالموضع)
        if (!cast) {
            if (p.playbackState == Player.STATE_BUFFERING && p.playWhenReady && !p.isCurrentMediaItemLive) {
                val now = android.os.SystemClock.elapsedRealtime()
                val b = p.bufferedPosition
                if (netSince == 0L || b != netBuffered) { netBuffered = b; netSince = now }
                else if (netKicks < 3 && now - netSince > 15_000L) {
                    netKicks++; netSince = now
                    LogStore.add("🌐 التحميل واقف — بفتحه من جديد من نفس المكان ($netKicks/3)")
                    p.stop(); p.prepare()
                }
            } else { netSince = 0L; if (p.playbackState == Player.STATE_READY) netKicks = 0 }
        }
        if (!p.isPlaying || p.videoFormat == null) { stuck = 0; lastRendered = -1L; return }
        val dc = p.videoDecoderCounters ?: return
        dc.ensureUpdated()
        val rendered = dc.renderedOutputBufferCount.toLong()
        val pos = p.currentPosition
        if (grace > 0) { grace--; lastRendered = rendered; lastPos = pos; return }
        if (lastRendered >= 0L && rendered != lastRendered) {   // اتعرض فريم: كل حاجة تمام
            stuck = 0
            if (rendered - lastRendered > 20L) tries = 0
        } else if (lastRendered >= 0L && pos - lastPos >= 700L) {
            stuck++
        }
        lastRendered = rendered; lastPos = pos
        if (stuck >= 3 && tries < 3) {
            stuck = 0; tries++; grace = 4
            val sv = surface()
            LogStore.add("🖼 الصورة واقفة والصوت شغّال @" + (pos / 1000L) + "ث — محاولة إصلاح " + tries + "/3" + (if (tries == 1) " (seek)" else if (tries == 2) " (إعادة ربط السطح)" else " (الاتنين)"))
            if (tries != 2) p.seekTo(pos)
            if (tries >= 2 && sv != null) { p.clearVideoSurfaceView(sv); p.setVideoSurfaceView(sv) }
            if (tries == 3) try { Notice.show(act, "⚠ الصورة واقفة والصوت شغّال — جرّبت أصلّحها 3 مرات", 4000L) } catch (_: Throwable) {}
        }
    }
}
