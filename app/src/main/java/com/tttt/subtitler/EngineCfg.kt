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
            // (v1518) هجرة دلالية: مفاتيح الوضع البصري/الهاردسب القديمة ← e.gemini.visual_on / e.gemini.hardsub (الهاردسب بيتغلب) — idempotent وبتشتغل كل بدء
            run {
                val src = all["tr_src"] as? String
                val hard = (all["tr_vkind"] as? String) == "hard" || CfgCodec.str(all["hard_mode"], "0") == "1"
                if (hard && !all.containsKey("e.gemini.hardsub")) { e.putString("e.gemini.hardsub", "1"); any = true }
                if (!all.containsKey("e.gemini.visual_on")) {
                    val va = all["vis_auto"]
                    if (!hard && (src == "visual" || src == "hybrid")) { e.putString("e.gemini.visual_on", "1"); any = true }   // الهاردسب لوحده مابيفتحش البصري العادي — ممنوع الاتنين مع بعض
                    else if (va != null && !hard) { e.putString("e.gemini.visual_on", CfgCodec.str(va, "1")); any = true }
                }
                if (CfgCodec.str(all["e.gemini.hardsub"], "0") == "1" && CfgCodec.str(all["e.gemini.visual_on"], "0") == "1") { e.putString("e.gemini.visual_on", "0"); any = true }   // حارس: الهاردسب بيتغلب دايمًا
                for (k in listOf("tr_src", "tr_vkind", "hard_mode", "vis_auto")) if (all.containsKey(k)) { e.remove(k); any = true }
            }
            if (all.containsKey("tr_engine")) {
                if ((all["tr_engine"] as? String) == "gem" && (all[EngineRegistry.KEY] as? String).isNullOrBlank()) e.putString(EngineRegistry.KEY, LEGACY_OWNER)
                e.remove("tr_engine"); any = true
            }
            if (any) e.apply()
        }
    }
}
