package com.tttt.subtitler

import java.io.File

/**
 * (v2234) كتالوج أصوات الدبلجة على الجهاز + الميكس بين المحركات.
 * رقم الصوت ثابت ومحفوظ مع الشخصية: الزوجي ست والفردي راجل. من ٠ لـ٧ هي أصوات Tiny-Voca زي ما كانت.
 */
object DubVoices {
    const val PIPER = "piper"
    const val NJ = "nipponjo"
    const val MIX = "mix"
    const val KAREEM = 9
    const val DII = 10
    const val MIRO = 11
    const val NABRA = 16
    private const val NJ_ID = "dub_tts_nipponjo"

    private val NJ_SPEAKER = mapOf(13 to 0, 15 to 1, 12 to 2, 14 to 3)
    /** الترتيب بيبدّل بين المحركات عشان أول كام شخصية تبقى أصواتها مختلفة بوضوح */
    private val WOMEN = listOf(8, 0, 10, 12, 2, 14, 4, 6, 16)
    private val MEN = listOf(1, 9, 13, 11, 3, 15, 5, 7)
    val ALL: List<Int> = (WOMEN + MEN).sorted()

    fun isPool(id: String): Boolean = id == PIPER || id == NJ || id == MIX

    fun engineName(id: String): String = when (id) {
        PIPER -> "Piper (كريم · Miro · Dii)"
        NJ -> "nipponjo (راجلين وستّين)"
        else -> "ميكس أصوات (اختار بنفسك)"
    }

    fun name(vi: Int): String = when {
        vi in 0..7 -> DubArabic.VOICES[vi].let { it.first + " — " + it.second + " (Voca)" }
        vi == 8 -> "ست مصرية (KemeTone)"
        vi == NABRA -> "Nabra — ست فصحى"
        vi == KAREEM -> "كريم — راجل (Piper)"
        vi == DII -> "Dii — ست (Piper)"
        vi == MIRO -> "Miro — راجل (Piper)"
        vi in NJ_SPEAKER -> "nipponjo " + (NJ_SPEAKER.getValue(vi) + 1) + " — " + (if (vi % 2 == 0) "ست" else "راجل")
        else -> "?"
    }

    private fun modelId(vi: Int): String = when {
        vi == 8 -> KemeModel.ID
        vi == NABRA -> NabraModel.ID
        vi == KAREEM -> "dub_tts_kareem"
        vi == DII -> "dub_tts_dii"
        vi == MIRO -> "dub_tts_miro"
        vi in NJ_SPEAKER -> NJ_ID
        else -> DubModels.MODEL_ID
    }

    fun ready(vi: Int): Boolean = DubModels.libsDir() != null && ModelDl.isReady(modelId(vi))

    /** أصوات المحرك من غير شرط التنزيل */
    private fun wanted(engine: String): List<Int> = when (engine) {
        PIPER -> listOf(DII, KAREEM, MIRO)
        NJ -> listOf(12, 14, 13, 15)
        else -> (WOMEN + MEN).let { all -> val pick = DubSet.mixPool(); if (pick.isEmpty()) all else all.filter { it in pick } }
    }

    /** الأصوات المتاحة فعلًا (متنزّلة) */
    fun pool(engine: String): List<Int> = wanted(engine).filter { ready(it) }

    /** ترتيب الإسناد لنوع معيّن. النوع ما بيتقلبش إلا لو مفيش ولا صوت منه متنزّل */
    fun order(engine: String, female: Boolean): List<Int> {
        val parity = if (female) 0 else 1
        val mine = pool(engine).filter { it % 2 == parity }
        if (mine.isNotEmpty()) return mine
        val any = (if (female) WOMEN else MEN).filter { ready(it) }
        return any.ifEmpty { if (female) listOf(0, 2, 4, 6) else listOf(1, 3, 5, 7) }
    }

    /** الموديلات اللي المحرك محتاجها. الميكس من غير اختيار: المتنزّل بس (وTiny-Voca لو مفيش حاجة) */
    fun need(engine: String): List<String> {
        val v = if (engine == MIX && DubSet.mixPool().isEmpty()) pool(MIX).ifEmpty { listOf(0, 1) } else wanted(engine)
        return (listOf(DubModels.LIBS_ID) + v.map { modelId(it) }).distinct()
    }

