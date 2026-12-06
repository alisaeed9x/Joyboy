package com.tttt.subtitler

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.TimeUnit

/**
 * (v1751 — بطلب علي) OCR أوفلاين على الجهاز بـML Kit Text Recognition بدل RapidOCR/PaddleOCR native (اللي كان بيكرّش في nLoad).
 * مفيش تحميل موديلات ولا مكتبات native بتاعتنا: الموديلات جوه الـAPK. لاتيني · صيني · ياباني · كوري (كل واحد بيقرا لغته + اللاتيني).
 * بتتنادى من خيط خلفي بس (Tasks.await بيمنع الاستدعاء من الـmain).
 */
object MlOcr {
    private const val LATIN = 0
    private const val ZH = 1
    private const val JA = 2
    private const val KO = 3
    private val recs = arrayOfNulls<TextRecognizer>(4)

    fun available(): Boolean = true

    @Synchronized private fun rec(k: Int): TextRecognizer {
        recs[k]?.let { return it }
        val r = when (k) {
            ZH -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            JA -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
            KO -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
            else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }
        recs[k] = r
        return r
    }

    /** لغة الهاردسب اللي المستخدم كتبها («🔤 لغة الهاردسب») ← أنهي قارئ. فاضية/مش معروفة = -1 (كشف تلقائي) */
    private fun kindOf(lang: String): Int {
        val l = lang.trim().lowercase()
        return when {
            l.isEmpty() -> -1
            l.contains("ياباني") || l.contains("japan") || l == "ja" -> JA
            l.contains("صيني") || l.contains("chin") || l == "zh" -> ZH
            l.contains("كوري") || l.contains("korea") || l == "ko" -> KO
            else -> LATIN
        }
    }

    /** (v1754) كتلة نص بموضعها (نسب 0..1 من الصورة، x/y = المركز) — للوضع «الشاشة كلها» */
    class Blk(val text: String, val x: Float, val y: Float, val w: Float, val h: Float)

    @Volatile private var autoLock = -1
    @Volatile private var autoCalls = 0
    /** (v1754) كل شغلانة OCR بتبدأ بكشف لغة جديد (الكشف التلقائي بيتقفل على أول نص واضح) */
    fun resetAuto() { autoLock = -1; autoCalls = 0 }

    private fun proc(k: Int, img: InputImage): com.google.mlkit.vision.text.Text = Tasks.await(rec(k).process(img), 20, TimeUnit.SECONDS)

    /** (v1754 — بطلب علي) لغة الكلام من إعداد «ocr_lang» (ja/en/zh/ko) ← القارئ؛ فاضي = كشف تلقائي (القديم: لغة الهاردسب) */
    private fun fixedKind(): Int {
        return when (Cfg.str("ocr_lang", "").trim().lowercase()) {
            "ja" -> JA
            "zh" -> ZH
            "ko" -> KO
            "en" -> LATIN
            else -> try { kindOf(EngineRegistry.visionHardLang()) } catch (_: Throwable) { -1 }
        }
    }

    /** كشف تلقائي: بيجرّب القرّاء كلهم لحد ما يلاقي سكربت واضح (كوري/ياباني/صيني/لاتيني) ويتقفل عليه — بدل ما اللاتيني يطلّع كلام أعجمي على الكتابة الآسيوية */
    private fun auto(img: InputImage): com.google.mlkit.vision.text.Text {
        if (autoLock >= 0) return proc(autoLock, img)
        val lat = proc(LATIN, img)
        if (autoCalls++ > 60) {
            if (lat.text.isNotBlank()) return lat
            for (k in intArrayOf(ZH, JA, KO)) { val t = proc(k, img); if (t.text.isNotBlank()) return t }
            return lat
        }
        val zh = proc(ZH, img); val ja = proc(JA, img); val ko = proc(KO, img)
        val nKo = ko.text.count { it in '\uAC00'..'\uD7A3' }
        val nJa = ja.text.count { it in '\u3040'..'\u30FF' }
        val nZh = zh.text.count { it in '\u4E00'..'\u9FFF' }
        val pick = if (nKo >= 3) KO else if (nJa >= 2) JA else if (nZh >= 3) ZH else -1
        if (pick >= 0) { autoLock = pick; return when (pick) { KO -> ko; JA -> ja; else -> zh } }
        if (lat.text.count { it.isLetter() && it.code < 128 } >= 6) { autoLock = LATIN; return lat }
        return if (lat.text.isNotBlank()) lat else if (zh.text.isNotBlank()) zh else if (ja.text.isNotBlank()) ja else ko
    }

    private fun prep(bmp: Bitmap): Bitmap? {
        var b = bmp
        if (b.config != Bitmap.Config.ARGB_8888) b = try { b.copy(Bitmap.Config.ARGB_8888, false) } catch (_: Throwable) { null } ?: return null
        val mx = maxOf(b.width, b.height)
        if (mx > 1280) { val s = 1280f / mx; b = Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true) }
        return b
    }
    private fun process(img: InputImage): com.google.mlkit.vision.text.Text { val k = fixedKind(); return if (k >= 0) proc(k, img) else auto(img) }

    /** OCR على صورة. بيرجّع النص المقروء (أو رسالة خطأ تبدأ بـ⚠) */
    fun read(bmp: Bitmap): String {
        val b = prep(bmp) ?: return "⚠ صيغة لقطة الفيديو مش مدعومة للـOCR"
        return try {
            val out = process(InputImage.fromBitmap(b, 0)).text.trim()
            out.ifBlank { "（مفيش نص متعرّف عليه）" }
        } catch (t: Throwable) { "⚠ OCR فشل: " + (t.message ?: t.javaClass.simpleName).take(80) }
    }

    /** (v1754) OCR بمواضع الكتل — null = فشل */
    fun readBlocks(bmp: Bitmap): List<Blk>? {
        val b = prep(bmp) ?: return null
        return try {
            val t = process(InputImage.fromBitmap(b, 0))
            val w = b.width.toFloat(); val h = b.height.toFloat()
            t.textBlocks.mapNotNull { blk ->
                val r = blk.boundingBox ?: return@mapNotNull null
                val tx = blk.text.replace("\n", " ").trim()
                if (tx.filter { it.isLetterOrDigit() }.length < 2) return@mapNotNull null
                Blk(tx, (r.exactCenterX() / w).coerceIn(0f, 1f), (r.exactCenterY() / h).coerceIn(0f, 1f), (r.width() / w).coerceIn(0.02f, 1f), (r.height() / h).coerceIn(0.02f, 1f))
            }
        } catch (_: Throwable) { null }
    }
}
