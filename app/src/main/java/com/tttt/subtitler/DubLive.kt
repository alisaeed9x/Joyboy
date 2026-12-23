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

    private fun run(my: Int) {
        val keys = try { EngineRegistry.ALL.flatMap { it.dubSpeechKeys() }.filter { it.isNotBlank() } } catch (_: Throwable) { emptyList<String>() }
        var tries = 0
        var k = 0
        var sentMs = posMs
        var buf = ByteArray(0)
        var off = 0
        while (on && my == gen) {
            if (!ready) {
                if (keys.isEmpty()) { fail("مفيش مفتاح جيميناي"); return }
                if (tries++ > 5) { fail("الاتصال بجيميناي ما نفعش"); return }
                dead = false
                connect(my, keys[k % keys.size])
                var waited = 0
                while (on && my == gen && !ready && !dead && waited < 80) { Thread.sleep(100); waited++ }
                if (!ready) {
                    try { ws?.cancel() } catch (_: Throwable) {}
                    if (useStyle) useStyle = false else k++
                    continue
                }
                tries = 0
            }
            if (!playing || sentMs > posMs + 1500L) { Thread.sleep(50); continue }
            if (off >= buf.size) {
                buf = try { window(my, sentMs) } catch (e: Throwable) {
                    if (on && my == gen) { LogStore.err("DubLive:decode", e); fail("مقدرتش أقرا صوت الفيديو ده") }
                    return
                }
                off = 0
                if (buf.isEmpty()) { Thread.sleep(500); continue }
            }
            val n = Math.min(3200, buf.size - off)
            val audio = JSONObject().put("mimeType", "audio/pcm;rate=16000").put("data", Base64.encodeToString(buf, off, n, Base64.NO_WRAP))
            if (ws?.send(JSONObject().put("realtimeInput", JSONObject().put("audio", audio)).toString()) != true) { ready = false; continue }
            off += n
            sentMs += n / 32L
            Thread.sleep(20)
        }
    }

    /** ١٠ ثواني من صوت الفيديو كـ PCM 16k مونو */
    private fun window(my: Int, fromMs: Long): ByteArray {
        val from = fromMs / 1000.0
        val local = path.isNotBlank()
        var pcm = KaraokeTool.decodeStereo(act.applicationContext, if (local) Uri.parse(path) else Uri.EMPTY,
            {}, { !on || my != gen }, if (local) null else url, hdr, from, from + 10.0)
        val want = 44100 * 2 * 10
        // الـ seek بيرجع لأقرب نقطة قبل المطلوب: نشيل الزيادة من الأول
        if (pcm.size > want + 44100) pcm = pcm.copyOfRange(pcm.size - want, pcm.size)
        val frames = pcm.size / 2
        val n = (frames * 16000L / 44100L).toInt()
        val out = ByteArray(n * 2)
        for (i in 0 until n) {
            val a = (i * 44100L / 16000L).toInt()
            val b = Math.min(((i + 1) * 44100L / 16000L).toInt(), frames)
            var sum = 0f
            for (j in a until b) sum += (pcm[2 * j] + pcm[2 * j + 1]) / 2f
            val v = (sum / Math.max(b - a, 1) * 32767f).toInt().coerceIn(-32768, 32767)
            out[2 * i] = (v and 255).toByte()
            out[2 * i + 1] = ((v shr 8) and 255).toByte()
        }
        return out
    }

    private fun connect(my: Int, key: String) {
        val req = Request.Builder()
            .url("wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent")
            .header("x-goog-api-key", key).build()
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val gc = JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put("translationConfig", JSONObject().put("targetLanguageCode", "ar").put("echoTargetLanguage", false))
                val setup = JSONObject().put("model", "models/gemini-4-live-translate").put("generationConfig", gc)
                if (useStyle) {
                    val say = if (DubSet.style() == "مصري") "Translate into Egyptian colloquial Arabic and speak with an Egyptian accent."
                        else "Translate into Modern Standard Arabic."
                    setup.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", say))))
                }
                webSocket.send(JSONObject().put("setup", setup).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) { receive(my, text) }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) { receive(my, bytes.utf8()) }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { drop(my, "closed $code"); webSocket.close(1000, null) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { drop(my, "fail " + (response?.code ?: t.javaClass.simpleName)) }
        })
    }

    private fun receive(my: Int, text: String) {
        if (!on || my != gen) return
        try {
            val o = JSONObject(text)
            if (o.has("setupComplete")) { ready = true; return }
            val parts = o.optJSONObject("serverContent")?.optJSONObject("modelTurn")?.optJSONArray("parts") ?: return
            for (i in 0 until parts.length()) {
                val data = parts.getJSONObject(i).optJSONObject("inlineData")?.optString("data") ?: continue
                play(my, Base64.decode(data, Base64.DEFAULT))
            }
        } catch (e: Throwable) { LogStore.err("DubLive:msg", e) }
    }

    private fun drop(my: Int, why: String) {
        if (!on || my != gen) return
        dead = true
        ready = false
        LogStore.add("🎙 دبلجة مباشرة: الاتصال اتقطع · " + why)
    }

    private fun play(my: Int, pcm: ByteArray) {
        if (!on || my != gen || pcm.isEmpty()) return
        val t = track ?: AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(96000)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build().also { track = it; it.play() }
        try { t.write(pcm, 0, pcm.size) } catch (_: Throwable) {}
    }

    private fun fail(why: String) {
        main.post {
            if (!on) return@post
            stop()
            onFail(why)
        }
    }
}
