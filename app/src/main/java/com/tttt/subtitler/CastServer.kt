package com.tttt.subtitler

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.Executors

/**
 * (v564) «الموبايل → التلفزيون»: سيرفر HTTP على الموبايل بيقدّم ملف فيديو من الموبايل بطلبات Range.
 * التلفزيون بيسحب الفيديو على دفعات (مش سكرين ميرورينج): لو لفّيت في نص الفيديو بيطلب من المكان ده بس وبعدين يكمّل.
 * الملف ما بيتنقلش كله ولا بيتحفظ على الموبايل — بيتقرا من مكانه الأصلي (Uri) حسب الطلب.
 */
object CastServer {
    private const val PORT = 8765
    private class Item(val uri: Uri, val name: String, val mime: String, val size: Long) {
        /** (v676) ترجمة الفيديو (ملف جنبه أو مسار جواه) بصيغة SRT — بتتجهّز في الخلفية والتلفزيون بيسحبها من /cast/<tok>/sub.srt */
        @Volatile var srt: String? = null
        val subDone = java.util.concurrent.CountDownLatch(1)
    }

    private val items = HashMap<String, Item>()
    @Volatile private var srv: ServerSocket? = null
    private var appCtx: Context? = null
    private val wdog = java.util.concurrent.Executors.newScheduledThreadPool(1) { r -> Thread(r).also { it.isDaemon = true } }   // (v1459) حارس الكتابة الواقفة
    private val pool = Executors.newCachedThreadPool { r -> Thread(r).also { it.isDaemon = true } }
    /** إجمالي اللي اتبعت للتلفزيون (للعرض/التشخيص) */
    @Volatile var sentBytes = 0L

