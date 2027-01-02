package com.tttt.subtitler

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/** (v518) رقم/اسم النسخة المثبّتة — الموبايل والتلفزيون بيقارنوا بيها للتحديث عبر الواي فاي */
object LinkVer {
    fun code(ctx: Context): Long = try {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    } catch (_: Throwable) { 0L }

    fun name(ctx: Context): String = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Throwable) { "" }
}

/**
 * (v518) جانب التلفزيون من «ريموت الموبايل»:
 *  - سيرفر HTTP على المنفذ 18770 + رد على البحث التلقائي (UDP 18771) فالموبايل يلاقي التلفزيون لوحده.
 *  - اقتران: أول ريموت بيتقرن تلقائي من غير أي حاجة؛ أي ريموت بعده محتاج كود 5 أرقام بيظهر في شاشة «الريموتات».
 *  - أكتر من ريموت في نفس الوقت، كل واحد له اسمه وتوكن خاص. أي أمر بيتنفّذ بأسبقية الوصول.
 *  - نبضة (/ping) كل كام ثانية: لو وقفت أكتر من 12 ثانية الريموت يتعتبر منقطع وبيطلع إشعار.
 *  - أوامر: صوت/كتم/تشغيل-إيقاف · فتح لينك · نص للبحث · نقل مفاتيح المحرك · عرض تحديث من الموبايل.
 */
object TvLink {
    const val PORT = 18770
    const val UDP_PORT = 18771
    private const val ALIVE_MS = 15000L   // (v2401 — طلب علي) النبضة كل ثانية، فـ15ث سكوت = فصل حقيقي مش تخمين

    class Remote(val id: String, var name: String, var token: String) {
        @Volatile var lastSeen = 0L
        @Volatile var ip = ""
        @Volatile var kicked = false
        @Volatile var announced = false
        @Volatile var phoneVer = 0L
        @Volatile var noCode = false   // (v1785 — تدقيق2-1) اتقرن من غير كود (بموافقة شاشة) مش بكود
        fun alive(): Boolean = lastSeen > 0L && System.currentTimeMillis() - lastSeen < ALIVE_MS
    }

    class Offer(val ver: Long, val vname: String, val url: String, val from: String, val force: Boolean = false, val size: Long = 0L) { @Volatile var accepted = false }   // (v521) force = دفع إجباري من الموبايل

    private val h = Handler(Looper.getMainLooper())
    private lateinit var app: Context
    private val remotes = ConcurrentHashMap<String, Remote>()
    @Volatile private var started = false
    /** (v2377) الموبايل المتصل فصل — التلفزيون يقوله بدل ما يفضل ساكت */
    @Volatile var phoneLost = false
        private set
    // (v2411 — طلب علي #7/#8) سبب الانقطاع: وداع صريح من الموبايل / شبكة التلفزيون واقعة / سكوت
    @Volatile private var byeSeen = false
    @Volatile private var netUp = true
    /** آخر سبب انقطاع اتحسب (TvConn.BYE / NET / SILENT / NONE) — الشاشة واللوج بيقروا ده */
    @Volatile var lostWhy = TvConn.NONE
        private set
    private var http: MiniHttp? = null
    fun phoneOn(): Boolean = remotes.values.any { it.alive() }   // (v2386)
    @Volatile private var pairCode = ""
    @Volatile private var pairCodeUntil = 0L
    @Volatile private var badTries = 0
    @Volatile private var lockUntil = 0L
    @Volatile private var lastCodeShown = 0L
    @Volatile var pendingOffer: Offer? = null
    @Volatile private var offerShowing = false
    @Volatile private var declinedVer = 0L
    private var top: WeakReference<Activity>? = null
    private val seenCmd = LinkedHashSet<String>()

    val running: Boolean get() = started

    /** (v2401) الموبايل متصل دلوقتي فعلاً؟ (نبضة خلال ١٥ ثانية) — الشاشة بتسأل دي بدل ما تفترض */
    fun phoneUp(): Boolean = try { remotes.values.any { it.alive() } } catch (_: Throwable) { false }

    /** (v519) أكتيفيتي تطبيقنا الظاهرة دلوقتي (null = تطبيق تاني قدّام أو الشاشة مقفولة) */
    fun topActivity(): Activity? = top?.get()
    fun appCtx(): Context? = if (started) app else null

