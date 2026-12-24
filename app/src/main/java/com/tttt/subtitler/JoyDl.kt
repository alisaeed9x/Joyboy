package com.tttt.subtitler

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import com.jhaiian.clint.mediacapture.download.MediaRemuxer
import com.jhaiian.clint.mediacapture.download.MuxVerification
import com.jhaiian.clint.downloads.AvPairs
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.DownloadItem
import com.jhaiian.clint.downloads.DownloadStatus
import com.jhaiian.clint.mediacapture.download.StreamContainerFormat
import com.jhaiian.clint.mediacapture.download.StreamDownloadRequest

/**
 * (v1941) جسر التحميل: أي تحميل في Joyboy (يوتيوب · المشغّل · التلفزيون · المتصفح) بيتبعت لمدير تحميل Clint،
 * وبنتابع تقدّمه هنا عشان مهمة Joyboy تفضل متزامنة. مركز التحميل الأساسي = شاشة التحميلات بتاعة Clint.
 */
internal object JoyDl {
    class Res(val ok: Boolean, val msg: String, val uri: Uri? = null, val mime: String = "video/*")

    private const val UA = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    private val EXTS = setOf("mp4", "mkv", "webm", "m4a", "mp3", "ts", "mov", "aac", "ogg", "opus", "flac", "wav", "m4v")

    private fun hdr(h: Map<String, String>, k: String): String = h.entries.firstOrNull { it.key.equals(k, true) }?.value ?: ""

