package com.tttt.subtitler

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Sub(
    val start: Double, val end: Double, val original: String, val translated: String,
    val gender: String, val addressee: String, val topicGender: String,
    val people: List<String>, val places: List<String>, val isSong: Boolean, val lowConf: Boolean,
    val chunk: Int = -1,
    val emotion: String = "", val overlap: Boolean = false, val speakerTag: String = "",
    val isContinuation: Boolean = false, val pivot: String = "",
    /** صوت خافت/همس/خلفية: بيتعرض فوق الكلام العادي */
    val faint: Boolean = false,
    /** اتحوّلت للهجة المختارة (التحويل التلقائي بعد الترجمة الحرفية) */
    val conv: Boolean = false,
    /** صوت غير كلامي (همهمة، موسيقى بدون كلمات، ضحك، ضوضاء…): بيتعرض كوصف فوق الفيديو منفصل عن الحوار */
    val isSound: Boolean = false,
    /** (v170) كود بصمة الصوت (V1, V2…) من بنك الأصوات؛ أول ما الرد يوصل بيبقى الكود اللي المحرك كتبه (V# أو new#) */
    val voice: String = "",
    /** (v179) اسم المتكلم (هاوس، ستيف…) من الحوار/الجدول؛ فاضي لو مش معروف */
    val speakerName: String = "",
    val src: String = ""   // (v1372) مصدر التفريغ: المحرك — للتلوين حسب المحرك؛ فاضي = ترجمة أو مش معروف
) {
    /** النص اللي بيتعرض/بيتصدّر: «الاسم: الجملة» لو الميزة شغالة والاسم معروف */
    fun withSpeaker(t: String): String = if (Extras.spkNames && !isSound && speakerName.isNotBlank() && Extras.isMain(speakerName) && t.isNotBlank() && !t.trimStart().startsWith("«") && !t.trimStart().startsWith("[")) "$speakerName: $t" else t
}

data class Chr(val name: String, val gender: String, val role: String)
data class Gloss(val term: String, val note: String)

/** نسخة ثابتة من الإعدادات (عشان المحرك ما يقراش SharedPreferences من خيوط تانية). */
class Conf(
    val keys: List<String>, val backup: List<String>, val model: String,
    val lang: String, val style: String,
    val chunkSec: Int, val ahead: Int, val audioTrack: Int,
    val manualChars: List<Chr>, val manualGloss: String,
    val autoChars: Boolean,
    val autoPronouns: Boolean, val autoTemplate: Boolean,
    /** طلبات متوازية لكل مفتاح (1–4) */
    val parallelPerKey: Int = 1,
    /** دقة توقيت أعلى: فك الصوت من قبل نقطة البداية بـ 3 ثواني */
    val hiTiming: Boolean = false,
    /** سدّ الفجوات تلقائيًا أثناء المشاهدة */
    val gapFill: Boolean = false,
    /** التقاط الأصوات غير الكلامية والخلفية (همهمة/موسيقى/ضحك…) كسطر وصف فوق الفيديو */
    val soundTags: Boolean = true,
    /** مفاتيح الوضع البصري وقت أخذ النسخة (كل المفاتيح الموحدة — v1711) — (v1530) مش قايمة منفصلة في الإعدادات */
    val visKeys: List<String> = emptyList(),
    /** (v154) تنقيح جزئي أثناء الترجمة: كل مقطع يخلص، الجمل الجديدة (مع سياق قبلها) تتبعت للتنقيح على مفتاح مخصوص (احتياطي، أو مفاتيح الصور لو الوضع البصري مش شغال) */
    val partialRefine: Boolean = true,
    /** (v158) مفاتيح التنقيح (البرنامج بيوزّع المفاتيح لوحده: ترجمة / تنقيح / احتياطي) */
    val refine: List<String> = emptyList(),
    /** (v208) وضع توزيع المفاتيح 1–4 (شوف KeyMode) — 1 = السلوك القديم */
    val keyMode: Int = 1
) {
    /** نسخة من الإعدادات بلهجة تانية (الباتشات الجديدة بتتبعت باللهجة المختارة مباشرة بدل فصحى ثم تحويل) */
    fun withLang(l: String): Conf = Conf(keys, backup, model, l, style, chunkSec, ahead, audioTrack, manualChars, manualGloss, autoChars,
        autoPronouns, autoTemplate, parallelPerKey, hiTiming, gapFill, soundTags, visKeys, partialRefine, refine, keyMode)
    /** (v990) نسخة بموديل المحرك تاني (إعدادات متقدمة لكل ترجمة في مكتبة الترجمات) */
    fun withModel(m: String): Conf = Conf(keys, backup, m, lang, style, chunkSec, ahead, audioTrack, manualChars, manualGloss, autoChars,
        autoPronouns, autoTemplate, parallelPerKey, hiTiming, gapFill, soundTags, visKeys, partialRefine, refine, keyMode)
    /** (v210) نسخة بمفاتيح أساسية تانية (الوضعين 3 و4: حوض الترانسكريبشن وحوض الترجمة) */
    fun withKeys(k: List<String>): Conf = Conf(k, backup, model, lang, style, chunkSec, ahead, audioTrack, manualChars, manualGloss, autoChars,
        autoPronouns, autoTemplate, parallelPerKey, hiTiming, gapFill, soundTags, visKeys, partialRefine, refine, keyMode)
}

// ===== ترميز الإعدادات (نقي — متختبر) =====
object CfgCodec {
    /** مفاتيح بتتخزن Boolean / Int فعليًا بعد الهجرة */
    val BOOLS = setOf("autochars", "autopron", "autotpl", "hitiming", "gapfill", "soundtags", "prefine", "fastmode",   // (v1397) refine2pass اتحذف
        "sub_nobg", "sub_plain", "sub_uni_on", "sub_split_on", "sub_two_lines", "sub_punct")
    val INTS = setOf("chunk", "ahead", "hls_ahead", "atrack", "parallel", "sub_scale", "sub_bgopa", "sub_blur", "sub_aspeed", "sub_dual", "sub_split", "kmode", "nmain", "nback")
    /** (v1955) مفاتيح بتتخزن Float فعليًا بعد الهجرة — القيم النصية القديمة بتتحوّل مرة واحدة */
    val FLOATS = setOf("tfab_fx", "tfab_fy", "dock_fy")
    const val VERSION = 4
    fun bool(v: Any?, d: Boolean): Boolean = when (v) {
        null -> d
        is Boolean -> v
        is String -> v == "1" || v.equals("true", true)
        is Number -> v.toInt() != 0
        else -> d
    }
    /** (v1955) قراءة Float آمنة: أي نوع محفوظ (نص/رقم/منطقي) بيتحوّل، مفيش ClassCastException */
    fun flt(v: Any?, d: Float): Float = when (v) {
        null -> d
        is Float -> v
        is Number -> v.toFloat()
        is String -> v.trim().toFloatOrNull() ?: d
        is Boolean -> if (v) 1f else 0f
        else -> d
    }
    fun int(v: Any?, d: Int): Int = when (v) {
        null -> d
        is Int -> v
        is Long -> v.toInt()
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull() ?: d
        else -> d
    }
    /** القراءة النصية القديمة لسه شغالة: Boolean بيرجع "1"/"0" */
    fun str(v: Any?, d: String): String = when (v) {
        null -> d
        is String -> v
        is Boolean -> if (v) "1" else "0"
        else -> v.toString()
    }
    /** قيمة نصية جاية من الواجهة → النوع الصح حسب المفتاح: بيرجع Boolean أو Int أو String */
    fun typed(k: String, v: String): Any = when {
        k.substringAfterLast('.') in BOOLS -> v == "1" || v.equals("true", true)   // (v1494) مفاتيح المحرك e.<id>.<key> بنفس نوع الأصل
        k.substringAfterLast('.') in INTS -> v.trim().toIntOrNull() ?: v
        else -> v
    }
}

