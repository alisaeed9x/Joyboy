package com.tttt.subtitler

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import java.util.concurrent.Executors

/** فحص فيديوهات الجهاز (كل التخزين الداخلي والـ SD) عن طريق MediaStore — بيشمل MKV وباقي الصيغ */
object VideoScan {
    /** آخر نتيجة فحص (في الذاكرة) عشان الرجوع من المشغّل يبقى فوري */
    @Volatile var cache: List<VideoItem>? = null

    /** (v1572) كاش المكتبة على الديسك: صفحة الفيديوهات بتفتح على آخر حالة محفوظة فورًا (من غير شاشة «جاري فحص التخزين»)، والفحص الجديد بيشتغل في الخلفية وأي جديد بيظهر أول ما يخلص (بطلب علي) */
    private fun diskFile(ctx: Context) = java.io.File(ctx.filesDir, "lib_cache_videos.json")

    /** آخر حالة محفوظة من الفحص السابق (بيتملّى منها الكاش في الذاكرة)، أو null */
    fun diskCache(ctx: Context): List<VideoItem>? {
        cache?.let { return it }
        val f = diskFile(ctx)
        if (!f.isFile) return null
        return try {
            val arr = org.json.JSONArray(f.readText())
            val out = ArrayList<VideoItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(VideoItem(o.optLong("id"), o.optString("uri"), o.optString("name"), o.optString("folderKey"), o.optString("folderName"), o.optString("folderPath"),
                    o.optLong("size"), o.optLong("durMs"), o.optLong("added"), o.optLong("modified"), o.optInt("w"), o.optInt("h"), o.optString("label"), o.optString("artist")))
            }
            cache = out
            out
        } catch (_: Throwable) { null }
    }

    /** مسح الكاش المحفوظ (الريفريش اليدوي بيمسح ويفحص من الأول) */
    fun diskClear(ctx: Context) { try { diskFile(ctx).delete() } catch (_: Throwable) {} }

    private fun saveDisk(ctx: Context, list: List<VideoItem>) {
        try {
            val arr = org.json.JSONArray()
            for (v in list) {
                val o = org.json.JSONObject()
                o.put("id", v.id); o.put("uri", v.uri); o.put("name", v.name); o.put("folderKey", v.folderKey); o.put("folderName", v.folderName); o.put("folderPath", v.folderPath)
                o.put("size", v.size); o.put("durMs", v.durMs); o.put("added", v.added); o.put("modified", v.modified); o.put("w", v.w); o.put("h", v.h)
                o.put("label", v.label); o.put("artist", v.artist)
                arr.put(o)
            }
            val f = diskFile(ctx); val tmp = java.io.File(f.path + ".tmp")
            tmp.writeText(arr.toString())
            if (f.exists()) f.delete()
            if (!tmp.renameTo(f)) tmp.delete()
        } catch (_: Throwable) {}
    }

    fun permission(): String = if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_VIDEO" else "android.permission.READ_EXTERNAL_STORAGE"
    fun hasPermission(ctx: Context): Boolean = ctx.checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    fun scan(ctx: Context): List<VideoItem> {
        val cr = ctx.contentResolver
        val out = ArrayList<VideoItem>()
        val seen = HashSet<String>()
        val base: Uri = if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val proj = ArrayList<String>().apply {
            add(MediaStore.Video.Media._ID); add(MediaStore.Video.Media.DISPLAY_NAME); add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DURATION); add(MediaStore.Video.Media.DATE_ADDED); add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME); add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= 29) { add(MediaStore.MediaColumns.RELATIVE_PATH); add(MediaStore.MediaColumns.WIDTH); add(MediaStore.MediaColumns.HEIGHT) }
        }
        try {
            cr.query(base, proj.toTypedArray(), null, null, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val iSize = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val iAdd = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val iMod = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val iBuck = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val iData = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val iRel = if (Build.VERSION.SDK_INT >= 29) c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
                val iW = if (Build.VERSION.SDK_INT >= 29) c.getColumnIndex(MediaStore.MediaColumns.WIDTH) else -1
                val iH = if (Build.VERSION.SDK_INT >= 29) c.getColumnIndex(MediaStore.MediaColumns.HEIGHT) else -1
                while (c.moveToNext()) {
                    val name = c.getString(iName) ?: continue
                    val size = c.getLong(iSize)
                    if (size <= 0 || name.isBlank() || VideoLib.tooSmall(size, name)) continue
                    val (key, fname, fpath) = VideoLib.folderInfo(c.getString(iData), if (iRel >= 0) c.getString(iRel) else null, c.getString(iBuck))
                    seen.add("$name:$size:$key")
                    out.add(VideoItem(c.getLong(iId), ContentUris.withAppendedId(base, c.getLong(iId)).toString(), name, key, fname, fpath, size,
                        c.getLong(iDur), c.getLong(iAdd), c.getLong(iMod), if (iW >= 0) c.getInt(iW) else 0, if (iH >= 0) c.getInt(iH) else 0))
                }
            }
        } catch (_: Exception) {}
        // دعم إضافي: ملفات الفيديو اللي الجهاز ماصنفهاش "فيديو" (مثلًا MKV على بعض الأجهزة) — لو MediaStore بيرجّعها
        try {
            val files = MediaStore.Files.getContentUri("external")
            val exts = VideoLib.EXTS.toList()
            val sel = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=${MediaStore.Files.FileColumns.MEDIA_TYPE_NONE} AND (" + exts.joinToString(" OR ") { "lower(${MediaStore.Files.FileColumns.DISPLAY_NAME}) LIKE ?" } + ")"
            val args = exts.map { "%.$it" }.toTypedArray()
            cr.query(files, arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME, MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_ADDED, MediaStore.Files.FileColumns.DATE_MODIFIED, MediaStore.Files.FileColumns.DATA), sel, args, null)?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    val size = c.getLong(2)
                    if (size <= 0 || VideoLib.tooSmall(size, name)) continue
                    val (key, fname, fpath) = VideoLib.folderInfo(c.getString(5), null, null)
                    if (!seen.add("$name:$size:$key")) continue
                    out.add(VideoItem(c.getLong(0), ContentUris.withAppendedId(files, c.getLong(0)).toString(), name, key, fname, fpath, size, 0L, c.getLong(3), c.getLong(4)))
                }
            }
        } catch (_: Exception) {}
        val shown = try { Protected.filterLocal(ctx, out) } catch (_: Throwable) { out }   // (v2119) المحمي بالاسم بيتشال من القايمة ويتنقل للفولدر الآمن
        cache = shown
        try { ProtImage.kick(ctx, shown) } catch (_: Throwable) {}   // (v2120) فحص صور الفيديوهات في الخلفية (لو الموديل منزّل)
        saveDisk(ctx, shown)   // (v1572) آخر حالة بتتحفظ — الفتح الجاي بيبدأ بيها فورًا
        return shown
    }
}

