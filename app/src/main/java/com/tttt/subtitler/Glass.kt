package com.tttt.subtitler

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** أدوات الشكل الزجاجي (Glass UI) + أنيميشن الضغط — موحّدة لكل الشاشات */
object Glass {
    fun theme(): Theme = Themes.current()   // (v907) المصدر الوحيد = ثيم MeeTube

    fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a shl 24)

    fun blend(a: Int, b: Int, t: Float): Int {
        fun m(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return Color.argb(m(Color.alpha(a), Color.alpha(b)), m(Color.red(a), Color.red(b)), m(Color.green(a), Color.green(b)), m(Color.blue(a), Color.blue(b)))
    }

    /** كارت زجاجي: تدرّج خفيف من فوق لتحت + حد. الفاتح بيميل لون الثيم، الغامق بيلمّع من فوق */
    fun drawable(th: Theme, radiusPx: Float, strokePx: Int, stroke: Int, a: Int = 255): GradientDrawable {
        if (JoyApp.inst?.let { IosKit.on(it) } == true) return GradientDrawable().apply { setColor(alpha(th.card, a)); cornerRadius = radiusPx; if (stroke != th.border) setStroke(strokePx, stroke) else if (th.card == th.bg) setStroke(1, stroke) }   // (v2253)
        if (MtGlass.on() && MtSkin.on() && a >= 0xE0) return MtGlass.glassCard(th, radiusPx, Resources.getSystem().displayMetrics.density)   // (v897) زجاج شفاف فوق الخلفية المتحركة
        if (MtGlass.on()) return MtGlass.shapePx(alpha(th.card, a), if (stroke == th.border) MtGlass.stroke(th) else stroke, radiusPx, if (stroke == th.border) MtGlass.hair(Resources.getSystem().displayMetrics.density) else maxOf(1, strokePx))   // (v893) زجاج MeeTube
        val cols = if (th.isLight) intArrayOf(alpha(th.card, a), alpha(blend(th.card, th.primary, 0.05f), a))
        else intArrayOf(alpha(blend(th.card, Color.WHITE, 0.08f), a), alpha(th.card, a))
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, cols).apply { cornerRadius = radiusPx; setStroke(strokePx, stroke) }
    }

    /** زرار أساسي بتدرّج لون الثيم */
    fun primaryFill(th: Theme, radiusPx: Float): GradientDrawable =
        if (JoyApp.inst?.let { IosKit.on(it) } == true) GradientDrawable().apply { setColor(th.primary); cornerRadius = radiusPx }   // (v2253)
        else if (MtGlass.on()) MtGlass.primary(th, radiusPx * 2f)   // (v893) كبسولة بلمعة
        else GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(th.primary, blend(th.primary, Color.BLACK, 0.22f))).apply { cornerRadius = radiusPx }

    /** كل النوافذ المنبثقة نوع واحد: سطح iOS مصمت (GlassPanel). التلفزيون فاضل كارت صلب */
    fun restyle(v: View) {
        var t: View = v
        var deep = 0
        while (t.background == null && t is ViewGroup && t.childCount == 1 && deep < 3) { t = t.getChildAt(0); deep++ }
        val bg = t.background as? GradientDrawable ?: return
        var radii: FloatArray? = try { bg.cornerRadii } catch (_: Throwable) { null }
        if (radii == null) { val r = try { bg.cornerRadius } catch (_: Throwable) { 0f }; if (r >= 1f) radii = FloatArray(8) { r } }
        val rr = radii ?: return
        if (rr.none { it >= 1f }) return
        val th = theme(); val d = t.resources.displayMetrics.density
        if (!TvFocus.onCtx(t.context)) { t.background = GlassPanel.surface(FloatArray(8) { minOf(rr[it], 14 * d) }); return }
        t.background = GradientDrawable().apply {
            setColor(th.card or 0xFF000000.toInt()); cornerRadii = rr
            setStroke(maxOf(1, d.toInt()), if (th.isLight) th.border else alpha(Color.WHITE, 0x24))
        }
    }

    /** (v2002) أي Dialog عادي بياخد نفس حركة دخول/خروج النوافذ الموحّدة (JoyPopupAnim) */
    fun unify(d: Dialog) { try { d.window?.setWindowAnimations(R.style.JoyPopupAnim) } catch (_: Throwable) {} }

    /** (v2000) تعتيم بس — من غير بلور للخلفية (طلب علي: كل حاجة من غير بلور) */
    fun styleWindow(d: Dialog, windowBlur: Boolean = true) {
        val w = d.window ?: return
        try { w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); w.setDimAmount(0.40f) } catch (_: Throwable) {}
    }

    private fun content(d: Dialog): View? = d.window?.decorView?.findViewById(android.R.id.content)

    /** (v910) نافذة الأكتيفيتي اللي الشيت فوقها — الصفحة اللي SheetGlass (MeeTube) بيبلّرها */
    fun hostWindowOf(ctx: Context?): Window? {
        var x: Context? = ctx
        while (x is android.content.ContextWrapper) { if (x is android.app.Activity) return x.window; x = x.baseContext }
        return null
    }

    /** (v910) بلور MeeTube الحقيقي (SheetGlass.frost: نسخة مبلّرة من الصفحة اللي تحت + tint + حافة) لأي شيت Dialog عادي (مش GDialog). target = اللوح اللي بيتبلّر */
    fun frostSheet(d: Dialog, target: View, cornerPx: Float, tint: Int = 0) {   // (v915) tint: 0 = لون الشيت الافتراضي · غير كده = لون زجاج مخصوص (زجاج الشريط)
        if (Build.VERSION.SDK_INT >= 0) return   // (v2000) بلور الشيتات اتلغى
        try {
            val host = hostWindowOf(d.context) ?: return
            if (tint != 0) com.tttt.subtitler.mtui.SheetGlass.frost(target, host, cornerPx, tint)
            else com.tttt.subtitler.mtui.SheetGlass.frost(target, host, cornerPx)
        } catch (_: Throwable) {}
    }

    /** (v2000) حركة واحدة لكل النوافذ المنبثقة: فيد + تكبير من 0.94 (180ms) — من غير انزلاق ولا اختلاف بين شيت ودايلوج */
    fun enter(d: Dialog) {
        val c = content(d) ?: return
        c.animate().cancel()
        c.alpha = 0f; c.scaleX = 0.82f; c.scaleY = 0.82f; c.translationY = 0f
        c.post {
            if (JoyFx.tapX >= 0 && c.width > 0) {
                val at = IntArray(2); c.getLocationOnScreen(at)
                c.pivotX = (JoyFx.tapX - at[0]).toFloat().coerceIn(0f, c.width.toFloat())
                c.pivotY = (JoyFx.tapY - at[1]).toFloat().coerceIn(0f, c.height.toFloat())
            }
        }
        c.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Skins.dur(340L)).setInterpolator(Motion.BOUNCE).start()   // (v2037) ارتداد موحّد
    }

    fun exit(d: Dialog, done: () -> Unit) {
        val c = content(d)
        if (c == null) { done(); return }
        c.animate().cancel()
        c.animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setDuration(Skins.dur(180L)).setInterpolator(Motion.BOUNCE_CLOSE).withEndAction { done() }.start()
    }

    /** دخول وخروج اللوح اللي من تحت */
    fun slideIn(d: Dialog) {
        val c = content(d) ?: return
        c.animate().cancel()
        c.alpha = 1f; c.scaleX = 1f; c.scaleY = 1f
        c.translationY = c.resources.displayMetrics.heightPixels * 0.6f
        c.animate().translationY(0f).setDuration(Skins.dur(380L)).setInterpolator(android.view.animation.PathInterpolator(0.3f, 0f, 0.2f, 1.04f)).start()
    }

    fun slideOut(d: Dialog, done: () -> Unit) {
        val c = content(d)
        if (c == null) { done(); return }
        c.animate().cancel()
        c.animate().translationY(c.height.toFloat()).setDuration(Skins.dur(180L)).withEndAction { done() }.start()
    }

    /** تأثير ضغطة: بيصغّر العنصر وهو مضغوط ويرجّعه بنطّة خفيفة. مابيعترضش الـ click */
    @Suppress("UNUSED_PARAMETER")
    fun pressable(v: View) {}   // (v2387 — طلب علي) مفيش أي حركة عند الضغط على أي زرار

    /**
     * (v1899) «أي زرار يتداس عليه يبقى ليه إحساس»: بتمشي على شجرة الشيت/الدايلوج وبتدي كل عنصر بيتداس عليه
     * نفس ضغطة التطبيق (Glass.pressable → press_3d بتاع MeeTube، أو تصغير/إرجاع لو مش زجاج).
     * بتتنده مرة واحدة وقت ما الشيت يتحط، فمفيش أي تكلفة بعد كده.
     */
    fun pressAll(v: View?) {
        if (v == null) return
        if (v is ViewGroup) {
            if (v.isClickable && v.visibility == View.VISIBLE) pressable(v)   // صف/كارت بيتداس عليه
            for (i in 0 until v.childCount) pressAll(v.getChildAt(i))
            return
        }
        if (v is android.widget.EditText || v is android.widget.Switch) return
        if (v.isClickable && v.visibility == View.VISIBLE) pressable(v)
    }

    fun hasEdit(v: View?): Boolean {
        if (v is EditText) return true
        if (v is ViewGroup) for (i in 0 until v.childCount) if (hasEdit(v.getChildAt(i))) return true
        return false
    }
}

