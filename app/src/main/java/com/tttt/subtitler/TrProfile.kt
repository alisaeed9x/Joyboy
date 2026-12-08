package com.tttt.subtitler

/**
 * (v1098) T3 — متكيّف على v1095: tr_kind/tr_engine مفاتيح تفضيل (لو فاضية بتتحسب من الخطة المحفوظة في TrWizard)،
 * والمحفوظ بيشمل كمان tr_bal/fastmode/dual_listen لأن وضع الترجمة في 1095 هو اللي بيحدّد موضع السلايدر (السرعة).
 *
 * (v1076) سلايدر «النوع» التلاتي + اللهجة والشدة + حفظ الإعدادات للفيديوهات الجاية.
 *
 * المواضع (شمال ← يمين): تفريغ بس · ترجمة فصحى · ترجمة بلهجة.
 * مفيش مفتاح جديد للنوع — بيتحسب من المفاتيح القديمة:
 *   tr_kind = transcribe            ← تفريغ
 *   tr_kind = translate + لهجة فاضية ← فصحى
 *   tr_kind = translate + لهجة       ← لهجة
 * اللهجة بتتكتب في lang و conv_dialect زي ما TrWizard.apply بيعمل (الفصحى = "").
 * آخر لهجة اخترتها بتتحفظ في tr_dia_last عشان ترجع لها لو بدّلت لفصحى وبعدين لهجة.
 *
 * زرار «حفظ»: بيصوّر الإعدادات دي في مفاتيح trp_* ، ومع كل فيديو جديد بترجع تتطبّق (restore).
 * قبل أول حفظ مفيش أي تغيير في السلوك القديم.
 */
object TrProfile {
    const val TX = 0
    const val MSA = 1
    const val DIA = 2
    /** (v1358) وضع الدبلجة اتشال خالص (بطلب علي) — الأوضاع الباقية: تفريغ · فصحى · لهجة */
    const val DEF_DIALECT = "مصري"
    val degrees = listOf("خفيفة", "متوسطة", "شديدة")

    private const val SAVED = "trp_saved"
    /** الإعدادات اللي بتتحفظ مع بعض */
    private val keys = listOf("tr_kind", "engine_id", "lang", "conv_dialect", "tone_strength", "tr_dia_last", "tr_bal", "tr_one", "fastmode", "dual_listen", "tr_src", "hy_v")   // (v1098) الثلاثة الأخيرة = أوضاع 1095 · (v1721 — بند ١٩) tr_src/tr_section: المصدر (صوتي/بصري) بيتحفظ ويترجع مع البروفايل · (v1780 — قرار علي) hy_v: البروفايل بيحفظ محرك المسار البصري

    /** نقي (متختبر): النوع من القيم الخام */
    fun modeOf(kind: String, convDialect: String, lang: String): Int {
        if (kind == "transcribe") return TX
        val d = convDialect.ifBlank { lang }.trim()
        return if (d.isEmpty() || d == "فصحى") MSA else DIA
    }

    /** (v1098) النوع/المحرك: المفتاح لو اتحدد، وإلا من آخر نظام اشتغل (الخطة المحفوظة) — وإلا ترجمة المحرك */
    fun kind(): String = TrState.kind()   // (v1733 — 2d) المالك TrState
    fun engine(): String = EngineRegistry.current().id

    /** (v1358) موضع السلايدر في الواجهة = الوضع نفسه بعد حذف الدبلجة */
    fun uiMode(): Int = try { mode() } catch (_: Throwable) { MSA }   // (v1358) الدبلجة اتشالت

    fun mode(): Int = try { modeOf(kind(), Cfg.str("conv_dialect", ""), Cfg.str("lang", "فصحى")) } catch (_: Throwable) { MSA }

    /** (v1100) T2b: هل المستخدم اختار لهجة صريحة؟ — الشدة وقتها لازم تشتغل حتى لو السلايدر سريع (toneB بتاع المحرك) */
    fun forcesTone(): Boolean = try { mode() == DIA } catch (_: Throwable) { false }

    fun dialects(): List<String> = TrWizard.dialects.filter { it != "فصحى" }

    /** اللهجة الحالية لو فيه، وإلا أوتوماتيك من لغة الكيبورد/النظام */
    fun dialect(): String {
        val d = Cfg.str("conv_dialect", "").ifBlank { Cfg.str("lang", "") }.trim()
        if (d.isNotEmpty() && d != "فصحى") return d
        return autoDialect()
    }

    /** (v1341) اللهجة أوتوماتيك على حسب لغة الكيبورد/النظام (بطلب علي 11/26): عربي مصري ← «مصري»، أي لغة تانية ← فصحى (من غير تحويل لهجة). السلايدر اليدوي اتشال */
    fun autoDialect(): String {
        val tags = ArrayList<String>(4)
        try { val l = java.util.Locale.getDefault(); tags += l.language + "_" + l.country } catch (_: Throwable) {}
        try {
            val c = TrWizard.appCtx
            val imm = c?.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.currentInputMethodSubtype?.locale?.let { tags += it.replace(' ', '_') }   // صيغة ar_EG
        } catch (_: Throwable) {}
        return if (tags.any { it.startsWith("ar") && it.contains("EG", true) }) "مصري" else "فصحى"
    }

