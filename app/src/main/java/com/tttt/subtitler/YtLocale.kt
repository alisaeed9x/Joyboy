package com.tttt.subtitler

import java.util.Locale

/**
 * (v471) لغة وبلد محتوى يوتيوب في مكان واحد (كانت متفرّقة: NewPipe عربي/مصر، طلبات الحساب عربي/مصر، والباقي ثابت).
 * الإعداد yt_hl: auto (لغة الجهاز؛ عربي لو مش معروفة) · ar · en · …
 * بيتستخدم في: تهيئة NewPipe، طلبات InnerTube بتاعة الحساب والطلبات الخفيفة، وهيدر Accept-Language.
 */
object YtLocale {
    fun hl(): String {
        val v = try { Cfg.str("yt_hl", "auto").trim().lowercase() } catch (_: Throwable) { "auto" }
        if (v.isNotEmpty() && v != "auto") return v
        val d = try { I18n.code() } catch (_: Throwable) { "" }   // (v1270) تلقائي = لغة التطبيق المختارة
        return if (d.isBlank() || d == "und") "ar" else d
    }

    @Volatile private var glAt = 0L
    @Volatile private var glVal = ""

    /** (v2077 — طلب علي) بلد المحتوى = البلد المسجّل عليه الموبايل (شريحة الخط ← الشبكة الحالية ← إعدادات الجهاز) — مش لازم تسجّل دخول. yt_gl بيغلبهم لو اتحدد بإيدك. */
    fun gl(): String {
        val ov = try { Cfg.str("yt_gl", "auto").trim().uppercase() } catch (_: Throwable) { "" }
        if (ov.length == 2) return ov
        val now = System.currentTimeMillis()
        if (glVal.isNotEmpty() && now - glAt < 60_000L) return glVal
        var d = ""
        try {
            val tm = JoyApp.inst?.getSystemService(android.content.Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
            val sim = tm?.simCountryIso.orEmpty().trim().uppercase()
            val net = tm?.networkCountryIso.orEmpty().trim().uppercase()
            d = if (sim.length == 2) sim else if (net.length == 2) net else ""
        } catch (_: Throwable) {}
        if (d.length != 2) d = try { Locale.getDefault().country.uppercase() } catch (_: Throwable) { "" }
        if (d.length != 2) d = if (hl() == "ar") "EG" else "US"
        glVal = d; glAt = now
        return d
    }

    fun acceptLanguage(): String { val h = hl(); return if (h == "en") "en-" + gl() + ",en;q=0.9" else h + "-" + gl() + "," + h + ";q=0.9,en;q=0.8" }

    /** اسم اللغة المعروض في الإعدادات */
    val names = listOf("تلقائي (لغة التطبيق)", "العربية", "English")
    val values = listOf("auto", "ar", "en")
}
