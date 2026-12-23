package com.tttt.subtitler

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * لوج دايم على القرص: كل سطر بيتكتب فورًا (مش بيتحفظ في الذاكرة بس)، فلو البرنامج قفل فجأة
 * آخر السطور بتفضل موجودة. اللوج الحالي = session_log.txt، ولما جلسة جديدة تبدأ القديم بيتنقل لـ prev_log.txt.
 */
object LogStore {
    private val lock = Any()
    private var dir: File? = null
    private var out: FileOutputStream? = null
    private var size = 0L
    private const val MAX = 400_000L
    // (v2205) اللوج العام: ملف واحد بيكمّل عبر الجلسات والتحديثات، والزرار الأحمر مابيمسحوش (عشان كده بيتكتب من غير روابط ولا أسماء ملفات)
    private const val GENERAL = "general_log.txt"
    private const val GENERAL_MAX = 2_000_000L
    private var gen: FileOutputStream? = null
    private var genSize = 0L
    private val genFmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun init(c: Context) {
        synchronized(lock) {
            if (dir != null) return
            val d = c.applicationContext.filesDir; dir = d
            val cf = File(d, "session_log.txt"); val pf = File(d, "prev_log.txt")
            val p2 = File(d, "prev2_log.txt"); val p3 = File(d, "prev3_log.txt")
            // (v1723 — تقرير كلود د) آخر ٣ جلسات محفوظة بدل واحدة: لوج جلسة الكراش كان بيضيع لو التطبيق اتفتح مرتين بعد القفل
            try { if (p2.exists() && p2.length() > 0) p2.copyTo(p3, true) } catch (_: Exception) {}
            try { if (pf.exists() && pf.length() > 0) pf.copyTo(p2, true) } catch (_: Exception) {}
            try { if (cf.exists() && cf.length() > 0) cf.copyTo(pf, true) } catch (_: Exception) {}
            try { out = FileOutputStream(cf, false); size = 0 } catch (_: Exception) {}
            openGeneral(c.applicationContext, d)
            add("🚀 جلسة جديدة · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        }
    }

    // (v1785 — تدقيق5-1) الكتابة على القرص بقت على خيط كاتب واحد: add بيحط في قايمة بس (مافيش flush/قفل في خيط المتصل —
    // سيل اللوج وقت الترجمة كان بيعلّق الواجهة على الأجهزة الضعيفة). السطور بتتكتب فورًا لما الترافيك خفيف وبتتجمّع تحت الضغط.
    private val queue = java.util.concurrent.LinkedBlockingQueue<Pair<Long, String>>(4000)   // الوقت بيتاخد هنا والتنسيق في الكاتب (SimpleDateFormat مش thread-safe)
    @Volatile private var writerStarted = false

    // (v1706) فلتر التكرار: نفس السطر بالظبط اتسجّل في آخر ٦٠ سطر وبقاله أقل من ١٠ ثواني ← يتتجاهل (سبام «اختفى» كان بيملا اللوج ١٠٠KB)
    private val recent = LinkedHashMap<String, Long>()
    private val dupLock = Any()
    private fun dup(s: String): Boolean {
        val now = System.currentTimeMillis()
        synchronized(dupLock) {
            val last = recent[s]
            recent.remove(s); recent[s] = now
            while (recent.size > 60) { val it = recent.entries.iterator(); it.next(); it.remove() }
            return last != null && now - last < 10_000L
        }
    }

    fun add(s: String) {
        if (dir == null) return
        if (dup(s)) return
        if (!queue.offer(Pair(System.currentTimeMillis(), s))) { /* القايمة مليانة = فيضان لوج: السطر بيتسقط بدل ما يعلّق المتصل */ }
        startWriter()
    }

    /** خيط كاتب واحد: يكتب دفعات (أول سطر فوري، والباقي يتسحب دفعة واحدة) ويعمل trim بره خيوط الواجهة */
    private fun startWriter() {
        synchronized(lock) {
            if (writerStarted) return
            writerStarted = true
        }
        Thread {
            val buf = ArrayList<Pair<Long, String>>()
            while (true) {
                try {
                    buf.clear()
                    buf.add(queue.take())
                    queue.drainTo(buf, 300)
                    synchronized(lock) {
                        val o = out
                        if (o != null) {
                            try {
                                for (line in buf) { val b = (fmt.format(Date(line.first)) + "  " + line.second + "\n").toByteArray(Charsets.UTF_8); o.write(b); size += b.size }
                                o.flush()
                                for (line in buf) writeGeneral(genFmt.format(Date(line.first)) + "  " + scrub(line.second) + "\n")
                                if (size > MAX) trim()
                            } catch (_: Exception) {}
                        }
                    }
                } catch (_: InterruptedException) {} catch (_: Throwable) {}
            }
        }.apply { isDaemon = true; name = "LogStore-writer" }.start()
    }

    private val errCount = HashMap<String, Int>()
    /** خطأ اتبلع في catch: بيتسجّل في اللوج (أول 3 مرات لكل مكان ونوع بس، عشان اللوج ما يتملاش) */
    /** (R7) سطر لوج بتاع محرك: بيبدأ دايمًا بـ [id] */
    fun eng(id: String, s: String) { add(if (s.startsWith("[$id]")) s else "[$id] $s") }
    fun errE(id: String, tag: String, t: Throwable) { err("[$id] $tag", t) }
    fun err(tag: String, t: Throwable) {
        val k = tag + "|" + t.javaClass.simpleName
        val n = synchronized(errCount) { val c = (errCount[k] ?: 0) + 1; errCount[k] = c; c }
        if (n <= 3) add("⚠ $tag · ${t.javaClass.simpleName}: ${(t.message ?: "").take(100)}" + (if (n == 3) " (مش هكرر)" else ""))
        if (n == 1) try { CheckLog.evt(CheckLog.TOPIC_GENERAL, "⚠ " + tag + " · " + t.javaClass.simpleName + ": " + (t.message ?: "").take(80)) } catch (_: Throwable) {}   // (v1576) تشيك لوج: الأخطاء بتتسجل آليًا
    }

    private fun trim() {
        val d = dir ?: return
        val cf = File(d, "session_log.txt")
        try {
            out?.close()
            val all = cf.readBytes()
            var from = (all.size - (MAX / 2).toInt()).coerceAtLeast(0)
            while (from < all.size && all[from] != '\n'.code.toByte()) from++
            val keep = all.copyOfRange((from + 1).coerceAtMost(all.size), all.size)
            out = FileOutputStream(cf, false); out!!.write(keep); out!!.flush(); size = keep.size.toLong()
        } catch (_: Exception) { try { out = FileOutputStream(cf, true) } catch (_: Exception) {} }
    }

    private fun openGeneral(c: Context, d: File) {
        try {
            val f = File(d, GENERAL)
            gen = FileOutputStream(f, true); genSize = f.length()
            val p = c.getSharedPreferences("joy_log", Context.MODE_PRIVATE)
            val n = p.getInt("session", 0) + 1
            val v = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?" } catch (_: Exception) { "?" }
            val old = p.getString("ver", null)
            p.edit().putInt("session", n).putString("ver", v).apply()
            val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            writeGeneral("\n════════ جلسة رقم $n · $date · نسخة $v ════════\n")
            if (old != null && old != v) writeGeneral("⬆ البرنامج اتحدّث: من $old إلى $v\n")
        } catch (_: Throwable) {}
    }

    private fun writeGeneral(s: String) {
        try {
            val o = gen ?: return
            val b = s.toByteArray(Charsets.UTF_8); o.write(b); o.flush(); genSize += b.size
            if (genSize > GENERAL_MAX) trimGeneral()
        } catch (_: Exception) {}
    }

    /** بيشيل أقدم نص من اللوج العام لما يكبر */
    private fun trimGeneral() {
        val d = dir ?: return
        val f = File(d, GENERAL)
        try {
            gen?.close()
            val all = f.readBytes()
            var from = (all.size - (GENERAL_MAX / 2).toInt()).coerceAtLeast(0)
            while (from < all.size && all[from] != '\n'.code.toByte()) from++
            val keep = all.copyOfRange((from + 1).coerceAtMost(all.size), all.size)
            f.writeBytes(keep); genSize = keep.size.toLong()
        } catch (_: Exception) {}
        try { gen = FileOutputStream(f, true) } catch (_: Exception) {}
    }

    private val urlRe = Regex("(?i)\\b(https?|content|file|magnet|rtmp|rtsp):[^\\s\"]+")
    private val pathRe = Regex("/(storage|sdcard|data)/[^\"»\\n]+")
    private val mediaRe = Regex("(?i)\\.(mp4|mkv|webm|m3u8|mpd|ts|mov|avi|mp3|m4a|wav|srt|vtt|ass)\\b")
    private val jsonRe = Regex("\"(title|url|video|file|path)\"\\s*:\\s*\"(\\\\.|[^\"\\\\])*\"")
    private val quoteRe = Regex("«[^»]{21,}»")

    private fun scrub(s: String): String {
        var t = jsonRe.replace(s) { "\"" + it.groupValues[1] + "\":\"…\"" }
        t = pathRe.replace(urlRe.replace(t, "[رابط]"), "[مسار]")
        t = quoteRe.replace(t, "«…»")
        val m = mediaRe.find(t) ?: return t
        val cut = t.substring(0, m.range.first).indexOfAny(charArrayOf(':', '·', '«', '=', '←'))
        return (if (cut >= 0) t.substring(0, cut + 1) else "") + " [اسم ملف محذوف]"
    }

    fun generalText(max: Int = 200_000): String {
        val d = dir ?: return ""
        return synchronized(lock) { tail(File(d, GENERAL), max) }
    }

    private fun tail(f: File, max: Int): String = try { if (f.exists()) f.readText(Charsets.UTF_8).let { if (it.length > max) it.takeLast(max) else it } else "" } catch (_: Exception) { "" }

    fun currentText(max: Int = 150_000): String {
        val d = dir ?: return ""
        return synchronized(lock) { tail(File(d, "session_log.txt"), max) }
    }
    fun prevText(max: Int = 80_000): String {
        val d = dir ?: return ""
        return tail(File(d, "prev_log.txt"), max)
    }
    fun prev2Text(max: Int = 80_000): String {
        val d = dir ?: return ""
        return tail(File(d, "prev2_log.txt"), max)   // (v1723) الجلسة اللي قبل اللي فاتت
    }
    fun lastLines(text: String, n: Int): String = text.trimEnd().lines().takeLast(n).joinToString("\n")
    fun crashText(): String = dir?.let { d -> tail(File(d, "last_crash.txt"), 20_000).ifBlank { tail(File(d, "last_crash_seen.txt"), 20_000) } } ?: ""

    fun heapLine(): String {
        val r = Runtime.getRuntime(); val mb = 1048576L
        return "heap ${(r.totalMemory() - r.freeMemory()) / mb}/${r.maxMemory() / mb}MB"
    }

    fun header(c: Context): String {
        val v = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName } catch (_: Exception) { "?" }
        return "Subtitler $v · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
    }

    class ExitInfo(val ts: Long, val abnormal: Boolean, val text: String)

    /** سبب خروج آخر عملية (أندرويد 11+): كراش · ANR · نفاد ذاكرة · قتل من النظام … */
    fun lastExit(c: Context): ExitInfo? {
        if (Build.VERSION.SDK_INT < 30) return null
        return try {
            val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val e = am.getHistoricalProcessExitReasons(c.packageName, 0, 5).firstOrNull { it.pid != android.os.Process.myPid() } ?: return null
            val r = e.reason
            val name = when (r) {
                android.app.ApplicationExitInfo.REASON_CRASH -> "CRASH (استثناء جافا)"
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE (كراش في كود نيتف/ديكودر)"
                android.app.ApplicationExitInfo.REASON_ANR -> "ANR (البرنامج هنّج ومارداش)"
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY (النظام قفله عشان الرام)"
                android.app.ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED (النظام قتله)"
                android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE (استهلاك زيادة)"
                android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
                android.app.ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
                android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
                android.app.ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
                else -> "reason=$r"
            }
            val bad = r == android.app.ApplicationExitInfo.REASON_CRASH || r == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE ||
                r == android.app.ApplicationExitInfo.REASON_ANR || r == android.app.ApplicationExitInfo.REASON_LOW_MEMORY ||
                r == android.app.ApplicationExitInfo.REASON_SIGNALED || r == android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE ||
                r == android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE || r == android.app.ApplicationExitInfo.REASON_DEPENDENCY_DIED
            val t = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(e.timestamp))
            ExitInfo(e.timestamp, bad, "سبب آخر خروج: $name\nالوقت: $t\n" + (e.description?.let { "التفاصيل: $it\n" } ?: "") + "الذاكرة وقتها: RSS ${e.rss / 1024}MB · PSS ${e.pss / 1024}MB")
        } catch (_: Throwable) { null }
    }
}
