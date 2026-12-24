package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.net.Uri
import org.json.JSONObject

/**
 * (v1484) «تحميل على التلفزيون»: الموبايل يبعت للتلفزيون طلب تحميل (لينك مباشر / HLS / يوتيوب بجودته) والتلفزيون ينزّله بنفسه ويفضل عنده.
 * ملف محلي على الموبايل بيتبعت بنفس نقل الملفات الموجود (التلفزيون بيسحبه ويحفظه في Movies/Joyboy).
 * ما اتجرّبش على جهاز.
 */
object TvDlRx {
    private fun err(code: Int, e: String) = HttpRes.json(JSONObject().put("ok", false).put("err", e).toString(), code)

    /** على التلفزيون: GET /lib/file?id=<id> (محمي بنفس توكن الريموت) — بيقدّم فيديو من مكتبة التلفزيون بـRange عشان الموبايل ينزّله. ما اتجرّبش على جهاز */
    fun file(app: Context, r: HttpReq): HttpRes {
        val id = r.query["id"]?.toLongOrNull() ?: return err(403, "bad")
        val vi = (VideoScan.cache ?: try { VideoScan.scan(app) } catch (_: Throwable) { null })?.firstOrNull { it.id == id } ?: return err(404, "nf")
        val src = object : RangeSource {
            override val size: Long = vi.size
            override val name: String = vi.name
            override fun open(start: Long): java.io.InputStream {
                val ins = app.contentResolver.openInputStream(Uri.parse(vi.uri)) ?: throw java.io.IOException("open")
                var left = start
                while (left > 0L) { val n = ins.skip(left); if (n <= 0L) break; left -= n }
                return ins
            }
        }
        return HttpRes.stream(src, "application/octet-stream")
    }

    /** على التلفزيون: POST /dl (محمي بتوكن الريموت زي باقي المسارات) */
    fun handle(app: Context, r: HttpReq): HttpRes {
        val j = try { JSONObject(r.bodyText()) } catch (_: Exception) { return err(403, "bad") }
        val url = j.optString("url").trim()
        if (!(url.startsWith("http://", true) || url.startsWith("https://", true))) return err(403, "badurl")
        val name = Xfer.safeName(j.optString("name", "video").ifBlank { "video" })
        val audio = j.optString("audio").ifEmpty { null }
        val hls = j.optBoolean("hls"); val h = j.optInt("h"); val audioOnly = j.optBoolean("audioOnly")
        val hs = HashMap<String, String>()
        j.optJSONObject("hdr")?.let { hj -> for (k in hj.keys()) hs[k] = hj.optString(k) }
        // فحص المساحة قبل البدء: الحجم المطلوب + 200MB هامش
        val free = try { android.os.StatFs(Xfer.inboxDir(app, XCat.VIDEO).absolutePath).availableBytes } catch (_: Throwable) { -1L }
        var need = j.optLong("size", -1L)
        if (need <= 0L && !hls) need = try { val a = Downloader.sizeOf(url, hs); if (a > 0L && audio != null) a + maxOf(0L, Downloader.sizeOf(audio, hs)) else a } catch (_: Throwable) { -1L }
        val noSpace = free >= 0L && ((need > 0L && free < need + 200L * 1024L * 1024L) || (hls && need <= 0L && free < 500L * 1024L * 1024L))
        if (noSpace) {
            TvLink.notice("⚠ مساحة التلفزيون مش كفاية للتحميل: " + name, 4000L)
            return HttpRes.json(JSONObject().put("ok", false).put("err", "space").put("free", free).put("need", need).toString(), 507)
        }
        val job = Downloader.Job(name, url, audio, hls, h, hs, audioOnly)
        job.ytId = j.optString("ytId"); job.mp3 = j.optBoolean("mp3")   // (v2229)
        TaskCenter.add(app, "download", (if (audioOnly) "🎧 " else "⬇ ") + name) { t ->
            job.ctl.cancelled = false; job.ctl.paused = false
            job.ctl.ext = { t.cancelled }
            t.onCancel = { job.ctl.cancelled = true }
            t.onPause = { p -> job.ctl.paused = p }
            val res = Downloader.run(app, job) { what, pct -> t.pct = pct.coerceIn(0, 99); t.msg = what; TaskCenter.changed() }
            if (!res.first) throw java.io.IOException(res.second)
            t.msg = ""; t.outPath = res.second
            // (v1965) الملف النازل من التلفزيون بيتسجّل كمان في مركز التحميل الجديد (ClintDownloadManager)
            // — قبل كده كان بيروح لـTaskCenter بس، فمكانش بيبان في مركز التحميل اللي بيفتحه علي.
            try {
                val f = java.io.File(res.second)
                if (f.isFile) com.jhaiian.clint.downloads.ClintDownloadManager.enqueueBlob(app, f, name, "video/*", true)
            } catch (e: Throwable) { LogStore.err("TvDl:enqueueBlob", e) }
            Downloader.takeLastOut()?.let { t.outUri = it.first; t.mime = it.second }
        }
        TvLink.notice("⬇ بيحمّل على التلفزيون: " + name, 3000L)
        return HttpRes.json(JSONObject().put("ok", true).toString())
    }
}

