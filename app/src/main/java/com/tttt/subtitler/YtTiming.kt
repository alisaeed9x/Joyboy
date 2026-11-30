package com.tttt.subtitler

/**
 * (v1476) قياس زمن دخول يوتيوب: من أول ضغطة على التبويب لحد أول قايمة كروت. بيكتب في اللوج بس (LogStore)،
 * ومفيش أي تأثير على السلوك. هدفه نعرف سبب البطء الحقيقي بالأرقام (ما اتجرّبش على جهاز).
 */
object YtTiming {
    @Volatile private var t0 = 0L

    fun start() { t0 = android.os.SystemClock.uptimeMillis() }

    fun mark(label: String) {
        val t = t0
        if (t <= 0L) return
        try { LogStore.add("⏱ يوتيوب: " + label + " +" + (android.os.SystemClock.uptimeMillis() - t) + "ms") } catch (_: Throwable) {}
    }

    fun done(label: String) {
        val t = t0
        if (t <= 0L) return
        t0 = 0L
        try { LogStore.add("⏱ يوتيوب: " + label + " = " + (android.os.SystemClock.uptimeMillis() - t) + "ms من الضغطة") } catch (_: Throwable) {}
    }
}
