package com.tttt.subtitler

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri

/**
 * (v1687 — بطلب علي) استخراج الهارد صب (الترجمة المحروقة على الصورة) بالـOCR اللي على الجهاز (RapidOCR من مركز الموديلات):
 * لقطة كل ثانية من الثلث التحتاني للفيديو ← OCR (لو اللقطة شبه اللي قبلها بيعيد نفس النص من غير OCR) ← دمج النصوص المتطابقة المتتالية
 * في سطور بتوقيت. مش محرك: مجرد أداة بتطلّع سطور، والمشغّل بيطبّقها. ما اتجرّبش على جهاز، وبطيء على الفيديوهات الطويلة (لقطة × OCR).
 */
object HardOcr {
    class Result(val cues: List<SubFileTr.Cue>, val error: String, val frames: Int = 0, val reads: Int = 0)   // (v1694 — بطلب علي) frames/reads: قياس فعلي — كام فريم اتبصّ عليه وكام سطر OCR اتقرا

    private fun norm(t: String): String = t.lowercase().filter { it.isLetterOrDigit() }
    private fun sig(b: Bitmap): IntArray {
        val s = Bitmap.createScaledBitmap(b, 32, 8, true)
        val px = IntArray(32 * 8); s.getPixels(px, 0, 32, 0, 0, 32, 8)
        return IntArray(px.size) { i -> val c = px[i]; ((c shr 16 and 255) + (c shr 8 and 255) + (c and 255)) / 3 }
    }
    private fun same(a: IntArray?, b: IntArray): Boolean {
        if (a == null) return false
        var d = 0L; for (i in b.indices) d += Math.abs(a[i] - b[i])
        return d / b.size < 6
    }

    fun run(ctx: Context, uri: Uri, durSec: Double, stepSec: Double, cancel: () -> Boolean, progress: (Int) -> Unit): Result {
        val r = MediaMetadataRetriever()
        try { r.setDataSource(ctx, uri) } catch (_: Throwable) { try { r.setDataSource(uri.toString(), HashMap<String, String>()) } catch (e: Throwable) { return Result(emptyList(), "ما قدرتش أفتح الفيديو للقراءة (" + (e.message ?: "").take(40) + ")") } }
        val out = ArrayList<SubFileTr.Cue>()
        LogStore.add("🔤 OCR: الفيديو اتفتح للقراءة · المدة " + durSec.toInt() + "ث")   // (v1710) تتبّع خطوة-بخطوة: آخر سطر ناجٍ بعد كراش نيتف بيحدد مكان الموت
        var curText = ""; var curNorm = ""; var curStart = 0.0
        var prevSig: IntArray? = null; var prevRead = ""
        var errs = 0; var t = 0.0
        var frames = 0; var reads = 0; var calls = 0; var lastTxt = ""   // (v1752) عدّادات للوج: استدعاءات OCR الفعلية وآخر نص اتقرا
        var lastPct = -1
        fun close(end: Double) {
            if (curNorm.length >= 2 && end - curStart >= 0.8) out.add(SubFileTr.Cue(curStart, end, curText))
            curText = ""; curNorm = ""
        }
        try {
            while (t < durSec && !cancel()) {
                val pct = if (durSec > 0) (t * 100 / durSec).toInt() else 0
                progress(pct)
                if (pct / 5 > lastPct) { lastPct = pct / 5; LogStore.add("📷 OCR: وصل " + (lastPct * 5) + "% · فريم " + frames + " · استدعاء OCR " + calls + " · نصوص مقروءة " + reads + (if (lastTxt.isNotEmpty()) " · آخر نص «" + lastTxt.take(24) + "»" else "")) }   // (v1710) · (v1752) كل ٥٪ بعدّاد النصوص
                val frame = try { r.getFrameAtTime((t * 1_000_000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST) } catch (_: Throwable) { null }
                if (frame != null) {
                    frames++
                    if (frames == 1) LogStore.add("📷 OCR: أول فريم اتسحب — بدء التعرّف")   // (v1710)
                    val top = (frame.height * 0.62).toInt().coerceIn(0, frame.height - 2)
                    val crop = Bitmap.createBitmap(frame, 0, top, frame.width, frame.height - top)
                    val sg = sig(crop)
                    val txt: String
                    if (same(prevSig, sg)) txt = prevRead
                    else {
                        calls++
                        val raw = ToolBox.ocrRead(crop)
                        if (raw.startsWith("⚠")) {
                            errs++
                            if (errs >= 3) { close(t); return Result(out, raw.removePrefix("⚠").trim(), frames, reads) }
                            txt = ""
                        } else { errs = 0; txt = if (raw.startsWith("（")) "" else raw.replace("\n", " ").trim(); if (txt.isNotEmpty()) { reads++; lastTxt = txt } }
                    }
                    prevSig = sg; prevRead = txt
                    val n = norm(txt)
                    if (n != curNorm && !(n.isNotEmpty() && curNorm.isNotEmpty() && (n.contains(curNorm) || curNorm.contains(n)) && Math.abs(n.length - curNorm.length) <= 3)) {
                        close(t)
                        if (n.length >= 2) { curText = txt; curNorm = n; curStart = t }
                    }
                }
                t += stepSec
            }
            close(minOf(t, durSec))
        } finally { try { r.release() } catch (_: Throwable) {} }
        return Result(out, "", frames, reads)
    }
}
