package com.tttt.subtitler

import android.app.Activity
import android.content.Intent
import android.view.TextureView
import androidx.media3.exoplayer.ExoPlayer

/** (v2334) فيديو الموبايل بعد الخروج من المشغّل: نفس المشغّل بيكمّل جوه المشغّل المصغّر. في الذاكرة بس. */
object LocalDock {
    private var exo: ExoPlayer? = null
    private var back: Intent? = null
    private var cardTex: TextureView? = null
    var title = ""; private set
    var ratio = 16f / 9f; private set
    /** لسه نازل من الشاشة الكاملة: الكارت يعمل حركة التصغير مرة واحدة */
    var justDocked = false

    fun has() = exo != null
    fun posMs(): Long = exo?.currentPosition ?: 0L
    fun durMs(): Long = (exo?.duration ?: 0L).coerceAtLeast(0L)
    fun playing(): Boolean = exo?.isPlaying == true

    fun put(p: ExoPlayer, open: Intent, name: String, w: Int, h: Int) {
        close()
        exo = p; back = open; title = name; ratio = if (w > 0 && h > 0) w.toFloat() / h else 16f / 9f; justDocked = true
        TvMiniBar.kick()
    }
    fun lend(t: TextureView) { val p = exo ?: return; if (cardTex !== t) { cardTex = t; try { p.setVideoTextureView(t) } catch (e: Throwable) { LogStore.err("LocalDock:lend", e) } } }
    fun toggle() {
        val p = exo ?: return
        if (p.playbackState == androidx.media3.common.Player.STATE_ENDED) { p.seekTo(0L); p.playWhenReady = true } else p.playWhenReady = !p.playWhenReady
    }
    fun seek(ms: Long) { exo?.seekTo(ms) }
    fun pause() { try { exo?.playWhenReady = false } catch (_: Throwable) {} }
    fun close() {
        val p = exo ?: return
        exo = null; back = null; cardTex = null; justDocked = false
        try { p.release() } catch (e: Throwable) { LogStore.err("LocalDock:close", e) }
    }
    /** رجوع للمشغّل الكامل من نفس الثانية */
    fun expand(a: Activity) {
        val i = back ?: return
        i.putExtra("startms", posMs().coerceAtLeast(1L))
        close()
        // (v2432 — طلب علي) التكبير من المصغّر ليه حركته: من غير حركة أندرويد فوقها
        i.putExtra("noanim", true); i.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
        try { a.startActivity(i); @Suppress("DEPRECATION") a.overridePendingTransition(0, 0) } catch (e: Throwable) { LogStore.err("LocalDock:expand", e) }
    }
}
