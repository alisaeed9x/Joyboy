package com.tttt.subtitler

import android.content.Context
import android.content.res.Configuration
import com.tttt.subtitler.mtui.ThemeMode

/**
 * (v907) ثيم واحد بس — مصدره MeeTube.
 * اتمسح كل ثيمات Joyboy (يوتيوب زجاجي/فاتح/أموليد · MX · iOS · ويندوز · XP · سيبيا · استوديو السمات المخصّصة…).
 * الألوان بتتقرا من موارد MeeTube نفسها (colors_mobile.xml: values = فاتح · values-night = داكن) والجانب (فاتح/داكن/نظام)
 * من إعداد MeeTube (ThemeMode). تغيير الثيم يتم من MeeTube بس، وJoyboy بيتبعه.
 */
class Theme(val id: String, val name: String, val bg: Int, val surface: Int, val card: Int, val border: Int,
            val primary: Int, val accent: Int, val text: Int, val muted: Int, val danger: Int, val success: Int) {
    val isLight: Boolean get() = lum(bg) > 0.5
    /** (v1208) فيروزي هادي لحالات التقدّم/المشاهدة (لمسة بس، مش لون مسيطر) */
    val progress: Int get() = if (isLight) JT.CHAMP else if (Design.hasAccent() || Design.isNew()) primary else JT.CHAMP   // (v1869) مفيش سيان/بنفسجي: التقدّم شامبين أو لون الأكسنت المختار
    /** (v913) لون النص/الأيقونة فوق primary — accent MeeTube أبيض في الداكن وأسود في الفاتح فالنص لازم يتعكس */
    val onPrimary: Int get() = if (lum(primary) > 0.5) 0xFF0F0F0F.toInt() else 0xFFFFFFFF.toInt()
    companion object {
        fun lum(c: Int): Double { val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255; return (0.299*r + 0.587*g + 0.114*b) / 255.0 }
        fun parse(s: String): Int { var h = s.trim().removePrefix("#"); if (h.length == 3) h = h.map { "$it$it" }.joinToString(""); return (0xFF000000L or h.take(6).toLong(16)).toInt() }
    }
}

/** (v907) قراءة موارد MeeTube بالاسم (getIdentifier) بسياق مُجبَر على جانب فاتح/داكن — من غير ما MeeTube يتشغّل ومن غير اعتماد وقت-الكومبايل على R. */
object MeeRes {
    @Volatile private var cachedNight = -1
    @Volatile private var cachedCtx: Context? = null

    private fun appCtx(): Context? = MtYt.app?.applicationContext

