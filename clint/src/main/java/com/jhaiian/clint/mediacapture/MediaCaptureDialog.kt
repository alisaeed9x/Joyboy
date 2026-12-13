package com.jhaiian.clint.mediacapture

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDialogStatusBarEffect
import com.jhaiian.clint.ui.ClintSheetWindowInsets
import com.jhaiian.clint.ui.rememberClintSheetState
import com.jhaiian.clint.ui.rememberSheetFlingConnection
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.profiles.WebProfiles
import com.jhaiian.clint.util.formatFileSize
import com.jhaiian.clint.util.get
import com.jhaiian.clint.util.set

internal const val INFO_SEPARATOR = "  •  "

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaCaptureDialog(
    tabId: String,
    onDismiss: () -> Unit,
    onCopyLink: (String) -> Unit,
    onPreviewMediaStarted: () -> Unit,
    onDownload: (DetectedMedia, DetectedMedia?, List<DetectedMedia>, Long?, String?) -> Unit,
    onDownloadSelected: (List<MediaCaptureEntry>, List<DetectedMedia>) -> Unit,
    isYouTube: Boolean = false,
    onGetYtdlnis: () -> Unit = {},
    onPlayWithLucky: ((DetectedMedia, DetectedMedia?) -> Unit)? = null,
    onPlayInBrowser: ((MediaCaptureOption) -> Unit)? = null
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val detectedItems by MediaCaptureStore.observe(tabId).collectAsState()
    val hiddenItems by MediaCaptureStore.observeHidden(tabId).collectAsState()   // (v1898) اللي الفلتر خفاه
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var convertTsToMp4 by remember { mutableStateOf(prefs[MediaCapturePrefs.CONVERT_TS_TO_MP4]) }
    var sizeFilter by remember { mutableStateOf(readMediaCaptureSizeFilter(prefs)) }
    var settingsOpen by remember { mutableStateOf(false) }

    var previewMedia by remember { mutableStateOf<DetectedMedia?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<String?>(null) }   // (v1919) null = لسه ما اخترتش «تشغيل/تنزيل» · "play" · "dl"
    val selected = remember { mutableStateListOf<String>() }

    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val maxSheetHeight = if (isPortrait) {
        (configuration.screenHeightDp.dp * 0.8f).coerceAtLeast(360.dp)
    } else {
        (configuration.screenHeightDp.dp * 0.8f).coerceAtLeast(280.dp)
    }
    val sheetState = rememberClintSheetState()

    val sortMode = MediaCaptureSortState.mode
    val minBytes = remember(sizeFilter) { mediaCaptureMinBytes(sizeFilter, prefs) }
    val allVideoOptions = remember(detectedItems, sortMode) {
        val video = sortMediaCapture(detectedItems.filter { it.kind == MediaKind.VIDEO }, sortMode)
        val options = buildVideoOptions(video, detectedItems)
        if (sortMode == MediaCaptureSort.SIZE) options.sortedByDescending { optionEstimatedBytes(it) ?: -1L } else options
    }
    val allAudio = remember(detectedItems, sortMode) {
        sortMediaCapture(detectedItems.filter { it.kind == MediaKind.AUDIO }, sortMode)
    }
    val subtitles = remember(detectedItems, sortMode) {
        sortMediaCapture(detectedItems.filter { it.kind == MediaKind.SUBTITLE }, sortMode)
    }
    val videoOptions = remember(allVideoOptions, minBytes) { allVideoOptions.filter { optionPassesMinSize(it, minBytes) } }
    val audio = remember(allAudio, minBytes) { allAudio.filter { mediaPassesMinSize(it, minBytes) } }
    val totalRows = allVideoOptions.size + allAudio.size + subtitles.size
    val visibleRows = videoOptions.size + audio.size + subtitles.size
    val hiddenRows = totalRows - visibleRows
    val bestKey = remember(videoOptions) {
        val bestVideo = sortMediaCapture(videoOptions.map { it.video }.distinctBy { it.id }, MediaCaptureSort.QUALITY).firstOrNull()
        videoOptions.firstOrNull { it.video.id == bestVideo?.id }?.key
    }
    val entries = remember(videoOptions, audio, subtitles) {
        buildMap<String, MediaCaptureEntry> {
            videoOptions.forEach { put(it.key, mediaCaptureEntry(it.video, it.audio)) }
            audio.forEach { put(it.id, mediaCaptureEntry(it)) }
            subtitles.forEach { put(it.id, mediaCaptureEntry(it)) }
        }
    }
    LaunchedEffect(entries) { selected.removeAll { it !in entries } }
    val selectedEntries = entries.filterKeys { it in selected }.values.toList()
    val toggle: (String) -> Unit = { key -> if (!selected.remove(key)) selected.add(key) }
    val longPress: (String) -> Unit = { key ->
        selectionMode = true
        if (key !in selected) selected.add(key)
    }
    val updateFilter: (MediaCaptureSizeFilter) -> Unit = { updated ->
        sizeFilter = updated
        writeMediaCaptureSizeFilter(prefs, updated)
    }

    val selectedBytes = selectedEntries.sumOf { mediaCaptureEntryBytes(it) ?: 0L }
    val statusText = when {
        isYouTube -> null
        selectionMode -> {
            val base = stringResource(R.string.media_capture_selected_count, selectedEntries.size)
            if (selectedBytes > 0L) {
                base + INFO_SEPARATOR + stringResource(R.string.media_capture_estimated_size, formatFileSize(selectedBytes))
            } else {
                base
            }
        }
        detectedItems.isEmpty() -> stringResource(R.string.media_capture_scanning)
        hiddenRows > 0 -> stringResource(R.string.media_capture_showing_count, visibleRows, totalRows)
        else -> stringResource(R.string.media_capture_count_label, detectedItems.size)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { ClintSheetWindowInsets },
        containerColor = colors.popupBackground,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.divider) }
    ) {
        ClintDialogStatusBarEffect()
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .nestedScroll(rememberSheetFlingConnection(sheetState, consumeFling = false))
                .navigationBarsPadding()
                .imePadding()
        ) {
            MediaCaptureHeader(
                count = if (isYouTube) 0 else detectedItems.size,
                statusText = statusText,
                sortMode = sortMode,
                onSortSelected = { MediaCaptureSortState.mode = it },
                onDismiss = onDismiss,
                showActions = !isYouTube,
                selectionMode = selectionMode,
                onToggleSelection = {
                    selectionMode = !selectionMode
                    selected.clear()
                },
                settingsOpen = settingsOpen,
                filterActive = sizeFilter.enabled,
                onToggleSettings = { settingsOpen = !settingsOpen }
            )
            HorizontalDivider(color = colors.popupStroke)
            if (!isYouTube) {
                AnimatedVisibility(visible = settingsOpen) {
                    Column {
                        MediaCaptureSettingsPanel(
                            convertTsToMp4 = convertTsToMp4,
                            onConvertTsChange = { checked ->
                                convertTsToMp4 = checked
                                prefs[MediaCapturePrefs.CONVERT_TS_TO_MP4] = checked
                            },
                            filter = sizeFilter,
                            onFilterChange = updateFilter,
                            modifier = Modifier
                                .heightIn(max = maxSheetHeight * 0.6f)
                                .verticalScroll(rememberScrollState())
                        )
                        HorizontalDivider(color = colors.popupStroke)
                    }
                }
                if (sizeFilter.enabled && hiddenRows > 0) {
                    MediaCaptureFilterBanner(sizeFilter) { updateFilter(sizeFilter.copy(enabled = false)) }
                }
            }
            if (isYouTube) {
                MediaCaptureYouTubeState(Modifier.weight(1f, fill = false), onGetYtdlnis)
            } else if (detectedItems.isEmpty()) {
                if (hiddenItems.isNotEmpty()) {
                    MediaCaptureHiddenNotice(hiddenItems.size) { MediaCaptureStore.revealHidden(tabId) }
                } else {
                    MediaCaptureEmptyState()
                }
            } else if (visibleRows == 0) {
                MediaCaptureAllHiddenState(
                    Modifier.weight(1f, fill = false),
                    sizeFilter
                ) { updateFilter(sizeFilter.copy(enabled = false)) }
            } else {
                val showChooser = action == null && !selectionMode && videoOptions.isNotEmpty()
                val playJoy: (MediaCaptureOption) -> Unit = { o ->
                    onPreviewMediaStarted()
                    VideoPreviewActivity.startDirect(
                        context = context,
                        url = o.video.url,
                        title = o.video.label.orEmpty(),
                        userAgent = mediaCaptureHeader(o.video, "User-Agent"),
                        referer = mediaCaptureHeader(o.video, "Referer").ifBlank { o.video.pageUrl },
                        cookies = mediaCaptureCookies(o.video),
                        pageUrl = o.video.pageUrl,
                        audioUrl = o.audio?.url.orEmpty(),
                        hls = o.video.format.equals("HLS", true) || o.video.url.contains(".m3u8", true),
                        extraHeaders = o.video.requestHeaders
                    )
                }
                val playExt: (MediaCaptureOption) -> Unit = { o -> openInExternalPlayer(context, o) }   // (v1922) تشغيل في مشغّل خارجي (جوجل/MX/VLC)
                val download1: (MediaCaptureOption) -> Unit = { o -> onDownload(o.video, o.audio, detectedItems, optionEstimatedBytes(o), null) }
                if (showChooser) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { if (videoOptions.size == 1) playJoy(videoOptions[0]) else action = "play" }, modifier = Modifier.fillMaxWidth()) { Text("▶  تشغيل في Joyboy", fontSize = 16.sp) }
                        Button(onClick = { if (videoOptions.size == 1) download1(videoOptions[0]) else action = "dl" }, modifier = Modifier.fillMaxWidth()) { Text("⬇  تنزيل", fontSize = 16.sp) }
                        Button(onClick = { if (videoOptions.size == 1) playExt(videoOptions[0]) else action = "ext" }, modifier = Modifier.fillMaxWidth()) { Text("📺  تشغيل في مشغّل خارجي", fontSize = 16.sp) }
                        if (onPlayInBrowser != null) Button(onClick = { if (videoOptions.size == 1) onPlayInBrowser(videoOptions[0]) else action = "browser" }, modifier = Modifier.fillMaxWidth()) { Text("🌐  تشغيل في مشغّل المتصفح", fontSize = 16.sp) }
                    }
                } else if (action != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (action == "play") "اختار الجودة اللي تشغّلها" else if (action == "ext") "اختار الجودة اللي تفتحها في المشغّل الخارجي" else if (action == "browser") "اختار الجودة اللي تشغّلها في مشغّل المتصفح" else "اختار الجودة اللي تنزّلها", fontSize = 14.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { action = null }) { Text("رجوع") }
                    }
                }
                if (!showChooser) LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).padding(bottom = 8.dp)) {
                    if (videoOptions.isNotEmpty()) {
                        item(key = "header_video") { MediaCaptureSectionHeader(stringResource(R.string.media_capture_section_video)) }
                        items(videoOptions, key = { it.key }) { option ->
                            val media = option.video
                            val translatedTitle = mediaCaptureTitle(media)   // (v1892) لازم يتحسب برّه اللامبدا — mediaCaptureTitle @Composable
                            MediaCaptureRow(
                                media,
                                onCopyLink,
                                audio = option.audio,
                                audioOrdinal = option.audioOrdinal,
                                isBest = option.key == bestKey,
                                selectionMode = selectionMode,
                                selected = option.key in selected,
                                onToggleSelect = { toggle(option.key) },
                                onLongClick = { longPress(option.key) },
                                onPreview = { onPreviewMediaStarted(); VideoPreviewActivity.start(context, tabId, media.id, option.audio?.id) },
                                onSendToTv = MediaCaptureHandoff.tv?.let {
                                    {
                                        it.send(
                                            context = context,
                                            url = media.url,
                                            title = translatedTitle,
                                            userAgent = mediaCaptureHeader(media, "User-Agent"),
                                            referer = mediaCaptureHeader(media, "Referer").ifBlank { media.pageUrl },
                                            cookies = mediaCaptureCookies(media)
                                        )
                                    }
                                },
                                onPlayTranslated = {
                                    onPreviewMediaStarted()
                                    VideoPreviewActivity.startDirect(
                                        context = context,
                                        url = media.url,
                                        title = translatedTitle,
                                        userAgent = mediaCaptureHeader(media, "User-Agent"),
                                        referer = mediaCaptureHeader(media, "Referer").ifBlank { media.pageUrl },
                                        cookies = mediaCaptureCookies(media),
                                        autoTranslate = true,
                                        pageUrl = media.pageUrl,
                                        hls = media.format.equals("HLS", true) || media.url.contains(".m3u8", true),
                                        extraHeaders = media.requestHeaders
                                    )
                                },
                                onPlayWithLucky = onPlayWithLucky?.let { play -> { play(media, option.audio) } },
                                onRemove = {
                                    selected.remove(option.key)
                                    MediaCaptureStore.removeAll(
                                        tabId,
                                        listOfNotNull(media.id, option.audio?.id)
                                    )
                                }
                            ) { estimatedBytes, containerExt -> if (action == "play") playJoy(option) else if (action == "ext") playExt(option) else if (action == "browser") onPlayInBrowser?.invoke(option) else onDownload(media, option.audio, detectedItems, estimatedBytes, containerExt) }
                        }
                    }
                    if (audio.isNotEmpty()) {
                        item(key = "header_audio") { MediaCaptureSectionHeader(stringResource(R.string.media_capture_section_audio)) }
                        items(audio, key = { it.id }) { media ->
                            MediaCaptureRow(
                                media,
                                onCopyLink,
                                selectionMode = selectionMode,
                                selected = media.id in selected,
                                onToggleSelect = { toggle(media.id) },
                                onLongClick = { longPress(media.id) },
                                onPreview = { onPreviewMediaStarted(); previewMedia = media },
                                onRemove = {
                                    selected.remove(media.id)
                                    MediaCaptureStore.remove(tabId, media.id)
                                }
                            ) { estimatedBytes, containerExt -> onDownload(media, null, detectedItems, estimatedBytes, containerExt) }
                        }
                    }
                    if (subtitles.isNotEmpty()) {
                        item(key = "header_subtitles") { MediaCaptureSectionHeader(stringResource(R.string.media_capture_section_subtitles)) }
                        items(subtitles, key = { it.id }) { media ->
                            MediaCaptureRow(
                                media,
                                onCopyLink,
                                selectionMode = selectionMode,
                                selected = media.id in selected,
                                onToggleSelect = { toggle(media.id) },
                                onLongClick = { longPress(media.id) },
                                onPreview = { previewMedia = media },
                                onRemove = {
                                    selected.remove(media.id)
                                    MediaCaptureStore.remove(tabId, media.id)
                                }
                            ) { estimatedBytes, containerExt -> onDownload(media, null, detectedItems, estimatedBytes, containerExt) }
                        }
                    }
                }
                if (selectionMode) {
                    val allSelected = selectedEntries.size == entries.size
                    HorizontalDivider(color = colors.popupStroke)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                selected.clear()
                                if (!allSelected) selected.addAll(entries.keys)
                            },
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                stringResource(if (allSelected) R.string.media_capture_deselect_all else R.string.media_capture_select_all),
                                color = colors.primary,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { onDownloadSelected(selectedEntries, detectedItems) },
                            enabled = selectedEntries.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary,
                                disabledContainerColor = colors.primary.copy(alpha = 0.3f),
                                disabledContentColor = colors.onPrimary.copy(alpha = 0.6f)
                            ),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                stringResource(R.string.media_capture_download_selected, selectedEntries.size),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    previewMedia?.let { target ->
        when (target.kind) {
            MediaKind.AUDIO -> AudioPreviewDialog(
                media = target,
                onDismiss = { previewMedia = null }
            )
            else -> SubtitlePreviewDialog(
                media = target,
                onDismiss = { previewMedia = null }
            )
        }
    }
}