    fun needOf(vi: Int): List<String> = listOf(DubModels.LIBS_ID, modelId(vi))

    fun attach(group: String, sec: String) {
        fun add(id: String, label: String, mb: Int, note: String, lic: String, dir: String, parts: List<ModelDl.Part>) {
            ModelDl.register(listOf(ModelDl.Entry(id, group, label, mb, note, lic, dir, parts, 45, 0xFF6D4C41.toInt(), "", false, group, sec, "ar", "audio", "tts")))
        }
        fun piper(id: String, label: String, note: String, lic: String, dir: String, onnx: String, json: String) =
            add(id, label, 63, note, lic, dir, listOf(ModelDl.Part(onnx, "model.onnx", 55_000_000L), ModelDl.Part(json, "model.json", 1000L)))
        val hf = "https://huggingface.co/"
        val kareem = hf + "rhasspy/piper-voices/resolve/main/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx"
        NabraModel.attach(group, sec)   // (v2277)
        piper("dub_tts_kareem", "🎙 Piper كريم (راجل)", "صوت راجل فصحى على الجهاز", "Piper voices — راجع ترخيص الصوت", "dub-kareem", kareem, "$kareem.json")
        val dii = hf + "OpenVoiceOS/phoonnx_ar_dii_espeak/resolve/main/dii_ar"
        piper("dub_tts_dii", "🎙 Piper Dii (ست)", "صوت ست فصحى على الجهاز", "CC BY-NC-ND 4.0 — TigreGotico (غير تجاري)", "dub-dii", "$dii.onnx", "$dii.piper.json")
        val miro = hf + "Phoonnx/phoonnx_ar_miro_espeak_V2/resolve/main/miro_ar"
        piper("dub_tts_miro", "🎙 Piper Miro (راجل)", "صوت راجل فصحى على الجهاز", "CC BY-NC-ND 4.0 — TigreGotico (غير تجاري)", "dub-miro", "$miro.onnx", "$miro.piper.json")
        val nj = hf + "nutuq-tts/tts-arabic-nipponjo-ONNX/resolve/main/onnx/"
        add(NJ_ID, "🎙 nipponjo (٤ أصوات)", 73, "راجلين وستّين فصحى — خفيف وسريع", "CC BY-NC 4.0 (غير تجاري)", "dub-nipponjo",
            listOf(ModelDl.Part(nj + "mixer128_dur.onnx", "mixer.onnx", 13_000_000L), ModelDl.Part(nj + "vocos22.onnx", "vocos.onnx", 55_000_000L)))
    }

    fun dirOf(vi: Int): File? = ModelDl.byId(modelId(vi))?.let { ModelDl.ready(it) }
    fun njSpeaker(vi: Int): Int = NJ_SPEAKER[vi] ?: 0
}

/** جسر nipponjo (الكود الأصلي في ortbridge.cpp) */
object NjLib {
    @JvmStatic external fun nLoad(libDir: String, mel: String, voc: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nGen(h: Long, tokens: LongArray, speaker: Int, pace: Float, pitchMul: Float, pitchAdd: Float): FloatArray?
}

/** تقطيع النص الطويل على حدود الكلمات */
private fun chunks(text: String): List<String> {
    val out = ArrayList<String>()
    val sb = StringBuilder()
    for (w in DubArabic.expandNumbers(text).trim().split(Regex("\\s+"))) {
        if (sb.isNotEmpty() && sb.length + w.length > 220) { out.add(sb.toString()); sb.setLength(0) }
        if (sb.isNotEmpty()) sb.append(' ')
        sb.append(w)
    }
    if (sb.isNotEmpty()) out.add(sb.toString())
    return out
}

private fun writeAll(got: List<FloatArray>, rate: Int, out: File): Long? {
    val all = FloatArray(got.sumOf { it.size })
    var at = 0
    for (p in got) { p.copyInto(all, at); at += p.size }
    return if (DubWav.write(out, all, rate)) all.size * 1000L / rate else null
}

private fun nativeErr(): String = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "التوليد رجّع صوت فاضي" }