// ===== الإعدادات =====
object Cfg {
    lateinit var p: SharedPreferences
    /** (v310) للشاشات اللي بتفتح لوحدها من أيقونات اللانشر (المتصفح/الملفات) من غير ما Main يشتغل قبلها */
    fun ensure(c: Context) { if (!::p.isInitialized) init(c) }
    // (v458) لقطة ذاكرة للإعدادات: p.all كانت بتنسخ خريطة الـ SharedPreferences كلها في كل قراءة
    // (290 موقع نداء، منها مسارات 60fps) — اللقطة بتتحدّث بمستمع التغيير وبكتابة put() فورًا.
    @Volatile private var snap: Map<String, Any?> = emptyMap()
    private val snapListener = SharedPreferences.OnSharedPreferenceChangeListener { sp, _ -> snap = sp.all }
    /** (v727) وضع «تعديل إعدادات التلفزيون»: لو مش null، القراءة/الكتابة للإعدادات المشتركة بتروح لنسخة التلفزيون بس
     *  (إعدادات الموبايل الحقيقية ما بتتلمسش — وفي الذاكرة بس: لو البرنامج اتقفل بيرجع لإعدادات الموبايل لوحده) */
    @Volatile var tvOv: java.util.concurrent.ConcurrentHashMap<String, String>? = null
    private fun raw(k: String): Any? {
        val ov = tvOv
        if (ov != null && BrainRpc.allowed(k)) return ov[k]
        return if (snap.isNotEmpty()) snap[k] else p.all[k]
    }

    fun init(c: Context) {
        p = c.getSharedPreferences("p", 0)
        try { EngineCfg.migrate(p) } catch (e: Throwable) { LogStore.err("Cfg:engcfg", e) }   // (v1494) مفاتيح المحرك → e.<id>.<key>
        snap = p.all
        DeviceUi.realTvCached = DeviceUi.isRealTv(c)   // (v891) قبل أي قراءة لـ Skins/Themes
        try { p.registerOnSharedPreferenceChangeListener(snapListener) } catch (_: Throwable) {}
        TrWizard.appCtx = c.applicationContext   // (v255) فحص النت لإشعار ترجمة جوجل
        // (v1983) كانوا بيتنفّذوا على خيط الواجهة جوه onCreate (قراءة ملفات البرومبتات + .dlstate.json) وده كان جزء من الـ743ms.
        // بقوا على خيط خلفي فورًا بعد كده — نفس الترتيب، نفس النتيجة، بس مش على خيط الواجهة.
        Thread {
            try { PromptStore.init(c.applicationContext) } catch (e: Throwable) { LogStore.err("Cfg:prompts", e) }   // (v288) البرومبتات المعدّلة
            try { ModelDl.init(c.applicationContext.filesDir, listOfNotNull(c.applicationContext.externalMediaDirs.firstOrNull()?.let { File(it, "models") })) } catch (e: Throwable) { LogStore.err("Cfg:modeldl", e) }   // (v1532) مركز الموديلات
            try { ModelKeep.start(c.applicationContext) } catch (e: Throwable) { LogStore.err("Cfg:keep", e) }   // (v2354)
        }.also { it.isDaemon = true }.start()
        try { CheckLog.init(c.applicationContext) } catch (_: Throwable) {}   // (v1574) تشيك لوج: سجل الفحص التفاعلي
        try { EngineRegistry.attach() } catch (e: Throwable) { LogStore.err("Cfg:engines", e) }
        try { DubModels.attach() } catch (e: Throwable) { LogStore.err("Cfg:dub", e) }   // (v2155) موديل الدبلجة (Tiny-Voca) في مركز الموديلات
        try { MlKitTr.attach() } catch (e: Throwable) { LogStore.err("Cfg:mlkit", e) }   // (v1695) كروت حزم الترجمة الأوفلاين في مركز الموديلات
        try { Protected.attach(c.applicationContext); ProtLists.attach(); ProtImage.attach(c.applicationContext) } catch (e: Throwable) { LogStore.err("Cfg:prot", e) }   // (v2119) قوايم المحتوى المحمي في مركز الموديلات
        try { ToolBox.attach() } catch (e: Throwable) { LogStore.err("Cfg:tools", e) }   // (v1586) أدوات المركز: تنقية/ترقيم/متكلمين   // (v1585) موديل كشف اللغة في المركز (مش محرك)   // (v1536) فشل تسجيل أي محرك ما يوقفش التطبيق   // (v1497) كل محرك بيربط حالته (كوتة · هجرات الموديل) من عنده
        Stats.load = { p.getString("stats", "") ?: "" }
        Stats.save = { p.edit().putString("stats", it).apply() }
        migrate()
        try { KeyVault.attach(c.applicationContext) } catch (_: Exception) {}
        try { Backup.attach(c.applicationContext) } catch (_: Exception) {}   // (v215) نسخة احتياطية تلقائية لكل الإعدادات
        try { IconPacks.attach(c.applicationContext) } catch (e: Throwable) { LogStore.err("Cfg:iconpacks", e) }   // (v598 م3) باك الأيقونات المحفوظ
        
        try { Extras.load() } catch (_: Throwable) {}
        // (v1243) مرة واحدة: مدة باتش الصوت 45 ثانية بطلب صاحب التطبيق (القيمة القديمة 60 بتتبدّل؛ الاختيار اليدوي بعد كده بيفضل)
        if (!p.getBoolean("chunk45_v1243", false)) { p.edit().putBoolean("chunk45_v1243", true).putInt("chunk", 45).apply() }
    }
    /** هجرة لمرة واحدة: القيم النصية القديمة ("1" / "60") بتتحوّل لـ Boolean / Int. أسماء المفاتيح ما اتغيرتش. */
    private fun migrate() {
        if (CfgCodec.int(p.all["cfgv"], 0) >= CfgCodec.VERSION) return
        val e = p.edit()
        for (k in CfgCodec.BOOLS) { val v = p.all[k]; if (v is String) e.putBoolean(k, CfgCodec.bool(v, false)) }
        for (k in CfgCodec.INTS) { val v = p.all[k]; if (v is String) v.trim().toIntOrNull()?.let { e.putInt(k, it) } }
        for (k in CfgCodec.FLOATS) { val v = p.all[k]; if (v is String) v.trim().toFloatOrNull()?.let { e.putFloat(k, it) } }
        // (v999) أسلوب "+18" اتشال: أي قيمة محفوظة بيه — في قناة الأسلوب الحي (tone_style) أو قناة القالب (style) — بتتحوّل للافتراضي الجديد «تلقائي»
        for (k in listOf("tone_style", "style")) { val v = p.all[k]; if (v is String && v == "+18") e.putString(k, "تلقائي") }
        e.putInt("cfgv", CfgCodec.VERSION).apply()
    }
    fun str(k: String, d: String = ""): String {
        if (k == "lang" && str("lang_chosen", "") == "1") { try { val tc = I18n.translationCode(); if (tc != "ar") return I18n.nameOf(tc) } catch (_: Throwable) {} }   // (v1266) لغة الترجمة المختارة (مش عربي) هي الهدف
        return TrNorm.fix(k, CfgCodec.str(raw(k), d))
    }
    fun bool(k: String, d: Boolean) = CfgCodec.bool(raw(k), d)
    fun keys(k: String) = str(k).lines().map { it.trim() }.filter { it.length > 10 }
    fun int(k: String, d: Int) = CfgCodec.int(raw(k), d)
    /** (v1955) Float بنفس أمان bool/int — مفيش getFloat خام بعد كده */
    fun flt(k: String, d: Float) = CfgCodec.flt(raw(k), d)
    /** كتابة بالنوع الصح حسب المفتاح */
    /** (v551) مستمع الكتابة: مشغّل الموبايل في وضع المتحكّم بيستخدمه عشان يبعت الإعدادات المسموحة للتلفزيون */
    @Volatile var onPut: ((String, String) -> Unit)? = null
    fun put(k: String, v: String) {
        try { CheckLog.set(k, v) } catch (_: Throwable) {}   // (v1576) تشيك لوج: كل تعديل إعداد بيتسجل آليًا (القيم الحساسة بتتخبّى)
        try { onPut?.invoke(k, v) } catch (_: Throwable) {}
        val ov = tvOv
        if (ov != null && BrainRpc.allowed(k)) { ov[k] = v; return }   // (v727) تعديل التلفزيون: الكتابة للتلفزيون بس (اتبعتت فوق بالمستمع)
        val t = CfgCodec.typed(k, v); val e = p.edit()
        snap = snap.toMutableMap().apply { put(k, t) }   // (v458) اللقطة تتحدّث فورًا من غير انتظار المستمع
        when (t) { is Boolean -> e.putBoolean(k, t); is Int -> e.putInt(k, t); else -> e.putString(k, v) }
        e.apply()
    }