/** على الموبايل: زرار «تحميل على التلفزيون» */
object TvDl {
    /** الزرار بيظهر وهو متصل بالتلفزيون بس */
    fun ready(): Boolean = try { TvModeFab.tvConnected() } catch (_: Throwable) { false }

    /** يبعت وظيفة تحميل جاهزة للتلفزيون (لو مش متصل وفي تلفزيون قريب بيتصل الأول) */
    fun send(act: Activity, job: Downloader.Job, size: Long = -1L) {
        val go = { Thread { post(act, job, size) }.also { it.isDaemon = true }.start() }
        if (RemoteClient.state == RemoteClient.St.CONNECTED || PlayTarget.enabled()) go() else TvModeFab.connectAndThen(act) { go() }
    }

    private fun post(act: Activity, job: Downloader.Job, size: Long) {
        var code = -1; var txt = ""
        try {
            if (RemoteClient.ensureConnected(act, 8000L)) {
                val body = JSONObject().put("name", job.name).put("url", job.url).put("audio", job.audio ?: "").put("hls", job.hls)
                    .put("h", job.targetH).put("audioOnly", job.audioOnly).put("ytId", job.ytId).put("mp3", job.mp3).put("size", size).put("hdr", JSONObject(job.headers as Map<*, *>))
                val r = RemoteClient.postJson("/dl", body); code = r.first; txt = r.second
            }
        } catch (e: Throwable) { LogStore.err("TvDl:post", e) }
        val msg = when (code) {
            200 -> "⬇ التحميل بدأ على التلفزيون — " + job.name
            404 -> "⚠ حدّث البرنامج على التلفزيون (لسه ما بيفهمش «تحميل على التلفزيون»)"
            507 -> try { val o = JSONObject(txt); "⚠ مساحة التلفزيون مش كفاية (فاضل " + Sniff.fmtSize(o.optLong("free")) + (if (o.optLong("need") > 0L) " والمطلوب " + Sniff.fmtSize(o.optLong("need")) else "") + ")" } catch (_: Throwable) { "⚠ مساحة التلفزيون مش كفاية" }
            -1 -> "⚠ ما قدرتش أوصل للتلفزيون — اتأكد إنه شغّال وعلى نفس الواي فاي"
            else -> "⚠ التلفزيون رفض الطلب (كود $code)"
        }
        act.runOnUiThread { if (!act.isFinishing && !act.isDestroyed) Notice.show(act, msg, 4200L) }
    }

    /** (v1973) المكوّن الواحد لأي اختيار «تلفزيون ولا موبايل؟» في البرنامج: GAlert بنفس الشكل (عنوان + صفّين كبار).
     *  أي شاشة عندها الاختيار ده لازم تعدّي من هنا — مفيش نسخة تانية عشان ما يحصلش انحراف بينهم. */
    fun tvChoice(act: Activity, title: CharSequence, tvLabel: CharSequence, phoneLabel: CharSequence, onTv: () -> Unit, onPhone: () -> Unit) {
        try { GAlert(act).setTitle(title).setItems(arrayOf(tvLabel, phoneLabel)) { _, i -> if (i == 0) onTv() else onPhone() }.show() }
        catch (e: Throwable) { LogStore.err("TvDl:tvChoice", e); onPhone() }
    }

    /** (v1485) وهو متصل بالتلفزيون: يسأل «تحمّل على التلفزيون ولا على الموبايل؟» قبل منتقي الجودة. مش متصل: ينفّذ الموبايل على طول من غير سؤال */
    fun where(act: Activity, onPhone: () -> Unit, onTv: () -> Unit) {
        if (!ready()) { onPhone(); return }
        tvChoice(act, "⬇ تحمّل فين؟", "📺 على التلفزيون", "📱 على الموبايل", onTv, onPhone)
    }

