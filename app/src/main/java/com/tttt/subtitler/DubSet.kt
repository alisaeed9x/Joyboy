package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * (v2155) المالك الوحيد لإعدادات الدبلجة ومكتبة الشخصيات — خطة الدبلجة v1.1 القسم ٢ و١١.
 *
 * قواعد المشروع اللي بنمشي عليها هنا:
 *  - مفتاح واحد = مالك واحد: كل مفاتيح dub_* بتتكتب وتتقرا من المكان ده بس (مفيش Cfg.put لدبلجة برّه الملف).
 *  - قرار المزامنة: إعدادات الدبلجة ما بتتزامنش مع التلفزيون (التلفزيون مالوش دبلجة) وما بتدخلش البروفايل —
 *    يعني مفيش إضافة في TrPure.syncDenyReason ولا في TrProfile، ومفيش مفتاح جديد بيتكتب من غير ما يتقرا.
 *  - مكتبة الشخصيات بتتخزن بالهاش بس (مفيش رابط ولا اسم فيديو في الإعدادات) — الخصوصية والقسم ٤.
 */
object DubSet {
    /** الدبلجة شغالة دلوقتي (ذاكرة بس) — برومبت الترجمة بيقراها */
    @Volatile var live = false

    /** إضافة على برومبت الترجمة وقت الدبلجة: تشكيل كامل + متكلم لكل سطر + الحالة الشعورية */
    fun promptBlock(): String = if (!live) "" else "\n\nDUBBING MODE (the translation will be spoken aloud by voice actors):\n" +
        "- If the target language is Arabic, write every translation value with FULL tashkeel (harakat, sukun, shadda, tanween) on every word. Never add tashkeel to the original text.\n" +
        "- Use clear, complete sentences that are easy to say, punctuated (، . ؟ !), short enough to be spoken inside their time window.\n" +
        "- One speaker per subtitle. Never put two people's words in one line. When people overlap, output separate subtitles with their own times, overlap=true and a different speaker_tag.\n" +
        "- start and end must tightly fit the words of that speaker.\n" +
        "- Where an emotion field is requested, say HOW it is spoken, exactly one of: neutral, happy, excited, sad, cry, angry, shout, fear, surprise, whisper, tender, sarcastic, serious (this list replaces any earlier list).\n"
    // ===== مفاتيح الإعدادات =====
    private const val K_MODE = "dub_mode"          // online | offline
    private const val K_TRANS = "dub_trans"        // معرّف محرك الترجمة (فاضي = المحرك الحالي)
    private const val K_RETRANS = "dub_retrans"    // 0 = استخدم المترجم الموجود في الجمل، 1 = ترجم تاني بالمحرك المختار
    private const val K_TASHK = "dub_tashkeel"     // cloud | none
    private const val K_TTS = "dub_tts"            // tinyvoca | android
    private const val K_SEP = "dub_sep"            // duck | model
    private const val K_DUCK = "dub_duck"          // نسبة صوت الفيديو وقت الكلام (0–100)
    private const val K_SYNC = "dub_sync"          // مرونة المزامنة (0–100): قد إيه نسمح بمد النافذة
    private const val K_SPK = "dub_spk"            // مكتبة الشخصيات (هاش الفيديو ← الأصوات)
    private const val K_ON = "dub_on"              // آخر حالة للزرار (معلومة عرض بس)

    const val MODE_ONLINE = "online"
    const val MODE_OFFLINE = "offline"
    const val TASHK_CLOUD = "cloud"
    const val TASHK_NONE = "none"
    const val TASHK_LOCAL = "local"
    const val TTS_TINY = "tinyvoca"
    const val TTS_ANDROID = "android"
    const val SEP_DUCK = "duck"
    const val SEP_MODEL = "model"

    // (v2172) تحديد المتكلمين + مفتاح وموديل Grok (xAI)
    private const val K_DIA = "dub_dia"
    private const val K_XKEY = "dub_xai_key"
    private const val K_XMODEL = "dub_xai_model"
    fun diar(): Boolean = Cfg.str(K_DIA, "1") == "1"
    fun setDiar(on: Boolean) { Cfg.put(K_DIA, if (on) "1" else "0") }
    fun xaiKey(): String = Cfg.str(K_XKEY, "").trim()
    fun setXaiKey(v: String) { Cfg.put(K_XKEY, v.trim()) }
    fun xaiModel(): String = Cfg.str(K_XMODEL, "").trim().ifBlank { XaiDubTrans.MODEL }
    fun setXaiModel(v: String) { Cfg.put(K_XMODEL, v.trim()) }
    fun transName(): String = if (offline()) MlKitDubTrans.NAME
        else if (transId() == XaiDubTrans.ID) XaiDubTrans.NAME
        else EngineRegistry.byId(transId())?.nameAr ?: ("المحرك الحالي (" + EngineRegistry.current().nameAr + ")")

