package com.tttt.subtitler

/**
 * (v2410 — طلب علي) اختيار الغلاف: مكان واحد لتطبيع الاسم والمغني والمقارنة.
 *
 * المشكلة: المقارنة القديمة كانت «يحتوي» في الاتجاهين، فاسم قصير كان بيلقط غلاف أغنية تانية
 * (اسمها فيه نفس الكلمة) — وده أكبر سبب للغلاف الغلط. هنا التطبيع بيشيل الأقواس والكلام الزيادة
 * والتشكيل، والمقارنة بتبقى «نفس الاسم بعد التطبيع» أو تشابه عالي جدًا، وإلا مفيش قبول.
 *
 * الملف نقي (من غير أندرويد) عشان يتختبر في unit test.
 */
object ArtPick {
    private val BRACKETS = Regex("[\\(\\[\\{][^\\)\\]\\}]*[\\)\\]\\}]")
    private val NOISE = Regex("(?i)\\b(official|audio|video|lyrics?|lyric|hd|hq|remaster(ed)?|feat\\.?|ft\\.?|prod\\.?|karaoke|instrumental|clean|explicit|mv|m\\/v)\\b")
    private val SITE = Regex("(?i)(https?://\\S+|www\\.\\S+|\\b[a-z0-9-]+\\.(com|net|org|info|me|tv|co|io|fm|ws|cc|ru|xyz|app|site|online|top|vip|club|link|stream|download|mp3)\\b)")
    /** (v2412) «feat. X» / «ft X» / «مع X»: المغني الضيف مش جزء من اسم الأغنية — بنقطعه من الآخر */
    private val FEAT = Regex("(?i)\\b(feat\\.?|ft\\.?|featuring)\\b.*$")
    private val SEP = Regex("[\\s\\-_/|·•]+")
    private val AR_DIAC = Regex("[\\u064B-\\u0652\\u0640]")

    /** اسم مطبّع للمقارنة: من غير أقواس/كلام زيادة/تشكيل/اسم موقع، حروف صغيرة، مسافات واحدة */
    fun norm(raw: String): String {
        var s = raw.trim()
        s = SITE.replace(s, " ")
        s = BRACKETS.replace(s, " ")
        s = FEAT.replace(s, " ")
        s = NOISE.replace(s, " ")
        s = AR_DIAC.replace(s, "")
        s = s.replace(Regex("[إأآ]"), "ا").replace("ى", "ي").replace("ؤ", "و").replace("ئ", "ي").replace("ة", "ه")
        s = s.lowercase()
        s = SEP.replace(s, " ")
        return s.trim()
    }

    private fun toks(s: String): List<String> = norm(s).split(' ').filter { it.length > 1 }

    /** تشابه 0..1 بين نصين (بعد التطبيع) */
    fun score(a: String, b: String): Float {
        val ta = toks(a); val tb = toks(b)
        if (ta.isEmpty() || tb.isEmpty()) return 0f
        val inter = ta.toSet().intersect(tb.toSet()).size
        return inter.toFloat() / maxOf(ta.size, tb.size)
    }

    /** نفس الاسم؟ لازم يطابق بعد التطبيع، أو تشابه عالي جدًا — مش «يحتوي» */
    fun same(a: String, b: String): Boolean {
        val x = norm(a); val y = norm(b)
        if (x.length < 2 || y.length < 2) return false
        if (x == y) return true
        return score(x, y) >= 0.8f
    }

    /** هل نتيجة البحث تنفع غلاف للأغنية دي؟ الاسم شرط، والمغني لو معروف لازم يتوافق */
    fun accept(wantTitle: String, wantArtist: String, gotTitle: String, gotArtist: String): Boolean {
        if (!same(wantTitle, gotTitle)) return false
        if (norm(wantArtist).isEmpty() || norm(gotArtist).isEmpty()) return true
        return same(wantArtist, gotArtist)
    }
}
