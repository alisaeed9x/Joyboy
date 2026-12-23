package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.animation.Animation
import android.view.animation.OvershootInterpolator
import android.view.animation.ScaleAnimation
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupWindow
import kotlin.math.cos
import kotlin.math.sin
import android.widget.TextView
import java.util.concurrent.CopyOnWriteArrayList

/**
 * (v554/v556) «وضع التلفزيون» على الموبايل بدل الريموت:
 *  - والتطبيق ظاهر بيدوّر في الخلفية (واي فاي بس) على تلفزيونات Subtitler. لو لقى: زرار 📺 عايم «توصّل؟» بيظهر 5 ثواني وبعدين يختفي
 *    (أو يفضل ظاهر دايمًا لو فعّلت «زرار التلفزيون دايمًا ظاهر» من «المزيد»). الدوسة: تلفزيون واحد = اتصال؛ أكتر من واحد = قايمة صغيرة تختار منها.
 *  - الاقتران تلقائي لو لازم (وبيسأل عن الكود لو التلفزيون طلبه).
 *  - جوه الوضع: زرار «✖ خروج» + خط أحمر «إنت دلوقتي في وضع التلفزيون» في كل شاشات التطبيق؛ فيديو/يوتيوب/لينك مصطاد بيتفتح على التلفزيون
 *    ومكتبة الفيديو بتبقى مكتبة التلفزيون. الخروج = قطع الاتصال. مابيظهرش على التلفزيون ولا المشغّل.
 */
object TvModeFab {
    private class Layer(val btn: TextView, val banner: TextView) { var scrim: View? = null; val sats = ArrayList<View>(); var open = false; var cap: LinearLayout? = null; var capTitle: TextView? = null; var hooked = false; var padApplied = 0; var ctl: TextView? = null; var capTab: TextView? = null }   // (v614) ctl = لسان الكنترولر (ظاهر دايمًا وهو متصل)   // (v560) scrim + الدواير الـ3 لما الزرار يتفتح

