package com.tttt.subtitler

/**
 * (v2407 — طلب علي) إشعارات التلفزيون من مكان واحد.
 *
 * المشكلة قبل كده: كل حاجة كانت بتنادي Notice.show لوحدها، فإشعارين يقدروا يركبوا فوق بعض
 * (أغنية + فصل موبايل مثلًا)، ونفس الإشعار يتكرر مع كل نبضة.
 *
 * دلوقتي: طابور واحد بأولويات، ومفتاح لكل نوع. الإشعار اللي بيتكرر بنفس المفتاح جوه مدته
 * ما بيتعرضش تاني، والأهم (priority أعلى) بياخد مكان الأقل منه.
 *
 * الأنواع اللي بتستعملها:
 *  - "link.down" / "link.up"  (فصل/رجوع الموبايل)
 *  - "video.needphone"        (فيديو المتصفح محتاج الموبايل)
 *  - "music.now"              (الأغنية الشغالة)
 */
object TvNotify {
    const val P_SONG = 10
    const val P_LINK_UP = 30
    const val P_LINK_DOWN = 50
    const val P_VIDEO = 60

    private class Item(val key: String, val text: String, val ms: Long, val pri: Int, val at: Long)

    private val q = ArrayList<Item>()
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var showing: Item? = null
    private val seen = HashMap<String, Long>()   // مفتاح → آخر مرة اتعرض

    /** يعرض إشعار على شاشة التلفزيون. نفس المفتاح ونفس النص خلال [dedupeMs] ما بيتعرضش تاني */
    fun show(ctx: android.content.Context, key: String, text: String, ms: Long = 3000L, pri: Int = P_SONG, dedupeMs: Long = 8000L) {
        if (text.isBlank()) return
        val now = android.os.SystemClock.elapsedRealtime()
        synchronized(seen) {   // show بتتنادى من خيوط السيرفر كمان
            val last = seen[key] ?: -1L
            if (last >= 0L && now - last < dedupeMs) return   // نفس الحدث بيتكرر مع النبضات — مرة واحدة بس
            seen[key] = now
        }
        synchronized(q) { q.add(Item(key, text, ms, pri, now)); q.sortByDescending { it.pri } }
        h.removeCallbacks(pump)
        h.post(pump)
    }

    // الدالة منفصلة عن الـRunnable: مفيش حاجة بتشاور على نفسها جوه تعريفها (ده اللي وقّف الكومبايل)
    private val pump = Runnable { showNext() }

    private fun showNext() {
        val next = take() ?: return
        try { appCtx?.let { Notice.show(it, next.text, next.ms) } } catch (_: Throwable) {}
        h.postDelayed({ release(); showNext() }, next.ms + 120L)
    }

    private fun take(): Item? {
        var n: Item? = null
        synchronized(q) {
            if (showing == null) {
                n = q.removeFirstOrNull()
                if (n != null) showing = n
            }
        }
        return n
    }

    private fun release() { synchronized(q) { showing = null } }

    @Volatile private var appCtx: android.content.Context? = null

    fun attach(c: android.content.Context) { appCtx = c.applicationContext }
}
