package com.jhaiian.clint.mediacapture

import com.jhaiian.clint.ui.findActivity
import com.jhaiian.clint.app.JoyHost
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
import com.jhaiian.clint.ui.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.jhaiian.clint.ui.joyEnter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.jhaiian.clint.ui.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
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
    onPlayJoy: ((DetectedMedia, DetectedMedia?, Boolean) -> Unit)? = null,
    onPlayTv: ((DetectedMedia, DetectedMedia?) -> Unit)? = null,   // (v1969) اعرضه على التلفزيون
    pageUrl: String = "",
    pageTitle: String = "",
    posterUrl: String? = null
) {
    val baseColors = LocalClintColors.current
    val colors = remember(baseColors) { mediaSheetColors(baseColors) }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val videoState = remember { MediaVideoState() }
    var infoOption by remember { mutableStateOf<MediaCaptureOption?>(null) }
    val rawDetectedItems by MediaCaptureStore.observe(tabId).collectAsState()
    val detectedItems = remember(rawDetectedItems) { mergeSameVideoGroups(rawDetectedItems) }
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var convertTsToMp4 by remember { mutableStateOf(prefs[MediaCapturePrefs.CONVERT_TS_TO_MP4]) }
    var sizeFilter by remember { mutableStateOf(readMediaCaptureSizeFilter(prefs)) }
    var settingsOpen by remember { mutableStateOf(false) }

    var previewMedia by remember { mutableStateOf<DetectedMedia?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }

    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val maxSheetHeight = if (isPortrait) {
        (configuration.screenHeightDp.dp * 0.8f).coerceAtLeast(360.dp)
    } else {
        (configuration.screenHeightDp.dp * 0.8f).coerceAtLeast(280.dp)
    }
    val sheetState = rememberClintSheetState()

    val sortMode = MediaCaptureSortState.mode
    // (v2111) أول 8 ثواني من فتح الشاشة = لسه بندوّر (الفيديو الكبير بيتلقط متأخر عن الإعلانات الصغيرة): لودنج، وبعدها بس «مفيش وسائط»
    var scanElapsed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(8000L); scanElapsed = true }
    val minBytes = remember(sizeFilter) { mediaCaptureMinBytes(sizeFilter, prefs) }
    val allVideoOptions = remember(detectedItems, sortMode) {
        val video = sortMediaCapture(dropShortAds(detectedItems).filter { it.kind == MediaKind.VIDEO }, sortMode)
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
    // (v2084) العدّ بالفيديوهات الفعلية (كارت لكل فيديو) مش بعدد الجودات
    val totalRows = allVideoOptions.map { mediaVideoKey(it.video) }.distinct().size + allAudio.size + subtitles.size
    val visibleRows = videoOptions.map { mediaVideoKey(it.video) }.distinct().size + audio.size + subtitles.size
    fun siblingsOf(o: MediaCaptureOption) = videoOptions.filter { mediaVideoKey(it.video) == mediaVideoKey(o.video) }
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
        hiddenRows > 0 -> stringResource(R.string.media_capture_visible_hidden, visibleRows, hiddenRows)
        else -> stringResource(R.string.media_capture_count_label, totalRows)
    }

    CompositionLocalProvider(LocalClintColors provides colors) {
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
            if (!isYouTube && !scanElapsed) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.divider)
            }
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
                                .joyEnter().verticalScroll(rememberScrollState())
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
                if (!scanElapsed) MediaCaptureScanningState() else MediaCaptureEmptyState()
            } else if (visibleRows == 0) {
                MediaCaptureAllHiddenState(
                    Modifier.weight(1f, fill = false),
                    sizeFilter
                ) { updateFilter(sizeFilter.copy(enabled = false)) }
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).padding(bottom = 8.dp)) {
                    val cards0 = buildVideoCards(videoOptions, detectedItems)
                    // (v2111) الترتيب الافتراضي: الفيديو الكبير الأول (مش اللي اتلقط أول) — باقي أنواع الترتيب زي ما هي
                    val cards = if (sortMode == MediaCaptureSort.QUALITY) {
                        cards0.sortedWith(compareByDescending<MediaVideoCardData> { cardWeight(it) }.thenByDescending { cardSortDuration(it) })
                    } else cards0
                    if (cards.isNotEmpty()) {
                        items(cards, key = { "card_" + it.key }) { card ->
                            MediaVideoCard(
                                card = card,
                                single = cards.size == 1,
                                pageTitle = pageTitle,
                                pageUrl = pageUrl,
                                posterUrl = posterUrl,
                                state = videoState,
                                bestKey = bestKey,
                                selectionMode = selectionMode,
                                selectedKeys = selected,
                                onToggleSelect = toggle,
                                onLongClick = longPress,
                                onWatch = { option ->
                                    onPreviewMediaStarted()
                                    if (onPlayJoy != null) { MediaPlayAlts.pending = siblingsOf(option); onPlayJoy(option.video, option.audio, false) }
                                    else VideoPreviewActivity.start(context, tabId, option.video.id, option.audio?.id)
                                },
                                onBrowserPlay = { option ->
                                    onPreviewMediaStarted()
                                    VideoPreviewActivity.start(context, tabId, option.video.id, option.audio?.id)
                                },
                                onTranslate = onPlayJoy?.let { play -> { option: MediaCaptureOption ->
                                    onPreviewMediaStarted(); MediaPlayAlts.pending = siblingsOf(option); play(option.video, option.audio, true)
                                } },
                                onTranslateSettings = onPlayJoy?.let { play -> { option: MediaCaptureOption ->
                                    context.findActivity()?.let { a ->
                                        JoyHost.trSettings?.invoke(a) { onPreviewMediaStarted(); MediaPlayAlts.pending = siblingsOf(option); play(option.video, option.audio, true) }
                                    }
                                    Unit
                                } },
                                onPlayTv = onPlayTv?.let { play -> { option: MediaCaptureOption ->
                                    onPreviewMediaStarted(); play(option.video, option.audio)
                                } },
                                onDownload = { option ->
                                    onDownload(option.video, option.audio, detectedItems, optionEstimatedBytes(option), option.video.estimate?.containerExtension)
                                },
                                onCopyLink = onCopyLink,
                                onInfo = { infoOption = it }
                            )
                        }
                        item(key = "other_options") {
                            MediaOtherOptions(
                                cards = cards,
                                pageTitle = pageTitle,
                                pageUrl = pageUrl,
                                state = videoState,
                                onCopyLink = onCopyLink,
                                onInfo = { infoOption = it }
                            )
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
                                onPreview = { onPreviewMediaStarted(); previewMedia = media }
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
                                onPreview = { previewMedia = media }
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
    infoOption?.let { MediaInfoDialog(it, pageTitle) { infoOption = null } }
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
}