/** (v1892) هيدر محفوظ مع اللقطة (UA / Referer) — نفس اللي بيتستخدم في التحميل. */
internal fun mediaCaptureHeader(media: DetectedMedia, name: String): String =
    media.requestHeaders.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value.orEmpty()

/** (v1892) كوكيز اللقطة عشان الروابط المحمية تفتح في مشغّل Joyboy. */
internal fun mediaCaptureCookies(media: DetectedMedia): String =
    runCatching { WebProfiles.cookieForHeaders(media.requestHeaders, media.url) }.getOrDefault("")

/** (v1922) يفتح اللقطة في أي مشغّل خارجي (جوجل/MX/VLC) ومعاها الـUser-Agent والـReferer والكوكيز كـheaders (MX وVLC بيقروها) */
internal fun openInExternalPlayer(context: android.content.Context, o: MediaCaptureOption) {
    try {
        val url = o.video.url
        val ua = mediaCaptureHeader(o.video, "User-Agent")
        val ref = mediaCaptureHeader(o.video, "Referer").ifBlank { o.video.pageUrl.orEmpty() }
        val ck = mediaCaptureCookies(o.video)
        val hdr = ArrayList<String>()
        if (ua.isNotBlank()) { hdr.add("User-Agent"); hdr.add(ua) }
        if (ref.isNotBlank()) { hdr.add("Referer"); hdr.add(ref) }
        if (ck.isNotBlank()) { hdr.add("Cookie"); hdr.add(ck) }
        val mime = if (url.contains(".m3u8", true)) "application/x-mpegURL" else "video/*"
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(android.net.Uri.parse(url), mime)
            putExtra("title", o.video.label.orEmpty())
            if (hdr.isNotEmpty()) putExtra("headers", hdr.toTypedArray())
            putExtra("secure_uri", true)
            if (context !is android.app.Activity) addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ch = android.content.Intent.createChooser(i, "افتح بـ…")
        if (context !is android.app.Activity) ch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(ch)
    } catch (e: Throwable) {
        android.widget.Toast.makeText(context, "ما لقيتش مشغّل خارجي يفتح اللينك ده", android.widget.Toast.LENGTH_LONG).show()
    }
}

