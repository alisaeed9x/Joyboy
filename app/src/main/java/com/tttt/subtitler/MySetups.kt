package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import org.json.JSONObject

/** (v2220 — موافقة علي) «تركيباتي»: سطر صغير لكل وظيفة، وحفظ كذا تركيبة. بيكتب في نفس الإعدادات الموجودة بس. */
object MySetups {
    private const val KEY = "my_setups"
    private val VOICES: List<String>
        get() = listOf(KemeToneTts.ID, KemeMixTts.ID, SupertonicTts.FAST_ID, SupertonicTts.ID, FastPitchTts.ID) +
            DubModels.VARIANTS.map { it.id } + listOf(GeminiTts.LITE, GeminiTts.FULL, DubSet.TTS_ANDROID)
    private val TASHK = listOf(DubSet.TASHK_CLOUD to "سحابي", DubSet.TASHK_LOCAL to "على الموبايل", DubSet.TASHK_NONE to "من غير")
    private val PRINTS = listOf("wespeaker" to "WeSpeaker", "eres2net" to "ERes2Net", "titanet" to "TitaNet")

    private fun voiceNeed(id: String): List<String> = when {
        id == DubSet.TTS_ANDROID || GeminiTts.isGemini(id) -> emptyList()
        SupertonicTts.isSt(id) -> listOf(SensePlug.LIBS_ID, DubMoreModels.ST_ID)
        id == FastPitchTts.ID -> listOf(DubModels.LIBS_ID, DubMoreModels.FP_ID)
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

    private fun setDialect(v: String) {
        DubSet.setStyle(v)
        try { TrProfile.applyDialect(if (v == "فصحى") "" else v) } catch (e: Throwable) { LogStore.err("MySetups:dialect", e) }
    }

    private fun snapshot(): JSONObject {
        val e = EngineRegistry.current()
        return JSONObject().put("engine", e.id).put("router", TrRouter.chosen(e.id)).put("style", DubSet.style())
            .put("mode", DubSet.mode()).put("tashk", DubSet.tashkeel()).put("tts", DubSet.tts()).put("diar", DubSet.diar())
            .put("print", ToolBox.diaEmbChosen()).put("sep", DubSet.sep())
    }

    private fun applySetup(o: JSONObject) {
        val eng = o.optString("engine")
        if (EngineRegistry.byId(eng) != null) {
            TrState.setEngine(eng, TrState.Origin.USER)
            if (EngineRegistry.current().caps.usesRouter) TrRouter.set(o.optString("router", "google"), eng)
        }
        setDialect(o.optString("style", "فصحى"))
        DubSet.setMode(o.optString("mode", DubSet.MODE_ONLINE))
        DubSet.setTashkeel(o.optString("tashk", DubSet.TASHK_CLOUD))
        DubSet.setTts(o.optString("tts", DubSet.TTS_TINY))
        DubSet.setDiar(o.optBoolean("diar", true))
        ToolBox.setDiaEmb(o.optString("print", "wespeaker"))
        DubSet.setSep(o.optString("sep", DubSet.SEP_DUCK))
    }

    private fun saved(): JSONObject = try { JSONObject(Cfg.str(KEY, "{}").ifBlank { "{}" }) } catch (_: Throwable) { JSONObject() }

    private fun pick(act: Activity, title: String, ids: List<String>, names: List<String>, cur: String, done: (String) -> Unit) {
        AlertDialog.Builder(act).setTitle(title)
            .setSingleChoiceItems(names.toTypedArray(), ids.indexOf(cur)) { d, i -> d.dismiss(); done(ids[i]) }
            .setNegativeButton("إلغاء", null).show()
    }

    fun open(act: Activity, light: Boolean) {
        try { DubModels.attach() } catch (_: Throwable) {}
        lateinit var dlg: Dialog
        dlg = TrSheetUi.show(act, light, { again ->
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
            top.add(TrRow("اللهجة", value = DubSet.style(), onClick = { setDialect(if (DubSet.style() == "فصحى") "مصري" else "فصحى"); again() }))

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
                mine.add(TrRow(name, value = if (o.toString() == now) "✓" else "", onClick = {
                    AlertDialog.Builder(act).setTitle(name)
                        .setPositiveButton("استخدمها") { _, _ -> applySetup(o); again() }
                        .setNegativeButton("امسحها") { _, _ -> val s = saved(); s.remove(name); Cfg.put(KEY, s.toString()); again() }
                        .setNeutralButton("إلغاء", null).show()
                }))
            }
            mine.add(TrRow("💾 احفظ الحالية", onClick = {
                val et = android.widget.EditText(act).apply { hint = "اسم التركيبة"; setSingleLine(true) }
                AlertDialog.Builder(act).setTitle("احفظ تركيبتي").setView(et)
                    .setPositiveButton("حفظ") { _, _ ->
                        val n = et.text.toString().trim()
                        if (n.isNotEmpty()) { val s = saved(); s.put(n, snapshot()); Cfg.put(KEY, s.toString()); again() }
                    }
                    .setNegativeButton("إلغاء", null).show()
            }))
            TrPage(title = "🎛 تركيباتي", cards = listOf(top, dub, mine), split = listOf(TrBtn("إغلاق", 1) { try { dlg.dismiss() } catch (_: Throwable) {} }))
        }, popup = true)
    }
}
