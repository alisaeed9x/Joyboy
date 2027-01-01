package com.tttt.subtitler

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * (v2375 — طلب علي) لوج التلفزيون على الموبايل: آخر جلستين من اللوج العام للتلفزيون،
 * بيتسحب كل دقيقة وإحنا متصلين ويتحفظ هنا، فيفضل موجود حتى لو التلفزيون فصل أو قفل.
 * الزرار الأحمر بيمسح النسخة دي، وأي سطر أقدم منه مابيرجعش تاني.
 */
object TvLogPull {
    private const val NAME = "tv_log.txt"
    private const val CUT = "tvlog_cut"
    private const val MAX = 1_500_000   // الملف كامل
    private const val CLIP = 200_000     // الحافظة مابتشيلش أكتر من كده بأمان
    @Volatile private var lastPull = 0L
    @Volatile private var busy = false

    private fun file(c: Context) = File(c.applicationContext.filesDir, NAME)

    /** التلفزيون: الهيدر + سبب آخر خروج + آخر جلستين. ageMs > 0 = السطور الأحدث من كده بس */
    fun tvDump(c: Context, ageMs: Long): String {
        // السحب المتكرر (الجديد بس) بيقرا ذيل صغير عشان مايتقلش على التلفزيون
        var body = LogStore.generalText(if (ageMs in 1L..300_000L) 150_000 else MAX)
        val mark = "════════ جلسة رقم"
        val last = body.lastIndexOf(mark)
        if (ageMs <= 0L && last > 0) {
            val before = body.lastIndexOf(mark, last - 1)
            if (before > 0) body = body.substring(before)
        }
        if (ageMs > 0L) body = newerThan(body, System.currentTimeMillis() - ageMs)
        val exit = if (ageMs > 0L) "" else (LogStore.lastExit(c)?.text ?: "")
        return "📺 " + LogStore.header(c) + "\n" + exit + "\n" + body
    }

    /** سطور اللوج العام بتبدأ بـ MM-dd HH:mm:ss من غير سنة */
    private fun newerThan(text: String, cut: Long): String {
        val f = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val now = System.currentTimeMillis()
        val year = Calendar.getInstance().get(Calendar.YEAR)
        var keep = false
        val out = StringBuilder()
        for (line in text.lineSequence()) {
            if (line.length >= 14 && line[2] == '-' && line[5] == ' ' && line[8] == ':') {
                val t = try {
                    var v = f.parse("$year-" + line.substring(0, 14))?.time ?: 0L
                    if (v > now + 86_400_000L) v = f.parse("${year - 1}-" + line.substring(0, 14))?.time ?: 0L
                    v
                } catch (_: Exception) { 0L }
                keep = t >= cut
            }
            if (keep) out.append(line).append('\n')
        }
        return out.toString()
    }

    @Volatile private var lastOk = 0L   // آخر سحب ناجح (ساعة الموبايل)
    @Volatile private var linked: Boolean? = null

    private fun cutAt(): Long = Cfg.str(CUT, "").toLongOrNull() ?: 0L

    /** الموبايل: يسحب الجديد بس ويزوّده على المحفوظ (blocking — من خيط خلفي). true = السحب نجح */
    @Synchronized
    fun pull(c: Context): Boolean {
        return try {
            val cut = cutAt()
            val now = System.currentTimeMillis()
            val f = file(c)
            // أول مرة = كل اللي على التلفزيون. بعدها من آخر سحب ناجح (+٥ث احتياط) حتى لو الفصل طال
            var age = if (lastOk > 0L && f.exists()) now - lastOk + 5_000L else 0L
            if (cut > 0L) age = if (age == 0L) (now - cut).coerceAtLeast(1L) else minOf(age, now - cut).coerceAtLeast(1L)
            val (code, text) = RemoteClient.getText("/log?age=$age", 20000)
            if (code != 200 || text.isBlank() || cut != cutAt()) return false
            append(f, text, age > 0L)
            lastOk = now
            true
        } catch (e: Throwable) { LogStore.err("TvLogPull:pull", e); false }
    }

    /** السطور المكررة (من هامش الاحتياط) مابتتكتبش تاني. الملف بيتقص من الأول لو كبر */
    private fun append(f: File, text: String, onlyNew: Boolean) {
        val old = if (f.exists()) f.readText(Charsets.UTF_8) else ""
        val seen = old.takeLast(60_000).lineSequence().toHashSet()
        val stamped = Regex("^\\d\\d-\\d\\d \\d\\d:.*")
        val add = if (onlyNew) text.lineSequence().filter { stamped.matches(it) && it !in seen }.joinToString("\n") else text
        if (add.isBlank()) return
        var all = if (old.isEmpty()) add else old.trimEnd('\n') + "\n" + add
        if (all.length > MAX * 2) { all = all.takeLast(MAX); all = all.substring(all.indexOf('\n') + 1) }
        val tmp = File(f.parentFile, "$NAME.tmp")
        tmp.writeText(all + "\n", Charsets.UTF_8)
        if (!tmp.renameTo(f)) { f.writeText(all + "\n", Charsets.UTF_8); tmp.delete() }
    }

