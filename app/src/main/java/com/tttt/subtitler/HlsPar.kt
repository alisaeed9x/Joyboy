package com.tttt.subtitler

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONArray
import org.json.JSONObject

/**
 * (v1581) تحميل مقاطع HLS بالتوازي (زي 1DM/IDM): كذا مسار بينزّل مقاطع في نفس الوقت (عدد المسارات = إعداد «dl_conns»
 * بتاع SegDl)، وفك التشفير AES-128 بيحصل في نفس المسارات، والكتابة على الملف مرتبة بالتسلسل.
 *  - استكمال: حالة كل مقطع بتتحفظ في <out>.meta — لو التحميل اتقطع/التطبيق اتقفل بيرجع من آخر مقطع سليم
 *  - الإلغاء فوري: كل اتصال بيتسجّل في ctl.live فـkill() بيقطعه من غير استنى readTimeout
 *  - ذاكرة محدودة: نافذة مقاطع في الرام = ضعف عدد المسارات، مفيش تحميل للقائمة كلها مرة واحدة
 * كوتلن/منصّة خالصة: HttpURLConnection + javax.crypto + ملفات — من غير أي مكتبة native.
 */
object HlsPar {
    /** مقطع واحد من قائمة التشغيل: الرابط + مفتاح التشفير (لو فيه) + الـIV الصريح (لو مش موجود بيتشتق من seq) */
    class Seg(val url: String, val key: String?, val iv: ByteArray?, val seq: Long, val rangeStart: Long = -1L, val rangeLen: Long = 0L)   // (v1785) rangeStart >= 0 = مقطع byte-range

    /**
     * بينزّل المقاطع على out (مع خريطة fMP4 الأول لو mapUrl مش null). يرجع null عند النجاح أو رسالة خطأ عربية.
     * wait: بيتنادى كل شوية وبيستنى لو واقف مؤقتًا · onPct: نسبة المقاطع المكتملة · onBytes: (المكتوب, التقدير الكلي) لعرض الحجم
     */
    fun fetch(ctx: Context, plUrl: String, segs: List<Seg>, mapUrl: String?, headers: Map<String, String>, out: File,
              ctl: Downloader.Ctl, wait: () -> Unit, onPct: (Int) -> Unit, onBytes: (Long, Long) -> Unit): String? {
        if (segs.isEmpty()) return "مفيش مقاطع تتحمّل في اللينك ده"
        val meta = File(out.path + ".meta")
        val key = SegDl.key(plUrl)

        // ---- استرجاع حالة سابقة: عدد المقاطع المكتملة بالترتيب + أحجامها (للتحقق من سلامة الملف) ----
        var prefix = 0
        val sizes = LongArray(segs.size)
        var mapLen = 0L
        if (out.exists() && meta.exists()) {
            try {
                val o = JSONObject(meta.readText())
                if (o.getString("u") == key && o.getInt("n") == segs.size) {
                    val a = o.getJSONArray("d"); var p = 0; var sum = 0L
                    while (p < segs.size && p < a.length() && a.getLong(p) > 0L) { sizes[p] = a.getLong(p); sum += sizes[p]; p++ }
                    val m = o.optLong("m", 0L)
                    if (out.length() == sum + m && (mapUrl == null) == (m == 0L)) { prefix = p; mapLen = m }
                }
            } catch (_: Throwable) {}
        }
        if (prefix == 0) { try { out.delete() } catch (_: Throwable) {} ; mapLen = 0 }

        val keys = HashMap<String, ByteArray>()
        fun fetchBytes(u: String, rangeStart: Long = -1L, rangeLen: Long = 0L): ByteArray {
            val rg = if (rangeStart >= 0 && rangeLen > 0) "bytes=" + rangeStart + "-" + (rangeStart + rangeLen - 1) else null
            val c = Downloader.open(u, headers, "GET", rg); ctl.live.add(c)
            try { return c.inputStream.use { it.readBytes() } }
            finally { ctl.live.remove(c); try { c.disconnect() } catch (_: Throwable) {} }
        }
        fun decrypt(s: Seg, b0: ByteArray): ByteArray {
            val ku = s.key ?: return b0
            val kb = synchronized(keys) { keys.getOrPut(ku) { fetchBytes(ku) } }
            val ivb = s.iv ?: ByteArray(16).also { a -> var v = s.seq; for (i in 15 downTo 8) { a[i] = (v and 0xFF).toByte(); v = v shr 8 } }
            val ci = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
            ci.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(kb, "AES"), javax.crypto.spec.IvParameterSpec(ivb))
            return ci.doFinal(b0)
        }

