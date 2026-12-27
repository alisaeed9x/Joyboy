package com.tttt.subtitler

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.io.File
import java.lang.ref.WeakReference

/** كراش التلفزيون: التلفزيون بيحفظ اللوج من غير شاشة، والموبايل المقترن بيسحبه ويعرضه بزرار نسخ */
object TvCrash {
    private fun out(c: Context) = File(c.filesDir, "tv_crash_out.txt")      // على التلفزيون: مستني الموبايل
    private fun inbox(c: Context) = File(c.filesDir, "tv_crash_in.txt")     // على الموبايل: مستني العرض
    @Volatile private var top: WeakReference<Activity>? = null
    private var showing = false

    /** التلفزيون: full = التقرير الكامل؛ فاضي = انقل ملف الكراش لو موجود */
    fun stash(c: Context, full: String) {
        try {
            val f = File(c.filesDir, "last_crash.txt")
            val txt = if (full.isNotBlank()) full else if (f.exists()) f.readText() else ""
            if (txt.isBlank()) return
            val old = if (out(c).exists()) out(c).readText() else ""
            out(c).writeText((txt + "\n\n" + old).take(120_000))
            f.delete()
        } catch (e: Throwable) { LogStore.err("TvCrash:stash", e) }
    }
    fun has(c: Context): Boolean = try { out(c).exists() } catch (_: Throwable) { false }
    fun pending(c: Context): String = try { if (out(c).exists()) out(c).readText() else "" } catch (_: Throwable) { "" }
    fun ack(c: Context) { try { out(c).delete() } catch (_: Throwable) {} }

    fun received(c: Context, log: String) {
        try { inbox(c).writeText(log) } catch (e: Throwable) { LogStore.err("TvCrash:received", e); return }
        top?.get()?.let { a -> a.runOnUiThread { show(a) } }
    }
    fun attach(a: Activity) { top = WeakReference(a); show(a) }

    private fun show(a: Activity) {
        if (showing || a.isFinishing || a.isDestroyed) return
        val f = inbox(a)
        val log = try { if (f.exists()) f.readText() else "" } catch (_: Throwable) { "" }
        if (log.isBlank()) return
        try {
            showing = true
            GAlert(a).setTitle("📺 ده لوج التلفزيون").setMessage("التطبيق على التلفزيون قفل. انسخ اللوج وابعته.\n\n" + log.take(2500))
                .setPositiveButton("📋 نسخ") { _, _ ->
                    (a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("tv crash", log))
                    f.delete(); showing = false
                    Notice.show(a, "اتنسخ — ابعته لي", 2300L)
                }.setNegativeButton("إغلاق") { _, _ -> f.delete(); showing = false }
                .setOnCancelListener { showing = false }.show()
        } catch (e: Throwable) { showing = false; LogStore.err("TvCrash:show", e) }
    }
}
