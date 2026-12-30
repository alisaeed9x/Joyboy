package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.view.Gravity
import android.view.View
import android.view.animation.PathInterpolator
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * (v1601 — مواصفات الحزمة الفنية لمركز التحميلات: أبعاد 6.11 (كارت تخزين 22dp/صف 84dp/أيقونة 48dp/شريط 8dp)
 * + حركات مايكرو native من غير اعتمادية Lottie: ضغطة كروت وأزرار، ظهور الباتش، تلاشي أول فتح، تنفّس الماسكوت)
 * (v1600 — تنفيذ التصميم المعتمد من علي ١١:٤٢م «يلا نشتغل يلا» بعد تخيّل mockup اتبعتله واتوافق عليه:
 * مركز التحميلات فقط بشكل صور ChatGPT المرجعية بتاعته — ماسكوت وأيقونات PNG من حزمته (drawable-nodpi/mc_*)،
 * كروت صف-واحد: أيقونة + اسم + نبذة + حجم/رخصة/نسخة + بيل حالة (جاهز/تحديث/استكمال/تحميل) + شريط «تحديث متاح»،
 * رأس فيه الماسكوت وباتش عدد التحديثات، كارت مساحة بأيقونة وزرار «إدارة التخزين»، وزرار «فحص التحديثات» العريض.
 * PNG فقط — ممنوع SVG (قاعدة علي). الأيقونات الناقصة من الحزمة بتقع تلقائيًا على تايل الإيموجي القديم لحد ما تجهز.
 * v1594 — تصميم معتمد من علي ٣:٤٨م «تمام اشتغل»، بعد رسمة mockup اتوافق عليها) ⬇ مركز التحميلات — صفحة واحدة:
 * شريط «المساحة المستخدمة» فوق (مع زرار فحص التحديثات)، وأقسام قابلة للطي (أقسام اللغات بأعلامها من تسجيل المحرك: الإنجليزية/اليابانية/العربية/الصينية·الكورية، متعدد اللغات، أدوات ذكية، إضافات)،
 * وكل موديل كارت صغير في عمودين: أيقونة + اسم + نبذة سطر واحد + حجم/رخصة + حالة واضحة بكلمات + زرار رئيسي واحد حسب الحالة (تنزيل/إيقاف/استكمال/حدّث) ومفتاح 🟢/⚪ للأدوات.
 * ضغطة على الكارت = بطاقة التفاصيل الكاملة (الوصف + الرخصة + النسخة + كل الأفعال: جرّب/تحديث/إعادة تحميل/من الأول/حذف) — بدل الضغطة المطوّلة.
 * شارة «⬆ تحديث» على القسم اللي فيه موديل له نسخة أحدث، وشارة عداد على مدخل المركز في «المزيد» (BottomNav).
 * عام ومحايد: بيعرض اللي المحركات سجّلته في ModelDl (الألوان/الأسماء/المجموعات بتيجي مع التسجيل)، ومابيعرفش اسم أي محرك.
 * الألوان بتتشتق من الثيم الحالي (surface/card/text/border + لون القسم) فبتظبط مع كل الثيمات فاتح/داكن/زجاج. ما اتجرّبش على جهاز.
 */
class ModelCenterUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private val mcBlue = JT.CHAMP.toInt()   // (v1681) الأزرق المعتمد من الرسمة
    private val prog: Int get() = th.progress   // (v2081) لون التقدّم من الثيم
    private val dark = 0xFF1F1A12.toInt()
    private val main = Handler(Looper.getMainLooper())
    private val painters = ArrayList<() -> Unit>()
    private var dlg: Dialog? = null
    private lateinit var content: LinearLayout
    private val listener: () -> Unit = { main.post { for (p in painters) try { p() } catch (_: Throwable) {} } }

    private class Sec(val key: String, val name: String, val tint: Int, val order: Int, val entries: List<ModelDl.Entry>)

    // (v1695 — بطلب علي) حزم ML Kit مش ملفات بتتنزّل من رابط: التنزيل/الحالة/الحذف بينادي ML Kit SDK جوه MlKitTr — والمركز هو المكان الوحيد ليها
    private fun isMlkit(e: ModelDl.Entry): Boolean = e.id.startsWith(MlKitTr.ENTRY_PREFIX)
    private fun eReady(e: ModelDl.Entry): Boolean = if (isMlkit(e)) MlKitTr.packReady(MlKitTr.langOf(e.id)) else ModelDl.ready(e) != null
    /** (v2007 م5 — قرار علي ٥) أي تنزيل موديل من المركز بيتفتح له مركز التحميلات */
    private fun openDownloads(id: String) {
        try { if (ModelDl.viaCenter(id)) act.startActivity(android.content.Intent(act, com.jhaiian.clint.downloads.DownloadsActivity::class.java)) } catch (t: Throwable) { LogStore.err("ModelCenter:openDl", t) }
    }
    private fun eStart(e: ModelDl.Entry) {
        if (!isMlkit(e)) { ModelDl.start(e); openDownloads(e.id); return }   // (v1695) ممر لمركبة التنزيل العادية — ما كانش فيه recursion
        val lang = MlKitTr.langOf(e.id)
        Notice.show(act, "📦 بينزّل حزمة " + MlKitTr.langName(lang) + " (~30MB)…", 3000L)
        MlKitTr.downloadPack(lang) { ok, err ->
            try { Notice.show(act, if (ok) "✅ حزمة " + MlKitTr.langName(lang) + " جاهزة للترجمة الأوفلاين" else "⚠ فشل التنزيل: " + err, 4000L); buildPage() } catch (_: Throwable) {}
        }
    }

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

    /** (v1707 — صفحة 11 من الـmockup) دايرة بحرفين في النص: حلقة خضرا = جاهز، قوس = نسبة التنزيل، حلقة باهتة = مش منزّل */
    private inner class Ring(ctx: android.content.Context, private val abbr: String) : View(ctx) {
        var pct = -1; var ready = false
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        private val r = RectF()
        override fun onDraw(cv: Canvas) {
            val sw = ui.dp(4).toFloat(); val w = width.toFloat(); val h = height.toFloat()
            r.set(sw / 2, sw / 2, w - sw / 2, h - sw / 2)
            p.strokeWidth = sw
            p.color = blend(th.card, th.border, 0.9f); cv.drawArc(r, 0f, 360f, false, p)
            if (ready) { p.color = th.success; cv.drawArc(r, 0f, 360f, false, p) }
            else if (pct >= 0) { p.color = prog; cv.drawArc(r, -90f, 360f * pct.coerceIn(0, 100) / 100f, false, p) }
            tp.color = th.text; tp.textSize = ui.dp(if (pct >= 0 && !ready) 12 else 13).toFloat()
            cv.drawText(if (pct >= 0 && !ready) "$pct%" else abbr, w / 2, h / 2 + tp.textSize / 3f, tp)
        }
    }

    /** حرفين من اسم الموديل (لاتيني لو موجود، غير كده أول حرفين) */
    private fun abbrOf(name: String): String {
        val lat = name.filter { it.isLetter() && it.code < 128 }
        return if (lat.length >= 2) lat.take(2).uppercase() else name.filter { it.isLetter() }.take(2).ifEmpty { "··" }
    }

    /** شريط تقدّم رفيع جوه الكارت */
    private inner class Bar(ctx: android.content.Context, private val tint: Int, private val hDp: Int = 8) : View(ctx) {
        var pct = 0
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            p.color = blend(th.card, th.bg, 0.45f); r.set(0f, 0f, w, h); cv.drawRoundRect(r, h / 2, h / 2, p)
            val fw = w * pct.coerceIn(0, 100) / 100f
            if (fw > h / 2) { p.color = if (tint != 0) tint else mcBlue; r.set(w - fw, 0f, w, h); cv.drawRoundRect(r, h / 2, h / 2, p) }
        }
        override fun onMeasure(wm: Int, hm: Int) { super.onMeasure(wm, hm); setMeasuredDimension(MeasureSpec.getSize(wm), ui.dp(hDp)) }
    }

    private fun pill(t: String, filled: Int, f: () -> Unit): View {
        val txtCol = if (filled != 0) (if (lum(filled) > 0.55) 0xFF1F1A12.toInt() else 0xFFFFFFFF.toInt()) else mcBlue
        return ui.text(t, 11.5f, txtCol, true).apply {
            gravity = Gravity.CENTER; setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6))
            background = ui.box(if (filled != 0) filled else blend(th.card, mcBlue, 0.10f), if (filled != 0) filled else blend(th.border, mcBlue, 0.45f), 12)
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

    // ── (v1600) أيقونة PNG لكل موديل من حزمة علي — اللي ملهوش صورة لسه بيرجع لتايل الإيموجي ──
    private fun iconResFor(e: ModelDl.Entry): Int = when {
        e.id.contains("vad") -> R.drawable.mc_vad
        e.id.contains("moon") -> if (e.sub.contains("يابان")) R.drawable.mc_sakura else R.drawable.mc_moon
        e.id.contains("sense") -> R.drawable.mc_equalizer
        e.id.contains("lid") -> R.drawable.mc_abc
        e.id.contains("kara") -> R.drawable.mc_karaoke
        e.id.contains("punct") -> R.drawable.mc_punct
        e.id.contains("gtcrn") -> R.drawable.mc_mic
        else -> 0
    }

    // أيقونات «عارية» (شفافة بلا تايل من التوليد) — بتحتاج تايل ملوّن وراها زي تايل الإيموجي عشان تبان متسقة
    private fun isBareIcon(res: Int) = res == R.drawable.mc_karaoke || res == R.drawable.mc_punct || res == R.drawable.mc_vad

    private fun cardIcon(e: ModelDl.Entry, tint: Int, emoji: String): View {
        val res = iconResFor(e)
        return if (res != 0) ImageView(act).apply {
            setImageResource(res); scaleType = ImageView.ScaleType.FIT_CENTER
            if (isBareIcon(res)) {
                background = ui.box(blend(th.card, tint, 0.30f), blend(th.border, tint, 0.6f), 12)
                setPadding(ui.dp(7), ui.dp(7), ui.dp(7), ui.dp(7))
            }
        } else ui.text(emoji, 20f, th.text).apply {
            gravity = Gravity.CENTER
            background = ui.box(blend(th.card, tint, 0.30f), blend(th.border, tint, 0.6f), 12)
        }
    }

    /** (v2081) زرار رئيسي دهبي مليان («تنزيل» / «استكمال») */
    private fun goldBtn(t: String, f: () -> Unit): View = ui.text(t, 11.5f, dark, true).apply {
        gravity = Gravity.CENTER; setPadding(ui.dp(14), ui.dp(7), ui.dp(14), ui.dp(7))
        background = ui.box(mcBlue, mcBlue, 14)
        pressFx(this); setOnClickListener { f() }
    }

    /** (v2081) زرار دايري صغير (إيقاف مؤقت) */
    private fun circleBtn(t: String, f: () -> Unit): View = ui.text(t, 15f, th.text, true).apply {
        gravity = Gravity.CENTER
        background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(blend(th.card, th.border, 0.5f)); setStroke(ui.dp(1), th.border) }
        pressFx(this); setOnClickListener { f() }
    }

    private fun divider(): View = View(act).apply { setBackgroundColor(blend(th.card, th.border, 0.7f)) }

    private fun stPill(t: String, bg: Int, fg: Int, f: (() -> Unit)?): View = ui.text(t, 10.5f, fg, true).apply {
        gravity = Gravity.CENTER; setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5))
        background = ui.box(bg, fg, 11)
        if (f != null) setOnClickListener { f() }
    }

    // ── (v1601) حركات مايكرو أصلية من الحزمة الفنية (من غير Lottie): ضغطة + ظهور + تلاشي ──
    private val easeEnter = PathInterpolator(0f, 0f, 0.2f, 1f)
    private val easeStd = PathInterpolator(0.2f, 0f, 0f, 1f)
    private var mascotAnim: ValueAnimator? = null

    /** ضغطة: تصغير خفيف ورجوع (٩٠/١٣٠م.ث) — مش بتلغي الضغط العادي */
    private fun pressFx(v: View) {
        v.setOnTouchListener { vv, ev ->
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> vv.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).setInterpolator(easeEnter).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> vv.animate().scaleX(1f).scaleY(1f).setDuration(130).setInterpolator(easeStd).start()
            }
            false
        }
    }

    /** ظهور باتش: scale ٠٫٧٥→١ + شفافية (١٨٠م.ث، مرة واحدة لكل ظهور) */
    private fun popIn(v: View) {
        v.scaleX = 0.75f; v.scaleY = 0.75f; v.alpha = 0f
        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(180).setInterpolator(easeEnter).start()
    }

    // ── (v1600) كارت موديل — صف واحد بشكل التصميم المعتمد: أيقونة + نصوص + بيل حالة ──
    private fun modelCard(e: ModelDl.Entry, tint: Int, inGroup: Boolean = false): View {
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            if (inGroup) setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10)) else background = ui.box(th.card, th.border, 18)   // (v2081) جوه مجموعة: من غير إطار خاص
            minimumHeight = ui.dp(if (inGroup) 76 else 84)
        }
        val (emoji, name) = splitLabel(e.label)
        val updStrip = chip("⬆ تحديث متاح", 0xFFF2A323.toInt(), 0xFF3A2A05.toInt())
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        row.addView(cardIcon(e, tint, emoji), LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)))
        val txtCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(10), 0, 0, 0) }
        val nameRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        nameRow.addView(ui.text(name, 13.5f, th.text, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
        val cStar = ui.text("⭐", 11f, th.text)
        nameRow.addView(cStar, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(4) })
        txtCol.addView(nameRow)
        txtCol.addView(ui.text(e.note, 10.5f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }, lp(-1, -2, 1))
        val meta = ui.text("", 10f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
        txtCol.addView(meta, lp(-1, -2, 1))
        row.addView(txtCol, LinearLayout.LayoutParams(0, -2, 1f))
        val stCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        row.addView(stCol, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(8) })
        card.addView(row)
        card.addView(updStrip, lp(-2, -2, 6))
        val bar = Bar(act, prog, 6)
        fun paint() {
            val st = ModelDl.state(e.id)
            val ready = eReady(e)
            val have = ModelDl.sizeOnDisk(e)
            val upd = st.updAvail && !st.running
            cStar.visibility = if (e.star) View.VISIBLE else View.GONE
            updStrip.visibility = if (upd) View.VISIBLE else View.GONE
            meta.text = if (st.error.isNotEmpty() && !st.running) "⚠ " + st.error else "~" + e.approxMb + "MB · " + shortLicense(e.license) + (ModelDl.versionInfo(e)?.let { " · نسخة " + it } ?: "")   // (v1682) سبب الفشل بيظهر على الكارت
            meta.setTextColor(if (st.error.isNotEmpty() && !st.running) th.danger else th.muted)
            val errNow = st.error.isNotEmpty() && !st.running; meta.setSingleLine(!errNow); if (errNow) meta.maxLines = 3; meta.ellipsize = android.text.TextUtils.TruncateAt.END
            stCol.removeAllViews()
            txtCol.removeView(bar)
            when {
                st.running -> {
                    val pct = if (st.total > 0) (st.done * 100L / st.total).toInt().coerceIn(0, 99) else 0
                    if (isMlkit(e)) stCol.addView(stPill("⏳ " + pct + "٪", blend(th.card, prog, 0.10f), prog, null))   // (v1719) تنزيل الـSDK مالوش إيقاف مؤقت
                    else stCol.addView(circleBtn("⏸") { ModelDl.pause(e.id) }, LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)))   // (v2081) إيقاف مؤقت دايري
                    stCol.addView(ui.text(pct.toString() + "%", 12f, th.text, true), lp(-2, -2, 2))
                    stCol.addView(ui.text(if (st.bps > 0) ModelDl.fmtMb(st.bps) + "/ث" else "—", 9f, th.muted), lp(-2, -2, 1))
                    bar.pct = pct; bar.invalidate(); txtCol.addView(bar, lp(-1, -2, 5))   // (v2081) الشريط جوه عمود النص زي التصميم
                }
                ready -> {
                    stCol.addView(stPill("✔ جاهز", blend(th.card, th.success, 0.20f), th.success, null))
                    if (upd) stCol.addView(stPill("⬆ حدّث", 0xFFF2A323.toInt(), 0xFF3A2A05.toInt()) { confirmUpdate(e) }, lp(-2, -2, 4))
                    val tg = ModelTry.toggle(e.id)
                    if (tg != null) {
                        val on = tg.get()
                        stCol.addView(stPill(if (on) "🟢 شغّال" else "⚪ مقفول", blend(th.card, th.border, 0.5f), th.muted) { tg.set(!tg.get()); paint() }, lp(-2, -2, 4))
                    }
                }
                st.error.isNotEmpty() -> stCol.addView(stPill("↻ إعادة المحاولة", blend(th.card, th.danger, 0.12f), th.danger) { eStart(e) })
                st.paused || have > 0 -> stCol.addView(goldBtn("▶ استكمال") { eStart(e) })
                else -> stCol.addView(goldBtn("⬇ تنزيل") { eStart(e) })
            }
        }
        val openDetails = { details(e, tint) }
        pressFx(card)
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
            val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10)) }
            col.addView(ui.text(e.note, 12.5f, th.text), lp(-1, -2, 2))
            col.addView(ui.text("~" + e.approxMb + "MB · " + e.license + (ModelDl.versionInfo(e)?.let { " · نسخة " + it } ?: ""), 11f, th.muted), lp(-1, -2, 6))
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            col.addView(row, lp(-1, -2, 6))
            val d = GAlert(act).setTitle(emoji + " " + name).setView(col).show()
            fun act0(v: View, f: () -> Unit) { row.addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(6) }); v.setOnClickListener { d.dismiss(); f() } }
            val st = ModelDl.state(e.id); val ready = eReady(e); val have = if (isMlkit(e)) 0L else ModelDl.sizeOnDisk(e)
            // الزرار الرئيسي للحالة (نفس منطق الكارت)
            when {
                st.running -> if (!isMlkit(e)) act0(pill("⏸ إيقاف", 0) {}) { ModelDl.pause(e.id) }   // (v1719) تنزيل الـSDK مالوش إيقاف
                ready && st.updAvail -> act0(pill("⬆ حدّث", 0xFFE0B45C.toInt()) {}) { confirmUpdate(e) }
                ready -> {}
                st.error.isNotEmpty() || st.paused || have > 0 -> act0(pill("▶ استكمال", mcBlue) {}) { eStart(e) }
                else -> act0(pill("⬇ تنزيل", mcBlue) {}) { eStart(e) }
            }
            if (ready && ModelTry.has(e.id)) act0(pill("▶ جرّب", 0) {}) { tryModel(e) }
            if (ready) act0(pill("🔁 إعادة تحميل", 0) {}) {
                GAlert(act).setTitle("🔁 إعادة تحميل")
                    .setMessage("«" + e.label + "» هيتمسح من الجهاز ويتنزّل من الأول من النت — مفيد لو الموديل مش شغال كويس.")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("أعد التحميل") { _, _ -> CheckLog.tap(CheckLog.TOPIC_MODELS, "🔁 إعادة تحميل · " + e.label, "الملفات تتمسح وتتنزّل من الأول"); if (isMlkit(e)) eStart(e) else { ModelDl.reload(e); openDownloads(e.id) } }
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
                .setPositiveButton("من الأول") { _, _ -> ModelDl.restart(e.id); openDownloads(e.id) }
                .show()
        } catch (t: Throwable) { LogStore.err("ModelCenter:restart", t) }
    }

    private fun confirmUpdate(e: ModelDl.Entry) {
        try {
            GAlert(act).setTitle("⬆ تحديث")
                .setMessage("فيه نسخة أحدث من «" + e.label + "» على السيرفر. تنزّلها دلوقتي؟ النسخة الحالية هتتبدل بالجديدة.")
                .setNegativeButton("لأ", null)
                .setPositiveButton("حدّث") { _, _ -> ModelDl.update(e); openDownloads(e.id) }
                .show()
        } catch (t: Throwable) { LogStore.err("ModelCenter:upd", t) }
    }

    private fun confirmDelete(e: ModelDl.Entry) {
        try {
            GAlert(act).setTitle("🗑 حذف")
                .setMessage("احذف «" + e.label + "» من الجهاز؟ لو احتجته تاني هتنزّله من هنا برضه.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("احذف") { _, _ ->
                    if (isMlkit(e)) MlKitTr.deletePack(MlKitTr.langOf(e.id)) { ok -> try { Notice.show(act, if (ok) "🗑 اتحذفت الحزمة" else "⚠ الحذف فشل", 2500L); buildPage() } catch (_: Throwable) {} }
                    else ModelDl.delete(e)
                }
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
        val ready = s.entries.count { eReady(it) }
        if (s.entries.any { ModelDl.state(it.id).running }) return "بينزّل الآن" to th.text
        if (ready == total) return "منزّل $ready من $total" to th.success
        if (ready > 0) return "منزّل $ready من $total" to th.muted
        val mb = s.entries.sumOf { it.approxMb.toLong() }
        return "ينقصه $total · ~" + mb + "MB" to th.muted
    }

    // ── (v1600) كارت المساحة بشكل التصميم المعتمد: أيقونة + «إدارة التخزين» + شريط تقدم ──
    private fun storageCard(): View {
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
            background = ui.box(th.card, th.border, 22)
        }
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val line1 = ui.text("", 13.5f, th.text, true)
        val line2 = ui.text("", 10.5f, th.muted)
        col.addView(line1); col.addView(line2, lp(-1, -2, 2))
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val manage = ui.text("🧹 إدارة التخزين", 11.5f, dark, true).apply {
            gravity = Gravity.CENTER; setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)); background = ui.box(mcBlue, mcBlue, 14)
        }
        pressFx(manage)
        manage.setOnClickListener {
            try { act.startActivity(android.content.Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
            catch (_: Throwable) { try { Notice.show(act, "افتح إعدادات النظام ← التخزين", 2000L) } catch (_: Throwable) {} }
        }
        row.addView(manage, LinearLayout.LayoutParams(-2, -2))
        row.addView(ImageView(act).apply { setImageResource(R.drawable.mc_storage); scaleType = ImageView.ScaleType.FIT_CENTER }, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)).apply { marginStart = ui.dp(8) })
        box.addView(row)
        val bar = Bar(act, mcBlue, 6)
        val pctTv = ui.text("", 12f, th.text, true)
        fun paint() {
            try {
                val used = ModelDl.all().sumOf { ModelDl.sizeOnDisk(it) }
                val fs = StatFs(act.filesDir.absolutePath)
                line1.text = ModelDl.fmtMb(used) + " من " + ModelDl.fmtMb(fs.totalBytes)
                line2.text = "متاح ~" + ModelDl.fmtMb(fs.availableBytes) + " · التنزيل بيكمّل من مكانه"
                bar.pct = (used * 100L / fs.totalBytes.coerceAtLeast(1)).toInt().coerceIn(1, 100); bar.invalidate(); pctTv.text = ((used * 100L / fs.totalBytes.coerceAtLeast(1)).toInt().coerceIn(0, 100)).toString() + "%"
            } catch (_: Throwable) {}
        }
        painters.add { paint() }
        paint()
        val barRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        barRow.addView(bar, LinearLayout.LayoutParams(0, -2, 1f))
        barRow.addView(pctTv, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(10) })
        box.addView(barRow, lp(-1, -2, 8))
        // (v2354) الموديلات تفضل بعد مسح البرنامج
        val keepTv = ui.text("", 12f, th.text, true).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(10), 0, ui.dp(2)) }
        fun keepPaint() { keepTv.text = if (ModelKeep.allowed()) "✅ الموديلات محفوظة حتى لو مسحت البرنامج" else "💾 دوس هنا عشان الموديلات تفضل بعد مسح البرنامج" }
        fun keepNow() {
            keepPaint()
            ModelKeep.sync(act) { n -> act.runOnUiThread { if (n > 0) Notice.show(act, "💾 رجّعت $n ملف — اقفل الصفحة وافتحها", 3500L) } }
        }
        pressFx(keepTv)
        keepTv.setOnClickListener { if (ModelKeep.allowed()) keepNow() else PermAsk.allFiles(act, { keepNow() }, { keepPaint() }) }
        painters.add { keepPaint() }
        keepPaint()
        box.addView(keepTv, lp(-1, -2, 4))
        paint()
        return box
    }

    // ── (v2081) زرار «فحص التحديثات»: دهبي عريض، دوّار صغير جواه أثناء الفحص، وبعدها عدد التحديثات ──
    private var spinAnim: ValueAnimator? = null

    private fun checkButton(): View {
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = com.tttt.subtitler.I18n.pageDir; background = ui.box(mcBlue, mcBlue, 16) }
        val icon = ui.text("⟳", 18f, dark, true).apply { gravity = Gravity.CENTER }
        val label = ui.text("فحص التحديثات", 14f, dark, true)
        row.addView(icon, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(8) })
        row.addView(label, LinearLayout.LayoutParams(-2, -2))
        var resultTxt: String? = null
        fun paint() {
            val busy = ModelDl.updChecking
            label.text = if (busy) "جارٍ الفحص…" else (resultTxt ?: "فحص التحديثات")
            if (busy) {
                if (spinAnim == null) spinAnim = ValueAnimator.ofFloat(0f, 360f).apply {
                    duration = 900; repeatCount = ValueAnimator.INFINITE; interpolator = android.view.animation.LinearInterpolator()
                    addUpdateListener { icon.rotation = it.animatedValue as Float }
                    start()
                }
            } else { spinAnim?.cancel(); spinAnim = null; icon.rotation = 0f }
        }
        pressFx(row)
        row.setOnClickListener {
            if (ModelDl.updChecking) return@setOnClickListener
            resultTxt = null
            ModelDl.checkUpdates(force = true) { n -> main.post {
                resultTxt = if (n > 0) "فيه " + n + " تحديث متاح" else "كل المحركات محدّثة"
                try { paint() } catch (_: Throwable) {}
                try { CheckLog.check(CheckLog.TOPIC_MODELS, "model.updcheck", "🔎 فحص التحديثات", "يكشف التحديثات المتاحة", if (n > 0) "فيه " + n + " تحديث" else "مفيش تحديثات", true) } catch (_: Throwable) {}
            } }
            paint()
        }
        painters.add { paint() }
        paint()
        return row
    }

    // ── قسم قابل للطي ──

    // ── (v1681 — الموكاب المعتمد من علي) تابين: المحركات | الأدوات الذكية + شريط «يحتاج انتباه» + تايلز اللغات ──
    private var tab = 0
    private var attnKey = ""
    private var scroll: ScrollView? = null
    private var tabsAnchor: View? = null

    private fun isToolEntry(e: ModelDl.Entry) = e.id.startsWith("tool-") || e.id == "lid-model" || e.id.contains("vad") || e.group == ModelDl.EXTRA_GROUP
    private fun needsAttn(e: ModelDl.Entry): Boolean { val st = ModelDl.state(e.id); return !st.running && (st.updAvail || st.error.isNotEmpty()) }

    private fun modelTile(e: ModelDl.Entry, tint: Int): View {
        val (emoji, name0) = splitLabel(e.label)
        val name = (if (e.sub.isNotBlank()) name0.substringAfterLast(' ') else name0) + (if (e.star) " ⭐" else "")
        val tile = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(3), ui.dp(10), ui.dp(3), ui.dp(8))
            background = ui.box(th.card, th.border, 16)
        }
        val ring = Ring(act, abbrOf(name0))
        tile.addView(ring, LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)))
        tile.addView(ui.text(name, 11.5f, th.text, true).apply { gravity = Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(-1, -2, 5))
        val sizeTv = ui.text("", 10f, th.muted).apply { gravity = Gravity.CENTER }
        tile.addView(sizeTv, lp(-1, -2, 1))
        val stBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        tile.addView(stBox, lp(-1, -2, 5))
        fun paint() {
            val st = ModelDl.state(e.id)
            val ready = eReady(e)
            val have = ModelDl.sizeOnDisk(e)
            sizeTv.text = "~" + e.approxMb + "MB"
            ring.ready = ready; ring.pct = if (st.running) (if (st.total > 0) (st.done * 100L / st.total).toInt().coerceIn(0, 99) else 0) else -1; ring.invalidate()
            stBox.removeAllViews()
            when {
                st.running -> {
                    val pct = if (st.total > 0) (st.done * 100L / st.total).toInt().coerceIn(0, 99) else 0
                    if (isMlkit(e)) stBox.addView(stPill("⏳ " + pct + "٪", blend(th.card, prog, 0.10f), prog, null))   // (v1719) تنزيل الـSDK مالوش إيقاف مؤقت
                    else stBox.addView(stPill("⏸ " + pct + "٪", blend(th.card, prog, 0.10f), prog) { ModelDl.pause(e.id) })
                }
                ready && st.updAvail -> stBox.addView(stPill("⬆ حدّث", blend(th.card, 0xFFF2A323.toInt(), 0.18f), 0xFFE08A00.toInt()) { confirmUpdate(e) })
                ready -> stBox.addView(stPill("✔ جاهز", blend(th.card, th.success, 0.20f), th.success, null))
                st.error.isNotEmpty() -> stBox.addView(stPill("↻ إعادة المحاولة", blend(th.card, th.danger, 0.12f), th.danger) { eStart(e) })
                st.paused || have > 0 -> stBox.addView(goldBtn("▶ استكمال") { eStart(e) })
                else -> stBox.addView(goldBtn("⬇ تنزيل") { eStart(e) })
            }
        }
        pressFx(tile)
        tile.setOnClickListener { details(e, tint) }
        painters.add { paint() }
        paint()
        return tile
    }

    private fun titleRow(title: String, sum: ((android.widget.TextView) -> Unit)?): View {
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        head.addView(ui.text(title, 15f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (sum != null) {
            val t = ui.text("", 11f, th.muted)
            head.addView(t, LinearLayout.LayoutParams(-2, -2))
            painters.add { sum(t) }; sum(t)
        }
        return head
    }

    /** (v2081) تايلز ٢ في الصف جوه جسم المجموعة (حزم متعددة اللغات) */
    private fun addTiles(body: LinearLayout, shown: List<ModelDl.Entry>, tint: Int) {
        for (r in shown.sortedBy { it.approxMb }.chunked(2)) {
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            for (e in r) row.addView(modelTile(e, tint), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(4); marginEnd = ui.dp(4) })
            repeat(2 - r.size) { row.addView(View(act), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = ui.dp(4); marginEnd = ui.dp(4) }) }
            body.addView(row, lp(-1, -2, 6))
        }
    }

    /** (v2081) مجموعة قابلة للطي: عنوان + ملخص + سهم؛ الطي بتغيير ارتفاع وشفافية من غير إعادة بناء الصفحة */
    private fun groupCard(key: String, title: String, summary: (() -> Pair<String, Int>)?, fill: (LinearLayout) -> Unit): View {
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            background = ui.box(th.card, th.border, 20); setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(6))
        }
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(8)) }
        head.addView(ui.text(title, 14f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        val sumTv = ui.text("", 10.5f, th.muted)
        head.addView(sumTv, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(10) })
        val chev = ui.text("⌃", 15f, th.muted, true)
        head.addView(chev, LinearLayout.LayoutParams(-2, -2))
        card.addView(head)
        val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fill(body)
        card.addView(body)
        fun applyOpen(open: Boolean) { body.visibility = if (open) View.VISIBLE else View.GONE; chev.text = if (open) "⌃" else "⌄" }
        applyOpen(key !in collapsed)
        pressFx(head)
        head.setOnClickListener {
            android.transition.TransitionManager.beginDelayedTransition(card, android.transition.AutoTransition().setDuration(180))
            val open = body.visibility != View.VISIBLE
            if (open) collapsed.remove(key) else collapsed.add(key)
            try { Cfg.put("mcc_coll", collapsed.joinToString("|")) } catch (_: Throwable) {}
            applyOpen(open)
        }
        if (summary != null) {
            fun ps() { val (t, c) = summary(); sumTv.text = t; sumTv.setTextColor(c) }
            painters.add { ps() }; ps()
        }
        return card
    }

    /** صفوف موديلات جوه جسم مجموعة، بينها فواصل رفيعة */
    private fun addRows(body: LinearLayout, es: List<ModelDl.Entry>, tintOf: (ModelDl.Entry) -> Int) {
        es.forEachIndexed { i, e ->
            if (i > 0) body.addView(divider(), LinearLayout.LayoutParams(-1, ui.dp(1)).apply { marginStart = ui.dp(10); marginEnd = ui.dp(10) })
            body.addView(modelCard(e, tintOf(e), true), lp(-1, -2))
        }
    }

    private fun tabsBar(): View {
        val bar = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)); background = ui.box(th.card, th.border, 18)
        }
        val names = listOf("🎙 المحركات", "🧰 الأدوات الذكية", "🧱 أساسيات")
        for (i in names.indices) {
            val on = tab == i
            val t = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = if (on) ui.box(blend(th.card, mcBlue, 0.18f), blend(th.border, mcBlue, 0.5f), 14) else null
            }
            t.addView(ui.text(names[i], 12.5f, if (on) mcBlue else th.muted, true).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(10), 0, ui.dp(6)) }, LinearLayout.LayoutParams(-2, -2))
            t.addView(View(act).apply { background = if (on) ui.box(mcBlue, mcBlue, 2) else null }, LinearLayout.LayoutParams(ui.dp(40), ui.dp(3)).apply { bottomMargin = ui.dp(5) })   // مؤشر سفلي للتبويب المختار
            pressFx(t)
            t.setOnClickListener { if (tab != i) { tab = i; buildPage(); scroll?.post { scroll?.scrollTo(0, tabsAnchor?.top ?: 0) } } }
            bar.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        tabsAnchor = bar
        return bar
    }

    /** (v2006) كارت مكتبة نيتف: الحالة + زرار تحميل (بيتنزّل في مركز التحميلات). ضغطة مطوّلة = spike الاختبار بالمسار */
    private fun libCard(l: NativeLibs.Lib, inGroup: Boolean = false): View {
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); if (!inGroup) background = ui.box(th.card, th.border, 16) }
        val txt = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        txt.addView(ui.text(l.nameAr, 13f, th.text, true))
        val sub = ui.text("", 10.5f, th.muted)
        txt.addView(sub, lp(-2, -2, 2))
        row.addView(txt, LinearLayout.LayoutParams(0, -2, 1f))
        val holder = LinearLayout(act)
        row.addView(holder, LinearLayout.LayoutParams(-2, -2))
        row.setOnLongClickListener { NativeLibs.spike(act); true }
        fun paint() {
            val c = act.applicationContext
            holder.removeAllViews()
            val green = 0xFF2E9E6B.toInt()
            when (NativeLibs.status(c, l)) {
                0 -> { sub.text = (if (NativeLibs.bundled(c, l)) "مدمجة في البرنامج · " else "متنزّلة · ") + l.ver; holder.addView(stPill("جاهزة ✓", blend(th.card, green, 0.18f), green, null)) }
                1 -> { sub.text = "بتتنزّل في مركز التحميلات…"; holder.addView(stPill("بتتنزّل", blend(th.card, prog, 0.15f), prog, null)) }
                else -> { sub.text = "حوالي " + l.mb + " MB · مش متنزّلة"; holder.addView(goldBtn("⬇ تنزيل") { NativeLibs.download(act, l, false, act) }) }
            }
        }
        painters.add { paint() }; paint()
        return row
    }

    private fun toolsBody(col: LinearLayout, attn: Set<String>) {
        val titles = listOf("🔥 الترجمة المحروقة", "🎵 أدوات الصوت", "📝 أدوات التفريغ", "🧩 أدوات أخرى")
        fun bucket(e: ModelDl.Entry) = when {
            e.tool == "burned" -> 0
            e.tool == "audio" -> 1
            e.tool == "text" -> 2
            e.id.contains("gtcrn") || e.id.contains("diar") || e.id.contains("kara") || e.id.contains("vad") -> 1
            e.id.contains("punct") || e.id == "lid-model" -> 2
            else -> 3
        }
        val tools = ModelDl.all().filter { isToolEntry(it) && !isMlkit(it) }
        for (b in 0..3) {
            val es = tools.filter { bucket(it) == b && it.id !in attn }
            if (es.isEmpty()) continue
            val all = tools.filter { bucket(it) == b }
            col.addView(groupCard("t:" + b, titles[b], { secSummary(Sec("t:" + b, titles[b], 0, b, all)) }) { body ->
                addRows(body, es.sortedBy { it.approxMb }) { e -> e.tint.let { if (it != 0) it else JT.CREAM.toInt() } }
            }, lp(-1, -2, 10))
        }
        mlkitGroup(col)
    }

    /** (v2107) ترجمة أوفلاين ML Kit: بيظهر 3 لغات بس (عربي · إنجليزي · ياباني) + اللي نزّلته أو بيتنزّل — الباقي (59 لغة) بمربع بحث */
    private fun mlkitGroup(col: LinearLayout) {
        val ml = ModelDl.all().filter { isMlkit(it) }
        if (ml.isEmpty()) return
        val order = { e: ModelDl.Entry -> MlKitTr.LANGS.indexOfFirst { it.first == MlKitTr.langOf(e.id) }.let { if (it < 0) 999 else it } }
        val summ = { if (ml.any { ModelDl.state(it.id).running }) ("بينزّل الآن" to th.text) else { val n = ml.count { eReady(it) }; ("منزّل " + n + " من " + ml.size) to (if (n > 0) th.success else th.muted) } }
        col.addView(groupCard("t:ml", "🌍 ترجمة أوفلاين (ML Kit)", summ) { body ->
            val box = ui.input("🔎 دوّر على لغة (فرنسي · French · fr …)", "")
            val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            val hint = ui.text("", 10.5f, th.muted, false)
            fun fill(q: String) {
                list.removeAllViews()
                val qq = q.trim().lowercase()
                val shown = if (qq.isEmpty()) ml.filter { MlKitTr.langOf(it.id) in MlKitTr.TOP || eReady(it) || ModelDl.state(it.id).running }
                else ml.filter { val c = MlKitTr.langOf(it.id); c.lowercase() == qq || c.lowercase().startsWith(qq) || MlKitTr.langName(c).contains(qq) || java.util.Locale(c).getDisplayLanguage(java.util.Locale.ENGLISH).lowercase().contains(qq) || java.util.Locale(c).getDisplayLanguage(java.util.Locale("ar")).contains(qq) }
                hint.text = if (qq.isEmpty()) "ظاهر: عربي · إنجليزي · ياباني + اللي نزّلته. باقي اللغات (" + (ml.size - MlKitTr.TOP.size) + ") اكتب اسمها فوق." else if (shown.isEmpty()) "مفيش لغة بالاسم ده" else shown.size.toString() + " لغة"
                addRows(list, shown.sortedBy { order(it) }) { e -> e.tint.let { if (it != 0) it else JT.CREAM.toInt() } }
            }
            var pending: Runnable? = null
            box.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    pending?.let { box.removeCallbacks(it) }
                    val r = Runnable { try { fill(s?.toString().orEmpty()) } catch (_: Throwable) {} }
                    pending = r; box.postDelayed(r, 250L)
                }
            })
            body.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(10), ui.dp(8), ui.dp(10), 0) })
            body.addView(hint, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(12), ui.dp(2), ui.dp(12), ui.dp(4)) })
            body.addView(list, lp(-1, -2))
            fill("")
        }, lp(-1, -2, 10))
    }

    private fun enginesBody(col: LinearLayout, attn: Set<String>) {
        for (s in buildSections()) {
            val all = s.entries.filter { !isToolEntry(it) }
            val shown = all.filter { it.id !in attn }
            if (shown.isEmpty()) continue
            if (shown.any { it.id.startsWith("tgasr-p-") }) { col.addView(tgPacksCard(s, all, shown), lp(-1, -2, 10)); continue }
            val tiles = shown.size >= 2 && (s.name.contains("متعدد") || shown.all { it.langs.contains(",") })   // حزم اللغات المتعددة: تايلز مستقلة، كل واحدة بزرارها
            col.addView(groupCard(s.key, s.name, { secSummary(Sec(s.key, s.name, s.tint, s.order, all)) }) { body ->
                if (tiles) addTiles(body, shown, s.tint) else addRows(body, shown.sortedBy { it.approxMb }) { s.tint }
            }, lp(-1, -2, 10))
        }
    }

    private var tgMore = false

    /** حزم تليجرام: عربي/إنجليزي/ياباني (واللي متنزّل)، والباقي ورا «لغات أخرى» ببحث */
    private fun tgPacksCard(s: Sec, all: List<ModelDl.Entry>, shown: List<ModelDl.Entry>): View {
        val top = listOf("tgasr-p-ar", "tgasr-p-en-es-it-pt", "tgasr-p-ja")
        val main = shown.filter { it.id in top || eReady(it) || ModelDl.state(it.id).running }.sortedBy { top.indexOf(it.id).let { i -> if (i < 0) 9 else i } }
        val rest = shown.filter { x -> main.none { it.id == x.id } }.sortedBy { it.label }
        return groupCard(s.key, s.name, { secSummary(Sec(s.key, s.name, s.tint, s.order, all)) }) { body ->
            addRows(body, main) { s.tint }
            val box = ui.input("🔎 دوّر باسم اللغة", "")
            val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            val panel = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; visibility = if (tgMore) View.VISIBLE else View.GONE }
            fun fill(q: String) {
                list.removeAllViews()
                addRows(list, rest.filter { q.isBlank() || it.label.contains(q.trim(), ignoreCase = true) }) { s.tint }
            }
            box.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(t: android.text.Editable?) { try { fill(t?.toString().orEmpty()) } catch (_: Throwable) {} }
            })
            panel.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(10), ui.dp(8), ui.dp(10), 0) })
            panel.addView(list, lp(-1, -2))
            val more = ui.text("🌍 لغات أخرى", 13f, th.text, true).apply {
                gravity = Gravity.CENTER; minimumHeight = ui.dp(48); background = ui.box(th.card, th.border, 14)
                setOnClickListener {
                    tgMore = !tgMore
                    panel.visibility = if (tgMore) View.VISIBLE else View.GONE
                    if (tgMore && list.childCount == 0) fill("")
                }
            }
            if (rest.isNotEmpty()) {
                body.addView(more, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(10), ui.dp(8), ui.dp(10), 0) })
                body.addView(panel, lp(-1, -2))
                if (tgMore) fill("")
            }
        }
    }

    // ── (v2083) تاب «أساسيات»: تحميلات أول تشغيل (ملفات + مكتبات نيتف + خطوط) بنفس شكل صفوف الأدوات ──
    private class Basic(val key: String, val name: String, val note: String, val mb: Int, val emoji: String, val libId: String, val ready: () -> Boolean)

    private fun basicList(): List<Basic> {
        val l = ArrayList<Basic>()
        for (x in BigAssets.ALL) l.add(Basic("asset:" + x.name, x.nameAr, "ملف بيانات محلي", x.mb, if (x.name.startsWith("irdb")) "📡" else "🛡", "") { BigAssets.present(act, x) })
        for (x in NativeLibs.ALL) l.add(Basic("lib:" + x.id, x.nameAr, "مكتبة نيتف · نسخة " + x.ver, x.mb, "🧱", x.id) { NativeLibs.present(act, x) })
        l.add(Basic("fonts", "الخطوط الإضافية", "خطوط الترجمة والعرض", 0, "🔠", "") { FontStore.missing(act) == 0 })
        return l
    }

    private fun basicRow(b: Basic): View {
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10)); minimumHeight = ui.dp(76)
        }
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        row.addView(ui.text(b.emoji, 20f, th.text).apply {
            gravity = Gravity.CENTER; background = ui.box(blend(th.card, mcBlue, 0.30f), blend(th.border, mcBlue, 0.6f), 12)
        }, LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)))
        val txtCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(10), 0, 0, 0) }
        txtCol.addView(ui.text(b.name, 13.5f, th.text, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        txtCol.addView(ui.text(b.note, 10.5f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }, lp(-1, -2, 1))
        val meta = ui.text("", 10f, th.muted).apply { setSingleLine() }
        txtCol.addView(meta, lp(-1, -2, 1))
        row.addView(txtCol, LinearLayout.LayoutParams(0, -2, 1f))
        val stCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        row.addView(stCol, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(8) })
        card.addView(row)
        val bar = Bar(act, prog, 6)
        fun paint() {
            val ready = try { b.ready() } catch (_: Throwable) { false }
            val pct = FrQueue.percentOf(b.key)
            val failed = FrQueue.isFailed(b.key)
            meta.text = (if (b.mb > 0) "~" + b.mb + "MB" else "") + (if (failed && pct < 0) (if (b.mb > 0) " · " else "") + "⚠ فشل التنزيل" else "")
            meta.setTextColor(if (failed && pct < 0) th.danger else th.muted)
            stCol.removeAllViews(); txtCol.removeView(bar)
            when {
                pct >= 0 -> {
                    stCol.addView(ui.text(if (pct > 0) pct.toString() + "%" else "في الدور", 12f, th.text, true))
                    stCol.addView(ui.text("جارٍ التنزيل", 9f, th.muted), lp(-2, -2, 1))
                    bar.pct = pct; bar.invalidate(); txtCol.addView(bar, lp(-1, -2, 5))
                }
                ready -> stCol.addView(stPill("✔ جاهز", blend(th.card, th.success, 0.20f), th.success, null))
                failed -> stCol.addView(stPill("↻ إعادة المحاولة", blend(th.card, th.danger, 0.12f), th.danger) { FrQueue.retry(act.applicationContext, b.key); paint() })
                else -> stCol.addView(goldBtn("⬇ تنزيل") { FrQueue.retry(act.applicationContext, b.key); paint() })
            }
        }
        pressFx(card)
        card.setOnClickListener { basicDetails(b) }
        if (b.libId.isNotEmpty()) card.setOnLongClickListener { try { NativeLibs.spike(act) } catch (_: Throwable) {}; true }   // (v2006) ضغطة مطوّلة = spike الاختبار زي الأول
        painters.add { paint() }
        paint()
        return card
    }

    private fun basicDetails(b: Basic) {
        try {
            val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10)) }
            col.addView(ui.text(b.note + (if (b.mb > 0) " · ~" + b.mb + "MB" else ""), 12.5f, th.text), lp(-1, -2, 2))
            val d = GAlert(act).setTitle(b.emoji + " " + b.name).setView(col).show()
            if (b.ready()) {
                val v = pill("🔁 إعادة تحميل", 0) {}
                col.addView(v, lp(-2, -2, 8))
                v.setOnClickListener {
                    d.dismiss()
                    GAlert(act).setTitle("🔁 إعادة تحميل")
                        .setMessage("«" + b.name + "» هيتمسح من الجهاز ويتنزّل من الأول من النت.")
                        .setNegativeButton("إلغاء", null)
                        .setPositiveButton("أعد التحميل") { _, _ -> FrQueue.redo(act.applicationContext, b.key) }
                        .show()
                }
            }
        } catch (t: Throwable) { LogStore.err("ModelCenter:basicDetails", t) }
    }

    private fun basicsBody(col: LinearLayout) {
        val list = basicList()
        col.addView(groupCard("b:first", "📥 تحميلات أول تشغيل", {
            val n = list.count { try { it.ready() } catch (_: Throwable) { false } }
            if (list.any { FrQueue.percentOf(it.key) >= 0 }) "بينزّل الآن" to th.text
            else if (n == list.size) "جاهز $n من ${list.size}" to th.success
            else "منزّل $n من ${list.size}" to th.muted
        }) { body ->
            list.forEachIndexed { i, b ->
                if (i > 0) body.addView(divider(), LinearLayout.LayoutParams(-1, ui.dp(1)).apply { marginStart = ui.dp(10); marginEnd = ui.dp(10) })
                body.addView(basicRow(b), lp(-1, -2))
            }
            val acts = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            acts.addView(goldBtn("⬇ تنزيل الناقص") {
                for (b in list) { val ok = try { b.ready() } catch (_: Throwable) { false }; if (!ok && FrQueue.percentOf(b.key) < 0) FrQueue.retry(act.applicationContext, b.key) }
                for (p in painters) try { p() } catch (_: Throwable) {}
            }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(6) })
            acts.addView(pill("🔁 إعادة تحميل الكل", 0) {
                GAlert(act).setTitle("🔁 إعادة تحميل الكل")
                    .setMessage("كل ملفات ومكتبات أول تشغيل هتتمسح وتتنزّل من الأول بالتتابع. متأكد؟")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("أعد التحميل") { _, _ -> for (b in list) FrQueue.redo(act.applicationContext, b.key) }
                    .show()
            })
            body.addView(acts, lp(-1, -2, 8))
        }, lp(-1, -2, 10))
    }

    private fun buildPage() {
        painters.clear()
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(8)) }
        // (v2081) رأس الصفحة بشكل التصميم: «Joyboy ▶» + «مركز التحميلات» + باتش التحديثات، والماسكوت على الجنب
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(2)) }
        val headCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        headCol.addView(ui.text("Joyboy ▶", 26f, th.text, true))
        headCol.addView(ui.text("مركز التحميلات", 15f, mcBlue, true), lp(-2, -2, 1))
        val updBadge = chip("⬆ ٠ تحديث", 0xFFE5484D.toInt(), 0xFFFFFFFF.toInt())
        headCol.addView(updBadge, lp(-2, -2, 6))
        head.addView(headCol, LinearLayout.LayoutParams(0, -2, 1f))
        val mascotV = ImageView(act).apply {
            setImageResource(R.drawable.mc_mascot); scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO   // زينة — مش محتوى
        }
        head.addView(mascotV, LinearLayout.LayoutParams(ui.dp(84), ui.dp(84)))
        mascotAnim?.cancel()
        mascotAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2400; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            interpolator = easeStd
            addUpdateListener { val f = it.animatedValue as Float; mascotV.translationY = -ui.dp(3) * f }
            start()
        }
        col.addView(head, lp(-1, -2, 2))
        fun paintHead() {
            val n = try { ModelDl.all().count { ModelDl.state(it.id).updAvail } } catch (_: Throwable) { 0 }
            (updBadge as android.widget.TextView).text = "⬆ " + n + " تحديث"   // (v1601) chip بيرجع View — cast للنص
            val show = n > 0
            if (show && updBadge.visibility != View.VISIBLE) { updBadge.visibility = View.VISIBLE; popIn(updBadge) }
            else if (!show) updBadge.visibility = View.GONE
        }
        painters.add { paintHead() }
        paintHead()
        col.addView(storageCard(), lp(-1, -2, 8))
        col.addView(checkButton(), lp(-1, ui.dp(50), 8))
        // (v1681) شريط «يحتاج انتباه»: تحديث متاح أو خطأ — مرة واحدة فوق التابين، من غير تكرار جوه التاب
        val attnList = ModelDl.all().filter { needsAttn(it) }
        val attn = attnList.map { it.id }.toSet()
        attnKey = attn.sorted().joinToString("|")
        if (attnList.isNotEmpty()) {
            col.addView(titleRow("⚠ يحتاج انتباه") { t -> t.text = attnList.size.toString() }, lp(-1, -2, 12))
            for (e in attnList) col.addView(modelCard(e, e.tint.let { if (it != 0) it else mcBlue }), lp(-1, -2, 8))
        }
        painters.add { val k = ModelDl.all().filter { needsAttn(it) }.map { it.id }.sorted().joinToString("|"); if (k != attnKey) { attnKey = k; main.post { try { buildPage() } catch (_: Throwable) {} } } }
        col.addView(tabsBar(), lp(-1, -2, 12))
        if (tab == 0) enginesBody(col, attn) else if (tab == 1) toolsBody(col, attn) else basicsBody(col)
        if (ModelDl.all().isEmpty()) {
            col.addView(ImageView(act).apply { setImageResource(R.drawable.mc_empty); scaleType = ImageView.ScaleType.FIT_CENTER },
                LinearLayout.LayoutParams(ui.dp(180), ui.dp(180)).apply { topMargin = ui.dp(14); gravity = Gravity.CENTER_HORIZONTAL })
            col.addView(ui.text("مفيش موديلات متاحة على الجهاز ده.", 13f, th.text).apply { gravity = Gravity.CENTER }, lp(-1, -2, 10))
        }
        val hint = ui.text("دوس الكارت = التفاصيل الكاملة وكل الأفعال · وبعد التنزيل اختار الموديل من إعدادات المحرك", 11f, th.muted)
        val okRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        okRow.addView(ui.text("✔ كل المحركات محدّثة وجاهزة", 12.5f, th.success, true))
        col.addView(hint, lp(-1, -2, 10)); col.addView(okRow, lp(-1, -2, 10))
        fun paintFoot() {
            val all = try { ModelDl.all() } catch (_: Throwable) { emptyList() }
            val ok = all.isNotEmpty() && all.all { eReady(it) && !ModelDl.state(it.id).updAvail && ModelDl.state(it.id).error.isEmpty() && !ModelDl.state(it.id).running }
            okRow.visibility = if (ok) View.VISIBLE else View.GONE; hint.visibility = if (ok) View.GONE else View.VISIBLE
        }
        painters.add { paintFoot() }; paintFoot()
        content.removeAllViews()
        val keepY = scroll?.scrollY ?: 0
        val sv = ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(col) }
        scroll = sv
        content.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        if (keepY > 0) sv.post { sv.scrollTo(0, keepY) }
    }

    // (v2083) تحديث تاب «أساسيات» كل ثانية (طابور FrQueue مالوش listener)
    private val ticker = object : Runnable {
        override fun run() {
            if (dlg?.isShowing != true) return
            if (tab == 2) for (p in painters) try { p() } catch (_: Throwable) {}
            main.postDelayed(this, 1000L)
        }
    }

    fun show() {
        scroll = null
        content = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; layoutParams = LinearLayout.LayoutParams(-1, -1) }
        buildPage()
        try { ModelDl.checkUpdates(force = false, null) } catch (_: Throwable) {}   // فحص تلقائي هادي في الخلفية (كل ٦ ساعات)
        val d = ui.sheet(act, "⬇ مركز التحميلات", listOf<View>(content), fixedH = true, classic = true)
        dlg = d
        ModelDl.addListener(listener); NativeLibs.addListener(listener)
        d.setOnDismissListener { ModelDl.removeListener(listener); NativeLibs.removeListener(listener); painters.clear(); mascotAnim?.cancel(); mascotAnim = null; spinAnim?.cancel(); spinAnim = null; main.removeCallbacks(ticker) }
        d.show()
        main.postDelayed(ticker, 1000L)
        // (v1601) أول فتح: تلاشي القائمة كلها مرة واحدة — بعد ظهور الشيت واتصال الڤيو فقط (وإلا ممكن يفضل شفاف)
        content.post {
            if (content.isAttachedToWindow) {
                content.alpha = 0f
                content.animate().alpha(1f).setDuration(160).setInterpolator(easeEnter).start()
            }
        }
    }
}
