package com.tttt.subtitler

/** (v1655) 🎯 هدف المشاهدة اليومي: اختار هدفك بالدقايق وشوف تقدمك في شاشة الإحصائيات.
 *  المنطق النقي بيختبره dailygoaltest. */
object DailyGoal {
    val OPTIONS_MIN = intArrayOf(0, 10, 20, 30, 60)   // 0 = بلا هدف

    fun pct(todaySec: Long, goalMin: Int): Int {
        if (goalMin <= 0) return 0
        return ((todaySec * 100) / (goalMin * 60L)).toInt().coerceAtMost(100)
    }

    /** سطر التقدم: «12 من 30 د (40%)» أو «🎉 وصلت هدف اليوم» */
    fun label(todaySec: Long, goalMin: Int): String {
        if (goalMin <= 0) return ""
        val done = todaySec / 60L
        val p = pct(todaySec, goalMin)
        return if (p >= 100) "🎉 وصلت هدف اليوم (" + goalMin + " دقيقة)!"
        else "🎯 هدف اليوم: " + done + " من " + goalMin + " د (" + p + "%)"
    }

    /** شريط تقدم نصي 10 خانات: «▓▓▓▓░░░░░░» */
    fun bar(todaySec: Long, goalMin: Int): String {
        if (goalMin <= 0) return ""
        val p = pct(todaySec, goalMin)
        val full = p / 10
        return "▓".repeat(full) + "░".repeat(10 - full)
    }

    /** اسم زرار الاختيار: «بلا هدف» أو «30 دقيقة» */
    fun optionLabel(min: Int): String = if (min <= 0) "✖ بلا هدف" else "🎯 " + min + " دقيقة يوميًا"
}
