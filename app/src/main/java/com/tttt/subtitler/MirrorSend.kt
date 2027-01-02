package com.tttt.subtitler

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit

/** (v2426 — طلب علي) عرض شاشة الموبايل على التلفزيون. البروتوكول: [نوع 1][طول 4][بيانات] */
object MirrorWire { const val CONFIG = 0; const val VIDEO = 1; const val AUDIO = 2; const val SIZE = 3; const val RATE = 48000 }

class MirrorAskActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 81)   // للصوت بس؛ لو اترفض العرض يكمّل صورة
        else ask()
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        ask()
    }
    private fun ask() {
        try { startActivityForResult((getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).createScreenCaptureIntent(), 82) }
        catch (e: Throwable) { LogStore.err("Mirror:ask", e); finish() }
    }
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 82 && resultCode == RESULT_OK && data != null) {
            try { startForegroundService(Intent(this, MirrorService::class.java).putExtra("rc", resultCode).putExtra("data", data)) }
            catch (e: Throwable) { LogStore.err("Mirror:start", e) }
        }
        finish()
    }
}

class MirrorService : Service() {
    companion object {
        @Volatile var running = false
        private const val CH = "screen_mirror"
        private const val NID = 4426
        /** زرار المتصفح: شغّال ← يقف · مش متصل ← وصّل التلفزيون · غير كده ← ابدأ */
        fun toggle(a: Activity) {
            if (running) { stop(a); Notice.show(a, "🪞 وقّفت العرض", 1800L); return }
            if (RemoteClient.current == null) { Notice.show(a, "وصّل التلفزيون الأول وبعدين دوس تاني", 3000L); TvModeFab.railTap(a); return }
            a.startActivity(Intent(a, MirrorAskActivity::class.java))
        }
        fun stop(c: Context) { try { c.stopService(Intent(c, MirrorService::class.java)) } catch (_: Throwable) {} }
    }

    private class Pkt(val type: Int, val data: ByteArray, val key: Boolean = false)

