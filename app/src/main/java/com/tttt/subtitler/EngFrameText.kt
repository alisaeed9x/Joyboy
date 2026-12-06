package com.tttt.subtitler

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.TimeUnit

/** مكان الفيديو (ملف أو رابط مباشر) — المحرك البصري بيقرا منه الفريمات */
class MediaLoc(val uri: Uri?, val url: String?, val hdr: Map<String, String>)

/** صندوق مشترك بين مصدر الفريمات والمحرك: مكان الفيديو + بداية المقطع الجاري */
class FrameBox { @Volatile var loc: MediaLoc? = null; @Volatile var startSec = 0.0 }

/** مصدر «من غير صوت»: SimpleEngine بيطلب مقطع لكل 30ث، وده بيرجّع مقطع فاضي بتوقيته بس — القراءة الفعلية للفريمات جوه المحرك */
private class FrameSrc(private val inner: AudioSource, private val box: FrameBox) : AudioSource {
    init { box.loc = try { inner.mediaLoc() } catch (_: Throwable) { null } }
    override fun durationSec(): Double = 0.0
    override fun wav(startSec: Double, endSec: Double): WavChunk? { box.startSec = startSec; return WavChunk(ByteArray(0), startSec, (endSec - startSec).coerceAtLeast(0.1), false) }
    override fun close() { try { inner.close() } catch (_: Throwable) {} }
}

/**
 * (v1761 — بطلب علي) 🔥 قراءة الهاردسب بـ ML Kit Text Recognition (على الجهاز، من غير نت ولا مفاتيح): بياخد فريمات الفيديو، يقرا الترجمة المحروقة بأي لغة
 * (إنجليزي/ياباني/كوري/صيني — العربي مش مدعوم من ML Kit ومش مطلوب)، يدمج الفريمات المتكررة في جمل بتوقيتها، وبعدين الترجمة عبر TrRouter زي سينس فويس (جوجل/جيميناي/جروك/ML Kit).
 * بيستبدل OCR القديم البطيء: بنقرا شريط الترجمة بس (الجزء السفلي) وبنتخطى الفريم اللي ما اتغيّرش. مفاتيحه e.frametext.*. ما اتجرّبش على جهاز.
 */
object FrameTextPlug : EnginePlug {
    override val id = "frametext"
    override val nameAr = "قراءة الهاردسب"
    override val icon = "🔥"
    override val color: Int get() = 0xFFE65100.toInt()
    override val modeWav = "f_wav"
    override val modeAac = "f_aac"
    override val modeTxOnly = "f_only"
    override val caps = EngineCaps(translates = true, transcribeOnly = true, onDevice = true)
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
    private val stepLabels = listOf("كل ثانية (أسرع)", "كل نص ثانية", "كل ثلث ثانية (أدق)")
    private val stepSecs = doubleArrayOf(1.0, 0.5, 0.34)
    private val areaLabels = listOf("الجزء السفلي (أسرع)", "الشاشة كلها", "الجزء العلوي")
    fun langHint(): String = langIds.getOrNull(cfg.int("lang", 0)) ?: ""
    fun stepSec(): Double = stepSecs[cfg.int("step", 1).coerceIn(0, stepSecs.size - 1)]
    fun area(): Int = cfg.int("area", 0).coerceIn(0, 2)

    override val choices = listOf(
        EngineChoice("lang", "🔤 لغة الترجمة المحروقة", "تلقائي بيكتشف نوع الخط من أول مقاطع فيها كلام ويثبّته", "اللغات المدعومة: إنجليزي/ياباني/كوري/صيني", 0,
            langLabels, langLabels, langLabels.map { "🔤 لغة الترجمة المحروقة: $it" }),
        EngineChoice("step", "⏱ كل قد إيه ناخد فريم", "كل ما الفريمات أكتر الدقة والتوقيت أحسن والسرعة أقل", "الافتراضي: كل نص ثانية", 1,
            stepLabels, stepLabels, stepLabels.map { "⏱ $it" }),
        EngineChoice("area", "📐 مكان الترجمة في الشاشة", "الجزء السفلي أسرع بكتير — «الشاشة كلها» لو الترجمة في مكان تاني", "الجزء السفلي = تحت 40% من الشاشة", 0,
            areaLabels, areaLabels, areaLabels.map { "📐 $it" }))

