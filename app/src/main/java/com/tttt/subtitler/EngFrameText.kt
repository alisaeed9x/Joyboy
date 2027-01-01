package com.tttt.subtitler

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** مكان الفيديو (ملف أو رابط مباشر) — AudioSource.mediaLoc() بيرجّعه */
class MediaLoc(val uri: Uri?, val url: String?, val hdr: Map<String, String>)

/**
 * (v1763 — بطلب علي) 🔥 قراءة الهاردسب أوفلاين = محرك بصري (قسم 👁 بصري مش الصوتي): الوضع البصري بياخد الفريمات ويبعتها شبكة صورة واحدة،
 * والمحرك ده بيقرا الشبكة بـ ML Kit Text Recognition (على الجهاز، من غير نت ولا مفاتيح) وبيرجّع نفس شكل رد المحركات البصرية:
 * كل نص بإحداثياته (نسب 0..1) وفريماته. النصوص اللي في شريط الهاردسب (السفلي) بتتعرض كترجمة، وباقي نصوص الشاشة (لافتات/شاشات) بتفضل في
 * مكانها الطبيعي زي الوضع البصري العادي — مش بتتلزق كلها سطر واحد. خيار «هاردسب بس» بيفلتر الشريط السفلي بس. الترجمة عبر TrRouter.
 * الاستخراج من الشبكة: هندسة الخلايا ثابتة (نفس بناء الشبكة في الوضع البصري). ما اتجرّبش على جهاز.
 */
object FrameTextPlug : EnginePlug {
    override val id = "frametext"
    override val nameAr = "قراءة الهاردسب"
    override val visualLabel: String get() = "ML Kit"
    override val icon = "🔥"
    override val color: Int get() = 0xFFE65100.toInt()
    override val modeWav = "f_wav"
    override val modeAac = "f_aac"
    override val modeTxOnly = "f_only"
    override val caps = EngineCaps(translates = true, visual = true, imageIn = true, usesRouter = true)
    override val tvOk: Boolean get() = false
    override val speedPresets = emptyList<SpeedPreset>()
    override val keys: EngineKeys = object : EngineKeys {
        override fun all(): List<String> = emptyList()
        override fun add(k: String): Boolean = false
        override fun summary(): String = "من غير مفاتيح — على الجهاز"
    }
    override val needsKey: Boolean get() = false
    override fun keysReady(): Boolean = true
    override fun modelName(): String = "ML Kit Text Recognition (مدمج في البرنامج)"

    val cfg: EngineCfg = EngineCfg("frametext")
    val langIds = listOf("", "en", "ja", "ko", "zh")
    private val langLabels = listOf("تلقائي — يكتشف نوع الخط", "إنجليزي/لاتيني", "ياباني", "كوري", "صيني")
    fun langHint(): String = langIds.getOrNull(cfg.int("lang", 0)) ?: ""

    override val visualScopes: List<String> = listOf("نصوص الشاشة + الهاردسب", "هاردسب بس (شريط الترجمة)")
    override fun visualScope(): Int = cfg.int("scope", 0).coerceIn(0, 1)
    override fun setVisualScope(i: Int) { cfg.put("scope", i.coerceIn(0, 1).toString()) }

    override val choices = listOf(
        EngineChoice("lang", "🔤 لغة النص على الشاشة", "تلقائي بيكتشف نوع الخط من أول شبكة فيها كلام ويثبّته", "اللغات المدعومة: إنجليزي/ياباني/كوري/صيني (العربي مش مدعوم من ML Kit)", 0,
            langLabels, langLabels, langLabels.map { "🔤 لغة النص: $it" }))

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi = object : EngineSettingsUi {
        override val modelSection: android.view.View
        override val keyTabViews: List<android.view.View> = emptyList()
        init {
            val kids = ArrayList<android.view.View>()
            kids.add(ui.text("بيقرا النصوص اللي على الشاشة (الهاردسب ولافتات الصورة) على الجهاز بـ ML Kit — من غير نت ولا مفاتيح — وبعدين بيترجمها بالمترجم اللي تختاره. الهاردسب بيتعرض كترجمة تحت، واللافتات في مكانها على الشاشة. «هاردسب بس» من خيارات القراءة البصرية.", 12f, th.muted, false))
            for (ch in choices) {
                kids.add(ui.text(ch.title, 13f, th.text, true))
                kids.add(ui.chips(ch.labels, { ch.labels[cfg.int(ch.key, ch.default).coerceIn(0, ch.labels.size - 1)] }) { n ->
                    val i = ch.labels.indexOf(n); if (i >= 0) { cfg.put(ch.key, i.toString()); FrameTextRead.resetScript(); Notice.show(act, ch.said[i], 2200L) }
                })
                if (ch.note.isNotBlank()) kids.add(ui.text(ch.note, 12f, th.muted, false))
            }
            modelSection = ui.section("🔥 قراءة الهاردسب", false, *kids.toTypedArray())
        }
        override fun save(e: android.content.SharedPreferences.Editor) {}
        override fun refresh() {}
        override fun reload() {}
    }

