package com.tttt.subtitler

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** (v2219) KemeTone: صوت ست مصرية (Apache-2.0 · Rabe3/kemetone، تحويل ONNX من mohammedbassuony/voice-models) */
object KemeModel {
    const val ID = "dub_tts_kemetone"
    private const val URL = "https://github.com/mohammedbassuony/voice-models/releases/download/voices-v1/"
    private const val SIZE = 325973369L
    private const val STYLE = "kemetone-v1.style.bin"

    fun attach(group: String, sec: String) {
        // minBytes = 0: الأجزاء بتتفضّى بعد ما تتلحم في ملف واحد (السلامة بـsha256 وقت التنزيل)
        fun p(name: String, sha: String) = ModelDl.Part(URL + name, name, 0L, false, sha)
        ModelDl.register(listOf(
            ModelDl.Entry(ID, group, "🎙 KemeTone (ست مصرية)", 312,
                "صوت ست مصرية على الجهاز — محتاج مكتبة تشغيل الدبلجة، والتشكيل شغّال", "Apache-2.0", "dub-kemetone",
                listOf(
                    p("kemetone-v1.onnx.part01", "865f61681454ff9af56a1154073840347c8b771ad16454476bca387aa60d5386"),
                    p("kemetone-v1.onnx.part02", "06ae69dd34d40c038503a41595ce0c4ff7d74540226709fc47d352ab817d8390"),
                    p("kemetone-v1.onnx.part03", "d8072a1ef5eb21642c7bd5d0e915967c9e1981575d95473ee29a2008b215b022"),
                    p("kemetone-v1.onnx.part04", "da994161ea25845319a77147b1e08353a8ec5f62cd9d284696dcfe5de7b08960"),
                    p("kemetone-v1.onnx.part05", "c059b5db873a409f26bfcf96f33bc3a58905a7eb96575e75fdc27327db95f6f8"),
                    p("kemetone-v1.onnx.part06", "02743766cabf06e27692d906a7e6169c32ff2cf7abee1cb30923b225dba815c3"),
                    p("kemetone-v1.onnx.part07", "646a1034ace78af1c42ac2bce6a6c2b931853b7cbcad12ec992bdfe26a79dc03"),
                    p("kemetone-v1.onnx.part08", "559d8c3e7e658d1d06e6bf1da1acd8bdfb54a0781b404c21e1cda0bf281b84d8"),
                    p("kemetone-v1.onnx.part09", "1fa51cda0b43e84a8e4861a11e2e62251cb88641d36fab5bde6e7b0de3a4025d"),
                    p("kemetone-v1.onnx.part10", "0ada6c4053eb4f92d938ae47955678298cf3856ac2c8c4712a3a67740d0ba82b"),
                    p("kemetone-v1.onnx.part11", "600d22f8d7beb21c0ebe9673792346214fcb929c2a992f21286dc7379fde7e3f"),
                    p("kemetone-v1.onnx.part12", "2f44cce8d4010f2d61a187ed094b341ae786a81ac95455c27df2167a50a0a151"),
                    p("kemetone-v1.onnx.part13", "4f6b0124b6557b981542c7c775c86003da3308b8bf35cf788f303b631076fc80"),
                    p("kemetone-v1.onnx.part14", "7b5be873cd503392adb0de65abd2a1dd8c72052e3b71850085c84fa2b7748195"),
                    p("kemetone-v1.onnx.part15", "d2d1a04b95679e8433fd898854954c2fe81a09aa0999dae2db50cfcd8fb08d75"),
                    p("kemetone-v1.onnx.part16", "8fd2d00e10e1919ad286de7f0265c5a48152d11d88fda08a8489e0e14012c3ec"),
                    p("kemetone-v1.style.bin", "836ee56be413f048da362fa111d11140c0e26bf6e8e9ab87d677ae36323a81ef")
                ),
                45, 0xFF6D4C41.toInt(), "", false, group, sec, "ar", "audio", "tts")
        ))
    }

    fun ready(): Boolean = DubModels.libsDir() != null && ModelDl.isReady(ID)

    fun whyNot(): String = when {
        DubModels.libsDir() == null -> "مكتبة تشغيل الدبلجة مش متنزّلة"
        !ModelDl.isReady(ID) -> "موديل KemeTone مش متنزّل"
        else -> ""
    }

    /** بيلحم الأجزاء في model.onnx أول مرة */
    @Synchronized fun model(): File? {
        val d = ModelDl.byId(ID)?.let { ModelDl.ready(it) } ?: return null
        val out = File(d, "model.onnx")
        if (out.length() == SIZE) return out
        val parts = (1..16).map { File(d, "kemetone-v1.onnx.part" + it.toString().padStart(2, '0')) }
        if (parts.sumOf { it.length() } != SIZE) return null
        val tmp = File(d, "model.tmp")
        FileOutputStream(tmp).use { o -> for (p in parts) p.inputStream().use { it.copyTo(o, 1 shl 20) } }
        if (tmp.length() != SIZE || !tmp.renameTo(out)) { tmp.delete(); return null }
        for (p in parts) FileOutputStream(p).close()
        return out
    }

