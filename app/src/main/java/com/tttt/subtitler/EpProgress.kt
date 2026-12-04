package com.tttt.subtitler

/** (v1669) 📊 تقدم المشاهدة في قايمة حلقات الفولدر: شارة لكل حلقة من سجل «الأخيرة» —
 *  ✅ شوهدت (90%+) · ▶ 45% (نص مشاهدة) · كسور صغيرة = لسه في الأول. المنطق النقي بيختبره epprogresstest. */
object EpProgress {
    /** شارة الحلقة: "" لو مفيش سجل أو تقدم < 5% */
    fun badge(posSec: Double, durSec: Double): String {
        if (durSec <= 0.0 || posSec <= 0.0) return ""
        val pct = (posSec * 100.0 / durSec).toInt()
        return when {
            pct >= 90 -> " ✅"
            pct >= 5 -> " ▶ " + pct + "%"
            else -> ""
        }
    }

    /** خريطة uri ← شارة من سجل الأخيرة */
    fun badges(recents: List<Recent>): Map<String, String> {
        val out = HashMap<String, String>()
        for (r in recents) {
            val b = badge(r.posSec, r.durSec)
            if (b.isNotEmpty() && r.uri.isNotEmpty()) out[r.uri] = b
        }
        return out
    }
}