    /** لحظة الفصل والرجوع بتتكتب جوه اللوج المحفوظ نفسه */
    @Synchronized
    fun link(c: Context, up: Boolean, why: String) {
        try {
            if (linked == up || (linked == null && !up)) return
            val back = linked == false
            linked = up
            val at = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(java.util.Date())
            val line = at + (if (!up) "  📱 ✕ الاتصال فصل: $why" else if (back) "  📱 ✓ الاتصال رجع" else "  📱 ✓ اتصل")
            append(file(c), line, false)
            if (up) lastPull = 0L   // أول ما يرجع نسحب اللي فاتنا على طول
        } catch (e: Throwable) { LogStore.err("TvLogPull:link", e) }
    }

    /** من حلقة النبضة: كل ١٠ ثواني، في خيط لوحده عشان النبضة ماتتأخرش */
    fun tick(c: Context) {
        val now = System.currentTimeMillis()
        if (busy || now - lastPull < 10_000L) return
        busy = true; lastPull = now
        Thread { try { pull(c) } finally { busy = false } }.apply { isDaemon = true }.start()
    }

    /** زرار «نسخ لوج التلفزيون»: يسحب الأحدث لو متصل، وإلا ينسخ المحفوظ */
    fun copy(c: Context) {
        Thread {
            val fresh = RemoteClient.state == RemoteClient.St.CONNECTED && pull(c)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                try {
                    val f = file(c)
                    if (!f.exists()) { Notice.show(c, "📺 لسه مفيش لوج — وصّل التلفزيون مرة", 3000L); return@post }
                    val at = SimpleDateFormat("MM-dd HH:mm", Locale.US).format(java.util.Date(f.lastModified()))
                    (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("tvlog", f.readText(Charsets.UTF_8).takeLast(CLIP)))
                    Notice.show(c, if (fresh) "📋 اتنسخ لوج التلفزيون" else "📋 اتنسخ آخر لوج محفوظ ($at)", 2500L)
                } catch (e: Throwable) { LogStore.err("TvLogPull:copy", e) }
            }
        }.apply { isDaemon = true }.start()
    }

    /** «مشاركة»: الملف كامل من غير قص (واتساب/تليجرام/حفظ) */
    fun share(c: Context) {
        Thread {
            if (RemoteClient.state == RemoteClient.St.CONNECTED) pull(c)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                try {
                    val f = file(c)
                    if (!f.exists()) { Notice.show(c, "📺 لسه مفيش لوج — وصّل التلفزيون مرة", 3000L); return@post }
                    val both = File(f.parentFile, "tv_log_share.txt")
                    both.writeText(f.readText(Charsets.UTF_8) + "\n════════ لوج الموبايل ════════\n" + LogStore.generalText(150_000), Charsets.UTF_8)
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_STREAM, FmUtil.uriFor(c, both))
                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    c.startActivity(android.content.Intent.createChooser(i, "لوج التلفزيون").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Throwable) { LogStore.err("TvLogPull:share", e) }
            }
        }.apply { isDaemon = true }.start()
    }

    @Volatile private var presses = 0

    /** دوسات ريموت التلفزيون نفسه: الزرار اللي اتداس عليه، عشان «دوست ومحصلش حاجة» تبان */
    fun key(a: android.app.Activity, ev: android.view.KeyEvent) {
        try {
            if (ev.action != android.view.KeyEvent.ACTION_DOWN || ev.repeatCount != 0) return
            val k = when (ev.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER -> "OK"
                android.view.KeyEvent.KEYCODE_BACK -> "رجوع"
                android.view.KeyEvent.KEYCODE_MENU -> "قايمة"
                else -> return
            }
            val v = a.currentFocus
            // الأرقام لوحدها (لوحة الرقم السري) وخانات الكتابة ما يتسجلش محتواها
            var what = if (v is android.widget.EditText) "خانة كتابة" else (v?.let { label(it) } ?: "مفيش حاجة متعلّم عليها")
            if (what.isNotEmpty() && what.all { it.isDigit() }) what = "رقم"
            presses++
            LogStore.add("🕹 " + k + " ← " + what + " · " + a.javaClass.simpleName + " #" + presses)
        } catch (_: Throwable) {}
    }

    private fun label(v: android.view.View): String {
        val d = v.contentDescription?.toString()
        if (!d.isNullOrBlank()) return d.take(40)
        if (v is android.widget.TextView && v.text.isNotBlank()) return v.text.toString().replace('\n', ' ').take(40)
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) {
            val s = label(v.getChildAt(i))
            if (s.isNotEmpty() && s != v.getChildAt(i).javaClass.simpleName) return s
        }
        return v.javaClass.simpleName
    }

    /** الزرار الأحمر */
    fun wipe(c: Context) {
        try {
            Cfg.put(CUT, System.currentTimeMillis().toString()); lastOk = 0L
            file(c).delete(); File(c.applicationContext.filesDir, "$NAME.tmp").delete(); File(c.applicationContext.filesDir, "tv_log_share.txt").delete()
        } catch (_: Throwable) {}
    }
}
