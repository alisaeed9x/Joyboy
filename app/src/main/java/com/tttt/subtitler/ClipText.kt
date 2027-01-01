package com.tttt.subtitler

/** (v1622) 📋 نص الجملة الحالية للنسخ/المشاركة كنص عادي — بناء النص نقي بيختبره cliptexttest. */
object ClipText {
    /** النص المشترك: الترجمة أولًا، الأصل تحتها (لو مختلف)، وسطر أخير بالعنوان والوقت. الأسطر الفاضية بتتشال. */
    fun build(translated: String, original: String, title: String, timeMs: Long): String {
        val sb = StringBuilder()
        val tr = translated.trim(); val or = original.trim()
        if (tr.isNotEmpty()) sb.append(tr)
        if (or.isNotEmpty() && or != tr) { if (sb.isNotEmpty()) sb.append('\n'); sb.append(or) }
        val clock = PlayerLogic.clock(timeMs)
        if (title.isNotBlank()) { if (sb.isNotEmpty()) sb.append('\n'); sb.append("— ").append(title.trim()).append(" ⏱ ").append(clock) }
        return sb.toString()
    }
}