    // ===== قراءة =====
    fun mode(): String = Cfg.str(K_MODE, MODE_ONLINE).ifBlank { MODE_ONLINE }
    fun setMode(v: String) { Cfg.put(K_MODE, if (v == MODE_OFFLINE) MODE_OFFLINE else MODE_ONLINE) }

    /** محرك الترجمة المختار: معرّف محرك مسجّل، وفاضي = المحرك الحالي (نفس اختيار الترجمة بتاع المستخدم) */
    fun transId(): String = Cfg.str(K_TRANS, "")
    fun setTransId(id: String) { Cfg.put(K_TRANS, id) }

    /** هل نعيد ترجمة الجمل بالمحرك المختار حتى لو المشغّل عنده ترجمة جاهزة؟ (0 = نستخدم الموجود) */
    fun retranslate(): Boolean = Cfg.str(K_RETRANS, "0") == "1"
    fun setRetranslate(on: Boolean) { Cfg.put(K_RETRANS, if (on) "1" else "0") }

    fun tashkeel(): String = Cfg.str(K_TASHK, TASHK_CLOUD).ifBlank { TASHK_CLOUD }
    fun setTashkeel(v: String) { Cfg.put(K_TASHK, if (v == TASHK_NONE || v == TASHK_LOCAL) v else TASHK_CLOUD) }

    /** (v2174) وضع «من غير نت»: بيغلب اختيار المترجم والتشكيل السحابي من غير ما يمسحهم */
    fun offline(): Boolean = mode() == MODE_OFFLINE
    fun tashkeelNow(): String = if (offline() && tashkeel() == TASHK_CLOUD) TASHK_LOCAL else tashkeel()
    /** من غير نت: الترجمة العربي الجاهزة بتتساب زي ما هي، وML Kit للي مش متترجم بس */
    fun redoTr(): Boolean = retranslate() && !offline()

    fun liveDirectOn(): Boolean = Cfg.str("dub_live_direct", "") == "1"
    fun setLiveDirect(v: Boolean) { Cfg.put("dub_live_direct", if (v) "1" else "0") }
    fun liveDirect(): Boolean = liveDirectOn() && GeminiTts.isGemini(tts()) && !offline()

    // (v2208) MMS اتشال: اللي كان مختاره يرجع لـTiny-Voca · (v2218) Supertonic رجع
    fun tts(): String = Cfg.str(K_TTS, TTS_TINY).let {
        // (v2231) الأصوات اللي اتشالت أو اتوحّدت: Gemini واحد، وVoca واحد، وSupertonic/FastPitch يرجعوا Voca
        when {
            it == GeminiTts.FULL -> GeminiTts.LITE
            it == KemeToneTts.ID -> KemeMixTts.ID
            it.isBlank() || it == "mms" || it.startsWith("supertonic") || it == "fastpitch" || it == "microvoca" || it == "nanovoca" -> TTS_TINY
            else -> it
        }
    }
    fun setTts(v: String) { Cfg.put(K_TTS, if (v == TTS_ANDROID || v == KemeMixTts.ID || DubVoices.isPool(v) || GeminiTts.isGemini(v) || v == TTS_TINY) v else TTS_TINY) }

    fun ttsName(id: String): String = when {
        id == TTS_ANDROID -> "صوت الموبايل"
        GeminiTts.isGemini(id) -> GeminiTts.nameOf(id)
        id == KemeToneTts.ID -> KemeToneTts.NAME
        id == KemeMixTts.ID -> KemeMixTts.NAME
        DubVoices.isPool(id) -> DubVoices.engineName(id)
        else -> DubModels.variant(id).name
    }

    /** اسم صوت الشخصية رقم vi حسب المحرك المختار */
    fun voiceName(vi: Int): String {
        if (vi < 0) return "?"
        if (DubVoices.isPool(tts())) return DubVoices.name(vi)
        val v = vi % 8
        return when (tts()) {
            KemeToneTts.ID -> "ست مصرية (نفس الصوت)"
            KemeMixTts.ID -> if (v % 2 == 0) "ست مصرية (KemeTone)" else DubArabic.VOICES[v].let { it.first + " — " + it.second }
            else -> DubArabic.VOICES[v].let { it.first + " — " + it.second }
        }
    }

