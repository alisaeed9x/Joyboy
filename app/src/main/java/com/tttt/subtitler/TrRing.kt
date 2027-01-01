package com.tttt.subtitler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** (v1780 — قرار علي) مؤشر دايري بنسبة % جنب زرار التنزيل. pct < 0 = تقدّم مش معروف (قوس بيلف). بيختفي من المتصل لما التنزيل يخلص */
class TrRing(ctx: Context, private val col: Int, private val track: Int) : View(ctx) {
    @Volatile var pct = 0
    private val pa = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val rect = RectF()
    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val w = 3f * d
        pa.strokeWidth = w
        rect.set(w, w, width - w, height - w)
        pa.color = track; c.drawArc(rect, 0f, 360f, false, pa)
        pa.color = col; c.drawArc(rect, -90f, 360f * pct.coerceIn(0, 100) / 100f, false, pa)
        pt.color = col; pt.textSize = 10f * d
        c.drawText(pct.coerceIn(0, 100).toString() + "%", width / 2f, height / 2f + 3.5f * d, pt)
    }
}