    /** الجانب الحالي: إعداد MeeTube (فاتح/داكن) أو النظام لو «نظام» */
    fun night(app: Context): Boolean = try {
        when (ThemeMode.peek(app)) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            else -> (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    } catch (_: Throwable) { true }

    fun night(): Boolean { val a = appCtx() ?: return true; return night(a) }

    private fun ctx(app: Context): Context {
        val n = if (night(app)) 1 else 0
        cachedCtx?.let { if (cachedNight == n) return it }
        val cfg = Configuration(app.resources.configuration)
        cfg.uiMode = (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or (if (n == 1) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        val c = try { app.createConfigurationContext(cfg) } catch (_: Throwable) { app }
        cachedCtx = c; cachedNight = n
        return c
    }

    /** (v908) drawable MeeTube الأصلي بالاسم (bg_glass_card · bg_glass_pill · bg_glass_sheet · bg_glass_circle…) — نسخة جديدة معدّلة، أو null */
    fun drawable(name: String): android.graphics.drawable.Drawable? {
        val app = appCtx() ?: return null
        return try {
            val c = ctx(app)
            val id = c.resources.getIdentifier(name, "drawable", app.packageName)
            if (id != 0) c.getDrawable(id)?.mutate() else null
        } catch (_: Throwable) { null }
    }

    /** لون MeeTube بالاسم (meetube_glass_fill · mobile_color_card …) — fallbackDark/fallbackLight لو المورد مش موجود */
    fun color(name: String, fallbackDark: Int, fallbackLight: Int): Int {
        val app = appCtx() ?: return fallbackDark
        return try {
            val c = ctx(app)
            val id = c.resources.getIdentifier(name, "color", app.packageName)
            if (id != 0) c.getColor(id) else if (night(app)) fallbackDark else fallbackLight
        } catch (_: Throwable) { if (night(app)) fallbackDark else fallbackLight }
    }
}

/** (v1219) مفتاح الشكل: جديد أو القديم (الافتراضي: القديم) — القديم بيرجّع ألوان v1217 بالظبط ومفيش أي كود جديد بيشتغل فيه */
object Design {
    const val CLASSIC = "classic"; const val MATERIAL = "material"; const val NEO = "neo"   // (v1682 — بقرار علي) فانيلا ومودرن اتشالوا: كلاسيك وماتيريال بس
    val order = listOf(CLASSIC, MATERIAL, NEO)
    /** «الجديد»: كل تعديل شكل جديد يتحط ورا الشرط ده. «القديم» (كلاسيك/ماتيريال) ماينلمسش */
    fun isNeo(): Boolean = cur() == NEO
    fun label(d: String): String = when (d) { MATERIAL -> "ماتيريال"; NEO -> "نيو"; else -> "كلاسيك" }
    /** (v1248) التصميم الحالي: كلاسيك (القديم · الافتراضي) · فانيلا (الجديد) · ماتيريال (Material You). ui_new القديم بيتحوّل لفانيلا · (v1595) مودرن: تصميم رابع بلوحات علي المرجعية (كحلي/لافندر) */
    fun cur(): String = try { val s = Cfg.str("ui_design", ""); if (s == MATERIAL || s == NEO) s else CLASSIC } catch (_: Throwable) { CLASSIC }   // (v1682) أي قيمة قديمة (فانيلا/مودرن) = كلاسيك، من غير انهيار
    /** هيكل الواجهة الجديدة (كارت كمّل المشاهدة، شاشة التحديث…) شغّال في فانيلا وماتيريال؛ كلاسيك متلمسش */
    fun isNew(): Boolean = cur() == MATERIAL
    fun isMaterial(): Boolean = cur() == MATERIAL
    /** كل تصميم له وضع فاتح/داكن/نظام خاص بيه: وقت التبديل بنحفظ وضع القديم ونرجّع وضع الجديد (لو اتحفظ قبل كده) */
    fun set(ctx: android.content.Context, d: String) {
        val old = cur(); if (old == d) return
        try { Cfg.put("mode_" + old, com.tttt.subtitler.mtui.ThemeMode.peek(ctx).toString()) } catch (_: Throwable) {}
        Cfg.put("ui_design", d)
        com.jhaiian.clint.ui.joyNeo = d == NEO
        try { Cfg.str("mode_" + d, "").toIntOrNull()?.let { com.tttt.subtitler.mtui.ThemeMode.set(ctx, it) } } catch (_: Throwable) {}
    }
    fun next(): String = order[(order.indexOf(cur()) + 1) % order.size]
    /** (v1250) ألوان مميّزة (بدون أخضر): اسم · فاتح · داكن */
    // (v2292 — طلب علي) ٨ ألوان متباعدة من غير تكرار
    val accents: List<Triple<String, Int, Int>> = listOf(
        Triple("مرجاني", 0xFFC4533B.toInt(), 0xFFE8836B.toInt()),
        Triple("عنبري", 0xFFA86F0C.toInt(), 0xFFE5A93C.toInt()),
        Triple("ليموني", 0xFF6F7A14.toInt(), 0xFFC5CF5A.toInt()),
        Triple("نعناعي", 0xFF17805B.toInt(), 0xFF5FC9A0.toInt()),
        Triple("سماوي", 0xFF14708F.toInt(), 0xFF59B7D9.toInt()),
        Triple("لافندر", 0xFF6656B8.toInt(), 0xFFA99BE0.toInt()),
        Triple("وردي", 0xFFAD3F73.toInt(), 0xFFE084AC.toInt()),
        Triple("كريمي", 0xFF8B6B50.toInt(), 0xFFE9D9BE.toInt()))
    /** 0 = لون التصميم الافتراضي · 1.. = من accents (كلاسيك مالوش لون مختار) */
    fun accIdx(): Int = try { if (!isNew()) 0 else (Cfg.str("acc_" + cur(), "").toIntOrNull() ?: 0).coerceIn(0, accents.size) } catch (_: Throwable) { 0 }
    fun hasAccent(): Boolean = accIdx() > 0
    /** (v1250) صفحة التصميم: التصاميم التلاتة + فاتح/داكن/تلقائي + لون مميّز للتصميم المختار. التغييرات بتتحفظ وبتتطبّق بزرار «تطبيق» أو بقفل الصفحة */
    fun pick(act: android.app.Activity) {
        val ui = Ui(act, Themes.current()); val th = ui.th
        val root = android.widget.LinearLayout(act).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(ui.dp(14), ui.dp(6), ui.dp(14), ui.dp(6)); layoutDirection = com.tttt.subtitler.I18n.pageDir }
        var dirty = false
        val neo = isNeo() && !TvFocus.onCtx(act)
        fun pill(t: String, on: Boolean, col: Int, click: () -> Unit): android.view.View = ui.text(t, 13f, if (on) 0xFFFFFFFF.toInt() else th.text, true).apply {
            gravity = android.view.Gravity.CENTER; setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9))
            background = ui.box(if (on) col else th.card, if (on) col else th.border, 14, 1)
            if (neo) {
                minHeight = ui.dp(50); isFocusable = true
                if (!on) background = JbUi.surface(th, ui.dp(16).toFloat(), act.resources.displayMetrics.density)
            }
            setOnClickListener { click() }
        }
        fun row(vararg v: android.view.View): android.widget.LinearLayout = android.widget.LinearLayout(act).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            for (x in v) addView(x, android.widget.LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)) })
        }
        fun build() {
            root.removeAllViews()
            val pri = th.primary
            root.addView(ui.text("التصميم", 12f, th.muted, true))
            fun head(t: String) = root.addView(ui.text(t, 12f, th.muted, true).apply { setPadding(0, ui.dp(6), 0, 0) })
            fun choice(d: String): android.view.View {
                val go = { set(act, d); dirty = true; build() }
                if (!neo) return pill(label(d), cur() == d, pri) { go() }
                val about = when (d) { NEO -> "كروت ولوحات من تحت"; MATERIAL -> "Material You"; else -> "الشكل الافتراضي" }
                return JbUi.row(act, ui, th, (if (cur() == d) "✓ " else "") + label(d), about, cur() == d) { go() }
            }
            head("القديم")
            root.addView(row(choice(MATERIAL))); root.addView(row(choice(CLASSIC)))
            head("الجديد")
            root.addView(row(choice(NEO)))
            root.addView(ui.text("الوضع", 12f, th.muted, true).apply { setPadding(0, ui.dp(10), 0, 0) })
            val m = com.tttt.subtitler.mtui.ThemeMode.peek(act)
            root.addView(row(
                pill("☀️ فاتح", m == com.tttt.subtitler.mtui.ThemeMode.LIGHT, pri) { com.tttt.subtitler.mtui.ThemeMode.set(act, com.tttt.subtitler.mtui.ThemeMode.LIGHT); dirty = true; build() },
                pill("🌙 داكن", m == com.tttt.subtitler.mtui.ThemeMode.DARK, pri) { com.tttt.subtitler.mtui.ThemeMode.set(act, com.tttt.subtitler.mtui.ThemeMode.DARK); dirty = true; build() },
                pill("⚙ تلقائي", m != com.tttt.subtitler.mtui.ThemeMode.LIGHT && m != com.tttt.subtitler.mtui.ThemeMode.DARK, pri) { com.tttt.subtitler.mtui.ThemeMode.set(act, com.tttt.subtitler.mtui.ThemeMode.SYSTEM); dirty = true; build() }))
            if (isNew()) {
                root.addView(ui.text("اللون المميّز لـ" + label(cur()), 12f, th.muted, true).apply { setPadding(0, ui.dp(10), 0, 0) })
                val night = MeeRes.night(act)
                val cells = ArrayList<android.view.View>()
                cells.add(pill("الأصلي", accIdx() == 0, pri) { Cfg.put("acc_" + cur(), "0"); Themes.pushAccentToBrowser(act, 0, 0); dirty = true; build() })
                accents.forEachIndexed { k, a ->
                    val c = if (night) a.third else a.second
                    cells.add(pill(a.first, accIdx() == k + 1, c) { Cfg.put("acc_" + cur(), (k + 1).toString()); Themes.pushAccentToBrowser(act, a.second, a.third); dirty = true; build() })
                }
                cells.chunked(3).forEach { ch -> root.addView(row(*(if (neo) ch else ch + List(3 - ch.size) { android.view.View(act) }).toTypedArray())) }
            }
        }
        build()
        GAlert(act).setTitle("🎨 تصميم التطبيق").setView(android.widget.ScrollView(act).apply { addView(root) })
            .setPositiveButton("تطبيق") { _, _ -> try { act.recreate() } catch (e: Throwable) { LogStore.err("Design:apply", e) } }
            .setNegativeButton("إغلاق") { _, _ -> if (dirty) try { act.recreate() } catch (_: Throwable) {} }
            .setOnCancelListener { if (dirty) try { act.recreate() } catch (_: Throwable) {} }.show()
    }
    private fun al(c: Int, a: Int): Int = (a shl 24) or (c and 0x00FFFFFF)
    /** اللون المميّز الأول (فانيلا: نعناعي · ماتيريال: primary بتاع الثيم) بشفافية a (0..255) */
    fun mint(a: Int): Int = if (isMaterial() || hasAccent()) al(Themes.current().primary, a) else al(JT.CHAMP, a)   // (v1869) كان بنفسجي 0x8B7CFF — بقى شامبين
    fun violet(a: Int): Int = if (isMaterial() || hasAccent()) al(Themes.current().accent, a) else al(JT.CREAM, a)   // (v1869) كريمي
}

