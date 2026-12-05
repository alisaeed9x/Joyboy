package com.tttt.subtitler

/**
 * (v1728 — المرحلة 1: اختبارات التوصيف) المنطق النقي لقرارات الترجمة — من غير Android ولا Cfg ولا UI.
 * كل دالة هنا مستخرجة حرفيًا من مكانها القديم (المرجع في تعليق كل دالة) وبنفس السلوك بالظبط، بما فيه الأخطاء المعروفة.
 * الأماكن القديمة بقت تنادي هنا (مفيش نسخة تانية من القرار). الجدول الكامل للحالات: app/src/test/java/devtests/trpuretest/TrPureTable.kt
 */
object TrPure {
    const val AUDIO = "audio"; const val VISUAL = "visual"; const val HARDSUB = "hardsub"

    /** SourceMode.get(): (v1730 — 2a) hardsub القديم بيتطبّع بصري (اتشال من الكتابة؛ هجرة المحرك بتحوّله لبصري + نطاق هاردسب بس) · أي قيمة تانية غير بصري ترجع صوتي (الهجين القديم بيرجع صوتي) */
    fun normSrc(raw: String): String = if (raw == VISUAL || raw == HARDSUB) VISUAL else AUDIO

    /** Player.trSection(): القسم الظاهر مشتق من المصدر بس */
    fun sectionOf(src: String): String = if (src == VISUAL || src == HARDSUB) "visual" else "audio"

    /** SourceMode.startPlan(): مين يشتغل (صوتي/بصري/هاردسب بس) */
    data class Plan(val audio: Boolean, val visual: Boolean, val hardsubOnly: Boolean = false)
    fun startPlanOf(src: String): Plan = when (src) {
        VISUAL -> Plan(false, true)
        HARDSUB -> Plan(false, true, true)
        else -> Plan(true, false)
    }

    /** SourceMode.label(): ليبل المصدر. scope = EngineRegistry.visionScope() (1 هاردسب · 2 الاتنين · غيره عادي · -1 خطأ) */
    fun labelOf(src: String, scope: Int): String = when (src) {
        VISUAL -> when (scope) { 1 -> "🔥 هاردسب بس"; 2 -> "👁+🔥 بصري وهاردسب"; else -> "👁 بصري بس" }
        HARDSUB -> "🔥 هاردسب بس"
        else -> "🎙 صوتي بس"
    }

    /** TrProfile.kind(): المفتاح المحفوظ لو موجود، وإلا من الخطة المحفوظة (only=true ← تفريغ) */
    fun kindOf(cfgKind: String, savedPlanOnly: Boolean?): String =
        cfgKind.ifBlank { if (savedPlanOnly == true) "transcribe" else "translate" }

    /** Player.trIsTx() */
    fun isTx(kind: String): Boolean = kind == "transcribe"

    /** EngineRegistry.startBlockReason(): «key» · «model» · null. modelMissing كسولة زي الأصل (ما بتتفحصش لو المفتاح ناقص) */
    fun blockReason(needsKey: Boolean, keyCount: Int, modelMissing: () -> Boolean): String? =
        if (needsKey && keyCount == 0) "key" else if (modelMissing()) "model" else null

    /** Player.tvEngineGuard(): هل لازم نبدّل المحرك لمحرك التلفزيون */
    fun tvGuardSwitches(isTv: Boolean, remote: Boolean, engineTvOk: Boolean): Boolean = isTv && !remote && !engineTvOk

    /** (v1739 — بطلب علي) المحرك متاح على التلفزيون/الريموت لو أونلاين (مفيش تنزيل موديل على الجهاز): جيميناي وجروك أيوه، المحركات اللي بتنزّل موديل لأ */
    fun tvAllowed(onDevice: Boolean): Boolean = !onDevice

    /** (v1740) تلفزيون + المصدر بصري + المحرك مابيقراش صور (جروك مثلًا) = لازم يتحوّل لمحرك بيقرا صور قبل البدء */
    fun tvVisionSwitch(isTv: Boolean, remote: Boolean, visualPlan: Boolean, engineImageIn: Boolean): Boolean = isTv && !remote && visualPlan && !engineImageIn

