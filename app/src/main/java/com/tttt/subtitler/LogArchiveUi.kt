package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * (v1167) شاشة «🗂 سجل اللوجات»: كل تشغيلة (لوج + جمل مترجمة) ليها كارت — صورة الفيديو · الاسم · التاريخ · عدد الجمل.
 * ▶ «شغّل بالترجمة دي» بيفتح الفيديو بجمل اللوج ده بالذات (مش آخر SRT ولا آخر ترجمة محفوظة) ومن غير ما يكتب على ترجمة الفيديو الأصلية.
 */
class LogArchiveUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    private val main = Handler(Looper.getMainLooper())
    private val amber = 0xFFF59E0B.toInt()
    private val fmt = SimpleDateFormat("yyyy-MM-dd  HH:mm", Locale.US)
    private val listCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
    private val summary: TextView = ui.text("", 12f, th.muted)
    private var dlg: Dialog? = null
    private var all: List<LogArchive.Meta> = emptyList()
    private var query = ""

    private fun lp(w: Int, h: Int, top: Int = 0) = LinearLayout.LayoutParams(w, h).apply { topMargin = ui.dp(top) }

    /** (v1963) اللوج العام مقروء من هنا مباشرة */
    fun showGeneral() {
        val body = try { LogStore.generalText() } catch (_: Throwable) { "" }
        val tv = ui.text(body.ifBlank { "اللوج العام فاضي" }, 11.5f, Themes.current().text).apply { setTextIsSelectable(true) }
        val sv = ScrollView(act).apply { addView(tv) }
        ui.sheet(act, "📄 اللوج العام", listOf<View>(sv), fixedH = true).show()
        sv.post { sv.fullScroll(View.FOCUS_DOWN) }   // الأحدث تحت
    }

    /** (v1963) نسخ اللوج العام + هيدر النسخة/الجهاز */
    private fun copyGeneral() {
        try {
            val body = LogStore.header(act) + "\n\n" + LogStore.generalText()
            (act.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText("log", body))
            Notice.show(act, "📋 اتنسخ اللوج العام", 1800L)
        } catch (e: Throwable) { LogStore.err("LogArchiveUi:copyGeneral", e) }
    }

    /** (v2117) محتوى الشاشة من غير نافذة — TrHubUi بيحطه في تبويب جنب مكتبة الترجمات */
    fun content(): View {
        val content = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; layoutParams = lp(-1, -1) }
        content.addView(summary, lp(-1, -2))
        val search = ui.input("🔍 دوّر باسم الفيديو", "")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { query = s?.toString()?.trim() ?: ""; render() }
        })
        content.addView(search, lp(-1, -2, 6))
        // (v1963) بطلب علي: اللوج العام والنسخ من الشاشة دي نفسها (كانوا في شاشة لوجز المشغّل بس)
        val logRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        logRow.addView(ui.button("📄 اللوج العام") { showGeneral() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = ui.dp(4) })
        logRow.addView(ui.button("📋 نسخ اللوج العام") { copyGeneral() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(4) })
        if (Design.isNeo()) logRow.getChildAt(0)?.let { first -> (first.layoutParams as LinearLayout.LayoutParams).marginEnd = ui.dp(8) }
        content.addView(logRow, lp(-1, -2, if (Design.isNeo()) 8 else 4))
        if (!DeviceUi.isTv(act)) content.addView(ui.button("📺 نسخ لوج التلفزيون") { TvLogPull.copy(act) }, lp(-1, -2, 4))   // (v2375)
        if (!DeviceUi.isTv(act)) content.addView(ui.button("📤 مشاركة ملف لوج التلفزيون") { TvLogPull.share(act) }, lp(-1, -2, 4))
        content.addView(ui.button("🗑 مسح كل السجل") { clearAll() }, lp(-1, -2, 4))
        content.addView(ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(listCol) }, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = ui.dp(6) })
        return content
    }

    fun attach(d: Dialog) { dlg = d; reload() }

    fun show() {
        val c = content()
        val d = ui.sheet(act, "🗂 سجل اللوجات", listOf<View>(c), fixedH = true)
        attach(d); d.show()
    }

    private fun reload() {
        Thread {
            val l = try { LogArchive.list(act, ProtBlur.on()) } catch (e: Throwable) { LogStore.err("LogArchiveUi:list", e); emptyList() }
            act.runOnUiThread { all = l; render() }
        }.apply { isDaemon = true }.start()
    }

    private var renderGen = 0   // (v1528) جيل الرسم: دفعات قديمة بتقف عند أي render جديد

    private fun render() {
        val gen = ++renderGen   // (v1528)
        listCol.removeAllViews()
        val q = query
        val shown = if (q.length >= 1) all.filter { !isProt(it) && it.title.contains(q, true) } else all   // (v2121) المحمي مابيتلاقيش بالبحث
        summary.text = if (all.isEmpty()) "لسه مفيش لوجات — أول ما تفتح فيديو وتترجمه هتتسجّل هنا لوحدها."
        else "${all.size} لوج محفوظ" + (if (shown.size != all.size) " · ظاهر ${shown.size}" else "") + " — كل لوج نسخة مستقلة بترجماته"
        // (v1528) الكروت بتتبني على دفعات 10 — بناء كل اللوجات (لحد 300) مرة واحدة على خيط الواجهة كان بيهنّج فتح الشاشة وكل حرف بحث
        var next = 0
        var lastDay = ""
        val step = object : Runnable { override fun run() {
            val d = dlg
            if (gen != renderGen || d == null || !d.isShowing) return
            var n = 0
            while (next < shown.size && n < 10) {
                try {
                    if (Design.isNeo()) {
                        val day = JbUi.day(shown[next].ts)
                        if (day != lastDay) { lastDay = day; listCol.addView(ui.text(day, 13f, th.muted, true), lp(-1, -2, 14)) }
                    }
                    listCol.addView(card(shown[next]), lp(-1, -2, 8))
                } catch (_: Throwable) {}
                next++; n++
            }
            if (next < shown.size) main.postDelayed(this, 16L)
        } }
        main.post(step)
    }

    /** (v2121) محمي؟ مطموس + الفتح بالرقم السري */
    private fun isProt(m: LogArchive.Meta): Boolean = ProtBlur.masked(m.title, m.url, m.uri, m.vid)

    private fun card(m: LogArchive.Meta): View {
        val prot = isProt(m)
        fun g(f: () -> Unit) { if (prot) ProtBlur.gate(act, f) else f() }
        val c = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); background = ui.jbCard()
            if (Design.isNeo()) background = JbUi.surface(th, ui.dp(18).toFloat(), act.resources.displayMetrics.density)
        }
        val top = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
        val iv = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = ui.box(th.surface, th.border, 10); clipToOutline = true }
        top.addView(iv, LinearLayout.LayoutParams(ui.dp(112), ui.dp(64)))
        loadThumb(m, iv, prot)
        val info = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        info.addView(ui.text(if (prot) ProtBlur.LABEL else m.title.ifBlank { "فيديو" }, 14f, th.text, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        info.addView(ui.text("🕒 " + fmt.format(Date(m.ts)), 11.5f, th.muted), lp(-2, -2, 3))
        if (m.noTranslation) info.addView(ui.text("⚠ ما طلعش مع ترجمة", 12.5f, amber, true), lp(-2, -2, 3))
        else info.addView(ui.text("💬 ${m.translated} جملة مترجمة من ${m.subs}", 12f, th.primary, true), lp(-2, -2, 3))
        top.addView(info, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(10) })
        c.addView(top, lp(-1, -2))
        if (Design.isNeo()) {   // التشغيل بعرض الكارت كله، وتحته اللوج والحذف
            c.addView(JbUi.action(act, ui, th, if (m.noTranslation) "▶ شغّل (من غير ترجمة)" else "▶ شغّل بالترجمة دي", true) { g { play(m) } }, lp(-1, -2, 10))
            c.addView(JbUi.cols(act, ui, listOf(JbUi.action(act, ui, th, "📜 اللوج", false) { g { showLog(m) } },
                JbUi.action(act, ui, th, "🗑 حذف", false) { g { del(m) } })), lp(-1, -2, 8))
            return c
        }
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fun add(v: View, w: Float) = row.addView(v, LinearLayout.LayoutParams(0, -2, w).apply { marginStart = ui.dp(3); marginEnd = ui.dp(3) })
        add(ui.button(if (m.noTranslation) "▶ شغّل (من غير ترجمة)" else "▶ شغّل بالترجمة دي", true) { g { play(m) } }, 2f)
        add(ui.button("📜 اللوج") { g { showLog(m) } }, 1f)
        add(ui.button("🗑") { g { del(m) } }, 0.6f)
        c.addView(row, lp(-1, -2, 10))
        return c
    }

    /** الصورة: يوتيوب ← صورته · غير كده ← الصورة المحفوظة أو لقطة من الفيديو نفسه (لو لسه موجود) */
    private fun loadThumb(m: LogArchive.Meta, iv: ImageView, prot: Boolean = false) {
        try {
            val r = Recent(m.vid, m.title, m.url, m.uri, 0.0, 0.0, 0, 0.0, m.ts)
            if (prot) {   // (v2121) بلور (أندرويد 12+) أو موزاييك للأقدم؛ ولو مفيش Bitmap مفيش صورة
                if (ProtBlur.canBlur) ProtBlur.obscure(iv)
                if (Recents.ytIdOf(r) != null) { if (ProtBlur.canBlur) LinkThumb.into(act, r, iv) }
                else LinkThumb.forRecent(act, r) { b -> if (ProtBlur.canBlur) iv.setImageBitmap(b) else ProtBlur.mosaic(b)?.let { iv.setImageBitmap(it) } }
                return
            }
            if (Recents.ytIdOf(r) != null) LinkThumb.into(act, r, iv)
            else LinkThumb.forRecent(act, r) { b -> iv.setImageBitmap(b) }
        } catch (e: Throwable) { LogStore.err("LogArchiveUi:thumb", e) }
    }

    // ===================== تشغيل الفيديو بترجمات اللوج ده =====================
    private fun play(m: LogArchive.Meta) {
        try {
            LogArchive.setPending(m.vid, m.id)
            when {
                m.uri.isNotBlank() -> {
                    dlg?.dismiss()
                    act.startActivity(PlayerLauncher.intent(act).pipTask(act).apply {
                        data = Uri.parse(m.uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        putExtra("landscape", true); putExtra("fresh", false); putExtra("nosub", false); putExtra("ask", false)
                        putExtra("logarc", m.id)
                    })
                }
                m.url.startsWith("http", true) -> { dlg?.dismiss(); Links.open(act, m.url, Links.VIDEO, m.title, "") }
                else -> Notice.show(act, "مفيش مصدر محفوظ للفيديو ده — افتحه من المشغّل مرة", 2800L)
            }
        } catch (e: Throwable) { LogStore.err("LogArchiveUi:play", e); Notice.show(act, "ما قدرتش أفتح الفيديو", 2400L) }
    }

    // ===================== نص اللوج =====================
    private fun showLog(m: LogArchive.Meta) {
        Thread {
            val e = try { LogArchive.read(act, m.id) } catch (_: Throwable) { null }
            act.runOnUiThread {
                if (e == null) { Notice.show(act, "ما لقيتش اللوج ده", 2200L); return@runOnUiThread }
                val head = StringBuilder()
                head.append(m.title).append('\n').append(fmt.format(Date(m.ts))).append('\n')
                head.append(if (m.noTranslation) "⚠ ما طلعش مع ترجمة" else "💬 ${m.translated} جملة مترجمة من ${m.subs}").append("\n\n")
                val body = if (e.log.isBlank()) "(مفيش أسطر لوج)" else e.log
                val tv = ui.text(head.toString() + body, 11f, th.text).apply { setTextIsSelectable(true); typeface = android.graphics.Typeface.MONOSPACE; layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR }
                val sc = ScrollView(act).apply { addView(tv) }
                val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutParams = lp(-1, -1) }
                col.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f))
                val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                row.addView(ui.button("📋 نسخ اللوج") {
                    try { (act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("log", head.toString() + body)); Notice.show(act, "📋 اتنسخ", 1600L) } catch (_: Throwable) {}
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = ui.dp(4) })
                row.addView(ui.button("▶ شغّل بالترجمة دي", true) { play(m) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(4) })
                col.addView(row, lp(-1, -2, 6))
                ui.sheet(act, "📜 لوج — " + m.title.take(40), listOf<View>(col), fixedH = true).show()
            }
        }.apply { isDaemon = true }.start()
    }

    // ===================== المسح =====================
    private fun del(m: LogArchive.Meta) {
        GAlert(act).setTitle("🗑 حذف اللوج ده؟")
            .setMessage("هيتمسح اللوج والترجمات المحفوظة معاه بس. الفيديو وترجمته الأصلية ما بيتأثروش.")
            .setPositiveButton("حذف") { _, _ -> Thread { LogArchive.delete(act, m.id); act.runOnUiThread { reload() } }.apply { isDaemon = true }.start() }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun clearAll() {
        if (all.isEmpty()) return
        GAlert(act).setTitle("🗑 مسح كل السجل؟")
            .setMessage("هتتمسح كل اللوجات والترجمات المحفوظة معاها (${all.size} لوج). الفيديوهات وترجماتها الأصلية ما بتتأثرش.")
            .setPositiveButton("مسح الكل") { _, _ -> Thread { LogArchive.deleteAll(act); act.runOnUiThread { reload() } }.apply { isDaemon = true }.start() }
            .setNegativeButton("إلغاء", null).show()
    }
}
