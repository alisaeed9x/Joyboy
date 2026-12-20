package com.tttt.subtitler

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer
import java.nio.channels.FileChannel

/**
 * (v2119 — طلب علي) القوايم الكاملة للمحتوى المخالف — بتتنزّل من «مركز الموديلات» (مش جوه الـAPK):
 *  • LDNOOBW (كلمات عربي + إنجليزي، CC BY 4.0): كلمات «ضعيفة» — لازم اتنين مختلفين في نفس الاسم (Protected.textHit).
 *  • UT1 adult (دومينات، CC BY-SA 4.0، حوالي 4.6 مليون دومين): بيتحوّل مرة واحدة لفهرس هاشات 64-بت مرتّب على القرص (adult.idx)
 *    ويتقرا بـmemory-map وبحث ثنائي — من غير ما نحمّل ملايين النصوص في الرام.
 * قبل التنزيل بيشتغل بالبذرة بس (Protected). بعد التنزيل بيتحمّل لوحده في الخلفية.
 */
object ProtLists {
    const val LDN_ID = "prot-ldnoobw"
    const val UT1_ID = "prot-ut1"
    private const val GRP = "🔒 الحماية (المحتوى المخالف)"
    private const val SEC = "🔒 الحماية"
    private const val SEC_D = "قوايم كشف المحتوى المخالف (اختيارية) — بتزوّد البذرة الصغيرة اللي في التطبيق. بتتنزّل لوحدها وبتشتغل من غير نت"
    private const val LDN_BASE = "https://raw.githubusercontent.com/LDNOOBW/List-of-Dirty-Naughty-Obscene-and-Otherwise-Bad-Words/master/"
    private const val UT1_URL = "https://dsi.ut-capitole.fr/blacklists/download/adult.tar.gz"

    @Volatile private var weakWords: Set<String> = emptySet()
    @Volatile private var weakPhrases: List<String> = emptyList()
    @Volatile private var idx: LongBuffer? = null
    @Volatile private var sig = ""

    fun attach() {
        try {
            val tint = JT.CREAM.toInt()
            ModelDl.register(listOf(
                ModelDl.Entry(LDN_ID, GRP, "🔒 قوايم كلمات المحتوى المخالف (عربي + إنجليزي)", 1,
                    "بتزوّد كشف الاسم بقايمة كلمات أكبر (LDNOOBW). الكلمة الواحدة منها مش كفاية — لازم اتنين في نفس الاسم عشان الإيجابيات الكاذبة تقل", "CC BY 4.0 (LDNOOBW)", "prot-ldnoobw",
                    listOf(ModelDl.Part(LDN_BASE + "ar", "ldn_ar.txt", 100L), ModelDl.Part(LDN_BASE + "en", "ldn_en.txt", 500L)),
                    46, tint, "", false, SEC, SEC_D),
                ModelDl.Entry(UT1_ID, GRP, "🔒 قايمة المواقع المخالفة (UT1 adult)", 20,
                    "حوالي 4.6 مليون دومين لمواقع الكبار — لو دومين صفحة الفيديو أو رابطه فيها يتحمّى. بيتحوّل لفهرس على الجهاز مرة واحدة بعد التنزيل (لحظات)", "CC BY-SA 4.0 (UT1 — جامعة تولوز كابيتول)", "prot-ut1",
                    listOf(ModelDl.Part(UT1_URL, "adult.tar.gz", 1_000_000L)),
                    46, tint, "", false, SEC, SEC_D)))
        } catch (t: Throwable) { LogStore.err("ProtLists:attach", t) }
        try { ModelDl.addListener { refresh(false) } } catch (_: Throwable) {}
        refresh(true)
    }

    private fun refresh(force: Boolean) {
        try {
            val ldn = ModelDl.byId(LDN_ID); val ut = ModelDl.byId(UT1_ID)
            val s = (ldn?.let { ModelDl.ready(it) != null } ?: false).toString() + "|" + (ut?.let { e -> ModelDl.ready(e)?.let { File(it, "adult.tar.gz").length() } } ?: -1L)
            synchronized(this) { if (!force && s == sig) return; sig = s }
            Thread { load(ldn, ut) }.apply { isDaemon = true; name = "prot-lists"; priority = Thread.MIN_PRIORITY }.start()
        } catch (t: Throwable) { LogStore.err("ProtLists:refresh", t) }
    }

    private fun load(ldn: ModelDl.Entry?, ut: ModelDl.Entry?) {
        try {
            val words = HashSet<String>(); val phr = ArrayList<String>()
            val d = ldn?.let { ModelDl.ready(it) }
            if (d != null) for (n in listOf("ldn_ar.txt", "ldn_en.txt")) try {
                File(d, n).forEachLine { raw ->
                    val t = Protected.normalize(raw)
                    if (t.length >= 2) {
                        if (t.contains(' ')) { if (t.split(' ').all { it.length >= 2 }) phr.add(t) } else words.add(t)
                    }
                }
            } catch (_: Throwable) {}
            weakWords = words; weakPhrases = phr
        } catch (t: Throwable) { LogStore.err("ProtLists:words", t) }
        try {
            val ud = ut?.let { ModelDl.ready(it) }
            if (ud == null) idx = null else openIdx(ud)
        } catch (t: Throwable) { LogStore.err("ProtLists:ut1", t); idx = null }
    }

