package com.tttt.subtitler

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

/** (v1636) 🏆 كارت الإنجاز الأسبوعي: ملخص الأسبوع (مشاهدة + كلمات + سلسلة أيام) على كارت PNG قابل للمشاركة — Canvas بس، PNG فقط.
 *  بناء الأسطر النقي بيختبره weeklycardtest. */
object WeeklyCard {
    const val W = 1080
    const val H = 1080

    /** أسطر الكارت: [العنوان، المشاهدة، الكلمات، السلسلة] — السلسلة بتتسطرش لو يوم واحد */
    fun lines(weekSec: Long, weekWords: Int, totalWords: Int, streakDays: Int): List<String> {
        val out = ArrayList<String>()
        out.add("🏆 أسبوعي مع Subtitler")
        out.add("🎬 " + VidStats.fmtDur(weekSec) + " مشاهدة")
        out.add("📒 +" + weekWords + " كلمة جديدة (الدفتر: " + totalWords + ")")
        if (streakDays > 1) out.add("🔥 " + streakDays + " أيام ورا بعض")
        return out
    }

    fun render(lines: List<String>, accent: Int): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val grad = Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), Color.parseColor("#241B3A"), Color.parseColor("#101226"), Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), grad)
        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        c.drawRoundRect(RectF(60f, 64f, 300f, 76f), 6f, 6f, bar)
        val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 62f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8EAF6.toInt(); textSize = 46f; textAlign = Paint.Align.CENTER }
        val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; textSize = 34f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        val lineH = 84f
        var y = (H - (lines.size - 1) * lineH) / 2f
        for ((i, ln) in lines.withIndex()) { c.drawText(ln, W / 2f, y, if (i == 0) head else body); y += lineH }
        c.drawText("Subtitler", W / 2f, H - 84f, foot)
        return bmp
    }
}
