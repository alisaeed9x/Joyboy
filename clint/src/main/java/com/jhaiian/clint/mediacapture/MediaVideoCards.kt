package com.jhaiian.clint.mediacapture

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.jhaiian.clint.ui.joyEnter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import com.jhaiian.clint.ui.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.downloads.ClintDownloadManager
import com.jhaiian.clint.downloads.formatElapsed
import com.jhaiian.clint.ui.ClintCheckbox
import com.jhaiian.clint.ui.theme.ClintColors
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.formatFileSize
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/* (v2063) شاشة الوسائط الموحّدة: كارت لكل فيديو، وتحته جوداته. العرض بس — الالتقاط والتشغيل والتنزيل زي ما هم. */

/** ألوان الشاشة: كحلي فحمي + أيقونات فانيلا + لمسة دهبي (بطلب علي، ثابتة في الفاتح والغامق). */
internal fun mediaSheetColors(base: ClintColors): ClintColors {
    val ink = Color(0xFFF4EFE4)
    val cream = Color(0xFFF3E7CF)
    val gold = Color(0xFFD9B56A)
    val navy = Color(0xFF121722)
    val card = Color(0xE61D2534)
    return base.copy(
        background = navy, onSurface = ink, secondaryText = Color(0xFFAEB6C6), cardBackground = card,
        buttonBackground = card, surfaceVariant = card, popupBackground = navy, primary = gold,
        iconTint = cream, divider = Color(0xFF2B3448), popupText = ink, surface = navy, buttonIconTint = cream,
        popupStroke = Color(0xFF2B3448), popupCheck = gold, onPrimary = Color(0xFF1A1406),
        buttonTextColor = ink, addressBarColor = navy, isLight = false
    )
}

/** كارت = فيديو واحد. المفتاح: رابط القايمة الرئيسية (HLS/DASH)، وإلا رقم العنصر — عمره ما بيتحدد بالاسم. */
internal data class MediaVideoCardData(val key: String, val number: Int, val options: List<MediaCaptureOption>)

private fun videoKey(media: DetectedMedia): String = media.groupUrl ?: media.id

/** (v2111) وزن الكارت للترتيب: الحجم المقدّر (أو المدة × معدل البت لو الحجم مجهول) — الفيديو الكبير الأول والإعلان القصير آخر القايمة */
internal fun cardWeight(c: MediaVideoCardData): Long = c.options.maxOfOrNull { o ->
    optionEstimatedBytes(o) ?: run {
        val dur = o.video.durationSeconds ?: 0.0
        val bw = o.video.bandwidthBitsPerSec ?: 0L
        (dur * bw / 8.0).toLong()
    }
} ?: 0L

internal fun cardSortDuration(c: MediaVideoCardData): Double = c.options.maxOfOrNull { it.video.durationSeconds ?: 0.0 } ?: 0.0

internal fun buildVideoCards(options: List<MediaCaptureOption>, detected: List<DetectedMedia>): List<MediaVideoCardData> {
    val order = detected.filter { it.kind == MediaKind.VIDEO }.map { videoKey(it) }.distinct()
    return options.groupBy { videoKey(it.video) }.map { (key, list) -> MediaVideoCardData(key, order.indexOf(key) + 1, list) }
}

/** حالة كل كارت لوحده: مفتوح/مقفول، قايمة الجودات، والجودة المختارة. */
internal class MediaVideoState {
    val expanded = mutableStateMapOf<String, Boolean>()
    val qualitiesOpen = mutableStateMapOf<String, Boolean>()
    val picked = mutableStateMapOf<String, String>()
    var lastCard by mutableStateOf<String?>(null)

    fun pick(cardKey: String, optionKey: String) {
        picked[cardKey] = optionKey
        lastCard = cardKey
    }
}

/** اسم الجودة من الأبعاد الحقيقية بس. null = الأبعاد مش معروفة (مابنخمّنش). */
internal fun mediaQualityName(media: DetectedMedia): String? {
    val h = media.height?.takeIf { it > 0 } ?: return null
    val w = media.width?.takeIf { it > 0 }
    // الأفلام العريضة (1920×800) بتتحسب من العرض، والفيديو الطولي من الضلع الأصغر
    val p = if (w == null) h else maxOf(minOf(w, h), maxOf(w, h) * 9 / 16)
    return when {
        p >= 2000 -> "4K"
        p >= 1300 -> "2K"
        p >= 1000 -> "Full HD"
        p >= 680 -> "HD"
        else -> "${listOf(480, 360, 240, 144).firstOrNull { kotlin.math.abs(it - p) <= 12 } ?: p}p"
    }
}

