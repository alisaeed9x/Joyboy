package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout

/**
 * (v254) شاشة «طريقة الترجمة»: زرار ▶ ترجمة قبل البداية بيسأل خطوة خطوة (جودة الصوت ← «تحفظ الإعداد؟»).
 * لو اتحفظ، الضغطة الجاية على ▶ ترجمة بتبدأ بيه على طول، وزرار ⚙ الصغير جنب ▶ ترجمة بيفتح نفس الشاشة لتغييره.
 * المفاتيح: tr_saved / tr_mode (online) / tr_online (id بريست أو current) / tr_method.
 * (v1466) المحرك هو المحرك الوحيد.
 */
object TrWizard {
    /** (v1530) ⓪ المصدر (صوتي/بصري/هجين): القيمة المؤقتة من الشاشة بتتكتب في Cfg لما الخطوات تخلّص */
    var pSrc: String? = null
    var sourceHook: (Boolean) -> Unit = {}   // (edit) — Player بيسجّله: «بصري بس» مالوش خطة صوت
    fun commitSource() { pSrc?.let { Cfg.put("tr_src", it) }; pSrc = null }
    class Plan(val mode: String, val onlineId: String, val lang: String, val model: String, val method: String, val engine: String = EngineRegistry.current().id, val dialect: String = "", val live: Boolean = false, val ext: String = "", val free: String = "", val dia: String? = null, val only: Boolean = false, val conv: String = "") {
        // (v281) conv: id محرك LLM بيحوّل اللهجة بدل المحرك ("" = المحرك)
        // (v280) only: «تفريغ بس» — النص الأصلي من غير ترجمة (المحرك.transOnly)
        val offline: Boolean get() = mode == "offline"
    }

    /** (v275) المشغّل بيحطه عشان تغيير وضع المفاتيح من الشاشة دي يوصل للمحرك الشغّال فورًا */
    @Volatile var keyModeHook: ((Int) -> Unit)? = null

    const val CURRENT = "current"
    val sttLangs = listOf(
        "en" to "إنجليزي", "ja" to "ياباني", "zh" to "صيني",
        "ko" to "كوري", "fr" to "فرنساوي", "ar" to "عربي", "es" to "إسباني", "tr" to "تركي", "ru" to "روسي",
        "de" to "ألماني", "it" to "إيطالي", "hi" to "هندي", "fa" to "فارسي", "ur" to "أوردو", "" to "تلقائي (يكتشف اللغة)"
    )   // (v1466) اللغات دي كانت بتتعرض لاختيار لغة وشبر — محفوظة للعرض في الخطوات القديمة

    /** (v255) لازم يتظبط من Cfg.init — لفحص النت */
    @Volatile var appCtx: android.content.Context? = null

    /** فيه اتصال بالنت دلوقتي؟ (لو مش عارف يفحص يرجّع true عشان ما نقولش «مفيش نت» غلط) */
    fun online(): Boolean {
        val c = appCtx ?: return true
        return try {
            val cm = c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val nc = cm.getNetworkCapabilities(cm.activeNetwork)
            nc != null && nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) { true }
    }

    /** اللهجة المطلوبة (غير الفصحى) من الإعدادات: «لهجة التحويل» لو متحددة، وإلا لغة الترجمة. "" = فصحى */
    fun dialectWanted(): String {
        val d = Cfg.str("conv_dialect", "").ifBlank { Cfg.str("lang", "فصحى") }.trim()
        return if (d.isEmpty() || d == "فصحى") "" else d
    }

    /** اللهجات اللي ممكن تختارها للترجمة ("فصحى" = من غير تحويل) */
    val dialects = listOf("فصحى", "مصري")

    /** فيه مفتاح المحرك واحد على الأقل (أساسي أو احتياطي)؟ لو مش عارف يفحص يرجّع true */
    fun hasKeys(): Boolean = try { Cfg.snapshot().let { c -> if (!EngineRegistry.current().needsKey) true else (c.keys + c.backup + c.refine).any { it.length > 10 } } } catch (_: Throwable) { true }

    const val NO_NET_CLOUD = "📵 مفيش نت — التفريغ والترجمة السحابيين محتاجين اتصال بالنت، اتصل بالنت"


    val NO_NET = "📵 مفيش نت — ${EngineRegistry.nm} محتاج اتصال بالنت عشان يترجم، اتصل بالنت"

    /**
     * إشعارات قبل بدء الترجمة بالخطة دي (قايمة فاضية = مفيش حاجة تتنبّه عليها).
     * جوجل + فصحى: إشعار إنها ترجمة جوجل. جوجل + لهجة (مصري…): مفيش إشعار — المحرك بيحوّل ترجمة جوجل تلقائي؛ إلا لو مفيش مفتاح (هتفضل فصحى).
     * مفيش نت: بيقولك تتصل (جوجل والمحرك الاتنين محتاجين نت للترجمة).
     */
    fun startNotices(pl: Plan): List<String> {
        if (pl.only) {   // (v280)
            val o = ArrayList<String>()
            o.add("✍ تفريغ بس — النص هيظهر بلغته الأصلية من غير ترجمة. لو عايز تترجمه بعدين اختار خطة ترجمة والجمل الأجنبية هتتصلّح ب${EngineRegistry.nm}")

            if (!online()) o.add(NO_NET)
            return o
        }
        return emptyList()
    }

    // ===== (v282) تجربة لحظية: طلب صغير حقيقي لكل كارت =====
    /** طلب واحد صغير للمحرك المختار بأول مفتاح (بياخد طلب واحد من الكوتا). (نجح؟، سطر نتيجة) */
    fun probeEngine(): Pair<Boolean, String> {
        val llm = EngineRegistry.llm() ?: return false to EngineRegistry.noLlmMsg()
        val k = try { EngineRegistry.current().keys.all().firstOrNull() } catch (_: Throwable) { null } ?: return false to "مفيش مفتاح للمحرك الحالي"
        val t0 = System.currentTimeMillis()
        return try {
            val r = llm.call(k, LlmReq("Reply with one word: OK", null, 64, 0.0))
            true to ((System.currentTimeMillis() - t0).toString() + "ms · المفتاح شغّال" + (if (r.text.isBlank()) "" else " «" + r.text.trim().take(20) + "»"))
        } catch (e: Throwable) { false to (e.message ?: e.javaClass.simpleName).take(90) }
    }




