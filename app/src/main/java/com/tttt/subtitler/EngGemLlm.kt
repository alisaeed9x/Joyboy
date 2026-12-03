package com.tttt.subtitler

/** (v1503) مكالمات جيميناي للميزات الجانبية (ما اتجرّبش على جهاز). الموديل: خفيف = Models.DEFAULT، غيره = موديل الإعدادات */
object GemLlm : EngineLlm {
    override fun keys(wide: Boolean): List<String> = GemKeys.audioShare()   // (v1588) الاستعلامات الجانبية بتاعة الصوتي ماتلمسش نصيب البصري في الهجين (كانت GemKeys.all() بتضرب مفاتيح البصري ← ٤٢٩)
    override fun visionKeys(): List<String> = GemKeys.visualShare().filter { it.length > 10 }.distinct()   // (v1530) المفاتيح موحدة: النصيب البصري (٢٥٪ في الهجين، الكل في بصري بس)

    private fun model(light: Boolean): String =
        if (light) Models.DEFAULT else Cfg.str("e.gemini.model", Models.DEFAULT).trim().ifEmpty { Models.DEFAULT }

    override fun call(key: String, r: LlmReq): LlmRes {
        val to = r.timeoutMs
        try {
            if (to != null) Api.readTimeoutOverride.set(to)
            val img = r.image
            if (img != null) return LlmRes(Api.generateImage(r.model ?: model(false), key, r.prompt, img, r.maxTokens, r.temp, r.system, r.owner).text)
            r.model?.let { return LlmRes(Api.generateModel(it, key, r.prompt, r.audio, r.maxTokens, r.temp, r.json, r.search, GemPlug.llmTuning).text) }
            return LlmRes(Api.generate(model(r.light), key, r.prompt, r.audio, r.maxTokens, r.temp, r.json, r.search, GemPlug.llmTuning).text)
        } catch (e: ApiErr) { throw LlmErr(e.code, e.message ?: "")
        } catch (e: NoKey) { throw LlmErr(401, e.message ?: "")
        } finally { if (to != null) try { Api.readTimeoutOverride.remove() } catch (_: Throwable) {} }
    }
}