    fun snapshot(): Conf {
        val plug = EngineRegistry.current()
        val (main, rf0, bk0) = plug.keys.roles()
        val rf = rf0
        val bk = bk0
        return Conf(
            main, bk, plug.modelName(),
            str("lang", "فصحى"), str("style", "تلقائي"),
            int("chunk", 45).coerceIn(10, 600), int("ahead", 3).coerceIn(0, 50), int("atrack", 1).coerceAtLeast(1),
            emptyList() /* جدول الشخصيات اليدوي اتشال — الشخصيات بتتحلل تلقائيًا */, str("gloss"),
            true, true, true,   // (v229) تحليل الشخصيات · تصحيح الضمائر · ترجمة القالب: أوتوماتيك دايمًا (اتشال مفتاحهم من الإعدادات)
            1 /* (v141) طلب واحد لكل مفتاح */, bool("hitiming", false), true /* (v229) سد الفجوات أوتوماتيك دايمًا */,
            bool("soundtags", true), (try { EngineRegistry.vision()?.llm?.visionKeys() } catch (_: Throwable) { null }) ?: emptyList(), bool("prefine", true), rf, plug.defaultKeyMode   // (v1550) إصلاح ربط: نصيب البصري من المحرك البصري مش الحالي
        )
    }
}

class Unsupported(msg: String) : Exception(msg)
// ===== حارس اللغة: كشف جمل translated اللي مش بالعربي (لغة الأصل / إنجليزي) =====
object LangGuard {
    private fun letters(t: String) = t.count { Character.isLetter(it) }
    private fun arabic(t: String) = t.count { Character.isLetter(it) && Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC }
    /** true لو الترجمة المفروض عربي بس أغلب حروفها مش عربي */
    private val MIXED = Regex("[\\u0600-\\u06FF][A-Za-z]|[A-Za-z][\\u0600-\\u06FF]")
    /** حروف من كتابة غريبة (تايلاندي/صيني/سيريلي…) أو كلمة فيها عربي ولاتيني مدموجين = هلوسة من الموديل */
    private fun stray(t: String): Boolean {
        if (MIXED.containsMatchIn(t)) return true
        return t.any { c ->
            Character.isLetter(c) && Character.UnicodeScript.of(c.code).let {
                it != Character.UnicodeScript.ARABIC && it != Character.UnicodeScript.LATIN && it != Character.UnicodeScript.COMMON && it != Character.UnicodeScript.INHERITED
            }
        }
    }
    fun foreign(s: Sub): Boolean {
        if (s.isSound) return false
        if (stray(s.translated)) return true
        val l = letters(s.translated)
        if (l < 3) return false
        return arabic(s.translated) * 100 < l * 50
    }
    fun foreignOf(subs: List<Sub>): List<Sub> = subs.filter { foreign(it) }
}

