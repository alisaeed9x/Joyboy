package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/**
 * (v2155) شاشة إعدادات الدبلجة — خطة الدبلجة القسم ٢: الوضع، محرك الترجمة، التشكيل، الصوت،
 * فصل الصوت، مستوى خفض الصوت الأصلي، ومرونة المزامنة، وقايمة الشخصيات وأصواتها.
 * كل قراءة/كتابة بتعدّي على DubSet (المالك الوحيد) — مفيش Cfg مباشرة هنا.
 * بتفتح من ضغطة مطوّلة على زرار «🎙 دبلج» في المشغّل.
 */
object DubUi {

    /** (v2220) قفل شاشة إعدادات الدبلجة من برّه */
    fun close() { try { dialog?.dismiss() } catch (_: Throwable) {} }

    fun open(act: Activity, dub: Dubber, keep: android.app.Dialog? = null) {
        val keepY = if (keep != null) scrollRef?.scrollY ?: 0 else 0
        val d = act.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        // (v2176) خمس صفحات بتبويبات بدل شاشة طويلة واحدة
        val tabNames = listOf("⚙ عام", "🔊 الصوت", "🌐 الترجمة", "🎚 المكساج", "👥 الشخصيات")
        val pages = List(tabNames.size) { LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(14)) } }
        var box = pages[0]
        // (v2177) نفس ألوان شيت إعدادات الترجمة (TrSheetUi)
        val cSheet = if (light) 0xFFE1DEDA.toInt() else 0xFF151516.toInt()
        val cCard = if (light) 0xFFFBF8F2.toInt() else 0xFF0E0E0E.toInt()
        val cBorder = if (light) 0xFFE6D8C5.toInt() else 0xFF2A2A2A.toInt()
        val cAccent = if (light) 0xFF8B6B50.toInt() else 0xFFE6D8C5.toInt()
        val cOnAccent = if (light) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()
        val cText = if (light) 0xFF2B2420.toInt() else 0xFFF2F2F2.toInt()
        val cSub = if (light) 0xFF746658.toInt() else 0xFF8E8E8E.toInt()
        val cTrack = if (light) 0xFFFFFDF9.toInt() else 0xFF161616.toInt()
        fun card(r: Int = 16) = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(r).toFloat(); setColor(cCard); setStroke(dp(1), cBorder) }

        fun title(t: String) {
            box.addView(TextView(act).apply {
                text = t
                textSize = 13f
                setTextColor(cSub)
                setPadding(dp(6), dp(16), 0, dp(4))
            })
        }

        fun row(main: String, sub: String = "", tap: (() -> Unit)? = null): TextView {
            val v = TextView(act).apply {
                text = if (sub.isBlank()) main else main + "\n" + sub
                textSize = 14f
                setTextColor(cText)
                setPadding(dp(14), dp(11), dp(14), dp(11))
                // (v2238) المختار متظلّل
                background = if (main.startsWith("◉ ") || main.startsWith("● ")) card().apply { setColor((cAccent and 0x00FFFFFF) or 0x33000000); setStroke(dp(2), cAccent) } else card()
                if (tap != null) {
                    setOnClickListener { tap() }
                    isClickable = true
                }
            }
            box.addView(v, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
            return v
        }

        fun seeker(label: String, value: Int, max: Int, onChange: (Int) -> Unit) {
            val tv = TextView(act).apply {
                text = label + ": " + value + "%"
                textSize = 14f
                setTextColor(cText)
                setPadding(dp(14), dp(10), dp(14), 0)
                background = card()
            }
            box.addView(tv, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            box.addView(SeekBar(act).apply {
                this.max = max
                progress = value
                setPadding(dp(6), 0, dp(6), dp(4))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { tv.text = label + ": " + p + "%" }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) { onChange(sb?.progress ?: value) }
                })
            })
        }

        // (v2238) نفس النافذة بتتحدّث مكانها (من غير قفل وفتح) وبنفس مكان التمرير
        fun rebuild() { open(act, dub, dialog?.takeIf { it.isShowing }) }

        box = pages[0]
        title("🎙 الدبلجة")
        row("🎛 تركيباتي", "كل الاختيارات في شاشة صغيرة واحدة", tap = { close(); MySetups.open(act, light) })
        row("الحالة: " + dub.status(), "الوضع: " + (if (DubSet.mode() == DubSet.MODE_ONLINE) "Online" else "Offline") + " · " + DubSet.summary())
        val curEng = EngineRegistry.current()
        // (v2239) نوع الدبلجة
        row((if (!DubSet.accurate()) "● " else "○ ") + "⚡ دبلجة سريعة", "ترجمة جيميناي العادية", tap = { DubSet.setAccurate(false); rebuild() })
        row((if (DubSet.accurate()) "● " else "○ ") + "🎯 دبلجة دقيقة", if (curEng.accurateDub) "جيميناي بمراجعة · أبطأ بكتير وبتستهلك حصة أكتر · محتاجة مفتاحين" else "⚠ بتشتغل مع جيميناي بس", tap = { DubSet.setAccurate(true); rebuild() })
        row((if (DubSet.armed(curEng.id)) "☑" else "☐") + " زرار الترجمة يعمل دبلجة (" + curEng.nameAr + ")",
            "الزرار واحد: مفعّل = بيكتب «دبلج» ويشغّل الدبلجة · مقفول = بيكتب «ترجم» ويفتح الترجمة",
            tap = { DubSet.setArmed(curEng.id, !DubSet.armed(curEng.id)); rebuild() })

        // ===== الصوت =====
        box = pages[1]
        title("المدبلج (اختار بدوسة — بيتبدّل حتى والدبلجة شغالة)")
        val selected = DubSet.tts()
        val engines = listOf(DubVoices.MIX, DubVoices.PIPER, DubVoices.NJ, KemeMixTts.ID) + DubModels.VARIANTS.map { it.id } +
            listOf(GeminiTts.LITE, DubSet.TTS_ANDROID)
        fun isReady(id: String): Boolean = try {
            when {
                id == DubSet.TTS_ANDROID || GeminiTts.isGemini(id) -> true
                DubVoices.isPool(id) -> DubVoices.need(id).all { ModelDl.isReady(it) }
                id == KemeToneTts.ID -> KemeModel.ready()
                id == KemeMixTts.ID -> KemeModel.ready() && DubModels.ready()
                else -> DubModels.ready(id)
            }
        } catch (_: Throwable) { false }
        for (id in engines) {
            if (DubSet.offline() && GeminiTts.isGemini(id)) continue
            val note = if (GeminiTts.isGemini(id)) "محتاج نت" else if (isReady(id)) "جاهز" else "⬇ محتاج تنزيل"
            row((if (id == selected) "◉ " else "○ ") + DubSet.ttsName(id) + " · " + note, tap = { dub.changeEngine(id) { rebuild() } })
        }
        if (!isReady(selected)) row("⬇ نزّل " + DubSet.ttsName(selected), "لحد ما ينزل الدبلجة بصوت الموبايل", tap = {
            try {
                val need = when (selected) {
                    DubVoices.MIX, DubVoices.PIPER, DubVoices.NJ -> DubVoices.need(selected)
                    KemeToneTts.ID -> listOf(DubModels.LIBS_ID, KemeModel.ID)
                    KemeMixTts.ID -> listOf(DubModels.LIBS_ID, KemeModel.ID, DubModels.MODEL_ID)
                    else -> listOf(DubModels.LIBS_ID, DubModels.variant(selected).entryId)
                }.filter { !ModelDl.isReady(it) }
                KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                if (!KitModelAsk.ask(act, DubSet.ttsName(selected), need)) KitModelAsk.after = null
            } catch (e: Throwable) { LogStore.err("DubUi:model", e) }
        })
        if (selected == DubVoices.MIX) {
            title("أصوات الميكس (دوس تضيف أو تشيل)")
            val chosen = DubSet.mixPool()
            for (vi in DubVoices.ALL) {
                val got = DubVoices.ready(vi)
                val on = got && (chosen.isEmpty() || vi in chosen)
                row((if (on) "☑ " else "☐ ") + DubVoices.name(vi), if (got) "" else "⬇ دوس للتنزيل", tap = {
                    if (got) { DubSet.toggleMix(vi); rebuild() }
                    else try {
                        KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                        if (!KitModelAsk.ask(act, DubVoices.name(vi), DubVoices.needOf(vi).filter { !ModelDl.isReady(it) })) KitModelAsk.after = null
                    } catch (e: Throwable) { LogStore.err("DubUi:mix", e) }
                })
            }
        }
        row((if (DubSet.pitchMatch()) "☑" else "☐") + " طبقة الصوت زي المتكلم الأصلي",
            "محتاج تحديد المتكلمين · بيتطبّق على الجمل الجديدة", tap = { DubSet.setPitchMatch(!DubSet.pitchMatch()); rebuild() })
        title("🎭 تلبيس صوت الممثل")
        for ((mode, name, hint) in listOf(
            Triple(DubSet.MORPH_ACC, "أدق", if (DubMorph.ready()) "أقرب لصوت الممثل · أبطأ" else "⬇ 41 ميجا، بتنزل لوحدها على الواي فاي (دوس تنزّل دلوقتي) · لحد ما تنزل بيشتغل «أسرع»"),
            Triple(DubSet.MORPH_FAST, "أسرع", "من غير تنزيل · بيقرّب لون الصوت بس"),
            Triple(DubSet.MORPH_OFF, "مقفول", "صوت الدبلجة زي ما هو")
        )) row((if (DubSet.morphMode() == mode) "● " else "○ ") + name, hint, tap = {
            DubSet.setMorphMode(mode)
            if (mode == DubSet.MORPH_ACC && !DubMorph.ready()) try {
                val need = listOf(DubModels.LIBS_ID, DubMorph.ID).filter { !ModelDl.isReady(it) }
                KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                if (!KitModelAsk.ask(act, "تلبيس صوت الأصل", need)) KitModelAsk.after = null
            } catch (e: Throwable) { LogStore.err("DubUi:morph", e) }
            rebuild()
        })
        if (DubSet.morphMode() != DubSet.MORPH_OFF && (!DubSet.diar() || ToolBox.diaWhyNot().isNotEmpty()))
            row("⚠ التلبيس والطبقة محتاجين «تحديد المتكلمين»", "شغّله ونزّل موديله من قسم تحديد المتكلمين", tap = {})
        row("جرّب الصوت", "بيولّد جملة واحدة بالصوت المخصص لأول شخصية", tap = {
            val first = dub.speakerList().firstOrNull()
            if (first == null) Notice.show(act, "شغّل الدبلجة الأول عشان الشخصيات تتعرف", 2500L)
            else { dub.regen(first.id); Notice.show(act, "بيجرّب صوت «" + first.id + "»", 2000L) }
        })

        // ===== من غير نت (v2174) =====
        box = pages[0]
        title("من غير نت")
        row((if (DubSet.offline()) "☑" else "☐") + " دبلجة من غير نت",
            "ترجمة ML Kit وتشكيل على الجهاز · بيتطبّق من تشغيل الدبلجة الجاي", tap = {
                DubSet.setMode(if (DubSet.offline()) DubSet.MODE_ONLINE else DubSet.MODE_OFFLINE); rebuild()
            })
        if (DubSet.offline()) {
            val asr = EngineRegistry.current()
            row((if (asr.caps.onDevice) "✔ " else "⚠ ") + "التفريغ: " + asr.nameAr,
                if (asr.caps.onDevice) "على الجهاز — شغّل الترجمة وبعدين الدبلجة" else "ده محتاج نت — غيّر محرك الترجمة لسينس فويس (أو افتح ملف ترجمة جاهز)")
            row("الترجمة: ML Kit", "لو الجمل مش عربي نزّل حزمة اللغة الأصلية وحزمة العربي من مركز الموديلات")
        }

        if (GeminiTts.isGemini(DubSet.tts()) && !DubSet.offline()) {
            row((if (DubSet.liveDirectOn()) "☑" else "☐") + " ⚡ دبلجة مباشرة من غير انتظار الترجمة",
                "بينطق بصوت جيميناي واحد ثابت (راجل) من غير تحديد متكلمين ولا تلبيس ولا فصل، ولو حصته خلصت يكمّل بصوت الترجمة المباشرة. بيتطبّق لما توقف الدبلجة وتشغّلها تاني",
                tap = { DubSet.setLiveDirect(!DubSet.liveDirectOn()); rebuild() })
        }

        // ===== الترجمة =====
        box = pages[2]
        title("الترجمة")
        if (DubSet.offline()) row("من غير نت: الترجمة بـ ML Kit", "اختيارات المحرك بتظهر لما تقفل «دبلجة من غير نت»")
        else {
            row((if (DubSet.retranslate()) "☑" else "☐") + " أعيد ترجمة الجمل بالمحرك المختار",
                "مقفول = نستخدم الترجمة اللي في المشغّل زي ما هي (أسرع)", tap = { DubSet.setRetranslate(!DubSet.retranslate()); rebuild() })
            if (DubSet.retranslate()) {
                row("المحرك: " + DubSet.transName(),
                    "جيميناي هو الافتراضي — تقدر تبدّله لأي محرك بمفاتيح من غير كود", tap = {
                        val list = EngineRegistry.ALL.filter { it.llm != null && it.caps.translates }
                        val names = (list.map { it.nameAr } + XaiDubTrans.NAME).toTypedArray()
                        AlertDialog.Builder(act).setTitle("محرك ترجمة الدبلجة")
                            .setItems(names) { _, i ->
                                if (i < list.size) DubSet.setTransId(list[i].id)
                                else {
                                    // Grok بيترجم هنا بس، فلازم «أعيد ترجمة الجمل» تبقى مفعّلة
                                    DubSet.setTransId(XaiDubTrans.ID); DubSet.setRetranslate(true)
                                    if (DubSet.xaiKey().isBlank()) Notice.show(act, "ضيف مفتاح xAI من السطر اللي تحت", 3000L)
                                }
                                rebuild()
                            }
                            .setNegativeButton("إلغاء", null).show()
                    })
                fun ask(head: String, cur: String, save: (String) -> Unit) {
                    val input = android.widget.EditText(act).apply { setText(cur); setSingleLine(true) }
                    AlertDialog.Builder(act).setTitle(head).setView(input)
                        .setPositiveButton("حفظ") { _, _ -> save(input.text.toString()); rebuild() }
                        .setNegativeButton("إلغاء", null).show()
                }
                if (DubSet.transId() == XaiDubTrans.ID) {
                    val k = DubSet.xaiKey()
                    row("مفتاح xAI: " + (if (k.isBlank()) "مش متسجّل — دوس وحطّه" else "…" + k.takeLast(4)),
                        "من console.x.ai — ده غير مفتاح «جروك» (Groq) · بيتطبّق من تشغيل الدبلجة الجاي",
                        tap = { ask("مفتاح xAI", k) { DubSet.setXaiKey(it) } })
                    row("موديل Grok: " + DubSet.xaiModel(), "سيبه فاضي للافتراضي", tap = { ask("موديل Grok", DubSet.xaiModel()) { DubSet.setXaiModel(it) } })
                }
            }
        }

        // ===== التشكيل =====
        title("التشكيل")
        val tkNow = DubSet.tashkeelNow()
        row("التشكيل: " + (if (tkNow == DubSet.TASHK_CLOUD) "بمحرك النص (سحابي)" else if (tkNow == DubSet.TASHK_LOCAL) "على الجهاز" else "مقفول"),
            "دوس للتبديل: سحابي ← على الجهاز ← مقفول", tap = {
                DubSet.setTashkeel(when (tkNow) {
                    DubSet.TASHK_CLOUD -> DubSet.TASHK_LOCAL
                    DubSet.TASHK_LOCAL -> DubSet.TASHK_NONE
                    else -> if (DubSet.offline()) DubSet.TASHK_LOCAL else DubSet.TASHK_CLOUD
                }); rebuild()
            })
        if (tkNow == DubSet.TASHK_LOCAL && !DubTkModel.ready()) row("⬇ نزّل موديل التشكيل (٥ ميجا)", DubTkModel.whyNot(), tap = {
            try {
                val need = listOfNotNull(if (DubTkModel.libs() == null) DubModels.LIBS_ID else null, DubTkModel.ID).filter { !ModelDl.isReady(it) }
                KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                if (!KitModelAsk.ask(act, "تشكيل على الجهاز", need)) KitModelAsk.after = null
            } catch (e: Throwable) { LogStore.err("Dub:tashkeelDl", e) }
        })

        // ===== المكساج =====
        box = pages[3]
        title("الصوت الأصلي والمزامنة")
        seeker("خفض صوت الفيديو وقت الكلام", DubSet.duckPct(), 90) { DubSet.setDuckPct(it) }
        seeker("مرونة المزامنة", DubSet.syncFlex(), 100) { DubSet.setSyncFlex(it) }
        if (!DubSet.offline()) row((if (DubSet.shorten()) "☑" else "☐") + " اختصر الجمل الطويلة", "لو الجملة مش داخلة في وقتها حتى بعد التسريع، محرك النص يصيغها أقصر · طلب زيادة لكل جملة طويلة", tap = {
            DubSet.setShorten(!DubSet.shorten()); rebuild()
        })
        seeker("صوت الدبلجة", DubSet.dubVol(), 100) { DubSet.setDubVol(it) }
        // (v2163) فصل الصوت الحقيقي: vocals/background بنفس موديل مركز الموديلات، والخفض هو الاحتياطي المعلن
        val sepOn = DubSet.sep() == DubSet.SEP_MODEL
        val sepReady = try { DubSep(act).ready() } catch (_: Throwable) { false }
        if (sepOn) seeker("صوت الخلفية", DubSet.bgVol(), 100) { DubSet.setBgVol(it) }
        row("فصل الصوت: " + (if (sepOn) "فصل حقيقي (كلام/خلفية)" else "خفض بس (Ducking)"),
            when {
                sepOn && !sepReady -> "الموديل مش منزّل — هيشتغل خفض بس لحد ما تنزّله"
                sepOn -> "بيبدأ مع الدبلجة في الخلفية · لو ضعف يرجع للخفض والتطبيق يقول كده"
                else -> "خفض صوت الفيديو وقت الكلام — من غير فصل. الفصل الحقيقي متاح بمفتاح"
            },
            tap = { DubSet.setSep(if (sepOn) DubSet.SEP_DUCK else DubSet.SEP_MODEL); rebuild() })
        if (sepOn && !sepReady) row("⬇ نزّل موديل فصل الصوت (≈٢٨ ميجا)", "نفس موديل فصل الصوت الموجود في مركز الموديلات — MIT", tap = {
            try { KaraokeTool.startDownload(); Notice.show(act, "بيتنزّل في مركز التحميلات", 2400L) } catch (_: Throwable) {}
        })
        if (sepOn) row("حالة الفصل: " + dub.sepStatus(), "الفصل بيشتغل على الفيديو كله مرة واحدة — دقيقة بدقيقة · لحد ٤٠ دقيقة · بياخد مساحة على الموبايل")

        // ===== تحديد المتكلمين (v2172) =====
        box = pages[4]
        title("تحديد المتكلمين")
        val diaOn = DubSet.diar()
        val diaWhy = ToolBox.diaWhyNot()
        row((if (diaOn) "☑" else "☐") + " اعرف كل شخص من صوته",
            if (diaWhy.isEmpty()) "على الموبايل · بيتطبّق من تشغيل الدبلجة الجاي" else diaWhy + " — لحد ما ينزل بنفرّق بالاسم/راجل وست",
            tap = { DubSet.setDiar(!diaOn); rebuild() })
        if (diaOn && diaWhy.isNotEmpty()) row("⬇ نزّل موديل المتكلمين", "", tap = {
            try {
                val need = listOf(SensePlug.LIBS_ID, ToolBox.DIA_ID).filter { !ModelDl.isReady(it) }
                KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                if (!KitModelAsk.ask(act, "تحديد المتكلمين", need)) KitModelAsk.after = null
            } catch (e: Throwable) { LogStore.err("DubUi:diar", e) }
        })

        // (v2192) تجربة موديل بصمة أقوى
        if (diaOn) {
            title("موديل بصمة الصوت (تجربة)")
            for ((v, name) in listOf("wespeaker" to "WeSpeaker (الحالي)", "eres2net" to "ERes2Net · 26 ميجا", "titanet" to "TitaNet-Large · 97 ميجا (أبطأ)")) {
                val got = v == "wespeaker" || ModelDl.isReady(ToolBox.diaEmbId(v))
                row((if (ToolBox.diaEmbChosen() == v) "● " else "○ ") + name, if (got) "بيتطبّق من تشغيل الدبلجة الجاي" else "اضغط للتنزيل", tap = {
                    ToolBox.setDiaEmb(v)
                    if (!got) try {
                        KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                        if (!KitModelAsk.ask(act, name, listOf(ToolBox.diaEmbId(v)))) KitModelAsk.after = null
                    } catch (e: Throwable) { LogStore.err("DubUi:diaEmb", e) }
                    rebuild()
                })
            }
        }

        // ===== الشخصيات =====
        title("الشخصيات وأصواتها")
        val sps = dub.speakerList()
        if (sps.isEmpty()) row("لسه مفيش شخصيات", "شغّل الدبلجة مرة عشان تتعرّف على المتكلمين")
        for (sp in sps) {
            val vn = DubSet.voiceName(sp.voiceIndex)
            val rv = row("«" + sp.id + "» ← " + vn, "الصوت ثابت لكل جمل الشخصية — اضغط تغيير · ضغطة مطوّلة: دمج أو فصل", tap = {
                val opts = if (DubVoices.isPool(DubSet.tts())) DubVoices.pool(DubSet.tts()) else (0..7).toList()
                val items = Array(opts.size) { DubSet.voiceName(opts[it]) }
                AlertDialog.Builder(act).setTitle("صوت «" + sp.id + "»")
                    .setItems(items) { _, i -> dub.setVoice(sp.id, opts[i]); rebuild() }
                    .setPositiveButton("▶ اسمعه") { _, _ -> if (!dub.preview(sp.id)) Notice.show(act, "لسه مفيش جملة جاهزة للشخصية دي", 2500L) }
                    .setNegativeButton("إلغاء", null).show()
            })
            // (v2163) تصحيح يدوي لهوية المتكلم: دمج شخصية اتقسمت غلط، أو فصل شخصيتين اتدمجوا غلط
            rv.setOnLongClickListener {
                AlertDialog.Builder(act).setTitle("«" + sp.id + "»")
                    .setItems(arrayOf("دمج مع شخصية تانية", "افصل جمل منها لشخصية جديدة")) { _, which ->
                        if (which == 0) {
                            val others = sps.filter { it.id != sp.id }
                            if (others.isEmpty()) { Notice.show(act, "مفيش شخصية تانية تدمج معاها", 2400L); return@setItems }
                            AlertDialog.Builder(act).setTitle("دمج «" + sp.id + "» في…")
                                .setItems(others.map { it.id }.toTypedArray()) { _, k ->
                                    dub.mergeSpeakers(sp.id, others[k].id); rebuild()
                                }.setNegativeButton("إلغاء", null).show()
                        } else {
                            val list = dub.segsOf(sp.id)
                            if (list.isEmpty()) { Notice.show(act, "مفيش جمل للشخصية دي لسه", 2400L); return@setItems }
                            val labels = list.map { i -> PlayerLogic.clock(i.startMs) + " — " + i.spoken.take(28) }.toTypedArray()
                            AlertDialog.Builder(act).setTitle("افصل من هنا لآخر الفيديو")
                                .setItems(labels) { _, k ->
                                    val ids = list.drop(k).map { it.id }
                                    dub.splitSpeaker(sp.id, ids); rebuild()
                                }.setNegativeButton("إلغاء", null).show()
                        }
                    }.setNegativeButton("إلغاء", null).show()
                true
            }
        }

        val scroll = android.widget.ScrollView(act).apply { isVerticalScrollBarEnabled = false }
        val tabViews = ArrayList<TextView>()
        fun showTab(i: Int) {
            tabSel = i
            scroll.removeAllViews(); scroll.addView(pages[i]); scroll.scrollTo(0, 0)
            for ((k, t) in tabViews.withIndex()) {
                t.setTextColor(if (k == i) cOnAccent else cSub)
                t.typeface = if (k == i) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
                t.background = if (k == i) android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(cAccent) } else null
            }
        }
        val track = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; setPadding(dp(5), dp(5), dp(5), dp(5))
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(cTrack); setStroke(dp(1), cBorder) }
        }
        for ((k, n) in tabNames.withIndex()) {
            val t = TextView(act).apply { text = n; textSize = 13f; gravity = android.view.Gravity.CENTER; setPadding(dp(12), 0, dp(12), 0); setOnClickListener { showTab(k) } }
            tabViews.add(t); track.addView(t, LinearLayout.LayoutParams(-2, dp(40)))
        }
        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(17), dp(10), dp(17), dp(17))
            background = android.graphics.drawable.GradientDrawable().apply { val r = dp(28).toFloat(); setColor(cSheet); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
            addView(android.view.View(act).apply { background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(cBorder) } }, LinearLayout.LayoutParams(dp(36), dp(4)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL; bottomMargin = dp(14) })
            addView(TextView(act).apply { text = "🎙 إعدادات الدبلجة"; textSize = 17f; setTextColor(cText); typeface = android.graphics.Typeface.DEFAULT_BOLD }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            addView(android.widget.HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; addView(track) }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        showTab(tabSel.coerceIn(0, tabNames.size - 1))
        scrollRef = scroll
        if (keep != null) {
            keep.setContentView(root)
            scroll.post { scroll.scrollTo(0, keepY) }
            return
        }
        val dlg = android.app.Dialog(act)
        try { Glass.unify(dlg) } catch (_: Throwable) {}
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dlg.setContentView(root)
        dlg.setOnDismissListener { if (dialog === dlg) dialog = null }
        dialog = dlg
        dlg.window?.let { w ->
            w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
            w.setGravity(android.view.Gravity.BOTTOM)
            w.setLayout(minOf(act.resources.displayMetrics.widthPixels, dp(520)), (act.resources.displayMetrics.heightPixels * 0.82f).toInt())
            w.setDimAmount(0.55f)
        }
        try { if (!act.isFinishing && !act.isDestroyed) dlg.show() } catch (e: Throwable) { LogStore.err("DubUi:show", e) }
    }

    private var tabSel = 0
    private var scrollRef: android.widget.ScrollView? = null
    @Volatile private var dialog: android.app.Dialog? = null
    /** (v2177) بيتظبط من المشغّل قبل الفتح عشان الشيت يمشي مع وضع الفاتح/الغامق */
    @JvmField var light = false
}
