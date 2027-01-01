package devtests.trpuretest

import com.tttt.subtitler.TrPure
import com.tttt.subtitler.TrPure.Step
import com.tttt.subtitler.TrPure.StartIn

/**
 * (v1728 — المرحلة 1) جدول التوصيف: المواصفة التنفيذية لقرارات الترجمة (DECISIONS.md → D1..D13).
 * بيشغّل المنطق النقي (TrPure) على الجدول الكامل: قسم × محرك × لهجة/نوع × حالة تشغيل × جهاز × نت × مصدر الإعداد.
 * حالة بتنتج نتيجة غلط دلوقتي = «عيب معروف» (KNOWN): الاختبار بيثبّت النتيجة الحالية وبيتأكد إنها مختلفة عن الصح —
 * أول ما مرحلة بتصلّح العيب الاختبار بيفشل ويجبرك تنقل الحالة لجدول الحالات العادية (والعيب يتشال من KNOWN).
 */
object TrPureTable {
    private var fails = 0; private var passes = 0
    private fun check(n: String, ok: Boolean, d: String = "") { if (ok) passes++ else { fails++; println("FAIL $n $d") } }

    /** عيب معروف: نتيجة حالية غلط + الصح المقصود + اسم العيب (من DECISIONS.md) */
    private class Known<T>(val name: String, val bug: String, val current: T, val intended: T, val actual: () -> T)
    private fun <T> known(k: Known<T>) {
        val a = k.actual()
        check("KNOWN ${k.name} [${k.bug}]: النتيجة الحالية لسه هي العيب المعروف", a == k.current, "actual=$a")
        check("KNOWN ${k.name}: الحالية لازم تفضل مختلفة عن الصح (لو اتصلّح انقله لجدول عادي)", k.current != k.intended)
    }

    private val SRCS = listOf("audio", "visual", "hardsub")
    private val B = listOf(false, true)

