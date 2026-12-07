package com.tttt.subtitler

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** نسخة قراءة جاهزة للتشغيل: ملفات الكشف والتعرّف (من مركز الموديلات) + قاموس الحروف (من assets) + أقصى مقاس للكشف */
class PaddleModel(val key: String, val det: File, val rec: File, val dictAsset: String, val maxSide: Int)

/** جلسات ONNX Runtime: بتتفتح بالمسار (مش بتتحمّل في الذاكرة)، وبتتبدّل لما النسخة المختارة تتغيّر */
object PaddleOrt {
    class Sess(val det: OrtSession, val rec: OrtSession, val chars: List<String>)
    private class Loaded(val key: String, val sess: Sess)
    @Volatile private var cur: Loaded? = null
    val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    private fun opts(): OrtSession.SessionOptions {
        val o = OrtSession.SessionOptions()
        o.setIntraOpNumThreads((Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4))
        return o
    }

    /** قاموس CTC: سطر لكل حرف (أول سطر ممكن يكون مسافة عريضة U+3000 فمابنعملش trim) + حرف المسافة في الآخر. الصفر = blank */
    private fun loadDict(asset: String): List<String> {
        val ctx = MlKitTr.appCtx ?: throw java.io.IOException("سياق البرنامج مش جاهز")
        val t = ctx.assets.open(asset).use { it.readBytes() }.toString(Charsets.UTF_8)
        val body = if (t.endsWith("\n")) t.substring(0, t.length - 1) else t
        val out = ArrayList<String>(20000)
        for (ln in body.split('\n')) out.add(ln.removeSuffix("\r"))
        out.add(" ")
        return out
    }

    @Synchronized fun get(m: PaddleModel): Sess {
        val c = cur
        if (c != null && c.key == m.key) return c.sess
        release()
        val chars = loadDict(m.dictAsset)
        val det = env.createSession(m.det.path, opts())
        val rec = try { env.createSession(m.rec.path, opts()) } catch (t: Throwable) { try { det.close() } catch (_: Throwable) {}; throw t }
        val s = Sess(det, rec, chars)
        cur = Loaded(m.key, s)
        return s
    }

    @Synchronized fun release() {
        val c = cur ?: return
        cur = null
        try { c.sess.det.close() } catch (_: Throwable) {}
        try { c.sess.rec.close() } catch (_: Throwable) {}
    }
}

/**
 * قراءة الشبكة بـ PP-OCR (كشف DB + تعرّف CTC) على الجهاز: كل خلية (فريم) بتتقري لوحدها بمقاسها الأصلي ← أسطر بإحداثيات الفريم ←
 * تجميع الأسطر المتراصة في بلوك (ترجمة من سطرين = جملة واحدة) ← دمج الفريمات المتشابهة ← ترجمة عبر TrRouter ← JSON بنفس شكل رد المحركات البصرية.
 * النصوص اللي في شريط الهاردسب (السفلي) بتتعرض كترجمة، وباقي نصوص الشاشة في مكانها. ما اتجرّبش على جهاز.
 */
object PaddleRead {
    @Volatile private var sessScript = ""
    @Volatile private var emptyRun = 0
    fun resetScript() { sessScript = ""; emptyRun = 0 }
    private const val EMPTY_JSON = "{\"texts\":[]}"

    private class Box(val x1: Float, val y1: Float, val x2: Float, val y2: Float)
    private class Line(var text: String, var x1: Float, var y1: Float, var x2: Float, var y2: Float, var conf: Float)
    private class Item(var text: String, var n: String, val cx: Float, val cy: Float, val w: Float, val h: Float) { val frames = java.util.TreeSet<Int>() }

