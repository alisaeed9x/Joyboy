package com.tttt.subtitler

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import java.io.File

/** (v215) نسخة احتياطية كاملة: كل إعدادات البرنامج (مفاتيح · ثيم · إعدادات المشغّل والترجمة · …) في ملف بيفضل بعد مسح البرنامج */
object Backup {
    private const val AUTO_NAME = "settings_backup.json"
    private val h = Handler(Looper.getMainLooper())
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    @Volatile private var lastAuto = ""
    private val QUIET = setOf("stats", "quota", "lock_fails", "lock_until")   // بتتغيّر كتير — ما بتعملش نسخة لوحدها

    fun toJson(): String = BackupCodec.encode(Cfg.p.all, System.currentTimeMillis())
    /** (v1854) تصدير يدوي بملف بيطلع برّه الجهاز في نص عادي: من غير مفاتيح المحركات */
    fun toJsonPortable(): String = BackupCodec.encode(Cfg.p.all.filterKeys { it !in BackupCodec.SECRET_FIELDS }, System.currentTimeMillis())

    /** بيطبّق النسخة على الإعدادات. بيرجّع عدد القيم اللي اتسترجعت. المفاتيح الفاضية في النسخة مابتمسحش مفاتيح موجودة */
    fun apply(json: String): Int {
        val items = BackupCodec.decode(json)
        if (items.isEmpty()) throw IllegalArgumentException("النسخة فاضية")
        val e = Cfg.p.edit(); var n = 0
        for (x in items) {
            val k = EngineCfg.legacyTarget(x.key) ?: x.key   // (v1517) R4: نسخة قديمة بحقول عامة ← بتتكتب في مساحة المحرك مباشرة
            if (k in BackupCodec.SECRET_FIELDS && (x.value as? String).isNullOrBlank() && Cfg.str(k).isNotBlank()) continue
            when (x.type) {
                "b" -> e.putBoolean(k, x.value as Boolean)
                "i" -> e.putInt(k, x.value as Int)
                "l" -> e.putLong(k, x.value as Long)
                "f" -> e.putFloat(k, x.value as Float)
                "s" -> e.putString(k, x.value as String)
                "set" -> { @Suppress("UNCHECKED_CAST") e.putStringSet(k, x.value as Set<String>) }
                else -> continue
            }
            n++
        }
        e.putBoolean("kv_init", true).apply()
        try { IrProfiles.reload() } catch (_: Throwable) {}   // (v821) بروفايلات IR جزء من النسخة الاحتياطية
        return n
    }

    /** مكان النسخة التلقائية: Android/media/<الحزمة>/ — بيفضل بعد مسح التطبيق وبيتشاف من «الملفات» */
    fun autoFile(ctx: Context): File? =
        try { ctx.externalMediaDirs?.firstOrNull { it != null }?.let { File(it, AUTO_NAME) } } catch (_: Exception) { null }

    /** (v215) النسخة التلقائية مشفّرة بنفس تشفير KeyVault (فيها مفاتيح المحرك) — الملف نفسه ما ينفعش يتقري من تطبيق تاني */
    fun readAuto(ctx: Context): String? = try {
        autoFile(ctx)?.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.let { raw -> if (raw.trimStart().startsWith("{")) raw else KeyVault.dec(ctx, raw) }
    } catch (_: Exception) { null }

    fun autoTime(ctx: Context): Long = readAuto(ctx)?.let { BackupCodec.timestamp(it) } ?: 0L

    private fun hasKeys() = EngineRegistry.ALL.any { it.keys.all().isNotEmpty() }   // (v1517) R4: مفاتيح أي محرك مركّب

