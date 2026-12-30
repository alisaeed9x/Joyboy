package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.SurfaceView
import android.widget.ImageView
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import java.io.File

/**
 * (v570) فتح مباشر على التلفزيون: فيديو يوتيوب / لينك مصطاد بييجي من الموبايل أو من صف يوتيوب في الرئيسية
 * بيفتح مشغّل الفيديو على طول (من غير ما يعدّي على MainActivity ولا صفحة يوتيوب الكبيرة).
 * ret="tv" = لما تخرج من الفيديو ترجع للصفحة اللي كنت فيها (أو للرئيسية لو مفيش حاجة تحت المشغّل).
 */
object TvDirect {
    const val RET = "tv"

    private fun base(ctx: Context): Intent = PlayerLauncher.intent(ctx).apply {
        if (ctx !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        putExtra("ret", RET); putExtra("fresh", false)
    }

    fun playYt(ctx: Context, id: String, title: String, startMs: Long = 0L, translate: Boolean = false) {
        ctx.startActivity(base(ctx).apply {
            putExtra("ytpend", true); putExtra("ytsrc", true); putExtra("ytid", id); putExtra("title", title)
            putExtra("ref", "https://www.youtube.com/")
            putExtra("nosub", !translate); putExtra("autotr", translate)
            if (startMs > 0L) putExtra("startms", startMs)
        })
    }

    fun playCast(ctx: Context, url: String, title: String) {
        ctx.startActivity(base(ctx).apply {
            putExtra("url", url); putExtra("title", title); putExtra("nosub", true); putExtra("landscape", true)
        })
    }

    fun playLink(ctx: Context, url: String, title: String, ref: String, ua: String, cookie: String, startMs: Long = 0L, translate: Boolean = false, page: String = "") {   // (v717) translate: لينك مباشر على التلفزيون بترجمة
        ctx.startActivity(base(ctx).apply {
            putExtra("url", url); putExtra("title", title)
            if (ref.isNotEmpty()) putExtra("ref", ref); if (ua.isNotEmpty()) putExtra("ua", ua); if (cookie.isNotEmpty()) putExtra("cookie", cookie)
            putExtra("nosub", !translate); putExtra("autotr", translate); putExtra("landscape", true); putExtra("ask", false)
            if (startMs > 0L) putExtra("startms", startMs)
            if (page.isNotEmpty()) putExtra("page", page)   // (v820) المشغّل بيسجّلها في سجل المصطادة ← تحديث اللينك
        })
    }

    /** true = اتفتح مباشرة. false = مش حالة مباشرة (نكمّل بالمسار القديم) */
    fun tryOpen(ctx: Context, u: String, how: String, title: String, ref: String, ua: String, ck: String, startMs: Long, page: String = ""): Boolean {
        try {
            if (CastCache.isCast(u) && how != Links.AUDIO) { closeOldPlayer(ctx); playCast(ctx, u, title); return true }
            if (how == Links.AUDIO) { closeOldPlayer(ctx); return false }
            if (how != Links.VIDEO && how != Links.VIDEO_TR && how != Links.AUTO) return false
            val yid = Links.ytId(u)
            val tr = how == Links.VIDEO_TR
            if (yid != null) {
                if (tr && EngineRegistry.current().keys.all().isEmpty()) return false   // الترجمة محتاجة مفتاح: المسار القديم بيسأل عليه
                closeOldPlayer(ctx); playYt(ctx, yid, title, startMs, tr); return true
            }
            if (Links.kind(u) == Links.Kind.VIDEO || ref.isNotEmpty() || ua.isNotEmpty() || ck.isNotEmpty()) {
                if (tr && EngineRegistry.current().keys.all().isEmpty()) return false   // (v717) الترجمة محتاجة مفتاح: المسار القديم بيسأل عليه
                closeOldPlayer(ctx); playLink(ctx, u, title, ref, ua, ck, startMs, tr, page); return true
            }
        } catch (e: Throwable) { LogStore.err("TvDirect:open", e) }
        return false
    }

    /** فيديو تاني كان شغّال: نقفله عشان الخروج من الجديد مايرجّعش للقديم */
    private fun closeOldPlayer(ctx: Context) {
        try { PlayerHub.finishIfLocal(ctx) } catch (_: Throwable) {}
    }
}

/**
 * (v570) مصغّرات للفيديوهات اللي جاية بلينك (مش ملف على الجهاز):
 * يوتيوب ← صورة يوتيوب نفسها؛ أي لينك تاني ← لقطة بيحفظها المشغّل مرة واحدة من الفيديو وهو شغّال.
 */
object LinkThumb {
    private val tried = HashSet<String>()
    /** (v2059) خيوط محدودة (3) لفك الصور — كل كارت في السجل كان بيفتح Thread لوحده (مئات الخيوط مع بعض = تهنيج) */
    private val pool = java.util.concurrent.Executors.newFixedThreadPool(3) { r -> Thread(r).also { it.isDaemon = true } }

