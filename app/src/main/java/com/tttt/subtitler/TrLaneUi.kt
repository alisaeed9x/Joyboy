package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

/** (v2137) اللي بيختلف من مشغّل للتاني بس. شكل الشيت وقوايمه في TrLaneUi ومشترك */
interface TrLaneHost {
    val act: Activity
    val lanes: List<String>
    val engineStarted: Boolean
    val trPct: Int
    val visCount: Int
    fun laneRunning(lane: String): Boolean
    fun lanePaused(lane: String): Boolean
    fun laneChangedLive(lane: String): Boolean
    fun laneHasOld(lane: String): Boolean
    fun laneToggle(lane: String, on: Boolean)
    fun laneStart(lane: String, fresh: Boolean, keepAudio: Boolean)
    fun lanePause(lane: String)
    fun laneStop(lane: String, then: (() -> Unit)?)
    fun markSnap(lane: String) {}
    fun positionMs(): Long
    fun refreshTitle() {}
    fun updateTr() {}
    fun engSync() {}
    fun curEngDia(): String = ""
    fun liveApply(kind: String, prevMode: Int, prevDia: String) {}
    fun loadEng(id: String) { TrState.loadEngineMemory(id) }
    fun syncSession() {}
    fun setSpeed(st: Int) { TrState.setSpeedLive(st); try { TrProfile.save() } catch (_: Throwable) {} }
    fun visualScopeChanged() {}
    fun marks(): Int = 0
    fun clearMarks() {}
    fun canOpen(): Boolean = true
    fun opened(dlg: android.app.Dialog) {}
    fun ring(v: View) {}
}

/** (v2137) شيت الترجمة وقوايمه الفرعية — نسخة واحدة لكل المشغّلات */
class TrLaneUi(private val host: TrLaneHost) {
    private val act: Activity get() = host.act
    private val th: Theme get() = Themes.current()
    private val ui: Ui get() = Ui(act, th)
    private val h = Handler(Looper.getMainLooper())
    private var laneAskFor = ""
    private var laneOpen = ""
    private var laneDlg: android.app.Dialog? = null

    companion object {
        fun engines(a: Activity, lane: String): List<EnginePlug> = try { EngineRegistry.enginesFor(DeviceUi.isTv(a)).filter { if (lane == TrPure.VISUAL) it.caps.imageIn else TrState.isAudioEngine(it) } } catch (_: Throwable) { emptyList() }
        fun engine(a: Activity, lane: String): EnginePlug? = try { if (lane == TrPure.VISUAL) (EngineRegistry.vision()?.plug ?: engines(a, lane).firstOrNull()) else (EngineRegistry.current().takeIf { TrState.isAudioEngine(it) } ?: engines(a, lane).firstOrNull()) } catch (_: Throwable) { null }
        fun shortTr(id: String): String = when (id) { "google" -> "جوجل"; "mlkit" -> "ML Kit"; else -> try { EngineRegistry.byId(id)?.nameAr ?: id } catch (_: Throwable) { id } }
    }

    private fun fmtMs(ms: Long): String = String.format("%02d:%02d:%02d", ms / 3600000, ms / 60000 % 60, ms / 1000 % 60)
    private val engineStarted: Boolean get() = host.engineStarted
    private val trPct: Int get() = host.trPct
    private fun say(m: String) { act.runOnUiThread { Notice.show(act, m, 2300L) } }
    private fun laneEngines(lane: String): List<EnginePlug> = engines(act, lane)
    private fun laneEngine(lane: String): EnginePlug? = engine(act, lane)
    private fun trShortTr(id: String): String = shortTr(id)
    private fun laneRunning(lane: String): Boolean = host.laneRunning(lane)
    private fun lanePaused(lane: String): Boolean = host.lanePaused(lane)
    private fun laneChangedLive(lane: String): Boolean = host.laneChangedLive(lane)
    private fun laneHasOld(lane: String): Boolean = host.laneHasOld(lane)
    private fun laneToggle(lane: String, on: Boolean) { host.laneToggle(lane, on) }
    private fun laneStart(lane: String, fresh: Boolean = false, keepAudio: Boolean = false) { host.laneStart(lane, fresh, keepAudio) }
    private fun lanePause(lane: String) { host.lanePause(lane) }
    private fun laneStop(lane: String, then: (() -> Unit)? = null) { host.laneStop(lane, then) }
    private fun laneRefreshTitle() { host.refreshTitle() }
    private fun updateTr() { host.updateTr() }
    private fun engSync() { host.engSync() }
    private fun curEngDia(): String = host.curEngDia()
    private fun trLiveApply(kind: String, prevMode: Int, prevDia: String = "") { host.liveApply(kind, prevMode, prevDia) }
    private fun loadEng(k: String) { host.loadEng(k) }
    private fun syncSessionToEngine() { host.syncSession() }
    private fun speedNow(): Pipe.Speed = try { Pipe.speedOf(EngineRegistry.cfg().bool("fastmode", false), EngineRegistry.cfg().bool("tr_bal", false)) } catch (_: Throwable) { Pipe.Speed.BALANCED }
    private fun setSpeedSt(st: Int) { host.setSpeed(st) }
    private fun visualScopeChanged() { host.visualScopeChanged() }

