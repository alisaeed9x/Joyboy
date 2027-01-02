package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import java.io.File

/**
 * (v1696 — بطلب علي ١٠:٤١م) رف «🕘 الكل» في شاشة الميديا بدل كارت «الفيديوهات المصطادة»: كل اللي اتشاف من كل المصادر،
 * أيقونة مصدر صغيرة على كل كارت (📂 محلي · ▶ يوتيوب · 🌐 متصفح · 🔒 متصفح مخفي)، الاسم + المدة بالدقايق.
 * المخفي بيظهر مطموس (من غير صورة ولا اسم واضح) وفتحه بالقفل (بصمة/نمط) من نفس gate المكتبة — مفيش تسريب قبل القفل.
 * الرف الأفقي ماركّه NO_SWIPE: السحب عليه ما بيبدّلش لتاب الموسيقى. ما اتجرّبش على جهاز.
 */
object AllRail {
    private const val CAP = 40

    private data class Item(val key: String, val title: String, val src: Int, val durSec: Double, val pct: Int, val ts: Long,
                       val recent: Recent?, val web: WebVid?, val prot: Boolean = false)

    /** بصمة المحتوى: لو ما اتغيّرتش مابنعيدش بناء الرف */
    fun signature(act: Activity, hidden: List<WebVid>): String = try { items(act, hidden).joinToString("|") { it.key + ":" + it.pct } } catch (_: Throwable) { "" }

    private fun items(act: Activity, hidden: List<WebVid>): List<Item> {
        val out = ArrayList<Item>()
        val rec = try { Recents.loadAll(act, ProtBlur.on()) } catch (_: Throwable) { emptyList() }   // (v1868) صف واحد لكل فيديو — مفيش تكرار بنفس الاسم
        for (r in rec) {
            val yid = Recents.ytIdOf(r)
            val src = if (yid != null) 1 else if (r.uri.isNotEmpty()) 0 else 2
            val pct = if (r.durSec > 0.0 && r.posSec > 0.0) (r.posSec * 100.0 / r.durSec).toInt().coerceIn(0, 100) else 0
            val ttl = r.title.ifBlank { Recents.titleOf(r.id) }
            val prot = ProtBlur.masked(ttl, r.url, r.uri, r.id)   // (v2121) محمي ← مطموس + رقم سري
            out.add(Item("r" + r.id, if (prot) ProtBlur.LABEL else ttl, src, r.durSec, pct, r.ts, r, null, prot))
        }
        for (w in hidden) out.add(Item("h" + w.id, w.title, 3, 0.0, 0, w.ts, null, w))
        return out.sortedByDescending { it.ts }.take(CAP)
    }

