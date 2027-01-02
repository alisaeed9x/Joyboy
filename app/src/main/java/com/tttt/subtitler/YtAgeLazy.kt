package com.tttt.subtitler

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingDeque

/**
 * (v2228 — طلب علي) تكملة تاريخ الرفع والمشاهدات للكروت اللي المحرك بيبعتها ناقصة.
 * خيط واحد بس (عشان مايزحمش تحميل القايمة)، وآخر كارت ظهر على الشاشة بيتجاب الأول. في الذاكرة بس.
 */
object YtAgeLazy {
    private class Want(val id: String, val chanId: String, val onDone: () -> Unit)
    private val ts = ConcurrentHashMap<String, Long>()
    private val views = ConcurrentHashMap<String, Long>()
    private val asked = ConcurrentHashMap.newKeySet<String>()
    private val queue = LinkedBlockingDeque<Want>()
    @Volatile private var worker: Thread? = null

    private val tries = ConcurrentHashMap<String, Int>()
    fun tsOf(id: String): Long = ts[id] ?: 0L
    fun viewsOf(id: String): Long = views[id] ?: -1L

    @Synchronized fun want(id: String, chanId: String, onDone: () -> Unit) {
        if (id.length != 11 || asked.size > 1500 || !asked.add(id)) return
        queue.offerFirst(Want(id, chanId, onDone))
        while (queue.size > 120) { val old = queue.pollLast() ?: break; asked.remove(old.id) }
        if (worker == null) worker = Thread({ loop() }, "yt-meta").also { it.isDaemon = true; it.start() }
    }

    private fun loop() {
        while (true) {
            try {
                val w = queue.takeFirst()
                if (!ts.containsKey(w.id) || !views.containsKey(w.id)) fetch(w)
                if (ts.containsKey(w.id) || views.containsKey(w.id)) w.onDone()
                // (v2424) فشل الجلب مرة ما يبقاش للأبد: نسمح بإعادة المحاولة (٣ مرات)
                if (!ts.containsKey(w.id) && tries.merge(w.id, 1) { a, b -> a + b }!! < 3) asked.remove(w.id)
                Thread.sleep(150L)
            } catch (_: Throwable) {}
        }
    }

    private fun fetch(w: Want) {
        if (w.chanId.startsWith("UC")) {   // فيد القناة طلب خفيف بيجيب آخر ١٥ فيديو مرة واحدة
            try {
                for (x in YtRss.channelVideos(w.chanId, "https://www.youtube.com/channel/" + w.chanId)) {
                    if (x.ts > 0L) ts[x.id] = x.ts
                    if (x.count >= 0L) views[x.id] = x.count
                }
            } catch (_: Throwable) {}
            if (ts.containsKey(w.id) && views.containsKey(w.id)) return
        }
        val i = MtYt.info(w.id) ?: return
        val t = parse(i.uploadDate)
        if (t > 0L) ts[w.id] = t
        val n = i.viewCount?.filter { it.isDigit() }?.toLongOrNull()
        if (n != null) views[w.id] = n
    }

    private fun parse(s: String?): Long {
        val d = s?.trim().orEmpty()
        if (d.length < 10) return 0L
        try { return java.time.OffsetDateTime.parse(d).toInstant().toEpochMilli() } catch (_: Throwable) {}
        try { return java.time.LocalDate.parse(d.take(10)).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() } catch (_: Throwable) {}
        return 0L
    }
}