private val QUALITY_LIKE = Regex("""(?i)^\s*(\d{3,4}\s*[pi]?|\d+\s*[x×]\s*\d+|u?hd|sd|full\s*hd|4k|2k|auto|hls|dash|mp4|webm|source|default)\s*$""")

@Composable
private fun cardTitle(card: MediaVideoCardData, single: Boolean, pageTitle: String): String {
    val own = card.options.firstNotNullOfOrNull { o -> o.video.label?.takeIf { it.isNotBlank() && !QUALITY_LIKE.matches(it) } }
    return own ?: pageTitle.takeIf { single && it.isNotBlank() && !isWebUrl(it) }
        ?: stringResource(R.string.mv_video_n, card.number.coerceAtLeast(1))
}

private fun durationOf(option: MediaCaptureOption): Double? =
    (option.video.durationSeconds ?: option.audio?.durationSeconds)?.takeIf { it > 0.0 }

private fun cardDuration(card: MediaVideoCardData): Double? = card.options.firstNotNullOfOrNull { durationOf(it) }

@Composable
private fun durationText(card: MediaVideoCardData, option: MediaCaptureOption?): String {
    if (card.options.any { it.video.isLive }) return stringResource(R.string.mv_live)
    val seconds = option?.let { durationOf(it) } ?: cardDuration(card)
    return seconds?.let { formatElapsed(it.toLong()) } ?: stringResource(R.string.mv_unknown_duration)
}

@Composable
private fun sizeText(option: MediaCaptureOption): String {
    val exact = option.video.sizeBytes?.takeIf { it > 0L }
    if (exact != null && option.audio == null) return formatFileSize(exact)
    val estimated = optionEstimatedBytes(option)?.takeIf { it > 0L } ?: return stringResource(R.string.mv_unknown_size)
    return stringResource(R.string.mv_approx, formatFileSize(estimated))
}

@Composable
private fun qualityTitle(option: MediaCaptureOption): String {
    val name = mediaQualityName(option.video) ?: stringResource(R.string.mv_unknown_quality)
    val audio = option.audio ?: return name
    val track = audioTrackName(audio)
        ?: stringResource(R.string.media_capture_audio_track_number, option.audioOrdinal.coerceAtLeast(1))
    return "$name + $track"
}