    fun run(): Int {
        fails = 0; passes = 0

        // ── D1: المصدر/القسم/الخطة ──
        for ((raw, want) in listOf("audio" to "audio", "visual" to "visual", "hardsub" to "visual", "" to "audio", "hybrid" to "audio", "both" to "audio", "AUDIO" to "audio", "Visual" to "audio"))
            check("normSrc($raw)", TrPure.normSrc(raw) == want)
        check("section: صوتي", TrPure.sectionOf("audio") == "audio")
        check("section: بصري", TrPure.sectionOf("visual") == "visual")
        check("section: هاردسب = بصري", TrPure.sectionOf("hardsub") == "visual")
        check("section: أي قيمة غريبة = صوتي", TrPure.sectionOf("xx") == "audio")
        TrPure.startPlanOf("audio").let { check("plan audio", it.audio && !it.visual && !it.hardsubOnly) }
        TrPure.startPlanOf("visual").let { check("plan visual", !it.audio && it.visual && !it.hardsubOnly) }
        TrPure.startPlanOf("hardsub").let { check("plan hardsub", !it.audio && it.visual && it.hardsubOnly) }
        for (s in SRCS + listOf("", "zz")) TrPure.startPlanOf(s).let { check("plan[$s]: مفيش صوتي وبصري مع بعض", !(it.audio && it.visual)) }
        // (v1766 — بطلب علي) الهجين «dual»: صوتي + بصري مع بعض بس هو، وقسمه «both»
        TrPure.startPlanOf("dual").let { check("plan dual: صوتي وبصري مع بعض", it.audio && it.visual && !it.hardsubOnly) }
        check("normSrc(dual) بيتحفظ", TrPure.normSrc("dual") == "dual")
        check("section: هجين", TrPure.sectionOf("dual") == "both")
        check("srcForSection(both,audio)", TrPure.srcForSection("both", "audio") == "dual")
        check("srcForSection(both,dual) مفيش كتابة", TrPure.srcForSection("both", "dual") == null)
        check("srcForSection(visual,dual)", TrPure.srcForSection("visual", "dual") == "visual")
        check("srcForSection(audio,dual)", TrPure.srcForSection("audio", "dual") == "audio")
        for (s in SRCS) check("section[$s] ⇔ plan: القسم صوتي لو الخطة صوتي بس", (TrPure.sectionOf(s) == "audio") == TrPure.startPlanOf(s).audio)
        for (sc in listOf(-1, 0, 1, 2, 3)) {
            val w = when (sc) { 1 -> "🔥 هاردسب بس"; 2 -> "👁+🔥 بصري وهاردسب"; else -> "👁 بصري بس" }
            check("label visual scope=$sc", TrPure.labelOf("visual", sc) == w)
            check("label hardsub scope=$sc ثابت", TrPure.labelOf("hardsub", sc) == "🔥 هاردسب بس")
            check("label audio scope=$sc ثابت", TrPure.labelOf("audio", sc) == "🎙 صوتي بس")
        }
        check("D1 (v1730 — 2a): مصدر hardsub القديم بيتطبّع بصري عند القراءة", TrPure.normSrc("hardsub") == "visual")
        for (sec in listOf("audio", "visual", "x", "")) for (src in SRCS + listOf("", "zz")) {
            val s = TrPure.normSrc(src)
            val exp = if (sec == "visual") (if (s == "audio") "visual" else null) else (if (s != "audio") "audio" else null)
            check("srcForSection($sec,$src)", TrPure.srcForSection(sec, src) == exp)
            val after = TrPure.srcForSection(sec, src) ?: s
            check("srcForSection($sec,$src): القسم بعد التبديل = المطلوب", TrPure.sectionOf(after) == (if (sec == "visual") "visual" else "audio"))
        }

        // ── D3 (v1780 — قرار علي): المساران المستقلان (الصوتي 🎧 / البصري 🖥) — ذاكرة المحرك الصوتي القديمة اتشالت (hy_v هو مالك البصري الوحيد) ──
        check("laneOn(audio,صوتي)", TrPure.laneOn("audio", TrPure.AUDIO) && !TrPure.laneOn("audio", TrPure.VISUAL))
        check("laneOn(visual,بصري)", TrPure.laneOn("visual", TrPure.VISUAL) && !TrPure.laneOn("visual", TrPure.AUDIO))
        check("laneOn(hardsub) = بصري", TrPure.laneOn("hardsub", TrPure.VISUAL) && !TrPure.laneOn("hardsub", TrPure.AUDIO))
        check("laneOn(dual) = الاتنين", TrPure.laneOn("dual", TrPure.AUDIO) && TrPure.laneOn("dual", TrPure.VISUAL))
        check("laneOn: مسار غريب = مقفول", !TrPure.laneOn("dual", "xx"))
        check("srcWithLane: فتح البصري على صوتي = dual", TrPure.srcWithLane("audio", TrPure.VISUAL, true) == "dual")
        check("srcWithLane: فتح الصوتي على بصري = dual", TrPure.srcWithLane("visual", TrPure.AUDIO, true) == "dual")
        check("srcWithLane: قفل الصوتي من dual = visual", TrPure.srcWithLane("dual", TrPure.AUDIO, false) == "visual")
        check("srcWithLane: قفل البصري من dual = audio", TrPure.srcWithLane("dual", TrPure.VISUAL, false) == "audio")
        check("srcWithLane: قفل المسار الوحيد مرفوض (صوتي)", TrPure.srcWithLane("audio", TrPure.AUDIO, false) == "audio")
        check("srcWithLane: قفل المسار الوحيد مرفوض (بصري)", TrPure.srcWithLane("visual", TrPure.VISUAL, false) == "visual")
        check("srcWithLane: قفل المسار الوحيد مرفوض (هاردسب)", TrPure.srcWithLane("hardsub", TrPure.VISUAL, false) == "hardsub")
        check("srcWithLane: فتح المفتوح مابيغيّرش", TrPure.srcWithLane("dual", TrPure.AUDIO, true) == "dual" && TrPure.srcWithLane("audio", TrPure.AUDIO, true) == "audio")

        // ── D6/D7 (v1732 — 2c): السرعة واللهجة ──
        check("speedFlags 0 سريع", TrPure.speedFlags(0) == ("1" to "0"))
        check("speedFlags 1 متوازن", TrPure.speedFlags(1) == ("0" to "1"))
        check("speedFlags 2 دقيق", TrPure.speedFlags(2) == ("0" to "0"))
        check("speedFlags أي قيمة تانية = دقيق", TrPure.speedFlags(7) == ("0" to "0") && TrPure.speedFlags(-1) == ("0" to "0"))
        for (st in 0..2) TrPure.speedFlags(st).let { f -> check("speedStOf(speedFlags($st)) رجوع", TrPure.speedStOf(f.first == "1", f.second == "1") == st) }
        for (f in B) for (b in B) check("speedStOf($f,$b)", TrPure.speedStOf(f, b) == (if (f) 0 else if (b) 1 else 2))
        check("isMsaChoice", TrPure.isMsaChoice("فصحى") && !TrPure.isMsaChoice("مصري") && !TrPure.isMsaChoice(""))

        // ── D8: النوع (تفريغ/ترجمة) ──
        for ((c, o, w) in listOf(Triple("", null as Boolean?, "translate"), Triple("", true, "transcribe"), Triple("", false, "translate"),
            Triple("translate", true, "translate"), Triple("transcribe", false, "transcribe"), Triple("transcribe", null, "transcribe"), Triple("translate", null, "translate")))
            check("kindOf($c,$o)", TrPure.kindOf(c, o) == w)
        check("isTx", TrPure.isTx("transcribe") && !TrPure.isTx("translate") && !TrPure.isTx(""))
        for (want in B) for (had in B) for (skip in B) {
            val exp = if (want != had && !(!want && skip)) want else had
            check("txSync want=$want had=$had skip=$skip", TrPure.txSync(want, had, skip) == exp)
        }
        check("txSync: «لغة الفيديو هي لغتك» مابيطفّيش التفريغ لو كان شغّال", TrPure.txSync(false, true, true) == true)
        check("txSync: مفيش تغيير لو متطابقين", TrPure.txSync(true, true, false) && !TrPure.txSync(false, false, false))
        // (v1733 — 2d) D-TX اتصلّح عن قصد: «ترجم بـX» بيكتب النوع ترجمة الأول، فمبقاش بيفرّغ حتى لو المحفوظ كان تفريغ
        for (skip in B) {
            check("D-TX: «ترجم بـX» = ترجمة (skip=$skip)", !TrPure.transOnlyAfterExplicitStart(false, false, skip))
            check("D-TX: «تفريغ بس» = تفريغ (skip=$skip)", TrPure.transOnlyAfterExplicitStart(true, true, skip))
            check("D-TX: «تفريغ بس» لما الخطة only=false = تفريغ برضه (skip=$skip)", TrPure.transOnlyAfterExplicitStart(true, false, skip))
        }
        check("kindForExplicitStart", TrPure.kindForExplicitStart(false) == "translate" && TrPure.kindForExplicitStart(true) == "transcribe")
        for ((raw, want) in listOf("transcribe" to "transcribe", "translate" to "translate", "" to "translate", "xx" to "translate", "Transcribe" to "translate"))
            check("normKind($raw)", TrPure.normKind(raw) == want)
        for ((raw, want) in listOf("" to "", "  " to "", "فصحى" to "", "مصري" to "مصري", "خليجي" to "خليجي"))
            check("normDialect($raw)", TrPure.normDialect(raw) == want)

        // ── D13: سبب منع البدء ──
        for (nk in B) for (kc in listOf(0, 1, 3)) for (mm in B) {
            val exp = if (nk && kc == 0) "key" else if (mm) "model" else null
            var called = false
            val got = TrPure.blockReason(nk, kc) { called = true; mm }
            check("block needsKey=$nk keys=$kc modelMissing=$mm", got == exp, "got=$got")
            check("block كسولة: فحص الموديل مابيتنادّش لو المفتاح ناقص (nk=$nk kc=$kc)", !(exp == "key" && called))
        }

        // ── D4: قاعدة التلفزيون ──
        for (tv in B) for (rem in B) for (ok in B)
            check("tvGuard tv=$tv remote=$rem tvOk=$ok", TrPure.tvGuardSwitches(tv, rem, ok) == (tv && !rem && !ok))
        for (od in B) check("tvAllowed onDevice=$od (أونلاين بس على التلفزيون)", TrPure.tvAllowed(od) == !od)
        for (tv in B) for (rem in B) for (vp in B) for (img in B) check("tvVision tv=$tv rem=$rem vis=$vp img=$img", TrPure.tvVisionSwitch(tv, rem, vp, img) == (tv && !rem && vp && !img))

        // ── قسم ↔ محرك ──
        for (sec in listOf("audio", "visual")) for (img in B) for (any in B) {
            val e = TrPure.sectionEnforce(sec, img, any)
            val exp = if (sec == "visual" && !img) (if (any) TrPure.Enforce.SWITCH_ENGINE else TrPure.Enforce.FALLBACK_AUDIO) else TrPure.Enforce.KEEP
            check("enforce sec=$sec imageIn=$img any=$any", e == exp)
        }

        // ── (v1741 — 6أ) إعادة البدء: مفيش مسح قبل الباب ──
        for (st in Step.values()) check("mayClear step=$st (التنفيذ الفعلي بس)", TrPure.mayClearBeforeStart(st) == (st == Step.RUN_AUDIO || st == Step.RUN_VISUAL))
        for (st in listOf(Step.REMOTE, Step.ASK_OFFLINE, Step.ASK_OFFBOARD_TRANSLATOR, Step.NEED_KEY, Step.NEED_MODEL)) check("ما تمسحش قبل $st", !TrPure.mayClearBeforeStart(st))

        // ── نقطة البدء الموحدة: المنتج الكامل + ثوابت ──
        var total = 0
        for (src in SRCS) for (auto in B) for (rem in B) for (tv in B) for (tvOk in B) for (online in B) for (onDev in B)
            for (txCaps in B) for (uiTx in B) for (resume in B) for (picked in B) for (nk in B) for (kc in listOf(0, 1)) for (mm in B) {
                total++
                val i = StartIn(src, auto, rem, tv, tvOk, online, onDev, txCaps, uiTx, resume, picked, nk, kc, mm)
                val o = TrPure.startDecision(i)
                val audio = TrPure.startPlanOf(src).audio
                val tag = "$src auto=$auto rem=$rem tv=$tv tvOk=$tvOk online=$online onDev=$onDev txCaps=$txCaps uiTx=$uiTx resume=$resume picked=$picked nk=$nk kc=$kc mm=$mm"
                if (rem) { if (o.step != Step.REMOTE || o.tvSwitched) check("ثابت1 ريموت: $tag", false, o.toString()); continue }
                if (o.step == Step.REMOTE) check("ثابت1 REMOTE بس مع remote: $tag", false)
                if (o.tvSwitched != (tv && !tvOk)) check("ثابت2 تبديل التلفزيون: $tag", false, o.toString())
                if (TrPure.mayClearBeforeStart(o.step) != (o.step == Step.RUN_AUDIO || o.step == Step.RUN_VISUAL)) check("ثابت6أ المسح قبل البدء بس عند التنفيذ الفعلي: $tag", false, o.toString())
                if (auto && o.step in listOf(Step.ASK_OFFLINE, Step.ASK_OFFBOARD_TRANSLATOR, Step.NEED_KEY, Step.NEED_MODEL)) check("ثابت3 التلقائي مابيسألش: $tag", false, o.toString())
                if (!audio && o.step != Step.RUN_VISUAL) check("ثابت4 البصري = RUN_VISUAL: $tag", false, o.toString())
                if (audio && o.step == Step.RUN_VISUAL) check("ثابت4b الصوتي مابيروحش للبصري: $tag", false)
                if (o.step == Step.ASK_OFFLINE && !(!auto && audio && !online && !onDev)) check("ثابت5 سؤال الأوفلاين: $tag", false)
                if (o.step == Step.ASK_OFFBOARD_TRANSLATOR && !(!auto && audio && onDev && txCaps && !uiTx && !resume && !picked)) check("ثابت6 سؤال المترجم: $tag", false)
                if (o.step == Step.RUN_AUDIO) {
                    val blocked = TrPure.blockReason(nk, kc) { mm }
                    if (!audio || (!auto && blocked != null) || (!auto && !online && !onDev)) check("ثابت7 RUN_AUDIO: $tag", false, o.toString())
                }
                if (o.step == Step.NEED_KEY && !(!auto && audio && nk && kc == 0)) check("ثابت8 NEED_KEY: $tag", false)
                if (o.step == Step.NEED_MODEL && !(!auto && audio && !(nk && kc == 0) && mm)) check("ثابت9 NEED_MODEL: $tag", false)
                passes++
            }
        check("حجم المنتج الكامل", total == 3 * 4096 * 2, "total=$total")

        // ── صفوف مسمّاة (المواصفة المقروءة) ──
        fun go(src: String = "audio", auto: Boolean = false, remote: Boolean = false, tv: Boolean = false, tvOk: Boolean = true, online: Boolean = true, onDev: Boolean = false,
               txCaps: Boolean = false, uiTx: Boolean = false, resume: Boolean = false, picked: Boolean = false, nk: Boolean = false, kc: Int = 1, mm: Boolean = false) =
            TrPure.startDecision(StartIn(src, auto, remote, tv, tvOk, online, onDev, txCaps, uiTx, resume, picked, nk, kc, mm))
        check("صف: صوتي عادي بنت ومفتاح = يشتغل", go().step == Step.RUN_AUDIO)
        check("صف: صوتي بدون نت ومحرك سحابي = سؤال أوفلاين", go(online = false).step == Step.ASK_OFFLINE)
        check("صف: صوتي بدون نت ومحرك على الجهاز = يشتغل", go(online = false, onDev = true).step == Step.RUN_AUDIO)
        check("صف: مفتاح ناقص = NEED_KEY", go(nk = true, kc = 0).step == Step.NEED_KEY)
        check("صف: موديل ناقص = NEED_MODEL", go(mm = true).step == Step.NEED_MODEL)
        check("صف: مفتاح وموديل ناقصين = المفتاح الأول", go(nk = true, kc = 0, mm = true).step == Step.NEED_KEY)
        check("صف: تلقائي + مفتاح ناقص = يشتغل (مفيش فحص)", go(auto = true, nk = true, kc = 0).step == Step.RUN_AUDIO)
        check("صف: موديل تفريغ على الجهاز + وضع ترجمة = سؤال المترجم", go(onDev = true, txCaps = true).step == Step.ASK_OFFBOARD_TRANSLATOR)
        check("صف: نفس الصف في وضع تفريغ = من غير سؤال", go(onDev = true, txCaps = true, uiTx = true).step == Step.RUN_AUDIO)
        check("صف: نفس الصف بعد إيقاف مؤقت (استئناف) = من غير سؤال", go(onDev = true, txCaps = true, resume = true).step == Step.RUN_AUDIO)
        check("صف: نفس الصف بعد اختيار المترجم = من غير سؤال", go(onDev = true, txCaps = true, picked = true).step == Step.RUN_AUDIO)
        check("صف: بصري = RUN_VISUAL حتى لو مفتاح الصوتي ناقص", go(src = "visual", nk = true, kc = 0).step == Step.RUN_VISUAL)
        check("صف: هاردسب = RUN_VISUAL", go(src = "hardsub").step == Step.RUN_VISUAL)
        check("صف: تلفزيون + محرك مش tvOk = بيتبدّل وبيكمّل", go(tv = true, tvOk = false).let { it.tvSwitched && it.step == Step.RUN_AUDIO })
        check("صف: موبايل + محرك مش tvOk = مفيش تبديل", !go(tv = false, tvOk = false).tvSwitched)
        check("صف: ريموت = remoteBegin وبيتخطى كل البوابات", go(remote = true, tv = true, tvOk = false, nk = true, kc = 0).let { it.step == Step.REMOTE && !it.tvSwitched })

        // ── قسم بصري ↔ مصدر ↔ اللهجة (D7 بـTrProfile.modeOf النقي) ──
        val modes = listOf(Triple("transcribe", "", "فصحى") to 0, Triple("translate", "", "فصحى") to 1, Triple("translate", "", "") to 1, Triple("translate", "مصري", "فصحى") to 2,
            Triple("translate", "", "خليجي") to 2, Triple("translate", "فصحى", "مصري") to 1, Triple("transcribe", "مصري", "مصري") to 0, Triple("translate", " ", " ") to 1)
        for ((t, w) in modes) check("modeOf(${t.first},${t.second},${t.third})", com.tttt.subtitler.TrProfile.modeOf(t.first, t.second, t.third) == w)

        println("TrPureTable: PASS=$passes FAIL=$fails")
        return fails
    }
}