    // (v767) والشاشة مقفولة: من غير القفلين المعالج/الواي فاي بينام وسحب التلفزيون بيتقطّع ← بنمسكهم طول ما فيه فيديو منشور بس
    private var wake: android.os.PowerManager.WakeLock? = null
    private var wifi: android.net.wifi.WifiManager.WifiLock? = null
    @Suppress("DEPRECATION")
    private fun locks(on: Boolean) {
        val c = appCtx ?: return
        try {
            synchronized(this) {
                if (on) {
                    if (wake == null) wake = (c.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "joyboy:cast").apply { setReferenceCounted(false) }
                    if (wifi == null) wifi = (c.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager).createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "joyboy:cast")   /* (v2352) LOW_LATENCY بيشتغل بس والشاشة مفتوحة */.apply { setReferenceCounted(false) }
                    wake?.acquire(4 * 3600 * 1000L)   // بيتجدّد مع كل طلب من التلفزيون
                    if (wifi?.isHeld == false) wifi?.acquire()
                } else {
                    if (wake?.isHeld == true) wake?.release()
                    if (wifi?.isHeld == true) wifi?.release()
                }
            }
        } catch (e: Throwable) { LogStore.err("CastServer:locks", e) }
    }

    private fun ensure(ctx: Context): Boolean {
        appCtx = ctx.applicationContext
        // (v767) السوكت اتقفل/مات من غير ما نحس ← نبنيه من جديد بدل ما نفضل نعتبره شغّال
        srv?.let { if (it.isClosed || !it.isBound) srv = null }
        if (srv != null) return true
        return try {
            val s = ServerSocket()
            s.reuseAddress = true
            s.bind(InetSocketAddress(PORT))
            srv = s
            Thread {
                while (srv === s) {
                    try { val c = s.accept(); pool.execute { serve(c) } }
                    catch (_: Exception) {
                        if (srv !== s) break
                        if (s.isClosed) { srv = null; break }   // مات ← publish الجاية تبنيه تاني
                        try { Thread.sleep(200) } catch (_: InterruptedException) {}   // خطأ مؤقت (ملفات كتير مفتوحة…) من غير لف سريع
                    }
                }
            }.also { it.isDaemon = true }.start()
            true
        } catch (e: Exception) { LogStore.err("CastServer:start", e); srv = null; false }
    }

    private fun sizeOf(ctx: Context, u: Uri): Long {
        try {
            if (u.scheme == "file") return File(u.path ?: "").length()
            ctx.contentResolver.openAssetFileDescriptor(u, "r")?.use { if (it.length > 0L) return it.length }
        } catch (_: Throwable) {}
        try { ctx.contentResolver.openFileDescriptor(u, "r")?.use { return it.statSize } } catch (_: Throwable) {}
        return -1L
    }

    /** يسجّل ملف ويرجّع لينك التلفزيون (أو null لو مفيش واي فاي/مفيش حجم) */
    /** (v2304) الترجمة المحفوظة في البرنامج لنفس الفيديو (هوية "f:الاسم:الحجم" زي المشغّل) */
    private fun savedSrt(ctx: Context, u: Uri): String? = try {
        var vid = ""
        if (u.scheme == "file") { val f = File(u.path ?: ""); if (f.isFile) vid = "f:" + f.name + ":" + f.length() }
        else ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c -> if (c.moveToFirst()) vid = "f:" + c.getString(0) + ":" + c.getLong(1) }
        val subs = if (vid.isEmpty()) null else Store(File(ctx.filesDir, "progress"), Store.keyFor(vid)).load()?.subs
        if (subs != null && subs.any { it.translated.isNotEmpty() }) PlayerLogic.toSrt(subs) else null
    } catch (e: Throwable) { LogStore.err("CastServer:saved", e); null }

    /** (v2351) أغاني القايمة كلها تتنشر مرة واحدة (من غير مسح المنشور)، فالتلفزيون يقلّب لوحده والموبايل مقفول. null = الملف ماينفعش */
    fun publishMore(ctx: Context, uriStr: String): String? {
        val u = if (uriStr.startsWith("/")) Uri.fromFile(File(uriStr)) else Uri.parse(uriStr)
        val size = sizeOf(ctx, u)
        val ip = TypeServer.ip()
        if (size <= 0L || ip.isEmpty() || !ensure(ctx)) return null
        val secret = Cfg.str("cast_secret", "")
        if (secret.isEmpty()) return null   // publish() بتعمله قبلنا
        val ext = (u.lastPathSegment ?: "").substringAfterLast('/').substringAfterLast('.', "").lowercase().takeIf { it.length in 2..4 } ?: "mp4"
        val mime = try { ctx.contentResolver.getType(u) } catch (_: Throwable) { null }?.takeIf { it.startsWith("video/") || it.startsWith("audio/") } ?: if (ext == "mp4") "video/mp4" else "audio/mpeg"
        val tok = java.security.MessageDigest.getInstance("SHA-256").digest("$secret|$u|$size".toByteArray()).take(10).joinToString("") { "%02x".format(it) }
        synchronized(items) { if (!items.containsKey(tok)) items[tok] = Item(u, "video.$ext", mime, size).also { it.subDone.countDown() } }
        return "http://$ip:$PORT/cast/$tok/video.$ext?tvcast=1&sz=$size" + keepTail(ctx, u, "")
    }

    /** (v2422) «عرض ونقل»: العلامة دي بتقول للتلفزيون ينزّل نسخة */
    @Volatile var keepNext = false
    private fun keepTail(ctx: Context, u: Uri, title: String): String {
        if (!keepNext) return ""
        var name = title
        if (name.isBlank()) name = try { ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } } catch (_: Throwable) { null } ?: u.lastPathSegment ?: ""
        return "&keep=1&n=" + Uri.encode(name.take(80))
    }

    fun publish(ctx: Context, uriStr: String, title: String): String? {
        val u = if (uriStr.startsWith("/")) Uri.fromFile(File(uriStr)) else Uri.parse(uriStr)
        val size = sizeOf(ctx, u)
        if (size <= 0L) return null
        val ip = TypeServer.ip()
        if (ip.isEmpty() || !ensure(ctx)) return null
        val raw = (u.lastPathSegment ?: "video.mp4").substringAfterLast('/')
        val ext = raw.substringAfterLast('.', "").lowercase().takeIf { it.length in 2..4 } ?: "mp4"
        val mime = try { ctx.contentResolver.getType(u) } catch (_: Throwable) { null }?.takeIf { it.startsWith("video/") || it.startsWith("audio/") } ?: when (ext) {
            "mkv" -> "video/x-matroska"; "webm" -> "video/webm"; "avi" -> "video/x-msvideo"; "3gp" -> "video/3gpp"; "ts" -> "video/mp2t"; else -> "video/mp4"
        }
        // نفس الملف = نفس الرابط (بمفتاح سري ثابت على الموبايل)، فسجل التلفزيون يقدر يفتحه تاني
        var secret = Cfg.str("cast_secret", "")
        if (secret.isEmpty()) { secret = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }; Cfg.put("cast_secret", secret) }
        val tok = java.security.MessageDigest.getInstance("SHA-256").digest("$secret|$u|$size".toByteArray()).take(10).joinToString("") { "%02x".format(it) }
        val item = Item(u, "video.$ext", mime, size)
        synchronized(items) { if (!keepNext) items.clear(); items[tok] = item }   // فيديو واحد في المرة
        val app = ctx.applicationContext
        Thread { try { item.srt = savedSrt(app, u) ?: SubSidecar.prepareSrt(app, u) } catch (e: Throwable) { LogStore.err("CastServer:sub", e) } finally { item.subDone.countDown() } }.also { it.isDaemon = true }.start()   // (v676)
        sentBytes = 0L
        locks(true)   // (v767)
        CastFg.start(app)   // (v1459) خدمة أمامية على الموبايل عشان العملية ما تتجمّدش في الخلفية
        return "http://$ip:$PORT/cast/$tok/video.$ext?tvcast=1&sz=$size" + keepTail(ctx, u, title)
    }

    fun clear() { synchronized(items) { items.clear() }; locks(false); appCtx?.let { CastFg.stop(it) } }   // (v767) مفيش فيديو منشور ← نفك القفلين

    /** يفتح الملف ويفضّل الـ ParcelFileDescriptor حيّ طول القراءة (لو اتقفل/اتجمّع الـfd بيتقفل معاه) */
    private fun <T> withFile(it: Item, body: (FileInputStream) -> T): T? {
        return try {
            if (it.uri.scheme == "file") FileInputStream(File(it.uri.path ?: "")).use(body)
            else appCtx?.contentResolver?.openFileDescriptor(it.uri, "r")?.use { pfd -> FileInputStream(pfd.fileDescriptor).let(body) }
        } catch (e: java.io.IOException) { throw e } catch (_: Throwable) { null }
    }

    private fun serve(sock: Socket) {
        try {
            sock.use { s ->
                s.soTimeout = 20000
                try { s.sendBufferSize = 512 * 1024 } catch (_: Throwable) {}   // (v1459) بافر إرسال أكبر: يستحمل تقطّع الواي فاي القصير
                s.tcpNoDelay = true
                s.keepAlive = true   // (v767) لو التلفزيون اختفى من غير ما يقفل الاتصال، السوكت يموت بدل ما يفضل معلّق
                val ins = s.getInputStream()
                val head = StringBuilder()
                while (head.length < 8192) { val b = ins.read(); if (b < 0) return; head.append(b.toChar()); if (head.endsWith("\r\n\r\n")) break }
                val lines = head.toString().split("\r\n")
                val rl = lines[0].split(" ")
                if (rl.size < 2) return
                val method = rl[0].uppercase()
                val parts = rl[1].substringBefore('?').split('/')
                val out = s.getOutputStream()
                fun fail(code: Int, m: String) { out.write("HTTP/1.1 $code $m\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()); out.flush() }
                if (parts.size < 4 || parts[1] != "cast") { fail(404, "Not Found"); return }
                val it = synchronized(items) { items[parts[2]] } ?: run { fail(404, "Not Found"); return }
                try { if (wake?.isHeld == true) wake?.acquire(4 * 3600 * 1000L) } catch (_: Throwable) {}   // (v767) تجديد القفل مع كل طلب
                // (v676) ترجمة الفيديو للتلفزيون: بنستنى لحد ما الموبايل يخلّص تجهيزها (ملف جنب الفيديو أو استخراج مسار جواه)؛ مفيش ترجمة ← 404
                if (parts[3].startsWith("sub")) {
                    try { it.subDone.await(60, java.util.concurrent.TimeUnit.SECONDS) } catch (_: InterruptedException) {}
                    val t = it.srt
                    if (t.isNullOrEmpty()) { fail(404, "Not Found"); return }
                    val bytes = t.toByteArray(Charsets.UTF_8)
                    out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/x-subrip; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n").toByteArray())
                    if (method != "HEAD") out.write(bytes)
                    out.flush(); return
                }
                var rng = ""
                for (i in 1 until lines.size) if (lines[i].startsWith("range:", true)) rng = lines[i].substring(6).trim()
                var start = 0L; var end = it.size - 1
                var partial = false
                if (rng.startsWith("bytes=")) {
                    val r = rng.substring(6).split(",")[0].trim()
                    val a = r.substringBefore('-'); val b = r.substringAfter('-', "")
                    if (a.isEmpty()) { val n = b.toLongOrNull() ?: 0L; start = (it.size - n).coerceAtLeast(0L) }
                    else { start = a.toLongOrNull() ?: 0L; if (b.isNotEmpty()) end = (b.toLongOrNull() ?: end).coerceAtMost(it.size - 1) }
                    partial = true
                    if (start > end || start >= it.size) { out.write("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */${it.size}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()); out.flush(); return }
                }
                val len = end - start + 1
                out.write(((if (partial) "HTTP/1.1 206 Partial Content\r\nContent-Range: bytes $start-$end/${it.size}\r\n" else "HTTP/1.1 200 OK\r\n") +
                    "Content-Type: ${it.mime}\r\nContent-Length: $len\r\nAccept-Ranges: bytes\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n").toByteArray())
                if (method == "HEAD") { out.flush(); return }
                withFile(it) { f ->
                    val ch = f.channel
                    ch.position(start)
                    val buf = java.nio.ByteBuffer.allocate(131072)
                    var left = len
                    val t0 = System.currentTimeMillis(); var slowW = 0; var maxW = 0L; val wAt = java.util.concurrent.atomic.AtomicLong(0L); val wd0 = wdog.scheduleWithFixedDelay({ val a = wAt.get(); if (a > 0L && System.currentTimeMillis() - a > 4 * 3600_000L) { LogStore.add("⛔ كاست: كتابة واقفة أكتر من 4 ساعات — قفل الاتصال"); try { s.close() } catch (_: Throwable) {} } }, 3, 3, java.util.concurrent.TimeUnit.SECONDS)   // (v1459) تشخيص بث التلفزيون: وقت الكتابة البطيئة وسبب القطع
                    try {
                        while (left > 0) {
                            buf.clear(); if (left < buf.capacity()) buf.limit(left.toInt())
                            val n = ch.read(buf); if (n <= 0) break
                            val w0 = System.currentTimeMillis(); wAt.set(w0)
                            out.write(buf.array(), 0, n); left -= n; sentBytes += n
                            wAt.set(0L); val wd = System.currentTimeMillis() - w0
                            if (wd > maxW) maxW = wd
                            if (wd > 1500L) { slowW++; if (slowW <= 3) LogStore.add("⏳ كاست: كتابة بطيئة " + wd + "ms عند " + (start + (len - left)) / 1024 + "KB") }
                        }
                        out.flush()
                        LogStore.add("📡 كاست: " + (if (partial) "bytes=$start-$end" else "كامل") + " · اتبعت " + (len - left) / 1024 + "KB في " + (System.currentTimeMillis() - t0) + "ms · أبطأ كتابة " + maxW + "ms")
                    } catch (e: Exception) {
                        LogStore.add("📡 كاست: الطلب اتقطع (bytes=$start-$end) بعد " + (len - left) / 1024 + "KB و" + (System.currentTimeMillis() - t0) + "ms — " + (e.message ?: e.javaClass.simpleName).take(60))
                        throw e
                    } finally { wd0.cancel(false) }
                }
            }
        } catch (_: Exception) { /* التلفزيون قطع الطلب (لفّ في الفيديو) — طبيعي */ }
    }
}

/**
 * (v676) ملف ترجمة جنب الفيديو (سوفت سب) — مشترك بين المشغّل (فيديو محلي) و CastServer (الموبايل بيجهّز الترجمة ويبعتها للتلفزيون مع الفيديو).
 */
object SubSidecar {
    @Volatile private var lastScanMsg = ""   // (v1139) نفس سطر الفحص ما يتكتبش تاني (كان بيتكرر ~50 مرة في الجلسة)
    @Volatile private var scanCk = ""; @Volatile private var scanAt = 0L; @Volatile private var scanRes: List<java.io.File> = emptyList()   // (v1388) كاش ٥ ثواني لنتيجة فحص الفولدر — تحديثات الواجهة المتكررة ما بتعدّش الملفات على خيط الواجهة
    /** (v1137) الملف المختار للفيديو (اختيار المستخدم المحفوظ، وإلا الأحدث). null = بدون ترجمة أو مفيش ملف */
    /** (v1725) فحص فولدر الترجمة في خيط خلفي قبل ما المشغّل يفتح (كان بيتعمل على خيط الواجهة في onCreate: تجميد ٢ث مع فولدر ١٣٢ ملف) — النتيجة بتتكاش ١٥ث */
    fun prewarm(ctx: Context, u: Uri) { val app = ctx.applicationContext; Thread { try { findAll(app, u) } catch (_: Throwable) {} }.apply { isDaemon = true; name = "sub-prewarm" }.start() }
    fun find(ctx: Context, u: Uri): java.io.File? = try { SubSel.chosen(ctx, u, findAll(ctx, u)) } catch (e: Throwable) { LogStore.err("Player:sidecar", e); null }

    /** (v1137) كل ملفات الترجمة المتاحة للفيديو (جنب الفيديو + المستوردة بزرار ➕) — الأحدث الأول */
    fun findAll(ctx: Context, u: Uri): List<java.io.File> { return try {
        var path: String? = null
        if (u.scheme == "file") path = u.path
        else if (u.scheme == "content") ctx.contentResolver.query(u, arrayOf(android.provider.MediaStore.MediaColumns.DATA), null, null, null)?.use { c -> if (c.moveToFirst()) path = c.getString(0) }
        val f = path?.let { java.io.File(it) }
        val dir = f?.parentFile
        if (f == null || dir == null) { LogStore.add("💬 سوفت صب: مسار الفيديو مش معروف (" + (u.scheme ?: "?") + ") — مش هقدر ألاقي ملف ترجمة جنبه"); emptyList() } else {
            val exts = listOf("srt", "ass", "ssa", "vtt", "ttml")
            val base = f.nameWithoutExtension.lowercase()
            val ck = dir.absolutePath + "|" + base
            val nowMs = System.currentTimeMillis()
            if (ck == scanCk && nowMs - scanAt < 15000L) return scanRes
            fun norm(x: String) = x.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")
            val nb = norm(base)
            // (v661) تطابق متسامح: نفس الاسم · name.ar.srt · أو نفس الاسم بعد شيل المسافات/الرموز + لاحقة قصيرة (لغة) — من غير ما «movie1» تلقط «movie10»
            fun matches(name: String): Boolean {
                val n = name.lowercase()
                if (n == base || n.startsWith("$base.")) return true
                val nn = norm(n)
                if (nb.isEmpty() || !nn.startsWith(nb)) return false
                // (v703) اللاحقة لازم تكون علامة لغة/نوع بس (ar · eng · sub · forced…) — مفيش أرقام ولا كلام تاني، عشان «1» ما تلقطش «10» ولا «movie» تلقط «movies2»
                val rest = nn.substring(nb.length)
                return rest.isEmpty() || Regex("^(?:ar|ara|arb|arabic|عربي|عربى|en|eng|english|fr|fre|de|ger|es|spa|tr|tur|hi|ja|jpn|ko|kor|ru|rus|it|ita|pt|por|sub|subs|subtitle|subtitles|cc|sdh|forced|default|translated|ترجمه|ترجمة)+$").matches(rest)
            }
            var files: List<java.io.File> = dir.listFiles()?.toList().orEmpty()
            if (files.isEmpty()) {   // مفيش صلاحية تعدّد الملفات: نجرّب فهرس الميديا
                try {
                    val out = ArrayList<java.io.File>()
                    ctx.contentResolver.query(android.provider.MediaStore.Files.getContentUri("external"), arrayOf(android.provider.MediaStore.MediaColumns.DATA),
                        android.provider.MediaStore.MediaColumns.DATA + " LIKE ?", arrayOf(dir.absolutePath + "/%"), null)?.use { c -> while (c.moveToNext()) { val pth = c.getString(0) ?: continue; val ff = java.io.File(pth); if (ff.parentFile == dir) out.add(ff) } }
                    files = out
                } catch (e: Throwable) { LogStore.err("Player:sidecarMS", e) }
            }
            // (v1137) الملفات المخفية (.name.orig.srt = النص الأصلي اللي البرنامج بيحفظه) مش ملفات ترجمة للعرض
            var c = files.filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in exts && matches(it.nameWithoutExtension) }
            // (v667) مفيش تطابق بالاسم: فولدر فيه «1.mp4» و«ترجمة رقم 1.srt» (أو فولدر فرعي اسمه ترجمة/subs) ← نطابق بالرقم الأخير في الاسم
            if (c.isEmpty()) {
                fun digits(x: String): String = buildString { for (ch in x) append(if (ch in '\u0660'..'\u0669') ('0' + (ch - '\u0660')) else if (ch in '\u06F0'..'\u06F9') ('0' + (ch - '\u06F0')) else ch) }
                fun lastNum(x: String): Long? = Regex("\\d+").findAll(digits(x).replace(Regex("(?i)\\b\\d{3,4}p\\b|\\b\\d{3,4}x\\d{3,4}\\b|\\b[xh]\\.?26[45]\\b"), " ")).lastOrNull()?.value?.toLongOrNull()   // (v1447) رموز الجودة (720p…) مش رقم حلقة
                val vn = lastNum(f.nameWithoutExtension)
                val evTok = SubSel.epToken(f.nameWithoutExtension)   // (v1447) فيه توكن حلقة (S07E04) ← المطابقة بيه بس
                if (vn != null) {
                    val pool = ArrayList<java.io.File>(files)
                    try {
                        files.filter { it.isDirectory && Regex("ترجم|subs?|subtitle|caption|srt", RegexOption.IGNORE_CASE).containsMatchIn(it.name) }
                            .forEach { d -> d.listFiles()?.let { pool.addAll(it) } }
                    } catch (_: Throwable) {}
                    // (v703) الرقم لوحده مش كفاية: الفيديو اسمه رقم بس، أو حروف الاتنين متشابهة (غير كده كان بياخد ملف فيلم تاني)
                    val vl = norm(f.nameWithoutExtension.filter { !it.isDigit() })
                    c = pool.filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in exts && (if (evTok != null) SubSel.epToken(it.nameWithoutExtension) == evTok else lastNum(it.nameWithoutExtension) == vn) &&
                        (vl.isEmpty() || norm(it.nameWithoutExtension.filter { ch -> !ch.isDigit() }).let { sl -> sl.isNotEmpty() && (sl.contains(vl) || vl.contains(sl)) }) }
                    if (c.isNotEmpty()) LogStore.add("💬 سوفت صب: تطابق بالرقم ($vn) ← «" + c.first().name + "»")
                }
            }
            // (v1137) + الملفات المستوردة؛ الأحدث الأول (كان بيختار بالاسم/اللغة فيطلع الملف القديم)
            val all = (c + SubSel.imported(ctx, u)).distinctBy { it.absolutePath }
                .sortedWith(compareByDescending<java.io.File> { it.lastModified() }.thenBy { exts.indexOf(it.extension.lowercase()) }.thenBy { it.name })
            val scanMsg = "💬 سوفت صب: فحص ملف جنب الفيديو — الفولدر فيه " + files.size + " ملف، " + (if (all.isNotEmpty()) "لقيت " + all.size + " ملف ترجمة (الأحدث «" + all.first().name + "»)" else "مفيش ملف ترجمة بنفس الاسم")
            if (scanMsg != lastScanMsg) { lastScanMsg = scanMsg; LogStore.add(scanMsg) }
            scanCk = ck; scanAt = nowMs; scanRes = all
            all
        }
    } catch (e: Throwable) { LogStore.err("Player:sidecar", e); emptyList() } }

    private fun ts(sec: Double): String {
        val ms = (sec * 1000.0).toLong().coerceAtLeast(0L)
        return "%02d:%02d:%02d,%03d".format(ms / 3600000L, (ms / 60000L) % 60L, (ms / 1000L) % 60L, ms % 1000L)
    }

    /** جمل ← نص SRT */
    fun toSrt(cues: List<SubFileTr.Cue>): String {
        val sb = StringBuilder()
        cues.forEachIndexed { i, c -> sb.append(i + 1).append('\n').append(ts(c.start)).append(" --> ").append(ts(maxOf(c.end, c.start + 0.2))).append('\n').append(c.text.trim()).append("\n\n") }
        return sb.toString()
    }

    /** ترجمة الفيديو للتلفزيون بصيغة SRT: ملف جنب الفيديو الأول (srt/ass/vtt…) وإلا مسار جوه الفيديو؛ null = مفيش */
    fun prepareSrt(ctx: Context, u: Uri): String? {
        try {
            val sc = find(ctx, u)
            if (sc != null) { val c = SubFileTr.parse(SubFileTr.decode(sc.readBytes())); if (c.isNotEmpty()) return toSrt(c) }
        } catch (e: Throwable) { LogStore.err("SubSidecar:file", e) }
        try {
            if (u.scheme == "file" || u.scheme == "content") SubFileTr.readEmbedded(ctx, u)?.let { if (it.second.isNotEmpty()) return toSrt(it.second) }
        } catch (e: Throwable) { LogStore.err("SubSidecar:emb", e) }
        return null
    }
}
