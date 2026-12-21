package com.devson.nvplayerlite.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.devson.nvplayerlite.model.DefaultScreen
import com.devson.nvplayerlite.model.LayoutMode
import com.devson.nvplayerlite.model.SortDirection
import com.devson.nvplayerlite.model.SortField
import com.devson.nvplayerlite.model.ViewMode
import com.devson.nvplayerlite.model.ViewSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.viewDataStore: DataStore<Preferences> by preferencesDataStore(name = "view_settings")

/** (Joyboy v2132) إعدادات العرض — كانت ناقصة من الموديول (DataStore بسيط، نفس القيم الافتراضية في ViewSettings). */
class ViewSettingsRepository(private val context: Context) {
    private object K {
        val viewMode = stringPreferencesKey("view_mode"); val layoutMode = stringPreferencesKey("layout_mode")
        val gridColumns = intPreferencesKey("grid_columns"); val sortField = stringPreferencesKey("sort_field")
        val sortDirection = stringPreferencesKey("sort_direction")
        val showThumbnail = booleanPreferencesKey("show_thumbnail"); val showLength = booleanPreferencesKey("show_length")
        val showFileExtension = booleanPreferencesKey("show_file_extension"); val showPlayedTime = booleanPreferencesKey("show_played_time")
        val showResolution = booleanPreferencesKey("show_resolution"); val showFrameRate = booleanPreferencesKey("show_frame_rate")
        val showPath = booleanPreferencesKey("show_path"); val showSize = booleanPreferencesKey("show_size"); val showDate = booleanPreferencesKey("show_date")
        val displayLengthOverThumbnail = booleanPreferencesKey("display_length_over_thumbnail")
        val showHiddenFiles = booleanPreferencesKey("show_hidden_files"); val recognizeNoMedia = booleanPreferencesKey("recognize_no_media")
        val showFloatingButton = booleanPreferencesKey("show_floating_button"); val selectByThumbnail = booleanPreferencesKey("select_by_thumbnail")
        val enableFabPreview = booleanPreferencesKey("enable_fab_preview"); val scanFoldersList = stringSetPreferencesKey("scan_folders_list")
        val showHistoryCard = booleanPreferencesKey("show_history_card"); val showVideoCard = booleanPreferencesKey("show_video_card")
        val showStorageTracker = booleanPreferencesKey("show_storage_tracker"); val defaultScreen = stringPreferencesKey("default_screen")
        val autoScrollToLastPlayed = booleanPreferencesKey("auto_scroll_to_last_played")
    }

    private inline fun <reified E : Enum<E>> Preferences.enumOr(k: Preferences.Key<String>, d: E): E =
        try { this[k]?.let { enumValueOf<E>(it) } ?: d } catch (_: Throwable) { d }

    val viewSettingsFlow: Flow<ViewSettings> = context.viewDataStore.data.map { p ->
        val d = ViewSettings()
        ViewSettings(
            viewMode = p.enumOr(K.viewMode, d.viewMode), layoutMode = p.enumOr(K.layoutMode, d.layoutMode),
            gridColumns = p[K.gridColumns] ?: d.gridColumns, sortField = p.enumOr(K.sortField, d.sortField),
            sortDirection = p.enumOr(K.sortDirection, d.sortDirection),
            showThumbnail = p[K.showThumbnail] ?: d.showThumbnail, showLength = p[K.showLength] ?: d.showLength,
            showFileExtension = p[K.showFileExtension] ?: d.showFileExtension, showPlayedTime = p[K.showPlayedTime] ?: d.showPlayedTime,
            showResolution = p[K.showResolution] ?: d.showResolution, showFrameRate = p[K.showFrameRate] ?: d.showFrameRate,
            showPath = p[K.showPath] ?: d.showPath, showSize = p[K.showSize] ?: d.showSize, showDate = p[K.showDate] ?: d.showDate,
            displayLengthOverThumbnail = p[K.displayLengthOverThumbnail] ?: d.displayLengthOverThumbnail,
            showHiddenFiles = p[K.showHiddenFiles] ?: d.showHiddenFiles, recognizeNoMedia = p[K.recognizeNoMedia] ?: d.recognizeNoMedia,
            showFloatingButton = p[K.showFloatingButton] ?: d.showFloatingButton, selectByThumbnail = p[K.selectByThumbnail] ?: d.selectByThumbnail,
            enableFabPreview = p[K.enableFabPreview] ?: d.enableFabPreview, scanFoldersList = p[K.scanFoldersList] ?: d.scanFoldersList,
            showHistoryCard = p[K.showHistoryCard] ?: d.showHistoryCard, showVideoCard = p[K.showVideoCard] ?: d.showVideoCard,
            showStorageTracker = p[K.showStorageTracker] ?: d.showStorageTracker, defaultScreen = p.enumOr(K.defaultScreen, d.defaultScreen),
            autoScrollToLastPlayed = p[K.autoScrollToLastPlayed] ?: d.autoScrollToLastPlayed
        )
    }

    private suspend fun <T> put(k: Preferences.Key<T>, v: T) { context.viewDataStore.edit { it[k] = v } }

    suspend fun updateViewMode(v: ViewMode) = put(K.viewMode, v.name)
    suspend fun updateLayoutMode(v: LayoutMode) = put(K.layoutMode, v.name)
    suspend fun updateGridColumns(v: Int) = put(K.gridColumns, v)
    suspend fun updateSortField(v: SortField) = put(K.sortField, v.name)
    suspend fun updateSortDirection(v: SortDirection) = put(K.sortDirection, v.name)
    suspend fun updateRecognizeNoMedia(v: Boolean) = put(K.recognizeNoMedia, v)
    suspend fun updateShowHiddenFiles(v: Boolean) = put(K.showHiddenFiles, v)
    suspend fun updateShowFloatingButton(v: Boolean) = put(K.showFloatingButton, v)
    suspend fun updateSelectByThumbnail(v: Boolean) = put(K.selectByThumbnail, v)
    suspend fun updateEnableFabPreview(v: Boolean) = put(K.enableFabPreview, v)
    suspend fun updateScanFoldersList(v: Set<String>) = put(K.scanFoldersList, v)
    suspend fun updateShowHistoryCard(v: Boolean) = put(K.showHistoryCard, v)
    suspend fun updateShowVideoCard(v: Boolean) = put(K.showVideoCard, v)
    suspend fun updateShowStorageTracker(v: Boolean) = put(K.showStorageTracker, v)
    suspend fun updateDefaultScreen(v: DefaultScreen) = put(K.defaultScreen, v.name)
    suspend fun updateAutoScrollToLastPlayed(v: Boolean) = put(K.autoScrollToLastPlayed, v)
}
