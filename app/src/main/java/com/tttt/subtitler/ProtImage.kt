package com.tttt.subtitler

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * (v2120 — طلب علي، خطة JOYBOY_PROTECTED_CONTENT_PLAN §4) الإشارة التالتة للمحتوى المحمي: الصورة.
 * موديل GantMan MobileNetV2 (MIT) متحوّل لصيغة صغيرة (حوالي 6 ميجا) وبيشتغل بكوتلن نقي (NsfwNet) — من غير مكتبة نيتف جديدة.
 * بيتنزّل من «مركز الموديلات» (قسم 🔒 الحماية). من غيره الطبقة ساكتة والاسم/الدومين شغّالين عادي.
 * بيفحص لقطة واحدة (الثامبنيل) لكل فيديو محلي وكل مشاهدة محلية في آخر المشاهدات، في الخلفية وبأقل أولوية، ويحفظ الحكم كهاش بس (من غير أسماء ولا روابط).
 * العتبة دقيقة: (porn + hentai) ≥ 0.75 أو sexy ≥ 0.90. القرار اليدوي بيغلب الحكم ده (Protected.check).
 * الإعدادات: `prot_img` (شغّال افتراضيًا لو الموديل منزّل) · `prot_img_a` · `prot_img_b` (العتبتين).
 */
object ProtImage {
    const val ID = "prot-img"
    private const val FILE = "nsfw.jnsf"
    private const val URL = "https://raw.githubusercontent.com/alisaeed9x/Joyboy/main/native-libs/nsfw-gantman-1.jnsf"
    private const val SHA = "7239a28703ab8b290364506db4175de4bbc07b2ce94f9e5ca9ba8d25c3c18f96"
    private const val MAX_PASS = 150

    @Volatile private var app: Context? = null
    private val running = AtomicBoolean(false)

    fun attach(c: Context) {
        app = c.applicationContext
        try {
            ModelDl.register(listOf(
                ModelDl.Entry(ID, "🔒 الحماية (المحتوى المخالف)", "🔒 موديل كشف الصور (GantMan MobileNetV2)", 6,
                    "بيفحص صورة الفيديو (الثامبنيل) على الجهاز نفسه من غير نت — إشارة تالتة جنب الاسم والدومين. الموديل صغير وبيشتغل في الخلفية. مش مضمون 100%: اللي مش بيتعلّم أوتوماتيك تقدر تحميه بإيدك",
                    "MIT (GantMan/nsfw_model)", "prot-img",
                    listOf(ModelDl.Part(URL, FILE, 6_000_000L, false, SHA)),
                    46, JT.CREAM.toInt(), "", false, "🔒 الحماية", "قوايم وموديلات كشف المحتوى المخالف (اختيارية)")))
        } catch (t: Throwable) { LogStore.err("ProtImage:attach", t) }
    }

    private fun on(): Boolean = try { Protected.on() && Cfg.bool("prot_img", true) } catch (_: Throwable) { false }
    private fun sp() = app?.getSharedPreferences("prot_img", Context.MODE_PRIVATE)
    private fun modelFile(): File? = try { ModelDl.byId(ID)?.let { e -> ModelDl.ready(e)?.let { File(it, FILE) } } } catch (_: Throwable) { null }

    /** الحكم المحفوظ: 1 = مخالف · 0 = سليم · 2 = ما اتقرأتش لقطته */
    private fun verdict(key: String): Int = try { sp()?.getInt(Protected.hk(key), -1) ?: -1 } catch (_: Throwable) { -1 }

    /** true لو أي مفتاح من مفاتيح الفيديو (id / uri / url) اتحكم عليه بالصورة إنه مخالف */
    fun hit(vararg keys: String): Boolean = try { keys.any { it.isNotBlank() && verdict(it) == 1 } } catch (_: Throwable) { false }

    private fun put(keys: List<String>, v: Int) {
        try { val e = sp()?.edit() ?: return; for (k in keys) if (k.isNotBlank()) e.putInt(Protected.hk(k), v); e.apply() } catch (_: Throwable) {}
    }

    private class Job(val keys: List<String>, val item: VideoItem?, val uri: String, val file: File? = null, val remote: String = "")   // (v2121) file = ثامبنيل محفوظة لفيديو ويب