    /** متجه الصوت حسب طول الرموز (نفس طريقة Kokoro) */
    fun style(n: Int): FloatArray? {
        val d = ModelDl.byId(ID)?.let { ModelDl.ready(it) } ?: return null
        val f = File(d, STYLE)
        val rows = (f.length() / 1024L).toInt()
        if (rows <= 0) return null
        val b = ByteArray(1024)
        RandomAccessFile(f, "r").use { it.seek((n - 1).coerceIn(0, rows - 1) * 1024L); it.readFully(b) }
        val out = FloatArray(256)
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
        return out
    }
}

class KemeToneTts : DubTtsPlugin {
    companion object {
        const val ID = "kemetone"
        const val NAME = "KemeTone (ست مصرية)"
    }

    override val id = ID
    override val label = "$NAME (على الجهاز)"
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 600)

    @Volatile private var h = 0L
    @Volatile override var lastError = ""
        private set

    override fun ready(): Boolean = KemeModel.ready()
    override fun whyNot(): String = KemeModel.whyNot()

    @Synchronized override fun open(): Boolean {
        if (h != 0L) return true
        val libs = DubModels.libsDir() ?: run { lastError = whyNot(); return false }
        val model = try { KemeModel.model() } catch (e: Throwable) { LogStore.err("KemeTone:join", e); null }
            ?: run { lastError = "ملف الموديل ناقص — امسح KemeTone ونزّله تاني (ومحتاج مساحة فاضية)"; return false }
        if (!TvLib.ensure()) { lastError = "جسر الصوت (svbridge) مش اتحمّل على الجهاز"; return false }
        h = try { TvLib.nLoad(libs.absolutePath, model.absolutePath, 4) } catch (e: Throwable) { LogStore.err("KemeTone:load", e); 0L }
        if (h == 0L) lastError = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "تحميل الموديل فشل" }
        return h != 0L
    }

    @Synchronized override fun close() {
        val x = h; h = 0L
        if (x != 0L) try { TvLib.nFree(x) } catch (_: Throwable) {}
    }

    @Synchronized override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        lastError = ""
        // قطع على حدود الكلمات عشان حد الموديل (٥١٠ رمز)
        val pieces = ArrayList<String>()
        val sb = StringBuilder()
        for (w in DubArabic.expandNumbers(text).trim().split(Regex("\\s+"))) {
            if (sb.isNotEmpty() && sb.length + w.length > 220) { pieces.add(sb.toString()); sb.setLength(0) }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(w)
        }
        if (sb.isNotEmpty()) pieces.add(sb.toString())
        val ids = pieces.map { KtG2p.ids(KtG2p.phones(it)) }.filter { it.isNotEmpty() }
        if (ids.isEmpty()) { lastError = "مفيش حاجة تتنطق في الجملة"; return null }
        if (!open()) return null
        val got = ArrayList<FloatArray>()
        for (x in ids) {
            val n = minOf(x.size, 508)
            val tok = LongArray(n + 2)
            for (i in 0 until n) tok[i + 1] = x[i].toLong()
            val sty = KemeModel.style(n) ?: run { lastError = "ملف الصوت (style) ناقص"; return null }
            val pcm = try { TvLib.nKt(h, tok, sty, speed.coerceIn(0.6f, 1.6f)) } catch (e: Throwable) { LogStore.err("KemeTone:gen", e); null }
            if (pcm == null || pcm.isEmpty()) { lastError = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "التوليد رجّع صوت فاضي" }; return null }
            got.add(pcm)
        }
        val all = FloatArray(got.sumOf { it.size })
        var at = 0
        for (p in got) { p.copyInto(all, at); at += p.size }
        if (!DubWav.write(out, all, 24000)) { lastError = "كتابة ملف الصوت فشلت"; return null }
        return DubAsset("", out.absolutePath, all.size * 1000L / 24000, 24000, sp.id, id, "kemetone")
    }
}

/** (v2219) خليط: الستات KemeTone والرجالة Tiny-Voca (رقم الصوت الزوجي = ست) */
class KemeMixTts : DubTtsPlugin {
    companion object {
        const val ID = "kemetone_mix"
        const val NAME = "خليط: ست KemeTone + راجل Tiny-Voca"
    }

    private val woman = KemeToneTts()
    private val man = TinyVocaTts()

    override val id = ID
    override val label = NAME
    override val caps = DubCaps(languages = listOf("ar"), offline = true, streaming = false, overlap = true, ramMb = 720)
    @Volatile override var lastError = ""
        private set

    override fun ready(): Boolean = woman.ready() && man.ready()
    override fun whyNot(): String = woman.whyNot().ifEmpty { man.whyNot() }
    override fun open(): Boolean = true   // كل محرك بيفتح نفسه أول ما يتطلب
    override fun close() { woman.close(); man.close() }