    /** بيحفظ نسخة تلقائية (آخر واحدة + اللي قبلها). تثبيت جديد من غير مفاتيح ما بيكتبش فوق نسخة موجودة */
    @Synchronized fun autoSave(ctx: Context) {
        try {
            val f = autoFile(ctx) ?: return
            if (f.exists() && !hasKeys()) return
            val body = BackupCodec.encode(Cfg.p.all, 0L)
            if (body == lastAuto && f.exists()) return
            f.parentFile?.mkdirs()
            if (f.exists()) try { f.copyTo(File(f.parentFile, "settings_backup.prev.json"), true) } catch (_: Exception) {}
            f.writeText(KeyVault.enc(ctx, BackupCodec.encode(Cfg.p.all, System.currentTimeMillis())), Charsets.UTF_8)
            lastAuto = body
        } catch (_: Exception) {}
    }

    /** بيراقب أي تغيير في الإعدادات ويحفظ نسخة تلقائية بعد 4 ثواني من آخر تغيير */
    fun attach(ctx: Context) {
        val app = ctx.applicationContext
        if (listener != null) return
        // تثبيت جديد (أو مسح بيانات): نرجّع آخر نسخة تلقائية مرة واحدة قبل ما أي حاجة تتكتب فوقها (استرجاع المفاتيح بيغيّر الإعدادات وكان هيعمل نسخة جديدة فاضية فوق القديمة)
        if (!Cfg.p.getBoolean("bk_gate", false)) {
            try { readAuto(app)?.let { Backup.apply(it) } } catch (_: Throwable) {}
            try { HistBackup.restore(app) } catch (_: Throwable) {}   // (v1718) ومع الإعدادات: سجل المشاهدة/التحميلات من النسخة الاحتياطية
            // (v498) بيانات مدمجة: لو لسه مفيش مفاتيح (تثبيت جديد من غير نسخة تلقائية) نقرا assets/seed_backup.json لو موجود — مرة واحدة بس
            if (!hasKeys()) try { app.assets.open("seed_backup.json").use { Backup.apply(it.readBytes().toString(Charsets.UTF_8)) } } catch (_: Throwable) {}
            Cfg.p.edit().putBoolean("bk_gate", true).apply()
        }
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
            if (k == null || k in QUIET) return@OnSharedPreferenceChangeListener
            h.removeCallbacksAndMessages(null)
            h.postDelayed({ Thread { autoSave(app) }.also { it.isDaemon = true }.start() }, 4000)
        }
        listener = l; Cfg.p.registerOnSharedPreferenceChangeListener(l)
        Thread { autoSave(app) }.also { it.isDaemon = true }.start()
    }
}

/**
 * (v1718 — بطلب علي بعد ما سجل المشاهدة راح مع تبديل نسخة الـAPK) نسخة احتياطية تلقائية لملفات السجلات
 * (آخر المشغّلة · فيديوهات الويب · سجل يوتيوب/الفيد · سجل التحميلات) في Documents/JoyboyBackup/joyboy-hist.json —
 * تخزين مشترك بيفضل بعد مسح التطبيق، وأول تشغيل بعد تثبيت جديد بيرجّعها لوحده (بتتنادى من Backup.attach جوه بوابة bk_gate).
 * الإعدادات والمفاتيح مش هنا — دي شغلانة Backup الأساسية. ما اتجرّبش على جهاز.
 */
object HistBackup {
    private val FILES = listOf("recent.json", "web_videos.json", "yt_feed.json", "yt_history.json", "dl_history.json")
    private const val NAME = "joyboy-hist.json"
    private val REL = android.os.Environment.DIRECTORY_DOCUMENTS + "/JoyboyBackup/"
    @Volatile private var lastAt = 0L

    /** نسخة كل ٥ دقايق كحد أقصى — بتتنادى مع كتابة السجلات (تقدم المشاهدة/تغيير مهام التحميل) */
    fun tick(ctx: Context) {
        val now = System.currentTimeMillis()
        if (now - lastAt < 300_000L) return
        lastAt = now
        val app = ctx.applicationContext
        Thread { try { writeNow(app) } catch (_: Throwable) {} }.also { it.isDaemon = true; it.name = "hist-backup" }.start()
    }

    private fun toJson(ctx: Context): String {
        val j = org.json.JSONObject()
        j.put("v", 1); j.put("ts", System.currentTimeMillis())
        val fs = org.json.JSONObject()
        for (n in FILES) try { val f = File(ctx.filesDir, n); if (f.isFile && f.length() in 1..2_000_000L) fs.put(n, f.readText()) } catch (_: Throwable) {}
        j.put("files", fs)
        return j.toString()
    }

