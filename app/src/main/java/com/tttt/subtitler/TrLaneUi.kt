package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/**
 * (v2137) واجهة إعدادات الترجمة المشتركة (شيت «الترجمة»: مساري 🎧 الصوت / 🖥 الشاشة + إعدادات المحرك + الأدوات + مترجم التفريغ + الموديلات).
 * كانت جوه Player.kt؛ دلوقتي أي مشغّل بيدّي TrLaneHost (حالة التشغيل بس) والشكل والإعدادات واحدة للكل — مشغّل جديد = host جديد، من غير نسخة تانية من الشيت.
 */
interface TrLaneHost {
    val act: Activity
    val th: Theme
    val ui: Ui
    var laneOpen: String
    var laneAskFor: String
    var laneDlg: Dialog?
    var readyDlg: Dialog?
    var trAnchor: View?
    val engineStarted: Boolean
    val trPct: Int
    fun say(m: String)
    fun readyDlgGuard(): Boolean
    fun laneEngine(lane: String): EnginePlug?
    fun laneEngines(lane: String): List<EnginePlug>
    fun laneRunning(lane: String): Boolean
    fun lanePaused(lane: String): Boolean
    fun laneChangedLive(lane: String): Boolean
    fun lanePause(lane: String)
    fun laneStart(lane: String)
    fun laneStop(lane: String)
    fun laneToggle(lane: String, on: Boolean)
    fun laneStartFlow(lanes: List<String>, closeMain: () -> Unit)
    fun laneRefreshTitle()
    fun loadEng(k: String)
    fun engSync()
    fun updateTr()
    fun trLiveApply(kind: String, prevMode: Int, prevDia: String)
    fun curEngDia(): String
    fun syncSessionToEngine()
    fun setSpeedSt(st: Int)
    fun speedNow(): Pipe.Speed
    fun visualScopeChanged()
    fun touchSubs()
    fun visualCountLabel(): String
    fun appliedCount(): Int
    fun clearMarks()
    fun ring(v: View)
    // الدبلجة: المشغّل اللي مش موصّلها بيسيب الافتراضي
    val hasDub: Boolean get() = false
    fun dubActive(): Boolean = false
    fun dubStatus(): String = ""
    fun dubStart() {}
    /** (v2220) مستني «ابدأ الترجمة والدبلجة» */
    val dubAfterTr: Boolean get() = false
    fun dubFreshGo() {}
    fun dubFreshCancel() {}
    fun dubStop() {}
    /** (v2221) يقفل الدبلجة ويسيب الترجمة */
    fun dubOff() {}
    fun dubModeChanged() {}
    fun dubSettings() {}
    fun dubSubs(): Boolean = true
    fun dubSubsToggle() {}
}

/** المحركات المتاحة لكل مسار — قرار واحد لكل المشغّلات */
object TrLanes {
    fun engines(lane: String, tv: Boolean): List<EnginePlug> = try { EngineRegistry.enginesFor(tv).filter { if (lane == TrPure.VISUAL) it.caps.imageIn else TrState.isAudioEngine(it) } } catch (_: Throwable) { emptyList() }
    fun engine(lane: String, tv: Boolean): EnginePlug? = try { if (lane == TrPure.VISUAL) (EngineRegistry.vision()?.plug ?: engines(lane, tv).firstOrNull()) else (EngineRegistry.current().takeIf { TrState.isAudioEngine(it) } ?: engines(lane, tv).firstOrNull()) } catch (_: Throwable) { null }
}

class TrLaneUi(private val host: TrLaneHost) {
    private val act: Activity get() = host.act
    private val th: Theme get() = host.th
    private val ui: Ui get() = host.ui
    private val h = Handler(Looper.getMainLooper())

    fun trShortTr(id: String): String = when (id) { "google" -> "جوجل"; "mlkit" -> "ML Kit"; else -> try { EngineRegistry.byId(id)?.nameAr ?: id } catch (_: Throwable) { id } }