/**
 * Dialog بتصميم التطبيق: خلفية زجاجية + بلور + أنيميشن دخول/خروج،
 * ورجوع (زرار/سويب) بيتعالج في onBackPressed — ده اللي بيشتغل مع إيماءة الرجوع (القديم setOnKeyListener ماكانش بيوصله السويب).
 * onBack بترجّع true لو استهلكت الرجوع (مثلاً رجوع خطوة جوه الإعدادات) وإلا بتتقفل النافذة.
 */
open class GDialog(ctx: Context, theme: Int = 0) : Dialog(ctx, theme) {
    companion object {
        // (v1312) الشيتات المفتوحة دلوقتي: سلايدر «الشفافية والبلر» بيحدّثها لحظيًا (خلفية + بلور نافذة + فروست)
        private val showing = java.util.concurrent.CopyOnWriteArrayList<GDialog>()
    }
    var onBack: (() -> Boolean)? = null
    private val fxTap = JoyFx.Tap()
    override fun onStart() { super.onStart(); try { I18n.watchDialog(this) } catch (_: Throwable) {} }
    var plain = false
    var sheet = false   // لوح من تحت: حركة انزلاق بدل التكبير
    private var closing = false
    private var seq = 0
    /** (v905) شيت زجاج مثلّج (SheetFrost): الـview اللي خلفيته بتتغلّف بنسخة مبلّرة من الصفحة اللي وراها + نصف قطر الركن بالـpx */
    var frostTarget: View? = null
    var frostCorner = 0f

