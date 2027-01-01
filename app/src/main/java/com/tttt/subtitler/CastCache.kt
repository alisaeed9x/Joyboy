package com.tttt.subtitler

import android.content.Context
import androidx.media3.common.C
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import java.io.File

/**
 * (v564) كاش مؤقت على التلفزيون لفيديو جاي من الموبايل (لينك فيه tvcast=1).
 * بيتحفظ اللي اتبعت بس، وأول ما تخرج من الفيديو الكاش كله بيتمسح (وبيتنضّف كمان لو التطبيق اتقفل فجأة).
 */
object CastCache {
    private const val DIR = "cast_cache"
    private const val MAX_BYTES = 1536L * 1024 * 1024   // سقف أمان: لو الفيلم أكبر القديم بيتشال
    @Volatile private var cache: SimpleCache? = null

    fun isCast(url: String?): Boolean = url != null && url.contains("tvcast=1")

    @Synchronized fun factory(ctx: Context, upstream: DataSource.Factory): DataSource.Factory {
        val c = cache ?: run {
            val d = File(ctx.cacheDir, DIR); d.mkdirs()
            SimpleCache(d, LeastRecentlyUsedCacheEvictor(MAX_BYTES), StandaloneDatabaseProvider(ctx.applicationContext)).also { cache = it }
        }
        val cached = CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(YtChunkFactory(upstream)).setFlags(   // (v2375) لو الموبايل قفل الاتصال نفتح من نفس المكان
            CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val app = ctx.applicationContext
        return DataSource.Factory { KeepDataSource(app, cached.createDataSource()) }   // (v2422)
    }

    /** تحميل أعمق من العادي (الشبكة محلية): الخط الأزرق بيمتد قدّام مكان التشغيل */
    fun loadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(240_000, 240_000, 2_500, 5_000)   // (v2375 — طلب علي) الأدنى = الأقصى: يكمّل تحميل أول بأول بدل ما يسكت لحد ما الباقي يبقى 40ث
        .setTargetBufferBytes(96 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()

    /** يقفل الكاش ويمسح كل ملفاته (بنناديه بعد release للمشغّل) */
    @Synchronized fun purge(ctx: Context) {
        try { cache?.release() } catch (_: Throwable) {}
        cache = null
        try { File(ctx.cacheDir, DIR).deleteRecursively() } catch (_: Throwable) {}
    }

    /** تنضيف بقايا لو التطبيق اتقفل وهو بيشغّل فيديو من الموبايل (مفيش كاش مفتوح دلوقتي) */
    @Synchronized fun purgeStale(ctx: Context) { if (cache == null) try { File(ctx.cacheDir, DIR).deleteRecursively() } catch (_: Throwable) {} }
}

/**
 * (v1113) كاش دائم لفيديوهات الإنترنت العادية: نفس ميكانيكا CastCache بس في مجلد منفصل (net_cache)
 * وسقف 1GB، ومبيتمسحش أبدًا عند الخروج من الفيديو — عكس كاش الكاست اللي purge() بيمسحه.
 * purge()/purgeStale() بتوع CastCache بيمسحوا مجلد cast_cache بس، فالمجلد ده آمن منهم.
 */
object NetCache {
    private const val DIR = "net_cache"
    private const val MAX_BYTES = 1024L * 1024 * 1024
    @Volatile private var cache: SimpleCache? = null
    private val aliasMap = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val stableMap = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** (v2099) مفتاح كاش ثابت للفيديو (يوتيوب: معرّف الفيديو + itag) بدل اللينك — اللينك بيتغيّر كل مرة (توكن/انتهاء) فكان الكاش بيضيع بعد قفل التطبيق */
    fun bindStable(url: String, key: String) { stableMap[url] = key }

    /** (v2099) كام بايت متخزّن من أول الفيديو بالمفتاح الثابت (لقرار التشغيل أوفلاين) */
    fun cachedStable(ctx: Context, key: String): Long = try { cachedBytes(ctx, key, 0L, 64L * 1024 * 1024) } catch (_: Throwable) { 0L }

    /** (v2091) لينك الفيديو اتجدّد (توكن جديد): الأجزاء المتحمّلة باللينك القديم تفضل شغّالة — مفتاح الكاش للجديد = مفتاح القديم */
    fun alias(newUrl: String, oldUrl: String) { if (newUrl != oldUrl) aliasMap[newUrl] = aliasMap[oldUrl] ?: oldUrl }

    /** (v2091) حجم كاش الفيديو على القرص */
    fun sizeBytes(ctx: Context): Long = try { File(ctx.cacheDir, DIR).walkTopDown().filter { it.isFile }.sumOf { it.length() } } catch (_: Throwable) { 0L }

    /** (v2091) مسح كاش الفيديو كله (من مركز التنزيلات) */
    @Synchronized fun clear(ctx: Context) {
        try { cache?.release() } catch (_: Throwable) {}
        cache = null
        aliasMap.clear()
        try { File(ctx.cacheDir, DIR).deleteRecursively() } catch (_: Throwable) {}
    }

    @Synchronized fun factory(ctx: Context, upstream: DataSource.Factory): DataSource.Factory {
        val c = cache ?: run {
            val d = File(ctx.cacheDir, DIR); d.mkdirs()
            SimpleCache(d, LeastRecentlyUsedCacheEvictor(MAX_BYTES), StandaloneDatabaseProvider(ctx.applicationContext)).also { cache = it }
        }
        return CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(YtChunkFactory(upstream))   // (v2098) يوتيوب: طلبات مقطّعة بدل طلب واحد مفتوح (يمنع السلو ستارت)
            .setCacheKeyFactory(androidx.media3.datasource.cache.CacheKeyFactory { spec -> aliasMap[spec.uri.toString()] ?: stableMap[spec.uri.toString()] ?: (spec.key ?: spec.uri.toString()) })
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /** (v1469) كام بايت متخزّن في الكاش لرابط معيّن من نقطة معيّنة (0 لو مفيش) — الترجمة بتسأل عشان ماتحسبش اللي اتقرا من الديسك على إنه نت */
    @Synchronized fun cachedBytes(ctx: Context, key: String, pos: Long, len: Long): Long = try {
        val c = cache ?: run {
            val d = File(ctx.cacheDir, DIR); d.mkdirs()
            SimpleCache(d, LeastRecentlyUsedCacheEvictor(MAX_BYTES), StandaloneDatabaseProvider(ctx.applicationContext)).also { cache = it }
        }
        c.getCachedBytes(key, pos, len)
    } catch (_: Throwable) { 0L }

    /** (v1469) نسخة قراءة لكل نداء (الـDataSource مش آمن على الخيوط): بتقرا من الكاش المشترك أولًا، والناقص بتجيبه من النت وبتخزّنه — فالترجمة بتعبّي كاش التشغيل والعكس */
    fun single(ctx: Context, hdr: Map<String, String>): CacheDataSource {
        val up = DefaultHttpDataSource.Factory().setDefaultRequestProperties(hdr).setAllowCrossProtocolRedirects(true)
        return factory(ctx, up).createDataSource() as CacheDataSource
    }

    /** تحميل أعمق + باك-بفر 60ث: الرجوع في الأجزاء المتحملة (الخط الأزرق) بييجي من القرص فورًا من غير نت */
    fun loadControl(): DefaultLoadControl {
        // (v2344) التلفزيون: الحد الأدنى = الأقصى، فيكمّل تحميل أول بأول بدل ما يسكت لحد ما الباقي يبقى 45ث
        val tv = DeviceUi.realTvCached
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(if (tv) 180_000 else 45_000, 180_000, 1_500, 3_000)   // (v2098) تحميل أعمق قدّام + بدء/استئناف أسرع بعد التقديم
            .setBackBuffer(if (tv) 30_000 else 60_000, false)
            .setTargetBufferBytes(96 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
    }
}

/**
 * (v2098) يوتيوب (googlevideo/videoplayback) بيبطّأ أي طلب واحد مفتوح بعد أول ثواني («السلو ستارت»)، وكل تقديم في الفيديو بيبدأ طلب مفتوح جديد بنفس البطء.
 * هنا بنكسر الطلب المفتوح لطلبات صغيرة بـRange (أول واحد 2MB وبعده 8MB) — كل طلب بيجي بسرعة كاملة، فالتحميل قدّام والتقديم أسرع.
 * أي رابط مش videoplayback بيعدّي زي ما هو. بيتحط تحت الكاش فالكاش والمفتاح ما بيتأثروش.
 */
class YtChunkFactory(private val f: DataSource.Factory) : DataSource.Factory {
    override fun createDataSource(): DataSource = YtChunkDataSource(f.createDataSource())
}

class YtChunkDataSource(private val up: DataSource) : DataSource {
    private var spec: DataSpec? = null
    private var chunked = false
    private var first = true
    private var pos = 0L
    private var end = -1L        // نهاية الطلب الأصلي (مطلقة)، -1 = مجهولة
    private var chunkEnd = 0L    // نهاية الجزء المفتوح دلوقتي
    private var upOpen = false
    private var retries = 0      // (v2344) مرات إعادة فتح الطلب ورا بعض لو الاتصال وقع

    override fun addTransferListener(transferListener: TransferListener) { up.addTransferListener(transferListener) }

    override fun open(dataSpec: DataSpec): Long {
        val u = dataSpec.uri
        spec = dataSpec; pos = dataSpec.position; end = -1L; retries = 0
        chunked = (u.host ?: "").contains("googlevideo.com") && (u.path ?: "").contains("videoplayback") &&
            dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET && (dataSpec.length == C.LENGTH_UNSET.toLong() || dataSpec.length > FIRST)
        if (!chunked) {
            upOpen = true
            val n = up.open(dataSpec)
            if (n != C.LENGTH_UNSET.toLong() && dataSpec.httpMethod == DataSpec.HTTP_METHOD_GET) end = dataSpec.position + n
            return n
        }
        end = if (dataSpec.length == C.LENGTH_UNSET.toLong()) -1L else dataSpec.position + dataSpec.length
        first = true
        openChunk()
        if (end < 0) {
            val total = totalFromHeaders()
            if (total > 0L) end = total
        }
        return if (end >= 0) end - dataSpec.position else C.LENGTH_UNSET.toLong()
    }

    private fun totalFromHeaders(): Long = try {
        val h = up.responseHeaders
        val cr = h.entries.firstOrNull { it.key.equals("Content-Range", true) }?.value?.firstOrNull() ?: ""
        cr.substringAfter('/', "").trim().toLongOrNull() ?: -1L
    } catch (_: Throwable) { -1L }

    private fun openChunk() {
        val s = spec!!
        val want = if (first) FIRST else CHUNK
        val left = if (end >= 0) end - pos else Long.MAX_VALUE
        val len = minOf(want, left)
        up.open(s.buildUpon().setPosition(pos).setLength(len).build())
        upOpen = true
        chunkEnd = pos + len
    }

    /** (v2344) السيرفر بيقفل الاتصال اللي فضل ساكت (البافر كان مليان) فالتحميل كان بيقف: بنفتح طلب جديد من نفس البايت */
    private fun reopen() {
        try { up.close() } catch (_: Throwable) {}
        upOpen = false
        if (chunked) openChunk()
        else {
            val s = spec!!
            up.open(s.buildUpon().setPosition(pos).setLength(end - pos).build())
            upOpen = true
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        while (true) {
            // الاستكمال بس لما الحجم الكلي معروف (من غيره مانعرفش نفرّق بين نهاية الملف وقطع الاتصال)
            val canResume = end >= 0 && pos < end && retries < MAX_RETRIES
            val n = try { up.read(buffer, offset, length) }
            catch (e: java.io.IOException) {
                if (!canResume || Thread.currentThread().isInterrupted) throw e
                retries++; reopen(); continue
            }
            if (n != C.RESULT_END_OF_INPUT) { pos += n; retries = 0; return n }
            if (end >= 0 && pos >= end) return n
            if (!chunked || pos < chunkEnd) {   // خلص قبل نهاية الجزء المطلوب
                if (!canResume) return n
                retries++; reopen(); continue
            }
            try { up.close() } catch (_: Throwable) {}
            upOpen = false
            first = false
            try { openChunk() }
            catch (e: HttpDataSource.InvalidResponseCodeException) { if (e.responseCode == 416) return C.RESULT_END_OF_INPUT else throw e }   // بعد آخر بايت بالظبط
        }
    }

    override fun getUri(): android.net.Uri? = up.uri
    override fun getResponseHeaders(): Map<String, List<String>> = up.responseHeaders
    override fun close() { try { if (upOpen) up.close() } finally { upOpen = false } }

    companion object {
        private const val FIRST = 2L * 1024 * 1024
        private const val CHUNK = 8L * 1024 * 1024
        private const val MAX_RETRIES = 3
    }
}
