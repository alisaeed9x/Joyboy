package com.tttt.subtitler

import android.content.Context
import android.os.Build
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * (v2119 — طلب علي) 📂 الفولدر الآمن: فولدر مخفي جوه التطبيق (filesDir/.sf — مش ظاهر في المعرض ولا الميديا ستور ولا مدير الملفات).
 * الفيديوهات المحلية المخالفة (بالاسم) بتتنقل له أوتوماتيك وقت فحص المكتبة (لو `prot_move` شغّال + إذن «كل الملفات»). بتتفتح بعد الرقم السري (VaultPin) بس.
 * النقل = نسخ ← تحقق من الحجم ← مسح الأصل (ولو الأصل ما اتمسحش النقل بيتلغي عشان مايبقاش فيه نسختين). مسار الأصل متخزّن عشان «رجّعه مكانه».
 * ملاحظة: ده ملفات المستخدم مش أثر جلسة — الأحمر ما بيمسحش الفولدر ده (مسح ملفات الفيديو الأصلية مش قرار الأحمر).
 */
object SafeFolder {
    class Item(val file: String, val name: String, val origPath: String, val size: Long, val ts: Long)

    private val lock = Any()
    private val busy = HashSet<String>()
    private val exec by lazy { java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "safe-move").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } } }

    fun dir(ctx: Context): File = File(ctx.applicationContext.filesDir, ".sf").apply { mkdirs() }
    private fun metaFile(ctx: Context) = File(dir(ctx), "sf_meta.json")

    /** النقل محتاج صلاحية كتابة كاملة: أندرويد 9 وأقل، أو 11+ بإذن «كل الملفات» */
    fun canMove(): Boolean = try {
        Build.VERSION.SDK_INT <= 28 || (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager())
    } catch (_: Throwable) { false }

    private fun readMeta(ctx: Context): MutableList<Item> {
        val out = ArrayList<Item>()
        try {
            val f = metaFile(ctx)
            if (!f.isFile) return out
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                out.add(Item(o.optString("f"), o.optString("n"), o.optString("p"), o.optLong("s"), o.optLong("t")))
            }
        } catch (t: Throwable) { LogStore.err("SafeFolder:read", t) }
        return out
    }

    private fun writeMeta(ctx: Context, l: List<Item>) {
        try {
            val a = JSONArray()
            for (x in l) a.put(JSONObject().put("f", x.file).put("n", x.name).put("p", x.origPath).put("s", x.size).put("t", x.ts))
            val f = metaFile(ctx); val tmp = File(f.path + ".tmp")
            tmp.writeText(a.toString())
            if (f.exists()) f.delete()
            if (!tmp.renameTo(f)) tmp.delete()
        } catch (t: Throwable) { LogStore.err("SafeFolder:write", t) }
    }

    /** المنقولين (اللي ملفاتهم لسه موجودة) — الأحدث فوق */
    fun list(ctx: Context): List<Item> = synchronized(lock) {
        val d = dir(ctx)
        readMeta(ctx).filter { File(d, it.file).isFile }.sortedByDescending { it.ts }
    }

    fun fileOf(ctx: Context, it: Item): File = File(dir(ctx), it.file)

    /** بعت فيديوهات للنقل في الخلفية (واحد ورا التاني). مفيش تكرار لو الفحص اتكرر */
    fun enqueue(ctx: Context, vids: List<VideoItem>) {
        val app = ctx.applicationContext
        val todo = ArrayList<VideoItem>()
        synchronized(lock) { for (v in vids) if (v.folderKey.startsWith("/") && busy.add(v.folderKey + "/" + v.name)) todo.add(v) }
        if (todo.isEmpty()) return
        exec.execute {
            var ok = 0
            for (v in todo) {
                try { if (moveOne(app, v)) ok++ } catch (t: Throwable) { LogStore.err("SafeFolder:move", t) }
                synchronized(lock) { busy.remove(v.folderKey + "/" + v.name) }
            }
            if (ok > 0) {
                try { VideoScan.cache = null } catch (_: Throwable) {}
                android.os.Handler(android.os.Looper.getMainLooper()).post { try { Notice.show(app, "🔒 اتنقل $ok فيديو للفولدر الآمن", 3000L) } catch (_: Throwable) {} }
            }
        }
    }

    private fun moveOne(ctx: Context, v: VideoItem): Boolean {
        val src = File(v.folderKey, v.name)
        if (!src.isFile) return false
        val d = dir(ctx)
        if (d.usableSpace < src.length() + 64L * 1024 * 1024) return false   // مفيش مساحة كفاية للنسخ
        val id = java.lang.Long.toString(System.currentTimeMillis(), 36) + "_" + (src.length() % 997)
        val ext = v.ext.ifEmpty { "mp4" }
        val dst = File(d, "$id.$ext"); val tmp = File(d, "$id.part")
        try { src.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 16) } } } catch (_: Throwable) { tmp.delete(); return false }
        if (tmp.length() != src.length() || !tmp.renameTo(dst)) { tmp.delete(); return false }
        if (!src.delete()) { dst.delete(); return false }   // الأصل ما اتمسحش: نلغي النقل
        try { android.media.MediaScannerConnection.scanFile(ctx, arrayOf(src.path), null, null) } catch (_: Throwable) {}
        synchronized(lock) {
            val l = readMeta(ctx)
            l.add(Item(dst.name, v.name, src.path, dst.length(), System.currentTimeMillis()))
            writeMeta(ctx, l)
        }
        return true
    }

    /** يرجّع الفيديو مكانه الأصلي (لو المكان اتاخد بيتزوّد « (1)») ويعلّمه «مش محمي» عشان الفحص ما ينقلوش تاني */
    fun restore(ctx: Context, it: Item): Boolean {
        val src = fileOf(ctx, it)
        if (!src.isFile) return false
        var dst = File(it.origPath)
        try {
            dst.parentFile?.mkdirs()
            if (dst.exists()) {
                val base = dst.name.substringBeforeLast('.', dst.name); val ext = dst.name.substringAfterLast('.', "")
                var n = 1
                while (dst.exists()) { dst = File(dst.parentFile, base + " ($n)" + (if (ext.isEmpty()) "" else ".$ext")); n++ }
            }
            val tmp = File(dst.path + ".part")
            src.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 16) } }
            if (tmp.length() != src.length() || !tmp.renameTo(dst)) { tmp.delete(); return false }
        } catch (t: Throwable) { LogStore.err("SafeFolder:restore", t); return false }
        src.delete()
        try { android.media.MediaScannerConnection.scanFile(ctx, arrayOf(dst.path), null, null) } catch (_: Throwable) {}
        Protected.setManual("f:" + it.name + ":" + it.size, false)
        synchronized(lock) { writeMeta(ctx, readMeta(ctx).filter { x -> x.file != it.file }) }
        try { VideoScan.cache = null } catch (_: Throwable) {}
        return true
    }

    fun delete(ctx: Context, it: Item) {
        try { fileOf(ctx, it).delete() } catch (_: Throwable) {}
        synchronized(lock) { writeMeta(ctx, readMeta(ctx).filter { x -> x.file != it.file }) }
    }
}
