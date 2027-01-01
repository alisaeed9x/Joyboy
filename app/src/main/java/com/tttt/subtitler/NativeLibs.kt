package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadStatus
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.GZIPInputStream

/**
 * (v2006 — خطة JOYBOY_LIGHT_APK_PLAN م3/م4 + JOYBOY_MLKIT_SEPARATION_PLAN س1–س3) المالك الوحيد لقرار «المكتبة النيتف جاهزة؟».
 * المكتبات الكبيرة (J2V8 + ML Kit Translate) ممكن تتنزّل بعد التثبيت: بتتخزّن في filesDir، البصمة SHA-256 للملف الخام مكتوبة هنا جوه الكود،
 * والمصدر ملفات gzip في مجلد native-libs/ في ريبو Joyboy بس. التحميل: System.load(المسار) ثم hook بالـreflection على حقل «اتحمّلت» في المكتبة صاحبة الـJNI.
 * لو المكتبة لسه مدمجة في الـAPK (nativeLibraryDir) بنسيبها تتحمّل بالطريقة العادية — فالتغيير ده آمن قبل شيلها من الـAPK.
 * ما اتجرّب على جهاز.
 */
object NativeLibs {
    class Lib(val id: String, val nameAr: String, val ver: String, val soName: String, val mb: Int, val sha64: String, val sha32: String)

    val ALL: List<Lib> = listOf(
        Lib("mlkit_translate", "محرك الترجمة الأوفلاين (ML Kit)", "17.0.3", "translate_jni", 7,
            "45040ff0cdd194d6e601589d759e6f1ba733de5f95790f76cc3e2046919046be", "9a7ebc4b29b51a54cc695ae57c736bc6676c6ddbcd4f75a3aed4547ab1c9e551"),
        Lib("j2v8", "محرك الجافاسكربت (J2V8) — يوتيوب", "6.2.1", "j2v8", 7,
            "45cdbfea3b8053188f95e34b1dbd439c127e0b88e3a04ed9ae9637dc7f41cfe0", "e6791b3178465ae3580f295da9bbb9cef2ad1ebe23711707f14641ed46bf39ab"),
        Lib("adblockrust", "محرك مانع الإعلانات (adblockrust)", "1", "adblockrust", 3,
            "48e36a4e674426431ad6134c537443f4f355c90d7baa8a75d0e7304b2b84e9db", "47f413f48ee2b1ca7bcb6b2ae69cd0c2f777ab6d6a3edf0eac37908ea61ed449"),
        // (v2051) libass للهارد سب: بتتحمّل بالمسار قبل ما libasskt تتحمّل، فالربط بيتم بالـsoname من غير hook
        Lib("ass", "مكتبة الهارد سب (libass)", "0.5.1", "ass", 2,
            "f13e8a925ddaa73074105f9af89123b2206edbe4b502d748a6217a261dc62df4", "6eb179372a0e849fc874cda33d28c0ea1870e335c1142e200233d18134f42935"),
    )
    fun byId(id: String): Lib? = ALL.firstOrNull { it.id == id }
    /** (v2153) على التلفزيون: الترجمة الأوفلاين (ML Kit) والهارد سب (libass) مش مطلوبين — التلفزيون أونلاين بس. اللي بيتنزّل: يوتيوب (J2V8) ومانع الإعلانات */
    private val TV_SKIP = setOf("mlkit_translate", "ass")
    fun wanted(): List<Lib> = if (DeviceUi.tvNow()) ALL.filter { it.id !in TV_SKIP } else ALL

    private const val BASE = "https://raw.githubusercontent.com/alisaeed9x/Joyboy/main/native-libs/"
    private const val NAME_PREFIX = "JoyboyLib-"
    private const val FAIL_KEY = "nl.fail."