    init { requestWindowFeature(Window.FEATURE_NO_TITLE) }

    override fun setContentView(view: View) {
        super.setContentView(view)
        if (!plain) Glass.restyle(view)
        if (!plain) try { Glass.pressAll(view) } catch (_: Throwable) {}   // (v1899) كل عنصر بيتداس عليه في الشيت ليه إحساس ضغط
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (onBack?.invoke() == true) return
        super.onBackPressed()
    }

    /** (v953) PlayerTrace: لمس جوه الشيت بيتسجّل مباشرة من هنا (من غير reflection) — بيتجاهل التكرار لو الـcallback hook سجّله */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        try { JoyFx.key(window?.currentFocus, event) } catch (_: Throwable) {}
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        try { window?.decorView?.let { fxTap.feed(it, ev) } } catch (_: Throwable) {}
        try { com.tttt.subtitler.mtui.PlayerTrace.touchWindow(window?.decorView, ev) } catch (_: Throwable) {}
        return super.dispatchTouchEvent(ev)
    }

    override fun show() {
        try { com.tttt.subtitler.mtui.PlayerTrace.mark("sheet show (" + javaClass.simpleName + ")") } catch (_: Throwable) {}   // (v953)
        seq++; closing = false
        if (!plain) Glass.styleWindow(this)
        try { TvFocus.attachWindow(context, window, Glass.theme().primary) } catch (_: Throwable) {}   // (v477 م3)
        super.show()
        showing.add(this)   // (v1312)
        try { if (sheet) Glass.slideIn(this) else Glass.enter(this) } catch (_: Throwable) {}
        try { window?.decorView?.let { d -> d.post { JoyFx.cascade(d) } } } catch (_: Throwable) {}
        try { window?.decorView?.let { IosKit.attach(it) } } catch (_: Throwable) {}   // (v2253)
        frostTarget?.let { t -> try { com.tttt.subtitler.mtui.SheetGlass.frost(t, hostWindow(), frostCorner) } catch (_: Throwable) {} }   // (v909) SheetGlass.frost الأصلي من MeeTube (بدل SheetFrost)
        // (v1807 — قرار علي ١٠:٠٩ص) تحذير داتا الموبايل يفضل فوق أي شيت/دايلوج: أي دايلوج جديد بيطلع بيرجّع التحذير فوقه تاني
        val blocked = try { MobileDataGuard.blocking(context) } catch (_: Throwable) { false }
        if (blocked) { try { LogStore.add("⛔ دايلوج فتح فوق تحذير الداتا — التحذير رجع فوق") } catch (_: Throwable) {}; try { MobileDataGuard.reassert() } catch (_: Throwable) {} }
    }

    /** (v909) نافذة الأكتيفيتي اللي الدايلوج فوقها — الصفحة اللي SheetGlass بيبلّرها */
    private fun hostWindow(): Window? {
        var x: Context? = context
        while (x is android.content.ContextWrapper) { if (x is android.app.Activity) return x.window; x = x.baseContext }
        return null
    }

    private fun realDismiss() { showing.remove(this); try { super.dismiss() } catch (_: Throwable) {} }   // (v1312)

    override fun dismiss() {
        val v = window?.decorView
        if (closing) return
        if (!isShowing || v == null || Looper.myLooper() != Looper.getMainLooper()) { realDismiss(); return }
        closing = true
        try { com.tttt.subtitler.mtui.PlayerTrace.sheetDismiss() } catch (_: Throwable) {}   // (v953) بداية أنيميشن الخروج
        val my = seq
        try {
            val end: () -> Unit = { if (closing && my == seq) { closing = false; realDismiss() } }
            if (sheet) Glass.slideOut(this, end) else Glass.exit(this, end)
        } catch (_: Throwable) { closing = false; realDismiss(); return }
        // احتياطي لو الأنيميشن اتلغى
        v.postDelayed({ if (closing && my == seq) { closing = false; realDismiss() } }, 400)
    }
}