// ===== تحليل الرد (نفس منطق الإنقاذ الجزئي في الأصل) =====
object Parse {
    fun json(text: String): JSONObject? {
        val clean = text.replace(Regex("```json\\n?"), "").replace(Regex("```\\n?"), "").trim()
        try { return JSONObject(clean) } catch (_: Exception) {}
        Regex("\\{[\\s\\S]*\\}").find(text)?.let { try { return JSONObject(it.value) } catch (_: Exception) {} }
        if (clean.contains("\"subtitles\"")) {
            val i = clean.lastIndexOf("},")
            if (i != -1) try { return JSONObject(clean.substring(0, i + 1) + "]}") } catch (_: Exception) {}
        }
        return null
    }
    private fun strs(a: JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { (a!!.opt(it) as? String)?.trim() }.filter { it.isNotEmpty() }
    /** ثواني من رقم أو نص: "12.5" / "01:23.5" / "1:02:03" (القديم كان بيقرا "01:23" كصفر فالجملة تظهر في أول المقطع) */
    fun sec(s: JSONObject, key: String, def: Double): Double {
        if (!s.has(key)) return def
        val v = s.opt(key)
        if (v is Number) return v.toDouble()
        val t = v?.toString()?.trim()?.replace(',', '.') ?: return def
        t.toDoubleOrNull()?.let { return it }
        val m = Regex("^(?:(\\d+):)?(\\d+):(\\d+(?:\\.\\d+)?)$").find(t) ?: return def
        return (m.groupValues[1].toIntOrNull() ?: 0) * 3600.0 + m.groupValues[2].toInt() * 60.0 + m.groupValues[3].toDouble()
    }
    /** (v2222) رقم الشخصية من جدول الدبلجة بيتخزن "C3"؛ وسوم الأجهزة (tv/radio…) بتفضل زي ما هي */
    private fun castTag(s: JSONObject): String {
        val t = s.optString("speaker_tag").trim()
        val n = s.optInt("speaker_id", 0)
        return if (n in 1..40 && t.lowercase() !in setOf("tv", "radio", "phone", "mic", "intercom", "loudspeaker", "crowd")) "C$n" else t
    }
    fun sub(s: JSONObject, off: Double): Sub {
        val orig = (s.optString("original").ifEmpty { s.optString("text") }).trim()
        val tr = (s.optString("translated").ifEmpty { s.optString("translation") }.ifEmpty { orig }).trim()
        val ad = s.optString("addressee").lowercase().let { if (it in listOf("male", "female", "plural")) it else "unknown" }
        val tg = s.optString("topic_gender").lowercase().let { if (it in listOf("male", "female", "plural")) it else "none" }
        return Subs.collapseSelfRepeat(Sub(
            off + sec(s, "start", 0.0), off + sec(s, "end", 1.0),
            orig, tr, when (s.optString("gender").lowercase()) { "female" -> "female"; "unknown" -> "unknown"; else -> "male" }, ad, tg,   // (v283) unknown = تفريغ أوفلاين: الصوت ما بيقولش الجنس، والمترجم يستنتجه من السياق بدل ما نفترض ذكر
            strs(s.optJSONArray("people")), strs(s.optJSONArray("places")), s.optBoolean("is_song", false), s.optBoolean("low_confidence", false), -1,
            s.optString("emotion").trim().lowercase(), s.optBoolean("overlap", false), castTag(s),
            s.optBoolean("is_continuation", false), s.optString("translated_en_pivot").trim(),
            s.optBoolean("faint", false), false,
            s.optBoolean("is_sound", false) || (tr.length >= 3 && tr.startsWith("[") && tr.endsWith("]") && !tr.contains(" - ")),
            "",
            s.optString("speaker_name").trim().replace(Regex("[\\r\\n:：]+"), " ").replace(Regex("\\s+"), " ").trim().take(24).let { if (it.equals("null", true) || it == "-" || it == "؟" || it == "?") "" else it }
        ))
    }
    fun subs(j: JSONObject, off: Double, maxEnd: Double): List<Sub> {
        val arr = j.optJSONArray("subtitles") ?: return emptyList()
        val all = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { sub(it, off) }
            // (v177) جملة end ≤ start (أو end ناقص) كانت بتتشال بالكامل؛ دلوقتي بنديها مدة على قد كلامها بدل ما نخسرها
            .map { if (it.end > it.start) it else it.copy(end = it.start + minOf(6.0, maxOf(1.2, 0.45 * maxOf(1, it.translated.trim().split(Regex("\\s+")).size)))) }
            .filter { it.original.isNotEmpty() && !(Subs.isMusicLabel(it) && !it.isSound) }
            .filter { Extras.deaf || !(it.isSound && it.translated.trim().let { t -> t.startsWith("[") && t.endsWith("]") }) }   // (v105) — (v162) وضع الصم بيسيبهم أوصاف الأصوات [موسيقى] [ضحك] مبقتش بتظهر
        val ok = Subs.joinDangling(all.filter { it.start < off + maxEnd + 1.0 }.map { if (it.end > off + maxEnd + 0.3) it.copy(end = off + maxEnd) else it }.filter { it.end > it.start })   // (v2222)
        if (ok.isEmpty() && all.isNotEmpty() && off > 1.0) {
            // الموديل ساعات بيرجّع أوقات مطلقة (من أول الفيديو) بدل نسبية لبداية المقطع → الجمل كانت بتتشال كلها والباتش يطلع ✅ فاضي
            val abs = all.map { it.copy(start = it.start - off, end = it.end - off) }
                .filter { it.start >= off - 2.0 && it.start < off + maxEnd + 1.0 }
            if (abs.isNotEmpty()) return abs
        }
        return ok
    }
}

// ===== مجالات زمنية (للمقاطع المترجمة) =====
class Ranges {
    private val r = ArrayList<DoubleArray>()
    @Synchronized fun add(s: Double, e: Double) {
        if (e <= s) return
        r.add(doubleArrayOf(s, e)); r.sortBy { it[0] }
        val m = ArrayList<DoubleArray>()
        for (x in r) {
            if (m.isNotEmpty() && x[0] <= m.last()[1] + 0.05) { if (x[1] > m.last()[1]) m.last()[1] = x[1] } else m.add(doubleArrayOf(x[0], x[1]))
        }
        r.clear(); r.addAll(m)
    }
    @Synchronized fun covers(s: Double, e: Double) = r.any { it[0] <= s + 0.05 && it[1] >= e - 0.05 }
    /** (v1065) أول نقطة >= from مش مغطّاة (بحد أقصى to). to لو كله مغطّى */
    @Synchronized fun nextGap(from: Double, to: Double): Double {
        var p = from
        for (x in r) { if (x[1] <= p + 0.05) continue; if (x[0] <= p + 0.05) p = x[1] else break }
        return minOf(p, to)
    }
    /** (v1065) نهاية المنطقة الفاضية اللي بتبدأ عند from = بداية أول مجال مترجم بعدها (أو to) */
    @Synchronized fun gapEnd(from: Double, to: Double): Double {
        for (x in r) if (x[0] > from + 0.05) return minOf(x[0], to)
        return to
    }
    @Synchronized fun list(): List<DoubleArray> = r.map { it.copyOf() }
    @Synchronized fun total(): Double = r.sumOf { it[1] - it[0] }
    @Synchronized fun clear() = r.clear()
    /** يشيل مجال زمني من المجالات المترجمة (لإعادة الترجمة) */
    @Synchronized fun remove(s: Double, e: Double) {
        val m = ArrayList<DoubleArray>()
        for (x in r) {
            if (x[1] <= s || x[0] >= e) { m.add(x); continue }
            if (x[0] < s) m.add(doubleArrayOf(x[0], s))
            if (x[1] > e) m.add(doubleArrayOf(e, x[1]))
        }
        r.clear(); r.addAll(m)
    }
}

// ===== سياق الحوار السابق + إزالة التكرار + الدمج + تقسيم الجمل الطويلة (منقولة من الأصل) =====
object Subs {
    fun prevContext(all: List<Sub>, before: Double): String {
        val last = all.filter { it.start < before }.takeLast(20)
        // (v140) المقاطع بتتبعت بالتوازي: المقطع اللي قبل الحالي ممكن يكون لسه بيتترجم، فالسياق بيبقى من بعيد — لازم الموديل يعرف ده بدل ما يفترض إنه متصل
        val gapSec = if (last.isEmpty()) 0.0 else before - last.maxOf { it.end }
        val note = if (gapSec > 12.0) "⚠ السياق ده قديم: بينه وبين بداية المقطع الحالي حوالي ${Math.round(gapSec)} ثانية لسه ماترجمتش — ماتفترضش إن أول جملة في المقطع استكمال مباشر ليه إلا لو الكلام نفسه بيدل على كده.\n" else ""
        return note + last.joinToString("\n") { s ->
            val g = when (s.gender) { "female" -> "أنثى"; "unknown" -> "غير محدد"; else -> "ذكر" }
            val a = if (s.addressee != "unknown") s.addressee else "-"
            val tg = if (s.topicGender != "none") s.topicGender else "-"
            val names = if (s.people.isNotEmpty()) " | أسماء مذكورة: " + s.people.joinToString("، ") else ""
            val orig = if (s.original.isNotEmpty()) "\n  [أصلي] ${s.original}" else ""
            "- [متكلم:$g | مخاطَب:$a | غايب مذكور:$tg$names] ${s.translated.ifEmpty { s.original }}$orig"
        }
    }
    private fun norm(t: String) = t.replace(Regex("[\\s.,!?؟،«»\"']"), "").trim()
    /** (v150) جملة أصلها مجرد علامات ترقيم («...») وليها ترجمة = تأليف على صمت — بتتشال */
    private fun emptyOrig(s: Sub) = !s.isSound && !s.isSong && s.original.isNotBlank() && s.original.none { it.isLetterOrDigit() }
    /** (v181) بيحسب الشخصيات الأساسية (الاسم اتكرر MAIN_MIN مرات فأكتر) */
    fun refreshMain(l: List<Sub>) {
        val cnt = HashMap<String, Int>()
        for (s in l) if (!s.isSound && s.speakerName.isNotBlank()) cnt.merge(s.speakerName, 1, Int::plus)
        Extras.mainNames = cnt.filter { it.value >= Extras.MAIN_MIN }.keys.toSet()
    }

