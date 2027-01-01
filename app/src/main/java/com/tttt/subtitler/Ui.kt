package com.tttt.subtitler

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

/** مكوّنات واجهة بنفس شكل الأصل (radius 14/8، حدود، أمبر كلون أساسي) */
class Ui(val ctx: Context, var th: Theme) {
    fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    /** (v2305) خلفيات الكروت اللي اتعملت بـbox — Ui.sheet بيلبّسها شكل التصميم الجديد */
    val cardBoxes = java.util.WeakHashMap<android.graphics.drawable.Drawable, Boolean>()
    fun box(fill: Int, stroke: Int, r0: Int, sw: Int = 1): GradientDrawable =
        boxRaw(fill, stroke, r0, sw).also { if ((fill == th.card || (Design.isNeo() && fill == th.surface)) && stroke == th.border && r0 >= 10) cardBoxes[it] = true }
    private fun boxRaw(fill: Int, stroke: Int, r0: Int, sw: Int): GradientDrawable {
        if (IosKit.on(ctx)) return IosKit.box(th, fill, stroke, r0, sw, ctx.resources.displayMetrics.density)   // (v2253)
        val rr = if (r0 in 10..16 && Design.isNew()) r0 + 6 else r0   // (v1223) الشكل الجديد: استدارة أكبر للكروت
        if (MtGlass.on()) {
            val rpx = dp(MtGlass.rad(rr)).toFloat(); val dn = ctx.resources.displayMetrics.density
            if (MtSkin.on()) {   // (v897) زجاج حقيقي شفاف: الكارت/السطح مابقوش لون صلب
                if (fill == th.card || fill == th.surface) {
                    val g = if (fill == th.card) MtGlass.glassCard(th, rpx, dn) else MtGlass.glassWell(th, rpx, dn)
                    if (stroke != th.border && Color.alpha(stroke) != 0) g.setStroke(maxOf(1, dp(sw)), stroke)   // خط التمييز (مختار · فوكس) يفضل ظاهر
                    return g
                }
            }
            return MtGlass.shape(th, fill, stroke, rpx, dn, dp(sw))   // (v893) زجاج MeeTube: استدارة أكبر + خط شعري
        }
        val r = Skins.rad(rr)   // (v352) استدارة حسب وضع الواجهة
        // الكروت (لون card) بتتحوّل لزجاج بتدرّج خفيف؛ الباقي زي ما هو
        if (fill == th.card && r0 >= 12) return Glass.drawable(th, dp(r).toFloat(), dp(sw), stroke)
        return GradientDrawable().apply { setColor(fill); cornerRadius = dp(r).toFloat(); setStroke(dp(sw), stroke) }
    }
    private val plex: android.graphics.Typeface? by lazy { try { android.graphics.Typeface.createFromAsset(ctx.assets, "fonts/ibm_plex.ttf") } catch (_: Exception) { null } }
    fun text(t: String, size: Float = 14f, color: Int = th.text, bold: Boolean = false) = IconTextView(ctx).apply {
        textSize = size; setTextColor(color)
        ColorRole.match(color, th.tokens())?.let { ThemeEngine.textColor(this, it) }
        if (LoadUi.isLoad(t)) LoadUi.set(this, t) else text = t   // (v1122) «⏳ …» ← لودينج متحرك
        if (bold) {
            plex?.let { typeface = it } ?: setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
    }
    /** (v927) نص شرح اتشال: مكانه View مخفي (عشان نداءات القوايم تفضل تتكومبايل) */
    fun noHint(): IconTextView = IconTextView(ctx).apply { visibility = View.GONE }
    fun slider(label: String, init: Int, lo: Int, hi: Int, unit: String, onChange: (Int) -> Unit): LinearLayout {
        val tv = text("$label: ${init.coerceIn(lo, hi)}$unit", 13f, th.text)
        val sb = (if (MtGlass.on()) com.tttt.subtitler.mtui.GlassSlider(ctx) else SeekBar(ctx)).apply { layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR;   // (v909) GlassSlider الأصلي من MeeTube
            max = hi - lo; progress = init.coerceIn(lo, hi) - lo
            IosKit.slider(this)
            if (Design.isNeo() && !TvFocus.onCtx(ctx)) { val t = android.content.res.ColorStateList.valueOf(th.primary); progressTintList = t; thumbTintList = t }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { tv.text = "$label: ${p + lo}$unit"; if (u) onChange(p + lo) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        return LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; addView(tv); addView(sb) }.also { SettingsIdx.reg(it, label) }   // (v1014) فهرس البحث
    }
    fun card(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(14))
        background = box(th.card, th.border, 14)
        ThemeEngine.background(this, th.tokens()) { t -> Ui(this@Ui.ctx, t).box(t.card, t.border, 14) }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(6), 0, dp(6)) }
    }
    fun input(hint: String, value: String, lines: Int = 1) = EditText(ctx).apply {
        this.hint = Icons.plain(hint); setText(value); setTextColor(th.text); setHintTextColor(th.muted); textSize = 14f
        background = box(th.surface, th.border, 10); setPadding(dp(10), dp(11), dp(10), dp(11))
        setOnFocusChangeListener { v, f -> val t = Themes.current(); v.background = Ui(this@Ui.ctx, t).box(t.surface, if (f) t.primary else t.border, 10) }
        var made = th.tokens()
        ThemeEngine.bind(this) { s ->   // الألوان بس: النص المكتوب والمؤشر مايتلمسوش
            if (s.colors != made) {
                made = s.colors; val t = Themes.current()
                setTextColor(t.text); setHintTextColor(t.muted)
                background = Ui(this@Ui.ctx, t).box(t.surface, if (isFocused) t.primary else t.border, 10); setPadding(dp(10), dp(11), dp(10), dp(11))
            }
        }
        if (lines > 1) { minLines = lines; gravity = Gravity.TOP or Gravity.START } else setSingleLine()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
    }
    /** خلفية الزرار بالثيم الحالي لـUi دي */
    private fun buttonBg(primary: Boolean): android.graphics.drawable.Drawable {
        val d = ctx.resources.displayMetrics.density
        if (!primary && Design.isNeo() && !TvFocus.onCtx(ctx)) return JbUi.surface(th, dp(17).toFloat(), d)   // (v2331) نيو
        return if (IosKit.on(ctx)) box(if (primary) th.primary else IosKit.fill(th), if (primary) th.primary else th.border, 12)
            else if (primary) Glass.primaryFill(th, dp(Skins.rad(12)).toFloat())
            else if (MtGlass.on()) MtGlass.pill(th, MtGlass.fill(th), dp(24).toFloat(), d)   // (v893) كبسولة زجاجية
            else box(th.surface, th.border, 12)
    }
    fun button(t: String, primary: Boolean = false, f: () -> Unit) = IconButton(ctx).apply {
        text = t; isAllCaps = false; stateListAnimator = null; minHeight = dp(48)   // (v458) هدف لمس قياسي
        setTextColor(if (primary) (if (th.isLight) Color.WHITE else Color.BLACK) else th.text)   // (v475) كان مبلوع جوه التعليق اللي فوق فالأزرار كلها كانت بلون الخط الافتراضي الباهت
        if (IosKit.on(ctx)) {   // (v2254) المتعطّل يبان باهت
            val c = if (primary) th.onPrimary else th.text
            setTextColor(android.content.res.ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(Glass.alpha(c, 0x66), c)))
        }
        if (LoadUi.isLoad(t)) LoadUi.set(this, t)   // (v1122) «⏳ …» ← لودينج متحرك
        background = buttonBg(primary)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(4)) }
        if (!primary) ColorRole.match(currentTextColor, th.tokens())?.let { ThemeEngine.textColor(this, it) }
        ThemeEngine.background(this, th.tokens()) { t -> Ui(this@Ui.ctx, t).buttonBg(primary).also { tag = JbStock(it, primary) } }
        Glass.pressable(this)
        setOnClickListener { f() }
        tag = JbStock(background, primary)   // (v2302) عشان Ui.sheet يلبّسه الشكل الجديد لو المنادي ماغيّرش خلفيته
        SettingsIdx.reg(this, t)   // (v1014) فهرس البحث
    }
    /**
     * (v909) سويتش MeeTube الأصلي (`com.tttt.subtitler.mtui.GlassSwitch`): نفس صف إعدادات MeeTube —
     * النص جنب السويتش والصف كله clickable هو اللي بيقلب (السويتش الأصلي بيعمل click على صاحبه). تلفزيون/فشل بناء ← الشكل القديم.
     */
    /** (v2331) صف السويتش في نيو: كارت */
    private fun neoRow(v: View) {
        if (!Design.isNeo() || TvFocus.onCtx(ctx)) return
        v.background = android.graphics.drawable.InsetDrawable(JbUi.surface(th, dp(16).toFloat(), ctx.resources.displayMetrics.density), 0, dp(3), 0, dp(3))
        v.setPadding(dp(12), dp(7), dp(12), dp(7))
    }
    fun switchRow(t: String, on: Boolean, onChange: (Boolean) -> Unit): SwitchRow {
        val row = SwitchRow(ctx)
        val glass: CompoundButton? = if (MtGlass.on()) try { com.tttt.subtitler.mtui.GlassSwitch(ctx) } catch (_: Throwable) { null } else null
        if (glass == null) {
            val sw = plainSwitchRow(t, on, onChange)
            row.inner = sw; row.addView(sw, LinearLayout.LayoutParams(-1, -2))
            SettingsIdx.reg(row, t)   // (v1014)
            neoRow(row)
            return row
        }
        row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, dp(2), 0, dp(2)); row.isClickable = true; row.isFocusable = true
        val label = text(t, 14f, th.text).apply { setPadding(0, dp(6), dp(10), dp(6)) }
        row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(glass, LinearLayout.LayoutParams(-2, -2))
        glass.isChecked = on
        glass.setOnCheckedChangeListener { _, v -> onChange(v) }
        row.setOnClickListener { glass.isChecked = !glass.isChecked }   // الصف هو اللي بيقلب (clickOwner في GlassSwitch)
        row.inner = glass
        SettingsIdx.reg(row, t)   // (v1014)
        neoRow(row)
        return row
    }
    private fun plainSwitchRow(t: String, on: Boolean, onChange: (Boolean) -> Unit): Switch = IconSwitch(ctx).apply {   // (v909) الشكل القديم: تلفزيون + احتياطي لو سويتش MeeTube مااتبناش
        text = t; isChecked = on; setTextColor(th.text); textSize = 14f; setPadding(0, dp(6), 0, dp(6)); minHeight = dp(48)   // (v458)
        if (IosKit.on(ctx)) IosKit.switch(this)
        else try {   // (v1280) مفعّل = أخضر · مقفول = أحمر، في كل الأشكال
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            trackTintList = android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(0xFF22C55E.toInt(), 0xFFE5484D.toInt()))
        } catch (_: Throwable) {}
        setOnCheckedChangeListener { _, v -> onChange(v); if (isShown) Motion.pop(this, 0.94f) }
    }
    /** صف chips بيلف على أكتر من سطر؛ بيرجّع الـ container، والاختيار بيتبلّغ بـ onPick */
    var chipCompact = false
    fun chips(items: List<String>, selected: () -> String, onPick: (String) -> Unit): LinearLayout {
        val all = ArrayList<Pair<String, TextView>>()
        var built = false
        fun paint() = all.forEach { (k, v) ->
            val on = k == selected()
            if (Design.isNeo() && !TvFocus.onCtx(ctx)) {   // (v2324) نيو: شريحة بنفس سطح التصميم الجديد
                v.setTextColor(if (on) th.primary else th.text)
                v.background = JbUi.surface(th, dp(17).toFloat(), ctx.resources.displayMetrics.density, on)
                v.setPadding(dp(12), dp(if (chipCompact) 5 else 11), dp(12), dp(if (chipCompact) 5 else 11))
            }
            else if (IosKit.on(ctx)) { v.setTextColor(if (on) th.onPrimary else th.text); v.background = box(if (on) th.primary else IosKit.fill(th), if (on) th.primary else th.border, 20) }
            else {
            v.setTextColor(if (MtGlass.on()) (if (on) th.text else th.muted) else if (on) (if (th.isLight) Color.WHITE else Color.BLACK) else th.text)
            v.background = if (MtGlass.on()) MtGlass.chip(th, on, dp(23).toFloat(), ctx.resources.displayMetrics.density)   // (v893) زجاج مضيء للمختار
                else box(if (on) th.primary else th.surface, if (on) th.primary else th.border, 20)
            }
        }
        fun build(col: LinearLayout) {
        var row: LinearLayout? = null; var w = 0
        val max = ctx.resources.displayMetrics.widthPixels - dp(70)
        for (label in items) {
            val tv = IconTextView(ctx).apply { text = label; textSize = if (chipCompact) 11f else 13f; if (chipCompact) setPadding(dp(9), dp(5), dp(9), dp(5)) else setPadding(dp(12), dp(11), dp(12), dp(11)) }   // (v458) chips ~48dp لمس
            tv.measure(0, 0); val tw = tv.measuredWidth + dp(8)
            if (row == null || w + tw > max) { row = LinearLayout(ctx).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir }; col.addView(row); w = 0 }
            w += tw
            row.addView(tv, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            all.add(label to tv)
            Glass.pressable(tv)
            tv.setOnClickListener { onPick(label); paint(); Motion.pop(tv, 0.86f) }
        }
        paint()
        }
        // (v313) بتتبني أول ما تتقاس بس — chips الإعدادات المقفولة مابتكلّفش حاجة وقت فتح البرنامج
        val col = object : LinearLayout(ctx) {
            override fun onMeasure(wSpec: Int, hSpec: Int) {
                if (!built) { built = true; build(this) }
                super.onMeasure(wSpec, hSpec)
            }
        }
        col.orientation = LinearLayout.VERTICAL
        SettingsIdx.reg(col, items.joinToString(" "))   // (v1014) فهرس البحث
        return col
    }
    /** قسم قابل للطي (الموبايل صغير) */
    fun section(title: String, open: Boolean, vararg views: View): LinearLayout {
        // (v487) تلفزيون: الأقسام مفتوحة دايمًا من غير طي (الريموت مش بيعمل «تكبير/تصغير») — عنوان بس والعناصر تحته
        if (try { DeviceUi.isTv(ctx) } catch (_: Throwable) { false }) {
            val c = card(); val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            views.forEach { body.addView(it) }
            c.addView(text(title, 17f, th.primary, true).apply { setPadding(0, dp(6), 0, dp(8)) }); c.addView(body); SettingsIdx.sec[c] = title; return c
        }
        val c = card(); val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; visibility = if (open) View.VISIBLE else View.GONE }
        views.forEach { body.addView(it) }
        fun arr(o: Boolean) = if (o) "▾ " else "▸ "
        val head = text(arr(open) + title, 16f, th.primary, true).apply {
            setPadding(0, dp(6), 0, dp(6))
        }
        Glass.pressable(head)
        head.setOnClickListener {
            val o = body.visibility != View.VISIBLE
            try { android.transition.TransitionManager.beginDelayedTransition((c.parent as? android.view.ViewGroup) ?: c, android.transition.AutoTransition().setDuration(320).setInterpolator(MtGlass.EXPO_OUT)) } catch (_: Exception) {}
            body.visibility = if (o) View.VISIBLE else View.GONE
            if (o) Motion.stagger(body, 6, 30L)
            head.text = arr(o) + title
        }
        c.addView(head); c.addView(body); SettingsIdx.sec[c] = title; return c
    }
}

/** شريط الحالة والتنقل بلون الثيم، وأيقونات غامقة لو الثيم فاتح (عشان تبان على الأبيض) */
@Suppress("DEPRECATION")
fun android.app.Activity.applyBars(th: Theme) {
    window.statusBarColor = th.bg; window.navigationBarColor = th.bg
    if (android.os.Build.VERSION.SDK_INT >= 23 && th.isLight) {
        var f = window.decorView.systemUiVisibility or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (android.os.Build.VERSION.SDK_INT >= 26) f = f or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.systemUiVisibility = f
    }
}

/** (v909) صف سويتش: بيلفّ سويتش MeeTube الأصلي (أو IconSwitch القديم) ويكشف isChecked زي Switch عشان باقي الكود */
class SwitchRow(ctx: Context) : LinearLayout(ctx) {
    var inner: CompoundButton? = null
    var isChecked: Boolean
        get() = inner?.isChecked ?: false
        set(v) { inner?.isChecked = v }
}
