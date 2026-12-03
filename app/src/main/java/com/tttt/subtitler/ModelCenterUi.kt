package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * (v1572) ⬇ مركز التحميلات (التصميم المعتمد من علي بالمستويين):
 * المستوى الأول: أقسام كبيرة — قسم لكل مجموعة موديلات مسجّلة، بلونها، باسمها ووصفها وحالتها الحية (ناقص/بينزّل/جاهز)، ودوسة بتفتح صفحته.
 * المستوى التاني: صفحة القسم — خلفية بلونه، وكل موديل دايرة جنب التانية متجمّعة بالمجموعة الفرعية (لغة/درجة) من الأصغر للأدق:
 * دايرة فاضية + الحجم = تنزيل · بتتملى بالنسبة ودوسة = إلغاء · مليانة ✔ = منزّل (ضغطة مطوّلة = حذف) · ⭐ مقترح · ⏸ ناقص يكمّل من مكانه.
 * عام ومحايد: بيعرض اللي المحركات سجّلته في ModelDl (الألوان/الأسماء/المجموعات بتيجي مع التسجيل)، ومابيعرفش اسم أي محرك.
 * الألوان بتتشتق من الثيم الحالي (surface/card/text/border + لون القسم) فبتظبط مع كل الثيمات فاتح/داكن/زجاج. ما اتجرّبش على جهاز.
 */
class ModelCenterUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private val main = Handler(Looper.getMainLooper())
    private val painters = ArrayList<() -> Unit>()
    private var dlg: Dialog? = null
    private var inEngine = false
    private lateinit var content: LinearLayout
    private val listener: () -> Unit = { main.post { for (p in painters) try { p() } catch (_: Throwable) {} } }

    private class Sec(
        val key: String, val name: String, val desc: String, val tint: Int, val order: Int,
        val entries: List<ModelDl.Entry>, val extra: Boolean
    )

    private fun lp(w: Int, h: Int, top: Int = 0) = LinearLayout.LayoutParams(w, h).apply { topMargin = ui.dp(top) }

    /** دمج لونين: base هو الأساس و f نسبة اللون التاني — بيخلي التلوين يتبع الثيم تلقائيًا */
    private fun blend(base: Int, over: Int, f: Float): Int {
        val r = (Color.red(base) * (1 - f) + Color.red(over) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(base) * (1 - f) + Color.green(over) * f).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) * (1 - f) + Color.blue(over) * f).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }
    private fun lum(c: Int): Double = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0

    /** الأقسام: مجموعة لكل group مسجّل (مرتّبة بـsecOrder) + «إضافات أخرى» ثابتة في الآخر */
    private fun sections(): List<Sec> {
        val byGroup = ModelDl.all().groupBy { it.group }
        val out = ArrayList<Sec>()
        for ((g, es) in byGroup) {
            if (g == ModelDl.EXTRA_GROUP) continue
            val first = es.first()
            val nm = first.secName.ifBlank { g.substringBefore(" (") }
            val ds = first.secDesc.ifBlank { g.substringAfter(" (", "").substringBeforeLast(")", "") }
            out.add(Sec(g, nm, ds, es.firstOrNull { it.tint != 0 }?.tint ?: th.primary, es.minOf { it.secOrder }, es, false))
        }
        out.sortBy { it.order }
        val extras = byGroup[ModelDl.EXTRA_GROUP] ?: emptyList()
        out.add(Sec(ModelDl.EXTRA_GROUP, ModelDl.EXTRA_GROUP, "أدوات وملفات مساعدة — أي إضافة جديدة هتظهر هنا", 0xFF78909C.toInt(), 90, extras, true))
        return out
    }

    // ─────────────── الدايرة ───────────────
    private inner class Circle(ctx: android.content.Context, private val tintC: Int) : View(ctx) {
        var mode = 0            // 0 متاح · 1 بينزّل · 2 منزّل · 3 ناقص/موقوف · 4 خطأ
        var pct = 0
        var sizeTxt = ""
        var star = false
        var upd = false         // (v1573 — بند ٦) ⬆ فيه تحديث متاح على السيرفر
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
        private val arcRect = RectF()
        private fun sp(v: Float) = v * resources.displayMetrics.scaledDensity
        private fun mid(p: Paint, cy: Float) = cy - (p.fontMetrics.ascent + p.fontMetrics.descent) / 2f

        override fun onDraw(cv: Canvas) {
            val cx = width / 2f; val cy = height / 2f
            val stroke = ui.dp(4).toFloat()
            val r = minOf(width, height) / 2f - stroke / 2f - ui.dp(2)
            fill.style = Paint.Style.FILL
            fill.color = if (mode == 2) tintC else blend(th.card, tintC, 0.12f)
            cv.drawCircle(cx, cy, r, fill)
            if (mode != 2) {
                ring.strokeWidth = stroke
                ring.color = blend(th.border, tintC, 0.35f)
                cv.drawCircle(cx, cy, r - stroke / 2f, ring)
            }
            arc.strokeWidth = stroke
            arcRect.set(cx - r + stroke / 2f, cy - r + stroke / 2f, cx + r - stroke / 2f, cy + r - stroke / 2f)
            when (mode) {
                0 -> {
                    txt.isFakeBoldText = false; txt.textSize = sp(17f); txt.color = tintC
                    cv.drawText("⬇", cx, mid(txt, cy - ui.dp(6)), txt)
                    txt.textSize = sp(9.5f); txt.color = th.muted
                    cv.drawText(sizeTxt, cx, mid(txt, cy + ui.dp(11)), txt)
                }
                1 -> {
                    arc.color = tintC
                    cv.drawArc(arcRect, -90f, (pct * 3.6f).coerceIn(0f, 360f), false, arc)
                    txt.isFakeBoldText = true; txt.textSize = sp(15f); txt.color = th.text
                    cv.drawText("$pct%", cx, mid(txt, cy), txt)
                    txt.isFakeBoldText = false
                }
                2 -> {
                    txt.isFakeBoldText = false; txt.textSize = sp(22f)
                    txt.color = if (lum(tintC) > 0.62) 0xFF1B1B1B.toInt() else 0xFFFFFFFF.toInt()
                    cv.drawText("✔", cx, mid(txt, cy), txt)
                }
                3 -> {
                    arc.color = blend(th.muted, tintC, 0.5f)
                    cv.drawArc(arcRect, -90f, (pct * 3.6f).coerceIn(0f, 360f), false, arc)
                    txt.isFakeBoldText = false; txt.textSize = sp(15f); txt.color = tintC
                    cv.drawText("⏸", cx, mid(txt, cy - ui.dp(6)), txt)
                    txt.textSize = sp(9.5f); txt.color = th.muted
                    cv.drawText(sizeTxt, cx, mid(txt, cy + ui.dp(11)), txt)
                }
                4 -> {
                    txt.isFakeBoldText = false; txt.textSize = sp(15f); txt.color = th.danger
                    cv.drawText("⚠", cx, mid(txt, cy - ui.dp(6)), txt)
                    txt.textSize = sp(9f)
                    cv.drawText("دوس يكمّل", cx, mid(txt, cy + ui.dp(11)), txt)
                }
            }
            if (star) {
                txt.isFakeBoldText = false; txt.textSize = sp(11f); txt.color = th.text
                cv.drawText("⭐", cx + r * 0.74f, cy - r * 0.74f + sp(4f), txt)
            }
            if (upd) {   // (v1573 — بند ٦)
                txt.isFakeBoldText = false; txt.textSize = sp(12f); txt.color = th.text
                cv.drawText("⬆", cx - r * 0.74f, cy - r * 0.74f + sp(4f), txt)
            }
        }
    }

    /** صفوف بتلف لوحدها (يمين-لشمال) لدواير الموديلات */
    private inner class Flow(ctx: android.content.Context) : ViewGroup(ctx) {
        private val hGap = ui.dp(2); private val vGap = ui.dp(10)
        override fun onMeasure(wm: Int, hm: Int) {
            val w = MeasureSpec.getSize(wm)
            val avail = w - paddingLeft - paddingRight
            var x = 0; var y = paddingTop; var rowH = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i)
                measureChild(c, wm, hm)
                val cw = c.measuredWidth; val ch = c.measuredHeight
                if (x > 0 && x + cw > avail) { x = 0; y += rowH + vGap; rowH = 0 }
                x += cw + hGap; rowH = maxOf(rowH, ch)
            }
            setMeasuredDimension(w, y + rowH + paddingBottom)
        }
        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
            val avail = r - l - paddingLeft - paddingRight
            var x = 0; var y = paddingTop; var rowH = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i)
                val cw = c.measuredWidth; val ch = c.measuredHeight
                if (x > 0 && x + cw > avail) { x = 0; y += rowH + vGap; rowH = 0 }
                val left = if (rtl) paddingLeft + (avail - x - cw) else paddingLeft + x
                c.layout(left, y, left + cw, y + ch)
                x += cw + hGap; rowH = maxOf(rowH, ch)
            }
        }
    }

    private fun circleCell(e: ModelDl.Entry, tint: Int): View {
        val cell = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val cv = Circle(act, tint)
        cv.star = e.star
        val name = ui.text(e.label, 11.5f, th.text, true).apply { gravity = Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }
        val st2 = ui.text("", 9.5f, th.muted).apply { gravity = Gravity.CENTER; setSingleLine() }
        cell.addView(cv, LinearLayout.LayoutParams(ui.dp(74), ui.dp(74)))
        cell.addView(name, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
        cell.addView(st2, LinearLayout.LayoutParams(-1, -2))
        // (v1573 — بند ٥/٦) زراير التحكم تحت كل دايرة: إيقاف مؤقت/استكمال/من الأول/تحديث
        val btnRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        fun mkBtn(t: String, cd: String, f: () -> Unit) = ui.text(t, 9.5f, th.text, true).apply {
            setPadding(ui.dp(6), ui.dp(3), ui.dp(6), ui.dp(3)); contentDescription = cd
            background = ui.box(blend(th.card, tint, 0.22f), blend(th.border, tint, 0.55f), 9)
            setOnClickListener { f() }
        }
        val bPause = mkBtn("⏸", "إيقاف مؤقت") { CheckLog.tap(CheckLog.TOPIC_MODELS, "⏸ إيقاف مؤقت · " + e.label, "التنزيل يقف والجزء المنزّل يتحفظ"); ModelDl.pause(e.id) }   // (v1574) تشيك لوج
        val bResume = mkBtn("▶", "استكمال التنزيل") { CheckLog.tap(CheckLog.TOPIC_MODELS, "▶ استكمال · " + e.label, "التنزيل يكمّل من مكانه"); ModelDl.start(e) }   // (v1574) تشيك لوج
        val bRestart = mkBtn("🔁", "تنزيل من الأول") { CheckLog.tap(CheckLog.TOPIC_MODELS, "🔁 من الأول · " + e.label, "التنزيل يبدأ من الصفر"); confirmRestart(e) }   // (v1574) تشيك لوج
        val bUpdate = mkBtn("⬆", "تنزيل التحديث") { CheckLog.tap(CheckLog.TOPIC_MODELS, "⬆ تحديث · " + e.label, "النسخة الأحدث تنزّل"); confirmUpdate(e) }   // (v1574) تشيك لوج
        val bTry = mkBtn("▶ جرّب", "تجربة الموديل على عينة") { tryModel(e) }   // (v1586 — طلب علي ٢:٢٢م) زرار جرّب لأي موديل له تجربة مسجّلة
        var repaint: () -> Unit = {}   // (v1588c) مرجع مقدّم: paint() بتتعرّف بعد الأزرار فمينفعش تتنادى بالاسم من لامدا زرار
        val bTog = mkBtn("⚪", "تشغيل/إيقاف الأداة") { val tg = ModelTry.toggle(e.id) ?: return@mkBtn; tg.set(!tg.get()); repaint() }   // (v1586) مفتاح تشغيل الأداة
        for (b in listOf(bPause, bResume, bRestart, bUpdate, bTry, bTog)) btnRow.addView(b, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(4) })
        cell.addView(btnRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(3) })
        fun paint() {
            val st = ModelDl.state(e.id)
            val ready = ModelDl.ready(e) != null
            val have = ModelDl.sizeOnDisk(e)
            cv.mode = when {
                st.running -> 1
                ready -> 2
                st.error.isNotEmpty() -> 4
                st.paused || have > 0 -> 3
                else -> 0
            }
            cv.upd = st.updAvail && !st.running
            cv.pct = when {
                st.running && st.total > 0 -> (st.done * 100L / st.total).toInt().coerceIn(0, 99)
                (st.paused || st.error.isNotEmpty()) && st.total > 0 -> (st.done * 100L / st.total).toInt().coerceIn(0, 99)   // (v1573 — بند ٤) النسبة المحفوظة بتفضل ظاهرة بعد قفل التطبيق
                !ready && have > 0 -> (have * 100L / (e.approxMb * 1048576L).coerceAtLeast(1)).toInt().coerceIn(0, 99)
                else -> 0
            }
            cv.sizeTxt = "~" + e.approxMb + "MB"
            st2.text = when {
                st.running -> "🚀 " + (if (st.bps > 0) ModelDl.fmtMb(st.bps) + "/ث" else "—") + " · ⏳ " + ModelDl.fmtEta(st)
                st.error.isNotEmpty() -> "⚠ " + st.error.take(26)
                cv.upd -> "⬆ فيه نسخة أحدث" + (ModelDl.versionInfo(e)?.let { " (عندك " + it + ")" } ?: "")   // (v1586) التحديث يعرض نسختك الحالية
                st.paused -> "⏸ متوقف مؤقتًا"
                !ready && have > 0 -> "⏸ يكمّل من مكانه"
                ready -> "✅ جاهز" + (ModelDl.versionInfo(e)?.let { " · نسخة " + it } ?: "")   // (v1586 — طلب علي ٢:٢٣م) شارة حالة + تاريخ النسخة
                else -> "⬇ مش منزّل"
            }
            bPause.visibility = if (cv.mode == 1) View.VISIBLE else View.GONE
            bResume.visibility = if (cv.mode == 3 || cv.mode == 4) View.VISIBLE else View.GONE
            bRestart.visibility = if (cv.mode == 1 || cv.mode == 3 || cv.mode == 4) View.VISIBLE else View.GONE
            bUpdate.visibility = if (cv.upd) View.VISIBLE else View.GONE
            bTry.visibility = if (cv.mode == 2 && ModelTry.has(e.id)) View.VISIBLE else View.GONE   // (v1586)
            val tg = ModelTry.toggle(e.id)   // (v1586)
            bTog.text = if (tg?.get() == true) "🟢" else "⚪"
            bTog.contentDescription = tg?.label ?: "تشغيل/إيقاف الأداة"
            bTog.visibility = if (cv.mode == 2 && tg != null) View.VISIBLE else View.GONE
            cv.invalidate()
        }
        repaint = { paint() }   // (v1588c)
        cv.setOnClickListener {
            when (cv.mode) {
                1 -> ModelDl.pause(e.id)   // (v1573 — بند ٥) الضغطة أثناء التنزيل = إيقاف مؤقت (بيكمّل من مكانه) بدل «إلغاء» المبهمة
                2 -> try { Notice.show(act, "✅ «" + e.label + "» منزّل وجاهز", 1600L) } catch (_: Throwable) {}
                else -> ModelDl.start(e)
            }
            paint()
        }
        cv.setOnLongClickListener {
            if (cv.mode == 2) { entryMenu(e); true } else false   // (v1586) قايمة المدخل: إعادة تحميل / حذف
        }
        painters.add { paint() }
        paint()
        cell.layoutParams = ViewGroup.LayoutParams(ui.dp(96), ViewGroup.LayoutParams.WRAP_CONTENT)
        return cell
    }

    /** (v1586 — طلب علي ٢:٢٣م) قايمة المدخل المنزّل: إعادة تحميل من الأول (يمسح وينزّل تاني) أو حذف */
    private fun entryMenu(e: ModelDl.Entry) {
        try {
            val items = arrayOf<CharSequence>("🔁 إعادة تحميل من الأول (يمسح الملفات وينزّلها تاني من النت)", "🗑 حذف الموديل")
            GAlert(act).setTitle(e.label).setItems(items) { _, w ->
                if (w == 0) GAlert(act).setTitle("🔁 إعادة تحميل")
                    .setMessage("«" + e.label + "» هيتمسح من الجهاز ويتنزّل من الأول من النت — مفيد لو الموديل مش شغال كويس.")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("أعد التحميل") { _, _ -> CheckLog.tap(CheckLog.TOPIC_MODELS, "🔁 إعادة تحميل · " + e.label, "الملفات تتمسح وتتنزّل من الأول"); ModelDl.reload(e) }
                    .show()
                else confirmDelete(e)
            }.show()
        } catch (t: Throwable) { LogStore.err("ModelCenter:menu", t) }
    }

    /** (v1586 — طلب علي ٢:٢٢م) زرار «جرّب»: بيشغّل الموديل على عينة مصنوعة محليًا ويعرض نتيجة واضحة */
    private fun tryModel(e: ModelDl.Entry) {
        val tester = ModelTry.testers[e.id] ?: return
        try {
            CheckLog.tap(CheckLog.TOPIC_MODELS, "▶ جرّب · " + e.label, "الموديل يشتغل على عينة ويطلّع نتيجة")
            val tv = ui.text("⏳ بيجهّز الموديل ويجرّبه على عينة…", 13f, th.text)
            tv.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
            GAlert(act).setTitle("▶ جرّب: " + e.label).setView(tv).setPositiveButton("تمام", null).show()
            tester(act) { line ->
                main.post {
                    try {
                        tv.text = line
                        CheckLog.check(CheckLog.TOPIC_MODELS, "model.try." + e.id, "▶ جرّب " + e.label, "نتيجة واضحة من العينة", line.take(200), !line.startsWith("⚠"))
                    } catch (_: Throwable) {}
                }
            }
        } catch (t: Throwable) { LogStore.err("ModelCenter:try", t) }
    }

    private fun confirmRestart(e: ModelDl.Entry) {   // (v1573 — بند ٥)
        try {
            GAlert(act).setTitle("🔁 من الأول")
                .setMessage("تنزيل «" + e.label + "» من الصفر؟ الجزء المتحمّل هيتمسح ويبدأ من الأول — ده بيحل تعليق النسبة.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("من الأول") { _, _ -> ModelDl.restart(e.id) }
                .show()
        } catch (t: Throwable) { LogStore.err("ModelCenter:restart", t) }
    }

    private fun confirmUpdate(e: ModelDl.Entry) {   // (v1573 — بند ٦)
        try {
            GAlert(act).setTitle("⬆ تحديث")
                .setMessage("فيه نسخة أحدث من «" + e.label + "» على السيرفر. تنزّلها دلوقتي؟ النسخة الحالية هتتبدل بالجديدة.")
                .setNegativeButton("لأ", null)
                .setPositiveButton("حدّث") { _, _ -> ModelDl.update(e) }
                .show()
        } catch (t: Throwable) { LogStore.err("ModelCenter:upd", t) }
    }

    private fun confirmDelete(e: ModelDl.Entry) {
        try {
            GAlert(act).setTitle("🗑 حذف")
                .setMessage("احذف «" + e.label + "» من الجهاز؟ لو احتجته تاني هتنزّله من هنا برضه.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("احذف") { _, _ -> ModelDl.delete(e) }
                .show()
        } catch (t: Throwable) { LogStore.err("ModelCenter:del", t) }
    }

    // ─────────────── المستوى الأول: الأقسام ───────────────
    private fun secStatus(s: Sec): Pair<String, Int> {
        val total = s.entries.size
        if (total == 0) return "مفيش حاجة مطلوبة دلوقتي" to th.muted
        val ready = s.entries.count { ModelDl.ready(it) != null }
        val run = s.entries.firstOrNull { ModelDl.state(it.id).running }
        if (run != null) {
            val st = ModelDl.state(run.id)
            val pct = if (st.total > 0) (st.done * 100L / st.total).toInt() else 0
            return "⏸ " + run.label + " بينزّل " + pct + "٪ · منزّل " + ready + " من " + total to th.text
        }
        val updN = s.entries.count { ModelDl.state(it.id).updAvail }   // (v1573 — بند ٦)
        val updTxt = if (updN > 0) " · ⬆ فيه تحديث" else ""
        if (ready == total) return ("✅ جاهز · منزّل " + ready + " من " + total + updTxt) to (if (updN > 0) th.text else th.success)
        if (ready > 0) return "✅ منزّل " + ready + " من " + total + " · ينقصه " + missTxt(total - ready) + updTxt to th.success
        val mb = s.entries.sumOf { it.approxMb.toLong() }
        return "⬇ ينقصه " + missTxt(total) + " (~" + mb + "MB)" to th.danger
    }
    private fun missTxt(n: Int): String = when (n) { 1 -> "تحميل واحد"; 2 -> "تحميلين"; else -> "$n تحميلات" }

    private fun secCard(s: Sec): View {
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
            background = ui.box(blend(th.surface, s.tint, 0.10f), blend(th.border, s.tint, 0.45f), 16)
        }
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val texts = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        texts.addView(ui.text(s.name, 16f, th.text, true))
        texts.addView(ui.text(s.desc, 12f, th.muted), lp(-2, -2, 2))
        val status = ui.text("", 12.5f, th.muted, true)
        texts.addView(status, lp(-2, -2, 5))
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(ui.text("‹", 24f, th.muted, true).apply { setPadding(ui.dp(8), 0, 0, 0) }, LinearLayout.LayoutParams(-2, -2))
        box.addView(row)
        fun paint() { val (t, c) = secStatus(s); status.text = t; status.setTextColor(c) }
        painters.add { paint() }
        paint()
        box.setOnClickListener { showEngine(s) }
        return box
    }

    private fun showLanding() {
        inEngine = false
        painters.clear()
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(0, ui.dp(4), 0, ui.dp(4)) }
        val head = ui.text("", 12f, th.muted)
        fun paintHead() {
            val onDisk = ModelDl.all().sumOf { ModelDl.sizeOnDisk(it) }
            head.text = "⬇ " + ModelDl.fmtMb(onDisk) + " على الجهاز · التنزيل بيكمّل من مكانه لو النت فصل"
        }
        painters.add { paintHead() }
        paintHead()
        col.addView(head, lp(-1, -2, 2))
        // (v1573 — بند ٦) زرار فحص التحديثات + فحص تلقائي في الخلفية عند الفتح (كل ٦ ساعات كحد أقصى من جوه ModelDl)
        val chkRow = ui.text("🔎 فحص تحديثات الموديلات", 12.5f, th.primary, true).apply {
            gravity = Gravity.CENTER
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            background = ui.box(blend(th.surface, th.primary, 0.10f), blend(th.border, th.primary, 0.4f), 12)
            setOnClickListener {
                if (ModelDl.updChecking) return@setOnClickListener
                try { Notice.show(act, "🔎 بيفحص التحديثات…", 1500L) } catch (_: Throwable) {}
                ModelDl.checkUpdates(force = true) { n -> main.post {
                    try { Notice.show(act, if (n > 0) "⬆ فيه تحديث متاح — هتلاقي علامة ⬆ على الموديل" else "✅ كل الموديلات المنزّلة محدّثة", 2600L) } catch (_: Throwable) {}
                    try { CheckLog.check(CheckLog.TOPIC_MODELS, "model.updcheck", "🔎 فحص التحديثات", "يكشف التحديثات المتاحة", if (n > 0) "فيه " + n + " تحديث" else "مفيش تحديثات", true) } catch (_: Throwable) {}   // (v1574) تشيك لوج
                } }
            }
        }
        fun paintChk() { chkRow.text = if (ModelDl.updChecking) "⏳ بيفحص التحديثات…" else "🔎 فحص تحديثات الموديلات" }
        painters.add { paintChk() }
        paintChk()
        col.addView(chkRow, lp(-1, -2, 6))
        val secs = sections()
        if (secs.all { it.entries.isEmpty() }) col.addView(ui.text("مفيش موديلات متاحة على الجهاز ده.", 13f, th.text), lp(-1, -2, 10))
        for (s in secs) col.addView(secCard(s), lp(-1, -2, 8))
        col.addView(ui.text("⬇ دوس على الدايرة = تنزيل · ⏸ = إيقاف مؤقت (بيكمّل من مكانه) · ▶ = استكمال · 🔁 = من الأول · ⬆ = تحديث متاح · ▶ جرّب = تجربة الموديل على عينة · 🟢/⚪ = تشغيل/إيقاف الأداة · ضغطة مطوّلة على ✅ = إعادة تحميل أو حذف · ⭐ مقترح — وبعد التنزيل اختار الموديل من إعدادات المحرك", 11f, th.muted), lp(-1, -2, 10))
        val sv = ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(col) }
        setPage(sv)
    }

    // ─────────────── المستوى التاني: صفحة القسم ───────────────
    private fun showEngine(s: Sec) {
        inEngine = true
        painters.clear()
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(12))
            setBackgroundColor(blend(th.bg, s.tint, 0.12f))
        }
        val headRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        headRow.addView(ui.text("→ رجوع", 13.5f, th.primary, true).apply {
            setPadding(ui.dp(4), ui.dp(4), ui.dp(10), ui.dp(4))
            setOnClickListener { showLanding() }
        }, LinearLayout.LayoutParams(-2, -2))
        headRow.addView(ui.text(s.name, 17f, th.text, true).apply { gravity = Gravity.END }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(headRow)
        val head2 = ui.text("", 11.5f, th.muted)
        fun paintHead() {
            head2.text = "⬇ " + ModelDl.fmtMb(s.entries.sumOf { ModelDl.sizeOnDisk(it) }) + " على الجهاز · التنزيل بيكمّل من مكانه"
        }
        painters.add { paintHead() }
        paintHead()
        col.addView(head2, lp(-1, -2, 2))
        if (s.entries.isEmpty()) {
            col.addView(ui.text("مفيش حاجة مطلوبة دلوقتي — أي إضافة جديدة هتظهر هنا.", 13f, th.muted).apply { gravity = Gravity.CENTER }, lp(-1, -2, 28))
        } else {
            val subs = LinkedHashMap<String, MutableList<ModelDl.Entry>>()
            for (e in s.entries) subs.getOrPut(e.sub) { ArrayList() }.add(e)
            for ((sub, es) in subs) {
                if (sub.isNotBlank()) col.addView(ui.text(sub, 14f, s.tint, true), lp(-1, -2, 10))
                val flow = Flow(act).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
                for (e in es.sortedBy { it.approxMb }) flow.addView(circleCell(e, s.tint))
                col.addView(flow, lp(-1, -2, 6))
            }
        }
        val sv = ScrollView(act).apply { isVerticalScrollBarEnabled = false; setBackgroundColor(blend(th.bg, s.tint, 0.12f)); addView(col) }
        setPage(sv)
    }

    private fun setPage(v: View) {
        content.removeAllViews()
        content.addView(v, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    fun show() {
        content = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; layoutParams = LinearLayout.LayoutParams(-1, -1) }
        showLanding()
        try { ModelDl.checkUpdates(force = false, null) } catch (_: Throwable) {}   // (v1573 — بند ٦) فحص تلقائي هادي في الخلفية (كل ٦ ساعات)
        val d = ui.sheet(act, "⬇ مركز التحميلات", listOf<View>(content), fixedH = true)
        dlg = d
        try {
            d.setOnKeyListener { _, keyCode, ev ->
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK && ev.action == android.view.KeyEvent.ACTION_UP && inEngine) { showLanding(); true } else false
            }
        } catch (_: Throwable) {}
        ModelDl.addListener(listener)
        d.setOnDismissListener { ModelDl.removeListener(listener); painters.clear() }
        d.show()
    }
}