    private val localKeys = listOf("frametext-local-key-1", "frametext-local-key-2")
    override val llm: EngineLlm? = object : EngineLlm {
        override fun keys(wide: Boolean): List<String> = localKeys
        override fun visionKeys(): List<String> = localKeys
        override fun newVideo() { FrameTextRead.resetScript() }
        override fun call(key: String, r: LlmReq): LlmRes = LlmRes(FrameTextRead.run(r))
    }

    /** (v1764) جلسة خاملة: المشغّل بيبني جلسة للمحرك الحالي عند الفتح حتى في القسم البصري — ممنوع الرمي (كراش v1763)؛ لو اتشغّلت صوتي بترفض برسالة واضحة */
    override fun createSession(a: EngineSessionArgs): EngineBackend = FrameTextIdle(a.conf, a.openSource, a.store, a.host)
}

class FrameTextIdle(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host) : SimpleEngine(conf, openSource, store, host, "frametext") {
    override fun chunkSec(): Int = 30
    override fun audioTools(): Boolean = false
    override fun notReady(): String? = "قراءة الهاردسب شغّالة من قسم 👁 بصري بس — بدّل القسم أو اختار محرك صوتي"
    override fun maxFails(): Int = 1
    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> = "" to emptyList()
    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> = texts
}

/** قراءة الشبكة: ML Kit على صورة الشبكة ← نصوص بإحداثيات الفريم ← دمج الفريمات ← ترجمة ← JSON بنفس شكل رد المحركات البصرية */
object FrameTextRead {
    private val recs = HashMap<String, TextRecognizer>()
    @Volatile private var sessScript = ""
    fun resetScript() { sessScript = ""; emptyRun = 0 }
    @Volatile private var emptyRun = 0
    private const val EMPTY_JSON = "{\"texts\":[]}"
    private fun noTexts(): String {
        if (FrameTextPlug.langHint().isEmpty() && sessScript.isNotEmpty()) { emptyRun++; if (emptyRun >= 3) { sessScript = ""; emptyRun = 0 } }
        return EMPTY_JSON
    }
    private fun isCjk(c: Char): Boolean { val u = Character.UnicodeScript.of(c.code); return u == Character.UnicodeScript.HAN || u == Character.UnicodeScript.HIRAGANA || u == Character.UnicodeScript.KATAKANA || u == Character.UnicodeScript.HANGUL }
    private fun isLatin(c: Char): Boolean = c.code < 128 && Character.isLetter(c)
    /** (v1767) قراءة زبالة: أقل من حرفين فعليين، أو أرقام ورموز بس، أو لاتيني عشوائي جوه نص آسيوي */
    private fun junk(t: String): Boolean {
        val letters = t.count { Character.isLetter(it) }
        if (letters < 2) return true
        val cjk = t.count { isCjk(it) }; val lat = t.count { isLatin(it) }
        return cjk > 0 && lat >= 3 && lat >= cjk * 2
    }

    private class Raw(val text: String, val cx: Float, val cy: Float, val w: Float, val h: Float)
    private class Item(var text: String, var n: String, val cx: Float, val cy: Float, val w: Float, val h: Float) { val frames = java.util.TreeSet<Int>() }

    private fun rec(script: String): TextRecognizer = synchronized(recs) {
        recs.getOrPut(script) {
            try { MlKitTr.appCtx?.let { com.google.mlkit.common.sdkinternal.MlKitContext.initializeIfNeeded(it) } } catch (_: Throwable) {}
            when (script) {
                "ja" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
                "ko" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
                "zh" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
                else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            }
        }
    }

    private fun scan(bmp: Bitmap, script: String): com.google.mlkit.vision.text.Text =
        Tasks.await(rec(script).process(InputImage.fromBitmap(bmp, 0)), 25L, TimeUnit.SECONDS)

