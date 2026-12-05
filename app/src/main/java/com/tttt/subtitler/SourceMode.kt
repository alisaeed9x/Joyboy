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
    fun get(): String = try { Cfg.str("tr_src", AUDIO).let { if (it == VISUAL || it == HARDSUB) it else AUDIO } } catch (_: Throwable) { AUDIO }
    fun visualOn(): Boolean = get() != AUDIO
    /** الجزء البصري مقصور على الترجمة المحروقة (هاردسب بس) */
    fun hardsubOnly(): Boolean = get() == HARDSUB
    fun label(s: String = get()): String = when (s) {
        VISUAL -> when (try { EngineRegistry.visionScope() } catch (_: Throwable) { -1 }) { 1 -> "🔥 هاردسب بس"; 2 -> "👁+🔥 بصري وهاردسب"; else -> "👁 بصري بس" }   // (v1720 — مراجعة كلود ١) الليبل بيقرا نطاق القراءة الفعلي مش tr_src بس — «هاردسب بس» كانت بتتكتب «بصري بس» في كل الرسائل والملخصات
        HARDSUB -> "🔥 هاردسب بس"
        else -> "🎙 صوتي بس"
    }
    /** سطر الوصف: «🎯 👁 بصري بس» */
    fun line(): String = "🎯 " + label()
    fun prefix(): String = line() + "\n"
    fun set(src: String) { Cfg.put("tr_src", src) }

    /** (v1530) قرار زرار «ترجم» الواحد: مين يشتغل في كل وضع — المشغّل بينفّذه حرفيًا ومختبر في CI · (v1550) hardsubOnly = الجزء البصري مقصور على الهاردسب */
    class Start(val audio: Boolean, val visual: Boolean, val hardsubOnly: Boolean = false)
    fun startPlan(src: String = get()): Start = when (src) {
        VISUAL -> Start(false, true)
        HARDSUB -> Start(false, true, true)
        else -> Start(true, false)
    }
}
