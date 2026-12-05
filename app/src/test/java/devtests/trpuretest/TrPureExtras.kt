package devtests.trpuretest

import com.tttt.subtitler.TrPure

/**
 * (v1729 - المرحلة 1، دمج J مع C) إضافات فوق جدول كلود: البدء التلقائي، شرط الاستئناف، توحيد القسم الصوتي مع المصدر،
 * ومصفوفة الخطوات الناقصة لكل نقطة دخول. (v1734 — المرحلة 3) أبواب البصري كلها بقت بتعدّي على Player.startTranslation فبقى عندها حارس التلفزيون والمفتاح والإعدادات الطازة؛ الباقي ناقص مثبّت (بريست «من الأول» والخلفية) لمرحلة 4.
 */
object TrPureExtras {
    private var fails = 0; private var passes = 0
    private fun check(n: String, ok: Boolean, d: String = "") { if (ok) passes++ else { fails++; println("FAIL $n $d") } }
    private val B = listOf(false, true)

    enum class Prereq { GATE, TV_GUARD, KEY, MODEL, OFFLINE, CONF, SESSION, TX, SOURCE, ASKED }
    private val ANY = setOf(Prereq.GATE, Prereq.TV_GUARD, Prereq.KEY, Prereq.CONF)
    private val AUDIO = ANY + setOf(Prereq.MODEL, Prereq.OFFLINE, Prereq.SESSION, Prereq.TX)
    private val FULL = Prereq.values().toSet()
    private val CURRENT: Map<String, Set<Prereq>> = linkedMapOf(
        "beginTranslate-audio" to FULL,
        "beginTranslate-visual" to setOf(Prereq.GATE, Prereq.TV_GUARD, Prereq.KEY, Prereq.CONF, Prereq.SESSION, Prereq.SOURCE),
        "hardSubStart-vision" to setOf(Prereq.GATE, Prereq.TV_GUARD, Prereq.KEY, Prereq.CONF),   // (v1734) عن طريق sfHard ← applyPreset ← runVisualOnly ← startTranslation
        "visualStart" to setOf(Prereq.GATE, Prereq.TV_GUARD, Prereq.KEY, Prereq.CONF, Prereq.SOURCE),
        "runVisualOnly" to setOf(Prereq.GATE, Prereq.TV_GUARD, Prereq.KEY, Prereq.CONF),
        "applyPreset-fresh" to setOf(Prereq.TV_GUARD, Prereq.TX),   // (v1734) حارس التلفزيون + علم التفريغ قبل «من الأول»
        "engineStart" to FULL,
        "translateInBackground" to setOf(Prereq.KEY),
        "autoTr-audio" to FULL,
        "autoTr-visual" to setOf(Prereq.GATE, Prereq.TV_GUARD, Prereq.KEY, Prereq.CONF))
    private fun missing(e: String): Set<Prereq> {
        val audio = e.endsWith("audio") || e == "engineStart" || e == "translateInBackground" || e == "applyPreset-fresh"
        return (if (audio) AUDIO else ANY) - (CURRENT[e] ?: emptySet())
    }

