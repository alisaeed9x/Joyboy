package com.tttt.subtitler

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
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
        return CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(upstream).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /** تحميل أعمق من العادي (الشبكة محلية): الخط الأزرق بيمتد قدّام مكان التشغيل */
    fun loadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(40_000, 240_000, 2_500, 5_000)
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
        return CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(upstream)
            .setCacheKeyFactory(androidx.media3.datasource.cache.CacheKeyFactory { spec -> aliasMap[spec.uri.toString()] ?: (spec.key ?: spec.uri.toString()) })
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
    fun loadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
        .setBackBuffer(60_000, false)
        .setTargetBufferBytes(64 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(false)
        .build()
}