    /** بيتنده بعد فحص المكتبة: يفحص اللي لسه ماتحكمش عليه (بحد أقصى لكل دورة) في خيط خلفي */
    fun kick(ctx: Context, local: List<VideoItem>) {
        try {
            if (!on() || modelFile() == null) return
            val a = ctx.applicationContext
            val jobs = ArrayList<Job>()
            for (v in local) {
                if (jobs.size >= MAX_PASS) break
                if (verdict(v.videoId) >= 0 || Protected.manual(v.videoId) != null) continue
                jobs.add(Job(listOf(v.videoId), v, ""))
            }
            try {
                for (r in Recents.load(a) ?: emptyList()) {
                    if (jobs.size >= MAX_PASS) break
                    val u = r.uri
                    val yid = Recents.ytIdOf(r)
                    if (yid != null) {   // (v2121) يوتيوب: بنفحص الثامبنيل من النت (على واي فاي/غير محدود بس)
                        if (okNet(a) && verdict(r.id) < 0 && Protected.manual(r.id) == null) jobs.add(Job(listOf(r.id), null, "", null, LinkThumb.ytThumb(yid)))
                        continue
                    }
                    if (u.isBlank() && Recents.ytIdOf(r) == null) {   // (v2121) فيديو ويب من المتصفح: بنفحص لقطته المحفوظة (لو اتحفظت)
                        val f = LinkThumb.fileFor(a, r.id)
                        val ks = listOf(r.id, r.url).filter { it.isNotBlank() }
                        if (f.isFile && f.length() > 0L && ks.none { verdict(it) >= 0 } && ks.none { Protected.manual(it) != null }) jobs.add(Job(ks, null, "", f))
                        continue
                    }
                    if (u.isBlank() || u.startsWith("http", true) || u.contains("/.sf/")) continue
                    val ks = listOf(r.id, u, r.url).filter { it.isNotBlank() }
                    if (ks.any { verdict(it) >= 0 } || ks.any { Protected.manual(it) != null }) continue
                    jobs.add(Job(ks, null, u))
                }
            } catch (_: Throwable) {}
            try {   // (v2121) الفيديوهات المصطادة من المتصفح (web_videos): لقطتها المصغّرة
                for (w in WebVideos.load(a)) {
                    if (jobs.size >= MAX_PASS) break
                    val f = WebVideos.thumbFile(a, w.id)
                    val ks = listOf(w.id, w.url).filter { it.isNotBlank() }
                    if (!f.isFile || f.length() <= 0L || ks.any { verdict(it) >= 0 } || ks.any { Protected.manual(it) != null }) continue
                    jobs.add(Job(ks, null, "", f))
                }
            } catch (_: Throwable) {}
            if (jobs.isEmpty() || !running.compareAndSet(false, true)) return
            Thread {
                try { work(a, jobs) } catch (t: Throwable) { LogStore.err("ProtImage:work", t) } finally { running.set(false) }
            }.apply { isDaemon = true; name = "prot-img"; priority = Thread.MIN_PRIORITY }.start()
        } catch (t: Throwable) { LogStore.err("ProtImage:kick", t) }
    }

    private fun work(ctx: Context, jobs: List<Job>) {
        val mf = modelFile() ?: return
        val net = NsfwNet.load(mf)
        if (net == null) { LogStore.add("⚠ موديل كشف الصور: الملف مش بصيغة صحيحة — احذفه ونزّله تاني من مركز الموديلات"); return }
        val hits = ArrayList<VideoItem>()
        for (j in jobs) {
            if (!on()) break
            val bmp = try { if (j.remote.isNotEmpty()) fetch(j.remote) else if (j.file != null) android.graphics.BitmapFactory.decodeFile(j.file.path) else if (j.item != null) Thumbs.frame(ctx, j.item) else frameOfUri(ctx, j.uri) } catch (_: Throwable) { null }
            if (bmp == null) { put(j.keys, 2); continue }
            val bad = try { classify(net, bmp) } catch (t: Throwable) { LogStore.err("ProtImage:run", t); null }
            if (bad == null) continue
            put(j.keys, if (bad) 1 else 0)
            if (bad) j.item?.let { hits.add(it) }
            try { Thread.sleep(120L) } catch (_: InterruptedException) { break }
        }
        if (hits.isNotEmpty() && Protected.moveOn() && SafeFolder.canMove()) try { SafeFolder.enqueue(ctx, hits) } catch (t: Throwable) { LogStore.err("ProtImage:move", t) }
    }

    private fun okNet(c: Context): Boolean = try {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        cm.activeNetworkInfo?.isConnected == true && !cm.isActiveNetworkMetered
    } catch (_: Throwable) { false }

    private fun fetch(u: String): Bitmap? = try {
        val c = java.net.URL(u).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 6000; c.readTimeout = 6000
        try { c.inputStream.use { android.graphics.BitmapFactory.decodeStream(it) } } finally { c.disconnect() }
    } catch (_: Throwable) { null }

    private fun thr(k: String, d: Float): Float = try { Cfg.str(k, d.toString()).trim().toFloatOrNull()?.coerceIn(0.05f, 1f) ?: d } catch (_: Throwable) { d }

    /** true = مخالف · false = سليم */
    private fun classify(net: NsfwNet, b0: Bitmap): Boolean {
        var src = b0
        if (Build.VERSION.SDK_INT >= 26 && b0.config == Bitmap.Config.HARDWARE) src = b0.copy(Bitmap.Config.ARGB_8888, false) ?: return false
        val s = Bitmap.createScaledBitmap(src, NsfwNet.SIZE, NsfwNet.SIZE, true)
        val n = NsfwNet.SIZE * NsfwNet.SIZE
        val px = IntArray(n); s.getPixels(px, 0, NsfwNet.SIZE, 0, 0, NsfwNet.SIZE, NsfwNet.SIZE)
        if (s !== src) s.recycle()
        val x = FloatArray(n * 3)
        for (i in 0 until n) { val p = px[i]; x[i * 3] = ((p shr 16) and 255) / 255f; x[i * 3 + 1] = ((p shr 8) and 255) / 255f; x[i * 3 + 2] = (p and 255) / 255f }
        val r = net.run(x)
        if (r.size < 5) return false
        return r[1] + r[3] >= thr("prot_img_a", 0.75f) || r[4] >= thr("prot_img_b", 0.90f)
    }

    private fun frameOfUri(ctx: Context, u: String): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            if (u.startsWith("/")) r.setDataSource(u) else r.setDataSource(ctx, Uri.parse(u))
            val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val t = if (d > 6000L) d * 1000L / 3L else 0L
            r.getFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: r.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) { null } finally { try { r.release() } catch (_: Throwable) {} }
    }
}
