package com.tttt.subtitler

/**
 * (v291) ⓪ مصدر الترجمة: 🎙 صوتي بس (audio) · 👁 بصري بس (visual) · 🎙+👁 هجين (hybrid).
 * (v1530) الاختيار اترجع شغّال (كان بيتحوّل لصوتي من v427): زرار «ترجم» بيشغّل محرك الوضع المختار بالظبط —
 * صوتي = الصوت بس · بصري = البصري بس من مكان التشغيل · هجين = الاتنين مع بعض (المفاتيح ٧٥٪ صوتي / ٢٥٪ بصري).
 * الوضع البصري بيترجم كل اللي على الشاشة؛ خانة «ترجمة الهاردسب» (e.gemini.hardsub) بتحدد الهاردسب يتترجم ولا يتتجاهل.
 */
object SourceMode {
    const val AUDIO = "audio"; const val VISUAL = "visual"; const val HYBRID = "hybrid"
    fun get(): String = try { Cfg.str("tr_src", AUDIO).let { if (it == VISUAL || it == HYBRID) it else AUDIO } } catch (_: Throwable) { AUDIO }
    fun visualOn(): Boolean = get() != AUDIO
    fun label(s: String = get()): String = when (s) { VISUAL -> "👁 بصري بس"; HYBRID -> "🎙+👁 هجين"; else -> "🎙 صوتي بس" }
    /** سطر الوصف: «🎯 🎙+👁 هجين» */
    fun line(): String = "🎯 " + label()
    fun prefix(): String = line() + "\n"
    fun set(src: String) { Cfg.put("tr_src", src) }

    /** (v1530) قرار زرار «ترجم» الواحد: مين يشتغل في كل وضع — المشغّل بينفّذه حرفيًا ومختبر في CI */
    class Start(val audio: Boolean, val visual: Boolean)
    fun startPlan(src: String = get()): Start = when (src) {
        VISUAL -> Start(false, true)
        HYBRID -> Start(true, true)
        else -> Start(true, false)
    }
}