    private fun writeNow(ctx: Context) {
        val bytes = toJson(ctx).toByteArray(Charsets.UTF_8)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val cr = ctx.contentResolver
            val col = android.provider.MediaStore.Files.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val sel = android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME + "=? AND " + android.provider.MediaStore.Files.FileColumns.RELATIVE_PATH + "=?"
            val args = arrayOf(NAME, REL)
            var u: android.net.Uri? = null
            try {
                cr.query(col, arrayOf(android.provider.MediaStore.Files.FileColumns._ID), sel, args, null)?.use { c ->
                    if (c.moveToFirst()) u = android.net.Uri.withAppendedPath(col, c.getLong(0).toString())
                }
            } catch (_: Throwable) {}
            if (u != null) try { cr.openOutputStream(u!!, "wt")?.use { it.write(bytes) }; return } catch (_: Throwable) {}
            try {
                val cv = android.content.ContentValues()
                cv.put(android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME, NAME)
                cv.put(android.provider.MediaStore.Files.FileColumns.MIME_TYPE, "application/json")
                cv.put(android.provider.MediaStore.Files.FileColumns.RELATIVE_PATH, REL)
                cr.insert(col, cv)?.let { nu -> cr.openOutputStream(nu, "wt")?.use { it.write(bytes) } }
            } catch (_: Throwable) {}
        } else {
            // أندرويد أقدم من 10: جنب النسخة التلقائية للإعدادات في Android/media (بيفضل بعد المسح برضه)
            try { ctx.externalMediaDirs?.firstOrNull { it != null }?.let { File(it, "hist_backup.json").writeText(String(bytes, Charsets.UTF_8)) } } catch (_: Throwable) {}
        }
    }

    private fun read(ctx: Context): String? {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val cr = ctx.contentResolver
            val col = android.provider.MediaStore.Files.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val sel = android.provider.MediaStore.Files.FileColumns.DISPLAY_NAME + "=? AND " + android.provider.MediaStore.Files.FileColumns.RELATIVE_PATH + "=?"
            return try {
                cr.query(col, arrayOf(android.provider.MediaStore.Files.FileColumns._ID), sel, arrayOf(NAME, REL), null)?.use { c ->
                    if (!c.moveToFirst()) return null
                    val u = android.net.Uri.withAppendedPath(col, c.getLong(0).toString())
                    cr.openInputStream(u)?.use { it.readBytes().toString(Charsets.UTF_8) }
                }
            } catch (_: Throwable) { null }
        }
        return try { ctx.externalMediaDirs?.firstOrNull { it != null }?.let { File(it, "hist_backup.json").takeIf { f -> f.isFile }?.readText() } } catch (_: Throwable) { null }
    }

    /** تثبيت جديد (بتتنادى مرة واحدة من بوابة bk_gate): رجّع ملفات السجلات اللي مش موجودة محليًا */
    fun restore(ctx: Context) {
        try {
            val txt = read(ctx) ?: return
            val fs = org.json.JSONObject(txt).optJSONObject("files") ?: return
            var n = 0
            for (name in FILES) {
                val content = fs.optString(name, "")
                if (content.isEmpty()) continue
                val f = File(ctx.filesDir, name)
                if (f.isFile && f.length() > 4) continue   // فيه سجل محلي — ما نكتبش فوقه
                try { f.writeText(content); n++ } catch (_: Throwable) {}
            }
            if (n > 0) {
                LogStore.add("📦 استرجاع تلقائي بعد تثبيت جديد: رجعنا $n ملفات سجل من النسخة الاحتياطية")
                try { Notice.show(ctx, "📦 رجّعنا سجل المشاهدة والتحميلات من النسخة الاحتياطية", 3000L) } catch (_: Throwable) {}
            }
        } catch (e: Throwable) { LogStore.err("HistBackup:restore", e) }
    }
}
