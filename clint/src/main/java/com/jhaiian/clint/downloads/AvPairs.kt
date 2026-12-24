package com.jhaiian.clint.downloads

import kotlinx.coroutines.flow.MutableStateFlow

/** Video + audio downloads shown and controlled as one row. Key = video item id, value = audio item id. */
object AvPairs {
    val map = MutableStateFlow<Map<Int, Int>>(emptyMap())

    fun audioOf(videoId: Int): Int? = map.value[videoId]

    fun combine(items: List<DownloadItem>, pairs: Map<Int, Int>): List<DownloadItem> {
        if (pairs.isEmpty()) return items
        val byId = items.associateBy { it.id }
        val hidden = pairs.filter { it.key in byId }.values.toHashSet()
        return items.filter { it.id !in hidden }.map { v ->
            val a = pairs[v.id]?.let { byId[it] } ?: return@map v
            val lead = when {
                v.status == DownloadStatus.FAILED -> v
                a.status == DownloadStatus.FAILED -> a
                v.status in DownloadStatus.ACTIVELY_WORKING -> v
                a.status in DownloadStatus.ACTIVELY_WORKING -> a
                v.status != DownloadStatus.COMPLETE -> v
                else -> a
            }
            v.copy(
                status = lead.status,
                wait = lead.wait,
                errorMessage = lead.errorMessage,
                bytesDownloaded = v.bytesDownloaded + a.bytesDownloaded,
                totalBytes = if (v.totalBytes > 0L && a.totalBytes > 0L) v.totalBytes + a.totalBytes else -1L,
                speedBytesPerSec = v.speedBytesPerSec + a.speedBytesPerSec
            )
        }
    }
}
