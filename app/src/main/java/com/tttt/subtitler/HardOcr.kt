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
        MlOcr.resetAuto()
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

    /** (v1754) وضع «الشاشة كلها»: كل كتلة نص بموضعها على الفيديو كله (مش الشريط التحتاني بس) · (v1756) carried = قطعة مكمّلة لنص عدّى حدّ الدقيقة */
    class ScreenFr(val start: Double, var end: Double, val blocks: List<MlOcr.Blk>, val carried: Boolean = false)
    /** (v1756) نتيجة دفعة دقيقة واحدة [a,b] بالثواني: نجحت (ok) ولا فشلت، وعدّادات اللوج */
    class Batch(val a: Double, val b: Double, val frames: List<ScreenFr>, val ok: Boolean, val texts: Int, val calls: Int, val failed: Int, val err: String)
    class ScreenResult(val error: String, val batches: Int, val okBatches: Int)

    private fun keyOf(b: List<MlOcr.Blk>): String = b.joinToString("|") { norm(it.text) }
    private fun sameKey(a: String, b: String): Boolean = a == b || (a.isNotEmpty() && b.isNotEmpty() && (a.contains(b) || b.contains(a)) && Math.abs(a.length - b.length) <= 3)

    /**
     * (v1756 — بطلب علي) قراءة تدريجية: دفعات دقيقة-بدقيقة بادئة من مكان التشغيل (startAt) لآخر الفيديو وبعدين من الأول للمكان ده. كل دفعة بتتسلّم لـonBatch أول ما تخلص عشان تترجم وتظهر على طول.
     * التوقيت: عينة كل stepSec، ولما النص يتغيّر بين عينتين بنقسم الفاصل نصفين مرتين (≈ربع ثانية دقة) لبداية ونهاية مظبوطين. النص اللي بيعدّي حدّ الدقيقة بيتكمّل في الدفعة اللي بعدها (من غير وميض).
     * progress(ثانية حالية، بداية الدفعة، نهايتها) · cancel بيوقف بين الفريمات.
     */
    fun runScreen(ctx: Context, uri: Uri, durSec: Double, stepSec: Double, startAt: Double, chunkSec: Double, cancel: () -> Boolean, progress: (Double, Double, Double) -> Unit, onBatch: (Batch) -> Unit): ScreenResult {
        val r = MediaMetadataRetriever()
        try { r.setDataSource(ctx, uri) } catch (_: Throwable) { try { r.setDataSource(uri.toString(), HashMap<String, String>()) } catch (e: Throwable) { return ScreenResult("ما قدرتش أفتح الفيديو للقراءة (" + (e.message ?: "").take(60) + ")", 0, 0) } }
        MlOcr.resetAuto()
        LogStore.add("🖼 OCR تدريجي: الفيديو اتفتح · المدة " + durSec.toInt() + "ث · دفعة " + chunkSec.toInt() + "ث · بداية من " + startAt.toInt() + "ث")
        val s0 = (Math.floor(startAt / chunkSec) * chunkSec).coerceIn(0.0, durSec)
        val ranges = ArrayList<DoubleArray>()
        var q = s0; while (q < durSec) { ranges.add(doubleArrayOf(q, minOf(q + chunkSec, durSec))); q += chunkSec }
        q = 0.0; while (q < s0) { ranges.add(doubleArrayOf(q, minOf(q + chunkSec, s0))); q += chunkSec }
        var cur: ScreenFr? = null; var curKey = ""
        var prevSig: IntArray? = null; var prevBlocks: List<MlOcr.Blk> = emptyList()
        var lastT = -1.0; var lastEnd = -1.0
        var nb = 0; var okb = 0; var errs = 0
        try {
            for (rg in ranges) {
                if (cancel()) break
                if (rg[0] != lastEnd) { cur = null; curKey = ""; prevSig = null; prevBlocks = emptyList(); lastT = -1.0 }
                val outB = ArrayList<ScreenFr>()
                var calls = 0; var failed = 0; var texts = 0; var fatal = ""
                fun close(end: Double) { val c = cur; if (c != null) { val e = Math.max(end, c.start); if (c.carried || e - c.start >= 0.8) { c.end = e; outB.add(c); texts += c.blocks.size } }; cur = null; curKey = "" }
                fun readAt(tt: Double): List<MlOcr.Blk>? {
                    val fr = try { r.getFrameAtTime((tt * 1_000_000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST) } catch (_: Throwable) { null } ?: return null
                    calls++
                    val rb = MlOcr.readBlocks(fr)
                    if (rb == null) failed++
                    return rb
                }
                var t = rg[0]
                while (t < rg[1] && !cancel()) {
                    progress(t, rg[0], rg[1])
                    val frame = try { r.getFrameAtTime((t * 1_000_000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST) } catch (_: Throwable) { null }
                    if (frame != null) {
                        val sg = sig(frame)
                        var blocks: List<MlOcr.Blk>? = prevBlocks
                        if (!same(prevSig, sg)) {
                            calls++
                            blocks = MlOcr.readBlocks(frame)
                            if (blocks == null) { failed++; errs++; if (errs >= 3) { fatal = "القراءة فشلت 3 مرات ورا بعض"; break } } else errs = 0
                        }
                        if (blocks != null) {
                            prevSig = sg; prevBlocks = blocks
                            val k = keyOf(blocks)
                            if (!sameKey(k, curKey)) {
                                var bt = t
                                if (lastT >= 0.0 && t - lastT > 0.3) {
                                    var lo = lastT; var hi = t
                                    var n = 0
                                    while (n < 2 && !cancel()) {
                                        val mid = (lo + hi) / 2
                                        val mb = readAt(mid) ?: break
                                        if (sameKey(keyOf(mb), curKey)) lo = mid else hi = mid
                                        n++
                                    }
                                    bt = hi
                                }
                                val c0 = cur
                                if (c0 != null) bt = Math.max(bt, c0.start)
                                close(bt)
                                if (blocks.isNotEmpty()) { cur = ScreenFr(bt, bt, blocks); curKey = k }
                            }
                            lastT = t
                        }
                    }
                    t += stepSec
                }
                if (fatal.isEmpty() && cancel()) { nb++; break }
                val endT = if (fatal.isEmpty()) rg[1] else Math.min(t, rg[1])
                val c = cur
                if (c != null) {
                    if (endT - c.start > 0.3) { outB.add(ScreenFr(c.start, endT, c.blocks, c.carried)); texts += c.blocks.size }
                    cur = if (fatal.isEmpty()) ScreenFr(endT, endT, c.blocks, true) else null
                    if (fatal.isNotEmpty()) curKey = ""
                }
                lastEnd = endT
                val ok = fatal.isEmpty() && failed == 0
                nb++; if (ok) okb++
                onBatch(Batch(rg[0], endT, outB, ok, texts, calls, failed, fatal))
                if (fatal.isNotEmpty()) return ScreenResult(fatal, nb, okb)
            }
        } finally { try { r.release() } catch (_: Throwable) {} }
        return ScreenResult("", nb, okb)
    }
}
