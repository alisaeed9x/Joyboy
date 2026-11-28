package com.tttt.subtitler

import java.util.concurrent.ConcurrentHashMap

/**
 * (v1414) عقود المواسير: تلات محركات مستقلة تمامًا (جيميناي / جروك / ويشبر).
 * كل ماسورة بتخلّص شغلها لوحدها من غير خلط، وممنوع فصحى وسيطة قبل اللهجة.
 * المرحلة ب: العقود والمساعدات النقية بس، من غير أي تغيير في السلوك —
 * Engine بينادي المساعدات دي بدل الكود المكرر، والمراحل الجاية بتبني الماسورات نفسها على العقود دي.
 */
object Pipe {

    /** المحركات التلاتة — المختار بس هو اللي بيشتغل، ومفيش ماسورة بتكمّل على ماسورة */
    enum class Id { GEMINI, GROQ, WHISPER, INSTINCT }

    /**
     * الأوضاع التلاتة جوه أي ماسورة (اختيارات متوازية بتنهي المسار، مش خطوات ورا بعض):
     * TX = تفريغ بس (طلب واحد) · TR_DIRECT = ترجمة مباشرة (طلب واحد يسمع ويترجم، فصحى أو لهجة مباشرة) ·
     * TX_THEN_TR = تفريغ زائد ترجمة (طلبين منفصلين: تفريغ الأول وبعدين طلب ترجمة)
     */
    enum class Mode { TX, TR_DIRECT, TX_THEN_TR }

    /** محطة السرعة الثابتة المتركبة على الماسورة — ٣ محطات بس: سريع / متوازن / دقيق */
    enum class Speed { FAST, BALANCED, ACCURATE }

    /** المحطة الحالية من مفاتيح الوضع (fastmode / tr_bal) — نفس مناطق السلايدر القديم */
    fun speedOf(fastmode: Boolean, trBal: Boolean): Speed =
        if (trBal) Speed.BALANCED else if (fastmode) Speed.FAST else Speed.ACCURATE

    /** مترجم نص التفريغ لما الماسورة ويشبر: التفريغ على الجهاز والترجمة عند اللي المستخدم اختاره */
    enum class Translator { GOOGLE, GEMINI, GROQ }

    /** اختيار ماسورة واحدة كامل: المحرك + الوضع + اللهجة + (لو ويشبر) المترجم */
    data class Sel(val id: Id, val mode: Mode, val dialect: String, val whisperTr: Translator = Translator.GEMINI)

    /** قطعة تفريغ: صوت يدخل الماسورة، جمل أصلية بتطلع */
    data class TxPiece(val bytes: ByteArray, val durSec: Double, val startSec: Double)

    /** قطعة ترجمة: جمل أصلية تدخل، جمل مترجمة تطلع للهجة المطلوبة مباشرة */
    data class TrPiece(val originals: List<String>, val dialect: String)

    /**
     * نسخة الإعدادات المناسبة للهجة dl (متطبّعة قبل النداء: فاضي يعني فصحى/افتراضي):
     * فاضي أو نفس لغة الأساس = الأساس نفسه، غير كده نسخة byLang من الكاش المشترك.
     * نفس منطق المواقع الخمسة في Engine بالظبط، متجمّع هنا عشان المواسير كلها تستخدمه.
     */
    fun confFor(base: Conf, dl: String, cache: ConcurrentHashMap<String, Conf>): Conf =
        if (dl.isEmpty() || dl == base.lang) base else cache.getOrPut(dl) { base.withLang(dl) }

    /**
     * بلوك دقة السماع: نفس نص Engine.listenBlock حرفيًا، بس دالة نقية بتاخد الحالة
     * (detDone / srcLang) وسائط بدل ما تقراها من المحرك، عشان أي ماسورة تركّبه كبرومبت.
     */
    fun listenBlockPure(detDone: Boolean, srcLang: String): String {
        val lang = if (detDone && srcLang.isNotBlank()) " The spoken language is $srcLang (the language name is written in Arabic)." else ""
        return "\n\n═══ LISTENING ACCURACY (applies to every \"original\") ═══\n" +
            "- 🔴 The audio is compressed speech: weak consonants, word endings and short function words are easy to lose. Listen to each phrase as a whole and use the grammar of the spoken language and the neighbouring sentences to choose between similar-sounding words.$lang\n" +
            "- 🔴 Write words that really exist in the spoken language and match the sounds. Never replace an unfamiliar word with a more common or English-sounding one, and never write English for non-English speech.\n" +
            "- 🔴 Names: use the spelling from the names list above when it is given; otherwise one consistent spelling for the whole segment.\n" +
            "- If a word is truly unclear, write your best phonetic reading and set low_confidence=true on that sentence. Never leave a gap and never invent words that were not said.\n"
    }
}