    private fun fileName(n: String, ext: String): String {
        val s = n.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), " ").trim().take(80).ifBlank { "video" }
        val e = s.substringAfterLast('.', "").lowercase()
        return if (e in EXTS) s else "$s.$ext"
    }

    // (v2225) أزواج صورة/صوت محفوظة على الجهاز: الدمج بيحصل حتى لو المهمة اللي بدأت التحميل وقعت أو التطبيق اتقفل
    private const val PAIRS = "joy_av_pairs2"
    private val live = java.util.Collections.synchronizedSet(HashSet<String>())
    @Volatile private var watching = false

    private fun prefs(app: Context) = app.getSharedPreferences(PAIRS, Context.MODE_PRIVATE)
    private fun key(v: DownloadItem, a: DownloadItem) = "${v.id}:${a.id}"
    // من غير أسماء ملفات: أرقام بس، عشان الزرار الأحمر مايفضلش وراه أثر
    private fun savePair(app: Context, v: DownloadItem, a: DownloadItem) {
        prefs(app).edit().putString(key(v, a), "${v.filename.hashCode()},${a.filename.hashCode()}").apply()
        publish(app)
    }
    private fun dropPair(app: Context, k: String) {
        prefs(app).edit().remove(k).apply()
        publish(app)
    }
    /** مركز التحميل بيعرض كل زوج سطر واحد */
    private fun publish(app: Context) {
        AvPairs.map.value = prefs(app).all.keys.mapNotNull { k ->
            val ids = k.split(':').mapNotNull { it.toIntOrNull() }
            if (ids.size == 2) ids[0] to ids[1] else null
        }.toMap()
    }

    /** بيتنده مرة من بداية التطبيق: أي زوج خلص تحميله ولسه ما اتدمجش بيتدمج */
    fun watch(app: Context) {
        if (watching) return
        watching = true
        app.deleteSharedPreferences("joy_av_pairs")   // (v2225) كانت بتحفظ أسماء الملفات
        publish(app)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            ClintDownloadManager.downloadsFlow.collect { items ->
                try { sweep(app, items) } catch (t: Throwable) { LogStore.err("JoyDl.sweep", t) }
            }
        }
    }

    // (v2229) تحويلات MP3 المستنية: رقم التحميل وhash اسمه بس — بتكمل حتى لو التطبيق اتقفل
    private const val MP3S = "joy_mp3_pending"
    private fun mp3Prefs(app: Context) = app.getSharedPreferences(MP3S, Context.MODE_PRIVATE)

    private fun sweepMp3(app: Context) {
        for ((k, hash) in mp3Prefs(app).all) {
            if ("m:$k" in live) continue
            val id = k.toIntOrNull()
            val item = if (id == null) null else ClintDownloadManager.findItem(id)
            if (id == null || item == null || item.filename.hashCode().toString() != hash) { mp3Prefs(app).edit().remove(k).apply(); continue }
            if (item.status != DownloadStatus.COMPLETE) continue
            live.add("m:$k")
            try { toMp3(app, id) { false } } finally { mp3Prefs(app).edit().remove(k).apply(); live.remove("m:$k") }
        }
    }

    private fun sweep(app: Context, items: List<DownloadItem>) {
        if (items.isEmpty()) return
        sweepMp3(app)
        val all = prefs(app).all
        for ((k, names) in all) {
            if (k in live) continue
            val ids = k.split(':').mapNotNull { it.toIntOrNull() }
            val nm = (names as? String)?.split(',') ?: emptyList()
            if (ids.size != 2 || nm.size != 2) { dropPair(app, k); continue }
            val v = ClintDownloadManager.findItem(ids[0])?.takeIf { it.filename.hashCode().toString() == nm[0] }
            val a = ClintDownloadManager.findItem(ids[1])?.takeIf { it.filename.hashCode().toString() == nm[1] }
            if (v == null || a == null) { dropPair(app, k); continue }
            if (v.status != DownloadStatus.COMPLETE || a.status != DownloadStatus.COMPLETE) continue
            live.add(k)   // محاولة واحدة بس: لو فشلت الملفين بيفضلوا زي ما هم
            try { mergeAv(app, v, a) { _, _ -> } } finally { dropPair(app, k); live.remove(k) }
        }
    }

    private fun lookup(before: Set<Int>, url: String): DownloadItem? =
        ClintDownloadManager.downloadsFlow.value.firstOrNull { it.id !in before && (it.url == url || it.streamVideoUrl == url) }

    private fun pct(it: DownloadItem): Int = when {
        it.status == DownloadStatus.COMPLETE -> 100
        it.streamSegTotal > 0 -> (it.streamSegDone * 100) / it.streamSegTotal
        it.progressPercent >= 0 -> it.progressPercent
        else -> 0
    }

    /** (v1944) ملف محلي للعنصر: لو التحميل في مجلد التطبيق بنستخدمه، ولو في مجلد مخصّص (SAF) بننسخه مؤقتًا في الكاش. الثاني = true لو مؤقت */
    private fun localOf(app: Context, it: DownloadItem, tag: String): Pair<File, Boolean>? {
        val f = it.file
        if (f != null && f.exists()) return f to false
        val u = it.contentUri ?: return null
        val tmp = File(app.cacheDir, ".joyin_" + tag + "_" + System.nanoTime())
        val ok = try { app.contentResolver.openInputStream(Uri.parse(u))?.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } } != null } catch (_: Throwable) { false }
        if (!ok) { tmp.delete(); return null }
        return tmp to true
    }

    /** (v1943) صورة وصوت منفصلين: بيتدمجوا في ملف واحد (mp4) وملف الصوت بيتشال. لو الدمج فشل بيرجع null والملفين يفضلوا زي ما هم
     *  (v1944) بيشتغل كمان لو مكان التحميل مجلد مخصّص */
    private fun mergeAv(app: Context, v: DownloadItem, a: DownloadItem, onPct: (String, Int) -> Unit): Res? {
        val vIn = localOf(app, v, "v") ?: return null
        val aIn = localOf(app, a, "a")
        if (aIn == null) { if (vIn.second) vIn.first.delete(); return null }
        val out = File(app.cacheDir, ".joymux_" + System.nanoTime() + ".mp4")
        try {
            onPct("🔗 بيدمج الصوت مع الصورة", 99)
            val r = runBlocking { MediaRemuxer.remuxSegments(listOf(listOf(vIn.first), listOf(aIn.first)), out.absolutePath) }
            val ok = r.success && out.length() > 0L && runBlocking { MediaRemuxer.verify(out.absolutePath, true, true) } == MuxVerification.OK
            if (!ok) return null
            val vf = v.file
            val uri: Uri
            if (vf != null && !vIn.second) {
                if (!out.renameTo(vf)) { out.copyTo(vf, true) }
                uri = Uri.fromFile(vf)
            } else {
                val cu = v.contentUri ?: return null
                val wrote = app.contentResolver.openOutputStream(Uri.parse(cu), "wt")?.use { o -> out.inputStream().use { it.copyTo(o) } } != null
                if (!wrote) return null
                uri = Uri.parse(cu)
            }
            try { ClintDownloadManager.remove(app, a.id, true) } catch (_: Throwable) {}
            return Res(true, v.filename, uri, "video/mp4")
        } catch (_: Throwable) {
            return null
        } finally {
            try { out.delete() } catch (_: Throwable) {}
            if (vIn.second) try { vIn.first.delete() } catch (_: Throwable) {}
            if (aIn.second) try { aIn.first.delete() } catch (_: Throwable) {}
        }
    }

    /** (v2228) m4a المتحمّل يتحوّل MP3 في مكانه. null = فضل m4a */
    private fun toMp3(app: Context, id: Int, stop: () -> Boolean): Res? {
        val item = ClintDownloadManager.findItem(id) ?: return null
        val src = localOf(app, item, "m") ?: return null
        val out = File(app.cacheDir, ".joymp3_" + System.nanoTime())
        try {
            if (!Mp3.encode(src.first, out, stop)) return null
            val f = item.file
            if (f != null) {
                val tmp = File(f.parentFile, ".joytmp_" + id)
                out.copyTo(tmp, true)
                if (!tmp.renameTo(f)) { tmp.delete(); return null }
            } else {
                val cu = item.contentUri ?: return null
                app.contentResolver.openOutputStream(Uri.parse(cu), "wt")?.use { o -> out.inputStream().use { it.copyTo(o) } } ?: return null
            }
            val base = item.filename.substringBeforeLast('.')
            for (i in 0..5) {
                val r = runBlocking { ClintDownloadManager.renameFile(app, id, base + (if (i == 0) "" else " ($i)") + ".mp3") }
                if (r != ClintDownloadManager.RenameResult.EXISTS) break
            }
            val now = ClintDownloadManager.findItem(id) ?: return null
            val uri: Uri = now.file?.let { Uri.fromFile(it) } ?: now.contentUri?.let { Uri.parse(it) } ?: return null
            return Res(true, now.filename, uri, "audio/mpeg")
        } catch (t: Throwable) {
            LogStore.err("JoyDl.toMp3", t)
            return null
        } finally {
            try { out.delete() } catch (_: Throwable) {}
            if (src.second) try { src.first.delete() } catch (_: Throwable) {}
        }
    }

    fun run(app: Context, job: Downloader.Job, onPct: (String, Int) -> Unit): Res {
        val hs = job.headers
        val ua = hdr(hs, "User-Agent").ifBlank { UA }
        val ref = hdr(hs, "Referer"); val ck = hdr(hs, "Cookie")
        val extra = hs.filterKeys { !it.equals("User-Agent", true) && !it.equals("Referer", true) && !it.equals("Cookie", true) }
        val before = ClintDownloadManager.downloadsFlow.value.map { it.id }.toSet()
        val urls = ArrayList<String>()
        if (job.hls) {
            val h = job.targetH.takeIf { it > 1 }
            val req = StreamDownloadRequest(
                format = StreamContainerFormat.HLS, videoUrl = job.url, audioUrl = job.audio?.takeIf { it.isNotBlank() }, subtitleUrl = null,
                pageUrl = ref, referer = ref, cookies = ck, userAgent = ua, filename = fileName(job.name, if (job.audioOnly) "m4a" else "mp4").substringBeforeLast('.'),
                headers = extra, convertTsToMp4 = true
            )
            ClintDownloadManager.enqueueStream(app, req, null, h, null, null, job.audioOnly)
            urls.add(job.url)
        } else {
            val ext = if (job.audioOnly) "m4a" else "mp4"
            ClintDownloadManager.enqueue(app, job.url, fileName(job.name, ext), ua, ref, ck, pageUrl = ref)
            urls.add(job.url)
            val a = job.audio
            if (!job.audioOnly && !a.isNullOrBlank()) {   // صورة وصوت منفصلين: ملفين في مدير Clint (Clint مفيهوش دمج للينكات العادية)
                ClintDownloadManager.enqueue(app, a, fileName(job.name + " (صوت)", "m4a"), ua, ref, ck, pageUrl = ref)
                urls.add(a)
            }
        }
        val ids = ArrayList<Int>()
        val t0 = System.currentTimeMillis()
        while (ids.size < urls.size) {
            if (job.ctl.stop()) return Res(false, "اتلغت")
            for (u in urls) { val it = lookup(before, u); if (it != null && it.id !in ids) ids.add(it.id) }
            if (ids.size >= urls.size) break
            if (System.currentTimeMillis() - t0 > 25000L) { if (ids.isEmpty()) return Res(false, "مدير التحميل ماستلمش الطلب"); break }
            Thread.sleep(300)
        }
        var pair: String? = null
        if (!job.audioOnly && ids.size == 2) {
            val v = ClintDownloadManager.findItem(ids[0]); val a = ClintDownloadManager.findItem(ids[1])
            if (v != null && a != null) { pair = key(v, a); live.add(pair); savePair(app, v, a) }
        }
        val mp3Id = if (job.audioOnly && job.mp3) ids.firstOrNull() else null
        if (mp3Id != null) ClintDownloadManager.findItem(mp3Id)?.let { live.add("m:$mp3Id"); mp3Prefs(app).edit().putString(mp3Id.toString(), it.filename.hashCode().toString()).apply() }
        try {
        var pausedNow = false
        while (true) {
            if (job.ctl.stop()) { pair?.let { dropPair(app, it) }; mp3Id?.let { mp3Prefs(app).edit().remove(it.toString()).apply() }; for (id in ids) try { ClintDownloadManager.cancel(app, id) } catch (_: Throwable) {}; return Res(false, "اتلغت") }
            if (job.ctl.paused != pausedNow) {
                pausedNow = job.ctl.paused
                for (id in ids) try { if (pausedNow) ClintDownloadManager.pause(app, id) else ClintDownloadManager.resume(app, id) } catch (_: Throwable) {}
            }
            val cur = ids.map { ClintDownloadManager.findItem(it) }
            val bad = cur.firstOrNull { it?.status == DownloadStatus.FAILED }
            if (bad != null) {
                if ((bad.errorMessage ?: "").contains("403")) for (id in ids) try { ClintDownloadManager.remove(app, id, true) } catch (_: Throwable) {}   // (v2076) الرابط ميت: إعادة محاولة Clint بنفس الرابط هتفشل تاني
                return Res(false, bad.errorMessage ?: "فشل التحميل")
            }
            if (cur.any { it == null }) return Res(false, "اتشال من مركز التحميل")
            if (cur.all { it!!.status == DownloadStatus.COMPLETE }) {
                var note = ""
                if (job.audioOnly && job.mp3) {
                    onPct("🎵 بيتحوّل MP3", 99)
                    val m = toMp3(app, cur[0]!!.id) { job.ctl.stop() }
                    mp3Prefs(app).edit().remove(cur[0]!!.id.toString()).apply()
                    if (m != null) return m
                    note = " (⚠ التحويل لـMP3 ما نفعش: الملف M4A)"
                }
                if (!job.audioOnly && cur.size == 2) { val m = mergeAv(app, cur[0]!!, cur[1]!!, onPct); pair?.let { dropPair(app, it) }; if (m != null) return m; note = " (⚠ الدمج ما نفعش: الصوت في ملف تاني)" }
                val f = cur.first()!!
                val uri = f.contentUri?.let { try { Uri.parse(it) } catch (_: Throwable) { null } } ?: f.file?.let { Uri.fromFile(it) }
                val ext = f.filename.substringAfterLast('.', "").lowercase()
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: (if (job.audioOnly) "audio/*" else "video/*")
                return Res(true, f.filename + note, uri, mime)
            }
            val p = cur.map { pct(it!!) }.average().toInt().coerceIn(0, 99)
            onPct(if (pausedNow) "⏸ واقف مؤقتًا" else "⬇ بيتحمّل في مركز التحميل", p)
            Thread.sleep(500)
        }
        } finally { pair?.let { live.remove(it) }; mp3Id?.let { live.remove("m:$it") } }
    }
}
