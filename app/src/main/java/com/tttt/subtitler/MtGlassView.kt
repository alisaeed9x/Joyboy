package com.tttt.subtitler

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.widget.AbsListView
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import java.util.WeakHashMap
import kotlin.math.min

/**
 * (v906) مصدر واحد للزجاج: الشريط السفلي بقى بيستخدم كلاسات MeeTube الأصلية (GlassView · GlassSource · NavLens من مودول :mobile)
 * بدل نسختنا المنقولة (MtGlassView/MtGlassSource/MtLens اللي فضلت للأماكن التانية). فبلور 8dp + تشبّع 1.5× + حبيبات + انكسار (أندرويد 13+)
 * + حافة لامعة + العدسة — كلها من نفس الكود اللي في شريط MeeTube، ولونه من meetube_glass_tint.
 */
class JoyGlassSource(ctx: Context) : com.tttt.subtitler.mtui.GlassSource(ctx) {
    /** الخلفية المتحركة (MtAurora) اللي الزجاج لازم يبلّرها لما الصفحة نفسها شفافة — GlassView بيسأل المصدر عن getBackground() */
    var ground: android.graphics.drawable.Drawable? = null
    override fun getBackground(): android.graphics.drawable.Drawable? {
        val g = ground ?: return super.getBackground()
        g.setBounds(0, 0, width, height)
        return g
    }
}

object MeeGlass {
    /** سياق بنفس فاتح/داكن ثيم Joyboy الحالي: ألوان MeeTube (values / values-night) تتحلّ على الثيم مش على إعداد النظام */
    fun ctx(act: Activity, th: Theme): Context {
        val cfg = android.content.res.Configuration(act.resources.configuration)
        cfg.uiMode = (cfg.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (th.isLight) android.content.res.Configuration.UI_MODE_NIGHT_NO else android.content.res.Configuration.UI_MODE_NIGHT_YES)
        val w = android.view.ContextThemeWrapper(act, 0)
        w.applyOverrideConfiguration(cfg)
        return w
    }

    /** كبسولة الشريط الزجاجية بنفس مقاسات mobile_nav_glass في MeeTube (استدارة 34 · حشو 6 · ظل 6 · tint = meetube_glass_tint) — layout/joy_nav_glass.xml */
    fun bar(act: Activity, th: Theme): com.tttt.subtitler.mtui.GlassView =
        android.view.LayoutInflater.from(ctx(act, th)).inflate(R.layout.joy_nav_glass, null) as com.tttt.subtitler.mtui.GlassView

    fun lens(act: Activity, th: Theme): com.tttt.subtitler.mtui.NavLens =
        com.tttt.subtitler.mtui.NavLens(ctx(act, th), null).apply { visibility = View.GONE; elevation = 8f * act.resources.displayMetrics.density }
}

