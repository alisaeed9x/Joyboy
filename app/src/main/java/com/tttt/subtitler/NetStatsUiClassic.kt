package com.tttt.subtitler

// شكل «القديم» (قبل v2299) — ممنوع يتعدّل. أي تعديل في NetStatsUi.kt (نيو).

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import java.io.File

/** (v2085) شريط تقدّم أفقي مسطّح: خلفية مصمتة + مقاطع مصمتة (كل مقطع = نسبة من العرض). مفيش دواير ولا توهّج. */
private class NetBarClassic(ctx: Context) : View(ctx) {
    var fracs: FloatArray = FloatArray(0)
    var colors: IntArray = IntArray(0)
    var track: Int = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val clip = Path()
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = h / 2f
        clip.reset(); clip.addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW)
        c.save(); c.clipPath(clip)
        p.color = track; c.drawRect(0f, 0f, w, h, p)
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        var x = 0f
        for (i in fracs.indices) {
            if (fracs[i] <= 0f) continue
            val sw = maxOf(fracs[i] * w, 3f)
            val l = if (rtl) w - x - sw else x
            p.color = colors[i]; c.drawRect(l, 0f, l + sw, h, p)
            x += sw
        }
        c.restore()
    }
}

/**
 * (v2085) «مركز التنزيلات» — صفحة استهلاك الداتا بتصميم Joyboy الجديد (UI بس، نفس البيانات الحقيقية من NetLedger):
 *  • رأس: ماتسكوت + عنوان + ⚙ (إدارة الاستهلاك + لوج النت).
 *  • بطاقة الإجمالي: رقم كبير + شريط أفقي مقسّم (فيديو/موسيقى/ملفات/صفحات) + واي فاي/داتا بشريطين.
 *  • 3 بطاقات: فيديوهات · موسيقى · ملفات أخرى (+ سطر للصفحات عشان ما نخسرش قسم الصفحات القديم).
 *  • أكتر الملفات استهلاكًا + إجراءات الإدارة. كله أسطح مصمتة (من غير زجاج).
 */
