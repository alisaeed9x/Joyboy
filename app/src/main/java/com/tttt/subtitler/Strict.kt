package com.tttt.subtitler

/**
 * (v410) الأوضاع التلاتة وحدودها:
 *  ☁ أونلاين (g_wav / g_aac) — جيميناي: لهجات + أسلوب + ضمائر + بصري
 *  🌗 نص-أونلاين (loc_google) — Whisper على الجهاز + جوجل (فصحى بس) — جيميناي ممنوع
 * المعرّف بيتخزّن في tr_mode_id. أي كود بيستخدم جيميناي لازم يسأل noGemini() الأول.
 */
object Strict {
    fun id(): String = try {
        Cfg.str("tr_mode_id", "")
    } catch (_: Throwable) { "" }
    /** true = جيميناي ممنوع تمامًا (مفاتيح، تحويل لهجة، بصري، تسليم احتياطي) */
    /** (v696) 📴 أوفلاين كامل: Whisper turbo + ترجمة Hy-MT2 على الجهاز — من غير نت ولا مفاتيح ولا جيميناي · فصحى بس */
    const val MT = "loc_mt"
    fun mt(): Boolean = false
    /** (v696) الوضع ده بيخفي كل زراير اللهجة والأسلوب وإعدادات الترجمة (helper واحد للكل) */
    fun hideTrOpts(): Boolean = mt()
    fun noGemini(): Boolean = false
    fun noGemKeys(): Boolean = noGemini() || mt()
    const val NO_VISUAL_MSG = "👁 الوضع البصري شغّال في الوضع الأونلاين (جيميناي) بس"
    const val NO_DIALECT_MSG = "🗣 اللهجات في الوضع الأونلاين (جيميناي) بس — الوضع ده فصحى"
}
