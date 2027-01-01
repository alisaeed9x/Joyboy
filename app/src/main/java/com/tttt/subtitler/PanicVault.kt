package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * (v2105) 🔐 مخزن «آخر جلسة قبل الأحمر» — مواصفاته في docs/PANIC_RULES.md.
 * الإعداد pv_on (الافتراضي مقفول): لو مقفول مفيش أي نسخة بتتحفظ والمخزن بيتمسح.
 * قبل مسح الطوارئ بنسخ بيانات الجلسة (سجلات الفيديو/المشاهدة/الترجمة + سجل البحث والتابات) في filesDir/.pv،
 * والاسترجاع بيرجّعها ويرجّع مرساة الجلسة لوقتها الأصلي (عشان الأحمر التاني يمسحها هي كمان) ويعيد تشغيل التطبيق.
 * مش بيحفظ: ملفات التحميل نفسها (الأحمر بيمسحها).
 */
object PanicVault {
    private const val KEY_ON = "pv_on"
    private val FILES = listOf("trlib.json", "recent.json", "watch_stats.json", "dl_history.json", "netlog.json", "netledger.json", "web_videos.json", "br_history.json", "hist_backup.json")
    private val DIRS = listOf("progress", "webthumbs", "logarc", "dub")   // (v2155) dub = كاش صوت الدبلجة (مشتق من الفيديو)
    /** (v2116) + فولدرات تقدّم المحركات الجديدة (progress-*) */
    private fun dirsNow(ctx: Context): List<String> = DIRS + ProgressDirs.names(ctx).filter { it !in DIRS }
    private val DBS = listOf("clint_search_history.db", "clint_tabs.db")
    private val SUF = listOf("", "-wal")   // (v2121) من غير -shm: ملف الفهرس ده بيتبني من جديد، ونسخة قديمة منه مع WAL جديد بتبوّظ الداتابيز
    /** ملفات بتتمسح بالكامل بعد الطوارئ (لوجات + كاشات مشتقة من الفيديوهات) — مفيهاش بيانات بيكتبها المستخدم */
    private val SWEEP = listOf(
        "session_log.txt", "prev_log.txt", "prev2_log.txt", "prev3_log.txt", "last_crash.txt", "last_crash_seen.txt", "tv_crash_out.txt", "tv_crash_in.txt", "joyboy-crash.txt", "clint-download-log.txt",
        "trcache_v469.json", "lib_cache_videos.json", "srt_written.txt", 
        "alts.json", "av_cache.json", "yt_snap_1.json", "yt_home.json", "yt_mt_home.json", "yt_rss2.json", "yt_rss_v.json", "yt_feed.json")

    private fun root(ctx: Context) = File(ctx.filesDir, ".pv")
    fun enabled(): Boolean = try { Cfg.bool(KEY_ON, false) } catch (_: Throwable) { false }

    private fun vaultSince(ctx: Context): Long = try { File(root(ctx), "meta").readText().lines().firstOrNull()?.trim()?.toLongOrNull() ?: -1L } catch (_: Throwable) { -1L }

    /** فيه نسخة محفوظة والميزة شغّالة؟ (لو الميزة اتقفلت المخزن بيتمسح هنا) */
    fun available(ctx: Context): Boolean {
        if (!enabled()) { try { if (root(ctx).exists()) root(ctx).deleteRecursively() } catch (_: Throwable) {}; return false }
        return vaultSince(ctx) > 0L
    }

    private fun hasActivity(ctx: Context, since: Long): Boolean {
        val all = ArrayList<File>()
        for (n in FILES) if (n != "netlog.json" && n != "netledger.json") all.add(File(ctx.filesDir, n))   // (v2184) لوجات النت بتتكتب طول الوقت ومش «نشاط»
        for (d in dirsNow(ctx)) File(ctx.filesDir, d).listFiles()?.let { all.addAll(it) }
        return all.any { it.exists() && it.lastModified() > since + 10_000L }
    }

    /** قبل مسح الطوارئ: احفظ نسخة من الجلسة (لو فيه نشاط جديد ومحفوظش قبل كده — الأحمر المتكرر مايكتبش فوق النسخة بحاجة فاضية) */
    @Synchronized fun snapshot(ctx: Context, since: Long) {
        if (!available(ctx) && !enabled()) return
        if (vaultSince(ctx) == since) return
        if (!com.jhaiian.clint.app.JoyHost.browserActivity && !hasActivity(ctx, since)) return
        com.jhaiian.clint.app.JoyHost.browserActivity = false
        val tmp = File(ctx.filesDir, ".pv_tmp")
        try {
            tmp.deleteRecursively(); tmp.mkdirs()
            val fd = File(tmp, "f"); fd.mkdirs()
            for (n in FILES) { val s = File(ctx.filesDir, n); if (s.isFile) s.copyTo(File(fd, n), true) }
            for (d in dirsNow(ctx)) { val s = File(ctx.filesDir, d); if (s.isDirectory) s.copyRecursively(File(fd, d), true) }
            val db = File(tmp, "d"); db.mkdirs()
            for (n in DBS) for (x in SUF) { val s = File(ctx.getDatabasePath(n).path + x); if (s.isFile) s.copyTo(File(db, n + x), true) }
            File(tmp, "meta").writeText(since.toString() + "\n" + System.currentTimeMillis())
            root(ctx).deleteRecursively()
            tmp.renameTo(root(ctx))
        } catch (e: Throwable) { try { tmp.deleteRecursively() } catch (_: Throwable) {}; LogStore.err("vault:snap", e) }
    }