class NetStatsUiClassic(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private var days = 1
    private val dialogs = ArrayList<Dialog>()
    private var mascotAnim: ValueAnimator? = null

    private val night get() = !th.isLight
    private val cVideo = 0xFF4C7DF0.toInt()
    private val cMusic = 0xFF34D399.toInt()
    private val cFile = 0xFFA78BFA.toInt()
    private val cPage = 0xFFF59E0B.toInt()
    private val gold get() = th.primary
    private val txt get() = th.text
    private val cardFill get() = th.card
    private val cardStroke get() = th.border
    private val trackC get() = th.border
    private val onGold get() = if (night) th.bg else 0xFFFFFFFF.toInt()
    private val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }

    private fun f(b: Long) = NetUse.fmt(b)
    private fun rangeName() = when (days) { 1 -> "النهارده"; 7 -> "آخر 7 أيام"; else -> "الكل (45 يوم)" }
    private fun vu(b: Long): Pair<String, String> { val s = f(b); val i = s.indexOf(' '); return if (i > 0) Pair(s.substring(0, i), s.substring(i + 1)) else Pair(s, "") }

    private fun solid(fill: Int, stroke: Int, rDp: Int): GradientDrawable =
        GradientDrawable().apply { setColor(fill); cornerRadius = ui.dp(rDp).toFloat(); setStroke(ui.dp(1), stroke) }

    private fun lp(w: Int, h: Int, top: Int = 0) = LinearLayout.LayoutParams(w, h).apply { topMargin = ui.dp(top) }
    private fun add(v: View, top: Int = 10) { col.addView(v, lp(-1, -2, top)) }

    private fun card(): LinearLayout = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
        setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12)); background = solid(cardFill, cardStroke, 16)
    }

    private fun bar(fr: FloatArray, cl: IntArray, hDp: Int): View = NetBarClassic(act).apply {
        fracs = fr; colors = cl; track = trackC; layoutDirection = com.tttt.subtitler.I18n.pageDir
        layoutParams = LinearLayout.LayoutParams(-1, ui.dp(hDp))
    }

    /** زرار مصمت واضح (من غير زجاج) */
    private fun flatBtn(t: String, fill: Int, fg: Int, stroke: Int, go: () -> Unit): View = ui.text(t, 13f, fg, true).apply {
        gravity = Gravity.CENTER; minHeight = ui.dp(48); setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10))
        background = solid(fill, stroke, 12); isClickable = true
        Glass.pressable(this); setOnClickListener { go() }
    }

    private fun title(kind: String): String = when (kind) {
        "day" -> "📅 كل يوم"; "vid" -> "🎞 كل فيديو"; "file" -> "📄 كل ملف"; "page" -> "🖥 كل صفحة"; else -> "⏱ كل جلسة"
    }

    // ===================== تصنيف الصفوف =====================
    private fun isAudio(r: NetLedger.Row): Boolean {
        val isPath = r.ref.startsWith("/")
        val ext = (if (isPath) File(r.ref).extension else r.name.substringAfterLast('.', "")).lowercase()
        return r.mime.startsWith("audio/") || ext in FmUtil.AUDIO
    }

    /** kind: vid | music | file (ملفات أخرى غير الصوت) | page */
    private fun items(kind: String): List<NetLedger.Row> {
        val src = when (kind) { "vid" -> NetLedger.rows("vid", days); "page" -> NetLedger.rows("page", days); else -> NetLedger.rows("file", days) }
        val fl = src.filter { it.total() > 0L }
        val mid = when (kind) { "music" -> fl.filter { isAudio(it) }; "file" -> fl.filter { !isAudio(it) }; else -> fl }
        return mid.sortedByDescending { it.total() }
    }

    private fun rowsTotal(l: List<NetLedger.Row>) = l.fold(0L) { a, r -> a + r.total() }

    private fun kindColor(kind: String) = when (kind) { "vid" -> cVideo; "music" -> cMusic; "file" -> cFile; else -> cPage }
    private fun kindIcon(kind: String) = when (kind) { "vid" -> "🎞"; "music" -> "🎵"; "file" -> "📄"; else -> "🖥" }
    private fun kindName(kind: String) = when (kind) { "vid" -> "الفيديوهات"; "music" -> "الموسيقى"; "file" -> "الملفات الأخرى"; else -> "صفحات الويب" }
    private fun kindLabel(kind: String) = when (kind) { "vid" -> "فيديو"; "music" -> "موسيقى"; "file" -> "ملف"; else -> "صفحة" }

    private fun iconTile(kind: String, sizeDp: Int, sp: Float): View {
        val c = kindColor(kind)
        val tile = LinearLayout(act).apply {
            gravity = Gravity.CENTER
            background = solid(th.surface, c, 12)
            addView(ui.text(kindIcon(kind), sp, c, true))
        }
        tile.layoutParams = LinearLayout.LayoutParams(ui.dp(sizeDp), ui.dp(sizeDp))
        return tile
    }

    // ===================== الرسم =====================
    private fun render() {
        col.removeAllViews()
        col.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(12))
        col.background = null

        val tot = NetLedger.totalOf(days)
        val cats = NetLedger.catRows(days)
        val vidT = cats[0].total(); val pageT = cats[2].total()
        val musT = rowsTotal(items("music"))
        val fileT = (cats[1].total() - musT).coerceAtLeast(0L)
        val sum = vidT + musT + fileT + pageT
        val denom = if (sum > 0L) sum.toFloat() else 1f

        header()
        add(rangeTabs(), 10)
        add(overview(tot, vidT, musT, fileT, pageT, denom), 10)

        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setBaselineAligned(false) }
        val specs = listOf(Pair("vid", vidT), Pair("music", musT), Pair("file", fileT))
        for ((i, sp) in specs.withIndex()) {
            row.addView(catCard(sp.first, sp.second, denom), LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = ui.dp(8) })
        }
        add(row, 10)
        add(pagesRow(pageT, denom), 8)

        add(topFiles(), 12)

        val wo = NetGate.enabled(act)
        val mgmt = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        mgmt.addView(flatBtn(if (wo) "🔒 إدارة الاستهلاك: واي فاي بس شغّال — دوس للسماح بداتا الموبايل" else "🔓 إدارة الاستهلاك: واي فاي بس واقف — دوس لمنع داتا الموبايل", gold, onGold, gold) {
            NetGate.set(act, !wo); render()
        }, lp(-1, -2))
        val two = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        two.addView(flatBtn("📋 نسخ التقرير الكامل", cardFill, txt, cardStroke) { copyReport() }, LinearLayout.LayoutParams(0, -2, 1f))
        two.addView(flatBtn("🗑 تصفير السجل", cardFill, th.danger, th.danger) {
            GAlert(act).setMessage("تصفّر كل سجل الاستهلاك؟").setPositiveButton("تصفير") { _, _ -> NetLedger.clear(); render() }.setNegativeButton("لا", null).show()
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(8) })
        mgmt.addView(two, lp(-1, -2, 8))
        val cb = try { NetCache.sizeBytes(act) } catch (_: Throwable) { 0L }
        mgmt.addView(flatBtn("🧹 كاش الفيديو (أجزاء متحمّلة تتفتح من غير نت): " + f(cb) + " — دوس للمسح", cardFill, th.danger, th.danger) {
            GAlert(act).setMessage("تمسح كاش الفيديوهات؟ الأجزاء المتحمّلة هتتحمّل تاني من النت لما تفتحها. اقفل أي فيديو شغّال الأول.")
                .setPositiveButton("مسح") { _, _ -> try { NetCache.clear(act) } catch (_: Throwable) {}; render() }.setNegativeButton("لا", null).show()
        }, lp(-1, -2, 8))
        add(sectionTitle("⚙ إدارة"), 14)
        add(mgmt, 6)
    }

    private fun sectionTitle(t: String): View = ui.text(t, 15f, txt, true).apply { setPadding(ui.dp(2), 0, ui.dp(2), 0) }

    private fun header() {
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val mascotV = ImageView(act).apply {
            setImageResource(R.drawable.mc_mascot); scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        head.addView(mascotV, LinearLayout.LayoutParams(ui.dp(84), ui.dp(84)))
        mascotAnim?.cancel()
        mascotAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2400; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { val v = it.animatedValue as Float; mascotV.translationY = -ui.dp(3) * v }
            // (v2393) ثابتة: من غير حركة مستمرة
        }
        val tc = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        tc.addView(ui.text("مركز التنزيلات", 24f, gold, true))
        tc.addView(ui.text("استهلاك الداتا · " + rangeName(), 12f, th.muted).apply { setPadding(0, ui.dp(2), 0, 0) })
        head.addView(tc, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(10); marginEnd = ui.dp(10) })
        val gear = ui.text("⚙", 20f, txt, true).apply {
            gravity = Gravity.CENTER; background = solid(cardFill, cardStroke, 22); isClickable = true
            contentDescription = "إعدادات استهلاك البيانات"
            Glass.pressable(this); setOnClickListener { showManage() }
        }
        head.addView(gear, LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)))
        add(head, 0)
    }

    /** تنقّل مسطّح: المدى الزمني */
    private fun rangeTabs(): View {
        val r = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; background = solid(cardFill, cardStroke, 12); setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)) }
        fun tab(t: String, d: Int) {
            val on = days == d
            r.addView(ui.text(t, 13f, if (on) (onGold) else txt, on).apply {
                gravity = Gravity.CENTER; minHeight = ui.dp(40)
                background = if (on) solid(gold, gold, 10) else null
                isClickable = true; setOnClickListener { days = d; render() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        tab("النهارده", 1); tab("آخر 7 أيام", 7); tab("الكل", 45)
        return r
    }

    private fun overview(tot: NetLedger.Row, vidT: Long, musT: Long, fileT: Long, pageT: Long, denom: Float): View {
        val c = card()
        val (bv, bu) = vu(tot.total())
        val top = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        top.addView(ui.text("إجمالي الاستهلاك", 13f, th.muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(ui.text(bv, 30f, gold, true))
        top.addView(ui.text(" " + bu, 14f, txt, true).apply { setPadding(ui.dp(4), ui.dp(8), 0, 0) })
        c.addView(top, lp(-1, -2))
        c.addView(bar(floatArrayOf(vidT / denom, musT / denom, fileT / denom, pageT / denom), intArrayOf(cVideo, cMusic, cFile, cPage), 12), lp(-1, ui.dp(12), 10))
        val leg = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fun legend(kind: String, v: Long) {
            val l = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            l.addView(ui.text("● " + kindLabel(kind), 11f, kindColor(kind), true).apply { maxLines = 1 })
            l.addView(ui.text(f(v), 11f, txt).apply { maxLines = 1 })
            leg.addView(l, LinearLayout.LayoutParams(0, -2, 1f))
        }
        legend("vid", vidT); legend("music", musT); legend("file", fileT); legend("page", pageT)
        c.addView(leg, lp(-1, -2, 8))
        // واي فاي / داتا الموبايل — شريط لكل واحد (نسبة من إجمالي المدى)
        val tt = if (tot.total() > 0L) tot.total().toFloat() else 1f
        fun net(label: String, v: Long, color: Int) {
            val r = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            r.addView(ui.text(label, 12f, txt, true), LinearLayout.LayoutParams(ui.dp(112), -2))
            r.addView(bar(floatArrayOf(v / tt), intArrayOf(color), 8), LinearLayout.LayoutParams(0, ui.dp(8), 1f).apply { marginStart = ui.dp(8); marginEnd = ui.dp(8) })
            r.addView(ui.text(f(v), 12f, if (color == th.danger) th.danger else txt, true).apply { maxLines = 1 })
            c.addView(r, lp(-1, -2, 8))
        }
        net("📶 واي فاي", tot.wifi(), cVideo)
        net("📱 داتا الموبايل", tot.mobile(), if (tot.mobile() > 0L) th.danger else th.muted)
        return c
    }

    private fun catCard(kind: String, total: Long, denom: Float): View {
        val color = kindColor(kind)
        val share = total / denom
        val c = card().apply { setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10)); gravity = Gravity.CENTER_HORIZONTAL }
        c.addView(iconTile(kind, 40, 20f), LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)))
        c.addView(ui.text(kindName(kind), 12f, txt, true).apply { gravity = Gravity.CENTER; maxLines = 1; setPadding(0, ui.dp(6), 0, 0) }, lp(-1, -2))
        c.addView(ui.text(f(total), 14f, color, true).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(-1, -2, 2))
        val pct = if (total > 0L) (share * 100f).toInt().coerceIn(0, 100).toString() + "%" else "—"
        c.addView(ui.text(pct, 11f, th.muted).apply { gravity = Gravity.CENTER }, lp(-1, -2))
        c.addView(bar(floatArrayOf(share), intArrayOf(color), 6), lp(-1, ui.dp(6), 6))
        c.isClickable = true; Glass.pressable(c)
        c.setOnClickListener { showList(kind) }
        return c
    }

    /** الصفحات: قسم تالت قديم (الداتا بتاعة التصفح) — اتسابت كسطر صغير عشان ما نخسرش بيانات ولا فتح القايمة */
    private fun pagesRow(pageT: Long, denom: Float): View {
        val share = pageT / denom
        val c = card().apply { setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)) }
        val r = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        r.addView(iconTile("page", 32, 16f), LinearLayout.LayoutParams(ui.dp(32), ui.dp(32)))
        r.addView(ui.text(kindName("page"), 13f, txt, true), LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(10) })
        r.addView(bar(floatArrayOf(share), intArrayOf(cPage), 6), LinearLayout.LayoutParams(0, ui.dp(6), 1f).apply { marginStart = ui.dp(10); marginEnd = ui.dp(10) })
        r.addView(ui.text(f(pageT), 12f, cPage, true).apply { maxLines = 1 })
        r.addView(ui.text("›", 18f, th.muted, true).apply { setPadding(ui.dp(8), 0, 0, 0) })
        c.addView(r, lp(-1, -2))
        c.isClickable = true; Glass.pressable(c)
        c.setOnClickListener { showList("page") }
        return c
    }

    /** أكتر الملفات استهلاكًا (فيديو/موسيقى/ملف) — أعلى 5 بحجمها الحقيقي */
    private fun topFiles(): View {
        val wrap = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        wrap.addView(sectionTitle("🔥 أكتر الملفات استهلاكًا"), lp(-1, -2))
        val all = ArrayList<Pair<String, NetLedger.Row>>()
        for (k in listOf("vid", "music", "file")) for (r in items(k)) all.add(Pair(k, r))
        val top = all.sortedByDescending { it.second.total() }.take(5)
        val c = card().apply { setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4)) }
        if (top.isEmpty()) {
            c.addView(ui.text("مفيش استهلاك مسجّل في المدى ده لسه.", 12f, th.muted).apply { setPadding(0, ui.dp(10), 0, ui.dp(10)) })
        }
        for ((i, p) in top.withIndex()) {
            val kind = p.first; val r = p.second
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(0, ui.dp(8), 0, ui.dp(8)); isClickable = true; Glass.pressable(this)
                setOnClickListener { openItem(kind, r) }
            }
            row.addView(iconTile(kind, 44, 20f), LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)))
            val mid = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            mid.addView(ui.text(cleanName(r.name), 13f, txt, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            mid.addView(ui.text(f(r.total()) + "  ·  " + kindLabel(kind) + (if (r.mobile() > 0L) "  ·  📱 " + f(r.mobile()) else ""), 11f, if (r.mobile() > 0L) th.danger else th.muted).apply { maxLines = 1; setPadding(0, ui.dp(2), 0, 0) })
            row.addView(mid, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(10); marginEnd = ui.dp(8) })
            row.addView(ui.text("›", 20f, th.muted, true))
            c.addView(row, lp(-1, -2))
            if (i < top.size - 1) c.addView(View(act).apply { setBackgroundColor(cardStroke) }, lp(-1, 1))
        }
        wrap.addView(c, lp(-1, -2, 6))
        return wrap
    }

    /** ⚙: إدارة استهلاك البيانات (واي فاي بس) + لوج النت */
    private fun showManage() {
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val wo = NetGate.enabled(act)
        box.addView(ui.text(if (wo) "واي فاي بس: شغّال — داتا الموبايل ممنوعة على البرنامج." else "واي فاي بس: واقف — البرنامج مسموح له بداتا الموبايل.", 12f, th.muted), lp(-1, -2))
        var dlg: Dialog? = null
        box.addView(flatBtn(if (wo) "🔒 السماح بداتا الموبايل" else "🔓 منع داتا الموبايل", gold, onGold, gold) {
            NetGate.set(act, !wo); try { dlg?.dismiss() } catch (_: Throwable) {}; render()
        }, lp(-1, -2, 10))
        box.addView(flatBtn("📡 لوج النت", cardFill, txt, cardStroke) { try { NetLog.show(act, ui, th) } catch (_: Throwable) {} }, lp(-1, -2, 8))
        val d = ui.sheet(act, "⚙ إدارة استهلاك البيانات", listOf<View>(box))
        dlg = d; dialogs.add(d); d.setOnDismissListener { dialogs.remove(d) }; d.show()
    }

    private fun cleanName(n: String): String = n.removePrefix("جلسة ").trim()

    /** قايمة أكبر 20 عنصر في القسم — كل واحد بيتفتح بالدوس */
    private fun showList(kind: String) {
        val color = kindColor(kind)
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val list = items(kind)
        box.addView(ui.text(kindName(kind) + " — " + rangeName() + "  (" + f(rowsTotal(list)) + ")", 13f, th.primary, true))
        if (list.isEmpty()) box.addView(ui.text("مفيش استهلاك مسجّل في المدى ده لسه.", 12f, th.muted).apply { setPadding(0, ui.dp(8), 0, 0) })
        for (r in list.take(20)) {
            val rowV = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)); background = solid(cardFill, cardStroke, 10)
            }
            rowV.addView(ui.text(cleanName(r.name), 13f, txt, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
            rowV.addView(ui.text(f(r.total()) + "   ·   📶 " + f(r.wifi()) + "   📱 " + f(r.mobile()) + (if (r.last > 0L) "   ·   🕒 " + NetLedger.dateTimeOf(r.last) else ""), 11f, if (r.mobile() > 0L) th.danger else color).apply { setPadding(0, ui.dp(2), 0, 0) })
            if (r.ref.isNotEmpty()) rowV.addView(ui.text("دوس للفتح ›", 10f, th.primary))
            rowV.setOnClickListener { openItem(kind, r) }
            box.addView(rowV, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        }
        val d = ui.sheet(act, kindName(kind), listOf<View>(box))
        dialogs.add(d); d.show()
    }

    private fun closeAll() { for (d in dialogs.toList()) try { d.dismiss() } catch (_: Throwable) {}; dialogs.clear() }

    // ===================== فتح العنصر (زي ما كان) =====================
    private fun openItem(kind: String, r: NetLedger.Row) {
        if (r.name.startsWith(NetLedger.HIDDEN_PREFIX)) { Notice.show(act, "ده اتحذف من السجل", 2200L); return }
        if (r.ref.isBlank()) { Notice.show(act, "مفيش مرجع محفوظ للعنصر ده (استهلاك قديم قبل الإصدار ده)", 2800L); return }
        try {
            when (kind) {
                "vid" -> openVideo(r)
                "file", "music" -> openFile(r)
                else -> { closeAll(); act.openJoyboyBrowser(r.ref) }
            }
        } catch (e: Throwable) { Notice.show(act, "ما قدرتش أفتحه", 2400L) }
    }

    private fun localUri(ref: String): Uri = if (ref.startsWith("/")) Uri.fromFile(File(ref)) else Uri.parse(ref)

    private fun playLocal(u: Uri) {
        closeAll()
        act.startActivity(PlayerLauncher.intent(act).pipTask(act).apply {
            data = u; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra("landscape", true); putExtra("fresh", false); putExtra("nosub", false); putExtra("ask", false)
        })
    }

    private fun openVideo(r: NetLedger.Row) {
        if (r.ref.startsWith("http", true)) { closeAll(); Links.open(act, r.ref, Links.VIDEO, r.name, ""); return }
        if (r.ref.startsWith("/") && !File(r.ref).exists()) { Notice.show(act, "الفيديو ده اتمسح أو اتنقل", 2400L); return }
        playLocal(localUri(r.ref))
    }

    private fun openFile(r: NetLedger.Row) {
        val isPath = r.ref.startsWith("/")
        if (isPath && !File(r.ref).exists()) { Notice.show(act, "الملف ده اتمسح أو اتنقل", 2400L); return }
        val ext = (if (isPath) File(r.ref).extension else r.name.substringAfterLast('.', "")).lowercase()
        val mime = r.mime.ifBlank { FmUtil.mime(File(if (isPath) r.ref else r.name)) }
        val u = localUri(r.ref)
        when {
            mime.startsWith("video/") || ext in FmUtil.VIDEO -> playLocal(u)
            mime.startsWith("audio/") || ext in FmUtil.AUDIO -> { closeAll(); Links.playAudioHere(act, u.toString(), cleanName(r.name)) }
            else -> {   // صورة / PDF / أي ملف: بيتفتح في البرنامج المناسب
                val vuri = if (isPath) FmUtil.uriFor(act, File(r.ref)) else u
                closeAll()
                act.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(vuri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
        }
    }

    private fun copyReport() {
        val sb = StringBuilder("📶 تقرير استهلاك الداتا — " + rangeName() + "\n")
        val tot = NetLedger.totalOf(days)
        sb.append("الإجمالي: واي فاي ").append(f(tot.wifi())).append(" · داتا ").append(f(tot.mobile())).append("\n")
        val cats = NetLedger.catRows(days)
        sb.append("🎞 فيديوهات ").append(f(cats[0].total())).append(" · 📄 ملفات ").append(f(cats[1].total())).append(" · 🖥 صفحات ").append(f(cats[2].total())).append("\n\n")
        for (k in listOf("day", "vid", "file", "page", "ses")) {
            val rs = if (k == "day") NetLedger.perDay(days) else NetLedger.rows(k, days)
            if (rs.isEmpty()) continue
            sb.append(title(k)).append('\n')
            for (r in rs.take(40)) {
                sb.append("• ").append(r.name).append(" | واي فاي ").append(f(r.wifi())).append(" | داتا ").append(f(r.mobile()))
                if (r.last > 0L) sb.append(" | ").append(NetLedger.dateTimeOf(r.first)).append(" → ").append(NetLedger.dateTimeOf(r.last))
                sb.append('\n')
            }
            sb.append('\n')
        }
        try {
            val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("net", sb.toString()))
            Notice.show(act, "اتنسخ التقرير", 2000L)
        } catch (_: Throwable) {}
    }

    /** (v2286 — طلب علي) anchor = خلية «النت» في الشريط: الصفحة بتطلع من فوق الشريط وهو فاضل ظاهر */
    fun show(anchor: View? = null) {
        NetLedger.flushNow()
        render()
        val d = ui.sheet(act, "", listOf<View>(col), solid = true)   // (v924) معتمة: الإعدادات اللي وراها كانت بتبان وتلخبط — (v2085) العنوان جوه الرأس الجديد
        d.setCancelable(true); d.setCanceledOnTouchOutside(true)
        (d as? GDialog)?.onBack = { closeAll(); true }   // (v1253) رجوع = يقفل كل صفحات النت ويرجّعك للي وراها
        d.setOnDismissListener { dialogs.remove(d); mascotAnim?.cancel(); mascotAnim = null }
        dialogs.add(d)
        var above = 0
        if (anchor != null && anchor.isAttachedToWindow) try {
            val decor = act.window.decorView
            val dAt = IntArray(2); decor.getLocationOnScreen(dAt)
            val aAt = IntArray(2); anchor.getLocationOnScreen(aAt)
            @Suppress("DEPRECATION") val nav = decor.rootWindowInsets?.systemWindowInsetBottom ?: 0
            above = (dAt[1] + decor.height - aAt[1] - nav + ui.dp(8)).coerceAtLeast(0)
        } catch (e: Throwable) { LogStore.err("Net:anchor", e) }
        if (above > 0) d.window?.let { w -> val lp = w.attributes; lp.y = above; w.attributes = lp }
        d.show()
        if (above > 0) d.window?.let { w ->
            w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            w.setWindowAnimations(0)
            w.decorView.findViewById<View>(android.R.id.content)?.let { c ->
                c.animate().cancel(); c.alpha = 1f; c.scaleX = 1f; c.scaleY = 1f
                c.translationY = act.resources.displayMetrics.heightPixels * 0.8f
                c.animate().translationY(0f).setDuration(Skins.dur(320L)).setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
            }
        }
    }
}