    /** Player.syncTxFlag(): قيمة engine.transOnly بعد المزامنة. keepSkip = «لغة الفيديو هي لغتك» (الأصل بيتعرض لوحده) */
    fun txSync(want: Boolean, had: Boolean, baseSkipped: Boolean): Boolean {
        val keepSkip = !want && baseSkipped
        return if (want != had && !keepSkip) want else had
    }

    /** Player.trSectionEnforce(): قسم بصري ومحرك مش بياخد صورة ← بدّل لأول محرك بياخد صورة، ولو مفيش ← ارجع صوتي */
    enum class Enforce { KEEP, SWITCH_ENGINE, FALLBACK_AUDIO }
    fun sectionEnforce(section: String, engineImageIn: Boolean, anyImageEngine: Boolean): Enforce =
        if (section == "visual" && !engineImageIn) (if (anyImageEngine) Enforce.SWITCH_ENGINE else Enforce.FALLBACK_AUDIO) else Enforce.KEEP

    /** نتيجة نقطة البدء الموحدة (beginTranslate) بالترتيب الحرفي للكود */
    enum class Step { REMOTE, ASK_OFFLINE, ASK_OFFBOARD_TRANSLATOR, RUN_VISUAL, NEED_KEY, NEED_MODEL, RUN_AUDIO }
    data class StartIn(
        val src: String, val auto: Boolean, val remote: Boolean, val tv: Boolean, val engineTvOk: Boolean,
        val online: Boolean, val engineOnDevice: Boolean, val engineTranscribeOnlyCaps: Boolean, val uiModeIsTx: Boolean,
        val resumeNow: Boolean, val offboardJustPicked: Boolean,
        val needsKey: Boolean, val keyCount: Int, val modelMissing: Boolean)
    data class StartOut(val tvSwitched: Boolean, val step: Step)

    /** Player.beginTranslate(): بوابة التعارض (startGateAsk) خارج النقي — بتعتمد على جلسات شغّالة */
    fun startDecision(i: StartIn): StartOut {
        if (i.remote) return StartOut(false, Step.REMOTE)
        val sw = tvGuardSwitches(i.tv, i.remote, i.engineTvOk)
        val audio = startPlanOf(i.src).audio
        if (!i.auto && audio && !i.online && !i.engineOnDevice) return StartOut(sw, Step.ASK_OFFLINE)
        if (!i.auto && !i.resumeNow && audio && !i.offboardJustPicked && i.engineOnDevice && i.engineTranscribeOnlyCaps && !i.uiModeIsTx)
            return StartOut(sw, Step.ASK_OFFBOARD_TRANSLATOR)
        if (!audio) return StartOut(sw, Step.RUN_VISUAL)
        if (!i.auto) {
            when (blockReason(i.needsKey, i.keyCount) { i.modelMissing }) {
                "key" -> return StartOut(sw, Step.NEED_KEY)
                "model" -> return StartOut(sw, Step.NEED_MODEL)
            }
        }
        return StartOut(sw, Step.RUN_AUDIO)
    }

    /** (v1741 — المرحلة 6أ) إعادة البدء («من الأول» / من باتش / باتش لوحده) بتمسح بس لما الباب يوصل لتنفيذ فعلي (بصري أو صوتي). أي خطوة قبلها (ريموت · سؤال أوفلاين · سؤال مترجم · مفتاح ناقص · موديل ناقص) ما تمسحش — والريموت بيبعت الطلب للتلفزيون والتلفزيون هو اللي يفحص ويمسح */
    fun mayClearBeforeStart(step: Step): Boolean = step == Step.RUN_VISUAL || step == Step.RUN_AUDIO

    /** (v1733 — 2d) النوع المكتوب: أي قيمة غير «transcribe» = ترجمة */
    fun normKind(raw: String): String = if (raw == "transcribe") "transcribe" else "translate"

