package com.tttt.subtitler

import android.graphics.Color
import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

/** (v2292) صفحة «🎨 شكل المشغّل»: معاينة + أقسام مقفولة (أكسنت · لودنج · خط الترجمة · خلفية الترجمة). */
object AppearanceUi {
    private val bgColors = listOf("#000000", "#3A3A3A", "#0D2240", "#3B2414", "#0F3323", "#4A1420", "#2D1B4E", "#8A8A8A")

    fun show(act: Activity) {
        if (!Design.isNeo()) return showClassic(act)
        val ui = Ui(act, Themes.current()); val th = ui.th
        val dir = I18n.pageDir
        var accentChanged = false
        fun column() = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = dir }
        fun line() = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = dir; gravity = Gravity.CENTER_VERTICAL }
        val root = column().apply { setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(8)) }
        fun accent(): Int {
            val i = Design.accIdx()
            return if (i == 0) Themes.current().primary else Design.accents[i - 1].let { if (th.isLight) it.second else it.third }
        }

        // ===== المعاينة =====
        val spin = ImageView(act)
        val sample = ui.text("دي جملة ترجمة تجريبية · Subtitle", 17f, -1, true).apply { gravity = Gravity.CENTER; setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4)) }
        val bar = View(act)
        var spinner: WinSpinnerDrawable? = null
        fun refresh() {
            val st = SubStyle.load { k, d -> Cfg.str(k, d) }
            val f = st.effectiveFont()
            sample.typeface = f.file?.let { FontStore.load(act, it, st.weight()) } ?: android.graphics.Typeface.DEFAULT_BOLD
            val bc = try { android.graphics.Color.parseColor(st.bgColor) } catch (_: Throwable) { -0x1000000 }
            val a = if (st.noBg) 0 else st.bgOpa * 255 / 100
            sample.background = GradientDrawable().apply { cornerRadius = ui.dp(8).toFloat(); setColor((a shl 24) or (bc and 0x00FFFFFF)) }
            bar.background = GradientDrawable().apply { cornerRadius = ui.dp(3).toFloat(); setColor(accent()) }
            spinner?.stop()
            spinner = WinSpinnerDrawable(Cfg.int("loader_style", 4).coerceIn(1, 6)).also { spin.setImageDrawable(it); it.start() }
        }
        root.addView(column().apply {
            gravity = Gravity.CENTER_HORIZONTAL; setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
            background = GradientDrawable().apply { cornerRadius = ui.dp(12).toFloat(); setColor(0xFF101820.toInt()); setStroke(ui.dp(1), th.border) }
            addView(spin, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)))
            addView(sample, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(10) })
            addView(bar, LinearLayout.LayoutParams(ui.dp(160), ui.dp(5)).apply { topMargin = ui.dp(10) })
        }, LinearLayout.LayoutParams(-1, -2))

        /** قسم مقفول: المحتوى بيتبني أول ما يتفتح */
        fun section(title: () -> String, fill: (LinearLayout, () -> Unit) -> Unit) {
            val body = column().apply { visibility = View.GONE }
            val head = ui.text("", 15f, th.text, true).apply {
                setPadding(ui.dp(12), ui.dp(14), ui.dp(12), ui.dp(14)); background = ui.jbPane(false); isClickable = true; isFocusable = true
            }
            fun label() { head.text = (if (body.visibility == View.VISIBLE) "▾ " else "▸ ") + title() }
            fun build() { body.removeAllViews(); fill(body) { label(); refresh() } }
            head.setOnClickListener {
                body.visibility = if (body.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                if (body.visibility == View.VISIBLE) build()
                label()
            }
            label()
            root.addView(head, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
            root.addView(body, LinearLayout.LayoutParams(-1, -2))
        }

        fun choice(label: String, on: Boolean, dot: Int?, click: () -> Unit): TextView =
            ui.text((if (on) "✓ " else "") + label, 13f, dot ?: th.text, true).apply {
                gravity = Gravity.CENTER; minHeight = ui.dp(46); background = if (on) ui.box(th.surface, accent(), 16, 2) else ui.jbPane(false)
                isClickable = true; isFocusable = true; setOnClickListener { click() }
            }
        fun grid(box: LinearLayout, cells: List<View>, cols: Int) {
            cells.chunked(cols).forEach { chunk ->
                val r = line()
                for (v in chunk) r.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)) })
                box.addView(r, LinearLayout.LayoutParams(-1, -2))
            }
        }

        // ===== الأكسنت =====
        fun accentBody(body: LinearLayout, changed: () -> Unit) {
            body.removeAllViews()
            val cells = ArrayList<View>()
            fun pick(i: Int, light: Int, dark: Int) {
                Cfg.put("acc_" + Design.cur(), i.toString()); Themes.pushAccentToBrowser(act, light, dark)
                accentChanged = true; accentBody(body, changed); changed()
            }
            val custom = Design.accIdx() == 0 && Themes.browserAccent(th.isLight) != 0
            cells.add(choice("الأصلي", Design.accIdx() == 0 && !custom, null) { pick(0, 0, 0) })
            Design.accents.forEachIndexed { k, a -> cells.add(choice("● " + a.first, Design.accIdx() == k + 1, if (th.isLight) a.second else a.third) { pick(k + 1, a.second, a.third) }) }
            grid(body, cells, 2)
            // لون حر: شريط الدرجات — بيتطبّق أول ما ترفع صباعك
            fun lightOf(h: Int) = Color.HSVToColor(floatArrayOf(h.toFloat(), 0.72f, 0.55f))
            fun darkOf(h: Int) = Color.HSVToColor(floatArrayOf(h.toFloat(), 0.52f, 0.90f))
            val start = FloatArray(3).also { Color.colorToHSV(Themes.browserAccent(th.isLight).takeIf { it != 0 } ?: th.primary, it) }[0].toInt()
            val dot = View(act).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (th.isLight) lightOf(start) else darkOf(start)) } }
            val title = line()
            title.addView(ui.text(if (custom) "✓ لون من اختيارك" else "أو اختار أي لون", 13f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
            title.addView(dot, LinearLayout.LayoutParams(ui.dp(28), ui.dp(28)))
            body.addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(12) })
            val bar = android.widget.SeekBar(act).apply {
                layoutDirection = View.LAYOUT_DIRECTION_LTR; max = 359; progress = start.coerceIn(0, 359)
                contentDescription = "درجة اللون"
                progressDrawable = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, IntArray(7) { darkOf((it * 60) % 360) }).apply { cornerRadius = ui.dp(8).toFloat(); setSize(-1, ui.dp(12)) }
                splitTrack = false
                setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                    private var dragging = false
                    override fun onProgressChanged(s: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                        (dot.background as GradientDrawable).setColor(if (th.isLight) lightOf(p) else darkOf(p))
                        if (fromUser && !dragging) pick(0, lightOf(p), darkOf(p))   // ريموت التلفزيون (أسهم)
                    }
                    override fun onStartTrackingTouch(s: android.widget.SeekBar?) { dragging = true }
                    override fun onStopTrackingTouch(s: android.widget.SeekBar) { dragging = false; pick(0, lightOf(s.progress), darkOf(s.progress)) }
                })
            }
            body.addView(bar, LinearLayout.LayoutParams(-1, ui.dp(48)))
        }
        section({ "🎨 لون البرنامج · " + (Design.accents.getOrNull(Design.accIdx() - 1)?.first ?: if (Themes.browserAccent(th.isLight) != 0) "من اختيارك" else "الأصلي") }, ::accentBody)

        // ===== اللودنج =====
        section({ "⏳ شكل اللودنج · رقم " + Cfg.int("loader_style", 4).coerceIn(1, 6) }) { body, changed -> body.addView(AdvRows.loaderPicker(ui) { changed() }) }

        // ===== خط الترجمة + المكتبة =====
        var query = ""
        var lang = "ar"
        fun curFont() = Cfg.str("sub_font", "Cairo")
        section({ "🔤 خط الترجمة: " + (SubStyle.fontById(curFont())?.label ?: curFont()) }) { body, changed ->
            val list = column()
            val tabs = line()
            fun fill() {
                list.removeAllViews()
                val dirFonts = File(act.filesDir, "fonts")
                val all = SubStyle.fonts.map { it to "ar" } + SubStyle.libFonts.map { it to (if (FontLib.isLatin(it)) "en" else "ar") }
                val shown = all.filter { (f, l) -> if (query.isBlank()) l == lang else f.label.contains(query, true) || f.id.contains(query, true) }
                if (shown.isEmpty()) list.addView(ui.text("مفيش خط بالاسم ده", 12f, th.muted))
                for ((f, _) in shown) {
                    val file = f.file ?: continue
                    val inApk = file == "cairo.ttf" || file == "ibm_plex.ttf"
                    val have = inApk || File(dirFonts, file).isFile
                    val on = curFont() == f.id
                    val card = column().apply { setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)); background = if (on) ui.box(th.surface, accent(), 16, 2) else ui.jbPane(false) }
                    val img = ImageView(act).apply { adjustViewBounds = true; contentDescription = f.label; setColorFilter(th.text) }
                    try { act.assets.open("fontprev/" + file.removeSuffix(".ttf") + ".png").use { img.setImageBitmap(android.graphics.BitmapFactory.decodeStream(it)) } } catch (e: Throwable) { LogStore.err("Look:prev", e) }
                    card.addView(img, LinearLayout.LayoutParams(-1, ui.dp(44)))
                    val state = when {
                        on && have -> "✓ مستخدم"
                        have -> "استخدمه"
                        FontLib.busy(f) -> "⏳ بينزل…"
                        else -> "⬇ تنزيل " + FontLib.sizeText(f)
                    }
                    val row = line()
                    row.addView(ui.text(f.label, 13f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(ui.text(state, 13f, accent(), true))
                    card.addView(row)
                    card.isClickable = true; card.isFocusable = true
                    card.setOnClickListener {
                        if (have) { Cfg.put("sub_font", f.id); fill(); changed() }
                        else {
                            FontLib.download(act, f) { ok ->
                                if (act.isDestroyed) return@download
                                if (!ok) Notice.show(act, "⚠ التنزيل فشل، اتأكد من النت", 2600L)
                                fill(); changed()
                            }
                            fill()
                        }
                    }
                    if (have && !inApk && !on && SubStyle.libFonts.contains(f)) card.setOnLongClickListener { File(dirFonts, file).delete(); fill(); true }
                    list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
                }
            }
            fun paintTabs() {
                tabs.removeAllViews()
                for ((id, name) in listOf("ar" to "عربي", "en" to "English"))
                    tabs.addView(choice(name, lang == id, null) { lang = id; paintTabs(); fill() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), ui.dp(6), ui.dp(3), 0) })
            }
            val search = ui.input("🔎 دوّر على خط", query)
            search.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) { query = s?.toString()?.trim() ?: ""; fill() }
            })
            body.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
            body.addView(tabs)
            body.addView(ui.text("دوسة طويلة على خط منزّل (مش مستخدم) بتمسحه.", 11f, th.muted))
            body.addView(list)
            paintTabs(); fill()
            if (FontStore.missing(act) > 0) FontStore.sync(act.applicationContext)
        }

        // ===== خلفية الترجمة =====
        fun bgBody(body: LinearLayout, changed: () -> Unit) {
            body.removeAllViews()
            val box = column().apply { background = ui.jbPane(false); setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6)) }
            box.addView(ui.switchRow("إخفاء الخلفية", Cfg.str("sub_nobg", "0") == "1") { Cfg.put("sub_nobg", if (it) "1" else "0"); changed() })
            box.addView(ui.slider("غمقان الخلفية", Cfg.int("sub_bgopa", 45), 0, 100, "%") { Cfg.put("sub_bgopa", it.toString()); changed() })
            body.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
            val now = Cfg.str("sub_bgcolor", "#000000")
            val cells = bgColors.map { c ->
                TextView(act).apply {
                    text = if (c == now) "✓" else ""; setTextColor(-1); textSize = 18f; gravity = Gravity.CENTER; minHeight = ui.dp(46)
                    background = GradientDrawable().apply { cornerRadius = ui.dp(10).toFloat(); setColor(android.graphics.Color.parseColor(c)); setStroke(ui.dp(if (c == now) 2 else 1), if (c == now) accent() else th.border) }
                    contentDescription = c; isClickable = true; isFocusable = true
                    setOnClickListener { Cfg.put("sub_bgcolor", c); Cfg.put("sub_nobg", "0"); bgBody(body, changed); changed() }
                }
            }
            grid(body, cells, 4)
        }
        section({ "◼ خلفية الترجمة · " + (if (Cfg.str("sub_nobg", "0") == "1") "مخفية" else "" + Cfg.int("sub_bgopa", 45) + "%") }, ::bgBody)

        refresh()
        ui.sheet(act, "🎨 شكل المشغّل", listOf<View>(root), onClose = { spinner?.stop(); if (accentChanged) try { act.recreate() } catch (e: Throwable) { LogStore.err("Look:recreate", e) } }).show()
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun showClassic(act: Activity) {
        val ui = Ui(act, Themes.current()); val th = ui.th
        val dir = I18n.pageDir
        var accentChanged = false
        fun column() = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = dir }
        fun line() = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = dir; gravity = Gravity.CENTER_VERTICAL }
        val root = column().apply { setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(8)) }
        fun accent(): Int {
            val i = Design.accIdx()
            return if (i == 0) th.primary else Design.accents[i - 1].let { if (th.isLight) it.second else it.third }
        }

        // ===== المعاينة =====
        val spin = ImageView(act)
        val sample = ui.text("دي جملة ترجمة تجريبية · Subtitle", 17f, -1, true).apply { gravity = Gravity.CENTER; setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4)) }
        val bar = View(act)
        var spinner: WinSpinnerDrawable? = null
        fun refresh() {
            val st = SubStyle.load { k, d -> Cfg.str(k, d) }
            val f = st.effectiveFont()
            sample.typeface = f.file?.let { FontStore.load(act, it, st.weight()) } ?: android.graphics.Typeface.DEFAULT_BOLD
            val bc = try { android.graphics.Color.parseColor(st.bgColor) } catch (_: Throwable) { -0x1000000 }
            val a = if (st.noBg) 0 else st.bgOpa * 255 / 100
            sample.background = GradientDrawable().apply { cornerRadius = ui.dp(8).toFloat(); setColor((a shl 24) or (bc and 0x00FFFFFF)) }
            bar.background = GradientDrawable().apply { cornerRadius = ui.dp(3).toFloat(); setColor(accent()) }
            spinner?.stop()
            spinner = WinSpinnerDrawable(Cfg.int("loader_style", 4).coerceIn(1, 6)).also { spin.setImageDrawable(it); it.start() }
        }
        root.addView(column().apply {
            gravity = Gravity.CENTER_HORIZONTAL; setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
            background = GradientDrawable().apply { cornerRadius = ui.dp(12).toFloat(); setColor(0xFF101820.toInt()); setStroke(ui.dp(1), th.border) }
            addView(spin, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)))
            addView(sample, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(10) })
            addView(bar, LinearLayout.LayoutParams(ui.dp(160), ui.dp(5)).apply { topMargin = ui.dp(10) })
        }, LinearLayout.LayoutParams(-1, -2))

        /** قسم مقفول: المحتوى بيتبني أول ما يتفتح */
        fun section(title: () -> String, fill: (LinearLayout, () -> Unit) -> Unit) {
            val body = column().apply { visibility = View.GONE }
            val head = ui.text("", 15f, th.text, true).apply {
                setPadding(ui.dp(12), ui.dp(14), ui.dp(12), ui.dp(14)); background = ui.jbPane(false); isClickable = true; isFocusable = true
            }
            fun label() { head.text = (if (body.visibility == View.VISIBLE) "▾ " else "▸ ") + title() }
            fun build() { body.removeAllViews(); fill(body) { label(); refresh() } }
            head.setOnClickListener {
                body.visibility = if (body.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                if (body.visibility == View.VISIBLE) build()
                label()
            }
            label()
            root.addView(head, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
            root.addView(body, LinearLayout.LayoutParams(-1, -2))
        }

        fun choice(label: String, on: Boolean, dot: Int?, click: () -> Unit): TextView =
            ui.text((if (on) "✓ " else "") + label, 13f, dot ?: th.text, true).apply {
                gravity = Gravity.CENTER; minHeight = ui.dp(46); background = if (on) ui.box(th.surface, accent(), 16, 2) else ui.jbPane(false)
                isClickable = true; isFocusable = true; setOnClickListener { click() }
            }
        fun grid(box: LinearLayout, cells: List<View>, cols: Int) {
            cells.chunked(cols).forEach { chunk ->
                val r = line()
                for (i in 0 until cols) r.addView(chunk.getOrNull(i) ?: View(act), LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)) })
                box.addView(r, LinearLayout.LayoutParams(-1, -2))
            }
        }

        // ===== الأكسنت =====
        fun accentBody(body: LinearLayout, changed: () -> Unit) {
            body.removeAllViews()
            if (!Design.isNew()) { body.addView(ui.text("الشكل الحالي مالوش لون مختار.", 12f, th.muted)); return }
            val cells = ArrayList<View>()
            fun pick(i: Int, light: Int, dark: Int) {
                Cfg.put("acc_" + Design.cur(), i.toString()); Themes.pushAccentToBrowser(act, light, dark)
                accentChanged = true; accentBody(body, changed); changed()
            }
            cells.add(choice("الأصلي", Design.accIdx() == 0, null) { pick(0, 0, 0) })
            Design.accents.forEachIndexed { k, a -> cells.add(choice("● " + a.first, Design.accIdx() == k + 1, if (th.isLight) a.second else a.third) { pick(k + 1, a.second, a.third) }) }
            grid(body, cells, 2)
        }
        section({ "🎨 لون الأكسنت" }, ::accentBody)

        // ===== اللودنج =====
        section({ "⏳ شكل اللودنج" }) { body, changed -> body.addView(AdvRows.loaderPicker(ui) { changed() }) }

        // ===== خط الترجمة + المكتبة =====
        var query = ""
        var lang = "ar"
        fun curFont() = Cfg.str("sub_font", "Cairo")
        section({ "🔤 خط الترجمة: " + (SubStyle.fontById(curFont())?.label ?: curFont()) }) { body, changed ->
            val list = column()
            val tabs = line()
            fun fill() {
                list.removeAllViews()
                val dirFonts = File(act.filesDir, "fonts")
                val all = SubStyle.fonts.map { it to "ar" } + SubStyle.libFonts.map { it to (if (FontLib.isLatin(it)) "en" else "ar") }
                val shown = all.filter { (f, l) -> if (query.isBlank()) l == lang else f.label.contains(query, true) || f.id.contains(query, true) }
                if (shown.isEmpty()) list.addView(ui.text("مفيش خط بالاسم ده", 12f, th.muted))
                for ((f, _) in shown) {
                    val file = f.file ?: continue
                    val inApk = file == "cairo.ttf" || file == "ibm_plex.ttf"
                    val have = inApk || File(dirFonts, file).isFile
                    val on = curFont() == f.id
                    val card = column().apply { setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)); background = if (on) ui.box(th.surface, accent(), 16, 2) else ui.jbPane(false) }
                    val img = ImageView(act).apply { adjustViewBounds = true; contentDescription = f.label; setColorFilter(th.text) }
                    try { act.assets.open("fontprev/" + file.removeSuffix(".ttf") + ".png").use { img.setImageBitmap(android.graphics.BitmapFactory.decodeStream(it)) } } catch (e: Throwable) { LogStore.err("Look:prev", e) }
                    card.addView(img, LinearLayout.LayoutParams(-1, ui.dp(44)))
                    val state = when {
                        on && have -> "✓ مستخدم"
                        have -> "استخدمه"
                        FontLib.busy(f) -> "⏳ بينزل…"
                        else -> "⬇ تنزيل " + FontLib.sizeText(f)
                    }
                    val row = line()
                    row.addView(ui.text(f.label, 13f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(ui.text(state, 13f, accent(), true))
                    card.addView(row)
                    card.isClickable = true; card.isFocusable = true
                    card.setOnClickListener {
                        if (have) { Cfg.put("sub_font", f.id); fill(); changed() }
                        else {
                            FontLib.download(act, f) { ok ->
                                if (act.isDestroyed) return@download
                                if (!ok) Notice.show(act, "⚠ التنزيل فشل، اتأكد من النت", 2600L)
                                fill(); changed()
                            }
                            fill()
                        }
                    }
                    if (have && !inApk && !on && SubStyle.libFonts.contains(f)) card.setOnLongClickListener { File(dirFonts, file).delete(); fill(); true }
                    list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
                }
            }
            fun paintTabs() {
                tabs.removeAllViews()
                for ((id, name) in listOf("ar" to "عربي", "en" to "English"))
                    tabs.addView(choice(name, lang == id, null) { lang = id; paintTabs(); fill() }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), ui.dp(6), ui.dp(3), 0) })
            }
            val search = ui.input("🔎 دوّر على خط", query)
            search.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) { query = s?.toString()?.trim() ?: ""; fill() }
            })
            body.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
            body.addView(tabs)
            body.addView(ui.text("دوسة طويلة على خط منزّل (مش مستخدم) بتمسحه.", 11f, th.muted))
            body.addView(list)
            paintTabs(); fill()
            if (FontStore.missing(act) > 0) FontStore.sync(act.applicationContext)
        }

        // ===== خلفية الترجمة =====
        fun bgBody(body: LinearLayout, changed: () -> Unit) {
            body.removeAllViews()
            body.addView(ui.switchRow("إخفاء الخلفية", Cfg.str("sub_nobg", "0") == "1") { Cfg.put("sub_nobg", if (it) "1" else "0"); changed() })
            body.addView(ui.slider("غمقان الخلفية", Cfg.int("sub_bgopa", 45), 0, 100, "%") { Cfg.put("sub_bgopa", it.toString()); changed() })
            val now = Cfg.str("sub_bgcolor", "#000000")
            val cells = bgColors.map { c ->
                TextView(act).apply {
                    text = if (c == now) "✓" else ""; setTextColor(-1); textSize = 18f; gravity = Gravity.CENTER; minHeight = ui.dp(46)
                    background = GradientDrawable().apply { cornerRadius = ui.dp(10).toFloat(); setColor(android.graphics.Color.parseColor(c)); setStroke(ui.dp(if (c == now) 2 else 1), if (c == now) accent() else th.border) }
                    contentDescription = c; isClickable = true; isFocusable = true
                    setOnClickListener { Cfg.put("sub_bgcolor", c); Cfg.put("sub_nobg", "0"); bgBody(body, changed); changed() }
                }
            }
            grid(body, cells, 4)
        }
        section({ "◼ خلفية الترجمة" }, ::bgBody)

        refresh()
        ui.sheet(act, "🎨 شكل المشغّل", listOf<View>(root), onClose = { spinner?.stop(); if (accentChanged) try { act.recreate() } catch (e: Throwable) { LogStore.err("Look:recreate", e) } }).show()
    }
}
