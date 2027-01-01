package com.tttt.subtitler

import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean

/**
 * مراقب الواجهة: لو الخيط الرئيسي وقف أكتر من ثانيتين بيسجّل في 📜 اللوجز «⛔ الواجهة واقفة» ومعاها مكان الوقوف بالظبط،
 * عشان نعرف سبب أي هنج أو شاشة «التطبيق لا يستجيب» من اللوج نفسه.
 */
object UiWatchdog {
    private val started = AtomicBoolean(false)
    @Volatile private var beat = System.currentTimeMillis()
    /** (v1547) التقارير بتتسلّح بعد ما شاشة البداية تخلص بناءها — قبل كده وقت بناء الواجهة نفسها على موبايل ضعيف كان بيتسجّل «⛔ الواجهة واقفة» مع كل تشغيلة وهو مش هنج حقيقي */
    @Volatile private var armed = false
    fun arm() { beat = System.currentTimeMillis(); armed = true }

    fun start() {
        if (!started.compareAndSet(false, true)) return
        val main = Looper.getMainLooper(); val h = Handler(main)
        val pending = AtomicBoolean(false)
        Thread {
            var reported = 0L; var lastLoop = System.currentTimeMillis()
            val samples = ArrayList<Array<StackTraceElement>>()   // (v1977) عينات stack وقت الوقوف: أكتر سطر كود عندنا اتلاقى = المتهم
            var peak = 0L; var told = false
            while (true) {
                if (pending.compareAndSet(false, true)) h.post { beat = System.currentTimeMillis(); pending.set(false) }
                try { Thread.sleep(200) } catch (_: InterruptedException) { return@Thread }
                val now = System.currentTimeMillis()
                // (v150) لو اللفة نفسها اتأخرت كتير = العملية كلها اتجمّدت (أندرويد جمّد التطبيق في الخلفية): مش هنج حقيقي
                if (now - lastLoop > 3000) { lastLoop = now; beat = now; samples.clear(); peak = 0L; told = false; continue }
                lastLoop = now
                if (!armed) { beat = now; continue }   // (v1547) لسه في بناء شاشة البداية — مفيش تقارير
                val stall = now - beat
                if (stall > 600) {
                    if (samples.size < 40) { try { samples.add(main.thread.stackTrace) } catch (_: Throwable) {} }
                    if (stall > peak) peak = stall
                } else if (peak > 0L) {   // (v1977) الوقوف خلص: لو أطول من 800ms ومتبلّغش عنه كـ«واقفة» نسجّل «تقلة» بالكود المتهم
                    if (!told && peak >= 800L) { try { LogStore.add("🐌 الواجهة تقلت " + peak + "ms · " + summarize(samples) + CodeTrace.ctx()) } catch (_: Throwable) {} }
                    samples.clear(); peak = 0L; told = false
                }
                if (stall > 2000 && now - reported > 4000) {
                    reported = now; told = true
                    val st = try {
                        main.thread.stackTrace.take(14).joinToString(" ← ") { it.className.substringAfterLast('.') + "." + it.methodName + ":" + it.lineNumber }
                    } catch (_: Throwable) { "؟" }
                    LogStore.add("⛔ الواجهة واقفة ${stall / 1000}ث · " + summarize(samples) + CodeTrace.ctx() + " · $st")
                }
            }
        }.apply { isDaemon = true; name = "ui-watchdog" }.start()
    }

    /** (v1977) أكتر سطر كود Joyboy اتلاقى في العينات + أكتر حاجة بتتنفّذ (الورقة) — بيحدد المتهم من غير تخمين */
    private fun summarize(s: List<Array<StackTraceElement>>): String {
        if (s.isEmpty()) return "من غير عينات"
        val app = HashMap<String, Int>(); val leaf = HashMap<String, Int>()
        for (st in s) {
            if (st.isNotEmpty()) { val l = st[0]; val k = l.className.substringAfterLast('.') + "." + l.methodName; leaf[k] = (leaf[k] ?: 0) + 1 }
            val f = st.firstOrNull { CodeTrace.isApp(it.className) }
            if (f != null) { val k = f.className.substringAfterLast('.') + "." + f.methodName + ":" + f.lineNumber; app[k] = (app[k] ?: 0) + 1 }
        }
        fun top(m: Map<String, Int>): String = m.entries.sortedByDescending { it.value }.take(2).joinToString(" | ") { it.key + " ×" + it.value + "/" + s.size }
        return "🔥 كود: " + (top(app).ifEmpty { "مفيش كود عندنا (نظام/مكتبة)" }) + " · بيعمل: " + top(leaf)
    }
}
