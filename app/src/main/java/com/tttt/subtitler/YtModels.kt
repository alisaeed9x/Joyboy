package com.tttt.subtitler

/** (v889) نماذج بيانات مشتركة (كانت في YtNp.kt المحذوف). مفيش منطق يوتيوب هنا — بس أشكال بيانات بتستخدمها شاشات Joyboy. */
class NpItem(val id: String, val title: String, val channel: String, val channelUrl: String, val thumb: String,
             val dur: Long, val count: Long, val age: String, val kind: Int, val url: String, val ts: Long = 0L, var avatar: String = "", val channelId: String = "",
             val chanVerified: Boolean = false)   // (v1303) القناة موثّقة ✔

class YtPick(val url: String, val audio: String?, val ua: String, val title: String, val h: Int, val qlist: String = "", val durMs: Long = 0L)

// (v1103 Y2) YtHistory الحقيقي رجع في YoutubeUi.kt

object YtAge {
    fun ageOf(ts: Long): String {
        if (ts <= 0L) return ""
        val s = (System.currentTimeMillis() - ts) / 1000L
        if (s < 0) return ""
        fun u(n: Long, one: String, two: String, few: String, many: String): String =
            "منذ " + when { n == 1L -> one; n == 2L -> two; n in 3L..10L -> "$n $few"; else -> "$n $many" }
        return when {
            s < 60 -> "الآن"
            s < 3600 -> u(s / 60, "دقيقة", "دقيقتين", "دقائق", "دقيقة")
            s < 86400 -> u(s / 3600, "ساعة", "ساعتين", "ساعات", "ساعة")
            s < 86400 * 30 -> u(s / 86400, "يوم", "يومين", "أيام", "يومًا")
            s < 86400 * 365 -> u(s / (86400 * 30), "شهر", "شهرين", "شهور", "شهرًا")
            else -> u(s / (86400 * 365), "سنة", "سنتين", "سنين", "سنة")
        }
    }

    /** (v1694 — بطاقة A) المصدر الواحد لنص عمر الفيديو في أي كارت: الجاهز ← وقت النشر (ts) ← الجلب الكسول (YtAgeLazy). onLate بتتنادى من خيط خلفي لما العمر يوصل متأخر — المُتصل يلفها runOnUiThread */
    fun label(v: NpItem, onLate: () -> Unit = {}): String {
        if (v.age.isNotBlank()) return v.age
        if (v.ts > 0L) return ageOf(v.ts)
        val t = try { YtAgeLazy.tsOf(v.id) } catch (_: Throwable) { 0L }
        if (t > 0L) return ageOf(t)
        if (v.id.length == 11) try { YtAgeLazy.want(v.id, v.channelId.ifBlank { try { YtRss.chanId(v.channelUrl) ?: "" } catch (_: Throwable) { "" } }) { try { onLate() } catch (_: Throwable) {} } } catch (_: Throwable) {}
        return ""
    }
}
