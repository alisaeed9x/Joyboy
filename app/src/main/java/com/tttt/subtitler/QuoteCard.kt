package com.tttt.subtitler

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

/** (v1615) 📤 كارت مشاركة الجملة: الجملة المترجمة + الأصلية + اسم الفيديو والوقت على كارت PNG (١٠٨٠×١٠٨٠) بألوان الثيم.
 *  من غير أي مكتبات (Canvas بس) وPNG فقط زي قاعدة علي. المنطق النقي (wrap) بيختبره quotecardtest على JVM. ما اتجرّبش على جهاز. */
object QuoteCard {
    const val W = 1080
    const val H = 1080

    /** تقسيم نص لسطور بحد أقصى maxChars حرف للسطر (جشع بالكلمات؛ الكلمة الأطول من السطر بتتقسم حرفيًا) */
    fun wrap(text: String, maxChars: Int): List<String> {
        val out = ArrayList<String>()
        var cur = StringBuilder()
        for (w in text.trim().split(Regex("\\s+"))) {
            if (w.isEmpty()) continue
            if (cur.isNotEmpty() && cur.length + 1 + w.length > maxChars) { out.add(cur.toString()); cur = StringBuilder() }
            if (w.length > maxChars) {
                if (cur.isNotEmpty()) { out.add(cur.toString()); cur = StringBuilder() }
                var i = 0
                while (i < w.length) { out.add(w.substring(i, minOf(i + maxChars, w.length))); i += maxChars }
                continue
            }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(w)
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    /** رسم الكارت على خلفية متدرجة (الوضع الأصلي) */
    fun render(translated: String, original: String, title: String, timeMs: Long, accent: Int): Bitmap =
        render(translated, original, title, timeMs, accent, null)

    /** (v1621) رسم الكارت على إطار من الفيديو: الإطار بيتملّى center-crop على ١٠٨٠² وعليه طبقة تغميق ٧٨٪ عشان النص يفضل مقروء. frame=null → الخلفية المتدرجة */
    fun render(translated: String, original: String, title: String, timeMs: Long, accent: Int, frame: Bitmap?): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        if (frame != null && frame.width > 0 && frame.height > 0) {
            val scale = maxOf(W.toFloat() / frame.width, H.toFloat() / frame.height)
            val dw = frame.width * scale; val dh = frame.height * scale
            c.drawBitmap(frame, null, RectF((W - dw) / 2f, (H - dh) / 2f, (W + dw) / 2f, (H + dh) / 2f), Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true })
            c.drawColor(0xC7101226)   // طبقة تغميق ثابتة — النص أهم من الصورة
        } else {
            c.drawColor(Color.parseColor("#14162B"))
            val grad = Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), Color.parseColor("#1B1E3A"), Color.parseColor("#101226"), Shader.TileMode.CLAMP) }
            c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), grad)
        }
        // شريط أكسنت علوي مستدير
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        c.drawRoundRect(RectF(60f, 64f, 300f, 76f), 6f, 6f, bar)
        // المحتوى
        val trLines = wrap(if (translated.isNotBlank()) translated else original, 26).take(6)
        val trSize = if (trLines.size <= 2) 60f else if (trLines.size <= 4) 50f else 42f
        val trPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = trSize; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        val orLines = if (translated.isNotBlank() && original.isNotBlank()) wrap(original, 44).take(3) else emptyList()
        val orPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB9BED4.toInt(); textSize = 34f; textAlign = Paint.Align.CENTER }
        val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8A8FA8.toInt(); textSize = 30f; textAlign = Paint.Align.CENTER }
        val accPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; textSize = 30f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        val lineH = trSize * 1.45f; val orH = 34f * 1.4f
        val blockH = trLines.size * lineH + (if (orLines.isNotEmpty()) 30f + orLines.size * orH else 0f)
        var y = (H - blockH) / 2f + trSize * 0.5f
        for (ln in trLines) { c.drawText(ln, W / 2f, y, trPaint); y += lineH }
        if (orLines.isNotEmpty()) {
            y += 30f
            for (ln in orLines) { c.drawText(ln, W / 2f, y, orPaint); y += orH }
        }
        // فوتر: عنوان الفيديو + الوقت + اسم التطبيق
        val clock = String.format(java.util.Locale.US, "%d:%02d", timeMs / 60000, (timeMs / 1000) % 60)
        val foot = "🎬 " + title.take(38) + (if (title.length > 38) "…" else "") + "   ·   ⏱ " + clock
        c.drawText(foot, W / 2f, H - 120f, footPaint)
        c.drawText("Subtitler", W / 2f, H - 72f, accPaint)
        return bmp
    }
}