    /** (v1781 — بطلب علي) «ابدأ» من تحت: لو في ترجمة قديمة أو الفيديو مش في الأول بيسأل في نافذة منبثقة (كمّل / من الأول) لكل مسار، وبعدين بيبدأ */
    private fun laneStartFlow(lanes: List<String>, closeMain: () -> Unit) {
        val pos0 = try { host.positionMs() } catch (_: Throwable) { 0L }
        val ask = lanes.filter { laneChangedLive(it) || laneHasOld(it) || pos0 > 5_000L }
        fun go(fresh: Map<String, Boolean>) {
            val both = lanes.size > 1
            for ((k, ln) in lanes.withIndex()) {
                val fr = fresh[ln] == true
                val run: () -> Unit = {
                    if (laneChangedLive(ln)) { if (fr) laneStop(ln) { if (!act.isFinishing && !act.isDestroyed) laneStart(ln, true, both) } else host.markSnap(ln) }   // (v1784 — تدقيق 1) الابدأ بعد ما الإلغاء يخلص فعلًا مش قبله
                    else laneStart(ln, fr, both)
                }
                if (k == 0) run() else h.postDelayed({ if (!act.isFinishing && !act.isDestroyed) run() else LogStore.add("🚦 طبّق: اتخطّت إعادة تشغيل المسار التاني — المشغل اتقفل") }, 700L * k)   // (v1784 — تدقيق 9)
            }
        }
        if (ask.isEmpty()) { closeMain(); h.post { go(emptyMap()) }; return }
        val sel = HashMap<String, Boolean>()
        lateinit var pd: android.app.Dialog
        pd = TrSheetUi.show(act, th.isLight, { again ->
            val cards = ArrayList<List<TrRow>>()
            for (ln in ask) {
                val fr = sel[ln] == true
                val chg = laneChangedLive(ln)
                val rows = ArrayList<TrRow>()
                rows.add(TrRow((if (ln == TrPure.VISUAL) "🖥 الشاشة" else "🎧 الصوت") + " — " + (laneEngine(ln)?.nameAr ?: "—"), if (chg) "الإعدادات اتغيّرت وهي شغّالة" else "", head = true))
                rows.add(TrRow(if (chg) "كمّل زي ما هو" else "▶ كمّل", if (ln == TrPure.VISUAL) "من مكان التشغيل " + fmtMs(pos0) + " — اللي اتقرا قبل كده بيتخطّى" else "من أول جزء ناقص — اللي اتترجم قبل كده بيتخطّى", if (!fr) "✓" else "", onClick = { sel[ln] = false; again() }))
                rows.add(TrRow(if (chg) "🔁 طبّق من الأول" else "🔁 من الأول", if (ln == TrPure.VISUAL) "يمسح نتايج الشاشة ويبدأ من مكان التشغيل " + fmtMs(pos0) else "القديم بيتحفظ في 🗂 وبيبدأ من 00:00", if (fr) "✓" else "", onClick = { sel[ln] = true; again() }))
                cards.add(rows)
            }
            TrPage(title = "ابدأ الترجمة", sub = "الفيديو واقف عند " + fmtMs(pos0), cards = cards, split = listOf(
                TrBtn("▶ ابدأ", 0) { val snap = HashMap(sel); try { pd.dismiss() } catch (_: Throwable) {}; closeMain(); h.post { go(snap) } },
                TrBtn("إلغاء", 1) { try { pd.dismiss() } catch (_: Throwable) {} }))
        }, popup = true)
    }