    fun dedup(subs0: List<Sub>): List<Sub> {
        val subs = if (subs0.any { emptyOrig(it) }) subs0.filter { !emptyOrig(it) } else subs0
        if (subs.size < 2) return subs
        val sorted = subs.sortedWith(compareBy({ it.start }, { it.end }))
        val res = ArrayList<Sub>()
        for (cur in sorted) {
            var merged = false
            var back = 1
            while (back <= 6 && res.size - back >= 0) {
                val prev = res[res.size - back]
                val overlaps = cur.start < prev.end - 0.15 && cur.end > prev.start - 0.15
                val similar = norm(cur.original) == norm(prev.original) ||
                    (cur.translated.isNotEmpty() && prev.translated.isNotEmpty() && norm(cur.translated) == norm(prev.translated))
                val sameSpot = cur.chunk != prev.chunk || Math.abs(cur.start - prev.start) < 1.5
                if (overlaps && similar && sameSpot && cur.faint == prev.faint) { res[res.size - back] = cur; merged = true; break }
                back++
            }
            if (!merged) res.add(cur)
        }
        return dropLoops(dropEchoes(dropContained(res)))
    }

    // ===== (v111) تكرار الجملة =====
    private val SENT_SPLIT = Regex("(?<=[.!?؟。！？…])\\s*")
    private fun collapseText(t: String): String {
        val x = t.trim()
        if (x.length < 14) return t
        // 1) نفس النص مكتوب مرتين ورا بعض من غير ترقيم: «X X»
        val w = x.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (w.size >= 4 && w.size % 2 == 0) {
            val h = w.size / 2
            if (norm(w.subList(0, h).joinToString(" ")) == norm(w.subList(h, w.size).joinToString(" ")) && norm(w.subList(0, h).joinToString(" ")).length >= 6)
                return w.subList(0, h).joinToString(" ")
        }
        // 2) جملة طويلة اتكررت جوه نفس النص (الموديل بيكرر آخر جملة قالها)
        val parts = x.split(SENT_SPLIT).filter { it.isNotBlank() }
        if (parts.size < 2) return t
        val seen = HashSet<String>(); val out = ArrayList<String>()
        for (p in parts) {
            val n = norm(p)
            if (n.length >= 6 && !seen.add(n)) continue
            out.add(p.trim())
        }
        return if (out.size == parts.size) t else out.joinToString(" ")
    }
    /** الجملة الواحدة اللي الأصل/الترجمة بتاعها فيه نفس الكلام مرتين (الموديل كرر نفسه) — بتتشال النسخة الزيادة */
    fun collapseSelfRepeat(s: Sub): Sub {
        val o = collapseText(s.original); val t = collapseText(s.translated)
        return if (o == s.original && t == s.translated) s else s.copy(original = o, translated = t)
    }

    const val ECHO_WIN = 40.0
    private fun echoMatch(a: Sub, b: Sub): Boolean {
        if (a.isSound || b.isSound || a.isSong || b.isSong || a.faint != b.faint) return false
        val dt = b.start - a.start
        if (dt < 0 || dt > ECHO_WIN) return false
        val ta = norm(a.translated); val tb = norm(b.translated)
        val oa = norm(a.original); val ob = norm(b.original)
        if (a.chunk >= 0 && a.chunk == b.chunk) return dt <= 8.0 && ta.length >= 10 && ta == tb   // نفس الرد كرر السطر
        val origSim = oa.length >= 4 && ob.length >= 4 && dice(oa, ob) >= 0.8
        val trSim = ta.length >= 6 && tb.length >= 6 && dice(ta, tb) >= 0.85
        return origSim || trSim
    }
    private fun echoStrong(a: Sub, b: Sub): Boolean =
        maxOf(norm(a.translated).length, norm(b.translated).length) >= 14 || minOf(norm(a.original).length, norm(b.original).length) >= 10 ||
            // نسخة سدّ الفجوة («…») قريبة (<= 10ث) من نفس الجملة = صدى مؤكد حتى لو قصيرة
            ((a.chunk == -2 || b.chunk == -2) && b.start - a.start <= 10.0 && minOf(norm(a.translated).length, norm(b.translated).length) >= 6)

    /** نفس الجملة ظهرت مرتين بتوقيتين مختلفين (بتحصل لما الموديل يقدّم جملة عن مكانها الحقيقي فيتسد مكانها الصح بعدين):
     *  النسخة المتأخرة هي اللي في مكانها الصح فبنشيل المبكرة. الجمل القصيرة ما بتتشالش إلا لو جارتها اتكررت معاها (تتابع). الأغاني مستثناة (الكورَس بيتكرر عادي). */
    fun dropEchoes(l: List<Sub>): List<Sub> {
        if (l.size < 2) return l
        val sorted = l.sortedWith(compareBy({ it.start }, { it.end }))
        val pairs = HashMap<Int, ArrayList<Int>>()
        for (i in sorted.indices) {
            var j = i + 1
            while (j < sorted.size && sorted[j].start - sorted[i].start <= ECHO_WIN) {
                if (echoMatch(sorted[i], sorted[j])) pairs.getOrPut(i) { ArrayList() }.add(j)
                j++
            }
        }
        if (pairs.isEmpty()) return l
        val drop = BooleanArray(sorted.size)
        for ((i, js) in pairs) {
            for (j in js) {
                val strong = echoStrong(sorted[i], sorted[j])
                val run = (pairs[i - 1]?.contains(j - 1) == true) || (pairs[i + 1]?.contains(j + 1) == true)
                if (strong || run) { drop[i] = true; break }
            }
        }
        return sorted.filterIndexed { idx, _ -> !drop[idx] }
    }

    /** جملة نصها جزء من جملة تانية فوقها في نفس الوقت (نفس السطر اتكرر بتوقيت مختلف) — الأقصر بتتشال */
    private fun dropContained(l: List<Sub>): List<Sub> {
        if (l.size < 2) return l
        val drop = BooleanArray(l.size)
        for (a in l.indices) {
            val s = l[a]; if (s.isSound) continue
            val ns = norm(s.translated); if (ns.length < 6) continue
            val dur = maxOf(0.1, s.end - s.start)
            for (b in maxOf(0, a - 6)..minOf(l.size - 1, a + 6)) {
                if (b == a || drop[b]) continue
                val o = l[b]
                if (o.isSound || o.isSong != s.isSong || o.faint != s.faint) continue
                val no = norm(o.translated)
                if (no.length < ns.length + 4 || !no.contains(ns)) continue
                val ov = minOf(s.end, o.end) - maxOf(s.start, o.start)
                if (ov >= 0.6 * dur) { drop[a] = true; break }
            }
        }
        return l.filterIndexed { i, _ -> !drop[i] }
    }

