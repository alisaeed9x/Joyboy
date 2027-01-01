package com.tttt.subtitler

import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadStatus
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * (v1532) مركز تنزيل الموديلات — عام ومحايد: مابيعرفش اسم أي محرك.
 * كل محرك بيسجّل موديلاته (Entry) من عنده؛ الواجهة (صفحة المزيد) بتعرض السجل كله بشريط تقدم ومقاس وسرعة ومتبقي.
 * الحالة بتتحفظ (الملف الناقص .part بيكمّل من مكانه) وبتفضل بعد قفل التطبيق. ما اتجرّبش على جهاز.
 * (v1573 — بنود ٤/٥/٦ من ليستة علي) الحالة بقت بتتحفظ فعلًا على القرص (.dlstate.json: التقدم/الإيقاف/الخطأ/بيانات النسخة) بدل ما تضيع مع قفل العملية وترجع تظهر «10%» بعد «تم التنزيل» ·
 * معالجة HTTP 416 (الـ .part المكتمل اللي ما اتحوّلش لملف نهائي بسبب قفلة في اللحظة الحرجة كان بيعلّق التنزيل للأبد) · التقدم مايرجعش ورا أبدًا ·
 * تحقق نهائي من الملفات قبل «تم التنزيل» · إيقاف مؤقت حقيقي + إعادة من الصفر · فحص تحديثات الموديلات المنزّلة (حجم/ETag).
 */
object ModelDl {
    /** (v1572) قسم «إضافات أخرى» في مركز التحميلات: أي ملفات مساعدة مش تبع محرك بتتسجّل بالجروب ده وبتظهر في قسم لوحدها */
    const val EXTRA_GROUP = "🧩 إضافات أخرى"
    /** ملف واحد من الموديل: رابط ← اسم الملف داخل مجلد الموديل */
    /** (v1586) unzip=true: ملف مضغوط zip بيتفك جوه مجلد الموديل بعد التنزيل (مثل بيانات espeak) */
    class Part(val url: String, val name: String, val minBytes: Long = 1000L, val unzip: Boolean = false, val sha256: String = "")   // (v1785 — تدقيق2-3) تحقق سلامة بعد التنزيل
    /** موديل واحد: relPath = مجلد/ملف تحت مجلد الموديلات. note = «بيناسب إيه». group = اسم القسم في الواجهة.
     * (v1572) بيانات عرض مركز التحميلات الجديد (كل محرك بيمرّرها من عنده، الواجهة محايدة): secOrder ترتيب القسم · tint لونه ·
     * sub اسم المجموعة الفرعية جوه صفحة القسم (لغة/درجة جودة — فاضي = من غير عنوان) · star = ⭐ مقترح · secName/secDesc اسم القسم ووصفه */
    class Entry(val id: String, val group: String, val label: String, val approxMb: Int, val note: String, val license: String,
                val relDir: String, val parts: List<Part>,
                val secOrder: Int = 50, val tint: Int = 0, val sub: String = "", val star: Boolean = false,
                val secName: String = "", val secDesc: String = "",
                /** (v1683) langs = أكواد اللغات المدعومة (مثال "en" أو "zh,en,ja,ko,yue") · tool = نوع الأداة: audio / text / burned (ترجمة محروقة) — فاضي لغير الأدوات */
                val langs: String = "", val tool: String = "",
                /** (v1684) stage = مرحلة خط الإنتاج: runtime|vad|denoise|sep|tag|lid|diar|asr|punct|ocr|tts */
                val stage: String = "")

    class State(val id: String) {
        @Volatile var running = false
        @Volatile var done = 0L
        @Volatile var total = 0L
        @Volatile var bps = 0L
        @Volatile var error = ""
        @Volatile var cancel = false
        @Volatile var paused = false      // (v1573 — بند ٥) إيقاف مؤقت: الجزء المتحمّل بيفضل و«استكمال» بيكمّل من مكانه حتى بعد قفل التطبيق
        @Volatile var updAvail = false    // (v1573 — بند ٦) فيه نسخة أحدث على السيرفر (من فحص التحديثات)
    }

    private val entries = ArrayList<Entry>()
    private val states = ConcurrentHashMap<String, State>()
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    @Volatile private var root: File? = null
    @Volatile private var legacyRoots: List<File> = emptyList()

    /** base = مجلد التطبيق الداخلي. extra = أماكن قديمة للموديلات (بتتنقل لمكان المركز مرة واحدة) */
    fun init(base: File, extra: List<File> = emptyList()) { root = File(base, "models"); root?.mkdirs(); legacyRoots = listOf(base) + extra; loadPs(); Thread { for (n in listOf("dub-mms-ara", "dub-supertonic3", "dub-fastpitch", "dub-microvoca", "dub-nanovoca")) try { root?.let { File(it, n).deleteRecursively() } } catch (_: Throwable) {} }.start() }   // (v1573) استرجاع الحالة المحفوظة

