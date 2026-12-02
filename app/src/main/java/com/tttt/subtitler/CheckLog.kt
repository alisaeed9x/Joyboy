package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * تشيك لوج (v1574): سجل فحص تفاعلي جوه البرنامج — كل دوسة زرار أو حدث مهم بيتسجل:
 * الزرار، المتوقع منه، اللي حصل فعلًا، ✅/❌. لوج عام شامل جواه لوجات فرعية لكل تجربة
 * (ملف JSONL لكل موضوع: تنقّل · مشغّل · بصري · تحميلات · عام) — التصدير بيلمّهم في ملف واحد.
 *
 * الاستخدام: CheckLog.tap(موضوع، زرار، متوقع) لأي دوسة · CheckLog.check(...) لحدث ليه نتيجة تتقارن
 * بين النسخ (id ثابت) · CheckLog.visAdd(...) للوج البصري الفرعي (النص الأصلي + الترجمة).
 *
 * التصدير: زرار «📤 صدّر التشيك لوج» في الإعدادات ← عام — بيشارك الملف (واتساب/أي تطبيق)،
 * ومنه بيترفع على testlog/ في الريبو ويتقارن بتاريخ النسخ (اتصلح بجد؟ حاجة تانية باظت؟).
 *
 * المراقبة الحية: لو سويتش «مراقبة حية» شغّال وملف testlog/live.json على الريبو فيه رابط بث
 * صالح (url + exp بصيغة epoch millis) — البرنامج بيبعت الأسطر الجديدة للرابط كل 15 ثانية.
 * الرابط بينتهي بتاريخه، ومفيش أي مفاتيح بتتخزن في البرنامج.
 */
object CheckLog {
    const val TOPIC_GENERAL = "عام"
    const val TOPIC_PLAYER = "مشغّل"
    const val TOPIC_VISUAL = "بصري"
    const val TOPIC_MODELS = "تحميلات"
    const val TOPIC_NAV = "تنقّل"

    private val lock = Any()
    private var dir: File? = null
    private var ver = "?"
    private var sid = ""
    private var seq = 0
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val dfmt = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
    private const val MAXF = 500_000L

    // ===== المراقبة الحية =====
    private val h = Handler(Looper.getMainLooper())
    private var liveUrl = ""
    private var liveExp = 0L
    private var liveCfgAt = 0L
    private val pending = ArrayList<String>()
    private var posting = false
    private var flushScheduled = false

    fun init(c: Context) {
        synchronized(lock) {
            if (dir != null) return
            dir = File(c.applicationContext.filesDir, "checklog").apply { mkdirs() }
            ver = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?" } catch (_: Throwable) { "?" }
            sid = dfmt.format(Date())
        }
        write(TOPIC_GENERAL, line(TOPIC_GENERAL, "event", "session.start", "فتح التطبيق", "نسخة $ver", "${Build.MANUFACTURER} ${Build.MODEL} · SDK ${Build.VERSION.SDK_INT}", true))
        syncLiveConfig(c)
    }

    fun on(): Boolean = try { Cfg.bool("checklog_on", true) } catch (_: Throwable) { true }
    fun liveOn(): Boolean = try { Cfg.bool("checklog_live", false) } catch (_: Throwable) { false }

    private fun esc(s: String): String {
        val b = StringBuilder(s.length + 8)
        for (ch in s) when (ch) {
            '"' -> b.append("\\\""); '\\' -> b.append("\\\\")
            '\n' -> b.append("\\n"); '\r' -> b.append("\\r"); '\t' -> b.append("\\t")
            else -> if (ch.code < 32) b.append('?') else b.append(ch)
        }
        return b.toString()
    }

    private fun line(topic: String, kind: String, id: String, btn: String, exp: String, act: String, ok: Boolean): String {
        val n = synchronized(lock) { ++seq }
        return "{\"v\":\"" + esc(ver) + "\",\"sid\":\"" + sid + "\",\"n\":" + n + ",\"ts\":\"" + fmt.format(Date()) + "\",\"topic\":\"" + esc(topic) +
            "\",\"kind\":\"" + kind + "\",\"id\":\"" + esc(id) + "\",\"btn\":\"" + esc(btn) + "\",\"exp\":\"" + esc(exp) + "\",\"act\":\"" + esc(act) + "\",\"ok\":" + ok + "}"
    }

    private fun fileFor(topic: String): File = File(dir!!, "checklog-" + Integer.toHexString(topic.hashCode()) + ".jsonl")

    private fun write(topic: String, ln: String) {
        val d = dir ?: return
        synchronized(lock) {
            try {
                val f = fileFor(topic)
                if (f.length() > MAXF) { try { f.copyTo(File(d, f.name + ".prev"), true) } catch (_: Throwable) {}; f.delete() }
                FileOutputStream(f, true).use { it.write((ln + "\n").toByteArray(Charsets.UTF_8)) }
            } catch (_: Throwable) {}
        }
        queueLive(ln)
    }

    /** دوسة زرار/تفاعل: بيتسجل الزرار والمتوقع (مفيش حكم ✅/❌ لأن التحقق مش ممكن آليًا هنا) */
    fun tap(topic: String, btn: String, exp: String) {
        if (!on()) return
        write(topic, line(topic, "tap", "", btn, exp, "", true))
    }

    /** فحص بنتيجة فعلية: id ثابت عشان المقارنة بين النسخ (اتصلح؟ اتكسر؟) */
    fun check(topic: String, id: String, btn: String, exp: String, act: String, ok: Boolean) {
        if (!on()) return
        write(topic, line(topic, "check", id, btn, exp, act, ok))
    }

