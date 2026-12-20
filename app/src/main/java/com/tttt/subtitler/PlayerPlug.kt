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
    val control: PlayerControl   // (v2125 — مرحلة 2) الوصلة الحيّة: التلفزيون/Brain/الطوارئ/الحارس/الإشعار بيكلّموها عن طريق PlayerHub بس
    fun available(): Boolean = true
}
