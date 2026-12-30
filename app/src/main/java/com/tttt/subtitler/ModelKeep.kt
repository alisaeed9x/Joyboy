package com.tttt.subtitler

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File

/**
 * (v2354) الموديلات والمحركات المنزّلة تفضل بعد مسح البرنامج: نسخة منها برّه مساحة البرنامج (.Subtitler/keep)
 * وترجع بعد التثبيت. محتاج «إدارة كل الملفات». keep_manifest.txt = اللي كان موجود آخر مرة، عشان اللي إنت مسحته ما يرجعش.
 */
object ModelKeep {
    private val DIRS = listOf("models", "nativelibs", "bigassets", "fonts")
    private const val SPARE = 500L * 1024 * 1024
    private val io = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r).also { it.isDaemon = true } }
    @Volatile private var queued = false
    @Volatile private var listening = false

    fun allowed(): Boolean = try {
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else Build.VERSION.SDK_INT < 29
    } catch (_: Throwable) { false }

    private fun keepRoot() = File(Environment.getExternalStorageDirectory(), ".Subtitler/keep")

    fun start(c: Context) {
        val app = c.applicationContext
        if (!listening) { listening = true; try { ModelDl.addListener { later(app, 60L) } } catch (e: Throwable) { LogStore.err("ModelKeep:listen", e) } }
        later(app, 8L)
    }

    private fun later(app: Context, sec: Long) {
        if (queued) return
        queued = true
        io.schedule({ queued = false; run(app) }, sec, java.util.concurrent.TimeUnit.SECONDS)
    }

    /** دلوقتي حالًا؛ done بعدد الملفات اللي رجعت (على خيط خلفي) */
    fun sync(c: Context, done: (Int) -> Unit = {}) {
        val app = c.applicationContext
        io.execute { done(run(app)) }
    }

    private fun list(root: File): Map<String, File> {
        val out = HashMap<String, File>()
        for (d in DIRS) File(root, d).walkTopDown().filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".keeptmp") }
            .forEach { out[it.relativeTo(root).path] = it }
        return out
    }

    private fun copy(from: File, to: File): Boolean {
        val dir = to.parentFile ?: return false
        dir.mkdirs()
        if (StatFs(dir.absolutePath).availableBytes < from.length() + SPARE) return false
        val tmp = File(dir, to.name + ".keeptmp")
        return try {
            from.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 20) } }
            tmp.length() == from.length() && tmp.renameTo(to)
        } finally { tmp.delete() }
    }

    private fun run(app: Context): Int {
        if (!allowed()) return 0
        var back = 0
        try {
            val mine = app.filesDir
            val keep = keepRoot().apply { mkdirs() }
            File(keep, ".nomedia").createNewFile()
            val manifest = File(mine, "keep_manifest.txt")
            val before = if (manifest.isFile) manifest.readLines().toSet() else emptySet()
            var local = list(mine)
            // اللي اتمسح من جوه البرنامج يتمسح من النسخة كمان
            if (local.isNotEmpty()) for (r in before) if (r !in local) File(keep, r).delete()
            for ((r, f) in list(keep)) if (r !in local && r !in before && copy(f, File(mine, r))) back++
            local = list(mine)
            for ((r, f) in local) { val k = File(keep, r); if (!k.isFile || k.length() != f.length()) copy(f, k) }
            if (local.isNotEmpty()) manifest.writeText(local.keys.joinToString("\n"))
            if (back > 0) LogStore.add("💾 رجّعت $back ملف موديلات من النسخة المحفوظة")
        } catch (e: Throwable) { LogStore.err("ModelKeep", e) }
        return back
    }
}
