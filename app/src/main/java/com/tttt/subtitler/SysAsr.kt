package com.tttt.subtitler

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.MediaExtractor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * (v2066/v2067) قلب التفريغ بخدمة التعرّف على الكلام المدمجة في أندرويد 13+ (نفس خدمة الكيبورد).
 * الخدمة بترجّع نص بس من غير توقيت، فبنقسم الصوت على فترات الكلام الفعلية (Speech.activeSpans)
 * وكل فترة بتتبعت للخدمة لوحدها كملف PCM، والتوقيت = حدود الفترة نفسها.
 */
object SysAsr {
    const val RATE = 16000
    private const val SEC = 30.0
    private const val MAXSEG = 10.0
    @Volatile private var busy = false

    /** فترة كلام: s/e بالثواني نسبة لبداية الصوت، والنص أو كود الخطأ بعد التفريغ */
    class Piece(val s: Double, val e: Double) {
        @Volatile var text = ""; @Volatile var err = 0
        /** تشخيص: مستوى الصوت المتبعت (0..1) · الخدمة سمعت بداية كلام؟ · أعلى RMS سمعته (dB) · نص جزئي · الزمن */
        @Volatile var feed = 0.0; @Volatile var began = false; @Volatile var rms = -100f; @Volatile var partial = ""; @Volatile var ms = 0L
    }
    /** نتيجة فحص دعم لغة: منزّلة على الجهاز؟ قابلة للتنزيل؟ متاحة أونلاين؟ err = الفحص نفسه فشل */
    class Sup(val installed: Boolean, val downloadable: Boolean, val online: Boolean, val err: Boolean = false)

    private fun main() = Handler(Looper.getMainLooper())

    /** أكواد اللغات بنفس ترتيب خيارات الإعداد (الأول فاضي = اسألني) */
    val langTags = listOf("", "ar-EG", "en-US", "ja-JP", "ko-KR", "zh-CN", "fr-FR", "es-ES", "de-DE", "tr-TR", "ru-RU", "hi-IN")
    /** اللغة ← اتأكدنا إنها منزّلة على الجهاز (true) ولا هتشتغل أونلاين (false) */
    val onDev = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    fun onDeviceFor(tag: String): Boolean = onDev[tag] ?: true
    /** اللغة المثبتة في الإعدادات أو العربي لو الإعداد «اسألني» */
    fun testTag(): String = (langTags.getOrNull(EngineCfg("sysasr").int("lang", 0)) ?: "").ifEmpty { "ar-EG" }
    /** الزرار التجريبي: 30 ثانية من مكان التشغيل بلغة الإعداد */
    fun testHere(act: Activity, uri: Uri?, url: String?, hdr: Map<String, String>, fromMs: Long) = test(act, uri, url, hdr, fromMs, testTag(), onDeviceFor(testTag()))

    fun make(ctx: Context, onDevice: Boolean): SpeechRecognizer =
        if (onDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        else SpeechRecognizer.createSpeechRecognizer(ctx)

    private fun has(l: List<String>?, tag: String): Boolean {
        val p = tag.substringBefore('-')
        return l?.any { it.equals(tag, true) || it.substringBefore('-').equals(p, true) } == true
    }

    /** فحص دعم اللغة (أندرويد 13+): الكولباك على الخيط الرئيسي */
    @android.annotation.TargetApi(33)
    fun check(ctx: Context, tag: String, cb: (Sup) -> Unit) {
        main().post {
            var r: SpeechRecognizer? = null
            try {
                val rr = make(ctx, true); r = rr
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                rr.checkRecognitionSupport(intent, ctx.mainExecutor, object : RecognitionSupportCallback {
                    override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                        val s = recognitionSupport
                        val res = Sup(has(s.installedOnDeviceLanguages, tag), has(s.supportedOnDeviceLanguages, tag) || has(s.pendingOnDeviceLanguages, tag), has(s.onlineLanguages, tag))
                        try { rr.destroy() } catch (_: Throwable) {}
                        cb(res)
                    }
                    override fun onError(error: Int) { try { rr.destroy() } catch (_: Throwable) {}; cb(Sup(false, false, false, true)) }
                })
            } catch (e: Throwable) {
                LogStore.err("SysAsr:check", e)
                try { r?.destroy() } catch (_: Throwable) {}
                cb(Sup(false, false, false, true))
            }
        }
    }

