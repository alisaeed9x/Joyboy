package com.jhaiian.clint.mediacapture

import java.util.Locale

data class MediaCaptureOption(val video: DetectedMedia, val audio: DetectedMedia?, val audioOrdinal: Int = 0) {
    val key: String get() = "${video.id}|${audio?.id.orEmpty()}"
}

fun compatibleAudioTracks(video: DetectedMedia, all: List<DetectedMedia>): List<DetectedMedia> {
    if (video.kind != MediaKind.VIDEO || video.hasAudio != false) return emptyList()
    val group = video.groupUrl ?: return emptyList()
    val sameGroup = all.filter { it.kind == MediaKind.AUDIO && it.groupUrl == group }
    if (sameGroup.isEmpty()) return emptyList()
    val ref = video.audioGroupRef
    val scoped = if (ref != null) sameGroup.filter { it.mediaGroupId == ref } else sameGroup
    return scoped.ifEmpty { sameGroup }.sortedByDescending { it.isDefaultTrack }
}

fun buildVideoOptions(videos: List<DetectedMedia>, all: List<DetectedMedia>): List<MediaCaptureOption> =
    videos.flatMap { video ->
        val audioTracks = compatibleAudioTracks(video, all)
        if (audioTracks.isEmpty()) listOf(MediaCaptureOption(video, null))
        else audioTracks.mapIndexed { index, audio -> MediaCaptureOption(video, audio, index + 1) }
    }

fun mediaEstimatedBytes(media: DetectedMedia): Long? {
    media.sizeBytes?.takeIf { it > 0L }?.let { return it }
    media.estimate?.estimatedBytes?.takeIf { it > 0L }?.let { return it }
    val duration = media.durationSeconds
    val bandwidth = media.bandwidthBitsPerSec
    if (duration != null && duration > 0.0 && bandwidth != null && bandwidth > 0L && !media.isLive) {
        return ((duration * bandwidth) / 8.0).toLong()
    }
    return null
}

fun optionEstimatedBytes(option: MediaCaptureOption): Long? {
    val video = mediaEstimatedBytes(option.video) ?: return null
    val audio = option.audio?.let { mediaEstimatedBytes(it) } ?: 0L
    return video + audio
}

fun audioTrackName(audio: DetectedMedia): String? = trackLanguageName(audio.label, audio.language)

fun trackLanguageName(rawLabel: String?, rawLanguage: String?): String? {
    val label = rawLabel?.takeIf { it.isNotBlank() }
    val tag = rawLanguage?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
    val locale = tag?.let { Locale.forLanguageTag(it.replace('_', '-')) }
    val languageName = locale?.getDisplayName(Locale.getDefault())
        ?.takeIf { name -> name.isNotBlank() && !name.equals(tag, ignoreCase = true) }
        ?.replaceFirstChar { c -> c.titlecase(Locale.getDefault()) }
    val englishName = locale?.getDisplayName(Locale.ENGLISH)?.takeIf { it.isNotBlank() }
    return when {
        languageName == null && label == null -> tag?.uppercase(Locale.ROOT)
        languageName == null -> label
        label == null -> languageName
        label.contains(languageName, ignoreCase = true) ||
            (englishName != null && label.contains(englishName, ignoreCase = true)) -> label
        else -> "$languageName ($label)"
    }
}

/** (v2084) مفتاح الفيديو الواحد (كارت): رابط القايمة الرئيسية وإلا رقم العنصر */
fun mediaVideoKey(media: DetectedMedia): String = media.groupUrl ?: media.id

/** (v2084) عدد الفيديوهات الفعلية الظاهرة بعد فلتر الحجم (مش عدد الجودات ولا القطع الصغيرة) */
fun visibleVideoCount(rawItems: List<DetectedMedia>, minBytes: Long): Int {
    val items = mergeSameVideoGroups(rawItems)
    val video = items.filter { it.kind == MediaKind.VIDEO }
    return buildVideoOptions(video, items).filter { optionPassesMinSize(it, minBytes) }.map { mediaVideoKey(it.video) }.distinct().size
}