    private val main = Handler(Looper.getMainLooper())
    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    @Volatile private var enc: MediaCodec? = null
    private var rec: AudioRecord? = null
    private var server: ServerSocket? = null
    @Volatile private var sock: Socket? = null
    @Volatile private var alive = false
    @Volatile private var needKey = false
    @Volatile private var gen = 0
    private var w = 0; private var h = 0
    private val out = LinkedBlockingDeque<Pkt>()

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == "stop") { stopSelf(); return START_NOT_STICKY }
        if (running) return START_NOT_STICKY
        startFg()
        val data = intent.getParcelableExtra<Intent>("data") ?: run { stopSelf(); return START_NOT_STICKY }
        try {
            val m = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val p = m.getMediaProjection(intent.getIntExtra("rc", 0), data) ?: throw IllegalStateException("no projection")
            mp = p
            p.registerCallback(object : MediaProjection.Callback() { override fun onStop() { main.post { stopSelf() } } }, main)
            running = true; alive = true
            val srv = ServerSocket(0); server = srv
            val token = UUID.randomUUID().toString()
            Thread { serve(srv, token) }.apply { isDaemon = true }.start()
        } catch (e: Throwable) { fail("ما قدرتش أبدأ العرض: " + (e.message ?: "").take(60), e) }
        return START_NOT_STICKY
    }

    private fun fail(msg: String, e: Throwable? = null) {
        if (e != null) LogStore.err("Mirror:send", e) else LogStore.add("🪞 " + msg)
        main.post { Notice.show(applicationContext, msg, 4000L); stopSelf() }
    }

    private fun serve(srv: ServerSocket, token: String) {
        try {
            val (code, _) = RemoteClient.mirrorCmd(JSONObject().put("port", srv.localPort).put("token", token))
            if (code != 200) { fail(if (code == 404) "حدّث نسخة التلفزيون الأول" else "التلفزيون ما ردّش ($code)"); return }
            srv.soTimeout = 15000
            var s: Socket
            while (true) {   // اللي معاه التوكن بس
                s = srv.accept(); s.soTimeout = 5000
                val t = try { DataInputStream(s.getInputStream()).readUTF() } catch (_: Exception) { "" }
                if (t == token) break
                try { s.close() } catch (_: Exception) {}
            }
            s.tcpNoDelay = true; s.sendBufferSize = 256 * 1024; sock = s
            main.post { try { startCapture() } catch (e: Throwable) { fail("ما قدرتش أصوّر الشاشة", e) } }
            val o = DataOutputStream(BufferedOutputStream(s.getOutputStream(), 64 * 1024))
            while (alive) {
                val p = out.poll(500, TimeUnit.MILLISECONDS) ?: continue
                o.writeByte(p.type); o.writeInt(p.data.size); o.write(p.data)
                if (out.isEmpty()) o.flush()
            }
        } catch (e: Throwable) {
            if (alive) fail("العرض على التلفزيون وقف", e)
        }
    }

    /** لو الشبكة اتأخرت: نرمي القديم ونطلب إطار كامل، بدل ما التأخير يتراكم */
    private fun push(p: Pkt) {
        if (p.type == MirrorWire.VIDEO) {
            if (needKey) { if (!p.key) return; needKey = false }
            if (out.size > 8) {
                out.removeAll { it.type == MirrorWire.VIDEO || it.type == MirrorWire.AUDIO }
                if (!p.key) { needKey = true; try { enc?.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) }) } catch (_: Exception) {}; return }
            }
        }
        out.add(p)
    }

    @Suppress("DEPRECATION")
    private fun screenSize(): Triple<Int, Int, Int> {
        val dm = android.util.DisplayMetrics()
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(dm)
        val k = minOf(1f, 1920f / maxOf(dm.widthPixels, dm.heightPixels))
        return Triple((dm.widthPixels * k).toInt() / 16 * 16, (dm.heightPixels * k).toInt() / 16 * 16, dm.densityDpi)
    }

    private fun startCapture() {
        val p = mp ?: return
        startEncoder(p)
        if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startAudio(p)
        Notice.show(applicationContext, "🪞 شاشتك ظاهرة على التلفزيون", 2500L)
    }

    private fun startEncoder(p: MediaProjection) {
        val (nw, nh, dpi) = screenSize()
        w = nw; h = nh
        val f = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 10_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, 60)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100_000L)
            setInteger(MediaFormat.KEY_PRIORITY, 0)
            setInteger("latency", 0)
            setFloat("max-fps-to-encoder", 60f)
        }
        val c = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = c.createInputSurface()
        c.start(); enc = c
        out.removeAll { it.type == MirrorWire.VIDEO }; needKey = false
        push(Pkt(MirrorWire.SIZE, java.nio.ByteBuffer.allocate(8).putInt(w).putInt(h).array()))
        val v = vd
        if (v == null) vd = p.createVirtualDisplay("joy-mirror", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null)
        else { v.resize(w, h, dpi); v.surface = surface }
        val my = ++gen
        Thread {
            val info = MediaCodec.BufferInfo()
            try {
                while (alive && my == gen) {
                    val i = c.dequeueOutputBuffer(info, 10_000L)
                    if (i < 0) continue
                    val b = c.getOutputBuffer(i)
                    if (b != null && info.size > 0) {
                        val a = ByteArray(info.size); b.position(info.offset); b.get(a)
                        val cfg = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                        push(Pkt(if (cfg) MirrorWire.CONFIG else MirrorWire.VIDEO, a, info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0))
                    }
                    c.releaseOutputBuffer(i, false)
                }
            } catch (e: Throwable) { if (alive && my == gen) LogStore.err("Mirror:enc", e) }
            try { c.stop() } catch (_: Throwable) {}
            try { c.release() } catch (_: Throwable) {}
            try { surface.release() } catch (_: Throwable) {}
        }.apply { isDaemon = true }.start()
    }

    private fun startAudio(p: MediaProjection) {
        if (Build.VERSION.SDK_INT < 29) return
        try {
            val cfg = AudioPlaybackCaptureConfiguration.Builder(p)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build()
            val fmt = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(MirrorWire.RATE).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build()
            val r = AudioRecord.Builder().setAudioFormat(fmt).setBufferSizeInBytes(1920 * 8).setAudioPlaybackCaptureConfig(cfg).build()
            r.startRecording(); rec = r
            Thread {
                val b = ByteArray(1920)   // ١٠ ملّي ثانية
                try { while (alive) { val n = r.read(b, 0, b.size); if (n > 0) push(Pkt(MirrorWire.AUDIO, b.copyOf(n))) else if (n < 0) break } }
                catch (e: Throwable) { if (alive) LogStore.err("Mirror:audio", e) }
            }.apply { isDaemon = true }.start()
        } catch (e: Throwable) { LogStore.err("Mirror:audioStart", e) }   // من غير صوت
    }

    override fun onConfigurationChanged(c: Configuration) {   // لف الموبايل
        super.onConfigurationChanged(c)
        val p = mp ?: return
        if (vd == null) return
        main.postDelayed({ if (alive) try { val s = screenSize(); if (s.first != w || s.second != h) startEncoder(p) } catch (e: Throwable) { LogStore.err("Mirror:rotate", e) } }, 250L)
    }

    private fun startFg() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH, "عرض الشاشة على التلفزيون", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getService(this, 2, Intent(this, MirrorService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(this, CH).setContentTitle("🪞 شاشتك ظاهرة على التلفزيون").setSmallIcon(R.drawable.ic_stat_sub).setOngoing(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف", pi).build()).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) else startForeground(NID, n)
    }

    override fun onDestroy() {
        alive = false; running = false; gen++
        try { sock?.close() } catch (_: Throwable) {}
        try { server?.close() } catch (_: Throwable) {}
        try { rec?.stop(); rec?.release() } catch (_: Throwable) {}
        try { vd?.release() } catch (_: Throwable) {}
        try { mp?.stop() } catch (_: Throwable) {}
        out.clear()
        super.onDestroy()
    }
}
