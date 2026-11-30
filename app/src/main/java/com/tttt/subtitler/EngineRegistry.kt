package com.tttt.subtitler

/**
 * (v1491) ريجستري المحركات: المشغّل بيسأله بس. يحل محل EngineBlocks.
 * المحرك المختار في الإعدادات (engine_id) والافتراضي أول محرك مركّب (جيميناي). التوسعة = إضافة EnginePlug في ALL. ما اتجرّبش على جهاز.
 */
object EngineRegistry {
    const val KEY = "engine_id"

    /** كل المحركات المركّبة */
    val ALL: List<EnginePlug> = listOf(GemPlug)

    fun byId(id: String): EnginePlug? = ALL.firstOrNull { it.id == id }

    /** المحرك الحالي: من engine_id، ولو فاضي أو غير معروف أول محرك مركّب */
    fun current(): EnginePlug = byId(Cfg.str(KEY, "")) ?: ALL[0]

    /** اختيار محرك: بيكتب engine_id لو المحرك مركّب، ويرجّع الاختيار الفعلي */
    fun select(id: String): EnginePlug {
        val p = byId(id) ?: return current()
        Cfg.put(KEY, p.id)
        return p
    }

    /** خطة ترجمة بالمحرك الحالي */
    fun translatePlan(dia: String): TrWizard.Plan = TrWizard.Plan("online", TrWizard.CURRENT, "", "", current().id, dia = dia)

    /** خطة «تفريغ بس» بالمحرك الحالي */
    fun transcribePlan(): TrWizard.Plan = TrWizard.Plan("online", "transcript", "", "", current().id, only = true)

    /** تطبيق بريست سرعة بالاسم (أسماء الأكشن القديمة tr_gem_* alias دايم هنا) — false لو الاسم مش بريست عند أي محرك مركّب */
    fun applySpeedPreset(action: String): Boolean {
        val p = ALL.firstNotNullOfOrNull { e -> e.speedPresets.firstOrNull { it.action == action } } ?: return false
        for ((k, v) in p.values) Cfg.put(k, v)
        return true
    }
}
