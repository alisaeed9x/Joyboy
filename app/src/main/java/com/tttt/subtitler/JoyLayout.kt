package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.devson.nvplayerlite.NvLayout
import com.devson.nvplayerlite.NvPlaced
import org.json.JSONArray
import org.json.JSONObject

/** (v2141) زرار من أزرار Joyboy بيتركّب على شبكة المشغّل. span = عدد الخانات اللي بياخدها عرضًا (الكبسولات أكتر من خانة) */
class LItem(val id: String, val icon: String, val label: String, val span: Int)

/** (v2141) خانة في الشبكة */
class LPos(val id: String, val col: Int, val row: Int)

/**
 * (v2141) شبكة أزرار Joyboy — المالك الوحيد لمكان كل زرار على أي مشغّل بيركّب الأزرار (مش بتذكر اسم مشغّل).
 * الشاشة مقسومة COLS × ROWS خانة. الخانات المحجوزة (شريط التقدّم + أزرار التشغيل الأساسية) مش بتتحط فيها أزرار.
 * التخزين: مفتاح jlay.<مشغّل> = JSON. التصدير/الاسترجاع بنفس الـJSON.
 */
object JoyLayout {
    const val COLS = 8
    const val ROWS = 5

    val ITEMS: List<LItem> = listOf(
        LItem("translate", "🌐", "ترجم (ابدأ / إيقاف مؤقت)", 2),
        LItem("tr_settings", "🎛", "إعدادات الترجمة", 1),
        LItem("tr_stop", "⏹", "وقف الترجمة", 1),
        LItem("sentences", "💬", "الجمل", 1),
        LItem("log", "📜", "اللوج", 1),
        LItem("cap_count", "🔊", "كبسولة النسبة وعدد الجمل", 3),
        LItem("cap_net", "🌐", "كبسولة النت", 2)
    )

    /** التركيبة الافتراضية (بتتغيّر لما علي يبعت تصدير شكله) */
    const val DEFAULT_JSON = "{\"v\":1,\"items\":[{\"id\":\"cap_count\",\"c\":3,\"r\":0},{\"id\":\"cap_net\",\"c\":6,\"r\":0},{\"id\":\"translate\",\"c\":0,\"r\":1},{\"id\":\"tr_settings\",\"c\":2,\"r\":1},{\"id\":\"sentences\",\"c\":3,\"r\":1},{\"id\":\"log\",\"c\":4,\"r\":1}]}"

    fun item(id: String): LItem? = ITEMS.firstOrNull { it.id == id }

    /** خانة محجوزة: صف شريط التقدّم تحت + أزرار التشغيل (السابق · تشغيل · التالي) في النص */
    fun blocked(col: Int, row: Int): Boolean = row == ROWS - 1 || (row == 2 && col in 2..5)

    fun key(player: String): String = "jlay." + player

    fun stored(player: String): String = try { Cfg.str(key(player), "").ifBlank { DEFAULT_JSON } } catch (_: Throwable) { DEFAULT_JSON }

    fun load(player: String): List<LPos> = parse(stored(player)) ?: (parse(DEFAULT_JSON) ?: emptyList())

    fun save(player: String, l: List<LPos>) { try { Cfg.put(key(player), toJson(l)) } catch (_: Throwable) {} }

    fun reset(player: String) { try { Cfg.put(key(player), "") } catch (_: Throwable) {} }

    fun toJson(l: List<LPos>): String {
        val a = JSONArray()
        for (p in l) a.put(JSONObject().put("id", p.id).put("c", p.col).put("r", p.row))
        return JSONObject().put("v", 1).put("items", a).toString()
    }

