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

    private class Item(val key: String, val title: String, val src: Int, val durSec: Double, val pct: Int, val ts: Long,
                       val recent: Recent?, val web: WebVid?)

    /** بصمة المحتوى: لو ما اتغيّرتش مابنعيدش بناء الرف */
    fun signature(act: Activity, hidden: List<WebVid>): String = try { items(act, hidden).joinToString("|") { it.key + ":" + it.pct } } catch (_: Throwable) { "" }

    private fun items(act: Activity, hidden: List<WebVid>): List<Item> {
        val out = ArrayList<Item>()
        val rec = try { Recents.parse(File(act.filesDir, "recent.json").readText()) } catch (_: Throwable) { emptyList() }
        for (r in rec) {
            val yid = Recents.ytIdOf(r)
            val src = if (yid != null) 1 else if (r.uri.isNotEmpty()) 0 else 2
            val pct = if (r.durSec > 0.0 && r.posSec > 0.0) (r.posSec * 100.0 / r.durSec).toInt().coerceIn(0, 100) else 0
            out.add(Item("r" + r.id, r.title.ifBlank { Recents.titleOf(r.id) }, src, r.durSec, pct, r.ts, r, null))
        }
        for (w in hidden) out.add(Item("h" + w.id, w.title, 3, 0.0, 0, w.ts, null, w))
        return out.sortedByDescending { it.ts }.take(CAP)
    }

    private fun icon(src: Int) = when (src) { 0 -> "📂"; 1 -> "▶"; 2 -> "🌐"; else -> "🔒" }

    /** المدة بالدقايق (بتتقرّب لفوق) — فاضي لو مجهولة */
    fun minutesTxt(durSec: Double): String {
        if (durSec <= 0.0) return ""
        val m = Math.ceil(durSec / 60.0).toInt().coerceAtLeast(1)
        return "⏱ $m دقيقة"
    }

    fun build(act: Activity, ui: Ui, th: Theme, hidden: List<WebVid>, gate: (() -> Unit) -> Unit,
              openRecent: (Recent) -> Unit, openHidden: (WebVid) -> Unit): View? {
        val list = items(act, hidden)
        if (list.isEmpty()) return null
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(0, ui.dp(6), 0, ui.dp(8)) }
        box.addView(ui.text("🕘 الكل  (" + list.size + ")", 15f, th.text, true), LinearLayout.LayoutParams(-1, -2))
        val cw = ui.dp(150); val chh = cw * 9 / 16
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val sc = HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false; tag = SwipeFrame.NO_SWIPE   // السحب الأفقي هنا مش بيبدّل لتاب الموسيقى
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(row, FrameLayout.LayoutParams(-2, -2))
        }
        box.addView(sc, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6) })
        for (m in list) row.addView(card(act, ui, th, m, cw, chh, gate, openRecent, openHidden), LinearLayout.LayoutParams(cw, -2).apply { marginEnd = ui.dp(8) })
        return box
    }

    private fun card(act: Activity, ui: Ui, th: Theme, m: Item, cw: Int, chh: Int, gate: (() -> Unit) -> Unit,
                     openRecent: (Recent) -> Unit, openHidden: (WebVid) -> Unit): View {
        val hid = m.src == 3
        val tbox = FrameLayout(act).apply {
            clipToOutline = true
            background = GradientDrawable().apply { cornerRadius = ui.dp(8).toFloat(); setColor(if (hid) 0xFF2A2A33.toInt() else th.surface) }
        }
        val thumb = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val ph = ui.text(if (hid) "🔒" else icon(m.src), 26f, th.muted, false).apply { gravity = Gravity.CENTER }
        tbox.addView(ph, FrameLayout.LayoutParams(-1, -1))
        if (!hid) { tbox.addView(thumb, FrameLayout.LayoutParams(-1, -1)); try { m.recent?.let { r -> LinkThumb.into(act, r, thumb) } } catch (_: Throwable) {} }
        // أيقونة المصدر (فوق-يمين) — صغيرة
        val badge = ui.text(icon(m.src), 11f, Color.WHITE, true).apply {
            setPadding(ui.dp(5), ui.dp(1), ui.dp(5), ui.dp(1))
            background = GradientDrawable().apply { setColor(0xAA000000.toInt()); cornerRadius = ui.dp(8).toFloat() }
        }
        tbox.addView(badge, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), 0) })
        if (m.pct > 0) {
            val bar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setBackgroundColor(0x55FFFFFF) }
            bar.addView(View(act).apply { setBackgroundColor(YtSkin.accent) }, LinearLayout.LayoutParams(0, -1, m.pct.toFloat()))
            if (m.pct < 100) bar.addView(View(act), LinearLayout.LayoutParams(0, -1, (100 - m.pct).toFloat()))
            tbox.addView(bar, FrameLayout.LayoutParams(-1, ui.dp(3), Gravity.BOTTOM))
        }
        val title = if (hid) (if (android.os.Build.VERSION.SDK_INT >= 31) m.title.ifBlank { "فيديو مخفي" } else "••••••••") else m.title.ifBlank { "—" }
        val tt = ui.text(title, 11.5f, th.text, false).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        if (hid && android.os.Build.VERSION.SDK_INT >= 31) tt.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(9f, 9f, android.graphics.Shader.TileMode.CLAMP))
        val meta = if (hid) "🔒 بالبصمة" else minutesTxt(m.durSec)
        val mt = ui.text(meta, 10f, th.muted, false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        val cell = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; foreground = YtSkin.ripple(true) }
        cell.addView(tbox, LinearLayout.LayoutParams(cw, chh))
        cell.addView(tt, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
        if (meta.isNotEmpty()) cell.addView(mt, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(1) })
        cell.isFocusable = true
        cell.setOnClickListener {
            val w = m.web; val r = m.recent
            if (w != null) gate { openHidden(w) }   // المخفي: القفل الأول، بعدين الفتح
            else if (r != null) openRecent(r)
        }
        return cell
    }
}