/** بديل AlertDialog.Builder بنفس الـ API لكن بشكل زجاجي بلون الثيم (مش شكل النظام) */
class GAlert(private val ctx: Context) {
    private var title: CharSequence? = null
    private var msg: CharSequence? = null
    private var view: View? = null
    private var items: Array<out CharSequence>? = null
    private var itemsCb: DialogInterface.OnClickListener? = null
    private var pos: CharSequence? = null; private var posCb: DialogInterface.OnClickListener? = null
    private var neg: CharSequence? = null; private var negCb: DialogInterface.OnClickListener? = null
    private var neu: CharSequence? = null; private var neuCb: DialogInterface.OnClickListener? = null
    private var multiItems: Array<out CharSequence>? = null
    private var multiChecked: BooleanArray? = null
    private var multiCb: DialogInterface.OnMultiChoiceClickListener? = null
    private var cancelable = true
    private var singleItems: Array<out CharSequence>? = null
    private var singleSel = -1
    private var singleCb: DialogInterface.OnClickListener? = null
    private var cancelCb: DialogInterface.OnCancelListener? = null

    fun setTitle(t: CharSequence?): GAlert { title = t; return this }
    fun setMessage(m: CharSequence?): GAlert { msg = m; return this }
    fun setView(v: View?): GAlert { view = v; return this }
    fun setItems(a: Array<out CharSequence>, l: DialogInterface.OnClickListener?): GAlert { items = a; itemsCb = l; return this }
    fun setMultiChoiceItems(a: Array<out CharSequence>, c: BooleanArray?, l: DialogInterface.OnMultiChoiceClickListener?): GAlert { multiItems = a; multiChecked = c; multiCb = l; return this }
    fun setSingleChoiceItems(a: Array<out CharSequence>, checked: Int, l: DialogInterface.OnClickListener?): GAlert { singleItems = a; singleSel = checked; singleCb = l; return this }
    fun setPositiveButton(t: CharSequence, l: DialogInterface.OnClickListener?): GAlert { pos = t; posCb = l; return this }
    fun setNegativeButton(t: CharSequence, l: DialogInterface.OnClickListener?): GAlert { neg = t; negCb = l; return this }
    fun setNeutralButton(t: CharSequence, l: DialogInterface.OnClickListener?): GAlert { neu = t; neuCb = l; return this }
    fun setCancelable(b: Boolean): GAlert { cancelable = b; return this }
    fun setOnCancelListener(l: DialogInterface.OnCancelListener?): GAlert { cancelCb = l; return this }