/** (v1929) صفحة صغيرة فيها <video> عادي: بتشغّل اللقطة في مشغّل الفيديو بتاع المتصفح نفسه (WebView) — مش مشغّل Joyboy ولا الخارجي. الصوت المنفصل (لو فيه) بيتزامن مع الفيديو. */
internal fun browserPlayerHtml(o: MediaCaptureOption): String {
    fun js(s: String) = org.json.JSONObject.quote(s).replace("</", "<\\/")
    val v = js(o.video.url)
    val a = o.audio?.let { js(it.url) } ?: "null"
    val title = android.text.TextUtils.htmlEncode(o.video.label.orEmpty())
    return """<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>$title</title>
<style>html,body{margin:0;height:100%;background:#000;color:#ddd;font-family:sans-serif}video{width:100%;height:100%;background:#000}#e{position:fixed;left:8px;right:8px;bottom:70px;text-align:center;font-size:14px;display:none;background:#000a;padding:8px;border-radius:8px}</style></head>
<body><video id="v" controls autoplay playsinline></video><div id="e"></div>
<script>
var V=$v,A=$a,v=document.getElementById('v'),e=document.getElementById('e');
v.addEventListener('error',function(){e.style.display='block';e.textContent='الفيديو ده مش بيشتغل في مشغّل المتصفح — جرّب مشغّل Joyboy أو الخارجي';});
if(A){var a=new Audio(A);a.preload='auto';v.muted=true;
v.addEventListener('play',function(){a.currentTime=v.currentTime;a.play().catch(function(){});});
v.addEventListener('pause',function(){a.pause();});
v.addEventListener('seeked',function(){a.currentTime=v.currentTime;});
v.addEventListener('waiting',function(){a.pause();});
v.addEventListener('playing',function(){a.currentTime=v.currentTime;a.play().catch(function(){});});
v.addEventListener('ratechange',function(){a.playbackRate=v.playbackRate;});}
v.src=V;v.play().catch(function(){});
</script></body></html>"""
}
