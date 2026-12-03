package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * (v1594 — تصميم معتمد من علي ٣:٤٨م «تمام اشتغل»، بعد رسمة mockup اتوافق عليها) ⬇ مركز التحميلات — صفحة واحدة:
 * شريط «المساحة المستخدمة» فوق (مع زرار فحص التحديثات)، وأقسام قابلة للطي (أقسام اللغات بأعلامها من تسجيل المحرك: الإنجليزية/اليابانية/العربية/الصينية·الكورية، متعدد اللغات، أدوات ذكية، إضافات)،
 * وكل موديل كارت صغير في عمودين: أيقونة + اسم + نبذة سطر واحد + حجم/رخصة + حالة واضحة بكلمات + زرار رئيسي واحد حسب الحالة (تنزيل/إيقاف/استكمال/حدّث) ومفتاح 🟢/⚪ للأدوات.
 * ضغطة على الكارت = بطاقة التفاصيل الكاملة (الوصف + الرخصة + النسخة + كل الأفعال: جرّب/تحديث/إعادة تحميل/من الأول/حذف) — بدل الضغطة المطوّلة.
 * شارة «⬆ تحديث» على القسم اللي فيه موديل له نسخة أحدث، وشارة عداد على مدخل المركز في «المزيد» (BottomNav).
 * عام ومحايد: بيعرض اللي المحركات سجّلته في ModelDl (الألوان/الأسماء/المجموعات بتيجي مع التسجيل)، ومابيعرفش اسم أي محرك.
 * الألوان بتتشتق من الثيم الحالي (surface/card/text/border + لون القسم) فبتظبط مع كل الثيمات فاتح/داكن/زجاج. ما اتجرّبش على جهاز.
 */
class ModelCenterUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private val main = Handler(Looper.getMainLooper())
    private val painters = ArrayList<() -> Unit>()
    private var dlg: Dialog? = null
    private lateinit var content: LinearLayout
    private val listener: () -> Unit = { main.post { for (p in painters) try { p() } catch (_: Throwable) {} } }

    private class Sec(val key: String, val name: String, val tint: Int, val order: Int, val entries: List<ModelDl.Entry>)

    private fun lp(w: Int, h: Int, top: Int = 0) = LinearLayout.LayoutParams(w, h).apply { topMargin = ui.dp(top) }

    private fun blend(base: Int, over: Int, f: Float): Int {
        val a = Color.alpha(over) / 255f
        fun m(x: Int, y: Int) = (x * (a + (1 - a) * f) + y * ((1 - a) * (1 - f))).toInt().coerceIn(0, 255)
        return Color.rgb(m(Color.red(base), Color.red(over)), m(Color.green(base), Color.green(over)), m(Color.blue(base), Color.blue(over)))
    }

    // ── الأقسام: مجموعة فرعية (لغة) أو مجموعة كاملة ──
    private fun buildSections(): List<Sec> {
        val out = ArrayList<Sec>()
        val byGroup = ModelDl.all().groupBy { it.group }
        for ((g, list) in byGroup) {
            if (g == ModelDl.EXTRA_GROUP) continue
            val subs = list.groupBy { it.sub }
            if (subs.size == 1 && subs.keys.first().isBlank()) {
                out.add(Sec(g, list.first().secName.ifBlank { g }, list.first().tint, list.minOf { it.secOrder }, list))
            } else {
                for ((sub, es) in subs) out.add(Sec(g + "|" + sub, if (sub.isNotBlank()) sub else es.first().secName.ifBlank { g }, es.first().tint, es.minOf { it.secOrder }, es))
            }
        }
        val extras = byGroup[ModelDl.EXTRA_GROUP] ?: emptyList()
        if (extras.isNotEmpty()) out.add(Sec(ModelDl.EXTRA_GROUP, ModelDl.EXTRA_GROUP, 0xFF78909C.toInt(), 90, extras))
        return out.sortedBy { it.order }
    }

    /** شريط تقدّم رفيع جوه الكارت */
    private inner class Bar(ctx: android.content.Context, private val tint: Int) : View(ctx) {
        var pct = 0
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            p.color = blend(th.card, th.bg, 0.45f); r.set(0f, 0f, w, h); cv.drawRoundRect(r, h / 2, h / 2, p)
            val fw = w * pct.coerceIn(0, 100) / 100f
            if (fw > h / 2) { p.color = if (tint != 0) tint else th.primary; r.set(w - fw, 0f, w, h); cv.drawRoundRect(r, h / 2, h / 2, p) }
        }
        override fun onMeasure(wm: Int, hm: Int) { super.onMeasure(wm, hm); setMeasuredDimension(MeasureSpec.getSize(wm), ui.dp(7)) }
    }

    private fun pill(t: String, filled: Int, f: () -> Unit): View {
        val txtCol = if (filled != 0) (if (lum(filled) > 0.55) 0xFF1F1A12.toInt() else 0xFFFFFFFF.toInt()) else th.primary
        return ui.text(t, 11.5f, txtCol, true).apply {
            gravity = Gravity.CENTER; setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6))
            background = ui.box(if (filled != 0) filled else blend(th.card, th.primary, 0.10f), if (filled != 0) filled else blend(th.border, th.primary, 0.45f), 12)
            setOnClickListener { f() }
        }
    }
    private fun lum(c: Int): Double = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0

    private fun chip(t: String, bg: Int, fg: Int): View = ui.text(t, 9.5f, fg, true).apply {
        gravity = Gravity.CENTER; setPadding(ui.dp(7), ui.dp(2), ui.dp(7), ui.dp(2))
        background = ui.box(bg, bg, 9)
    }

    /** «🌙 إنجليزي base» ← (🌙, إنجليزي base) */
    private fun splitLabel(l: String): Pair<String, String> {
        val i = l.indexOf(' ')
        return if (i > 0 && i <= 4) l.substring(0, i) to l.substring(i + 1) else "📦" to l
    }

    private fun shortLicense(l: String): String = l.substringBefore(" (").take(14)

    // ── كارت موديل صغير (عمودين) ──
    private fun modelCard(e: ModelDl.Entry, tint: Int): View {
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            background = ui.box(blend(th.surface, tint, 0.10f), blend(th.border, tint, 0.45f), 14)
            minimumHeight = ui.dp(112)
        }
        val (emoji, name) = splitLabel(e.label)
        // الصف الأول: أيقونة + اسم
        val row1 = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        row1.addView(ui.text(emoji, 15f, th.text).apply {
            gravity = Gravity.CENTER
            background = ui.box(blend(th.card, tint, 0.30f), blend(th.border, tint, 0.6f), 10)
        }, LinearLayout.LayoutParams(ui.dp(30), ui.dp(30)))
        row1.addView(ui.text(name, 13f, th.text, true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(ui.dp(7), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(row1)
        // شارات: مقترح / تحديث
        val chips = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val cStar = chip("⭐ موصى به", 0xFFE0B45C.toInt(), 0xFF241C0A.toInt())
        val cUpd = chip("⬆ تحديث", 0xFFE0B45C.toInt(), 0xFF241C0A.toInt())
        chips.addView(cStar, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(5) })
        chips.addView(cUpd)
        card.addView(chips, lp(-1, -2, 3))
        // نبذة سطر واحد + حجم/رخصة
        card.addView(ui.text(e.note, 10f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }, lp(-1, -2, 3))
        card.addView(ui.text("~" + e.approxMb + "MB · " + shortLicense(e.license), 10f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }, lp(-1, -2, 1))
        // منطقة الحالة: سطر حالة + زرار رئيسي واحد (+ مفتاح الأدوات) + شريط تقدم
        val stLine = ui.text("", 10.5f, th.muted, true).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
        val btnRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val bar = Bar(act, tint)
        val barLp = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) }
        fun paint() {
            val st = ModelDl.state(e.id)
            val ready = ModelDl.ready(e) != null
            val have = ModelDl.sizeOnDisk(e)
            val mode = when {
                st.running -> 1
                ready -> 2
                st.error.isNotEmpty() -> 4
                st.paused || have > 0 -> 3
                else -> 0
            }
            val upd = st.updAvail && !st.running
            cStar.visibility = if (e.star) View.VISIBLE else View.GONE
            cUpd.visibility = if (upd) View.VISIBLE else View.GONE
            chips.visibility = if (e.star || upd) View.VISIBLE else View.GONE
            btnRow.removeAllViews()
            card.removeView(bar)
            when (mode) {
                1 -> {
                    val pct = if (st.total > 0) (st.done * 100L / st.total).toInt().coerceIn(0, 99) else 0
                    stLine.text = "🚀 " + pct + "٪ · " + (if (st.bps > 0) ModelDl.fmtMb(st.bps) + "/ث" else "—") + " · ⏳ " + ModelDl.fmtEta(st)
                    stLine.setTextColor(th.text)
                    btnRow.addView(pill("⏸ إيقاف", 0) { ModelDl.pause(e.id) })
                    bar.pct = pct; bar.invalidate()
                    card.addView(bar, barLp)
                }
                2 -> {
                    stLine.text = "✅ جاهز" + (ModelDl.versionInfo(e)?.let { " · نسخة " + it } ?: "")
                    stLine.setTextColor(th.success)
                    if (upd) btnRow.addView(pill("⬆ حدّث", 0xFFE0B45C.toInt()) { confirmUpdate(e) })
                    val tg = ModelTry.toggle(e.id)
                    if (tg != null) {
                        val on = tg.get()
                        btnRow.addView(pill(if (on) "🟢 شغّال" else "⚪ مقفول", 0) { tg.set(!tg.get()); paint() })
                    }
                }
                3 -> {
                    val pct = if (st.total > 0) (st.done * 100L / st.total).toInt().coerceIn(0, 99) else if (have > 0) (have * 100L / (e.approxMb * 1048576L).coerceAtLeast(1)).toInt().coerceIn(0, 99) else 0
                    stLine.text = "⏸ متوقف عند " + pct + "٪ — بيكمّل من مكانه"
                    stLine.setTextColor(0xFFE0B45C.toInt())
                    btnRow.addView(pill("▶ استكمال", th.primary) { ModelDl.start(e) })
                }
                4 -> {
                    stLine.text = "⚠ " + st.error.take(30)
                    stLine.setTextColor(th.danger)
                    btnRow.addView(pill("▶ استكمال", th.primary) { ModelDl.start(e) })
                }
                else -> {
                    stLine.text = "⬇ مش منزّل"
                    stLine.setTextColor(th.muted)
                    btnRow.addView(pill("⬇ تنزيل", th.primary) { ModelDl.start(e) })
                }
            }
            btnRow.visibility = if (btnRow.childCount > 0) View.VISIBLE else View.GONE
        }
        card.addView(stLine, lp(-1, -2, 4))
        card.addView(btnRow, lp(-1, -2, 4))
        val openDetails = { details(e, tint) }
        card.setOnClickListener { openDetails() }
        card.setOnLongClickListener { openDetails(); true }
        painters.add { paint() }
        paint()
        return card
    }

    // ── بطاقة التفاصيل الكاملة (ضغطة على الكارت) ──
    private fun details(e: ModelDl.Entry, tint: Int) {
        try {
            val (emoji, name) = splitLabel(e.label)
            val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10)) }
            col.addView(ui.text(e.note, 12.5f, th.text), lp(-1, -2, 2))
            col.addView(ui.text("~" + e.approxMb + "MB · " + e.license + (ModelDl.versionInfo(e)?.let { " · نسخة " + it } ?: ""), 11f, th.muted), lp(-1, -2, 6))
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            col.addView(row, lp(-1, -2, 6))
            val d = GAlert(act).setTitle(emoji + " " + name).setView(col).show()
            fun act0(v: View, f: () -> Unit) { row.addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(6) }); v.setOnClickListener { d.dismiss(); f() } }
            val st = ModelDl.state(e.id); val ready = ModelDl.ready(e) != null; val have = ModelDl.sizeOnDisk(e)
            // الزرار الرئيسي للحالة (نفس منطق الكارت)
            when {
                st.running -> act0(pill("⏸ إيقاف", 0) {}) { ModelDl.pause(e.id) }
                ready && st.updAvail -> act0(pill("⬆ حدّث", 0xFFE0B45C.toInt()) {}) { confirmUpdate(e) }
                ready -> {}
                st.error.isNotEmpty() || st.paused || have > 0 -> act0(pill("▶ استكمال", th.primary) {}) { ModelDl.start(e) }
                else -> act0(pill("⬇ تنزيل", th.primary) {}) { ModelDl.start(e) }
            }
            if (ready && ModelTry.has(e.id)) act0(pill("▶ جرّب", 0) {}) { tryModel(e) }
            if (ready) act0(pill("🔁 إعادة تحميل", 0) {}) {
                GAlert(act).setTitle("🔁 إعادة تحميل")
                    .setMessage("«" + e.label + "» هيتمسح من الجهاز ويتنزّل من الأول من النت — مفيد لو الموديل مش شغال كويس.")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("أعد التحميل") { _, _ -> CheckLog.tap(CheckLog.TOPIC_MODELS, "🔁 إعادة تحميل · " + e.label, "الملفات تتمسح وتتنزّل من الأول"); ModelDl.reload(e) }
                    .show()
            }
            if (st.error.isNotEmpty() || st.paused || (!ready && have > 0)) act0(pill("🔁 من الأول", 0) {}) { confirmRestart(e) }
            if (ready || have > 0) act0(pill("🗑 حذف", 0) {}) { confirmDelete(e) }
        } catch (t: Throwable) { LogStore.err("ModelCenter:details", t) }
    }

    /** زرار «جرّب»: بيشغّل الموديل على عينة مصنوعة محليًا ويعرض نتيجة واضحة */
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

    private fun confirmRestart(e: ModelDl.Entry) {
        try {
            GAlert(act).setTitle("🔁 من الأول")
                .setMessage("تنزيل «" + e.label + "» من الصفر؟ الجزء المتحمّل هيتمسح ويبدأ من الأول — ده بيحل تعليق النسبة.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("من الأول") { _, _ -> ModelDl.restart(e.id) }
                .show()
        } catch (t: Throwable) { LogStore.err("ModelCenter:restart", t) }
    }

    private fun confirmUpdate(e: ModelDl.Entry) {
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

    // ── الطي ──
    private val collapsed: MutableSet<String> = try {
        Cfg.str("mcc_coll", "").split("|").filter { it.isNotBlank() }.toMutableSet()
    } catch (_: Throwable) { mutableSetOf() }

    private fun toggleColl(s: Sec) {
        if (!collapsed.remove(s.key)) collapsed.add(s.key)
        try { Cfg.put("mcc_coll", collapsed.joinToString("|")) } catch (_: Throwable) {}
        buildPage()
    }

    private fun secSummary(s: Sec): Pair<String, Int> {
        val total = s.entries.size
        val ready = s.entries.count { ModelDl.ready(it) != null }
        if (s.entries.any { ModelDl.state(it.id).running }) return "بينزّل الآن" to th.text
        if (ready == total) return "منزّل $ready من $total" to th.success
        if (ready > 0) return "منزّل $ready من $total" to th.muted
        val mb = s.entries.sumOf { it.approxMb.toLong() }
        return "ينقصه $total · ~" + mb + "MB" to th.muted
    }

    // ── شريط المساحة المستخدمة ──
    private fun storageCard(): View {
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            background = ui.box(th.card, th.border, 14)
        }
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        row.addView(ui.text("💾 المساحة المستخدمة", 13f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        val chk = pill("🔎 فحص", 0) {
            if (ModelDl.updChecking) return@pill
            try { Notice.show(act, "🔎 بيفحص التحديثات…", 1500L) } catch (_: Throwable) {}
            ModelDl.checkUpdates(force = true) { n -> main.post {
                try { Notice.show(act, if (n > 0) "⬆ فيه تحديث متاح — هتلاقي شارة «تحديث» على الموديل" else "✅ كل الموديلات المنزّلة محدّثة", 2600L) } catch (_: Throwable) {}
                try { CheckLog.check(CheckLog.TOPIC_MODELS, "model.updcheck", "🔎 فحص التحديثات", "يكشف التحديثات المتاحة", if (n > 0) "فيه " + n + " تحديث" else "مفيش تحديثات", true) } catch (_: Throwable) {}
            } }
        }
        row.addView(chk)
        box.addView(row)
        val info = ui.text("", 11f, th.muted)
        val bar = Bar(act, th.primary)
        fun paint() {
            try {
                val used = ModelDl.all().sumOf { ModelDl.sizeOnDisk(it) }
                val fs = StatFs(act.filesDir.absolutePath)
                info.text = ModelDl.fmtMb(used) + " من " + ModelDl.fmtMb(fs.totalBytes) + " · متاح ~" + ModelDl.fmtMb(fs.availableBytes) + " · التنزيل بيكمّل من مكانه"
                bar.pct = (used * 100L / fs.totalBytes.coerceAtLeast(1)).toInt().coerceIn(1, 100); bar.invalidate()
            } catch (_: Throwable) {}
        }
        painters.add { paint() }
        paint()
        box.addView(info, lp(-1, -2, 4))
        box.addView(bar, lp(-1, -2, 6))
        return box
    }

    // ── قسم قابل للطي ──
    private fun secView(s: Sec): View {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val head = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6))
        }
        val title = ui.text(s.name, 15f, th.text, true)
        head.addView(title, LinearLayout.LayoutParams(-2, -2))
        val updChip = chip("⬆ تحديث", 0xFFE0B45C.toInt(), 0xFF241C0A.toInt())
        head.addView(updChip, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(7) })
        val summ = ui.text("", 11f, th.muted)
        head.addView(summ, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(10) })
        val arrow = ui.text("▾", 14f, th.muted, true)
        head.addView(arrow)
        col.addView(head)
        val grid = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        col.addView(grid)
        fun paint() {
            val (t, c) = secSummary(s)
            summ.text = t; summ.setTextColor(c)
            updChip.visibility = if (s.entries.any { ModelDl.state(it.id).updAvail }) View.VISIBLE else View.GONE
            val open = s.key !in collapsed
            arrow.text = if (open) "▾" else "‹"
            grid.visibility = if (open) View.VISIBLE else View.GONE
        }
        head.setOnClickListener { toggleColl(s) }
        val es = s.entries.sortedBy { it.approxMb }
        var i = 0
        while (i < es.size) {
            val rowL = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
            rowL.addView(modelCard(es[i], s.tint), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = ui.dp(5) })
            if (i + 1 < es.size) rowL.addView(modelCard(es[i + 1], s.tint), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(5) })
            else rowL.addView(View(act), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = ui.dp(5) })
            grid.addView(rowL, lp(-1, -2, 10))
            i += 2
        }
        painters.add { paint() }
        paint()
        return col
    }

    private fun buildPage() {
        painters.clear()
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(8)) }
        col.addView(storageCard(), lp(-1, -2, 4))
        val secs = buildSections()
        if (secs.isEmpty()) col.addView(ui.text("مفيش موديلات متاحة على الجهاز ده.", 13f, th.text), lp(-1, -2, 10))
        for (s in secs) col.addView(secView(s), lp(-1, -2, 8))
        col.addView(ui.text("دوس الكارت = التفاصيل الكاملة وكل الأفعال · وبعد التنزيل اختار الموديل من إعدادات المحرك", 11f, th.muted), lp(-1, -2, 10))
        content.removeAllViews()
        content.addView(ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(col) }, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    fun show() {
        content = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; layoutParams = LinearLayout.LayoutParams(-1, -1) }
        buildPage()
        try { ModelDl.checkUpdates(force = false, null) } catch (_: Throwable) {}   // فحص تلقائي هادي في الخلفية (كل ٦ ساعات)
        val d = ui.sheet(act, "⬇ مركز التحميلات", listOf<View>(content), fixedH = true)
        dlg = d
        ModelDl.addListener(listener)
        d.setOnDismissListener { ModelDl.removeListener(listener); painters.clear() }
        d.show()
    }
}