/** (v895) الشريط السفلي العايم فوق المحتوى (موبايل بس): المصدر = الصفحات، والزجاج = الشريط + شريط ميديا */
object MtFloat {
    private val padded = WeakHashMap<View, Int>()
    private val sources = WeakHashMap<Activity, JoyGlassSource>()
    private val bars = WeakHashMap<Activity, View>()
    private val roots = WeakHashMap<Activity, FrameLayout>()
    private val pendingRail = WeakHashMap<Activity, Pair<View, FrameLayout.LayoutParams>>()
    private val pendingRailGlass = WeakHashMap<Activity, com.tttt.subtitler.mtui.GlassView>()
    private const val RAIL_TAG = "joy_yt_rail"
    /** (v1364) ريل يوتيوب (الرئيسية · الاشتراكات · أنا) بيطلع بره مصدر الزجاج على جذر الصفحة، فتقدر كبسولته تبقى GlassView على نفس المصدر بتاع الشريط السفلي = نفس البلور والشفافية حرفيًا (بطلب علي). لما كان جوه المصدر البلور كان بيكرش (v1333) ففضل تنت بس. */
    fun hoistRail(act: Activity, v: View, lp: FrameLayout.LayoutParams, glass: com.tttt.subtitler.mtui.GlassView?): Boolean {
        val root = roots[act]
        if (root == null) { pendingRail[act] = v to lp; if (glass != null) pendingRailGlass[act] = glass; return true }
        attachRail(act, v, lp, glass)
        return true
    }
    private fun attachRail(act: Activity, v: View, lp: FrameLayout.LayoutParams, glass: com.tttt.subtitler.mtui.GlassView?) {
        val root = roots[act] ?: return
        (v.parent as? ViewGroup)?.removeView(v)
        root.findViewWithTag<View>(RAIL_TAG)?.let { old -> if (old !== v) root.removeView(old) }
        v.tag = RAIL_TAG
        root.addView(v, lp)
        try { glass?.setSource(sources[act]) } catch (_: Throwable) {}
    }
    /** (v910) الشريط السفلي الزجاجي العايم بتاع الشاشة دي (لو فيه) — عشان الأزرار العايمة (⚙️ الصفحة...) تقعد فوقه بالظبط */
    fun barOf(act: Activity): View? = bars[act]
    /** الارتفاع اللي الشريط بياخده من تحت الشاشة (ارتفاعه + هامشه التحتاني)؛ 0 لو مفيش شريط عايم */
    fun barTop(act: Activity): Int {
        val b = bars[act] ?: return 0
        if (b.height <= 0 || b.visibility == View.GONE) return 0
        return b.height + ((b.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0)
    }
    /** (v1868 — بطلب علي) المكان الوحيد لحساب ارتفاع الكروم السفلي العايم: كبسولة فيديوهات/موسيقى + الشريط السفلي + هامشهم + كبسولة ⚙️.
     *  كل حاجة بتقعد فوق الكروم بتقرأ من هنا: حشو كل الليستات (padScrollers) · المكتبة (LibraryUi.bottomInset) · كبسولة المشغّل الصغيرة في الموسيقى.
     *  0 = مفيش شريط عايم (الشريط بيبقى صف في التخطيط والمحتوى مش بيتغطّى). */
    fun chromeBottom(act: Activity): Int {
        val wrap = bars[act] ?: return 0
        if (wrap.height <= 0 || wrap.visibility == View.GONE) return 0
        val d = act.resources.displayMetrics.density
        val gap = (12 * d).toInt()      // نفس هامش wrap التحتاني في build()
        val extra = (4 * d).toInt()     // نفس الـ4dp اللي في pad()
        return wrap.height + gap + extra + PageGear.floatPad(act)
    }
    /** (v910) أي View متعلّم بالتاج ده (FAB عايم جوه الصفحة) بيتزحزح لفوق بارتفاع الشريط عشان ما يستخباش وراه */
    const val LIFT_TAG = "joy_lift_above_bar"
    /** (v1868) ليستة بتحسب حشوتها السفلية بنفسها من chromeBottom (المكتبة) — padScrollers ما يلمسهاش عشان مايتضاعفش الحشو */
    const val PAD_OWN = "joy_pad_own"
    private fun liftFabs(v: View, b: Int) {
        if (v.tag == LIFT_TAG) v.translationY = -b.toFloat()
        if (v is ViewGroup) for (i in 0 until v.childCount) liftFabs(v.getChildAt(i), b)
    }
    /** (v909) مصدر الزجاج (GlassSource) بتاع شاشة الأكتيفيتي دي — عشان الدوك العايم يبلّر الصفحة اللي تحته بـGlassDrawable بتاع MeeTube */
    fun sourceFor(act: Activity): JoyGlassSource? = sources[act]

    /** بيزوّد padding سفلي لكل سكرول/قايمة عشان آخر عنصر يطلع فوق الشريط والمحتوى يعدّي تحته (clipToPadding=false) */
    private fun padScrollers(v: View, bottom: Int) {
        if (v is ViewGroup) {
            val cn = v.javaClass.name
            val vertScroll = v !is HorizontalScrollView && v.tag != PAD_OWN && (v is AbsListView || v is android.widget.ScrollView || cn.endsWith("ScrollView") || cn.endsWith("RecyclerView"))   // (v924) + ScrollView الأصلي (MaxHeightScroll بتاع الإعدادات اسمه مش بينتهي بـScrollView فكان الحشو بيفوّته)   // (v922) + RecyclerView   // (v1868) الليستات اللي بتحسب حشوتها بنفسها بتتخطى
            if (vertScroll) {
                val old0 = padded[v] ?: 0
                val old = if (v.paddingBottom >= old0) old0 else 0   // (v922) الصفحة رجّعت الحشو لنفسها (setPadding) = نعيده من الأول
                if (old != bottom || old0 != bottom) {
                    v.clipToPadding = false
                    v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, v.paddingBottom - old + bottom)
                    padded[v] = bottom
                }
            }
            for (i in 0 until v.childCount) padScrollers(v.getChildAt(i), bottom)
        }
    }