    private val sizeCache = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** (v1758) حجم الملف المحلي (بيتحفظ في كاش) — 0 لو مجهول */
    private fun sizeOf(act: Activity, uri: String): Long {
        if (uri.isEmpty()) return 0L
        sizeCache[uri]?.let { return it }
        var n = 0L
        try {
            val u = android.net.Uri.parse(uri)
            if (u.scheme == "file") n = File(u.path ?: "").length()
            else if (u.scheme == null) n = File(uri).length()
            else act.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c -> if (c.moveToFirst()) n = c.getLong(0) }
        } catch (_: Throwable) {}
        sizeCache[uri] = n
        return n
    }

    private fun icon(src: Int) = when (src) { 0 -> "📂"; 1 -> "▶"; 2 -> "🌐"; else -> "🔒" }

    fun shortMin(durSec: Double): String = if (durSec <= 0.0) "" else Math.ceil(durSec / 60.0).toInt().coerceAtLeast(1).toString() + " د"

    fun build(act: Activity, ui: Ui, th: Theme, hidden: List<WebVid>, gate: (() -> Unit) -> Unit,
              openRecent: (Recent) -> Unit, openHidden: (WebVid) -> Unit, onChanged: () -> Unit): View? {
        val list = items(act, hidden)
        if (list.isEmpty()) return null
        if (!TvFocus.onCtx(act)) return strip(act, ui, th, list, gate, openRecent, openHidden, onChanged)
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(0, ui.dp(6), 0, ui.dp(8)) }
        val cw = ui.dp(150); val chh = cw * 9 / 16
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val sc = HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false; tag = SwipeFrame.NO_SWIPE   // السحب الأفقي هنا مش بيبدّل لتاب الموسيقى
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(row, FrameLayout.LayoutParams(-2, -2))
        }
        // (v1758 — بطلب علي) عنوان الرف + زرار «🗑 مسح السجل»
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
        head.addView(ui.text("🕘 آخر المشغّلة", 15f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
        val clr = ui.text("🗑 مسح السجل", 12f, th.muted, true).apply {
            setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6)); foreground = YtSkin.ripple(true)
            background = GradientDrawable().apply { cornerRadius = ui.dp(14).toFloat(); setColor(th.surface) }
            setOnClickListener {
                GAlert(act).setTitle("🗑 مسح السجل").setMessage("هيتمسح سجل «آخر المشغّلة» كله. الفيديوهات نفسها مش هتتمسح، وتقدّم المشاهدة المحفوظ ليها هيتصفّر.")
                    .setPositiveButton("مسح") { _, _ -> try { Recents.clearAll(act) } catch (_: Throwable) {}; onChanged() }.setNegativeButton("إلغاء", null).show()
            }
        }
        head.addView(clr, LinearLayout.LayoutParams(-2, -2))
        box.addView(head, LinearLayout.LayoutParams(-1, -2).apply { marginStart = ui.dp(4); marginEnd = ui.dp(4) })
        box.addView(sc, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        list.forEach { m ->
            row.addView(card(act, ui, th, m, cw, chh, gate, openRecent, openHidden, onChanged),
                LinearLayout.LayoutParams(cw, -2).apply { marginEnd = ui.dp(12) })
        }
        return box
    }

    private fun clearAsk(act: Activity, onChanged: () -> Unit) {
        GAlert(act).setTitle("🗑 مسح السجل").setMessage("هيتمسح سجل «آخر المشغّلة» كله. الفيديوهات نفسها مش هتتمسح، وتقدّم المشاهدة المحفوظ ليها هيتصفّر.")
            .setPositiveButton("مسح") { _, _ -> try { Recents.clearAll(act) } catch (_: Throwable) {}; onChanged() }.setNegativeButton("إلغاء", null).show()
    }

    /** (v2366) نيو: سطر واحد قليل الارتفاع (صورة صغيرة + الاسم)، وزرار المسح في آخره */
    private fun strip(act: Activity, ui: Ui, th: Theme, list: List<Item>, gate: (() -> Unit) -> Unit,
                      openRecent: (Recent) -> Unit, openHidden: (WebVid) -> Unit, onChanged: () -> Unit): View {
        val d = act.resources.displayMetrics.density
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
        list.forEachIndexed { i, m ->
            // نفس كارت الشكل القديم (القفل والطمس والضغطة المطولة) بس أفقي
            val cell = card(act, ui, th, if (i == 0) m.copy(title = "▶ " + m.title) else m, ui.dp(96), ui.dp(60), gate, openRecent, openHidden, onChanged) as LinearLayout
            cell.orientation = LinearLayout.HORIZONTAL; cell.gravity = Gravity.CENTER_VERTICAL
            cell.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3))
            cell.background = JbUi.surface(th, 12 * d, d, i == 0)
            if (cell.childCount > 2) cell.removeViewAt(2)
            (cell.getChildAt(1) as android.widget.TextView).apply { textSize = 12f; maxLines = 2 }
            cell.getChildAt(1).layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(6); marginEnd = ui.dp(4) }
            row.addView(cell, LinearLayout.LayoutParams(ui.dp(if (i == 0) 260 else 220), ui.dp(68)).apply { marginEnd = ui.dp(8) })
        }
        row.addView(ui.text("🗑", 16f, th.muted, true).apply {
            gravity = Gravity.CENTER; isFocusable = true; contentDescription = "مسح السجل"
            background = JbUi.surface(th, 12 * d, d, false); setOnClickListener { clearAsk(act, onChanged) }
        }, LinearLayout.LayoutParams(ui.dp(44), ui.dp(68)))
        return HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false; tag = SwipeFrame.NO_SWIPE; overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(0, ui.dp(2), 0, ui.dp(2)); addView(row, FrameLayout.LayoutParams(-2, -2))
        }
    }

    /** (v2424) نفس سطر «آخر المشغّلة» للأغاني */
    fun songStrip(act: Activity, ui: Ui, th: Theme, songs: List<Pair<String, () -> Unit>>, clear: () -> Unit): View {
        val d = act.resources.displayMetrics.density
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
        songs.forEachIndexed { i, (title, play) ->
            val cell = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; isFocusable = true
                setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)); background = JbUi.surface(th, 12 * d, d, i == 0); setOnClickListener { play() }
            }
            cell.addView(ui.text("🎵", 20f, th.muted).apply { gravity = Gravity.CENTER; background = GradientDrawable().apply { cornerRadius = ui.dp(14).toFloat(); setColor(th.surface) } }, LinearLayout.LayoutParams(ui.dp(96), ui.dp(60)))
            cell.addView(ui.text(title, 12f, th.text, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(6); marginEnd = ui.dp(4) })
            row.addView(cell, LinearLayout.LayoutParams(ui.dp(if (i == 0) 260 else 220), ui.dp(68)).apply { marginEnd = ui.dp(8) })
        }
        row.addView(ui.text("🗑", 16f, th.muted, true).apply {
            gravity = Gravity.CENTER; isFocusable = true; contentDescription = "مسح السجل"
            background = JbUi.surface(th, 12 * d, d, false); setOnClickListener { clear() }
        }, LinearLayout.LayoutParams(ui.dp(44), ui.dp(68)))
        return HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false; tag = SwipeFrame.NO_SWIPE; overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(0, ui.dp(2), 0, ui.dp(2)); addView(row, FrameLayout.LayoutParams(-2, -2))
        }
    }

    private fun card(act: Activity, ui: Ui, th: Theme, m: Item, cw: Int, chh: Int, gate: (() -> Unit) -> Unit,
                     openRecent: (Recent) -> Unit, openHidden: (WebVid) -> Unit, onChanged: () -> Unit): View {
        val hid = m.src == 3
        val tbox = FrameLayout(act).apply {
            clipToOutline = true
            background = GradientDrawable().apply { cornerRadius = ui.dp(14).toFloat(); setColor(if (hid) 0xFF2A2A33.toInt() else th.surface) }
        }
        val thumb = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val ph = ui.text(if (hid || m.prot) "🔒" else icon(m.src), 26f, th.muted, false).apply { gravity = Gravity.CENTER }
        tbox.addView(ph, FrameLayout.LayoutParams(-1, -1))
        if (!hid) { tbox.addView(thumb, FrameLayout.LayoutParams(-1, -1)); try { m.recent?.let { r -> if (!m.prot) LinkThumb.into(act, r, thumb) else if (ProtBlur.canBlur) { LinkThumb.into(act, r, thumb); ProtBlur.obscure(thumb) } } } catch (_: Throwable) {} }   // (v2121) المحمي: بلور (أندرويد 12+) أو بلاطة 🔒 من غير صورة
        if (m.pct > 0) {
            val bar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setBackgroundColor(0x55FFFFFF) }
            bar.addView(View(act).apply { setBackgroundColor(YtSkin.accent) }, LinearLayout.LayoutParams(0, -1, m.pct.toFloat()))
            if (m.pct < 100) bar.addView(View(act), LinearLayout.LayoutParams(0, -1, (100 - m.pct).toFloat()))
            tbox.addView(bar, FrameLayout.LayoutParams(-1, ui.dp(3), Gravity.BOTTOM))
        }
        val title = if (hid) (if (android.os.Build.VERSION.SDK_INT >= 31) m.title.ifBlank { "مخفي" } else "••••••••") else m.title.ifBlank { "—" }
        val tt = ui.text(title, 13f, th.text, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }   // (v1758) الاسم على سطر واحد
        if (hid && android.os.Build.VERSION.SDK_INT >= 31) tt.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(9f, 9f, android.graphics.Shader.TileMode.CLAMP))
        // (v1758 — بطلب علي) تحت الاسم: يمين = المدة · الحجم، شمال = أيقونة المصدر (📂 محلي · ▶ يوتيوب · 🌐 متصفح)
        val parts = ArrayList<String>()
        if (m.durSec > 0.0) parts.add(shortMin(m.durSec))
        if (m.src == 0) { val sz = try { m.recent?.let { sizeOf(act, it.uri) } ?: 0L } catch (_: Throwable) { 0L }; if (sz > 0L) parts.add(VideoLib.fmtSize(sz)) }
        val mt = ui.text(parts.joinToString(" · "), 12f, th.muted, false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val metaRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
        metaRow.addView(mt, LinearLayout.LayoutParams(0, -2, 1f))
        metaRow.addView(ui.text(icon(m.src), 13f, th.muted, false), LinearLayout.LayoutParams(-2, -2))
        val cell = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; foreground = YtSkin.ripple(true) }
        cell.addView(tbox, LinearLayout.LayoutParams(cw, chh))
        cell.addView(tt, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
        cell.addView(metaRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(1) })
        cell.isFocusable = true
        cell.setOnClickListener {
            val w = m.web; val r = m.recent
            if (w != null) gate { openHidden(w) }   // المخفي: القفل الأول، بعدين الفتح
            else if (r != null) { if (m.prot) ProtBlur.gate(act) { openRecent(r) } else openRecent(r) }
        }
        // (v1758 — بطلب علي) ضغطة مطولة = شيل من السجل (المخفي ما بيتشالش من هنا)
        cell.setOnLongClickListener { v ->
            val r = m.recent ?: return@setOnLongClickListener false
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            GAlert(act).setTitle("🗑 شيل من السجل؟").setMessage(m.title.ifBlank { "—" } + "\n(الفيديو نفسه مش هيتمسح)")
                .setPositiveButton("شيل") { _, _ -> try { Recents.drop(act, r.id) } catch (_: Throwable) {}; onChanged() }.setNegativeButton("إلغاء", null).show()
            true
        }
        return cell
    }
}
