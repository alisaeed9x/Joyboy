package com.tttt.subtitler

/**
 * (v291) ⓪ مصدر الترجمة: 🎙 صوتي بس (audio) · 👁 بصري بس (visual) · 🎙+👁 هجين (hybrid).
 * (v1530) الاختيار اترجع شغّال: زرار «ترجم» بيشغّل محرك الوضع المختار بالظبط — المفاتيح ٧٥٪ صوتي / ٢٥٪ بصري في الهجين.
 * (v1550 — بطلب علي) وضعين جداد للهاردسب: 🔥 هاردسب بس (hardsub) = بصري بس مقصور على الترجمة المحروقة · 🎙+🔥 صوت + هاردسب (hardhybrid) = الصوت والهاردسب مع بعض (للألعاب والفيديوهات اللي فيها نص محروق وكلام مسموع) — الجزء البصري فيهم بيترجم الهاردسب بس مش كل نصوص الشاشة.
 */
object SourceMode {
    const val AUDIO = "audio"; const val VISUAL = "visual"; const val HYBRID = "hybrid"
    const val HARDSUB = "hardsub"; const val HARDHYBRID = "hardhybrid"
    /** (v1556) المحرك البصري/الهجين بيثبّت مصدره بنفسه — باقي المحركات: الاختيار المحفوظ زي الأول */
    private fun forced(): String? = try { EngineRegistry.current().forcedSource } catch (_: Throwable) { null }
    fun get(): String = try { forced() ?: Cfg.str("tr_src", AUDIO).let { if (it == VISUAL || it == HYBRID || it == HARDSUB || it == HARDHYBRID) it else AUDIO } } catch (_: Throwable) { AUDIO }
    /** (v1556) مصدر الاختيار الحر للمحركات العادية: القيمة المحفوظة بعد تحويل القديم (هاردسب بس ← بصري · صوت + هاردسب ← هجين) */
    fun savedFree(): String = try { Cfg.str("tr_src", AUDIO).let { when (it) { VISUAL, HARDSUB -> VISUAL; HYBRID, HARDHYBRID -> HYBRID; else -> AUDIO } } } catch (_: Throwable) { AUDIO }
    fun visualOn(): Boolean = get() != AUDIO
    /** الجزء البصري مقصور على الترجمة المحروقة (هاردسب بس / صوت + هاردسب) */
    fun hardsubOnly(): Boolean = get().let { it == HARDSUB || it == HARDHYBRID }
    fun label(s: String = get()): String = when (s) { VISUAL -> "👁 بصري بس"; HYBRID -> "🎙+👁 هجين"; HARDSUB -> "🔥 هاردسب بس"; HARDHYBRID -> "🎙+🔥 صوت + هاردسب"; else -> "🎙 صوتي بس" }
    /** سطر الوصف: «🎯 🎙+👁 هجين» */
    fun line(): String = "🎯 " + label()
    fun prefix(): String = line() + "\n"
    fun set(src: String) { Cfg.put("tr_src", src) }

    /** (v1530) قرار زرار «ترجم» الواحد: مين يشتغل في كل وضع — المشغّل بينفّذه حرفيًا ومختبر في CI · (v1550) hardsubOnly = الجزء البصري مقصور على الهاردسب */
    class Start(val audio: Boolean, val visual: Boolean, val hardsubOnly: Boolean = false)
    fun startPlan(src: String = get()): Start = when (src) {
        VISUAL -> Start(false, true)
        HYBRID -> Start(true, true)
        HARDSUB -> Start(false, true, true)
        HARDHYBRID -> Start(true, true, true)
        else -> Start(true, false)
    }
}
