package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.view.View
import android.widget.LinearLayout
import org.json.JSONObject

/** (v2220 — موافقة علي) «تركيباتي»: سطر صغير لكل وظيفة، وحفظ كذا تركيبة. بيكتب في نفس الإعدادات الموجودة بس. */
object MySetups {
    private const val KEY = "my_setups"
    private val VOICES: List<String>
        get() = listOf(DubVoices.MIX, DubVoices.PIPER, DubVoices.NJ, KemeMixTts.ID) +
            DubModels.VARIANTS.map { it.id } + listOf(GeminiTts.LITE, DubSet.TTS_ANDROID)
    private val TASHK = listOf(DubSet.TASHK_CLOUD to "سحابي", DubSet.TASHK_LOCAL to "على الموبايل", DubSet.TASHK_NONE to "من غير")
    private val PRINTS = listOf("wespeaker" to "WeSpeaker", "eres2net" to "ERes2Net", "titanet" to "TitaNet")

    private fun voiceNeed(id: String): List<String> = when {
        id == DubSet.TTS_ANDROID || GeminiTts.isGemini(id) -> emptyList()
        DubVoices.isPool(id) -> DubVoices.need(id)
        id == KemeToneTts.ID -> listOf(DubModels.LIBS_ID, KemeModel.ID)
        id == KemeMixTts.ID -> listOf(DubModels.LIBS_ID, KemeModel.ID, DubModels.MODEL_ID)
        else -> listOf(DubModels.LIBS_ID, DubModels.variant(id).entryId)
    }

    /** الموديلات الناقصة للاختيارات الحالية */
    private fun missing(): List<String> {
        val need = ArrayList<String>()
        need.addAll(voiceNeed(DubSet.tts()))
        if (DubSet.tashkeel() == DubSet.TASHK_LOCAL) need.addAll(listOf(DubModels.LIBS_ID, DubTkModel.ID))
        if (DubSet.diar()) need.addAll(listOf(SensePlug.LIBS_ID, ToolBox.DIA_ID, ToolBox.diaEmbId(ToolBox.diaEmbChosen())))
        if (DubSet.sep() == DubSet.SEP_MODEL) need.addAll(listOf(SensePlug.LIBS_ID, KaraokeTool.KARA_ID))
        return need.distinct().filter { !ModelDl.isReady(it) }
    }

    private fun snapshot(): JSONObject {
        val e = EngineRegistry.current()
        return JSONObject().put("engine", e.id).put("router", TrRouter.chosen(e.id))
            .put("mode", DubSet.mode()).put("tashk", DubSet.tashkeel()).put("tts", DubSet.tts()).put("diar", DubSet.diar())
            .put("print", ToolBox.diaEmbChosen()).put("sep", DubSet.sep())
    }

    private fun applySetup(o: JSONObject) {
        val eng = o.optString("engine")
        if (EngineRegistry.byId(eng) != null) {
            TrState.setEngine(eng, TrState.Origin.USER)
            if (EngineRegistry.current().caps.usesRouter) TrRouter.set(o.optString("router", "google"), eng)
        }
        DubSet.setMode(o.optString("mode", DubSet.MODE_ONLINE))
        DubSet.setTashkeel(o.optString("tashk", DubSet.TASHK_CLOUD))
        DubSet.setTts(o.optString("tts", DubSet.TTS_TINY))
        DubSet.setDiar(o.optBoolean("diar", true))
        ToolBox.setDiaEmb(o.optString("print", "wespeaker"))
        DubSet.setSep(o.optString("sep", DubSet.SEP_DUCK))
    }