    fun degree(): String = Cfg.str("tone_strength", "متوسطة").let { if (it in degrees) it else "متوسطة" }

    /** d فاضي = فصحى */
    fun applyDialect(d: String) {
        if (d.isNotBlank()) Cfg.put("tr_dia_last", d)
        TrState.writeDialect(d)   // (v1733 — 2e) الكاتب الوحيد لـlang/conv_dialect
        TrWizard.syncSaved("conv_dialect", d)
    }

    fun setMode(m: Int) {
        // (v1733 — 2d) TrState.setKind بيكتب tr_kind وبيزامن tr_s_only (v1119: الاختيار الصريح هو مصدر الحقيقة) في مكان واحد
        when (m) {
            TX -> TrState.setKind("transcribe")
            MSA -> { TrState.setKind("translate"); applyDialect("") }
            else -> { TrState.setKind("translate"); applyDialect(dialect()) }
        }
    }

    fun setDegree(g: String) { if (g in degrees) Cfg.put("tone_strength", g) }

    /** الشدة بتأثر لما الأسلوب مش «حرفي» (الأسلوب الحرفي بيطفّي بلوك الأسلوب كله) */
    fun styleIsLiteral(): Boolean = Cfg.str("tone_style", "") == "حرفي"

    // ===== الحفظ =====
    private fun cur(k: String): String = when (k) {
        "tr_kind" -> kind()
        "engine_id" -> engine()
        "tr_bal", "tr_one", "fastmode" -> if (EngineRegistry.cfg().bool(k, false)) "1" else "0"
        "dual_listen" -> EngineRegistry.cfg().int(k, 1).toString()
        "tone_strength" -> degree()
        "lang" -> Cfg.str(k, "فصحى").ifBlank { "فصحى" }
        "tr_dia_last" -> dialect()
        else -> Cfg.str(k, "")
    }

    fun hasSaved(): Boolean = try { Cfg.bool(SAVED, false) } catch (_: Throwable) { false }

    fun save() {
        for (k in keys) Cfg.put("trp_$k", cur(k))
        Cfg.put(SAVED, "1")
        TrState.clearTouched()   // (v1736 — 4ج)
    }

    /** فيه فرق بين الإعدادات الحالية والمحفوظة؟ */
    fun dirty(): Boolean = hasSaved() && keys.any { cur(it) != Cfg.str("trp_$it", "") }


    /**
     * بيطبّق المحفوظ على الإعدادات الشغّالة (مع كل فيديو جديد). بيرجّع true لو غيّر حاجة.
     * مابيشتغلش لو مفيش حفظ، أو لو الشاشة بتتحكم في تلفزيون (الكتابة وقتها للتلفزيون مش للجهاز ده).
     */
    fun restore(): Boolean {
        if (!hasSaved() || Cfg.tvOv != null) return false
        var changed = false; var speedCh = false; var diaCh = false
        TrState.restoring = true
        try {
        for (k in keys) {
            if (TrState.isTouched(k)) continue   // (v1736 — 4ج) اختيار المستخدم الأحدث في الجلسة مايتخطّاش
            val v = Cfg.str("trp_$k", "")
            if (v.isEmpty() && k != "conv_dialect") continue
            if (cur(k) == v && (k != "conv_dialect" || Cfg.str(k, "") == v)) continue
            if (k in EngineCfg.LEGACY) EngineRegistry.cfg().put(k, v) else if (k == EngineRegistry.KEY) TrState.setEngine(v, TrState.Origin.RESTORE) else if (k == TrState.SRC_KEY) TrState.setSource(v, "استرجاع بروفايل") else if (k == "tr_kind") TrState.setKind(v) else Cfg.put(k, v); changed = true   // (v1730 — 2a) tr_src بيتكتب من TrState بس
            if (k == "fastmode" || k == "tr_bal") speedCh = true else if (k == "lang" || k == "conv_dialect") diaCh = true   // (v1732 — 2c)
        }
        } finally { TrState.restoring = false }
        if (changed) TrWizard.syncSaved("conv_dialect", Cfg.str("conv_dialect", ""))
        if (speedCh) try { TrState.rememberCurrentSpeed() } catch (_: Throwable) {}   // (v1732 — 2c) الاستعادة بتسجّل السرعة في ذاكرة المحرك (D6)
        if (diaCh) try { TrState.rememberDialect(EngineRegistry.current().id, Cfg.str("conv_dialect", "").ifBlank { "فصحى" }) } catch (_: Throwable) {}   // (v1732 — 2c) واللهجة (D7)
        return changed
    }
}
