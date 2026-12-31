package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.content.ContentValues
import android.content.Intent
import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * (v1829) نسخة قديمة من التطبيق بحزمة تانية (com.tttt.subtitler / com.tttt.subtitler.v2).
 * التطبيق اتغيّر اسم حزمته لـ com.tttt.joyboy في v923، فأي نسخة أقدم بحزمة قديمة **مش بتتحدّث**:
 * أندرويد بيشوف الحزمة الجديدة تطبيق تاني، فالقديمة بتفضل على نسختها القديمة للأبد (عطل «التحديث واقف على 7.99»).
 */
object OldPkg {
    private val IDS = listOf("com.tttt.subtitler", "com.tttt.subtitler.v2")
    @Volatile private var warned = false

    fun stale(c: Context): String? {
        for (p in IDS) { try { c.packageManager.getPackageInfo(p, 0); return p } catch (_: Throwable) {} }
        return null
    }

    fun verOf(c: Context, p: String): String = try { c.packageManager.getPackageInfo(p, 0).versionName ?: "" } catch (_: Throwable) { "" }

    /** يفتح تنبيه مرة واحدة في الجلسة لو فيه نسخة قديمة مثبّتة. بيرجّع true لو لقى حاجة */
    fun warnIfAny(a: Activity): Boolean {
        val p = stale(a) ?: return false
        if (warned) return true
        warned = true
        val v = verOf(a, p)
        LogStore.add("⚠ نسخة قديمة على الجهاز: " + p + (if (v.isNotBlank()) " v" + v else "") + " — الحزمة الحالية " + a.packageName)
        try {
            GAlert(a).setTitle("⚠ في نسخة قديمة من التطبيق على الجهاز")
                .setMessage("النسخة القديمة (" + p + (if (v.isNotBlank()) " · v" + v else "") + ") حزمتها مختلفة عن الحزمة الحالية (" + a.packageName + ").\n\nعشان كده التحديث الجديد بيتثبّت كتطبيق تاني، والقديمة بتفضل على نسختها القديمة.\nامسح القديمة مرة واحدة، وبعد كده التحديثات هتمشي عادي.")
                .setPositiveButton("امسح القديمة") { _, _ -> uninstall(a, p) }
                .setNegativeButton("لاحقًا", null).show()
        } catch (e: Throwable) { LogStore.err("OldPkg:warn", e) }
        return true
    }

    fun uninstall(a: Activity, p: String) {
        try { a.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + p))) }
        catch (e: Throwable) { LogStore.err("OldPkg:del", e); Notice.show(a, "⚠ افتح إعدادات الجهاز ← التطبيقات وامسح «" + p + "»", 4200L) }
    }
}

/** (v1259) مركز التحديث الجديد: فحص الريليز عند كل فتح، تنزيل جوه البرنامج بشريط تقدّم وقابل للاستكمال، تثبيت مباشر لو الملف منزّل، وبادج أحمر. */
object Upd {
    private const val API = "https://api.github.com/repos/alisaeed9x/Joyboy/releases?per_page=15"

    class AppInfo(val name: String, val tag: String, val url: String, val size: Long, val notes: String, val page: String) {
        /** (v1704 — طلب علي) النسخة الصغيرة (معمارية الجهاز) بجانب الـuniversal: الشيت بيسأل أنهي تنزّل */
        @Volatile var altUrl: String = ""; @Volatile var altSize: Long = 0L
    }

    @Volatile var app: AppInfo? = null
    @Volatile var onChange: (() -> Unit)? = null
    @Volatile private var lastCheck = 0L
    @Volatile private var checking = false
    @Volatile private var promptedTag = ""
    @Volatile private var lastOk = false            // (v1572) آخر فحص نجح ولا لا — الكارت مايختفيش بسبب فحص فاشل
    @Volatile private var cacheLoaded = false
    @Volatile private var centerRefresh: (() -> Unit)? = null   // (v1572) مركز التحديث المفتوح بيتحدّث حي أول ما الفحص يخلص
    /** (v1572) آخر فحص نجح؟ (واجهة مركز التحديث بتفرّق بين «مفيش تحديث» و«الفحص فشل») */
    fun wasCheckOk(): Boolean = lastOk
    fun isChecking(): Boolean = checking || lastCheck == 0L
    fun installedName(c: Context): String = verName(c)
    /** الملف المنزّل الجاهز للتثبيت، أو null */
    fun readyApk(c: Context): File? { val ap = app ?: return null; return readyFile(c, ap) }
    /** (v2290) تنزيل من غير ما يفتح مركز التحميل: صفحة التحديث بتعرض التقدّم عندها */
    fun startQuiet(a: Activity) = latestThen(a) { ap ->
        snoozed = false
        viaBrowser(a, ap, ap.url, "", false)
    }

    /** (v2340) قبل أي تنزيل: فحص جديد، عشان مانزّلش نسخة اتعرضت من بدري وفيه أحدث منها. الفحص فشل ← المعروضة */
    private fun latestThen(a: Activity, then: (AppInfo) -> Unit) {
        if (app == null) return
        try { Notice.show(a, "بتأكد من أحدث نسخة…", 1500L) } catch (_: Throwable) {}
        Thread {
            try { refreshNow(a, true) } catch (e: Throwable) { LogStore.err("Upd:latest", e) }
            main().post {
                val ap = app ?: return@post
                if (!a.isFinishing && !a.isDestroyed) try { then(ap) } catch (e: Throwable) { LogStore.err("Upd:latestThen", e) }
            }
        }.apply { isDaemon = true }.start()
    }

    // (v1339) حجب بوب أب التحديث قدام تحذير الداتا: بنفتكر إيه اللي كان مفتوح (offer · install · download) ونقفله لما الحماية تشتغل، ونرجّعه بعد «إكمال بالداتا»
    @Volatile private var openKind = ""
    @Volatile private var guardKind = ""
    private var curDlg: Dialog? = null
    private var actRef: java.lang.ref.WeakReference<Activity>? = null
    @Volatile private var guardPaused = false

    val count: Int get() = (if (app != null) 1 else 0)

    // (v2289 — طلب علي) تحديث منزّل ومش متثبّت: نافذة ثابتة كل ما تخرج وتدخل، وتتقفل بـ«مش دلوقتي» بس
    @Volatile private var snoozed = false
    private var startedActs = 0
    private var installOn: java.lang.ref.WeakReference<Activity>? = null