    /** (v2239) دبلجة سريعة (الافتراضي) أو دقيقة (ترجمة جيميناي بمراجعة) */
    fun accurate(): Boolean = Cfg.str("dub_acc", "0") == "1"
    fun setAccurate(on: Boolean) { Cfg.put("dub_acc", if (on) "1" else "0") }

    /** (v2235) طبقة الصوت تمشي مع المتكلم الأصلي · تلبيس صوت الأصل */
    fun pitchMatch(): Boolean = Cfg.str("dub_pm", "1") == "1"
    fun setPitchMatch(on: Boolean) { Cfg.put("dub_pm", if (on) "1" else "0") }
    const val MORPH_ACC = "acc"
    const val MORPH_FAST = "fast"
    const val MORPH_OFF = "off"
    fun morphMode(): String = Cfg.str("dub_mm", MORPH_ACC).let { if (it == MORPH_FAST || it == MORPH_OFF) it else MORPH_ACC }
    fun setMorphMode(v: String) { Cfg.put("dub_mm", v) }
    /** علامة اسم الملف للتلبيس اللي هيشتغل فعلاً: «أدق» لحد ما موديله ينزل بيشتغل «أسرع» */
    fun morphTag(): String = when {
        morphMode() == MORPH_OFF || !diar() || ToolBox.diaWhyNot().isNotEmpty() -> ""   // من غير متكلمين مفيش تلبيس
        morphMode() == MORPH_ACC && DubMorph.ready() -> "-mo"
        else -> "-mf"
    }
    /** طبقة كل صوت زي ما اتقاست على الجهاز */
    fun voicePitch(key: String): Int = Cfg.int("dub_vf0_" + key, 0)
    fun setVoicePitch(key: String, hz: Int) { Cfg.put("dub_vf0_" + key, hz.toString()) }

    /** (v2234) الأصوات المختارة للميكس (فاضي = كل المتنزّل) */
    fun mixPool(): Set<Int> = Cfg.str("dub_pool", "").split(',').mapNotNull { it.toIntOrNull() }.toSet()
    fun toggleMix(vi: Int) {
        val cur = mixPool().ifEmpty { DubVoices.pool(DubVoices.MIX).toSet() }
        Cfg.put("dub_pool", (if (vi in cur) cur - vi else cur + vi).sorted().joinToString(","))
    }

    /** آخر تبويب في شيت المشغّل: ترجمة ولا دبلجة */
    fun uiDub(): Boolean = Cfg.str("dub_ui", "0") == "1"
    fun setUiDub(on: Boolean) { Cfg.put("dub_ui", if (on) "1" else "0") }

    fun sep(): String = Cfg.str(K_SEP, SEP_DUCK).ifBlank { SEP_DUCK }
    fun setSep(v: String) { Cfg.put(K_SEP, if (v == SEP_MODEL) SEP_MODEL else SEP_DUCK) }

    // (v2163) حالة الفصل الحقيقي لكل فيديو: ok | weak | fail | فاضي — عشان ما نعيدش محاولة فاشلة كل مرة
    private const val K_SEPST = "dub_sepstate_"
    fun sepState(vk: String): String = if (vk.isBlank()) "" else Cfg.str(K_SEPST + vk, "")
    fun setSepState(vk: String, v: String) { if (vk.isNotBlank()) Cfg.put(K_SEPST + vk, v) }

    /** مستوى صوت الفيديو وقت الكلام (٪ من مستواه الأصلي). الافتراضي ١٥٪ زي النسخة الأولى. */
    fun duckPct(): Int = Cfg.int(K_DUCK, 15).coerceIn(0, 90)
    fun setDuckPct(v: Int) { Cfg.put(K_DUCK, v.coerceIn(0, 90).toString()) }

    /** (v2188) مستوى صوت الدبلجة وصوت الخلفية المفصولة (٪) */
    fun dubVol(): Int = Cfg.int("dub_vol", 100).coerceIn(0, 100)
    fun setDubVol(v: Int) { Cfg.put("dub_vol", v.coerceIn(0, 100).toString()) }
    fun bgVol(): Int = Cfg.int("dub_bg_vol", 100).coerceIn(0, 100)
    fun setBgVol(v: Int) { Cfg.put("dub_bg_vol", v.coerceIn(0, 100).toString()) }

    /** (v2191) الجملة اللي مش داخلة في وقتها تتختصر بمحرك النص (مقفول افتراضيًا: طلب زيادة لكل جملة طويلة) */
    fun shorten(): Boolean = Cfg.str("dub_shorten", "0") == "1"
    fun setShorten(on: Boolean) { Cfg.put("dub_shorten", if (on) "1" else "0") }