    /** (v1733 — 2d) النوع اللي بيتكتب مع بدء صريح: «ترجم بـX» = ترجمة · «تفريغ بس» = تفريغ. بيتكتب الأول، فالخطوات اللي بعده (runPlanCore ثم syncTxFlag) بتشوفه */
    fun kindForExplicitStart(transcribe: Boolean): String = if (transcribe) "transcribe" else "translate"

    /** (v1733 — 2d) علم التفريغ في المحرك بعد بدء صريح: النوع اتكتب الأول ← خطة الترجمة (only) ← txSync. كان «ترجم بـX» مع نوع محفوظ تفريغ بتفرّغ (D-TX) */
    fun transOnlyAfterExplicitStart(transcribe: Boolean, planOnly: Boolean, baseSkipped: Boolean): Boolean =
        txSync(isTx(kindForExplicitStart(transcribe)), planOnly, baseSkipped)

    /** (v1733 — 2e) اللهجة المكتوبة: فاضي أو «فصحى» = فصحى (conv_dialect فاضي) وغيره = اسم اللهجة */
    fun normDialect(d: String): String = if (d.isBlank() || isMsaChoice(d)) "" else d

    /** (v1729 — من نسخة J) Player.trSectionEnforce(): قسم صوتي ومصدر محفوظ بصري/هاردسب ← المصدر يترجّع صوتي */
    fun audioSectionResetsSource(section: String, src: String): Boolean = section == "audio" && (src == VISUAL || src == HARDSUB)

    /** (v1730 — 2a) تبديل القسم: المصدر الجديد المطلوب لقسم معيّن، أو null لو المصدر الحالي مناسب ومفيش كتابة. كان منسوخ ٤ مرات في Player (تاب الشيت/الأفقي/صف الافتراضيات/visualStart) */
    fun srcForSection(section: String, src: String): String? {
        val s = normSrc(src)
        return if (section == "visual") (if (s == AUDIO) VISUAL else null) else (if (s != AUDIO) AUDIO else null)
    }

    /** (v1731 — 2b) القسم البصري بيفتح والمحرك الحالي صوتي بس ← يتفتكر عشان يرجع. كان منسوخ في تاب الشيت الطولي والأفقي */
    fun shouldRememberAudio(curId: String, audioIds: Collection<String>, visualIds: Collection<String>): Boolean = curId in audioIds && curId !in visualIds

    /** (v1731 — 2b) رجوع القسم لصوتي: المحرك الصوتي المحفوظ لو موجود وصوتي ومختلف عن الحالي، وإلا null */
    fun audioEngineToRestore(saved: String, curId: String, audioIds: Collection<String>): String? = if (saved.isNotEmpty() && saved in audioIds && curId != saved) saved else null

    /** (v1731 — 2b) هل اختيار المحرك بيمسح ذاكرة المحرك الصوتي: اختيار صريح (مستخدم/ريموت/افتراضيات) لمحرك صوتي. تبديل القسم/الحارس/الاستعادة ما بيمسحوش */
    fun clearsAudioMemory(explicit: Boolean, engineIsAudio: Boolean): Boolean = explicit && engineIsAudio

    /** (v1732 — 2c) ترميز السرعة: 0 سريع · 1 متوازن · 2 دقيق ← (fastmode, tr_bal). كان منسوخ ٤ مرات (شيت طولي/أفقي/ريموت/افتراضيات) */
    fun speedFlags(st: Int): Pair<String, String> = when (st) { 0 -> "1" to "0"; 1 -> "0" to "1"; else -> "0" to "0" }

    /** (v1732 — 2c) عكس speedFlags (سريع الأول ثم متوازن) */
    fun speedStOf(fast: Boolean, bal: Boolean): Int = if (fast) 0 else if (bal) 1 else 2

    /** (v1732 — 2c) اختيار اللهجة «فصحى» = MSA وغيره = لهجة */
    fun isMsaChoice(dl: String): Boolean = dl == "فصحى"

