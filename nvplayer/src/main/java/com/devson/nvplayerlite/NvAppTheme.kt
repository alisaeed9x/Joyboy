package com.devson.nvplayerlite

/**
 * (Joyboy v2135) جسر ثيم التطبيق ← مشغّل Lite. التطبيق بيسجّل `provider` (PlyNvPlug) وبيرجّع:
 * [داكن؟(1/0)، primary، bg، surface، card، text، muted] — أو null فيفضل ثيم المشغّل الخاص.
 */
object NvAppTheme {
    @Volatile var provider: (() -> IntArray?)? = null
    fun get(): IntArray? = try { provider?.invoke()?.takeIf { it.size >= 7 } } catch (_: Throwable) { null }
}
