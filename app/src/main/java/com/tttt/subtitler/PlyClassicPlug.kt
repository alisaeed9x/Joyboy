package com.tttt.subtitler

import android.app.Activity

/** (v2124) المشغّل الحالي بالظبط — نفس PlayerActivity من غير أي تغيير، متسجّل كأول مشغّل */
object ClassicPlayerPlug : PlayerPlug {
    override val id = "classic"
    override val nameAr = "المشغّل الأساسي"
    override val icon = "▶"
    override val activityClass: Class<out Activity> = PlayerActivity::class.java
}
