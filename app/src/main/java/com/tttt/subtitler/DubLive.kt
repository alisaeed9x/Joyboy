package com.tttt.subtitler

import android.app.Activity
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** الدبلجة المباشرة: صوت الفيديو يروح لجيميناي Live Translate ويرجع مدبلج، من غير انتظار الترجمة. */
class DubLive(
    private val act: Activity,
    private val player: () -> PlaybackBackend?,
    private val path: String,
    private val url: String?,
    private val hdr: Map<String, String>,
    private val onFail: (String) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    @Volatile private var on = false
    @Volatile private var gen = 0
    @Volatile private var posMs = 0L
    @Volatile private var playing = false
    @Volatile private var ready = false
    @Volatile private var dead = false
    @Volatile private var useStyle = true
    @Volatile private var ws: WebSocket? = null
    @Volatile private var track: AudioTrack? = null
    private var saved = -1f

    private val ticker = object : Runnable {
        override fun run() {
            if (!on) return
            val p = player()
            if (p != null) {
                val now = p.currentPosition
                val jumped = Math.abs(now - posMs) > 3000L
                posMs = now
                playing = p.isPlaying
                if (saved < 0f) saved = p.volume
                p.volume = saved * (DubSet.duckPct() / 100f).coerceIn(0f, 1f)
                try { if (playing) track?.play() else track?.pause() } catch (_: Throwable) {}
                if (jumped) restart()
            }
            main.postDelayed(this, 200L)
        }
    }

    fun start() {
        if (on) return
        on = true
        posMs = player()?.currentPosition ?: 0L
        restart()
        main.post(ticker)
    }

    fun stop() {
        on = false
        gen++
        main.removeCallbacks(ticker)
        closeSession()
        val p = player()
        if (p != null && saved >= 0f) p.volume = saved
        saved = -1f
    }

    private fun restart() {
        val my = ++gen
        closeSession()
        Thread { run(my) }.apply { isDaemon = true; name = "dub-live" }.start()
    }

    private fun closeSession() {
        ready = false
        try { ws?.close(1000, null) } catch (_: Throwable) {}
        ws = null
        val t = track
        track = null
        try { t?.pause(); t?.flush(); t?.release() } catch (_: Throwable) {}
    }
}