    /** (v1729 — من نسخة J) البدء التلقائي عند فتح الفيديو: الشرط كان مكرر في موضعين في Player. visualAuto كسولة: بتتقيّم بس لو الصوتي مش المطلوب */
    enum class Auto { NONE, AUDIO, VISUAL }
    fun autoStart(autoTr: Boolean, noSub: Boolean, askSaved: Boolean, planAudio: Boolean, planVisual: Boolean, visualAuto: () -> Boolean): Auto = when {
        autoTr && !noSub && !askSaved && planAudio -> Auto.AUDIO
        autoTr && !noSub && !askSaved && planVisual && visualAuto() -> Auto.VISUAL
        else -> Auto.NONE
    }

    /** (v1729 — من نسخة J) استئناف: الخطة المحفوظة اختلفت عن المطبّقة ووفيه تطبيق سابق */
    fun armChanged(appliedSig: String, sigNow: String): Boolean = appliedSig.isNotEmpty() && sigNow != appliedSig

    // ===== (v1736 — المرحلة 4ب) قاعدة مزامنة موبايل↔تلفزيون: قرار واحد، لكل عيلة مفاتيح قاعدة موثّقة =====
    // مسموح (بيتزامن): إعدادات الترجمة الحيّة (tr_src, tr_kind, lang, conv_dialect, tone_*, fastmode, tr_bal, engine_id, model...) وإعدادات المحركات e.<id>.*
    // ممنوع: مظهر/حالة واجهة/عدّادات الجهاز (denyExact) · tv_* وما شابه (denyPrefix) · مفاتيح حساسة (denyContains) · علامات «اتسأل/اتعمل» · مفاتيح كل فيديو (: أو /)
    // (جديد) ممنوع كمان: mig_* (علامات الترحيل: مرحّل على جهاز ما يعنيش مرحّل على التاني) · eng_<id>_* (ذاكرة المحرك الخاصة بكل جهاز) · trp_* (بروفايل الجهاز المحفوظ)
    private val denyExact = setOf(
        "theme", "ui_mode", "big_text", "anim_tabs", "badge_alpha", "warm", "haptics", "reduce_motion",   // مظهر (v1409) تقليل الحركة خاص بكل جهاز
        "seen_ver", "tip_day", "daily_tip", "exit_seen_ts", "lib_last", "remote_mode", "eq_asked",             // حالة واجهة خاصة بالجهاز
        "quota", "stats", "cfgv", "vol_boost", "bg_autostart", "papi_at",                                      // عدّادات/صوت/خدمة خاصة بالجهاز
        "yt_acc_sync", "yt_dock", "yt_mini_auto", "yt_np_auth", "yt_pin", "yt_client_ver", "yt_prewarm",       // يوتيوب: حساب/واجهة
        "tr_quota", "tv_mode", "keymodes_ui", "sf_policy")   // (v1742) sf_policy: سلوك السوفت صب قرار كل جهاز (مسارات الفيديو والملفات مختلفة)
    private val denyPrefix = listOf(
        "mig_", "eng_", "trp_", "tv_", "tvlink_", "cust_", "skin", "lock_", "lyr_", "mus_", "music_", "ytp_", "perm_", "pip_", "exit_", "seen_", "tip_")
    private val denyContains = listOf("key", "token", "cookie", "pass", "secret", "hash", "salt", "auth", "session")
    private val flagRe = Regex(".*_v\\d+$")
    /** سبب منع مزامنة المفتاح، أو null لو بيتزامن */
    fun syncDenyReason(k: String): String? {
        if (k.isBlank() || k.length > 60 || k.contains(':') || k.contains('/')) return "shape"   // مفاتيح لكل فيديو (speed:ID…) مش بتتزامن
        if (k in denyExact) return "device"
        if (denyPrefix.any { k.startsWith(it) }) return "prefix"
        if (k.endsWith("_asked") || k.endsWith("_ts") || flagRe.matches(k)) return "flag"          // علامات «اتسأل/اتعمل مرة»
        val lk = k.lowercase()
        return if (denyContains.any { lk.contains(it) }) "secret" else null
    }

