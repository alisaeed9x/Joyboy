package com.tttt.subtitler

/** (v2282) بيفرّق الأغاني عن التسجيلات وتسجيلات المكالمات من مكان الملف واسمه. محسوب وقت العرض ومفيش حاجة بتتحفظ. */
object RecKind {
    const val SONG = 0
    const val VOICE = 1
    const val CALL = 2
    const val VOICE_KEY = "__rec__"
    const val CALL_KEY = "__calls__"
    const val ROOT_KEY = "__recs__"   // (v2372) فولدر «الريكوردات» الأب: لازم مفتاحه غير مفتاح «تسجيلات» وإلا الرجوع بيلف على نفسه
    private val callPath = Regex("call[ _-]?rec|/calls?(/|$)|phone[ _-]?record|مكالم")
    private val callName = Regex("^call[ _-]?rec|مكالم")
    private val voicePath = Regex("/[^/]*(recording|recorder|voice[ _]?notes|تسجيل)[^/]*(/|$)|/records?(/|$)")
    private val voiceName = Regex("^(aud|ptt)-\\d{8}-wa|^(rec|recording|record|voice|aud|ptt|vn)[ _-]?\\d|^تسجيل")

    fun of(v: VideoItem): Int {
        val path = (v.folderKey + "/").lowercase() + (v.folderPath + "/").lowercase()
        val name = v.name.substringBeforeLast('.').lowercase()
        if (callPath.containsMatchIn(path) || callName.containsMatchIn(name)) return CALL
        if (voicePath.containsMatchIn(path) || voiceName.containsMatchIn(name)) return VOICE
        val digits = name.count { it.isDigit() }
        return if (digits >= 6 && digits > name.count { it.isLetter() }) VOICE else SONG
    }
    fun isFolder(f: FolderItem) = f.key == VOICE_KEY || f.key == CALL_KEY || f.key == ROOT_KEY
    fun icon(kind: Int) = if (kind == CALL) "📞" else "🎙"
}