    private fun build(): Pair<Dialog, LinearLayout?> {
        val th = Glass.theme(); val ui = Ui(ctx, th); val dm = ctx.resources.displayMetrics
        val tk = ThemeEngine.snapshot
        val tvk = TvFocus.onCtx(ctx)   // (v477 م3) تلفزيون: خطوط أكبر ونافذة أعرض
        val d = GDialog(ctx)
        val sh = !tvk   // الموبايل: لوح من تحت · التلفزيون زي ما هو
        val land = dm.widthPixels > dm.heightPixels
        val danger = pos?.let { p -> Regex("مسح|حذف|احذف|🗑|صف[ّ]?ر|تصفير|إلغاء الكل|شيل").containsMatchIn(p) } == true
        fun rowBg(on: Boolean, t: Theme = th): android.graphics.drawable.Drawable = if (tvk) Ui(ctx, t).box(t.surface, t.border, 12) else JbUi.surface(t, ui.dp(tk.shape.button).toFloat(), dm.density, on)
        fun live(v: View, on: Boolean = false) = ThemeEngine.background(v, th.tokens()) { t -> rowBg(on, t) }
        fun rowLp() = LinearLayout.LayoutParams(-1, -2).apply { if (sh) topMargin = ui.dp(8) else setMargins(0, ui.dp(3), 0, ui.dp(3)) }
        val listCap = (dm.heightPixels * (if (tvk) 0.6f else if (land) 0.3f else 0.38f)).toInt()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(14)); background = if (MtGlass.on() && !tvk) MtGlass.sheetBg(th, ui.dp(MtGlass.rad(22)).toFloat(), dm.density) else ui.box(th.card, th.border, 28)
            if (sh) { setPadding(ui.dp(14), 0, ui.dp(14), ui.dp(18)); background = JbUi.sheetBg(th, dm.density) }
        }
        var rootSeen = th.tokens()
        ThemeEngine.bind(root) { s ->   // اللوح بتاعنا: نبنيه ونعيد عليه نفس لمسة restyle
            if (s.colors != rootSeen) {
                rootSeen = s.colors; val t = Themes.current()
                val l = root.paddingLeft; val top = root.paddingTop; val r = root.paddingRight; val b = root.paddingBottom
                root.background = if (sh) JbUi.sheetBg(t, dm.density) else Ui(ctx, t).box(t.card, t.border, s.shape.dialog)
                Glass.restyle(root); root.setPadding(l, top, r, b)
            }
        }
        d.sheet = sh
        if (sh) {
            root.addView(JbUi.handle(ctx, th, root, cancelable) { d.cancel() }, LinearLayout.LayoutParams(-1, ui.dp(28)))
            if (!land) {
                val icon = if (danger) "🗑" else if (items != null || singleItems != null || multiItems != null) "☰" else if (Glass.hasEdit(view)) "✎" else "ℹ"
                root.addView(JbHero(ctx, th, !ctx.packageName.endsWith(".lite"), icon, if (danger) th.danger else th.primary), LinearLayout.LayoutParams(-1, ui.dp(94)))
            }
        }
        title?.let { root.addView(ui.text(it.toString(), if (tvk) tk.type.tvTitle else tk.type.title, if (tvk) th.primary else th.text, true).apply { if (!tvk) gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2)) }
        msg?.let { m ->
            val tv = ui.text(m.toString(), if (tvk) tk.type.tvBody else tk.type.body, if (tvk) th.text else th.muted).apply { if (!tvk) gravity = Gravity.CENTER_HORIZONTAL; setLineSpacing(0f, 1.2f); setPadding(0, ui.dp(10), 0, ui.dp(4)); setTextIsSelectable(!tvk) }
            root.addView(MaxHeightScroll(ctx, (dm.heightPixels * (if (tvk) 0.5f else if (view != null || items != null || singleItems != null || multiItems != null || land) 0.2f else 0.35f)).toInt()).apply { addView(tv) }, LinearLayout.LayoutParams(-1, -2))
        }
        view?.let { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            // (v125) أي محتوى طويل جوه الدايلوج لازم يتسكرول (كان بيتقص من غير ما يتحرك)
            val scrollable = v is android.widget.ScrollView || v is android.widget.AbsListView || v is android.widget.HorizontalScrollView
            val wrapped: View = if (scrollable) v else MaxHeightScroll(ctx, listCap).apply { addView(v) }
            root.addView(wrapped, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        }
        var itemsCol: LinearLayout? = null
        items?.let { arr ->
            val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            arr.forEachIndexed { i, s ->
                val tv = ui.text(s.toString(), if (tvk) tk.type.tvItem else tk.type.item, th.text).apply { setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12)); background = rowBg(false); if (sh) { minHeight = ui.dp(50); gravity = Gravity.CENTER_VERTICAL } }
                live(tv)
                Glass.pressable(tv)
                tv.setOnClickListener { d.dismiss(); itemsCb?.onClick(d, i) }
                col.addView(tv, rowLp())
            }
            itemsCol = col
            if (tvk) col.post { try { for (k in 0 until col.childCount) { val c = col.getChildAt(k); if ((c as? TextView)?.text?.startsWith("✓") == true) { c.requestFocus(); break } } } catch (_: Throwable) {} }   // (v803) تلفزيون: التركيز يبدأ على الاختيار الحالي (✓)
            root.addView(MaxHeightScroll(ctx, listCap).apply { addView(col) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        }
        multiItems?.let { arr ->
            val st = multiChecked ?: BooleanArray(arr.size)
            val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            arr.forEachIndexed { i, s ->
                val tv = ui.text(if (tvk) (if (st[i]) "☑ " else "☐ ") + s else s.toString(), if (tvk) 18f else 15f, th.text).apply { setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12)); background = rowBg(false); if (sh) { minHeight = ui.dp(50); gravity = Gravity.CENTER_VERTICAL } }
                if (!tvk) tv.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, GlassPanel.mark(th, st[i], true, dm.density), null)
                live(tv)
                if (!tvk) ThemeEngine.bind(tv) { tv.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, GlassPanel.mark(Themes.current(), st[i], true, dm.density), null) }
                Glass.pressable(tv)
                tv.setOnClickListener {
                    st[i] = !st[i]
                    if (tvk) tv.text = (if (st[i]) "☑ " else "☐ ") + s
                    else tv.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, GlassPanel.mark(th, st[i], true, dm.density), null)
                    multiCb?.onClick(d, i, st[i])
                }
                col.addView(tv, rowLp())
            }
            itemsCol = col
            root.addView(MaxHeightScroll(ctx, listCap).apply { addView(col) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        }
        singleItems?.let { arr ->
            val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            val rows = ArrayList<TextView>()
            var picked = singleSel
            fun paintMarks(sel: Int) { picked = sel; val t = Themes.current(); rows.forEachIndexed { k, r -> r.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, GlassPanel.mark(t, k == sel, false, dm.density), null); if (sh) { r.background = rowBg(k == sel, t); r.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12)) } } }
            arr.forEachIndexed { i, s ->
                val tv = ui.text(s.toString(), if (tvk) 18f else 15f, th.text).apply { setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12)); background = rowBg(false); if (sh) { minHeight = ui.dp(50); gravity = Gravity.CENTER_VERTICAL } }
                Glass.pressable(tv)
                tv.setOnClickListener { paintMarks(i); singleCb?.onClick(d, i) }
                rows.add(tv)
                col.addView(tv, rowLp())
            }
            paintMarks(singleSel)
            ThemeEngine.bind(col) { paintMarks(picked) }
            itemsCol = col
            root.addView(MaxHeightScroll(ctx, listCap).apply { addView(col) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
        }
        val btns = ArrayList<Triple<CharSequence, DialogInterface.OnClickListener?, Int>>()
        pos?.let { btns.add(Triple(it, posCb, DialogInterface.BUTTON_POSITIVE)) }
        neu?.let { btns.add(Triple(it, neuCb, DialogInterface.BUTTON_NEUTRAL)) }
        neg?.let { btns.add(Triple(it, negCb, DialogInterface.BUTTON_NEGATIVE)) }
        if (btns.isNotEmpty() && sh) {
            val bar = LinearLayout(ctx).apply { orientation = if (land) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            for ((t, cb, which) in btns) {
                val main = which == DialogInterface.BUTTON_POSITIVE
                val fill = if (danger) th.danger else th.primary
                val b = IconTextView(ctx).apply {
                    text = t; textSize = 15f; gravity = Gravity.CENTER; minHeight = ui.dp(50)
                    if (main) typeface = Typeface.DEFAULT_BOLD
                    setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10))
                    setTextColor(if (main) JbUi.onFill(fill) else th.text)
                    background = if (main) android.graphics.drawable.GradientDrawable().apply { setColor(fill); cornerRadius = ui.dp(tk.shape.button).toFloat() } else rowBg(false)
                }
                if (main) ThemeEngine.bind(b) { s ->
                    val f = if (danger) s.colors.danger else s.colors.primary
                    b.setTextColor(JbUi.onFill(f))
                    b.background = android.graphics.drawable.GradientDrawable().apply { setColor(f); cornerRadius = ui.dp(s.shape.button).toFloat() }
                    b.setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10))
                } else { live(b); ColorRole.match(b.currentTextColor, th.tokens())?.let { ThemeEngine.textColor(b, it) } }
                Glass.pressable(b)
                b.setOnClickListener { d.dismiss(); cb?.onClick(d, which) }
                bar.addView(b, if (land) LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) } else LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
            }
            root.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(if (land) 8 else 6) })
        } else if (btns.isNotEmpty()) {
            val row = LinearLayout(ctx).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }
            for ((t, cb, which) in btns) {
                val main = which == DialogInterface.BUTTON_POSITIVE
                val b = IconTextView(ctx).apply {
                    text = t; textSize = if (tvk) 17f else 14f; gravity = Gravity.CENTER; typeface = Typeface.DEFAULT_BOLD
                    setPadding(ui.dp(8), ui.dp(12), ui.dp(8), ui.dp(12))
                    setTextColor(if (!tvk) th.primary else if (main) (if (th.isLight) Color.WHITE else Color.BLACK) else th.text)
                    if (!tvk && !main) typeface = Typeface.DEFAULT
                    background = if (tvk) (if (main) Glass.primaryFill(th, ui.dp(Skins.rad(12)).toFloat()) else ui.box(th.surface, th.border, 12)) else null
                }
                Glass.pressable(b)
                b.setOnClickListener { d.dismiss(); cb?.onClick(d, which) }
                if (!tvk && row.childCount > 0) row.addView(View(ctx).apply { setBackgroundColor(th.border) }, LinearLayout.LayoutParams(maxOf(1, ui.dp(1) / 2), ui.dp(24)))
                row.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) })
            }
            if (!tvk) root.addView(View(ctx).apply { setBackgroundColor(th.border) }, LinearLayout.LayoutParams(-1, maxOf(1, ui.dp(1) / 2)).apply { topMargin = ui.dp(14) })
            root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(if (tvk) 14 else 4) })
        }
        if (Build.VERSION.SDK_INT < 0 && MtGlass.on() && !tvk) { d.frostTarget = root; d.frostCorner = ui.dp(MtGlass.rad(22)).toFloat() }   // (v905) SheetFrost
        d.setContentView(root)
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(if (tvk) minOf((dm.widthPixels * 0.9f).toInt(), ui.dp(560)) else if (land) minOf(dm.widthPixels, ui.dp(520)) else WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(if (sh) Gravity.BOTTOM else Gravity.CENTER)
            if (sh) setWindowAnimations(0)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or (if (Glass.hasEdit(view)) WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE else 0))
        }
        d.setCancelable(cancelable); d.setCanceledOnTouchOutside(cancelable)
        cancelCb?.let { d.setOnCancelListener(it) }
        return Pair(d, itemsCol)
    }

    /** بيبني الدايلوج من غير ما يعرضه (زي AlertDialog.Builder.create) */
    fun create(): Dialog = build().first

    fun show(): Dialog {
        if (!Design.isNeo()) return showClassic()
        // (v1044) لو الأمر جاي من ريموت الموبايل: قايمة الاختيار ما تتعرضش على التلفزيون — بتتسجّل وتتبعت للموبايل يعرضها
        val its = items
        if (RcCapture.active && its != null && view == null) {
            RcCapture.captured = RcCapture.Item((title ?: "").toString(), its.map { it.toString() }, itemsCb)
            return Dialog(ctx)
        }
        val (d, col) = build()
        d.show()
        col?.let { Motion.stagger(it, 8, 35L) }
        return d
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun showClassic(): Dialog {
        // (v1044) لو الأمر جاي من ريموت الموبايل: قايمة الاختيار ما تتعرضش على التلفزيون — بتتسجّل وتتبعت للموبايل يعرضها
        val its = items
        if (RcCapture.active && its != null && view == null) {
            RcCapture.captured = RcCapture.Item((title ?: "").toString(), its.map { it.toString() }, itemsCb)
            return Dialog(ctx)
        }
        val (d, col) = build()
        d.show()
        col?.let { Motion.stagger(it, 8, 35L) }
        return d
    }
}


/** (v1044) التقاط قوايم الاختيار (GAlert.setItems) اللي بتتفتح من أمر ريموت الموبايل عشان تتعرض على الموبايل مش التلفزيون */
object RcCapture {
    @Volatile var active = false
    @Volatile var captured: Item? = null
    class Item(val title: String, val labels: List<String>, val cb: android.content.DialogInterface.OnClickListener?)
    val noopDi = object : android.content.DialogInterface { override fun cancel() {}; override fun dismiss() {} }
}

/** (v2213) سؤال تأكيد واحد قبل أي مسح أو إلغاء جماعي */
fun sureAsk(ctx: android.content.Context, msg: String, yes: String, go: () -> Unit) {
    GAlert(ctx).setTitle("تأكيد").setMessage(msg).setPositiveButton(yes) { _, _ -> go() }.setNegativeButton("إلغاء", null).show()
}
