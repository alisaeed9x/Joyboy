package com.tttt.subtitler

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.widget.ImageView
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import java.io.File

/** (v2299 — تصميم اعتمده علي) «استهلاك الداتا»: نافذة من تحت، حلقة مقسّمة، كروت معدنية. نفس بيانات NetLedger. */
class NetStatsUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private var days = 1
    private val dialogs = ArrayList<Dialog>()

    private val cVideo get() = th.primary
    private val cMusic get() = JbUi.shade(th, 40f)
    private val cFile get() = JbUi.shade(th, 200f)
    private val cPage get() = JbUi.shade(th, 265f)
    private val txt get() = th.text
    private val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }

    private fun f(b: Long) = NetUse.fmt(b)
    private fun rangeName() = when (days) { 1 -> "النهارده"; 7 -> "آخر 7 أيام"; else -> "الكل (45 يوم)" }
    private fun lp(w: Int, h: Int, top: Int = 0) = LinearLayout.LayoutParams(w, h).apply { topMargin = ui.dp(top) }
    private fun add(v: View, top: Int = 10) { col.addView(v, lp(-1, -2, top)) }

    private fun surf(rDp: Int, on: Boolean = false) = JbUi.surface(th, ui.dp(rDp).toFloat(), act.resources.displayMetrics.density, on)

    private fun hbox() = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; isBaselineAligned = false }
    private fun vbox() = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
    private fun card(): LinearLayout = vbox().apply { setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10)); background = surf(18) }
    private fun half(i: Int) = LinearLayout.LayoutParams(0, -1, 1f).apply { if (i > 0) marginStart = ui.dp(8) }

    private fun btn(t: String, fg: Int = txt, on: Boolean = false, go: () -> Unit): View = ui.text(t, 13f, fg, true).apply {
        gravity = Gravity.CENTER; minHeight = ui.dp(50); setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(10))
        background = surf(16, on); isClickable = true; isFocusable = true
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

    // ===================== الرسم =====================
    private fun render() {
        col.removeAllViews()
        col.setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18))

        val tot = NetLedger.totalOf(days)
        val cats = NetLedger.catRows(days)
        val vidT = cats[0].total(); val pageT = cats[2].total()
        val musT = rowsTotal(items("music"))
        val fileT = (cats[1].total() - musT).coerceAtLeast(0L)
        val sum = vidT + musT + fileT + pageT
        val denom = if (sum > 0L) sum.toFloat() else 1f

        val head = hbox()
        head.addView(ui.text("استهلاك الداتا", 20f, txt, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(ui.text("⚙", 20f, th.primary, true).apply {
            gravity = Gravity.CENTER; background = surf(22); isClickable = true; isFocusable = true
            contentDescription = "إعدادات استهلاك البيانات"
            Glass.pressable(this); setOnClickListener { showManage() }
        }, LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)))
        add(head, 0)

        val tabs = hbox()
        for ((i, t) in listOf(Pair("النهارده", 1), Pair("آخر 7 أيام", 7), Pair("الكل", 45)).withIndex()) {
            val on = days == t.second
            tabs.addView(btn(t.first, if (on) th.primary else txt, on) { days = t.second; render() }, half(i))
        }
        add(tabs, 10)

        val fx = JbUi.fx(act)
        val s = f(tot.total()); val cut = s.indexOf(' ')
        val big = if (cut > 0) s.substring(0, cut) else s
        val small = (if (cut > 0) s.substring(cut + 1) + " " else "") + rangeName()
        val ring = JbNetRing(act, th, fx, floatArrayOf(vidT / denom, musT / denom, fileT / denom, pageT / denom), intArrayOf(cVideo, cMusic, cFile, cPage), big, small)
        ring.contentDescription = s + " " + rangeName()
        col.addView(ring, lp(-1, ui.dp(ring.heightDp), 8))

        fun net(label: String, v: Long, color: Int): View = vbox().apply {
            background = surf(18); setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10))
            addView(ui.text(label, 12.5f, th.muted, true).apply { gravity = Gravity.CENTER }, lp(-1, -2))
            addView(ui.text(f(v), 20f, color, true).apply { gravity = Gravity.CENTER; maxLines = 1 }, lp(-1, -2, 2))
        }
        val two = hbox()
        two.addView(net("📶 واي فاي", tot.wifi(), txt), half(0))
        two.addView(net("📱 داتا الموبايل", tot.mobile(), if (tot.mobile() > 0L) th.danger else th.muted), half(1))
        add(two, 8)

        val r1 = hbox(); r1.addView(catCard("vid", vidT), half(0)); r1.addView(catCard("music", musT), half(1)); add(r1, 8)
        val r2 = hbox(); r2.addView(catCard("file", fileT), half(0)); r2.addView(catCard("page", pageT), half(1)); add(r2, 8)

        add(sectionTitle("أكتر الملفات استهلاكًا"), 14)
        add(topFiles(), 6)

        add(sectionTitle("إدارة"), 14)
        val wo = NetGate.enabled(act)
        add(btn(if (wo) "🔒 واي فاي بس: شغّال · دوس للسماح بداتا الموبايل" else "🔓 واي فاي بس: واقف · دوس لمنع داتا الموبايل", th.primary, true) { NetGate.set(act, !wo); render() }, 6)

        val cb = try { NetCache.sizeBytes(act) } catch (_: Throwable) { 0L }
        val acts = hbox()
        val list = listOf<View>(
            btn("📋 نسخ التقرير") { copyReport() },
            btn("📡 لوج النت") { try { NetLog.show(act, ui, th) } catch (_: Throwable) {} },
            btn("🧹 كاش " + f(cb)) {
                GAlert(act).setMessage("تمسح كاش الفيديوهات؟ الأجزاء المتحمّلة هتتحمّل تاني من النت لما تفتحها. اقفل أي فيديو شغّال الأول.")
                    .setPositiveButton("مسح") { _, _ -> try { NetCache.clear(act) } catch (_: Throwable) {}; render() }.setNegativeButton("لا", null).show()
            },
            btn("🗑 تصفير السجل", th.danger) {
                GAlert(act).setMessage("تصفّر كل سجل الاستهلاك؟").setPositiveButton("تصفير") { _, _ -> NetLedger.clear(); render() }.setNegativeButton("لا", null).show()
            })
        for ((i, b) in list.withIndex()) acts.addView(b, half(i))
        add(acts, 8)
    }

    private fun sectionTitle(t: String): View = ui.text(t, 13f, th.muted, true).apply { setPadding(ui.dp(4), 0, ui.dp(4), 0) }

    private fun catCard(kind: String, total: Long): View {
        val c = hbox().apply { setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); minimumHeight = ui.dp(50); background = surf(16) }
        c.addView(ui.text("● " + kindName(kind), 13f, kindColor(kind), true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(ui.text(f(total), 11.5f, th.muted).apply { maxLines = 1 })
        c.isClickable = true; c.isFocusable = true; Glass.pressable(c)
        c.setOnClickListener { showList(kind) }
        return c
    }

    /** أكتر الملفات استهلاكًا (فيديو/موسيقى/ملف) — أعلى 5 بحجمها الحقيقي */
    private fun topFiles(): View {
        val all = ArrayList<Pair<String, NetLedger.Row>>()
        for (k in listOf("vid", "music", "file")) for (r in items(k)) all.add(Pair(k, r))
        val top = all.sortedByDescending { it.second.total() }.take(5)
        val c = card()
        if (top.isEmpty()) {
            c.addView(ui.text("مفيش استهلاك مسجّل في المدى ده لسه.", 13f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(14), 0, ui.dp(14)) }, lp(-1, -2))
        }
        for ((i, p) in top.withIndex()) {
            val kind = p.first; val r = p.second
            val row = hbox().apply {
                setPadding(0, ui.dp(8), 0, ui.dp(8)); isClickable = true; isFocusable = true; Glass.pressable(this)
                setOnClickListener { openItem(kind, r) }
            }
            val mid = vbox()
            mid.addView(ui.text(cleanName(r.name), 13f, txt, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            mid.addView(ui.text(kindLabel(kind) + (if (r.mobile() > 0L) "  ·  📱 " + f(r.mobile()) else ""), 11f, if (r.mobile() > 0L) th.danger else th.muted).apply { maxLines = 1 })
            row.addView(mid, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = ui.dp(8) })
            row.addView(ui.text(f(r.total()), 13f, th.muted, true))
            c.addView(row, lp(-1, -2))
            if (i < top.size - 1) c.addView(View(act).apply { setBackgroundColor(th.border) }, lp(-1, 1))
        }
        return c
    }

    /** ⚙: إدارة استهلاك البيانات (واي فاي بس) + لوج النت */
    private fun showManage() {
        val box = vbox().apply { setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18)) }
        box.addView(ui.text("إدارة استهلاك البيانات", 18f, txt, true), lp(-1, -2))
        val wo = NetGate.enabled(act)
        box.addView(ui.text(if (wo) "واي فاي بس: شغّال — داتا الموبايل ممنوعة على البرنامج." else "واي فاي بس: واقف — البرنامج مسموح له بداتا الموبايل.", 12f, th.muted), lp(-1, -2))
        var dlg: Dialog? = null
        box.addView(btn(if (wo) "🔒 السماح بداتا الموبايل" else "🔓 منع داتا الموبايل", th.primary, true) {
            NetGate.set(act, !wo); try { dlg?.dismiss() } catch (_: Throwable) {}; render()
        }, lp(-1, -2, 10))
        box.addView(btn("📡 لوج النت") { try { NetLog.show(act, ui, th) } catch (_: Throwable) {} }, lp(-1, -2, 8))
        dlg = open(box)
    }

    private fun open(content: View): Dialog {
        val d = JbSheet.show(act, content)
        dialogs.add(d); d.setOnDismissListener { dialogs.remove(d) }
        TvFocus.attachDialog(act, d, th.primary)
        return d
    }

    private fun cleanName(n: String): String = n.removePrefix("جلسة ").trim()

    /** قايمة أكبر 20 عنصر في القسم — كل واحد بيتفتح بالدوس */
    private fun showList(kind: String) {
        val color = kindColor(kind)
        val box = vbox().apply { setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18)) }
        val list = items(kind)
        box.addView(ui.text(kindName(kind) + " — " + rangeName() + "  (" + f(rowsTotal(list)) + ")", 13f, th.primary, true))
        if (list.isEmpty()) box.addView(ui.text("مفيش استهلاك مسجّل في المدى ده لسه.", 12f, th.muted).apply { setPadding(0, ui.dp(8), 0, 0) })
        for (r in list.take(20)) {
            val rowV = vbox().apply {
                setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); background = surf(14); isFocusable = true
            }
            rowV.addView(ui.text(cleanName(r.name), 13f, txt, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
            rowV.addView(ui.text(f(r.total()) + "   ·   📶 " + f(r.wifi()) + "   📱 " + f(r.mobile()) + (if (r.last > 0L) "   ·   🕒 " + NetLedger.dateTimeOf(r.last) else ""), 11f, if (r.mobile() > 0L) th.danger else color).apply { setPadding(0, ui.dp(2), 0, 0) })
            if (r.ref.isNotEmpty()) rowV.addView(ui.text("دوس للفتح ›", 10f, th.primary))
            rowV.setOnClickListener { openItem(kind, r) }
            box.addView(rowV, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        }
        open(box)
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
    @Suppress("UNUSED_PARAMETER")
    fun show(anchor: View? = null) {
        if (!Design.isNeo()) return NetStatsUiClassic(act, ui, th).show(anchor)
        NetLedger.flushNow()
        render()
        open(col)
    }
}