    /** ينقل موديلات متنزّلة قبل كده (من أماكن قديمة: <مكان>/<اسم مجلد>/<ملف>) لمكان المركز في الخلفية، لو لسه مش موجودة. pairs = (معرّف، اسم الملف) */
    fun adopt(pairs: List<Pair<String, String>>, subDirs: List<String>) {
        Thread {
            for ((id, name) in pairs) try {
                val e = byId(id) ?: continue
                if (ready(e) != null) continue
                val minB = e.parts.firstOrNull { it.name == name }?.minBytes ?: 1000L
                val src = legacyRoots.flatMap { r -> subDirs.map { File(File(r, it), name) } }.firstOrNull { it.isFile && it.length() > minB } ?: continue
                val d = dir(e); d.mkdirs()
                val dst = File(d, name)
                if (!src.renameTo(dst)) {
                    val tmp = File(d, name + ".part")
                    src.inputStream().use { i -> FileOutputStream(tmp).use { o -> i.copyTo(o, 65536) } }
                    if (tmp.length() == src.length()) { tmp.renameTo(dst); src.delete() } else tmp.delete()
                }
                fire()
            } catch (t: Throwable) { LogStore.err("ModelDl:adopt", t) }
        }.apply { isDaemon = true; name = "modeldl-adopt" }.start()
    }
    fun register(list: List<Entry>) { synchronized(entries) { for (e in list) if (entries.none { it.id == e.id }) entries.add(e) } }
    fun all(): List<Entry> = synchronized(entries) { entries.toList() }
    fun byId(id: String): Entry? = all().firstOrNull { it.id == id }
    fun state(id: String): State = states.getOrPut(id) { State(id) }
    fun addListener(l: () -> Unit) { listeners.add(l) }
    /** (v1594) عدّاد تحديثات الموديلات المتاحة — بادج مدخل مركز الموديلات في «المزيد» */
    fun updCount(): Int = entries.count { state(it.id).updAvail }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun fire() { for (l in listeners) try { l() } catch (_: Throwable) {} }

    /** (v1719) تنزيل بتديره SDK خارجي (زي حزم الترجمة الأوفلاين): بنحدّث نفس الحالة اللي الواجهة بتقراها عشان شريط التقدم يشتغل */
    fun extProgress(id: String, done: Long, total: Long, running: Boolean, err: String = "") {
        val st = state(id); st.done = done; st.total = total; st.running = running
        if (err.isNotEmpty()) st.error = err
        fire()
    }

    fun dir(e: Entry): File = File(root ?: File("/nonexistent"), e.relDir)
    /** مجلد الموديل لو كل ملفاته نازلة وسليمة، وإلا null */
    fun ready(e: Entry): File? {
        val d = dir(e)
        for (p in e.parts) { val f = File(d, p.name); if (!f.isFile || f.length() < p.minBytes) return null }
        return d
    }
    fun isReady(id: String): Boolean = byId(id)?.let { ready(it) != null } ?: false
    fun sizeOnDisk(e: Entry): Long = dir(e).listFiles()?.sumOf { it.length() } ?: 0L
    fun delete(e: Entry) {   // (v1573) الحذف بيمسح الحالة المحفوظة كمان
        cancelCenter(e)   // (v2007 م5) لو لسه ماشي في مركز التحميلات يتلغي
        try { dir(e).deleteRecursively() } catch (_: Throwable) {}
        val st = state(e.id); st.error = ""; st.done = 0; st.total = 0; st.paused = false; st.updAvail = false
        synchronized(psLock) { try { psObj.optJSONObject("entries")?.remove(e.id) } catch (_: Throwable) {} }
        savePs(true); fire()
    }

    fun cancel(id: String) { state(id).cancel = true; byId(id)?.let { cancelCenter(it) } }

    /** (v1573 — بند ٥) إيقاف مؤقت: التنزيل يقف والجزء المتحمّل (.part) بيفضل — «استكمال» (start) بيكمّل من مكانه */
    fun pause(id: String) { val st = state(id); if (id in centerIds) { byId(id)?.let { pauseCenter(it) }; return }   // (v2007 م5) تنزيل مركز التحميلات: المراقب بيحدّث الحالة
        st.cancel = true; if (!st.running) { st.paused = true; savePs(true); fire() }
        try { val e = byId(id); CheckLog.check(CheckLog.TOPIC_MODELS, "model.pause", "⏸ إيقاف مؤقت" + (if (e != null) " · " + e.label else ""), "التنزيل يقف والجزء المنزّل يتحفظ", if (st.paused || st.cancel) "اتوقف والجزء محفوظ" else "لسه شغّال", st.paused || st.cancel) } catch (_: Throwable) {}   // (v1574) تشيك لوج
    }

    /** (v1573 — بند ٥) من الأول: بيمسح الأجزاء الناقصة (.part) والحالة ويبدأ تنزيل جديد — بيحل تعليق «بيوصل نسبة ويرجع» */
    fun restart(id: String) {
        val e = byId(id) ?: return
        val st = state(id)
        cancelCenter(e)   // (v2007 م5) نلغي تنزيل مركز التحميلات الحالي (لو فيه) قبل ما نمسح الأجزاء
        if (st.running) { st.cancel = true; var w = 0; while (st.running && w++ < 50) try { Thread.sleep(100L) } catch (_: InterruptedException) {} }
        try { dir(e).listFiles()?.forEach { if (it.name.endsWith(".part")) it.delete() } } catch (_: Throwable) {}
        st.done = 0; st.total = 0; st.error = ""; st.paused = false
        savePs(true)
        start(e)
    }

    /** (v1573 — بند ٦) تنزيل تحديث: بيمسح النسخة الحالية وينزّل الجديدة — لو فشل، الموديل يتنزّل تاني عادي من المركز */
    fun update(e: Entry) {
        try { dir(e).listFiles()?.forEach { it.delete() } } catch (_: Throwable) {}
        val st = state(e.id); st.updAvail = false; st.done = 0; st.total = 0; st.error = ""; st.paused = false
        savePs(true); start(e)
    }

