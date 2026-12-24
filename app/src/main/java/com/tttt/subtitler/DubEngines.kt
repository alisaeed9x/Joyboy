package com.tttt.subtitler

import java.io.File

/** (v2171) جسر Supertonic جوه svbridge — التحرير ومعدل العينات من TtsLib (نفس كائن sherpa) */
object StLib {
    @JvmStatic external fun nLoad(libDir: String, modelDir: String, threads: Int): Long
    @JvmStatic external fun nGen(h: Long, text: String, sid: Int, speed: Float, steps: Int): FloatArray?
}

/** (v2171) جسر FastPitch + HiFi-GAN جوه svbridge — رسالة الخطأ من TvLib.nLastErr */
object FpLib {
    @JvmStatic external fun nLoad(libDir: String, mel: String, vocoder: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nGen(h: Long, tokens: LongArray, speaker: Int, pace: Float, pitchMul: Float, pitchAdd: Float): FloatArray?
}

/** (v2171) بطاقة مركز الموديلات لـFastPitch */
object DubMoreModels {
    const val ST_ID = "dub_tts_supertonic3"
    const val FP_ID = "dub_tts_fastpitch"
    private const val ST_URL = "https://huggingface.co/csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4/"
    private const val FP_URL = "https://huggingface.co/nipponjo/tts-arabic-onnx/resolve/main/"

    fun attach() {
        val sec = "دبلجة: صوت عربي على الجهاز (Tiny-Voca)"
        val group = "🎙 دبلجة عربية (Tiny-Voca)"
        fun p(name: String, min: Long, sha: String) = ModelDl.Part(ST_URL + name, name, min, false, sha)
        ModelDl.register(listOf(
            ModelDl.Entry(ST_ID, group, "🎙 Supertonic 3 (عربي · ١٠ أصوات)", 145,
                "صوت طبيعي رجالي وحريمي على الجهاز — محتاج كمان مكتبات تشغيل سينس فويس", "OpenRAIL-M (Supertone)", "dub-supertonic3",
                listOf(
                    p("duration_predictor.int8.onnx", 3_000_000L, "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db"),
                    p("text_encoder.int8.onnx", 30_000_000L, "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff"),
                    p("vector_estimator.int8.onnx", 70_000_000L, "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd"),
                    p("vocoder.int8.onnx", 20_000_000L, "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152"),
                    p("tts.json", 1000L, "42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09"),
                    p("unicode_indexer.bin", 100_000L, "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30"),
                    p("voice.bin", 100_000L, "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8")
                ),
                45, 0xFF6D4C41.toInt(), "", true, group, sec, "ar", "audio", "tts"),
            ModelDl.Entry(FP_ID, group, "🎙 FastPitch عربي (٤ أصوات)", 245,
                "FastPitch + HiFi-GAN على الجهاز — محتاج مكتبة تشغيل الدبلجة", "CC BY-NC 4.0 (محوّل النطق) — غير تجاري", "dub-fastpitch",
                listOf(
                    ModelDl.Part(FP_URL + "fp_ms.onnx", "fp_ms.onnx", 150_000_000L),
                    ModelDl.Part(FP_URL + "hifigan.onnx", "hifigan.onnx", 45_000_000L)
                ),
                45, 0xFF6D4C41.toInt(), "", false, group, sec, "ar", "audio", "tts")
        ))
    }

    fun dir(id: String): File? = ModelDl.byId(id)?.let { ModelDl.ready(it) }
}

/** (v2171) Supertonic 3: أصوات 0–4 حريمي و5–9 رجالي */
class SupertonicTts(private val fast: Boolean = false) : DubTtsPlugin {
    companion object {
        const val ID = "supertonic"
        const val NAME = "Supertonic 3 دقيق (بطيء)"
        /** (v2199) نفس الموديل بخطوتين توليد بدل خمسة */
        const val FAST_ID = "supertonic_fast"
        const val FAST_NAME = "Supertonic 3 سريع"
        fun isSt(id: String) = id == ID || id == FAST_ID
        /** رقم صوت الشخصية (زوجي أنثى · فردي ذكر) ← رقم صوت الموديل */
        private val SID = intArrayOf(0, 5, 1, 6, 2, 7, 3, 8)
        fun voiceName(vi: Int): String = (if (vi % 2 == 0) "أنثى " else "ذكر ") + (vi / 2 + 1)
        fun ready(): Boolean = SensePlug.libsDir() != null && DubMoreModels.dir(DubMoreModels.ST_ID) != null
    }
    override val id = if (fast) FAST_ID else ID
    override val label = if (fast) FAST_NAME else NAME
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 450)
    private var h = 0L
    @Volatile override var lastError = ""
        private set

    override fun ready(): Boolean = Companion.ready()
    override fun whyNot(): String = when {
        SensePlug.libsDir() == null -> "مكتبات التشغيل مش متنزّلة"
        DubMoreModels.dir(DubMoreModels.ST_ID) == null -> "موديل Supertonic مش متنزّل"
        else -> ""
    }

