package com.tttt.subtitler

/** (v1629) 🎵 كلمات الأغاني من الترجمة: الجمل المعلّمة isSong بتتجمّع ككلمات نضيفة — المنطق النقي بيختبره lyricstest. */
object Lyrics {
    /** أسطر الأغاني بالترتيب (الترجمة وإلا الأصل) — بيتجاهل الفاضي والمكرر ورا بعض */
    fun lines(subs: List<Sub>): List<String> {
        val out = ArrayList<String>()
        for (s in subs) {
            if (!s.isSong) continue
            val t = s.translated.ifBlank { s.original }.trim()
            if (t.isEmpty()) continue
            if (out.lastOrNull() == t) continue
            out.add(t)
        }
        return out
    }

    fun text(title: String, lines: List<String>): String = "🎵 «" + title.trim() + "»\n\n" + lines.joinToString("\n")
}