    /** حلقة هلوسة: نفس الجملة (10 حروف+) 4 مرات ورا بعض ملزوقين = الموديل علق على مقطع موسيقى/ضوضاء — بيفضل الأول بس */
    const val LOOP_MIN_RUN = 4
    private fun dropLoops(l: List<Sub>): List<Sub> {
        if (l.size < LOOP_MIN_RUN) return l
        val drop = BooleanArray(l.size)
        var i = 0
        while (i < l.size) {
            val n0 = norm(l[i].translated)
            if (l[i].isSound || n0.length < 10) { i++; continue }
            var j = i
            while (j + 1 < l.size && !l[j + 1].isSound && norm(l[j + 1].translated) == n0 && l[j + 1].start - l[j].end <= 0.3) j++
            if (j - i + 1 >= LOOP_MIN_RUN) for (k in i + 1..j) drop[k] = true
            i = j + 1
        }
        return l.filterIndexed { idx, _ -> !drop[idx] }
    }
    private fun words(t: String) = t.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
    // (v2237) جملة النفي المقسومة: «ليس لدينا» + «لدينا مشكلة» ← «ليس لدينا مشكلة»
    private val NEG = setOf("ليس", "ليست", "لسنا", "لست", "لا", "لم", "لن", "مش", "مفيش")
    private val NEG_OPEN = setOf("ليس", "ليست", "لم", "لن")   // عمرها ما تقفل جملة
    private val NEG_HOLD = setOf("لدينا", "لدي", "لديك", "لديه", "لديهم", "عندنا", "عندي", "هناك", "لنا", "لي")
    private fun bare(w: String) = w.replace(Regex("[^\\p{L}]"), "")
    private fun glueNegation(p: Sub, c: Sub, gap: Double): Sub? {
        if (gap < -0.5 || gap > 0.6 || p.isSound || c.isSound || p.isSong || c.isSong) return null
        if (p.gender != c.gender || p.speakerTag != c.speakerTag) return null
        val end = p.translated.trim()
        if (Regex("(?<![.…])[.!?؟]$").containsMatchIn(end)) return null
        val a = end.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val b = c.translated.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (a.isEmpty() || b.isEmpty() || a.size + b.size > 20) return null
        if (a.takeLast(4).none { bare(it) in NEG }) return null
        var k = minOf(3, a.size, b.size)
        while (k > 0 && a.takeLast(k).map { bare(it) } != b.take(k).map { bare(it) }) k--
        val last = bare(a.last())
        val open = last in NEG_OPEN || (a.size >= 2 && bare(a[a.size - 2]) in NEG && last in NEG_HOLD)
        if (k == 0 && !open) return null
        val head = a.joinToString(" ").trimEnd('.', '…', '،', ',')
        return p.copy(end = maxOf(p.end, c.end), original = "${p.original} ${c.original}".trim(), translated = (head + " " + b.drop(k).joinToString(" ")).trim())
    }

    fun merge(subs: List<Sub>): List<Sub> {
        if (subs.size < 2) return subs
        val sorted = subs.sortedBy { it.start }
        val res = arrayListOf(sorted[0])
        for (i in 1 until sorted.size) {
            val cur = sorted[i]; val prev = res.last()
            val gap = cur.start - prev.end
            val pw = words(prev.original); val cw = words(cur.original)
            val same = prev.gender == cur.gender && prev.addressee == cur.addressee && prev.topicGender == cur.topicGender && !(prev.speakerName.isNotBlank() && cur.speakerName.isNotBlank() && prev.speakerName != cur.speakerName) && (prev.speakerTag == cur.speakerTag || DubCast.number(cur.speakerTag) == 0)
            val glued = glueNegation(prev, cur, gap)
            if (glued != null) res[res.size - 1] = glued
            else if (gap >= 0 && gap < 0.5 && same && prev.isSong == cur.isSong && pw <= 6 && cw <= 6 && pw + cw <= 10 &&
                !prev.lowConf && !cur.lowConf && !Regex("[.!؟?]\\s*$").containsMatchIn(prev.original.trim()) && !prev.translated.startsWith("«") && !cur.translated.startsWith("«") && !prev.isSound && !cur.isSound) {
                res[res.size - 1] = prev.copy(end = cur.end, original = "${prev.original} ${cur.original}".trim(), translated = "${prev.translated} ${cur.translated}".trim())
            } else res.add(cur)
        }
        // جملة قصيرة جدًا (< 0.6ث) ملزوقة في اللي قبلها ونفس المتحدث: بتتدمج بدل ما تظهر وتختفي في لحظة
        val out = ArrayList<Sub>()
        for (s in res) {
            val p = out.lastOrNull()
            if (p != null && s.end - s.start < 0.6 && s.start - p.end >= -0.05 && s.start - p.end <= 0.35 && p.gender == s.gender && p.addressee == s.addressee && !(p.speakerName.isNotBlank() && s.speakerName.isNotBlank() && p.speakerName != s.speakerName) &&
                p.isSong == s.isSong && !p.isSound && !s.isSound && !p.translated.startsWith("«") && !s.translated.startsWith("«") && words(p.translated) + words(s.translated) <= 20 && (p.speakerTag == s.speakerTag || DubCast.number(s.speakerTag) == 0)) {
                out[out.size - 1] = p.copy(end = s.end, original = "${p.original} ${s.original}".trim(), translated = "${p.translated} ${s.translated}".trim())
            } else out.add(s)
        }
        return unifyOverlaps(out)
    }

    // ===== متحدثين في نفس الوقت =====
    const val UNIFY_MAX_SEC = 9.0
    private fun otherSpeaker(a: Sub, b: Sub): Boolean {
        val ta = a.speakerTag.trim(); val tb = b.speakerTag.trim()
        if (ta.isNotEmpty() && tb.isNotEmpty() && ta != tb) return true
        if (a.speakerName.isNotBlank() && b.speakerName.isNotBlank() && a.speakerName != b.speakerName) return true
        return a.overlap || b.overlap || a.gender != b.gender
    }
    private fun ovLen(a: Sub, b: Sub) = minOf(a.end, b.end) - maxOf(a.start, b.start)
    /** جملتين لشخصين مختلفين بيتكلموا فوق بعض: الاتنين ياخدوا نفس التوقيت (من بداية أول واحد لنهاية آخر واحد)،
     *  فيظهروا مع بعض طول المدة دي بدل ما الأول يظهر لوحده وبعدين التاني يدخل وبعدين الأول يختفي.
     *  بيغيّر التوقيت بس — العدد والترتيب زي ما هم. */
    fun unifyOverlaps(l: List<Sub>): List<Sub> {
        if (l.size < 2) return l
        val res = l.toMutableList()
        val idx = l.indices.sortedBy { l[it].start }
        val used = BooleanArray(l.size)
        for (i in idx.indices) {
            val f = idx[i]
            if (used[f] || l[f].isSound || l[f].faint) continue
            val mem = arrayListOf(f); var lo = l[f].start; var hi = l[f].end
            var j = i + 1
            while (j < idx.size && mem.size < 3) {
                val k = idx[j]; val b = l[k]
                if (b.start >= hi - 0.05) break
                if (!used[k] && !b.isSound && !b.faint) {
                    val ok = mem.any { m ->
                        val a = l[m]
                        val shorter = minOf(a.end - a.start, b.end - b.start)
                        val flagged = a.overlap || b.overlap
                        val need = if (flagged) minOf(0.3, 0.5 * shorter) else maxOf(0.6, 0.5 * shorter)
                        otherSpeaker(a, b) && ovLen(a, b) >= need
                    }
                    if (ok && maxOf(hi, b.end) - minOf(lo, b.start) <= UNIFY_MAX_SEC) { mem.add(k); lo = minOf(lo, b.start); hi = maxOf(hi, b.end) }
                }
                j++
            }
            if (mem.size > 1) for (m in mem) { used[m] = true; res[m] = l[m].copy(start = lo, end = hi) }
        }
        return res
    }