    @Synchronized override fun open(): Boolean {
        if (h != 0L) return true
        val libs = SensePlug.libsDir()
        val md = DubMoreModels.dir(DubMoreModels.ST_ID)
        if (libs == null || md == null) { lastError = whyNot(); return false }
        if (!SvLib.ensure()) { lastError = "جسر الصوت مش متاح على الجهاز ده"; return false }
        h = try { StLib.nLoad(libs.absolutePath, md.absolutePath, 4) } catch (e: Throwable) { LogStore.err("Supertonic:load", e); 0L }
        if (h == 0L) lastError = try { SvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "فشل تحميل Supertonic" }
        if (h == 0L && lastError.contains("أقدم")) try { ModelDl.byId(SensePlug.LIBS_ID)?.let { ModelDl.delete(it) } } catch (e: Throwable) { LogStore.err("Supertonic:libs", e) }
        return h != 0L
    }

    @Synchronized override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        if (text.isBlank()) { lastError = "نص فاضي"; return null }
        if (!open()) return null
        val vi = if (sp.voiceIndex in 0..7) sp.voiceIndex else 0
        val pcm = try { StLib.nGen(h, text.trim(), SID[vi], speed.coerceIn(0.6f, 1.6f), if (fast) 2 else 5) } catch (e: Throwable) { LogStore.err("Supertonic:gen", e); null }
        if (pcm == null || pcm.isEmpty()) { lastError = "Supertonic ماطلّعش صوت للجملة"; return null }
        val rate = try { TtsLib.nRate(h) } catch (_: Throwable) { 44100 }
        out.parentFile?.mkdirs()
        if (rate <= 0 || !DubWav.write(out, pcm, rate)) { lastError = "كتابة ملف الصوت فشلت"; return null }
        return DubAsset("", out.absolutePath, pcm.size * 1000L / rate, rate, sp.id, id, "supertonic-3")
    }

    @Synchronized override fun close() {
        if (h != 0L) { try { TtsLib.nFree(h) } catch (_: Throwable) {}; h = 0L }
    }
}

/** (v2171) FastPitch (nipponjo): أصوات الموديل 0,1 رجالي و2,3 حريمي — 22050 هرتز */
class FastPitchTts : DubTtsPlugin {
    companion object {
        const val ID = "fastpitch"
        const val NAME = "FastPitch"
        private val SPK = intArrayOf(2, 0, 3, 1, 2, 0, 3, 1)
        fun voiceName(vi: Int): String = (if (vi % 2 == 0) "أنثى " else "ذكر ") + (vi / 2 % 2 + 1) + (if (vi >= 4) " (طبقة أوطى)" else "")
        fun ready(): Boolean = DubModels.libsDir() != null && DubMoreModels.dir(DubMoreModels.FP_ID) != null
    }
    override val id = ID
    override val label = NAME
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 500)
    private var h = 0L
    @Volatile override var lastError = ""
        private set

    override fun ready(): Boolean = Companion.ready()
    override fun whyNot(): String = when {
        DubModels.libsDir() == null -> "مكتبة التشغيل مش متنزّلة"
        DubMoreModels.dir(DubMoreModels.FP_ID) == null -> "موديل FastPitch مش متنزّل"
        else -> ""
    }

    @Synchronized override fun open(): Boolean {
        if (h != 0L) return true
        val libs = DubModels.libsDir()
        val md = DubMoreModels.dir(DubMoreModels.FP_ID)
        if (libs == null || md == null) { lastError = whyNot(); return false }
        if (!TvLib.ensure()) { lastError = "جسر الصوت مش متاح على الجهاز ده"; return false }
        h = try { FpLib.nLoad(libs.absolutePath, File(md, "fp_ms.onnx").absolutePath, File(md, "hifigan.onnx").absolutePath, 4) }
            catch (e: Throwable) { LogStore.err("FastPitch:load", e); 0L }
        if (h == 0L) lastError = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "فشل تحميل FastPitch" }
        return h != 0L
    }

    @Synchronized override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        val ids = DubPhon.ids(DubArabic.expandNumbers(text))
        if (ids.size < 3) { lastError = "مفيش حاجة تتنطق في الجملة"; return null }
        if (!open()) return null
        val vi = if (sp.voiceIndex in 0..7) sp.voiceIndex else 0
        val pcm = try { FpLib.nGen(h, ids, SPK[vi], speed.coerceIn(0.6f, 1.6f), if (vi >= 4) 0.9f else 1f, 0f) } catch (e: Throwable) { LogStore.err("FastPitch:gen", e); null }
        if (pcm == null || pcm.isEmpty()) { lastError = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "FastPitch ماطلّعش صوت" }; return null }
        out.parentFile?.mkdirs()
        if (!DubWav.write(out, pcm, 22050)) { lastError = "كتابة ملف الصوت فشلت"; return null }
        return DubAsset("", out.absolutePath, pcm.size * 1000L / 22050, 22050, sp.id, ID, "fastpitch-ar")
    }

    @Synchronized override fun close() {
        if (h != 0L) { try { FpLib.nFree(h) } catch (_: Throwable) {}; h = 0L }
    }
}
