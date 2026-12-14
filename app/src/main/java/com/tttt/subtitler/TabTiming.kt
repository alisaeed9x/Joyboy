package com.tttt.subtitler

import android.os.SystemClock

/**
 * (v1958) قياس زمن الانتقال بين التبويبات — بيسجّل في اللوج بنفس شكل YtTiming.
 * الغرض: نعرف التكلفة الحقيقية لكل تبويب (بارد وسخن) قبل أي تحسين.
 * كل سطر: "⏱ تبويب <الاسم>: <المرحلة> +Nms"
 */
object TabTiming {
    private var t0 = 0L
    private var cur = ""

    fun begin(tab: String) { cur = tab; t0 = SystemClock.uptimeMillis() }

    fun mark(stage: String) {
        val t = t0
        if (t <= 0L) return
        val ms = SystemClock.uptimeMillis() - t
        try { LogStore.add("⏱ تبويب $cur: $stage +" + ms + "ms") } catch (_: Throwable) {}
        try { CheckLog.check(CheckLog.TOPIC_NAV, "tab_timing", "انتقال", "زمن التبديل", "$cur · $stage · " + ms + "ms", true) } catch (_: Throwable) {}
    }

    fun done() {
        val t = t0
        if (t <= 0L) return
        val ms = SystemClock.uptimeMillis() - t
        try { LogStore.add("⏱ تبويب $cur: ظهر = " + ms + "ms من الضغطة") } catch (_: Throwable) {}
        try { CheckLog.check(CheckLog.TOPIC_NAV, "tab_timing", "انتقال", "الزمن الكلي من الضغطة", "$cur · " + ms + "ms", true) } catch (_: Throwable) {}
        t0 = 0L
    }
}
