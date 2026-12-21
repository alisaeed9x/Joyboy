package com.devson.nvplayerlite.data

import android.content.Context
import com.devson.nvplayerlite.model.WatchHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** (Joyboy) بديل Room: تخزين بسيط JSON في ملف. نفس أسماء الكلاسات عشان شاشات Lite تفضل زي ما هي. */
data class CachedVideoMetadata(
    val uri: String,
    val format: String,
    val resolution: String,
    val encodingSW: String?,
    val tracksJson: String
)

class WatchHistoryDao internal constructor(private val file: File) {
    private val lock = Any()
    private val map = LinkedHashMap<String, WatchHistory>()
    private val state = MutableStateFlow<List<WatchHistory>>(emptyList())

    init {
        try {
            if (file.exists()) {
                val a = JSONArray(file.readText())
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    val h = WatchHistory(
                        uri = o.getString("uri"), title = o.optString("title"),
                        duration = o.optLong("duration"), size = o.optLong("size"),
                        folderName = o.optString("folderName", "Unknown"), path = o.optString("path"),
                        lastPositionMs = o.optLong("lastPositionMs"), lastPlayedAt = o.optLong("lastPlayedAt")
                    )
                    map[h.uri] = h
                }
            }
        } catch (_: Throwable) {}
        publish()
    }

    private fun publish() { state.value = map.values.sortedByDescending { it.lastPlayedAt }.take(50) }

    private fun save() {
        try {
            val a = JSONArray()
            for (h in map.values) a.put(JSONObject().put("uri", h.uri).put("title", h.title).put("duration", h.duration)
                .put("size", h.size).put("folderName", h.folderName).put("path", h.path)
                .put("lastPositionMs", h.lastPositionMs).put("lastPlayedAt", h.lastPlayedAt))
            file.parentFile?.mkdirs()
            file.writeText(a.toString())
        } catch (_: Throwable) {}
    }

    suspend fun upsert(entry: WatchHistory) { synchronized(lock) { map[entry.uri] = entry; save(); publish() } }
    fun observeHistory(): Flow<List<WatchHistory>> = state
    suspend fun updatePosition(uri: String, positionMs: Long, playedAt: Long) {
        synchronized(lock) { map[uri]?.let { map[uri] = it.copy(lastPositionMs = positionMs, lastPlayedAt = playedAt); save(); publish() } }
    }
    suspend fun delete(uri: String) { synchronized(lock) { map.remove(uri); save(); publish() } }
    suspend fun clearAll() { synchronized(lock) { map.clear(); save(); publish() } }
    suspend fun getHistoryByUri(uri: String): WatchHistory? = synchronized(lock) { map[uri] }
    suspend fun getAllHistoryList(): List<WatchHistory> = synchronized(lock) { map.values.toList() }
}

class VideoMetadataDao internal constructor(private val file: File) {
    private val lock = Any()
    private val map = HashMap<String, CachedVideoMetadata>()

    init {
        try {
            if (file.exists()) {
                val a = JSONArray(file.readText())
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    map[o.getString("uri")] = CachedVideoMetadata(o.getString("uri"), o.optString("format"), o.optString("resolution"),
                        if (o.has("encodingSW") && !o.isNull("encodingSW")) o.getString("encodingSW") else null, o.optString("tracksJson", "[]"))
                }
            }
        } catch (_: Throwable) {}
    }

    fun getMetadata(uri: String): CachedVideoMetadata? = synchronized(lock) { map[uri] }
    fun getAllUris(): List<String> = synchronized(lock) { map.keys.toList() }
    fun insert(metadata: CachedVideoMetadata) {
        synchronized(lock) {
            map[metadata.uri] = metadata
            try {
                val a = JSONArray()
                for (m in map.values.toList().takeLast(300)) a.put(JSONObject().put("uri", m.uri).put("format", m.format).put("resolution", m.resolution)
                    .put("encodingSW", m.encodingSW ?: JSONObject.NULL).put("tracksJson", m.tracksJson))
                file.parentFile?.mkdirs(); file.writeText(a.toString())
            } catch (_: Throwable) {}
        }
    }
}

class NosvedDatabase private constructor(ctx: Context) {
    private val dir = File(ctx.filesDir, "nvplayer")
    private val history = WatchHistoryDao(File(dir, "history.json"))
    private val meta = VideoMetadataDao(File(dir, "meta.json"))
    fun watchHistoryDao(): WatchHistoryDao = history
    fun videoMetadataDao(): VideoMetadataDao = meta

    companion object {
        @Volatile private var INSTANCE: NosvedDatabase? = null
        fun getInstance(context: Context): NosvedDatabase =
            INSTANCE ?: synchronized(this) { INSTANCE ?: NosvedDatabase(context.applicationContext).also { INSTANCE = it } }
    }
}
