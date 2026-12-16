package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** (v1260) عرض ملاحظات الإصدار: كل بند مرقّم في سطره وعليه كبسولة ملوّنة (ميزة جديدة/ميزة أخضر · تحسين/تعديل أزرق · حذف أحمر · إصلاح برتقالي)، وقسم «ملاحظات» في الآخر. صيغة البند: «1. [إصلاح] النص». (v1328) «ميزة» و«تحسين» بقوا بادجات ملونة زي «إصلاح» بالظبط (بطلب علي) */
object Notes {
    private val chips = linkedMapOf("ميزة جديدة" to 0xFF2E9E5B.toInt(), "ميزة" to 0xFF2E9E5B.toInt(), "تعديل" to JT.CHAMP.toInt(), "تحسين" to JT.CHAMP.toInt(), "حذف" to 0xFFD9453D.toInt(), "إصلاح" to 0xFFF08A24.toInt())   // (v1328) كل أنواع البنود بتطلع بادج ملوّن مش «إصلاح» بس
    private val itemRe = Regex("^(\\d+)[.)]\\s+(.*)$")
    private val chipRe = Regex("^\\[([^\\]]+)]\\s*(.*)$")

    private class Sec(val name: String) { val items = ArrayList<Pair<String, String>>() }

    /** (v1318) استنتاج لون الكبسولة من اسم القسم لما البند نفسه مفيهوش [تسمية] */
    private fun chipOf(sec: String): String = when {
        sec.contains("إصلاح") -> "إصلاح"
        sec.contains("جديد") || sec.contains("ميز") || sec.contains("إضاف") -> "ميزة جديدة"
        sec.contains("حذف") || sec.contains("إزال") || sec.contains("إلغاء") -> "حذف"
        sec.contains("تعديل") -> "تعديل"
        sec.contains("تحسين") -> "تحسين"
        else -> ""
    }

    // (v1846 — بطلب علي) سجل التغييرات للمستخدم بس: أسماء ملفات وكلام بيلد/بوابات/اختبار مابيظهرش في الشاشة
    private val junkLine = Regex(
        "\\.kt\\b|\\.gradle\\b|\\.yml\\b|\\.sh\\b|kcheck|detekt|workflow|\\bjob\\b|\\bCI\\b|NDK|compile|كومبايلر|البوابات|\\bgates?\\b|" +
            "البيلد|بيلد|البناء|السيرفر|الريبو|\\bcommit\\b|\\bdiff\\b|\\bgrep\\b|\\brg\\b|kt_manifest|\\bmanifest\\b|pull request|\\bbranch\\b|الباتش|\\bpatch\\b",
        RegexOption.IGNORE_CASE)
    private const val CHANGES_SEC = "التغييرات"   // (v1846) أي قسم داخلي بيتجمّع تحت الاسم ده
    private val latinTok = Regex("[A-Za-z_][A-Za-z0-9_]{2,}")
    private val okTok = Regex("(?i)^(pip|youtube|apk|mp4|m3u8|tv|ok|srt)$|^v?\\d+([.]\\d+)*$")
    /** سطر فيه كود أو اسم دالة/ملف — مش للمستخدم. الكلمة الإنجليزية العادية (زي blur) مسموحة */
    private fun codeish(s: String): Boolean {
        if (s.contains('`') || s.contains("()") || s.contains("->") || s.contains(" = ") || s.contains("=>") || s.contains("_")) return true
        return latinTok.findAll(s).any { w -> !okTok.matches(w.value) && !w.value.all { it.isLowerCase() } }
    }
    /** أقسام المستخدم (صيغة AI_GUIDE)؛ أي قسم تاني مش بيظهر باسمه */
    private fun userSec(n: String): Boolean = n.contains("اتصلح") || n.contains("جديد") || n.contains("اتشال") || n.contains("خد بالك") ||
        n.contains("ملاحظات") || n.contains("تعديل") || n.contains("تحسين") || n.contains("ميزة") || n.contains("حذف")

    /** (v1318) توحيد صيغة الملاحظات قبل العرض: بيفهم البنود المسطرة (- / • / *) والبولد ** وعناوين الأقسام من غير ## — رجّع الباتش نوتس الملونة بعد ما صيغة ملفات CHANGES اتغيّرت لـmarkdown عادي */
    private fun norm(text: String): List<String> {
        val out = ArrayList<String>()
        var sec = ""
        var lastSec = ""
        var n = 0
        val src = Regex("<details[\\s\\S]*?</details>", RegexOption.IGNORE_CASE).replace(text, "")   // (v1846) التفاصيل التقنية مش بتظهر للمستخدم
        for (raw0 in src.lines()) {
            val ln = raw0.trim().replace("**", "").replace(Regex("<[^>]+>"), "")
            if (ln.isEmpty() || ln.startsWith(">") || Regex("^-{3,}$").matches(ln)) continue
            if (ln.contains("compile", true) && ln.contains("اتجر")) continue   // (v1742 — بطلب علي) سطر «ما اتعملش compile» مش بيظهر خالص
            if (junkLine.containsMatchIn(ln)) continue   // (v1846) سطر تقني/اسم ملف: مش للمستخدم
            if (codeish(ln)) continue   // (v1846) كود أو اسم دالة
            if (ln.startsWith("▌") || ln.startsWith("#")) { val h = ln.trimStart('▌', '#', ' ').trim(); sec = if (userSec(h)) h else CHANGES_SEC; if (sec != lastSec) { lastSec = sec; out.add("▌" + sec) }; continue }
            val m = Regex("^[-*•]\\s+|^\\d+[.)]\\s+").find(ln)
            if (m != null) {
                var body = ln.substring(m.range.last + 1).trim()
                body = Regex("^[\\p{So}\\s]+").replace(body, "")   // شيل الإيموجي من أول البند
                if (body.isEmpty()) continue
                n += 1
                val chip = if (Regex("^\\[[^]]+]").containsMatchIn(body)) "" else chipOf(sec)
                out.add(n.toString() + ". " + (if (chip.isNotEmpty()) "[$chip] " else "") + body)
                continue
            }
            if (ln.length <= 42 && chipOf(ln).isNotEmpty()) { sec = ln; out.add("▌" + ln); continue }   // عنوان قسم من غير ##
            out.add(ln)
        }
        return out
    }