    override fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset? {
        val e: DubTtsPlugin = if (sp.voiceIndex % 2 == 0) woman else man
        val a = e.synth(text, sp, speed, out)
        lastError = e.lastError
        return a
    }
}

/** (v2277) Nabra-82M: صوت ست فصحى (Apache-2.0 · oddadmix، نسخة int8 من marwanelamami). نفس تركيبة Kokoro بتاعة KemeTone */
object NabraModel {
    const val ID = "dub_tts_nabra"

    fun attach(group: String, sec: String) {
        val u = "https://huggingface.co/marwanelamami/nabra-82m-sherpa-onnx/resolve/main/"
        ModelDl.register(listOf(
            ModelDl.Entry(ID, group, "🎙 Nabra (ست فصحى)", 84,
                "صوت ست فصحى على الجهاز — محتاج مكتبة تشغيل الدبلجة، والتشكيل شغّال", "Apache-2.0", "dub-nabra",
                listOf(ModelDl.Part(u + "model.int8.onnx", "model.onnx", 80_000_000L), ModelDl.Part(u + "voices.bin", "voices.bin", 522_000L)),
                45, 0xFF6D4C41.toInt(), "", false, group, sec, "ar", "audio", "tts")
        ))
    }

    fun dir(): File? = ModelDl.byId(ID)?.let { ModelDl.ready(it) }

    /** متجه الصوت حسب طول الرموز (صف لكل طول، ٢٥٦ رقم) */
    fun style(n: Int): FloatArray? {
        val f = File(dir() ?: return null, "voices.bin")
        val rows = (f.length() / 1024L).toInt()
        if (rows <= 0) return null
        val b = ByteArray(1024)
        RandomAccessFile(f, "r").use { it.seek((n - 1).coerceIn(0, rows - 1) * 1024L); it.readFully(b) }
        val out = FloatArray(256)
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
        return out
    }
}

class NabraVoice {
    private var h = 0L
    var error = ""
        private set

    private fun open(): Boolean {
        if (h != 0L) return true
        val libs = DubModels.libsDir() ?: run { error = "مكتبة تشغيل الدبلجة مش متنزّلة"; return false }
        val model = NabraModel.dir()?.let { File(it, "model.onnx") } ?: run { error = "موديل Nabra مش متنزّل"; return false }
        if (!TvLib.ensure()) { error = "جسر الصوت (svbridge) مش اتحمّل على الجهاز"; return false }
        h = try { TvLib.nLoad(libs.absolutePath, model.absolutePath, 4) } catch (e: Throwable) { LogStore.err("Nabra:load", e); 0L }
        if (h == 0L) error = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "تحميل الموديل فشل" }
        return h != 0L
    }

    @Synchronized fun close() {
        val x = h; h = 0L
        if (x != 0L) try { TvLib.nFree(x) } catch (_: Throwable) {}
    }

    /** بيرجّع مدة الصوت بالملّي ثانية، أو null والسبب في error */
    @Synchronized fun synth(text: String, speed: Float, out: File): Long? {
        error = ""
        // قطع على حدود الكلمات عشان حد الموديل (٥١٠ رمز)
        val pieces = ArrayList<String>()
        val sb = StringBuilder()
        for (w in DubArabic.expandNumbers(text).trim().split(Regex("\\s+"))) {
            if (sb.isNotEmpty() && sb.length + w.length > 220) { pieces.add(sb.toString()); sb.setLength(0) }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(w)
        }
        if (sb.isNotEmpty()) pieces.add(sb.toString())
        val ids = pieces.map { KtG2p.ids(KtG2p.phones(it, msa = true)) }.filter { it.isNotEmpty() }
        if (ids.isEmpty()) { error = "مفيش حاجة تتنطق في الجملة"; return null }
        if (!open()) return null
        val got = ArrayList<FloatArray>()
        for (x in ids) {
            val n = minOf(x.size, 508)
            val tok = LongArray(n + 2)
            for (i in 0 until n) tok[i + 1] = x[i].toLong()
            val sty = NabraModel.style(n) ?: run { error = "ملف الصوت (voices) ناقص"; return null }
            val pcm = TvLib.nKt(h, tok, sty, speed.coerceIn(0.6f, 1.6f))
            if (pcm == null || pcm.isEmpty()) { error = try { TvLib.nLastErr() } catch (_: Throwable) { "" }.ifBlank { "التوليد رجّع صوت فاضي" }; return null }
            got.add(pcm)
        }
        val all = FloatArray(got.sumOf { it.size })
        var at = 0
        for (p in got) { p.copyInto(all, at); at += p.size }
        if (!DubWav.write(out, all, 24000)) { error = "كتابة ملف الصوت فشلت"; return null }
        return all.size * 1000L / 24000
    }
}
