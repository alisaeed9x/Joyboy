package com.tttt.subtitler

import java.io.File

/**
 * (v2174) الدبلجة من غير نت: تشكيل libtashkeel على الجهاز (MIT) + ترجمة ML Kit.
 * فتح الموديل بيستخدم نفس جلسة ONNX الخام بتاعة TvLib (ortbridge.cpp). ما اتجرّبش على جهاز.
 */
object TkLib {
    @JvmStatic external fun nRun(h: Long, chars: LongArray, hints: LongArray): ByteArray?
}

object DubTkModel {
    const val ID = "dub_tashkeel_libtashkeel"
    private const val URL = "https://raw.githubusercontent.com/mush42/libtashkeel/9b91c2dbc3dc4085dc4f77a9e250e5dd095d7d0c/crates/core/data/ort/model.onnx"
    private const val SHA = "52c40d42ca094ff9ff07a091d0a1eafd7baa5cf2388e60a9cc89bacd8e5e955f"

    fun attach() {
        ModelDl.register(listOf(
            ModelDl.Entry(ID, "🎙 دبلجة عربية (Tiny-Voca)", "✍ تشكيل على الجهاز (libtashkeel)", 5,
                "بيشكّل الجمل من غير نت — محتاج كمان مكتبات التشغيل", "MIT (libtashkeel) — حر", "dub-tashkeel",
                listOf(ModelDl.Part(URL, "tashkeel.onnx", 4_500_000L, false, SHA)),
                45, 0xFF6D4C41.toInt(), "", false, "🎙 دبلجة عربية (Tiny-Voca)", "دبلجة: صوت عربي على الجهاز (Tiny-Voca)", "ar", "text", "tts")
        ))
    }

    fun libs(): File? = DubModels.libsDir() ?: SensePlug.libsDir()
    fun dir(): File? = ModelDl.byId(ID)?.let { ModelDl.ready(it) }
    fun ready(): Boolean = libs() != null && dir() != null
    fun whyNot(): String = when {
        libs() == null -> "مكتبات التشغيل مش متنزّلة"
        dir() == null -> "موديل التشكيل مش متنزّل"
        else -> ""
    }
}

/** جداول libtashkeel وتجهيز النص (منطق نقي) */
object TkText {
    private const val CHARS = "_ #!\"()-./:[]«»،؛؟ءآأؤإئابةتثجحخدذرزسشصضطظعغفقكلمنهوىي"
    private val IDS: Map<Char, Long> = CHARS.withIndex().associate { it.value to it.index.toLong() }
    private val OUT = arrayOf("", "", "\u064B", "\u064C", "\u064D", "\u064E", "\u064F", "\u0650",
        "\u0651\u064B", "\u0651\u064C", "\u0651\u064D", "\u0651\u064E", "\u0651\u064F", "\u0651\u0650", "\u0652")

    private fun isMark(c: Char): Boolean = c in '\u064B'..'\u0652'

    /** رقم التلميح للتشكيل الموجود أصلًا (1 = مفيش). الشدة ممكن تيجي قبل الحركة أو بعدها */
    private fun hintId(m: String): Long {
        if (m.isEmpty()) return 1L
        if (m == "\u0651") return 15L
        val n = if (m.length == 2 && m[1] == '\u0651') "\u0651" + m[0] else m
        val i = OUT.indexOf(n)
        return if (i >= 2) i.toLong() else 1L
    }

    /** بيرجّع النص مشكول، أو null لو الموديل فشل. run(أرقام الحروف، التلميحات) ← رقم الحركة لكل حرف */
    fun apply(text: String, run: (LongArray, LongArray) -> ByteArray?): String? {
        val t = text.trim()
        val ids = ArrayList<Long>()
        val hints = ArrayList<StringBuilder>()
        val at = IntArray(t.length) { -1 }
        var last = -1
        for ((i, c) in t.withIndex()) {
            if (isMark(c)) { if (last >= 0) hints[last].append(c); continue }
            val id = IDS[c] ?: if (c in '0'..'9' || c in '\u0660'..'\u0669') IDS['#'] else null
            if (id == null) { last = -1; continue }
            at[i] = ids.size
            last = ids.size
            ids.add(id)
            hints.add(StringBuilder())
        }
        if (ids.isEmpty()) return t
        val out = run(ids.toLongArray(), LongArray(ids.size) { hintId(hints[it].toString()) }) ?: return null
        if (out.size != ids.size) return null
        val sb = StringBuilder()
        var keep = false
        for ((i, c) in t.withIndex()) {
            if (isMark(c)) { if (keep) sb.append(c); continue }
            sb.append(c)
            val k = at[i]
            keep = k < 0
            if (k >= 0) sb.append(OUT.getOrElse(out[k].toInt()) { "" })
        }
        return sb.toString()
    }
}

/** تشكيل على الجهاز — الجلسة بتتفتح مرة وتفضل للتطبيق (الموديل ٥ ميجا) */
class LocalTashkeel : DubTashkPlugin {
    override val id = "local"
    override val label = "تشكيل على الجهاز"
    override val caps = DubCaps(languages = listOf("ar"), offline = true, overlap = true)

    companion object {
        private var h = 0L
        @Synchronized private fun handle(): Long {
            if (h != 0L) return h
            val libs = DubTkModel.libs() ?: return 0L
            val md = DubTkModel.dir() ?: return 0L
            if (!TvLib.ensure()) return 0L
            h = try { TvLib.nLoad(libs.absolutePath, File(md, "tashkeel.onnx").absolutePath, 2) } catch (e: Throwable) { LogStore.err("Tashkeel:load", e); 0L }
            return h
        }
    }

    override fun tashkeel(segs: List<DubSeg>, report: (String) -> Unit): Boolean {
        val hd = handle()
        if (hd == 0L) { report("⚠ التشكيل المحلي مش جاهز: " + DubTkModel.whyNot().ifBlank { "الموديل مافتحش" }); return false }
        var ok = 0
        for (s in segs) {
            val src = s.translatedText ?: continue
            val r = try { TkText.apply(src) { a, b -> TkLib.nRun(hd, a, b) } } catch (e: Throwable) { LogStore.err("Tashkeel:run", e); null }
            if (r != null) { s.diacritizedText = r; ok++ }
        }
        report("✍ تشكيل على الجهاز " + ok + "/" + segs.size)
        return ok > 0
    }
}

/** ترجمة ML Kit للدبلجة: فصحى بس، وجودتها أقل من المحركات السحابية */
class MlKitDubTrans : DubTransPlugin {
    companion object {
        const val ID = "mlkit"
        const val NAME = "ML Kit (من غير نت)"
    }
    override val id = ID
    override val label = NAME
    override val caps = DubCaps(languages = listOf("ar"), offline = true, overlap = true)

    override fun translate(segs: List<DubSeg>, target: String, report: (String) -> Unit): Boolean {
        val out = MlKitTr.translate(segs.map { it.sourceText }, "auto", target, report)
        var ok = 0
        for ((i, s) in segs.withIndex()) {
            val t = out.getOrNull(i)
            if (!t.isNullOrBlank()) { s.translatedText = t; ok++ }
        }
        return ok > 0
    }
}
