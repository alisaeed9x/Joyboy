package com.tttt.subtitler

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * (v1478) عمر الفيديو الكسول: كروت الرئيسية/الاشتراكات اللي بتوصل من غير عمر ولا وقت نشر بنجيب لها تاريخ الرفع من معلومات الفيديو (MtYt.info → uploadDate)
 * في خيطين خلفيين بس، بطابور محدود، ومرة واحدة لكل فيديو في التشغيل (النتيجة في الذاكرة). لو فشل الطلب بيفضل العمر فاضي. ما اتجرّبش على جهاز.
 */
object YtAgeLazy {
    private val ts = ConcurrentHashMap<String, Long>()
    private val asked = ConcurrentHashMap.newKeySet<String>()
    private val ex = ThreadPoolExecutor(3, 3, 30L, TimeUnit.SECONDS, ArrayBlockingQueue<Runnable>(40)) { r -> Thread(r, "yt-age").also { it.isDaemon = true } }

    fun tsOf(id: String): Long = ts[id] ?: 0L

    /** بيطلب تاريخ الفيديو لو لسه ما اتطلبش؛ onDone بيتنادى (من خيط خلفي) لما التاريخ يوصل */
    fun want(id: String, chanId: String = "", onDone: () -> Unit) {
        if (id.length != 11 || asked.size > 600 || !asked.add(id)) return
        try {
            ex.execute {
                try {
                    // (v1486) الأول فيد RSS بتاع القناة (طلب خفيف بيجيب تواريخ آخر ١٥ فيديو مرة واحدة ويتكاش)، ولو الفيديو مش فيه نرجع لمعلومات الفيديو
                    var t = 0L
                    if (chanId.startsWith("UC")) {
                        try { val l = YtRss.channelVideos(chanId, "https://www.youtube.com/channel/" + chanId); for (x in l) if (x.ts > 0L) { ts.putIfAbsent(x.id, x.ts) }; t = ts[id] ?: 0L } catch (_: Throwable) {}
                    }
                    if (t <= 0L) t = parse(MtYt.info(id)?.uploadDate)
                    if (t > 0L) { ts[id] = t; onDone() }
                } catch (_: Throwable) {}
            }
        } catch (_: RejectedExecutionException) { asked.remove(id) }
    }

    private fun parse(s: String?): Long {
        val d = s?.trim().orEmpty()
        if (d.length < 10) return 0L
        try { return java.time.OffsetDateTime.parse(d).toInstant().toEpochMilli() } catch (_: Throwable) {}
        try { return java.time.LocalDate.parse(d.take(10)).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() } catch (_: Throwable) {}
        return 0L
    }
}