/** صوت Piper واحد (VITS) على ORT بقارئ النطق بتاعنا */
private class PiperVoice(private val vi: Int) {
    private var h = 0L
    private var ids: Map<Int, LongArray> = emptyMap()
    private var rate = 22050
    private var noise = 0.667f
    private var length = 1f
    private var noiseW = 0.8f
    var error = ""

    private fun open(): Boolean {
        if (h != 0L) return true
        val libs = DubModels.libsDir() ?: run { error = "مكتبة تشغيل الدبلجة مش متنزّلة"; return false }
        val d = DubVoices.dirOf(vi) ?: run { error = "موديل " + DubVoices.name(vi) + " مش متنزّل"; return false }
        if (!TvLib.ensure()) { error = "جسر الصوت (svbridge) مش اتحمّل على الجهاز"; return false }
        val cfg = org.json.JSONObject(File(d, "model.json").readText())
        val map = cfg.getJSONObject("phoneme_id_map")
        val m = HashMap<Int, LongArray>()
        for (k in map.keys()) {
            if (k.isEmpty()) continue
            val a = map.getJSONArray(k)
            m[k.codePointAt(0)] = LongArray(a.length()) { a.getLong(it) }
        }
        ids = m
        rate = cfg.optJSONObject("audio")?.optInt("sample_rate", 22050) ?: 22050
        cfg.optJSONObject("inference")?.let {
            noise = it.optDouble("noise_scale", 0.667).toFloat()
            length = it.optDouble("length_scale", 1.0).toFloat()
            noiseW = it.optDouble("noise_w", it.optDouble("noise_w_scale", 0.8)).toFloat()
        }
        h = TvLib.nLoad(libs.absolutePath, File(d, "model.onnx").absolutePath, 2)
        if (h == 0L) error = nativeErr()
        return h != 0L
    }

    fun close() {
        val x = h; h = 0L
        if (x != 0L) try { TvLib.nFree(x) } catch (_: Throwable) {}
    }

    /** تسلسل Piper: ^ _ رمز _ رمز _ … $ */
    private fun encode(ipa: String): LongArray {
        val pad = ids['_'.code] ?: longArrayOf(0L)
        val out = ArrayList<Long>()
        fun put(a: LongArray?) { if (a != null) for (x in a) out.add(x) }
        put(ids['^'.code]); put(pad)
        var said = 0
        var i = 0
        while (i < ipa.length) {
            val cp = ipa.codePointAt(i)
            i += Character.charCount(cp)
            val got = ids[cp] ?: continue
            put(got); put(pad)
            if (cp != ' '.code) said++
        }
        put(ids['$'.code])
        return if (said == 0) LongArray(0) else out.toLongArray()
    }

    fun synth(text: String, speed: Float, out: File): Pair<Long, Int>? {
        error = ""
        if (!open()) return null
        val got = ArrayList<FloatArray>()
        for (part in chunks(text)) {
            var ipa = DubPhonAr.ipa(part)
            // Miro وDii اتدرّبوا من غير علامات ترقيم
            if (vi != DubVoices.KAREEM) ipa = ipa.filter { it != '.' && it != ',' && it != '?' && it != '!' }
            val x = encode(ipa)
            if (x.isEmpty()) continue
            val pcm = TvLib.nPiper(h, x, noise, length / speed, noiseW)
            if (pcm == null || pcm.isEmpty()) { error = nativeErr(); return null }
            got.add(pcm)
        }
        if (got.isEmpty()) { error = "مفيش حاجة تتنطق في الجملة"; return null }
        val ms = writeAll(got, rate, out) ?: run { error = "كتابة ملف الصوت فشلت"; return null }
        return ms to rate
    }
}

/** nipponjo: جلسة واحدة للأربع أصوات */
private class NjVoice {
    private var h = 0L
    var error = ""