    /** بعد الطوارئ: امسح اللوجات والكاشات المشتقة (مش بيتأثر بالإعداد) */
    fun sweep(ctx: Context, since: Long) {
        // (v2184) السجلات دي ليها وقت: امسح الجلسة دي بس
        try { YtHistory.clearSince(ctx, since) } catch (_: Throwable) {}
        try { ClipHistory.clearSince(ctx, since) } catch (_: Throwable) {}
        YtTitles.clear()
        for (n in SWEEP) for (d in listOf(ctx.filesDir, ctx.cacheDir)) { try { File(d, n).delete() } catch (_: Throwable) {} }
    }

    /** بيرجّع وقت بداية الجلسة الأصلي أو -1 لو فشل */
    private fun restore(ctx: Context): Long {
        val r = root(ctx)
        val since = vaultSince(ctx)
        if (since <= 0L) return -1L
        try {
            val fd = File(r, "f")
            for (n in FILES) { val s = File(fd, n); val t = File(ctx.filesDir, n); if (s.isFile) s.copyTo(t, true) else t.delete() }
            for (d in (dirsNow(ctx) + (fd.list()?.filter { it.startsWith("progress-") } ?: emptyList())).distinct()) { val t = File(ctx.filesDir, d); t.deleteRecursively(); val s = File(fd, d); if (s.isDirectory) s.copyRecursively(t, true) }
            val db = File(r, "d")
            for (n in DBS) {
                for (x in SUF) { val t = File(ctx.getDatabasePath(n).path + x); val s = File(db, n + x); if (s.isFile) s.copyTo(t, true) else t.delete() }
                try { File(ctx.getDatabasePath(n).path + "-shm").delete(); File(ctx.getDatabasePath(n).path + "-journal").delete() } catch (_: Throwable) {}
            }
        } catch (e: Throwable) { LogStore.err("vault:restore", e); return -1L }
        try { r.deleteRecursively() } catch (_: Throwable) {}
        return since
    }

    private const val ANCHOR_PREFS = "joy_panic_anchor"

    /** (v2121) الاسترجاع بقى على مرحلتين: هنا بنعلّم «استرجاع معلّق» ونعيد تشغيل العملية، والنسخ الفعلي بيحصل في أول لحظة من التشغيل الجديد (applyPending) قبل ما أي داتابيز أو ملف يتفتح.
     *  قبل كده كان بيكتب فوق clint_tabs.db وهي مفتوحة والتطبيق شغّال، فالمتصفح كان بيكرّش (SQLite على ملف اتبدّل من تحته). */
    fun restoreAndRestart(act: Activity) {
        val app = act.applicationContext
        Thread {
            val since = vaultSince(app)
            val ok = since > 0L && try { File(root(app), "pending").writeText(since.toString()); true } catch (e: Throwable) { LogStore.err("vault:stage", e); false }
            Handler(Looper.getMainLooper()).post {
                if (!ok) { try { android.widget.Toast.makeText(app, "ما اتعملش", android.widget.Toast.LENGTH_SHORT).show() } catch (_: Throwable) {}; return@post }
                // (v2135) إعادة التشغيل بعملية وسيطة (RestartAct في :restart) بتقتل الرئيسية وتفتح التطبيق بنفسها؛ لو فشلت: الطريقة القديمة
                var viaPhoenix = false
                try {
                    val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)
                    if (launch != null) {
                        val r = Intent(app, RestartAct::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            .putExtra("next", launch).putExtra("pid", android.os.Process.myPid())
                        app.startActivity(r); viaPhoenix = true
                    }
                } catch (e: Throwable) { LogStore.err("vault:phoenix", e) }
                if (!viaPhoenix) {
                    try {
                        val i = app.packageManager.getLaunchIntentForPackage(app.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        if (i != null) app.startActivity(i)
                    } catch (_: Throwable) {}
                    Handler(Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 400L)
                }
            }
        }.also { it.isDaemon = true }.start()
    }

    /** بيتنده من JoyApp.onCreate أول سطر (العملية الرئيسية بس): لو فيه استرجاع معلّق بينفّذه قبل ما أي حاجة تفتح الملفات أو الداتابيز */
    fun applyPending(ctx: Context) {
        try {
            if (!File(root(ctx), "pending").isFile) return
            val since = restore(ctx)   // بيمسح المخزن بعد النجاح
            val msg = if (since > 0L) "🔐 استرجاع الجلسة اتطبّق أول التشغيل" else "🔐 استرجاع الجلسة فشل (restore رجّعت $since)"
            try { Handler(Looper.getMainLooper()).postDelayed({ try { LogStore.add(msg) } catch (_: Throwable) {} }, 2500L) } catch (_: Throwable) {}   // يظهر في لوج الجلسة عشان نعرف الاسترجاع حصل ولا لأ
            if (since > 0L) {
                try { ctx.getSharedPreferences(ANCHOR_PREFS, Context.MODE_PRIVATE).edit().putLong("since", since).putBoolean("keep", true).commit() } catch (_: Throwable) {}   // المرساة ترجع لبداية الجلسة الأصلية (commit عشان loadSessionAnchor بعده على طول)
            } else { try { File(root(ctx), "pending").delete() } catch (_: Throwable) {} }
        } catch (e: Throwable) { LogStore.err("vault:apply", e); try { File(root(ctx), "pending").delete() } catch (_: Throwable) {} }
    }
}
