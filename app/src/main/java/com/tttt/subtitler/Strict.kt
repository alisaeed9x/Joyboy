package com.tttt.subtitler

/**
 * المعرّف بيتخزّن في tr_mode_id.
 */
object Strict {
    fun id(): String = try {
        EngineRegistry.cfg().str("tr_mode_id", "")
    } catch (_: Throwable) { "" }
    const val NO_VISUAL_MSG = "👁 الوضع البصري شغّال في الوضع الأونلاين (جيميناي) بس"
    const val NO_DIALECT_MSG = "🗣 اللهجات في الوضع الأونلاين (جيميناي) بس"
}
