package com.devson.nvplayerlite

import java.util.concurrent.ConcurrentHashMap

/** (Joyboy) هيدرز الطلب (Referer / User-Agent / Cookie) لكل لينك — بيتحط من NvLiteActivity وPlayerManager بيقراه */
object NvHttp {
    private val map = ConcurrentHashMap<String, Map<String, String>>()
    @Volatile private var global: Map<String, String> = emptyMap()

    fun set(url: String, headers: Map<String, String>) { if (headers.isNotEmpty()) map[url] = headers }
    fun setGlobal(headers: Map<String, String>) { global = headers }
    fun forUrl(url: String): Map<String, String>? = map[url] ?: global.takeIf { it.isNotEmpty() }
}

/** (Joyboy) الجسر بين المشغّل الجديد وباقي Joyboy: التطبيق بيسجّل الدوال دي في JoyApp */
object NvHost {
    class Resolved(val url: String, val audio: String?, val ua: String, val title: String)

    /** يوتيوب: id الفيديو ← لينك مباشر (بيتنده على thread خلفي) */
    @Volatile var resolveYoutube: ((String) -> Resolved?)? = null

    /** فتح المشغّل الأساسي بنفس الـintent (لما Lite ما يقدرش يشغّل المصدر ده) */
    @Volatile var openClassic: ((android.app.Activity, android.content.Intent) -> Unit)? = null
}

/** (Joyboy) المشغّل الحيّ حاليًا (لـPlayerHub) */
object NvLive {
    @Volatile var act: NvLiteActivity? = null
}
