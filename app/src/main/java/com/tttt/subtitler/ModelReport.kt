package com.tttt.subtitler

/** (v2204) تقرير الموديلات المنزّلة في اللوج: مين هيشتغل في التشغيلة دي ومين لأ وليه */
object ModelReport {
    private const val TAG = "🧩 الموديلات: "

    fun translation(engId: String, log: (String) -> Unit) {
        try {
            val caps = EngineRegistry.byId(engId)?.caps
            val local = caps?.onDevice == true
            val audio = local || caps?.audioTools == true
            val text = audio || caps?.cloudAsr == true
            val dnz = ToolBox.dnzOn() && audio
            val pnc = ToolBox.punctOn() && text
            val dia = ToolBox.diarOn() && local
            val emb = ToolBox.diaEmbId(ToolBox.diaEmbActive())
            val halu = local && ToolBox.halfiltOn()
            report("ترجمة (محرك $engId)", log) { id ->
                when {
                    id == "sense-libs2" -> use(engId == "sense" || dnz || pnc || dia, "مكتبة تشغيل", "مفيش حاجة محتاجاها في التشغيلة دي")
                    id == "sense-model" -> use(engId == "sense", "هو اللي بيفرّغ", "المحرك المختار غيره")
                    id == "sense-vad" -> use(engId == "sense" || halu, "كشف الصمت", "للتفريغ على الجهاز بس")
                    id.startsWith("tgasr-") -> use(engId == "tgasr", "تفريغ تليجرام", "المحرك المختار غيره")
                    id.startsWith("arasr-") -> use(engId == "arasr", "تفريغ عربي", "المحرك المختار غيره")
                    id == ToolBox.DNZ_ID -> use(dnz, "تنقية الصوت", if (!ToolBox.dnzOn()) "مقفولة من الإعدادات" else "المحرك ده مش بيستخدمها")
                    id == ToolBox.PNC_ID -> use(pnc, "ترقيم (إنجليزي/صيني بس)", if (!ToolBox.punctOn()) "مقفول من الإعدادات" else "المحرك ده مش بيستخدمه")
                    id == ToolBox.DIA_ID -> use(dia, "تقسيم المتكلمين", if (!ToolBox.diarOn()) "مقفول من الإعدادات" else "مع التفريغ على الجهاز بس")
                    id == emb -> use(dia, "بصمة الصوت المختارة", "تقسيم المتكلمين مش شغّال")
                    id.startsWith("dub_") -> use(false, "", "بتاع الدبلجة، مش الترجمة")
                    else -> other(id)
                }
            }
            if (ToolBox.dnzOn() && !ModelDl.isReady(ToolBox.DNZ_ID)) log(TAG + "⚠ التنقية متفعّلة بس موديلها مش منزّل")
            if (ToolBox.diarOn() && !ModelDl.isReady(ToolBox.DIA_ID)) log(TAG + "⚠ تقسيم المتكلمين متفعّل بس موديله مش منزّل")
        } catch (e: Throwable) { LogStore.err("ModelReport:tr", e) }
    }

    fun dub(log: (String) -> Unit) {
        try {
            val tts = DubSet.tts()
            val voice = when {
                tts == DubSet.TTS_ANDROID || GeminiTts.isGemini(tts) -> ""
                DubVoices.isPool(tts) -> DubModels.LIBS_ID
                tts == KemeToneTts.ID || tts == KemeMixTts.ID -> KemeModel.ID
                else -> DubModels.variant(tts).entryId
            }
            val dia = DubSet.diar()
            val emb = ToolBox.diaEmbId(ToolBox.diaEmbActive())
            val sep = DubSet.sep() == DubSet.SEP_MODEL
            val tashk = DubSet.tashkeelNow() == DubSet.TASHK_LOCAL
            report("دبلجة (الصوت المختار: $tts)", log) { id ->
                when {
                    DubVoices.isPool(tts) && id in DubVoices.need(tts) -> "✅ من أصوات المحرك المختار"
                    id == voice -> "✅ هو الصوت اللي هينطق"
                    tts == KemeMixTts.ID && id == DubModels.MODEL_ID -> "✅ صوت الرجالة في الخليط"
                    id.startsWith("dub_tts_") && id != DubModels.LIBS_ID -> "➖ مش مستخدم: صوت تاني هو المختار"
                    id == DubModels.LIBS_ID -> use(voice.isNotEmpty() || tashk, "مكتبة تشغيل", "الصوت المختار مش محتاجها")
                    id.startsWith("dub_tashkeel") -> use(tashk, "تشكيل على الجهاز", "التشكيل مش على الجهاز")
                    id == ToolBox.DIA_ID -> use(dia, "تحديد المتكلمين", "مقفول من إعدادات الدبلجة")
                    id == emb -> use(dia, "بصمة الصوت المختارة", "تحديد المتكلمين مقفول")
                    id == KaraokeTool.KARA_ID -> use(sep, "فصل الكلام عن الموسيقى", "الدبلجة على «خفض بس»")
                    id == "sense-libs2" -> use(dia || sep, "مكتبة تشغيل", "مفيش حاجة محتاجاها")
                    id.startsWith("tool-mlkit-") -> use(DubSet.offline(), "ترجمة من غير نت", "الدبلجة مش في وضع من غير نت")
                    id.startsWith("sense-") || id.startsWith("arasr-") || id.startsWith("tgasr-") || id == ToolBox.DNZ_ID || id == ToolBox.PNC_ID -> "➖ بتاع الترجمة، مش الدبلجة"
                    else -> other(id)
                }
            }
            if (voice.isNotEmpty() && !ModelDl.isReady(voice)) log(TAG + "⚠ موديل الصوت المختار مش منزّل — هيتستخدم بديل")
            if (dia && !ModelDl.isReady(ToolBox.DIA_ID)) log(TAG + "⚠ تحديد المتكلمين متفعّل بس موديله مش منزّل")
            if (sep && !ModelDl.isReady(KaraokeTool.KARA_ID)) log(TAG + "⚠ الفصل متفعّل بس موديله مش منزّل")
        } catch (e: Throwable) { LogStore.err("ModelReport:dub", e) }
    }

    private fun use(on: Boolean, what: String, why: String): String = if (on) "✅ شغّال: $what" else "➖ مش مستخدم: $why"

    private fun other(id: String): String = when {
        id.startsWith("prot-") -> "➖ للحماية، ملوش تأثير على الترجمة أو الدبلجة"
        id.startsWith("tool-diar") || id.contains("eres") || id.contains("titan") -> "➖ بصمة صوت منزّلة بس مش هي المختارة"
        else -> "➖ مش داخل في التشغيلة دي"
    }

    private fun report(title: String, log: (String) -> Unit, state: (String) -> String) {
        val have = ModelDl.all().filter { ModelDl.ready(it) != null }
        log(TAG + "بداية $title — المنزّل " + have.size)
        for (e in have) log(TAG + e.label + " ← " + state(e.id))
    }
}