    /** عدد الإشارات الضعيفة (كلمات/جمل مختلفة) في الاسم — بيقف عند 2 */
    fun weakHits(toks: List<String>, padded: String): Int {
        val ww = weakWords; val wp = weakPhrases
        if (ww.isEmpty() && wp.isEmpty()) return 0
        var c = 0
        val seen = HashSet<String>()
        for (t in toks) if (t in ww && seen.add(t)) { c++; if (c >= 2) return c }
        for (p in wp) if (padded.contains(" $p ") && seen.add(p)) { c++; if (c >= 2) return c }
        return c
    }

    fun hasDomain(h: String): Boolean {
        val lb = idx ?: return false
        return try {
            val key = fnv(h.toByteArray(Charsets.UTF_8), h.toByteArray(Charsets.UTF_8).size)
            var lo = 0; var hi = lb.limit() - 1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                val v = lb.get(mid)
                if (v < key) lo = mid + 1 else if (v > key) hi = mid - 1 else return true
            }
            false
        } catch (_: Throwable) { false }
    }

    /** وصف قصير للحالة (الفولدر الآمن بيعرضه) */
    fun info(): String {
        val a = weakWords.size + weakPhrases.size
        val b = idx?.limit() ?: 0
        return "كلمات إضافية: " + (if (a > 0) a.toString() else "لسه ما اتنزّلتش") + " · مواقع: " + (if (b > 0) "%,d".format(b) else "لسه ما اتنزّلتش")
    }

    // ───── فهرس UT1 ─────
    private fun fnv(b: ByteArray, len: Int): Long {
        var h = -3750763034362895579L   // 0xcbf29ce484222325
        for (i in 0 until len) {
            var c = b[i].toInt() and 0xff
            if (c in 65..90) c += 32
            h = (h xor c.toLong()) * 1099511628211L
        }
        return h
    }

    private fun openIdx(d: File) {
        val tar = File(d, "adult.tar.gz"); val ix = File(d, "adult.idx"); val stamp = File(d, "adult.idx.src")
        val want = tar.length().toString() + ":" + tar.lastModified()
        val fresh = ix.isFile && ix.length() >= 8 && stamp.isFile && (try { stamp.readText() } catch (_: Throwable) { "" }) == want
        if (!fresh) {
            if (!build(tar, ix)) { idx = null; return }
            try { stamp.writeText(want) } catch (_: Throwable) {}
        }
        java.io.RandomAccessFile(ix, "r").use { raf ->
            val mb = raf.channel.map(FileChannel.MapMode.READ_ONLY, 0, raf.length())
            idx = mb.order(ByteOrder.BIG_ENDIAN).asLongBuffer()
        }
    }

    private fun readFully(i: java.io.InputStream, b: ByteArray, n: Int): Boolean {
        var o = 0
        while (o < n) { val r = i.read(b, o, n - o); if (r < 0) return false; o += r }
        return true
    }

    private fun skipFully(i: java.io.InputStream, n: Long) {
        var left = n
        val junk = ByteArray(1 shl 14)
        while (left > 0) { val r = i.read(junk, 0, minOf(junk.size.toLong(), left).toInt()); if (r < 0) return; left -= r }
    }

    private fun build(tar: File, out: File): Boolean {
        var arr = LongArray(1 shl 22)
        var n = 0
        try {
            java.util.zip.GZIPInputStream(java.io.BufferedInputStream(java.io.FileInputStream(tar), 1 shl 16), 1 shl 16).use { gz ->
                val hdr = ByteArray(512)
                while (true) {
                    if (!readFully(gz, hdr, 512)) break
                    if (hdr[0].toInt() == 0) break
                    val name = String(hdr, 0, 100, Charsets.UTF_8).trim { it == '\u0000' || it == ' ' }
                    val size = (String(hdr, 124, 12, Charsets.US_ASCII).trim { it == '\u0000' || it == ' ' }).toLongOrNull(8) ?: 0L
                    val type = (hdr[156].toInt() and 0xff).toChar()
                    val isDomains = (type == '0' || type == '\u0000') && name.endsWith("adult/domains")
                    if (isDomains) {
                        var left = size
                        val buf = ByteArray(1 shl 16)
                        val line = ByteArray(512)
                        var ll = 0
                        while (left > 0) {
                            val r = gz.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                            if (r < 0) throw java.io.EOFException()
                            left -= r
                            for (i in 0 until r) {
                                val b = buf[i]
                                if (b == 10.toByte()) {
                                    if (ll > 0) {
                                        if (n == arr.size) arr = arr.copyOf(arr.size + (arr.size shr 1))
                                        arr[n++] = fnv(line, ll); ll = 0
                                    }
                                } else if (b != 13.toByte() && ll < line.size) { line[ll++] = b }
                            }
                        }
                        if (ll > 0) { if (n == arr.size) arr = arr.copyOf(arr.size + 1024); arr[n++] = fnv(line, ll) }
                        skipFully(gz, (512 - size % 512) % 512)
                        break
                    } else {
                        skipFully(gz, size + (512 - size % 512) % 512)
                    }
                }
            }
            if (n == 0) return false
            java.util.Arrays.sort(arr, 0, n)
            var m = 0
            for (i in 0 until n) if (m == 0 || arr[i] != arr[m - 1]) arr[m++] = arr[i]
            val tmp = File(out.path + ".tmp")
            java.io.FileOutputStream(tmp).channel.use { ch ->
                val bb = ByteBuffer.allocate(8 * 8192)
                var i = 0
                while (i < m) {
                    bb.clear()
                    val e = minOf(m, i + 8192)
                    while (i < e) bb.putLong(arr[i++])
                    bb.flip()
                    while (bb.hasRemaining()) ch.write(bb)
                }
            }
            if (out.exists()) out.delete()
            return tmp.renameTo(out)
        } catch (t: Throwable) { LogStore.err("ProtLists:build", t); return false }
    }
}
