package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaFormat
import android.os.Bundle
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.FrameLayout
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit

/** (v2426) التلفزيون: بيعرض شاشة الموبايل أول بأول (من غير تخزين مؤقت). رجوع = قفل */
class MirrorShowActivity : Activity(), SurfaceHolder.Callback {
    private lateinit var root: FrameLayout
    private lateinit var sv: SurfaceView
    @Volatile private var alive = false
    @Volatile private var sock: Socket? = null
    private val audioQ = LinkedBlockingDeque<ByteArray>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_FULLSCREEN)
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }   // إطار فيديو: أسود ثابت
        sv = SurfaceView(this)
        root.addView(sv, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        setContentView(root)
        sv.holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        if (alive) return
        alive = true
        Thread { run(holder) }.apply { isDaemon = true }.start()
        Thread { audio() }.apply { isDaemon = true }.start()
    }
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
    override fun surfaceDestroyed(holder: SurfaceHolder) { stopAll() }

    private fun stopAll() { alive = false; try { sock?.close() } catch (_: Throwable) {}; audioQ.clear() }
    override fun onStop() { super.onStop(); stopAll(); finish() }

    private fun fit(w: Int, h: Int) = runOnUiThread {
        val pw = root.width; val ph = root.height
        if (pw > 0 && ph > 0 && w > 0 && h > 0) {
            val k = minOf(pw.toFloat() / w, ph.toFloat() / h)
            sv.layoutParams = FrameLayout.LayoutParams((w * k).toInt(), (h * k).toInt(), Gravity.CENTER)
        }
    }

    private fun run(holder: SurfaceHolder) {
        var dec: MediaCodec? = null
        var w = 0; var h = 0
        try {
            val s = Socket(); sock = s
            s.tcpNoDelay = true; s.receiveBufferSize = 256 * 1024
            s.connect(InetSocketAddress(intent.getStringExtra("ip"), intent.getIntExtra("port", 0)), 6000)
            DataOutputStream(s.getOutputStream()).apply { writeUTF(intent.getStringExtra("token") ?: ""); flush() }
            val i = DataInputStream(BufferedInputStream(s.getInputStream(), 64 * 1024))
            val info = MediaCodec.BufferInfo()
            fun drain(c: MediaCodec) {
                while (true) { val o = c.dequeueOutputBuffer(info, 0L); if (o >= 0) c.releaseOutputBuffer(o, true) else if (o == MediaCodec.INFO_TRY_AGAIN_LATER) break }
            }
            fun feed(c: MediaCodec, a: ByteArray, flags: Int) {
                var n = -1
                while (alive && n < 0) { n = c.dequeueInputBuffer(4000L); drain(c) }
                if (n < 0) return
                c.getInputBuffer(n)?.apply { clear(); put(a) }
                c.queueInputBuffer(n, 0, a.size, System.nanoTime() / 1000L, flags)
                drain(c)
            }
            while (alive) {
                val type = i.readByte().toInt()
                val len = i.readInt()
                if (len < 0 || len > 8_000_000) break
                val a = ByteArray(len); i.readFully(a)
                when (type) {
                    MirrorWire.SIZE -> { val bb = java.nio.ByteBuffer.wrap(a); w = bb.int; h = bb.int; fit(w, h); try { dec?.release() } catch (_: Throwable) {}; dec = null }
                    MirrorWire.CONFIG -> {
                        try { dec?.release() } catch (_: Throwable) {}
                        val f = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h)
                        f.setInteger("low-latency", 1); f.setInteger(MediaFormat.KEY_PRIORITY, 0)
                        val c = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                        c.configure(f, holder.surface, null, 0); c.start(); dec = c
                        feed(c, a, MediaCodec.BUFFER_FLAG_CODEC_CONFIG)
                    }
                    MirrorWire.VIDEO -> dec?.let { feed(it, a, 0); var t = 0; while (t++ < 4 && i.available() == 0) { Thread.sleep(2); drain(it) } }
                    MirrorWire.AUDIO -> { audioQ.add(a); while (audioQ.size > 8) audioQ.poll() }   // أقصى ٨٠ ملّي تأخير
                }
            }
        } catch (e: Throwable) { if (alive) LogStore.err("Mirror:show", e) }
        try { dec?.stop() } catch (_: Throwable) {}
        try { dec?.release() } catch (_: Throwable) {}
        runOnUiThread { if (!isFinishing) { Notice.show(applicationContext, "🪞 العرض خلص", 2000L); finish() } }
    }

    private fun audio() {
        var t: AudioTrack? = null
        try {
            val fmt = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(MirrorWire.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            val min = AudioTrack.getMinBufferSize(MirrorWire.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            t = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                .setAudioFormat(fmt).setBufferSizeInBytes(maxOf(min, 1920 * 4)).setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY).build()
            t.play()
            while (alive) { val a = audioQ.poll(200, TimeUnit.MILLISECONDS) ?: continue; t.write(a, 0, a.size) }
        } catch (e: Throwable) { LogStore.err("Mirror:play", e) }
        try { t?.release() } catch (_: Throwable) {}
    }
}