object Themes {
    @Volatile private var cached: Theme? = null
    @Volatile private var cachedNight = -1
    @Volatile private var cachedNew = ""

    /** تركيب لون شفاف فوق خلفية → لون معتم (كارت/حد MeeTube شفافين، وJoyboy محتاج لون صلب) */
    private fun over(c: Int, bg: Int): Int {
        val a = android.graphics.Color.alpha(c) / 255f
        fun m(x: Int, y: Int) = (x * a + y * (1f - a)).toInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(m(android.graphics.Color.red(c), android.graphics.Color.red(bg)),
            m(android.graphics.Color.green(c), android.graphics.Color.green(bg)), m(android.graphics.Color.blue(c), android.graphics.Color.blue(bg)))
    }

    /** (v1248) ماتيريال: ألوان Material You (M3). أندرويد 12+ بياخد الـaccent/السطوح من خلفية الجهاز (ألوان النظام)، وغير كده الألوان الأساسية الثابتة لـM3 (بنفسجي) */
    /** الثيم الحالي = ألوان MeeTube للجانب المختار في إعداداته */
    fun current(): Theme {
        val night = MeeRes.night()
        val n = if (night) 1 else 0
        val dsg = Design.cur(); val isNew = dsg != Design.CLASSIC
        val ovL = browserAccent(true); val ovD = browserAccent(false)   // (v1946) لون التمييز المختار من محرك ثيمات المتصفح
        val ovKey = "/" + ovL + "/" + ovD
        cached?.let { if (cachedNight == n && cachedNew == dsg + Design.accIdx() + ovKey) return it }
        // (v1205) هوية «Vanilla Studio»: فاتح = Vanilla/Latte/Mocha/Espresso · داكن = AMOLED أسود حقيقي بسطوح رمادية محايدة (v1216، بدل البني) + لمسة Latte.
        // الجانب (فاتح/داكن) لسه من إعداد MeeTube؛ الألوان بس هي اللي بقت دافية.
        val c = { h: Long -> (0xFF000000L or h).toInt() }
        // (v1869 — هوية علي الواحدة) أسود AMOLED + أسطح فحمية + كريمي/شامبين، في كل الأوضاع (كلاسيك وماتيريال)
        val t = if (night) Theme(if (dsg == Design.MATERIAL) "material_dark" else "joy_dark", if (dsg == Design.MATERIAL) "ماتيريال داكن" else "Joyboy داكن",
            JT.BG, JT.SURF1, JT.SURF2, JT.DIVIDER,
            JT.CREAM, JT.CHAMP, JT.TEXT, JT.TEXT2, JT.DANGER, JT.SUCCESS)
        else Theme("vanilla_light", "Vanilla فاتح",
            c(0xF5F0E7), c(0xFBF8F2), c(0xFFFDF9), c(0xE6D8C5), c(0x8B6B50), c(0x6F6052), c(0x29241F), c(0x6F6052), c(0xB3503F), c(0x3E8E55))
        val ai = Design.accIdx()
        val t2 = if (ai > 0) {
            val a = Design.accents[ai - 1]; val pri = if (night) a.third else a.second
            val hsv = FloatArray(3); android.graphics.Color.colorToHSV(pri, hsv); hsv[0] = (hsv[0] + 25f) % 360f
            Theme(t.id, t.name, t.bg, t.surface, t.card, t.border, pri, android.graphics.Color.HSVToColor(hsv), t.text, t.muted, t.danger, t.success)
        } else t
        val ov = if (night) ovD else ovL
        val t3 = if (ov != 0) {
            val hsv = FloatArray(3); android.graphics.Color.colorToHSV(ov, hsv); hsv[0] = (hsv[0] + 25f) % 360f
            Theme(t2.id, t2.name, t2.bg, t2.surface, t2.card, t2.border, ov, android.graphics.Color.HSVToColor(hsv), t2.text, t2.muted, t2.danger, t2.success)
        } else t2
        cached = t3; cachedNight = n; cachedNew = dsg + ai + ovKey
        return t3
    }