    override fun settingsSection(act: android.app.Activity, ui: Ui, th: Theme): EngineSettingsUi = object : EngineSettingsUi {
        override val modelSection: android.view.View
        override val keyTabViews: List<android.view.View> = emptyList()
        init {
            val kids = ArrayList<android.view.View>()
            kids.add(ui.text("بيقرا الترجمة المحروقة في الفيديو (هاردسب) على الجهاز بـ ML Kit — من غير نت ولا مفاتيح — وبعدين بيترجمها بالمترجم اللي تختاره. مدمج في البرنامج: مفيش حاجة تتنزّل.", 12f, th.muted, false))
            for (ch in choices) {
                kids.add(ui.text(ch.title, 13f, th.text, true))
                kids.add(ui.chips(ch.labels, { ch.labels[cfg.int(ch.key, ch.default).coerceIn(0, ch.labels.size - 1)] }) { n ->
                    val i = ch.labels.indexOf(n); if (i >= 0) { cfg.put(ch.key, i.toString()); Notice.show(act, ch.said[i], 2200L) }
                })
                if (ch.note.isNotBlank()) kids.add(ui.text(ch.note, 12f, th.muted, false))
            }
            modelSection = ui.section("🔥 قراءة الهاردسب", false, *kids.toTypedArray())
        }
        override fun save(e: android.content.SharedPreferences.Editor) {}
        override fun refresh() {}
        override fun reload() {}
    }

    override fun createSession(a: EngineSessionArgs): EngineBackend {
        val box = FrameBox()
        return FrameTextEngine(a.conf, { FrameSrc(a.openSource(), box) }, a.store, a.host, box)
    }
}

class FrameTextEngine(conf: Conf, openSource: () -> AudioSource, store: Store?, host: Host, private val box: FrameBox) : SimpleEngine(conf, openSource, store, host, "frametext") {
    override fun chunkSec(): Int = 30
    override fun audioTools(): Boolean = false
    override fun notReady(): String? = null
    override fun maxFails(): Int = 2

    private var mmr: MediaMetadataRetriever? = null
    private var tw = 0; private var th = 0
    private val recs = HashMap<String, TextRecognizer>()
    private var sessScript = ""

    private fun rec(script: String): TextRecognizer = recs.getOrPut(script) {
        try { MlKitTr.appCtx?.let { com.google.mlkit.common.sdkinternal.MlKitContext.initializeIfNeeded(it) } } catch (_: Throwable) {}
        when (script) {
            "ja" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            "ko" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            "zh" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }
    }

    private fun retriever(): MediaMetadataRetriever {
        mmr?.let { return it }
        val loc = box.loc ?: throw FatalEngineErr("قراءة الهاردسب محتاجة ملف فيديو أو رابط فيديو مباشر (مش HLS)")
        val ctx = MlKitTr.appCtx ?: throw FatalEngineErr("ML Kit لسه ما اتهيّاش — اقفل الفيديو وافتحه تاني")
        val r = MediaMetadataRetriever()
        try {
            if (loc.uri != null) r.setDataSource(ctx, loc.uri)
            else if (!loc.url.isNullOrBlank()) r.setDataSource(loc.url, HashMap(loc.hdr))
            else throw FatalEngineErr("مفيش مكان للفيديو")
        } catch (e: FatalEngineErr) { try { r.release() } catch (_: Throwable) {}; throw e
        } catch (e: Throwable) { try { r.release() } catch (_: Throwable) {}; throw FatalEngineErr("مقدرتش أفتح الفيديو لقراءة الفريمات: " + (e.message ?: e.javaClass.simpleName).take(80)) }
        var vw = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        var vh = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (rot == 90 || rot == 270) { val x = vw; vw = vh; vh = x }
        if (vw <= 0 || vh <= 0) { try { r.release() } catch (_: Throwable) {}; throw FatalEngineErr("الملف ده مفيهوش مسار فيديو (صوت بس؟) — قراءة الهاردسب محتاجة فيديو") }
        val sc = if (vw > 1280) 1280.0 / vw else 1.0
        tw = (vw * sc).toInt().coerceAtLeast(64); th = (vh * sc).toInt().coerceAtLeast(64)
        mmr = r
        return r
    }

