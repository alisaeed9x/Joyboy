package com.tttt.subtitler

/**
 * (v1494) إعدادات كل محرك بمساحة أسماء خاصة: e.<id>.<key> (R3). المشغّل بيوصل لإعدادات المحرك الحالي من EngineRegistry.cfg() بس.
 * ما اتجرّبش على جهاز.
 */
class EngineCfg(val id: String) {
    fun key(n: String): String = "e.$id.$n"
    fun str(n: String, d: String = ""): String = Cfg.str(key(n), d)
    fun bool(n: String, d: Boolean): Boolean = Cfg.bool(key(n), d)
    fun int(n: String, d: Int): Int = Cfg.int(key(n), d)
    fun put(n: String, v: String) = Cfg.put(key(n), v)

    companion object {
        /** مفاتيح كانت عامة (قديمة) واتنقلت لمساحة المحرك (جيميناي كان الوحيد وقتها) */
        val LEGACY = listOf("tr_bal", "tr_one", "fastmode", "dual_listen", "tr_mode_id", "keys", "extra", "backup", "viskeys", "keymodes", "nmain", "nback", "model", "kmode")   // (v1517) R4: + مفاتيح جيميناي وحقول توزيعها والموديل ووضع المفاتيح
        const val LEGACY_OWNER = "gemini"
        /** (v1517) مفتاح قديم عام ← مكانه في مساحة المحرك (بيترجم النسخ الاحتياطية القديمة عند الاستعادة) */
        fun legacyTarget(k: String): String? = if (k in LEGACY) "e.$LEGACY_OWNER.$k" else null

        /**
         * هجرة دايمة (idempotent): أي مفتاح قديم لسه موجود بيتنقل لـ e.gemini.<key> بنفس النوع وبيتمسح القديم؛ وtr_engine=gem بيتحوّل لـ engine_id.
         * بتشتغل مع كل بدء، فاستعادة نسخة احتياطية قديمة ما بتضيّعش القيم.
         */
        fun migrate(p: android.content.SharedPreferences) {
            val all = p.all
            val e = p.edit(); var any = false
            for (k in LEGACY) {
                if (!all.containsKey(k)) continue
                val nk = "e.$LEGACY_OWNER.$k"
                if (!all.containsKey(nk)) {
                    when (val v = all[k]) { is Boolean -> e.putBoolean(nk, v); is Int -> e.putInt(nk, v); is String -> e.putString(nk, v); else -> {} }
                }
                e.remove(k); any = true
            }
            // (v1530) توحيد المصدر والمفاتيح: tr_src بقى المصدر الحقيقي (صوتي/بصري) — الهاردسب خانة جوه البصري (e.gemini.hardsub)، ومفاتيح البصري المنفصلة بتنطي في القايمة الموحدة. idempotent وبتشتغل كل بدء
            run {
                val srcSet = all.containsKey("tr_src")
                val src = all["tr_src"] as? String
                val visOn = CfgCodec.str(all["e.gemini.visual_on"], "0") == "1"
                val hardOn = CfgCodec.str(all["e.gemini.hardsub"], "0") == "1"
                val vaOn = CfgCodec.str(all["vis_auto"], "0") == "1"
                val hardWire = (all["tr_vkind"] as? String) == "hard" || CfgCodec.str(all["hard_mode"], "0") == "1"
                if (!srcSet) {
                    if (hardWire || (hardOn && !visOn && !vaOn)) { e.putString("tr_src", "visual"); if (hardWire) e.putString("e.gemini.vscope", "1"); any = true }   // (v1550) وضع الهاردسب لوحده القديم ← هاردسب بس (والخانة بتفضل مفعّلة)
                    else if (visOn || vaOn) { e.putString("tr_src", "visual"); any = true }   // البصري التلقائي القديم ← بصري بس · (v1711) الوضع المشطوب اتشال
                } else if (hardWire && (src != "visual" || (all["e.gemini.vscope"] as? String) != "1")) { e.putString("tr_src", "visual"); e.putString("e.gemini.vscope", "1"); any = true }   // (v1730 — 2a) هاردسب القديم ← بصري + نطاق هاردسب بس (hardsub ما بيتكتبش)
                if (hardWire && !all.containsKey("e.gemini.hardsub")) { e.putString("e.gemini.hardsub", "1"); any = true }
                val vk = ((all["e.gemini.viskeys"] as? String ?: "") + "\n" + (all["viskeys"] as? String ?: "")).split('\n').filter { it.isNotBlank() }   // طيّ مفاتيح البصري المنفصلة (القديمة والمهاجرة) في الموحدة
                if (all.containsKey("e.gemini.viskeys") || all.containsKey("viskeys")) {
                    if (vk.isNotEmpty()) {
                        val cur = (all["e.gemini.keys"] as? String ?: "").split('\n').filter { it.isNotBlank() }.toMutableList()
                        vk.forEach { if (!cur.contains(it)) cur.add(it) }
                        e.putString("e.gemini.keys", cur.joinToString("\n")); any = true
                    }
                    e.remove("e.gemini.viskeys"); any = true
                }
                for (k in listOf("tr_vkind", "hard_mode", "vis_auto", "e.gemini.visual_on")) if (all.containsKey(k)) { e.remove(k); any = true }   // tr_src بتفضل موجودة (المصدر الحقيقي)
            }
            if (all.containsKey("tr_engine")) {
                if ((all["tr_engine"] as? String) == "gem" && (all[EngineRegistry.KEY] as? String).isNullOrBlank()) e.putString(EngineRegistry.KEY, LEGACY_OWNER)
                e.remove("tr_engine"); any = true
            }
            // (v1780 — قرار علي) مسارين بمفاتيح منفصلة: hy_v بقت مالك المحرك البصري الوحيد، ومفاتيح البصري اتفصلت في مساحة vkeys (نسخة أول مرة من القايمة الموحدة عشان البصري ما يقفش) · idempotent وبتشتغل كل بدء
            run {
                val ve = all["visual_engine_id"] as? String
                if (!ve.isNullOrBlank() && (all["hy_v"] as? String).isNullOrBlank()) { e.putString("hy_v", ve); any = true }
                val ha = all["hy_a"] as? String
                if (!ha.isNullOrBlank() && (all[EngineRegistry.KEY] as? String).isNullOrBlank()) { e.putString(EngineRegistry.KEY, ha); any = true }   // (v1784 — تدقيق 6) محرك الصوت المهجّن القديم ميتمسحش من غير ما يتحفظ
                for (k in listOf("visual_engine_id", "tr_audio_engine_id", "hy_a")) if (all.containsKey(k)) { e.remove(k); any = true }
                if (!all.containsKey("e.gemini.vkeys")) {
                    val merged = listOf("keys", "extra", "backup").flatMap { CfgCodec.str(all["e.gemini.$it"], "").lines() }.map { it.trim() }.filter { it.length > 10 }.distinct()
                    if (merged.isNotEmpty()) { e.putString("e.gemini.vkeys", merged.joinToString("\n")); any = true }
                }
            }
            if (any) e.apply()
        }
    }
}