    private fun mainHandler() = android.os.Handler(android.os.Looper.getMainLooper())

    private fun dir(ctx: Context): File = File(ctx.filesDir, "link_thumbs").also { it.mkdirs() }
    fun fileFor(ctx: Context, id: String): File = File(dir(ctx), Integer.toHexString(id.hashCode()) + "_" + id.length + ".jpg")

    fun ytThumb(id: String) = "https://i.ytimg.com/vi/$id/mqdefault.jpg"

    /** بيحط الصورة على iv (من الملف المحفوظ أو من يوتيوب). مفيش صورة = بيسيب الخلفية */
    fun into(ctx: Context, r: Recent, iv: ImageView) {
        try {
            val yid = Recents.ytIdOf(r)
            if (yid != null) { com.bumptech.glide.Glide.with(ctx).load(ytThumb(yid)).centerCrop().into(iv); return }
            val f = fileFor(ctx, r.id)
            if (f.exists() && f.length() > 0L) {
                // (v1389) فك الصورة على خيط خلفية — decodeFile كان بيحصل على خيط الواجهة لكل كارت ويعلّق سجل اللوجات عند الفتح (⛔ الواجهة واقفة)
                iv.tag = r.id
                pool.execute {
                    val b = try { BitmapFactory.decodeFile(f.absolutePath) } catch (_: Throwable) { null }
                    if (b != null) mainHandler().post { try { if (iv.tag == r.id) iv.setImageBitmap(b) } catch (_: Throwable) {} }
                }
            }
        } catch (e: Throwable) { LogStore.err("LinkThumb:into", e) }
    }

    /** (v690) الصورة المحفوظة لعنصر (لقطة المشغّل أو اللي اتحفظت قبل كده) — null لو مفيش */
    fun saved(ctx: Context, id: String): Bitmap? = try {
        val f = fileFor(ctx, id)
        if (f.exists() && f.length() > 0L) BitmapFactory.decodeFile(f.absolutePath) else null
    } catch (_: Throwable) { null }

    /** (v690) عنصر فيديو «صناعي» من سجل آخر المشغّلة — لفيديو جاي من برا مكتبة الفحص (فايل مانجر / USB / …) عشان نطلّع له صورة من الفيديو نفسه */
    fun asItem(r: Recent): VideoItem = VideoItem(0L, r.uri, r.title, "", "", "", 0L, (r.durSec * 1000.0).toLong(), 0L, 0L)

    /**
     * (v690) صورة عنصر في «آخر المشغّلة» مش موجود في مكتبة الفحص: الصورة المحفوظة ← لقطة من الفيديو نفسه (وبتتحفظ للمرة الجاية).
     * كانت الفيديوهات دي بتفضل من غير صورة خالص. onBitmap بيتنادى على خيط الواجهة.
     */
    fun forRecent(ctx: Context, r: Recent, onBitmap: (Bitmap) -> Unit) {
        val app = ctx.applicationContext
        // (v1389) قراءة الصورة المحفوظة على خيط خلفية — decodeFile على خيط الواجهة لكل كارت كان بيعلّق فتح سجل اللوجات (⛔ الواجهة واقفة)
        pool.execute {
            val hh = mainHandler()
            val pre = saved(app, r.id)
            if (pre != null) { hh.post { onBitmap(pre) }; return@execute }
            if (r.uri.isEmpty()) return@execute
            Thumbs.load(app, asItem(r)) { b ->
                if (b != null) {
                    hh.post { onBitmap(b) }   // ضمان عقد v690: الكولباك دايمًا على خيط الواجهة حتى من كاش Thumbs
                    Thread { try { persist(app, r.id, b) } catch (_: Throwable) {} }.also { it.isDaemon = true }.start()
                }
            }
        }
    }

