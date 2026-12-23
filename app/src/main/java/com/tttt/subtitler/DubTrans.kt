package com.tttt.subtitler

/**
 * (v2155) مزوّدات الترجمة والتشكيل للدبلجة — كل واحد Plugin مستقل بعقده (خطة الدبلجة القسم ١ و٣.٢ و٣.٣).
 *
 * قاعدة المشروع (القسم ١٤): مفيش محرك ترجمة جديد. الترجمة بتعدّي على موزّع الترجمة الموجود
 * (SubFileTr.translate) بنفس مفاتيح المحرك وإعداداته — فجيميناي افتراضي وجروك اختيار من نفس القايمة،
 * من غير أي كود جديد لكل مزوّد، ومن غير مفتاح تاني ولا مسار ترجمة موازي.
 */

/** ترجمة الدبلجة بالمحرك المختار (معرّف محرك مسجّل في EngineRegistry) */
class EngineDubTrans(private val engId: String) : DubTransPlugin {
    override val id: String = engId
    override val label: String = try { EngineRegistry.byId(engId)?.nameAr ?: engId } catch (_: Throwable) { engId }
    override val caps = DubCaps(languages = listOf("ar"), offline = false, streaming = false, overlap = true, ramMb = 0)

    override fun translate(segs: List<DubSeg>, target: String, report: (String) -> Unit): Boolean {
        val todo = segs.filter { it.sourceText.isNotBlank() }
        if (todo.isEmpty()) return true
        // كل جملة بتفضل بمعرّفها: الموزّع بيرجّع سطر لكل cue بنفس الترتيب
        val cues = todo.map { SubFileTr.Cue(it.startMs / 1000.0, it.endMs / 1000.0, it.sourceText) }
        val out = try {
            SubFileTr.translate(cues, id, report, { false }, langOv = DubSet.style(), srcLang = null)
        } catch (e: Throwable) {
            report("⚠ الترجمة فشلت: " + (e.message ?: e.javaClass.simpleName).take(120))
            return false
        }
        if (out.error.isNotBlank()) { report("⚠ " + out.error.take(160)); return false }
        var ok = 0
        for ((i, s) in todo.withIndex()) {
            val t = out.texts.getOrNull(i)?.trim().orEmpty()
            if (t.isNotEmpty()) { s.translatedText = t; s.status = DubSegStatus.TRANSLATED; ok++ }
            else { s.status = DubSegStatus.FAILED; s.error = "ترجمة فاضية" }
        }
        report("🌐 " + label + ": " + ok + "/" + todo.size)
        return ok > 0
    }
}

/**
 * تشكيل عربي بمحرك نصي (نفس محرك الترجمة) — مرحلة مستقلة قبل الصوت.
 * بيسيب النص المترجم زي ما هو وبيحط المشكول جنبه، وأي فشل بيتخطى بدل ما يوقف الدبلجة (القسم ٣.٣).
 */
class LlmTashkeel : DubTashkPlugin {
    override val id = "cloud"
    override val label = "تشكيل بمحرك النص"
    override val caps = DubCaps(languages = listOf("ar"), offline = false, streaming = false, overlap = true, ramMb = 0)

    private fun clean(line: String): String {
        var s = line.trim()
        s = s.removePrefix("- ").removePrefix("• ")
        // شيل ترقيم أول السطر «١.» أو «1)»
        val m = Regex("^\\s*[0-9٠-٩]{1,3}\\s*[.)\\-:]\\s*").find(s)
        if (m != null && m.range.first == 0) s = s.substring(m.range.last + 1).trim()
        return s
    }

    override fun tashkeel(segs: List<DubSeg>, report: (String) -> Unit): Boolean {
        val llm = try { EngineRegistry.llm() } catch (_: Throwable) { null }
        if (llm == null) { report("المحرك الحالي مابيدعمش طلبات نص — التشكيل اتخطى"); return false }
        val keys = try { llm.keys() } catch (_: Throwable) { emptyList() }
        if (keys.isEmpty()) { report("مفيش مفتاح للمحرك الحالي — التشكيل اتخطى"); return false }
        var ok = 0
        for (batch in segs.chunked(16)) {
            if (batch.isEmpty()) continue
            val lines = batch.map { it.translatedText?.trim().orEmpty() }
            val sb = StringBuilder()
            sb.append("شكّل النص العربي الجاي تشكيلاً كاملاً (حركات على كل حرف).\n")
            if (DubSet.style() == "مصري") sb.append("النص عامية مصرية: شكّله على النطق المصري، من غير إعراب فصحى في أواخر الكلمات.\n")
            sb.append("قواعد: ما تغيّرش ولا كلمة ولا حرف ولا رقم، ما تضيفش شرح، ")
            sb.append("ورجّع كل سطر برقمه بنفس الشكل «رقم| النص» — سطر واحد لكل سطر داخل.\n\n")
            for ((k, l) in lines.withIndex()) sb.append(k + 1).append("| ").append(l.replace('\n', ' ')).append('\n')
            var text = ""
            for (key in keys.take(4)) {
                text = try { llm.call(key, LlmReq(sb.toString(), maxTokens = 8192, temp = 0.0)).text }
                catch (e: Throwable) { report("⚠ التشكيل: " + (e.message ?: e.javaClass.simpleName).take(100)); "" }
                if (text.isNotBlank()) break
            }
            if (text.isBlank()) break
            // (v2194) كل سطر برقمه: لو سطر ناقص بيتساب هو بس، مش الدفعة كلها
            val rows = text.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("```") }
            val numbered = Regex("^([0-9٠-٩]{1,3})\\s*\\|\\s*(.*)$")
            val byNum = HashMap<Int, String>()
            for (r in rows) numbered.find(r)?.let { m -> m.groupValues[1].toIntOrNull()?.let { byNum[it - 1] = m.groupValues[2].trim() } }
            if (byNum.isEmpty() && rows.size == lines.size) rows.forEachIndexed { i, r -> byNum[i] = clean(r) }
            if (byNum.size < lines.size) report("⚠ التشكيل رجّع " + byNum.size + " سطر من " + lines.size)
            for ((i, s) in batch.withIndex()) {
                val d = byNum[i] ?: continue
                // لو الموديل رجّع نفس النص من غير حركات، مانسجّلش نجاح كاذب
                if (d.isNotBlank()) { s.diacritizedText = d; if (d != lines[i]) ok++ }
            }
        }
        for (s in segs) if (s.diacritizedText.isNullOrBlank()) s.diacritizedText = s.translatedText
        report("✍ تشكيل " + ok + "/" + segs.size)
        return ok > 0
    }
}

/** بدون تشكيل: النص المترجم بيتنطق زي ما هو — واللوج بيقول كده صريح */
class NoTashkeel : DubTashkPlugin {
    override val id = "none"
    override val label = "من غير تشكيل"
    override val caps = DubCaps(languages = listOf("ar"), offline = true, overlap = true)

    override fun tashkeel(segs: List<DubSeg>, report: (String) -> Unit): Boolean {
        for (s in segs) s.diacritizedText = s.translatedText
        report("✍ التشكيل مقفول من الإعدادات — النص بيتنطق من غير حركات")
        return true
    }
}
