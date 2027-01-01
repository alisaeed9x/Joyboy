package com.tttt.subtitler

import androidx.media3.common.Player
import java.util.concurrent.ConcurrentHashMap

/**
 * (v1534) على التلفزيون: الصورة بتتجمّد بعد دقايق والصوت بيفضل شغّال (واقف في الديكودر)، والسيك اليدوي كان بيرجّعها.
 * دلوقتي مراقب كل ثانية: لو الموضع واقف أكتر من ٣ ثواني والتشغيل شغّال ← سيك تلقائي نص ثانية قدام (بحد أقصى مرة كل ٨ ثواني).
 * على التلفزيون بس؛ على الموبايل والمتحكم البعيد ملوش أثر. ما اتجرّبش على جهاز.
 */
object TvFreeze {
    private class Row(val pl: () -> PlaybackBackend, val r: LongArray)   // r = [آخر موضع, آخر تغيير, آخر سيك]
    private val rows = ConcurrentHashMap<android.app.Activity, Row>()
    @Volatile private var started = false

    fun watch(a: android.app.Activity, pl: () -> PlaybackBackend) {
        try {
            if (!DeviceUi.isTv(a)) return
            rows[a] = Row(pl, longArrayOf(-1L, System.currentTimeMillis(), 0L))
            if (started) return
            started = true
            Thread {
                while (true) {
                    try { Thread.sleep(1000L) } catch (_: InterruptedException) { return@Thread }
                    val now = System.currentTimeMillis()
                    val it = rows.entries.iterator()
                    while (it.hasNext()) {
                        val e = it.next(); val a = e.key; val r = e.value.r
                        if (a.isFinishing || a.isDestroyed) { it.remove(); continue }
                        try {
                            val p = e.value.pl()
                            if (p.isRemote || !p.isPlaying || p.playbackState != Player.STATE_READY) { r[0] = -1L; r[1] = now; continue }
                            val pos = p.currentPosition
                            if (pos == r[0]) {
                                if (now - r[1] > 3000L && now - r[2] > 8000L) {
                                    r[2] = now
                                    LogStore.add("🛠 التلفزيون: الصورة واقفة والصوت شغّال — سيك تلقائي")
                                    a.runOnUiThread { try { p.seekTo(pos + 500L) } catch (_: Throwable) {} }
                                    r[1] = now
                                }
                            } else { r[0] = pos; r[1] = now }
                        } catch (_: Throwable) {}
                    }
                }
            }.apply { isDaemon = true; name = "tv-freeze" }.start()
        } catch (e: Throwable) { LogStore.err("TvFreeze:watch", e) }
    }
}