    fun shField(hint: String, value: String): android.widget.EditText = android.widget.EditText(act).apply {
        this.hint = hint; setText(value); setSingleLine(true); textSize = 13f
        setTextColor(Color.WHITE); setHintTextColor(0xFF7F8790.toInt()); layoutDirection = com.tttt.subtitler.I18n.pageDir
        setPadding(ui.dp(12), 0, ui.dp(12), 0); background = ui.box(0x1AFFFFFF, 0x33FFFFFF, 10)
        layoutParams = LinearLayout.LayoutParams(-1, ui.dp(44)).apply { setMargins(ui.dp(4), ui.dp(3), ui.dp(4), ui.dp(3)) }
        host.ring(this)
    }

    fun show(anchor: View, onClosed: (() -> Unit)? = null) {
        host.trAnchor = anchor
        try { if (host.laneDlg?.isShowing == true) { host.laneDlg?.dismiss(); return } } catch (_: Throwable) {}
        if (!host.readyDlgGuard()) return
        lateinit var dlg: android.app.Dialog
        fun closeSheet() { try { dlg.dismiss() } catch (_: Throwable) {} }
        fun paintSave() { try { TrProfile.save() } catch (_: Throwable) {} }
        fun selectEng(kind: String, origin: TrState.Origin = TrState.Origin.USER) {
            if (origin == TrState.Origin.USER && EngineRegistry.current().id == kind) return   // (v1752) نفس المحرك: مفيش كتابة إعدادات ولا إعادة بناء (كل ضغطة كانت ٤٠-٦٠ كتابة)
            TrState.setEngine(kind, origin).let { b -> host.say(b.label() + if (b.caps.audioIn || b.caps.onDevice || b.caps.cloudAsr) " بيفرّغ الصوت" else " 👁 بيقرا من الصورة") }   // (v1711 — مراجع علي ٧) الرسالة حسب نوع المحرك
            host.loadEng(kind)
            if (EngineRegistry.current().caps.dialect.not() && TrProfile.uiMode() == TrProfile.DIA) { TrProfile.setMode(TrProfile.MSA); host.engSync() }
            try { if (!host.engineStarted) host.syncSessionToEngine() else LogStore.add("🔁 المحرك اتبدّل والترجمة شغّالة — التبديل عند البدء الجاي (بوابة البدء بتسأل)") } catch (e: Throwable) { LogStore.err("Player:syncEng", e) }   // (v1711 — مراجع علي ٢) ممنوع هدم جلسة شغّالة من دوسة تاب
            try { host.updateTr() } catch (_: Throwable) {}
            paintSave()
        }
        val A = TrPure.AUDIO; val V = TrPure.VISUAL
        dlg = TrSheetUi.show(act, th.isLight, { again ->
            fun keysRow(plug: EnginePlug): TrRow = TrRow("المفاتيح", if (plug.keysReady()) plug.keys.summary() else "⚠ مفيش مفتاح للمحرك ده",
                onClick = { val miss = try { plug.needKey(act) { h.post { again() } } } catch (_: Throwable) { false }; if (!miss) host.say("🔑 تعديل المفاتيح من «الإعدادات ← المفاتيح»") })
            fun toggleRows(plug: EnginePlug): List<TrRow> = try { if (plug.visualScopes.isNotEmpty()) emptyList() else plug.toggles.map { tg -> TrRow(tg.title, tg.hint, toggle = plug.toggleOn(tg.key), onClick = { plug.setToggle(tg.key, !plug.toggleOn(tg.key)); LogStore.add("🔀 خانة «" + tg.title + "» بقت " + (if (try { plug.toggleOn(tg.key) } catch (_: Throwable) { false }) "☑ شغّالة" else "☐ مقفولة")); again() }) } } catch (_: Throwable) { emptyList() }   // (v1744) التغيير بيتسجّل
            fun choiceRows(plug: EnginePlug): List<TrRow> = try { plug.choices.filter { it.labels.isNotEmpty() }.map { c ->
                val cur = EngineRegistry.choiceValue(c)
                TrRow(c.title, c.labels.joinToString(" · "), c.labels[cur], onClick = { EngineRegistry.setChoice(c.key, (cur + 1) % c.labels.size)?.let { m -> host.say(m) }; again() })
            } } catch (_: Throwable) { emptyList() }
            fun textRows(plug: EnginePlug): List<TrRow> = try { plug.textSettings.filter { plug.textVisible(it.key) }.map { ts ->
                TrRow(ts.title, ts.hint, plug.textVal(ts.key).ifEmpty { ts.placeholder }, onClick = {
                    val dv = GDialog(act); dv.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
                    val bx = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); background = ui.box(th.card, th.border, 18) }
                    bx.addView(ui.text(ts.title, 15f, th.primary, true))
                    val et = shField(ts.placeholder, plug.textVal(ts.key))
                    bx.addView(et, LinearLayout.LayoutParams(-1, -2))
                    bx.addView(ui.text("💾 حفظ", 14f, th.primary, true).apply { gravity = Gravity.CENTER; minHeight = ui.dp(42); setOnClickListener { plug.setText(ts.key, et.text.toString()); dv.dismiss(); again() } }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
                    dv.setContentView(bx); dv.show()
                })
            } } catch (_: Throwable) { emptyList() }
            fun speedRow(plug: EnginePlug): List<TrRow> {
                if (plug.speedPresets.isEmpty() || !SourceMode.startPlan().audio) return emptyList()
                val names = listOf("سريع", "متوازن", "دقيق")
                val cur = when (host.speedNow()) { Pipe.Speed.FAST -> 0; Pipe.Speed.BALANCED -> 1; else -> 2 }
                return listOf(TrRow("السرعة", names.joinToString(" · "), names[cur], onClick = { val n = (cur + 1) % 3; TrState.rememberSpeed(plug.id, n); host.setSpeedSt(n); if (host.engineStarted) host.say("⚖ تغيير السرعة بيبدأ من أول ترجمة جديدة"); again() }))
            }
            fun dialectRow(plug: EnginePlug): List<TrRow> {
                if (!plug.caps.dialect || DubSet.live) return emptyList()
                val ds = listOf("فصحى") + TrProfile.dialects()
                val tx = TrProfile.uiMode() == TrProfile.TX
                val cd = if (TrProfile.uiMode() == TrProfile.DIA) TrProfile.dialect() else "فصحى"
                return listOf(TrRow("اللهجة", ds.joinToString(" · "), if (tx) "—" else cd, onClick = {
                    val dl = ds[(ds.indexOf(cd).coerceAtLeast(0) + 1) % ds.size]
                    TrState.rememberDialect(plug.id, dl); val pd = host.curEngDia(); val pm = TrProfile.uiMode()
                    TrState.applyDialectChoice(dl)
                    host.engSync(); host.updateTr(); host.trLiveApply("dia", pm, pd); paintSave(); again()
                }))
            }
            fun modelRows(plug: EnginePlug): List<TrRow> {
                val out = ArrayList<TrRow>()
                val items = try { plug.localModelItems() } catch (_: Throwable) { emptyList() }
                if (items.isNotEmpty()) {
                    val curM = try { plug.choices.firstOrNull { it.key == "model" }?.let { EngineRegistry.choiceValue(it) } } catch (_: Throwable) { null } ?: -1
                    val (lb, ok) = items.getOrNull(curM) ?: items[0]
                    out.add(TrRow("الموديل", items.joinToString(" · ") { it.first }, lb + (if (ok) " · منزّل" else " · ⬇"), onClick = {
                        val ready = items.withIndex().filter { it.value.second }.map { it.index }
                        if (ready.isEmpty()) { try { KitModelAsk.after = { again() }; if (!plug.needModel(act)) KitModelAsk.after = null } catch (_: Throwable) {} }   // (v1784 — تدقيق 5)
                        else { val nx = ready.firstOrNull { it > curM } ?: ready[0]; EngineRegistry.setChoice("model", nx)?.let { m -> host.say(m) }; again() }
                    }))
                } else if (plug.hasModelChoice) out.add(TrRow("الموديل", "اختيار من قايمة المحرك", try { plug.modelName() } catch (_: Throwable) { "" }, onClick = { closeSheet(); h.post { modelsPick() } }))
                return out
            }
            fun offboardRow(plug: EnginePlug): List<TrRow> =
                if (plug.caps.usesRouter) listOf(TrRow("مترجم التفريغ", "جوجل · جيميناي · ML Kit — لمحرك ده بس", trShortTr(TrRouter.chosen(plug.id)) + (if (TrRouter.hasOwn(plug.id)) "" else " (افتراضي)"), onClick = { closeSheet(); h.post { trTranslatorSheet(plug.id) { h.post { show(anchor, onClosed) } } } })) else emptyList()

            fun vkeysRow(plug: EnginePlug): TrRow = TrRow("المفاتيح", if (plug.vkeysReady()) plug.vkeysSummary() else "⚠ مفيش مفتاح", onClick = { try { plug.addVKey(act) { h.post { again() } } } catch (_: Throwable) {} })
            fun vmodelRow(plug: EnginePlug): List<TrRow> = if (!plug.hasModelChoice) emptyList() else listOf(TrRow("الموديل", "", plug.visualModel().ifEmpty { "زي الصوت" }, onClick = { closeSheet(); h.post { visualModelPick(plug) { h.post { show(anchor, onClosed) } } } }))
            fun laneCard(lane: String): List<TrRow> {   // (v1781 — بطلب علي) الكارت: تشغيل/إيقاف المسار + حالته + إعداداته. البدء وسؤال «كمّل ولا من الأول» بقوا تحت وفي نافذة منبثقة
                val rows = ArrayList<TrRow>()
                val on = TrState.laneOn(lane)
                rows.add(TrRow(if (lane == V) "🖥 الشاشة" else "🎧 الصوت", if (on) (host.laneEngine(lane)?.nameAr ?: "—") else "", toggle = on, onClick = { host.laneToggle(lane, !on); again() }))
                if (!on) return rows
                val live = host.laneRunning(lane) || host.lanePaused(lane)
                if (live) {
                    rows.add(TrRow(if (host.lanePaused(lane)) "⏸ واقفة مؤقتًا" else "● شغّالة", value = if (lane == A) host.trPct.toString() + "%" else host.visualCountLabel()))
                    if (host.laneChangedLive(lane)) rows.add(TrRow("⚠ الإعدادات اتغيّرت", "دوس «طبّق» تحت عشان تتطبّق"))
                    if (host.lanePaused(lane)) rows.add(TrRow("▶ كمّل", onClick = { closeSheet(); h.post { host.laneStart(lane) } }))
                    else rows.add(TrRow("⏸ وقّف مؤقت", onClick = { host.lanePause(lane); again() }))
                    rows.add(TrRow("⏹ إلغاء", onClick = { host.laneStop(lane); again() }))
                }
                rows.add(TrRow("⚙ إعدادات", onClick = { host.laneOpen = lane; again() }))
                return rows
            }
            val anyRun = host.laneRunning(A) || host.laneRunning(V)
            val anyPaused = host.lanePaused(A) || host.lanePaused(V)
            if (host.laneOpen == A) {
                // ===== إعدادات المسار الصوتي =====
                val plug = host.laneEngine(A) ?: EngineRegistry.current()
                val chips = host.laneEngines(A).map { e -> TrChip(e.nameAr, e.id == plug.id) { if (e.id != plug.id) { selectEng(e.id); again() } } }
                val rows = ArrayList<TrRow>()
                if (plug.needsKey) rows.add(keysRow(plug))
                rows.addAll(modelRows(plug)); rows.addAll(speedRow(plug)); rows.addAll(dialectRow(plug)); rows.addAll(choiceRows(plug)); rows.addAll(offboardRow(plug))
                val tx = TrProfile.uiMode() == TrProfile.TX
                rows.add(TrRow("تفريغ بس", "", toggle = tx, onClick = { val pm = TrProfile.uiMode(); val pd = host.curEngDia(); TrProfile.setMode(if (tx) TrProfile.MSA else TrProfile.TX); host.engSync(); host.updateTr(); host.trLiveApply("mode", pm, pd); paintSave(); again() }))
                rows.addAll((if (DubSet.uiDub()) emptyList() else plug.audioToggles).map { tg -> TrRow(tg.title, tg.hint, toggle = plug.toggleOn(tg.key), onClick = { plug.setToggle(tg.key, !plug.toggleOn(tg.key)); LogStore.add("🔀 «" + tg.title + "» بقت " + (if (plug.toggleOn(tg.key)) "☑" else "☐")); again() }) })
                rows.addAll(toggleRows(plug)); rows.addAll(textRows(plug))
                val tl = try { ToolBox.status(plug.id).filter { it.applies } } catch (_: Throwable) { emptyList() }
                val songOn = Cfg.str("songskip", "0") == "1"
                val extra = ArrayList<TrRow>()
                extra.add(TrRow("أدوات ذكية", "", if (tl.isEmpty()) "—" else tl.count { it.ok }.toString() + " من " + tl.size, onClick = { closeSheet(); h.post { trToolsSheet(plug) } }))
                extra.add(TrRow("وضع الأغاني", "", toggle = songOn, onClick = { Cfg.put("songskip", if (songOn) "0" else "1"); again() }))
                if (host.appliedCount() > 0) extra.add(TrRow("( ) شيل الأقواس", "", host.appliedCount().toString(), onClick = { host.clearMarks(); host.touchSubs(); again() }))
                TrPage(title = "🎧 الصوت", chips = chips, cards = listOf(rows, extra), btns = listOf(TrBtn("رجوع", 1) { host.laneOpen = ""; again() }))
            } else if (host.laneOpen == V) {
                // ===== إعدادات المسار البصري =====
                val ve = host.laneEngine(V)
                val chips = host.laneEngines(V).map { e -> TrChip(e.visualLabel, ve != null && e.id == ve.id) { if (ve == null || e.id != ve.id) { TrState.setHyV(e.id); host.say("🖥 " + e.nameAr); host.laneRefreshTitle(); again() } } }
                val rows = ArrayList<TrRow>()
                if (ve != null) {
                    if (ve.visualModes.isNotEmpty()) { val vm = ve.visualMode(); rows.add(TrRow("وضع القراءة", "", ve.visualModes.getOrElse(vm) { "" }, onClick = { ve.setVisualMode((vm + 1) % ve.visualModes.size); again() })) }
                    if (ve.visualScopes.isNotEmpty()) { val vs = ve.visualScope(); rows.add(TrRow("الخيار", "", ve.visualScopes.getOrElse(vs) { "" }, onClick = { val nv = (vs + 1) % ve.visualScopes.size; ve.setVisualScope(nv); LogStore.add("🔀 خيار القراءة البصرية اتغيّر ← " + ve.visualScopes.getOrElse(nv) { "" }); host.visualScopeChanged(); again() })) }
                    rows.add(TrRow("🔥 شكل الهارد سب", if (AssSub.failed) "⚠️ رجعت للرسم القديم: " + AssSub.reason.ifBlank { "سبب غير معروف" } else "سطور ASS جاهزة من libass (تشكيل عربي وظل) — للهارد سب بس", value = if (!AssSub.on()) "مقفول" else if (AssSub.failed) "رجعت للقديم" else "شغّال", onClick = { val nv = if (AssSub.on()) "0" else "1"; Cfg.put("ass_hard", nv); LogStore.add("🔥 شكل الهارد سب (libass): " + (if (nv == "1") "شغّال" else "مقفول")); again() }))   // (v1804)
                    if (ve.needsKey) rows.add(vkeysRow(ve))
                    rows.addAll(vmodelRow(ve))
                    rows.addAll(offboardRow(ve)); rows.addAll(modelRows(ve)); rows.addAll(choiceRows(ve))
                    rows.addAll(toggleRows(ve)); rows.addAll(textRows(ve))
                    val tlV = try { ToolBox.status(ve.id).filter { it.applies && it.key !in ToolBox.AUDIO_ONLY } } catch (_: Throwable) { emptyList() }
                    if (tlV.isNotEmpty()) rows.add(TrRow("أدوات ذكية", "", tlV.count { it.ok }.toString() + " من " + tlV.size, onClick = { closeSheet(); h.post { trToolsSheet(ve, true) } }))
                }
                TrPage(title = "🖥 الشاشة", chips = chips, cards = listOf(rows), btns = listOf(TrBtn("رجوع", 1) { host.laneOpen = ""; again() }))
            } else {
                val needs = listOf(A, V).filter { TrState.laneOn(it) && (!(host.laneRunning(it) || host.lanePaused(it)) || host.laneChangedLive(it)) }
                val anyChg = listOf(A, V).any { TrState.laneOn(it) && host.laneChangedLive(it) }
                val sp = ArrayList<TrBtn>()   // (v1781 — بطلب علي) تحت: «ابدأ» يمين و«إلغاء» شمال، نص ونص
                if (needs.isNotEmpty()) sp.add(TrBtn(if (anyChg) "▶ طبّق" else "▶ ابدأ", 0) { host.laneStartFlow(needs) { closeSheet() } })
                else if (anyRun) sp.add(TrBtn("⏸ وقّف الكل", 1) { for (ln in listOf(A, V)) if (host.laneRunning(ln)) host.lanePause(ln); again() })
                else if (anyPaused) sp.add(TrBtn("▶ كمّل الكل", 0) { closeSheet(); h.post { for (ln in listOf(A, V)) if (host.lanePaused(ln)) host.laneStart(ln) } })
                sp.add(TrBtn(if (anyRun || anyPaused) "إغلاق" else "إلغاء", 1) { closeSheet() })
                val dubMode = host.hasDub && DubSet.uiDub() && !host.dubAfterTr
                val modes = if (!host.hasDub || host.dubAfterTr) emptyList() else listOf(
                    TrChip("📝 ترجمة", !dubMode) { if (dubMode) { if (host.dubActive()) host.dubOff(); DubSet.setUiDub(false); host.dubModeChanged(); again() } },
                    TrChip("🎙 دبلجة", dubMode) { if (!dubMode) { DubSet.setUiDub(true); host.dubModeChanged(); again() } })
                if (dubMode) {
                    val dOn = host.dubActive()
                    val rows = ArrayList<TrRow>()
                    rows.add(TrRow("🎛 تركيباتي", "كل الاختيارات في شاشة واحدة", onClick = { closeSheet(); h.post { MySetups.open(act, th.isLight) } }))
                    rows.add(TrRow("محرك الصوت", "ميكس · Piper · nipponjo · Voca · Gemini", DubSet.ttsName(DubSet.tts()), onClick = { closeSheet(); h.post { host.dubSettings() } }))
                    // (v2239) نوع الدبلجة
                    for ((acc, name, hint) in listOf(Triple(false, "⚡ دبلجة سريعة", "ترجمة جيميناي العادية"), Triple(true, "🎯 دبلجة دقيقة", "جيميناي بمراجعة · أبطأ بكتير وبتستهلك حصة أكتر")))
                        rows.add(TrRow((if (DubSet.accurate() == acc) "✓ " else "") + name, hint, onClick = { DubSet.setAccurate(acc); again() }))
                    if (DubSet.accurate() && EngineRegistry.current().id != GemPlug.id) rows.add(TrRow("⚠ الدقيقة بتشتغل مع جيميناي بس", "غيّر محرك التفريغ لجيميناي"))
                    rows.add(TrRow("إظهار الجمل المكتوبة", "اقفلها لو عايز تسمع بس", toggle = host.dubSubs(), onClick = { host.dubSubsToggle(); again() }))
                    rows.add(TrRow("⚙ أدوات الدبلجة", "التشكيل · الشخصيات · المزامنة", onClick = { closeSheet(); h.post { host.dubSettings() } }))
                    rows.add(TrRow("⚙ مفاتيح ولهجة الترجمة", host.laneEngine(A)?.nameAr ?: "", onClick = { host.laneOpen = A; again() }))
                    if (dOn) rows.add(0, TrRow("● " + host.dubStatus()))
                    val btn = if (dOn) TrBtn("⏹ وقّف الدبلجة", 2) { host.dubStop(); again() } else TrBtn("▶ ابدأ الدبلجة", 0) { closeSheet(); h.post { host.dubStart() } }
                    TrPage(title = "دبلجة", chips = modes, cards = listOf(rows), split = listOf(btn, TrBtn("إغلاق", 1) { closeSheet() }))
                } else if (host.dubAfterTr) {
                    TrPage(title = "ترجمة ودبلجة من الأول", chips = modes, cards = listOf(laneCard(A)), split = listOf(
                        TrBtn("▶ ابدأ الترجمة والدبلجة", 0) { closeSheet(); h.post { host.dubFreshGo() } },
                        TrBtn("إلغاء", 1) { host.dubFreshCancel(); closeSheet() }))
                } else TrPage(title = "الترجمة", chips = modes, cards = listOf(laneCard(A), laneCard(V)), split = sp)
            }
        }, onDismiss = { host.laneOpen = ""; host.laneAskFor = ""; host.laneDlg = null; try { onClosed?.invoke() } catch (_: Throwable) {} }, popup = true)
        host.laneDlg = dlg; host.readyDlg = dlg
    }

    fun trTranslatorSheet(eng: String = "", onDone: () -> Unit) {
        lateinit var dlg: android.app.Dialog
        dlg = TrSheetUi.show(act, th.isLight, { again ->
            val ids = TrRouter.options()
            val cur = TrRouter.chosen(eng)
            val follow = eng.isNotBlank() && !TrRouter.hasOwn(eng)
            val rows0 = ids.map { id ->
                val on = id == cur && !follow
                val v = if (id == "mlkit" && (try { MlKitTr.packReady("ar") } catch (_: Throwable) { false })) "منزّل" else ""
                TrRow((if (on) "✓ " else "") + (when (id) { "google" -> "جوجل ترانسليت"; "mlkit" -> "ML Kit"; else -> trShortTr(id) }), TrRouter.statusNote(id), v,
                    badge = when (id) { "google" -> "G"; "mlkit" -> "ML"; else -> "AI" },
                    badgeColor = when (id) { "google" -> JT.CREAM.toInt(); "mlkit" -> 0xFF2E8B7A.toInt(); else -> JT.TEXT2.toInt() },
                    onClick = { TrRouter.set(id, eng); again() })
            }
            val rows = if (eng.isBlank()) rows0 else listOf(TrRow((if (follow) "✓ " else "") + "↩ زي الافتراضي", "يتبع «مترجم التفريغ الافتراضي» من إعدادات الترجمة (" + trShortTr(TrRouter.chosen()) + ")", "", onClick = { TrRouter.set("", eng); again() })) + rows0
            TrPage(title = "الترجمة بإيه؟", cards = listOf(rows), note = if (eng.isBlank()) "ده الافتراضي لمحركات الجهاز (سينس فويس · قراءة الهاردسب). كل محرك يقدر يختار مترجمه لوحده من إعداداته." else "الاختيار ده للمحرك ده بس.",
                cta = "تم", onCta = { try { dlg.dismiss() } catch (_: Throwable) {} })
        }, onDismiss = { onDone() })
    }

    fun trToolsSheet(plug: EnginePlug, visual: Boolean = false) {
        lateinit var dlg: android.app.Dialog
        dlg = TrSheetUi.show(act, th.isLight, { again ->
            val tl = try { ToolBox.status(plug.id).filter { it.applies && !(visual && it.key in ToolBox.AUDIO_ONLY) } } catch (_: Throwable) { emptyList() }
            TrPage(title = "أدوات ذكية", cards = listOf(tl.map { t ->
                val on = try { ToolBox.toolOn(t.key) } catch (_: Throwable) { null }
                if (on == null) TrRow(t.name, t.useNote, t.state)
                else TrRow(t.name, t.useNote, if (on) "شغّال" else "مقفول", toggle = on, onClick = {
                    try { ToolBox.toolSet(t.key, !on); CheckLog.check(CheckLog.TOPIC_PLAYER, "tool." + t.key, t.name, "تحكم On/Off من شيت المشغّل", if (!on) "اتشغّلت ☑" else "اتقفلت ☐", true) } catch (_: Throwable) {}
                    again()
                })
            }), note = if (tl.isEmpty()) "مفيش أدوات من المركز بتشتغل مع المحرك ده." else "الشيت بيعرض أدوات التفريغ الصوتي بس. اللي مش بتشتغل مع المحرك الحالي مش بتظهر.",
                cta = "تم", ctaOutline = true, onCta = { try { dlg.dismiss() } catch (_: Throwable) {} })
        })
    }

    fun visualModelPick(plug: EnginePlug, back: () -> Unit) {
        val k = try { plug.vkeys().firstOrNull() } catch (_: Throwable) { null }
        if (k == null) { host.say("ضيف مفتاح للشاشة الأول"); back(); return }
        Thread {
            try {
                val sorted = plug.listModels(k)
                act.runOnUiThread {
                    if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                    val cur = plug.visualModel()
                    val ids = listOf("") + sorted.map { it.id }
                    val labels = ids.map { (if (it == cur) "✓ " else "") + (if (it.isEmpty()) "زي الصوت" else it) }.toTypedArray()
                    GAlert(act).setItems(labels) { _, which -> plug.setVisualModel(ids[which]); host.say("🖥 " + (if (ids[which].isEmpty()) "زي الصوت" else ids[which])); back() }
                        .setNegativeButton("إلغاء") { _, _ -> back() }.show()
                }
            } catch (e: Exception) { act.runOnUiThread { host.say("⚠ فشل جلب الموديلات"); back() } }
        }.apply { isDaemon = true }.start()
    }

    fun modelsPick() {
        val plug = EngineRegistry.current()
        if (!plug.hasModelChoice) { Notice.show(act, "المحرك ده مفيهوش اختيار موديل", 2300L); return }
        val k = try { plug.keys.all().filter { it.isNotBlank() }.firstOrNull() } catch (_: Throwable) { null }
        if (k == null) { Notice.show(act, "ضيف مفتاح API الأول", 2300L); return }
        Notice.show(act, "⏳ بجيب الموديلات…", 2300L)
        Thread {
            try {
                val sorted = plug.listModels(k)
                act.runOnUiThread {
                    if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                    if (sorted.isEmpty()) { Notice.show(act, "مفيش موديلات رجعت", 3000L); return@runOnUiThread }
                    val cur = plug.modelName()   // (v1556) getter الموديل الموحّد
                    val labels = sorted.map { (if (it.id == cur) "✓ " else "") + it.id + (if (it.display.isNotEmpty() && it.display != it.id) "\n" + it.display else "") }.toTypedArray()
                    GAlert(act).setTitle("اختار الموديل (${sorted.size}) — بيتطبّق على كل المفاتيح")
                        .setItems(labels) { _, which ->
                            val id = sorted[which].id
                            plug.setModel(id)
                            Notice.show(act, "🤖 الموديل: " + id + " — اتطبّق على كل المفاتيح", 2600L)
                        }
                        .setNegativeButton("إلغاء", null).show()
                }
            } catch (e: Exception) {
                act.runOnUiThread { Notice.show(act, "⚠ فشل جلب الموديلات: " + (e.message ?: "").take(120), 3200L) }
            }
        }.apply { isDaemon = true }.start()
    }
}