    fun saved(): Boolean = Cfg.bool("tr_saved", false)
    fun method(): String = EngineRegistry.current().id   // (v1458) المحرك هو المترجم الوحيد

    fun langLabel(id: String): String = sttLangs.firstOrNull { it.first == id }?.second ?: "تلقائي"

    fun savedPlan(): Plan? {
        if (!saved()) return null
        return when (Cfg.str("tr_mode", "")) {
            "online" -> Plan("online", Cfg.str("tr_online", CURRENT).ifBlank { CURRENT }, "", "", EngineRegistry.current().id, ext = Cfg.str("tr_online_ext", ""), dia = Cfg.str("tr_online_dia", "-").let { if (it == "-") null else it }, only = Cfg.bool("tr_s_only", false), conv = Cfg.str("tr_s_conv", ""))
            else -> null
        }
    }


    fun summaryLine(): String = try {
        if (!SourceMode.startPlan().audio) SourceMode.label()   // (v1550) بصري بس / هاردسب بس: مفيش تفاصيل صوت
        else {
            val pl = savedPlan()
            if (pl == null) "" else {
                val id = EngineRegistry.cfg().str("tr_mode_id", "")
                val base = when (id) {
                    EngineRegistry.current().modeWav -> (if (pl.only) "✍ تفريغ ذكاء صناعي" else "☁ أونلاين · WAV"); EngineRegistry.current().modeAac -> (if (pl.only) "✍ تفريغ ذكاء صناعي" else "☁ أونلاين · AAC")
                    EngineRegistry.current().modeTxOnly -> "✍ تفريغ ذكاء صناعي"
                    else -> if (pl.only) "✍ تفريغ بس" else "☁ أونلاين"
                }
                val parts = ArrayList<String>(); parts.add(base)
                if (!pl.only) {
                    val d = (pl.dia ?: "").ifBlank { "فصحى" }
                    parts.add("🗣 $d")
                    val st = Cfg.str("tone_style", "").ifBlank { "تلقائي" }
                    if (st != "تلقائي" && id in setOf(EngineRegistry.current().modeWav, EngineRegistry.current().modeAac)) parts.add("🎚 $st/" + Cfg.str("tone_strength", "متوسطة"))
                }
                if (SourceMode.get() == SourceMode.HYBRID) parts.add("👁 بصري كمان") else if (SourceMode.get() == SourceMode.HARDHYBRID) parts.add("🔥 هاردسب كمان")
                parts.joinToString(" · ")
            }
        }
    } catch (_: Throwable) { "" }

    fun describe(pl: Plan): String = SourceMode.prefix() + describeCore(pl)
    private fun describeCore(pl: Plan): String =
        if (pl.only) "✍ تفريغ بس (من غير ترجمة)\nالتفريغ: ${EngineRegistry.nm}\nالنص بيظهر بلغته الأصلية"
        else "☁ أونلاين (${EngineRegistry.nm})\n" + (TrPresets.byId(pl.onlineId)?.let { it.icon + " " + it.name } ?: "⚙ الإعدادات الحالية") + (pl.dia?.let { "\nاللهجة: " + it.ifBlank { "فصحى" } } ?: "")

    /** (v274) لو التفريغ السحابي كان شغّال بسبب خطة «أونلاين بمحرك خارجي» بنقفله لما نرجع لخطة تانية (إلا لو إنت شغّلته من الإعدادات) */
    private fun leaveCloud() {
        Cfg.put("ext_primary", "")
        if (Cfg.str("rstt_by_plan") == "1") Cfg.put("rstt_by_plan", "0")   // (v1395) rstt_on الميت اتحذف (صفر قراءة في الكود)
    }

    /** بيكتب الإعدادات اللي المحرك بيقراها (من غير ما يحفظ الخطة) */
    fun apply(pl: Plan) {
        Cfg.put("tr_method", EngineRegistry.current().id); leaveCloud(); pl.dia?.let { val d = it.ifBlank { "فصحى" }; Cfg.put("lang", d); Cfg.put("conv_dialect", if (d == "فصحى") "" else d) }   // (v279) لهجة ترجمة المحرك من كارت ③ · (v297) conv_dialect بنفس القيمة عشان قيمة قديمة ماتغلبش
    }

    fun save(pl: Plan) {
        Cfg.put("tr_mode", pl.mode)
        Cfg.put("tr_s_only", if (pl.only) "1" else "0")   // (v280)
        Cfg.put("tr_s_conv", pl.conv)   // (v281)
        Cfg.put("tr_online", pl.onlineId); Cfg.put("tr_online_ext", pl.ext); Cfg.put("tr_online_dia", pl.dia ?: "-")
        Cfg.put("tr_saved", "1")
    }

    fun clearSaved() { Cfg.put("tr_saved", "0") }

    /** (v261) تغيير من الإعدادات (لغة التفريغ / الموديل / المحرك / طريقة الترجمة) بيتكتب كمان في الخطة المحفوظة، وإلا «▶ ترجمة» كان بيكتب القديم فوقه */
    fun syncSaved(key: String, v: String) {
        if (!saved()) return
        // (v1119) نوع الترجمة الصريح (تفريغ/ترجمة) بيتكتب في الخطة المحفوظة كمان — وإلا الاستئناف كان بيرجّع القديم
        if (key == "tr_s_only") {
            Cfg.put("tr_s_only", v)
            return
        }
        // (v297) اللهجة اتغيّرت من أي مكان (إعدادات / زرار اللغة في المشغّل): تتكتب في الخطة المحفوظة كمان، وإلا «▶ ترجمة» كان بيرجّع القديمة (فصحى)
        if (key == "conv_dialect" || key == "lang") {
            val d = v.ifBlank { "فصحى" }
            if (Cfg.str("tr_mode", "") == "online") Cfg.put("tr_online_dia", d)
            return
        }
    }

    /** [onDone] (الخطة، احفظ؟، ابدأ ترجمة؟) — بتتنده مرة واحدة لما تخلّص الخطوات */
    fun show(act: Activity, edit: Boolean, entry: String = "", onDone: (Plan, Boolean, Boolean) -> Unit) { pSrc = null; Wiz(act, edit, entry) { pl, save, start -> commitSource(); onDone(pl, save, start) }.start() }   // (v427) entry="direct" = يفتح خيارات المحرك على طول

