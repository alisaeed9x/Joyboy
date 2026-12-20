package com.tttt.subtitler

import android.net.Uri

/**
 * (v2118 — طلب علي) 🔒 المحتوى المحمي (للكبار/المخالف) — الباتش الأول: كشف بالاسم والدومين بس (من غير ذكاء صناعي).
 * أي إشارة تكفي لوحدها: اسم الفيديو · دومين صفحة المصدر · دومين رابط الفيديو. الفيديو المحمي بيتخفى من آخر المشاهدات والسجل ومكتبة الترجمات وسجل اللوجات.
 * القوايم هنا «بذرة» صغيرة؛ قوايم UT1/LDNOOBW الكاملة (والصور) في باتشات جاية — راجع JOYBOY_PROTECTED_CONTENT_PLAN.md.
 * بيتحسب وقت القراءة (مفيش علامة متخزّنة) فمفيش أثر بيانات يتمسح بالأحمر. الإعداد `prot_on` (افتراضي شغّال).
 */
object Protected {
    fun on(): Boolean = try { Cfg.bool("prot_on", true) } catch (_: Throwable) { true }

    private val DOMAINS = hashSetOf(
        "camsoda.com", "chaturbate.com", "stripchat.com", "bongacams.com", "cam4.com", "livejasmin.com", "myfreecams.com", "camwhores.tv",
        "xvideos.com", "xnxx.com", "pornhub.com", "xhamster.com", "redtube.com", "youporn.com", "spankbang.com", "eporner.com", "tube8.com",
        "tnaflix.com", "beeg.com", "porn.com", "pornone.com", "hqporner.com", "sxyprn.com", "daftsex.com", "thumbzilla.com", "motherless.com",
        "brazzers.com", "realitykings.com", "naughtyamerica.com", "onlyfans.com", "fansly.com", "fapello.com",
        "rule34.xxx", "e-hentai.org", "nhentai.net", "hanime.tv", "hentaihaven.xxx"
    )
    private val TLDS = listOf(".xxx", ".porn", ".sex", ".adult")

    /** كلمات كاملة (token) — مابتتطابقش جوه كلمة تانية (analysis ≠ anal) */
    private val WORDS = hashSetOf(
        "porn", "porno", "xxx", "nsfw", "hentai", "nude", "nudes", "naked", "erotic", "camgirl", "camgirls", "onlyfans", "milf",
        "blowjob", "handjob", "anal", "pussy", "cumshot", "bdsm", "fetish", "stripper", "sexcam", "sextape", "pornhub", "xvideos",
        "سكس", "عاري", "عارية", "عاريه", "اباحي", "اباحية", "اباحيه", "بورن", "شرموطة", "شرموطه", "متناكة", "متناكه", "طيز", "كس", "قحبة", "قحبه"
    )
    /** جُمل مركّبة بتتطابق كنص متتالي بعد التطبيع */
    private val PHRASES = listOf("sex tape", "adult video", "adult only", "افلام سكس", "فيلم سكس", "افلام اباحية", "فيديو اباحي")

    /** تطبيع: lowercase + شيل التشكيل والتطويل + توحيد الهمزات والياء والتاء المربوطة + أي رمز ← مسافة */
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s.lowercase()) {
            val c = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى', 'ئ' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                else -> ch
            }
            val code = c.code
            if (code in 0x064B..0x065F || code == 0x0640 || code == 0x0670) continue   // تشكيل/تطويل
            sb.append(if (c.isLetterOrDigit()) c else ' ')
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun hostOf(u: String): String {
        if (!u.startsWith("http", true)) return ""
        return try { (Uri.parse(u).host ?: "").lowercase().removePrefix("www.") } catch (_: Throwable) { "" }
    }

    fun domainHit(host: String): Boolean {
        if (host.isEmpty()) return false
        if (TLDS.any { host.endsWith(it) }) return true
        var h = host
        while (true) {
            if (h in DOMAINS) return true
            val i = h.indexOf('.'); if (i < 0 || h.indexOf('.', i + 1) < 0) return false
            h = h.substring(i + 1)
        }
    }

    fun textHit(text: String): Boolean {
        if (text.isBlank()) return false
        val n = normalize(text)
        if (n.isEmpty()) return false
        for (t in n.split(' ')) if (t in WORDS) return true
        val padded = " $n "
        return PHRASES.any { padded.contains(" " + normalize(it) + " ") }
    }

    /** true = المحتوى ده محمي (أي إشارة من: الاسم · دومين الصفحة · دومين رابط الفيديو) */
    fun check(title: String, url: String, uri: String): Boolean = try {
        textHit(title) || domainHit(hostOf(url)) || domainHit(hostOf(uri))
    } catch (_: Throwable) { false }

    /** للعرض: هل نخبّي الفيديو ده دلوقتي؟ (الإعداد شغّال + محمي) */
    fun hide(title: String, url: String, uri: String): Boolean = on() && check(title, url, uri)
    fun hide(r: Recent): Boolean = hide(r.title, r.url, r.uri)
}
