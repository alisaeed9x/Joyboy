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

    fun open(act: Activity, dub: Dubber) {
        val d = act.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(10), dp(18), dp(6)) }

        fun title(t: String) {
            box.addView(TextView(act).apply {
                text = t
                textSize = 12f
                setTextColor(0xFF8B6B50.toInt())
                setPadding(0, dp(12), 0, dp(2))
            })
        }

        fun row(main: String, sub: String = "", tap: (() -> Unit)? = null): TextView {
            val v = TextView(act).apply {
                text = if (sub.isBlank()) main else main + "\n" + sub
                textSize = 14f
                setTextColor(0xFFEDEDED.toInt())
                setPadding(dp(6), dp(9), dp(6), dp(9))
                if (tap != null) {
                    setOnClickListener { tap() }
                    isClickable = true
                    setBackgroundColor(0x14FFFFFF)
                }
            }
            box.addView(v, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
            return v
        }

        fun seeker(label: String, value: Int, max: Int, onChange: (Int) -> Unit) {
            val tv = TextView(act).apply {
                text = label + ": " + value + "%"
                textSize = 14f
                setTextColor(0xFFEDEDED.toInt())
                setPadding(dp(6), dp(8), dp(6), 0)
            }
            box.addView(tv)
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

        fun rebuild() {
            try { dialog?.dismiss() } catch (_: Throwable) {}
            open(act, dub)
        }

        title("🎙 الدبلجة")
        row("الحالة: " + dub.status(), "الوضع: " + (if (DubSet.mode() == DubSet.MODE_ONLINE) "Online" else "Offline") + " · " + DubSet.summary())
        val curEng = EngineRegistry.current()
        row((if (DubSet.armed(curEng.id)) "☑" else "☐") + " زرار الترجمة يعمل دبلجة (" + curEng.nameAr + ")",
            "الزرار واحد: مفعّل = بيكتب «دبلج» ويشغّل الدبلجة · مقفول = بيكتب «ترجم» ويفتح الترجمة",
            tap = { DubSet.setArmed(curEng.id, !DubSet.armed(curEng.id)); rebuild() })

        // ===== الصوت =====
        title("المدبلج (اختار بدوسة — بيتبدّل حتى والدبلجة شغالة)")
        val selected = DubSet.tts()
        val engines = listOf(SupertonicTts.ID, FastPitchTts.ID) + DubModels.VARIANTS.map { it.id } +
            listOf(GeminiTts.LITE, GeminiTts.FULL, MmsTts.ID, DubSet.TTS_ANDROID)
        fun isReady(id: String): Boolean = try {
            when {
                id == DubSet.TTS_ANDROID || GeminiTts.isGemini(id) -> true
                id == SupertonicTts.ID -> SupertonicTts.ready()
                id == FastPitchTts.ID -> FastPitchTts.ready()
                id == MmsTts.ID -> MmsTts.ready()
                else -> DubModels.ready(id)
            }
        } catch (_: Throwable) { false }
        for (id in engines) {
            val note = if (GeminiTts.isGemini(id)) "محتاج نت" else if (isReady(id)) "جاهز" else "⬇ محتاج تنزيل"
            row((if (id == selected) "◉ " else "○ ") + DubSet.ttsName(id) + " · " + note, tap = { DubSet.setTts(id); rebuild() })
        }
        if (!isReady(selected)) row("⬇ نزّل " + DubSet.ttsName(selected), "لحد ما ينزل الدبلجة بصوت الموبايل", tap = {
            try {
                val need = when (selected) {
                    SupertonicTts.ID -> listOf(SensePlug.LIBS_ID, DubMoreModels.ST_ID)
                    FastPitchTts.ID -> listOf(DubModels.LIBS_ID, DubMoreModels.FP_ID)
                    MmsTts.ID -> listOf(SensePlug.LIBS_ID, MmsTts.ENTRY_ID)
                    else -> listOf(DubModels.LIBS_ID, DubModels.variant(selected).entryId)
                }.filter { !ModelDl.isReady(it) }
                KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                if (!KitModelAsk.ask(act, DubSet.ttsName(selected), need)) KitModelAsk.after = null
            } catch (e: Throwable) { LogStore.err("DubUi:model", e) }
        })
        row("جرّب الصوت", "بيولّد جملة واحدة بالصوت المخصص لأول شخصية", tap = {
            val first = dub.speakerList().firstOrNull()
            if (first == null) Notice.show(act, "شغّل الدبلجة الأول عشان الشخصيات تتعرف", 2500L)
            else { dub.regen(first.id); Notice.show(act, "بيجرّب صوت «" + first.id + "»", 2000L) }
        })

        // ===== من غير نت (v2174) =====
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

        // ===== الترجمة =====
        title("الترجمة")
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
        row((if (DubSet.retranslate()) "☑" else "☐") + " أعيد ترجمة الجمل بالمحرك المختار",
            "مقفول = نستخدم الترجمة اللي في المشغّل زي ما هي (أسرع)", tap = { DubSet.setRetranslate(!DubSet.retranslate()); rebuild() })
        row("اللهجة: " + DubSet.style(), "فصحى افتراضي — مصري متاح", tap = {
            DubSet.setStyle(if (DubSet.style() == "فصحى") "مصري" else "فصحى"); rebuild()
        })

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
        title("الصوت الأصلي والمزامنة")
        seeker("خفض صوت الفيديو وقت الكلام", DubSet.duckPct(), 90) { DubSet.setDuckPct(it) }
        seeker("مرونة المزامنة", DubSet.syncFlex(), 100) { DubSet.setSyncFlex(it) }
        // (v2163) فصل الصوت الحقيقي: vocals/background بنفس موديل مركز الموديلات، والخفض هو الاحتياطي المعلن
        val sepOn = DubSet.sep() == DubSet.SEP_MODEL
        val sepReady = try { DubSep(act).ready() } catch (_: Throwable) { false }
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
        row("حالة الفصل: " + dub.sepStatus(), "الفصل بيشتغل على الفيديو كله مرة واحدة — فيديو أطول من ١٢ دقيقة بيرجع للخفض")

        // ===== تحديد المتكلمين (v2172) =====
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

        // ===== الشخصيات =====
        title("الشخصيات وأصواتها")
        val sps = dub.speakerList()
        if (sps.isEmpty()) row("لسه مفيش شخصيات", "شغّل الدبلجة مرة عشان تتعرّف على المتكلمين")
        for (sp in sps) {
            val vn = DubSet.voiceName(sp.voiceIndex)
            val rv = row("«" + sp.id + "» ← " + vn, "الصوت ثابت لكل جمل الشخصية — اضغط تغيير · ضغطة مطوّلة: دمج أو فصل", tap = {
                val items = Array(8) { DubSet.voiceName(it) }
                AlertDialog.Builder(act).setTitle("صوت «" + sp.id + "»")
                    .setItems(items) { _, i -> dub.setVoice(sp.id, i); rebuild() }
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

        title("الوضع")
        row("Online", "ترجمة سحابية + صوت على الجهاز — ده الوضع الشغال دلوقتي")
        row("Offline", "مش متاح في الإصدار ده — محتاج ASR وترجمة محلية، والخط متصمم يستقبلهم بعدين")

        val scroll = android.widget.ScrollView(act).apply { addView(box) }
        dialog = AlertDialog.Builder(act)
            .setView(scroll)
            .setPositiveButton("تمام", null)
            .create()
        dialog?.setOnDismissListener { dialog = null }
        try { dialog?.show() } catch (e: Throwable) { LogStore.err("DubUi:show", e) }
    }

    @Volatile private var dialog: AlertDialog? = null
}