    private fun open(): Boolean {
        if (h != 0L) return true
        val libs = DubModels.libsDir() ?: run { error = "مكتبة تشغيل الدبلجة مش متنزّلة"; return false }
        val d = DubVoices.dirOf(13) ?: run { error = "موديل nipponjo مش متنزّل"; return false }
        if (!TvLib.ensure()) { error = "جسر الصوت (svbridge) مش اتحمّل على الجهاز"; return false }
        h = NjLib.nLoad(libs.absolutePath, File(d, "mixer.onnx").absolutePath, File(d, "vocos.onnx").absolutePath, 2)
        if (h == 0L) error = nativeErr()
        return h != 0L
    }

    fun close() {
        val x = h; h = 0L
        if (x != 0L) try { NjLib.nFree(x) } catch (_: Throwable) {}
    }

    fun synth(text: String, speaker: Int, speed: Float, out: File): Pair<Long, Int>? {
        error = ""
        if (!open()) return null
        val got = ArrayList<FloatArray>()
        for (part in chunks(text)) {
            val t = DubPhonAr.njIds(part)
            if (t.isEmpty()) continue
            val pcm = NjLib.nGen(h, LongArray(t.size) { t[it].toLong() }, speaker, speed, 1f, 0f)
            if (pcm == null || pcm.isEmpty()) { error = nativeErr(); return null }
            got.add(pcm)
        }
        if (got.isEmpty()) { error = "مفيش حاجة تتنطق في الجملة"; return null }
        val ms = writeAll(got, 22050, out) ?: run { error = "كتابة ملف الصوت فشلت"; return null }
        return ms to 22050
    }
}

/** محرك Piper / nipponjo / الميكس: رقم صوت الشخصية هو اللي بيحدد المحرك اللي ينطق */
class DubPoolTts(override val id: String) : DubTtsPlugin {
    override val label = DubVoices.engineName(id) + " (على الجهاز)"
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 700)

    @Volatile override var lastError = ""
        private set

    private val voca = TinyVocaTts()
    private val keme = KemeToneTts()
    private val nj = NjVoice()
    private val nabra = NabraVoice()
    private val piper = HashMap<Int, PiperVoice>()

    override fun ready(): Boolean = DubVoices.pool(id).isNotEmpty()
    override fun whyNot(): String = if (ready()) "" else "ولا صوت من أصوات " + DubVoices.engineName(id) + " متنزّل"
    override fun open(): Boolean = true   // كل صوت بيفتح نفسه أول ما يتطلب

    @Synchronized override fun close() {
        voca.close(); keme.close(); nj.close(); nabra.close()
        for (p in piper.values) p.close()
        piper.clear()
    }

    @Synchronized override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        var vi = sp.voiceIndex.coerceAtLeast(0)
        if (!DubVoices.ready(vi)) vi = DubVoices.order(id, vi % 2 == 0).let { it[vi % it.size] }
        val rate = speed.coerceIn(0.6f, 1.6f)
        return try {
            when {
                vi in 0..7 -> voca.synth(text, sp.copyOf().also { it.voiceIndex = vi }, speed, out).also { lastError = voca.lastError }
                vi == 8 -> keme.synth(text, sp, speed, out).also { lastError = keme.lastError }
                vi == DubVoices.NABRA -> {
                    val ms = nabra.synth(text, rate, out)
                    lastError = nabra.error
                    ms?.let { DubAsset("", out.absolutePath, it, 24000, sp.id, id, "nabra") }
                }
                vi == DubVoices.KAREEM || vi == DubVoices.DII || vi == DubVoices.MIRO -> {
                    val p = piper.getOrPut(vi) { PiperVoice(vi) }
                    val r = p.synth(text, rate, out)
                    lastError = p.error
                    r?.let { DubAsset("", out.absolutePath, it.first, it.second, sp.id, id, "piper-$vi") }
                }
                else -> {
                    val r = nj.synth(text, DubVoices.njSpeaker(vi), rate, out)
                    lastError = nj.error
                    r?.let { DubAsset("", out.absolutePath, it.first, it.second, sp.id, id, "nipponjo") }
                }
            }
        } catch (e: Throwable) {
            LogStore.err("DubPool:synth", e)
            lastError = (e.message ?: e.javaClass.simpleName).take(120)
            null
        }
    }
}
