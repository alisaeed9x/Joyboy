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

        fun row(main: String, sub: String = "", tap: (() -> Unit)? = null) {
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
        title("محرك الصوت")
        val tinyReady = try { DubModels.ready() } catch (_: Throwable) { false }
        val cur = if (DubSet.tts() == DubSet.TTS_TINY) "Tiny-Voca عربي" else "صوت الموبايل"
        row("الصوت الحالي: " + cur,
            if (tinyReady) "Tiny-Voca متنزّل وجاهز (٨ أصوات)" else "Tiny-Voca مش متنزّل — الدبلجة بتشتغل بصوت الموبايل مؤقتًا",
            tap = { if (DubSet.tts() == DubSet.TTS_TINY) DubSet.setTts(DubSet.TTS_ANDROID) else DubSet.setTts(DubSet.TTS_TINY); rebuild() })
        if (!tinyReady) row("⬇ نزّل موديل Tiny-Voca (≈٢٢ ميجا)", "من المصدر الرسمي مع تحقق SHA-256 — يفتح مركز الموديلات", tap = {
            try {
                val ids = listOf(DubModels.LIBS_ID, DubModels.MODEL_ID).filter { !ModelDl.isReady(it) }
                KitModelAsk.after = { act.runOnUiThread { rebuild() } }
                if (!KitModelAsk.ask(act, "Tiny-Voca", ids)) KitModelAsk.after = null
            } catch (e: Throwable) { LogStore.err("DubUi:model", e) }
        })
        row("جرّب الصوت", "بيولّد جملة واحدة بالصوت المخصص لأول شخصية", tap = {
            val first = dub.speakerList().firstOrNull()
            if (first == null) Notice.show(act, "شغّل الدبلجة الأول عشان الشخصيات تتعرف", 2500L)
            else { dub.regen(first.id); Notice.show(act, "بيجرّب صوت «" + first.id + "»", 2000L) }
        })

        // ===== الترجمة =====
        title("الترجمة")
        row("المحرك: " + (EngineRegistry.byId(DubSet.transId())?.nameAr ?: "المحرك الحالي (" + EngineRegistry.current().nameAr + ")"),
            "جيميناي هو الافتراضي — تقدر تبدّله لأي محرك بمفاتيح من غير كود", tap = {
                val list = EngineRegistry.ALL.filter { it.llm != null && it.caps.translates }
                if (list.isEmpty()) { Notice.show(act, "مفيش محرك ترجمة مسجّل", 2500L); return@row }
                val names = list.map { it.nameAr }.toTypedArray()
                AlertDialog.Builder(act).setTitle("محرك ترجمة الدبلجة")
                    .setItems(names) { _, i -> DubSet.setTransId(list[i].id); rebuild() }
                    .setNegativeButton("إلغاء", null).show()
            })
        row((if (DubSet.retranslate()) "☑" else "☐") + " أعيد ترجمة الجمل بالمحرك المختار",
            "مقفول = نستخدم الترجمة اللي في المشغّل زي ما هي (أسرع)", tap = { DubSet.setRetranslate(!DubSet.retranslate()); rebuild() })
        row("اللهجة: " + DubSet.style(), "فصحى افتراضي — مصري متاح", tap = {
            DubSet.setStyle(if (DubSet.style() == "فصحى") "مصري" else "فصحى"); rebuild()
        })

        // ===== التشكيل =====
        title("التشكيل")
        row("التشكيل: " + (if (DubSet.tashkeel() == DubSet.TASHK_CLOUD) "بمحرك النص (سحابي)" else "مقفول"),
            "مرحلة مستقلة — بيسيب النص الأصلي والمشكول مع بعض", tap = {
                DubSet.setTashkeel(if (DubSet.tashkeel() == DubSet.TASHK_CLOUD) DubSet.TASHK_NONE else DubSet.TASHK_CLOUD); rebuild()
            })

        // ===== المكساج =====
        title("الصوت الأصلي والمزامنة")
        seeker("خفض صوت الفيديو وقت الكلام", DubSet.duckPct(), 90) { DubSet.setDuckPct(it) }
        seeker("مرونة المزامنة", DubSet.syncFlex(), 100) { DubSet.setSyncFlex(it) }
        row("فصل الصوت: Ducking", "خفض صوت الفيديو أثناء الكلام. الفصل الحقيقي (vocals/background) لسه مش منزّل — والتطبيق مايدّعيش إنه بيفصل")

        // ===== الشخصيات =====
        title("الشخصيات وأصواتها")
        val sps = dub.speakerList()
        if (sps.isEmpty()) row("لسه مفيش شخصيات", "شغّل الدبلجة مرة عشان تتعرّف على المتكلمين")
        for (sp in sps) {
            val vn = DubArabic.VOICES.getOrNull(sp.voiceIndex)?.let { it.first + " — " + it.second } ?: "?"
            row("«" + sp.id + "» ← " + vn, "الصوت ثابت لكل جمل الشخصية — اضغط تغيير", tap = {
                val items = DubArabic.VOICES.map { it.first + " — " + it.second }.toTypedArray()
                AlertDialog.Builder(act).setTitle("صوت «" + sp.id + "»")
                    .setItems(items) { _, i -> dub.setVoice(sp.id, i); rebuild() }
                    .setNegativeButton("إلغاء", null).show()
            })
        }

        title("الوضع")
        row("Online", "ترجمة سحابية + Tiny-Voca على الجهاز — ده الوضع الشغال دلوقتي")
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
