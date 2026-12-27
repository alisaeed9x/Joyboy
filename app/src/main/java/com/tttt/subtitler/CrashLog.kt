package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.io.File

/** بيسجّل سبب أي كراش (مع آخر سطور اللوج) في ملف، ويعرضه في أول فتح بعدها عشان نعرف نصلّحه */
object CrashLog {
    private var exitLogged = false   // (v1977) سطر «آخر خروج» مرة واحدة في الجلسة (كان بيتكرر مع كل شاشة)
    private var installed = false
    /** (v471) اسم آخر شاشة كانت ظاهرة — بيتكتب في تقرير الكراش لأن الـ stack بتاع الـ layout مفيهوش أي كلاس من التطبيق */
    @Volatile private var lastAct = ""
    private fun file(c: Context) = File(c.filesDir, "last_crash.txt")
    private fun seen(c: Context) = File(c.filesDir, "last_crash_seen.txt")
    fun install(c: Context) {
        if (installed) return
        installed = true
        val app = c.applicationContext
        LogStore.init(app)
        try { TvModeFab.install(app) } catch (_: Throwable) {}   // (v554) زرار وضع التلفزيون العايم
        val f = file(app)
        try {
            (app as android.app.Application).registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
                override fun onActivityCreated(a: Activity, b: android.os.Bundle?) { lastAct = a.javaClass.simpleName + " (created)" }
                override fun onActivityStarted(a: Activity) {}
                override fun onActivityResumed(a: Activity) { lastAct = a.javaClass.simpleName }
                override fun onActivityPaused(a: Activity) {}
                override fun onActivityStopped(a: Activity) {}
                override fun onActivitySaveInstanceState(a: Activity, b: android.os.Bundle) {}
                override fun onActivityDestroyed(a: Activity) {}
            })
        } catch (_: Throwable) {}
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val st = android.util.Log.getStackTraceString(e).take(6000)
                LogStore.add("💥 CRASH في thread ${t.name} · شاشة: $lastAct · ${LogStore.heapLine()}\n$st")
                val tail = LogStore.lastLines(LogStore.currentText(20000), 40)   // (v1816) آخر السطور كانت بتتحسب مرتين ومش بتتكتب في نسخة Downloads
                // (v1817) النسخة والجهاز أول سطر: الملف اللي بيتقرأ من بره التطبيق مكانش فيه ولا رقم النسخة ولا نوع الجهاز
                val head = try { LogStore.header(app) } catch (_: Throwable) { "" }
                f.writeText(head + "\nthread: ${t.name} · screen: $lastAct\n$st\n\n— آخر سطور اللوج —\n" + tail)
                try {   // (v1543) نسخة في Downloads تتقرى من مدير الملفات من غير adb (أندرويد 10+)
                    if (android.os.Build.VERSION.SDK_INT >= 29) {
                        // (v1816) ملف واحد بس: بنمسح النسخة القديمة اللي بنفس الاسم قبل الكتابة (كان كل كراش بيعمل joyboy-crash (1)(2)…)
                        try {
                            app.contentResolver.delete(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                                android.provider.MediaStore.Downloads.DISPLAY_NAME + "=?", arrayOf("joyboy-crash.txt"))
                        } catch (_: Throwable) {}
                        val cv = android.content.ContentValues()
                        cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, "joyboy-crash.txt")
                        cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain")
                        val uri = app.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                        // (v1816) نسخة Downloads بقت شايلة آخر ٤٠ سطر لوج زي الملف الداخلي — قبل كده كانت الـ stack لوحده، فالملف اللي بيتبعت مكنش فيه أي سياق
                        if (uri != null) app.contentResolver.openOutputStream(uri, "wt")?.use { it.write((head + "\nthread: ${t.name} · screen: $lastAct\n$st\n\n— آخر سطور اللوج —\n" + tail).toByteArray(Charsets.UTF_8)) }
                    }
                } catch (_: Throwable) {}
            } catch (_: Throwable) {}
            old?.uncaughtException(t, e)
        }
    }
    /** (v1543) فيه كراش متسجّل ولم يتعرض؟ (ملف التتبّع بس — الخروج غير الطبيعي بيتعرض من showIfAny زي ما هو) */
    fun hasPending(c: Context): Boolean = try { if (DeviceUi.isTv(c)) { TvCrash.stash(c, ""); false } else file(c).exists() } catch (_: Throwable) { false }
    private var checkedOnce = false   // (v2000) الفحص مرة واحدة في الجلسة: كان بيقرا ملفات وبيسأل النظام عن سبب الخروج في كل onResume (قرص + binder على الواجهة)
    fun showIfAny(a: Activity) {
        if (checkedOnce) return
        checkedOnce = true
        var crash = ""
        if (DeviceUi.isTv(a)) TvCrash.stash(a, "")   // التلفزيون: من غير شاشة — اللوج بيروح للموبايل
        val f = file(a)
        if (f.exists()) {
            crash = try { f.readText() } catch (_: Exception) { "" }
            try { f.copyTo(seen(a), true) } catch (_: Exception) {}
            f.delete()
        }
        val ex = LogStore.lastExit(a)
        val seenTs = Cfg.str("exit_seen_ts", "0").toLongOrNull() ?: 0L
        val showEx = ex != null && ex.abnormal && ex.ts > seenTs
        if (ex != null && ex.ts != seenTs) Cfg.put("exit_seen_ts", ex.ts.toString())
        // (v1717) سبب آخر خروج بيتكتب في لوج الجلسة الجديدة دايمًا (حتى لو مش «غير طبيعي») — أي لوج علي يبعته بعد كراش بيشيل السبب
        try { if (!exitLogged) { exitLogged = true; if (ex != null) LogStore.add("⏪ آخر خروج قبل الجلسة دي · " + ex.text.replace("\n", " · ").take(300) + (if (ex.abnormal) " · (غير طبيعي)" else " · (طبيعي)")) else LogStore.add("⏪ آخر خروج: مفيش سجل (أندرويد أقدم من 11 أو مفيش تاريخ)") } } catch (_: Throwable) {}
        if (crash.isBlank() && !showEx) return
        val prevTail = LogStore.lastLines(LogStore.prevText(40000), 30)
        val shown = (if (showEx) ex!!.text + "\n\n" else "") + (if (crash.isNotBlank()) crash.take(1500) + "\n\n" else "") +
            (if (crash.isBlank() && prevTail.isNotBlank()) "— آخر سطور اللوج قبل ما يقفل —\n$prevTail" else "")
        val full = LogStore.header(a) + "\n\n" + (if (showEx) ex!!.text + "\n\n" else "") + crash + "\n\n— اللوج الكامل للجلسة اللي فاتت —\n" + LogStore.prevText(60000)
        if (DeviceUi.isTv(a)) { TvCrash.stash(a, full); return }
        try {
            GAlert(a).setTitle("⚠ التطبيق قفل المرة اللي فاتت").setMessage(shown.take(3500))
                .setPositiveButton("📋 نسخ") { _, _ ->
                    (a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("crash", full))
                    Notice.show(a, ("اتنسخ — ابعته لي").toString(), 2300L)
                }.setNegativeButton("إغلاق", null).show()
        } catch (_: Exception) {}
    }
}