    /** موديل المسار البصري: قايمة موديلات المحرك بمفتاح البصري ← «زي الصوت» أو موديل منفصل (نافذة في نص الشاشة) */
    private fun visualModelPick(plug: EnginePlug, back: () -> Unit) {
        val k = try { plug.vkeys().firstOrNull() } catch (_: Throwable) { null }
        if (k == null) { say("ضيف مفتاح للشاشة الأول"); back(); return }
        Thread {
            try {
                val sorted = plug.listModels(k)
                act.runOnUiThread {
                    if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                    val cur = plug.visualModel()
                    val ids = listOf("") + sorted.map { it.id }
                    val labels = ids.map { (if (it == cur) "✓ " else "") + (if (it.isEmpty()) "زي الصوت" else it) }.toTypedArray()
                    GAlert(act).setItems(labels) { _, which -> plug.setVisualModel(ids[which]); say("🖥 " + (if (ids[which].isEmpty()) "زي الصوت" else ids[which])); back() }
                        .setNegativeButton("إلغاء") { _, _ -> back() }.show()
                }
            } catch (e: Exception) { act.runOnUiThread { say("⚠ فشل جلب الموديلات"); back() } }
        }.apply { isDaemon = true }.start()
    }

    fun show(onClosed: (() -> Unit)? = null) {
        try { if (laneDlg?.isShowing == true) { laneDlg?.dismiss(); return } } catch (_: Throwable) {}
        if (!host.canOpen()) return
        lateinit var dlg: android.app.Dialog
        fun closeSheet() { try { dlg.dismiss() } catch (_: Throwable) {} }
        fun paintSave() { try { TrProfile.save() } catch (_: Throwable) {} }
        fun selectEng(kind: String, origin: TrState.Origin = TrState.Origin.USER) {
            if (origin == TrState.Origin.USER && EngineRegistry.current().id == kind) return   // (v1752) نفس المحرك: مفيش كتابة إعدادات ولا إعادة بناء (كل ضغطة كانت ٤٠-٦٠ كتابة)
            TrState.setEngine(kind, origin).let { b -> say(b.label() + if (b.caps.audioIn || b.caps.onDevice || b.caps.cloudAsr) " بيفرّغ الصوت" else " 👁 بيقرا من الصورة") }   // (v1711 — مراجع علي ٧) الرسالة حسب نوع المحرك
            loadEng(kind)
            if (EngineRegistry.current().caps.dialect.not() && TrProfile.uiMode() == TrProfile.DIA) { TrProfile.setMode(TrProfile.MSA); engSync() }
            try { if (!engineStarted) syncSessionToEngine() else LogStore.add("🔁 المحرك اتبدّل والترجمة شغّالة — التبديل عند البدء الجاي (بوابة البدء بتسأل)") } catch (e: Throwable) { LogStore.err("Player:syncEng", e) }   // (v1711 — مراجع علي ٢) ممنوع هدم جلسة شغّالة من دوسة تاب
            try { updateTr() } catch (_: Throwable) {}
            paintSave()
        }
        val A = TrPure.AUDIO; val V = TrPure.VISUAL
        dlg = TrSheetUi.show(act, th.isLight, { again ->
            fun keysRow(plug: EnginePlug): TrRow = TrRow("المفاتيح", if (plug.keysReady()) plug.keys.summary() else "⚠ مفيش مفتاح للمحرك ده",
                onClick = { val miss = try { plug.needKey(act) { h.post { again() } } } catch (_: Throwable) { false }; if (!miss) say("🔑 تعديل المفاتيح من «الإعدادات ← المفاتيح»") })
            fun toggleRows(plug: EnginePlug): List<TrRow> = try { if (plug.visualScopes.isNotEmpty()) emptyList() else plug.toggles.map { tg -> TrRow(tg.title, tg.hint, toggle = plug.toggleOn(tg.key), onClick = { plug.setToggle(tg.key, !plug.toggleOn(tg.key)); LogStore.add("🔀 خانة «" + tg.title + "» بقت " + (if (try { plug.toggleOn(tg.key) } catch (_: Throwable) { false }) "☑ شغّالة" else "☐ مقفولة")); again() }) } } catch (_: Throwable) { emptyList() }   // (v1744) التغيير بيتسجّل
            fun choiceRows(plug: EnginePlug): List<TrRow> = try { plug.choices.filter { it.labels.isNotEmpty() }.map { c ->
                val cur = EngineRegistry.choiceValue(c)
                TrRow(c.title, c.labels.joinToString(" · "), c.labels[cur], onClick = { EngineRegistry.setChoice(c.key, (cur + 1) % c.labels.size)?.let { m -> say(m) }; again() })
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
                val cur = when (speedNow()) { Pipe.Speed.FAST -> 0; Pipe.Speed.BALANCED -> 1; else -> 2 }
                return listOf(TrRow("السرعة", names.joinToString(" · "), names[cur], onClick = { val n = (cur + 1) % 3; TrState.rememberSpeed(plug.id, n); setSpeedSt(n); if (engineStarted) say("⚖ تغيير السرعة بيبدأ من أول ترجمة جديدة"); again() }))
            }
            fun dialectRow(plug: EnginePlug): List<TrRow> {
                if (!plug.caps.dialect) return emptyList()
                val ds = listOf("فصحى") + TrProfile.dialects()
                val tx = TrProfile.uiMode() == TrProfile.TX
                val cd = if (TrProfile.uiMode() == TrProfile.DIA) TrProfile.dialect() else "فصحى"
                return listOf(TrRow("اللهجة", ds.joinToString(" · "), if (tx) "—" else cd, onClick = {
                    val dl = ds[(ds.indexOf(cd).coerceAtLeast(0) + 1) % ds.size]
                    TrState.rememberDialect(plug.id, dl); val pd = curEngDia(); val pm = TrProfile.uiMode()
                    TrState.applyDialectChoice(dl)
                    engSync(); updateTr(); trLiveApply("dia", pm, pd); paintSave(); again()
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
                        else { val nx = ready.firstOrNull { it > curM } ?: ready[0]; EngineRegistry.setChoice("model", nx)?.let { m -> say(m) }; again() }
                    }))
                } else if (plug.hasModelChoice) out.add(TrRow("الموديل", "اختيار من قايمة المحرك", try { plug.modelName() } catch (_: Throwable) { "" }, onClick = { closeSheet(); h.post { modelsPick() } }))
                return out
            }
            fun offboardRow(plug: EnginePlug): List<TrRow> =
                if (plug.caps.usesRouter) listOf(TrRow("مترجم التفريغ", "جوجل · جيميناي · ML Kit — لمحرك ده بس", trShortTr(TrRouter.chosen(plug.id)) + (if (TrRouter.hasOwn(plug.id)) "" else " (افتراضي)"), onClick = { closeSheet(); h.post { trTranslatorSheet(plug.id) { h.post { show(onClosed) } } } })) else emptyList()

            fun vkeysRow(plug: EnginePlug): TrRow = TrRow("المفاتيح", if (plug.vkeysReady()) plug.vkeysSummary() else "⚠ مفيش مفتاح", onClick = { try { plug.addVKey(act) { h.post { again() } } } catch (_: Throwable) {} })
            fun vmodelRow(plug: EnginePlug): List<TrRow> = if (!plug.hasModelChoice) emptyList() else listOf(TrRow("الموديل", "", plug.visualModel().ifEmpty { "زي الصوت" }, onClick = { closeSheet(); h.post { visualModelPick(plug) { h.post { show(onClosed) } } } }))
            fun laneCard(lane: String): List<TrRow> {   // (v1781 — بطلب علي) الكارت: تشغيل/إيقاف المسار + حالته + إعداداته. البدء وسؤال «كمّل ولا من الأول» بقوا تحت وفي نافذة منبثقة
                val rows = ArrayList<TrRow>()
                val on = TrState.laneOn(lane)
                rows.add(TrRow(if (lane == V) "🖥 الشاشة" else "🎧 الصوت", if (on) (laneEngine(lane)?.nameAr ?: "—") else "", toggle = on, onClick = { laneToggle(lane, !on); again() }))
                if (!on) return rows
                val live = laneRunning(lane) || lanePaused(lane)
                if (live) {
                    rows.add(TrRow(if (lanePaused(lane)) "⏸ واقفة مؤقتًا" else "● شغّالة", value = if (lane == A) trPct.toString() + "%" else (try { host.visCount.toString() + " نص" } catch (_: Throwable) { "" })))
                    if (laneChangedLive(lane)) rows.add(TrRow("⚠ الإعدادات اتغيّرت", "دوس «طبّق» تحت عشان تتطبّق"))
                    if (lanePaused(lane)) rows.add(TrRow("▶ كمّل", onClick = { closeSheet(); h.post { laneStart(lane) } }))
                    else rows.add(TrRow("⏸ وقّف مؤقت", onClick = { lanePause(lane); again() }))
                    rows.add(TrRow("⏹ إلغاء", onClick = { laneStop(lane); again() }))
                }
                rows.add(TrRow("⚙ إعدادات", onClick = { laneOpen = lane; again() }))
                return rows
            }
            val anyRun = laneRunning(A) || laneRunning(V)
            val anyPaused = lanePaused(A) || lanePaused(V)
            if (laneOpen == A) {
                // ===== إعدادات المسار الصوتي =====
                val plug = laneEngine(A) ?: EngineRegistry.current()
                val chips = laneEngines(A).map { e -> TrChip(e.nameAr, e.id == plug.id) { if (e.id != plug.id) { selectEng(e.id); again() } } }
                val rows = ArrayList<TrRow>()
                if (plug.needsKey) rows.add(keysRow(plug))
                rows.addAll(modelRows(plug)); rows.addAll(speedRow(plug)); rows.addAll(dialectRow(plug)); rows.addAll(choiceRows(plug)); rows.addAll(offboardRow(plug))
                val tx = TrProfile.uiMode() == TrProfile.TX
                rows.add(TrRow("تفريغ بس", "", toggle = tx, onClick = { val pm = TrProfile.uiMode(); val pd = curEngDia(); TrProfile.setMode(if (tx) TrProfile.MSA else TrProfile.TX); engSync(); updateTr(); trLiveApply("mode", pm, pd); paintSave(); again() }))
                rows.addAll(toggleRows(plug)); rows.addAll(textRows(plug))
                val tl = try { ToolBox.status(plug.id).filter { it.applies } } catch (_: Throwable) { emptyList() }
                val songOn = Cfg.str("songskip", "0") == "1"
                val extra = ArrayList<TrRow>()
                extra.add(TrRow("أدوات ذكية", "", if (tl.isEmpty()) "—" else tl.count { it.ok }.toString() + " من " + tl.size, onClick = { closeSheet(); h.post { trToolsSheet(plug) } }))
                extra.add(TrRow("وضع الأغاني", "", toggle = songOn, onClick = { Cfg.put("songskip", if (songOn) "0" else "1"); again() }))
                if (host.marks() > 0) extra.add(TrRow("( ) شيل الأقواس", "", host.marks().toString(), onClick = { host.clearMarks(); again() }))
                TrPage(title = "🎧 الصوت", chips = chips, cards = listOf(rows, extra), btns = listOf(TrBtn("رجوع", 1) { laneOpen = ""; again() }))
            } else if (laneOpen == V) {
                // ===== إعدادات المسار البصري =====
                val ve = laneEngine(V)
                val chips = laneEngines(V).map { e -> TrChip(e.visualLabel, ve != null && e.id == ve.id) { if (ve == null || e.id != ve.id) { TrState.setHyV(e.id); say("🖥 " + e.nameAr); laneRefreshTitle(); again() } } }
                val rows = ArrayList<TrRow>()
                if (ve != null) {
                    if (ve.visualModes.isNotEmpty()) { val vm = ve.visualMode(); rows.add(TrRow("وضع القراءة", "", ve.visualModes.getOrElse(vm) { "" }, onClick = { ve.setVisualMode((vm + 1) % ve.visualModes.size); again() })) }
                    if (ve.visualScopes.isNotEmpty()) { val vs = ve.visualScope(); rows.add(TrRow("الخيار", "", ve.visualScopes.getOrElse(vs) { "" }, onClick = { val nv = (vs + 1) % ve.visualScopes.size; ve.setVisualScope(nv); LogStore.add("🔀 خيار القراءة البصرية اتغيّر ← " + ve.visualScopes.getOrElse(nv) { "" }); visualScopeChanged(); again() })) }
                    rows.add(TrRow("🔥 شكل الهارد سب", if (AssSub.failed) "⚠️ رجعت للرسم القديم: " + AssSub.reason.ifBlank { "سبب غير معروف" } else "سطور ASS جاهزة من libass (تشكيل عربي وظل) — للهارد سب بس", value = if (!AssSub.on()) "مقفول" else if (AssSub.failed) "رجعت للقديم" else "شغّال", onClick = { val nv = if (AssSub.on()) "0" else "1"; Cfg.put("ass_hard", nv); LogStore.add("🔥 شكل الهارد سب (libass): " + (if (nv == "1") "شغّال" else "مقفول")); again() }))   // (v1804)
                    if (ve.needsKey) rows.add(vkeysRow(ve))
                    rows.addAll(vmodelRow(ve))
                    rows.addAll(offboardRow(ve)); rows.addAll(modelRows(ve)); rows.addAll(choiceRows(ve))
                    rows.addAll(toggleRows(ve)); rows.addAll(textRows(ve))
                    val tlV = try { ToolBox.status(ve.id).filter { it.applies && it.key !in ToolBox.AUDIO_ONLY } } catch (_: Throwable) { emptyList() }
                    if (tlV.isNotEmpty()) rows.add(TrRow("أدوات ذكية", "", tlV.count { it.ok }.toString() + " من " + tlV.size, onClick = { closeSheet(); h.post { trToolsSheet(ve, true) } }))
                }
                TrPage(title = "🖥 الشاشة", chips = chips, cards = listOf(rows), btns = listOf(TrBtn("رجوع", 1) { laneOpen = ""; again() }))
            } else {
                val needs = listOf(A, V).filter { TrState.laneOn(it) && (!(laneRunning(it) || lanePaused(it)) || laneChangedLive(it)) }
                val anyChg = listOf(A, V).any { TrState.laneOn(it) && laneChangedLive(it) }
                val sp = ArrayList<TrBtn>()   // (v1781 — بطلب علي) تحت: «ابدأ» يمين و«إلغاء» شمال، نص ونص
                if (needs.isNotEmpty()) sp.add(TrBtn(if (anyChg) "▶ طبّق" else "▶ ابدأ", 0) { laneStartFlow(needs) { closeSheet() } })
                else if (anyRun) sp.add(TrBtn("⏸ وقّف الكل", 1) { for (ln in listOf(A, V)) if (laneRunning(ln)) lanePause(ln); again() })
                else if (anyPaused) sp.add(TrBtn("▶ كمّل الكل", 0) { closeSheet(); h.post { for (ln in listOf(A, V)) if (lanePaused(ln)) laneStart(ln) } })
                sp.add(TrBtn(if (anyRun || anyPaused) "إغلاق" else "إلغاء", 1) { closeSheet() })
                TrPage(title = "الترجمة", cards = host.lanes.map { laneCard(it) }, split = sp)
            }
        }, onDismiss = { laneOpen = ""; laneAskFor = ""; laneDlg = null; try { onClosed?.invoke() } catch (_: Throwable) {} }, popup = true)
        laneDlg = dlg; host.opened(dlg)
    }

    private fun shField(hint: String, value: String): android.widget.EditText = android.widget.EditText(act).apply {
        this.hint = hint; setText(value); setSingleLine(true); textSize = 13f
        setTextColor(Color.WHITE); setHintTextColor(0xFF7F8790.toInt()); layoutDirection = com.tttt.subtitler.I18n.pageDir
        setPadding(ui.dp(12), 0, ui.dp(12), 0); background = ui.box(0x1AFFFFFF, 0x33FFFFFF, 10)
        layoutParams = LinearLayout.LayoutParams(-1, ui.dp(44)).apply { setMargins(ui.dp(4), ui.dp(3), ui.dp(4), ui.dp(3)) }
        host.ring(this)   // (v749)
    }

    /** صفحة 7: اختيار مصدر الترجمة الموحّد — بيتبني من TrRouter؛ نفس الاختيار بيتكرر في كل مكان فيه مترجم */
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

    /** صفحة 10: أدوات ذكية — بس اللي بتشتغل مع المحرك المختار */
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

    /** (v1320) جلب موديلات المفتاح من جوجل واختيار واحد بيتطبّق على كل المفاتيح — نفس زرار الإعدادات (تغيير يدوي بس، مفيش fallback) */
    private fun modelsPick() {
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
