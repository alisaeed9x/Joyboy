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
        var body = LogStore.generalText(MAX)
        val mark = "════════ جلسة رقم"
        val last = body.lastIndexOf(mark)
        if (last > 0) {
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

    /** الموبايل: سحب وحفظ (blocking — من خيط خلفي). true = وصل لوج جديد */
    fun pull(c: Context): Boolean {
        return try {
            val cut = Cfg.str(CUT, "").toLongOrNull() ?: 0L
            val age = if (cut > 0L) (System.currentTimeMillis() - cut).coerceAtLeast(1L) else 0L
            val (code, text) = RemoteClient.getText("/log?age=$age", 15000)
            if (code != 200 || text.isBlank() || cut != (Cfg.str(CUT, "").toLongOrNull() ?: 0L)) false else {   // لو الأحمر اتداس أثناء السحب نرمي النتيجة
                val tmp = File(c.applicationContext.filesDir, "$NAME.tmp")
                tmp.writeText(text, Charsets.UTF_8)
                if (!tmp.renameTo(file(c))) { file(c).writeText(text, Charsets.UTF_8); tmp.delete() }
                true
            }
        } catch (e: Throwable) { LogStore.err("TvLogPull:pull", e); false }
    }

    /** من حلقة النبضة: مرة كل دقيقة، في خيط لوحده عشان النبضة ماتتأخرش */
    fun tick(c: Context) {
        val now = System.currentTimeMillis()
        if (busy || now - lastPull < 60_000L) return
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
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_STREAM, FmUtil.uriFor(c, f))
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
            Cfg.put(CUT, System.currentTimeMillis().toString())
            file(c).delete(); File(c.applicationContext.filesDir, "$NAME.tmp").delete()
        } catch (_: Throwable) {}
    }
}
