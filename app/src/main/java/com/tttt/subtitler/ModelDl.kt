package com.tttt.subtitler

import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * (v1532) مركز تنزيل الموديلات — عام ومحايد: مابيعرفش اسم أي محرك.
 * كل محرك بيسجّل موديلاته (Entry) من عنده؛ الواجهة (صفحة المزيد) بتعرض السجل كله بشريط تقدم ومقاس وسرعة ومتبقي.
 * الحالة بتتحفظ (الملف الناقص .part بيكمّل من مكانه) وبتفضل بعد قفل التطبيق. ما اتجرّبش على جهاز.
 */
object ModelDl {
    /** (v1572) قسم «إضافات أخرى» في مركز التحميلات: أي ملفات مساعدة مش تبع محرك بتتسجّل بالجروب ده وبتظهر في قسم لوحدها */
    const val EXTRA_GROUP = "🧩 إضافات أخرى"
    /** ملف واحد من الموديل: رابط ← اسم الملف داخل مجلد الموديل */
    class Part(val url: String, val name: String, val minBytes: Long = 1000L)
    /** موديل واحد: relPath = مجلد/ملف تحت مجلد الموديلات. note = «بيناسب إيه». group = اسم القسم في الواجهة.
     * (v1572) بيانات عرض مركز التحميلات الجديد (كل محرك بيمرّرها من عنده، الواجهة محايدة): secOrder ترتيب القسم · tint لونه ·
     * sub اسم المجموعة الفرعية جوه صفحة القسم (لغة/درجة جودة — فاضي = من غير عنوان) · star = ⭐ مقترح · secName/secDesc اسم القسم ووصفه */
    class Entry(val id: String, val group: String, val label: String, val approxMb: Int, val note: String, val license: String,
                val relDir: String, val parts: List<Part>,
                val secOrder: Int = 50, val tint: Int = 0, val sub: String = "", val star: Boolean = false,
                val secName: String = "", val secDesc: String = "")

    class State(val id: String) {
        @Volatile var running = false
        @Volatile var done = 0L
        @Volatile var total = 0L
        @Volatile var bps = 0L
        @Volatile var error = ""
        @Volatile var cancel = false
    }

    private val entries = ArrayList<Entry>()
    private val states = ConcurrentHashMap<String, State>()
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    @Volatile private var root: File? = null
    @Volatile private var legacyRoots: List<File> = emptyList()

    /** base = مجلد التطبيق الداخلي. extra = أماكن قديمة للموديلات (بتتنقل لمكان المركز مرة واحدة) */
    fun init(base: File, extra: List<File> = emptyList()) { root = File(base, "models"); root?.mkdirs(); legacyRoots = listOf(base) + extra }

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
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun fire() { for (l in listeners) try { l() } catch (_: Throwable) {} }

    fun dir(e: Entry): File = File(root ?: File("/nonexistent"), e.relDir)
    /** مجلد الموديل لو كل ملفاته نازلة وسليمة، وإلا null */
    fun ready(e: Entry): File? {
        val d = dir(e)
        for (p in e.parts) { val f = File(d, p.name); if (!f.isFile || f.length() < p.minBytes) return null }
        return d
    }
    fun isReady(id: String): Boolean = byId(id)?.let { ready(it) != null } ?: false
    fun sizeOnDisk(e: Entry): Long = dir(e).listFiles()?.sumOf { it.length() } ?: 0L
    fun delete(e: Entry) { try { dir(e).deleteRecursively() } catch (_: Throwable) {}; state(e.id).error = ""; fire() }

    fun cancel(id: String) { state(id).cancel = true }