    private class Wiz(val act: Activity, val edit: Boolean, val entry: String, val onDone: (Plan, Boolean, Boolean) -> Unit) {
        val th = Glass.theme()
        val ui = Ui(act, th)
        val dlg = GDialog(act)
        val title = ui.text("", 17f, th.primary, true)
        val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val foot = LinearLayout(act).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
        val hist = ArrayList<() -> Unit>()
        var viaModes = false   // (v360) الإعداد جه من الأوضاع المبسّطة (وإلا tr_mode_id بيتفضّى عشان الملخص ما يكدبش)
        val engineAtOpen = EngineRegistry.current().id   // (v1550) إصلاح ربط: تغيير المحرك جوه الشاشة مابيتحفظش غير بإتمام الاختيار
        var committed = false
        fun done(pl: Plan, save: Boolean, start: Boolean) { committed = true; if (!viaModes) EngineRegistry.cfg().put("tr_mode_id", ""); onDone(pl, save, start) }

        // المسودة: بتبدأ من اللي شغّال دلوقتي (أو المحفوظ لو فيه)
        val sp = TrWizard.savedPlan()
        var mode = sp?.mode ?: "online"
        var onlineId = Cfg.str("tr_online", CURRENT).ifBlank { CURRENT }
        var lang = ""
        var model = ""
        var method = TrWizard.method()
        var engine = EngineRegistry.current().id

        var dialect = TrWizard.dialectWanted()
        var live = false
        var presetFlow = false
        var free = ""   // (v275) id مترجم مجاني (من الريبو) أو فاضي
        var ext = sp?.ext ?: ""   // (v274) محرك أونلاين خارجي (id مزوّد) أو فاضي = المحرك
        val tested = HashMap<String, Triple<Boolean, Long, String>>()
        var testing = false
        val ftested = HashMap<String, Triple<Boolean, Long, String>>()
        var ftesting = false

        // ===== (v279) حالة كروت «خط الترجمة»: ① تفريغ ← ② ترجمة ← ③ لهجة =====
        var src = ""          // المحرك
        var tr = ""           // المحرك | google | free | llm
        var trId = ""         // free: id مزوّد الريبو · llm: id بريست LLM
        var gp = CURRENT      // نوع ترجمة المحرك (id بريست أو current) لما src=المحرك
        var dia = ""          // "" = فصحى
        var diaSet = false    // اللهجة اتحدّدت صراحةً (وإلا الأونلاين مابيلمسش Cfg lang)
        var hubFlow = false   // شاشات التنزيل بترجع للكروت
        var convId = ""       // (v281) محوّل اللهجة: id محرك LLM أو فاضي = المحرك
        var hubActive = false // (v280) plan() بيقرا tr=="none" بس لما الكروت هي اللي شغّالة (الويزارد القديم ماله دعوة)
        var repoToHub = false // فحص الريبو بيرجع للكروت
        var lastQp = ""

        init {
            val s0 = sp
            if (s0 != null) {
                src = EngineRegistry.current().id; tr = if (s0.only) "none" else EngineRegistry.current().id; gp = if (s0.only) CURRENT else s0.onlineId
                s0.dia?.let { dia = it; diaSet = true }
            } else {
                src = EngineRegistry.current().id; tr = EngineRegistry.current().id
                dia = TrWizard.dialectWanted()
            }
            if (dia == "فصحى") dia = ""
        }

        fun plan() = Plan(mode, onlineId, lang, model, method, engine, dialect, live, "", "", if (diaSet && tr != "none") dia else null, hubActive && tr == "none", "")

        fun go(step: () -> Unit) { hist.add(step); step() }
        fun back() { if (hist.size > 1) { hist.removeAt(hist.size - 1); hist[hist.size - 1]() } else dlg.dismiss() }
        fun reset(t: String) { title.text = t; body.removeAllViews(); foot.removeAllViews() }
        fun note(t: String) {
            body.addView(ui.text(t, 12.5f, th.muted).apply { setLineSpacing(0f, 1.15f); setPadding(0, ui.dp(2), 0, ui.dp(8)) })
        }

