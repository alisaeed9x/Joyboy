package com.tttt.subtitler

/** (v1620) 🔁 تكرار الجملة الحالية عدد معين من المرات (افتراضيًا ٣): منطق العدّاد النقي بيختبره looplinetest. */
object LoopLine {
    const val REPS = 3
    /** عند عبور نهاية الجملة: (المتبقي الجديد، هل نرجع لبداية الجملة؟) — آخر مرة بتكمل تشغيل عادي من غير رجوع. */
    fun onCross(left: Int): Pair<Int, Boolean> {
        val nl = left - 1
        return if (nl <= 0) 0 to false else nl to true
    }
}
