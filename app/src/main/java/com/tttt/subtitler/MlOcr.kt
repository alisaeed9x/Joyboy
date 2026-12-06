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

    private fun one(k: Int, img: InputImage): String = Tasks.await(rec(k).process(img), 20, TimeUnit.SECONDS).text.trim()

    /** OCR على صورة. بيرجّع النص المقروء (أو رسالة خطأ تبدأ بـ⚠) */
    fun read(bmp: Bitmap): String {
        var b = bmp
        if (b.config != Bitmap.Config.ARGB_8888) b = try { b.copy(Bitmap.Config.ARGB_8888, false) } catch (_: Throwable) { null } ?: return "⚠ صيغة لقطة الفيديو مش مدعومة للـOCR"
        val mx = maxOf(b.width, b.height)
        if (mx > 1280) { val s = 1280f / mx; b = Bitmap.createScaledBitmap(b, (b.width * s).toInt(), (b.height * s).toInt(), true) }
        val hint = try { kindOf(EngineRegistry.visionHardLang()) } catch (_: Throwable) { -1 }
        val order = if (hint >= 0) listOf(hint) else listOf(LATIN, ZH, JA, KO)
        return try {
            val img = InputImage.fromBitmap(b, 0)
            var out = ""
            for (k in order) { out = one(k, img); if (out.isNotEmpty()) break }
            out.ifBlank { "（مفيش نص متعرّف عليه）" }
        } catch (t: Throwable) { "⚠ OCR فشل: " + (t.message ?: t.javaClass.simpleName).take(80) }
    }
}