    fun run(): Int {
        fails = 0; passes = 0
        // autoStart: الجدول الكامل + كسل visualAuto
        for (a in B) for (ns in B) for (ask in B) for (pa in B) for (pv in B) for (va in B) {
            var called = false
            val got = TrPure.autoStart(a, ns, ask, pa, pv) { called = true; va }
            val ok = a && !ns && !ask
            val exp = if (ok && pa) TrPure.Auto.AUDIO else if (ok && pv && va) TrPure.Auto.VISUAL else TrPure.Auto.NONE
            check("autoStart a=$a ns=$ns ask=$ask pa=$pa pv=$pv va=$va", got == exp, "got=$got")
            check("autoStart كسولة a=$a ns=$ns ask=$ask pa=$pa pv=$pv", !(called && (!ok || pa || !pv)))
        }
        for (src in listOf("audio", "visual", "hardsub")) { val p = TrPure.startPlanOf(src)
            check("autoStart[$src] صوتي ⇔ AUDIO", (TrPure.autoStart(true, false, false, p.audio, p.visual) { true } == TrPure.Auto.AUDIO) == p.audio)
            check("autoStart[$src] مش الاتنين", !(p.audio && p.visual)) }
        // armChanged
        check("armChanged: مفيش تطبيق سابق", !TrPure.armChanged("", "x"))
        check("armChanged: نفس الخطة", !TrPure.armChanged("a", "a"))
        check("armChanged: اختلفت", TrPure.armChanged("a", "b"))
        check("armChanged: اتفرغت", TrPure.armChanged("a", ""))
        // توحيد القسم الصوتي
        for (sec in listOf("audio", "visual")) for (src in listOf("audio", "visual", "hardsub", "junk", ""))
            check("audioSectionResetsSource $sec/$src", TrPure.audioSectionResetsSource(sec, src) == (sec == "audio" && (src == "visual" || src == "hardsub")))
        // txSync مطابق لحرفية Player.syncTxFlag القديمة
        for (w in B) for (h in B) for (sk in B) { val old = if (w != h && !(!w && sk)) w else h; check("txSync≡قديم $w $h $sk", TrPure.txSync(w, h, sk) == old) }
        // مصفوفة الخطوات الناقصة: بعد المرحلة 3 أبواب البصري كلها كاملة، والباقي ناقص مثبّت (XFAIL لمرحلة 4: بريست «من الأول» والخلفية F22/F23)
        val pinned = mapOf("beginTranslate-audio" to 0, "beginTranslate-visual" to 0, "hardSubStart-vision" to 0, "visualStart" to 0,
            "runVisualOnly" to 0, "applyPreset-fresh" to 6, "engineStart" to 0, "translateInBackground" to 7, "autoTr-audio" to 0, "autoTr-visual" to 0)
        for ((e, n) in pinned) check("مصفوفة $e: ناقص $n خطوة (مثبّت)", missing(e).size == n, "got=${missing(e)}")
        check("F01/F02/F21 اتصلّحوا: كل أبواب البصري عندها حارس التلفزيون", listOf("hardSubStart-vision", "visualStart", "runVisualOnly", "autoTr-visual").all { Prereq.TV_GUARD !in missing(it) })
        check("XFAIL F22: بريست «من الأول» لسه ناقص مفتاح/موديل/أوفلاين/جلسة/إعداد/بوابة", missing("applyPreset-fresh") == setOf(Prereq.GATE, Prereq.KEY, Prereq.CONF, Prereq.MODEL, Prereq.OFFLINE, Prereq.SESSION))
        // (v1736 - 4ب) قاعدة المزامنة: مسموح / ممنوع بسبب
        for (k in listOf("tr_src", "tr_kind", "tr_s_only", "lang", "conv_dialect", "tone_strength", "tone_style", "fastmode", "tr_bal", "tr_one", "engine_id", "model", "visual_engine_id", "tr_audio_engine_id", "fit", "e.x.model"))
            check("sync مسموح: $k", TrPure.syncDenyReason(k) == null, "got=${TrPure.syncDenyReason(k)}")
        for ((k, why) in listOf("theme" to "device", "tv_sync_off" to "prefix", "tvlink_x" to "prefix", "api_key" to "secret", "x_token" to "secret", "foo_asked" to "flag", "foo_ts" to "flag", "foo_v1711" to "flag",
            "speed:abc" to "shape", "a/b" to "shape", "" to "shape", "x".repeat(61) to "shape",
            "mig_trstate_2a" to "prefix", "mig_gem_only" to "prefix", "eng_x_spd" to "prefix", "eng_x_dia" to "prefix", "trp_saved" to "prefix", "trp_lang" to "prefix", "trp_tr_kind" to "prefix"))
            check("sync ممنوع: $k", TrPure.syncDenyReason(k) == why, "got=${TrPure.syncDenyReason(k)}")
        // (v1742 - 6ب) ترجمة قديمة: كل الأنواع × كل المطلوب
        val kinds = listOf("audio", "visual", "soft", "file")
        for (w in kinds) for (e1 in kinds + "") for (e2 in kinds + "") for (done in listOf(false, true)) {
            val ex = setOf(e1, e2).filter { it.isNotEmpty() }.toSet()
            val exp = when { ex.isEmpty() -> TrPure.OLD_NONE; (ex - w).isNotEmpty() -> TrPure.OLD_ASK; done -> TrPure.OLD_SHEET100; else -> TrPure.OLD_CONTINUE }
            check("oldRunPolicy $ex/$w/$done", TrPure.oldRunPolicy(ex, w, done) == exp)
        }
        check("oldRunPolicy: نفس النوع ناقص يكمّل", TrPure.oldRunPolicy(setOf("audio"), "audio", false) == TrPure.OLD_CONTINUE)
        check("oldRunPolicy: صوتي موجود وسوفت صب مطلوب = سؤال", TrPure.oldRunPolicy(setOf("audio"), "soft", false) == TrPure.OLD_ASK)
        check("المسح بنسخة: المحرك بس", kinds.all { TrPure.replaceSavesCopy(it) == (it != "visual") && TrPure.replaceClears(it) == (it != "visual") })
        check("canKeepHidden: صوتي موجود وبصري مطلوب", TrPure.canKeepHidden(setOf("audio"), "visual"))
        check("canKeepHidden: صوتي موجود وصوتي/سوفت مطلوب = لأ", !TrPure.canKeepHidden(setOf("audio"), "soft") && !TrPure.canKeepHidden(setOf("file"), "audio"))
        check("canKeepHidden: بصري موجود والمطلوب صوتي", TrPure.canKeepHidden(setOf("visual"), "audio"))
        for (imp in B) for (sh in B) for (es in B) for (vr in B) {
            val k = TrPure.shownKinds(imp, sh, es, vr)
            check("shownKinds $imp $sh $es $vr", (("visual" in k) == vr) && (k.size == (if (es) 1 else 0) + (if (vr) 1 else 0)) && (!es || (if (imp) "file" in k else if (sh) "soft" in k else "audio" in k)))
        }
        for (pol in 0..2) for (hs in B) for (ch in B) {
            val exp = if (!hs || ch) TrPure.SOFT_NONE else if (pol == 1) TrPure.SOFT_AUTO else if (pol == 2) TrPure.SOFT_IGNORE else TrPure.SOFT_ASK
            check("softAct $pol $hs $ch", TrPure.softAct(pol, hs, ch) == exp)
        }
        check("sync ممنوع: sf_policy", TrPure.syncDenyReason("sf_policy") == "device")
        check("restoreSkips", TrPure.restoreSkips(true) && !TrPure.restoreSkips(false))
        println("TrPureExtras: PASS=$passes FAIL=$fails")
        return fails
    }
}
