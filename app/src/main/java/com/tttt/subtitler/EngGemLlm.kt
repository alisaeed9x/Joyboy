package com.tttt.subtitler

/** (v1503) مكالمات جيميناي للميزات الجانبية (ما اتجرّبش على جهاز). الموديل: خفيف = Models.DEFAULT، غيره = موديل الإعدادات */
object GemLlm : EngineLlm {
    override fun keys(wide: Boolean): List<String> = GemKeys.audioShare()   // (v1711) = كل المفاتيح الموحدة — مفيش نصيب بصري منفصل تاني
    override fun visionKeys(): List<String> = GemKeys.visualAll().filter { it.length > 10 }.distinct()   // (v1780) مفاتيح البصري منفصلة (vkeys) · (v1530) المفاتيح موحدة · (v1711) البصري بياخد كل المفاتيح زي الصوتي

    private fun model(light: Boolean): String =
        if (light) Models.DEFAULT else Cfg.str("e.gemini.model", Models.DEFAULT).trim().ifEmpty { Models.DEFAULT }

    /** (v1780) موديل البصري المنفصل (فاضي = نفس موديل الصوتي) */
    private fun vmodel(): String = Cfg.str("e.gemini.vmodel", "").trim().ifEmpty { model(false) }

    override fun call(key: String, r: LlmReq): LlmRes {
        val to = r.timeoutMs
        try {
            if (to != null) Api.readTimeoutOverride.set(to)
            val img = r.image
            if (img != null) return LlmRes(Api.generateImage(r.model ?: vmodel(), key, r.prompt, img, r.maxTokens, r.temp, r.system, r.owner).text)
            r.model?.let { return LlmRes(Api.generateModel(it, key, r.prompt, r.audio, r.maxTokens, r.temp, r.json, r.search, GemPlug.llmTuning).text) }
            return LlmRes(Api.generate(model(r.light), key, r.prompt, r.audio, r.maxTokens, r.temp, r.json, r.search, GemPlug.llmTuning).text)
        } catch (e: ApiErr) { throw LlmErr(e.code, e.message ?: "")
        } catch (e: NoKey) { throw LlmErr(401, e.message ?: "")
        } finally { if (to != null) try { Api.readTimeoutOverride.remove() } catch (_: Throwable) {} }
    }
}