    /** لوج البصري الفرعي: نتيجة قراءة/ترجمة نص على الشاشة — الأصلي في exp والترجمة في act */
    fun visAdd(t: Double, orig: String, tr: String) {
        if (!on()) return
        write(TOPIC_VISUAL, line(TOPIC_VISUAL, "vis", "", "نتيجة بصرية @" + String.format(Locale.US, "%.1f", t) + "s", orig.take(300), tr.take(300), tr.isNotBlank()))
    }

    fun count(): Int {
        val d = dir ?: return 0
        return synchronized(lock) { try { (d.listFiles()?.filter { it.name.startsWith("checklog-") && it.name.endsWith(".jsonl") } ?: emptyList()).sumOf { f -> f.useLines { it.count() } } } catch (_: Throwable) { 0 } }
    }

    fun clear() {
        val d = dir ?: return
        synchronized(lock) { try { d.listFiles()?.forEach { it.delete() } } catch (_: Throwable) {}; seq = 0 }
        write(TOPIC_GENERAL, line(TOPIC_GENERAL, "event", "session.clear", "مسح التشيك لوج", "", "اتمسح", true))
    }

    /** تصدير كل الموضوعات في نص JSONL واحد مرتب زمنيًا (تقريبيًا) ومشاركته */
    fun export(act: Activity) {
        val d = dir
        if (d == null) { try { Notice.show(act, "التشيك لوج مش متاح", 2000L) } catch (_: Throwable) {} ; return }
        val sb = StringBuilder()
        synchronized(lock) {
            try {
                val files = d.listFiles()?.filter { it.name.startsWith("checklog-") && it.name.endsWith(".jsonl") }?.sortedBy { it.name } ?: emptyList()
                val lines = ArrayList<String>()
                for (f in files) f.useLines { ls -> ls.forEach { lines.add(it) } }
                lines.sortBy { it.substringAfter("\"n\":").substringBefore(",").toLongOrNull() ?: 0L }
                sb.append("# تشيك لوج · نسخة ").append(ver).append(" · جلسة ").append(sid).append('\n')
                for (l in lines) sb.append(l).append('\n')
            } catch (_: Throwable) {}
        }
        if (sb.isEmpty()) { try { Notice.show(act, "مفيش تشيك لوج لسه", 2000L) } catch (_: Throwable) {} ; return }
        try {
            val share = Intent(Intent.ACTION_SEND)
            share.type = "text/plain"
            share.putExtra(Intent.EXTRA_SUBJECT, "تشيك لوج Joyboy $ver")
            share.putExtra(Intent.EXTRA_TEXT, sb.toString())
            act.startActivity(Intent.createChooser(share, "📤 صدّر التشيك لوج"))
            tap(TOPIC_GENERAL, "📤 تصدير التشيك لوج", "الملف يتشارك")
        } catch (t: Throwable) { LogStore.err("CheckLog:export", t); try { Notice.show(act, "فشل التصدير", 2000L) } catch (_: Throwable) {} }
    }

    // ===== المراقبة الحية: بث الأسطر الجديدة لرابط مؤقت من testlog/live.json على الريبو =====

    /** بيقرأ إعدادات البث من الريبو (raw) — thread خلفي، مرة كل 10 دقايق كحد أدنى */
    fun syncLiveConfig(c: Context) {
        val now = System.currentTimeMillis()
        if (now - liveCfgAt < 600_000L) return
        liveCfgAt = now
        Thread {
            try {
                val u = URL("https://raw.githubusercontent.com/alisaeed9x/Joyboy/main/testlog/live.json?t=" + now)
                val con = u.openConnection() as HttpURLConnection
                con.connectTimeout = 10000; con.readTimeout = 10000
                val body = con.inputStream.readBytes().toString(Charsets.UTF_8)
                con.disconnect()
                val j = JSONObject(body)
                val on = j.optBoolean("on", false)
                val url = j.optString("url", "")
                val exp = j.optLong("exp", 0L)
                if (on && url.startsWith("https://") && exp > System.currentTimeMillis()) { liveUrl = url; liveExp = exp } else { liveUrl = ""; liveExp = 0L }
            } catch (_: Throwable) {}
        }.apply { isDaemon = true; name = "checklog-cfg" }.start()
    }

    private fun queueLive(ln: String) {
        if (!liveOn()) return
        if (liveUrl.isEmpty() || System.currentTimeMillis() > liveExp) return
        synchronized(pending) { if (pending.size > 500) pending.removeAt(0); pending.add(ln) }
        scheduleFlush()
    }

    private fun scheduleFlush() {
        if (flushScheduled) return
        flushScheduled = true
        h.postDelayed({ flushScheduled = false; flushLive() }, 15_000L)
    }

    private fun flushLive() {
        if (posting) return
        val batch: List<String>
        synchronized(pending) { if (pending.isEmpty()) return; batch = ArrayList(pending) }
        posting = true
        Thread {
            var sentOk = false
            try {
                val body = "{\"app\":\"joyboy\",\"v\":\"" + esc(ver) + "\",\"sid\":\"" + sid + "\",\"lines\":[" + batch.joinToString(",") + "]}"
                val con = URL(liveUrl).openConnection() as HttpURLConnection
                con.requestMethod = "POST"; con.doOutput = true
                con.connectTimeout = 10000; con.readTimeout = 10000
                con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                con.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                sentOk = con.responseCode in 200..299
                con.disconnect()
            } catch (_: Throwable) {}
            if (sentOk) synchronized(pending) { pending.removeAll(batch) }
            posting = false
            if (sentOk && synchronized(pending) { pending.isNotEmpty() }) scheduleFlush()
        }.apply { isDaemon = true; name = "checklog-live" }.start()
    }
}
