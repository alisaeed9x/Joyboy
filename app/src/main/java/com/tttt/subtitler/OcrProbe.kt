package com.tttt.subtitler

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * (v1749 — قرار علي/الوسيط ١:٥٠ص) عزل تهيئة OCR في عملية منفصلة (:ocrprobe): كراش nLoad النيتف على Infinix/MediaTek بيقفل التطبيق حتى في الوضع الآمن.
 * قبل ما التطبيق الرئيسي يفتح الموديل بنفسه، العملية الجانبية بتجرّب نفس التهيئة (نفس المسارات ونفس وضع الأمان) وبتفرّغ الموديل وترد: نجحت / فشلت بسبب / ماتت.
 * لو ماتت العملية الجانبية (كراش نيتف) التطبيق الرئيسي بيفضل حي وOCR بيتعطّل برسالة واضحة. الـOCR نفسه (nRun) بيفضل في العملية الرئيسية زي ما هو.
 */
class OcrProbeService : Service() {
    private val handler = Handler(Looper.getMainLooper()) { m ->
        if (m.what == OcrProbe.MSG_LOAD) {
            val b = m.data
            var ok = 0; var err = ""
            try {
                if (!OcrLib.ensure()) err = "مكتبة الجسر مش متاحة"
                else {
                    val h = OcrLib.nLoad((b.getString("ld", "") ?: ""), (b.getString("det", "") ?: ""), (b.getString("rec", "") ?: ""), (b.getString("dict", "") ?: ""), b.getInt("safe", 1))
                    if (h != 0L) { ok = 1; try { OcrLib.nFree(h) } catch (_: Throwable) {} }
                    else err = try { SvLib.nLastErr() } catch (_: Throwable) { "" }
                }
            } catch (t: Throwable) { err = t.javaClass.simpleName + " " + (t.message ?: "").take(80) }
            try {
                val r = Message.obtain(null, OcrProbe.MSG_RESULT, ok, 0)
                r.data = Bundle().apply { putString("err", err) }
                m.replyTo?.send(r)
            } catch (_: Throwable) {}
        }
        true
    }
    private val messenger = Messenger(handler)
    override fun onBind(i: Intent?): IBinder = messenger.binder
}

object OcrProbe {
    const val MSG_LOAD = 1
    const val MSG_RESULT = 2

    /** النتيجة: ok = التهيئة نجحت في العملية الجانبية؛ crashed = العملية ماتت (كراش نيتف)؛ err = السبب لو فشلت. */
    class Res(val ok: Boolean, val crashed: Boolean, val err: String)

    /** بيتنادى من خيط خلفية بس (بيستنى لحد ٤٥ ثانية). على الخيط الرئيسي بيرجع null = متجرّبش (السلوك القديم). */
    fun run(ld: String, det: String, rec: String, dict: String, safe: Int): Res? {
        if (Looper.myLooper() == Looper.getMainLooper()) return null
        val ctx: Context = MlKitTr.appCtx ?: return null
        val latch = CountDownLatch(1)
        val resRef = java.util.concurrent.atomic.AtomicReference<Res?>(null)
        val replyH = Handler(Looper.getMainLooper()) { m ->
            if (m.what == MSG_RESULT) { resRef.set(Res(m.arg1 == 1, false, m.data?.getString("err", "") ?: "")); latch.countDown() }
            true
        }
        val conn = object : ServiceConnection {
            override fun onServiceConnected(n: ComponentName?, b: IBinder?) {
                try {
                    val msg = Message.obtain(null, MSG_LOAD)
                    msg.data = Bundle().apply { putString("ld", ld); putString("det", det); putString("rec", rec); putString("dict", dict); putInt("safe", safe) }
                    msg.replyTo = Messenger(replyH)
                    Messenger(b!!).send(msg)
                } catch (t: Throwable) { resRef.set(Res(false, false, "إرسال للعملية الجانبية فشل: " + (t.message ?: "").take(60))); latch.countDown() }
            }
            override fun onServiceDisconnected(n: ComponentName?) { if (resRef.compareAndSet(null, Res(false, true, "العملية الجانبية ماتت أثناء التهيئة"))) latch.countDown() }
            override fun onBindingDied(n: ComponentName?) { if (resRef.compareAndSet(null, Res(false, true, "العملية الجانبية ماتت أثناء التهيئة"))) latch.countDown() }
        }
        val bound = try { ctx.bindService(Intent(ctx, OcrProbeService::class.java), conn, Context.BIND_AUTO_CREATE) } catch (_: Throwable) { false }
        if (!bound) return null
        try { latch.await(45, TimeUnit.SECONDS) } catch (_: InterruptedException) {}
        try { ctx.unbindService(conn) } catch (_: Throwable) {}
        return resRef.get() ?: Res(false, true, "العملية الجانبية ما ردّتش خلال ٤٥ ثانية")
    }
}