    @Volatile var updChecking = false; private set
    /** (v1573 — بند ٦) فحص تحديثات: HEAD لكل جزء من الموديلات المنزّلة وقارن الحجم/ETag بالمحفوظ وقت التنزيل.
     * أول فحص للموديلات القديمة (من قبل الميزة) بيحفظ الأساس من غير ما يعلّم تحديث. التلقائي كل ٦ ساعات كحد أقصى (force يتخطى). cb بعدد التحديثات (خيط خلفي؛ -1 = اتخطّى) */
    fun checkUpdates(force: Boolean = false, cb: ((Int) -> Unit)? = null) {
        if (updChecking) return
        if (!force && System.currentTimeMillis() - psObj.optLong("lastUpdCheck", 0) < 6 * 3600_000L) { try { cb?.invoke(-1) } catch (_: Throwable) {}; return }
        updChecking = true
        Thread {
            var n = 0
            try {
                for (e in all()) {
                    if (ready(e) == null) continue
                    val st = state(e.id)
                    var avail = false; var hadBase = false
                    val nm = org.json.JSONObject()
                    for (p in e.parts) {
                        val h = headMeta(p.url)
                        nm.put(p.name, org.json.JSONObject().put("size", h.first).put("etag", h.second).put("lastmod", h.third))
                        val old = psMeta(e.id, p.name)
                        if (old != null) {
                            hadBase = true
                            val os = old.optLong("size", -1)
                            if (h.first > 0 && os > 0 && h.first != os) avail = true
                            val oe = old.optString("etag", "")
                            if (oe.isNotEmpty() && h.second.isNotEmpty() && oe != h.second) avail = true
                        }
                    }
                    psPutMeta(e.id, nm)
                    if (hadBase) { st.updAvail = avail; if (avail) n++ }
                }
                synchronized(psLock) { try { psObj.put("lastUpdCheck", System.currentTimeMillis()) } catch (_: Throwable) {} }
                savePs(true)
            } catch (t: Throwable) { LogStore.err("ModelDl:updCheck", t) }
            finally { updChecking = false; fire(); try { cb?.invoke(n) } catch (_: Throwable) {} }
        }.apply { isDaemon = true; name = "modeldl-upd" }.start()
    }

    // ─────────────── (v1573) حفظ الحالة على القرص ───────────────
    private val psLock = Any()
    private var psObj = org.json.JSONObject()
    private var psLastSave = 0L

    private fun psFile(): File? = root?.let { File(it, ".dlstate.json") }

    private fun loadPs() {
        try {
            val f = psFile() ?: return
            if (!f.isFile) return
            psObj = org.json.JSONObject(f.readText())
            val es = psObj.optJSONObject("entries") ?: return
            for (id in es.keys()) {
                val o = es.optJSONObject(id) ?: continue
                val st = state(id)
                st.done = o.optLong("done", 0); st.total = o.optLong("total", 0)
                st.error = o.optString("error", ""); st.paused = o.optBoolean("paused", false)
                st.updAvail = o.optBoolean("upd", false)
            }
        } catch (t: Throwable) { LogStore.err("ModelDl:psLoad", t) }
    }