    private fun saved(): JSONObject = try { JSONObject(Cfg.str(KEY, "{}").ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }

    private fun pick(act: Activity, title: String, ids: List<String>, names: List<String>, cur: String, done: (String) -> Unit) {
        GAlert(act).setTitle(title)
            .setSingleChoiceItems(names.toTypedArray(), ids.indexOf(cur)) { d, i -> d.dismiss(); done(ids[i]) }
            .setNegativeButton("إلغاء", null).show()
    }

    fun open(act: Activity, light: Boolean) {
        try { DubModels.attach() } catch (_: Throwable) {}
        lateinit var dlg: Dialog
        val build: (() -> Unit) -> TrPage = { again ->
            val e = EngineRegistry.current()
            val top = ArrayList<TrRow>()
            top.add(TrRow("التفريغ والترجمة", value = e.nameAr, onClick = {
                val l = EngineRegistry.enginesFor(DeviceUi.isTv(act))
                pick(act, "التفريغ والترجمة", l.map { it.id }, l.map { it.nameAr + (if (it.caps.onDevice) " · على الموبايل" else " · بالنت") }, e.id) { TrState.setEngine(it, TrState.Origin.USER); again() }
            }))
            if (e.caps.usesRouter) top.add(TrRow("مترجم التفريغ", value = TrRouter.label(TrRouter.chosen(e.id)), onClick = {
                val l = TrRouter.options()
                pick(act, "مترجم التفريغ", l, l.map { TrRouter.label(it) }, TrRouter.chosen(e.id)) { TrRouter.set(it, e.id); again() }
            }))

            val dub = ArrayList<TrRow>()
            dub.add(TrRow("صوت الدبلجة", value = DubSet.ttsName(DubSet.tts()), onClick = {
                val l = VOICES
                pick(act, "صوت الدبلجة", l, l.map { id ->
                    DubSet.ttsName(id) + (if (GeminiTts.isGemini(id)) " · بالنت" else if (voiceNeed(id).all { ModelDl.isReady(it) }) " · جاهز" else " · ⬇")
                }, DubSet.tts()) { DubSet.setTts(it); again() }
            }))
            dub.add(TrRow("التشكيل", value = TASHK.firstOrNull { it.first == DubSet.tashkeel() }?.second ?: "", onClick = {
                pick(act, "التشكيل", TASHK.map { it.first }, TASHK.map { it.second }, DubSet.tashkeel()) { DubSet.setTashkeel(it); again() }
            }))
            dub.add(TrRow("تحديد المتكلمين", toggle = DubSet.diar(), onClick = { DubSet.setDiar(!DubSet.diar()); again() }))
            if (DubSet.diar()) dub.add(TrRow("بصمة الصوت", value = PRINTS.firstOrNull { it.first == ToolBox.diaEmbChosen() }?.second ?: "", onClick = {
                pick(act, "بصمة الصوت", PRINTS.map { it.first }, PRINTS.map { it.second + (if (ModelDl.isReady(ToolBox.diaEmbId(it.first))) " · جاهز" else " · ⬇") }, ToolBox.diaEmbChosen()) { ToolBox.setDiaEmb(it); again() }
            }))
            dub.add(TrRow("فصل صوت الكلام", toggle = DubSet.sep() == DubSet.SEP_MODEL, onClick = { DubSet.setSep(if (DubSet.sep() == DubSet.SEP_MODEL) DubSet.SEP_DUCK else DubSet.SEP_MODEL); again() }))
            dub.add(TrRow("دبلجة من غير نت", toggle = DubSet.offline(), onClick = { DubSet.setMode(if (DubSet.offline()) DubSet.MODE_ONLINE else DubSet.MODE_OFFLINE); again() }))
            val need = missing()
            if (need.isNotEmpty()) dub.add(TrRow("⬇ نزّل الناقص", value = need.size.toString(), onClick = {
                KitModelAsk.after = { act.runOnUiThread { again() } }
                if (!KitModelAsk.ask(act, "تركيبتي", need)) KitModelAsk.after = null
            }))

            val mine = ArrayList<TrRow>()
            val all = saved()
            val now = snapshot().toString()
            for (name in all.keys().asSequence().toList().sorted()) {
                val o = all.optJSONObject(name) ?: continue
                o.remove("style")   // تركيبات قديمة كان فيها لهجة
                mine.add(TrRow(name, value = if (o.toString() == now) "✓" else "", onClick = {
                    GAlert(act).setTitle(name)
                        .setPositiveButton("استخدمها") { _, _ -> applySetup(o); again() }
                        .setNegativeButton("امسحها") { _, _ -> val s = saved(); s.remove(name); Cfg.put(KEY, s.toString()); again() }
                        .setNeutralButton("إلغاء", null).show()
                }))
            }
            mine.add(TrRow("💾 احفظ الحالية", onClick = {
                val et = android.widget.EditText(act).apply { hint = "اسم التركيبة"; setSingleLine(true) }
                GAlert(act).setTitle("احفظ تركيبتي").setView(et)
                    .setPositiveButton("حفظ") { _, _ ->
                        val n = et.text.toString().trim()
                        if (n.isNotEmpty()) { val s = saved(); s.put(n, snapshot()); Cfg.put(KEY, s.toString()); again() }
                    }
                    .setNegativeButton("إلغاء", null).show()
            }))
            TrPage(title = "🎛 تركيباتي", cards = listOf(top, dub, mine), split = listOf(TrBtn("إغلاق", 1) { try { dlg.dismiss() } catch (_: Throwable) {} }))
        }
        dlg = if (Design.isNeo() && !TvFocus.onCtx(act)) showNeo(act, build) else TrSheetUi.show(act, light, build, popup = true)
    }

    /** نيو: نفس الصفوف بكروت الثيم، كل مجموعة تحت عنوانها */
    private fun showNeo(act: Activity, build: (() -> Unit) -> TrPage): Dialog {
        val th = Themes.current(); val ui = Ui(act, th)
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir
            setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18))
        }
        fun add(v: View, top: Int = 8) = col.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(top) })
        lateinit var again: () -> Unit
        again = {
            try {
                val page = build(again)
                col.removeAllViews()
                add(JbUi.title(ui, th, page.title), 0)
                val heads = listOf("الترجمة", "الدبلجة", "تركيباتي المحفوظة")
                page.cards.forEachIndexed { i, rows ->
                    add(ui.text(heads.getOrElse(i) { "" }, 13f, th.muted, true), 14)
                    for (r in rows) {
                        val sub = r.toggle?.let { if (it) "شغّال" else "مقفول" } ?: r.value
                        add(JbUi.row(act, ui, th, r.title, sub, r.toggle == true || r.value == "✓", r.onClick))
                    }
                }
                page.split.forEachIndexed { i, b -> add(JbUi.action(act, ui, th, b.label, false) { b.onClick() }, if (i == 0) 14 else 8) }
            } catch (e: Throwable) { LogStore.err("MySetups:neo", e) }
        }
        again()
        return JbSheet.show(act, col)
    }
}
