package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * (v1697 — بطلب علي ١٠:٥٩م) شيت الترجمة بالطول بشكل صفحات الـmockup (٠-١٠): تابات · شيبس · كروت صفوف بسطرين · ملاحظة منقطة · زرار.
 * بيرسم بس — مفيش أي معرفة بمحرك: الصفحة (TrPage) بيبنيها المشغّل من الـcaps والإعدادات المعلنة. مش محرك: helper.
 * ألوان وأبعاد من عيّنات الـmockup (فاتح #E1DEDA/#FBF8F2/#8B6B50 · داكن #151516/#0E0E0E/#E6D8C5). ما اتجرّبش على جهاز.
 */
class TrRow(val title: String, val sub: String = "", val value: String = "", val toggle: Boolean? = null,
            val badge: String = "", val badgeColor: Int = 0, val head: Boolean = false, val onClick: (() -> Unit)? = null)
class TrBtn(val label: String, val kind: Int = 1, val onClick: () -> Unit)   // kind: 0 رئيسي · 1 حدود · 2 خطر
class TrChip(val label: String, val on: Boolean, val onClick: () -> Unit)
class TrPage(val title: String, val tabs: List<String> = emptyList(), val tab: Int = 0, val onTab: (Int) -> Unit = {},
             val chipsTitle: String = "", val chips: List<TrChip> = emptyList(),
             val cards: List<List<TrRow>> = emptyList(), val note: String = "",
             val cta: String = "", val ctaOutline: Boolean = false, val onCta: () -> Unit = {}, val btns: List<TrBtn> = emptyList(), val stackChips: Boolean = false,
             val sub: String = "", val split: List<TrBtn> = emptyList())

object TrSheetUi {
    private class P(val light: Boolean, val glass: Boolean = false) {
        val sheet = if (light) 0xFFE1DEDA.toInt() else 0xFF151516.toInt()
        val card = if (glass) 0x1AFFFFFF else if (light) 0xFFFBF8F2.toInt() else 0xFF0E0E0E.toInt()
        val border = if (glass) 0x40FFFFFF else if (light) 0xFFE6D8C5.toInt() else 0xFF2A2A2A.toInt()
        val accent = if (glass) 0xFF8B6B50.toInt() else if (light) 0xFF8B6B50.toInt() else 0xFFE6D8C5.toInt()
        val onAccent = if (glass) 0xFFFFFFFF.toInt() else if (light) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()
        val text = if (light) 0xFF2B2420.toInt() else 0xFFF2F2F2.toInt()
        val sub = if (glass) 0xFFB9AFA6.toInt() else if (light) 0xFF746658.toInt() else 0xFF8E8E8E.toInt()
        val chipBg = if (glass) 0x1AFFFFFF else if (light) 0xFFFFFFFF.toInt() else 0xFF0E0E0E.toInt()
        val track = if (glass) 0x1AFFFFFF else if (light) 0xFFFFFDF9.toInt() else 0xFF161616.toInt()
        val toggleOn = if (glass) 0xFF8B6B50.toInt() else if (light) 0xFF8B6B50.toInt() else JT.CHAMP.toInt()
        val toggleOff = if (glass) 0x40FFFFFF else if (light) 0xFFE6D8C5.toInt() else 0xFF2A2A2A.toInt()
        val handle = if (glass) 0x66FFFFFF else if (light) 0xFFE6D8C5.toInt() else 0xFF2A2A2A.toInt()
    }

    private fun dp(a: Activity, v: Int) = (v * a.resources.displayMetrics.density + 0.5f).toInt()
    private fun shape(fill: Int, stroke: Int, r: Float, sw: Int = 1, a: Activity? = null): GradientDrawable = GradientDrawable().apply {
        setColor(fill); cornerRadius = r
        if (stroke != 0) setStroke(if (a != null) dp(a, sw) else sw, stroke)
    }
    private fun tv(a: Activity, t: String, sp: Float, color: Int, bold: Boolean = false): TextView = TextView(a).apply {
        text = t; textSize = sp; setTextColor(color); includeFontPadding = false
        layoutDirection = com.tttt.subtitler.I18n.pageDir; textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.START or Gravity.CENTER_VERTICAL
        if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    /** build(refresh) بيرجّع الصفحة الحالية؛ refresh() بيعيد البناء في نفس الشيت (من غير قفل/فتح) */
    fun show(a: Activity, light: Boolean, build: (() -> Unit) -> TrPage, onDismiss: (() -> Unit)? = null, popup: Boolean = false): Dialog {
        val glass = !TvFocus.onCtx(a)   // (v2250) الموبايل: زجاج غامق زي باقي الشيتات
        val p = P(light && !glass, glass)
        val dlg = Dialog(a)
        Glass.unify(dlg)   // (v2002)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(dp(a, 17), dp(a, 10), dp(a, 17), dp(a, 17))
            background = GradientDrawable().apply { setColor(p.sheet); val r = dp(a, 28).toFloat(); cornerRadii = if (popup) floatArrayOf(r, r, r, r, r, r, r, r) else floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }   // (v1780) popup = كل الأركان مدوّرة في نص الشاشة
            if (glass) { val r = dp(a, 28).toFloat(); background = GlassPanel(if (popup) floatArrayOf(r, r, r, r, r, r, r, r) else floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f), false, a.resources.displayMetrics.density) }
        }
        val scroll = ScrollView(a).apply { isVerticalScrollBarEnabled = false; addView(root) }
        fun render(self: () -> Unit) {
            root.removeAllViews()
            val pg = build(self)
            if (!popup) root.addView(View(a).apply { background = shape(p.handle, 0, dp(a, 3).toFloat()) }, LinearLayout.LayoutParams(dp(a, 36), dp(a, 4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(a, 14) })
            if (pg.title.isNotBlank()) root.addView(tv(a, pg.title, 17f, p.text, true), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, if (pg.sub.isNotBlank()) 2 else 12) })
            if (pg.sub.isNotBlank()) root.addView(tv(a, pg.sub, 12f, p.sub), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 12) })
            if (pg.tabs.isNotEmpty()) {
                val track = LinearLayout(a).apply {
                    orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(dp(a, 5), dp(a, 5), dp(a, 5), dp(a, 5))
                    background = shape(p.track, p.border, dp(a, 18).toFloat(), 1, a)
                }
                pg.tabs.forEachIndexed { i, l ->
                    val on = i == pg.tab
                    track.addView(tv(a, l, 13f, if (on) p.onAccent else p.sub, on).apply {
                        gravity = Gravity.CENTER; background = if (on) shape(p.accent, 0, dp(a, 14).toFloat()) else null
                        isClickable = true; isFocusable = true; setOnClickListener { v -> try { Motion.pop(v, 0.92f) } catch (_: Throwable) {}; pg.onTab(i) }
                    }, LinearLayout.LayoutParams(0, dp(a, 40), 1f))
                }
                root.addView(track, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 12) })
            }
            if (pg.chips.isNotEmpty() && pg.chipsTitle.isEmpty()) {
                root.addView(chipRow(a, p, pg.chips), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 12) })
            }
            if (pg.chips.isNotEmpty() && pg.chipsTitle.isNotEmpty()) {
                val box = LinearLayout(a).apply {
                    orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 14))
                    background = shape(p.card, p.border, dp(a, 20).toFloat(), 1, a)
                }
                box.addView(tv(a, pg.chipsTitle, 14f, p.text, true), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 10) })
                if (pg.stackChips) box.addView(chipStack(a, p, pg.chips), LinearLayout.LayoutParams(-1, -2)) else box.addView(chipRow(a, p, pg.chips), LinearLayout.LayoutParams(-1, -2))   // (v1776 — بطلب علي) أزرار تحت بعض
                root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 12) })
            }
            for (rows in pg.cards) {
                if (rows.isEmpty()) continue
                val card = LinearLayout(a).apply {
                    orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(dp(a, 16), dp(a, 4), dp(a, 16), dp(a, 4))
                    background = shape(p.card, p.border, dp(a, 20).toFloat(), 1, a)
                }
                rows.forEachIndexed { i, r ->
                    if (i > 0) card.addView(View(a).apply { setBackgroundColor(p.border) }, LinearLayout.LayoutParams(-1, 1))
                    card.addView(rowView(a, p, r), LinearLayout.LayoutParams(-1, -2))
                }
                root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 12) })
            }
            if (pg.note.isNotBlank()) {
                root.addView(tv(a, pg.note, 12f, p.sub).apply {
                    setLineSpacing(0f, 1.2f); setPadding(dp(a, 14), dp(a, 11), dp(a, 14), dp(a, 11))
                    background = GradientDrawable().apply { setColor(if (p.light) 0x66FFFFFF else 0x14FFFFFF); cornerRadius = dp(a, 14).toFloat(); setStroke(dp(a, 1), p.border, dp(a, 3).toFloat(), dp(a, 3).toFloat()) }
                }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(a, 10) })
            }
            for (b in pg.btns) {
                val danger = 0xFFB5503C.toInt().let { if (p.light) it else 0xFFD9735F.toInt() }
                root.addView(tv(a, b.label, 15f, when (b.kind) { 0 -> p.onAccent; 2 -> danger; else -> p.text }, b.kind != 1).apply {
                    gravity = Gravity.CENTER
                    background = when (b.kind) { 0 -> shape(p.accent, 0, dp(a, 18).toFloat()); else -> shape(p.card, p.border, dp(a, 18).toFloat(), 1, a) }
                    isClickable = true; isFocusable = true; setOnClickListener { b.onClick() }
                }, LinearLayout.LayoutParams(-1, dp(a, 52)).apply { topMargin = dp(a, 8) })
            }
            if (pg.split.isNotEmpty()) {   // (v1781 — بطلب علي) صف أزرار مقسوم نصين: الأول (يمين في RTL) رئيسي والتاني (شمال) إلغاء/رجوع
                val danger = 0xFFB5503C.toInt().let { if (p.light) it else 0xFFD9735F.toInt() }
                val srow = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                pg.split.forEachIndexed { i, b ->
                    srow.addView(tv(a, b.label, 15f, when (b.kind) { 0 -> p.onAccent; 2 -> danger; else -> p.text }, b.kind != 1).apply {
                        gravity = Gravity.CENTER
                        background = when (b.kind) { 0 -> shape(p.accent, 0, dp(a, 18).toFloat()); else -> shape(p.card, p.border, dp(a, 18).toFloat(), 1, a) }
                        isClickable = true; isFocusable = true; setOnClickListener { b.onClick() }
                    }, LinearLayout.LayoutParams(0, dp(a, 52), 1f).apply { if (i > 0) marginStart = dp(a, 10) })
                }
                root.addView(srow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(a, 8) })
            }
            if (pg.cta.isNotEmpty()) root.addView(tv(a, pg.cta, 15f, if (pg.ctaOutline) p.text else p.onAccent, true).apply {
                gravity = Gravity.CENTER
                background = if (pg.ctaOutline) shape(p.card, p.border, dp(a, 18).toFloat(), 1, a) else shape(p.accent, 0, dp(a, 18).toFloat())
                isClickable = true; isFocusable = true; setOnClickListener { pg.onCta() }
            }, LinearLayout.LayoutParams(-1, dp(a, 52)))
        }
        lateinit var again: () -> Unit
        again = { try { render(again) } catch (e: Throwable) { LogStore.err("TrSheetUi:render", e) } }
        again()
        dlg.setContentView(scroll)
        dlg.window?.let { w ->
            w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
            w.setGravity(if (popup) Gravity.CENTER else Gravity.BOTTOM)
            w.setLayout(minOf(a.resources.displayMetrics.widthPixels, dp(a, 520)), ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setDimAmount(0.55f)
        }
        if (onDismiss != null) dlg.setOnDismissListener { onDismiss() }
        try { if (!a.isFinishing && !a.isDestroyed) dlg.show(); try { Motion.popIn(scroll, !popup) } catch (_: Throwable) {} } catch (e: Throwable) { LogStore.err("TrSheetUi:show", e) }
        return dlg
    }

    private fun chipStack(a: Activity, p: P, chips: List<TrChip>): View = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
        chips.forEach { c ->
            addView(tv(a, c.label, 14f, if (c.on) p.onAccent else p.text, c.on).apply {
                gravity = Gravity.CENTER; setPadding(dp(a, 16), 0, dp(a, 16), 0)
                background = if (c.on) shape(p.accent, 0, dp(a, 16).toFloat()) else shape(p.chipBg, p.border, dp(a, 16).toFloat(), 1, a)
                isClickable = true; isFocusable = true; setOnClickListener { c.onClick() }
            }, LinearLayout.LayoutParams(-1, dp(a, 48)).apply { bottomMargin = dp(a, 8) })
        }
    }
    private fun chipRow(a: Activity, p: P, chips: List<TrChip>): View = HorizontalScrollView(a).apply {
        isHorizontalScrollBarEnabled = false; layoutDirection = com.tttt.subtitler.I18n.pageDir; overScrollMode = View.OVER_SCROLL_NEVER
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        chips.forEach { c ->
            row.addView(tv(a, c.label, 13f, if (c.on) p.onAccent else p.text, c.on).apply {
                gravity = Gravity.CENTER; setPadding(dp(a, 16), 0, dp(a, 16), 0)
                background = if (c.on) shape(p.accent, 0, dp(a, 20).toFloat()) else shape(p.chipBg, p.border, dp(a, 20).toFloat(), 1, a)
                isClickable = true; isFocusable = true; setOnClickListener { c.onClick() }
            }, LinearLayout.LayoutParams(-2, dp(a, 40)).apply { marginEnd = dp(a, 8) })
        }
        addView(row)
    }

    private fun rowView(a: Activity, p: P, r: TrRow): View = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(a, 12), 0, dp(a, 12)); minimumHeight = dp(a, 56)
        if (r.badge.isNotEmpty()) addView(tv(a, r.badge, 13f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = shape(r.badgeColor, 0, dp(a, 10).toFloat())
        }, LinearLayout.LayoutParams(dp(a, 40), dp(a, 40)).apply { marginEnd = dp(a, 12) })
        val txt = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        txt.addView(tv(a, r.title, if (r.head) 16f else 15f, p.text, r.head))
        if (r.sub.isNotEmpty()) txt.addView(tv(a, r.sub, 12f, p.sub).apply { setLineSpacing(0f, 1.15f) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(a, 3) })
        addView(txt, LinearLayout.LayoutParams(0, -2, 1f))
        if (r.value.isNotEmpty()) addView(tv(a, r.value, 13f, p.accent, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(a, 10) })
        if (r.toggle != null) addView(toggleView(a, p, r.toggle), LinearLayout.LayoutParams(dp(a, 50), dp(a, 30)).apply { marginStart = dp(a, 10) })
        if (r.onClick != null) { isClickable = true; isFocusable = true; setOnClickListener { r.onClick.invoke() } }
    }

    private fun toggleView(a: Activity, p: P, on: Boolean): View = FrameLayout(a).apply {
        background = shape(if (on) p.toggleOn else p.toggleOff, 0, dp(a, 15).toFloat())
        addView(View(a).apply { background = shape(Color.WHITE, 0, dp(a, 12).toFloat()) },
            FrameLayout.LayoutParams(dp(a, 24), dp(a, 24)).apply { gravity = (if (on) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL; setMargins(dp(a, 3), 0, dp(a, 3), 0) })
    }
}