    private fun grab(r: MediaMetadataRetriever, tSec: Double): Bitmap? = try {
        val us = (tSec * 1_000_000).toLong()
        if (android.os.Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST, tw, th) else r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST)
    } catch (_: Throwable) { null }

    /** الجزء المطلوب قراءته من الفريم حسب «مكان الترجمة» */
    private fun crop(src: Bitmap): Bitmap {
        val h = src.height; val w = src.width
        val (y0, y1) = when (FrameTextPlug.area()) { 0 -> (h * 0.60).toInt() to h; 2 -> 0 to (h * 0.35).toInt(); else -> 0 to h }
        val hh = (y1 - y0).coerceAtLeast(8)
        return if (y0 == 0 && hh >= h) src else Bitmap.createBitmap(src, 0, y0.coerceAtMost(h - hh), w, hh)
    }

    /** بصمة صغيرة للجزء المقروء (لتخطي الفريم اللي ما اتغيّرش) */
    private fun sig(b: Bitmap): IntArray {
        val s = Bitmap.createScaledBitmap(b, 48, 12, true)
        val px = IntArray(48 * 12); s.getPixels(px, 0, 48, 0, 0, 48, 12)
        if (s !== b) s.recycle()
        return IntArray(px.size) { val c = px[it]; (((c shr 16) and 255) * 3 + ((c shr 8) and 255) * 6 + (c and 255)) / 10 }
    }
    private fun sigDiff(a: IntArray, b: IntArray): Int { var d = 0L; for (i in a.indices) d += kotlin.math.abs(a[i] - b[i]); return (d / a.size).toInt() }

    private fun read(bmp: Bitmap, script: String): String {
        val res = Tasks.await(rec(script).process(InputImage.fromBitmap(bmp, 0)), 20L, TimeUnit.SECONDS)
        val lines = ArrayList<Pair<Int, String>>()
        for (b in res.textBlocks) for (l in b.lines) { val s = l.text.trim(); if (s.isNotEmpty()) lines.add((l.boundingBox?.top ?: 0) to s) }
        lines.sortBy { it.first }
        val glue = if (script == "ja" || script == "zh") "" else " "
        return lines.joinToString(glue) { it.second }.trim()
    }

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

    /** كشف نوع الخط من فريمات فيها كلام: كل الـrecognizers على كل فريم لحد ما واحد يحسم */
    private fun detectScript(r: MediaMetadataRetriever, t0: Double, t1: Double, log: (String) -> Unit): String {
        var kana = 0; var hangul = 0; var han = 0; var latin = 0
        var t = t0 + 0.5; var tried = 0
        while (t < t1 && tried < 14) {
            if (stopping()) throw java.io.IOException("اتوقف")
            val f = grab(r, t); t += 2.0
            if (f == null) continue
            tried++
            val c = crop(f)
            try {
                latin += scriptCount(read(c, "en"), "latin")
                kana += scriptCount(read(c, "ja"), "kana")
                hangul += scriptCount(read(c, "ko"), "hangul")
                han += scriptCount(read(c, "zh"), "han")
            } finally { if (c !== f) c.recycle(); f.recycle() }
            val cjk = maxOf(kana, hangul, han)
            val d = when {
                latin >= 10 && latin > 3 * cjk -> "en"
                kana >= 4 -> "ja"
                hangul >= 4 -> "ko"
                han >= 4 -> "zh"
                else -> ""
            }
            if (d.isNotEmpty()) { log("🔤 نوع خط الترجمة المحروقة اتحدد: $d (لاتيني=$latin · كانا=$kana · هانجل=$hangul · هان=$han)"); return d }
        }
        return ""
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

    private class Grp(var first: Double, var last: Double) { val texts = ArrayList<String>(); var lastN = "" }

    override fun transcribe(wav: ByteArray, durSec: Double, lang: String, log: (String) -> Unit): Pair<String, List<Seg>> {
        val t0 = box.startSec; val t1 = t0 + durSec
        val r = retriever()
        val manual = FrameTextPlug.langHint()
        var script = manual.ifEmpty { lang.ifEmpty { sessScript } }
        val tStart = System.currentTimeMillis()
        if (script.isEmpty()) {
            script = detectScript(r, t0, t1, log)
            if (script.isEmpty()) { log("🔇 مفيش ترجمة محروقة واضحة في المقطع ده"); return "" to emptyList() }
            sessScript = script
        }
        val step = FrameTextPlug.stepSec()
        val grps = ArrayList<Grp>()
        var cur: Grp? = null
        var prevSig: IntArray? = null; var prevText = ""
        var frames = 0; var ocrs = 0; var nulls = 0
        var t = t0
        while (t < t1) {
            if (stopping()) throw java.io.IOException("اتوقف")
            val f = grab(r, t)
            var text = ""
            if (f == null) { nulls++; if (nulls >= 8 && frames == 0) throw FatalEngineErr("مقدرتش أقرا فريمات من الفيديو ده (الرابط ممكن يكون صوت بس أو بدون Range)") }
            else {
                frames++
                val c = crop(f)
                try {
                    val s = sig(c)
                    val ps = prevSig
                    if (ps != null && sigDiff(ps, s) < 4) text = prevText
                    else { text = read(c, script); ocrs++; prevSig = s; prevText = text }
                } finally { if (c !== f) c.recycle(); f.recycle() }
            }
            val n = norm(text)
            if (n.length < 2) { cur = null }
            else {
                val g = cur
                if (g != null && similar(g.lastN, n)) { g.last = t; g.texts.add(text); g.lastN = n }
                else { val ng = Grp(t, t); ng.texts.add(text); ng.lastN = n; grps.add(ng); cur = ng }
            }
            t += step
        }
        val out = ArrayList<Seg>()
        for (g in grps) {
            val best = g.texts.groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key.length }).first().key
            val letters = best.count { it.isLetterOrDigit() }
            val nonSp = best.count { !it.isWhitespace() }
            if (letters < 2 || letters * 2 < nonSp) continue
            if (g.texts.size == 1 && step <= 0.5 && letters < 6) continue
            val s = (g.first - step * 0.5 - t0).coerceAtLeast(0.0)
            val e = (g.last + step * 0.9 - t0).coerceAtMost(durSec + 1.0)
            out.add(Seg(s, maxOf(e, s + 0.8), best))
        }
        val took = System.currentTimeMillis() - tStart
        log("🔥 قراءة هاردسب ($script): " + "%.0f".format(durSec) + "ث فيديو ← " + took / 1000 + "ث · فريمات " + frames + " · قراءات " + ocrs + " · جمل " + out.size)
        return script to out
    }

    override fun translate(texts: List<String>, srcLang: String, dialect: String, log: (String) -> Unit): List<String?> =
        TrRouter.translate(texts, srcLang.ifBlank { "auto" }, log, "frametext")

    override fun onClose() {
        try { mmr?.release() } catch (_: Throwable) {}; mmr = null
        for (x in recs.values) try { x.close() } catch (_: Throwable) {}
        recs.clear()
    }
}