/**
 * (v2088) نفس الفيديو اتلقط مرتين (ماستر تاني بنفس المدة والجودات، غالبًا برابط/توكن مختلف) فكان بيظهر كارتين.
 * هنا المالك الوحيد لقرار «ده نفس الفيديو»: مجموعتين على نفس الصفحة، مدتهم متقاربة (ثانية ونص)، وفيهم ارتفاع جودة مشترك ← مجموعة واحدة.
 * الجودات المكررة بتتشال، والجودات الزيادة بتتضم للمجموعة الأكبر. الصوت بيتحوّل للمجموعة الأكبر لو مفيهاش صوت.
 */
private fun samePage(a: String?, b: String?): Boolean = a != null && b != null && a.substringBefore('#') == b.substringBefore('#')

fun mergeSameVideoGroups(items: List<DetectedMedia>): List<DetectedMedia> {
    val videos = items.filter { it.kind == MediaKind.VIDEO && it.groupUrl != null }
    if (videos.size < 2) return items
    val groups = LinkedHashMap<String, MutableList<DetectedMedia>>()
    for (v in videos) groups.getOrPut(v.groupUrl.orEmpty()) { mutableListOf() }.add(v)
    if (groups.size < 2) return items
    fun durOf(list: List<DetectedMedia>): Double? = list.firstNotNullOfOrNull { m -> m.durationSeconds?.takeIf { d -> d > 0.0 } }
    fun heightsOf(list: List<DetectedMedia>): Set<Int> = list.mapNotNull { m -> m.height?.takeIf { h -> h > 0 } }.toSet()
    val ordered = groups.entries.sortedWith(
        compareByDescending<Map.Entry<String, MutableList<DetectedMedia>>> { e -> e.value.size }
            .thenBy { e -> e.value.minOf { m -> m.detectedAtMillis } }
    )
    val canonKeys = ArrayList<String>()
    val target = HashMap<String, String>()
    for (g in ordered) {
        val gd = durOf(g.value)
        var hitKey: String? = null
        if (gd != null && gd >= 20.0) {   // (v2095) نفس الصفحة + نفس المدة (±1.5ث) كفاية — شرط «ارتفاع مشترك» كان بيسيب ملفات الـmp4 (ارتفاعها مجهول) كروت منفصلة
            for (ck in canonKeys) {
                val cl = groups.getValue(ck)
                val cd = durOf(cl)
                if (cd != null && kotlin.math.abs(cd - gd) <= 1.5 && samePage(cl.first().pageUrl, g.value.first().pageUrl)) { hitKey = ck; break }
            }
        }
        if (hitKey == null) canonKeys.add(g.key) else target[g.key] = hitKey
    }
    if (target.isEmpty()) return items
    val knownHeights = HashMap<String, MutableSet<Int>>()
    for (ck in canonKeys) knownHeights[ck] = heightsOf(groups.getValue(ck)).toMutableSet()
    val targetKeys: Set<String> = target.values.toSet()
    val audioInTarget = HashSet<String>()
    for (m in items) {
        val mg = m.groupUrl
        if (m.kind == MediaKind.AUDIO && mg != null && mg in targetKeys) audioInTarget.add(mg)
    }
    val out = ArrayList<DetectedMedia>(items.size)
    val seenUrls = HashSet<String>()
    for (m in items) {
        val g = m.groupUrl
        val to = if (g == null) null else target[g]
        if (g == null || to == null) { out.add(m); continue }
        if (m.kind == MediaKind.VIDEO) {
            val h = m.height?.takeIf { x -> x > 0 }
            val seen = knownHeights.getValue(to)
            if (!seenUrls.add(m.url)) continue   // (v2095) نفس الرابط بالظبط مايتكررش
            if (h == null || seen.add(h)) out.add(m.copy(groupUrl = to))
        } else if (m.kind == MediaKind.AUDIO) {
            if (to !in audioInTarget) out.add(m.copy(groupUrl = to))
        } else {
            out.add(m)
        }
    }
    return out
}

/** (v2084) جودات الفيديو اللي اتفتح في مشغّل Joyboy: الشاشة بتحطها قبل التشغيل وJoyHost.playMedia بيستهلكها مرة واحدة */
object MediaPlayAlts {
    @Volatile var pending: List<MediaCaptureOption> = emptyList()
}
