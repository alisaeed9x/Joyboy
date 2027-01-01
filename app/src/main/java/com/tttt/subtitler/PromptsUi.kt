package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout

/**
 * (v289) شاشة البرومبتات (الإعدادات ← 🌐 الترجمة ← 📝 البرومبتات).
 * قايمة بكل البرومبتات (PromptCatalog) ← دوسة على واحد تفتحه: تشوف النص الحالي، تنسخه، تلصق بدله نص تاني، تحفظ.
 * المحفوظ بيتستخدم فورًا بدل الأصلي (PromptStore) ومن «↩ رجّع الأصلي» بيرجع زي ما كان.
 */
object PromptsUi {
    private val openSecs = HashSet<String>()

    /** قراءة ملفات assets الأصلية (من غير أي تعديل) عشان «الأصلي» يفضل متاح دايمًا */
    private fun rawReader(act: Activity): (String) -> String =
        { p -> act.assets.open(p).bufferedReader(Charsets.UTF_8).use { it.readText() } }

    fun show(act: Activity, ui: Ui, assetRoot: String = "") {
        val th = ui.th
        val raw = rawReader(act)
        val neo = Design.isNeo() && !TvFocus.onCtx(act)
        val read: (String) -> String = { p -> raw(assetRoot + p) }   // (v1517) R1: جذر assets بيجي من المحرك المالك للمحرر
        var lang = Cfg.str("lang", "فصحى")
        var style = Cfg.str("style", "تلقائي")
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val dlg = ui.sheet(act, "📝 البرومبتات", listOf(box), false)

        fun collapsible(title: String, note: String, body: View, info: String = ""): View {
            val c = ui.card()
            if (neo) {
                c.background = JbUi.surface(th, ui.dp(18).toFloat(), act.resources.displayMetrics.density)
                c.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) }
            }
            val open = openSecs.contains(title)
            val head = ui.text((if (open) "▾ " else "▸ ") + title, 15f, th.primary, true).apply { setPadding(0, ui.dp(6), 0, ui.dp(6)) }
            if (neo) { head.minHeight = ui.dp(40); head.isFocusable = true }
            val inner = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; visibility = if (open) View.VISIBLE else View.GONE }
            if (note.isNotBlank()) inner.addView(ui.text(note, 12f, th.muted))
            inner.addView(body)
            Glass.pressable(head)
            head.setOnClickListener {
                val o = inner.visibility != View.VISIBLE
                if (o) openSecs.add(title) else openSecs.remove(title)
                inner.visibility = if (o) View.VISIBLE else View.GONE
                head.text = (if (o) "▾ " else "▸ ") + title
            }
            c.addView(head)
            if (neo && info.isNotEmpty()) c.addView(ui.text(info, 12f, th.muted))
            c.addView(inner)
            return c
        }

        lateinit var render: () -> Unit

        fun row(e: PEntry): View {
            val mod = PromptStore.has(e.key)
            if (neo) {
                val sub = listOf(if (mod) "✏ معدّل — بيتستخدم النص بتاعك" else "", e.note).filter { it.isNotBlank() }.joinToString("\n")
                return JbUi.row(act, ui, th, e.title, sub, mod) { edit(act, ui, e) { render() } }.apply {
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) }
                }
            }
            val r = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
                background = ui.jbPane(mod)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, ui.dp(3), 0, ui.dp(3)) }
            }
            Glass.pressable(r)
            r.addView(ui.text((if (mod) "✏ " else "") + e.title, 14f, th.text, true))
            if (mod) r.addView(ui.text("معدّل — بيتستخدم النص بتاعك", 11f, th.primary))
            if (e.note.isNotBlank()) r.addView(ui.text(e.note, 11f, th.muted))
            r.setOnClickListener { edit(act, ui, e) { render() } }
            return r
        }

        render = {
            box.removeAllViews()
            box.addView(ui.noHint())
            val n = PromptStore.count()
            if (n > 0) {
                box.addView(ui.button("↩ رجّع كل البرومبتات للأصلي ($n معدّل)") {
                    GAlert(act).setMessage("ترجّع $n برومبت معدّل للأصلي؟")
                        .setPositiveButton("رجّع") { _, _ -> PromptStore.resetAll(); render() }
                        .setNegativeButton("لأ", null).show()
                })
            }
            // قوالب الوضع 1: بتتحدد باللهجة والأسلوب
            val tplBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            lateinit var fillTpl: () -> Unit
            fillTpl = {
                tplBox.removeAllViews()
                try { PromptCatalog.templates(read, lang, style).forEach { tplBox.addView(row(it)) } }
                catch (e: Throwable) { LogStore.err("PromptsUi:tpl", e); tplBox.addView(ui.text("⚠ مش قادر أقرا القوالب: " + (e.message ?: ""), 12f, th.muted)) }
            }
            val pick = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            pick.addView(ui.text("اللهجة", 12f, th.muted))
            pick.addView(ui.chips(PromptCatalog.langs, { lang }) { lang = it; fillTpl() })
            pick.addView(ui.text("الأسلوب", 12f, th.muted))
            pick.addView(ui.chips(PromptCatalog.styles, { style }) { style = it; fillTpl() })
            pick.addView(tplBox)
            fillTpl()
            box.addView(collapsible("📄 قوالب الوضع 1 (حسب لغة الصوت)", "القالب الأساسي في وضع المفاتيح 1. اختار اللهجة والأسلوب وبعدين القالب. التعديل بيتطبّق على القالب ده بس.", pick))
            for (g in PromptCatalog.groups(read)) {
                val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
                g.entries.forEach { body.addView(row(it)) }
                val changed = g.entries.count { PromptStore.has(it.key) }
                box.addView(collapsible(g.title, g.note, body, "${g.entries.size} برومبت" + (if (changed > 0) " · $changed معدّل" else "")))
            }
        }
        render()
        dlg.show()
    }

    private fun edit(act: Activity, ui: Ui, e: PEntry, onDone: () -> Unit) {
        val th = ui.th
        val orig = e.default()
        val cur = PromptStore.pick(e.key, orig)
        val et: EditText = ui.input("نص البرومبت", PromptStore.toEditor(cur), 14)
        et.textSize = 13f
        val views = ArrayList<View>()
        if (e.note.isNotBlank()) views.add(ui.text(e.note, 12f, th.muted))
        val shownOrig = PromptStore.toEditor(orig)
        val need = e.required.filter { shownOrig.contains(it) }
        if (need.isNotEmpty()) views.add(ui.text("⚠ لازم تفضل موجودة في النص: " + need.joinToString("  "), 12f, th.muted))
        views.add(et)
        val d = ui.sheet(act, e.title, views, false, { onDone() })

        fun doSave(text: String) {
            val t = PromptStore.fromEditor(text)
            if (t.isBlank() || t.trim() == orig.trim()) { PromptStore.reset(e.key); Notice.show(act, "↩ ماحصلش تعديل — الأصلي شغّال", 2200L); d.dismiss(); return }
            if (PromptStore.set(e.key, t)) { Notice.show(act, "✅ اتحفظ — بيشتغل من الطلب الجاي", 2400L); d.dismiss() }
            else Notice.show(act, "⚠ ماقدرتش أحفظ الملف", 2800L)
        }

        val body = et.parent as? LinearLayout
        fun add(v: View) { body?.addView(v) ?: views.add(v) }
        val neo = Design.isNeo() && !TvFocus.onCtx(act)
        fun btn(t: String, main: Boolean = false, f: () -> Unit): View =
            if (neo) JbUi.action(act, ui, th, t, main, f) else ui.button(t, main, f)
        /** نيو: زرارين في الصف، والزرار اللي لوحده بياخد العرض كله */
        fun put(list: List<View>) {
            if (!neo) { list.forEach { add(it) }; return }
            list.chunked(2).forEach { pair ->
                val line = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                pair.forEachIndexed { i, v -> line.addView(v, LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = ui.dp(8) }) }
                add(line); (line.layoutParams as? LinearLayout.LayoutParams)?.topMargin = ui.dp(8)
            }
        }
        put(listOf(btn("💾 حفظ", true) {
            val text = et.text.toString()
            val missing = need.filter { !text.contains(it) }
            if (missing.isEmpty()) doSave(text)
            else GAlert(act).setMessage("ناقص من النص: " + missing.joinToString("  ") + "\nالبرومبت ممكن يبوظ من غيرهم. تحفظ برضو؟")
                .setPositiveButton("احفظ برضو") { _, _ -> doSave(text) }
                .setNegativeButton("لأ", null).show()
        }))
        val tools = ArrayList<View>()
        tools.add(btn("📋 انسخ النص ده") {
            try {
                (act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("prompt", et.text.toString()))
                Notice.show(act, "📋 اتنسخ", 1600L)
            } catch (x: Throwable) { LogStore.err("PromptsUi:copy", x); Notice.show(act, "⚠ النسخ فشل", 2200L) }
        })
        tools.add(btn("📥 الصق بدله اللي في الكليبورد") {
            try {
                val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(act)?.toString()
                if (t.isNullOrBlank()) Notice.show(act, "الكليبورد فاضي", 2000L)
                else { et.setText(t); Notice.show(act, "📥 اتلصق في الخانة — دوس 💾 حفظ عشان يشتغل", 2800L) }
            } catch (x: Throwable) { LogStore.err("PromptsUi:paste", x); Notice.show(act, "⚠ اللصق فشل", 2200L) }
        })
        tools.add(btn("📄 حط النص الأصلي في الخانة") { et.setText(shownOrig); Notice.show(act, "اتحط الأصلي في الخانة — دوس 💾 لو عايز تثبّته", 2600L) })
        if (PromptStore.has(e.key)) tools.add(btn("↩ امسح التعديل (رجّع الأصلي)") {
            PromptStore.reset(e.key); Notice.show(act, "↩ رجع الأصلي", 1800L); d.dismiss()
        })
        put(tools)
        d.show()
    }
}