    /** يوتيوب: بيجيب الجودات، ولو أكتر من واحدة بيعرض المنتقي (نفس منتقي التحميل العادي) وبعدين يبعت للتلفزيون */
    fun yt(act: Activity, ytid: String, title: String) {
        Notice.show(act, "⏳ بجيب الجودات…", 1500L)
        Thread {
            val got = try { MtYt.video(ytid, 0) } catch (_: Throwable) { null }
            val opts = try { DlQuality.fromQlist(got?.qlist ?: "") } catch (_: Throwable) { emptyList() }
            val hs = mapOf("User-Agent" to (got?.ua ?: ""), "Referer" to "https://www.youtube.com/")
            val nm = title.ifBlank { ytid }
            fun go(o: DlQuality.Opt) = send(act, Downloader.Job(nm + (if (o.h > 0) " [${o.h}p]" else ""), o.url, o.audio, o.url.contains(".m3u8", true), o.h, hs).also { it.ytId = ytid })
            fun goAudio() {
                val u = opts.firstOrNull { it.audio != null }?.audio ?: got?.audio ?: got?.url ?: return
                Mp3.ask(act) { m -> send(act, Downloader.Job(nm, u, null, false, 1, hs, true).also { it.ytId = ytid; it.mp3 = m }) }
            }
            act.runOnUiThread {
                if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                when {
                    opts.isEmpty() && got != null && got.url.isNotBlank() -> send(act, Downloader.Job(nm, got.url, got.audio, got.url.contains(".m3u8", true), 0, hs).also { it.ytId = ytid })
                    opts.isEmpty() -> Notice.show(act, "⚠ ما قدرتش أجيب رابط التحميل", 3000L)
                    else -> DlQuality.show(act, "⬇📺 تحميل على التلفزيون", opts, { goAudio() }) { o -> go(o) }
                }
            }
        }.apply { isDaemon = true }.start()
    }

    /** (v1486) من قايمة فيديوهات التلفزيون: «تعرضه على التلفزيون» أو «تحمّله على الموبايل» (التلفزيون لازم يكون محدّث لـ/lib/file) */
    fun tvItemChoice(act: Activity, name: String, uri: String, play: () -> Unit) {
        if (!ready() || !uri.startsWith("tv://", true)) { play(); return }
        // (v1973) نفس المكوّن الموحّد tvChoice — مفيش نسخة تانية من الشيت ده
        tvChoice(act, name, "📺 تعرضه على التلفزيون", "⬇ تحمّله على الموبايل", play) { pullFromTv(act, name, uri) }
    }

    fun pullFromTv(act: Activity, name: String, uri: String) {
        // (v1965) رسائل واضحة بدل الفشل الصامت + فحص شكل الـuri بدل substring أعمى
        val tv = RemoteClient.current
        if (tv == null) {
            LogStore.add("📺 تحميل من التلفزيون: مفيش اتصال (RemoteClient.current == null) · uri=" + uri.take(60))
            Notice.show(act, "⚠ التلفزيون مش متصل — افتح شاشة التلفزيون الأول وجرّب تاني", 4000L)
            return
        }
        val id = if (uri.startsWith("tv://")) uri.substring(5).trim().toLongOrNull() else null
        if (id == null) {
            LogStore.add("📺 تحميل من التلفزيون: شكل الـuri مش مفهوم · uri=" + uri.take(80))
            Notice.show(act, "⚠ رابط الملف من التلفزيون مش مفهوم — حدّث التلفزيون وجرّب تاني", 4000L)
            return
        }
        val nm = Xfer.safeName(name.ifBlank { "video" })
        val job = Downloader.Job(nm, "http://" + tv.ip + ":" + tv.port + "/lib/file?id=" + id, null, false, 0, mapOf("X-Token" to tv.token))
        val app = act.applicationContext
        TaskCenter.add(app, "download", "⬇ " + nm) { t ->
            job.ctl.cancelled = false; job.ctl.paused = false
            job.ctl.ext = { t.cancelled }
            t.onCancel = { job.ctl.cancelled = true }
            t.onPause = { p -> job.ctl.paused = p }
            val res = Downloader.run(app, job) { what, pct -> t.pct = pct.coerceIn(0, 99); t.msg = what; TaskCenter.changed() }
            if (!res.first) throw java.io.IOException(res.second)
            t.msg = ""; t.outPath = res.second
        }
        Notice.show(act, "⬇ اتضاف للتحميل — تابعه من «مركز التحميل»", 3000L)
    }

    /** ملف محلي على الموبايل: بيتبعت ويفضل على التلفزيون (نفس نقل الملفات) */
    fun local(act: Activity, uri: String, name: String) {
        try { XferUi.sendUris(act, listOf(Uri.parse(uri)), listOf(name)) } catch (e: Throwable) { LogStore.err("TvDl:local", e) }
    }
}
