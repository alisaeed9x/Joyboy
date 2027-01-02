package com.tttt.subtitler

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * (v518) جانب الموبايل من «ريموت التلفزيون»:
 *  اكتشاف تلقائي (عنوان محفوظ ← بحث UDP ← مسح الشبكة) · اقتران (بكود 5 أرقام يظهر على التلفزيون) ·
 *  اتصال بنبضة كل 4 ثواني وإعادة اتصال تلقائية · أوامر (صوت/تشغيل) · إرسال لينك/نص/مفاتيح المحرك · عرض تحديث (الموبايل بيوزّع الـAPK بتاعه).
 */
/** (v2214) عناوين الشبكة المحلية بس — من غير داتا الموبايل والـVPN. واجهة الهوت سبوت اسمها ap0/swlan0 مش wlan */
object Lan {
    private val LOCAL = listOf("wlan", "eth", "ap", "swlan", "softap", "wl", "rndis", "usb", "bt-pan")
    private val NEVER = listOf("rmnet", "ccmni", "pdp", "wwan", "tun", "ppp", "v4-", "clat", "rev_rmnet", "r_rmnet", "dummy", "ipsec", "seth", "sit", "lo")
    private fun scan(): Pair<List<String>, List<String>> {
        val good = ArrayList<String>(); val other = ArrayList<String>()
        try {
            val ifs = NetworkInterface.getNetworkInterfaces()
            while (ifs != null && ifs.hasMoreElements()) {
                val ni = ifs.nextElement()
                val nm = (ni.name ?: "").lowercase()
                if (NEVER.any { nm.startsWith(it) }) continue
                val addrs = ni.inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a.isLoopbackAddress || a !is java.net.Inet4Address || !a.isSiteLocalAddress) continue
                    val ip = a.hostAddress ?: continue
                    if (LOCAL.any { nm.startsWith(it) }) good.add(ip) else other.add(ip)
                }
            }
        } catch (_: Exception) {}
        return good to other
    }
    fun ips(): List<String> { val (g, o) = scan(); return g + o }
    fun ip(): String = ips().firstOrNull() ?: ""
    /** فيه واي فاي أو هوت سبوت شغّال */
    fun hasLocal(): Boolean = scan().first.isNotEmpty()
}

object RemoteClient {
    class Tv(val id: String, var name: String, var ip: String, var port: Int, var token: String)
    class Found(val id: String, val name: String, val ip: String, val port: Int, val ver: Long, val needCode: Boolean)
    enum class St { IDLE, CONNECTING, CONNECTED, LOST }

    @Volatile var state = St.IDLE
        private set
    @Volatile var current: Tv? = null
        private set
    @Volatile var tvVer = 0L
        private set
    @Volatile var tvVName = ""
        private set
    @Volatile var lastError = ""
        private set
    /** (v519) إيه اللي ظاهر على التلفزيون (home/player/browser/app/other) وهل خدمة «إمكانية الوصول» شغّالة عليه */
    @Volatile var tvCtx = ""
        private set
    /** (v662) صوت التلفزيون 0..100 (من /ping) أو -1 لو مش معروف */
    @Volatile var tvVol = -1
    @Volatile var tvBri = -1          // (v817) سطوع التلفزيون الحالي 0..100
    @Volatile var tvBriMode = ""      // sys / soft / sys+soft / none
    @Volatile var tvBriSoft = false   // التعتيم البرمجي الإضافي شغّال؟
    @Volatile var tvAcc = false
        private set

    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private var appRef: Context? = null
    @Volatile private var loopGen = 0
    @Volatile private var autoOffered = false

    internal fun app(): Context = appRef ?: throw IllegalStateException("RemoteClient not initialised")

    fun init(ctx: Context) {
        appRef = ctx.applicationContext
        try { Cfg.ensure(ctx.applicationContext) } catch (_: Throwable) {}
    }

    fun addListener(l: () -> Unit) { listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun fire() { main.post { for (l in listeners) try { l() } catch (_: Throwable) {} } }

    // ===== هوية الموبايل والتلفزيونات المقترنة =====
    fun phoneId(): String {
        var id = Cfg.str("tvlink_phone_id", "")
        if (id.isBlank()) { val b = ByteArray(8); SecureRandom().nextBytes(b); id = b.joinToString("") { String.format("%02x", it) }; Cfg.put("tvlink_phone_id", id) }
        return id
    }

    fun phoneName(): String {
        val n = Cfg.str("tvlink_phone_name", "")
        if (n.isNotBlank()) return n
        val m = try { Build.MODEL ?: "" } catch (_: Throwable) { "" }
        return if (m.isBlank()) "موبايل" else m
    }

    fun pairedList(): List<Tv> {
        val out = ArrayList<Tv>()
        try {
            val a = JSONArray(Cfg.str("tvlink_tvs", "[]"))
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val id = o.optString("id"); val tk = o.optString("token")
                if (id.isNotBlank() && tk.isNotBlank()) out.add(Tv(id, o.optString("name", "تلفزيون"), o.optString("ip"), o.optInt("port", TvLink.PORT), tk))
            }
        } catch (_: Throwable) {}
        return out
    }

    @Synchronized fun saveTv(tv: Tv) {
        val all = pairedList().filter { it.id != tv.id }.toMutableList()
        all.add(tv)
        persist(all)
    }

    private fun persist(all: List<Tv>) {
        val a = JSONArray()
        for (t in all) a.put(JSONObject().put("id", t.id).put("name", t.name).put("ip", t.ip).put("port", t.port).put("token", t.token))
        Cfg.put("tvlink_tvs", a.toString())
    }

    fun lastTv(): Tv? {
        val all = pairedList()
        val last = Cfg.str("tvlink_last", "")
        return all.firstOrNull { it.id == last } ?: all.firstOrNull()
    }

    fun forget(ctx: Context, id: String) {
        if (current?.id == id) disconnect(ctx)
        persist(pairedList().filter { it.id != id })
        fire()
    }

