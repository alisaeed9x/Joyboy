package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * شاشة أول تشغيل: حقل مفتاح المحرك. بتظهر مرة واحدة بس،
 * ومش بتظهر أصلًا لو المستخدم عنده مفاتيح محفوظة.
 */
object Onboarding {
    private const val FLAG = "onboarded_v1"
    private var dlg: Dialog? = null

    /** بتتنده من Main بعد رسم الواجهة */
    fun maybeShow(act: Activity) {
        try {
            if (act.isFinishing || act.isDestroyed) return
            if (Cfg.str(FLAG, "") == "1") return
            // مستخدم قديم عنده مفاتيح: نعلّم من غير ما نزعجه
            if (EngineRegistry.current().keys.all().isNotEmpty()) { Cfg.put(FLAG, "1"); return }
            val th = Themes.current()
            val ui = Ui(act, th)
            gate(act, ui, th)
        } catch (t: Throwable) { LogStore.err("Onboarding:show", t) }
    }

    private fun close() { try { dlg?.dismiss() } catch (_: Throwable) {} ; dlg = null }

    private fun gate(act: Activity, ui: Ui, th: Theme) = askSheet(act, ui, th, false) { }

    /** (v1545 — بطلب علي) واجهة طلب المفتاح الوحيدة في البرنامج: نفس الشيت ده بيظهر أول تشغيل ولما الترجمة توقف على مفتاح — مفيش ديالوج تاني مختلف.
     *  force = الترجمة واقفة على المفتاح دلوقتي (سؤال صريح من فعل المستخدم) · onDone بتتنده مرة واحدة بعد الحفظ أو التخطي */
    fun ask(act: Activity, force: Boolean, onDone: () -> Unit) {
        try {
            if (act.isFinishing || act.isDestroyed) { onDone(); return }
            // (v2153) التلفزيون: مفيش شاشة مفتاح — المفتاح بيتدخل من الموبايل. أول التشغيل بيعدّي بهدوء، والترجمة الواقفة على مفتاح بتظهر رسالة
            if (DeviceUi.isTv(act)) { if (EngineRegistry.current().keys.all().isNotEmpty()) { onDone(); return }; if (force) { Notice.show(act, "🔑 مفيش مفتاح — وصّل التلفزيون بالموبايل وادخل المفتاح فيه", 4500L) } else { onDone() }; return }
            if (EngineRegistry.current().keys.all().isNotEmpty()) { onDone(); return }
            if (!force && Cfg.str("key_later", "0") == "1") { onDone(); return }   // (v356) قال «بعدين» قبل كده: منزعجوش
            close()
            askSheet(act, Ui(act, Themes.current()), Themes.current(), force, onDone)
        } catch (t: Throwable) { LogStore.err("Onboarding:ask", t); onDone() }
    }

    private fun askSheet(act: Activity, ui: Ui, th: Theme, force: Boolean, onDone: () -> Unit) {
        if (!Design.isNeo()) return askSheetClassic(act, ui, th, force, onDone)
        val gem = ui.input(EngineRegistry.current().keyHint, "")
        var finished = false
        fun done() { if (!finished) { finished = true; onDone() } }
        lateinit var d: Dialog
        fun save(): Boolean {
            val m = gem.text.toString().trim()
            if (m.isEmpty()) return false
            return EngineRegistry.current().keys.add(m) || EngineRegistry.current().keys.has(m)
        }
        val views = mutableListOf<View>(
            ui.text(if (force) "🔑 الترجمة محتاجة مفتاح" else "👋 أهلاً بيك في Joyboy", 18f, th.text, true),
            ui.text(if (force) "ضيف مفتاح ${EngineRegistry.nm} ودوس حفظ — والترجمة هتبدأ لوحدها." else "عشان الترجمة تشتغل محتاج مفتاح ${EngineRegistry.nm} واحد على الأقل.", 13.5f, th.text),
            // (v2010 — طلب علي) مكان المفتاح باين في نفس الشيت (مش مستخبي في الـhint بس)
            ui.text("🔗 " + EngineRegistry.current().keyHint, 12.5f, th.muted),
            gem,
            ui.button("💾 حفظ وابدأ", true) {
                val mk = gem.text.toString().trim()
                if (mk.isNotEmpty() && (try { EngineRegistry.current().keyLane(mk) } catch (_: Throwable) { 0 }) == 2) {   // (v1780) المفتاح محطوط في مسار الشاشة: سؤال نعم/لأ
                    LaneKeys.ask(act, "المفتاح محطوط في الوضع التاني، يتمسح من هناك؟") { yes -> if (yes && (try { EngineRegistry.current().moveKey(mk, false) } catch (_: Throwable) { false })) { Cfg.put(FLAG, "1"); close(); Notice.show(act, "✅ المفتاح اتجهز — ابدأ الترجمة", 3000L) } else Notice.show(act, "سيبت المفتاح في وضع الشاشة — عدّل حرف منه أو امسحه من الإعدادات", 2800L) }

                    return@button
                }
                if (!save()) { Notice.show(act, "ضيف مفتاح ${EngineRegistry.nm} الأول", 2400L); return@button }
                Cfg.put(FLAG, "1"); close(); Notice.show(act, "✅ المفتاح اتجهز — ابدأ الترجمة", 3000L)
            },
            ui.button("❓ معييش مفتاح — إزاي أجيبه؟", false) {
                try { EngineRegistry.current().keyGuide(act) { k -> if (k.isNotEmpty()) { gem.setText(k); if (save()) { Cfg.put(FLAG, "1"); close(); Notice.show(act, "✅ المفتاح اتجهز", 3000L) } } } } catch (t: Throwable) { LogStore.err("Onboarding:guide", t) }
            },
            ui.button(if (force) "إلغاء" else "بعدين", false) {
                Cfg.put(FLAG, "1"); if (!force) Cfg.put("key_later", "1"); close()
            },
            ui.text("المفاتيح بتتحفظ على الموبايل بس ومبتتبعتش لأي حد غير جوجل.", 12f, th.muted)
        )
        d = jbSheet(act, ui, th, views); dlg = d
        d.setOnDismissListener { done() }; d.show()
    }