/** صورة الصفحة (poster) — بتتحمّل بس لو الفيديو واحد، وبحد أقصى 2 ميجا. */
@Composable
private fun rememberPoster(url: String?, pageUrl: String): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(null, url) {
        val source = url?.takeIf { isWebUrl(it) } ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(source)
                    .apply { if (isWebUrl(pageUrl)) header("Referer", pageUrl) }.build()
                ClintDownloadManager.httpClient.newCall(request).execute().use { response ->
                    val body = response.body
                    if (!response.isSuccessful || body.contentLength() > 2_000_000L) return@use null
                    val stream = body.source()
                    if (stream.request(2_000_001L)) return@use null
                    val bytes = stream.readByteArray()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 640) sample *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                        ?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return bitmap
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaVideoCard(
    card: MediaVideoCardData,
    single: Boolean,
    pageTitle: String,
    pageUrl: String,
    posterUrl: String?,
    state: MediaVideoState,
    bestKey: String?,
    selectionMode: Boolean,
    selectedKeys: List<String>,
    onToggleSelect: (String) -> Unit,
    onLongClick: (String) -> Unit,
    onWatch: (MediaCaptureOption) -> Unit,
    onBrowserPlay: (MediaCaptureOption) -> Unit,
    onTranslate: ((MediaCaptureOption) -> Unit)?,
    onTranslateSettings: ((MediaCaptureOption) -> Unit)?,
    onPlayTv: ((MediaCaptureOption) -> Unit)?,
    onDownload: (MediaCaptureOption) -> Unit,
    onCopyLink: (String) -> Unit,
    onInfo: (MediaCaptureOption) -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val title = cardTitle(card, single, pageTitle)
    val expanded = selectionMode || (state.expanded[card.key] ?: single)
    val qualitiesOpen = selectionMode || (state.qualitiesOpen[card.key] ?: true)
    val poster = rememberPoster(if (single) posterUrl else null, pageUrl)
    var menuKey by remember { mutableStateOf<String?>(null) }

    card.options.firstOrNull { it.key == menuKey }?.let { option ->
        MediaActionSheet(
            title = "$title — ${qualityTitle(option)}",
            sections = qualitySections(
                context, option, title, onWatch, onBrowserPlay, onTranslate, onTranslateSettings,
                onPlayTv, onDownload, onCopyLink, onInfo
            ),
            onDismiss = { menuKey = null }
        )
    }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp)).background(colors.cardBackground)
            .border(1.dp, colors.iconTint.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { state.expanded[card.key] = !expanded }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.width(92.dp).height(56.dp).clip(RoundedCornerShape(12.dp)).background(colors.background),
                contentAlignment = Alignment.Center
            ) {
                if (poster != null) Image(poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(92.dp, 56.dp))
                else Icon(Icons.Filled.VideoFile, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(
                    durationText(card, null) + INFO_SEPARATOR + stringResource(R.string.mv_quality_count, card.options.size),
                    color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = stringResource(R.string.mv_expand), tint = colors.iconTint
            )
        }
        if (!expanded) return@Column
        Row(
            Modifier.fillMaxWidth().clickable { state.qualitiesOpen[card.key] = !qualitiesOpen }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(colors.primary), contentAlignment = Alignment.Center) {
                Text("M", color = colors.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
            }
            Text(
                stringResource(R.string.mv_quality_count, card.options.size), color = colors.onSurface, fontSize = 13.sp,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
            )
            Icon(if (qualitiesOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = colors.iconTint)
        }
        if (!qualitiesOpen) return@Column
        val picked = state.picked[card.key]
        card.options.forEach { option ->
            val checked = if (selectionMode) option.key in selectedKeys else option.key == picked
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.background)
                    .border(1.dp, if (checked) colors.primary else Color.Transparent, RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClick = { if (selectionMode) onToggleSelect(option.key) else state.pick(card.key, option.key) },
                        onLongClick = { onLongClick(option.key) }
                    )
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectionMode) ClintCheckbox(checked = checked, onCheckedChange = { onToggleSelect(option.key) })
                    else Box(
                        Modifier.size(18.dp).border(2.dp, if (checked) colors.primary else colors.secondaryText, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) Box(Modifier.size(9.dp).clip(CircleShape).background(colors.primary))
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(qualityTitle(option), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            if (option.key == bestKey) Text(
                                stringResource(R.string.media_capture_best_badge), color = colors.primary, fontSize = 10.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                        Text(
                            durationText(card, option) + INFO_SEPARATOR + sizeText(option),
                            color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                if (!selectionMode) Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QualityButton(Modifier.weight(1f), Icons.Filled.PlayArrow, stringResource(R.string.mv_watch), filled = true) {
                        state.pick(card.key, option.key); onWatch(option)
                    }
                    QualityButton(Modifier.weight(1f), Icons.Filled.Download, stringResource(R.string.mv_download), filled = false) {
                        state.pick(card.key, option.key); onDownload(option)
                    }
                    IconButton(onClick = { state.pick(card.key, option.key); menuKey = option.key }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.mv_more), tint = colors.iconTint)
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityButton(modifier: Modifier, icon: ImageVector, label: String, filled: Boolean, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    val content = if (filled) colors.onPrimary else colors.iconTint
    Row(
        modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(14.dp))
            .background(if (filled) colors.primary else colors.iconTint.copy(alpha = 0.10f))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(label, color = content, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
    }
}

/** أوامر جودة واحدة. كلها على رابط الجودة نفسها، والخارجي بيظهر بس لو فيه تطبيق يقبله. */
private fun qualitySections(
    context: Context,
    option: MediaCaptureOption,
    title: String,
    onWatch: (MediaCaptureOption) -> Unit,
    onBrowserPlay: (MediaCaptureOption) -> Unit,
    onTranslate: ((MediaCaptureOption) -> Unit)?,
    onTranslateSettings: ((MediaCaptureOption) -> Unit)?,
    onPlayTv: ((MediaCaptureOption) -> Unit)?,
    onDownload: (MediaCaptureOption) -> Unit,
    onCopyLink: (String) -> Unit,
    onInfo: (MediaCaptureOption) -> Unit
): List<Pair<String, List<MediaAction>>> {
    fun s(id: Int) = context.getString(id)
    val media = option.video
    val url = media.url
    val web = isWebUrl(url)
    val manifest = isMediaCaptureManifestBased(media)
    val silent = option.audio != null   // الصوت مسار منفصل: التطبيقات الخارجية هتاخد الصورة بس
    val suffix = if (silent) s(R.string.mv_video_only) else ""

    val watch = mutableListOf(
        MediaAction(s(R.string.mv_play_joy), Icons.Filled.PlayArrow) { onWatch(option) },
        MediaAction(s(R.string.mv_play_browser), Icons.Filled.PlayCircle) { onBrowserPlay(option) }
    )
    if (web) {
        val player = externalPlayerIntent(media, title)
        val count = externalPlayerCount(context, player)
        if (count >= 1) watch += MediaAction(s(R.string.mv_play_external) + suffix, Icons.Filled.PlayCircle) { safeStart(context, player) }
        if (count >= 2) watch += MediaAction(s(R.string.mv_play_choose) + suffix, Icons.Filled.PlayCircle) {
            safeStart(context, Intent.createChooser(player, s(R.string.mv_play_choose)))
        }
    }
    if (onPlayTv != null) watch += MediaAction(s(R.string.mv_play_tv), Icons.Filled.Tv) { onPlayTv(option) }

    val translate = listOfNotNull(
        onTranslate?.let { f -> MediaAction(s(R.string.mv_tr_joy), Icons.Filled.Translate) { f(option) } },
        onTranslateSettings?.let { f -> MediaAction(s(R.string.mv_tr_settings), Icons.Filled.Settings) { f(option) } }
    )

    val download = mutableListOf(MediaAction(s(R.string.mv_dl_joy), Icons.Filled.Download) { onDownload(option) })
    if (web && !manifest && !silent) {
        if (hasExternalBrowser(context)) {
            download += MediaAction(s(R.string.mv_dl_browser), Icons.Filled.Download) { openInExternalBrowser(context, url) }
        }
        installedDownloadManagers(context, url).forEach { (name, intent) ->
            download += MediaAction(context.getString(R.string.mv_dl_manager, name), Icons.Filled.Download) { safeStart(context, intent) }
        }
    }
    if (web) download += MediaAction(s(R.string.mv_dl_share) + suffix, Icons.Filled.Share) { shareText(context, url) }

    // DASH: كل الجودات ليها نفس الرابط، فبنقول كده صراحة
    val shared = manifest && media.url == media.groupUrl && media.representationId != null
    val link = mutableListOf(
        MediaAction(if (shared) s(R.string.mv_video_url_group) else s(R.string.mv_copy_url), Icons.Filled.ContentCopy) { onCopyLink(url) }
    )
    option.audio?.let { a ->
        link += MediaAction(s(R.string.media_capture_menu_copy_audio_link), Icons.Filled.ContentCopy) { onCopyLink(a.url) }
    }
    if (web) {
        link += MediaAction(s(R.string.mv_share_url), Icons.Filled.Share) { shareText(context, url) }
        link += MediaAction(s(R.string.mv_open_url), Icons.Filled.PlayCircle) { openUrlWithChooser(context, url) }
    }
    link += MediaAction(s(R.string.mv_info), Icons.Filled.Info) { onInfo(option) }

    return listOf(
        s(R.string.mv_sec_watch) to watch,
        s(R.string.mv_sec_translate) to translate,
        s(R.string.mv_sec_download) to download,
        s(R.string.mv_sec_link) to link
    )
}

/** أوامر على مستوى الفيديو والصفحة. رابط الصفحة ≠ رابط الفيديو (الرئيسي) ≠ رابط الجودة. */
@Composable
internal fun MediaOtherOptions(
    cards: List<MediaVideoCardData>,
    pageTitle: String,
    pageUrl: String,
    state: MediaVideoState,
    onCopyLink: (String) -> Unit,
    onInfo: (MediaCaptureOption) -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    // الفيديو المختار: آخر كارت اتلمس؛ ولو فيديو واحد وجودة واحدة يبقى هو
    val card = cards.firstOrNull { it.key == state.lastCard } ?: cards.singleOrNull()
    val option = card?.let { c -> c.options.firstOrNull { it.key == state.picked[c.key] } ?: c.options.singleOrNull() ?: c.options.first() }
    val videoUrl = option?.video?.let { it.groupUrl ?: it.url }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp)).background(colors.cardBackground)
    ) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.mv_other), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = colors.iconTint)
        }
        if (!open) return@Column
        if (isWebUrl(pageUrl)) {
            OtherRow(Icons.Filled.Share, stringResource(R.string.mv_share_page)) { shareText(context, pageUrl) }
            OtherRow(Icons.Filled.ContentCopy, stringResource(R.string.mv_copy_page)) { onCopyLink(pageUrl) }
            if (hasExternalBrowser(context)) {
                OtherRow(Icons.Filled.PlayCircle, stringResource(R.string.mv_open_page)) { openInExternalBrowser(context, pageUrl) }
            }
        }
        if (card != null && option != null && videoUrl != null) {
            Text(
                stringResource(R.string.mv_selected_is, cardTitle(card, cards.size == 1, pageTitle)),
                color = colors.primary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            OtherRow(Icons.Filled.ContentCopy, stringResource(R.string.mv_copy_video)) { onCopyLink(videoUrl) }
            if (isWebUrl(videoUrl)) OtherRow(Icons.Filled.Share, stringResource(R.string.mv_share_video)) { shareText(context, videoUrl) }
            OtherRow(Icons.Filled.Info, stringResource(R.string.mv_info)) { onInfo(option) }
        } else {
            Text(stringResource(R.string.mv_pick_first), color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        OtherRow(Icons.Filled.ExpandLess, stringResource(R.string.mv_collapse_all)) {
            cards.forEach { state.expanded[it.key] = false }
        }
    }
}

@Composable
private fun OtherRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = LocalClintColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
        Text(label, color = colors.onSurface, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
    }
}