    // ===== HTTP =====
    private fun call(ip: String, port: Int, path: String, body: String?, token: String, ms: Int = 3000, manual: Boolean = false): Pair<Int, String> {
        var c: HttpURLConnection? = null
        return try {
            c = URL("http://$ip:$port$path").openConnection() as HttpURLConnection
            c.connectTimeout = ms; c.readTimeout = ms; c.useCaches = false
            if (token.isNotEmpty()) c.setRequestProperty("X-Token", token)
            c.setRequestProperty("X-Ver", LinkVer.code(app()).toString())
            c.setRequestProperty("X-Name", URLEncoder.encode(phoneName(), "UTF-8"))
            if (manual) c.setRequestProperty("X-Manual", "1")
            if (body != null) {
                c.requestMethod = "POST"; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            val ins = if (code in 200..299) c.inputStream else c.errorStream
            val txt = if (ins != null) ins.use { String(it.readBytes(), Charsets.UTF_8) } else ""
            Pair(code, txt)
        } catch (e: Exception) { Pair(-1, e.message ?: "") } finally { try { c?.disconnect() } catch (_: Exception) {} }
    }

    // ===== عناوين الشبكة =====
    private fun lanIp(): String = Lan.ip()

    /** عنوان الموبايل اللي التلفزيون يقدر يوصله (نفس الشبكة الفرعية) */
    internal fun ipTowards(tvIp: String): String {
        val pre = tvIp.substringBeforeLast('.', "")
        try {
            val ifs = NetworkInterface.getNetworkInterfaces()
            while (ifs.hasMoreElements()) {
                val addrs = ifs.nextElement().inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a.isLoopbackAddress || a !is java.net.Inet4Address) continue
                    val ip = a.hostAddress ?: continue
                    if (pre.isNotEmpty() && ip.startsWith("$pre.")) return ip
                }
            }
        } catch (_: Exception) {}
        return lanIp()
    }

    // ===== الاكتشاف التلقائي =====
    private fun parseFound(txt: String, ip: String): Found? = try {
        val j = JSONObject(txt)
        if (j.optString("app") != "subtitler-tv") null
        else Found(j.optString("id"), j.optString("name", "تلفزيون"), ip, j.optInt("port", TvLink.PORT), j.optLong("ver"), j.optBoolean("needCode"))
    } catch (_: Exception) { null }

    /** بحث عن تلفزيونات Subtitler على نفس الواي فاي: بث UDP أولًا، ولو مالقاش يمسح الشبكة. (بيتنادى من thread خلفي) */
    fun discover(ms: Long = 4000L): List<Found> {
        val found = ConcurrentHashMap<String, Found>()
        val t0 = System.currentTimeMillis()
        // (v2214) كل الشبكات المحلية: الواي فاي و/أو الهوت سبوت بتاع الموبايل
        val myIps = Lan.ips()
        val bases = myIps.map { it.substringBeforeLast('.', "") }.filter { it.isNotEmpty() }.distinct()
        val udp = Thread {
            var s: DatagramSocket? = null
            try {
                s = DatagramSocket()
                s.broadcast = true; s.soTimeout = 300
                val msg = "SUBTV?".toByteArray(Charsets.UTF_8)
                val targets = ArrayList<InetAddress>()
                try { targets.add(InetAddress.getByName("255.255.255.255")) } catch (_: Exception) {}
                for (base in bases) try { targets.add(InetAddress.getByName("$base.255")) } catch (_: Exception) {}
                val buf = ByteArray(1024)
                var lastSend = 0L
                while (System.currentTimeMillis() - t0 < ms) {
                    val now = System.currentTimeMillis()
                    if (now - lastSend > 800) { lastSend = now; for (t in targets) try { s.send(DatagramPacket(msg, msg.size, t, TvLink.UDP_PORT)) } catch (_: Exception) {} }
                    try {
                        val p = DatagramPacket(buf, buf.size)
                        s.receive(p)
                        val f = parseFound(String(p.data, 0, p.length, Charsets.UTF_8), p.address.hostAddress ?: "")
                        if (f != null && f.id.isNotEmpty()) found[f.id] = f
                    } catch (_: SocketTimeoutException) {}
                }
            } catch (_: Exception) {} finally { try { s?.close() } catch (_: Exception) {} }
        }
        udp.isDaemon = true; udp.start()
        // لو البث ما لقاش حاجة في 1.2 ثانية: مسح الشبكة /24 (بيشتغل حتى لو الراوتر بيمنع البث)
        while (System.currentTimeMillis() - t0 < 1200 && found.isEmpty()) try { Thread.sleep(100) } catch (_: InterruptedException) {}
        if (found.isEmpty() && bases.isNotEmpty()) {
            val ex = Executors.newFixedThreadPool(40 * bases.size.coerceAtMost(3))
            for (i in 1..254) for (base in bases) {
                val ip = "$base.$i"
                if (ip in myIps) continue
                ex.execute {
                    if (found.isNotEmpty()) return@execute
                    val (c, t) = call(ip, TvLink.PORT, "/hello", null, "", 450)
                    if (c == 200) { val f = parseFound(t, ip); if (f != null && f.id.isNotEmpty()) found[f.id] = f }
                }
            }
            ex.shutdown()
            val left = ms - (System.currentTimeMillis() - t0)
            try { ex.awaitTermination(left.coerceAtLeast(500L), TimeUnit.MILLISECONDS) } catch (_: InterruptedException) {}
            ex.shutdownNow()
        }
        try { udp.join(500) } catch (_: InterruptedException) {}
        return found.values.toList()
    }


    /** فحص سريع للعنوان المحفوظ قبل البحث الكامل */
    fun probe(tv: Tv): Boolean {
        val (c, t) = call(tv.ip, tv.port, "/hello", null, "", 700)
        if (c != 200) return false
        val f = parseFound(t, tv.ip) ?: return false
        return f.id == tv.id
    }

    /** (v2415) فحص فوري: «متصل» ممكن تكون حالة قديمة، فنتأكد إن التلفزيون بيرد فعلًا */
    fun verify() {
        val tv = current ?: return
        if (state != St.CONNECTED) return
        Thread {
            try {
                if (!probe(tv) && !probe(tv) && state == St.CONNECTED && current?.id == tv.id) {
                    state = St.LOST; lastError = "التلفزيون مابيردش"; fire()
                }
            } catch (e: Throwable) { LogStore.err("RemoteClient:verify", e) }
        }.also { it.isDaemon = true }.start()
    }

    // ===== الاقتران =====
    /** @return التلفزيون المقترن، أو null مع سبب: need_code / locked / رسالة */
    fun pair(f: Found, code: String): Pair<Tv?, String> {
        val body = JSONObject().put("id", phoneId()).put("name", phoneName()).put("code", code).toString()
        var waited = 0
        while (true) {
            val (c, t) = call(f.ip, f.port, "/pair", body, "", 4000)
            if (c == 200) {
                return try {
                    val j = JSONObject(t)
                    val tv = Tv(f.id, j.optString("name", f.name), f.ip, f.port, j.optString("token"))
                    if (tv.token.isBlank()) Pair(null, "رد غير مفهوم") else { saveTv(tv); Pair(tv, "") }
                } catch (_: Exception) { Pair(null, "رد غير مفهوم") }
            }
            if (c == 403 && t.contains("need_code")) return Pair(null, "need_code")
            if (c == 403 && t.contains("locked")) return Pair(null, "locked")
            if (c == 403 && t.contains("rejected")) return Pair(null, "التلفزيون رفض الاقتران")
            if (c == 403 && t.contains("pending") && waited < 36) {   // (v1785 — تدقيق2-1) التلفزيون بيسأل على الشاشة — استنى الرد
                waited += 2
                try { Thread.sleep(2000) } catch (_: InterruptedException) { return Pair(null, "اتلغى") }
                continue
            }
            return Pair(null, if (c < 0) "ما قدرتش أوصل للتلفزيون" else "فشل الاقتران ($c)")
        }
    }

    // ===== الاتصال والنبضة =====
    fun connect(ctx: Context, tv: Tv, manual: Boolean = true, autoOffer: Boolean = true) {
        appRef = ctx.applicationContext
        val gen: Int
        synchronized(this) {
            loopGen++; gen = loopGen
            current = tv; state = St.CONNECTING; lastError = ""; autoOffered = !autoOffer   // (v637) autoOffer=false: دفع التحديث اليدوي هيبعت العرض بنفسه ← ما نبعتش عرض أوتوماتيك قبله
            Cfg.put("tvlink_last", tv.id)
        }
        fire()
        RemoteService.start(ctx.applicationContext)
        Thread { loop(gen, tv, manual) }.also { it.isDaemon = true }.start()
    }

    private fun stopWith(gen: Int, msg: String) {
        synchronized(this) {
            if (gen != loopGen) return
            loopGen++; state = St.IDLE; lastError = msg
        }
        ApkServe.stop()
        fire()
    }

    /** يسحب لوج كراش التلفزيون (لو فيه) ويعرضه على الموبايل */
    private fun pullTvCrash(tv: Tv) {
        try {
            val (c, t) = call(tv.ip, tv.port, "/crash", null, tv.token, 4000, false)
            if (c != 200) return
            val log = JSONObject(t).optString("log")
            if (log.isBlank()) return
            TvCrash.received(app(), log)
            call(tv.ip, tv.port, "/crashack", null, tv.token, 4000, false)
        } catch (e: Throwable) { LogStore.err("RemoteClient:tvCrash", e) }
    }

    /** فحص هادي أول ما التطبيق يفتح، حتى لو مش متوصل (محتاج تلفزيون مقترن وشغّال على نفس الشبكة) */
    fun checkTvCrash(ctx: android.content.Context) {
        val c = ctx.applicationContext
        Thread { try { init(c); val tv = lastTv(); if (tv != null) pullTvCrash(tv) } catch (e: Throwable) { LogStore.err("RemoteClient:tvCrashCheck", e) } }.also { it.isDaemon = true }.start()
    }

    private fun loop(gen: Int, tv: Tv, manual0: Boolean) {
        var manual = manual0
        var fails = 0
        var lastDisc = 0L
        var lastOk = 0L
        while (gen == loopGen) {
            // (v2375 — طلب علي) الواي فاي والهوت سبوت مقفولين = مقطوع فورًا، من غير ما نستنى مهلة النبضة
            if (!Lan.hasLocal()) {
                fails = 2
                if (state != St.LOST) { state = St.LOST; lastError = "الموبايل مش على واي فاي ولا هوت سبوت"; LogStore.add("📺 انقطع: مفيش واي فاي ولا هوت سبوت"); fire() }
                try { TvLogPull.link(app(), false, "مفيش واي فاي ولا هوت سبوت") } catch (_: Throwable) {}
                try { Thread.sleep(1000L) } catch (_: InterruptedException) {}
                continue
            }
            val (c, t) = call(tv.ip, tv.port, "/ping", null, tv.token, 6000, manual)   // (v2374) الشاشة مقفولة = الواي فاي أبطأ في الرد
            if (gen != loopGen) return
            if (c == 200) {   // تشخيص فصل الشاشة المقفولة
                val now = System.currentTimeMillis()
                if (lastOk > 0L && now - lastOk > 15000L) LogStore.add("📺 النبضة للتلفزيون اتأخرت " + (now - lastOk) / 1000L + " ثانية")
                lastOk = now
            } else LogStore.add("📺 نبضة التلفزيون فشلت (" + c + " " + t.take(60) + ")")
            if (c == 200) {
                manual = false; fails = 0
                try {
                    val j = JSONObject(t)
                    tvVer = j.optLong("ver"); tvVName = j.optString("vname")
                    val nm = j.optString("name")
                    if (nm.isNotBlank() && nm != tv.name) { tv.name = nm; saveTv(tv) }
                    parseCtx(j)
                    if (j.optBoolean("crash")) pullTvCrash(tv)
                    if (j.optBoolean("wantlib")) PhoneLib.send(app())   // (v2386) التلفزيون طلب أغاني الموبايل
                    if (j.optBoolean("openbrowser")) android.os.Handler(android.os.Looper.getMainLooper()).post { app().openJoyboyBrowser() }   // (v2374) التلفزيون طلب المتصفح
                    if (j.optBoolean("ytrefresh")) try { MtFeed.maybePush(true) } catch (_: Throwable) {}   // (v929) 🔄 من التلفزيون
                    if (j.optBoolean("ytlogin")) try { MtFeed.onLoginRequest() } catch (_: Throwable) {}   // (v929) التلفزيون طلب تسجيل دخول يوتيوب
                    val mf = j.optString("mfr"); if (mf.isNotBlank()) try { IrTv.saveTvInfo(app(), mf, j.optString("model")) } catch (_: Throwable) {}   // (v809) ماركة وموديل التلفزيون لريموت IR
                } catch (_: Exception) {}
                if (state != St.CONNECTED) {
                    state = St.CONNECTED; lastError = ""; fire()
                    Thread { try { TvSync.pushAllNow() } catch (_: Throwable) {} }.also { it.isDaemon = true }.start()   // (v569) أول ما يتصل: كل إعدادات الموبايل (والمفاتيح) تتطبّق على التلفزيون
                    try { MtFeed.maybePush(true) } catch (_: Throwable) {}   // (v929) فيديوهات MeeTube (اشتراكات + رئيسية) لصف يوتيوب على التلفزيون
                    if (Cfg.bool("gh_tv_auto", true) && !autoOffered && LinkVer.code(app()) > tvVer) { autoOffered = true; offerUpdate(true) }   // (v864) «ابعت التحديث للتلفزيون أول ما يتصل» من إعدادات مركز التحديث
                }
            } else if (c == 401) {
                persist(pairedList().filter { it.id != tv.id })
                stopWith(gen, "التلفزيون مش فاكر الموبايل ده — اقترن تاني بالكود"); return
            } else if (c == 409) {
                stopWith(gen, "التلفزيون فصل الموبايل ده — دوس اتصال لو عايز ترجع"); return
            } else {
                fails++
                if (fails >= 2 && state != St.LOST) { state = St.LOST; lastError = "الاتصال انقطع — بحاول أرجّع تلقائي"; fire() }
                if (fails >= 2 && System.currentTimeMillis() - lastDisc > 6000L) {   // (v2418 — طلب علي) ندوّر على التلفزيون على طول
                    lastDisc = System.currentTimeMillis()
                    val f = discover(3000L).firstOrNull { it.id == tv.id }
                    if (f != null && (f.ip != tv.ip || f.port != tv.port)) { tv.ip = f.ip; tv.port = f.port; saveTv(tv) }
                }
            }
            if (state == St.CONNECTED) try { MtFeed.maybePush() } catch (_: Throwable) {}   // (v929) تحديث دوري
            try { if (state == St.CONNECTED) TvLogPull.link(app(), true, "") else if (state == St.LOST) TvLogPull.link(app(), false, "التلفزيون مابيردش") } catch (_: Throwable) {}
            if (state == St.CONNECTED) try { TvLogPull.tick(app()) } catch (_: Throwable) {}   // (v2375) لوج التلفزيون
            // (v2411 — طلب علي #7/#8) إعادة اتصال تدريجية: أول ما يفصل بنخبط بسرعة، ولو الفصل طال
            // بنبطّأ عشان الموبايل ما يفضلش يصحّي الواي فاي كل ثانية على الفاضي (بطارية)
            var left = if (state == St.CONNECTED) 4 else (TvConn.pingGapMs(false, fails) / 1000L).toInt().coerceIn(1, 6)
            while (left-- > 0 && gen == loopGen && Lan.hasLocal()) try { Thread.sleep(1000L) } catch (_: InterruptedException) {}
        }
    }

    fun disconnect(ctx: Context) {
        val tv = current
        synchronized(this) { loopGen++; state = St.IDLE; current = null; lastError = "" }
        ApkServe.stop()
        if (tv != null) Thread { try { call(tv.ip, tv.port, "/bye", "{}", tv.token, 1500) } catch (_: Throwable) {} }.start()
        fire()
        try { RemoteService.stop(ctx.applicationContext) } catch (_: Throwable) {}
    }

    /**
     * يوصل بآخر تلفزيون (أو الوحيد المقترن): فحص سريع للعنوان ثم بحث تلقائي. بيستنى لحد ما يتصل. (thread خلفي)
     * (v637) لو الحالة «انقطع/بيحاول» (مش بس «مفصول») بيعمل فحص + بحث فورًا ويعيد تشغيل الاتصال بالعنوان الجديد، بدل ما يستنى حلقة الاتصال القديمة (اللي كانت ممكن تتأخر أكتر من المهلة لو عنوان التلفزيون اتغيّر).
     * autoOffer=false: لو اتصل من هنا ما يبعتش عرض التحديث الأوتوماتيك (اللي بيدفع يدويًا هيبعته بنفسه).
     */
    fun ensureConnected(ctx: Context, timeoutMs: Long = 7000L, autoOffer: Boolean = true): Boolean {
        appRef = ctx.applicationContext
        if (state == St.CONNECTED) return true
        val tv = lastTv() ?: return false
        val cur = current
        val needRestart = state == St.IDLE || cur == null || cur.id != tv.id || state == St.LOST
        if (needRestart) {
            if (!probe(tv)) {
                val f = discover(3500L).firstOrNull { it.id == tv.id } ?: return false
                tv.ip = f.ip; tv.port = f.port; saveTv(tv)
            }
            if (state == St.CONNECTED) return true   // اتوصّل لوحده أثناء الفحص
            val sameSession = cur != null && cur.id == tv.id && autoOffered   // نفس الجلسة وعرض التحديث اتبعت قبل كده ← مانكررهوش
            connect(ctx, tv, true, autoOffer && !sameSession)
        }
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (state == St.CONNECTED) return true
            if (state == St.IDLE) return false
            try { Thread.sleep(150) } catch (_: InterruptedException) {}
        }
        return state == St.CONNECTED
    }

    // ===== الإرسال للتلفزيون (كلها blocking — نادّيها من thread خلفي) =====
    internal fun postJson(path: String, body: JSONObject): Pair<Int, String> = post(path, body)

    /** (v688) نفس postJson بمهلة بنحدّدها (سحب جمل الترجمة / رفع النتيجة أكبر من الأوامر العادية) */
    internal fun postJsonMs(path: String, body: JSONObject, ms: Int): Pair<Int, String> {
        val tv = current ?: return Pair(-1, "مش متصل بتلفزيون")
        return call(tv.ip, tv.port, path, body.toString(), tv.token, ms)
    }

    /** (v543 م3) GET بيرجّع bytes (الصور المصغّرة) — blocking، نادّيها من thread خلفي بس */
    internal fun getBytes(path: String, ms: Int = 8000): Pair<Int, ByteArray> {
        val tv = current ?: return Pair(-1, ByteArray(0))
        var c: HttpURLConnection? = null
        return try {
            c = URL("http://" + tv.ip + ":" + tv.port + path).openConnection() as HttpURLConnection
            c.connectTimeout = ms; c.readTimeout = ms; c.useCaches = false
            if (tv.token.isNotEmpty()) c.setRequestProperty("X-Token", tv.token)
            c.setRequestProperty("X-Ver", LinkVer.code(app()).toString())
            c.setRequestProperty("X-Name", URLEncoder.encode(phoneName(), "UTF-8"))
            val code = c.responseCode
            val ins = if (code in 200..299) c.inputStream else c.errorStream
            Pair(code, if (ins != null) ins.use { it.readBytes() } else ByteArray(0))
        } catch (e: Exception) { Pair(-1, ByteArray(0)) } finally { try { c?.disconnect() } catch (_: Exception) {} }
    }

    /** (v543 م3) GET نصّي (ردود JSON بتاعة /lib/…) */
    internal fun getText(path: String, ms: Int = 8000): Pair<Int, String> {
        val (c, b) = getBytes(path, ms)
        return Pair(c, String(b, Charsets.UTF_8))
    }

    /** (v2426) بيطلب من التلفزيون يفتح شاشة العرض */
    fun mirrorCmd(body: JSONObject): Pair<Int, String> = post("/mirror", body)

    private fun post(path: String, body: JSONObject): Pair<Int, String> {
        val tv = current ?: return Pair(-1, "مش متصل بتلفزيون")
        return call(tv.ip, tv.port, path, body.toString(), tv.token, 4000)
    }

    private fun parseCtx(j: JSONObject) {
        val vv = j.optInt("vol", -1); if (vv >= 0 && !volBusy) tvVol = vv
        val bb = j.optInt("bri", -1); if (bb >= 0 && !briBusy) tvBri = bb
        if (j.has("brim")) { tvBriMode = j.optString("brim"); tvBriSoft = j.optBoolean("brisoft") }
        val c = j.optString("ctx"); val a = j.optBoolean("acc")
        if (c.isNotEmpty() && (c != tvCtx || a != tvAcc)) { tvCtx = c; tvAcc = a; fire() }
        try { DeskPush.handle(j) } catch (_: Throwable) {}   // (v814) ملفات اللابتوب «ابعت للموبايل»
    }

    /** (v519) زرار ريموت (up/down/left/right/ok/back/home/menu/recents/ff/rew/next/prev) — من غير ما تستنى */
    fun key(k: String, done: ((Boolean) -> Unit)? = null) {
        enqueueCmd({
            val (c, t) = post("/key", JSONObject().put("k", k).put("cid", UUID.randomUUID().toString()))
            if (c == 200) try { parseCtx(JSONObject(t)) } catch (_: Exception) {}
            if (c != 200) LogStore.add("📺 ✕ زرار " + k + " ما وصلش التلفزيون (" + c + ")")
            done?.invoke(c == 200)   // (v821) الراوتر بيستخدم النتيجة: فشل ← IR احتياطي
        }, { done?.invoke(false) })
    }

    // (v737) أوامر الريموت السريعة (أزرار + vol_up/mute/playpause) من طابور واحد بالترتيب: Thread لكل دوسة كان ممكن يوصّل «ok» قبل «down» اللي قبله.
    // أمر استنّى أكتر من 2.5 ث في الطابور (التلفزيون مش بيرد) بيتسيب بدل ما يتنفّذ متأخر ويلخبط الشاشة.
    private val cmdQ = Executors.newSingleThreadExecutor { r -> Thread(r, "rc-cmd").apply { isDaemon = true } }
    private fun enqueueCmd(job: () -> Unit, onDrop: (() -> Unit)? = null) {
        val t0 = System.currentTimeMillis()
        try { cmdQ.execute { if (System.currentTimeMillis() - t0 <= 2500L) { try { job() } catch (_: Throwable) { onDrop?.invoke() } } else onDrop?.invoke() } } catch (_: Throwable) { onDrop?.invoke() }   // (v821) الأمر اللي اتسيب/فشل بيبلّغ الراوتر
    }

    /** (v520) أمر/استعلام مشغّل الفيديو (blocking). بيرجّع حالة المشغّل، أو null لو مفيش مشغّل/فشل */
    fun player(a: String, v: Long = 0L): JSONObject? {
        if ((a == "next" || a == "prev") && TvQueue.remoteStep(if (a == "next") 1 else -1)) return null
        val (c, t) = post("/player", JSONObject().put("a", a).put("v", v).put("cid", UUID.randomUUID().toString()))
        if (c != 200) return null
        return try {
            val j = JSONObject(t)
            val st = j.optJSONObject("st")
            val n = j.optString("note", "")
            if (st != null && n.isNotEmpty()) st.put("note", n)   // (v799) رسالة التلفزيون لأمر الزرار — الموبايل يعرضها
            val pm = j.optJSONObject("pm"); if (st != null && pm != null) st.put("pm", pm)   // (v1044) قايمة اختيار من التلفزيون — الموبايل يعرضها
            st
        } catch (_: Exception) { null }
    }

    // تجميع حركة التاتش باد: بنبعت كل ~15ms مجموع الحركة بدل طلب لكل لمسة
    private val pMv = FloatArray(2)
    private val pSc = FloatArray(2)
    private var pBusy = false





    // (v662) صوت مطلق من السلايدر: بنبعت آخر قيمة بس، من خيط واحد (عشان الترتيب ما يتلخبطش وقت السحب)
    private val volPend = java.util.concurrent.atomic.AtomicInteger(-1)
    @Volatile private var volBusy = false
    fun setVolume(p: Int) {
        val v = p.coerceIn(0, 100); tvVol = v; volPend.set(v)
        synchronized(volPend) { if (volBusy) return; volBusy = true }
        Thread {
            try {
                while (true) {
                    val x = volPend.getAndSet(-1)
                    if (x < 0) break
                    post("/cmd", JSONObject().put("c", "vol_set:$x").put("cid", UUID.randomUUID().toString()))
                }
            } catch (_: Throwable) {} finally {
                synchronized(volPend) { volBusy = false }
                if (volPend.get() >= 0) setVolume(volPend.get())
            }
        }.also { it.isDaemon = true }.start()
    }

    // (v817) سطوع مطلق من السلايدر: نفس نمط الصوت — آخر قيمة بس من خيط واحد
    private val briPend = java.util.concurrent.atomic.AtomicInteger(-1)
    @Volatile private var briBusy = false
    fun setBrightness(p: Int) {
        val v = p.coerceIn(0, 100); tvBri = v; briPend.set(v)
        synchronized(briPend) { if (briBusy) return; briBusy = true }
        Thread {
            try {
                while (true) {
                    val x = briPend.getAndSet(-1)
                    if (x < 0) break
                    post("/cmd", JSONObject().put("c", "bri_set:$x").put("cid", UUID.randomUUID().toString()))
                }
            } catch (_: Throwable) {} finally {
                synchronized(briPend) { briBusy = false }
                if (briPend.get() >= 0) setBrightness(briPend.get())
            }
        }.also { it.isDaemon = true }.start()
    }

    /** أمر سريع من غير ما تستنى: vol_up / vol_down / mute / playpause */
    fun cmd(c: String, done: ((Boolean) -> Unit)? = null) {
        enqueueCmd({ val r = post("/cmd", JSONObject().put("c", c).put("cid", UUID.randomUUID().toString())); if (r.first != 200) LogStore.add("📺 ✕ أمر " + c + " ما وصلش التلفزيون (" + r.first + ")"); done?.invoke(r.first == 200) }, { done?.invoke(false) })
    }

    /** (v1975) نتيجة أمر /open: started = التلفزيون أكّد إنه فتح المشغّل فعلاً (مش مجرد إنه استلم الأمر) */
    class OpenOutcome(val code: Int, val started: Boolean, val err: String?)

    /** @return null لو نجح (والـvisible بتقول لو شاشة اللانشر ظاهرة)، أو رسالة الخطأ */
    fun openLink(url: String, title: String = "", how: String = "", ref: String = "", ua: String = "", cookie: String = "", startMs: Long = 0L, page: String = ""): String? {
        val o = openLinkFull(url, title, how, ref, ua, cookie, startMs, page)
        return o.err
    }

    /** (v1975) نفس openLink بس بترجّع التفاصيل: started=true معناها التلفزيون قال «فتحت المشغّل».
     *  code=200 و started=false = التلفزيون استلم بس ما أكّدش (نسخة تلفزيون قديمة أو مهلة) — مش نجاح. */
    fun openLinkFull(url: String, title: String = "", how: String = "", ref: String = "", ua: String = "", cookie: String = "", startMs: Long = 0L, page: String = ""): OpenOutcome {
        val body = JSONObject().put("url", url).put("title", title).put("how", how).put("ref", ref).put("ua", ua).put("cookie", cookie)   // (v533) ref/ua/cookie للينكات المصطادة من المتصفح
        if (startMs != 0L) body.put("startms", startMs)   // (v543) كمّل من نفس المكان
        if (page.isNotBlank()) body.put("page", page)   // (v820) لينك صفحة الفيديو: عشان تحديث اللينك على التلفزيون يلاقيها
        val (c, t) = post("/open", body)
        if (c == 200) {
            val j = try { JSONObject(t) } catch (_: Exception) { null }
            return OpenOutcome(c, j?.optBoolean("started", false) ?: false, null)
        }
        val why = when {
            c == 403 -> "اللينك مش مقبول"
            c < 0 -> "ما قدرتش أوصل للتلفزيون"
            else -> {
                val j = try { JSONObject(t) } catch (_: Exception) { null }
                val e = j?.optString("err", "") ?: ""
                when (e) {
                    "nf" -> "التلفزيون مش لاقي الفيديو في مكتبته"
                    "badurl" -> "الرابط مش مقبول على التلفزيون"
                    "timeout" -> "التلفزيون استلم الأمر بس ما أكّدش التشغيل"
                    "" -> "فشل ($c)"
                    else -> "فشل ($c) · $e"
                }
            }
        }
        return OpenOutcome(c, false, why)
    }


    fun hasKeys(): Boolean = EngineRegistry.current().keys.all().isNotEmpty()   // (v1517) R4: من مساحة المحرك الحالي

    /** (v522) كل إعدادات الترجمة اللي بتتنقل: مفاتيح المحرك + المزوّدين الخارجيين + الموديلات */
    /** (v529) «أماكن» المفاتيح: أساسي/احتياطي/إضافي + عدد الأساسي والاحتياطي. بتتنقل زي ما هي حتى لو فاضية (عشان القديم على التلفزيون يتمسح ومفتاح ما يفضلش في مكان غلط). (v1530) viskeys/vis_auto اتلغوا: المفاتيح موحدة والمصدر بقى tr_src */
    val PLACE_FIELDS = listOf("keys", "backup", "extra", "keymodes", "nmain", "nback")
    val KEY_FIELDS = listOf("keys", "backup", "extra", "keymodes", "nmain", "nback", "prefine", "model", "audd_token", "tx_order", "ext_primary", "ext_strict", "tr_s_model", "vc_model")

    @Volatile private var subsSynced = false

    /** (v2378) قنوات الحساب بتتزامن مرة كل تشغيلة قبل ما تتبعت — مش بس لما القايمة المحلية تبقى فاضية */
    private fun subsForTv(): String = try {
        if (!subsSynced && YtAccount.loggedIn()) try { YtAccount.syncSubs(); subsSynced = true } catch (e: Throwable) { LogStore.err("RemoteClient:syncSubs", e) }
        var s = Cfg.str(YtStore.SUBS, "")
        if (s.length > 90_000) s = s.substring(0, maxOf(0, s.lastIndexOf('\n', 90_000)))
        LogStore.add("📺 اشتراكات للتلفزيون: " + s.lineSequence().count { it.isNotBlank() } + " · الحساب: " + (if (YtAccount.loggedIn()) "داخل" else "مش داخل"))
        s
    } catch (e: Throwable) { LogStore.err("RemoteClient:subs", e); "" }

    /** (v2417 — طلب علي) مفاتيح جيميناي وجروك تروح للتلفزيون أيًا كان المحرك المختار. الفاضي مابيتبعتش فمابيمسحش حاجة هناك */
    private fun sendSideKeys() {
        for (id in EngineList.SIDE_KEY_IDS) {
            val p = EngineRegistry.byId(id) ?: continue
            if (p.keys.all().isEmpty()) continue
            val j = JSONObject().put("side", id)
            for ((wire, key) in p.syncKeyFields) { val v = Cfg.str(key); if (v.isNotBlank()) j.put(wire, v) }
            post("/keys", j)
        }
    }

    fun sendKeys(): String? {
        sendSideKeys()
        if (!hasKeys()) {
            val s = subsForTv()
            if (s.isNotBlank()) post("/keys", JSONObject().put("ytsubs", s))
            return "مفيش مفاتيح ${EngineRegistry.nm} على الموبايل"
        }
        val j = JSONObject()
        for (f in KEY_FIELDS) {
            var v = when (f) {
                "model" -> EngineRegistry.current().modelName()   // (v529) الموديل الفعلي المستخدم (حتى لو الموبايل ماسجّلوش صراحةً)
                "prefine" -> Cfg.str("prefine", "1")
                else -> Cfg.str(EngineRegistry.current().syncKeyFields[f] ?: f)   // (v1519) W1: قيم الحقول من مساحة المحرك المُرسِل نفسه — أسماء السلك ثابتة (R8)
            }
            if (v.isBlank() && (f == "nmain" || f == "nback")) v = "0"
            if (v.isBlank() && f == "keymodes") v = "[]"
            if (f in PLACE_FIELDS) j.put(f, v) else if (v.isNotBlank()) j.put(f, v)
        }
        j.put("place", true)
        j.put("engine", EngineRegistry.current().id)   // (v1519) W1: الحمولة محددة المحرك — التلفزيون بيتحقق من التسجيل ومخطط الحقول
        // (v2345) قنوات الاشتراكات بتتنقل مع المفاتيح
        val s = subsForTv()
        if (s.isNotBlank()) j.put("ytsubs", s)
        val (c, _) = post("/keys", j)
        return if (c == 200) null else if (c < 0) "ما قدرتش أوصل للتلفزيون" else "فشل ($c)"
    }

    /** (v522) مشغّل الموسيقى على التلفزيون: state أو أمر (toggle/next/prev/seek/seekto/shuffle/mode). بيرجّع الحالة أو null */
    fun music(a: String, v: Long = 0L): JSONObject? {
        if ((a == "next" || a == "prev") && TvQueue.remoteStep(if (a == "next") 1 else -1)) return null
        val (c, t) = post("/music", JSONObject().put("a", a).put("v", v).put("cid", UUID.randomUUID().toString()))
        if (c != 200) return null
        val st = try { JSONObject(t).optJSONObject("st") } catch (_: Exception) { null }
        val w = st?.optInt("want") ?: 0   // التلفزيون طالب التالي/السابق
        if (st != null) TvQueue.tvShuffle = st.optBoolean("shuffle")   // (v2431) عشوائي التلفزيون بيوصل للموبايل
        if (w != 0) TvQueue.remoteStep(w)
        return st
    }



    /**
     * (v521) «📤 ادفع التحديث للتلفزيون» من ⋯ المزيد: بيتصل لو لازم وبعدين يبعت العرض إجباري (من غير مقارنة نسخ).
     * (v637) لو التلفزيون مش متصل: بيحاول يوصله (فحص ← بحث ← اتصال) مرتين، ولو الإرسال فشل بسبب انقطاع (حالة «متصل» قديمة) بيعيد الاتصال ويبعت تاني.
     */
    /** (v864) سطر حالة التلفزيون لمركز التحديث */
    fun tvStatus(act: android.app.Activity): String {
        try { init(act) } catch (_: Throwable) {}
        val tv = current ?: lastTv() ?: return "مفيش تلفزيون مقترن"
        if (state != St.CONNECTED) return "⚪ " + tv.name + " — مش متصل"
        val me = LinkVer.code(app())
        val v = if (tvVName.isBlank()) "" else " · نسخته " + tvVName + (if (tvVer in 1L until me) " (محتاج تحديث)" else if (tvVer >= me) " (محدّث ✓)" else "")
        return "🟢 " + tv.name + " — متصل" + v
    }
    fun forcePushFlow(act: android.app.Activity) {
        try { init(act) } catch (_: Throwable) {}
        // (v680) من غير نافذة تأكيد على الموبايل: بيبعت على طول، و«من كذا لكذا» (الإصدار + رقم التحديث) بتظهر على التلفزيون نفسه
        doForcePush(act)
    }

    private fun doForcePush(act: android.app.Activity) {
        try { init(act) } catch (_: Throwable) {}
        if (lastTv() == null && current == null) {
            Notice.show(act, "مفيش تلفزيون مقترن — دوس زرار 📺 واقترن الأول", 3500L)
            return
        }
        val wasOn = state == St.CONNECTED
        Notice.show(act, if (wasOn) "📺 ببعت التحديث…" else "📺 التلفزيون مش متصل — بحاول أوصله وأبعت التحديث…", 6000L)
        Thread {
            var msg: String
            try {
                var ok = ensureConnected(act, 9000L, false)
                if (!ok) {   // محاولة تانية بعد بحث أطول (الراوتر ممكن يكون بطيء أو التلفزيون لسه بيصحى)
                    main.post { Notice.show(act, "📺 لسه بدوّر على التلفزيون…", 6000L) }
                    ok = ensureConnected(act, 9000L, false)
                }
                if (!ok) msg = "⚠ ما قدرتش أوصل للتلفزيون — اتأكد إنه شغّال وعلى نفس الواي فاي"
                else {
                    var r = offerUpdate(false, true)
                    if (r.startsWith("ما قدرتش أوصل")) {   // كانت «متصل» وهو في الحقيقة مقطوع ← أعد الاتصال وابعت تاني
                        main.post { Notice.show(act, "📺 الاتصال كان مقطوع — برجّعه…", 5000L) }
                        synchronized(this) { if (state == St.CONNECTED) { loopGen++; state = St.LOST } }
                        r = if (ensureConnected(act, 9000L, false)) offerUpdate(false, true) else "ما قدرتش أوصل للتلفزيون — اتأكد إنه شغّال وعلى نفس الواي فاي"
                    }
                    msg = when (r) {
                        "ok" -> "✅ التحديث اتبعت — شوف الشاشة على التلفزيون"
                        else -> "⚠ $r"
                    }
                }
            } catch (e: Throwable) { LogStore.err("Remote:forcePush", e); msg = "⚠ حصلت مشكلة" }
            main.post { Notice.show(act, msg, 5000L) }
        }.also { it.isDaemon = true }.start()
    }

    /** @return "ok" لو التلفزيون استلم العرض، أو رسالة */
    fun offerUpdate(auto: Boolean, force: Boolean = false): String {
        ApkServe.custom = null
        val tv = current ?: return "مش متصل بتلفزيون"
        val ai = app().applicationInfo
        val f = File(ai.sourceDir)
        if (!f.isFile) return "ما لقيتش ملف التطبيق على الموبايل"
        if (ai.splitSourceDirs != null && ai.splitSourceDirs!!.isNotEmpty()) return "التطبيق متثبّت على الموبايل كـ split APK — مش هينفع يتوزّع"
        val ip = ipTowards(tv.ip)
        if (ip.isEmpty()) return "مش عارف عنوان الموبايل على الواي فاي"
        if (!ApkServe.start()) return "ما قدرتش أشغّل سيرفر التحديث (كل البورتات من 18772 لـ 18781 مشغولة) — اقفل التطبيق خالص وافتحه تاني"
        val url = "http://$ip:${ApkServe.port}/apk?t=${ApkServe.newToken()}"
        val body = JSONObject().put("ver", LinkVer.code(app())).put("vname", LinkVer.name(app())).put("url", url).put("auto", auto).put("force", force).put("size", f.length())   // (v563) حجم الملف: التلفزيون يقارنه بالمحمّل قبل كده
        val (c, t) = post("/offer", body)
        return when {
            c == 200 -> "ok"
            t.contains("not_newer") -> "التلفزيون عنده نفس النسخة أو أحدث"
            t.contains("older") -> "نسخة الموبايل أقدم من اللي على التلفزيون — أندرويد مش هيسمح بالنزول لنسخة أقدم"
            t.contains("declined") -> "declined"
            c < 0 -> "ما قدرتش أوصل للتلفزيون"
            else -> "فشل ($c)"
        }
    }
}