    private fun persist(ctx: Context, id: String, b: Bitmap) {
        val f = fileFor(ctx, id)
        if (f.exists() && f.length() > 0L) return
        val w = 480
        val s = if (b.width > w) Bitmap.createScaledBitmap(b, w, (b.height * (w.toFloat() / b.width)).toInt().coerceAtLeast(2), true) else b
        f.outputStream().use { s.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        if (s !== b) s.recycle()   // النسخة المصغّرة بس — الأصلية ممكن تكون في كاش Thumbs
    }

    /** المشغّل بينادي دي: لقطة من الفيديو الشغّال تتحفظ مرة واحدة (لينك مش يوتيوب) */
    fun saveIfMissing(ctx: Context, id: String, grab: () -> Bitmap?) {
        if (id.isEmpty()) return
        val f = fileFor(ctx, id)
        if (f.exists() && f.length() > 0L) return
        synchronized(tried) { if (!tried.add(id)) return }
        try {
            val b = grab() ?: run { synchronized(tried) { tried.remove(id) }; return }
            val w = 480; val h = (b.height * (w.toFloat() / b.width)).toInt().coerceAtLeast(2)
            val s = Bitmap.createScaledBitmap(b, w, h, true)
            f.outputStream().use { s.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            if (s !== b) b.recycle()
        } catch (e: Throwable) { LogStore.err("LinkThumb:save", e); synchronized(tried) { tried.remove(id) } }
    }
}

/**
 * (v570) متحكّم الموبايل في فيديو من الموبايل نفسه شغّال على التلفزيون: بدل لقطات JPEG صغيرة من التلفزيون (بطيئة وجودتها وحشة)
 * الموبايل بيشغّل نفس الملف عنده بكتم، ماشي مع موضع/تشغيل/سرعة التلفزيون. مفيش نت ولا لقطات.
 */
class MirrorPreview(private val ctx: Context, private val onSize: (Int, Int) -> Unit) {
    private var exo: ExoPlayer? = null
    private var lastSync = 0L
    private var lastSeekAt = 0L

    fun start(sv: SurfaceView, uri: Uri) {
        val p = ExoPlayer.Builder(ctx).build()
        p.volume = 0f
        p.setVideoSurfaceView(sv)
        p.addListener(object : androidx.media3.common.Player.Listener {
            override fun onVideoSizeChanged(v: VideoSize) { if (v.width > 0 && v.height > 0) onSize(v.width, v.height) }
        })
        p.setMediaItem(androidx.media3.common.MediaItem.fromUri(uri))
        p.playWhenReady = false
        p.prepare()
        exo = p
    }

    val active: Boolean get() = exo != null

    /** من تيك المشغّل (كل 200ms): بيتزامن مرة كل ~600ms */
    fun tick(visible: Boolean) {
        val p = exo ?: return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastSync < 600L) return
        lastSync = now
        try {
            val m = LinkSession.mirror
            if (!visible || !m.live || !m.gotFirst) { if (p.playWhenReady) p.playWhenReady = false; return }
            val st = m.st
            val playing = st.optBoolean("playing", false)
            val sp = PosExtrap.speedOf(st.optString("speed", "1")).toFloat()
            if (Math.abs(p.playbackParameters.speed - sp) > 0.01f) p.setPlaybackSpeed(sp)
            val want = m.position(System.currentTimeMillis())
            val dur = p.duration
            val tgt = if (dur > 0L) want.coerceIn(0L, dur - 50L) else want
            val diff = Math.abs(p.currentPosition - tgt)
            if (diff > (if (playing) 900L else 250L) && now - lastSeekAt > 500L) { lastSeekAt = now; p.seekTo(tgt) }
            if (p.playWhenReady != playing) p.playWhenReady = playing
        } catch (e: Throwable) { LogStore.err("MirrorPreview:tick", e) }
    }

    fun release() { try { exo?.release() } catch (_: Throwable) {}; exo = null }
}