    /** (v1946) لون التمييز المختار من محرك ثيمات المتصفح (0 = الأصلي) — فاتح/داكن. بيأثر على البرنامج كله */
    fun browserAccent(light: Boolean): Int = try { Cfg.str(if (light) "joy_acc_l" else "joy_acc_d", "").toIntOrNull() ?: 0 } catch (_: Throwable) { 0 }
    fun setBrowserAccent(l: Int, d: Int) { try { Cfg.put("joy_acc_l", l.toString()); Cfg.put("joy_acc_d", d.toString()); cached = null } catch (_: Throwable) {} }
    /** (v1946) اختيار لون من «تصميم التطبيق»: نفس اللون في المتصفح (الأكسنت joyboy بلون البرنامج) */
    fun pushAccentToBrowser(ctx: android.content.Context, l: Int, d: Int) {
        try {
            setBrowserAccent(l, d)
            ctx.getSharedPreferences(ctx.packageName + "_preferences", android.content.Context.MODE_PRIVATE).edit().putString("accent_color", "joyboy").commit()
        } catch (_: Throwable) {}
    }

    /** (v907) أي id بيرجّع ثيم MeeTube الحالي — الثيمات المتعددة اتمسحت (الدالة باقية عشان الاستدعاءات القديمة تفضل شغّالة) */
    @Suppress("UNUSED_PARAMETER")
    fun byId(id: String?): Theme = current()

    /** (v907) ثيم واحد بس */
    val all: List<Theme> get() = listOf(current())

}