/** (v518) الموبايل بيوزّع ملف الـAPK بتاعه للتلفزيون على الواي فاي — بتوكن مؤقت، وبس لحد 20 دقيقة */
object ApkServe {
    const val PORT = 18772
    /** (v598) البورت الفعلي: لو 18772 مشغول (تطبيق تاني / نسخة قديمة) بنجرّب اللي بعده */
    @Volatile var port = PORT
    private var http: MiniHttp? = null
    @Volatile private var token = ""
    @Volatile private var until = 0L
    @Volatile var custom: File? = null   // (v540) لو متحدد: بيتوزّع بدل APK التطبيق نفسه

    fun start(): Boolean {
        if (http?.running == true) return true
        try { http?.stop() } catch (_: Throwable) {}
        http = null
        for (p in PORT..PORT + 9) {
            val s = MiniHttp(p) { r -> handle(r) }
            if (s.start()) { http = s; port = p; return true }
        }
        return false
    }

    fun newToken(): String {
        val b = ByteArray(16); SecureRandom().nextBytes(b)
        token = b.joinToString("") { String.format("%02x", it) }
        until = System.currentTimeMillis() + 20 * 60 * 1000L
        return token
    }

    private fun handle(r: HttpReq): HttpRes {
        if (r.path != "/apk" || token.isEmpty() || r.query["t"] != token || System.currentTimeMillis() > until) return HttpRes.text("no", 403)
        val f = custom ?: File(RemoteClient.app().applicationInfo.sourceDir)
        return if (f.isFile) HttpRes.file(f, "application/vnd.android.package-archive") else HttpRes.text("nf", 404)
    }

    fun stop() { try { http?.stop() } catch (_: Throwable) {}; http = null; token = "" }
}

/** (v529) لما مفاتيح توصل من الموبايل والإعدادات مفتوحة: Main بيسجّل هنا دالة تعيد تحميل الخانات من Cfg (من غير ما الحفظ القديم يمسح الجديد) */
object KeysSync { @Volatile var reload: (() -> Unit)? = null; @Volatile var confChanged: (() -> Unit)? = null }   // (v1603) confChanged: المشغّل بيحدّث conf المحرك الشغّال لما مفاتيح جديدة توصل بالمزامنة
