package com.tttt.subtitler

/** (v1468) بلوكات المحركات القابلة للتوصيل: كل ما هو خاص بمحرك (معرّفاته، أوضاعه، أسماؤه، بريستاته، خطط بدئه) يعيش هنا — المشغل بيسأل الريجستري بس، جاهز لتوصيل محركات تانية. */
object EngineBlocks {
    /** تعريف محرك تفريغ/ترجمة */
    class Block(
        val id: String,            // المعرّف الداخلي
        val nameAr: String,        // الاسم المعروض
        val icon: String,          // الأيقونة
        val cfgEngineTag: String,  // القيمة اللي بتتكتب في tr_engine
        val modeWav: String,       // tr_mode_id لوضع WAV
        val modeAac: String,       // tr_mode_id لوضع AAC
        val modeTxOnly: String     // tr_mode_id لوضع «تفريغ بس»
    ) {
        fun modeId(wav: Boolean): String = if (wav) modeWav else modeAac
        fun isOwnMode(id: String): Boolean = id == modeWav || id == modeAac
        fun audioModeName(id: String): String = if (id == modeWav) "WAV" else "AAC"
        fun label(): String = icon + " " + nameAr
    }

    /** ☁ جيميناي — المحرك الوحيد حاليًا */
    val GEMINI = Block("gemini", "جيميناي", "☁", "gem", "g_wav", "g_aac", "ai_only")

    /** كل البلوكات المركّبة — محرك واحد دلوقتي؛ التوسعة = إضافة بلوك هنا */
    val ALL: List<Block> = listOf(GEMINI)

    /** المحرك الحالي — لما يتركّب أكتر من محرك هيتقري من الإعدادات */
    fun current(): Block = GEMINI

    /** خطة ترجمة بالمحرك الحالي */
    fun translatePlan(dia: String): TrWizard.Plan = TrWizard.Plan("online", TrWizard.CURRENT, "", "", current().id, dia = dia)

    /** خطة «تفريغ بس» بالمحرك الحالي */
    fun transcribePlan(): TrWizard.Plan = TrWizard.Plan("online", "transcript", "", "", current().id, only = true)

    /** بريستات السرعة (أسماء الأكشن جزء من بروتوكول الموبايل/التلفزيون): أكشن → قيم Cfg */
    private val SPEED_PRESETS: Map<String, Map<String, String>> = mapOf(
        "tr_gem_acc" to mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "2", "fastmode" to "0"),   // 🎯 دقيق
        "tr_gem_fast" to mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "0", "fastmode" to "0"),
        "tr_gem_quick" to mapOf("tr_bal" to "0", "tr_one" to "0", "fastmode" to "1"),                       // ⚡ سريع
        "tr_gem_bal" to mapOf("tr_bal" to "1", "tr_one" to "0", "fastmode" to "0")                          // ⚖ متوازن
    )

    /** تطبيق بريست سرعة بالاسم — false لو الاسم مش بريست */
    fun applySpeedPreset(action: String): Boolean {
        val p = SPEED_PRESETS[action] ?: return false
        for ((k, v) in p) Cfg.put(k, v)
        return true
    }
}
