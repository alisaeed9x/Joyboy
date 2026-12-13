package com.jhaiian.clint.mediacapture

/**
 * (v1898) فلتر الاصطياد: مش كل طلب ميديا يستاهل يظهر في اللوحة.
 * الأداة القديمة كانت بتحوش أي فيديو — إعلانات، مقاطع صغيرة، بيكسلات تتبع، لوبات قصيرة.
 * القاعدة هنا واحدة ومركزية، والأرقام كلها ثوابت في مكان واحد عشان تظبيطها يبقى تعديل واحد.
 *
 * القاعدة (بالترتيب):
 *  1. الصوت والترجمات مبيتأثروش — الفلتر على الفيديو بس.
 *  2. مانيفست HLS/DASH مقبول دايمًا (ده مسار الفيديو الحقيقي، وميتاداته مش كاملة).
 *  3. مضيف/مسار إعلاني معروف → مرفوض (إعلان).
 *  4. البث المباشر مقبول دايمًا.
 *  5. أبعاد معروفة أصغر من 256×144 → مرفوض (مقطع تزييني/بيكسل).
 *  6. مدة معروفة أقل من 4 ثواني → مرفوض (لوب قصير).
 *  7. حجم معروف أقل من 200 كيلوبايت → مرفوض (مقطع صغير).
 * اللي بيترفض بيتسجّل في «المخفي» — مش بيتمسح، وممكن يتعرض بتدوسة واحدة من اللوحة.
 */
internal object MediaCaptureFilter {

    const val MIN_VIDEO_BYTES = 200_000L
    const val MIN_VIDEO_WIDTH = 256
    const val MIN_VIDEO_HEIGHT = 144
    const val MIN_VIDEO_SECONDS = 4.0

    private val AD_HOST_PARTS = listOf(
        "doubleclick", "googlesyndication", "googleadservices", "googletagservices",
        "amazon-adsystem", "adnxs", "adsrvr", "criteo", "taboola", "outbrain",
        "moatads", "scorecardresearch", "imasdk", "adservice"
    )

    private val AD_PATH_PARTS = listOf(
        "/ads/", "/ad/", "adserver", "/vast", "/vmap", "/preroll", "/midroll",
        "/postroll", "/ima/", "adsystem", "/advert", "/banner"
    )

    /** اسم السبب اللي بيظهر في التقرير/اللوحة، أو null لو الفيديو يستاهل يظهر. */
    fun rejectReason(media: DetectedMedia): String? {
        if (media.kind != MediaKind.VIDEO) return null
        if (isManifest(media)) return null
        if (isAdUrl(media.url)) return REASON_AD
        if (media.isLive) return null
        val w = media.width
        val h = media.height
        if (w != null && h != null && w > 0 && h > 0 && (w < MIN_VIDEO_WIDTH || h < MIN_VIDEO_HEIGHT)) return REASON_SMALL
        val seconds = media.durationSeconds
        if (seconds != null && seconds > 0.0 && seconds < MIN_VIDEO_SECONDS) return REASON_SHORT
        val bytes = media.sizeBytes
        if (bytes != null && bytes in 1 until MIN_VIDEO_BYTES) return REASON_SMALL
        return null
    }

    private fun isManifest(media: DetectedMedia): Boolean {
        val f = media.format.uppercase()
        return (f == "HLS" || f == "DASH") && media.groupUrl != null && media.url == media.groupUrl
    }

    private fun isAdUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (AD_HOST_PARTS.any { lower.contains(it) }) return true
        return AD_PATH_PARTS.any { lower.contains(it) }
    }

    const val REASON_AD = "ad"
    const val REASON_SMALL = "small"
    const val REASON_SHORT = "short"
}
