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
    // (v2021 — تراجع عن v2017) توسيع الطابور لـ٩٦ كان غلط: الرئيسية المليانة بتبعت طلب لكل صف في نفس اللحظة،
    // فالطابور الواسع خلّى ~٩٩ طلب محرك/شبكة شغّالين مع بعض على نفس المحرك اللي تحميل الرئيسية محتاجه.
    // رجعنا ٢ خيوط و٢٤ في الطابور (الزيادة تترفض زي الأول)، والحل الصح هو الدفعات (v2023) مش طابور أوسع.
    private val ex = ThreadPoolExecutor(2, 2, 30L, TimeUnit.SECONDS, ArrayBlockingQueue<Runnable>(24)) { r -> Thread(r, "yt-age").also { it.isDaemon = true } }

    @Volatile private var t0 = 0L
    fun tsOf(id: String): Long = ts[id] ?: 0L

    /** بيطلب تاريخ الفيديو لو لسه ما اتطلبش؛ onDone بيتنادى (من خيط خلفي) لما التاريخ يوصل */
    fun want(id: String, chanId: String = "", onDone: () -> Unit) {
        if (t0 == 0L) t0 = android.os.SystemClock.elapsedRealtime()
        if (id.length != 11 || asked.size > 600 || !asked.add(id)) return
        try {
            ex.execute {
                try {
                    // (v1488) نستنى ٣ ثواني من أول طلب عشان الصور والقوايم تاخد الشبكة الأول
                    val wt = 3000L - (android.os.SystemClock.elapsedRealtime() - t0)
                    if (wt > 0L) try { Thread.sleep(wt) } catch (_: InterruptedException) {}
                    // (v1486) الأول فيد RSS بتاع القناة (طلب خفيف بيجيب تواريخ آخر ١٥ فيديو مرة واحدة ويتكاش)، ولو الفيديو مش فيه نرجع لمعلومات الفيديو
                    var t = 0L
                    if (chanId.startsWith("UC")) {
                        try { val l = YtRss.channelVideos(chanId, "https://www.youtube.com/channel/" + chanId); for (x in l) if (x.ts > 0L) { ts.putIfAbsent(x.id, x.ts) }; t = ts[id] ?: 0L } catch (_: Throwable) {}
                    }
                    if (t <= 0L) t = parse(MtYt.info(id)?.uploadDate)
                    if (t > 0L) { ts[id] = t; onDone() }
                } catch (_: Throwable) {}
            }
        } catch (_: RejectedExecutionException) { asked.remove(id) }   // (v2017) الطابور مليان: بنشيل الـid من «اتطلب» فالصف يعيد الطلب في الرسمة الجاية بدل ما يفضل من غير تاريخ
    }

    /**
     * (v2023 — بطلب علي) التواريخ دفعة واحدة لكل قناة في الصفحة: بدل طلب لكل صف (اللي كان بيغرق المحرك)،
     * بنجمع القنوات اللي في الصفحة (بحد أقصى [MAX_CHANS]) ونضرب `YtRss.channelVideos` مرة لكل قناة على خيط واحد.
     * اللي مابنجبلوش تاريخ بيفضل من غير كبسولة — مقصود.
     */
    fun fillPage(items: List<NpItem>, onDone: () -> Unit) {
        try {
            if (items.isEmpty()) return
            val need = items.filter { it.ts <= 0L && it.age.isBlank() && it.channelId.startsWith("UC") && ts[it.id] == null }
            if (need.isEmpty()) return
            val chans = need.map { it.channelId }.distinct().take(MAX_CHANS)
            Thread {
                var got = false
                for (cid in chans) {
                    try {
                        val l = YtRss.channelVideos(cid, "https://www.youtube.com/channel/" + cid)
                        for (x in l) if (x.ts > 0L && ts.putIfAbsent(x.id, x.ts) == null) got = true
                    } catch (_: Throwable) {}
                }
                if (got) try { onDone() } catch (_: Throwable) {}
            }.apply { isDaemon = true; name = "yt-age-page" }.start()
        } catch (_: Throwable) {}
    }

    private const val MAX_CHANS = 6

    private fun parse(s: String?): Long {
        val d = s?.trim().orEmpty()
        if (d.length < 10) return 0L
        try { return java.time.OffsetDateTime.parse(d).toInstant().toEpochMilli() } catch (_: Throwable) {}
        try { return java.time.LocalDate.parse(d.take(10)).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() } catch (_: Throwable) {}
        return 0L
    }
}