    /** null لو النص مش JSON صالح. العناصر المجهولة/المتداخلة/في خانات محجوزة بتتشال */
    fun parse(s: String): List<LPos>? {
        val arr = try { JSONObject(s.trim()).optJSONArray("items") } catch (_: Throwable) { null } ?: return null
        val out = ArrayList<LPos>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id"); val c = o.optInt("c", -1); val r = o.optInt("r", -1)
            if (item(id) == null || out.any { it.id == id }) continue
            if (fits(out, id, c, r)) out.add(LPos(id, c, r))
        }
        return out
    }

    /** هل الزرار id يتحط في (col,row) من غير ما يخرج برّه أو يدخل خانة محجوزة أو يتداخل مع غيره */
    fun fits(cur: List<LPos>, id: String, col: Int, row: Int): Boolean {
        val it0 = item(id) ?: return false
        if (row !in 0 until ROWS || col < 0 || col + it0.span > COLS) return false
        for (c in col until col + it0.span) {
            if (blocked(c, row)) return false
            if (occupant(cur, c, row, id) != null) return false
        }
        return true
    }

    fun occupant(cur: List<LPos>, col: Int, row: Int, except: String = ""): LPos? =
        cur.firstOrNull { p -> p.id != except && p.row == row && col >= p.col && col < p.col + (item(p.id)?.span ?: 1) }

    /** اللي المشغّل بيعرضه (بيتنده من وصلة المشغّل) */
    fun forPlayer(player: String): NvLayout = NvLayout(COLS, ROWS, load(player).map { NvPlaced(it.id, it.col, it.row, item(it.id)?.span ?: 1) })
}

/** (v2141) محرّر الشبكة: شاشة تمثيلية للمشغّل فيها «+» في كل خانة فاضية. editable=false للمعاينة بس */
class JoyLayoutEditor(private val act: Activity, private val ui: Ui, private val th: Theme, private val player: String) {
    private var moving: String = ""

    private fun dp(v: Int) = ui.dp(v)

    private fun chip(text: String, bg: Int, fg: Int, stroke: Int = 0): TextView = TextView(act).apply {
        this.text = text; setTextColor(fg); textSize = 12f; gravity = Gravity.CENTER; maxLines = 1; includeFontPadding = false
        background = GradientDrawable().apply { setColor(bg); cornerRadius = dp(8).toFloat(); if (stroke != 0) setStroke(dp(1), stroke) }
    }

    /** بيبني الشاشة التمثيلية. onCell/onItem null = معاينة بس */
    fun mock(list: List<LPos>, onCell: ((Int, Int) -> Unit)?, onItem: ((LPos) -> Unit)?): View {
        val wPx = act.resources.displayMetrics.widthPixels - dp(40)
        val cw = wPx / JoyLayout.COLS
        val ch = (cw * 1.25f).toInt()
        val box = FrameLayout(act).apply { background = GradientDrawable().apply { setColor(0xFF0B0B0D.toInt()); cornerRadius = dp(12).toFloat() } }
        fun put(v: View, c: Int, r: Int, spanC: Int) {
            box.addView(v, FrameLayout.LayoutParams(cw * spanC - dp(4), ch - dp(4)).apply { leftMargin = c * cw + dp(2); topMargin = r * ch + dp(2) })
        }
        val R = JoyLayout.ROWS - 1
        put(chip("━━━━ شريط التقدّم + أزرار المشغّل ━━━━", 0xFF1E1E22.toInt(), 0xFF8A8A92.toInt()), 0, R, JoyLayout.COLS)
        put(chip("⏮  ▶  ⏭\nثابتة", 0xFF1E1E22.toInt(), 0xFF8A8A92.toInt()), 2, 2, 4)
        for (r in 0 until JoyLayout.ROWS) for (c in 0 until JoyLayout.COLS) {
            if (JoyLayout.blocked(c, r)) continue
            if (JoyLayout.occupant(list, c, r) != null) continue
            val plus = chip("+", 0x14FFFFFF, 0x99FFFFFF.toInt(), 0x22FFFFFF)
            if (onCell != null) plus.setOnClickListener { onCell(c, r) }
            put(plus, c, r, 1)
        }
        for (p in list) {
            val it0 = JoyLayout.item(p.id) ?: continue
            val v = chip(it0.icon + (if (it0.span > 1) " " + it0.label.substringBefore(" (") else ""), th.primary, if (th.isLight) Color.WHITE else Color.BLACK)
            if (onItem != null) v.setOnClickListener { onItem(p) }
            put(v, p.col, p.row, it0.span)
        }
        box.layoutParams = LinearLayout.LayoutParams(wPx, ch * JoyLayout.ROWS)
        return box
    }

