package com.tttt.subtitler

/** (v2069) مين فيديو اليوتيوب اللي المشغّل فاتحه دلوقتي (لو فيه). المشغّل بيربط نفسه، والمحركات بتسأل من غير ما تعرف المشغّل. */
object YtNow {
    @Volatile private var owner: Any? = null
    @Volatile private var provider: (() -> String)? = null
    fun bind(o: Any, p: () -> String) { owner = o; provider = p }
    fun unbind(o: Any) { if (owner === o) { owner = null; provider = null } }
    /** معرّف الفيديو (11 حرف) أو فاضي */
    fun id(): String = try { provider?.invoke() ?: "" } catch (_: Throwable) { "" }
    fun isYoutube(): Boolean = id().length == 11
    fun url(): String = if (isYoutube()) "https://www.youtube.com/watch?v=" + id() else ""
}
