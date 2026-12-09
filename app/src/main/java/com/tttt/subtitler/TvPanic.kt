package com.tttt.subtitler

import android.app.Activity

/**
 * (v1785 — تدقيق4-1) 🚨 قفل الطوارئ من ريموت التلفزيون: ضغطة مطولة على زرار الباور في الريموت
 * بتسأل وبعدين بتقفل أي مشغّل Joyboy شغّال على التلفزيون فورًا — من غير ما يتحفظ في «آخر المشغّلة».
 * ما اتجرّبش على جهاز.
 */
object TvPanic {
    fun ask(act: Activity) {
        try {
            GAlert(act).setTitle("🚨 قفل طوارئ")
                .setMessage("هيقفل المشغّل الشغّال على التلفزيون فورًا، ومش هيتحفظ في «آخر المشغّلة».")
                .setPositiveButton("اقفل دلوقتي") { _, _ ->
                    Thread {
                        try { RemoteClient.player("panic") } catch (_: Throwable) {}
                    }.also { it.isDaemon = true }.start()
                }
                .setNegativeButton("إلغاء", null)
                .show()
        } catch (e: Throwable) { LogStore.err("TvPanic:ask", e) }
    }
}