        try {
            // ---- خريطة fMP4 بتتكتب الأول (أو بتتخطى لو محفوظة) ----
            if (mapUrl != null && mapLen == 0L) {
                wait(); if (ctl.stop()) throw TaskCancelled()
                val b = fetchBytes(mapUrl)
                FileOutputStream(out, false).use { it.write(b) }
                mapLen = b.size.toLong(); NetUse.media(mapLen)
            }

            val n = SegDl.conns()
            val window = n * 2
            val doneMap = ConcurrentHashMap<Int, ByteArray>()
            val next = AtomicInteger(prefix)
            val fatal = AtomicReference<Throwable?>(null)
            val workers = ArrayList<Thread>()
            for (w in 0 until minOf(n, segs.size - prefix)) {
                val th = Thread {
                    try {
                    while (true) {
                        wait()   // وقفة مؤقتة بتستنى (مش بتقتل المسار)؛ الإلغاء بيرمي TaskCancelled (بنمسكه برّه)
                        if (fatal.get() != null) return@Thread
                        val i = next.getAndIncrement(); if (i >= segs.size) return@Thread
                        // نافذة الرام: المقاطع المخلّصة ومش مكتوبة لسه ما تزيدش عن window
                        while ((doneMap.size >= window || ctl.paused) && fatal.get() == null && !ctl.stop()) {
                            try { Thread.sleep(120) } catch (_: InterruptedException) { return@Thread }
                        }
                        if (ctl.stop() || fatal.get() != null) return@Thread
                        val s = segs[i]
                        var tries = 0
                        var data: ByteArray? = null
                        while (data == null) {
                            wait()
                            if (fatal.get() != null) return@Thread
                            try { data = decrypt(s, fetchBytes(s.url, s.rangeStart, s.rangeLen)); tries = 0 }
                            catch (e: Throwable) {
                                if (ctl.stop() || ctl.paused) return@Thread
                                if (++tries > 3) { fatal.compareAndSet(null, if (e is IOException) e else IOException(e.message ?: e.javaClass.simpleName)); return@Thread }
                                try { Thread.sleep(1200L * tries) } catch (_: InterruptedException) { return@Thread }
                            }
                        }
                        doneMap[i] = data!!
                    }
                    } catch (_: TaskCancelled) { /* الإلغاء: المسار يخرج بهدوء — الكاتب بيرمي الخطأ الحقيقي */ }
                    catch (_: Throwable) { /* خطأ شاذ في مسار: الكاتب بيلاحظ موت العمال ويبلّغ */ }
                }
                th.isDaemon = true; th.start(); workers.add(th)
            }

            // ---- كاتب واحد: بيلحق المقاطع مرتبة على الملف ويحدّث الحالة ----
            var est = out.length()   // تقدير الحجم الكلي (بيتحسّن كل مقطع)
            FileOutputStream(out, true).use { os ->
                while (prefix < segs.size) {
                    wait()
                    if (ctl.stop()) throw TaskCancelled()
                    fatal.get()?.let { throw it }
                    val b = doneMap.remove(prefix)
                    if (b == null) {
                        if (workers.none { it.isAlive } && fatal.get() == null) break   // مفيش عمال شغالين ومفيش خطأ = حالة شاذة
                        try { Thread.sleep(150) } catch (_: InterruptedException) { throw TaskCancelled() }
                        continue
                    }
                    os.write(b); os.flush(); NetUse.media(b.size.toLong())
                    sizes[prefix] = b.size.toLong(); prefix++
                    est = mapLen + sumOf(sizes, prefix, segs.size)
                    onPct(prefix * 100 / segs.size); onBytes(out.length(), est)
                    saveMeta(meta, key, segs.size, sizes, prefix, mapLen)
                }
            }
            fatal.get()?.let { throw it }
            if (prefix < segs.size) throw IOException("المقاطع مكتملتش ($prefix/${segs.size}) — اللي اتحمّل محفوظ، دوس ▶ استكمال")
            try { meta.delete() } catch (_: Throwable) {}
            return null
        } catch (e: TaskCancelled) { throw e }
        catch (e: Throwable) {
            saveMeta(meta, key, segs.size, sizes, prefix, mapLen)
            throw if (e is IOException) e else IOException(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun sumOf(a: LongArray, prefix: Int, total: Int): Long {
        if (prefix == 0) return 0
        val avg = a.take(prefix).average(); return (avg * total).toLong()
    }

    private fun saveMeta(meta: File, key: String, n: Int, sizes: LongArray, prefix: Int, mapLen: Long) {
        try {
            val a = JSONArray(); for (i in 0 until n) a.put(if (i < prefix) sizes[i] else 0L)
            meta.writeText(JSONObject().put("u", key).put("n", n).put("m", mapLen).put("d", a).toString())
        } catch (_: Throwable) {}
    }
}
