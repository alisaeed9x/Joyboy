package com.tttt.subtitler

import android.app.Activity

/**
 * (v1529) محرك جروك — تفريغ Whisper + ترجمة gpt-oss على Groq.
 * فيه الوضعين: «تفريغ بس» و«تفريغ + ترجمة». مستقل تمامًا عن جيميناي وعن المشغّل (EnginePlug بس).
 * التسجيل: سطر في EngineList.BASE.
 */
object GroqPlug : EnginePlug {
    override val id = "groq"
    override val nameAr = "جروك"
    override val icon = "⚡"
    override val modeWav = "q_wav"
    override val modeAac = "q_aac"
    override val modeTxOnly = "q_tx"
    override val caps = EngineCaps(dialect = true, tone = true, translates = true, transcribeOnly = true)
    override val speedPresets: List<SpeedPreset> = emptyList()

    override val keys: EngineKeys = GroqKeys
    override val syncKeyFields: Map<String, String> = mapOf("keys" to "e.groq.keys", "model" to "e.groq.model")

    override val keyHint: String get() = "gsk_… مفتاح Groq (مجاني من console.groq.com/keys)"
    override val keysHintTr: String get() = "المفاتيح بتتبدّل تلقائي لو واحد خلّص الكوتا"
    override val netHost: String get() = "api.groq.com"

    override val hasModelChoice: Boolean get() = true
    override fun modelIds(): List<String> = listOf(GroqCfg.STT_DEFAULT, "whisper-large-v3")
    override fun listModels(key: String): List<ModelRow> = GroqApi.listModels(key)
    override fun currentModel(): String = GroqCfg.sttModel()
    override fun setModel(id: String) { GroqCfg.cfg.put("model", id.trim()) }
    override fun modelName(): String = GroqCfg.sttModel()
    override val modelDefault: String get() = GroqCfg.STT_DEFAULT
    override fun modelNote(): String = "التفريغ: " + GroqCfg.sttModel() + " · الترجمة: " + GroqCfg.chatModel()
    override fun engineLabel(c: Conf): String = nameAr + " · " + c.model.removePrefix("whisper-")

    override val choices: List<EngineChoice> = listOf(
        EngineChoice(
            "chunk_i", "⏱ طول الباتش",
            "كل باتش بيتبعت لجروك مرة واحدة",
            "الباتش الأقصر بيبدأ الترجمة أسرع بس بيستهلك طلبات أكتر من حصة جروك",
            1,
            listOf("⚡ ٦٠ ثانية", "⚖ ٣ دقايق", "🐢 ٥ دقايق"),
            listOf("٦٠ث", "٣د", "٥د"),
            listOf("⏱ الباتش ٦٠ ثانية", "⏱ الباتش ٣ دقايق", "⏱ الباتش ٥ دقايق")
        )
    )

    override val textSettings: List<EngineText> = listOf(
        EngineText("chat_model", "🧠 موديل الترجمة", "اسم موديل Groq اللي بيترجم النص — سيبه فاضي للافتراضي", GroqCfg.CHAT_DEFAULT)
    )

    override fun textVal(key: String): String = if (key == "chat_model") GroqCfg.cfg.str("chat_model", "").trim() else ""

    override fun setText(key: String, v: String) {
        if (key == "chat_model") GroqCfg.cfg.put("chat_model", v.trim())
    }

    override fun keyGuide(act: Activity, onKey: (String) -> Unit) {
        act.groqKeyDialog(true) { k -> if (k != null) onKey(k) }
    }

    override fun ensureKeysSoft(act: Activity, onDone: () -> Unit) = act.groqEnsureKeysSoft(onDone)

    override fun ensureKeys(act: Activity, onDone: () -> Unit) = act.groqEnsureKeys(onDone)

    override fun needKey(act: Activity, onSaved: () -> Unit): Boolean = act.groqNeedKey(onSaved)

    override fun settingsSection(act: Activity, ui: Ui, th: Theme): EngineSettingsUi? = GroqSettings(act, ui, th)

    override fun createSession(a: EngineSessionArgs): EngineBackend = GroqSession(a.conf, a.openSource, a.store, a.host)
}
