package com.tttt.subtitler

/** (v889) نماذج بيانات مشتركة (كانت في YtNp.kt المحذوف). مفيش منطق يوتيوب هنا — بس أشكال بيانات بتستخدمها شاشات Joyboy. */
class NpItem(val id: String, val title: String, val channel: String, val channelUrl: String, val thumb: String,
             val dur: Long, val count: Long, val age: String, val kind: Int, val url: String, val ts: Long = 0L, var avatar: String = "", val channelId: String = "",
             val chanVerified: Boolean = false,
             val isChannel: Boolean = false,   // (v1900) نتيجة بحث قناة (مش فيديو)
             val isPlaylist: Boolean = false)   // (v1904) نتيجة بحث قايمة تشغيل

class YtPick(val url: String, val audio: String?, val ua: String, val title: String, val h: Int, val qlist: String = "", val durMs: Long = 0L)

// (v1103 Y2) YtHistory الحقيقي رجع في YoutubeUi.kt

object YtAge {
    /** (v1855 — بطلب علي) أرقام عربية هندية: أي رقم في سطر ميتاداتا يوتيوب بيتحوّل ٠١٢٣٤٥٦٧٨٩، والنقطة بتبقى ٫ */
    fun digits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(
            when {
                c in '0'..'9' -> ('\u0660' + (c - '0'))
                c == '.' -> '\u066B'
                else -> c
            }
        )
        return sb.toString()
    }

    private val isoRe = Regex("^\\d{4}-\\d{2}-\\d{2}")
    private val relRe = Regex("^(?:Streamed\\s+)?(\\d+)\\s+(second|minute|hour|day|week|month|year)s?\\s+ago$", RegexOption.IGNORE_CASE)

    /** (v1855) إنجليزي ← عربي: «2 days ago» ← «قبل يومين» · والعربي بيفضل زي ما هو بأرقام عربية */
    fun ar(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        if (t.startsWith("منذ") || t.startsWith("قبل")) return digits(t)
        if (isoRe.containsMatchIn(t)) { try { val ts = if (t.contains('T')) java.time.OffsetDateTime.parse(t).toInstant().toEpochMilli() else java.time.LocalDate.parse(t.take(10)).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(); val g = ageOf(ts); if (g.isNotEmpty()) return g } catch (_: Throwable) {} }   // (v2109) تاريخ ISO خام ← عمر نسبي
        val m = relRe.find(t) ?: return digits(t)
        val n = m.groupValues[1].toLongOrNull() ?: return digits(t)
        if (m.groupValues[2].equals("second", true)) return "الآن"
        val forms = when (m.groupValues[2].lowercase()) {
            "minute" -> arrayOf("دقيقة", "دقيقتين", "دقائق", "دقيقة")
            "hour" -> arrayOf("ساعة", "ساعتين", "ساعات", "ساعة")
            "day" -> arrayOf("يوم", "يومين", "أيام", "يومًا")
            "week" -> arrayOf("أسبوع", "أسبوعين", "أسابيع", "أسبوع")
            "month" -> arrayOf("شهر", "شهرين", "شهور", "شهرًا")
            else -> arrayOf("سنة", "سنتين", "سنين", "سنة")
        }
        return "قبل " + when {
            n == 1L -> forms[0]
            n == 2L -> forms[1]
            n in 3L..10L -> digits(n.toString()) + " " + forms[2]
            else -> digits(n.toString()) + " " + forms[3]
        }
    }

    private fun one(d: Double): String {
        val r = Math.round(d * 10.0) / 10.0
        val i = r.toLong()
        return digits(if (Math.abs(r - i) < 0.05) i.toString() else String.format(java.util.Locale.US, "%.1f", r))
    }

    /** (v1855) رقم مختصر بالعربي: ١٫٧ مليون · ٤٣٢ ألف · ٥٦٧ */
    fun num(n: Long): String {
        if (n < 0) return ""
        return when {
            n >= 1_000_000_000L -> one(n / 1_000_000_000.0) + " مليار"
            n >= 1_000_000L -> one(n / 1_000_000.0) + " مليون"
            n >= 1_000L -> one(n / 1_000.0) + " ألف"
            else -> digits(n.toString())
        }
    }

    /** (v1855) المشاهدات: «١٫٧ مليون مشاهدة» بدل «1.7M» */
    fun views(n: Long): String = if (n < 0) "" else num(n) + " مشاهدة"

    /** (v1855) سطر ميتاداتا واحد: القناة · المشاهدات · العمر — ترتيب ثابت وبادئة RTL تمنع قلب الكلام اللاتيني */
    fun line(vararg parts: String): String {
        val fixed = parts.map { p -> if (p.isNotBlank() && (relRe.containsMatchIn(p.trim()) || isoRe.containsMatchIn(p.trim()))) ar(p) else p }
        val body = fixed.filter { it.isNotBlank() }.joinToString(" · ")
        return if (body.isEmpty()) "" else "\u200F" + body
    }

    /** (v1856 — بند ١٢) فيديو قديم (سنة وأكتر): التاريخ نفسه بدل «قبل سنة» */
    private val monthsAr = arrayOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

    fun dateAr(ts: Long): String {
        if (ts <= 0L) return ""
        return try {
            val c = java.util.Calendar.getInstance().apply { timeInMillis = ts }
            monthsAr[c.get(java.util.Calendar.MONTH) % 12] + " " + digits(c.get(java.util.Calendar.YEAR).toString())
        } catch (_: Throwable) { "" }
    }

    /**
     * (v2016 — بطلب علي) عمر الفيديو نسبي دايمًا، مفيش تاريخ مطلق («ديسمبر ٢٠٢٤» ممنوع).
     * السقف «من ٣ شهور»: بعد كده مابنقولش تاريخ ولا سنة، بنقول نفس الحاجة.
     */
    fun ageOf(ts: Long): String = digits(ageOfRaw(ts))

    private fun ageOfRaw(ts: Long): String {
        if (ts <= 0L) return ""
        val s = (System.currentTimeMillis() - ts) / 1000L
        if (s < 0) return ""
        fun u(n: Long, one: String, two: String, few: String, many: String): String =
            "من " + when { n == 1L -> one; n == 2L -> two; n in 3L..10L -> "$n $few"; else -> "$n $many" }
        return when {
            s < 60 -> "الآن"
            s < 3600 -> u(s / 60, "دقيقة", "دقيقتين", "دقائق", "دقيقة")
            s < 86400 -> u(s / 3600, "ساعة", "ساعتين", "ساعات", "ساعة")
            s < 86400 * 30 -> u(s / 86400, "يوم", "يومين", "أيام", "يومًا")
            s < 86400 * 45 -> "أكثر من ٣٠ يوم"
            s < 86400 * 60 -> "من شهر"
            s < 86400 * 90 -> "من شهرين"
            else -> "من ٣ شهور"
        }
    }

    /** (v1694 — بطاقة A) المصدر الواحد لنص عمر الفيديو في أي كارت: الجاهز ← وقت النشر (ts) ← الجلب الكسول (YtAgeLazy). onLate بتتنادى من خيط خلفي لما العمر يوصل متأخر — المُتصل يلفها runOnUiThread */
    fun label(v: NpItem, onLate: () -> Unit = {}): String {
        // (v2016) التاريخ المطلق اتشال من هنا كمان: العمر نسبي في كل الحالات
        if (v.age.isNotBlank()) return ar(v.age)   // (v1855) العمر الإنجليزي بيتحوّل عربي
        if (v.ts > 0L) return ageOf(v.ts)
        val t = try { YtAgeLazy.tsOf(v.id) } catch (_: Throwable) { 0L }
        if (t > 0L) return ageOf(t)
        // (v2022 — بطلب علي) اتشال الجلب الكسول لصف-بصف: كل صف كان بيعمل نداء محرك/شبكة، والصفحة المليانة
        // كانت بتغرق المحرك اللي تحميل القايمة محتاجه. كبسولة ناقصة أهون من تطبيق متلخبط. التواريخ بقت
        // تتجاب دفعة واحدة لكل قناة في الصفحة (YtAgeLazy.fillPage) — والباقي بيفضل من غير عمر.
        return ""
    }
}
