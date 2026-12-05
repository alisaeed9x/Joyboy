package devtests.trpuretest

import com.tttt.subtitler.TrPure

/**
 * (v1729 - المرحلة 1، دمج J مع C) إضافات فوق جدول كلود: البدء التلقائي، شرط الاستئناف، توحيد القسم الصوتي مع المصدر،
 * ومصفوفة الخطوات الناقصة لكل نقطة دخول (وصف مثبّت لعيوب F01/F02/F21/F23 لحد ما المراحل الجاية تصلّحها).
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
        "hardSubStart-vision" to setOf(Prereq.GATE, Prereq.KEY, Prereq.CONF),
        "visualStart" to setOf(Prereq.GATE, Prereq.SOURCE),
        "runVisualOnly" to setOf(Prereq.GATE, Prereq.KEY, Prereq.CONF),
        "applyPreset-fresh" to emptySet(),
        "engineStart" to FULL,
        "translateInBackground" to setOf(Prereq.KEY),
        "autoTr-audio" to FULL,
        "autoTr-visual" to setOf(Prereq.GATE, Prereq.KEY, Prereq.CONF))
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
        // مصفوفة الخطوات الناقصة (XFAIL): الحالي مثبّت، المقصود = مفيش ناقص
        val pinned = mapOf("beginTranslate-audio" to 0, "beginTranslate-visual" to 0, "hardSubStart-vision" to 1, "visualStart" to 3,
            "runVisualOnly" to 1, "applyPreset-fresh" to 8, "engineStart" to 0, "translateInBackground" to 7, "autoTr-audio" to 0, "autoTr-visual" to 1)
        for ((e, n) in pinned) check("XFAIL مصفوفة $e: ناقص $n خطوة (مثبّت)", missing(e).size == n, "got=${missing(e)}")
        check("XFAIL F01/F21: hardSubStart/runVisualOnly/autoTr-visual ناقصهم حارس التلفزيون", listOf("hardSubStart-vision", "runVisualOnly", "autoTr-visual").all { Prereq.TV_GUARD in missing(it) })
        check("XFAIL F02: visualStart ناقص تلفزيون+مفتاح+إعداد", missing("visualStart") == setOf(Prereq.TV_GUARD, Prereq.KEY, Prereq.CONF))
        println("TrPureExtras: PASS=$passes FAIL=$fails")
        return fails
    }
}
