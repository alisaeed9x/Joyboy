package com.tttt.subtitler

import android.content.Context
import android.net.Uri
import java.security.MessageDigest

/**
 * (v2118/v2119 — طلب علي) 🔒 المحتوى المحمي (للكبار/المخالف). أي إشارة تكفي لوحدها: اسم الفيديو · دومين صفحة المصدر · دومين رابط الفيديو.
 * (v2119) القوايم الكاملة (UT1 + LDNOOBW) بتتنزّل من مركز الموديلات (ProtLists) وبتتضاف للبذرة اللي هنا. القرار اليدوي («مش محمي» / «احميه») أقوى من الكشف التلقائي.
 * الفيديوهات المحلية المخالفة بالاسم بتتنقل أوتوماتيك للفولدر الآمن (SafeFolder) ويتفتح بالرقم السري (VaultPin).
 * الكشف بيتحسب وقت القراءة؛ القرار اليدوي متخزّن كهاشات بس (من غير أسماء ولا روابط). الإعدادات: `prot_on` · `prot_move`.
 */
object Protected {
    @Volatile private var app: Context? = null
    fun attach(c: Context) { app = c.applicationContext }

    fun on(): Boolean = try { Cfg.bool("prot_on", true) } catch (_: Throwable) { true }
    fun moveOn(): Boolean = try { Cfg.bool("prot_move", true) } catch (_: Throwable) { true }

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
    private val PH by lazy { PHRASES.map { normalize(it) } }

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
            if (h in DOMAINS || ProtLists.hasDomain(h)) return true
            val i = h.indexOf('.'); if (i < 0 || h.indexOf('.', i + 1) < 0) return false
            h = h.substring(i + 1)
        }
    }

    /** كلمة قوية (البذرة) أو جملة مركّبة = كفاية. كلمات LDNOOBW الكاملة «ضعيفة»: لازم اتنين مختلفين في نفس الاسم (عشان Sex Education وأمثالها ما تتخبّاش) */
    fun textHit(text: String): Boolean {
        if (text.isBlank()) return false
        val n = normalize(text)
        if (n.isEmpty()) return false
        val toks = n.split(' ')
        for (t in toks) if (t in WORDS) return true
        val padded = " $n "
        if (PH.any { padded.contains(" $it ") }) return true
        return ProtLists.weakHits(toks, padded) >= 2
    }

    // ───── القرار اليدوي (هاشات بس) ─────
    private fun sp() = app?.getSharedPreferences("prot_manual", Context.MODE_PRIVATE)
    fun hk(key: String): String = try {
        MessageDigest.getInstance("SHA-256").digest(("joyboy-prot|" + key).toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }.take(24)
    } catch (_: Throwable) { key.hashCode().toString() }

    /** true = حماية يدوية · false = «مش محمي» يدوي · null = من غير قرار يدوي */
    fun manual(key: String): Boolean? = try {
        val s = sp(); val k = hk(key)
        if (s != null && key.isNotBlank() && s.contains(k)) s.getBoolean(k, false) else null
    } catch (_: Throwable) { null }

    fun setManual(key: String, v: Boolean?) {
        try {
            if (key.isBlank()) return
            val e = sp()?.edit() ?: return
            val k = hk(key)
            if (v == null) e.remove(k) else e.putBoolean(k, v)
            e.apply()
        } catch (_: Throwable) {}
    }

    /** نفس الفيديو ممكن يتعرف بـid أو uri أو url حسب الشاشة، فبنسجّل القرار اليدوي على التلاتة */
    fun setManualFor(id: String, url: String, uri: String, v: Boolean?) {
        for (k in listOf(id, uri, url)) if (k.isNotBlank()) setManual(k, v)
    }
    private fun manualFor(id: String, url: String, uri: String): Boolean? {
        for (k in listOf(id, uri, url)) if (k.isNotBlank()) manual(k)?.let { return it }
        return null
    }

    // ───── الكشف ─────
    /** الكشف التلقائي بس (من غير القرار اليدوي) */
    fun auto(title: String, url: String, uri: String): Boolean = try {
        if (url.contains("/.sf/") || uri.contains("/.sf/")) true   // أي حاجة مفتوحة من الفولدر الآمن
        else textHit(title) || domainHit(hostOf(url)) || domainHit(hostOf(uri))
    } catch (_: Throwable) { false }

    /** true = المحتوى ده محمي (القرار اليدوي أقوى، وإلا أي إشارة من: الاسم · دومين الصفحة · دومين رابط الفيديو) */
    fun check(title: String, url: String, uri: String, id: String = ""): Boolean =
        try { manualFor(id, url, uri) ?: (auto(title, url, uri) || ProtImage.hit(id, uri, url)) } catch (_: Throwable) { false }   // (v2120) الإشارة التالتة: الصورة

    /** للعرض: هل نخبّي الفيديو ده دلوقتي؟ (الإعداد شغّال + محمي) */
    fun hide(title: String, url: String, uri: String, id: String = ""): Boolean = on() && check(title, url, uri, id)
    fun hide(r: Recent): Boolean = hide(r.title, r.url, r.uri, r.id)

    // ───── الفيديوهات المحلية (من الميديا ستور) ─────
    fun checkLocal(v: VideoItem): Boolean = try { manual(v.videoId) ?: (textHit(v.name) || ProtImage.hit(v.videoId)) } catch (_: Throwable) { false }

    /** بيشيل المحمي من قايمة الفحص، ولو النقل مسموح (إعداد + إذن «كل الملفات») بيبعته للفولدر الآمن في الخلفية */
    /** (v2121) المحمي اللي فضل على الجهاز (من غير نقل) — المكتبة بتعرضه مطموس بالرقم السري (ProtBlur). فاضية لو النقل شغّال */
    @Volatile var lastHits: List<VideoItem> = emptyList()

    fun filterLocal(ctx: Context, list: List<VideoItem>): List<VideoItem> {
        if (!on()) { lastHits = emptyList(); return list }
        val hit = ArrayList<VideoItem>()
        val keep = ArrayList<VideoItem>(list.size)
        for (v in list) if (checkLocal(v)) hit.add(v) else keep.add(v)
        val moving = hit.isNotEmpty() && moveOn() && SafeFolder.canMove()
        if (moving) SafeFolder.enqueue(ctx, hit)
        lastHits = if (moving) emptyList() else hit
        return keep
    }
}