    /** لوح من تحت بالتصميم الجديد. مابيتقفلش غير بزرار (زي الأول) */
    private fun jbSheet(act: Activity, ui: Ui, th: Theme, views: List<View>): Dialog {
        val dm = act.resources.displayMetrics
        val land = dm.widthPixels > dm.heightPixels
        val d = GDialog(act); d.sheet = true
        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir
            setPadding(ui.dp(14), ui.dp(16), ui.dp(14), ui.dp(18)); background = JbUi.sheetBg(th, dm.density)
        }
        if (!land) root.addView(JbHero(act, th, JbUi.fx(act), "🔑", th.primary), LinearLayout.LayoutParams(-1, ui.dp(94)))
        for (v in views) {
            if (v is TextView && v !is android.widget.EditText) v.gravity = Gravity.CENTER
            if (v is android.widget.Button) v.minHeight = ui.dp(50)
            root.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        }
        d.setContentView(MaxHeightScroll(act, (dm.heightPixels * 0.92f).toInt()).apply { isVerticalScrollBarEnabled = false; addView(root) })
        d.setCancelable(false)
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(0)); setGravity(Gravity.BOTTOM); setWindowAnimations(0)
            setLayout(if (land) minOf(dm.widthPixels, ui.dp(520)) else -1, -2)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        return d
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun askSheetClassic(act: Activity, ui: Ui, th: Theme, force: Boolean, onDone: () -> Unit) {
        val gem = ui.input(EngineRegistry.current().keyHint, "")
        var finished = false
        fun done() { if (!finished) { finished = true; onDone() } }
        lateinit var d: Dialog
        fun save(): Boolean {
            val m = gem.text.toString().trim()
            if (m.isEmpty()) return false
            return EngineRegistry.current().keys.add(m) || EngineRegistry.current().keys.has(m)
        }
        val views = mutableListOf<View>(
            ui.text(if (force) "🔑 الترجمة محتاجة مفتاح" else "👋 أهلاً بيك في Joyboy", 18f, th.text, true),
            ui.text(if (force) "ضيف مفتاح ${EngineRegistry.nm} ودوس حفظ — والترجمة هتبدأ لوحدها." else "عشان الترجمة تشتغل محتاج مفتاح ${EngineRegistry.nm} واحد على الأقل.", 13.5f, th.text),
            // (v2010 — طلب علي) مكان المفتاح باين في نفس الشيت (مش مستخبي في الـhint بس)
            ui.text("🔗 " + EngineRegistry.current().keyHint, 12.5f, th.muted),
            gem,
            ui.button("💾 حفظ وابدأ", true) {
                val mk = gem.text.toString().trim()
                if (mk.isNotEmpty() && (try { EngineRegistry.current().keyLane(mk) } catch (_: Throwable) { 0 }) == 2) {   // (v1780) المفتاح محطوط في مسار الشاشة: سؤال نعم/لأ
                    LaneKeys.ask(act, "المفتاح محطوط في الوضع التاني، يتمسح من هناك؟") { yes -> if (yes && (try { EngineRegistry.current().moveKey(mk, false) } catch (_: Throwable) { false })) { Cfg.put(FLAG, "1"); close(); Notice.show(act, "✅ المفتاح اتجهز — ابدأ الترجمة", 3000L) } else Notice.show(act, "سيبت المفتاح في وضع الشاشة — عدّل حرف منه أو امسحه من الإعدادات", 2800L) }

                    return@button
                }
                if (!save()) { Notice.show(act, "ضيف مفتاح ${EngineRegistry.nm} الأول", 2400L); return@button }
                Cfg.put(FLAG, "1"); close(); Notice.show(act, "✅ المفتاح اتجهز — ابدأ الترجمة", 3000L)
            },
            ui.button("❓ معييش مفتاح — إزاي أجيبه؟", false) {
                try { EngineRegistry.current().keyGuide(act) { k -> if (k.isNotEmpty()) { gem.setText(k); if (save()) { Cfg.put(FLAG, "1"); close(); Notice.show(act, "✅ المفتاح اتجهز", 3000L) } } } } catch (t: Throwable) { LogStore.err("Onboarding:guide", t) }
            },
            ui.button(if (force) "إلغاء" else "بعدين", false) {
                Cfg.put(FLAG, "1"); if (!force) Cfg.put("key_later", "1"); close()
            },
            ui.text("المفاتيح بتتحفظ على الموبايل بس ومبتتبعتش لأي حد غير جوجل.", 12f, th.muted)
        )
        d = ui.sheet(act, if (force) "مفتاح ${EngineRegistry.nm}" else "الإعداد الأول", views, false); dlg = d
        d.setOnDismissListener { done() }; d.show()
    }
}
