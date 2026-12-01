package com.tttt.subtitler

/** (v1491) ☁ جيميناي: أول EnginePlug. معرّفاته وأوضاعه وبريستات سرعته هنا (كانت في EngineBlocks) */
object GemPlug : EnginePlug {
    override val id = "gemini"
    override val nameAr = "جيميناي"
    override val icon = "☁"
    override val modeWav = "g_wav"
    override val modeAac = "g_aac"
    override val modeTxOnly = "ai_only"
    override val caps = EngineCaps(dialect = true, tone = true, visual = true, translates = true, transcribeOnly = true, balanced = true, fileTranslate = true, audioIn = true, imageIn = true, search = true, json = true)
    override val keysHintTr = " · ٧٥٪ بتنسخ و٢٥٪ بتترجم بالسياق"
    override val keys = object : EngineKeys {
        override fun all(): List<String> = Cfg.allMainKeys()
        override fun add(k: String): Boolean {
            if (has(k)) return false
            Cfg.p.edit().putString("keys", (Cfg.keys("keys") + k).joinToString("\n")).apply(); return true
        }
        override fun summary(): String = "أساسي: " + Cfg.keys("keys").size + " · إضافي: " + Cfg.keys("extra").size + " · احتياطي: " + Cfg.keys("backup").size
    }
    override fun createSession(a: EngineSessionArgs): EngineBackend = LocalEngine(Engine(a.conf, a.openSource, a.store, a.host, a.pb))
    override val speedPresets = listOf(
        SpeedPreset("tr_gem_acc", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "2", "fastmode" to "0")),   // 🎯 دقيق
        SpeedPreset("tr_gem_fast", mapOf("tr_bal" to "0", "tr_one" to "0", "dual_listen" to "0", "fastmode" to "0")),
        SpeedPreset("tr_gem_quick", mapOf("tr_bal" to "0", "tr_one" to "0", "fastmode" to "1")),                       // ⚡ سريع
        SpeedPreset("tr_gem_bal", mapOf("tr_bal" to "1", "tr_one" to "0", "fastmode" to "0"))                          // ⚖ متوازن
    )
}