    /** (v900) الشريط العايم متاح؟ موبايل بس (مش تابلت/تلفزيون) وأندرويد 12+ — نفس شرط الشاشة الرئيسية */
    fun eligible(act: Activity): Boolean = try { MtGlass.on() && !DeviceUi.isTablet(act) && !DeviceUi.isTv(act) && Build.VERSION.SDK_INT >= 31 } catch (_: Throwable) { false }

    /** نفس كبسولة الشريط العايمة لأي شاشة برّه Main (المتصفح · السجل): زجاج بنفس اللون والهوامش، من غير بلور حي. */
    fun capsule(act: Activity, th: Theme, ui: Ui, nav: BottomNav): FrameLayout {
        nav.floatGlass()
        val bar = MeeGlass.bar(act, th)
        bar.addView(nav.view, FrameLayout.LayoutParams(-1, -2))
        return FrameLayout(act).apply {
            clipToPadding = false
            setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(12))
            addView(bar, FrameLayout.LayoutParams(-1, -2))
        }
    }

    fun attach(act: Activity, th: Theme, ui: Ui, shell: LinearLayout, paneWrap: View, nav: BottomNav, msw: MediaSwitch?) {
        shell.addView(build(act, th, ui, paneWrap, nav, msw), LinearLayout.LayoutParams(-1, 0, 1f))
    }

    /** (v900) يبني صفحة كاملة = المحتوى + الشريط السفلي العايم الزجاجي (نفس شريط صفحة الميديا). reserve=true: المحتوى مايتغطّاش تحت الشريط (للمتصفح — WebView مش سكرول عادي) */
    fun build(act: Activity, th: Theme, ui: Ui, paneWrap: View, nav: BottomNav, msw: MediaSwitch?, reserve: Boolean = false, onReserve: ((Int) -> Unit)? = null): FrameLayout {
        val d = act.resources.displayMetrics.density
        val fl = FrameLayout(act)
        val skin = MtSkin.on()   // (v897) الخلفية المتحركة في الـwindow — الصفحة شفافة، والشريط بيبلّر نسخة منها
        val src = JoyGlassSource(act).apply { if (!skin) setBackgroundColor(th.bg) }
        sources[act] = src
        roots[act] = fl
        // (v923) الرعشة في المتصفح: الزجاج كان بيسجّل الـWebView كلها في RenderNode ويرسمها مرتين كل فريم (مرة للشاشة ومرة للبلور) فالصفحة بترتعش.
        // في المتصفح (reserve) الـWebView بتترسم مباشرة على النافذة والشريط بياخد لون الزجاج من غير بلور حي.
        if (reserve) src.setSampling(false)
        src.addView(paneWrap, FrameLayout.LayoutParams(-1, -1))
        fl.addView(src, FrameLayout.LayoutParams(-1, -1))
        nav.floatGlass()
        val bar = MeeGlass.bar(act, th)   // (v906) GlassView بتاع MeeTube الأصلي
        bar.setSource(src)
        // (v922) زرارين فيديوهات/موسيقى كانوا جوه نفس كبسولة الشريط فكل أنيميشن (عدسة/اهتزاز/ضغطة) كان بيجري عليهم ويتقل — دلوقتي كبسولة زجاجية لوحدها فوق الشريط، من غير أي أنيميشن للشريط
        var mswBar: com.tttt.subtitler.mtui.GlassView? = null
        if (msw != null) {
            val mb = MeeGlass.bar(act, th)
            mb.setSource(src)
            msw.view.setBackgroundColor(0)
            mb.addView(msw.view, FrameLayout.LayoutParams(-1, -2))
            msw.host = mb   // ظهور/اختفاء الكبسولة بيتبع ظهور الزرارين
            mb.visibility = msw.view.visibility
            mswBar = mb
        }
        val wrap = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        if (mswBar != null) wrap.addView(mswBar, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
        wrap.addView(bar, LinearLayout.LayoutParams(-1, -2))
        // (v927) المتصفح: الشريط بنفس شفافية باقي التبويبات (اتشالت الخلفية شبه المعتمة اللي كانت مضافة هنا)
        // if (reserve) wrap.background = ...   // (v923) من غير بلور: خلفية شبه معتمة عشان الصفحة ما تبانش تحت الأزرار
        bars[act] = wrap   // الارتفاع الكلي (كبسولة الميديا + الشريط) — PageSettings/⚙️ بتقعد فوقه كله
        if (skin) {
            val groundAurora = MtSkin.aurora(act, th)
            src.ground = groundAurora
            groundAurora.addHost(bar)
            mswBar?.let { groundAurora.addHost(it) }
            if (MtSkin.animated(act)) groundAurora.start()
            bar.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { if (MtSkin.animated(act)) groundAurora.start() }
                override fun onViewDetachedFromWindow(v: View) { groundAurora.stop() }
            })
        }
        bar.addView(nav.view, FrameLayout.LayoutParams(-1, -2))
        val gap = ui.dp(12)   // (v906) نفس هوامش MeeTube: 16 جنب · 12 تحت
        fl.addView(wrap, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(ui.dp(16), 0, ui.dp(16), gap) })
        // (v922) العدسة والاهتزاز كانوا سبب اللاج الرهيب (بلور حي + ريندر لكل فريم فوق الصفحة كلها): اتقفلوا افتراضيًا. الانزلاقة + قفزة الأيقونة بس.
        // لو عايزهم تاني: Cfg glass_lens / glass_jiggle = true.
        val lensOn = Cfg.bool("glass_lens", false) && com.tttt.subtitler.mtui.NavLens.enabled(act)
        if (lensOn) {
            val lens = MeeGlass.lens(act, th)
            fl.addView(lens, FrameLayout.LayoutParams(ui.dp(1), ui.dp(1), Gravity.TOP or Gravity.START))
            nav.lensHook = { from, to, settled ->
                val fx = com.tttt.subtitler.mtui.NavLens.centreInBar(from, bar); val tx = com.tttt.subtitler.mtui.NavLens.centreInBar(to, bar)
                if (Cfg.bool("glass_jiggle", false) && !Cfg.bool("reduce_motion", false)) com.tttt.subtitler.mtui.NavLens.jiggle(bar, if (tx > fx) 1 else -1)   // (v1409) تقليل الحركة بيقفل الاهتزاز
                if (com.tttt.subtitler.mtui.NavLens.supported(act)) { lens.play(bar, from, to, Runnable { settled() }); true } else false
            }
        } else {
            nav.lensHook = null
        }
        var scheduled = false
        fun pad() {
            // (v1597 — بطلب علي) كان بيرجع من غير حاجة لو الارتفاع لسه 0 ← لو مفيش layout تاني حصل الصفحة بتفضل من غير حشو؛ دلوقتي بيعيد جدولة نفسه
            if (wrap.height <= 0) { if (!scheduled) { scheduled = true; fl.postDelayed({ pad() }, 50L) }; return }
            scheduled = false
            val b = chromeBottom(act)   // (v1868) حساب واحد للكروم كله (نفس اللي بتقراه المكتبة والكبسولة الصغيرة) · (v1473) + كبسولة ⚙️ العايمة
            // (v910) reserve (المتصفح): ما بنحطّش حشو أسفل الصفحة (كان بيعمل شريط أبيض ورا الشريط الزجاجي فالبلور مابيبانش) — الصفحة بتكمّل تحت الشريط والزجاج بيبلّرها، والمتصفح بيرفع أزراره بنفسه عن طريق onReserve
            if (reserve) onReserve?.invoke(b)
            else padScrollers(paneWrap, b)
            liftFabs(paneWrap, b)
        }
        // (v1597 — بطلب علي) إصلاح قفزة الميديا: الحشو ورفع الـFAB كانوا بيتطبقوا بعد 200ms من أول layout ← الكونتينر والفاب بيفتحوا واطيين ومرة واحدة يطلعوا (بعد الرجوع من «المزيد» أو أي تبويب). دلوقتي: أول تطبيق في نفس الفريم (pre-draw)، والتغيّرات اللاحقة فورية طالما الارتفاع معروف
        fl.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (wrap.height > 0) { try { fl.viewTreeObserver.removeOnPreDrawListener(this) } catch (_: Throwable) {}; pad() }
                return true
            }
        })
        fl.viewTreeObserver.addOnGlobalLayoutListener { if (!scheduled) { scheduled = true; if (wrap.height > 0) fl.post { pad() } else fl.postDelayed({ pad() }, 50L) } }
        pendingRail.remove(act)?.let { (v, lp) -> attachRail(act, v, lp, pendingRailGlass.remove(act)) }
        return fl
    }
}