/** صور مصغّرة من الفيديو نفسه: loadThumbnail (أندرويد 10+) ثم لقطة بـ MediaMetadataRetriever لو فشل (MKV مثلًا) */
object Thumbs {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt().coerceAtLeast(4 * 1024 * 1024)) {
        override fun sizeOf(k: String, v: Bitmap) = v.byteCount
    }
    private val failed = HashSet<String>()
    private val pool = Executors.newFixedThreadPool(3) { r -> Thread(r).apply { isDaemon = true } }   // (v1795) خيوط daemon
    private val main = Handler(Looper.getMainLooper())

    fun peek(v: VideoItem): Bitmap? = cache.get(v.uri)
    /** (v2120) لقطة الفيديو للفحص (كشف الصور) — من الكاش لو موجودة وإلا بتتفك على الخيط الحالي (خلفي) */
    fun frame(ctx: Context, v: VideoItem): Bitmap? = cache.get(v.uri) ?: decode(ctx.applicationContext, v)
    fun clear() { cache.evictAll(); synchronized(failed) { failed.clear() } }

    /** بيحمّل في الخلفية وبينادي onDone على الـ UI thread (null لو مفيش صورة) */
    fun load(ctx: Context, v: VideoItem, audio: Boolean = false, onDone: (Bitmap?) -> Unit) {
        cache.get(v.uri)?.let { onDone(it); return }
        if (synchronized(failed) { v.uri in failed }) { onDone(null); return }
        val app = ctx.applicationContext
        pool.execute {
            val b = if (audio) decodeAudio(app, v) else decode(app, v)
            if (b != null) cache.put(v.uri, b) else synchronized(failed) { failed.add(v.uri) }
            main.post { onDone(b) }
        }
    }

    /** (v295) غلاف أغنية للقايمة: الصورة المدمجة جوه الملف الأول، وبعدها اللي الموبايل فهرسه (cover.jpg…). أوفلاين بالكامل */
    private fun trackArtFile(ctx: Context, id: Long) = java.io.File(java.io.File(ctx.applicationContext.filesDir, "trackart").apply { mkdirs() }, "$id.jpg")
    fun trackArtPath(ctx: Context, id: Long): String? = try { trackArtFile(ctx, id).takeIf { it.isFile }?.absolutePath } catch (_: Throwable) { null }
    fun hasTrackArt(ctx: Context, id: Long): Boolean = try { trackArtFile(ctx, id).exists() } catch (_: Throwable) { false }
    /** غلاف أغنية اتجاب للمشغّل (مدمج/نت/يوتيوب) بيتحفظ على القرص بمعرّف الأغنية عشان صفوف القايمة تعرض نفس الغلاف */
    fun saveTrackArt(ctx: Context, id: Long, b: Bitmap, uri: String) {
        try {
            java.io.FileOutputStream(trackArtFile(ctx, id)).use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            synchronized(failed) { failed.remove(uri) }
            cache.remove(uri)
        } catch (e: Throwable) { LogStore.err("Thumbs:saveTrackArt", e) }
    }
    private fun decodeAudio(ctx: Context, v: VideoItem): Bitmap? {
        // (v298) الأغنية اتعرّف عليها/اتسمّت: الغلاف الحقيقي (اللي المشغّل بيعرضه) بدل الصورة المدمجة (غالبًا لوجو موقع)
        try { SongId.override(v.id)?.let { (tt, aa) -> if (tt.isNotBlank()) Poster.cachedBitmap(ctx, tt, aa)?.let { return it } } } catch (_: Throwable) {}
        try {   // الغلاف اللي المشغّل جابه للأغنية دي (محفوظ بمعرّفها)
            val tf = trackArtFile(ctx, v.id)
            if (tf.exists()) {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(tf.path, o)
                var ss = 1; while (o.outWidth / ss > 300 || o.outHeight / ss > 300) ss *= 2
                android.graphics.BitmapFactory.decodeFile(tf.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = ss })?.let { return it }
            }
        } catch (_: Throwable) {}
        val u = Uri.parse(v.uri)
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, u)
            r.embeddedPicture?.let { b ->
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, o)
                var ss = 1; while (o.outWidth / ss > 300 || o.outHeight / ss > 300) ss *= 2
                android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = ss })?.let { return it }
            }
        } catch (_: Throwable) {} finally { try { r.release() } catch (_: Throwable) {} }
        if (Build.VERSION.SDK_INT >= 29) { try { return ctx.contentResolver.loadThumbnail(u, Size(256, 256), null) } catch (_: Throwable) {} }
        return null
    }

    @Suppress("DEPRECATION")
    private fun decode(ctx: Context, v: VideoItem): Bitmap? {
        val u = Uri.parse(v.uri)
        try {
            if (Build.VERSION.SDK_INT >= 29) return ctx.contentResolver.loadThumbnail(u, Size(384, 216), null)
            MediaStore.Video.Thumbnails.getThumbnail(ctx.contentResolver, v.id, MediaStore.Video.Thumbnails.MINI_KIND, null)?.let { return it }
        } catch (_: Exception) {}
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, u)
            // (v194) ملف صوت: الغلاف المدمج في الملف
            r.embeddedPicture?.let { b ->
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, o)
                var ss = 1; while (o.outWidth / ss > 400 || o.outHeight / ss > 400) ss *= 2
                android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = ss })?.let { return it }
            }
            val t = if (v.durMs > 6000) 3_000_000L else 0L
            val f = r.getFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: r.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: r.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST) ?: r.getFrameAtTime()   // (v690) ts/mkv: لقطات احتياطية بدل ما الصورة تفضل فاضية
            f?.let { if (it.width > 384) Bitmap.createScaledBitmap(it, 384, (it.height * 384f / it.width).toInt().coerceAtLeast(1), true) else it }
        } catch (_: Exception) { null } finally { try { r.release() } catch (_: Exception) {} }
    }
}