    private fun scriptCount(s: String, kind: String): Int {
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

    /** كشف نوع الخط: كل الـrecognizers على الشبكة، والغلبة بالحروف */
    private fun detectScript(bmp: Bitmap): String {
        val latin = scriptCount(scan(bmp, "en").text, "latin")
        val kana = scriptCount(scan(bmp, "ja").text, "kana")
        val hangul = scriptCount(scan(bmp, "ko").text, "hangul")
        val han = scriptCount(scan(bmp, "zh").text, "han")
        val cjk = maxOf(kana, hangul, han)
        return when {
            latin >= 10 && latin > 3 * cjk -> "en"
            kana >= 4 -> "ja"
            hangul >= 4 -> "ko"
            han >= 4 -> "zh"
            else -> ""
        }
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

    /** نصوص صورة (إحداثيات نسبية للصورة كلها) — بلوكات ML Kit، الأسطر جوه البلوك بتتلزق */
    private fun blocks(res: com.google.mlkit.vision.text.Text, script: String): List<Raw> {
        val glue = if (script == "ja" || script == "zh") "" else " "
        val out = ArrayList<Raw>()
        for (b in res.textBlocks) {
            val bb = b.boundingBox ?: continue
            val t = b.lines.joinToString(glue) { it.text.trim() }.trim()
            if (t.isEmpty()) continue
            out.add(Raw(t, bb.exactCenterX(), bb.exactCenterY(), bb.width().toFloat(), bb.height().toFloat()))
        }
        return out
    }

    fun run(r: LlmReq): String {
        val jpg = r.image ?: throw LlmErr(400, "مفيش صورة")
        val bmp = BitmapFactory.decodeByteArray(jpg, 0, jpg.size) ?: throw LlmErr(400, "الصورة تالفة")
        try {
            val n = Regex("فريم #\\d+ عند").findAll(r.prompt).count()
            var script = FrameTextPlug.langHint().ifEmpty { sessScript }
            if (script.isEmpty()) {
                script = detectScript(bmp)
                if (script.isEmpty()) return EMPTY_JSON
                sessScript = script
            }
            val res = scan(bmp, script)
            val raws = blocks(res, script)
            val items = ArrayList<Item>()
            // هندسة الشبكة (نفس VisualMode.buildGrid): cols = ceil(sqrt(n*16/9)) · الخلية = العرض + 2×3 إطار + 6 فاصل · الارتفاع + 28 شريط + 2×3 + 6
            val cols = if (n > 0) Math.max(1, Math.ceil(Math.sqrt(n * (16.0 / 9.0))).toInt()) else 1
            val rows = if (n > 0) Math.ceil(n.toDouble() / cols).toInt() else 1
            val cw = if (n > 0) (bmp.width - 6) / cols - 12 else bmp.width
            val ch = if (n > 0) (bmp.height - 6) / rows - 40 else bmp.height
            val grid = n > 0 && cw >= 32 && ch >= 32
            for (rw in raws) {
                if (grid) {
                    val col = Math.floor(((rw.cx - 6f) / (cw + 12f)).toDouble()).toInt(); val row = Math.floor(((rw.cy - 6f) / (ch + 40f)).toDouble()).toInt()
                    val fi = row * cols + col + 1
                    if (col < 0 || row < 0 || col >= cols || row >= rows || fi < 1 || fi > n) continue
                    val lx = rw.cx - (6 + col * (cw + 12) + 3); val ly = rw.cy - (6 + row * (ch + 40) + 3)
                    if (lx < 0f || lx > cw || ly < 0f || ly > ch) continue
                    if (rulerNum.matches(rw.text) && (ly < 16f || ly > ch - 16f)) continue
                    add(items, rw.text, lx / cw, ly / ch, rw.w / cw, rw.h / ch, fi)
                } else {
                    add(items, rw.text, rw.cx / bmp.width, rw.cy / bmp.height, rw.w / bmp.width, rw.h / bmp.height, 1)
                }
            }
            if (items.isEmpty()) return noTexts()
            emptyRun = 0
            val src = items.map { it.text }
            val tr = try { TrRouter.translate(src, script, { m -> LogStore.add(m) }, FrameTextPlug.id, true) } catch (e: Throwable) { throw java.io.IOException("المترجم فشل: " + (e.message ?: e.javaClass.simpleName).take(80)) }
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

    /** نص جديد: بيتدمج في نص موجود لو شبهه في نفس المكان تقريبًا (فريمات متتالية)، وإلا بيتضاف */
    private fun add(items: ArrayList<Item>, text: String, x: Float, y: Float, w: Float, h: Float, fi: Int) {
        val nn = norm(text)
        val letters = text.count { it.isLetterOrDigit() }
        val nonSp = text.count { !it.isWhitespace() }
        if (nn.length < 2 || letters < 2 || letters * 2 < nonSp || junk(text)) return
        for (it in items) if (kotlin.math.abs(it.cy - y) < 0.07f && kotlin.math.abs(it.cx - x) < 0.3f && similar(it.n, nn)) {
            it.frames.add(fi); if (text.length > it.text.length) { it.text = text; it.n = nn }
            return
        }
        val ni = Item(text, nn, x, y, w, h); ni.frames.add(fi); items.add(ni)
    }
}