    @Volatile var ctx: Context? = null
    private val loaded = ConcurrentHashMap<String, Boolean>()
    private val verified = ConcurrentHashMap<String, Boolean>()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    fun addListener(l: () -> Unit) { listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun changed() { for (l in listeners) try { l() } catch (_: Throwable) {} }

    fun init(c: Context) { ctx = c.applicationContext }

    fun abi(): String = if (android.os.Process.is64Bit()) "arm64-v8a" else "armeabi-v7a"
    private fun shaOf(l: Lib): String = if (abi() == "arm64-v8a") l.sha64 else l.sha32
    private fun urlOf(l: Lib): String = BASE + l.id + "-" + l.ver + "-" + abi() + ".so.gz"
    private fun fileNameOf(l: Lib): String = NAME_PREFIX + l.id + "-" + l.ver + "-" + abi() + ".so.gz"
    private fun root(c: Context): File = File(c.filesDir, "nativelibs")
    private fun soFile(c: Context, l: Lib): File = File(File(File(File(root(c), l.id), l.ver), abi()), "lib" + l.soName + ".so")

    /** المكتبة لسه مدمجة في الـAPK (extractNativeLibs=true فبتبان في nativeLibraryDir) */
    fun bundled(c: Context, l: Lib): Boolean = try { File(c.applicationInfo.nativeLibraryDir, "lib" + l.soName + ".so").isFile } catch (_: Throwable) { false }
    /** فحص سريع للشاشات (من غير SHA) */
    fun present(c: Context, l: Lib): Boolean = bundled(c, l) || soFile(c, l).isFile
    fun presentId(id: String): Boolean { val c = ctx ?: return true; val l = byId(id) ?: return true; return present(c, l) }
    private fun active(l: Lib) = try { ClintDownloadManager.downloadsFlow.value.firstOrNull { it.url == urlOf(l) && it.status in DownloadStatus.NOT_FINISHED } } catch (_: Throwable) { null }
    /** 0 = جاهزة · 1 = بتتنزّل · 2 = مش متنزّلة */
    fun status(c: Context, l: Lib): Int = if (present(c, l)) 0 else if (active(l) != null || FrQueue.isActive("lib:" + l.id)) 1 else 2

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(64 * 1024); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** التحقق من البصمة (بيتحفظ في الذاكرة لحد ما الملف يتغيّر). ملف مش مطابق بيتمسح. */
    private fun downloadedOk(c: Context, l: Lib): Boolean {
        val f = soFile(c, l)
        if (!f.isFile) return false
        val key = l.id + ":" + l.ver + ":" + f.length() + ":" + f.lastModified()
        if (verified[key] == true) return true
        val ok = try { sha256(f).equals(shaOf(l), true) } catch (_: Throwable) { false }
        if (ok) verified[key] = true else {
            try { f.setWritable(true); f.delete() } catch (_: Throwable) {}
            LogStore.add("⚠ مكتبة " + l.nameAr + ": البصمة مش مطابقة — الملف اتمسح")
        }
        return ok
    }

    /** بوابة الاستعمال: true لو المكتبة جاهزة ومتحمّلة (مدمجة أو متنزّلة). مفيش كراش — false لو مش جاهزة. */
    fun use(id: String): Boolean {
        val c = ctx ?: return true
        val l = byId(id) ?: return true
        return load(c, l)
    }

    @Synchronized fun load(c: Context, l: Lib): Boolean {
        if (loaded[l.id] == true) return true
        if (bundled(c, l)) { loaded[l.id] = true; return true }
        if (!downloadedOk(c, l)) return false
        return loadFromPath(c, l)
    }

    private fun loadFromPath(c: Context, l: Lib): Boolean {
        val f = soFile(c, l)
        return try {
            System.load(f.absolutePath)
            if (!hook(l)) false else { loaded[l.id] = true; LogStore.add("✅ مكتبة " + l.nameAr + " اتحمّلت من التخزين الداخلي"); true }
        } catch (t: Throwable) { LogStore.err("NativeLibs:load:" + l.id, t); false }
    }

    private fun hookTarget(l: Lib): Pair<String, String>? = when (l.id) {
        "mlkit_translate" -> "com.google.mlkit.nl.translate.internal.TranslateJni" to "zza"
        "j2v8" -> "com.eclipsesource.v8.V8" to "nativeLibraryLoaded"
        else -> null
    }

    /** بيظبط حقل «المكتبة اتحمّلت» عشان المكتبة صاحبة الـJNI ماتدوّرش عليها بالاسم */
    private fun hook(l: Lib): Boolean {
        val t = hookTarget(l) ?: return true
        return try {
            val fl = Class.forName(t.first).getDeclaredField(t.second)
            fl.isAccessible = true
            fl.setBoolean(null, true)
            true
        } catch (e: Throwable) { LogStore.add("⚠ " + l.nameAr + ": الحقل " + t.second + " مش موجود أو ما اتظبطش (ترقية مكتبة؟) — " + MlKitTr.errText(e)); false }
    }

    private fun readFlag(l: Lib): Boolean? {
        val t = hookTarget(l) ?: return null
        return try { val fl = Class.forName(t.first).getDeclaredField(t.second); fl.isAccessible = true; fl.getBoolean(null) } catch (_: Throwable) { null }
    }

    // ───────── التنزيل (عبر مدير تحميل المتصفح = بيظهر في مركز التحميلات) ─────────
    private fun metered(c: Context): Boolean = try { (c.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).isActiveNetworkMetered } catch (_: Throwable) { true }

    /** (v2077) كل التنزيلات بتعدّي على طابور FrQueue (واحد ورا واحد + شريط التقدّم فوق الشاشات). المعاملات القديمة متساب للتوافق وبس. */
    fun download(c: Context, l: Lib, unmeteredOnly: Boolean = false, open: Activity? = null) {
        try { FrQueue.retry(c, "lib:" + l.id) } catch (e: Throwable) { LogStore.err("NativeLibs:enqueue", e); return }
        changed()
    }

    /** (v2077) تنزيل مباشر بالتقدّم (HttpURLConnection) ← تحقق وفك وتثبيت ← تحميل في نفس اللحظة. بيتنده من FrQueue بس، على خيط خلفي. */
    fun fetchDirect(c: Context, l: Lib, prog: (Long, Long) -> Unit): Boolean {
        val app = c.applicationContext
        val tmp = File(app.cacheDir, fileNameOf(l) + ".part")
        var ok = false
        try {
            tmp.delete()
            val cn = java.net.URL(urlOf(l)).openConnection() as java.net.HttpURLConnection
            cn.connectTimeout = 15000; cn.readTimeout = 30000
            val code = cn.responseCode
            if (code !in 200..299) { LogStore.add("⚠ مكتبة " + l.nameAr + ": السيرفر رد " + code); return false }
            val total = cn.contentLengthLong
            var n = 0L
            cn.inputStream.use { i -> tmp.outputStream().use { o ->
                val b = ByteArray(32 * 1024)
                while (true) { val r = i.read(b); if (r < 0) break; o.write(b, 0, r); n += r; prog(n, total) }
            } }
            ok = tmp.inputStream().use { install(app, l, it) }
            if (ok) load(app, l)
        } catch (e: Throwable) { LogStore.err("NativeLibs:fetch:" + l.id, e); ok = false }
        finally { try { tmp.delete() } catch (_: Throwable) {} }
        Cfg.put(FAIL_KEY + l.id, if (ok) "0" else ((Cfg.str(FAIL_KEY + l.id, "0").toIntOrNull() ?: 0) + 1).toString())
        Handler(Looper.getMainLooper()).post { changed() }
        return ok
    }

    /** تلقائي بعد التثبيت/التحديث: لو المكتبة ناقصة وفيه Wi-Fi ينزّلها في الخلفية. على الداتا مفيش تنزيل تلقائي — بيسأل لما الميزة تتفتح. */
    fun autoStart(c: Context) {
        Thread {
            try { Thread.sleep(8000L) } catch (_: InterruptedException) {}
            try { FrQueue.start(c, true) } catch (e: Throwable) { LogStore.err("NativeLibs:auto", e) }
        }.also { it.isDaemon = true }.start()
    }

    /** بيتنده من مدير التحميل لما أي تنزيل يخلص: لو ملف مكتبة بنفك ونتحقق ونثبّت ونحمّل من غير إعادة تشغيل */
    fun onBrowserDownloadDone(c: Context, name: String, file: File?, uri: String?, url: String) {
        val m = Regex("^" + NAME_PREFIX + "([a-z0-9_]+)-(.+?)-(arm64-v8a|armeabi-v7a)\\.so\\.gz(?: \\(\\d+\\))?$").find(name) ?: return
        val l = byId(m.groupValues[1]) ?: return
        Thread {
            var ok = false
            try {
                val ins = if (file != null && file.isFile) file.inputStream() else if (uri != null) c.contentResolver.openInputStream(android.net.Uri.parse(uri)) else null
                if (ins != null && m.groupValues[2] == l.ver && m.groupValues[3] == abi()) ok = install(c, l, ins) else LogStore.add("⚠ ملف مكتبة غير صالح: " + name)
                if (ok) load(c, l)
            } catch (e: Throwable) { LogStore.err("NativeLibs:done", e) }
            try { if (file != null && file.isFile) file.delete() else if (uri != null) c.contentResolver.delete(android.net.Uri.parse(uri), null, null) } catch (_: Throwable) {}
            val n = (Cfg.str(FAIL_KEY + l.id, "0").toIntOrNull() ?: 0)
            Cfg.put(FAIL_KEY + l.id, if (ok) "0" else (n + 1).toString())
            Handler(Looper.getMainLooper()).post {
                changed()
                try { com.jhaiian.clint.app.ClintHost.currentActivity?.let { Notice.show(it, if (ok) "✅ " + l.nameAr + " اتنزّل وجاهز" else "⚠ " + l.nameAr + ": التنزيل ما اكتملش (راجع السجل)", 3200L) } } catch (_: Throwable) {}
            }
        }.also { it.isDaemon = true }.start()
    }

    /** فك gzip لملف مؤقت ← تحقق SHA ← rename ذرّي ← read-only ← مسح الإصدارات القديمة */
    private fun install(c: Context, l: Lib, ins: java.io.InputStream): Boolean {
        val so = soFile(c, l)
        val dir = so.parentFile ?: return false
        dir.mkdirs()
        val tmp = File(dir, so.name + ".tmp")
        try {
            tmp.delete()
            ins.use { i -> GZIPInputStream(i).use { g -> tmp.outputStream().use { o -> g.copyTo(o) } } }
            if (!sha256(tmp).equals(shaOf(l), true)) { tmp.delete(); LogStore.add("⚠ مكتبة " + l.nameAr + ": بصمة الملف المنزّل مش مطابقة — اتمسح"); return false }
            if (so.exists()) { so.setWritable(true); so.delete() }
            if (!tmp.renameTo(so)) { tmp.delete(); LogStore.add("⚠ مكتبة " + l.nameAr + ": ما قدرتش أثبّت الملف"); return false }
            so.setReadOnly()   // أندرويد 14: الملفات المحمّلة ديناميكيًا read-only
            File(root(c), l.id).listFiles()?.forEach { if (it.name != l.ver) it.deleteRecursively() }
            return true
        } catch (e: Throwable) { try { tmp.delete() } catch (_: Throwable) {}; LogStore.err("NativeLibs:install", e); return false }
    }

    fun delete(c: Context, l: Lib) {
        try { File(root(c), l.id).deleteRecursively() } catch (_: Throwable) {}
        verified.clear(); changed()
    }

    // ───────── رسائل المستخدم ─────────
    /** «المكتبة مش متنزّلة، تحمّلها؟» — لو الشاشة المفتوحة موجودة والمكتبة ناقصة ومش بتتنزّل */
    fun promptIfMissing(id: String) {
        val l = byId(id) ?: return
        val a = try { com.jhaiian.clint.app.ClintHost.currentActivity } catch (_: Throwable) { null } ?: return
        if (a.isFinishing || a.isDestroyed) return
        if (present(a.applicationContext, l) || active(l) != null || FrQueue.isActive("lib:" + l.id)) return
        Handler(Looper.getMainLooper()).post { askDownload(a, l) }
    }

    fun askDownload(a: Activity, l: Lib) {
        try {
            GAlert(a).setTitle("⬇ " + l.nameAr)
                .setMessage("المكتبة مش متنزّلة (حوالي " + l.mb + " MB، مرة واحدة وبتفضل بعد التحديث). تحمّلها؟ التقدّم بيظهر في الشريط اللي فوق.")
                .setPositiveButton("تحميل") { _, _ -> download(a, l, false, null) }
                .setNegativeButton("لاحقًا") { _, _ -> }.show()
        } catch (e: Throwable) { LogStore.err("NativeLibs:ask", e) }
    }

    // ───────── س1: spike (ضغطة مطوّلة على كارت المكتبة في مركز الموديلات) ─────────
    /** ينزّل مباشرة + يتحقق + System.load بالمسار + hook + يجرّب فعليًا + يطبع المسار من /proc/self/maps. النتيجة في السجل (🧪). */
    fun spike(a: Activity) {
        val c = a.applicationContext
        Notice.show(a, "🧪 اختبار المكتبات بالمسار… النتيجة في السجل", 3000L)
        Thread {
            fun say(s: String) { LogStore.add("🧪 spike: " + s) }
            for (l in ALL) {
                try {
                    say(l.id + " — abi=" + abi() + " · مدمجة في الـAPK=" + bundled(c, l))
                    if (!downloadedOk(c, l)) {
                        say("تنزيل مباشر…")
                        val cn = java.net.URL(urlOf(l)).openConnection(); cn.connectTimeout = 15000; cn.readTimeout = 30000
                        if (!install(c, l, cn.getInputStream())) { say("❌ التنزيل/البصمة فشل"); continue }
                    }
                    say("البصمة مطابقة ✓")
                    val before = readFlag(l)
                    if (before == true) say("⚠ الحقل كان true قبل الاختبار (المكتبة اتحمّلت قبل كده في العملية) — النتيجة مش قاطعة، افتح البرنامج من جديد وجرّب قبل أي استعمال")
                    val ok = loadFromPath(c, l)
                    say("System.load + hook: " + (if (ok) "✓" else "❌"))
                    if (!ok) continue
                    val maps = try { File("/proc/self/maps").readLines().filter { it.contains("lib" + l.soName + ".so") }.map { it.substringAfterLast(' ') }.distinct() } catch (_: Throwable) { emptyList<String>() }
                    for (m in maps) say("maps: " + m)
                    say("المسار الصح (filesDir): " + maps.isNotEmpty() + " · " + (maps.all { it.startsWith(c.filesDir.absolutePath) }))
                    if (l.id == "j2v8") {
                        val r = try { com.liskovsoft.googlecommon.common.js.V8Gate.selfTest() } catch (t: Throwable) { say("❌ J2V8: " + MlKitTr.errText(t)); -1 }
                        say("J2V8 1+1 = " + r + (if (r == 2) " ✓" else " ❌"))
                    } else if (l.id == "mlkit_translate") {
                        val r = MlKitTr.translate(listOf("hello"), "en", "ar") { say(it) }
                        say("ML Kit hello → " + (r.firstOrNull() ?: "null (محتاج حزمة العربي والإنجليزي منزّلة)"))
                    }
                } catch (t: Throwable) { LogStore.err("NativeLibs:spike:" + l.id, t); say("❌ " + MlKitTr.errText(t)) }
            }
            say("خلص")
            Handler(Looper.getMainLooper()).post { changed(); try { Notice.show(a, "🧪 الاختبار خلص — شوف السجل", 3000L) } catch (_: Throwable) {} }
        }.also { it.isDaemon = true }.start()
    }
}
