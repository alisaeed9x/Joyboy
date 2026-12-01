package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.view.View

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

    private fun gate(act: Activity, ui: Ui, th: Theme) {
        val gem = ui.input(EngineRegistry.current().keyHint, "")
        lateinit var d: Dialog
        fun save(): Boolean {
            val m = gem.text.toString().trim()
            if (m.isEmpty()) return false
            return EngineRegistry.current().keys.add(m) || EngineRegistry.current().keys.has(m)
        }
        val views = listOf<View>(
            ui.text("👋 أهلاً بيك في Joyboy", 18f, th.text, true),
            ui.text("عشان الترجمة تشتغل محتاج مفتاح ${EngineRegistry.nm} واحد على الأقل.", 13.5f, th.text),
            gem,
            ui.button("💾 حفظ وابدأ", true) {
                if (!save()) { Notice.show(act, "ضيف مفتاح ${EngineRegistry.nm} الأول", 2400L); return@button }
                Cfg.put(FLAG, "1"); close(); Notice.show(act, "✅ المفتاح اتجهز — ابدأ الترجمة", 3000L)
            },
            ui.text("المفاتيح بتتحفظ على الموبايل بس ومبتتبعتش لأي حد غير جوجل.", 12f, th.muted)
        )
        d = ui.sheet(act, "الإعداد الأول", views, false); dlg = d; d.show()
    }
}