    private const val PROMPT_MS = 5000L
    private val main = Handler(Looper.getMainLooper())
    private var installed = false
    private var app: Context? = null
    private val layers = HashMap<Activity, Layer>()   // thread الواجهة بس
    @Volatile private var resumed = 0
    @Volatile private var polling = false
    @Volatile private var busy = false
    @Volatile private var tvs: List<RemoteClient.Found> = emptyList()   // آخر تلفزيونات اتلاقت
    @Volatile private var promptUntil = 0L
    @Volatile private var seenIds: Set<String> = emptySet()
    @Volatile private var sessionFresh = true
    @Volatile private var lastPauseAt = 0L
    private var picker: PopupWindow? = null
    private val phoneCtl = HashMap<Activity, TextView>()   // (v662) 🎮 عايم داخل مشغّل الفيديو بتاع الموبايل (thread الواجهة بس)
    // (v761) حالة المشغّل على التلفزيون (آخر فحص) + عدّاد محلي بيحرّك الشريط كل نص ثانية بين الفحصات
    private class Mini(val bar: android.widget.ProgressBar, val tm: TextView, val pp: TextView)
    private val minis = HashMap<Activity, Mini>()
    @Volatile private var stPos = 0L
    @Volatile private var stDur = 0L
    @Volatile private var stPlaying = true
    @Volatile private var stAt = 0L
    private var tickOn = false
    private fun curPos(): Long {
        val p = stPos + (if (stPlaying) android.os.SystemClock.elapsedRealtime() - stAt else 0L)
        return p.coerceIn(0L, if (stDur > 0L) stDur else Long.MAX_VALUE)
    }
    /** بعد ما فيديو يتبعت للتلفزيون: العدّاد يبدأ من نقطة البداية لحد أول فحص حقيقي */
    fun miniReset(startMs: Long) { stPos = startMs.coerceAtLeast(0L); stDur = 0L; stPlaying = true; stAt = android.os.SystemClock.elapsedRealtime() }
    private fun applyState(st: org.json.JSONObject) {
        stPos = st.optLong("pos", 0L); stDur = st.optLong("dur", 0L); stPlaying = st.optBoolean("playing", true); stAt = android.os.SystemClock.elapsedRealtime()
    }
    private fun paintMini() {
        for ((a, m) in minis.toList()) {
            if (a.isDestroyed || a.isFinishing) { minis.remove(a); continue }
            val d = stDur; val p = curPos()
            m.bar.progress = if (d > 0L) (p * 1000L / d).toInt().coerceIn(0, 1000) else 0
            m.tm.text = PlayerLogic.clock(p) + (if (d > 0L) " / " + PlayerLogic.clock(d) else "")
            m.pp.text = if (stPlaying) "⏸" else "▶"
        }
    }
    private val tick = object : Runnable {
        override fun run() { paintMini(); if (PlayTarget.nowTitle != null) main.postDelayed(this, 500L) else tickOn = false }
    }
    private fun startTick() { if (tickOn) return; tickOn = true; main.post(tick) }
    @Volatile private var capWanted = false   // (v764) المشغّل المصغّر: false = زرار على الحافة جنب 📺 🎮 · true = كبسولة مفتوحة ناحية الشمال
    /** (v1049) ألسنة التلفزيون (📺 🎮 ▶) ظاهرة دلوقتي على الحافة اليمين في الشاشة دي؟ — PageGear بيبعد عنها بدل ما يستخبّى وراها */
    fun edgeTabsShown(a: Activity): Boolean {
        val l = layers[a] ?: return false
        if (strips.containsKey(a)) return false
        fun vis(v: View?) = v != null && v.parent != null && v.visibility == View.VISIBLE
        return vis(l.btn) || vis(l.ctl) || vis(l.capTab) || vis(l.cap) || phoneCtl[a]?.let { vis(it) } == true
    }
    /** (v764) فتح/تصغير الكبسولة: بتتفرد من الحافة اليمين ناحية الشمال، والتصغير بيرجّعها زرار جنب 🎮 */
    private fun setCap(a: Activity, l: Layer, open: Boolean) {
        // (v1967) بطلب علي: الكبسولة العايمة بتاعة «اللي شغّال على التلفزيون» (الدايرة ▶ + العنوان + شريط التقدم) اتشالت.
        // الباد 🎮 والاكتشاف «توصّل؟» زي ما هما — بنخفي الكبسولة ولسانها بس.
        l.cap?.visibility = View.GONE
        l.capTab?.visibility = View.GONE
        if (true) return
        capWanted = open
        val cap = l.cap ?: return; val tab = l.capTab ?: return
        if (PlayTarget.nowTitle == null) { cap.visibility = View.GONE; tab.visibility = View.GONE; return }
        if (open) {
            tab.visibility = View.GONE
            cap.animate().cancel(); cap.visibility = View.VISIBLE; cap.scaleX = 0.05f; cap.alpha = 0f
            cap.animate().scaleX(1f).alpha(1f).setDuration(220L).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        } else {
            cap.animate().cancel()
            cap.animate().scaleX(0.05f).alpha(0f).setDuration(180L).withEndAction {
                cap.visibility = View.GONE; cap.scaleX = 1f; cap.alpha = 1f
                if (PlayTarget.nowTitle != null && !capWanted) { tab.visibility = View.VISIBLE; tab.scaleX = 0.4f; tab.scaleY = 0.4f; tab.animate().scaleX(1f).scaleY(1f).setDuration(160L).start() }
            }.start()
        }
    }
    /** (v764) مكان زرار/كبسولة المشغّل المصغّر: فوق لسان 🎮 مباشرة بنفس الحجم */
    private fun placeCap(a: Activity, l: Layer) {
        val st = strips[a]
        if (st != null) {   // (v801) الكبسولة المفتوحة تقعد فوق الشريط على اليمين
            val root = a.findViewById<View>(android.R.id.content) ?: return
            if (st.height == 0) return
            val s = IntArray(2); val r = IntArray(2); st.getLocationOnScreen(s); root.getLocationOnScreen(r)
            val bm = ((r[1] + root.height) - s[1] + dp(a, 6)).coerceAtLeast(0)
            (l.cap?.layoutParams as? FrameLayout.LayoutParams)?.let { lp -> if (lp.bottomMargin != bm || lp.rightMargin != 0) { lp.bottomMargin = bm; lp.rightMargin = 0; l.cap?.layoutParams = lp } }
            return
        }
        val cl = l.ctl?.layoutParams as? FrameLayout.LayoutParams ?: return
        val bm = cl.bottomMargin + cl.height + dp(a, 6)
        (l.capTab?.layoutParams as? FrameLayout.LayoutParams)?.let { lp -> if (lp.bottomMargin != bm || lp.width != cl.width || lp.height != cl.height) { lp.bottomMargin = bm; lp.width = cl.width; lp.height = cl.height; lp.rightMargin = 0; l.capTab?.layoutParams = lp } }
        (l.cap?.layoutParams as? FrameLayout.LayoutParams)?.let { lp -> if (lp.bottomMargin != bm) { lp.bottomMargin = bm; lp.rightMargin = 0; l.cap?.layoutParams = lp } }
    }
    private val docks = HashMap<Activity, View>()   // (v592) المتصفح: العمود اللي زرار 📺 يقعد فوقه
    private val stripItems = HashMap<Activity, LinearLayout>()   // (v808)
    private val strips = HashMap<Activity, LinearLayout>()   // (v801) المتصفح (موبايل): الشريط الأفقي اللي ألسنة 📺 🎮 ▶ بتتحط جواه بدل ما تعوم على الحافة
    /** (v801) ألسنة التلفزيون (📺 · 🎮 · ▶) تبقى أزرار جوه [strip] (فوق الشريط السفلي) مش عايمة على الحافة اليمين */
    fun dockStrip(a: Activity, strip: LinearLayout, items: LinearLayout = strip) {
        strips[a] = strip; stripItems[a] = items   // (v808) strip = اللي منه بنحسب المكان · items = اللي بنضيف فيه الألسنة
        strip.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> try { layers[a]?.let { placeCap(a, it) } } catch (_: Throwable) {} }
    }
    private fun inStrip(c: Context): Boolean = (c as? Activity)?.let { strips.containsKey(it) } == true
    /** (v592) الزرار العايم يتحط فوق [stack] مباشرة (بحجم أصغر) بدل مكانه العادي؛ بيتنادى من المتصفح بس */
    fun dock(a: Activity, stack: View) {
        docks[a] = stack
        stack.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> try { layers[a]?.let { placeFab(a, it) } } catch (_: Throwable) {} }
    }
    private fun placeFab(a: Activity, l: Layer) {
        val st = docks[a] ?: return
        val root = a.findViewById<View>(android.R.id.content) ?: return
        if (!st.isShown || st.height == 0 || l.btn.parent == null) return
        val s = IntArray(2); val r = IntArray(2)
        st.getLocationOnScreen(s); root.getLocationOnScreen(r)
        val w = dp(a, 36); val h = dp(a, 46)
        val bm = ((r[1] + root.height) - s[1] + dp(a, 6)).coerceAtLeast(0)
        val lp = l.btn.layoutParams as? FrameLayout.LayoutParams ?: return
        if (lp.width != w || lp.height != h || lp.bottomMargin != bm || lp.rightMargin != 0) {
            lp.width = w; lp.height = h; lp.bottomMargin = bm; lp.rightMargin = 0
            l.btn.textSize = 18f
            l.btn.layoutParams = lp
        }
        // (v614) لسان الكنترولر فوق لسان التلفزيون مباشرة
        val cl = l.ctl?.layoutParams as? FrameLayout.LayoutParams
        if (cl != null && (cl.width != w || cl.height != h || cl.bottomMargin != bm + h + dp(a, 6) || cl.rightMargin != 0)) {
            cl.width = w; cl.height = h; cl.bottomMargin = bm + h + dp(a, 6); cl.rightMargin = 0
            l.ctl?.textSize = 18f
            l.ctl?.layoutParams = cl
        }
        placeCap(a, l)
    }
    /** بيتنادى (على thread الواجهة) كل ما الحالة تتحدّث — Main بيستخدمه يبدّل مكتبة الفيديو */
    val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val a = ctx.applicationContext
        app = a
        try { Cfg.ensure(a); Cfg.put(PlayTarget.KEY, "0") } catch (_: Throwable) {}
        try { RemoteClient.addListener { startNowWatch(); refreshAll() } } catch (_: Throwable) {}   // (v662) اتصل/اتقطع/المشغّل ظهر على التلفزيون ← الكبسولة وزرار 🎮 يتحدّثوا
        Thread { try { Thread.sleep(8000L); TvUpdate.cleanOld(a) } catch (_: Throwable) {} }.also { it.isDaemon = true }.start()   // (v563) تنضيف ملفات التحديث القديمة (بعد الفتح بـ8 ثواني)   // كل مرة التطبيق يفتح: وضع التلفزيون مقفول لحد ما تتصل
        try {
            (a as Application).registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                override fun onActivityResumed(act: Activity) {
                    resumed++
                    if (resumed == 1 && System.currentTimeMillis() - lastPauseAt > 60000L) sessionFresh = true
                    TvUpdate.cleanMsg?.let { m -> TvUpdate.cleanMsg = null; Notice.show(act, m, 4000L) }   // (v563) نتيجة تنضيف ملفات التحديث القديمة (على التلفزيون كمان)
                    try { if (DeviceUi.isTv(act)) OldPkg.warnIfAny(act) } catch (_: Throwable) {}   // (v1829) نسخة قديمة بحزمة تانية = سبب إن التحديث مش بيوصل
                    if (skip(act)) {
                        if (PlayerHub.isPlayer(act) && !(try { DeviceUi.isTv(act) } catch (_: Throwable) { true })) { startPoll(); startNowWatch(); attachPhoneCtl(act) }   // (v619) مشغّل الموبايل: البحث شغّال عشان زرار 📺 بتاعه (v662) + 🎮 عايم لو التلفزيون شغّال حاجة
                        return
                    }
                    attach(act); startPoll(); startNowWatch()
                }
                override fun onActivityPaused(act: Activity) { if (resumed > 0) resumed--; if (resumed == 0) lastPauseAt = System.currentTimeMillis(); try { picker?.dismiss() } catch (_: Throwable) {}; try { layers[act]?.let { closeFan(it, false) } } catch (_: Throwable) {} }
                override fun onActivityDestroyed(act: Activity) { layers.remove(act); docks.remove(act); strips.remove(act); stripItems.remove(act); phoneCtl.remove(act); minis.remove(act) }
                override fun onActivityCreated(act: Activity, b: Bundle?) {}
                override fun onActivityStarted(act: Activity) {}
                override fun onActivityStopped(act: Activity) {}
                override fun onActivitySaveInstanceState(act: Activity, b: Bundle) {}
            })
        } catch (e: Throwable) { LogStore.err("TvModeFab:install", e) }
    }

    private fun skip(a: Activity): Boolean = try {
        DeviceUi.isTv(a) || a is TvActivity || PlayerHub.isPlayer(a) || a is LaunchRemoteActivity || a is SendToTvActivity
    } catch (_: Throwable) { true }

    /** (v619) في تلفزيون قريب (اتلقط) ومفيش اتصال دلوقتي — مشغّل الفيديو بيظهر بيه زرار 📺 مع الشريط */
    fun nearby(): Boolean = tvs.isNotEmpty() && !PlayTarget.enabled()
    @Volatile private var afterEnter: (() -> Unit)? = null
    @Volatile private var afterEnterAt = 0L
    /** (v619) وصّل بالتلفزيون القريب (تلفزيون واحد = على طول، أكتر = قايمة اختيار) وبعد ما يتصل نفّذ [then] */
    fun connectAndThen(a: Activity, then: () -> Unit) {
        afterEnter = then; afterEnterAt = System.currentTimeMillis()
        val l = tvs
        when {
            l.size == 1 -> connectTo(a, l[0])
            l.size > 1 -> showPicker(a, l)
            else -> onTap(a)
        }
    }
    private fun always(): Boolean = try { Cfg.str("tv_fab_always", "0") == "1" } catch (_: Throwable) { false }
    fun label(): String = if (PlayTarget.enabled()) "📺  خروج من وضع التلفزيون" else "📺  اتصال بالتلفزيون (وضع التلفزيون)"
    fun alwaysLabel(): String = if (always()) "📌  زرار التلفزيون: ظاهر دايمًا (دوس يخليه يظهر لما يلاقي تلفزيون بس)" else "📌  زرار التلفزيون: يظهر لما يلاقي تلفزيون (دوس يخليه ظاهر دايمًا)"
    fun toggleAlways(a: Activity) {
        Cfg.put("tv_fab_always", if (always()) "0" else "1")
        Notice.show(a, if (always()) "📌 زرار التلفزيون هيفضل ظاهر" else "📌 الزرار هيظهر لما يلاقي تلفزيون بس", 2600L)
        refreshAll()
    }
    /** من «المزيد»: دخول/خروج وضع التلفزيون */
    /** (v560) من أي thread: حدّث الزرار والكبسولة (PlayTarget بيناديها لما فيديو يتبعت/يتقفل) */
    fun refresh() { main.post { refreshAll(); startNowWatch() } }
    fun toggle(a: Activity) { if (PlayTarget.enabled()) exit(a) else onTap(a) }

    // ===== الواجهة =====
    private fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    private fun attach(a: Activity) {
        try {
            val root = a.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
            var l = layers[a]
            if (l == null) {
                val btn = TextView(a).apply {
                    setTextColor(Color.WHITE); textSize = 20f; includeFontPadding = false   // (v614) لسان طالع من حافة الشاشة (مش دايرة)
                    gravity = Gravity.CENTER; text = "📺"; contentDescription = "وضع التلفزيون"
                    elevation = dp(a, 10).toFloat(); visibility = View.GONE
                    setOnLongClickListener { if (PlayTarget.enabled()) { layers[a]?.let { closeFan(it, false) }; exit(a); true } else false }
                }
                val banner = TextView(a).apply {
                    setTextColor(Color.WHITE); textSize = 12f; typeface = android.graphics.Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER; setBackgroundColor(0xF0D32F2F.toInt())
                    text = "📺 إنت دلوقتي في وضع التلفزيون — كل حاجة بتتفتح على التلفزيون"
                    elevation = dp(a, 12).toFloat(); visibility = View.GONE
                    setOnClickListener { if (PlayTarget.enabled()) exit(a) }   // (v560) الخط الأحمر = خروج (الزرار بقى بيفتح الدواير)
                }
                l = Layer(btn, banner); layers[a] = l
                // (v614) متصل: دوسة على لسان التلفزيون = سؤال خروج (الكنترولر بقى لسان لوحده ظاهر دايمًا)؛ مش متصل: بحث/اتصال
                btn.setOnClickListener { if (PlayTarget.enabled()) openRemote(a) else onTap(a) }   // (v1485) متصل: يفتح الريموت · الفصل بالضغطة الطويلة + تأكيد
                l.ctl = TextView(a).apply {
                    setTextColor(Color.WHITE); textSize = 20f; includeFontPadding = false
                    gravity = Gravity.CENTER; text = if (glassOn()) "" else "🎮"; contentDescription = "ريموت التلفزيون"
                    elevation = dp(a, 10).toFloat(); visibility = View.GONE
                    setOnClickListener { try { ControllerPad.show(a) } catch (e: Throwable) { LogStore.err("TvModeFab:ctl", e) } }
                }
            }
            // setContentView ممكن يكون مسح الـviews: ضيفهم تاني لو اتشالوا
            val strip = stripItems[a]
            fun stripLp() = LinearLayout.LayoutParams(dp(a, 40), dp(a, 38)).apply { setMargins(dp(a, 3), dp(a, 3), dp(a, 3), dp(a, 3)) }
            if (l.btn.parent == null) { if (strip != null) { l.btn.textSize = 18f; strip.addView(l.btn, stripLp()) } else root.addView(l.btn, FrameLayout.LayoutParams(dp(a, 40), dp(a, 52), Gravity.RIGHT or Gravity.BOTTOM).apply { bottomMargin = dp(a, 150); rightMargin = 0 }) }
            l.ctl?.let { c -> if (c.parent == null) { if (strip != null) { c.textSize = 18f; strip.addView(c, stripLp()) } else root.addView(c, FrameLayout.LayoutParams(dp(a, 40), dp(a, 52), Gravity.RIGHT or Gravity.BOTTOM).apply { bottomMargin = dp(a, 150) + dp(a, 52) + dp(a, 6); rightMargin = 0 }) } }
            if (l.banner.parent == null) root.addView(l.banner, FrameLayout.LayoutParams(-1, dp(a, 24), Gravity.TOP))   // (v612) فوق، والمحتوى بينزل تحتها (placeBanner بتزق الـroot بحشو علوي) — مابقتش بتغطّي الشغل
            if (l.cap == null) {   // (v761) مشغّل مصغّر: ⏯ + اسم الفيديو (دوسة = الريموت) + ✕ ، وتحتها شريط تقدّم بيتحرك (دوسة عليه = تقديم/ترجيع)
                val tt = TextView(a).apply { setTextColor(Color.WHITE); textSize = 13f; typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; maxWidth = dp(a, 150) }
                val xx = TextView(a).apply { text = "✕"; setTextColor(Color.WHITE); textSize = 15f; typeface = android.graphics.Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(dp(a, 10), dp(a, 8), dp(a, 14), dp(a, 8)); contentDescription = "اقفل الفيديو على التلفزيون" }
                val pp = TextView(a).apply { text = "⏸"; setTextColor(Color.WHITE); textSize = 17f; gravity = Gravity.CENTER; setPadding(dp(a, 14), dp(a, 6), dp(a, 4), dp(a, 6)); contentDescription = "إيقاف / تشغيل على التلفزيون" }
                val mn = TextView(a).apply { text = "›"; setTextColor(Color.WHITE); textSize = 24f; typeface = android.graphics.Typeface.DEFAULT_BOLD; includeFontPadding = false; gravity = Gravity.CENTER; setPadding(dp(a, 10), dp(a, 4), dp(a, 6), dp(a, 4)); contentDescription = "تصغير المشغّل المصغّر" }   // (v764)
                val row = LinearLayout(a).apply {
                    orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL
                    addView(mn); addView(pp); addView(tt); addView(xx)
                }
                mn.setOnClickListener { layers[a]?.let { setCap(a, it, false) } }
                val bar = android.widget.ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 1000; progress = 0; progressTintList = android.content.res.ColorStateList.valueOf(JT.CREAM.toInt())
                    progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x44FFFFFF)
                }
                val tm = TextView(a).apply { setTextColor(0xFFB8BDC9.toInt()); textSize = 10.5f; text = ""; setPadding(dp(a, 8), 0, 0, 0) }
                val barRow = LinearLayout(a).apply {
                    orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(a, 14), 0, dp(a, 14), dp(a, 8))
                    addView(bar, LinearLayout.LayoutParams(dp(a, 150), dp(a, 14))); addView(tm)
                }
                val cap = LinearLayout(a).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    background = capBg(a, 0xF0232838.toInt()); elevation = dp(a, 12).toFloat(); visibility = View.GONE
                    addView(row); addView(barRow)
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> v.pivotX = v.width.toFloat(); v.pivotY = v.height / 2f }   // (v764) بتتفرد من الحافة اليمين
                }
                tt.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), dp(a, 8))
                tt.setOnClickListener { try { ControllerPad.show(a) } catch (e: Throwable) { LogStore.err("TvModeFab:cap", e) } }   // (v761) الريموت بدل صفحة المشغّل
                xx.setOnClickListener { PlayTarget.closeOnTv(a) { ok -> if (!ok) a.runOnUiThread { Notice.show(a, "⚠ ما قدرتش أوصل للتلفزيون — اقفل الفيديو منه", 3200L) } } }
                pp.setOnClickListener {
                    stPos = curPos(); stAt = android.os.SystemClock.elapsedRealtime(); stPlaying = !stPlaying; paintMini()   // رد فعل فوري، والفحص الدوري بيصحّحه
                    Thread { try { RemoteClient.player("toggle") } catch (e: Throwable) { LogStore.err("TvModeFab:toggle", e) } }.also { it.isDaemon = true }.start()
                }
                bar.setOnTouchListener { v, e ->
                    if (e.action == android.view.MotionEvent.ACTION_UP && v.width > 0 && stDur > 0L) {
                        val ms = (e.x / v.width * stDur).toLong().coerceIn(0L, stDur)
                        stPos = ms; stAt = android.os.SystemClock.elapsedRealtime(); paintMini()
                        Thread { try { RemoteClient.player("seekto", ms) } catch (ex: Throwable) { LogStore.err("TvModeFab:seek", ex) } }.also { it.isDaemon = true }.start()
                    }
                    true
                }
                minis[a] = Mini(bar, tm, pp)
                l.cap = cap; l.capTitle = tt
            }
            val capV = l.cap
            if (capV != null && capV.parent == null) root.addView(capV, FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT or Gravity.BOTTOM).apply { bottomMargin = dp(a, 150) + 2 * (dp(a, 52) + dp(a, 6)) })   // (v764) على الحافة اليمين فوق 🎮 (مش فوق في النص)
            if (l.capTab == null) {   // (v764) زرار المشغّل المصغّر: لسان جنب 📺 🎮، دوسة = الكبسولة تتفرد
                l.capTab = TextView(a).apply {
                    setTextColor(Color.WHITE); textSize = 18f; includeFontPadding = false; gravity = Gravity.CENTER; text = "▶"
                    contentDescription = "المشغّل المصغّر للفيديو على التلفزيون"; elevation = dp(a, 10).toFloat(); visibility = View.GONE
                    background = tabBg(a, 0xF0292929.toInt())
                    setOnClickListener { layers[a]?.let { setCap(a, it, true) } }
                }
            }
            l.capTab?.let { t -> if (t.parent == null) { if (strip != null) { t.textSize = 18f; strip.addView(t, stripLp()) } else root.addView(t, FrameLayout.LayoutParams(dp(a, 40), dp(a, 52), Gravity.RIGHT or Gravity.BOTTOM).apply { bottomMargin = dp(a, 150) + 2 * (dp(a, 52) + dp(a, 6)) }) } }
            if (!l.hooked) { l.hooked = true; root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> placeBanner(root, l) } }
            paint(a, l)
            placeFab(a, l)
            placeCap(a, l)
        } catch (e: Throwable) { LogStore.err("TvModeFab:attach", e) }
    }

    /**
     * (v662) مشغّل الفيديو بتاع الموبايل (مش شاشة التحكم): لو متصل بتلفزيون وفيه فيديو شغّال على التلفزيون،
     * يظهر لسان 🎮 على الحافة اليمين كاختصار للريموت (الجويستيك) من غير ما تخرج من الفيديو.
     */
    private fun attachPhoneCtl(a: Activity) {
        try {
            if (PlayerHub.isPlayer(a)) { phoneCtl.remove(a)   // (v1931 — طلب علي) لسان 🎮 مابقاش بيظهر في المشغّل خالص
               ?.let { (it.parent as? ViewGroup)?.removeView(it) }; return }
            val root = a.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
            var v = phoneCtl[a]
            if (v == null) {
                v = TextView(a).apply {
                    setTextColor(Color.WHITE); textSize = 20f; includeFontPadding = false
                    gravity = Gravity.CENTER; text = if (glassOn()) "" else "🎮"; contentDescription = "التحكم في ميديا التلفزيون"
                    elevation = dp(a, 10).toFloat(); visibility = View.GONE; alpha = 0.9f
                    background = if (glassOn()) android.graphics.drawable.LayerDrawable(arrayOf(tabBg(a, 0xF0E53935.toInt()), RemoteDrawable(Glass.theme().text))) else tabBg(a, 0xF0E53935.toInt())
                    setOnClickListener { try { ControllerPad.show(a) } catch (e: Throwable) { LogStore.err("TvModeFab:phoneCtl", e) } }
                }
                phoneCtl[a] = v
            }
            if (v.parent == null) root.addView(v, FrameLayout.LayoutParams(dp(a, 40), dp(a, 52), Gravity.RIGHT or Gravity.CENTER_VERTICAL).apply { bottomMargin = dp(a, 60) })
            paintPhoneCtl(a, v)
        } catch (e: Throwable) { LogStore.err("TvModeFab:attachPhoneCtl", e) }
    }

    private fun paintPhoneCtl(a: Activity, v: TextView) {
        val inPip = try { android.os.Build.VERSION.SDK_INT >= 24 && a.isInPictureInPictureMode } catch (_: Throwable) { false }
        val show = !inPip && RemoteClient.state == RemoteClient.St.CONNECTED && PlayTarget.nowTitle != null && !railHides(a)
        v.visibility = if (show) View.VISIBLE else View.GONE
    }

    /** (v764) كبسولة ملزوقة في الحافة اليمين: الشمال مدوّر واليمين مسطّح */
    /** (v1482) الشاشات اللي فيها الشريط السفلي الرئيسي: 📺 والريموت جواه، فالزراير العايمة القديمة بتختفي منها */
    val navHosts: MutableSet<Activity> = java.util.Collections.synchronizedSet(java.util.Collections.newSetFromMap(java.util.WeakHashMap<Activity, Boolean>()))
    private fun railHides(a: Activity): Boolean = navHosts.contains(a)
    /** بيظهر زرار 📺: لقى تلفزيون / متصل / بيعرض اتصال */
    fun tvShown(): Boolean = PlayTarget.enabled() || tvs.isNotEmpty() || always() || tvConnected()
    /** متصل بالتلفزيون (وضع التلفزيون شغّال أو الاتصال قايم) */
    fun tvConnected(): Boolean = PlayTarget.enabled() || RemoteClient.state == RemoteClient.St.CONNECTED
    /** اسم التلفزيون المتصل (فاضي لو مش متصل) */
    fun tvName(): String = if (!tvConnected()) "" else (RemoteClient.current?.name ?: (try { RemoteClient.lastTv()?.name } catch (_: Throwable) { null }) ?: "")
    /** (v1485) 📺 وهو متصل: بيفتح الريموت (مش سؤال «تقفل؟»). الفصل = ضغطة طويلة + تأكيد صريح بس */
    private fun openRemote(a: Activity) { try { ControllerPad.show(a) } catch (e: Throwable) { LogStore.err("TvModeFab:openRemote", e) } }
    fun railTap(a: Activity) { if (PlayTarget.enabled()) openRemote(a) else onTap(a) }
    fun railLong(a: Activity) { if (PlayTarget.enabled()) askExit(a) }
    private fun glassOn(): Boolean = try { MtGlass.on() } catch (_: Throwable) { false }
    private fun capBg(c: Context, color: Int): android.graphics.drawable.Drawable {
        val r = dp(c, 24).toFloat()
        if (glassOn()) return MtGlass.chip(Glass.theme(), r, color, floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r))   // (v1481) نفس زجاج شريط التبويبات من غير بلور حي
        return GradientDrawable().apply { setColor(color); cornerRadii = floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r); setStroke(dp(c, 1), 0x55FFFFFF) }
    }
    private fun pill(c: Context, color: Int): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(c, 24).toFloat(); setStroke(dp(c, 1), 0x55FFFFFF) }

    /** (v612) العلامة الحمرا فوق خالص، ولما تظهر بتزق كل اللي ورا (محتوى الشاشة) لتحت بحشو علوي على الـroot بنفس ارتفاعها — فمابتغطّيش حاجة. لما تختفي الحشو بيتشال. */
    private fun placeBanner(root: View, l: Layer) {
        try {
            val fl = root as? FrameLayout ?: return
            val on = l.banner.visibility == View.VISIBLE
            val h = if (on) dp(fl.context, 24) else 0
            if (l.padApplied != h) {
                fl.setPadding(fl.paddingLeft, (fl.paddingTop - l.padApplied + h).coerceAtLeast(0), fl.paddingRight, fl.paddingBottom)
                l.padApplied = h
            }
            if (on && fl.clipToPadding) fl.clipToPadding = false   // عشان العلامة (اللي بترجع بـtranslationY لحد فوق) ماتتقصّش
            val ty = -h.toFloat()
            if (l.banner.translationY != ty) l.banner.translationY = ty
        } catch (_: Throwable) {}
    }

    /** (v614) لسان طالع من حافة اليمين (زي علامة الاصطياد في المتصفح): الشمال مدوّر والحافة مسطّحة */
    private fun tabBg(c: Context, color: Int): android.graphics.drawable.Drawable {
        val r = dp(c, 18).toFloat()
        if (glassOn()) return if (inStrip(c)) MtGlass.chip(Glass.theme(), dp(c, 19).toFloat(), color) else MtGlass.chip(Glass.theme(), r, color, floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r))   // (v1481)
        if (inStrip(c)) return GradientDrawable().apply { setColor(color); cornerRadius = dp(c, 19).toFloat(); setStroke(dp(c, 1), 0x66FFFFFF) }   // (v801) كبسولة كاملة في الشريط
        return GradientDrawable().apply { setColor(color); cornerRadii = floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r); setStroke(dp(c, 1), 0x66FFFFFF) }
    }
    private fun askExit(a: Activity) {
        // (v1485) نفس دايالوج التطبيق العادي (GAlert) في النص بدل كبسولة Notice فوق الهيدر — ما اتجرّبش على جهاز
        try { GAlert(a).setTitle("📺 وضع التلفزيون").setMessage("تقفل وضع التلفزيون؟").setPositiveButton("اقفل") { _, _ -> exit(a) }.setNegativeButton("لا", null).show() } catch (e: Throwable) { LogStore.err("TvModeFab:askExit", e) }
    }

    private fun disc(color: Int): GradientDrawable = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color); setStroke(2, 0x66FFFFFF) }


    private fun closeFan(l: Layer, animate: Boolean) {
        val sats = ArrayList(l.sats); val sc = l.scrim
        l.sats.clear(); l.scrim = null; l.open = false
        try { l.btn.animate().rotation(0f).setDuration(200L).start() } catch (_: Throwable) {}
        if (sats.isEmpty() && sc == null) return
        fun kill(v: View) { try { (v.parent as? ViewGroup)?.removeView(v) } catch (_: Throwable) {} }
        if (!animate) { sats.forEach { kill(it) }; sc?.let { kill(it) }; return }
        sats.forEach { v -> v.animate().translationX(0f).translationY(0f).alpha(0f).scaleX(0.3f).scaleY(0.3f).setStartDelay(0L).setDuration(180L).setInterpolator(android.view.animation.AccelerateInterpolator()).withEndAction { kill(v) }.start() }
        sc?.animate()?.alpha(0f)?.setDuration(180L)?.withEndAction { kill(sc) }?.start()
    }

    /** (v590) الدايرة الوحيدة: شاشة الكنترولر (جويستيك) — الأوامر بتتبعت للتلفزيون */
    private fun go(a: Activity, which: Int) {
        try { ControllerPad.show(a) } catch (e: Throwable) { LogStore.err("TvModeFab:go", e) }
    }

    private fun paint(a: Activity, l: Layer) {
        val on = PlayTarget.enabled()
        if (l.open && !on) closeFan(l, false)   // (v595) كان بيقفل الدايرة فور فتحها وهو متصل ← زرار الكنترولر ما كانش بيظهر
        val list = tvs
        val prompting = System.currentTimeMillis() < promptUntil && list.isNotEmpty()
        l.banner.visibility = if (on) View.VISIBLE else View.GONE
        try { placeBanner(a.findViewById<View>(android.R.id.content), l) } catch (_: Throwable) {}
        val nt = PlayTarget.nowTitle
        l.capTitle?.text = "📺 ▶  " + (nt ?: "")   // (v589 M3) 📺 = الفيديو شغّال على التلفزيون (مش على الموبايل ده)
        if (nt == null) { l.cap?.visibility = View.GONE; l.capTab?.visibility = View.GONE }
        else {   // (v764) زرار على الحافة أو كبسولة مفتوحة حسب آخر اختيار
            l.cap?.visibility = if (capWanted) View.VISIBLE else View.GONE
            l.capTab?.visibility = if (capWanted) View.GONE else View.VISIBLE
        }
        if (nt != null) startTick()
        l.btn.visibility = if (on || prompting || list.isNotEmpty()) View.VISIBLE else View.GONE   // (v614) بيظهر بس لما يلاقي تلفزيون (أو وهو متصل)   // (v590) وهو متصل الزرار بيفضل ظاهر (أخضر) عشان دوسته تفتح الكنترولر؛ الخروج من الخط الأحمر أو دوسة طويلة   // (v565) متصل ← العلامة تتشال (الخروج من الخط الأحمر تحت)
        l.btn.text = "📺"
        l.ctl?.let { c -> c.visibility = if (on) View.VISIBLE else View.GONE; c.background = if (glassOn()) android.graphics.drawable.LayerDrawable(arrayOf(tabBg(a, 0xF0E53935.toInt()), RemoteDrawable(Glass.theme().text))) else tabBg(a, 0xF0E53935.toInt()) }   // (v614) الكنترولر ظاهر دايمًا وهو متصل · (v1481) أيقونة ريموت تلفزيون بدل الجيم باد
        if (stripItems[a] == null) { l.btn.visibility = View.GONE; l.ctl?.visibility = View.GONE; l.btn.clearAnimation() }   // (v1762) لسانَي 📺 و🎮 العايمين على الحافة اتشالوا من الموبايل خالص (الشريط السفلي فيه تلفزيون وريموت)
        if (railHides(a)) { l.btn.visibility = View.GONE; l.ctl?.visibility = View.GONE; l.capTab?.visibility = View.GONE; l.cap?.visibility = View.GONE }   // (v1482) الشريط الرئيسي فيه 📺 والريموت: العايم القديم (بما فيه ▶ المشغّل المصغّر) بيختفي
        if (on) { l.btn.background = tabBg(a, 0xF02E9E5B.toInt()); l.btn.contentDescription = "وضع التلفزيون شغّال — دوس للخروج" }   // أخضر = متصل
        else {
            l.btn.contentDescription = when {
                list.size == 1 -> "توصّل بـ" + list[0].name
                list.size > 1 -> "في " + list.size + " تلفزيونات — توصّل"
                else -> "وضع التلفزيون"
            }
            l.btn.background = tabBg(a, 0xF0292929.toInt())
        }
        // نبضة خفيفة لما يلاقي تلفزيون جديد (بدل نص «توصّل؟» اللي مابقاش ينفع في دايرة)
        if (prompting && !on) { if (l.btn.animation == null) l.btn.startAnimation(ScaleAnimation(1f, 1.2f, 1f, 1.2f, Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f).apply { duration = 550L; repeatCount = Animation.INFINITE; repeatMode = Animation.REVERSE }) }
        else l.btn.clearAnimation()
    }

    private fun refreshAll() {
        for ((a, l) in layers.toList()) {
            if (a.isDestroyed || a.isFinishing) { layers.remove(a); continue }
            if (l.btn.parent == null || l.banner.parent == null || (l.ctl != null && l.ctl?.parent == null) || (l.cap != null && l.cap?.parent == null) || (l.capTab != null && l.capTab?.parent == null)) attach(a) else paint(a, l)
        }
        for ((a, v) in phoneCtl.toList()) {
            if (a.isDestroyed || a.isFinishing) { phoneCtl.remove(a); continue }
            if (v.parent == null) attachPhoneCtl(a) else paintPhoneCtl(a, v)
        }
        for (cb in listeners) try { cb() } catch (e: Throwable) { LogStore.err("TvModeFab:cb", e) }
    }

    // (v560) الفيديو على التلفزيون خلص/اتقفل من عنده ← الكبسولة تختفي (3 ردود فاضية ورا بعض وإحنا متصلين)
    // (v662) والعكس: متصل والتلفزيون بيشغّل فيديو من عنده (مش مبعوت من الموبايل) ← الكبسولة تظهر بعنوانه، ودوستها تفتح شاشة التحكم
    @Volatile private var watching = false
    @Synchronized private fun startNowWatch() {
        if (watching) return
        if (PlayTarget.nowTitle == null && RemoteClient.state != RemoteClient.St.CONNECTED) return
        watching = true
        Thread {
            var miss = 0
            fun nap(ms: Long) { try { Thread.sleep(ms) } catch (_: InterruptedException) {} }
            try {
                while (resumed > 0) {
                    val stt = RemoteClient.state
                    if (stt != RemoteClient.St.CONNECTED) {
                        if (stt == RemoteClient.St.IDLE) { if (PlayTarget.nowTitle != null) { PlayTarget.nowTitle = null; main.post { refreshAll() } }; break }   // فصلنا نهائيًا
                        miss = 0; nap(3000L); continue   // بيتصل/انقطع مؤقتًا
                    }
                    if (PlayTarget.nowTitle == null) {
                        // مفيش كبسولة: لو التلفزيون فتح مشغّل فيديو من نفسه (ping بيقول ctx=player) ← هات عنوانه واعرض الكبسولة
                        if (RemoteClient.tvCtx == "player" && System.currentTimeMillis() >= PlayTarget.noAutoUntil) {
                            val st = try { RemoteClient.player("state") } catch (_: Throwable) { null }
                            if (st != null && PlayTarget.nowTitle == null && System.currentTimeMillis() >= PlayTarget.noAutoUntil) {
                                applyState(st)
                                PlayTarget.nowTitle = st.optString("title").trim().ifBlank { "فيديو على التلفزيون" }
                                miss = 0; main.post { refreshAll() }
                            }
                        }
                        nap(3000L); continue
                    }
                    nap(2500L)   // (v761) كان 6 ثواني: الشريط بيتصحّح أسرع
                    if (RemoteClient.state != RemoteClient.St.CONNECTED) { miss = 0; continue }
                    val st = try { RemoteClient.player("state") } catch (_: Throwable) { null }
                    if (st == null) miss++ else {
                        miss = 0; applyState(st)
                        val t = st.optString("title").trim()   // الحلقة اللي بعدها اشتغلت ← العنوان يتحدّث
                        if (t.isNotEmpty() && RemoteClient.tvCtx == "player" && t != PlayTarget.nowTitle) { PlayTarget.nowTitle = t; main.post { refreshAll() } }
                    }
                    if (miss >= 6) { PlayTarget.nowTitle = null; main.post { refreshAll() }; miss = 0 }
                }
            } finally { watching = false }
        }.also { it.isDaemon = true }.start()
    }

    // ===== الاكتشاف في الخلفية (والتطبيق ظاهر، واي فاي بس) =====
    private fun onWifi(c: Context): Boolean = try {
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        // (v2214) الموبايل فاتح هوت سبوت: الشبكة النشطة داتا بس التلفزيون واصل على الشبكة المحلية
        (caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) || Lan.hasLocal()
    } catch (_: Throwable) { true }

    @Synchronized private fun startPoll() {
        if (polling) return
        polling = true
        Thread {
            try {
                while (resumed > 0) {
                    val c = app ?: break
                    if (!PlayTarget.enabled() && !busy) {
                        if (onWifi(c)) {
                            val fs = try { RemoteClient.init(c); RemoteClient.discover(2500L) } catch (_: Throwable) { emptyList() }
                            onFound(fs)
                        } else onFound(emptyList())
                    }
                    val wait = if (tvs.isNotEmpty()) 15000L else if (noTvRounds >= 3) 30000L else 8000L   // (v614) بيدوّر دايمًا
                    var t = 0L
                    while (t < wait && resumed > 0) { try { Thread.sleep(500) } catch (_: InterruptedException) {}; t += 500 }
                }
            } catch (e: Throwable) { LogStore.err("TvModeFab:poll", e) } finally { polling = false }
        }.also { it.isDaemon = true }.start()
    }

    /** نتيجة بحث: حدّث القايمة، ولو اتلقى تلفزيون جديد (أو جلسة جديدة) اعرض «توصّل؟» 5 ثواني */
    @Volatile private var emptyRuns = 0
    @Volatile private var lastSig = ""
    @Volatile private var noTvRounds = 0
    private fun onFound(fs: List<RemoteClient.Found>) {
        if (fs.isEmpty() && tvs.isNotEmpty() && ++emptyRuns < 2) return   // (v614) فحصة فاضية واحدة ما تخفّيش الزرار
        if (fs.isNotEmpty()) emptyRuns = 0
        val ids = fs.map { it.id }.toSet()
        val sigNow = ids.joinToString(",") + "|" + tvConnected()   // (v1488) ما نعيدش رسم الشريط في كل فحصة لو مفيش تغيير
        val same = sigNow == lastSig && !(ids.isNotEmpty() && (sessionFresh || ids != seenIds))
        lastSig = sigNow
        noTvRounds = if (fs.isEmpty()) noTvRounds + 1 else 0
        tvs = fs
        if (same) return
        if (ids.isNotEmpty() && (sessionFresh || ids != seenIds)) { promptUntil = System.currentTimeMillis() + PROMPT_MS; main.postDelayed({ refreshAll() }, PROMPT_MS + 100L) }
        if (ids.isNotEmpty()) sessionFresh = false
        seenIds = ids
        main.post { refreshAll() }
    }

    // ===== الدوسة =====
    private fun onTap(a: Activity) {
        if (busy) return
        if (PlayTarget.enabled()) { exit(a); return }
        promptUntil = 0L
        busy = true
        Notice.show(a, "📺 بدوّر على التلفزيونات…", 2500L)
        Thread {
            val fs = try { RemoteClient.init(a); RemoteClient.discover(2500L) } catch (e: Throwable) { LogStore.err("TvModeFab:tap", e); emptyList() }
            tvs = fs
            a.runOnUiThread {
                busy = false
                refreshAll()
                when {
                    fs.isEmpty() -> Notice.show(a, "مفيش تلفزيون ظاهر على الواي فاي — اتأكد إنه شغّال (وعليه Subtitler) وعلى نفس الشبكة", 3800L)
                    fs.size == 1 -> connectTo(a, fs[0])
                    else -> showPicker(a, fs)
                }
            }
        }.also { it.isDaemon = true }.start()
    }

    /** قايمة صغيرة عايمة بالتلفزيونات اللي اتلاقت */
    private fun showPicker(a: Activity, fs: List<RemoteClient.Found>) {
        try {
            picker?.dismiss()
            val paired = try { RemoteClient.pairedList().map { it.id }.toSet() } catch (_: Throwable) { emptySet() }
            val box = LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                background = pill(a, 0xF2232838.toInt()).apply { cornerRadius = dp(a, 16).toFloat() }
                setPadding(dp(a, 6), dp(a, 8), dp(a, 6), dp(a, 8))
            }
            box.addView(TextView(a).apply { text = "📺 اختار التلفزيون"; setTextColor(0xFFB8BDC9.toInt()); textSize = 12f; setPadding(dp(a, 12), dp(a, 4), dp(a, 12), dp(a, 6)) })
            val pw = PopupWindow(box, -2, -2, true)
            pw.isOutsideTouchable = true; pw.elevation = dp(a, 12).toFloat()
            for (f in fs) {
                box.addView(TextView(a).apply {
                    text = f.name + (if (f.id in paired) "" else "  (جديد)"); setTextColor(Color.WHITE); textSize = 15f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 12))
                    setOnClickListener { try { pw.dismiss() } catch (_: Throwable) {}; connectTo(a, f) }
                })
            }
            picker = pw
            pw.showAtLocation(a.window.decorView, Gravity.RIGHT or Gravity.BOTTOM, dp(a, 12), dp(a, 210)); try { Motion.popIn(pw.contentView, true) } catch (_: Throwable) {}
        } catch (e: Throwable) { LogStore.err("TvModeFab:picker", e) }
    }

    /** وصّل بتلفزيون معيّن: مقترن = اتصال على طول، غير كده اقتران الأول */
    private fun connectTo(a: Activity, f: RemoteClient.Found) {
        val tv = try { RemoteClient.pairedList().firstOrNull { it.id == f.id } } catch (_: Throwable) { null }
        if (tv == null) { pairFlow(a, f, ""); return }
        try { tv.ip = f.ip; tv.port = f.port; RemoteClient.saveTv(tv); Cfg.put("tvlink_last", tv.id) } catch (_: Throwable) {}
        enter(a)
    }

    private fun enter(a: Activity) {
        busy = true
        Notice.show(a, "📺 بوصّل بالتلفزيون…", 2500L)
        Thread {
            val ok = try { RemoteClient.ensureConnected(a, 8000L) } catch (e: Throwable) { LogStore.err("TvModeFab:enter", e); false }
            a.runOnUiThread {
                busy = false
                if (ok) {
                    Cfg.put(PlayTarget.KEY, "1")
                    Notice.show(a, "📺 وضع التلفزيون شغّال — اللي تختاره بيتفتح على التلفزيون", 3000L)
                    val cb = afterEnter; afterEnter = null
                    if (cb != null && System.currentTimeMillis() - afterEnterAt < 90_000L) try { cb() } catch (e: Throwable) { LogStore.err("TvModeFab:then", e) }
                } else { afterEnter = null; Notice.show(a, "⚠ ما قدرتش أوصل للتلفزيون — اتأكد إنه شغّال وعلى نفس الواي فاي", 3500L) }
                refreshAll()
            }
        }.also { it.isDaemon = true }.start()
    }

    private fun exit(a: Activity) {
        Cfg.put(PlayTarget.KEY, "0")
        try { RemoteClient.disconnect(a.applicationContext) } catch (_: Throwable) {}
        Notice.show(a, "📱 خرجت من وضع التلفزيون", 2200L)
        refreshAll()
    }

    private fun pairFlow(a: Activity, f: RemoteClient.Found, code: String) {
        busy = true
        Notice.show(a, "📺 بقترن بـ" + f.name + "…", 2500L)
        Thread {
            val r = try { RemoteClient.pair(f, code) } catch (e: Throwable) { LogStore.err("TvModeFab:pair", e); Pair(null, "حصلت مشكلة") }
            a.runOnUiThread {
                busy = false
                val tv = r.first
                when {
                    tv != null -> { Cfg.put("tvlink_last", tv.id); enter(a) }
                    r.second == "need_code" -> askCode(a, f)
                    r.second == "locked" -> Notice.show(a, "🔒 التلفزيون قافل الاقتران دلوقتي — جرّب بعد شوية", 3500L)
                    else -> Notice.show(a, "⚠ " + r.second, 3500L)
                }
            }
        }.also { it.isDaemon = true }.start()
    }

    private fun askCode(a: Activity, f: RemoteClient.Found) {
        val et = EditText(a).apply { inputType = InputType.TYPE_CLASS_NUMBER; hint = "الكود"; gravity = Gravity.CENTER }
        try {
            GAlert(a).setTitle("📺 كود الاقتران").setMessage("اكتب الكود الظاهر على التلفزيون")
                .setView(et)
                .setPositiveButton("اقتران") { _, _ -> pairFlow(a, f, et.text.toString().trim()) }
                .setNegativeButton("إلغاء", null).show()
        } catch (e: Throwable) { LogStore.err("TvModeFab:askCode", e) }
    }
}