    // ===== تشغيل =====
    @Synchronized fun start(ctx: Context) {
        if (started) return
        app = ctx.applicationContext
        try { Cfg.ensure(app) } catch (_: Throwable) {}
        loadRemotes()
        val srv = MiniHttp(PORT) { r -> route(r) }
        if (!srv.start()) return
        http = srv
        started = true
        try { TvNotify.attach(app) } catch (_: Throwable) {}   // (v2407) مدير إشعارات التلفزيون
        // (v2413 — طلب علي #8) على التلفزيون: خدمة أمامية عشان الاتصال ما يموتش لما الشاشة تقف أو تطبيق تاني يبقى قدّام
        try { if (DeviceUi.isTv(app)) TvLinkFg.start(app) } catch (_: Throwable) {}
        Thread { try { CastCache.purgeStale(app) } catch (_: Throwable) {} }.apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }   // (v564) بقايا فيديو موبايل لو التطبيق اتقفل فجأة · (v834) خيط خلفي (deleteRecursively)
        trackActivities()
        startUdp()
        startNetWatch()
        startWatcher()
    }

    private fun trackActivities() {
        try {
            (app as? Application)?.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                override fun onActivityResumed(a: Activity) { top = WeakReference(a); if (a !is LaunchRemoteActivity && a !is SendToTvActivity) offerIfAny(a); TvUpdate.resumePending(a); try { if (DeviceUi.isTv(a)) TvMiniPlay.attachAny(a) } catch (_: Throwable) {} }   // (v2405) بانر «الآن يتم تشغيل» على كل شاشة تلفزيون
                override fun onActivityPaused(a: Activity) { if (top?.get() === a) top = null }
                override fun onActivityCreated(a: Activity, b: Bundle?) {}
                override fun onActivityStarted(a: Activity) {}
                override fun onActivityStopped(a: Activity) {}
                override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
                override fun onActivityDestroyed(a: Activity) {}
            })
        } catch (e: Throwable) { LogStore.err("TvLink:track", e) }
    }

    private fun startUdp() {
        Thread {
            try {
                val s = DatagramSocket(null)
                s.reuseAddress = true
                s.broadcast = true
                s.bind(InetSocketAddress(UDP_PORT))
                val buf = ByteArray(512)
                while (started) {
                    val p = DatagramPacket(buf, buf.size)
                    s.receive(p)
                    val t = String(p.data, 0, p.length, Charsets.UTF_8)
                    if (t.startsWith("SUBTV?")) {
                        val reply = hello().toString().toByteArray(Charsets.UTF_8)
                        s.send(DatagramPacket(reply, reply.size, p.address, p.port))
                    }
                }
            } catch (e: Exception) { LogStore.err("TvLink:udp", e) }
        }.also { it.isDaemon = true }.start()
    }

    // (v2411 — طلب علي #7/#8) التلفزيون يعرف حالة شبكته بنفسه: شبكة واقعة ≠ الموبايل ساكت.
    // من غير ده كنا بنقول «الموبايل فصل» والتلفزيون نفسه اللي مش على الشبكة.
    private fun startNetWatch() {
        try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            netUp = try { cm.activeNetwork != null } catch (_: Throwable) { true }
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    netUp = true
                    // الشبكة رجعت: الموبايل هيلاقي التلفزيون لوحده في أول نبضة، من غير انتظار
                    LogStore.add("🌐 شبكة التلفزيون رجعت")
                }
                override fun onLost(network: Network) {
                    netUp = false
                    LogStore.add("🌐 شبكة التلفزيون وقعت")
                }
            })
        } catch (e: Throwable) { LogStore.err("TvLink:netwatch", e) }
    }

    /** (v2411) التلفزيون على شبكة دلوقتي؟ (الشبكة المحلية مش الإنترنت) */
    fun netUpNow(): Boolean = netUp

    /** بيراقب انقطاع الريموتات (نبضة وقفت) ويطلّع إشعار «انقطع» */
    // (v2377) التلفزيون شاشته مقفولة والمعالج بينام: قفل صحيان طول ما فيه موبايل متصل — الاتصال يفضل ثابت
    private var wl: android.os.PowerManager.WakeLock? = null
    private fun keepAwake(on: Boolean) {
        try {
            if (on) {
                val w = wl
                if (w != null && w.isHeld) return
                val pm = app.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                val n = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "joyboy:tvlink")
                n.setReferenceCounted(false); n.acquire()
                wl = n
            } else {
                wl?.let { if (it.isHeld) it.release() }
                wl = null
            }
        } catch (e: Throwable) { LogStore.err("TvLink:wake", e) }
    }

    private fun startWatcher() {
        Thread {
            while (started) {
                try {
                    keepAwake(remotes.values.any { it.alive() })   // (v2377) فيه موبايل متصل = ما نسيبهاش تنام
                    for (rm in remotes.values) {
                        if (rm.announced && !rm.alive()) {   // (v2401) الحالة الحقيقية: نفس مهلة النبضة، من غير ١٠ دقايق كلام
                            rm.announced = false
                            phoneLost = true
                            // (v2411) نفس الانقطاع بأسباب مختلفة: وداع صريح / شبكة واقعة / سكوت
                            lostWhy = TvConn.why(byeSeen, netUp, ALIVE_MS, ALIVE_MS)
                            byeSeen = false
                            val whyTxt = TvConn.text(lostWhy, rm.name)
                            TvNotify.show(app, "link.down", whyTxt.ifBlank { "📱 الاتصال فصل — " + rm.name }, 4000L, TvNotify.P_LINK_DOWN, 20000L)
                            // (v2409) فيديو المتصفح اللي محتاج الموبايل: نقولها بكلام واضح بدل ما الصورة تقف في صمت
                            try {
                                val src = PlayerHub.curUri()?.toString() ?: PlayTarget.nowSrc
                                if (src != null && CastCache.isCast(src)) TvNotify.show(app, "video.needphone", "الفيديو يحتاج إلى اتصال الموبايل لاستكمال التشغيل. يرجى إعادة توصيل Joyboy.", 7000L, TvNotify.P_VIDEO, 60000L)
                            } catch (_: Throwable) {}   // (v2407) إشعار واحد موحّد، مش بيتكرر مع النبضات
                        }
                    }
                } catch (_: Throwable) {}
                try { Thread.sleep(2500) } catch (_: InterruptedException) {}
            }
        }.also { it.isDaemon = true }.start()
    }

    // ===== هوية التلفزيون =====
    fun tvId(): String {
        var id = Cfg.str("tvlink_id", "")
        if (id.isBlank()) { id = randHex(8); Cfg.put("tvlink_id", id) }
        return id
    }

    fun tvName(): String {
        val n = Cfg.str("tvlink_name", "")
        if (n.isNotBlank()) return n
        val m = try { Build.MODEL ?: "" } catch (_: Throwable) { "" }
        return if (m.isBlank()) "التلفزيون" else "تلفزيون $m"
    }

    private fun randHex(bytes: Int): String {
        val b = ByteArray(bytes); SecureRandom().nextBytes(b)
        return b.joinToString("") { String.format("%02x", it) }
    }

    private fun hello(): JSONObject = JSONObject()
        .put("app", "subtitler-tv").put("id", tvId()).put("name", tvName()).put("port", PORT)
        .put("ver", LinkVer.code(app)).put("vname", LinkVer.name(app)).put("needCode", true)

    // ===== قايمة الريموتات =====
    private fun loadRemotes() {
        try {
            val a = JSONArray(Cfg.str("tvlink_remotes", "[]"))
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val id = o.optString("id"); val tk = o.optString("token")
                if (id.isNotBlank() && tk.isNotBlank()) remotes[id] = Remote(id, o.optString("name", "موبايل"), tk).apply { noCode = o.optBoolean("nc") }
            }
        } catch (_: Throwable) {}
    }

    private fun saveRemotes() {
        try {
            val a = JSONArray()
            for (r in remotes.values) a.put(JSONObject().put("id", r.id).put("name", r.name).put("token", r.token).put("nc", r.noCode))
            Cfg.put("tvlink_remotes", a.toString())
        } catch (_: Throwable) {}
    }

    fun remoteList(): List<Remote> = remotes.values.sortedBy { it.name }

    fun kick(id: String) {
        val r = remotes[id] ?: return
        r.kicked = true; r.lastSeen = 0L
        if (r.announced) { r.announced = false; notice("📱 الريموت «" + r.name + "» اتفصل") }
    }

    fun forget(id: String) {
        val r = remotes.remove(id) ?: return
        saveRemotes()
        notice("🗑 اتمسح الريموت «" + r.name + "» من المقترنين")
    }

    /** كود إقران جديد (5 أرقام) صالح 10 دقايق — بيتعرض في شاشة «الريموتات» */
    fun newCode(): String {
        val c = (SecureRandom().nextInt(90000) + 10000).toString()
        pairCode = c; pairCodeUntil = System.currentTimeMillis() + 10 * 60 * 1000L
        return c
    }

    fun address(): String { val i = TypeServer.ip(); return if (i.isEmpty()) "" else "$i:$PORT" }

    // ===== إشعارات التلفزيون =====
    fun notice(msg: String, ms: Long = 2600L) {
        h.post {
            try { val a = top?.get(); if (a != null && !a.isFinishing && !a.isDestroyed) Notice.show(a, msg, ms) } catch (_: Throwable) {}
        }
    }

    // ===== التوجيه =====
    private fun err(code: Int, e: String) = HttpRes.json(JSONObject().put("ok", false).put("err", e).toString(), code)
    private fun ok(extra: JSONObject = JSONObject()) = HttpRes.json(extra.put("ok", true).toString())

    private fun route(r: HttpReq): HttpRes {
        if (r.path == "/hello") return HttpRes.json(hello().toString())
        if (r.path == "/pair") return pair(r)
        val rm = authOf(r) ?: return err(401, "auth")
        rm.ip = r.peer
        if (rm.kicked) { if (r.header("x-manual") == "1") rm.kicked = false else return err(409, "kicked") }
        touch(rm, r)
        return when (r.path) {
            "/ping" -> ok(JSONObject().put("wantlib", TvAudio.wantLib.also { TvAudio.wantLib = false }).put("openbrowser", TvBrowserGate.take().also { if (it) notice(TvBrowserGate.CAUGHT, 6000L) }).put("crash", TvCrash.has(app)).put("ytlogin", YtFeedStore.loginRequested()).put("ytrefresh", YtFeedStore.refreshRequested()).put("ver", LinkVer.code(app)).put("vname", LinkVer.name(app)).put("name", tvName()).put("tv", tvId())
                .put("mfr", try { android.os.Build.MANUFACTURER ?: "" } catch (_: Throwable) { "" }).put("model", try { android.os.Build.MODEL ?: "" } catch (_: Throwable) { "" })   // (v809) لريموت IR
                .put("ctx", TvInput.context()).put("acc", TvAccess.connected).put("vol", sysVolPct())
                .put("bri", try { TvBright.get(app) } catch (_: Throwable) { -1 }).put("brim", TvBright.mode).put("brisoft", TvBright.softOn()))   // (v817) سطوع التلفزيون
            "/cmd" -> cmd(r)
            "/key" -> keyCmd(r)
            "/ptr" -> ptrCmd(r)
            "/player" -> playerCmd(r)
            "/subup" -> subUp(r)                // (v684) ملف ترجمة من الموبايل يتترجم على فيديو التلفزيون (على قطع)
            "/queue" -> queueRpc(r)             // (v694) طابور التشغيل بتاع التلفزيون (الموبايل بيعدّله عن بعد)
            "/handoff" -> handoff()             // (v694) الفيديو الشغّال على التلفزيون يكمّل على الموبايل من نفس الثانية
            "/subget" -> subGet(r)              // (v688) الموبايل بيسحب جمل الترجمة / بيسأل مين خلّص (ترجمة مزدوجة تلفزيون + موبايل)
            "/subtr" -> subTr(r)                // (v688) الموبايل بيبعت الجمل المترجمة (على قطع) لو خلّص قبل التلفزيون
            "/music" -> musicCmd(r)
            "/kept" -> ok(TvKeep.handle(app, try { JSONObject(String(r.body, Charsets.UTF_8)) } catch (_: Throwable) { JSONObject() }))   // (v2422)
            "/open" -> open(r)
            "/mirror" -> {   // (v2426) عرض شاشة الموبايل
                val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
                val ip = r.peer
                h.post { try { app.startActivity(Intent(app, MirrorShowActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("ip", ip).putExtra("port", j.optInt("port")).putExtra("token", j.optString("token"))) } catch (e: Throwable) { LogStore.err("TvLink:mirror", e) } }
                ok(JSONObject())
            }
            "/ytfeed" -> { val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }; YtFeedStore.put(app, j); ok(JSONObject().put("n", YtFeedStore.subs.size + YtFeedStore.home.size)) }   // (v929) قوايم يوتيوب من MeeTube على الموبايل
            "/recent" -> recentList()           // (v678) آخر المشغّلة على التلفزيون (لقايمة الريموت)
            "/recent/play" -> recentPlay(r)     // (v678) تشغيل واحد منها على التلفزيون
            "/recent/thumb" -> BrainRpc.recentThumb(app, r)   // (v680) الصورة المصغّرة
            "/cosurf" -> coSurf(r)   // (v646) مزامنة المتصفح
            "/clear" -> clearHist(r)
            "/crash" -> ok(JSONObject().put("log", TvCrash.pending(app)))
            "/crashack" -> { TvCrash.ack(app); ok(JSONObject()) }
            "/log" -> HttpRes.text(TvLogPull.tvDump(app, r.query["age"]?.toLongOrNull() ?: 0L))   // (v2375) لوج التلفزيون للموبايل
            "/type" -> typeText(r)
            "/keys" -> keys(r, rm)
            "/wifisave" -> {   // (v2346) بيانات هوت سبوت الموبايل
                val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
                if (HotspotLink.save(app, top?.get(), j.optString("ssid"), j.optString("pass"), j.optBoolean("force"))) ok(JSONObject()) else err(409, "wifi")
            }
            "/offer" -> offer(r, rm)
            "/rpc" -> BrainRpc.exec(r)
            "/sync" -> BrainRpc.sync(r)
            "/frame" -> BrainRpc.frame(r)
            "/lib/folders" -> BrainRpc.libFolders(app, r)
            "/lib/videos" -> BrainRpc.libVideos(app, r)
            "/lib/thumb" -> BrainRpc.libThumb(app, r)
            "/file/lib" -> TvXfer.fileLib(app, r)     // (v596) تحميل فيديو من مكتبة التلفزيون على الموبايل (Range)
            "/file/cur" -> TvXfer.fileCur(app, r)     // (v596) السماعة الخاصة: ملف المشغّل المحلي
            "/dl" -> TvDlRx.handle(app, r)
            "/lib/file" -> TvDlRx.file(app, r)            // (v1484) تحميل لينك/يوتيوب على التلفزيون نفسه (مساحة + مهمة تحميل)
            "/pull" -> TvXfer.pull(app, r)            // (v596) الموبايل يبعت ملف: التلفزيون يسحبه
            "/priv" -> TvXfer.priv(app, r)            // (v596) كتم التلفزيون وقت السماعة الخاصة
            "/xfer/list" -> TvCatalogApi.list(app, r)   // (v607) مركز النقل: كتالوج التلفزيون (فيديوهات · صوتيات · صور · APK · تطبيقات · عروض)
            "/fs/list" -> TvFsApi.list(app, r)           // (v610) تصفح ملفات التلفزيون (الذاكرة + الفلاشات)
            "/fs/file" -> TvFsApi.file(app, r)           // (v610) تنزيل ملف من التلفزيون بمساره (Range)
            "/file/any" -> TvCatalogApi.file(app, r)     // (v607) تنزيل عنصر من الكتالوج (Range)
            "/look" -> look(r)                // (v720) تحكم في مظهر التلفزيون من الموبايل
            "/cfg" -> BrainRpc.cfg(r)
            "/abridge" -> AudioBridge.rpc(app, r)     // (v811) جسر الصوت: تلفزيون ↔ موبايل
            "/bye" -> { byeSeen = true; rm.announced = false; rm.lastSeen = 0L; lostWhy = TvConn.BYE; notice("📱 الريموت «" + rm.name + "» فصل"); ok() }
            else -> err(404, "nf")
        }
    }

    /** (v720) مظهر التلفزيون عن بُعد: POST {} = قراءة الحالة، POST {set:{..}, skin, theme, wallnext, reset} = تطبيق وإرجاع الحالة */
    private fun look(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText().ifBlank { "{}" }) } catch (_: Exception) { return err(403, "bad") }
        val act = TvActivity.live?.get() ?: return err(404, "notv")
        val box = arrayOfNulls<JSONObject>(1)
        val latch = java.util.concurrent.CountDownLatch(1)
        h.post {
            try { box[0] = act.remoteLook(j) } catch (e: Throwable) { LogStore.err("TvLink:look", e) } finally { latch.countDown() }
        }
        try { latch.await(4, java.util.concurrent.TimeUnit.SECONDS) } catch (_: InterruptedException) { }
        val st = box[0] ?: return err(500, "fail")
        return ok(JSONObject().put("st", st))
    }

    private fun authOf(r: HttpReq): Remote? {
        val t = r.header("x-token")
        if (t.isEmpty()) return null
        return remotes.values.firstOrNull { it.token == t }
    }

    private fun touch(rm: Remote, r: HttpReq) {
        rm.lastSeen = System.currentTimeMillis()
        r.header("x-ver").toLongOrNull()?.let { rm.phoneVer = it }
        val nm = r.header("x-name")
        if (nm.isNotEmpty()) try { val d = URLDecoder.decode(nm, "UTF-8"); if (d.isNotBlank() && d != rm.name) { rm.name = d; saveRemotes() } } catch (_: Exception) {}
        if (TvConn.shouldAnnounceBack(true, !rm.announced)) { rm.announced = true; phoneLost = false; lostWhy = TvConn.NONE; byeSeen = false; TvNotify.show(app, "link.up", "📱 الاتصال رجع — " + rm.name, 3000L, TvNotify.P_LINK_UP, 15000L) }   // (v2407/v2411)
    }

    private fun pair(r: HttpReq): HttpRes {
        val now = System.currentTimeMillis()
        if (now < lockUntil) return err(403, "locked")
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val id = j.optString("id"); val nm = j.optString("name").ifBlank { "موبايل" }; val code = j.optString("code")
        if (id.isBlank()) return err(403, "bad")
        val codeOk = code.isNotEmpty() && code == pairCode && now < pairCodeUntil
        // (v585 / C2) الكود إجباري حتى لأول ريموت: اللي على نفس الشبكة لازم يشوف الكود على شاشة التلفزيون
        // (v598) اقتران من غير كود (الافتراضي): الموبايل بيختار التلفزيون ويتصل. للرجوع للكود الإجباري: Cfg «tvlink_need_code» = 1
        val strict = Cfg.str("tvlink_need_code", "0") == "1"
        // (v1806 — قرار علي ١٠:٠٩ص) اقتران تلقائي: مفيش أي موافقة على شاشة التلفزيون (ممكن ميكونش معاه ريموت أصلًا).
        //   التأمين الاختياري = كود الإقران (tvlink_need_code=1 من شاشة «📱 ريموت الموبايل») أو قفل/مسح الريموتات من نفس الشاشة.
        if (!codeOk && !strict && code.isEmpty()) {
            LogStore.add("📱 اقتران تلقائي بدون كود لـ«" + nm + "»")   // (v1806) مفيش انتظار ومفيش دوسة على الشاشة
        }
        else if (!codeOk) {
            if (code.isNotEmpty()) { badTries++; if (badTries >= 8) { badTries = 0; lockUntil = now + 60000L } }
            else if (now - lastCodeShown > 8000L) {
                // محاولة من غير كود ← اعرض كود صالح على التلفزيون (من غير ما نغيّر كود لسه صالح عشان محاولة غريبة ما تبوّظش اقتران شغّال)
                lastCodeShown = now
                val c = if (pairCode.isNotEmpty() && now < pairCodeUntil) pairCode else newCode()
                notice("🔐 كود إقران الموبايل: $c", 12000L)
            }
            return err(403, "need_code")
        }
        badTries = 0
        val tok = randHex(24)
        val ex = remotes[id]
        if (ex != null) { ex.token = tok; ex.name = nm; ex.kicked = false } else remotes[id] = Remote(id, nm, tok)
        remotes[id]?.noCode = !codeOk
        saveRemotes()
        if (codeOk) pairCode = ""   // الكود استُخدم
        notice("📱 اتقرن ريموت جديد: «$nm»")
        return ok(JSONObject().put("token", tok).put("tv", tvId()).put("name", tvName()))
    }

    // ===== الأوامر =====
    private fun cmd(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val c = j.optString("c"); val cid = j.optString("cid")
        if (cid.isNotEmpty()) synchronized(seenCmd) {
            if (!seenCmd.add(cid)) return ok(JSONObject().put("dup", true))   // نفس الأمر وصل مرتين
            if (seenCmd.size > 60) { val it = seenCmd.iterator(); it.next(); it.remove() }
        }
        if (!c.startsWith("vol_set") && !c.startsWith("bri_set")) LogStore.add("🎮 أمر من الموبايل: " + c.take(60))   // (v2375) للوج
        exec(c)
        return ok()
    }

    private fun dup(cid: String): Boolean {
        if (cid.isEmpty()) return false
        synchronized(seenCmd) {
            if (!seenCmd.add(cid)) return true
            if (seenCmd.size > 60) { val it = seenCmd.iterator(); it.next(); it.remove() }
        }
        return false
    }

    /** (v519) زرار ريموت: up/down/left/right/ok/back/home/menu/recents/ff/rew/next/prev */
    private fun keyCmd(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val ctx = JSONObject().put("ctx", TvInput.context()).put("acc", TvAccess.connected)
        if (dup(j.optString("cid"))) return ok(ctx.put("dup", true))
        val k = j.optString("k")
        if (k.isEmpty()) return err(403, "empty")
        LogStore.add("🎮 زرار " + k + " · الشاشة=" + TvInput.context() + " · إمكانية الوصول=" + TvAccess.connected)   // (v2375)
        TvInput.key(k)
        return ok(ctx)
    }

    /** (v520) مشغّل الفيديو: a = state أو أمر (toggle/seek/seekto/prev/next/speed/fit/cc/scale/shift/audio/quality/translate/more) و v = قيمة */
    private fun playerCmd(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val a = j.optString("a")
        // (v531) المتصفح قدّامك (أو مفيش مشغّل برنامج) ← الأوامر والحالة على فيديو الصفحة؛ غير كده ← مشغّل البرنامج
        if (a != "state" && a.isNotEmpty()) {
            if (dup(j.optString("cid"))) return ok(JSONObject().put("dup", true))
            val handled = PlayerHub.remoteAct(a, j.optLong("v"))
            LogStore.add("🎮 مشغّل: " + a + " " + j.optLong("v") + (if (handled) "" else " ✕ محدش نفّذه"))   // (v2375)
            if (!handled) return ok(JSONObject().put("none", true))
        }
        val st = PlayerHub.remoteState() ?: return ok(JSONObject().put("none", true))
        val note = PlayerHub.takeRemoteNote()   // (v799) رسالة الزرار بتتعرض على الموبايل مش التلفزيون
        val pm = PlayerHub.takePm()   // (v1044) قايمة اختيار تتعرض على الموبايل
        return ok(JSONObject().put("st", st).apply { if (note.isNotEmpty()) put("note", note); if (pm != null) put("pm", pm) })
    }

    /** (v684) استقبال ملف ترجمة من الموبايل على قطع (كل قطعة نص ≤ ~50 ألف حرف عشان حد البودي 256KB). آخر قطعة بتركّب الملف وتسلّمه لمشغّل الفيديو */
    private val subUpParts = HashMap<String, Array<String?>>()
    private fun subUp(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        if (!PlayerHub.hasLive()) return ok(JSONObject().put("none", true))   // مفيش مشغّل فيديو شغّال
        val id = j.optString("id"); val t = j.optInt("t", 1).coerceIn(1, 60); val i = j.optInt("i", 0)
        if (id.isBlank() || i !in 0 until t) return err(400, "bad")
        val parts = synchronized(subUpParts) { if (subUpParts.size > 3 && !subUpParts.containsKey(id)) subUpParts.clear(); subUpParts.getOrPut(id) { arrayOfNulls(t) } }
        if (parts.size != t) return err(400, "bad")
        val full = synchronized(parts) { parts[i] = j.optString("d"); parts.all { it != null } }
        if (!full) return ok(JSONObject().put("done", false))
        synchronized(subUpParts) { subUpParts.remove(id) }
        val txt = synchronized(parts) { parts.joinToString("") { it ?: "" } }
        val cues = try { SubFileTr.parse(txt).size } catch (_: Throwable) { 0 }
        if (cues == 0) return err(422, "invalid")
        var nm = j.optString("n", "mobile.srt").replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80)
        if (nm.isBlank()) nm = "mobile.srt"
        val f = try {
            val dir = java.io.File(app.cacheDir, "mobile_sub"); dir.mkdirs()
            dir.listFiles()?.forEach { try { it.delete() } catch (_: Throwable) {} }
            java.io.File(dir, nm).also { it.writeText(txt, Charsets.UTF_8) }
        } catch (e: Throwable) { LogStore.err("TvLink:subUp", e); return err(500, "write") }
        var handled = PlayerHub.remoteSubImport(f, nm, cues, j.optString("m") == "show")
        return ok(JSONObject().put("done", true).put("cues", cues).put("player", handled))
    }

    /** (v694) طابور التلفزيون: a = get / add / set / clear / next / play (id). بيرجّع الطابور بعد التعديل */
    private fun queueRpc(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        when (j.optString("a")) {
            "add" -> PlayQueue.add(app, j.optString("ref"), j.optString("title"))
            "addcur" -> {   // (v779) ➕ من الريموت: ضيف الفيديو الشغّال دلوقتي على التلفزيون
                val o = PlayerHub.remoteQueueCur() ?: return err(404, "noplayer")
                val rf = o.optString("ref")
                if (rf.isEmpty()) return err(409, "noref")
                PlayQueue.add(app, rf, o.optString("title"))
            }
            "set" -> PlayQueue.setAll(app, PlayQueue.fromJson(j.optJSONArray("items")))
            "clear" -> PlayQueue.clear(app)
            "next" -> { val q = PlayQueue.take(app); if (q != null) h.post { PlayQueue.playHere(app, q) } }
            "play" -> { val q = PlayQueue.takeId(app, j.optString("id")); if (q != null) h.post { PlayQueue.playHere(app, q) } }
        }
        return ok(JSONObject().put("items", PlayQueue.toJson(PlayQueue.list(app))))
    }

    /** (v694) وصف الفيديو الشغّال دلوقتي (لينك / يوتيوب / فيديو الموبايل) + مكانه — والتلفزيون بيوقّفه مؤقتًا. 404 = مفيش مشغّل */
    private fun handoff(): HttpRes {
        val o = PlayerHub.remoteHandoff() ?: return err(404, "noplayer")
        return ok(o)
    }

    /** (v688) الموبايل بيسأل عن شغلانة الترجمة (jid): هل لسه شغّالة، مين كسب، وبيطلب الجمل لو الملف على التلفزيون */
    private fun subGet(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val jid = j.optString("jid")
        if (jid.isBlank() || SfJob.id != jid) return ok(JSONObject().put("job", false))
        SfJob.phoneSeen = System.currentTimeMillis()
        if (j.has("pl")) SfJob.phoneLine = j.optString("pl")
        val cs = SfJob.cues
        val o = JSONObject().put("job", true).put("ready", cs != null).put("winner", SfJob.winner).put("tvFailed", SfJob.tvFailed).put("n", cs?.size ?: 0)
        if (j.optString("a") == "cues" && cs != null) {
            val arr = org.json.JSONArray()
            for (c in cs) arr.put(org.json.JSONArray().put(c.start).put(c.end).put(c.text))
            o.put("cues", arr)
        }
        return ok(o)
    }

    /** (v688) استقبال الجمل المترجمة من الموبايل على قطع. آخر قطعة بتركّب النتيجة وتطبّقها على مشغّل الفيديو (لو التلفزيون ماخلّصش قبلها) */
    private val subTrParts = HashMap<String, Array<String?>>()
    private fun subTr(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val jid = j.optString("jid")
        if (jid.isBlank() || SfJob.id != jid) return err(409, "nojob")
        SfJob.phoneSeen = System.currentTimeMillis()
        if (SfJob.winner == "tv") return ok(JSONObject().put("lost", true))
        if (!PlayerHub.hasLive()) return ok(JSONObject().put("none", true))
        val t = j.optInt("t", 1).coerceIn(1, 60); val i = j.optInt("i", 0)
        if (i !in 0 until t) return err(400, "bad")
        val parts = synchronized(subTrParts) { if (subTrParts.size > 3 && !subTrParts.containsKey(jid)) subTrParts.clear(); subTrParts.getOrPut(jid) { arrayOfNulls(t) } }
        if (parts.size != t) return err(400, "bad")
        val full = synchronized(parts) { parts[i] = j.optString("d"); parts.all { it != null } }
        if (!full) return ok(JSONObject().put("done", false))
        synchronized(subTrParts) { subTrParts.remove(jid) }
        val txt = synchronized(parts) { parts.joinToString("") { it ?: "" } }
        val body = try { JSONObject(txt) } catch (_: Exception) { return err(422, "invalid") }
        val arr = body.optJSONArray("x") ?: return err(422, "invalid")
        val texts = ArrayList<String>(arr.length())
        for (k in 0 until arr.length()) texts.add(arr.optString(k, ""))
        if (PlayerHub.hasLive()) {
            return when (PlayerHub.remoteSubTr(jid, texts, body.optInt("f", 0), body.optString("e", "google"))) {
                0 -> ok(JSONObject().put("done", true).put("applied", true))
                3 -> ok(JSONObject().put("done", true).put("lost", true))
                1 -> ok(JSONObject().put("none", true))
                else -> err(409, "nojob")
            }
        }
        return ok(JSONObject().put("none", true))   // (v1105 Y5) كان MtTranslate.applyPhoneSubs (مشغّل ميتيوب على التلفزيون) — مفيش مشغّل شغّال
    }

    /** (v522) مشغّل الموسيقى: a = state أو أمر (toggle/next/prev/seek/seekto/shuffle/mode/lyrics) */
    private fun musicCmd(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val a = j.optString("a")
        if (a == "lib") {   // (v2386) أغاني الموبايل: تتعرض بس، من غير تشغيل
            val arr = j.optJSONArray("items") ?: return err(403, "bad")
            TvAudio.lib = (0 until arr.length()).mapNotNull { n -> arr.optJSONObject(n)?.let { o -> o.optString("url").takeIf { it.startsWith("http") }?.let { u ->
                val b = Links.trackOf(u, o.optString("title"))
                Track(b.id, u, b.title, o.optString("artist"), o.optLong("dur", 0L), "phone", o.optString("folder").ifBlank { "الموبايل" }) } } }
            h.post { try { TvAudio.onLib?.invoke(); TvAudio.onLib = null } catch (e: Throwable) { LogStore.err("TvLink:lib", e) } }
            return ok()
        }
        if (a == "list") {   // (v2351) القايمة كلها: التلفزيون يقلّب لوحده
            val arr = j.optJSONArray("items") ?: return err(403, "bad")
            TvAudio.arts.clear()
            for (n in 0 until arr.length()) arr.optJSONObject(n)?.let { o -> val art = o.optString("art"); if (art.startsWith("http")) TvAudio.arts[o.optString("url")] = art }
            TvAudio.pending = (0 until arr.length()).mapNotNull { n -> arr.optJSONObject(n)?.let { o -> o.optString("url").takeIf { it.startsWith("http") }?.let { u ->
                val b = Links.trackOf(u, o.optString("title"))
                Track(b.id, u, b.title, o.optString("artist"), o.optLong("dur", 0L), "lnk", "لينكات") } } }
            TvAudio.pending.forEach { TvKeep.note(app, it.uri) }   // (v2422) «عرض ونقل»: كل القايمة تتنقل
            h.post { try { TvAudio.adoptAt(j.optInt("i", -1)) } catch (e: Throwable) { LogStore.err("TvLink:list", e) } }   // (v2377) مع مكان الأغنية الشغالة
            return ok(JSONObject().put("list", true))
        }
        if (a == "queue") {   // عنوان اللي قبلها واللي بعدها من قايمة الموبايل
            TvAudio.set(j.optString("prev"), j.optString("next"))
            h.post { try { MusicEngine.listeners.forEach { it() } } catch (e: Throwable) { LogStore.err("TvLink:queue", e) } }
            return ok()
        }
        if (a == "art") {   // (v2414 — طلب علي #5) غلاف اتجاب على الموبايل بعد ما القايمة اتبعتت: نحدّثه على طول بدل ما التلفزيون يفضل على القديم
            val u = j.optString("u"); val art = j.optString("art")
            if (u.isNotBlank()) {
                if (art.startsWith("http")) TvAudio.arts[u] = art else TvAudio.arts.remove(u)
                h.post { try { MusicEngine.listeners.forEach { it() } } catch (_: Throwable) {} }
            }
            return ok()
        }
        if (a != "state" && a != "lyrics" && a.isNotEmpty()) {
            if (dup(j.optString("cid"))) return ok(JSONObject().put("dup", true))
            h.post {
                try {
                    when (a) {
                        "toggle" -> MusicEngine.toggle()
                        "next" -> MusicEngine.step(1)
                        "prev" -> MusicEngine.step(-1)
                        "seekto" -> MusicEngine.seekTo(j.optLong("v").toInt().coerceAtLeast(0))
                        "seek" -> MusicEngine.seekTo((MusicEngine.posMs + j.optLong("v").toInt()).coerceIn(0, MusicEngine.durMs.coerceAtLeast(0)))
                        "shuffle" -> MusicEngine.toggleShuffle()
                        "mode" -> MusicEngine.cycleMode()
                    }
                } catch (e: Throwable) { LogStore.err("TvLink:music", e) }
            }
            try { Thread.sleep(80L) } catch (_: Exception) {}
        }
        val t = MusicEngine.current ?: return ok(JSONObject().put("none", true))
        val lr = try { LyricsEngine.cached(app, t, LyricsEngine.mode()) } catch (_: Throwable) { null }
        if (a == "lyrics") {
            val txt = lr?.lines?.joinToString("\n") { it.text } ?: ""
            return ok(JSONObject().put("lyrics", txt))
        }
        val pos = MusicEngine.posMs.toLong()
        val line = lr?.lines?.lastOrNull { it.start * 1000.0 <= pos }?.text ?: ""
        val want = TvAudio.want; TvAudio.want = 0
        return ok(JSONObject().put("st", JSONObject()
            .put("title", t.title).put("artist", t.artist).put("pos", pos).put("dur", MusicEngine.durMs.toLong())
            .put("playing", MusicEngine.isPlaying).put("shuffle", MusicEngine.shuffle).put("mode", MusicEngine.mode)
            .put("line", line).put("haslyr", lr != null && lr.lines.isNotEmpty()).put("want", want)))
    }

    /** (v519) تاتش باد: mv / tap / long / scroll (dx, dy نسبة من حجم التاتش باد) */
    /** (v646) مزامنة المتصفح من الموبايل: nav / scroll / tap / end — بتتنفّذ على الـUI thread */
    private fun coSurf(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        h.post { try { CoSurf.recv(j) } catch (e: Throwable) { LogStore.err("TvLink:cosurf", e) } }
        return ok()
    }

    private fun ptrCmd(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val op = j.optString("op")
        if (op.isEmpty()) return err(403, "empty")
        TvInput.ptr(op, j.optDouble("dx", 0.0).toFloat(), j.optDouble("dy", 0.0).toFloat())
        return ok(JSONObject().put("ctx", TvInput.context()).put("acc", TvAccess.connected))
    }

    /** (v522) افتح شاشة من لانشر التلفزيون (home / youtube / browser / sd / int) */
    fun showTv(w: String): Boolean {
        val a = app
        return try {
            a.startActivity(Intent(a, TvActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("tv_show", w))
            true
        } catch (e: Throwable) { LogStore.err("TvLink:show", e); false }
    }

    private val sleepRun = Runnable {
        try {
            showTv("home")
            if (!TvAccess.global(8)) notice("😴 مؤقت النوم خلص — اقفل التلفزيون من الريموت")   // 8 = GLOBAL_ACTION_LOCK_SCREEN
        } catch (e: Throwable) { LogStore.err("TvLink:sleep", e) }
    }

    /** (v522) مؤقت نوم: بعد N دقيقة يرجع للرئيسية ويقفل الشاشة (لو إمكانية الوصول شغّالة). 0 = إلغاء */
    fun setSleep(min: Int) {
        h.removeCallbacks(sleepRun)
        if (min > 0) { h.postDelayed(sleepRun, min * 60_000L); notice("😴 مؤقت النوم: $min دقيقة") } else notice("مؤقت النوم اتلغى")
    }

    /** (v662) صوت التلفزيون الحالي 0..100 (بيتبعت في /ping عشان سلايدر الريموت يبدأ من الصوت الحقيقي) */
    private fun sysVolPct(): Int = try {
        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val mx = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        Math.round(am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / mx).coerceIn(0, 100)
    } catch (_: Throwable) { -1 }

    /** أوامر الصوت والتشغيل — بتتنفّذ على الـUI thread */
    fun exec(c: String) {
        h.post {
            try {
                val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                when (c) {
                    "vol_up" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    "vol_down" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    "mute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
                    "playpause" -> { if (!PlayerHub.remoteToggle()) { if (MusicEngine.isPlaying) MusicEngine.pause() else MusicEngine.resume() } }
                    "open_yt" -> showTv("youtube")
                    "open_browser" -> showTv("browser")
                    "open_sd" -> showTv("sd")
                    "open_int" -> showTv("int")
                    "open_settings" -> showTv("settings")
                    "mic" -> showTv("mic")
                    "power" -> { if (!TvAccess.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)) notice("⚠ زرار الباور محتاج تفعّل «إمكانية الوصول» لـ Subtitler") }
                    else -> if (c.startsWith("sleep:")) setSleep(c.substring(6).toIntOrNull() ?: 0)
                        else if (c.startsWith("bri_set:")) {   // (v817) سلايدر السطوع في الريموت: نسبة مطلقة 0..100 — سطوع النظام الحقيقي (+ تعتيم برمجي لو متفعّل/الإذن ناقص)
                            val p = (c.substring(8).toIntOrNull() ?: -1).coerceIn(-1, 100)
                            if (p >= 0) {
                                val m = TvBright.set(app, p)
                                if (m == "none") notice("⚠ السطوع محتاج إذن «تعديل إعدادات النظام» (أو العرض فوق التطبيقات) لـ Joyboy على التلفزيون", 4500L)
                            }
                        }
                        else if (c.startsWith("bri_soft:")) TvBright.setSoft(app, c.substring(9) == "1")   // (v817) زرار 🌙
                        else if (c.startsWith("vol_set:")) {   // (v662) سلايدر الصوت في الريموت: نسبة مطلقة 0..100
                            val p = (c.substring(8).toIntOrNull() ?: -1).coerceIn(-1, 100)
                            if (p >= 0) {
                                val mx = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(p * mx / 100f).coerceIn(0, mx), 0)
                            }
                        }
                }
            } catch (e: Throwable) { LogStore.err("TvLink:exec", e) }
        }
    }

    // ===== فتح لينك على التلفزيون =====
    /** (v542) فتح رابط من BrainRpc ("load") — نفس مسار /open */
    fun openJson(j: JSONObject): Boolean =
        open(HttpReq("POST", "/open", emptyMap(), emptyMap(), j.toString().toByteArray(Charsets.UTF_8), "")).code == 200

    private fun open(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val u = j.optString("url").trim()
        var startMs = j.optLong("startms", 0L)   // (v543) كمّل من نفس المكان
        if (startMs < 0L) { startMs = 0L; StartFresh.arm() }   // (v1056) الموبايل اختار «ابدأ من جديد» ← تجاهل التقدّم المحفوظ هنا
        // (v1975) لوج خطوة بخطوة: اللي وصل التلفزيون فعلاً (من غير توكنات — بنقصّ الرابط)
        LogStore.add("📺 /open ← " + u.take(180) + " · how=" + j.optString("how").ifBlank { "auto" } + " · title=" + j.optString("title").take(60))
        if (u.startsWith("tv://", true)) return openLocal(u.substring(5).trim(), startMs)   // (v543 م3) فيديو من مكتبة التلفزيون
        if (!(u.startsWith("http://", true) || u.startsWith("https://", true))) { LogStore.add("📺 /open ✕ رابط مش مقبول: " + u.take(90)); return err(403, "badurl") }
        TvAudio.set("", "")
        val title = j.optString("title")
        val visible = top?.get() != null
        val how = j.optString("how").ifBlank { Links.AUTO }   // (v532) video / video_tr / audio / web (الافتراضي auto)
        val lref = j.optString("ref"); val lua = j.optString("ua"); val lck = j.optString("cookie")   // (v533)
        val lpage = j.optString("page")   // (v820)
        // (v1975) بنستنى نتيجة حقيقية من خيط الواجهة (فتح المشغّل ولا لأ) بدل ما نرجّع 200 على طول — الإشعار على الموبايل بقى يعتمد عليها
        val out = arrayOfNulls<JSONObject>(1)
        val latch = java.util.concurrent.CountDownLatch(1)
        h.post {
            var started = false; var why = ""
            try {
                val a = top?.get()
                // (v532) لو التركيز على خانة بحث (كيبورد ظاهر): نشيل التركيز ونقفل الكيبورد الأول، ونفتح من الأكتيفيتي الظاهرة نفسها بدل context التطبيق
                if (a != null) {
                    try {
                        (a.currentFocus as? android.widget.EditText)?.let { e ->
                            e.clearFocus()
                            (a.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(e.windowToken, 0)
                        }
                    } catch (_: Throwable) {}
                }
                // (v570) على التلفزيون: يوتيوب/لينك مصطاد بيفتح المشغّل على طول (من غير صفحة يوتيوب الكبيرة)، والخروج بيرجّع للصفحة اللي كنت فيها
                if (DeviceUi.isTv(app) && TvDirect.tryOpen(a ?: app, u, how, title, lref, lua, lck, startMs, lpage)) {
                    started = true
                    LogStore.add("📺 /open ✓ TvDirect فتح المشغّل مباشرة · how=" + how + " · cast=" + CastCache.isCast(u))
                } else {
                    val ni = Intent(a ?: app, MainActivity::class.java)
                        .addFlags((if (a == null) Intent.FLAG_ACTIVITY_NEW_TASK else 0) or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(Links.EX_URL, u).putExtra(Links.EX_HOW, how).putExtra(Links.EX_TITLE, title)
                    if (lref.isNotEmpty() || lua.isNotEmpty() || lck.isNotEmpty()) ni.putExtra("link_ref", lref).putExtra("link_ua", lua).putExtra("link_cookie", lck)
                    if (lpage.isNotEmpty()) ni.putExtra("link_page", lpage)   // (v820)
                    if (startMs > 0L) ni.putExtra("link_startms", startMs)
                    (a ?: app).startActivity(ni)
                    started = true
                    LogStore.add("📺 /open ✓ MainActivity اتفتحت (مسار قديم) · how=" + how)
                }
            } catch (e: Throwable) { why = e.javaClass.simpleName + ": " + (e.message ?: ""); LogStore.err("TvLink:open", e) }
            out[0] = JSONObject().put("started", started).put("visible", visible).apply { if (why.isNotEmpty()) put("why", why) }
            latch.countDown()
        }
        try { latch.await(3000, java.util.concurrent.TimeUnit.MILLISECONDS) } catch (_: Throwable) {}
        val o = out[0] ?: run { LogStore.add("📺 /open ✕ مهلة: خيط الواجهة مردّش"); return err(409, "timeout") }
        if (!o.optBoolean("started")) { LogStore.add("📺 /open ✕ ما فتحش: " + o.optString("why")); return HttpRes.json(o.put("ok", false).put("err", "launch").toString(), 409) }
        return ok(o)
    }

    /** (v558) الموبايل مسح سجل المتصفح/يوتيوب عنده ← نمسح المقابل على التلفزيون: آخر المشغّلة (اللينكات بس مش ملفات الجهاز) + السجل العام + سجل المتصفح */
    private fun clearHist(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        fun isYt(x: Recent) = x.id.startsWith("yt:") || Links.ytId(x.url) != null
        when (j.optString("what")) {
            "browser" -> clearBrowserHist()
            "all" -> { PlayTarget.wipeWatchHistory(app); clearBrowserHist() }   // (v810) 🚨 من الموبايل: سجل المشاهدة كله على التلفزيون
            "yt" -> {
                Recents.dropWhere(app) { isYt(it) }
                PubHistory.clear("v", "youtube")
                try { YtHistory.clear(app) } catch (e: Throwable) { LogStore.err("TvLink:clearYt", e) }
            }
            else -> return err(403, "what")
        }
        h.post { TvActivity.live?.get()?.onRemoteCleared() }
        return ok()
    }

    /** (v649) مسح سجل المتصفح + الفيديوهات اللي اتشغّلت منه (مشترك بين 🚨 الموبايل وزرار المسح) */
    fun clearBrowserHist() {
        try {
            Recents.dropWhere(app) { it.uri.isEmpty() && it.url.isNotEmpty() && !(it.id.startsWith("yt:") || Links.ytId(it.url) != null) }
            PubHistory.clear("v", "browser")
            try { BrowserStore.clearHistory(app) } catch (e: Throwable) { LogStore.err("TvLink:clearBr", e) }
            h.post { TvActivity.live?.get()?.onRemoteCleared() }
        } catch (e: Throwable) { LogStore.err("TvLink:clearBrH", e) }
    }

    /** (v678) آخر الفيديوهات المشغّلة على التلفزيون (نفس ترتيب رئيسية التلفزيون) — الموبايل بيعرضها جنب قايمته */
    private fun recentList(): HttpRes {
        val l = try { Recents.merged(app, 60) } catch (_: Exception) { emptyList() }   // (v712) + سجل المشاهدة
        val a = JSONArray()
        for (r in l.take(60)) a.put(JSONObject().put("id", r.id).put("title", r.title.ifBlank { Recents.titleOf(r.id) })
            .put("pos", r.posSec).put("dur", r.durSec).put("yt", Recents.ytIdOf(r) != null).put("ytid", Recents.ytIdOf(r) ?: "").put("local", r.uri.isNotEmpty()))
        return ok(JSONObject().put("items", a))
    }

    /** (v678) تشغيل عنصر من آخر المشغّلة (بالـid) — نفس سلوك الدوسة عليه في رئيسية التلفزيون */
    private fun recentPlay(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val id = j.optString("id")
        val found: Recent? = try { Recents.merged(app, 80).firstOrNull { x -> x.id == id } } catch (_: Exception) { null }
        val rc: Recent = found ?: return err(404, "nf")
        val yid = Recents.ytIdOf(rc)
        when {
            rc.uri.isNotEmpty() -> h.post {
                try {
                    val a = top?.get()
                    val ni = PlayerLauncher.intent(a ?: app)
                        .addFlags((if (a == null) Intent.FLAG_ACTIVITY_NEW_TASK else 0) or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        .setData(android.net.Uri.parse(rc.uri))
                        .putExtra("landscape", true).putExtra("fresh", false).putExtra("nosub", false).putExtra("autotr", false).putExtra("ask", false)
                    (a ?: app).startActivity(ni)
                } catch (e: Throwable) { LogStore.err("TvLink:recentPlay", e) }
            }
            yid != null -> openJson(JSONObject().put("url", MtYt.watchUrl(yid)).put("title", rc.title).put("how", Links.VIDEO))
            rc.url.isNotEmpty() -> openJson(JSONObject().put("url", rc.url).put("title", rc.title).put("how", Links.VIDEO))
            else -> return err(404, "nf")
        }
        return ok(JSONObject().put("title", rc.title))
    }

    /** (v543 م3) tv://<id> ← فيديو من مكتبة التلفزيون نفسه: يفتح المشغّل على ملفه (الترجمة بإيد الشخص، مش أوتوماتيك) */
    private fun openLocal(key: String, startMs: Long): HttpRes {
        val item = BrainRpc.findVideo(app, key)
        // (v1975) لوج: الـid اللي وصل + نتيجة البحث في مكتبة التلفزيون (الاسم والـuri اللي المشغّل هيفتحه)
        LogStore.add("📺 /open tv://" + key + " · findVideo=" + (item?.let { it.name + " · " + it.uri.take(140) } ?: "مش موجود في مكتبة التلفزيون"))
        if (item == null) return err(404, "nf")
        val visible = top?.get() != null
        val res = BooleanArray(1); var why = ""
        val latch = java.util.concurrent.CountDownLatch(1)
        h.post {
            try {
                val a = top?.get()
                val ni = PlayerLauncher.intent(a ?: app)
                    .addFlags((if (a == null) Intent.FLAG_ACTIVITY_NEW_TASK else 0) or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .setData(android.net.Uri.parse(item.uri))
                    .putExtra("landscape", item.landscape).putExtra("fresh", false).putExtra("nosub", false).putExtra("autotr", false).putExtra("ask", false)
                if (startMs > 0L) ni.putExtra("startms", startMs)
                (a ?: app).startActivity(ni)
                res[0] = true
                LogStore.add("📺 /open tv://" + key + " ✓ المشغّل اتفتح · uri=" + item.uri.take(140))
            } catch (e: Throwable) { why = e.javaClass.simpleName + ": " + (e.message ?: ""); LogStore.err("TvLink:openLocal", e) }
            latch.countDown()
        }
        try { latch.await(3000, java.util.concurrent.TimeUnit.MILLISECONDS) } catch (_: Throwable) {}
        if (!res[0]) {
            LogStore.add("📺 /open tv://" + key + " ✕ ما فتحش: " + why.ifBlank { "مهلة — خيط الواجهة مردّش" })
            return HttpRes.json(JSONObject().put("ok", false).put("err", "launch").put("why", why).toString(), 409)
        }
        return ok(JSONObject().put("visible", visible).put("title", item.title).put("started", true))
    }

    private fun typeText(r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val t = j.optString("text")
        if (t.isEmpty() && (j.optBoolean("search") || !j.has("text"))) return err(403, "empty")
        TypeServer.lastText = t; TypeServer.lastAt = System.currentTimeMillis()
        if (j.optBoolean("search")) {   // (v533) بحث من الريموت: اخرج من أي شاشة وابحث في شريط بحث اللانشر
            h.post {
                try { app.startActivity(Intent(app, TvActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("tv_show", "search").putExtra("tv_q", t)) }
                catch (e: Throwable) { LogStore.err("TvLink:search", e) }
            }
            return ok()
        }
        // (v596) كتابة فعلية: خانة في برنامجنا ← بنكتب فيها مباشرة، وغير كده بإمكانية الوصول (أي تطبيق)
        val typed = typeInApp(t) || TvAccess.typeText(t)
        if (typed) notice("⌨ " + t.take(40), 1600L) else notice("⌨ وصل نص من الموبايل — مفيش خانة كتابة مفتوحة", 2600L)
        return ok(JSONObject().put("typed", typed))
    }

    /** (v596) بيكتب في EditText المركّز عليها في الشاشة الظاهرة من البرنامج (على خيط الواجهة، مهلة 1.5 ثانية) */
    private fun typeInApp(t: String): Boolean {
        val a = top?.get() ?: return false
        val res = BooleanArray(1)
        val l = java.util.concurrent.CountDownLatch(1)
        h.post {
            try {
                val f = a.currentFocus
                if (f is android.widget.EditText) { f.setText(t); f.setSelection(f.text.length); res[0] = true }
            } catch (_: Throwable) {}
            l.countDown()
        }
        try { l.await(1500, java.util.concurrent.TimeUnit.MILLISECONDS) } catch (_: InterruptedException) {}
        return res[0]
    }

    // ===== نقل مفاتيح المحرك من الموبايل =====
    private fun keys(r: HttpReq, rm: Remote): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val side = j.optString("side", "")   // (v2417) مفاتيح محرك بعينه: بتتضاف ومابتمسحش
        if (side.isNotEmpty()) {
            val sp = EngineRegistry.byId(side) ?: return err(403, "unknown_engine")
            for ((wire, key) in sp.syncKeyFields) { val v = j.optString(wire); if (v.isNotBlank()) Cfg.put(key, v) }
            return ok()
        }
        var n = 0
        // (v2374 — طلب علي) حمولة من غير ولا مفتاح ماتمسحش مفاتيح التلفزيون المحفوظة
        val noKeys = listOf("keys", "backup", "extra").all { j.optString(it).isBlank() }
        val place = !noKeys && j.optBoolean("place")   // (v529) النسخة الجديدة من الموبايل: أماكن المفاتيح بتتبدّل بالكامل حتى لو فاضية
        val eng = j.optString("engine", "")
        if (eng.isNotEmpty()) {   // (v1519) W1: حمولة محددة المحرك — محرك غير مسجّل = رفض، وكل حقل بيتكتب بمخطط المحرك المعلن بس
            val p = EngineRegistry.byId(eng) ?: return err(403, "unknown_engine")
            val wire = EngineRegistry.syncFieldMap()
            for (f in RemoteClient.KEY_FIELDS) {
                if (!j.has(f)) continue
                val target = p.syncKeyFields[f] ?: f.takeIf { it !in wire }   // مملوك لمحرك تاني = يتجاهل خالص
                if (target == null) continue
                val v = j.optString(f)
                if (v.isNotBlank()) { Cfg.put(target, v); n++ }
                else if (place && f in RemoteClient.PLACE_FIELDS) {
                    Cfg.put(target, when (f) { "nmain", "nback" -> "0"; "keymodes" -> "[]"; else -> "" }); n++
                }
            }
        } else for (f in RemoteClient.KEY_FIELDS) {   // (v522) legacy (موبايل قديم من غير engine): القايمة البيضاء + توجيه المالك القديم
            if (!j.has(f)) continue
            val v = j.optString(f)
            if (v.isNotBlank()) { Cfg.put(EngineRegistry.syncFieldMap()[f] ?: f, v); n++ }   // (v1517) R4: حقول المفاتيح تتكتب في مساحة محركها
            else if (place && f in RemoteClient.PLACE_FIELDS) {
                Cfg.put(EngineRegistry.syncFieldMap()[f] ?: f, when (f) { "nmain", "nback" -> "0"; "keymodes" -> "[]"; else -> "" }); n++
            }
        }
        val subsRaw = j.optString("ytsubs")   // (v2345)
        if (subsRaw.isNotBlank()) try {
            val added = YtStore.merge(YtStore.SUBS, subsRaw)
            if (added > 0) { RailCache.clearSubs(); LogStore.add("📺 وصلت اشتراكات من الموبايل: +$added قناة"); try { YtAccount.onSynced?.invoke() } catch (_: Throwable) {} }
            n++
        } catch (e: Throwable) { LogStore.err("TvLink:subs", e) }
        if (n == 0) return err(403, "empty")
        try { KeyVault.save(app) } catch (_: Throwable) {}
        h.post { try { KeysSync.reload?.invoke() } catch (_: Throwable) {} }
        h.post { try { KeysSync.confChanged?.invoke() } catch (_: Throwable) {} }   // (v1603) المحرك الشغّال يشوف المفاتيح الجديدة فورًا — كان بيفضل على لقطة قديمة («مفيش مفاتيح» رغم إنها وصلت)   // (v529) لو شاشة الإعدادات مفتوحة على التلفزيون: تتحدّث بالقيم الجديدة بدل ما تكتب القديم فوقها
        notice("🔑 وصلت مفاتيح ${EngineRegistry.nm} من «" + rm.name + "»")
        return ok(JSONObject().put("n", n))
    }

    // ===== تحديث من الموبايل =====
    private fun offer(r: HttpReq, rm: Remote): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val ver = j.optLong("ver"); val url = j.optString("url"); val vname = j.optString("vname")
        if (!url.startsWith("http://", true)) return err(403, "badurl")
        val force = j.optBoolean("force")
        if (force) { if (ver < LinkVer.code(app)) return err(403, "older") }   // (v521) الإجباري بيعدّي نفس النسخة (إعادة تثبيت) بس أندرويد مبيسمحش بنزول لنسخة أقدم
        else if (ver <= LinkVer.code(app)) return err(403, "not_newer")
        if (!force && j.optBoolean("auto") && ver == declinedVer) return err(403, "declined")
        pendingOffer = Offer(ver, vname, url, rm.name, force, j.optLong("size", 0L))   // (v563) size = حجم الملف عند الموبايل
        val a = top?.get()
        h.post { val t = top?.get(); if (t != null && t !is LaunchRemoteActivity && t !is SendToTvActivity) offerIfAny(t) else offerOverlay() }   // (v525) أي شاشة (مشغّل/متصفح/يوتيوب…) أو تطبيق تاني قدّام
        return ok(JSONObject().put("shown", a != null || TvAccess.connected || canOverlay()))
    }

    private fun offerIfAny(a: Activity) {
        val o = pendingOffer ?: return
        if (offerShowing || a.isFinishing || a.isDestroyed) return
        if (if (o.force) o.ver < LinkVer.code(app) else o.ver <= LinkVer.code(app)) { pendingOffer = null; return }
        // (v1710 — بطلب علي) التلفزيون ميحدّثش من نفسه أبدًا: سؤال «في نسخة أحدث متاحة — هل تريد التحديث؟» نعم/لا، والتنزيل/التثبيت على «نعم» بس
        // (كان من v573 بيبدأ على طول من غير سؤال). «لا» على عرض أوتوماتيك بتمنع إعادة سؤال نفس النسخة، والإجباري من الموبايل بيسأل تاني عادي
        offerShowing = true
        GAlert(a).setTitle("⬆ تحديث التلفزيون")
            .setMessage("في نسخة أحدث متاحة" + (if (o.vname.isNotBlank()) " («" + o.vname + "»)" else "") + " — هل تريد التحديث؟")
            .setPositiveButton("نعم") { _, _ -> offerShowing = false; pendingOffer = null; try { TvUpdate.download(a, o) } catch (e: Throwable) { LogStore.err("TvLink:updGo", e) } }
            .setNegativeButton("لا") { _, _ -> offerShowing = false; pendingOffer = null; if (!o.force) declineOffer(o) }
            .setOnCancelListener { offerShowing = false }   // رجوع من غير إجابة: العرض يفضل معلّق لأول شاشة جاية
            .show()
    }

    /** (v573) الإلغاء من شاشة التنزيل (غير الإجباري) ← العرض الأوتوماتيك لنفس النسخة ما يرجعش تاني */
    fun declineOffer(o: Offer) { declinedVer = o.ver }

    private fun canOverlay(): Boolean = try { android.os.Build.VERSION.SDK_INT >= 26 && android.provider.Settings.canDrawOverlays(app) } catch (_: Throwable) { false }

    /** (v525) تطبيق تاني شغّال قدّام (مفيش شاشة من برنامجنا): نافذة فوق كل حاجة بإمكانية الوصول أو صلاحية العرض فوق التطبيقات */
    private fun offerOverlay() {
        // (v573) علّم العرض «موافَق» وافتح شاشة التلفزيون؛ أول شاشة تفتح (offerIfAny) بتسأل المستخدم نعم/لا (v1710) قبل أي تنزيل
        val o = pendingOffer ?: return
        if (o.accepted) return
        if (!(TvAccess.connected || canOverlay())) return
        o.accepted = true
        try {
            app.startActivity(Intent(app, TvActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        } catch (e: Throwable) { LogStore.err("TvLink:overlayOpen", e) }
    }
}