    fun watchForeground(application: android.app.Application) {
        application.registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, b: android.os.Bundle?) {}
            override fun onActivityStarted(a: Activity) { startedActs++ }
            override fun onActivityStopped(a: Activity) {
                startedActs--
                if (startedActs <= 0) { startedActs = 0; if (!a.isChangingConfigurations) snoozed = false }   // خرج من البرنامج ← تظهر تاني
            }
            override fun onActivityResumed(a: Activity) {
                if (a is MainActivity || a is com.jhaiian.clint.browser.MainActivity) main().postDelayed({ remindInstall(a) }, 900L)
            }
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    private fun remindInstall(a: Activity) {
        try {
            if (snoozed || Startup.pending || a.isFinishing || a.isDestroyed || DeviceUi.isTv(a)) return
            if (MobileDataGuard.blocking(a)) return
            loadCache(a)
            val ap = app ?: return
            val f = readyFile(a, ap) ?: return
            installPrompt(a, ap, f)
        } catch (e: Throwable) { LogStore.err("Upd:remind", e) }
    }
    fun autoOn(): Boolean = Cfg.bool("upd_auto", false)

    private fun main() = Handler(Looper.getMainLooper())
    private fun changed() { main().post { try { onChange?.invoke() } catch (_: Throwable) {}; try { centerRefresh?.invoke() } catch (_: Throwable) {} } }

    /** (v1572) كارت التحديث ثابت: آخر نتيجة فحص ناجحة بتتحفظ وتترجع مع فتح البرنامج — الكارت كان بيختفي كل ما فحص يفشل (نت/حاجز GitHub) */
    private fun loadCache(c: Context) {
        if (cacheLoaded) return
        cacheLoaded = true
        if (app != null) return
        try {
            val s = Cfg.str("upd_cache", "")
            if (s.isEmpty()) return
            val j = JSONObject(s)
            val nm = j.optString("name"); val ver = verName(c)
            if (nm.isBlank() || ver.isBlank() || !UpdateSheet.isNewer(UpdateSheet.verParts(nm), UpdateSheet.verParts(ver))) { Cfg.put("upd_cache", ""); return }   // النسخة اتثبّتت خلاص: الكاش اتلغى
            app = AppInfo(nm, j.optString("tag"), j.optString("url"), j.optLong("size"), j.optString("notes"), j.optString("page")).also { it.altUrl = j.optString("alt_url"); it.altSize = j.optLong("alt_size") }
        } catch (_: Throwable) {}
    }
    private fun saveCache(c: Context) {
        try {
            val ap = app
            if (ap == null) { Cfg.put("upd_cache", ""); return }
            val j = JSONObject()
            j.put("name", ap.name); j.put("tag", ap.tag); j.put("url", ap.url); j.put("size", ap.size); j.put("notes", ap.notes); j.put("page", ap.page); j.put("alt_url", ap.altUrl); j.put("alt_size", ap.altSize)
            Cfg.put("upd_cache", j.toString())
        } catch (_: Throwable) {}
    }

    private fun instCode(c: Context): Long = try { val pi = c.packageManager.getPackageInfo(c.packageName, 0); if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong() } catch (_: Throwable) { 0L }

    @Suppress("DEPRECATION")
    private fun archCode(c: Context, f: File): Long? = try {
        val pi = c.packageManager.getPackageArchiveInfo(f.path, 0)
        if (pi == null || pi.packageName != c.packageName) null else if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    } catch (_: Throwable) { null }

    private fun dir(c: Context): File = File(c.cacheDir, "upd").apply { mkdirs() }
    private fun appFile(c: Context, ap: AppInfo, v: String = ""): File = File(dir(c), "app-" + ap.tag.filter { it.isLetterOrDigit() || it == '.' || it == '-' } + v + ".apk")
    /** أي نسخة (عامة أو صغيرة) منزّلة وصالحة */
    private fun readyFile(c: Context, ap: AppInfo): File? = listOf(appFile(c, ap), appFile(c, ap, "-s")).firstOrNull { appReady(c, it) }
    private fun appReady(c: Context, f: File): Boolean { val v = if (f.isFile) archCode(c, f) else null; return v != null && v > instCode(c) }
    private fun appVerify(c: Context, f: File): String? { val v = archCode(c, f); return if (v == null) "الملف مش APK صالح لـ Joyboy" else if (v <= instCode(c)) "اللي عندك أحدث أو نفس النسخة (كود المثبّت " + instCode(c) + " · المنزّل " + v + ")" else null }   // (v1595) الرسالة فيها الكودين عشان سبب الرفض يبان بدل «لم يتم التحديث» المبهمة (عطل علي ٤:٠١م)