    // ===== منطقة التداخل بين المقاطع (الـ OVERLAP) =====
    private fun coversMost(n: Sub, o: Sub): Boolean = ovLen(n, o) >= 0.4 * maxOf(0.1, minOf(n.end - n.start, o.end - o.start))
    /** جملة من المقطع الجديد وقعت قبل بدايته الحقيقية (في ذيل المقطع اللي قبله) وفوق جملة اتترجمت قبل كده = بتتشال.
     *  المنطقة دي ملك المقطع السابق؛ الجديد كان بيطلّع نفس الكلام بصياغة/توقيت مختلف فيظهر مكرر نص ثانية. */
    fun dropOverlapZone(fresh: List<Sub>, existing: List<Sub>, rawStart: Double): List<Sub> {
        if (existing.isEmpty()) return fresh
        return fresh.filter { n ->
            if (n.isSound || (n.start + n.end) / 2 >= rawStart) true
            else existing.none { o -> !o.isSound && coversMost(n, o) }
        }
    }
    /** (v1376) جملة جديدة ركبت حد البداية (بدأت قبل rawStart بس منتصفها بعده) وغطّت جملة قديمة نصها بادئة من نصها: القديمة نسخة مقطوعة منها عند حد الباتش (زي «لو مليت من نفسك» المقطوعة جنب الكاملة) — القديمة بتتشال بدل ما يظهروا الاتنين متداخلين */
    fun straddlerCovers(n: Sub, o: Sub, rawStart: Double): Boolean {
        if (n.isSound || o.isSound || n.start >= rawStart - 0.05 || (n.start + n.end) / 2 < rawStart) return false
        if (!coversMost(n, o)) return false
        val a = norm(n.original); val b = norm(o.original)
        return b.length >= 6 && a.startsWith(b) || a.length >= 6 && b.startsWith(a)
    }
    /** عكس اللي فوق: مقطع لاحق خلّص قبل السابق، فجمله اللي في ذيل المقطع الحالي (قبل rawEnd) وفوق جمل جديدة بتتشال */
    fun inMyZone(o: Sub, mine: List<Sub>, i: Int, rawEnd: Double): Boolean =
        o.chunk > i && !o.isSound && (o.start + o.end) / 2 < rawEnd && mine.any { n -> !n.isSound && coversMost(n, o) }

    private val PUNCT_END = Regex("[،,.؟?!:;؛…][\"'»)\\]]*$")
    /** يقسّم النص لـ n جزء: القطع بيفضّل علامة ترقيم قريبة (±3 كلمات) من النقطة المثالية بدل القطع الأعمى بعدد الكلمات */
    private fun splitN(text: String, n: Int): List<String> {
        val w = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (n <= 1 || w.size <= 1) return listOf(text.trim())
        val total = w.size
        val cuts = arrayListOf(0)
        for (k in 1 until n) {
            val prev = cuts.last()
            val ideal = Math.round(total.toDouble() * k / n).toInt()
            var best = ideal; var bd = Int.MAX_VALUE
            for (c in maxOf(prev + 1, ideal - 3)..minOf(total - 1, ideal + 3)) {
                if (PUNCT_END.containsMatchIn(w[c - 1])) { val d = Math.abs(c - ideal); if (d < bd) { best = c; bd = d } }
            }
            best = minOf(maxOf(best, prev + 1), total - (n - k))
            if (best <= prev) break
            cuts.add(best)
        }
        cuts.add(total)
        val parts = ArrayList<String>()
        for (q in 0 until cuts.size - 1) parts.add(w.subList(cuts[q], cuts[q + 1]).joinToString(" "))
        while (parts.size < n) parts.add("")
        return parts
    }

    // ----- سطور "موسيقى" اللي النموذج بيكتبها رغم المنع: (تشغيل الموسيقى) [Music] ♪ -----
    private val MUSIC_RE = Regex("^[\\s(\\[{«\"'♪♫🎵🎶*–—-]*(?:(?:تشغيل|يتم تشغيل|صوت|تعزف|عزف)\\s+)?(?:الموسيقى|موسيقى|موسيقي|music|musik|müzik)?[\\s♪♫🎵🎶]*[\\s)\\]}»\"'♪♫🎵🎶.*–—-]*$", RegexOption.IGNORE_CASE)
    private val MUSIC_WORD = Regex("(موسيق|music|musik|müzik|♪|♫|🎵|🎶)", RegexOption.IGNORE_CASE)
    private fun musicish(t0: String): Boolean { val t = t0.trim(); return t.isNotEmpty() && t.length <= 30 && MUSIC_RE.matches(t) && MUSIC_WORD.containsMatchIn(t) }
    private fun bracketed(t: String) = t.any { it in "([{«♪♫*" } || t.contains("🎵") || t.contains("🎶")
    /** سطر تسمية موسيقى بس (مش كلام): بين أقواس/♪، أو الأصل والترجمة الاتنين كلمة موسيقى */
    fun isMusicLabel(s: Sub): Boolean {
        val o = s.original; val t = s.translated
        return (musicish(o) && bracketed(o)) || (musicish(t) && bracketed(t)) || (musicish(o) && musicish(t))
    }