    // ===== (v1742 — المرحلة 6ب) «فيه ترجمة قديمة»: قرار واحد عند الباب =====
    // أنواع الترجمة المعروضة للفيديو: audio · visual · soft (سوفت صب اتترجم) · file (مستوردة من ملف). مخزّنة في المحرك: audio/soft/file. البصري مخزّن لوحده.
    const val OLD_NONE = 0
    const val OLD_CONTINUE = 1
    const val OLD_SHEET100 = 2
    const val OLD_ASK = 3
    /** الموجود على الفيديو × المطلوب: مفيش ← NONE · نوع تاني موجود ← ASK (سؤال واحد) · نفس النوع كامل ← شيت 100% · نفس النوع ناقص ← يكمّل من غير سؤال */
    fun oldRunPolicy(existing: Set<String>, wanted: String, wantedDone: Boolean): Int = when {
        existing.isEmpty() -> OLD_NONE
        (existing - wanted).isNotEmpty() -> OLD_ASK
        wantedDone -> OLD_SHEET100
        else -> OLD_CONTINUE
    }
    fun engineHeld(kind: String): Boolean = kind == "audio" || kind == "soft" || kind == "file"
    /** «اعرض الجديدة وسيب القديمة مخفية» ممكن بس لو مفيش قديم مخزّن في المحرك والمطلوب كمان في المحرك (نفس المخزن = الجديد هيتلخبط مع القديم) */
    fun canKeepHidden(others: Set<String>, wanted: String): Boolean = !(engineHeld(wanted) && others.any { engineHeld(it) })
    /** المسح ممنوع من غير نسخة: كل نوع مخزّن في المحرك لازم يتحفظ في 🗂 قبل المسح؛ البصري ما بيتمسحش (بيتخبّى) لأن ملوش نسخة */
    fun replaceSavesCopy(kind: String): Boolean = engineHeld(kind)
    fun replaceClears(kind: String): Boolean = engineHeld(kind)
    /** المعروض دلوقتي: مستورد من ملف ← file · سوفت صب مترجم ← soft · جمل صوتية ← audio، وبصري لو فيه نتايج. ملاحظة: سوفت صب معروض من غير جمل في المحرك مش «ترجمة» (مفيش حاجة تتفقد) */
    fun shownKinds(imported: Boolean, softShown: Boolean, engineSubs: Boolean, visualResults: Boolean): Set<String> {
        val s = LinkedHashSet<String>()
        if (engineSubs) s.add(if (imported) "file" else if (softShown) "soft" else "audio")
        if (visualResults) s.add("visual")
        return s
    }
    // سلوك السوفت صب (إعداد واحد sf_policy: 0 اسأل · 1 ترجمه تلقائي · 2 تجاهله). السؤال بيتسأل مرة للفيديو؛ اختيارك قبل كده (ترجمة موجودة أو اتسأل) = مفيش سؤال
    const val SOFT_NONE = 0
    const val SOFT_ASK = 1
    const val SOFT_AUTO = 2
    const val SOFT_IGNORE = 3
    fun softAct(policy: Int, hasSoft: Boolean, alreadyChosen: Boolean): Int = when {
        !hasSoft || alreadyChosen -> SOFT_NONE
        policy == 1 -> SOFT_AUTO
        policy == 2 -> SOFT_IGNORE
        else -> SOFT_ASK
    }

    // ===== (v1736 — المرحلة 4ج) البروفايل المحفوظ: الاستعادة ما تتخطّاش اختيار المستخدم الأحدث =====
    /** مفتاح اتغيّر بقرار صريح في الجلسة دي (ولسه ما اتحفظش في البروفايل) ← الاستعادة تسيبه */
    fun restoreSkips(touchedThisSession: Boolean): Boolean = touchedThisSession
}
