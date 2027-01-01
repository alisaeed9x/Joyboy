package com.tttt.subtitler

import android.app.Activity
import android.content.SharedPreferences
import android.view.Gravity
import android.view.View
import android.widget.*

/**
 * (v1505) قسم مفاتيح وموديل جيميناي في إعدادات الموبايل (نقل من Main.kt): خانات المفاتيح (أساسي/احتياطي/إضافي)،
 * اختيار الموديل وجلب القايمة واختبار السرعة وحالة الكوتة. ما اتجرّبش على جهاز (نقل كود بدون تغيير سلوك).
 */
class GemSettings(val act: Activity, val ui: Ui, val th: Theme) : EngineSettingsUi {
        val keys = ui.input("مفاتيح Gemini (مفتاح في كل سطر)", GemKeys.all().joinToString("\n"), 3)
        val backup = ui.input("مفاتيح احتياطية (مفتاح في كل سطر)", "", 2)
        val extra = ui.input("مفاتيح إضافية (بتتضاف للأساسية — مفتاح في كل سطر)", "", 2)
        // (v1550) الحقول ما بتتحفظ في التخزين إلا لو المستخدم لمّسها فعلًا — قبل كده أي حفظ تلقائي للإعدادات كان بيكتب القيم القديمة/الفاضية فوق مفاتيح اتضافت من شاشة المشغّل أو الترحيب، فكانت المفاتيح بتختفي
        private val dirtyF = HashSet<android.widget.EditText>()
        private var loadingF = false
        private fun trackF(et: android.widget.EditText) { et.addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(s: android.text.Editable?) { if (!loadingF) dirtyF.add(et) }; override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}; override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {} }) }
        // مفاتيح: كل مفتاح في خانة لوحده + زرار ＋ لإضافة أي عدد (الـ EditText الأصلي بيفضل هو مصدر الحقيقة ومش ظاهر)
        val keyLoaders = ArrayList<() -> Unit>()
        // تنبيه تكرار المفتاح: لو نفس المفتاح في أي مكان تاني (أساسي/احتياطي/إضافي) بيظهر فوقه رقم المفتاح ومكانه
        val dupSources = listOf("الأساسية" to keys, "الاحتياطية" to backup, "الإضافية" to extra)
        val dupRefs = ArrayList<() -> Unit>()
        fun refreshDups() { dupRefs.forEach { it() } }
        fun dupHits(k: String, selfLabel: String, selfOrd: Int): List<String> {
            val out = ArrayList<String>()
            for ((lbl, et) in dupSources) {
                et.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { i, v ->
                    if (v == k && !(lbl == selfLabel && i + 1 == selfOrd)) out.add("$lbl رقم ${i + 1}")
                }
            }
            return out
        }
        fun keyRows(title: String, src: EditText, label: String): LinearLayout {
            val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            var loading = false
            var addRowL: (String) -> Unit = {}
            fun sync() {
                if (loading) return
                src.setText((0 until list.childCount).map { (((list.getChildAt(it) as LinearLayout).getChildAt(1) as LinearLayout).getChildAt(0) as EditText).text.toString().trim() }.filter { it.isNotEmpty() }.joinToString("\n"))
            }
            fun refresh() {
                var ord = 0
                for (r in 0 until list.childCount) {
                    val w = list.getChildAt(r) as LinearLayout
                    val warn = w.getChildAt(0) as TextView
                    val k = ((w.getChildAt(1) as LinearLayout).getChildAt(0) as EditText).text.toString().trim()
                    if (k.isNotEmpty()) ord++
                    val hits = if (k.length > 10) dupHits(k, label, ord) else emptyList()
                    if (hits.isEmpty()) warn.visibility = View.GONE
                    else { warn.text = "⚠ المفتاح ده مستخدم قبل كده: " + hits.joinToString(" ، "); warn.visibility = View.VISIBLE }
                }
            }
            dupRefs.add { refresh() }
            fun addRow(v: String) {
                val et = EditText(act).apply {
                    hint = "مفتاح Gemini API"; setHintTextColor(th.muted); setTextColor(th.text); textSize = 13f; setText(v)
                    setSingleLine(); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    setPadding(ui.dp(12), 0, ui.dp(12), 0); background = ui.box(th.surface, th.border, 10)
                    addTextChangedListener(object : android.text.TextWatcher {
                        override fun afterTextChanged(e: android.text.Editable?) { sync(); refreshDups() }
                        override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                        override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                    })
                }
                val wrap = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                val row = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
                val del = IconTextView(act).apply { text = "✕"; textSize = 16f; setTextColor(th.muted); gravity = Gravity.CENTER; setPadding(ui.dp(12), 0, ui.dp(4), 0)
                    setOnClickListener { list.removeView(wrap); if (list.childCount == 0) addRowL(""); sync(); refreshDups() } }
                row.addView(et, LinearLayout.LayoutParams(0, ui.dp(48), 1f)); row.addView(del)
                val warn = IconTextView(act).apply { textSize = 12f; setTextColor(th.danger); visibility = View.GONE; typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(ui.dp(4), 0, ui.dp(4), ui.dp(2)) }
                wrap.addView(warn); wrap.addView(row)
                list.addView(wrap, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
            }
            addRowL = { v -> addRow(v) }
            fun load() {
                loading = true; list.removeAllViews()
                src.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { addRow(it) }
                if (list.childCount == 0) addRow("")
                loading = false
                refreshDups()
            }
            keyLoaders.add { load() }
            box.addView(ui.text(title, 13f, th.muted, true).apply { setPadding(0, ui.dp(8), 0, ui.dp(2)) })
            box.addView(list)
            box.addView(IconTextView(act).apply {
                text = "＋  إضافة مفتاح"; textSize = 14f; setTextColor(th.text); gravity = Gravity.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = ui.box(th.surface, th.border, 12)
                setOnClickListener { addRow(""); ((list.getChildAt(list.childCount - 1) as LinearLayout).getChildAt(1) as LinearLayout).getChildAt(0).requestFocus() }
            }, LinearLayout.LayoutParams(-1, ui.dp(48)).apply { topMargin = ui.dp(6) })
            load()
            return box
        }
        val keysUi = keyRows("🔑 مفاتيح Gemini الأساسية", keys, "الأساسية")
        val backupUi = keyRows("🛟 مفاتيح احتياطية (أي باتش يرجع صفر جمل أو يفشل بيتترجم عليها بالترتيب)", backup, "الاحتياطية")
        val extraUi = keyRows("➕ مفاتيح إضافية (بتتضاف للأساسية)", extra, "الإضافية")
        var modelSel = Cfg.str("e.gemini.model", Models.DEFAULT)
        val model = ui.input("الموديل (اكتب يدوي أو اختار من فوق)", modelSel)
        init { trackF(keys); trackF(backup); trackF(extra); trackF(model) }
        val modelNames = Models.builtin.map { it.id }
        val modelDesc = ui.text("", 12f, th.muted)
        fun descOf(id: String) = (Models.builtin.firstOrNull { it.id == id }?.desc ?: "موديل يدوي") + " — استهلاك النهارده: " + Quota.used(id) + " / " + Models.quotaOf(id) + " (تقريبي، بيتصفّر 00:00 PT)"   // (v1395) إشعار «موديل أحدث» الميت اتحذف مع ModelWatch
        lateinit var applyModel: (String) -> Unit
        val modelChips = ui.chips(modelNames, { model.text.toString().trim() }) { applyModel(it) }
        // (v1320) اللوجيك اتفصل في فانكشن عشان نفس الزرار بقى موجود في قسم المفاتيح كمان (بطلب علي)
        fun fetchModels() {
            val k = (keys.text.toString() + "\n" + extra.text.toString() + "\n" + backup.text.toString()).lines().map { it.trim() }.firstOrNull { it.length > 10 }
            if (k == null) { Notice.show(act, ("ضيف مفتاح API الأول").toString(), 2300L); return }
            Notice.show(act, ("⏳ بجيب الموديلات…").toString(), 2300L)
            Thread {
                try {
                    val rows = Api.listModels(k)
                    // الأهم فوق: gemini أولًا — (v1395) علامة 🆕 اتشالت مع ModelWatch الميت
                    val sorted = rows.sortedWith(compareBy({ !it.id.startsWith("gemini") }, { it.id }))
                    act.runOnUiThread {
                        if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                        if (sorted.isEmpty()) { Notice.show(act, ("مفيش موديلات رجعت").toString(), 3600L); return@runOnUiThread }
                        val cur = model.text.toString().trim()
                        val labels = sorted.map { (if (it.id == cur) "✓ " else "") + it.id + (if (it.display.isNotEmpty() && it.display != it.id) "\n" + it.display else "") }.toTypedArray()
                        GAlert(act).setTitle("اختار الموديل (${sorted.size})")
                            .setItems(labels) { _, which -> applyModel(sorted[which].id) }
                            .setNegativeButton("إلغاء", null).show()
                    }
                } catch (e: Exception) {
                    act.runOnUiThread { Notice.show(act, ("⚠ فشل جلب الموديلات: " + (e.message ?: "").take(120)).toString(), 3600L) }
                }
            }.start()
        }
        val fetchModelsBtn = ui.button("🔄 جلب كل الموديلات من جوجل واختيار واحد") { fetchModels() }
        // (v1320) نفس الزرار في قسم «كل المفاتيح»: الاختيار بيتحفظ في Cfg model فيتطبّق على كل المفاتيح وكل الميزات (مفيش fallback تلقائي)
        val fetchModelsBtnKeys = ui.button("🔄 جلب الموديلات المتاحة واختيار واحد") { fetchModels() }

        fun keyList(t: String) = t.lines().map { it.trim() }.filter { it.length > 10 }
        // ===== (v149) اختبار سرعة رد الـ AI من الإعدادات — زي لوج الباتشات في المشغّل: كل مفتاح × كل موديل + زمن الرد والأسرع =====
        class SpRes(val keyNo: Int, val model: String, val ms: Long, val ok: Boolean, val note: String)
        val speedOut = ui.text("", 12f, th.text).apply {
            typeface = android.graphics.Typeface.MONOSPACE; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)); background = ui.box(th.surface, th.border, 8); visibility = View.GONE
        }
        var speedWinner: String? = null
        var speedRunning = false
        val speedUseBtn = ui.button("🏁 استخدم الموديل الأسرع") {
            val w = speedWinner
            if (w != null) { applyModel(w); Notice.show(act, ("🏁 الموديل اتغيّر لـ " + w.removePrefix("gemini-")).toString(), 2600L) }
        }.apply { visibility = View.GONE }
        val speedBtn = ui.button("🏎 اختبر سرعة رد الـ AI (كل مفتاح × كل موديل)") {
            if (speedRunning) { Notice.show(act, ("الاختبار شغّال لسه…").toString(), 1800L); return@button }
            val ks = (keyList(keys.text.toString()) + keyList(extra.text.toString()) + keyList(backup.text.toString())).distinct().take(6)
            if (ks.isEmpty()) { Notice.show(act, ("ضيف مفتاح API الأول").toString(), 2300L); return@button }
            // (v149) الموديل اللي مختاره + flash-lite-latest، وكل المفاتيح على الاتنين
            val ms = listOf(model.text.toString().trim().ifEmpty { Models.DEFAULT }, "gemini-flash-lite-latest").distinct()
            val total = ks.size * ms.size
            val res = java.util.ArrayList<SpRes>()
            val left = java.util.concurrent.atomic.AtomicInteger(total)
            speedRunning = true; speedWinner = null
            speedUseBtn.visibility = View.GONE; speedOut.visibility = View.VISIBLE
            fun sec(t: Long) = String.format(java.util.Locale.US, "%.1f", t / 1000.0) + "ث"
            fun render(done: Boolean) {
                val rs = synchronized(res) { res.toList() }
                val okRs = rs.filter { it.ok }.sortedBy { it.ms }
                val sb = android.text.SpannableStringBuilder()
                if (!done) sb.append("⏳ شغّال… ").append(rs.size.toString()).append(" / ").append(total.toString())
                okRs.forEachIndexed { i, r ->
                    if (sb.isNotEmpty()) sb.append('\n')
                    val a = sb.length
                    sb.append("🔑").append(r.keyNo.toString()).append(" · ").append(r.model.removePrefix("gemini-")).append(": ").append(sec(r.ms))
                    if (i == 0) { sb.append(" 🏆⚡"); sb.setSpan(android.text.style.ForegroundColorSpan(0xFFF5B041.toInt()), a, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                }
                for (r in rs.filter { !it.ok }.sortedWith(compareBy({ it.model }, { it.keyNo }))) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append("🔑").append(r.keyNo.toString()).append(" · ").append(r.model.removePrefix("gemini-")).append(": ❌ ").append(r.note)
                }
                if (done && okRs.isNotEmpty()) {
                    sb.append("\n\n📊 متوسط كل موديل:")
                    okRs.groupBy { it.model }.entries.sortedBy { e -> e.value.map { it.ms }.average() }.forEach { e ->
                        sb.append("\n  ").append(e.key.removePrefix("gemini-")).append(": ").append(sec(e.value.map { it.ms }.average().toLong())).append(" (").append(e.value.size.toString()).append(" مفتاح)")
                    }
                }
                if (done && okRs.isEmpty()) sb.append("\n\nمفيش رد سليم من أي مفتاح — راجع المفاتيح أو النت")
                speedOut.text = sb
            }
            render(false)
            for (mi in ms.indices) for (ki in ks.indices) {
                val md = ms[mi]; val key = ks[ki]
                Thread {
                    val t0 = System.currentTimeMillis()
                    val r = try {
                        val o = Api.generate(md, key, "رد بكلمة واحدة بس: تمام", null, 200, 0.0, false, tuning = GemPlug.llmTuning)
                        val took = System.currentTimeMillis() - t0
                        if (o.text.isBlank()) SpRes(ki + 1, md, took, false, "رد فاضي " + o.finish) else SpRes(ki + 1, md, took, true, "")
                    } catch (e: Throwable) { SpRes(ki + 1, md, 0L, false, (e.message ?: e.toString()).take(60)) }
                    synchronized(res) { res.add(r) }
                    val fin = left.decrementAndGet() == 0
                    act.runOnUiThread {
                        if (act.isFinishing || act.isDestroyed) return@runOnUiThread
                        if (fin) {
                            speedRunning = false
                            val w = synchronized(res) { res.filter { it.ok }.minByOrNull { it.ms } }
                            speedWinner = w?.model
                            if (w != null) speedUseBtn.visibility = View.VISIBLE
                        }
                        render(fin)
                    }
                }.apply { isDaemon = true }.start()
            }
        }

        val keyChipTv = ui.text("", 13f, th.text, true)
        val keyTailTv = ui.text("", 12f, th.muted)
        val keyPctTv = ui.text("", 13f, th.primary, true)
        val modelChipTv = ui.pillChip("") { }
        fun refreshChip() {
            val ks = (keyList(keys.text.toString()) + keyList(extra.text.toString())).distinct()
            keyChipTv.text = (if (ks.isEmpty()) "✗ " else "✓ ") + "🔀 " + ks.size
            keyTailTv.text = if (ks.isEmpty()) "مفيش مفتاح" else "AQ.A…" + ks[0].takeLast(5)
            val mid = model.text.toString().trim()
            val q = Models.quotaOf(mid).coerceAtLeast(1)
            keyPctTv.text = (Quota.used(mid) * 100 / q).toString() + "%"
            modelChipTv.text = "▾ " + mid.removePrefix("gemini-") + " ●"
        }

    init {
        modelDesc.text = descOf(modelSel)
        applyModel = { id ->
            model.setText(id); modelSel = id; modelDesc.text = descOf(id)
            Cfg.p.edit().putString("e.gemini.model", id).apply()   // يتحفظ فورًا
            modelDesc.text = descOf(id)
            refreshChip()
        }
    }

    private val keyGuideBtn = ui.button("❓ إزاي أجيب مفتاح Gemini؟ (وألصقه)", true) {
        act.showKeyGuide { k ->
            val cur = keys.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
            val hit = dupHits(k, "", -1)
            if (hit.isNotEmpty()) Notice.show(act, ("⚠ المفتاح ده مستخدم قبل كده: " + hit.joinToString(" ، ")).toString(), 3600L)
            else { keys.setText((cur + k).joinToString("\n")); keyLoaders.forEach { it() } }
            Cfg.p.edit().putString("e.gemini.keys", keys.text.toString()).apply()
        }
    }

    override val modelSection: View = ui.section("🤖 الموديل والسرعة", true, modelChips, fetchModelsBtn, model, modelDesc,
        ui.noHint(), speedBtn, speedOut, speedUseBtn,
        ui.button("📝 البرومبتات (شوف · انسخ · عدّل · استبدل)") { PromptsUi.show(act, ui, GemPlug.ASSETS) })   // (v1517) R1: محرر برومبتات جيميناي جوه قسم المحرك

    override val keyTabViews: List<View> = listOf(
        ui.section("✨ جيميناي", false,
            keyGuideBtn,
            ui.button("📊 إحصائية الاستهلاك والكوتة") { StatsUi(act, ui, th).show() },
            ui.section("🔑 كل المفاتيح", true,
                ui.noHint(), KeyStatus.row(act, ui, th), fetchModelsBtnKeys, keysUi, backupUi, extraUi)))   // (v1530) قسم مفاتيح البصري اتلغى — المفاتيح موحدة لكل الأوضاع

    override fun save(e: SharedPreferences.Editor) {
        if (dirtyF.contains(keys)) e.putString("e.gemini.keys", keys.text.toString())
        if (dirtyF.contains(backup)) e.putString("e.gemini.backup", backup.text.toString())
        if (dirtyF.contains(extra)) e.putString("e.gemini.extra", extra.text.toString())
        if (dirtyF.contains(model)) e.putString("e.gemini.model", model.text.toString().trim())
    }
    override fun refresh() = refreshChip()
    override fun reload() {
        loadingF = true
        keys.setText(GemKeys.all().joinToString("\n")); backup.setText(""); extra.setText("")
        val m = Cfg.str("e.gemini.model", Models.DEFAULT).trim().ifEmpty { Models.DEFAULT }
        model.setText(m); modelSel = m; modelDesc.text = descOf(m)
        keyLoaders.forEach { it() }
        refreshChip()
        loadingF = false; dirtyF.clear()
    }
}