    // ----- توحيد ترجمة السطور المتكررة في الأغاني (الكورَس): كل مقطع كان بيترجم نفس السطر بصيغة مختلفة -----
    private fun normH(t: String) = t.lowercase().replace(Regex("[\\s.,!?؟،«»\"'()\\-–—…]"), "")
    fun dice(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.length < 2 || b.length < 2) return 0.0
        val m = HashMap<String, Int>()
        for (i in 0 until a.length - 1) m.merge(a.substring(i, i + 2), 1, Int::plus)
        var hit = 0
        for (i in 0 until b.length - 1) { val g = b.substring(i, i + 2); val c = m[g] ?: 0; if (c > 0) { hit++; m[g] = c - 1 } }
        return 2.0 * hit / (a.length + b.length - 2)
    }
    fun harmonize(fresh: List<Sub>, existing: List<Sub>): List<Sub> {
        val pool = existing.filter { it.isSong && it.original.isNotBlank() && it.translated.isNotBlank() && normH(it.original).length >= 12 }
            .map { it to normH(it.original) }
        if (pool.isEmpty()) return fresh
        return fresh.map { n ->
            if (!n.isSong || n.translated.isBlank() || n.translated.contains('\n')) return@map n
            val no = normH(n.original); if (no.length < 12) return@map n
            val votes = HashMap<String, IntArray>()   // الترجمة -> [عدد، أبكر بداية*1000]
            for ((p, po) in pool) {
                if (p.start < n.end && p.end > n.start) continue
                if (dice(no, po) < 0.85) continue
                val base = p.translated.removePrefix("«").removeSuffix("»").trim()
                val v = votes.getOrPut(base) { intArrayOf(0, Int.MAX_VALUE) }
                v[0]++; v[1] = minOf(v[1], (p.start * 1000).toInt())
            }
            if (votes.isEmpty()) return@map n
            val win = votes.entries.sortedWith(compareBy({ -it.value[0] }, { it.value[1] })).first().key
            n.copy(translated = if (n.translated.startsWith("«")) "«$win»" else win)
        }
    }
    const val MIN_PART_SEC = 1.0
    /** تقسيم الجملة الطويلة لأجزاء: عدد الأجزاء مايزيدش عن اللي وقت الجملة يسمح بيه (كل جزء ≥ 1ث)، والجزء مابيبقاش فاضي أبدًا
     *  (القديم كان بيحط الجملة كلها في الجزء الفاضي، فتظهر لحظة وتختفي) */
    fun splitLong(sub: Sub, maxWords: Int = 14): List<Sub> {
        val ow = words(sub.original); val tw = words(sub.translated)
        val basis = if (sub.translated.isBlank()) ow else tw
        if (basis <= maxWords) return listOf(sub)
        val dur = maxOf(0.01, sub.end - sub.start)
        var n = maxOf(2, Math.ceil(basis.toDouble() / maxWords).toInt())
        n = minOf(n, maxOf(1, Math.floor(dur / MIN_PART_SEC).toInt()), basis)
        if (n <= 1) return listOf(sub)
        val op = splitN(sub.original, n); val tp = splitN(sub.translated, n)
        val weights = (0 until n).map { maxOf(1, (tp.getOrNull(it)?.takeIf { s -> s.isNotEmpty() } ?: op.getOrNull(it) ?: "").length).toDouble() }
        val tot = weights.sum()
        val sh = weights.map { it / tot * dur }.toMutableList()
        val minS = minOf(MIN_PART_SEC, dur / n)
        val low = sh.indices.filter { sh[it] < minS }
        if (low.isNotEmpty()) {
            val rest = sh.indices.filter { it !in low }
            if (rest.isNotEmpty()) {
                val restTot = rest.sumOf { sh[it] }; val avail = dur - low.size * minS
                for (k in rest) sh[k] = if (restTot > 0) sh[k] / restTot * avail else avail / rest.size
            }
            for (k in low) sh[k] = minS
        }
        val res = ArrayList<Sub>()
        var cursor = sub.start
        for (i in 0 until n) {
            val o = op.getOrNull(i) ?: ""; val t = tp.getOrNull(i) ?: ""
            if (o.isEmpty() && t.isEmpty()) continue
            val e0 = if (i == n - 1) sub.end else minOf(sub.end, cursor + sh[i])
            res.add(sub.copy(start = cursor, end = e0, original = o.ifEmpty { sub.original }, translated = t))
            cursor = e0
        }
        return if (res.isEmpty()) listOf(sub) else res
    }
    /** إعداد واحد للتقسيم (الإعدادات ← العرض ← تقسيم الجمل): مطفي = الجملة تظهر كاملة من أول الكلام لآخره */
    @Volatile var splitEnabled = false
    fun splitAll(l: List<Sub>): List<Sub> = if (splitEnabled) l.flatMap { splitLong(it) } else l

    /** الموديل ساعات بيدّي جملة قصيرة مدة طويلة جدًا (18ث لسطر غنائي) فتفضل ظاهرة والمتكلم سكت — بنقصّرها على قد كلامها */
    fun maxDurFor(s: Sub): Double {
        val w = maxOf(words(s.translated), words(s.original))
        return maxOf(3.0, w * 0.7 + 1.5)
    }
    fun capPace(s: Sub): Sub {
        val m = maxDurFor(s)
        return if (s.end - s.start > m + 0.3) s.copy(end = s.start + m) else s
    }

    /** (v469) محسّن قراءة الترجمة: سطر أطول من 42 حرف بيتقسم على أجزاء (كل جزء ≤ 42 حرف) والتوقيت بيتعاد توزيعه خطيًا على قد طول كل جزء — بيُطبق على نسخة الحفظ */
    fun readability(s: Sub): List<Sub> {
        if (s.isSound || s.isSong) return listOf(s)
        val t = s.translated.trim()
        if (t.length <= 42) return listOf(s)
        val dur = maxOf(0.1, s.end - s.start)
        var n = Math.ceil(t.length / 42.0).toInt()
        n = minOf(n, maxOf(1, Math.floor(dur / 0.9).toInt()), maxOf(1, words(t)))
        if (n <= 1) return listOf(s)
        val tp = splitN(t, n); val op = splitN(s.original, n)
        val weights = (0 until n).map { maxOf(1, (tp.getOrNull(it) ?: "").length).toDouble() }
        val tot = weights.sum()
        val res = ArrayList<Sub>(); var cursor = s.start
        for (i2 in 0 until n) {
            val tt = tp.getOrNull(i2) ?: ""; val oo = op.getOrNull(i2) ?: ""
            if (tt.isEmpty() && oo.isEmpty()) continue
            val e0 = if (i2 == n - 1) s.end else minOf(s.end, cursor + weights[i2] / tot * dur)
            res.add(s.copy(start = cursor, end = e0, original = oo.ifEmpty { s.original }, translated = tt))
            cursor = e0
        }
        return if (res.size <= 1) listOf(s) else res
    }
    fun readabilityAll(l: List<Sub>): List<Sub> = l.flatMap { readability(it) }

    private val CJK = Regex("[\\u3040-\\u30FF\\u3400-\\u9FFF\\uAC00-\\uD7AF]")
    /** (v2210) نسخ محفوظة قديمة اتقطّعت فيها الجملة حتت والأصل الياباني/الصيني/الكوري متكرر على كل حتة — بتتلزق تاني */
    fun rejoinSplit(l: List<Sub>): List<Sub> {
        val out = ArrayList<Sub>()
        for (s in l) {
            val p = out.lastOrNull()
            if (p != null && !s.isSound && !s.isSong && p.original == s.original && CJK.containsMatchIn(s.original) &&
                p.chunk == s.chunk && p.speakerTag == s.speakerTag && Math.abs(s.start - p.end) <= 0.05 && s.end - p.start <= 20.0) {
                out[out.size - 1] = p.copy(end = s.end, translated = (p.translated + " " + s.translated).trim())
            } else out.add(s)
        }
        return joinDangling(out)
    }

    /** (v2222) جملة خلصت على حرف جر/أداة («… في» + «البيت») بتتلزق في اللي بعدها */
    private val DANGLING = setOf("في", "من", "على", "الى", "إلى", "عن", "مع", "و", "أو", "او", "ثم", "لأن", "لان", "عشان", "إن", "أن", "ال", "بتاع", "بتاعة", "حتى", "بين",
        "in", "of", "to", "the", "a", "an", "and", "or", "with", "for")
    private fun dangling(t: String): Boolean {
        val x = t.trim().trimEnd('،', ',', 'ـ')
        if (x.isEmpty() || x.last() in ".؟?!…»") return false
        return x.substringAfterLast(' ').filter { it !in '\u064B'..'\u0652' }.lowercase() in DANGLING
    }
    fun joinDangling(l: List<Sub>): List<Sub> {
        val out = ArrayList<Sub>()
        for (s in l) {
            val p = out.lastOrNull()
            if (p != null && !p.isSong && !s.isSong && !p.isSound && !s.isSound && p.chunk == s.chunk && p.speakerTag == s.speakerTag &&
                s.start - p.end in -0.05..1.0 && s.end - p.start <= 20.0 && dangling(p.translated)) {
                out[out.size - 1] = p.copy(end = s.end, original = (p.original + " " + s.original).trim(), translated = (p.translated.trim().trimEnd('ـ') + " " + s.translated.trim()).trim())
            } else out.add(s)
        }
        return out
    }
}
