package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView

/** (v2335) قوايم ⋮ في «نيو»: الأكتر استخدامًا كروت فوق، والباقي مجموعات بعنوان. مفيش بند بيضيع. */
object NeoMenu {
    private val top = listOf("تشغيل", "شغّل", "كمّل", "مشاركة", "مسح", "حذف", "معاينة")
    private val groups = listOf(
        "الطابور" to listOf("بعد الحالية", "قايمة التشغيل", "لليستة", "لقايمة"),
        "التلفزيون والتحميل" to listOf("التلفزيون", "تحميل"),
        "أماكن" to listOf("من رابط", "من الملفات", "المصطادة", "المخفي", "ترجمة"),
        "المكتبة" to listOf("إحصائيات", "مكرر", "المفضلة", "غير مُشاهَد", "قيد المشاهدة", "المقيّمة", "المرشّح"),
        "الملف" to listOf("تسمية", "نقل", "إخفاء", "إظهار", "نسخ", "تفاصيل", "تحديد", "لينك", "الرابط", "الخلفية", "صور"))

    fun show(act: Activity, ui: Ui, th: Theme, items: List<Pair<String, () -> Unit>>) {
        val d = act.resources.displayMetrics.density
        var dlg: Dialog? = null
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = I18n.pageDir; setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(16)) }
        val tiles = items.filter { it.first.length < 34 && top.any { k -> it.first.contains(k) } }.take(4)
        fun cell(it: Pair<String, () -> Unit>, lines: Int) = ui.text(it.first, 13f, th.text, true).apply {
            gravity = Gravity.CENTER; maxLines = lines; minHeight = ui.dp(54); isFocusable = true
            setPadding(ui.dp(6), ui.dp(8), ui.dp(6), ui.dp(8))
            background = JbUi.surface(th, 15 * d, d, false); Glass.pressable(this)
            setOnClickListener { _ -> dlg?.dismiss(); it.second() }
        }
        fun rows(list: List<Pair<String, () -> Unit>>, n: Int) {
            list.chunked(n).forEach { chunk ->
                val row = LinearLayout(act).apply { layoutDirection = I18n.pageDir }
                chunk.forEach { row.addView(cell(it, 3), LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)) }) }
                col.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
        }
        if (tiles.isNotEmpty()) rows(tiles, tiles.size)
        var rest = items.filter { it !in tiles }
        fun section(name: String, list: List<Pair<String, () -> Unit>>) {
            if (list.isEmpty()) return
            col.addView(ui.text(name, 12f, th.muted, true).apply { setPadding(ui.dp(6), ui.dp(12), ui.dp(6), ui.dp(2)) })
            rows(list, 2)
        }
        for ((name, keys) in groups) {
            val part = rest.filter { keys.any { k -> it.first.contains(k) } }
            rest = rest.filter { it !in part }
            section(name, part)
        }
        section("كمان", rest)
        dlg = JbSheet.show(act, ScrollView(act).apply { addView(col) })
        JoyFx.cascade(col)
    }
}
