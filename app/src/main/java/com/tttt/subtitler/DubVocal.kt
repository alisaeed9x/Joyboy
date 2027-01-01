package com.tttt.subtitler

/** (v2208) أصوات التفاعل (ممم · آه · أوه · ضحك): مابتتنطقش بالـTTS — صوت الشخصية الأصلي هو اللي يتسمع */
object DubVocal {
    private val MARKS = Regex("[\\p{M}\\u0640]")
    private val NOT_LETTER = Regex("[^\\p{L}]")
    private val WORDS = setOf("مم", "امم", "أمم", "إمم", "آمم", "همم", "آه", "آها", "هاه", "اوه", "أوه", "أووه", "واو", "ياي", "أوف", "اوف", "آي")
    private val PATTERNS = listOf(
        Regex("[أإآا]?ه?م{3,}ه*"),
        Regex("آ+ه*"),
        Regex("[اأإ]{2,}ه*"),
        Regex("[اأ]و{2,}ه*"),
        Regex("و+ا{2,}و*"),
        Regex("ه{3,}"),
        Regex("(ها){2,}ه?"),
        Regex("م{3,}"),
        Regex("m{2,}|h+m+|u+h+m*|u+m{2,}|a+h+|o+h+|w+o+w+|(ha){2,}h?", RegexOption.IGNORE_CASE)
    )
    // «اه/أه» لوحدها = «أيوه» بالمصري، فمش في القايمة

    fun isSound(word: String): Boolean {
        val w = word.replace(MARKS, "").replace(NOT_LETTER, "")
        if (w.isEmpty()) return false
        return w in WORDS || PATTERNS.any { it.matches(w) }
    }

    /** الكلام اللي يتنطق بعد شيل الأصوات. فاضي = الجملة كلها أصوات. من غير أصوات = النص زي ما هو */
    fun words(text: String): String {
        val all = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val keep = all.filterNot { isSound(it) }
        if (keep.size == all.size) return text
        return if (keep.none { w -> w.any { it.isLetterOrDigit() } }) "" else keep.joinToString(" ")
    }
}