    /** تنزيل موديل اللغة على الجهاز: التقدم والنجاح بس من أندرويد 14؛ على 13 بيبدأ في الخلفية (onBg) */
    @android.annotation.TargetApi(34)
    fun download(ctx: Context, tag: String, onPct: (Int) -> Unit, onOk: () -> Unit, onFail: (String) -> Unit, onBg: () -> Unit) {
        main().post {
            try {
                if (!(Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx))) { onFail("خدمة التعرّف على الجهاز مابتدعمش تنزيل الموديل"); return@post }
                val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                if (Build.VERSION.SDK_INT >= 34) {
                    r.triggerModelDownload(intent, ctx.mainExecutor, object : ModelDownloadListener {
                        override fun onProgress(completedPercent: Int) { onPct(completedPercent) }
                        override fun onSuccess() { try { r.destroy() } catch (_: Throwable) {}; onOk() }
                        override fun onScheduled() { onBg() }
                        override fun onError(error: Int) { try { r.destroy() } catch (_: Throwable) {}; onFail("كود $error") }
                    })
                } else {
                    r.triggerModelDownload(intent)
                    main().postDelayed({ try { r.destroy() } catch (_: Throwable) {} }, 4000L)
                    onBg()
                }
            } catch (e: Throwable) { LogStore.err("SysAsr:download", e); onFail(e.message ?: "فشل") }
        }
    }

    /** فترات الكلام (حد أقصى 10ث للفترة) — لو الكاشف ماطلعش حاجة نقسم كل 8ث */
    fun split(wav: ByteArray): List<Piece> {
        val dur = (wav.size - 44) / (RATE * 2.0)
        val out = ArrayList<Piece>()
        val spans = Speech.activeSpans(wav)
        if (spans != null) {
            for (sp in spans) {
                var s = maxOf(0.0, sp[0] - 0.2)
                val e = minOf(dur, sp[1] + 0.2)
                if (e - s < 0.4) continue
                while (e - s > MAXSEG) { out.add(Piece(s, s + MAXSEG)); s += MAXSEG }
                if (e - s >= 0.4) out.add(Piece(s, e))
            }
        }
        if (out.isEmpty()) { var s = 0.0; while (s < dur) { out.add(Piece(s, minOf(dur, s + 8.0))); s += 8.0 } }
        return out
    }

    private fun cut(ctx: Context, wav: ByteArray, pieces: List<Piece>): Pair<File, List<File>> {
        val dir = File(ctx.cacheDir, "sysasr/" + System.nanoTime()).also { it.mkdirs() }
        val out = ArrayList<File>()
        for ((k, sg) in pieces.withIndex()) {
            val i0 = 44 + (sg.s * RATE).toInt() * 2
            val i1 = minOf(wav.size, 44 + (sg.e * RATE).toInt() * 2)
            val f = File(dir, "seg$k.pcm")
            f.outputStream().use { it.write(wav, i0, maxOf(0, i1 - i0)) }
            try {
                var sq = 0.0; var n = 0; var o = i0
                while (o + 1 < i1) { val v = ((wav[o + 1].toInt() shl 8) or (wav[o].toInt() and 0xFF)).toShort().toInt() / 32768.0; sq += v * v; n++; o += 2 }
                sg.feed = if (n > 0) Math.sqrt(sq / n) else 0.0
            } catch (_: Throwable) {}
            out.add(f)
        }
        return dir to out
    }

    /** سطر تشخيص: هل الخدمة سمعت الصوت المتبعت ولا لأ */
    fun diag(pieces: List<Piece>): String {
        if (pieces.isEmpty()) return ""
        val began = pieces.count { it.began }
        val feed = pieces.maxOf { it.feed }
        val rms = pieces.maxOf { it.rms }
        return "🔎 تشخيص: الخدمة سمعت كلام في $began من ${pieces.size} فترة · أعلى مستوى صوت اتبعت ${"%.3f".format(feed)} · أعلى RMS سمعته الخدمة ${"%.1f".format(rms)}dB · نص جزئي في ${pieces.count { it.partial.isNotBlank() }}"
    }

    /** يفرّغ WAV 16k مونو (من خيط خلفي): بيحجز الخيط لحد ما كل الفترات تخلص. بيرجّع الفترات بنصوصها/أكواد أخطائها */
    fun recognizeBlocking(ctx: Context, wav: ByteArray, tag: String, onDevice: Boolean, log: (String) -> Unit): List<Piece> {
        val pieces = split(wav)
        val (dir, files) = cut(ctx, wav, pieces)
        val latch = CountDownLatch(1)
        val seq = Seq(ctx, pieces, files, tag, onDevice) { latch.countDown() }
        try {
            main().post { seq.start() }
            if (!latch.await(pieces.size * 22L + 20L, TimeUnit.SECONDS)) log("⏱ خدمة التعرّف اتأخرت — كملت بالموجود")
        } finally {
            main().post { seq.abort() }
            try { dir.deleteRecursively() } catch (_: Throwable) {}
        }
        return pieces
    }

    /** تفريغ فترة ورا فترة على الخيط الرئيسي (SpeechRecognizer لازم يتبني ويتنده على Looper واحد) */
    class Seq(private val ctx: Context, private val pieces: List<Piece>, private val files: List<File>, private val tag: String, private val onDevice: Boolean, private val done: () -> Unit) : RecognitionListener {
        private val h = Handler(Looper.getMainLooper())
        private var sr: SpeechRecognizer? = null
        private var pfd: ParcelFileDescriptor? = null
        private var i = -1
        private var settled = false
        private var t0p = 0L
        @Volatile private var dead = false
        private val timeout = Runnable { settle("", -1) }

        fun start() {
            try {
                val r = make(ctx, onDevice); sr = r
                r.setRecognitionListener(this)
                next()
            } catch (e: Throwable) { LogStore.err("SysAsr:create", e); end() }
        }

        fun abort() { if (dead) return; dead = true; h.removeCallbacks(timeout); closePfd(); try { sr?.destroy() } catch (_: Throwable) {}; sr = null }

        private fun end() { abort(); done() }
        private fun closePfd() { try { pfd?.close() } catch (_: Throwable) {}; pfd = null }

        private fun next() {
            if (dead) return
            closePfd(); h.removeCallbacks(timeout)
            i++
            if (i >= pieces.size) { end(); return }
            settled = false; t0p = System.currentTimeMillis()
            try {
                pfd = ParcelFileDescriptor.open(files[i], ParcelFileDescriptor.MODE_READ_ONLY)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, onDevice)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    .putExtra("android.speech.extra.AUDIO_SOURCE", pfd)
                    .putExtra("android.speech.extra.AUDIO_SOURCE_SAMPLING_RATE", RATE)
                    .putExtra("android.speech.extra.AUDIO_SOURCE_CHANNEL_COUNT", 1)
                    .putExtra("android.speech.extra.AUDIO_SOURCE_ENCODING", AudioFormat.ENCODING_PCM_16BIT)
                h.postDelayed(timeout, 20000L)
                sr?.startListening(intent)
            } catch (e: Throwable) { LogStore.err("SysAsr:start", e); pieces[i].err = -2; h.post { next() } }
        }

        private fun settle(text: String, err: Int) {
            if (settled || dead) return
            settled = true
            if (i in pieces.indices) {
                val p = pieces[i]
                p.ms = System.currentTimeMillis() - t0p
                p.text = if (text.isBlank() && p.partial.isNotBlank()) p.partial else text   // نص جزئي أحسن من لا شيء
                p.err = err
            }
            try { sr?.cancel() } catch (_: Throwable) {}
            h.post { next() }
        }

        override fun onResults(results: Bundle?) { settle(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: "", 0) }
        override fun onError(error: Int) { settle("", error) }
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { pieces.getOrNull(i)?.began = true }
        override fun onRmsChanged(rmsdB: Float) { pieces.getOrNull(i)?.let { if (rmsdB > it.rms) it.rms = rmsdB } }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partialResults: Bundle?) { val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""; if (t.isNotBlank()) pieces.getOrNull(i)?.partial = t }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    // ===== الزرار التجريبي (30 ثانية من مكان التشغيل) =====

    fun test(act: Activity, uri: Uri?, url: String?, hdr: Map<String, String>, fromMs: Long, tag: String, onDevice: Boolean) {
        if (busy) { Notice.show(act, "⏳ التجربة شغالة لسه", 2000L); return }
        if (Build.VERSION.SDK_INT < 33) { Notice.show(act, "⚠ الميزة دي محتاجة أندرويد 13 أو أحدث", 3200L); return }
        if (!ensureMic(act)) return
        if (!SpeechRecognizer.isRecognitionAvailable(act)) { Notice.show(act, "⚠ مفيش خدمة تعرّف على الكلام على الجهاز ده", 3200L); return }
        busy = true
        Notice.show(act, "⏳ بجهّز 30 ثانية من مكانك…", 2200L)
        Thread {
            try {
                val t0 = System.currentTimeMillis()
                val wav = pull(act, uri, url, hdr, fromMs)
                val pieces = split(wav)
                val (dir, files) = cut(act, wav, pieces)
                act.runOnUiThread {
                    Seq(act, pieces, files, tag, onDevice) {
                        try { dir.deleteRecursively() } catch (_: Throwable) {}
                        busy = false
                        report(act, pieces, fromMs / 1000.0, t0)
                    }.start()
                }
            } catch (e: Throwable) {
                LogStore.err("SysAsr", e); busy = false
                act.runOnUiThread { Notice.show(act, "⚠ فشل سحب الصوت: " + (e.message ?: ""), 3200L) }
            }
        }.start()
    }

    /** صلاحية الميكروفون مطلوبة للخدمة حتى لو الصوت جاي من ملف */
    fun ensureMic(act: Activity): Boolean {
        if (act.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return true
        act.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 7701)
        Notice.show(act, "اسمح بصلاحية الميكروفون وجرّب تاني", 3200L)
        return false
    }

    private fun pull(act: Activity, uri: Uri?, url: String?, hdr: Map<String, String>, fromMs: Long): ByteArray {
        val ex = MediaExtractor()
        try {
            if (uri != null && !uri.toString().startsWith("http")) ex.setDataSource(act, uri, null)
            else ex.setDataSource(url ?: uri.toString(), hdr)
            val ti = Tracks.pick(ex, 0) {}
            val fmt = ex.getTrackFormat(ti)
            ex.selectTrack(ti)
            val startUs = fromMs * 1000L
            val endUs = startUs + (SEC * 1_000_000.0).toLong()
            ex.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val sink = PcmSink(SEC + 2.0, RATE, false)
            Decoder.decode(ex, fmt, startUs, endUs, sink)
            return sink.finish(startUs / 1_000_000.0).bytes
        } finally { try { ex.release() } catch (_: Throwable) {} }
    }

    private fun report(act: Activity, pieces: List<Piece>, base: Double, t0: Long) {
        val secs = (System.currentTimeMillis() - t0) / 1000.0
        val ok = pieces.count { it.text.isNotBlank() }
        val errs = pieces.filter { it.err != 0 && it.text.isBlank() }.map { it.err }.distinct()
        val sb = StringBuilder()
        var n = 0
        for (sg in pieces) {
            if (sg.text.isBlank()) continue
            n++
            sb.append(n).append('\n')
                .append(PlayerLogic.srtTime(((base + sg.s) * 1000).toLong())).append(" --> ")
                .append(PlayerLogic.srtTime(((base + sg.e) * 1000).toLong())).append('\n')
                .append(sg.text).append("\n\n")
        }
        val dg = diag(pieces)
        val head = "طلع نص في $ok من ${pieces.size} مقطع · الوقت الكلي ${"%.1f".format(secs)} ثانية" + (if (errs.isNotEmpty()) " · أكواد خطأ: $errs" else "") + "\n" + dg
        val body = if (sb.isEmpty()) head + "\n\n(مفيش نص — لو الكود 12 أو 13 يبقى موديل اللغة مش موجود على الجهاز)" else head + "\n\n" + sb
        try {
            android.app.AlertDialog.Builder(act).setTitle("تجربة التفريغ بخدمة النظام").setMessage(body)
                .setPositiveButton("نسخ") { _, _ ->
                    try { (act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("srt", sb.toString())) } catch (_: Throwable) {}
                }
                .setNegativeButton("قفل", null).show()
        } catch (e: Throwable) { LogStore.err("SysAsr:dlg", e) }
    }
}