    // ───────── الكشف (DB) ─────────
    /** صور الخلية بمقاسها (مضروب في نسبة ≤ ٢ لحد maxSide) متقرّب لمضاعف ٣٢، BGR، تطبيع ImageNet ← خريطة احتمالات ← صناديق بالمكوّنات المتصلة */
    private fun detect(cell: Bitmap, s: OrtSession, maxSide: Int): List<Box> {
        val w = cell.width; val h = cell.height
        val ratio = minOf(2f, maxSide.toFloat() / maxOf(w, h))
        val nw = maxOf(32, Math.ceil(w * ratio / 32.0).toInt() * 32)
        val nh = maxOf(32, Math.ceil(h * ratio / 32.0).toInt() * 32)
        val scaled = if (nw == w && nh == h) cell else Bitmap.createScaledBitmap(cell, nw, nh, true)
        val px = IntArray(nw * nh)
        scaled.getPixels(px, 0, nw, 0, 0, nw, nh)
        if (scaled !== cell) scaled.recycle()
        val plane = nw * nh
        val data = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val p = px[i]
            val r = ((p shr 16) and 0xFF) / 255f; val g = ((p shr 8) and 0xFF) / 255f; val b = (p and 0xFF) / 255f
            data[i] = (b - 0.485f) / 0.229f
            data[plane + i] = (g - 0.456f) / 0.224f
            data[2 * plane + i] = (r - 0.406f) / 0.225f
        }
        val fb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data); fb.rewind()
        var prob = FloatArray(0); var mh = 0; var mw = 0
        val inName = s.inputNames.iterator().next()
        OnnxTensor.createTensor(PaddleOrt.env, fb, longArrayOf(1, 3, nh.toLong(), nw.toLong())).use { t ->
            s.run(mapOf(inName to t)).use { res ->
                val ot = res.iterator().next().value as OnnxTensor
                val shp = ot.info.shape
                mh = shp[2].toInt(); mw = shp[3].toInt()
                val f = ot.floatBuffer
                prob = FloatArray(f.remaining()); f.get(prob)
            }
        }
        if (mh <= 0 || mw <= 0 || prob.size < mh * mw) return emptyList()
        return boxes(prob, mh, mw, w, h)
    }

    /** PaddleOCR DBPostProcess مبسّط: thresh 0.3 · box_thresh 0.6 · unclip 1.5 · الحد الأدنى للضلع 3 — مكوّنات متصلة ٨ اتجاهات ← مستطيل محيط */
    private fun boxes(prob: FloatArray, mh: Int, mw: Int, origW: Int, origH: Int): List<Box> {
        val thresh = 0.3f; val boxThresh = 0.6f; val unclip = 1.5f
        val n = mh * mw
        val seen = BooleanArray(n)
        val queue = IntArray(n)
        val out = ArrayList<Box>()
        val sx = origW.toFloat() / mw; val sy = origH.toFloat() / mh
        for (start in 0 until n) {
            if (seen[start] || prob[start] <= thresh) continue
            var head = 0; var tail = 0
            queue[tail++] = start; seen[start] = true
            var minX = mw; var maxX = 0; var minY = mh; var maxY = 0; var cnt = 0
            while (head < tail) {
                val cur = queue[head++]
                val cy = cur / mw; val cx = cur % mw
                cnt++
                if (cx < minX) minX = cx; if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy; if (cy > maxY) maxY = cy
                for (dy in -1..1) for (dx in -1..1) {
                    if (dy == 0 && dx == 0) continue
                    val ny = cy + dy; val nx = cx + dx
                    if (ny < 0 || ny >= mh || nx < 0 || nx >= mw) continue
                    val ni = ny * mw + nx
                    if (!seen[ni] && prob[ni] > thresh) { seen[ni] = true; queue[tail++] = ni }
                }
            }
            val bw = maxX - minX + 1; val bh = maxY - minY + 1
            if (minOf(bw, bh) < 3 || cnt < 4) continue
            var sum = 0f
            for (y in minY..maxY) for (x in minX..maxX) sum += prob[y * mw + x]
            if (sum / (bw * bh) < boxThresh) continue
            val d = (bw.toFloat() * bh * unclip) / (2f * (bw + bh))
            val x1 = maxOf(0f, minX - d); val y1 = maxOf(0f, minY - d)
            val x2 = minOf(mw - 1f, maxX + d); val y2 = minOf(mh - 1f, maxY + d)
            out.add(Box(x1 * sx, y1 * sy, x2 * sx, y2 * sy))
        }
        return out
    }

    // ───────── التعرّف (CTC) ─────────
    /** قص الصندوق، ارتفاع ٤٨ بنفس النسبة، عرض أدنى ٣٢٠ بحشو أصفار بعد التطبيع (زي PaddleOCR)، BGR، (x/255-0.5)/0.5 ← أرجح حرف بدون تكرار/blank */
    private fun recognize(cell: Bitmap, b: Box, s: OrtSession, chars: List<String>): Pair<String, Float>? {
        val bw = cell.width; val bh = cell.height
        val l = b.x1.toInt().coerceIn(0, bw - 1); val t = b.y1.toInt().coerceIn(0, bh - 1)
        val r = (Math.ceil(b.x2.toDouble()).toInt() + 1).coerceIn(l + 1, bw)
        val bt = (Math.ceil(b.y2.toDouble()).toInt() + 1).coerceIn(t + 1, bh)
        val cw = r - l; val chh = bt - t
        if (cw < 2 || chh < 2) return null
        val crop = Bitmap.createBitmap(cell, l, t, cw, chh)
        val tw = Math.round(48.0 * cw / chh).toInt().coerceIn(1, 2000)
        val scaled = Bitmap.createScaledBitmap(crop, tw, 48, true)
        val px = IntArray(tw * 48)
        scaled.getPixels(px, 0, tw, 0, 0, tw, 48)
        if (scaled !== crop) scaled.recycle()
        if (crop !== cell) crop.recycle()
        val w = maxOf(320, tw)
        val plane = 48 * w
        val data = FloatArray(3 * plane)
        for (y in 0 until 48) for (x in 0 until tw) {
            val p = px[y * tw + x]
            val idx = y * w + x
            data[idx] = (p and 0xFF) / 127.5f - 1f
            data[plane + idx] = ((p shr 8) and 0xFF) / 127.5f - 1f
            data[2 * plane + idx] = ((p shr 16) and 0xFF) / 127.5f - 1f
        }
        val fb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data); fb.rewind()
        var arr = FloatArray(0); var tt = 0; var cc = 0
        val inName = s.inputNames.iterator().next()
        OnnxTensor.createTensor(PaddleOrt.env, fb, longArrayOf(1, 3, 48, w.toLong())).use { tensor ->
            s.run(mapOf(inName to tensor)).use { res ->
                val ot = res.iterator().next().value as OnnxTensor
                val shp = ot.info.shape
                tt = shp[1].toInt(); cc = shp[2].toInt()
                val f = ot.floatBuffer
                arr = FloatArray(f.remaining()); f.get(arr)
            }
        }
        if (tt <= 0 || cc <= 1 || arr.size < tt * cc) return null
        val sb = StringBuilder()
        var prev = -1; var sumConf = 0f; var n = 0
        for (step in 0 until tt) {
            val off = step * cc
            var best = 0; var bv = arr[off]
            for (c in 1 until cc) { val v = arr[off + c]; if (v > bv) { bv = v; best = c } }
            if (best != 0 && best != prev) { sb.append(chars.getOrElse(best - 1) { "" }); sumConf += bv; n++ }
            prev = best
        }
        if (n == 0) return null
        return sb.toString() to (sumConf / n)
    }

    // ───────── أدوات النص ─────────
    private fun isCjk(c: Char): Boolean { val u = Character.UnicodeScript.of(c.code); return u == Character.UnicodeScript.HAN || u == Character.UnicodeScript.HIRAGANA || u == Character.UnicodeScript.KATAKANA || u == Character.UnicodeScript.HANGUL }
    private fun isLatin(c: Char): Boolean = c.code < 128 && Character.isLetter(c)
    /** قراءة زبالة: أقل من حرفين فعليين، أو لاتيني عشوائي جوه نص آسيوي */
    private fun junk(t: String): Boolean {
        val letters = t.count { Character.isLetter(it) }
        if (letters < 2) return true
        val nonSp = t.count { !it.isWhitespace() }
        if (t.count { it.isLetterOrDigit() } * 2 < nonSp) return true
        val cjk = t.count { isCjk(it) }; val lat = t.count { isLatin(it) }
        return cjk > 0 && lat >= 3 && lat >= cjk * 2
    }
    private fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }
    private fun lev(a: String, b: String): Int {
        var p = IntArray(b.length + 1) { it }; var q = IntArray(b.length + 1)
        for (i in 1..a.length) { q[0] = i; for (j in 1..b.length) q[j] = minOf(p[j] + 1, q[j - 1] + 1, p[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1); val x = p; p = q; q = x }
        return p[b.length]
    }
    private fun similar(a: String, b: String): Boolean {
        if (a == b) return true
        val m = maxOf(a.length, b.length); if (m < 4 || a.isEmpty() || b.isEmpty()) return false
        if (kotlin.math.abs(a.length - b.length) * 4 > m) return false
        return lev(a, b) * 100 / m <= 25
    }
    private val rulerNum = Regex("^[0-9.,:#sS ]{1,8}$")

    private fun count(s: String, kind: String): Int {
        var n = 0
        for (ch in s) { val c = ch.code
            when (kind) {
                "kana" -> if (c in 0x3040..0x30FF) n++
                "hangul" -> if (c in 0xAC00..0xD7A3 || c in 0x1100..0x11FF || c in 0x3130..0x318F) n++
                "han" -> if (c in 0x4E00..0x9FFF) n++
                else -> if ((c in 65..90) || (c in 97..122)) n++
            } }
        return n
    }

    /** لغة المصدر للمترجم: كانا ← ياباني (وبتتثبّت للفيديو)، هانغل ← كوري، هان بس ← صيني (إلا لو الفيديو متثبّت ياباني)، لاتيني ← إنجليزي */
    private fun scriptOf(texts: List<String>): String {
        val all = texts.joinToString(" ")
        val kana = count(all, "kana"); val hangul = count(all, "hangul"); val han = count(all, "han"); val lat = count(all, "latin")
        if (kana >= 2) { sessScript = "ja"; return "ja" }
        if (hangul >= 2) { sessScript = "ko"; return "ko" }
        if (han >= 2 && lat < han * 2) return if (sessScript == "ja") "ja" else "zh"
        if (lat >= 3 && sessScript.isEmpty()) return "en"
        return sessScript.ifEmpty { if (han >= 1) "zh" else if (lat >= 1) "en" else "" }
    }

    /** أسطر الخلية المتراصة (نفس الارتفاع تقريبًا، فجوة صغيرة، متراكبة أفقيًا) بتتجمّع في بلوك واحد — ترجمة السطرين جملة واحدة */
    private fun group(lines: List<Line>, glue: String): List<Line> {
        val sorted = lines.sortedBy { it.y1 }
        val out = ArrayList<Line>()
        for (ln in sorted) {
            var joined = false
            if (out.isNotEmpty()) {
                val a = out[out.size - 1]
                val ha = a.y2 - a.y1; val hb = ln.y2 - ln.y1; val hm = maxOf(ha, hb)
                val gap = ln.y1 - a.y2
                val ov = minOf(a.x2, ln.x2) - maxOf(a.x1, ln.x1)
                val wa = a.x2 - a.x1; val wb = ln.x2 - ln.x1
                val cxa = (a.x1 + a.x2) / 2f; val cxb = (ln.x1 + ln.x2) / 2f
                val sameSize = minOf(ha, hb) >= 0.6f * hm
                val near = gap <= 0.8f * hm && gap >= -0.6f * hm
                val aligned = ov >= 0.3f * minOf(wa, wb) || kotlin.math.abs(cxa - cxb) <= 0.25f * maxOf(wa, wb)
                if (sameSize && near && aligned) {
                    a.text = a.text + glue + ln.text
                    a.x1 = minOf(a.x1, ln.x1); a.y1 = minOf(a.y1, ln.y1); a.x2 = maxOf(a.x2, ln.x2); a.y2 = maxOf(a.y2, ln.y2)
                    a.conf = minOf(a.conf, ln.conf)
                    joined = true
                }
            }
            if (!joined) out.add(Line(ln.text, ln.x1, ln.y1, ln.x2, ln.y2, ln.conf))
        }
        return out
    }

    private fun add(items: ArrayList<Item>, text: String, x: Float, y: Float, w: Float, h: Float, fi: Int) {
        val nn = norm(text)
        if (nn.length < 2) return
        for (it in items) if (kotlin.math.abs(it.cy - y) < 0.07f && kotlin.math.abs(it.cx - x) < 0.3f && similar(it.n, nn)) {
            it.frames.add(fi); if (text.length > it.text.length) { it.text = text; it.n = nn }
            return
        }
        val ni = Item(text, nn, x, y, w, h); ni.frames.add(fi); items.add(ni)
    }

    // ───────── التشغيل ─────────
    fun run(r: LlmReq, m: PaddleModel, engId: String): String {
        val jpg = r.image ?: throw LlmErr(400, "مفيش صورة")
        val bmp = BitmapFactory.decodeByteArray(jpg, 0, jpg.size) ?: throw LlmErr(400, "الصورة تالفة")
        try {
            val t0 = System.currentTimeMillis()
            val sess = try { PaddleOrt.get(m) } catch (e: Throwable) { throw LlmErr(401, "تشغيل PP-OCR فشل: " + (e.message ?: e.javaClass.simpleName).take(120)) }
            val n = Regex("فريم #\\d+ عند").findAll(r.prompt).count()
            // هندسة الشبكة (نفس VisualMode.buildGrid): cols = ceil(sqrt(n*16/9)) · الخلية = العرض + 2×3 إطار + 6 فاصل · الارتفاع + 28 شريط + 2×3 + 6
            val cols = if (n > 0) Math.max(1, Math.ceil(Math.sqrt(n * (16.0 / 9.0))).toInt()) else 1
            val rows = if (n > 0) Math.ceil(n.toDouble() / cols).toInt() else 1
            val cw = if (n > 0) (bmp.width - 6) / cols - 12 else bmp.width
            val ch = if (n > 0) (bmp.height - 6) / rows - 40 else bmp.height
            val grid = n > 0 && cw >= 32 && ch >= 32
            val cells = if (grid) n else 1
            val perCell = ArrayList<Pair<Int, List<Line>>>()
            var rawCount = 0
            var lastW = bmp.width; var lastH = bmp.height   // مقاس الخلية (كل خلايا الشبكة بنفس المقاس) — محلي لأن مفتاحين بيشتغلوا مع بعض
            for (fi in 1..cells) {
                val cell: Bitmap
                if (grid) {
                    val col = (fi - 1) % cols; val row = (fi - 1) / cols
                    val x0 = (6 + col * (cw + 12) + 3).coerceIn(0, bmp.width - 1); val y0 = (6 + row * (ch + 40) + 3).coerceIn(0, bmp.height - 1)
                    val w = minOf(cw, bmp.width - x0); val h = minOf(ch, bmp.height - y0)
                    if (w < 32 || h < 32) continue
                    cell = Bitmap.createBitmap(bmp, x0, y0, w, h)
                } else cell = bmp
                try {
                    val lines = ArrayList<Line>()
                    for (b in detect(cell, sess.det, m.maxSide)) {
                        val rr = recognize(cell, b, sess.rec, sess.chars) ?: continue
                        val tx = rr.first.trim()
                        if (tx.isEmpty() || rr.second < 0.5f) continue
                        if (grid && rulerNum.matches(tx) && (b.y2 < 16f || b.y1 > cell.height - 16f)) continue
                        lines.add(Line(tx, b.x1, b.y1, b.x2, b.y2, rr.second))
                    }
                    rawCount += lines.size
                    if (lines.isNotEmpty()) perCell.add(fi to lines)
                    lastW = cell.width; lastH = cell.height
                } finally { if (cell !== bmp) cell.recycle() }
            }
            val ms = System.currentTimeMillis() - t0
            if (perCell.isEmpty()) {
                LogStore.add("🧿 PP-OCR (" + m.key + "): " + cells + " خلية · صفر أسطر · " + ms + "م.ث")
                emptyRun++; if (emptyRun >= 3) { sessScript = ""; emptyRun = 0 }
                return EMPTY_JSON
            }
            val script = scriptOf(perCell.flatMap { p -> p.second.map { it.text } })
            val glue = if (script == "ja" || script == "zh") "" else " "
            val items = ArrayList<Item>()
            for ((fi, lines) in perCell) {
                val cwF = lastW.toFloat(); val chF = lastH.toFloat()
                for (g in group(lines, glue)) {
                    if (junk(g.text)) continue
                    add(items, g.text, (g.x1 + g.x2) / 2f / cwF, (g.y1 + g.y2) / 2f / chF, (g.x2 - g.x1) / cwF, (g.y2 - g.y1) / chF, fi)
                }
            }
            LogStore.add("🧿 PP-OCR (" + m.key + "): " + cells + " خلية · " + rawCount + " سطر · " + items.size + " نص · " + ms + "م.ث · لغة " + script.ifEmpty { "؟" })
            if (items.isEmpty()) return EMPTY_JSON
            emptyRun = 0
            val src = items.map { it.text }
            val tr = try { TrRouter.translate(src, script.ifEmpty { "auto" }, { msg -> LogStore.add(msg) }, engId, true) } catch (e: Throwable) { throw java.io.IOException("المترجم فشل: " + (e.message ?: e.javaClass.simpleName).take(80)) }
            if (tr.none { !it.isNullOrBlank() }) throw java.io.IOException("المترجم ما رجّعش ترجمة")
            val a = JSONArray()
            for ((i, it) in items.withIndex()) {
                val t = tr.getOrNull(i)?.trim() ?: ""
                if (t.isEmpty()) continue
                val o = JSONObject()
                o.put("original", it.text).put("translated", t).put("lang", script)
                o.put("x", it.cx.toDouble().coerceIn(0.0, 1.0)).put("y", it.cy.toDouble().coerceIn(0.0, 1.0))
                o.put("w", it.w.toDouble().coerceIn(0.03, 1.0)).put("h", it.h.toDouble().coerceIn(0.02, 0.5))
                o.put("has_box", it.cy > 0.62).put("opacity_pct", 80)
                val fa = JSONArray(); for (f in it.frames) fa.put(f)
                o.put("frames", fa)
                a.put(o)
            }
            return JSONObject().put("texts", a).toString()
        } finally { bmp.recycle() }
    }
}