    fun panel(): View {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        fun render() {
            col.removeAllViews()
            val list = JoyLayout.load(player)
            val note = if (moving.isNotEmpty()) "اختار الخانة الجديدة لـ «" + (JoyLayout.item(moving)?.label ?: "") + "»" else "دوس «+» عشان تضيف زرار. دوس على زرار موجود عشان تنقله أو تشيله."
            col.addView(ui.text(note, 12f, th.muted).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir })
            col.addView(mock(list, { c, r -> pickAt(list, c, r) { render() } }, { p -> editItem(p) { render() } }))
            col.addView(ui.button("📤 تصدير الشكل (نسخ)") { export() })
            col.addView(ui.button("📥 استرجاع شكل (لصق)") { importIt { render() } })
            col.addView(ui.button("↩ الشكل الافتراضي") { JoyLayout.reset(player); moving = ""; render() })
        }
        render()
        return col
    }

    private fun pickAt(list: List<LPos>, c: Int, r: Int, done: () -> Unit) {
        if (moving.isNotEmpty()) {
            val id = moving; val rest = list.filter { it.id != id }
            if (JoyLayout.fits(rest, id, c, r)) { JoyLayout.save(player, rest + LPos(id, c, r)); moving = "" }
            else android.widget.Toast.makeText(act, "مش هيتحط هنا — مكان ضيّق أو محجوز", android.widget.Toast.LENGTH_SHORT).show()
            done(); return
        }
        val free = JoyLayout.ITEMS.filter { i -> list.none { it.id == i.id } && JoyLayout.fits(list, i.id, c, r) }
        if (free.isEmpty()) { android.widget.Toast.makeText(act, "مفيش زرار يناسب الخانة دي", android.widget.Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(act).setTitle("إضافة زرار")
            .setItems(free.map { it.icon + " " + it.label }.toTypedArray()) { _, i -> JoyLayout.save(player, list + LPos(free[i].id, c, r)); done() }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun editItem(p: LPos, done: () -> Unit) {
        val name = JoyLayout.item(p.id)?.let { it.icon + " " + it.label } ?: p.id
        AlertDialog.Builder(act).setTitle(name)
            .setItems(arrayOf("↔ انقل", "🗑 شيل")) { _, i ->
                if (i == 0) { moving = p.id; JoyLayout.save(player, JoyLayout.load(player).filter { it.id != p.id }) }
                else JoyLayout.save(player, JoyLayout.load(player).filter { it.id != p.id })
                done()
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun export() {
        try {
            val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Joyboy layout", JoyLayout.toJson(JoyLayout.load(player))))
            android.widget.Toast.makeText(act, "📋 اتنسخ — الصقه في الشات", android.widget.Toast.LENGTH_LONG).show()
        } catch (_: Throwable) { android.widget.Toast.makeText(act, "⚠ النسخ فشل", android.widget.Toast.LENGTH_SHORT).show() }
    }

    private fun importIt(done: () -> Unit) {
        val clip = try { (act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.text?.toString() ?: "" } catch (_: Throwable) { "" }
        val et = EditText(act).apply { setText(clip); minLines = 4; gravity = Gravity.TOP or Gravity.START; textSize = 12f }
        AlertDialog.Builder(act).setTitle("الصق الشكل هنا").setView(et)
            .setPositiveButton("عاين") { _, _ ->
                val l = JoyLayout.parse(et.text.toString())
                if (l == null) { android.widget.Toast.makeText(act, "⚠ النص مش شكل صالح", android.widget.Toast.LENGTH_LONG).show(); return@setPositiveButton }
                val sv = android.widget.ScrollView(act).apply { addView(LinearLayout(act).apply { setPadding(dp(20), dp(8), dp(20), 0); layoutDirection = View.LAYOUT_DIRECTION_LTR; addView(mock(l, null, null)) }) }
                AlertDialog.Builder(act).setTitle("هل تريد الاسترجاع؟").setView(sv)
                    .setPositiveButton("نعم") { _, _ -> JoyLayout.save(player, l); moving = ""; done() }
                    .setNegativeButton("لأ", null).show()
            }.setNegativeButton("إلغاء", null).show()
    }
}
