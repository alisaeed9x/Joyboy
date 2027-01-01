package com.tttt.subtitler

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * (v2135) إعادة تشغيل التطبيق بشكل مضمون (نفس فكرة ProcessPhoenix): بتشتغل في عملية لوحدها (:restart)،
 * بتقتل العملية الرئيسية وبعدين تفتح التطبيق من الأول. قبل كده التطبيق كان بيقتل نفسه وهو لسه بيفتح نفسه، فكان بيقفل ومايرجعش.
 */
class RestartAct : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        try {
            val next = intent.getParcelableExtra<Intent>("next")
            val pid = intent.getIntExtra("pid", -1)
            if (pid > 0) android.os.Process.killProcess(pid)
            if (next != null) { next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK); startActivity(next) }
        } catch (_: Throwable) {}
        finish()
        Handler(Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 300L)
    }
}