    fun start(e: Entry) {
        val st = state(e.id)
        if (st.running) return
        st.running = true; st.cancel = false; st.error = ""; st.done = 0; st.total = 0; st.bps = 0
        fire()
        Thread {
            try {
                val d = dir(e); d.mkdirs()
                var total = 0L
                val sizes = LongArray(e.parts.size)
                for ((i, p) in e.parts.withIndex()) { sizes[i] = headLen(p.url); total += sizes[i] }
                st.total = total
                var base = 0L
                var t0 = System.currentTimeMillis(); var b0 = 0L
                for ((i, p) in e.parts.withIndex()) {
                    val dst = File(d, p.name)
                    if (dst.isFile && dst.length() >= p.minBytes && (sizes[i] <= 0 || dst.length() == sizes[i])) { base += dst.length(); st.done = base; continue }
                    val part = File(d, p.name + ".part")
                    // (v1548) كل جزء بيتحاول لحد 5 مرات: الشبكات الضعيفة بتقطع القراءة في النص (Software caused connection abort) — كل محاولة بتكمّل من ملف الـ .part مش من الصفر
                    var tries = 0
                    while (true) {
                        tries++
                        var have = if (part.isFile) part.length() else 0L
                        try {
                            val c = java.net.URL(p.url).openConnection() as java.net.HttpURLConnection
                            c.connectTimeout = 20000; c.readTimeout = 30000
                            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                            if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
                            val code = c.responseCode
                            if (code == 200 && have > 0) have = 0L
                            else if (code != 200 && code != 206) { c.disconnect(); throw java.io.IOException("HTTP $code — " + p.name) }
                            FileOutputStream(part, have > 0).use { o ->
                                c.inputStream.use { ins ->
                                    val buf = ByteArray(65536); var got = have
                                    while (true) {
                                        if (st.cancel) { c.disconnect(); throw java.io.IOException("اتلغى") }
                                        val n = ins.read(buf); if (n < 0) break
                                        o.write(buf, 0, n); got += n
                                        st.done = base + got
                                        val now = System.currentTimeMillis()
                                        if (now - t0 >= 700) { st.bps = ((st.done - b0) * 1000L) / (now - t0).coerceAtLeast(1); t0 = now; b0 = st.done; fire() }
                                    }
                                }
                            }
                            c.disconnect()
                            break
                        } catch (t: Throwable) {
                            if (st.cancel || tries >= 5) throw t
                            LogStore.add("⚠ تنزيل " + p.name + " اتقطع (" + (t.message ?: t.javaClass.simpleName).take(50) + ") — محاولة " + (tries + 1) + " من 5 بتكمّل من مكانها")
                            fire()
                            try { Thread.sleep(1500L * tries) } catch (_: InterruptedException) { throw t }
                        }
                    }
                    if (sizes[i] > 0 && part.length() != sizes[i]) throw java.io.IOException("الملف ناقص (" + p.name + ") — اضغط تنزيل تاني يكمّل")
                    if (dst.exists()) dst.delete()
                    if (!part.renameTo(dst)) throw java.io.IOException("فشل حفظ " + p.name)
                    base += dst.length(); st.done = base
                }
                st.bps = 0
            } catch (t: Throwable) {
                st.error = (t.message ?: t.javaClass.simpleName).take(120)
                LogStore.err("ModelDl:" + e.id, t)
            } finally { st.running = false; st.bps = 0; fire() }
        }.apply { isDaemon = true; name = "modeldl-" + e.id }.start()
    }

    private fun headLen(url: String): Long = try {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.requestMethod = "HEAD"; c.connectTimeout = 15000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
        val n = c.contentLengthLong; c.disconnect(); n
    } catch (_: Throwable) { 0L }

    fun fmtMb(b: Long): String = if (b >= 1073741824L) "%.2f جيجا".format(b / 1073741824.0) else "%.1f ميجا".format(b / 1048576.0)
    fun fmtEta(e: State): String {
        if (e.bps <= 0 || e.total <= 0) return "—"
        val s = ((e.total - e.done) / e.bps).coerceAtLeast(0)
        return if (s >= 3600) "${s / 3600}س ${(s % 3600) / 60}د" else if (s >= 60) "${s / 60}د ${s % 60}ث" else "${s}ث"
    }
}