    /** مرونة المزامنة: 0 = التزم بنافذة الجملة، 100 = اسمح بمد النافذة على الصمت المجاور */
    fun syncFlex(): Int = Cfg.int(K_SYNC, 60).coerceIn(0, 100)
    fun setSyncFlex(v: Int) { Cfg.put(K_SYNC, v.coerceIn(0, 100).toString()) }


    fun lastOn(): Boolean = Cfg.str(K_ON, "0") == "1"
    fun setLastOn(on: Boolean) { Cfg.put(K_ON, if (on) "1" else "0") }

    // ===== (v2156 — تصحيح علي) الدبلجة على زرار الترجمة نفسه =====
    private const val K_ARM = "dub_arm_"
    /** الدبلجة مفعّلة على المحرك ده؟ الزرار بيكتب «دبلج» ويشغّل الدبلجة بدل ما يفتح شيت الترجمة */
    fun armed(engineId: String): Boolean = engineId.isNotBlank() && Cfg.str(K_ARM + engineId, "0") == "1"
    fun setArmed(engineId: String, on: Boolean) { if (engineId.isNotBlank()) Cfg.put(K_ARM + engineId, if (on) "1" else "0") }

    // ===== مكتبة الشخصيات =====
    /** مفتاح ثابت للفيديو من غير تخزين رابطه/اسمه: أول ١٦ حرف من SHA-256 */
    fun videoKey(raw: String): String {
        if (raw.isBlank()) return "novideo"
        return try {
            val d = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            d.joinToString("") { "%02x".format(it) }.take(16)
        } catch (_: Throwable) { "novideo" }
    }

    /** الشخصيات المحفوظة للفيديو ده (نسخة نقدر نعدّلها) */
    fun speakers(vk: String): MutableMap<String, DubSpeaker> {
        val out = LinkedHashMap<String, DubSpeaker>()
        try {
            val all = JSONObject(Cfg.str(K_SPK, "{}"))
            val arr = all.optJSONArray(vk) ?: return out
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                if (id.isBlank()) continue
                out[id] = DubSpeaker(
                    id = id,
                    voiceId = o.optString("voiceId", "").ifBlank { null },
                    voiceIndex = o.optInt("voiceIndex", -1),
                    genderHint = o.optString("genderHint", "").ifBlank { null },
                    pitch = o.optDouble("pitch", 0.0).toFloat(),
                    rate = o.optDouble("rate", 1.0).toFloat(),
                    pitchRange = o.optDouble("pitchRange", 1.0).toFloat(),
                    confidence = o.optDouble("confidence", 0.0).toFloat()
                )
            }
        } catch (_: Throwable) {}
        return out
    }

    /** حفظ الشخصيات: بيمسح أي فيديو تاني لو المفتاح طويل — بس بيسيب آخر ٢٠ فيديو بس (مفيش نمو بلا حد) */
    fun saveSpeakers(vk: String, list: Collection<DubSpeaker>) {
        try {
            val all = try { JSONObject(Cfg.str(K_SPK, "{}")) } catch (_: Throwable) { JSONObject() }
            val arr = JSONArray()
            for (s in list) {
                arr.put(JSONObject().apply {
                    put("id", s.id)
                    put("voiceId", s.voiceId ?: "")
                    put("voiceIndex", s.voiceIndex)
                    put("genderHint", s.genderHint ?: "")
                    put("pitch", s.pitch.toDouble())
                    put("rate", s.rate.toDouble())
                    put("pitchRange", s.pitchRange.toDouble())
                    put("confidence", s.confidence.toDouble())
                })
            }
            all.put(vk, arr)
            // حد أقصى ٢٠ فيديو: الأقدم بيتشال
            if (all.length() > 20) {
                val keys = all.keys().asSequence().toList()
                for (k in keys.take(all.length() - 20)) all.remove(k)
            }
            Cfg.put(K_SPK, all.toString())
        } catch (e: Throwable) { LogStore.err("DubSet:saveSpeakers", e) }
    }

    /** وصف قصير لسطر الحالة في شيت الدبلجة */
    fun summary(): String {
        val ttsName = ttsName(tts())
        val tk = when (tashkeelNow()) { TASHK_CLOUD -> "تشكيل سحابي"; TASHK_LOCAL -> "تشكيل على الجهاز"; else -> "من غير تشكيل" }
        val tr = transName()
        return ttsName + " · " + tk + " · " + tr
    }
}
