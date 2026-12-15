package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.TextView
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
 * التحميل: زرار «⬇ حمّل التشيك لوج» في الإعدادات ← عام — بيحفظ الملف في Documents/JoyboyBackup (v1722).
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
    const val TOPIC_TAPS = "نقرات"
    const val TOPIC_TR = "ترجمة"   // (v1719 — علي) لوج الترجمة الموحّد: كل جملة مترجمة (صوتي/بصري) بفيديوها ومحركها

    /** (v1719) اسم الفيديو الحالي — بيتحط من المشغّل عند الفتح وبيتحط في أسطر موضوع «ترجمة» */
    @Volatile var trVideo: String = ""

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

    // (v1983) كتابة اللوج على خيط خلفي: قبل كده كان كل سطر بيفتح الملف ويكتبه ويقفله على خيط الواجهة
    // (open/write/close + length() لكل سطر) وده كان بيظهر في ترايس علي كـ CheckLog.write:112/113 بعد كل دوسة.
    // دلوقتي: طابور في الذاكرة + كاتب واحد على خيط خلفي بيفرّغ كل 300ms، و flush() بتفرّغ الباقي عند onPause.
    private val q = java.util.concurrent.LinkedBlockingQueue<Pair<String, String>>()
    @Volatile private var writerOn = false

    private fun ensureWriter() {
        if (writerOn) return
        synchronized(lock) {
            if (writerOn) return
            writerOn = true
            Thread {
                while (true) {
                    try {
                        val first = q.take()
                        val batch = ArrayList<Pair<String, String>>(16); batch.add(first)
                        q.drainTo(batch, 15)
                        writeBatch(batch)
                        try { Thread.sleep(300) } catch (_: Throwable) {}
                    } catch (_: Throwable) {}
                }
            }.also { it.isDaemon = true; it.name = "checklog-writer" }.start()
        }
    }

    private fun writeBatch(batch: List<Pair<String, String>>) {
        val d = dir ?: return
        synchronized(lock) {
            for ((topic, ln) in batch) try {
                val f = fileFor(topic)
                if (f.length() > MAXF) { try { f.copyTo(File(d, f.name + ".prev"), true) } catch (_: Throwable) {}; f.delete() }
                FileOutputStream(f, true).use { it.write((ln + "\n").toByteArray(Charsets.UTF_8)) }
            } catch (_: Throwable) {}
        }
    }

    /** (v1983) تفريغ الطابور فورًا — بيتنده من onPause عشان مفيش سطور تضيع لو العملية اتقتلت */
    fun flush() {   // (v2000) على خيط خلفي: كان بيكتب ملف على الخيط الرئيسي في كل onPause (قرص على الواجهة وقت الانتقال)
        try {
            val batch = ArrayList<Pair<String, String>>(64)
            q.drainTo(batch)
            if (batch.isNotEmpty()) Thread { writeBatch(batch) }.also { it.isDaemon = true }.start()
        } catch (_: Throwable) {}
    }

    private fun write(topic: String, ln: String) {
        // (v1960) قاعدة علي: أي حاجة بتتكتب في لوج المشاغل لازم تظهر كمان في اللوج العام.
        // بنكتب نفس السطر (JSONL) في اللوج العام — مصدر واحد، مفيش نسختين يختلفوا.
        try { LogStore.add("🧾 " + ln) } catch (_: Throwable) {}
        if (dir == null) return
        ensureWriter()
        q.offer(topic to ln)   // (v1983) الكتابة الفعلية على خيط الكاتب — مش على خيط الواجهة
        queueLive(ln)
        queueGh(ln)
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

    /** (v1719) جملة مترجمة (صوتي أو بصري): id = المحرك/الوضع، الزرار = الفيديو @الثانية، الأصلي والترجمة ≤ 300 حرف */
    fun trAdd(engine: String, mode: String, t: Double, orig: String, tr: String) {
        if (!on()) return
        write(TOPIC_TR, line(TOPIC_TR, "tr", engine + "/" + mode, trVideo + " @" + String.format(Locale.US, "%.1f", t) + "s", orig.take(300), tr.take(300), tr.isNotBlank()))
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

    private const val EXPORT_MAX = 5000   // (v1723 — تقرير كلود هـ) اللوج الأكبر بيتقصّ لآخر ٥٠٠٠ سطر بدل ما التجهيز يهنّج أو المشاركة تفشل

    /** تشغيل على خيط الواجهة (الإشعارات والمشاركة) */
    private fun uiRun(act: Activity, r: () -> Unit) { try { act.runOnUiThread { r() } } catch (_: Throwable) {} }

    /** (v1722) تجميع نص التصدير كامل (كل الموضوعات مرتبة زمنيًا) — مشترك بين التحميل والمشاركة؛ null لو مفيش لوج. (v1723) سطور تشخيص + قص لآخر EXPORT_MAX سطر */
    private fun buildText(): String? {
        val d = dir ?: return null
        val sb = StringBuilder()
        synchronized(lock) {
            try {
                val files = d.listFiles()?.filter { it.name.startsWith("checklog-") && it.name.endsWith(".jsonl") }?.sortedBy { it.name } ?: emptyList()
                val lines = ArrayList<String>()
                for (f in files) f.useLines { ls -> ls.forEach { lines.add(it) } }
                LogStore.add("📤 CheckLog: " + files.size + " ملف · " + lines.size + " سطر")
                lines.sortBy { it.substringAfter("\"n\":").substringBefore(",").toLongOrNull() ?: 0L }
                sb.append("# تشيك لوج · نسخة ").append(ver).append(" · جلسة ").append(sid).append('\n')
                if (lines.size > EXPORT_MAX) sb.append("# ✂ اللوج اتقصّ لآخر ").append(EXPORT_MAX).append(" سطر من أصل ").append(lines.size).append('\n')
                val from = if (lines.size > EXPORT_MAX) lines.size - EXPORT_MAX else 0
                for (i in from until lines.size) sb.append(lines[i]).append('\n')
            } catch (_: Throwable) {}
        }
        return if (sb.isEmpty()) null else sb.toString()
    }

    /** (v1722 — طلب علي) «تحميل التشيك لوج»: بيحفظ اللوج كملف في مكان معروف على الموبايل (Documents/JoyboyBackup). (v1723 — تقرير كلود هـ) إشعار فوري + تجهيز في خيط خلفي (قراءة وترتيب اللوج الكبير كانت على خيط الواجهة وبتعلّق) + سطور تشخيص لكل خطوة */
    fun download(act: Activity) {
        try { Notice.show(act, "⏳ بجهّز التشيك لوج…", 6000L) } catch (_: Throwable) {}
        LogStore.add("⬇ CheckLog: بدء تحميل التشيك لوج")
        Thread {
            val txt = buildText()
            if (txt == null) { uiRun(act) { try { Notice.show(act, if (dir == null) "التشيك لوج مش متاح" else "مفيش تشيك لوج لسه", 6000L) } catch (_: Throwable) {} }; return@Thread }
            LogStore.add("⬇ CheckLog: حجم النص " + txt.length + " حرف")
            val name = "checklog-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
            val bytes = txt.toByteArray(Charsets.UTF_8)
            var saved = false
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    val cr = act.contentResolver
                    val rel = android.os.Environment.DIRECTORY_DOCUMENTS + "/JoyboyBackup/"
                    val col = android.provider.MediaStore.Files.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    val cv = android.content.ContentValues()
                    cv.put(android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME, name)
                    cv.put(android.provider.MediaStore.Files.FileColumns.MIME_TYPE, "text/plain")
                    cv.put(android.provider.MediaStore.Files.FileColumns.RELATIVE_PATH, rel)
                    cr.insert(col, cv)?.let { u -> cr.openOutputStream(u, "wt")?.use { it.write(bytes) }; saved = true }
                } catch (t: Throwable) { LogStore.err("CheckLog:download", t) }
            } else {
                try { act.externalMediaDirs?.firstOrNull { it != null }?.let { File(it, name).writeText(txt); saved = true } } catch (t: Throwable) { LogStore.err("CheckLog:download", t) }
            }
            LogStore.add("⬇ CheckLog: الحفظ " + (if (saved) "نجاح → Documents/JoyboyBackup/" + name else "فشل"))
            uiRun(act) {
                if (saved) {
                    tap(TOPIC_GENERAL, "⬇ تحميل التشيك لوج", "الملف اتحفظ في Documents/JoyboyBackup")
                    try { Notice.show(act, "✅ اتحفظ: Documents/JoyboyBackup/" + name, 6000L) } catch (_: Throwable) {}
                } else try { Notice.show(act, "فشل حفظ الملف", 6000L) } catch (_: Throwable) {}
            }
        }.start()
    }

    /** تصدير كل الموضوعات في ملف واحد ومشاركته — (v1722) بقى بيشارك ملف عبر FileProvider بدل EXTRA_TEXT · (v1723) إشعار فوري + تجهيز في خيط خلفي + سطور تشخيص قبل وبعد فتح المشاركة */
    fun export(act: Activity) {
        try { Notice.show(act, "⏳ بجهّز التشيك لوج…", 6000L) } catch (_: Throwable) {}
        LogStore.add("📤 CheckLog: بدء تصدير التشيك لوج")
        Thread {
            val txt = buildText()
            if (txt == null) { uiRun(act) { try { Notice.show(act, if (dir == null) "التشيك لوج مش متاح" else "مفيش تشيك لوج لسه", 6000L) } catch (_: Throwable) {} }; return@Thread }
            LogStore.add("📤 CheckLog: حجم النص " + txt.length + " حرف")
            try {
                val f = File(act.cacheDir, "checklog-" + sid + ".txt")
                f.writeText(txt)
                val u = androidx.core.content.FileProvider.getUriForFile(act, act.packageName + ".fmprov", f)
                LogStore.add("📤 CheckLog: الملف اتجهز (" + f.length() + " بايت) — فتح المشاركة")
                uiRun(act) {
                    try {
                        val share = Intent(Intent.ACTION_SEND)
                        share.type = "text/plain"
                        share.putExtra(Intent.EXTRA_SUBJECT, "تشيك لوج Joyboy $ver")
                        share.putExtra(Intent.EXTRA_STREAM, u)
                        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        act.startActivity(Intent.createChooser(share, "📤 صدّر التشيك لوج"))
                        LogStore.add("📤 CheckLog: نافذة المشاركة اتفتحت")
                        tap(TOPIC_GENERAL, "📤 تصدير التشيك لوج", "الملف يتشارك")
                    } catch (t: Throwable) { LogStore.err("CheckLog:export", t); try { Notice.show(act, "فشل التصدير: " + (t.message ?: "").take(60), 6000L) } catch (_: Throwable) {} }
                }
            } catch (t: Throwable) { LogStore.err("CheckLog:export", t); uiRun(act) { try { Notice.show(act, "فشل التصدير: " + (t.message ?: "").take(60), 6000L) } catch (_: Throwable) {} } }
        }.start()
    }


    /** بيتنادى من JoyApp.onCreate: بيلفّ Window.Callback بتاع كل شاشة بغلاف سلبي بيسجل النقرات (مش بيأثر على اللمس) */
    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, b: Bundle?) { wrap(a) }
            override fun onActivityResumed(a: Activity) { wrap(a) }
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    private fun wrap(a: Activity) {
        try {
            val w = a.window ?: return
            val cb = w.callback ?: return
            if (cb is TouchCb) return
            w.callback = TouchCb(cb, a)
        } catch (_: Throwable) {}
    }

    private var lastTapLabel = ""
    private var lastTapAt = 0L

    private class TouchCb(private val orig: Window.Callback, private val act: Activity) : Window.Callback by orig {
        private var downAt = 0L
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            try {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> downAt = System.currentTimeMillis()
                    MotionEvent.ACTION_UP -> {
                        val long = System.currentTimeMillis() - downAt > 500L
                        autoTap(act, event.rawX, event.rawY, long)
                    }
                }
            } catch (_: Throwable) {}
            return orig.dispatchTouchEvent(event)
        }
    }

    /** أعمق View ظاهر تحت النقطة — وصفه (نص الزرار/contentDescription/اسم الكلاس) */
    private fun labelAt(v: View, x: Float, y: Float): String {
        try {
            if (v.visibility != View.VISIBLE) return ""
            val loc = IntArray(2); v.getLocationOnScreen(loc)
            if (x < loc[0] || y < loc[1] || x > loc[0] + v.width || y > loc[1] + v.height) return ""
            if (v is ViewGroup) {
                var i = v.childCount - 1
                while (i >= 0) { val r = labelAt(v.getChildAt(i), x, y); if (r.isNotEmpty()) return r; i-- }
            }
            if (v is EditText) return "حقل كتابة"   // محتوى حقول الكتابة ما بيتسجلش
            val tv = (v as? TextView)?.text?.toString()?.trim()?.take(40)
            if (!tv.isNullOrEmpty()) return tv
            val cd = v.contentDescription?.toString()?.trim()?.take(40)
            if (!cd.isNullOrEmpty()) return cd
            return v.javaClass.simpleName
        } catch (_: Throwable) { return "" }
    }

    private fun autoTap(act: Activity, x: Float, y: Float, longPress: Boolean) {
        if (!on()) return
        val root = act.window?.decorView ?: return
        val label = labelAt(root, x, y)
        val code = try { CodeTrace.codeAt(root, x, y) } catch (_: Throwable) { "" }   // (v1977) اسم الكود اللي اتنفّذ
        try { CodeTrace.tap(label.ifEmpty { "؟" }, code) } catch (_: Throwable) {}
        if (label.isEmpty()) return
        val now = System.currentTimeMillis()
        if (label == lastTapLabel && now - lastTapAt < 400L) return
        lastTapLabel = label; lastTapAt = now
        write(TOPIC_TAPS, line(TOPIC_TAPS, "tap", "", (if (longPress) "ضغطة مطوّلة: " else "دوسة: ") + label, "في " + act.javaClass.simpleName + (if (code.isEmpty()) "" else " · كود: " + code), "", true))
    }

    /** تعديل إعداد (بيتنادى آليًا من Cfg.put) — القيم الحساسة (مفاتيح/توكنات/كلمات سر) بتتسجل «•••» */
    private val lastSet = HashMap<String, String>()
    fun set(k: String, v: String) {
        if (!on()) return
        synchronized(lastSet) { if (lastSet[k] == v) return; lastSet[k] = v }   // (v1977) نفس القيمة تاني مش تعديل: كانت بتزحم اللوج
        val lk = k.lowercase()
        val sensitive = lk.contains("key") || lk.contains("token") || lk.contains("secret") || lk.contains("pass") || lk.contains("cookie")
        val shown = if (sensitive) "•••" else v.take(60)
        write(TOPIC_GENERAL, line(TOPIC_GENERAL, "set", "cfg", "إعداد: " + k, "", shown, true))
    }

    /** حدث عام (خطأ متبلع/تنبيه) — بيتنادى آليًا من LogStore.err */
    fun evt(topic: String, msg: String) {
        if (!on()) return
        write(topic, line(topic, "event", "", "حدث", "", msg.take(200), true))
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

    // ===== (v1719 — علي) لوج لايف على جيتهاب: نفس الأسطر بتترفع على ملف livelog/<الجلسة>.jsonl في ريبو برايفت =====
    // التوكن بيتكتب بإيد المستخدم في الإعدادات (fine-grained، صلاحية Contents على ريبو اللوج بس) ومابيتسجلش في أي لوج.
    // الرفع كل ٤٥ ثانية + عند الوقف، بالـ Contents API (قراءة ← إضافة ← رفع، وإعادة واحدة لو الـsha اتغيّر).
    private val pendingGh = ArrayList<String>()
    private var ghPosting = false
    private var ghScheduled = false
    private var ghFailNoteAt = 0L

    fun ghOn(): Boolean = try { on() && Cfg.bool("livelog_on", false) && Cfg.str("livelog_token", "").isNotBlank() } catch (_: Throwable) { false }

    private fun ghRepo(): String = Cfg.str("livelog_repo", "alisaeed9x/joyboy-livelog").trim().ifBlank { "alisaeed9x/joyboy-livelog" }

    private fun queueGh(ln: String) {
        if (!ghOn()) return
        synchronized(pendingGh) { if (pendingGh.size > 5000) pendingGh.removeAt(0); pendingGh.add(ln) }
        if (!ghScheduled) { ghScheduled = true; h.postDelayed({ ghScheduled = false; flushGh() }, 45_000L) }
    }

    /** دفعة فورية (وقفة/خروج من المشغّل) — آمنة من أي خيط */
    fun flushGhNow() { if (ghOn()) flushGh() }

    private fun ghRead(api: String, tok: String): Pair<String?, String> {
        var sha: String? = null; var text = ""
        val con = URL(api).openConnection() as HttpURLConnection
        con.connectTimeout = 12000; con.readTimeout = 12000
        con.setRequestProperty("Authorization", "Bearer " + tok)
        con.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (con.responseCode == 200) {
                val j = JSONObject(con.inputStream.readBytes().toString(Charsets.UTF_8))
                sha = j.optString("sha").ifBlank { null }
                val b64 = j.optString("content").replace("\n", "")
                if (b64.isNotEmpty()) text = String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), Charsets.UTF_8)
            }
        } finally { con.disconnect() }
        return Pair(sha, text)
    }

    private fun flushGh() {
        if (ghPosting) return
        val batch: List<String>
        synchronized(pendingGh) { if (pendingGh.isEmpty()) return; batch = ArrayList(pendingGh) }
        ghPosting = true
        Thread {
            var ok = false
            try {
                val tok = Cfg.str("livelog_token", "").trim()
                val api = "https://api.github.com/repos/" + ghRepo() + "/contents/livelog/" + sid + ".jsonl"
                var (sha, oldText) = ghRead(api, tok)
                var tries = 0
                while (tries < 2 && !ok) {
                    tries++
                    val put = JSONObject()
                    put.put("message", "livelog " + sid + " +" + batch.size)
                    put.put("content", android.util.Base64.encodeToString((oldText + batch.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP))
                    if (sha != null) put.put("sha", sha)
                    val con = URL(api).openConnection() as HttpURLConnection
                    con.requestMethod = "PUT"; con.doOutput = true
                    con.connectTimeout = 15000; con.readTimeout = 15000
                    con.setRequestProperty("Authorization", "Bearer " + tok)
                    con.setRequestProperty("Accept", "application/vnd.github+json")
                    con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    con.outputStream.use { it.write(put.toString().toByteArray(Charsets.UTF_8)) }
                    val rc = con.responseCode
                    try { if (rc !in 200..299) con.errorStream?.readBytes() } catch (_: Throwable) {}
                    con.disconnect()
                    if (rc in 200..299) ok = true
                    else if ((rc == 409 || rc == 412) && tries < 2) { val r2 = ghRead(api, tok); sha = r2.first; oldText = r2.second }   // الملف اتغيّر برّه: اقرأ الجديد وحاول مرة واحدة
                }
            } catch (_: Throwable) {}
            if (ok) synchronized(pendingGh) { pendingGh.removeAll(batch) }
            else {
                val now = System.currentTimeMillis()
                if (now - ghFailNoteAt > 600_000L) { ghFailNoteAt = now; try { LogStore.add("⚠ لوج جيتهاب: الرفع فشل — الأسطر محفوظة وهتتعاد مع الدفعة الجاية") } catch (_: Throwable) {} }
            }
            ghPosting = false
            if (ok && synchronized(pendingGh) { pendingGh.isNotEmpty() } && !ghScheduled) { ghScheduled = true; h.postDelayed({ ghScheduled = false; flushGh() }, 45_000L) }
        }.apply { isDaemon = true; name = "checklog-gh" }.start()
    }
}
