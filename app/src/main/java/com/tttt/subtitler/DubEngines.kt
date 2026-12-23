package com.tttt.subtitler

import java.io.File

/** (v2171) جسر FastPitch + HiFi-GAN جوه svbridge — رسالة الخطأ من TvLib.nLastErr */
object FpLib {
    @JvmStatic external fun nLoad(libDir: String, mel: String, vocoder: String, threads: Int): Long
    @JvmStatic external fun nFree(h: Long)
    @JvmStatic external fun nGen(h: Long, tokens: LongArray, speaker: Int, pace: Float, pitchMul: Float, pitchAdd: Float): FloatArray?
}

/** (v2171) بطاقة مركز الموديلات لـFastPitch */
object DubMoreModels {
    const val FP_ID = "dub_tts_fastpitch"
    private const val FP_URL = "https://huggingface.co/nipponjo/tts-arabic-onnx/resolve/main/"

    fun attach() {
        val sec = "دبلجة: صوت عربي على الجهاز (Tiny-Voca)"
        val group = "🎙 دبلجة عربية (Tiny-Voca)"
        ModelDl.register(listOf(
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