    fun render(a: Activity, ui: Ui, th: Theme, text: String): View {
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val secs = ArrayList<Sec>()
        var cur: Sec? = null
        for (raw in norm(text)) {   // (v1318)
            val ln = raw.trim()
            if (ln.isEmpty()) continue
            if (ln.startsWith("▌") || ln.startsWith("#")) { cur = Sec(ln.trimStart('▌', '#', ' ')); secs.add(cur); continue }
            if (cur == null) { cur = Sec(""); secs.add(cur) }
            val m = itemRe.find(ln)
            val body = m?.groupValues?.get(2) ?: ln
            val cm = chipRe.find(body)
            if (cm != null && chips.containsKey(cm.groupValues[1].trim())) cur.items.add(cm.groupValues[1].trim() to cm.groupValues[2])
            else if (m == null && cur.items.isNotEmpty()) { val l = cur.items.removeAt(cur.items.size - 1); cur.items.add(l.first to (l.second + " " + body)) }
            else cur.items.add("" to body)
        }
        // (v1742 — بطلب علي) كل قسم زرار عليه بادج بعدد بنوده؛ الضغط يعرض البنود مترقمة تحته. «عام» (البنود من غير عنوان) آخر زرار.
        val named = secs.filter { it.items.isNotEmpty() }.map { if (it.name.isEmpty()) Sec(CHANGES_SEC).also { g -> g.items.addAll(it.items) } else it }
        val ordered = named.filter { it.name != CHANGES_SEC && !it.name.contains("ملاحظات") } + named.filter { it.name.contains("ملاحظات") } + named.filter { it.name == CHANGES_SEC }
        if (ordered.isEmpty()) return TextView(a).apply { this.text = "مفيش تفاصيل للمستخدم في النسخة دي."; textSize = 14f; setTextColor(th.muted); setPadding(0, ui.dp(10), 0, 0) }
        val bar = FlowRow(a).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val body0 = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val btns = ArrayList<LinearLayout>()
        fun showSec(s: Sec) {
            body0.removeAllViews()
            var n = 0
            for ((lab, body) in s.items) {
                n++
                val item = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                val top = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
                top.addView(ui.text("$n.", 14f, th.muted, true).apply { setPadding(0, 0, ui.dp(8), 0) })
                if (lab.isNotEmpty()) top.addView(TextView(a).apply {
                    this.text = lab; textSize = 11.5f; setTextColor(Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD); includeFontPadding = false
                    setPadding(ui.dp(10), ui.dp(3), ui.dp(10), ui.dp(4))
                    background = GradientDrawable().apply { setColor(chips[lab] ?: 0xFF888888.toInt()); cornerRadius = ui.dp(12).toFloat() }
                })
                item.addView(top)
                item.addView(ui.text(body, 14f, th.text).apply { setLineSpacing(0f, 1.15f) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
                body0.addView(item, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10) })
            }
        }
        fun mark(sel: Int) {
            for (i in btns.indices) btns[i].background = GradientDrawable().apply {
                setColor(if (i == sel) th.primary else 0x22888888); cornerRadius = ui.dp(16).toFloat()
            }
        }
        ordered.forEachIndexed { i, s ->
            val btn = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(12), ui.dp(7), ui.dp(8), ui.dp(7)) }
            btn.addView(ui.text(s.name, 14f, th.text, true).apply { setPadding(0, 0, ui.dp(8), 0) })
            btn.addView(TextView(a).apply {
                this.text = s.items.size.toString(); textSize = 12f; setTextColor(Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD); includeFontPadding = false
                gravity = Gravity.CENTER; minWidth = ui.dp(22)
                setPadding(ui.dp(6), ui.dp(2), ui.dp(6), ui.dp(3))
                background = GradientDrawable().apply { setColor(0xFFE53935.toInt()); cornerRadius = ui.dp(11).toFloat() }
            })
            btn.setOnClickListener { showSec(s); mark(i) }
            btns.add(btn)
            bar.addView(btn, android.view.ViewGroup.MarginLayoutParams(-2, -2).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
        }
        col.addView(bar, LinearLayout.LayoutParams(-1, -2))
        col.addView(body0, LinearLayout.LayoutParams(-1, -2))
        showSec(ordered[0]); mark(0)
        return col
    }
}
