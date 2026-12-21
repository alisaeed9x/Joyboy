package com.tttt.subtitler

import android.app.Activity

/**
 * (v2124 — مرحلة 1) عقد المشغّل: كل مشغّل جوه التطبيق بيبقى object بيطبّق الواجهة دي.
 * إضافة مشغّل = ملف Ply<Name>Plug.kt + سطر في PlayerList.kt. PlayerRegistry / PlayerLauncher مابيذكروش اسم أي مشغّل.
 * المرحلة 2 هتزوّد العقد بالأزرار المشتركة (ترجمة · محرك · إعدادات الترجمة · اللوج · الجمل) والقدرات.
 */
interface PlayerPlug {
    val id: String   // حروف صغيرة، بيتخزن في إعداد player_id
    val nameAr: String
    val icon: String
    val activityClass: Class<out Activity>
    val caps: Set<String>   // (v2128) اللي المشغّل بيدعمه (PlayerCaps) — اللي مش معلن بيتحوّل تلقائي للأساسي
    val slots: List<String>   // (v2128) أماكن تركيب أزرار Joyboy في المشغّل ده (PlayerSlots)
    /** (v2136) أكتيفيتي «صفحة المشاهدة» (فيديو فوق وصفحة يوتيوب تحته) لو المشغّل بيدعمها، وإلا null ويوتيوب بيفتح في المشغّل نفسه */
    val ytPageClass: Class<out Activity>? get() = null
    /** (v2136) قسم إعدادات المشغّل ده جوه شاشة الإعدادات (id تبويب) لو ليه، وإلا ملاحظة بتتعرض في «المشغّلات» */
    val settingsTab: String? get() = null
    val settingsNote: String get() = ""
    /** (v2141) true = المشغّل بيركّب أزرار Joyboy على شبكة (JoyLayout) فالمستخدم بيحطها بإيده في «المشغّلات» */
    val gridLayout: Boolean get() = false
    val control: PlayerControl   // (v2125 — مرحلة 2) الوصلة الحيّة: التلفزيون/Brain/الطوارئ/الحارس/الإشعار بيكلّموها عن طريق PlayerHub بس
    fun available(): Boolean = true
}

/** (v2128 — مرحلة 10) قدرات المشغّل. مشغّل ما يعلنش قدرة = مايتفتحش لمصدر محتاجها (PlayerRegistry.chosenFor) ويرجع للأساسي */
object PlayerCaps {
    const val URL = "url"; const val LOCAL = "local"; const val HLS = "hls"; const val LIVE = "live"; const val PARTIAL = "partial"
    const val YOUTUBE = "youtube"; const val PIP = "pip"; const val TV_REMOTE = "tv_remote"
    const val TR_AUDIO = "tr_audio"; const val TR_VISUAL = "tr_visual"; const val SRT = "srt"; const val QUEUE = "queue"; const val STUDY = "study"
    val ALL: Set<String> = setOf(URL, LOCAL, HLS, LIVE, PARTIAL, YOUTUBE, PIP, TV_REMOTE, TR_AUDIO, TR_VISUAL, SRT, QUEUE, STUDY)
}

/** (v2128) أماكن تركيب أزرار Joyboy في المشغّل: علوي · سفلي · جانب · قايمة ⋯ · فوق الفيديو. «hidden» مش مكان — معناها الزرار مخفي */
object PlayerSlots {
    const val TOP = "top"; const val BOTTOM = "bottom"; const val SIDE = "side"; const val MORE = "more"; const val OVERLAY = "overlay"; const val HIDDEN = "hidden"
    val ALL: List<String> = listOf(TOP, BOTTOM, SIDE, MORE, OVERLAY)
    fun label(s: String): String = when (s) { TOP -> "فوق"; BOTTOM -> "تحت"; SIDE -> "جنب"; MORE -> "قايمة ⋯"; OVERLAY -> "على الفيديو"; else -> "مخفي" }
}
