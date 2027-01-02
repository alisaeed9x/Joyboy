package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.util.WeakHashMap

/**
 * (v878) الـApplication بتاع Joyboy — عادي من غير Hilt. (v869-v877 كان بيمتد من PlayTubeBaseApp؛ اتشال مع PlayTube.)
 * (v920) MeeTube هو البرنامج الأساسي: بيتشغّل هنا فورًا في onCreate (قبل كده كان Lazy أول ما تفتحه من بوابة يوتيوب)
 * عشان شاشة الدخول (لانشر) هي SplashActivity بتاعته فلازم يكون جاهز قبل أي شاشة.
 */
class JoyApp : Application() {
    private fun isMainProc(): Boolean = try {
        val n = if (android.os.Build.VERSION.SDK_INT >= 28) Application.getProcessName() else java.io.File("/proc/self/cmdline").readText().trim('\u0000', ' ')
        n == null || n == packageName
    } catch (_: Throwable) { true }
    companion object { @Volatile var inst: Application? = null }   // (v2067) Context للتطبيق للمحركات اللي مالهاش Activity (تعرّف النظام)
    override fun onCreate() {
        super.onCreate()
        inst = this
        try { if (isMainProc()) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ try { Cfg.init(this); TvNotif.show(this) } catch (_: Throwable) {} }, 2500L) } catch (_: Throwable) {}   // (v2346) زرار التلفزيون في الإشعارات
        try { if (isMainProc()) JoyFx.install(this) } catch (_: Throwable) {}   // (v2311) الحركات العامة
        try { if (isMainProc()) Upd.watchForeground(this) } catch (_: Throwable) {}   // (v2289) تذكير تثبيت التحديث
        try { NvLiteBridge.install() } catch (_: Throwable) {}   // (v2129) جسر مشغّل Lite
        try { if (isMainProc()) PanicVault.applyPending(this) } catch (_: Throwable) {}   // (v2121) 🔐 استرجاع الجلسة المعلّق: لازم قبل أي حاجة تفتح الملفات أو الداتابيز
        // (v2078 — طلب علي) شريط العنوان تحت (فوق شريطي الأدوات) كافتراضي — مرة واحدة بس؛ لو غيّرته بعدها من الإعدادات بيفضل زي ما اخترت
        try {
            val sp = getSharedPreferences(packageName + "_preferences", MODE_PRIVATE)
            if (!sp.getBoolean("joy_addr_bottom_2078", false)) sp.edit().putString("address_bar_position", "bottom").putBoolean("joy_addr_bottom_2078", true).apply()
        } catch (_: Throwable) {}
        try { com.jhaiian.clint.app.JoyHost.bar = { a -> JoyboyBrowserBar.build(a) }; com.jhaiian.clint.app.JoyHost.browserBar = { a, o -> JoyboyBrowserBar.buildBrowser(a, o) }
            com.jhaiian.clint.app.JoyHost.log = { m -> LogStore.add(m) }
            com.jhaiian.clint.app.JoyHost.playerClass = { PlayerRegistry.chosen().activityClass.name }   // (v2136) المتصفح بيفتح المشغّل المختار مش الأساسي دايمًا
            com.jhaiian.clint.app.JoyHost.pageExit = { a -> try { a.overridePendingTransition(R.anim.page_in_left, R.anim.page_out) } catch (_: Throwable) {} }   // (v2039)
            // (v1973) شيت «تلفزيون ولا موبايل؟» الموحّد لأي شاشة جوه Clint — نفس TvDl.tvChoice اللي الميديا بتستخدمه
            com.jhaiian.clint.app.JoyHost.tvChoice = { c, title, onTv, onPhone ->
                val a = c as? Activity
                if (a == null) false else { TvDl.tvChoice(a, title, "📺 تعرضه على التلفزيون", "⬇ تحمّله على الموبايل", onTv, onPhone); true }
            }
            // (v1971) شريط التنقل الأساسي لأي شاشة جوه Clint: نفس BottomNav بتاع الميديا/يوتيوب/المتصفح (مفيش نسخة تانية)
            com.jhaiian.clint.app.JoyHost.appNavBar = { a, active -> JoyboyBrowserBar.build(a, active) }
            // (v1969) «اعرضه على التلفزيون» في شيت الالتقاط: نفس مسار قايمة الميديا (PlayTarget.force) — مفيش نقل جديد
            com.jhaiian.clint.app.JoyHost.tvShow = { c, url, title, hd ->
                val a = c as? Activity
                val ready = try { PlayTarget.enabled() || RemoteClient.state == RemoteClient.St.CONNECTED || RemoteClient.lastTv() != null } catch (_: Throwable) { false }
                if (a == null) false
                else if (!ready) { Notice.show(a, "📺 مفيش تلفزيون متصل — افتح Joyboy على التلفزيون وخليه على نفس الواي فاي", 4200L); true }
                else {
                    val sent = PlayTarget.force(a, MediaSpec(url = url, headers = hd, title = title.orEmpty(), how = Links.VIDEO))
                    if (!sent) Notice.show(a, "📺 الجهاز ده تلفزيون بالفعل — شغّله من هنا", 3600L)
                    sent
                }
            }
            com.jhaiian.clint.app.JoyHost.trSettings = { a, onStart ->
                try {
                    TrWizard.show(a, false) { pl, save, start -> if (save) TrWizard.save(pl); TrWizard.apply(pl); if (start) onStart() }
                } catch (t: Throwable) { LogStore.err("trSettings:browser", t) }
            }
            com.jhaiian.clint.app.JoyHost.tvPlay = { a, url, title, ref, ua, ck, aurl, tr ->
                if (PlayTarget.enabled()) PlayTarget.force(a, MediaSpec(url = url, audioUrl = aurl, headers = mapOf("ref" to ref, "ua" to ua, "cookie" to ck), title = title.orEmpty(), how = if (tr) Links.VIDEO_TR else Links.VIDEO)) else false
            } } catch (t: Throwable) { LogStore.err("clintBar", t) }   // (v1941) شريط الأدوات في المتصفح
        try {   // (v1946) ربط محرك ثيمات المتصفح بالبرنامج + تحميل التحديث عبر مدير التحميل
            val h = com.jhaiian.clint.app.JoyHost
            h.appMode = { com.tttt.subtitler.mtui.ThemeMode.peek(this) }
            h.setAppMode = { m -> com.tttt.subtitler.mtui.ThemeMode.set(this, m) }
            h.appAccent = { light -> Themes.browserAccent(light) }
            h.setAppAccent = { l, d -> Themes.setBrowserAccent(l, d) }
            h.onDownloadDone = { c, name, file, uri, url -> Upd.onBrowserDownloadDone(c, name, file, uri, url); NativeLibs.onBrowserDownloadDone(c, name, file, uri, url); ModelDl.onCenterDone(c, name, file, uri, url) }
            h.openAppSettings = { a ->   // (v2072) «الإعدادات» جوه المتصفح بتفتح إعدادات Joyboy (قسم المتصفح الجديد) بدل شاشة كلينت اللي كانت مابتفتحش
                try { NavAnim.set(2, 7); a.startActivity(TabNav.main(a, "settings")); NavAnim.peek(a) } catch (t: Throwable) { LogStore.err("browser:openSettings", t); throw t }
            }
            h.glassSource = { _, _, _ -> null }   // (v1976) البلور اتشال من كبسولتي المتصفح (null = الصفحة زي ما هي)
            h.beforePanic = { a -> try { PanicVault.snapshot(a.applicationContext, h.sessionStartMs) } catch (e: Throwable) { LogStore.err("panic:vault", e) } }   // (v2105) 🔐 نسخة الجلسة قبل أي مسح
            h.vaultAvailable = { try { PanicVault.available(this) } catch (_: Throwable) { false } }
            h.vaultRestore = { a -> try { PanicVault.restoreAndRestart(a) } catch (e: Throwable) { LogStore.err("vault:restore", e) } }
            try { h.loadSessionAnchor(this) } catch (_: Throwable) {}   // (v2094) مرساة الجلسة بتفضل بعد إعادة تشغيل التطبيق
            h.panicQuick = { try { PlayerHub.panicClose(); LocalDock.close() } catch (_: Throwable) {} }   // (v2183)
            h.onPanic = { a ->   // (v1954) 🚨 الطوارئ: اقفل المشغّل + امسح آخر الفيديوهات والصفحات (سجل البحث بيتمسح من جهة المتصفح)
                try { MirrorService.stop(a) } catch (_: Throwable) {}   // (v2426) وقف عرض الشاشة
                try { PlayerHub.panicClose() } catch (_: Throwable) {}
                try { LocalDock.close() } catch (_: Throwable) {}
                try { NavSnap.forget() } catch (_: Throwable) {}
                try { MusicEngine.wipeQueue() } catch (_: Throwable) {}   // (v2212) قايمة الأغاني المحفوظة (ممكن فيها صوت فيديو)
                val app = a.applicationContext
                val since = h.sessionStartMs   // (v2072) الجلسة دي بس: من ساعة ما دخلت البرنامج
                Thread {
                    try { TrLib.wipeSince(app, since) } catch (e: Throwable) { LogStore.err("panic:trlib", e) }   // (v2086) قبل مسح آخر المشغّلة (بياخد منها أرقام فيديوهات الجلسة)
                    try { MtYt.wipeOffline(); NetCache.clear(app) } catch (e: Throwable) { LogStore.err("panic:ytcache", e) }   // (v2099) نسخ يوتيوب المحفوظة + كاش الفيديو على القرص
                    try { VidStats.wipeSince(app, since); DlHistory.wipeSince(app, since); NetLog.redactSince(since) } catch (e: Throwable) { LogStore.err("panic:stats", e) }   // (v2086) إحصائيات المشاهدة + سجل التحميلات + لوج النت
                    try { PlayTarget.wipeWatchHistorySince(app, since) } catch (e: Throwable) { LogStore.err("panic:watch", e) }
                    try { NetLedger.redactSince(since) } catch (e: Throwable) { LogStore.err("panic:net", e) }   // (v2085) سجل الاستهلاك: أسماء الفيديوهات/الصفحات/الملفات تتبدّل باسم عام   // آخر المشغّلة + سجل المشاهدة + يوتيوب + فيديوهات الموقع المصطادة (وصورها) اللي اتسجّلت في الجلسة
                    try { BrowserStore.clearHistorySince(app, since) } catch (e: Throwable) { LogStore.err("panic:brHist", e) }
                    try { SentenceTrace.wipeAll() } catch (_: Throwable) {}
                    try { LogArchive.deleteSince(app, since) } catch (e: Throwable) { LogStore.err("panic:logs", e) }   // (v2059) سجل اللوجات (تشغيلات الفيديوهات) بتاع الجلسة دي
                    try { TvLogPull.wipe(app) } catch (e: Throwable) { LogStore.err("panic:tvlog", e) }   // (v2375) نسخة لوج التلفزيون
                    try { DubDiar.wipeSince(app, since) } catch (e: Throwable) { LogStore.err("panic:dub", e) }   // (v2172) صوت الدبلجة + عيّنات المتكلمين
                    try { PanicVault.sweep(app, since) } catch (e: Throwable) { LogStore.err("panic:sweep", e) }   // (v2105) لوجات وكاشات مشتقة من الفيديوهات بتتمسح بالكامل
                    try { Thread.sleep(1500L); TrLib.wipeSince(app, since); VidStats.wipeSince(app, since); DlHistory.wipeSince(app, since); NetLog.redactSince(since); PlayTarget.wipeWatchHistorySince(app, since); NetLedger.redactSince(since); LogArchive.deleteSince(app, since); HistBackup.force(app) } catch (e: Throwable) { LogStore.err("panic:backup", e) }   // تشغيلة المشغّل المقفول بتتحفظ متأخر   // (v2059) تشغيلة المشغّل المقفول بتتحفظ متأخر؛ والنسخة الاحتياطية بتتكتب من الفاضي
                }.also { it.isDaemon = true }.start()
            }
        } catch (t: Throwable) { LogStore.err("clintTheme", t) }
        try { com.jhaiian.clint.app.ClintHost.init(this) } catch (t: Throwable) { LogStore.err("clintInit", t) }   // (v1941) تهيئة المتصفح ومدير التحميل
        try { if (isMainProc()) JoyDl.watch(this) } catch (t: Throwable) { LogStore.err("JoyDl.watch", t) }   // (v2225) دمج الصوت والصورة
        try {   // (v2006) المكتبات النيتف (J2V8 + ML Kit Translate): بوابة التحميل بالمسار + تنزيل تلقائي على Wi-Fi لو ناقصة
            NativeLibs.init(this)
            ModelDl.attach(this)   // (v2007 م5) تنزيل الموديلات عبر مركز التحميلات
            com.liskovsoft.googlecommon.common.js.V8Gate.loader = object : com.liskovsoft.googlecommon.common.js.V8Gate.Loader { override fun ensure(): Boolean = NativeLibs.use("j2v8") }
            // (v2018) مكتبة مانع الإعلانات بقت برّه الـAPK: المحمّل بتاعها من NativeLibs. قبل التنزيل بترجّع false
            // وQuiverGuardEngine.preload بيرجع FAILED بهدوء (مفيش كراش ومفيش حجب)، وأول ما تنزّل بتتحمّل وتشتغل.
            com.jhaiian.clint.quiver.engine.QuiverGuardNative.loader = { NativeLibs.use("adblockrust") }
            FrQueue.install(this)   // (v2077) شريط تقدّم التنزيل فوق كل الشاشات
            NativeLibs.autoStart(this)
        } catch (t: Throwable) { LogStore.err("nativeLibs:init", t) }
        try { MlKitTr.appCtx = this } catch (_: Throwable) {}   // (v1705)
        try { CrashLog.install(this) } catch (_: Throwable) {}   // (v1543) صيّاد الكراش أول سطر في البرنامج: أي موتة بعده بتتكتب في ملف وتتعرض في شاشة الكراش
        try { CodeTrace.install(this) } catch (_: Throwable) {}   // (v1977) لوج على مستوى الكود: آلي بالكامل (رسائل بطيئة · شاشات · قرص)
        try { CheckLog.install(this) } catch (_: Throwable) {}   // (v1576) تشيك لوج: تسجيل آلي لكل نقرة في كل الشاشات
        try { com.tttt.subtitler.mtui.ThemeMode.init(this) } catch (_: Throwable) {}   // (v1109 Y6b) الثيم بقى في app (كان بيتعمله init جوه MobileMainApplication.boot)
        // (v920) MeeTube هو الأساس: تهيئة فورية — اللانشر هو SplashActivity بتاعته
        try {
            // (v1148) تهيئة محرك MediaServiceCore (MtEngine) — الاحتياطي القديم MobileMainApplication اتشال مع :mobile
            com.tttt.subtitler.mtui.MtEngine.boot(this)
        } catch (e: Throwable) {
            try { LogStore.err("JoyApp:mtengine", e) } catch (_: Throwable) {}
        }
        try { com.tttt.subtitler.mtui.PlayerTrace.sink = com.tttt.subtitler.mtui.PlayerTrace.Sink { l -> try { LogStore.add(l) } catch (_: Throwable) {} } } catch (_: Throwable) {}   // (v952)
        try { com.tttt.subtitler.mtui.PlayerTrace.install(this) } catch (_: Throwable) {}   // (v1110 Y6c) كان بيتعمل جوه MobileMainApplication.onCreate (النسخة القديمة)
        try { MtYt.app = this } catch (_: Throwable) {}   // (v1543) عزل التهيئة
        // (v2180) مرة واحدة: اللي اتحبس على 144 يرجع «أعلى جودة»
        try { Cfg.ensure(this); if (!Cfg.bool("ytq_fix2180", false)) { if (Cfg.int("yt_maxh", 0) in 1..144) Cfg.put("yt_maxh", "0"); Cfg.put("ytq_fix2180", "true") } } catch (_: Throwable) {}
        try { NavOrigin.install(this) } catch (_: Throwable) {}   // (v1006) آخر صفحة — للرجوع من الفيديو
        try { NavSnap.install(this) } catch (_: Throwable) {}   // (v923) انتقال موحّد بين الشاشات (لقطة + فيد)
        try { MtFeed.install(this) } catch (_: Throwable) {}   // (v1105 Y5) كان جوه MtTvRoute: متابعة الشاشة الظاهرة لطلب دخول يوتيوب من التلفزيون
        try { MtSkin.install(this) } catch (_: Throwable) {}   // (v897) الجلاس في البرنامج كله: خلفية متحركة + مسح الخلفيات الصلبة
        try { MtSmooth.install(this) } catch (_: Throwable) {}   // (v988) فتح الفريمات لأعلى معدل تحديث
        try { MobileDataGuard.install(this) } catch (_: Throwable) {}   // (v1010) تحذير داتا الموبايل في كل الشاشات
        try { PermAsk.install(this) } catch (_: Throwable) {}   // (v1010) صلاحيات بتتطلب وقت الحاجة بس
        try { I18n.install(this) } catch (_: Throwable) {}   // (v1261) لغة التطبيق
        // (v1912) جسور المتصفح من أول التطبيق (الأيقونة المستقلة للمتصفح مابتعدّيش على Main)
        followMeeTubeTheme()
        try { IosKit.install(this) } catch (_: Throwable) {}   // (v2253) شكل iOS
        trackSession()
        try { LinkBanner.install(this) } catch (e: Throwable) { LogStore.err("JoyApp:linkBanner", e) }   // (v2421)
        try { com.jhaiian.clint.util.ClintWork.ensure(this) } catch (e: Throwable) { LogStore.err("JoyApp:work", e) }   // (v2189) كراش التنزيلات
    }

    /** (v2184) «الجلسة» اللي الأحمر بيمسحها: غبت عن التطبيق أكتر من دقيقة أو قفلته = اللي بعدها جلسة جديدة */
    private fun trackSession() {
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            private var alive = 0
            private var leftAt = 0L
            private var closed = false
            private fun enter() {
                if (started > 0) return
                if (leftAt > 0L && android.os.SystemClock.elapsedRealtime() - leftAt > 3_000L) AppVisit.n++   // (v2435) خرجت ورجعت
                if (closed || (leftAt > 0L && android.os.SystemClock.elapsedRealtime() - leftAt > 60_000L)) {
                    try { com.jhaiian.clint.app.JoyHost.newSession(this@JoyApp) } catch (_: Throwable) {}
                }
                closed = false; leftAt = 0L
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) { enter(); alive++ }
            override fun onActivityStarted(a: Activity) { enter(); started++ }
            // (v2435) سكلتون ساكن لحد ما المتصفح يرسم أول مرة
            override fun onActivityPostCreated(a: Activity, b: Bundle?) {
                if (b != null || a !is com.jhaiian.clint.browser.MainActivity) return
                try {
                    val content = a.findViewById<android.view.ViewGroup>(android.R.id.content) ?: return
                    val th = Themes.current()
                    val v = Skeleton.show(content, 8, th.bg, th.card) ?: return
                    content.post { content.postDelayed({ Skeleton.hide(v) }, 250L) }
                } catch (e: Throwable) { LogStore.err("JoyApp:browserSkeleton", e) }
            }
            override fun onActivityStopped(a: Activity) { if (started > 0) started--; if (started == 0) leftAt = android.os.SystemClock.elapsedRealtime() }
            override fun onActivityDestroyed(a: Activity) { if (alive > 0) alive--; if (alive == 0 && a.isFinishing) closed = true }
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
        })
    }

    /**
     * (v907) الثيم مصدره MeeTube. لو اتغيّر (من إعدادات MeeTube وانت جواه) وانت رجعت لأي شاشة Joyboy، الشاشة بتتبني من جديد بالألوان الجديدة
     * — من غير ما كل شاشة تراقب الثيم لوحدها. (المشغّل ليه فحصه الخاص.)
     */
    private fun followMeeTubeTheme() {
        val seen = WeakHashMap<Activity, String>()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(a: Activity) {
                try {
                    if (!a.javaClass.name.startsWith("com.tttt.subtitler")) return
                    val cur = Themes.current().let { it.id + it.primary }   // (v1946) + لون التمييز
                    val old = seen[a]
                    seen[a] = cur
                    if (old != null && old != cur) a.recreate()
                } catch (_: Throwable) {}
            }
            // (v908) جانب فاتح/داكن من إعداد MeeTube (ThemeMode) قبل ما أي شاشة Joyboy تتبني — نفس اللي MeeTube بيعمله لشاشاته (أندرويد 10+)
            override fun onActivityPreCreated(a: Activity, b: Bundle?) {
                try { if (a.javaClass.name.startsWith("com.tttt.subtitler")) com.tttt.subtitler.mtui.ThemeMode.syncResources(a, com.tttt.subtitler.mtui.ThemeMode.desiredNight(a)) } catch (_: Throwable) {}
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

}

/** (v2435) رقم الزيارة: بيزيد كل ما ترجع للبرنامج بعد ما خرجت منه */
object AppVisit { @Volatile var n = 1 }