        fun opt(t: String, d: String, on: Boolean, f: () -> Unit) {
            val item = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(ui.dp(14), ui.dp(11), ui.dp(14), ui.dp(11))
                background = ui.box(if (on) ((th.primary and 0x00FFFFFF) or 0x33000000) else th.surface, if (on) th.primary else th.border, 14)
            }
            item.addView(ui.text((if (on) "✓ " else "") + t, 15f, th.text, true))
            if (d.isNotBlank()) item.addView(ui.text(d, 12f, th.muted).apply { setLineSpacing(0f, 1.1f); setPadding(0, ui.dp(3), 0, 0) })
            Glass.pressable(item)
            item.setOnClickListener { f() }
            body.addView(item, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, ui.dp(3), 0, ui.dp(3)) })
        }

        fun footBtn(t: String, main: Boolean, f: () -> Unit) {
            val b = IconTextView(act).apply {
                text = t; textSize = 14f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
                setPadding(ui.dp(8), ui.dp(12), ui.dp(8), ui.dp(12))
                setTextColor(if (main) (if (th.isLight) Color.WHITE else Color.BLACK) else th.text)
                background = if (main) Glass.primaryFill(th, ui.dp(12).toFloat()) else ui.box(th.surface, th.border, 12)
            }
            Glass.pressable(b)
            b.setOnClickListener { f() }
            foot.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) })
        }
        fun addBack(label: String = "← رجوع") = footBtn(label, false) { back() }

        // ===== الخطوات =====
        // ===== (v291) ⓪ المصدر: 🎙 صوتي بس · 👁 بصري بس · 🎙+👁 هجين — بعده خط الترجمة (للصوتي والهجين) =====

        // ===================== (v360) الأوضاع المبسّطة =====================
        // شاشة واحدة بكل الأوضاع ← (للتلاتة الأولانية: لهجة ← أسلوب ← شدة) ← «بصري معاه؟» ← يطبّق ويحفظ ويقفل.
        val hubL: () -> Unit = { stepHub() }
        var mId = EngineRegistry.cfg().str("tr_mode_id", "")
        var mSrc = SourceMode.get()   // (v1530) ⓪ المصدر المختار في الشاشة (صوتي/بصري/هجين) — الافتراضي المحفوظ
        var onlySw = false   // (v427) «تفريغ بس» وضع لوحده (ai_only)ش
        var mStyle = Cfg.str("tone_style", "").ifBlank { "تلقائي" }
        var mDeg = Cfg.str("tone_strength", "متوسطة").ifBlank { "متوسطة" }
        var afterDl: (() -> Unit)? = null
        val dialectModes = setOf(EngineRegistry.current().modeWav, EngineRegistry.current().modeAac)   // (v1519) W4: أوضاع المحرك الحالي من العقد، مفيش ids محرك مكتوبة هنا

        fun sec(t: String) { body.addView(ui.text(t, 13f, th.primary, true).apply { setPadding(ui.dp(2), ui.dp(10), 0, ui.dp(2)) }) }


        fun finishModes(s: String) {
            TrWizard.pSrc = s
            if (SourceMode.startPlan(s).audio) {   // (v1530) بصري بس/هاردسب بس: مفيش إعدادات صوت بتتكتب · (v1550) الشرط من خطة الوضع نفسها
                if (mId in dialectModes) { Cfg.put("tone_style", if (mStyle == "تلقائي") "" else mStyle); Cfg.put("tone_strength", mDeg) }
                if (mId == EngineRegistry.current().modeWav) Cfg.put(AudioEnc.PRESET_KEY, AudioEnc.NORMAL)
                if (mId == EngineRegistry.current().modeAac) Cfg.put(AudioEnc.PRESET_KEY, AudioEnc.FAST)
                EngineRegistry.cfg().put("tr_mode_id", mId); viaModes = true
                sync()
            }
            done(plan(), true, !edit)
            dlg.dismiss()
        }


        fun afterModePick() {
            // (v410) تفريغ بس: مفيش لهجة ولا أسلوب
            if (onlySw || mId == EngineRegistry.current().modeTxOnly) { finishModes(mSrc); return }
            // (v435) المحرك: اللهجة والأسلوب والشدة من الإعدادات زي ما هي — مفيش أسئلة تاني (تتغيّر من ⚙ ← 🌐 اللهجة والأسلوب)
            dia = TrWizard.dialectWanted(); diaSet = true
            finishModes(mSrc)
        }


        fun pickMode(id: String) {
            mId = id; afterDl = null; hubActive = true; hubFlow = false; presetFlow = false; live = false; repoToHub = false
            when (id) {
                EngineRegistry.current().modeWav, EngineRegistry.current().modeAac -> { src = EngineRegistry.current().id; tr = EngineRegistry.current().id; gp = CURRENT }
                EngineRegistry.current().modeTxOnly -> { src = EngineRegistry.current().id; tr = "none"; trId = "" }
            }
            if (onlySw && id in dialectModes) tr = "none"   // (v410)
            normalize(); sync()
            afterModePick()
        }

        fun stepOnlineQ() {
            reset("☁ أونلاين — جودة الصوت")
            note("${EngineRegistry.nm} بيسمع ويترجم بمفاتيحك. اللهجات والأسلوب والشدة والضمائر والشخصيات متاحة هنا بس.")
            opt("🧠 عادي (WAV)", "صوت خام أعلى جودة · رفع أبطأ وداتا أكتر", mId == EngineRegistry.current().modeWav) { pickMode(EngineRegistry.current().modeWav) }
            opt("🧠 توفير بيانات (AAC)", "نفس الشيء بصوت مضغوط (أصغر ~8 مرات)", mId == EngineRegistry.current().modeAac) { pickMode(EngineRegistry.current().modeAac) }
            addBack()
        }

        /** (v1466) الأوضاع: ☁ ترجمة بالمحرك · ✍ تفريغ بس بالمحرك */
        fun stepModes() {
            reset(if (edit) "⚙ طريقة الترجمة" else "▶ هتترجم إزاي؟")
            val cur = TrWizard.summaryLine()
            note(if (cur.isBlank()) "اختار وضع." else "الحالي: $cur")
            sec("🔌 المحرك")
            for (pl in EngineRegistry.ALL) opt(pl.icon + " " + pl.nameAr, if (pl.needsKey) "محتاج مفتاح ونت" else "من غير مفاتيح", pl.id == EngineRegistry.current().id) {
                if (pl.id != EngineRegistry.current().id) { Cfg.put(EngineRegistry.KEY, pl.id); mId = pl.modeWav; mSrc = pl.forcedSource ?: (if (!pl.caps.imageIn) SourceMode.AUDIO else SourceMode.savedFree()) }   // (v1556) محرك بصري/هجين بيثبّت مصدره؛ غيره: لو مابيدعمش البصري صوتي، وإلا الاختيار الحر المحفوظ
                stepModes()
            }
            val fsrc = EngineRegistry.current().forcedSource   // (v1556) محرك بصري بس أو هجين: المصدر مثبّت من المحرك نفسه
            if (fsrc != null) {
                val pe = EngineRegistry.current()
                val sc = pe.choices.firstOrNull { it.key == pe.scopeKey }
                if (sc != null) {
                    sec("👁 اللي يتقرا من الصورة")
                    val cv = EngineRegistry.choiceValue(sc)
                    for (i in sc.labels.indices) opt(sc.labels[i], "", cv == i) { EngineRegistry.setChoice(sc.key, i); stepModes() }
                }
                if (fsrc == SourceMode.VISUAL) {
                    sec("▶ تشغيل")
                    opt("▶ ابدأ الوضع البصري", "بيقرا النصوص من الصورة ويترجمها من غير صوت — كل المفاتيح للبصري", false) { pickMode(pe.modeWav) }
                } else {
                    sec("🎙+👁 الصوت مع الصورة")
                    opt("☁ ترجمة ب${EngineRegistry.nm}", EngineRegistry.current().keysHintTr.ifBlank { "صوت + صورة مع بعض" }, mId == pe.modeWav || mId == pe.modeAac) { go { stepOnlineQ() } }
                }
            } else {
            opt("☁ ترجمة ب${EngineRegistry.nm}", EngineRegistry.current().keysHintTr.ifBlank { "ترجمة بالمحرك المختار" }, mId == EngineRegistry.current().modeWav || mId == EngineRegistry.current().modeAac) { go { stepOnlineQ() } }
            sec("✍ تفريغ بس (من غير ترجمة)")
            EngineRegistry.current().let { pe -> opt(pe.icon + " تفريغ ب" + pe.nameAr, "النص بيظهر بلغته الأصلية · محتاج مفتاح ونت", mId == pe.modeTxOnly) { pickMode(pe.modeTxOnly) } }
            sec("🎯 المصدر")   // (v1530) الأوضاع التلاتة: الاختيار بيتحفظ وبيشتغل من زرار «ترجم» بالظبط
            opt("🎙 صوتي بس", "ترجمة الصوت بس — كل المفاتيح للصوت", mSrc == SourceMode.AUDIO) { mSrc = SourceMode.AUDIO; stepModes() }
            if (EngineRegistry.current().caps.imageIn) opt("👁 بصري بس", "ترجمة النصوص اللي على الشاشة من غير صوت — بما فيها الهاردسب لو خانته مفعّلة · كل المفاتيح للبصري", mSrc == SourceMode.VISUAL) { mSrc = SourceMode.VISUAL; stepModes() }
            if (EngineRegistry.current().caps.imageIn) opt("🎙+👁 هجين", "الصوت والبصري مع بعض — المفاتيح بتتقسم ٧٥٪ للصوت و٢٥٪ للبصري", mSrc == SourceMode.HYBRID) { mSrc = SourceMode.HYBRID; stepModes() }
            }   // (v1556) الهاردسب بس وصوت + هاردسب اتشالوا من هنا — بقوا نطاق «🔥 هاردسب بس» جوه محركي البصري والهجين
            if (hist.size > 1) addBack() else footBtn("✖ إلغاء", false) { dlg.dismiss() }
        }

        fun stepSummary() {
            reset("⚙ طريقة الترجمة")
            val s = TrWizard.savedPlan()
            note(if (s != null) "الإعداد المحفوظ دلوقتي:\n" + TrWizard.describe(s) + "\n\nزرار «▶ ترجمة» بيبدأ بيه على طول." else "مفيش إعداد محفوظ — زرار «▶ ترجمة» هيسألك كل مرة.")
            val tnOn = TermNotes.enabled()
            opt("📖 نبذة عن المصطلحات الطبية: " + (if (tnOn) "✅ شغّال" else "⏸ مقفول"), "لما جملة فيها مصطلح طبي (زي «القوباء» أو «psoriasis») بيظهر سطر شرح قصير فوق الترجمة. قاموس مدمج أوفلاين + ويكيبيديا للمصطلحات اللي مش فيه (بالنت). الشرح تعريفي عام مش تشخيص. دوس عشان تبدّل.", false) {
                Cfg.put("term_notes", if (tnOn) "off" else "on"); stepSummary()
            }
            if (s != null) opt("🗑 امسح المحفوظ", "زرار «▶ ترجمة» هيسألك كل مرة تاني", false) { TrWizard.clearSaved(); Notice.show(act, "اتمسح الإعداد المحفوظ", 2200L); dlg.dismiss() }
            addBack(if (hist.size > 1) "← رجوع" else "إغلاق")
        }





        /** (v275) مفاتيح المحرك + أوضاعها (كانت زرار 🔑 لوحده في المشغّل) */
        fun stepKeys() {
            reset("🔑 " + EngineRegistry.current().keysTitle + " ووضعها")
            note(EngineRegistry.current().keys.summary() + "\nتعديل/حذف المفاتيح بالتفصيل من الإعدادات ← 🔑 المفاتيح.")
            opt("➕ ضيف مفتاح " + EngineRegistry.current().nameAr, "إزاي تجيبه + لصقه من الكليبورد", false) {
                act.showKeyGuide { k ->
                    if (!EngineRegistry.current().keys.add(k)) Notice.show(act, "⚠ المفتاح ده موجود قبل كده", 2600L)
                    else Notice.show(act, "✓ اتحفظ المفتاح", 2200L)
                    stepKeys()
                }
            }
            note("وضع المفاتيح ثابت: ٧٥٪ من المفاتيح بتنسخ الكلام و٢٥٪ بتترجم بالسياق (لو معاك مفتاح واحد بيعمل الاتنين).")
            addBack()
        }






        fun stepDialect() {
            reset("🗣 لهجة الترجمة")
            note("${EngineRegistry.nm} بيترجم باللهجة اللي تختارها على طول.")
            for (d in TrWizard.dialects) {
                val v = if (d == "فصحى") "" else d
                opt(d, "", dialect == v || (v.isEmpty() && dialect == "فصحى")) { dialect = v; go { stepSave() } }
            }
            addBack()
        }

        fun stepSave() {
            reset("💾 تحفظ الإعداد ده؟")
            val pl = plan()
            body.addView(ui.text(TrWizard.describe(pl), 14f, th.text, true).apply { setLineSpacing(0f, 1.2f); setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(10)) })
            if (edit) {
                opt("💾 أيوه، احفظ", "زرار «▶ ترجمة» هيبدأ بيه على طول", false) { done(pl, true, false); dlg.dismiss() }
                opt("✖ لأ، سيبه زي ما كان", "", false) { dlg.dismiss() }
            } else {
                opt("💾 أيوه، احفظ وابدأ الترجمة", "الضغطة الجاية على «▶ ترجمة» هتبدأ بالإعداد ده على طول — وتغيّره من زرار ⚙ اللي جنبه", false) { done(pl, true, true); dlg.dismiss() }
                opt("▶ لأ، ابدأ المرة دي بس", "", false) { done(pl, false, true); dlg.dismiss() }
            }
            addBack()
        }

        // ===================== (v279) كروت خط الترجمة + بريستات هاي/لو كوتا =====================
        // ===== (v282) 🧪 تجربة كل كارت =====
        val probe = HashMap<String, Pair<Boolean, String>>()
        val probing = HashSet<String>()
        fun onHub(): Boolean = dlg.isShowing && title.text.toString().contains("خط الترجمة")

        /** k: "1" تفريغ · "2" ترجمة · "3" لهجة. بيشتغل في خيط ويحدّث الكروت لما يخلص */
        fun runProbe(k: String) {
            if (!probing.add(k)) return
            probe.remove(k); sync()
            val s = src; val t = tr; val d = dia
            Thread {
                val r: Pair<Boolean, String> = try {
                    when (k) {
                        "1" -> TrWizard.probeEngine()
                        "2" -> when {
                            t == "none" -> true to "مفيش ترجمة"
                            s == EngineRegistry.current().id -> true to "مدمجة مع ① (اتجرّبت هناك)"
                            else -> TrWizard.probeEngine()
                        }
                        else -> when {
                            t == "none" -> true to "مفيش لهجة من غير ترجمة"
                            s == EngineRegistry.current().id || t == EngineRegistry.current().id -> true to "${EngineRegistry.nm} بيترجم باللهجة على طول — مفيش محوّل"
                            d.isBlank() -> true to "فصحى — مفيش تحويل"
                            else -> TrWizard.probeEngine()
                        }
                    }
                } catch (e: Throwable) { false to (e.message ?: e.javaClass.simpleName).take(90) }
                act.runOnUiThread { probe[k] = r; probing.remove(k); if (onHub()) stepHub() }
            }.also { it.isDaemon = true }.start()
            if (onHub()) stepHub()
        }


        class QP(val id: String, val label: String, val desc: String, val go: () -> Boolean)

        /** هاي كوتا = مفاتيح المحرك كتير (الدقة أهم) · لو كوتا = مفاتيح قليلة (وفّر). تلقائي: 3 مفاتيح فأكتر = هاي */
        fun quotaHigh(): Boolean = when (Cfg.str("tr_quota", "auto")) { "high" -> true; "low" -> false; else -> EngineRegistry.current().keys.count() >= 3 }

        fun normalize() {
            src = EngineRegistry.current().id
            if (tr != "none") tr = EngineRegistry.current().id
        }

        /** بيترجم حالة الكروت للمتغيرات اللي plan() بيقراها (نفس الخطط القديمة — من غير تغيير في المحرك) */
        fun sync() {
            mode = "online"; ext = ""; free = ""; onlineId = if (tr == "none") "transcript" else gp; method = EngineRegistry.current().id; live = false
        }

        fun toHub() { probe.clear(); val i = hist.indexOf(hubL); if (i >= 0) { while (hist.size > i + 1) hist.removeAt(hist.size - 1); hubL() } else { while (hist.size > 1) hist.removeAt(hist.size - 1); hist[0]() } }   // (v360) كانت بترجع لأول خطوة في السلسلة مش للكروت

        fun srcName(): String = "✨ ${EngineRegistry.nm}"
        fun trName(): String = when (tr) {
            EngineRegistry.current().id -> "✨ ${EngineRegistry.nm} (مدمج)"
            "none" -> "✍ بدون ترجمة (تفريغ بس)"
            else -> "؟"
        }
        fun diaName(): String = if (tr == "none") "—" else if (dia.isBlank()) "فصحى" else dia




        fun qpresets(hi: Boolean): List<QP> = if (hi) listOf(
            QP("acc", "🎯 دقيق", "${EngineRegistry.nm} يسمع ويترجم: مقاطع 30ث + تنقيح + أصوات الخلفية. أدق نتيجة وبياكل كوتا عالية.") { src = EngineRegistry.current().id; gp = "accurate"; true },
            QP("fast", "⚡ سريع", "${EngineRegistry.nm} بكل المفاتيح بالتوازي، مقاطع 90ث من غير تنقيح. بياكل كوتا عالية.") { src = EngineRegistry.current().id; gp = "fast"; true },
            QP("full", "👁 شاملة", "صوت بدقة + تنقيح + الوضع البصري للنص اللي في الصورة (بمفتاح الوضع البصري).") { src = EngineRegistry.current().id; gp = "full"; true },
            QP("only", "✍ تفريغ بس", "النص الأصلي يظهر على طول من غير أي ترجمة. تفريغ ب${EngineRegistry.nm} — كوتا أقل من الترجمة.") { src = EngineRegistry.current().id; tr = "none"; true }
        ) else listOf(
            QP("fast", "⚡ سريع", "${EngineRegistry.nm} بكل المفاتيح بالتوازي، مقاطع 90ث من غير تنقيح. كوتا أقل.") { src = EngineRegistry.current().id; gp = "fast"; true },
            QP("only", "✍ تفريغ بس", "النص الأصلي يظهر على طول من غير أي ترجمة. تفريغ ب${EngineRegistry.nm} — أقل كوتا ممكنة.") { src = EngineRegistry.current().id; tr = "none"; true }
        )

        /** (v287) ترتيب البريستات بالنتيجة: الجاهز على جهازك الأول (موديل نازل / مفتاح موجود)، والناقص آخر الصف بسبب مكتوب. الترتيب الأصلي بيكسر التعادل */
        fun qScore(id: String): Pair<Int, String> {
            val gem = TrWizard.hasKeys()
            return when (id) {
                "acc", "fast", "full", "only" -> if (gem) 100 to "" else 20 to "محتاج مفتاح ${EngineRegistry.nm}"
                else -> 50 to ""
            }
        }

        fun rankQp(list: List<QP>): List<QP> {
            val scored = list.mapIndexed { i, q -> Triple(q, qScore(q.id), i) }
            val sorted = scored.sortedWith(compareByDescending<Triple<QP, Pair<Int, String>, Int>> { it.second.first }.thenBy { it.third })
            val best = sorted.firstOrNull()?.takeIf { it.second.first >= 90 }?.first?.id
            return sorted.map { (q, sc, _) ->
                val why = sc.second
                QP(q.id, (if (q.id == best) "⭐ " else "") + q.label + (if (why.isNotEmpty() && sc.first <= 70) " ⚠" else ""),
                    q.desc + (if (why.isNotEmpty()) "\n⚠ " + why else if (q.id == best) "\n⭐ الأنسب لإعدادك دلوقتي" else ""), q.go)
            }
        }

        fun applyQp(q: QP) {
            if (!q.go()) return
            lastQp = q.id; probe.clear(); normalize(); sync()
            stepHub()
        }

        fun pill(t: String, on: Boolean, f: () -> Unit): View {
            val b = IconTextView(act).apply {
                text = t; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)); setTextColor(th.text)
                background = ui.box(if (on) ((th.primary and 0x00FFFFFF) or 0x33000000) else th.surface, if (on) th.primary else th.border, 18)
            }
            Glass.pressable(b); b.setOnClickListener { f() }
            return b
        }

        fun card(num: String, title: String, value: String, sub0: String, lock: String, pk: String, f: () -> Unit) {
            val locked = lock.isNotEmpty()
            val pr = probe[pk]
            val sub = sub0 + (if (probing.contains(pk)) "\n🧪 ⏳ بيجرّب…" else if (pr != null) "\n🧪 " + (if (pr.first) "✅ " else "❌ ") + pr.second else "")
            val item = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10)); background = ui.box(th.surface, th.border, 14)
                alpha = if (locked) 0.6f else 1f
            }
            val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(ui.text("$num $title", 12f, th.muted, true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(ui.text("🧪", 14f, th.text).apply { setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4)); setOnClickListener { runProbe(pk) } })
            head.addView(ui.text(if (locked) "🔒 $lock" else "تغيير ›", 12f, th.primary, true))
            item.addView(head)
            item.addView(ui.text(value, 15.5f, th.text, true).apply { setPadding(0, ui.dp(4), 0, 0) })
            if (sub.isNotBlank()) item.addView(ui.text(sub, 11.5f, th.muted).apply { setLineSpacing(0f, 1.1f); setPadding(0, ui.dp(3), 0, 0) })
            Glass.pressable(item); item.setOnClickListener { f() }
            body.addView(item, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, ui.dp(2), 0, ui.dp(2)) })
        }


        /** (v297) الكروت ① ② ③ جنب بعض في صف واحد (بالترتيب من اليمين للشمال) بدل ما كانت تحت بعض */
        var cardsRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        fun miniCard(num: String, title: String, value: String, sub0: String, lock: String, pk: String, f: () -> Unit) {
            val locked = lock.isNotEmpty()
            val pr = probe[pk]
            val sub = sub0 + (if (probing.contains(pk)) "\n🧪 ⏳" else if (pr != null) "\n🧪 " + (if (pr.first) "✅ " else "❌ ") + pr.second else "")
            val item = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8)); background = ui.box(th.surface, th.border, 14)
                alpha = if (locked) 0.6f else 1f
            }
            val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(ui.text("$num $title", 12f, th.primary, true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(ui.text("🧪", 13f, th.text).apply { setPadding(ui.dp(6), ui.dp(2), ui.dp(2), ui.dp(2)); setOnClickListener { runProbe(pk) } })
            item.addView(head)
            item.addView(ui.text(value, 13.5f, th.text, true).apply { setPadding(0, ui.dp(5), 0, 0) })
            if (locked) item.addView(ui.text("🔒 $lock", 10.5f, th.primary, true).apply { setPadding(0, ui.dp(3), 0, 0) })
            if (sub.isNotBlank()) item.addView(ui.text(sub, 10.5f, th.muted).apply { setLineSpacing(0f, 1.1f); setPadding(0, ui.dp(4), 0, 0) })
            Glass.pressable(item); item.setOnClickListener { f() }
            if (cardsRow.childCount > 0) cardsRow.addView(ui.text("‹", 18f, th.muted).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(ui.dp(14), -1))
            cardsRow.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
        }

        fun footSm(t: String, main: Boolean, f: () -> Unit) {
            val b = IconTextView(act).apply {
                text = t; textSize = 13f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
                setPadding(ui.dp(4), ui.dp(12), ui.dp(4), ui.dp(12))
                setTextColor(if (main) (if (th.isLight) Color.WHITE else Color.BLACK) else th.text)
                background = if (main) Glass.primaryFill(th, ui.dp(12).toFloat()) else ui.box(th.surface, th.border, 12)
            }
            Glass.pressable(b); b.setOnClickListener { f() }
            foot.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) })
        }

        fun stepHub() {
            hubFlow = false; repoToHub = false; hubActive = true
            sync()
            reset(if (edit) "⚙ خط الترجمة" else "▶ خط الترجمة")
            val hi = quotaHigh()
            val auto = Cfg.str("tr_quota", "auto") == "auto"
            note("اختار بريست جاهز على حسب كوتا ${EngineRegistry.nm} عندك، أو اظبط الكروت بنفسك. عندك " + EngineRegistry.current().keys.count() + " مفتاح ${EngineRegistry.nm}.")
            // تقسيمة الكوتا
            val seg = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            seg.addView(pill("🔥 هاي كوتا", hi && !auto) { Cfg.put("tr_quota", "high"); lastQp = ""; stepHub() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(2), 0, ui.dp(2), 0) })
            seg.addView(pill("🪫 لو كوتا", !hi && !auto) { Cfg.put("tr_quota", "low"); lastQp = ""; stepHub() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(2), 0, ui.dp(2), 0) })
            seg.addView(pill("🔄 تلقائي" + if (auto) (if (hi) " (هاي)" else " (لو)") else "", auto) { Cfg.put("tr_quota", "auto"); lastQp = ""; stepHub() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(2), 0, ui.dp(2), 0) })
            body.addView(seg, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
            // البريستات
            val list = rankQp(qpresets(hi))   // (v287) مترتبة بالجاهزية
            val hs = android.widget.HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            for (q in list) row.addView(pill(q.label, q.id == lastQp) { applyQp(q) }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) })
            hs.addView(row)
            body.addView(hs, LinearLayout.LayoutParams(-1, -2))
            body.addView(ui.noHint().apply { setLineSpacing(0f, 1.15f); setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(8)) })
            // شريط الملخص
            body.addView(ui.text("① " + srcName() + "  ←  ② " + trName() + "  ←  ③ " + diaName(), 12.5f, th.text, true).apply {
                setLineSpacing(0f, 1.2f); gravity = Gravity.CENTER
                setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)); background = ui.box((th.primary and 0x00FFFFFF) or 0x1A000000, th.border, 12)
            }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
            // الكروت
            cardsRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            miniCard("①", "تفريغ", srcName(),
                (if (tr == "none") "💸 كوتا ${EngineRegistry.nm} (تفريغ بس — أقل من الترجمة)" else "💸💸 كوتا ${EngineRegistry.nm} عالية (الصوت كله بيتبعت له)"), "", "1") { go { stepCardStt() } }
            miniCard("②", "ترجمة", trName(), if (tr == "none") "النص الأصلي بيظهر من غير ترجمة" else "مدمج مع ① — ${EngineRegistry.nm} بيسمع ويترجم في طلب واحد", "", "2") { go { stepCardTr() } }
            miniCard("③", "لهجة", diaName(),
                if (tr == "none") "مفيش ترجمة فمفيش لهجة" else "${EngineRegistry.nm} بيترجم باللهجة دي على طول", if (tr == "none") "من غير ترجمة" else "", "3") { if (tr == "none") Notice.show(act, "③ مفيش لهجة من غير ترجمة — اختار مترجم في ②", 2800L) else go { stepCardDia() } }
            body.addView(cardsRow, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, ui.dp(2), 0, ui.dp(4)) })
            opt("🧪 جرّب الخط كله", "بيجرّب كل كارت بطلب صغير حقيقي ويعرض الزمن أو سبب الفشل — ${EngineRegistry.nm} بياخد طلب واحد بس. أو دوس 🧪 على كارت لوحده.", false) { runProbe("1"); runProbe("2"); runProbe("3") }
            opt("⋯ أكتر", "ترتيب الترجمة · الإعداد المحفوظ · الخطوات القديمة (خطوة خطوة)", false) { go { stepSummary() } }
            // الأزرار
            footSm("إغلاق", false) { dlg.dismiss() }
            if (edit) footSm("💾 احفظ", true) { done(plan(), true, false); dlg.dismiss() } else {
                footSm("▶ المرة دي", false) { done(plan(), false, true); dlg.dismiss() }
                footSm("💾 احفظ وابدأ", true) { done(plan(), true, true); dlg.dismiss() }
            }
        }

        /** ① التفريغ: المحرك هو المحرك الوحيد */
        fun stepCardStt() {
            reset("① التفريغ — مين يسمع الكلام؟")
            note("${EngineRegistry.nm} بيسمع ويترجم في طلب واحد. 💸 بياكل كوتا ${EngineRegistry.nm} · 🔑 محتاج مفتاح")
            opt("✨ ${EngineRegistry.nm} (يسمع ويترجم في طلب واحد)", "💸💸 كوتا عالية · أدق في الضمائر والأصوات · ② و③ بيتدمجوا فيه", src == EngineRegistry.current().id) {
                src = EngineRegistry.current().id; live = false; normalize(); sync(); go { stepCardTrKind() }
            }
            footBtn("تمام ✓", true) { toHub() }
            addBack()
        }


        fun stepCardTrKind() {
            reset("✨ نوع ترجمة ${EngineRegistry.nm}")
            note("${EngineRegistry.nm} بيسمع ويترجم. اختار النمط — بيظبط المقاطع والتنقيح وتوزيع المفاتيح.")
            opt("🔑 " + EngineRegistry.current().keysTitle + " ووضعها", EngineRegistry.current().keys.count().toString() + " مفتاح", false) { go { stepKeys() } }
            for (pr in TrPresets.all) opt(pr.icon + " " + pr.name, pr.desc, gp == pr.id) { gp = pr.id; src = EngineRegistry.current().id; normalize(); sync(); toHub() }
            opt("⚙ الإعدادات الحالية", "من غير ما أغيّر أي إعداد", gp == CURRENT) { gp = CURRENT; src = EngineRegistry.current().id; normalize(); sync(); toHub() }
            addBack()
        }

        /** ② الترجمة: مدمجة في المحرك أو من غير ترجمة */
        fun stepCardTr() {
            reset("② الترجمة — مين يترجم؟")
            note("${EngineRegistry.nm} بيسمع ويترجم في طلب واحد.")
            opt("✨ مدمج في ${EngineRegistry.nm} (يسمع ويترجم)", "💸💸 كوتا عالية · أدق في الضمائر والأصوات", tr == EngineRegistry.current().id) { tr = EngineRegistry.current().id; sync(); toHub() }
            opt("✍ بدون ترجمة (تفريغ بس)", "النص الأصلي يظهر بلغته من غير أي ترجمة · 💸 كوتا ${EngineRegistry.nm} أقل من الترجمة\nلو عايز تترجمه بعدين اختار خطة ترجمة — الجمل الأجنبية بتتصلّح ب${EngineRegistry.nm}", tr == "none") { tr = "none"; trId = ""; sync(); toHub() }
            opt("↩ غيّر ① التفريغ", "", false) { toHub(); go { stepCardStt() } }
            addBack()
        }

        fun stepCardDia() {
            reset("③ لهجة الترجمة")
            note("${EngineRegistry.nm} بيترجم باللهجة اللي تختارها على طول.")
            for (d in TrWizard.dialects) {
                val v = if (d == "فصحى") "" else d
                opt(d, "", dia == v) { dia = v; diaSet = true; sync(); toHub() }
            }
            addBack()
        }

        fun start() {
            val dm = act.resources.displayMetrics
            val root = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(12)); background = ui.box(th.card, th.border, 22)
            }
            root.addView(title, LinearLayout.LayoutParams(-1, -2))
            root.addView(MaxHeightScroll(act, (dm.heightPixels * 0.62f).toInt()).apply { addView(body) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
            root.addView(foot, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
            dlg.setContentView(root)
            dlg.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setLayout(minOf((dm.widthPixels * 0.92f).toInt(), ui.dp(430)), WindowManager.LayoutParams.WRAP_CONTENT)
                setGravity(Gravity.CENTER)
            }
            dlg.onBack = { if (hist.size > 1) { back(); true } else false }
            dlg.setOnDismissListener { if (!committed && EngineRegistry.current().id != engineAtOpen) try { EngineRegistry.select(engineAtOpen); LogStore.add("🔌 شاشة الأوضاع اتقفلت من غير حفظ — المحرك رجع زي ما كان") } catch (_: Throwable) {} }   // (v1550) إصلاح ربط: الخروج بإلغاء بيرجّع المحرك زي ما كان
            go { if (entry == "direct") stepOnlineQ() else stepModes() }   // (v427) (v360) الأوضاع المبسّطة؛ الخط الكامل (v291/v279) من «⋯ متقدّم»  ·  (v291) ⓪ المصدر ← (v279) شاشة الكروت (الخطوات القديمة من «⋯ أكتر»)
            dlg.show()
        }
    }
}