/** كل التفاصيل التقنية هنا، مش في صف الجودة. */
@Composable
internal fun MediaInfoDialog(option: MediaCaptureOption, pageTitle: String, onDismiss: () -> Unit) {
    val colors = LocalClintColors.current
    val media = option.video
    val unknown = stringResource(R.string.mv_unknown)
    val stream = when {
        media.format.equals("HLS", true) -> "HLS"
        media.format.equals("DASH", true) -> "DASH"
        else -> stringResource(R.string.mv_direct_file) + " (" + media.format + ")"
    } + if (media.isLive) " — " + stringResource(R.string.mv_live) else ""
    val rows = listOf(
        stringResource(R.string.mv_i_title) to (media.label?.takeIf { it.isNotBlank() && !QUALITY_LIKE.matches(it) } ?: pageTitle.ifBlank { unknown }),
        stringResource(R.string.mv_i_duration) to (durationOf(option)?.let { formatElapsed(it.toLong()) } ?: unknown),
        stringResource(R.string.mv_i_quality) to (mediaQualityName(media) ?: unknown),
        stringResource(R.string.mv_i_dims) to (if (media.width != null && media.height != null) "${media.width}×${media.height}" else unknown),
        stringResource(R.string.mv_i_size) to sizeText(option),
        stringResource(R.string.mv_i_mime) to (media.mimeType ?: unknown),
        stringResource(R.string.mv_i_codec) to (MediaCodecNames.videoLabel(media.codecs) ?: unknown),
        stringResource(R.string.mv_i_bitrate) to (media.bandwidthBitsPerSec?.takeIf { it > 0L }
            ?.let { String.format(Locale.US, "%.2f Mbps", it / 1_000_000.0) } ?: unknown),
        stringResource(R.string.mv_i_fps) to (media.frameRate?.let { String.format(Locale.US, "%.2f", it) } ?: unknown),
        stringResource(R.string.mv_i_stream) to stream,
        stringResource(R.string.mv_i_url) to stringResource(
            if (media.url == media.groupUrl && media.representationId != null) R.string.mv_url_shared else R.string.mv_url_exact
        )
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.popupBackground,
        title = { Text(stringResource(R.string.mv_info), color = colors.popupText, fontSize = 16.sp) },
        text = {
            Column(Modifier.joyEnter().verticalScroll(rememberScrollState())) {
                rows.forEach { (name, value) ->
                    Text(name, color = colors.secondaryText, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                    Text(value, color = colors.popupText, fontSize = 13.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.mv_close), color = colors.primary) } }
    )
}
