package com.nosved.nosvedmedia.media3

import android.content.Context
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory

/** (Joyboy) بديل NosvedMedia: نفس الأسماء والتواقيع اللي Lite بيستخدمها، من غير FFmpeg. */
enum class DecoderPreference(val displayName: String) {
    AUTO("Auto"), PLATFORM_ONLY("Hardware"), PLATFORM_PREFERRED("Hardware+"), SOFTWARE_PREFERRED("Software+"), SOFTWARE_ONLY("Software");
    companion object {
        fun fromString(s: String): DecoderPreference? = entries.firstOrNull { it.name.equals(s, true) }
    }
}

data class DecoderPreferences(
    val video: DecoderPreference = DecoderPreference.AUTO,
    val audio: DecoderPreference = DecoderPreference.AUTO,
    val allowFallback: Boolean = true
) {
    companion object { val DEFAULT = DecoderPreferences() }
}

enum class DecoderState { IDLE, REQUESTED, CANDIDATE_SELECTED, INITIALIZING, INITIALIZED, FIRST_FRAME_DECODED, PLAYING, FALLBACK_PENDING, FAILED, RELEASED }

enum class TrackType { VIDEO, AUDIO }

enum class DecodingCategory {
    UNSUPPORTED_FORMAT, UNSUPPORTED_PROFILE, DECODER_INITIALIZATION_FAILED, DECODING_FAILED,
    INVALID_CODEC_CONFIGURATION, SURFACE_RENDERING_FAILED, AUDIO_OUTPUT_FAILED, MEMORY_ALLOCATION_FAILED, SOURCE_ERROR
}

data class StructuredPlaybackError(
    val category: DecodingCategory,
    val trackType: TrackType,
    val errorMessage: String = "",
    val decoderEngine: String? = null
)

data class TrackDecoderStatus(
    val trackType: TrackType,
    val state: DecoderState,
    val actualDecoderEngine: String? = null,
    val fallbackReason: String? = null,
    val isActivelyDecoding: Boolean = false
)

data class DecodingPerformanceMetrics(
    val currentFps: Double = 0.0,
    val averageDecodeTimeMs: Double = 0.0,
    val totalFramesDropped: Long = 0L
)

data class FallbackEvent(
    val trackType: TrackType,
    val failedEngine: String,
    val targetEngine: String,
    val reason: String,
    val category: DecodingCategory
) {
    val description: String get() = "$trackType: $failedEngine → $targetEngine ($reason)"
}

data class PlaybackStateSnapshot(
    val positionMs: Long,
    val playWhenReady: Boolean,
    val speed: Float,
    val pitch: Float,
    val repeatMode: Int,
    val shuffleModeEnabled: Boolean,
    val selectedAudioTrackIndex: Int,
    val selectedSubtitleTrackIndex: Int
)

interface DecoderSelectionListener {
    fun onDecoderSelected(rendererName: String, isSoftware: Boolean, format: Format)
    fun onDecoderActivated(trackType: TrackType, rendererName: String, decoderEngine: String, format: Format)
    fun onDecoderReleased(trackType: TrackType, rendererName: String)
}

interface PlaybackDiagnosticsListener {
    fun onDecoderStateChanged(status: TrackDecoderStatus)
    fun onFirstFrameRendered(trackType: TrackType, decoderEngine: String, ptsUs: Long)
    fun onPerformanceMetricsUpdated(metrics: DecodingPerformanceMetrics)
    fun onStructuredError(error: StructuredPlaybackError)
}

/** مفيش فك برمجي بديل في النسخة دي، فمفيش تحويل تلقائي بين المحركات */
class DecoderRecoveryManager {
    private val history = ArrayList<String>()
    fun canRecover(trackType: TrackType, failedEngine: String): Boolean = false
    fun resolveFallbackPreferences(trackType: TrackType, failedEngine: String, currentPreferences: DecoderPreferences): DecoderPreferences? = null
    fun recordFallback(event: FallbackEvent) { history.add(event.description) }
    fun getFallbackHistoryDescriptions(): List<String> = history.toList()
    fun reset() { history.clear() }
}

@UnstableApi
open class FFmpegRenderersFactory(context: Context, preferences: DecoderPreferences = DecoderPreferences.DEFAULT) : DefaultRenderersFactory(context) {
    fun setDecoderPreferences(preferences: DecoderPreferences) {}
    fun setSelectionListener(l: DecoderSelectionListener?) {}
    fun setDiagnosticsListener(l: PlaybackDiagnosticsListener?) {}
}
