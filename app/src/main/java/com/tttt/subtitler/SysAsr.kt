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
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.io.File

/**
 * (v2066) تجربة تفريغ بخدمة التعرّف على الكلام المدمجة في أندرويد 13+ (نفس خدمة الكيبورد):
 * بنسحب 30 ثانية من مكان التشغيل، نقسمها على فترات الكلام الفعلية (Speech.activeSpans)،
 * وكل فترة بتتبعت للخدمة لوحدها كملف صوت. التوقيت بيجي من حدود الفترة نفسها (الخدمة مابترجعش توقيت).
 */
object SysAsr {
    private const val SEC = 30.0
    private const val MAXSEG = 10.0
    private const val RATE = 16000
    private var busy = false

    private class Seg(val s: Double, val e: Double) { var text = ""; var err = 0 }

    fun test(act: Activity, uri: Uri?, url: String?, hdr: Map<String, String>, fromMs: Long) {
        if (busy) { Notice.show(act, "⏳ التجربة شغالة لسه", 2000L); return }
        if (Build.VERSION.SDK_INT < 33) { Notice.show(act, "⚠ الميزة دي محتاجة أندرويد 13 أو أحدث", 3200L); return }
        if (act.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            act.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 7701)
            Notice.show(act, "اسمح بصلاحية الميكروفون وجرّب تاني", 3200L); return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(act)) { Notice.show(act, "⚠ مفيش خدمة تعرّف على الكلام على الجهاز ده", 3200L); return }
        busy = true
        Notice.show(act, "⏳ بجهّز 30 ثانية من مكانك…", 2200L)
        Thread {
            try {
                val t0 = System.currentTimeMillis()
                val wav = pull(act, uri, url, hdr, fromMs)
                val segs = split(wav)
                val files = cut(act, wav, segs)
                act.runOnUiThread { Runner(act, segs, files, fromMs / 1000.0, t0).start() }
            } catch (e: Throwable) {
                LogStore.err("SysAsr", e); busy = false
                act.runOnUiThread { Notice.show(act, "⚠ فشل سحب الصوت: " + (e.message ?: ""), 3200L) }
            }
        }.start()
    }

    /** 30 ثانية WAV 16k مونو من المكان المطلوب */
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

    /** فترات الكلام (بحد أقصى 10ث للفترة) — لو الـVAD ماطلعش حاجة نقسم كل 8ث */
    private fun split(wav: ByteArray): List<Seg> {
        val dur = (wav.size - 44) / (RATE * 2.0)
        val out = ArrayList<Seg>()
        val spans = Speech.activeSpans(wav)
        if (spans != null) {
            for (sp in spans) {
                var s = maxOf(0.0, sp[0] - 0.2)
                val e = minOf(dur, sp[1] + 0.2)
                if (e - s < 0.4) continue
                while (e - s > MAXSEG) { out.add(Seg(s, s + MAXSEG)); s += MAXSEG }
                if (e - s >= 0.4) out.add(Seg(s, e))
            }
        }
        if (out.isEmpty()) { var s = 0.0; while (s < dur) { out.add(Seg(s, minOf(dur, s + 8.0))); s += 8.0 } }
        return out
    }

    private fun cut(act: Activity, wav: ByteArray, segs: List<Seg>): List<File> {
        val dir = File(act.cacheDir, "sysasr").also { it.mkdirs() }
        dir.listFiles()?.forEach { try { it.delete() } catch (_: Throwable) {} }
        val out = ArrayList<File>()
        for ((k, sg) in segs.withIndex()) {
            val i0 = 44 + (sg.s * RATE).toInt() * 2
            val i1 = minOf(wav.size, 44 + (sg.e * RATE).toInt() * 2)
            val f = File(dir, "seg$k.pcm")
            f.outputStream().use { it.write(wav, i0, maxOf(0, i1 - i0)) }
            out.add(f)
        }
        return out
    }

    private class Runner(val act: Activity, val segs: List<Seg>, val files: List<File>, val base: Double, val t0: Long) : RecognitionListener {
        val h = Handler(Looper.getMainLooper())
        var sr: SpeechRecognizer? = null
        var pfd: ParcelFileDescriptor? = null
        var i = -1
        var settled = false
        val timeout = Runnable { settle("", -1) }

        fun start() {
            try {
                sr = SpeechRecognizer.createSpeechRecognizer(act)
                sr?.setRecognitionListener(this)
                next()
            } catch (e: Throwable) { LogStore.err("SysAsr:create", e); finish() }
        }

        fun closePfd() { try { pfd?.close() } catch (_: Throwable) {}; pfd = null }

        fun next() {
            closePfd(); h.removeCallbacks(timeout)
            i++
            if (i >= segs.size) { finish(); return }
            settled = false
            try {
                pfd = ParcelFileDescriptor.open(files[i], ParcelFileDescriptor.MODE_READ_ONLY)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    .putExtra("android.speech.extra.AUDIO_SOURCE", pfd)
                    .putExtra("android.speech.extra.AUDIO_SOURCE_SAMPLING_RATE", RATE)
                    .putExtra("android.speech.extra.AUDIO_SOURCE_CHANNEL_COUNT", 1)
                    .putExtra("android.speech.extra.AUDIO_SOURCE_ENCODING", AudioFormat.ENCODING_PCM_16BIT)
                h.postDelayed(timeout, 20000L)
                sr?.startListening(intent)
            } catch (e: Throwable) { LogStore.err("SysAsr:start", e); segs[i].err = -2; h.post { next() } }
        }

        fun settle(text: String, err: Int) {
            if (settled) return
            settled = true
            if (i in segs.indices) { segs[i].text = text; segs[i].err = err }
            try { sr?.cancel() } catch (_: Throwable) {}
            h.post { next() }
        }

        override fun onResults(results: Bundle?) {
            val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
            settle(t, 0)
        }
        override fun onError(error: Int) { settle("", error) }
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        fun finish() {
            closePfd(); h.removeCallbacks(timeout)
            try { sr?.destroy() } catch (_: Throwable) {}
            files.forEach { try { it.delete() } catch (_: Throwable) {} }
            busy = false
            val secs = (System.currentTimeMillis() - t0) / 1000.0
            val ok = segs.count { it.text.isNotBlank() }
            val errs = segs.filter { it.err != 0 && it.text.isBlank() }.map { it.err }.distinct()
            val sb = StringBuilder()
            var n = 0
            for (sg in segs) {
                if (sg.text.isBlank()) continue
                n++
                sb.append(n).append('\n')
                    .append(PlayerLogic.srtTime(((base + sg.s) * 1000).toLong())).append(" --> ")
                    .append(PlayerLogic.srtTime(((base + sg.e) * 1000).toLong())).append('\n')
                    .append(sg.text).append("\n\n")
            }
            val head = "طلع نص في $ok من ${segs.size} مقطع · الوقت الكلي ${"%.1f".format(secs)} ثانية" +
                (if (errs.isNotEmpty()) " · أكواد خطأ: $errs" else "")
            val body = if (sb.isEmpty()) head + "\n\n(مفيش نص — لو الكود 12 أو 13 يبقى موديل العربي مش موجود على الجهاز)" else head + "\n\n" + sb
            LogStore.err("SysAsr:result", RuntimeException(head))
            try {
                android.app.AlertDialog.Builder(act).setTitle("تجربة التفريغ بخدمة النظام").setMessage(body)
                    .setPositiveButton("نسخ") { _, _ ->
                        try { (act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("srt", sb.toString())) } catch (_: Throwable) {}
                    }
                    .setNegativeButton("قفل", null).show()
            } catch (e: Throwable) { LogStore.err("SysAsr:dlg", e) }
        }
    }
}
