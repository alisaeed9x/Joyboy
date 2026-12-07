package com.tttt.subtitler

/**
 * (v291) ⓪ مصدر الترجمة: 🎙 صوتي بس (audio) · 👁 بصري بس (visual).
 * (v1530) الاختيار اترجع شغّال: زرار «ترجم» بيشغّل محرك الوضع المختار بالظبط.
 * (v1550 — بطلب علي) 🔥 هاردسب بس (hardsub) = بصري بس مقصور على الترجمة المحروقة.
 * (v1711 — بطلب علي) الوضع الهجين اتشال نهائيًا بكل آثاره: صوتي بس أو بصري بس. القيم القديمة المحفوظة بترجع صوتي (الافتراضي).
 */
object SourceMode {
    const val AUDIO = "audio"; const val VISUAL = "visual"
    const val HARDSUB = "hardsub"
    /** (v1766 — بطلب علي) هجين: صوتي + بصري مع بعض (القيمة المحفوظة dual) */
    const val BOTH = TrPure.BOTH
    fun get(): String = try { TrPure.normSrc(Cfg.str("tr_src", AUDIO)) } catch (_: Throwable) { AUDIO }   // (v1728) القرار النقي في TrPure
    fun visualOn(): Boolean = get() != AUDIO
    /** الجزء البصري مقصور على الترجمة المحروقة (هاردسب بس) */
    fun hardsubOnly(): Boolean = get() == HARDSUB
    fun label(s: String = get()): String = when (s) {
        VISUAL -> TrPure.labelOf(s, try { EngineRegistry.visionScope() } catch (_: Throwable) { -1 })   // (v1720 — مراجعة كلود ١) الليبل بيقرا نطاق القراءة الفعلي مش tr_src بس · (v1728) القرار النقي في TrPure
        else -> TrPure.labelOf(s, -1)
    }
    /** سطر الوصف: «🎯 👁 بصري بس» */
    fun line(): String = "🎯 " + label()
    fun prefix(): String = line() + "\n"
    fun set(src: String) { TrState.setSource(src) }   // (v1730 — 2a) الكاتب الوحيد في TrState

    /** (v1530) قرار زرار «ترجم» الواحد: مين يشتغل في كل وضع — المشغّل بينفّذه حرفيًا ومختبر في CI · (v1550) hardsubOnly = الجزء البصري مقصور على الهاردسب */
    class Start(val audio: Boolean, val visual: Boolean, val hardsubOnly: Boolean = false)
    fun startPlan(src: String = get()): Start = TrPure.startPlanOf(src).let { Start(it.audio, it.visual, it.hardsubOnly) }   // (v1728) القرار النقي في TrPure
}