    private fun verName(c: Context): String = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "" } catch (_: Throwable) { "" }


    /** (v2341) كل ملف تحديث مخزّن على الجهاز (جوه البرنامج أو في التنزيلات) بحجمه، ويتمسح لوحده */
    class Stored(val label: String, val bytes: Long, val delete: () -> Unit)

    fun stored(c: Context): List<Stored> {
        val out = ArrayList<Stored>()
        try {
            for (f in dir(c).listFiles() ?: emptyArray()) {
                if (!f.isFile || !f.name.startsWith("app-")) continue
                val v = c.packageManager.getPackageArchiveInfo(f.path, 0)?.versionName
                out.add(Stored(if (v != null) "v" + v.replace(".", "") else "ملف ناقص", f.length()) { f.delete() })
            }
            val dm = com.jhaiian.clint.downloads.ClintDownloadManager
            for (it in dm.downloadsFlow.value) {
                if (!it.filename.startsWith("JoyboyUpd-")) continue
                val size = it.file?.takeIf { f -> f.isFile }?.length() ?: it.bytesDownloaded
                out.add(Stored("v" + it.filename.removePrefix("JoyboyUpd-").removeSuffix(".apk").replace(".", "") + " (في التنزيلات)", size) { dm.remove(c.applicationContext, it.id, true) })
            }
        } catch (e: Throwable) { LogStore.err("Upd:stored", e) }
        return out
    }

    /** ملفات التحديث القديمة (اللي بقت هي المثبّتة أو أقدم) بتتمسح */
    private fun cleanOld(c: Context) {
        try {
            val inst = instCode(c)
            for (f in dir(c).listFiles() ?: emptyArray()) {
                if (!f.name.startsWith("app-")) continue
                if (f.name.endsWith(".part") || Regex("\\.(s\\d+)?p\\d$").containsMatchIn(f.name)) continue
                val v = archCode(c, f)
                if (v == null || v <= inst) { f.delete(); File(f.path + ".part").delete() }
            }
        } catch (_: Throwable) {}
    }

    private fun fetchAll(a: Context) {
        try {
            val j = Changelog.pickLatest(GhCi.releasesJson(15))
            val name = j.optString("name"); val tag = j.optString("tag_name")
            val pick = UpdateSheet.pickApkAsset(j.optJSONArray("assets"), DeviceUi.isTv(a))   // (v1302) · (v1477) التلفزيون: armeabi-v7a نسخة معمارية الجهاز بعد الـABI split
            val apk = pick.first; val size = pick.second
            val ver = verName(a)
            val remote = UpdateSheet.verParts(name)
            if (apk.isNotBlank() && remote.isNotEmpty() && ver.isNotBlank() && UpdateSheet.isNewer(remote, UpdateSheet.verParts(ver))) {
                val notes = UpdateSheet.cumulative(ver).ifBlank { UpdateSheet.clean(j.optString("body")) }.ifBlank { "مفيش ملاحظات للنسخة دي." }
                app = AppInfo(name, tag, apk, size, notes, j.optString("html_url", "https://github.com/alisaeed9x/Joyboy/releases/latest"))
            } else app = null
            lastOk = true
            saveCache(a)   // (v1572) فحص ناجح: حالة «فيه تحديث/مفيش» بتتثبّت — الكارت مايختفيش إلا لو السيرفر نفسه قال مفيش أحدث
        } catch (e: Throwable) { lastOk = false; LogStore.err("Upd:app", e) }   // (v1572) فشل الفحص: الكارت الحالي (أو الكاش) بيفضل زي ما هو
    }

    /** (v1357) فحص فوري متزامن من الريليزات (بيتنادى من خيط خلفي): بيوحّد زرار «فحص» في مركز التحديث مع بوب أب الفتح على نفس المصدر ونفس الحجم per-ABI (بطلب علي). (v1572) فحص فاشل بيتعاد بعد ١٥ ثانية مش ٦٠ — ده سبب اختفاء الكارت */
    fun refreshNow(c: Context, force: Boolean = false) {
        var w = 0
        while (checking && w < 40) { try { Thread.sleep(250L) } catch (_: InterruptedException) { break }; w++ }
        val ago = System.currentTimeMillis() - lastCheck
        // (v1594) force=ضغطة المستخدم على «فحص» — تعدّي الخنق؛ بدونها الزرار بيبان ميت بعد أي فحص تلقائي قريب (علي ٣:٥٠م: «مبيعملش حاجة خالص»)
        if (!checking && (force || ago >= 60_000L || (!lastOk && ago >= 15_000L))) { lastCheck = System.currentTimeMillis(); try { cleanOld(c); fetchAll(c) } catch (e: Throwable) { LogStore.err("Upd:refresh", e) } }
        changed()
    }

    /** بيتنادى من Main.onResume: فحص عند كل فتح (مع فاصل 5 دقايق) وبعدها يقرر يسأل/ينزّل */
    fun onOpen(a: Activity, force: Boolean = false) {
        actRef = java.lang.ref.WeakReference(a)
        loadCache(a); changed()   // (v1572) البادج والكارت بيظهروا فورًا من الكاش قبل ما الفحص يخلص
        MobileDataGuard.onTrip = { main().post { try { guardKind = openKind; curDlg?.dismiss() } catch (_: Throwable) {} } }   // (v1339) التحذير يفضل في الوش لوحده
        MobileDataGuard.onAllow = { main().post { try { val k = guardKind; guardKind = ""; val x = actRef?.get(); if (x != null && !x.isFinishing && !x.isDestroyed) { promptedTag = ""; if (k == "download") startApp(x) else decide(x) } } catch (_: Throwable) {} } }   // (v1339) البوب أب يكمّل عادي
        val now = System.currentTimeMillis()
        if (checking || (!force && now - lastCheck < 300_000L)) return
        checking = true; lastCheck = now
        Thread {
            try { cleanOld(a); fetchAll(a) } catch (e: Throwable) { LogStore.err("Upd:check", e) }
            checking = false
            changed()
            main().post { try { decide(a) } catch (e: Throwable) { LogStore.err("Upd:decide", e) } }
        }.apply { isDaemon = true; start() }
    }

    private fun decide(a: Activity) {
        val ap = app ?: return
        if (MobileDataGuard.blocking(a)) return   // (v1339) تحذير الداتا في الوش: البوب أب يستنى «إكمال بالداتا»
        if (a.isFinishing || a.isDestroyed) return
        val f = readyFile(a, ap) ?: appFile(a, ap)
        // (v2012 — عطل علي: التحميل بيوصل ١٠٠٪ ومفيش سؤال تثبيت) الملف الجاهز بيتسأل عليه **قبل** فحص promptedTag.
        // السبب: promptedTag بيتحط لحظة ما التنزيل يبدأ، والتنزيل بيخلص والتطبيق في الخلفية فالإشعار بيضيع
        // (ClintHost.currentActivity = null في Upd.onBrowserDownloadDone)، وبعدها كل رجوع للتطبيق كان بيتجاهل الملف الجاهز للأبد.
        if (!DeviceUi.isTv(a) && appReady(a, f)) {
            if (openKind == "install" && curDlg?.isShowing == true) return
            promptedTag = ap.tag; installPrompt(a, ap, f); return
        }
        if (promptedTag == ap.tag) return
        if (DeviceUi.isTv(a)) { promptedTag = ap.tag; tvAsk(a, ap); return }   // (v1477) التلفزيون بيسأل بنفسه: نعم / لاحقًا، وبيختفي بعد ٧ ثواني
        if (Cfg.str("upd_skip") == ap.tag) return
        promptedTag = ap.tag
        if (autoOn()) startApp(a) else UpdPage.show(a, true)   // (v1357) إعداد «واي فاي بس» اتحذف مع المسار القديم — التنزيل التلقائي اختيارك من المفتاح الجديد (بطلب علي)
    }

    /** (v1477) سؤال التحديث على التلفزيون: «نعم» ينزّل ويثبّت لوحده، «لاحقًا» أو مرور ٧ ثواني من غير اختيار يقفل النافذة. ما اتجرّبش على جهاز */
    private fun tvAsk(a: Activity, ap: AppInfo) {
        try {
            val d = GAlert(a).setTitle("⬆ تحديث").setMessage("في تحديث على السيرفر، هل تريد التحديث؟")
                .setNegativeButton("لاحقًا", null)
                .setPositiveButton("نعم") { _, _ -> startApp(a) }.show()
            curDlg = d; openKind = "offer"
            try { d.setOnDismissListener { if (curDlg === d) { curDlg = null; openKind = "" } } } catch (_: Throwable) {}
            main().postDelayed({ try { if (!a.isFinishing && !a.isDestroyed) d.dismiss() } catch (_: Throwable) {} }, 7000L)
        } catch (e: Throwable) { LogStore.err("Upd:tvAsk", e) }
    }

    /** (v1327) نسخة من الـAPK الجاهز بتتحفظ في التنزيلات العامة (Download/Joyboy) عشان تلاقيها من أي مدير ملفات (بطلب علي) */
    private fun copyToDownloads(c: Context, src: File, name: String): String {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val cv = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Joyboy")
                }
                val uri = c.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return ""
                c.contentResolver.openOutputStream(uri)?.use { o -> src.inputStream().use { it.copyTo(o) } } ?: return ""
                return "Download/Joyboy/" + name
            }
            val dd = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Joyboy")
            dd.mkdirs()
            src.copyTo(File(dd, name), true)
            return "Download/Joyboy/" + name
        } catch (e: Throwable) { LogStore.err("Upd:toDownloads", e); return "" }
    }

    private fun installPrompt(a: Activity, ap: AppInfo, f: File) {
        try {
            if (snoozed) return
            if (openKind == "install" && curDlg?.isShowing == true && installOn?.get() === a) return
            installOn = java.lang.ref.WeakReference(a)
            // (v1327) حفظ نسخة في التنزيلات في الخلفية (مرة واحدة لكل نسخة)
            val saveKey = "upd_saved_" + ap.tag
            if (Cfg.str(saveKey, "") != "1") {
                Thread {
                    val pth = copyToDownloads(a.applicationContext, f, "Joyboy-" + verFile(ap) + ".apk")
                    if (pth.isNotEmpty()) { Cfg.put(saveKey, "1"); a.runOnUiThread { try { Notice.show(a, "📁 نسخة من التحديث في: " + pth, 3200L) } catch (_: Throwable) {} } }
                }.also { it.isDaemon = true }.start()
            }
            val th = Themes.current(); val ui = Ui(a, th)
            val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6)) }
            col.addView(TvUpdate.flowView(a, "v" + verName(a), shortVer(ap.name)))
            col.addView(ui.text("التحديث منزّل وجاهز. لازم تثبّته.", 13f, th.muted))
            val d = GAlert(a).setTitle("⬆ ثبّت التحديث").setView(col).setCancelable(false)
                .setNegativeButton("مش دلوقتي") { _, _ -> snoozed = true }
                .setPositiveButton("تثبيت") { _, _ -> TvUpdate.install(a, f) }.show()
            curDlg = d; openKind = "install"   // (v1339)
            try { d.setOnDismissListener { if (curDlg === d) { curDlg = null; openKind = "" } } } catch (_: Throwable) {}
        } catch (e: Throwable) { LogStore.err("Upd:installPrompt", e) }
    }

    /** زرار «تحديث»: لو الملف منزّل بيثبّت على طول، غير كده بينزّل بشريط التقدّم وبعدها يسأل «تثبيت؟» */
    fun startApp(a: Activity) = latestThen(a) { ap ->
        snoozed = false
        val rf = readyFile(a, ap)
        if (rf != null) { TvUpdate.install(a, rf); return@latestThen }
        // (v2005 — قرار علي) نسخة universal واحدة بس: مفيش سؤال «اختار النسخة»
        startVariant(a, ap, ap.url, ap.size, "")
    }

    private fun startVariant(a: Activity, ap: AppInfo, url: String, size: Long, v: String) {
        if (!DeviceUi.isTv(a)) { viaBrowser(a, ap, url, v); return }   // (v1946) الموبايل: التحديث بيتنزّل من مركز تحميل المتصفح (الباتشة بتاعته) مش من محرك تاني
        val f = appFile(a, ap, v)
        downloadUi(a, "app-" + ap.tag, url, f, size, "⬇ تحديث Joyboy", "v" + verName(a), shortVer(ap.name), { appVerify(a, it) }) { file -> if (DeviceUi.isTv(a)) TvUpdate.install(a, file) else installPrompt(a, ap, file) }
    }


    // ───────── (v1946) تحديث البرنامج عبر مدير تحميل المتصفح ─────────
    private fun verFile(ap: AppInfo): String = shortVer(ap.name).filter { it.isLetterOrDigit() || it == '.' || it == '-' }   // (v2109) اسم الملف برقم النسخة مش رقم البيلد
    private fun apkName(ap: AppInfo, v: String): String = "JoyboyUpd-" + verFile(ap) + v + ".apk"

    /** بيضيف التحديث في «التنزيلات» بتاعة المتصفح (أو يكمّل المتوقف). لو بيتنزّل أصلًا مابيبدأش تاني — مفيش تنزيلين على بعض */
    private fun viaBrowser(a: Activity, ap: AppInfo, url: String, v: String, openList: Boolean = true) {
        val ctx = a.applicationContext
        try {
            val dm = com.jhaiian.clint.downloads.ClintDownloadManager
            val ex = dm.downloadsFlow.value.firstOrNull { it.url == url && it.status in com.jhaiian.clint.downloads.DownloadStatus.NOT_FINISHED }
            if (ex != null) {
                if (ex.status == com.jhaiian.clint.downloads.DownloadStatus.PAUSED) dm.resume(ctx, ex.id)
            } else dm.enqueue(ctx, url, apkName(ap, v), "Joyboy", pageUrl = ap.page)
        } catch (e: Throwable) { LogStore.err("Upd:viaBrowser", e); try { Notice.show(a, "⚠ مقدرتش أضيف التحديث للتنزيلات", 2600L) } catch (_: Throwable) {}; return }
        if (openList) try { ((a as? MainActivity)?.openDownloadsPage() ?: a.startActivity(android.content.Intent(a, com.jhaiian.clint.downloads.DownloadsActivity::class.java))) } catch (e: Throwable) { LogStore.err("Upd:openDl", e) }
    }

    /** بيتنده من مدير تحميل المتصفح لما أي تنزيل يخلص: لو ده ملف التحديث بننسخه مكان الملف الجاهز ونسأل «تثبيت؟» */
    fun onBrowserDownloadDone(c: Context, name: String, file: File?, uri: String?, url: String) {
        val m = Regex("^JoyboyUpd-(.+?)(-s)?(?: \\(\\d+\\))?\\.apk$").find(name) ?: return
        val cur = app
        if (cur != null && UpdateSheet.isNewer(UpdateSheet.verParts(cur.name), UpdateSheet.verParts(m.groupValues[1]))) {   // (v2340) تنزيل نسخة أقدم من المعروضة: مايتحطّش مكان الجديدة
            main().post { try { com.jhaiian.clint.app.ClintHost.currentActivity?.let { Notice.show(it, "اللي نزل نسخة أقدم — فيه أحدث في مركز التحديث", 3200L) } } catch (_: Throwable) {} }
            return
        }
        val seg = if (cur != null && m.groupValues[1] == verFile(cur)) cur.tag.filter { it.isLetterOrDigit() || it == '.' || it == '-' } else m.groupValues[1]   // (v2109) رقم النسخة في الاسم ← رجوع لتاج الملف الجاهز
        val dest = File(dir(c), "app-" + seg + m.groupValues[2] + ".apk")
        Thread {
            try {
                val ins = if (file != null && file.isFile) file.inputStream() else if (uri != null) c.contentResolver.openInputStream(android.net.Uri.parse(uri)) else null
                if (ins == null) return@Thread
                ins.use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
                val bad = appVerify(c, dest)
                if (bad != null) { dest.delete(); main().post { try { com.jhaiian.clint.app.ClintHost.currentActivity?.let { Notice.show(it, "⚠ " + bad, 3200L) } } catch (_: Throwable) {} }; return@Thread }
                main().post {
                    try {
                        val a = com.jhaiian.clint.app.ClintHost.currentActivity ?: return@post
                        if (a.isFinishing || a.isDestroyed) return@post
                        val ap = app
                        if (ap != null) installPrompt(a, ap, dest)
                        else GAlert(a).setTitle("⬆ التحديث نزل — تثبيت؟").setNegativeButton("لاحقًا", null).setPositiveButton("تثبيت") { _, _ -> TvUpdate.install(a, dest) }.show()
                    } catch (e: Throwable) { LogStore.err("Upd:browserDone", e) }
                }
            } catch (e: Throwable) { LogStore.err("Upd:browserDoneCopy", e) }
        }.apply { isDaemon = true; start() }
    }

    // ───────── التنزيل القابل للاستكمال ─────────
    class Job(val url: String, val dest: File, val verify: (File) -> String?) {
        @Volatile var done = 0L; @Volatile var total = 0L; @Volatile var err: String? = null
        @Volatile var running = false; @Volatile var finished = false; @Volatile var stop = false
        @Volatile var startMs = 0L; @Volatile var startBytes = 0L
        @Volatile var onDone: ((File) -> Unit)? = null
        /** (v1852) مرحلة التنزيل: dl بينزّل · join بيتجمّع · verify بيتحقق — عشان الشريط مايقفش على ١٠٠٪ وهو لسه شغال */
        @Volatile var phase = "dl"
        fun part(): File = File(dest.path + ".part")
    }
    private val jobs = java.util.concurrent.ConcurrentHashMap<String, Job>()

    /** (v1702 — شكوى علي من بطء ١٢٦ KB/s) ٨ اتصالات بدل ٤: CDN بتاع GitHub بيحدّد سرعة كل اتصال لوحده فالتوزيع على أكتر بيضاعف السرعة. أسماء الأجزاء بتحمل العدد فمفيش تلخبط مع أجزاء قديمة */
    private const val SEGS = 8
    /** (v1852) قطع صغيرة ٢ ميجا بدل ٨ أجزاء كبيرة: الاتصال البطيء بيأخّر قطعة صغيرة واحدة بس، مش تمن الملف */
    private const val CHUNK = 2L * 1048576L
    private fun chunkFile(dest: File, i: Int): File = File(dest.path + ".c" + CHUNK + "p" + i)
    /** بتمسح بس القطع اللي مش من نفس مقاس القطعة الحالي (والأجزاء القديمة) — القطع الصالحة بتفضل للاستكمال */
    private fun purgeChunks(dest: File) {
        val keep = dest.name + ".c" + CHUNK + "p"
        try { dest.parentFile?.listFiles()?.forEach { f -> if (f.name.startsWith(dest.name + ".s") || (f.name.startsWith(dest.name + ".c") && !f.name.startsWith(keep))) f.delete() } } catch (_: Throwable) {}
    }
    /** «تنزيل من الأول»: بتمسح كل حاجة */
    private fun wipeChunks(dest: File) { try { dest.parentFile?.listFiles()?.forEach { f -> if (f.name.startsWith(dest.name + ".c") || f.name.startsWith(dest.name + ".s")) f.delete() } } catch (_: Throwable) {} }
    /** (v1852) اللي اتنزّل فعلاً: الأجزاء القديمة أو القطع الجديدة — عشان «استكمال» يفضل شغال بعد أي قطع */
    private fun partialBytes(j: Job): Long {
        var s = 0L
        try { val p = j.part(); if (p.isFile) s += p.length() } catch (_: Throwable) {}
        try { j.dest.parentFile?.listFiles()?.forEach { f -> if (f.name.startsWith(j.dest.name + ".c")) s += f.length() } } catch (_: Throwable) {}
        return s
    }

    /** (v1268) تنزيل بـRange على أجزاء بتتكمّل لوحدها، ثم بتتجمّع. false = السيرفر مش بيدعم Range فنكمّل بالطريقة العادية */
    private fun pullParallel(j: Job): Boolean {
        val probe = URL(j.url).openConnection() as HttpURLConnection
        var total = -1L
        try {
            probe.connectTimeout = 15000; probe.readTimeout = 30000; probe.instanceFollowRedirects = true
            probe.setRequestProperty("User-Agent", "Joyboy"); probe.setRequestProperty("Range", "bytes=0-0")
            if (probe.responseCode == 206) total = probe.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: -1L
        } finally { try { probe.disconnect() } catch (_: Throwable) {} }
        if (total < 2L * 1048576L) return false
        j.total = total
        j.phase = "dl"
        val n = ((total + CHUNK - 1) / CHUNK).toInt()
        val files = (0 until n).map { chunkFile(j.dest, it) }
        j.dest.parentFile?.mkdirs()
        purgeChunks(j.dest)   // (v1852) قطع بقد تاني أو أجزاء النسخة القديمة مش بتستخدم تاني
        fun len(i: Int): Long = minOf(CHUNK, total - i * CHUNK)
        var have0 = 0L
        for (i in 0 until n) { val f = files[i]; if (f.isFile && f.length() > len(i)) f.delete(); if (f.isFile) have0 += f.length() }
        j.done = have0; j.startBytes = have0; j.startMs = System.currentTimeMillis()
        // (v1852) طابور مشترك: ٨ عمال بيسحبوا قطعة ورا قطعة من نفس الطابور — مفيش عامل مربوط بمنطقة واحدة بطيئة
        val queue = java.util.concurrent.ConcurrentLinkedQueue<Int>()
        for (i in 0 until n) if (!(files[i].isFile && files[i].length() >= len(i))) queue.add(i)
        val errs = java.util.concurrent.CopyOnWriteArrayList<Throwable>()
        val tries = java.util.concurrent.ConcurrentHashMap<Int, java.util.concurrent.atomic.AtomicInteger>()   // (v1852) قطعة فشلت مرة بتترجع للطابور تاني
        val ths = (0 until SEGS).map { _ ->
            Thread {
                while (true) {
                    if (j.stop) return@Thread
                    val i = queue.poll() ?: return@Thread
                    val f = files[i]; var have = if (f.isFile) f.length() else 0L
                    if (have >= len(i)) continue   // القطعة دي خلصت قبل كده
                    try {
                        val c = URL(j.url).openConnection() as HttpURLConnection
                        try {
                            c.connectTimeout = 15000; c.readTimeout = 30000; c.instanceFollowRedirects = true
                            c.setRequestProperty("User-Agent", "Joyboy")
                            val st = i * CHUNK + have; val en = i * CHUNK + len(i) - 1
                            c.setRequestProperty("Range", "bytes=$st-$en")
                            if (c.responseCode != 206) throw IOException("التنزيل فشل (HTTP " + c.responseCode + ")")
                            c.inputStream.use { ins ->
                                FileOutputStream(f, true).use { out ->
                                    val b = ByteArray(131072)
                                    while (have < len(i)) {
                                        if (j.stop) return@Thread
                                        val k = ins.read(b)
                                        if (k < 0) break
                                        out.write(b, 0, k); have += k
                                        synchronized(j) { j.done += k }
                                    }
                                }
                            }
                        } finally { try { c.disconnect() } catch (_: Throwable) {} }
                        if (f.length() < len(i)) throw IOException("قطعة ناقصة")
                    } catch (e: Throwable) {
                        // (v1852) القطعة الفاشلة بترجع للطابور مرتين قبل ما نستسلم — عامل تاني بيسحبها على اتصال جديد
                        val n2 = tries.getOrPut(i) { java.util.concurrent.atomic.AtomicInteger() }.incrementAndGet()
                        if (n2 <= 2 && !j.stop) queue.add(i) else errs.add(e)
                    }
                }
            }.apply { isDaemon = true; start() }
        }
        for (t0 in ths) t0.join()
        if (j.stop) throw IOException("⏸ التنزيل واقف (الجزء المنزّل محفوظ)")
        if (errs.isNotEmpty()) throw IOException(errs[0].message ?: "التنزيل فشل")
        for (i in 0 until n) if (!files[i].isFile || files[i].length() != len(i)) throw IOException("التنزيل اتقطع (الجزء المنزّل محفوظ)")
        // (v1852) التجميع والتحقق بقوا مرحلتين ظاهرتين بدل ما الشريط يقف على ١٠٠٪ من غير سبب
        j.phase = "join"
        val part = j.part()
        FileOutputStream(part, false).use { out ->
            val b = ByteArray(262144)
            for (f in files) f.inputStream().use { ins -> while (true) { val k = ins.read(b); if (k < 0) break; out.write(b, 0, k) } }
        }
        for (f in files) f.delete()
        // (v1595) نفس إصلاح المسار التسلسلي: تحقق بعد التسمية لـ.apk ومن غير مسح عند الفشل
        if (j.dest.exists()) j.dest.delete()
        if (!part.renameTo(j.dest)) throw IOException("مقدرتش أحفظ الملف")
        j.phase = "verify"
        val bad = j.verify(j.dest)
        if (bad != null) throw IOException(bad + " — الملف محفوظ، دوس «استكمال» أو «تنزيل من الأول»")
        j.phase = "dl"
        return true
    }

    private fun pull(j: Job) {
        val part = j.part(); part.parentFile?.mkdirs()
        var have = if (part.isFile) part.length() else 0L
        if (have == 0L) { try { if (pullParallel(j)) return } catch (e: IOException) { throw e } catch (_: Throwable) {} }
        val con = URL(j.url).openConnection() as HttpURLConnection
        con.connectTimeout = 15000; con.readTimeout = 30000; con.instanceFollowRedirects = true
        con.setRequestProperty("User-Agent", "Joyboy")
        if (have > 0L) con.setRequestProperty("Range", "bytes=$have-")
        try {
            val code = con.responseCode
            var append = false
            if (code == 206) {
                append = true
                j.total = con.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: (have + (con.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L))
            } else if (code == 200) {
                have = 0L
                val cl = (con.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L)
                if (cl > 0L) j.total = cl
            } else if (code == 416) {
                part.delete()
                throw IOException("الجزء المنزّل قبل كده مش صالح، دوس «تنزيل من الأول»")
            } else throw IOException("التنزيل فشل (HTTP $code)")
            j.done = have; j.startBytes = have; j.startMs = System.currentTimeMillis()
            con.inputStream.use { ins ->
                FileOutputStream(part, append).use { out ->
                    val b = ByteArray(65536)
                    while (true) {
                        if (j.stop) break
                        val n = ins.read(b)
                        if (n < 0) break
                        out.write(b, 0, n); j.done += n
                    }
                }
            }
        } finally { try { con.disconnect() } catch (_: Throwable) {} }
        if (j.stop) throw IOException("⏸ التنزيل واقف (الجزء المنزّل محفوظ)")
        if (j.total > 0L && part.length() != j.total) throw IOException("التنزيل اتقطع عند " + mb(part.length()) + " من " + mb(j.total) + " (الجزء المنزّل محفوظ — دوس «استكمال» يكمّل)")
        // (v1595) التحقق بقى بعد تسمية الملف .apk مش .part: أجهزة/رومات بترفض تقرأ الملف من غير امتداد .apk ← archCode بيرجّع null ← «مش APK صالح» زائف + مسح + إعادة من الصفر في حلقة (عطل علي ٤:٠١م على المحدّث القديم). والملف مابيتمسحش عند فشل التحقق — الرسالة بتشرح والقرار للمستخدم
        if (j.dest.exists()) j.dest.delete()
        if (!part.renameTo(j.dest)) throw IOException("مقدرتش أحفظ الملف")
        j.phase = "verify"   // (v1852)
        val bad = j.verify(j.dest)
        if (bad != null) throw IOException(bad + " — الملف محفوظ، دوس «استكمال» أو «تنزيل من الأول»")
        j.phase = "dl"
    }

    @Volatile var lastResult: String? = null
    internal fun svcState(): LongArray? {
        val r = jobs.values.filter { it.running }
        if (r.isEmpty()) return null
        return longArrayOf(r.sumOf { it.done }, r.sumOf { it.total })
    }
    /** (v1852) مرحلة التنزيل الشغّال دلوقتي — الإشعار بيقول «بيتجمّع/بيتحقق» بدل ما يفضل على ١٠٠٪ */
    internal fun svcPhase(): String? = try { jobs.values.firstOrNull { it.running }?.phase } catch (_: Throwable) { null }
    private var appCtx: Context? = null

    /** (v1339) حماية الداتا: بتوقّف تنزيل التحديث وهي شغّالة، وبعد «إكمال بالداتا» بيكمّل من نفس النقطة (الجزء المنزّل محفوظ) */
    fun pauseForGuard() { try { val ap = app; val j = if (ap != null) jobs["app-" + ap.tag] else null; if (j != null && j.running) { guardPaused = true; j.stop = true } } catch (_: Throwable) {} }
    fun resumeForGuard() { try { if (guardPaused) { guardPaused = false; val ap = app; val j = if (ap != null) jobs["app-" + ap.tag] else null; if (j != null && !j.running && !j.finished) startJob(j) } } catch (_: Throwable) {} }

    private fun startJob(j: Job) {
        if (j.running) return
        j.running = true; j.stop = false; j.err = null; j.finished = false; lastResult = null
        try { appCtx?.let { UpdDlService.start(it) } } catch (_: Throwable) {}
        Thread {
            try {
                pull(j)
                j.finished = true
            } catch (e: Throwable) { j.err = e.message ?: e.javaClass.simpleName }
            lastResult = if (j.finished) "ok" else if (j.stop) "stop" else (j.err ?: "فشل")
            j.running = false
            if (j.finished) main().post { try { j.onDone?.invoke(j.dest) } catch (x: Throwable) { LogStore.err("Upd:onDone", x) } }
        }.apply { isDaemon = true; start() }
    }

    fun shortVer(n: String): String = Regex("\\d+(?:\\.\\d+)+").find(n)?.value?.let { "v" + it } ?: n
    fun mb(n: Long): String = if (n >= 1048576L) String.format(java.util.Locale.US, "%.1f MB", n / 1048576.0) else (n / 1024L).toString() + " KB"
    private fun clock(s: Long): String = String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)

    fun downloadUi(a: Activity, key: String, url: String, dest: File, totalHint: Long, title: String, curName: String, newName: String, verify: (File) -> String?, onDone: (File) -> Unit) {
        appCtx = a.applicationContext
        val j = jobs.getOrPut(key) { Job(url, dest, verify) }
        j.onDone = onDone
        if (j.total <= 0L) j.total = totalHint
        if (j.finished && dest.isFile) { onDone(dest); return }
        val th = Themes.current(); val ui = Ui(a, th); val hh = main()
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(4)) }
        col.addView(TvUpdate.flowView(a, curName, newName))
        val st = ui.text("", 15f, th.text, true)
        val bar = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            try { progressTintList = android.content.res.ColorStateList.valueOf(th.primary) } catch (_: Throwable) {}
        }
        val info = ui.text("", 12.5f, th.muted)
        val btns = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        col.addView(st, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        col.addView(bar, LinearLayout.LayoutParams(-1, ui.dp(12)).apply { topMargin = ui.dp(8) })
        col.addView(info, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        col.addView(btns, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        var shown = true
        var lastMode = ""
        var installShown = false
        lateinit var dlg: Dialog
        fun paint() {
            val mode = if (j.finished) "done" else if (j.running) "run" else if (j.err != null) "err" else "idle"
            if (mode != lastMode) {
                lastMode = mode; btns.removeAllViews()
                if (mode == "run") btns.addView(ui.button("⏸ إيقاف (الجزء المنزّل يتحفظ)") { j.stop = true })
                if (mode == "err" || mode == "idle") {
                    if (partialBytes(j) > 0L) btns.addView(ui.button("▶ استكمال", true) { startJob(j) })   // (v1852) القطع المحفوظة بتحسب كمان
                    else btns.addView(ui.button("⬇ ابدأ التنزيل", true) { startJob(j) })
                    btns.addView(ui.button("🔄 تنزيل من الأول") { j.part().delete(); wipeChunks(j.dest); j.done = 0L; j.phase = "dl"; startJob(j) })
                }
                if (mode != "done") btns.addView(ui.button("🌐 تنزيل خارجي (متصفح / مدير تحميل / نسخ الرابط)") {
                    try {
                        val si = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, j.url); putExtra(android.content.Intent.EXTRA_SUBJECT, "Joyboy") }
                        a.startActivity(android.content.Intent.createChooser(si, "افتح / نزّل الرابط بـ…"))
                    } catch (e: Throwable) { LogStore.err("Upd:share", e) }
                })
            }
            val total = j.total; val done = j.done
            if (mode == "done") {   // (v1852) «بيتركّب» قبل ما نافذة التثبيت تظهر
                if (!installShown) { installShown = true; st.text = "📦 بيتركّب…"; bar.isIndeterminate = true; info.text = "نافذة التثبيت هتظهر دلوقتي"; hh.postDelayed({ try { dlg.dismiss() } catch (_: Throwable) {} }, 600L) }
                return
            }
            if (mode == "run" && j.phase == "join") {   // (v1852) بيتجمّع: الشريط مش بيفضل واقف على ١٠٠٪ والكلام بيقول السبب
                st.text = "🧩 بيتجمّع…"; bar.isIndeterminate = true; info.text = "بنجمع الأجزاء في ملف واحد"
            } else if (mode == "run" && j.phase == "verify") {
                st.text = "🔍 بيتحقق من الملف…"; bar.isIndeterminate = true; info.text = "بنتأكد إن الملف سليم قبل التثبيت"
            } else if (mode == "run") {
                val pct = if (total > 0L) (done * 100 / total).toInt() else 0
                st.text = "⬇ بينزّل… " + (if (total > 0L) "$pct%" else "")
                bar.isIndeterminate = total <= 0L; bar.progress = if (total > 0L) (done * 1000 / total).toInt() else 0
                val el = (System.currentTimeMillis() - j.startMs).coerceAtLeast(1L)
                val sp = (done - j.startBytes) * 1000L / el
                val left = if (sp > 0L && total > done) (total - done) / sp else -1L
                fun seg(l: String, v: String) = "\u200F" + l + ": \u2066" + v + "\u2069"
                val parts = ArrayList<String>()
                parts.add(seg("الحجم", if (total > 0L) mb(done) + " / " + mb(total) else mb(done)))
                if (sp > 0L) parts.add(seg("السرعة", mb(sp) + "/ث"))
                if (left >= 0L) parts.add(seg("المتبقي", clock(left)))
                info.text = parts.joinToString("  \u200F-  ")
            } else {
                val have = partialBytes(j)   // (v1852) القطع المحفوظة بتحسب مع الجزء القديم
                st.text = j.err ?: "جاهز للتنزيل"
                bar.isIndeterminate = false; bar.progress = if (total > 0L) (have * 1000 / total).toInt() else 0
                info.text = if (have > 0L) "منزّل: \u2066" + mb(have) + (if (total > 0L) " / " + mb(total) else "") + "\u2069 - هيكمّل من نفس النقطة" else "مفيش جزء منزّل، هيبدأ من الأول"
            }
        }
        val tick = object : Runnable { override fun run() { if (!shown) return; try { paint() } catch (_: Throwable) {}; hh.postDelayed(this, 400L) } }
        dlg = GAlert(a).setTitle(title).setView(col).setCancelable(false)
            .setNegativeButton("إخفاء") { _, _ -> shown = false }.show()
        curDlg = dlg; openKind = "download"   // (v1339)
        try { dlg.setOnDismissListener { shown = false; if (curDlg === dlg) { curDlg = null; openKind = "" } } } catch (_: Throwable) {}
        if (!j.running) startJob(j)
        paint(); hh.postDelayed(tick, 400L)
    }

    /** كتلة مركز التحديث (بتتحط في الشكلين): مفتاح «تحديث تلقائي» + حالة التحديث + زرار تحديث البرنامج */
    fun centerViews(a: Activity, ui: Ui, th: Theme): View {
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        if (DeviceUi.isTv(a)) return col
        col.addView(ui.text("📜 سجل التغييرات", 12.5f, if (th.isLight) android.graphics.Color.WHITE else android.graphics.Color.BLACK, true).apply {
            background = ui.box(th.primary, th.primary, 14); setPadding(ui.dp(12), ui.dp(5), ui.dp(12), ui.dp(5)); gravity = android.view.Gravity.CENTER
            setOnClickListener { try { Changelog.show(a) } catch (e: Throwable) { LogStore.err("Upd:chlog", e) } }
        }, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = ui.dp(6) })
        col.addView(ui.switchRow("🔄 تحديث تلقائي (ينزّل لوحده ويسأل تثبّت؟)", autoOn()) { v -> Cfg.put("upd_auto", if (v) "1" else "0") })
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        col.addView(box)
        fun render() {
            box.removeAllViews()
            val ap = app
            if (ap != null) {
                val ready = readyFile(a, ap) != null
                box.addView(ui.button((if (ready) "✅ تثبيت التحديث (منزّل): " else "⬆ تحديث Joyboy: ") + shortVer(ap.name) + (if (!ready && ap.size > 0) "  (" + mb(ap.size) + ")" else ""), true) { startApp(a) })
                return
            }
            when {
                checking || lastCheck == 0L -> box.addView(ui.text("⏳ بيفحص…", 13f, th.muted).apply { setPadding(0, ui.dp(4), 0, ui.dp(4)) })
                !lastOk -> box.addView(ui.text("⚠ تعذّر فحص التحديث (مشكلة نت أو GitHub) — دوس هنا للمحاولة تاني", 13f, th.muted).apply {
                    setPadding(0, ui.dp(4), 0, ui.dp(4))
                    setOnClickListener { Thread { try { refreshNow(a) } catch (_: Throwable) {} }.apply { isDaemon = true; start() } }
                })   // (v1572) فشل الفحص بيظهر صراحة بدل «مفيش تحديثات» الغلط
                else -> box.addView(ui.text("✅ مفيش تحديثات جديدة", 13f, th.muted).apply { setPadding(0, ui.dp(4), 0, ui.dp(4)) })
            }
        }
        loadCache(a)   // (v1572) الكارت من الكاش فورًا لو الفحص لسه
        render()
        val refresher: () -> Unit = { render() }
        centerRefresh = refresher   // (v1572) الكارت يظهر/يتحدّث حي أول ما الفحص الجاري يخلص (كان بيفضل «بيفحص…» أو فاضي)
        col.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { if (centerRefresh === refresher) centerRefresh = null }
        })
        Thread { try { refreshNow(a) } catch (_: Throwable) {} }.apply { isDaemon = true; start() }   // (v1572) فحص حي عند فتح المركز (يعيد الفاشل بعد ١٥ث)
        return col
    }
}