    /** force = احفظ فورًا (انتقالات الحالة) · غير كده كل ٥ ثواني كحد أقصى (تقدم التنزيل) */
    private fun savePs(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - psLastSave < 5000L) return
        psLastSave = now
        synchronized(psLock) {
            try {
                val f = psFile() ?: return
                val old = psObj.optJSONObject("entries") ?: org.json.JSONObject()
                val es = org.json.JSONObject()
                val ids = HashSet<String>()
                for (k in old.keys()) ids.add(k)
                ids.addAll(states.keys)
                for (id in ids) {
                    val st = states[id]
                    val o = if (st != null) org.json.JSONObject()
                        .put("done", st.done).put("total", st.total).put("error", st.error)
                        .put("paused", st.paused).put("upd", st.updAvail)
                    else old.optJSONObject(id) ?: continue
                    old.optJSONObject(id)?.optJSONObject("meta")?.let { o.put("meta", it) }
                    es.put(id, o)
                }
                psObj = org.json.JSONObject().put("entries", es).put("lastUpdCheck", psObj.optLong("lastUpdCheck", 0))
                val tmp = File(f.parentFile, f.name + ".tmp")
                tmp.writeText(psObj.toString())
                if (!tmp.renameTo(f)) { f.writeText(psObj.toString()); tmp.delete() }
            } catch (t: Throwable) { LogStore.err("ModelDl:psSave", t) }
        }
    }

    private fun psMeta(id: String, part: String): org.json.JSONObject? = try {
        psObj.optJSONObject("entries")?.optJSONObject(id)?.optJSONObject("meta")?.optJSONObject(part)
    } catch (_: Throwable) { null }

    private fun psPutMeta(id: String, meta: org.json.JSONObject) {
        synchronized(psLock) {
            try {
                val es = psObj.optJSONObject("entries") ?: org.json.JSONObject().also { psObj.put("entries", it) }
                val o = es.optJSONObject(id) ?: org.json.JSONObject().also { es.put(id, it) }
                o.put("meta", meta)
            } catch (_: Throwable) {}
        }
    }

    private fun headMeta(url: String): Triple<Long, String, String> = try {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.requestMethod = "HEAD"; c.connectTimeout = 15000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)"); c.setRequestProperty("Accept-Encoding", "identity")   // (v1682) بدون gzip: أندرويد كان بيفك الضغط ويشيل Content-Length، وHEAD بيرجّع الحجم المضغوط ← «الملف ناقص» في ملفات النص (مفاتيح OCR)
        var r = Triple(c.contentLengthLong, c.getHeaderField("ETag") ?: "", c.getHeaderField("Last-Modified") ?: "")
        c.disconnect()
        if (r.first <= 0L) r = Triple(probeLen(url), r.second, r.third)   // (v1597) HEAD طوله 0/سالب (بروكسي بيبوّظ HEAD): استقصاء بـ Range 0-0 — الـCDN بيرد 206 + Content-Range فيه الحجم الكامل
        r
    } catch (_: Throwable) { Triple(0L, "", "") }

    /** (v1597) الحجم الكامل من Range probe (bytes=0-0 ← Content-Range: bytes 0-0/TOTAL) — أصدق من HEAD على البروكسيات */
    /** (v1785 — تدقيق2-3) هاش SHA-256 لملف على القرص (بثّ، مش تحميل كامل في الذاكرة) */
    private fun sha256Of(f: java.io.File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins -> val buf = ByteArray(65536); while (true) { val n = ins.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
    private fun probeLen(url: String): Long = try {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)"); c.setRequestProperty("Accept-Encoding", "identity")   // (v1682) بدون gzip: أندرويد كان بيفك الضغط ويشيل Content-Length، وHEAD بيرجّع الحجم المضغوط ← «الملف ناقص» في ملفات النص (مفاتيح OCR)
        c.setRequestProperty("Range", "bytes=0-0")
        val t = if (c.responseCode == 206) c.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: 0L else c.contentLengthLong
        c.disconnect(); t
    } catch (_: Throwable) { 0L }

    /** (v2007 م5) الباب الوحيد لبدء تنزيل موديل: بيتنزّل عبر مدير التحميل (بيظهر في مركز التحميلات)، ولو مدير التحميل مش جاهز بيرجع للتنزيل المباشر القديم */
    fun start(e: Entry) {
        val st = state(e.id)
        if (st.running) return
        if (ready(e) != null) { st.error = ""; st.paused = false; st.updAvail = false; savePs(true); fire(); return }
        if (!startViaCenter(e)) startDirect(e)
    }

    /** هل تنزيل الموديل ده ماشي في مركز التحميلات دلوقتي؟ (الواجهة بتفتح مركز التحميلات بس لو true) */
    fun viaCenter(id: String): Boolean = id in centerIds

    // ─────────────── (v2007 م5) التنزيل عبر مركز التحميلات ───────────────
    // كل جزء من الموديل = تنزيل في ClintDownloadManager باسم JoyboyModel-<معرّف>__<رقم الجزء>__<اسم الجزء>. لما يخلص، onCenterDone ينسخه لمجلد الموديل
    // (تحقق الحجم/البصمة ← rename ← فك zip لو لازم). حالة الواجهة (done/total/bps/error) بتتحدّث من مراقب بيقرا downloadsFlow.
    private const val CENTER_PREFIX = "JoyboyModel-"
    @Volatile private var appCtx: android.content.Context? = null
    private val centerIds: MutableSet<String> = java.util.concurrent.CopyOnWriteArraySet()
    private val centerT0 = ConcurrentHashMap<String, Long>()
    private val centerInstalling: MutableSet<String> = java.util.concurrent.CopyOnWriteArraySet()
    @Volatile private var monitor: Thread? = null

    /** بيتنده مرة من JoyApp: بدونه التنزيل بيرجع للمسار المباشر القديم */
    fun attach(c: android.content.Context) { appCtx = c.applicationContext }

    private fun centerName(e: Entry, i: Int, p: Part): String = CENTER_PREFIX + e.id + "__" + i + "__" + p.name
    private fun partOk(d: File, p: Part): Boolean { val f = File(d, p.name); return f.isFile && f.length() >= p.minBytes }

    /** أحدث عنصر في مدير التحميل للجزء ده (النشط، أو اللي اتبدأ بعد بداية المحاولة الحالية) */
    private fun centerItem(items: List<DownloadItem>, p: Part, t0: Long): DownloadItem? =
        items.filter { it.url == p.url && (it.status in DownloadStatus.NOT_FINISHED || it.startedAt >= t0 - 1500L) }.maxByOrNull { it.startedAt }

    private fun startViaCenter(e: Entry): Boolean {
        val c = appCtx ?: return false
        val st = state(e.id)
        try {
            val d = dir(e); d.mkdirs()
            val need = e.parts.withIndex().filter { iv -> !partOk(d, iv.value) }
            if (need.isEmpty()) return false
            val now = System.currentTimeMillis()
            st.running = true; st.cancel = false; st.error = ""; st.done = 0; st.total = 0; st.bps = 0; st.paused = false; st.updAvail = false
            centerT0[e.id] = now; centerIds.add(e.id)
            val items = ClintDownloadManager.downloadsFlow.value
            for (iv in need) {
                val p = iv.value
                val ex = items.firstOrNull { it.url == p.url && it.status in DownloadStatus.NOT_FINISHED }
                if (ex != null) { if (ex.status == DownloadStatus.PAUSED) ClintDownloadManager.resume(c, ex.id) }
                else ClintDownloadManager.enqueue(c, p.url, centerName(e, iv.index, p), "Joyboy")
            }
            savePs(true); fire()
            try { CheckLog.tap(CheckLog.TOPIC_MODELS, "⬇ بدء تنزيل (مركز التحميلات) · " + e.label, "التنزيل بيظهر في مركز التحميلات") } catch (_: Throwable) {}
            startMonitor()
            return true
        } catch (t: Throwable) {
            LogStore.err("ModelDl:center:" + e.id, t)
            centerIds.remove(e.id); st.running = false
            return false
        }
    }

    private fun startMonitor() {
        if (monitor?.isAlive == true) return
        monitor = Thread {
            while (centerIds.isNotEmpty()) {
                try { centerTick() } catch (t: Throwable) { LogStore.err("ModelDl:monitor", t) }
                try { Thread.sleep(900L) } catch (_: InterruptedException) { break }
            }
        }.apply { isDaemon = true; name = "modeldl-center-monitor" }.also { it.start() }
    }

    private fun centerTick() {
        val c = appCtx ?: return
        val items = ClintDownloadManager.downloadsFlow.value
        val now = System.currentTimeMillis()
        for (id in centerIds.toList()) {
            val e = byId(id); val st = state(id)
            if (e == null) { centerIds.remove(id); continue }
            val d = dir(e)
            val t0 = centerT0[id] ?: now
            var done = 0L; var total = 0L; var bps = 0L
            var err = ""; var active = 0; var paused = 0; var gone = 0
            for ((i, p) in e.parts.withIndex()) {
                if (partOk(d, p)) { val l = File(d, p.name).length(); done += l; total += l; continue }
                val it0 = centerItem(items, p, t0)
                if (it0 == null) { if (now - t0 > 4000L) gone++ else active++; continue }
                done += it0.bytesDownloaded.coerceAtLeast(0L)
                total += if (it0.totalBytes > 0) it0.totalBytes else maxOf(p.minBytes, (e.approxMb.toLong() * 1048576L) / e.parts.size)
                bps += it0.speedBytesPerSec
                when (it0.status) {
                    DownloadStatus.FAILED -> err = (it0.errorMessage ?: "فشل التنزيل").take(120)
                    DownloadStatus.PAUSED -> paused++
                    DownloadStatus.COMPLETE -> {
                        active++
                        val key = id + "#" + i
                        if (it0.completedAt > 0 && now - it0.completedAt > 4000L && centerInstalling.add(key)) {   // onDownloadDone ما اتنادش/فات: نثبّت بإيدينا
                            val f0 = it0.file; val u0 = it0.contentUri
                            Thread { try { installPart(c, e, p, f0, u0) } finally { centerInstalling.remove(key) } }.apply { isDaemon = true }.start()
                        }
                    }
                    else -> active++
                }
            }
            when {
                err.isNotBlank() -> { st.error = err; st.running = false; st.bps = 0; centerIds.remove(id); savePs(true); try { CheckLog.check(CheckLog.TOPIC_MODELS, "model.dl", "⬇ تنزيل " + e.label, "يكتمل ويكون جاهز", "فشل: " + err, false) } catch (_: Throwable) {} }
                active == 0 && paused == 0 && gone > 0 -> { st.running = false; st.paused = true; st.bps = 0; centerIds.remove(id); savePs(true) }   // اتلغى من مركز التحميلات
                active == 0 && paused > 0 -> { st.running = false; st.paused = true; st.bps = 0; savePs() }
                else -> { st.running = true; st.paused = false; st.error = ""; st.total = maxOf(st.total, total); st.done = maxOf(st.done, done); st.bps = bps; savePs() }
            }
            fire()
        }
    }

    /** بيتنده من مدير التحميل لما أي تنزيل يخلص (JoyApp.onDownloadDone): لو جزء موديل بنثبّته */
    fun onCenterDone(c: android.content.Context, name: String, file: File?, uri: String?, url: String) {
        if (!name.startsWith(CENTER_PREFIX)) return
        val m = Regex("^" + Regex.escape(CENTER_PREFIX) + "(.+?)__(\\d+)__(.+?)(?: \\(\\d+\\))?$").find(name) ?: return
        val e = byId(m.groupValues[1]) ?: return
        val p = e.parts.firstOrNull { it.url == url } ?: e.parts.getOrNull(m.groupValues[2].toIntOrNull() ?: -1) ?: return
        val key = e.id + "#" + e.parts.indexOf(p)
        if (!centerInstalling.add(key)) return
        Thread { try { installPart(c.applicationContext, e, p, file, uri) } finally { centerInstalling.remove(key) } }.apply { isDaemon = true; this.name = "modeldl-install" }.start()
    }

    /** نسخ الملف المنزّل لمجلد الموديل ← تحقق ← rename ← لو كل الأجزاء وصلت نكمّل (فك zip + الحالة) */
    private fun installPart(c: android.content.Context, e: Entry, p: Part, file: File?, uri: String?) {
        val st = state(e.id)
        try {
            val d = dir(e); d.mkdirs()
            if (!partOk(d, p)) {
                val dst = File(d, p.name); val tmp = File(d, p.name + ".part")
                val ins = if (file != null && file.isFile) file.inputStream() else if (uri != null) c.contentResolver.openInputStream(android.net.Uri.parse(uri)) else null
                if (ins == null) throw java.io.IOException("الملف المنزّل مش موجود (" + p.name + ")")
                tmp.delete()
                ins.use { i -> FileOutputStream(tmp).use { o -> i.copyTo(o, 65536) } }
                if (tmp.length() < p.minBytes) { val n = tmp.length(); tmp.delete(); throw java.io.IOException("الملف ناقص (" + p.name + ": " + n + "/" + p.minBytes + ") — جرّب «من الأول»") }
                if (p.sha256.isNotBlank() && !sha256Of(tmp).equals(p.sha256, true)) { tmp.delete(); throw java.io.IOException("بصمة " + p.name + " مش مطابقة — جرّب «من الأول»") }
                if (dst.exists()) dst.delete()
                if (!tmp.renameTo(dst)) throw java.io.IOException("فشل حفظ " + p.name)
            }
            try { if (file != null && file.isFile) file.delete() else if (uri != null) c.contentResolver.delete(android.net.Uri.parse(uri), null, null) } catch (_: Throwable) {}
            finishCenter(e)
        } catch (t: Throwable) {
            st.error = (t.message ?: t.javaClass.simpleName).take(120); st.running = false; st.bps = 0
            centerIds.remove(e.id); savePs(true); fire()
            LogStore.err("ModelDl:install:" + e.id, t)
        }
    }

    @Synchronized private fun finishCenter(e: Entry) {
        val st = state(e.id); val d = dir(e)
        if (e.parts.any { !partOk(d, it) }) { fire(); return }   // لسه أجزاء بتتنزّل
        try {
            for (p in e.parts) if (p.unzip) { val zf = File(d, p.name); if (zf.isFile) try { unzipInto(zf, d) } catch (t: Throwable) { throw java.io.IOException("فك ضغط " + p.name + " فشل: " + (t.message ?: "").take(60)) } }
            try { d.listFiles()?.forEach { if (it.name.endsWith(".part")) it.delete() } } catch (_: Throwable) {}
            val meta = org.json.JSONObject()
            for (p in e.parts) meta.put(p.name, org.json.JSONObject().put("size", File(d, p.name).length()))
            psPutMeta(e.id, meta)
            val sum = e.parts.sumOf { File(d, it.name).length() }
            st.error = ""; st.paused = false; st.running = false; st.bps = 0; st.total = sum; st.done = sum
            centerIds.remove(e.id)
            savePs(true)
            try { CheckLog.check(CheckLog.TOPIC_MODELS, "model.dl", "⬇ تنزيل " + e.label, "يكتمل ويكون جاهز", "اكتمل ✔", true) } catch (_: Throwable) {}
        } catch (t: Throwable) { st.error = (t.message ?: t.javaClass.simpleName).take(120); st.running = false; centerIds.remove(e.id); savePs(true); LogStore.err("ModelDl:finish:" + e.id, t) }
        fire()
    }

    /** يلغي تنزيلات الموديل في مركز التحميلات (حذف/من الأول) */
    private fun cancelCenter(e: Entry) {
        val c = appCtx ?: return
        val was = centerIds.remove(e.id)
        try {
            val items = ClintDownloadManager.downloadsFlow.value
            for (p in e.parts) items.filter { it.url == p.url && it.status in DownloadStatus.NOT_FINISHED }.forEach { ClintDownloadManager.remove(c, it.id, true) }
        } catch (t: Throwable) { LogStore.err("ModelDl:cancelCenter", t) }
        if (was) { val st = state(e.id); st.running = false; st.bps = 0 }
    }

    /** إيقاف مؤقت لتنزيل ماشي في مركز التحميلات */
    private fun pauseCenter(e: Entry) {
        val c = appCtx ?: return
        try {
            val items = ClintDownloadManager.downloadsFlow.value
            for (p in e.parts) items.filter { it.url == p.url && it.status in DownloadStatus.ACTIVELY_WORKING + DownloadStatus.QUEUED }.forEach { ClintDownloadManager.pauseByUser(c, it.id) }
        } catch (t: Throwable) { LogStore.err("ModelDl:pauseCenter", t) }
    }

    private fun startDirect(e: Entry) {
        val st = state(e.id)
        if (st.running) return
        if (ready(e) != null) { st.error = ""; st.paused = false; st.updAvail = false; savePs(true); fire(); return }   // (v1573 — بند ٤) منزّل وسليم = مفيش حاجة تتعمل — كان بيصفر التقدم ويبدأ من جديد فيبان «رجع لـ 0%»
        st.running = true; st.cancel = false; st.error = ""; st.done = 0; st.total = 0; st.bps = 0; st.paused = false; st.updAvail = false
        savePs(true); fire()
        try { CheckLog.tap(CheckLog.TOPIC_MODELS, "⬇ بدء تنزيل · " + e.label, "التنزيل يبدأ/يكمّل") } catch (_: Throwable) {}   // (v1576) تشيك لوج
        Thread {
            try {
                val d = dir(e); d.mkdirs()
                var total = 0L
                val sizes = LongArray(e.parts.size)
                for ((i, p) in e.parts.withIndex()) { sizes[i] = headLen(p.url); total += sizes[i] }
                st.total = total
                var base = 0L
                var t0 = System.currentTimeMillis(); var b0 = 0L
                val meta = org.json.JSONObject()
                for ((i, p) in e.parts.withIndex()) {
                    val dst = File(d, p.name)
                    if (dst.isFile && dst.length() >= p.minBytes && (sizes[i] <= 0 || dst.length() == sizes[i])) { base += dst.length(); st.done = maxOf(st.done, base); meta.put(p.name, org.json.JSONObject().put("size", dst.length())); continue }
                    val part = File(d, p.name + ".part")
                    var pEtag = ""; var pLastmod = ""
                    var servedLen = 0L   // (v1591) الطول الكامل من استجابة الـGET الفعلية (أصدق من HEAD: بروكسي/سيرفر ممكن يدّي HEAD طول مختلف)
                    // (v1548) كل جزء بيتحاول لحد 5 مرات: الشبكات الضعيفة بتقطع القراءة في النص — كل محاولة بتكمّل من ملف الـ .part مش من الصفر
                    var tries = 0
                    while (true) {
                        tries++
                        var have = if (part.isFile) part.length() else 0L
                        try {
                            val c = java.net.URL(p.url).openConnection() as java.net.HttpURLConnection
                            c.connectTimeout = 20000; c.readTimeout = 30000
                            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)"); c.setRequestProperty("Accept-Encoding", "identity")   // (v1682) بدون gzip: أندرويد كان بيفك الضغط ويشيل Content-Length، وHEAD بيرجّع الحجم المضغوط ← «الملف ناقص» في ملفات النص (مفاتيح OCR)
                            if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
                            val code = c.responseCode
                            if (code == 200 && have > 0) have = 0L   // السيرفر مش بيدعم الاستكمال: الجزء بينزّل من الأول
                            else if (code == 416) {   // (v1573 — بند ٤) الـ .part واصل للنهاية بس ما اتحوّلش لملف نهائي (قفلة في اللحظة الحرجة) — كان بيعمل ٥ محاولات فاشلة وخطأ دائم؛ دلوقتي بيكتمل عادي
                                c.disconnect()
                                if (part.isFile && (sizes[i] <= 0 || part.length() == sizes[i])) break
                                part.delete(); have = 0L
                                throw java.io.IOException("HTTP 416 — " + p.name)
                            }
                            else if (code == 429 || code == 503) { val ra = c.getHeaderField("Retry-After")?.toLongOrNull() ?: 0L; c.disconnect(); throw java.io.IOException("RETRY_LIMIT:" + ra + ":" + code) }   // (v1597) حد المعدل (مشاركة IP على 4G/بروكسي): backoff باحترام Retry-After بدل ٥ محاولات سريعة فاشلة — عطل OCR عند علي ٩:٠٨م
                            else if (code != 200 && code != 206) { c.disconnect(); throw java.io.IOException("HTTP $code — " + p.name) }
                            val want = if (code == 206 && c.contentLengthLong > 0) have + c.contentLengthLong else c.contentLengthLong   // (v1580) الطول المتوقع من الاستجابة نفسها مش من HEAD (206: اللي عندنا + الباقي)
                            if (want > 0) servedLen = want   // (v1591)
                            if (pEtag.isEmpty()) { pEtag = c.getHeaderField("ETag") ?: ""; pLastmod = c.getHeaderField("Last-Modified") ?: "" }
                            FileOutputStream(part, have > 0).use { o ->
                                c.inputStream.use { ins ->
                                    val buf = ByteArray(65536); var got = have
                                    while (true) {
                                        if (st.cancel) { c.disconnect(); throw java.io.IOException("اتلغى") }
                                        val n = ins.read(buf); if (n < 0) break
                                        o.write(buf, 0, n); got += n
                                        st.done = maxOf(st.done, base + got)   // (v1573 — بند ٤) التقدم مايرجعش ورا أبدًا (كان بيحصل لو السيرفر رد 200 على طلب استكمال)
                                        val now = System.currentTimeMillis()
                                        if (now - t0 >= 700) { st.bps = ((st.done - b0) * 1000L) / (now - t0).coerceAtLeast(1); t0 = now; b0 = st.done; fire(); savePs() }
                                    }
                                    if (want > 0 && got != want) { c.disconnect(); throw java.io.IOException("الاتصال قفل في نص الجزء ($got/$want بايت) — المحاولة الجاية بتكمّل من مكانه") }   // (v1580) EOF نضيف قبل الوقت كان بيتحسب «نجاح ناقص» (سبب خطأ «الملف ناقص بعد التنزيل»)
                                }
                            }
                            c.disconnect()
                            // (v1592) تحقق الحجم جوه حلقة المحاولات: النقص = استئناف تلقائي بـRange من مكانه مش خطأ نهائي — الرد المقطّع (chunked، من غير طول معلن) اللي بيترمّي نصّه على شبكات ضعيفة/بروكسي كان بيفشل هنا حتميًا من أول start()
                            var expect0 = if (servedLen > 0) servedLen else sizes[i]
                            if (expect0 <= 0L) expect0 = probeLen(p.url)   // (v1597) ممنوع قبول ملف بحجم مجهول: كان بيتحفظ ناقص ← «الملف ناقص» النهائي + إعادة من الصفر في حلقة (عطل OCR ٩:٠٨م)
                            if (expect0 > 0 && part.length() != expect0) throw java.io.IOException("RETRY_SHORT:" + expect0)
                            if (part.length() < p.minBytes) throw java.io.IOException("RETRY_SHORT:" + p.minBytes)   // (v1597) minBytes بيتفحص قبل التسمية مش بعدها — الجزء الناقص مابيترمّيش على الفحص النهائي
                            break
                        } catch (t: Throwable) {
                            val shortMsg = t.message
                            if (shortMsg != null && shortMsg.startsWith("RETRY_LIMIT:")) {   // (v1597) 429/503: backoff طويل باحترام Retry-After، و٨ محاولات مش ٥
                                if (tries >= 8) throw java.io.IOException("السيرفر مشغول (HTTP " + shortMsg.substringAfterLast(":") + ") — جرّب بعد شوية، التنزيل بيكمّل من مكانه")
                                val ra = shortMsg.split(":").getOrNull(1)?.toLongOrNull() ?: 0L
                                LogStore.add("⚠ السيرفر قيّد المعدل — محاولة " + (tries + 1) + " من 8 بعد " + (if (ra > 0) ra else 5L * tries) + " ثانية (الجزء المنزّل محفوظ)")
                                fire()
                                try { Thread.sleep(((if (ra > 0) ra else 5L * tries).coerceAtMost(45L)) * 1000L) } catch (_: InterruptedException) { throw t }
                                continue
                            }
                            if (shortMsg != null && shortMsg.startsWith("RETRY_HASH:")) {
                                if (tries >= 5) throw java.io.IOException("الملف وصل بحجم مضبوط بس المحتوى مختلف عن المتوقع (" + p.name + ") — ممكن اتبدّل على السيرفر")
                                LogStore.add("⚠ " + p.name + ": الهاش مختلف — بيتم التنزيل من الأول (محاولة " + (tries + 1) + " من 5)")
                                fire()
                                try { Thread.sleep(2000L * tries) } catch (_: InterruptedException) { throw t }
                                continue
                            }
                            if (shortMsg != null && shortMsg.startsWith("RETRY_SHORT:")) {
                                if (tries >= 5) throw java.io.IOException("الملف ناقص (" + p.name + ": " + part.length() + "/" + shortMsg.removePrefix("RETRY_SHORT:") + " بعد 5 محاولات) — اضغط تنزيل تاني يكمّل")
                                val exp = shortMsg.removePrefix("RETRY_SHORT:").toLongOrNull() ?: 0L
                                if (exp > 0 && part.length() > exp) { part.delete(); servedLen = 0L }   // أطول من المتوقع = تالف (إلحاق مزدوج مثلًا): من الأول مش استئناف
                                LogStore.add("⚠ " + p.name + " نزل ناقص (" + part.length() + "/" + exp + ") — محاولة " + (tries + 1) + " من 5 بتكمّل من مكانها")
                                fire()
                                try { Thread.sleep(1500L * tries) } catch (_: InterruptedException) { throw t }
                                continue
                            }
                            if (st.cancel || tries >= 5) throw t
                            LogStore.add("⚠ تنزيل " + p.name + " اتقطع (" + (t.message ?: t.javaClass.simpleName).take(50) + ") — محاولة " + (tries + 1) + " من 5 بتكمّل من مكانها")
                            fire()
                            try { Thread.sleep(1500L * tries) } catch (_: InterruptedException) { throw t }
                        }
                    }
                    if (dst.exists()) dst.delete()
                    if (!part.renameTo(dst)) throw java.io.IOException("فشل حفظ " + p.name)
                    meta.put(p.name, org.json.JSONObject().put("size", dst.length()).put("etag", pEtag).put("lastmod", pLastmod))   // (v1573 — بند ٦) أساس فحص التحديثات
                    base += dst.length(); st.done = maxOf(st.done, base)
                }
                psPutMeta(e.id, meta)
                // (v1573 — بند ٤) تحقق نهائي: «تم التنزيل» مابتظهرش غير والملفات كلها موجودة وسليمة فعلًا — وأي .part ضايع بيتمسح
                // (v1591) الخطأ بيحدد الملف الناقص بالظبط وحجمه (تشخيص أسرع بدل الرسالة العامة)
                val bad = e.parts.firstOrNull { val f = File(d, it.name); !f.isFile || f.length() < it.minBytes }
                if (bad != null) { val f = File(d, bad.name); throw java.io.IOException("الملف ناقص (" + bad.name + ": " + (if (f.isFile) f.length() else 0) + "/" + bad.minBytes + ") — جرّب زرار «من الأول»") }
                for (p in e.parts) if (p.unzip) {   // (v1586) فك الأجزاء المضغوطة (zip) جوه مجلد الموديل
                    val zf = File(d, p.name)
                    if (zf.isFile) try { unzipInto(zf, d) } catch (t: Throwable) { throw java.io.IOException("فك ضغط " + p.name + " فشل: " + (t.message ?: "").take(60)) }
                }
                try { d.listFiles()?.forEach { if (it.name.endsWith(".part")) it.delete() } } catch (_: Throwable) {}
                st.error = ""; st.paused = false
                st.bps = 0
                savePs(true)
                try { CheckLog.check(CheckLog.TOPIC_MODELS, "model.dl", "⬇ تنزيل " + e.label, "يكتمل ويكون جاهز", "اكتمل ✔", true) } catch (_: Throwable) {}   // (v1574) تشيك لوج
            } catch (t: Throwable) {
                if (st.cancel) { st.error = ""; st.paused = true }   // (v1573 — بند ٥) الإيقاف المؤقت/الإلغاء مش «خطأ» — الدايرة كانت بتظهر ⚠ «اتلغى»
                else { st.error = (t.message ?: t.javaClass.simpleName).take(120); try { CheckLog.check(CheckLog.TOPIC_MODELS, "model.dl", "⬇ تنزيل " + e.label, "يكتمل ويكون جاهز", "فشل: " + st.error, false) } catch (_: Throwable) {} }   // (v1574) تشيك لوج
                savePs(true)
                LogStore.err("ModelDl:" + e.id, t)
            } finally { st.running = false; st.bps = 0; fire() }
        }.apply { isDaemon = true; name = "modeldl-" + e.id }.start()
    }

    /** (v1586 — طلب علي ٢:٢٣م) إعادة تحميل من الأول: بيمسح ملفات الموديل كلها وينزّل من الصفر (لما الموديل يكون مش شغال كويس) */
    fun reload(e: Entry) {
        val st = state(e.id)
        if (st.running) return
        try { dir(e).deleteRecursively() } catch (_: Throwable) {}
        st.error = ""; st.done = 0; st.total = 0; st.paused = false
        synchronized(psLock) { try { psObj.optJSONObject("entries")?.remove(e.id) } catch (_: Throwable) {} }
        savePs(true)
        try { ToolBox.resetHandles() } catch (_: Throwable) {}   // مقابض الموديل المحذوف ما تفضلش مستعملة
        start(e)
    }

    /** (v1586 — طلب علي ٢:٢٣م) تاريخ نسخة الموديل المنزّل (من هيدر Last-Modified المحفوظ وقت التنزيل) — null لو مش معروف */
    fun versionInfo(e: Entry): String? {
        if (ready(e) == null) return null
        for (p in e.parts) {
            val lm = psMeta(e.id, p.name)?.optString("lastmod", "") ?: ""
            if (lm.isBlank()) continue
            try {
                val dt = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US).parse(lm)
                if (dt != null) return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(dt)
            } catch (_: Throwable) {}
        }
        return null
    }

    /** (v1586) فك zip جوه مجلد (حماية من مسارات خارجية) */
    private fun unzipInto(zip: File, dst: File) {
        java.util.zip.ZipFile(zip).use { z ->
            val es = z.entries()
            while (es.hasMoreElements()) {
                val en = es.nextElement()
                val nm = en.name.replace('\\', '/')
                if (nm.contains("..")) continue
                val out = File(dst, nm)
                if (en.isDirectory) { out.mkdirs(); continue }
                out.parentFile?.mkdirs()
                z.getInputStream(en).use { i -> FileOutputStream(out).use { o -> i.copyTo(o, 65536) } }
            }
        }
    }

    private fun headLen(url: String): Long = try {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.requestMethod = "HEAD"; c.connectTimeout = 15000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)"); c.setRequestProperty("Accept-Encoding", "identity")   // (v1682) بدون gzip: أندرويد كان بيفك الضغط ويشيل Content-Length، وHEAD بيرجّع الحجم المضغوط ← «الملف ناقص» في ملفات النص (مفاتيح OCR)
        val n = c.contentLengthLong; c.disconnect(); n
    } catch (_: Throwable) { 0L }

    fun fmtMb(b: Long): String = if (b >= 1073741824L) "%.2f جيجا".format(b / 1073741824.0) else "%.1f ميجا".format(b / 1048576.0)
    fun fmtEta(e: State): String {
        if (e.bps <= 0 || e.total <= 0) return "—"
        val s = ((e.total - e.done) / e.bps).coerceAtLeast(0)
        return if (s >= 3600) "${s / 3600}س ${(s % 3600) / 60}د" else if (s >= 60) "${s / 60}د ${s % 60}ث" else "${s}ث"
    }
}
