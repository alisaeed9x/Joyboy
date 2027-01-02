package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout

/** (v1979 — بطلب علي) مقاسات موحّدة لكل شرايط التطبيق: الميديا · يوتيوب · المتصفح (الاتنين) · التنزيلات.
 *  H_DP = 56dp ارتفاع المحتوى · MARGIN_DP = 12dp من الجنب · GAP_DP = 6dp بين أي شريطين فوق بعض · ALPHA = شفافية الخلفية. */
object Bars {
    const val H_DP = 56
    const val MARGIN_DP = 10
    const val GAP_DP = 6
    // (v2012 — بطلب علي) الشرايط مصمتة 100%: كان 0x8C (55%) وده اللي كان بيخلي اللي وراها يبان.
    const val ALPHA = 0xFF
}

/** (v117) شريط البوابات السفلي: 🎞 الفيديوهات · 🎵 الموسيقى · 🌐 المتصفح (v189) · 📂 الملفات (v310) · ▶ يوتيوب (v324) — بيظهر في الشاشة الرئيسية وفي المتصفح والملفات
 *  (v324) «المهام» اتشالت من الشريط وبقت زرار عايم (TasksFab)؛ active = -1 يعني مفيش بوابة نشطة (صفحة المهام مفتوحة)
 *  (v312) مؤشّر بيتزحلق تحت البوابة النشطة + قفزة للأيقونة لما تتفعّل */
class BottomNav(act: Activity, private val ui: Ui, private val th: Theme, private var active: Int, private val rail: Boolean = false, private val onPick: (Int) -> Unit) {   // (v462) rail = شريط جانبي رأسي لوضع التابلت (زي يوتيوب التابلت)
    /** (v1574) تشيك لوج: كل دوسة تنقّل بتتسجل (الزرار + المتوقع) قبل التنفيذ */
    private val loggedPick: (Int) -> Unit = { id ->
        try { CheckLog.tap(CheckLog.TOPIC_NAV, "شريط التنقل", "يفتح صفحة «" + (DEFS.getOrNull(id)?.second?.ifBlank { "⋮" } ?: id.toString()) + "»") } catch (_: Throwable) {}
        onPick.invoke(id)
    }
    companion object { const val MORE = 8
        /** (v521) زرار «الريموت» (موبايل/تابلت بس) جنب الفيديوهات — بيفتح الكنترولر الجديد (ControllerPad) مباشرة ومش بوابة عادية */
        const val REMOTE = 12
        /** (v732) زرار «الكليبورد»: بيفتح سجل الكليبورد الدائم مباشرة (مش بوابة) */
        const val CLIP = 13
        /** (v815) زرار «النت» الحي: مكان «المخزن» في الشريط السفلي — بيعرض سرعة التحميل لايف، ودوسة = صفحة الداتا (جواها لوج النت). «المخزن» راح لـ«المزيد» */
        const val NET = 14
        /** (v821) زرار «ريموت IR»: كتالوج الماركات والموديلات وحفظ البروفايلات (بيفتح مباشرة، مش بوابة) */
        const val IR = 15
        /** (v829) زرار «العناية»: واخد مكان «ريموت IR» في الشريط الأساسي (IR راح لـ«المزيد») — بيفتح CareUi مباشرة */
        const val CARE = 16
        /** (v1482) زرار 📺 التلفزيون في الشريط الرئيسي (بيظهر لما يلاقي تلفزيون قريب؛ أخضر باسمه لو متصل، أحمر لو لأ). الريموت REMOTE بيظهر جنبه وهو متصل بس */
        const val TVB = 19
        /** (v1522) زرار 🕘 «السجل» في الشريط السفلي بين المتصفح وعدّاد النت (بطلب علي): بيفتح شاشة السجل الموحّدة HistRails — مش بوابة ولا بيمسح أيقونة السجل العلوية */
        const val HIST = 20
        /** (v1976) زرار ⬇ «التحميل» بين السجل والنت: بيفتح مركز التحميل (Clint) مباشرة، وعليه بادج أحمر بعدد التحميلات الشغّالة */
        const val DL = 21
        /** (v2365) «نقل» — بيظهر جنب الريموت والتلفزيون متصل */
        const val FTX = 22
        /** (v472) «الذكاء» تبويب اتمسح قديمًا — الرقم 6 محجوز عشان ترقيم البوابات ما يتغيّرش، لكن مش بيظهر في أي حته */
        const val DEAD_AI = 6
        /** (v467) ترتيب الشريط بطلب صاحب التطبيق: الفيديوهات ← يوتيوب ← الموسيقى ← المتصفح ← المزيد.
         *  أي بوابة مش في الشريط بتظهر تلقائيًا جوه «المزيد» — فأي إضافة جديدة هتبان من غير تعديل هنا. */
        val BAR_ORDER = listOf(0, 1, REMOTE, 4, 2, HIST, DL, NET, 8)   // (v2269 — بطلب علي) فيديو وموسيقى زرارين منفصلين
        /** (v475) خلايا يوتيوب الافتراضية (مش بوابات): الرئيسية 9 · الاشتراكات 10 · أنا 11 — بتحل محل خلية «يوتيوب» وانت جواه */
        const val YT_HOME = 9; const val YT_SUBS = 10; const val YT_ME = 11
        /** (v1283) تبويب «الذكاء» (شات المحرك): رقم 17 (6 القديم محجوز ومحذوف) */
        const val AI = 17
        val NORMAL_ORDER = BAR_ORDER
        val YT_ORDER = listOf(0, YT_HOME, YT_SUBS, YT_ME, 2, HIST, NET, MORE)   // (v1522) «السجل» بين المتصفح والنت هنا كمان  // نسخة كاملة وانت في يوتيوب: الموسيقى والمتصفح بيروحوا لـ«المزيد» · (v829) زرار النت بعد «أنا» (كان قبلها)
        val LITE_ORDER = listOf(YT_HOME, YT_SUBS, 0, YT_ME)           // نسخة اللايت: الرئيسية · الاشتراكات · محلي · أنا
        val DEFS = listOf("🎞" to "الفيديوهات", "🎵" to "الموسيقى", "🌐" to "المتصفح", "🗂" to "المخزن", "▶" to "يوتيوب", "⬇" to "مركز التحميل", "" to "", "⚙️" to "الإعدادات", "⋯" to "المزيد",
            "🏠" to "الرئيسية", "📺" to "الاشتراكات", "👤" to "أنا", "📱" to "الريموت", "📎" to "الكليبورد", "📶" to "", "📡" to "ريموت IR", "🩺" to "العناية", "💞" to "الرئيسية", "🗂" to "الأقسام", "📺" to "تلفزيون", "🕘" to "السجل", "⬇" to "التحميل", "📤" to "نقل")   // (v1976) 21 = التحميل
    }
    /** البوابات اللي ورا ⋯ المزيد: أي بوابة مش في الشريط (حاليًا: الملفات 3 · المهام 5 · الذكاء 6 · الإعدادات 7) — الزرار بيتلوّن لما واحدة منهم تبقى هي النشطة */
    private val lite = act.packageName.endsWith(".lite")
    private val tvDev = try { DeviceUi.isTv(act) } catch (_: Throwable) { false }   // (v521) على التلفزيون زرار الريموت مخفي
    private fun normalOrder(): List<Int> { val cu = if (tvDev || lite) null else try { NavCustom.barIds() } catch (_: Throwable) { null }; return withTv(withMusic(cu ?: normalOrder0())) }
    /** (v2269) شريط متخصّص قديم مفيهوش «موسيقى»: تتحط بعد «فيديو» (مفيش شريط علوي يوصّلها) */
    private fun withMusic(b: List<Int>): List<Int> = if (lite || 0 !in b || 1 in b) b else b.toMutableList().also { it.add(it.indexOf(0) + 1, 1) }
    /** (v1482) 📺 (والريموت وهو متصل) أول الشريط على اليمين؛ عدّاد النت بيختفي وهو متصل عشان المكان. من غير تلفزيون قريب: مفيش 📺 ولا ريموت */
    private fun withTv(b: List<Int>): List<Int> {
        if (tvDev || lite || rail) return b.filter { it != TVB }
        val show = try { TvModeFab.tvShown() } catch (_: Throwable) { false }
        val base = b.filter { it != TVB && it != REMOTE }
        if (!show) return base
        val rest = base.filter { it != NET }   // (v2269) مكان: «النت» يختفي طول ما زرار التلفزيون ظاهر
        val tvCells = if (try { TvModeFab.tvConnected() } catch (_: Throwable) { false }) listOf(FTX, TVB) else listOf(TVB)   // (v2269) التلفزيون والريموت زرار واحد
        val mi = rest.indexOf(MORE)   // (v1485) 📺 والريموت جنب «المزيد» على طول (ناحية الشمال) مش أول الشريط
        return if (mi < 0) rest + tvCells else rest.subList(0, mi) + tvCells + rest.subList(mi, rest.size)
    }
    private var ytMode = false   // (v1273) تخصيص الشريط
    private fun normalOrder0(): List<Int> = NORMAL_ORDER.filter { it != REMOTE && !(it == IR && tvDev) && !(it == DL && tvDev) }.map { if (it == NET && tvDev) 3 else it }   // (v815) على التلفزيون «المخزن» يفضل مكانه
    private fun ytOrder(): List<Int> = YT_ORDER.filter { it != NET || !tvDev }   // (v823) على التلفزيون زرار النت مش في الشريط
    private var order: List<Int> = if (lite) LITE_ORDER else normalOrder()   // (v554) زرار الريموت اتشال: وضع التلفزيون بزرار عايم
    private fun cellOf(a: Int): Int = if (a in order) a else if (a == REMOTE && TVB in order) TVB else if (a == 1 && !lite && 0 in order) 0 else if (a == 4 && YT_HOME in order) YT_HOME else if ((a == YT_HOME || a == YT_SUBS || a == YT_ME) && 4 in order) 4 else if (lite) (if (a == 7) YT_ME else -1) else MORE
    // ===== (v608) «المزيد» = صف تاني بينزلق لفوق جنب الصف الأساسي (بدل قايمة منبثقة). الريل (تابلت) لسه بالقايمة =====
    private var moreOpen = false
    /** (v820) بيتنده لما صف «المزيد» يتفتح/يتقفل (كبسولة إعدادات الصفحة بتختفي وهو مفتوح) */
    var onMoreToggle: ((Boolean) -> Unit)? = null
    /** (v1522) فاتح شاشة السجل — Main بتوصّله بالكولباك الكامل (تشغيل من السجل)؛ لو فاضي بنفتح Main بتاب hist */
    var onHist: (() -> Unit)? = null
    /** (v2286) بيتنده قبل فتح مركز التحميل (شاشة السجل بتقفل نفسها) */
    var onDl: (() -> Unit)? = null
    private var moreHost: FrameLayout? = null
    private var moreScroll: android.widget.HorizontalScrollView? = null
    private var moreAnim: android.animation.ValueAnimator? = null
    private class MoreItem(val emoji: String, val label: String, val on: Boolean, val longPress: (() -> Unit)? = null, val tap: () -> Unit) { var badge = 0 }

    private fun animateMore(open: Boolean) {
        val host = moreHost ?: return
        moreOpen = open
        onMoreToggle?.invoke(open)
        val target = if (open) ui.dp(57) + (if (tvDev) 0 else ui.dp(46)) else 0   // (v612) + صف زرار «إرسال التحديث للتلفزيون»
        moreAnim?.cancel()
        val lp0 = host.layoutParams
        moreAnim = android.animation.ValueAnimator.ofInt(lp0.height, target).apply {
            duration = 260L; interpolator = android.view.animation.DecelerateInterpolator(1.6f)
            addUpdateListener { a -> val lp = host.layoutParams; lp.height = a.animatedValue as Int; host.layoutParams = lp }
            start()
        }
        icons.getOrNull(MORE)?.animate()?.rotation(if (open) 90f else 0f)?.setDuration(220L)?.start()
    }

    /** (v855) «المزيد» بقى شبكة مربعات فيها كل الأقسام والميزات (بدل الصف التاني اللي كان بينزلق) */
    private fun toggleMore(act: Activity) { moreSheet(act) }
    private fun collapseMore() { if (moreOpen) animateMore(false) }

    /** (v855) كل الأقسام والميزات مجمّعة في مجموعات (اسم المجموعة ← مربعاتها) */
    private fun moreGroups(act: Activity): List<Pair<String, List<MoreItem>>> {
        // (v861) ترتيب جديد: كل مجموعة مضبوطة على 3 في الصف، والأيقونات مش مكرّرة
        val secs = ArrayList<MoreItem>()
        for (id in listOf(0, 4, 2, 1, 5)) secs.add(MoreItem(DEFS[id].first, if (id == 0) "الفيديوهات" else DEFS[id].second, id == active) { loggedPick(id) })   // (v1303) «الذكاء» اتشال: فيديوهات · يوتيوب · متصفح · موسيقى · مخزن · مهام
        // (v2117 — طلب علي) «مكتبة الترجمات» + «سجل اللوجات» اتدمجوا في بلاطة واحدة (شاشة بتبويبين)، و«أدوات ملفات الترجمة» اتشالت
        if (!tvDev) secs.add(MoreItem("📚", "مكتبة الترجمات", false) { try { TrLibUi(act, ui, th).show() } catch (e: Throwable) { LogStore.err("Nav:trlib", e) } })
        if (!tvDev) secs.add(MoreItem("🗂", "سجل اللوجات", false) { try { LogArchiveUi(act, ui, th).show() } catch (e: Throwable) { LogStore.err("Nav:logs", e) } })   // (v2138) مكان «المشغّلات» (بقت أول الإعدادات)
        val ctl = ArrayList<MoreItem>()
        if (!tvDev && !lite) ctl.add(MoreItem("📱", "الريموت", false) { try { ControllerPad.show(act, null) { navId -> set(navId); collapseMore(); loggedPick(navId) } } catch (e: Throwable) { LogStore.err("Nav:remote", e) } })
        if (!tvDev) ctl.add(MoreItem("📡", "ريموت IR", false) { try { IrCatalogUi.show(act) } catch (e: Throwable) { LogStore.err("Nav:ir", e) } })
        if (!tvDev) ctl.add(MoreItem("📺", "وضع TV", PlayTarget.enabled(), {
            val labels = arrayOf(TvModeFab.alwaysLabel(), TvNotif.label(), "📶  بيانات الهوت سبوت للتلفزيون")
            GAlert(act).setTitle("📺 التلفزيون").setItems(labels) { _, w -> when (w) { 0 -> TvModeFab.toggleAlways(act); 1 -> TvNotif.toggle(act); else -> HotspotLink.ask(act) { Notice.show(act, "📶 اتحفظ", 2000L) } } }.setNegativeButton("إغلاق", null).show()
        }) { TvModeFab.toggle(act) })
        val sys = ArrayList<MoreItem>()
        if (!tvDev) sys.add(MoreItem("▶", "المشغّل: " + PlayerRegistry.chosen().nameAr, false) {
            try {   // (v2264 — طلب علي) دوسة = تبديل للمشغّل اللي بعده على طول
                collapseMore()
                val l = PlayerRegistry.all
                val next = l[(l.indexOfFirst { it.id == PlayerRegistry.chosen().id } + 1) % l.size]
                Cfg.put("player_id", next.id); Notice.show(act, "▶ المشغّل: " + next.nameAr, 2200L)
            } catch (e: Throwable) { LogStore.err("Nav:players", e) }
        })
        val ytH = Cfg.str("yt_maxh", "0").toIntOrNull() ?: 0
        if (!tvDev) sys.add(MoreItem("🎞", "جودة يوتيوب: " + (if (ytH <= 0) "الأعلى" else ytH.toString() + "p"), false) {
            try {
                collapseMore()
                val hs = intArrayOf(0, 1080, 720, 480, 360, 240)
                val labels = hs.map { if (it == 0) "أعلى جودة" else it.toString() + "p" }.toTypedArray()
                GAlert(act).setTitle("🎞 جودة يوتيوب العامة").setItems(labels) { _, w ->
                    Cfg.put("yt_maxh", hs[w].toString()); Notice.show(act, "🎞 جودة يوتيوب: " + labels[w], 2200L); TvQ.askPin(act, hs[w])
                }.setNegativeButton("إلغاء", null).show()
            } catch (e: Throwable) { LogStore.err("Nav:ytq", e) }
        })
        sys.add(MoreItem("📦", "مركز الموديلات", false) { try { collapseMore(); ModelCenterUi(act, ui, th).show() } catch (e: Throwable) { LogStore.err("Nav:models", e) } }.also { it.badge = ModelDl.updCount(); ModelDl.checkUpdates(false, null) })   // (v1594) بادج تحديثات الموديلات على المدخل · (v1532) تنزيل + شريط تقدّم + سرعة + متبقي
        sys.add(MoreItem("📊", "النت والداتا", false) { try { collapseMore(); NetStatsUi(act, ui, th).show() } catch (e: Throwable) { LogStore.err("Nav:net", e) } })
        if (!tvDev) sys.add(MoreItem("🔄", "مركز التحديث", false) { try { if (Design.isNew()) UpdateSheet.show(act) else GhCiUi.show(act) } catch (e: Throwable) { LogStore.err("Nav:gh", e) } }.also { it.badge = Upd.count })   // (v861) تحديث البرنامج + تحديث التلفزيون + لوج الفشل
        sys.add(MoreItem(DEFS[7].first, "الإعدادات", 7 == active) { loggedPick(7) })
        if (!tvDev) sys.add(MoreItem("🌐", "إعدادات المتصفح", false) { try { collapseMore(); act.startActivity(android.content.Intent(act, com.jhaiian.clint.settings.SettingsActivity::class.java)) } catch (e: Throwable) { LogStore.err("Nav:browserSettings", e) } })   // (v1946) اختصار لإعدادات المتصفح (Clint) من «المزيد»
        return listOf("الأقسام" to secs, "تحكم وريموت" to ctl, "النظام والتحديث" to sys)
    }

    private fun keyOf(m: MoreItem): String = m.label.substringBefore(":")
    /** (v1273) كتالوج بلاطات «المزيد» الأصلية للشاشة بتاعة التخصيص: (مفتاح، إيموجي، اسم) */
    fun catalog(act: Activity): List<Triple<String, String, String>> = moreGroups(act).flatMap { g -> g.second.map { Triple(keyOf(it), it.emoji, it.label.substringBefore(":")) } }
    /** (v1273) «المزيد» بعد التخصيص: إخفاء + ترتيب + مجموعة «بلاطاتي» لأقسام الإعدادات المضافة */
    private fun customGroups(act: Activity): List<Pair<String, List<MoreItem>>> {
        val raw = moreGroups(act)
        if (tvDev) return raw
        return try {
            val hide = NavCustom.moreHide(); val ord = NavCustom.moreOrder()
            fun rank(k: String): Int = ord.indexOf(k).let { if (it < 0) 10000 else it }
            val out = ArrayList<Pair<String, List<MoreItem>>>()
            for ((t, l) in raw) out.add(t to l.filter { keyOf(it) !in hide }.sortedBy { rank(keyOf(it)) })
            val ex = NavCustom.moreExtras().map { id -> val (e, n) = NavCustom.split(NavCustom.tabLabel(id)); MoreItem(e, n, false) { NavCustom.open(act, id) } }
            if (ex.isNotEmpty()) out.add("بلاطاتي" to ex)
            out
        } catch (e: Throwable) { LogStore.err("Nav:cust", e); raw }
    }

    private fun tileView(act: Activity, t: MoreItem, onDone: () -> Unit): View {
        if (!Design.isNeo()) return tileViewClassic(act, t, onDone)
        val inner = tileInner(act, t, onDone)
        if (t.badge <= 0) return inner
        return FrameLayout(act).apply {
            addView(inner, FrameLayout.LayoutParams(-1, -1))
            addView(android.widget.TextView(act).apply {
                text = if (t.badge > 99) "99+" else t.badge.toString(); textSize = 10f; setTextColor(0xFFFFFFFF.toInt()); gravity = Gravity.CENTER; includeFontPadding = false
                setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(ui.dp(5), 0, ui.dp(5), 0); minWidth = ui.dp(18)
                background = GradientDrawable().apply { setColor(th.danger); cornerRadius = ui.dp(9).toFloat() }
            }, FrameLayout.LayoutParams(-2, ui.dp(18), Gravity.TOP or Gravity.END).apply { setMargins(ui.dp(6), ui.dp(6), ui.dp(6), 0) })
        }
    }

    private fun tileInner(act: Activity, t: MoreItem, onDone: () -> Unit): View = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(ui.dp(2), ui.dp(8), ui.dp(2), ui.dp(7))   // (v991) بلاطات أصغر عشان تتسع كلها (4 في الصف على الموبايل)
        val dens = resources.displayMetrics.density
        val fx = JbUi.fx(act)
        background = JbUi.surface(th, ui.dp(18).toFloat(), dens, t.on)
        minimumHeight = ui.dp(72)
        val ic = IconTextView(act).apply {
            text = t.emoji; textSize = 22f; gravity = Gravity.CENTER; includeFontPadding = false; setTextColor(th.primary)
            if (fx) setShadowLayer(ui.dp(6).toFloat(), 0f, 0f, JbUi.alpha(th.primary, 0.6f))
        }
        val cut = t.label.indexOf(": ")   // «المشغّل: الأساسي» ← الاسم في سطر والقيمة تحته
        val lb = ui.text(if (cut > 0) t.label.substring(0, cut) else t.label, 11.5f, if (t.on) th.primary else th.text, true).apply { gravity = Gravity.CENTER; maxLines = 2; setPadding(0, ui.dp(5), 0, 0) }
        addView(ic, LinearLayout.LayoutParams(-2, ui.dp(30)))
        addView(lb, LinearLayout.LayoutParams(-1, -2))
        if (cut > 0) addView(ui.text(t.label.substring(cut + 2), 10.5f, th.primary).apply { gravity = Gravity.CENTER; maxLines = 1 }, LinearLayout.LayoutParams(-1, -2))
        isClickable = true; isFocusable = true
        Glass.pressable(this)
        setOnClickListener { onDone(); t.tap() }
        val lpress = t.longPress
        if (lpress != null) setOnLongClickListener { onDone(); lpress(); true }
    }

    /** (v2297 — تصميم اعتمده علي) «المزيد»: نافذة من تحت، وكل صف بيملا العرض كله (الصف الناقص أزراره بتتمدد) */
    private fun moreSheet(act: Activity) {
        if (!Design.isNeo()) return moreSheetClassic(act)
        var d: android.app.Dialog? = null
        val cols = if (rail || act.resources.displayMetrics.widthPixels >= ui.dp(600)) 5 else 4
        val inner = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(10), 0, ui.dp(10), ui.dp(18)) }
        inner.addView(ui.text("كل الأقسام والميزات", 20f, th.text, true).apply { setPadding(ui.dp(6), 0, ui.dp(6), ui.dp(4)) }, LinearLayout.LayoutParams(-1, -2))
        val fx = JbUi.fx(act)
        inner.addView(JbFloor(act, th, fx), LinearLayout.LayoutParams(-1, ui.dp(if (fx) 50 else 16)))
        for ((title, tiles) in customGroups(act)) {
            if (tiles.isEmpty()) continue
            inner.addView(ui.text(title, 12.5f, th.muted, true).apply { setPadding(ui.dp(6), ui.dp(10), ui.dp(6), 0) }, LinearLayout.LayoutParams(-1, -2))
            var at = 0
            while (at < tiles.size) {
                val left = tiles.size - at
                val take = if (left == cols + 1) 3 else minOf(cols, left)   // مفيش زرار لوحده في صف
                val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                inner.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
                for (t in tiles.subList(at, at + take)) row.addView(tileView(act, t) { d?.dismiss() }, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
                at += take
            }
        }
        val sheet = JbSheet.show(act, inner)
        d = sheet
        moreOpen = true; onMoreToggle?.invoke(true)
        sheet.setOnDismissListener { moreOpen = false; onMoreToggle?.invoke(false) }
        TvFocus.attachDialog(act, sheet, th.primary)
    }

    // (v1979) كل الشرايط بنفس الخلفية، بدون أي بلور. (v2012 — بطلب علي) الشفافية بقت 0xFF = مصمت تمامًا.
    // كان الزجاج بيرجّع barSolid لما MtGlass شغّال وth.card مصمت غير كده — بقى رقم واحد لكل الأربعة.
    private fun navBg(): Int = Glass.alpha(th.card, Bars.ALPHA)
    private fun navBgD(): android.graphics.drawable.Drawable =
        notch ?: android.graphics.drawable.ColorDrawable(if (floatMode) 0 else navBg())
    /** (v1485) الشريط جوه صفحة الريموت: دوسة «الريموت» ما تفتحش صفحة تانية فوقها */
    var inRemote = false
    private var floatMode = false   // (v895) شريط عايم: من غير خلفية صلبة — الزجاج بيجي من MtGlassView
    private val icons = ArrayList<IconTextView>()
    private val labels = ArrayList<IconTextView>()
    private val cells = ArrayList<View>()
    private val badges = ArrayList<android.widget.TextView>()   // (v350) عدّاد أحمر فوق الأيقونة
    val view = LinearLayout(act).apply { orientation = if (rail) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; tag = "tvfab_nav" }   // (v562) TvModeFab بيلاقيه عشان يحط خط «وضع التلفزيون» فوقه
    private var rowV: View? = null
    // (v2289 — طلب علي) الصف التاني الثابت فوق الشريط (يوتيوب/المتصفح)
    private val dockAct = act
    private var dockBox: LinearLayout? = null
    private var dockId = -1
    private var dockPaint: (() -> Unit)? = null
    private fun syncDock(force: Boolean = false) {
        val box = dockBox ?: return
        val want = if (active == 4 || active == YT_HOME || active == YT_SUBS || active == YT_ME) 4 else if (active == 2) 2 else -1
        if (want == 2 && !NavPop.has(dockAct, 2)) return   // الميديا رايحة للمتصفح: سيب الصف زي ما هو
        if (want == dockId && !force) { dockPaint?.invoke(); return }
        val paint = if (want >= 0) NavPop.fill(dockAct, box, want) else null
        dockPaint = paint; dockId = if (paint != null) want else -1
        box.visibility = if (paint != null) View.VISIBLE else View.GONE
    }
    private var lineV: View? = null
    private var tinted = false
    private var moving = false
    private val doneMoving = Runnable { moving = false }   // (v1119)
    private var snap = false
    private var navPending = false   // (v911) دوسة تبويب لسه مستنية تخلّص الأنيميشن قبل ما نبدّل الشاشة
    // (v939) عدّاد إعادة محاولة وضع الكبسولة: الخلية لسه ما اتقاستش — بنعيد لحد 10 مرات وبعدين نقف بدل ما ندوّر للأبد
    private var placeTries = 0
    private var capAnim: android.animation.ValueAnimator? = null
    private var firstShow = true   // (v1253) أول ظهور للكبسولة بعد ما تتحط في مكانها بس (كانت بتبان بنص الحجم/في الحافة قبل أول قياس)
    private lateinit var rowLL: LinearLayout
    private val notch: GlassNavBar? = null   // (v2284) شريط مسطّح بشرطة تحت النشط بدل الفتحة
    private val notchOn: Boolean get() = notch != null
    private var notchAnim: android.animation.ValueAnimator? = null

    /** (v2252) iOS: اللي تحت الصباع (أو المختار) بس هو اللي بيتلوّن */
    private fun notchApply(x: Float) {
        var near = -1; var nd = Float.MAX_VALUE
        for (i in order) { val c = cells[i]; if (c.width > 0) { val q = Math.abs(c.left + c.width / 2f - x); if (q < nd) { nd = q; near = i } } }
        for (i in icons.indices) {
            val col = if (i == near) (if (tinted) 0xFFFFFFFF.toInt() else th.primary) else if (tinted) 0xAAFFFFFF.toInt() else th.muted
            icons[i].setTextColor(col); labels[i].setTextColor(col)
        }
        paintTv()
    }
    private fun notchPlace(c: View) {
        for (o in icons) { o.animate().cancel(); o.translationY = 0f; o.scaleX = 1f; o.scaleY = 1f; o.alpha = 1f }
        moving = false; notchApply(c.left + c.width / 2f)
    }
    private val glassNav = false   // (v893) تبويب مضيء (lit tab) بدل خط المؤشّر
    private val indicator = View(act).apply {
        background = GradientDrawable().apply {
            if (glassNav) { setColor(MtGlass.selected(th)); cornerRadius = ui.dp(22).toFloat(); setStroke(1, MtGlass.rim(th)) }
            else { setColor(th.primary); cornerRadius = ui.dp(2).toFloat() }
        }
    }

    init {
        val line = View(act).apply { setBackgroundColor(if (MtGlass.on()) MtGlass.rim(th) else th.border) }
        val row = LinearLayout(act).apply {
            orientation = if (rail) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL
            background = navBgD()
                if (notch != null) setPadding(0, ui.dp(4), 0, ui.dp(2))
        }
        // (v336) الأرقام ثابتة (0 فيديوهات · 1 موسيقى · 2 متصفح · 3 ملفات · 4 يوتيوب · 5 مهام) لكن ترتيب العرض: يوتيوب قبل الملفات، والمهام رجعت زرار في الشريط
        val defs = DEFS + (try { NavCustom.customDefs() } catch (_: Throwable) { emptyList() })   // (v1273) أزرار إعدادات مخصّصة بعد الأساسية
        rowLL = row
        defs.forEachIndexed { idx, d ->
            val icon = IconTextView(act).apply { text = d.first; textSize = 16f; gravity = Gravity.CENTER; includeFontPadding = false }
            // (v1860 — بند ٢٢) كل لافتات الشريط سطر واحد: «السجل» بقت كلمة واحدة زي «المتصفح»، وأي لافتة طويلة بتتقص بنقط بدل ما تلف سطرين
            val lab = ui.text(if (lite && idx == 0) "محلي" else if (!lite && idx == 0) "فيديو" else d.second, 11f, th.muted, true).apply {
                gravity = Gravity.CENTER; maxLines = 1; setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val cell = (if (idx == 2) object : LinearLayout(act) {   // (v2107) دوسة 5 ثواني على «المتصفح» = استرجاع آخر جلسة قبل الأحمر
                override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
                    try { VaultHold.watch(this, ev, act) } catch (_: Throwable) {}
                    if (VaultHold.swallowUp(ev)) ev.action = android.view.MotionEvent.ACTION_CANCEL
                    return super.dispatchTouchEvent(ev)
                }
            } else LinearLayout(act)).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, ui.dp(3), 0, ui.dp(2))
                val bdg = android.widget.TextView(act).apply {
                    textSize = 8.5f; setTextColor(0xFFFFFFFF.toInt()); gravity = Gravity.CENTER; includeFontPadding = false
                    setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(ui.dp(3), 0, ui.dp(3), 0); minWidth = ui.dp(14)
                    background = GradientDrawable().apply { setColor(th.danger); cornerRadius = ui.dp(8).toFloat() }   // (v458) لون الثيم بدل أحمر ثابت
                    visibility = View.GONE
                }
                badges.add(bdg)
                val box = FrameLayout(act).apply {
                    addView(icon, if (idx == NET) FrameLayout.LayoutParams(ui.dp(54), ui.dp(30), Gravity.CENTER) else FrameLayout.LayoutParams(ui.dp(24), ui.dp(20), Gravity.CENTER))
                    addView(bdg, FrameLayout.LayoutParams(-2, ui.dp(14), Gravity.TOP or Gravity.END))
                }
                addView(box, if (idx == NET) LinearLayout.LayoutParams(ui.dp(50), ui.dp(20)) else LinearLayout.LayoutParams(ui.dp(38), ui.dp(20)))   // (v1851) كبسولة النت سطر واحد جوه خليتها — كانت سطرين وبارتفاع ٣٠dp فبتطلع فوق «المزيد» وتغطّيه
                addView(lab, LinearLayout.LayoutParams(-2, -2))
                Glass.pressable(this)
                if (idx == TVB) setOnLongClickListener { try { TvModeFab.railLong(act); true } catch (_: Throwable) { false } }
                setOnClickListener { if (idx >= DEFS.size) {   // (v1305) أزرار مخصّصة: قسم إعدادات (s:) أو إعداد مثبّت (p:) بيقلب قيمته
                    val ci = idx - DEFS.size
                    val cts = try { NavCustom.customTabs() } catch (_: Throwable) { emptyList<String>() }
                    if (ci < cts.size) { try { NavCustom.open(act, cts[ci]) } catch (_: Throwable) {} }
                    else {
                        val pk = try { NavCustom.pins().getOrNull(ci - cts.size) } catch (_: Throwable) { null }
                        if (pk != null) {
                            val n = try { AdvRows.toggleKey(pk) } catch (_: Throwable) { null }
                            if (n == null) { try { NavCustom.open(act, AdvRows.tabOf(pk)) } catch (_: Throwable) {} }
                            else { try { labels[idx].text = NavCustom.pinLabel(pk) } catch (_: Throwable) {} }; try { Notice.show(act, (if (n == true) "✅ شغّال: " else "⛔ مقفول: ") + AdvRows.labelOf(pk), 1800L) } catch (_: Throwable) {}
                        }
                    }
                } else if (idx == FTX) { collapseMore(); try { act.startActivity(android.content.Intent(act, FileTransferActivity::class.java)) } catch (e: Throwable) { LogStore.err("Nav:ft", e) } } else if (idx == MORE) { toggleMore(act) } else if (idx == TVB && !TvModeFab.tvConnected()) { try { if (!inRemote) TvModeFab.railTap(act) } catch (e: Throwable) { LogStore.err("Nav:tv", e) } } else if (idx == REMOTE || idx == TVB) { if (!inRemote) { set(idx); try { ControllerPad.show(act, null) { navId -> set(navId); collapseMore(); loggedPick(navId) } } catch (e: Throwable) { LogStore.err("Nav:remote", e) } } } else if (idx == IR) { set(idx); collapseMore(); try { IrCatalogUi.show(act) } catch (e: Throwable) { LogStore.err("Nav:ir", e) } } else if (idx == HIST) { collapseMore(); try { val h = onHist; if (h != null) h() else if (act is com.jhaiian.clint.browser.MainActivity) HistRails.overBrowser(act) else HistRails.open(act) } catch (e: Throwable) { LogStore.err("Nav:hist", e) } } else if (idx == DL) { collapseMore(); onDl?.invoke(); try { if (act is MainActivity) act.openDownloadsPage() else if (act is com.jhaiian.clint.browser.MainActivity) DownloadsInside.overBrowser(act) else if (act !is com.jhaiian.clint.downloads.DownloadsActivity) { NavAnim.set(active, DL); act.startActivity(android.content.Intent(act, com.jhaiian.clint.downloads.DownloadsActivity::class.java)); NavAnim.peek(act) } } catch (e: Throwable) { LogStore.err("Nav:dl", e) } } else if (idx == NET) { collapseMore(); try { NetStatsUi(act, ui, th).show(if (rail) null else this) } catch (e: Throwable) { LogStore.err("Nav:net", e) } } else { collapseMore(); val leaves = act !is MainActivity || idx == 2 || idx == 3 || idx == 4   // (v911) كل اللي بيفتح شاشة تانية (متصفح/مخزن/يوتيوب)؛ التبويبات الداخلية في Main عندها أنيميشنها
                    if (leaves && !rail && cellOf(idx) != cellOf(active) && !navPending) {   // (v911) الشاشات التانية Activity لوحدها: كانت بتتفتح/تتقفل لحظة الدوسة فمفيش عدسة ولا انزلاق ولا ضغطة، والفتح الثقيل كان بيتزامن مع الأنيميشن فيقطّع. دلوقتي الأنيميشن بيخلّص الأول وبعدها الانتقال
                        val prev = active; val inMain = act is MainActivity
                        navPending = true; set(idx)
                        // (v914) الأنيميشن والانتقال مع بعض: الانتقال بيبدأ في أول فريم (والعدسة شغّالة على الشريط القديم وهو بيتلاشى) بدل ما يستنى 300ms
                        val go = Runnable {
                            loggedPick(idx)
                            // Main فاضلة تحت الشاشة الجديدة: نرجّع الكبسولة للتبويب اللي Main لسه عليه بعد ما الانتقال يغطّيها، وإلا لما نرجع هنلاقيها على التبويب اللي مشينا منه — بس لو المستخدم لسه ما بدّلش تبويب تاني في النص
                            if (inMain || (act is com.jhaiian.clint.browser.MainActivity && (idx == HIST || idx == DL))) postDelayed({ if (active == idx) set(prev) }, 600L)
                            postDelayed({ navPending = false }, 600L)
                        }
                    // (v2297) لقطة للشاشة الحالية، ولو رايحين للمتصفح/التحميل وعندنا صورته تظهر الأول
                    NavSnap.arm()
                    if (!(idx == DL && act !is com.jhaiian.clint.browser.MainActivity && NavSnap.cover(act, false) { go.run() })) postOnAnimation(go)
                    } else if (glassNav && !rail && cellOf(idx) != cellOf(active)) {
                        // (v1119) الكبسولة تبدأ تتحرك الأول وبعدها (فريم بعده) تبديل الصفحة التقيل — كان التبديل بيحصل قبل ما الأنيميشن يبدأ فبيبان إنه واقف/بيقفز
                        set(idx); postOnAnimation { loggedPick(idx) }
                    } else loggedPick(idx) } }
            }
            icons.add(icon); labels.add(lab); cells.add(cell)
        }
        fillRow()
        if (!rail && !tvDev && !lite) {
            val box = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(2), ui.dp(3), ui.dp(2), 0); visibility = View.GONE }
            dockBox = box
            view.addView(box, LinearLayout.LayoutParams(-1, -2))
            val onSrc: () -> Unit = { view.post { syncDock(true) } }
            val tick = object : Runnable {
                override fun run() { try { if (view.windowVisibility == View.VISIBLE) dockPaint?.invoke() } catch (_: Throwable) {}; if (view.isAttachedToWindow) view.postDelayed(this, 700L) }
            }
            view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { NavPop.listeners.add(onSrc); syncDock(true); view.post(tick) }
                override fun onViewDetachedFromWindow(v: View) { NavPop.listeners.remove(onSrc); view.removeCallbacks(tick) }
            })
        }
        // (v1482) حالة التلفزيون (قريب/متصل/فصل) بتغيّر خلايا الشريط: 📺 · الريموت · اختفاء عدّاد النت وهو متصل
        if (!rail && !tvDev && !lite) {
            var tvSig = ""
            val tvl: () -> Unit = { act.runOnUiThread { try { val sg = try { TvModeFab.tvShown().toString() + "|" + TvModeFab.tvConnected() + "|" + TvModeFab.tvName() } catch (_: Throwable) { "" }; if (sg.isEmpty() || sg != tvSig) { tvSig = sg; mode(ytMode); paintTv() } } catch (e: Throwable) { LogStore.err("Nav:tvl", e) } } }
            view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { TvModeFab.listeners.add(tvl); TvModeFab.navHosts.add(act); TvModeFab.refresh() }
                override fun onViewDetachedFromWindow(v: View) { TvModeFab.listeners.remove(tvl); TvModeFab.navHosts.remove(act); TvModeFab.refresh() }
            })
        }
        val slop = android.view.ViewConfiguration.get(act).scaledTouchSlop
        val wrap = object : FrameLayout(act) {
            private var dx0 = 0f; private var dy0 = 0f; private var drag = false
            private fun nearest(x: Float): Int { var bi = -1; var bd = Float.MAX_VALUE; cells.forEachIndexed { i, c -> if (c.width > 0 && c.parent != null && c.visibility == View.VISIBLE) { val d = Math.abs(c.left + c.width / 2f - x); if (d < bd) { bd = d; bi = i } } }; return bi }
            private var lastNear = -1
            private fun follow(x: Float) {
                if (notchOn) {
                    val vis = cells.filter { it.width > 0 && it.parent != null && it.visibility == View.VISIBLE }; if (vis.isEmpty()) return
                    notchApply(x.coerceIn(vis.minOf { it.left + it.width / 2f }, vis.maxOf { it.left + it.width / 2f }))
                    val nr = nearest(x)
                    if (nr != lastNear) { if (lastNear >= 0) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); lastNear = nr }
                    return
                }
                val iw = indicator.width.toFloat().coerceAtLeast(1f)
                val first = cells.filter { it.width > 0 && it.parent != null && it.visibility == View.VISIBLE }; if (first.isEmpty()) return
                val lo = first.minOf { it.left + it.width / 2f } - iw / 2f; val hi = first.maxOf { it.left + it.width / 2f } - iw / 2f
                Motion.cancelSprings(indicator); indicator.animate().cancel()
                indicator.translationX = (x - iw / 2f).coerceIn(lo, hi)
            }
            override fun onInterceptTouchEvent(e: android.view.MotionEvent): Boolean {
                if (!(glassNav || notchOn) || rail) return false
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> { dx0 = e.x; dy0 = e.y; drag = false }
                    android.view.MotionEvent.ACTION_MOVE -> if (!drag && Math.abs(e.x - dx0) > slop * 1.5f && Math.abs(e.x - dx0) > Math.abs(e.y - dy0) * 1.3f) {
                        drag = true; moving = true; lastNear = -1; indicator.alpha = 1f; indicator.animate().scaleX(1.12f).scaleY(1.1f).setDuration(120L).start(); follow(e.x); return true
                    }
                }
                return false
            }
            override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
                if (!drag) return super.onTouchEvent(e)
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_MOVE -> follow(e.x)
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                        drag = false; indicator.animate().scaleX(1f).scaleY(1f).setDuration(160L).start()
                        val i = if (e.actionMasked == android.view.MotionEvent.ACTION_UP) nearest(e.x) else -1
                        if (i >= 0) { try { cells[i].performClick() } catch (t: Throwable) { LogStore.err("Nav:drag", t) } }
                        postDelayed({ moving = false; place(true) }, 60L)
                    }
                }
                return true
            }
        }
        wrap.addView(row, if (rail) FrameLayout.LayoutParams(-2, -1) else FrameLayout.LayoutParams(-1, -2))
        wrap.addView(indicator, if (rail) FrameLayout.LayoutParams(ui.dp(2), ui.dp(22), Gravity.START or Gravity.CENTER_VERTICAL) else if (glassNav) FrameLayout.LayoutParams(ui.dp(56), ui.dp(46), Gravity.TOP or Gravity.LEFT) else FrameLayout.LayoutParams(ui.dp(16), ui.dp(3), Gravity.TOP or Gravity.LEFT))
        row.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> if (!moving && (snap || notchOn)) { if (place(false)) snap = false } }
        rowV = row; lineV = line
        if (notch != null) line.visibility = View.GONE
        if (rail) { view.addView(wrap, LinearLayout.LayoutParams(0, -1, 1f)); view.addView(line, LinearLayout.LayoutParams(ui.dp(1), -1)) }
        else {
            view.addView(line, LinearLayout.LayoutParams(-1, ui.dp(1)))
            // (v608) الصف التاني (المزيد): ارتفاعه 0 وهو مقفول؛ بيطلع لفوق فوق الصف الأساسي وهو مفتوح
            val host = FrameLayout(act).apply { clipChildren = true; setBackgroundColor(navBg()) }
            val sc = android.widget.HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; layoutDirection = com.tttt.subtitler.I18n.pageDir; overScrollMode = View.OVER_SCROLL_NEVER }
            val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
            if (!tvDev) {   // (v612) زرار عريض فوق صف «المزيد»: إرسال التحديث للتلفزيون
                val upd = ui.text("📤  إرسال التحديث للتلفزيون", 15f, th.primary, true).apply { gravity = Gravity.CENTER; setSingleLine() }
                Glass.pressable(upd)
                upd.setOnClickListener { collapseMore(); try { RemoteClient.forcePushFlow(act) } catch (e: Throwable) { LogStore.err("Nav:pushUpd", e) } }
                col.addView(upd, LinearLayout.LayoutParams(-1, ui.dp(45)))
                col.addView(View(act).apply { setBackgroundColor(th.border) }, LinearLayout.LayoutParams(-1, ui.dp(1)))
            }
            col.addView(sc, LinearLayout.LayoutParams(-1, ui.dp(56)))
            col.addView(View(act).apply { setBackgroundColor(th.border) }, LinearLayout.LayoutParams(-1, ui.dp(1)))
            host.addView(col, FrameLayout.LayoutParams(-1, ui.dp(57) + (if (tvDev) 0 else ui.dp(46)), Gravity.BOTTOM))
            moreHost = host; moreScroll = sc
            view.addView(host, LinearLayout.LayoutParams(-1, 0))
            view.addView(wrap, LinearLayout.LayoutParams(-1, -2))
        }
        if (glassNav) { indicator.alpha = 0f; indicator.postDelayed({ if (indicator.alpha < 1f && !moving) { place(false); indicator.alpha = 1f } }, 900L) }   // (v1253)
        paint()
        badge(4, 0)
        try { badge(MORE, Upd.count) } catch (_: Throwable) {}   // (v1264) الشريط لما يتبني من جديد البادج يرجع
        // (v941) وضع الكبسولة أول مرة تحت الخلية النشطة: الشريط اللي بيتبني في شاشة تانية (متصفح/ملفات/يوتيوب) كان بيسيب الكبسولة على الحافة
        rowLL.post { place(false) }
        startLiveNet(act)
        startLiveDl()
    }

    /** (v1976) بادج أحمر على زرار «التحميل» بعدد التحميلات الشغّالة/المنتظرة دلوقتي (بيختفي لما مفيش) — نفس شكل بادج يوتيوب */
    private fun startLiveDl() {
        if (DL !in icons.indices) return
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        var last = -1
        val r = object : Runnable {
            override fun run() {
                try {
                    val n = com.jhaiian.clint.downloads.ClintDownloadManager.downloadsFlow.value.count { it.status in com.jhaiian.clint.downloads.DownloadStatus.RUNNING_OR_QUEUED }
                    if (n != last) { last = n; badge(DL, n) }
                } catch (_: Throwable) {}
                if (view.isAttachedToWindow) h.postDelayed(this, 1000L)
            }
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { last = -1; h.removeCallbacks(r); h.post(r) }
            override fun onViewDetachedFromWindow(v: View) { h.removeCallbacks(r) }
        })
    }

    /** (v1860 — بند ٢١) زرار النت بقى عداد استهلاك الجلسة («٤٨ ميجا» · «١٫٢ جيجا») — المربع الأخضر بتاع السرعة وكلمة «النت» اتشالوا */
    private fun startLiveNet(act: Activity) {
        if (NET !in icons.indices) return
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        labels[NET].textSize = 9f
        icons[NET].apply {   // (v1922) فوق: ⇅ + سرعة النت في الثانية (بتتحدّث كل ثانيتين) · تحت: الميجات المستهلكة
            text = "⇅"; textSize = 10f; maxLines = 1; setSingleLine()
            ellipsize = null
            background = null
            setTextColor(labels[NET].currentTextColor)
        }
        val uid = android.os.Process.myUid()
        var lastB = -1L; var lastAt = 0L
        val r = object : Runnable {
            override fun run() {
                try {
                    val l = labels[NET]
                    val t = NetUse.sessionText()   // (v1922) من غير كلمة «الداتا»
                    if (l.text != t) l.text = t
                    val rx = android.net.TrafficStats.getUidRxBytes(uid); val tx = android.net.TrafficStats.getUidTxBytes(uid)
                    val now = android.os.SystemClock.elapsedRealtime()
                    var sp = ""
                    if (rx >= 0L && tx >= 0L) {
                        val tot = rx + tx
                        if (lastB >= 0L && now > lastAt) {
                            val bps = maxOf(0L, tot - lastB) * 1000.0 / (now - lastAt)
                            sp = if (bps < 1024.0) String.format(java.util.Locale.US, "%.0fB/s", bps)
                                 else if (bps < 1048576.0) String.format(java.util.Locale.US, "%.0fK/s", bps / 1024.0)
                                 else String.format(java.util.Locale.US, "%.1fM/s", bps / 1048576.0)
                        }
                        lastB = tot; lastAt = now
                    }
                    val st = "⇅ " + (if (sp.isEmpty()) "0B/s" else sp)
                    if (icons[NET].text.toString() != st) icons[NET].text = st
                } catch (_: Throwable) {}
                if (view.isAttachedToWindow) h.postDelayed(this, 2000L)
            }
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { lastB = -1L; h.removeCallbacks(r); h.post(r) }
            override fun onViewDetachedFromWindow(v: View) { h.removeCallbacks(r) }
        })
    }

    /** (v350) عدّاد أحمر فوق أيقونة البوابة؛ 0 = مخفي */
    /** (v895) الشريط عايم فوق المحتوى جوه زجاج حقيقي (MtFloat): شيل الخلفية الصلبة والخط العلوي */
    fun floatGlass() {
        floatMode = true
        if (notch != null) {
            view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { bareHost() }
                override fun onViewDetachedFromWindow(v: View) {}
            })
            paint(); lineV?.visibility = View.GONE; return
        }
        notchAnim?.cancel(); rowLL.setPadding(0, 0, 0, 0); indicator.visibility = View.VISIBLE
        for (o in icons) { o.animate().cancel(); o.translationY = 0f; o.scaleX = 1f; o.scaleY = 1f; o.alpha = 1f }
        paint(); rowLL.background = android.graphics.drawable.ColorDrawable(0); lineV?.visibility = View.GONE }
    private fun bareHost() {
        val p = view.parent as? android.view.ViewGroup ?: return
        p.background = null; p.clipToOutline = false; p.clipChildren = false; p.clipToPadding = false
        val lp = p.layoutParams ?: return
        if (lp.height != -2) { lp.height = -2; p.layoutParams = lp }
    }
    fun badge(i: Int, n: Int) {
        for (k in (if (i == 4) listOf(4, YT_SUBS) else listOf(i))) {   // (v475) عدّاد يوتيوب الجديد بيظهر كمان على خلية «الاشتراكات»
            val b = badges.getOrNull(k) ?: continue
            b.text = if (n > 99) "99+" else n.toString()
            b.visibility = if (n > 0) View.VISIBLE else View.GONE
        }
    }

    private fun fillRow() {
        val row = rowLL
        row.removeAllViews()
        for (id in order) {
            val c = cells[id]
            if (rail) row.addView(c, LinearLayout.LayoutParams(ui.dp(76), ui.dp(66)))   // (v462) خلايا الريل مكدّسة رأسيًا
            else row.addView(c, LinearLayout.LayoutParams(0, ui.dp(56), 1f))             // (v458) شريط تنقّل بارتفاع قياسي 56dp
        }
    }
    /** (v475) وانت في يوتيوب (نسخة كاملة) الشريط بيعرض الرئيسية/الاشتراكات/أنا بدل «يوتيوب»؛ اللايت ترتيبه ثابت */
    fun mode(inYoutube: Boolean) {
        ytMode = inYoutube
        // (v1323) موبايل/تابلت: الشريط مبقاش بيتحوّل لخلايا يوتيوب جوه يوتيوب (التبديل كان بيعمل ناتش/تداخل في كبسولة الفوكس وقت التنقل) — التبويبات بقت في ريل جانبي شمال جوه صفحة يوتيوب نفسها. التلفزيون واللايت زي ما هما
        val o = if (lite) LITE_ORDER else if (inYoutube && !tvDev) normalOrder() else if (inYoutube) ytOrder() else normalOrder()
        if (o == order) return
        order = o; snap = true; indicator.animate().cancel(); moving = false; indicator.alpha = 0f
        fillRow(); paint(); rowLL.requestLayout()
        rowLL.post { if (place(false)) snap = false; showInd() }
        indicator.postDelayed({ if (indicator.alpha < 1f) { indicator.alpha = 1f } }, 700L)
    }

    /** (v1246) الكبسولة بتظهر بعد ما تتحط في مكانها (كانت بتبان نصها قبل ما الخلايا تتقاس) */
    private fun showInd() { try { indicator.animate().cancel(); indicator.animate().setStartDelay(0L).alpha(1f).setDuration(140L).start() } catch (_: Throwable) {} }

    private fun place(animate: Boolean): Boolean {
        indicator.visibility = if (cellOf(active) in cells.indices) View.VISIBLE else View.INVISIBLE
        val c = cells.getOrNull(cellOf(active)) ?: return false
        if (rail) {   // (v462) المؤشر شريط رأسي بيتحرك على Y
            if (c.height == 0) { if (placeTries++ < 10) rowLL.post { place(false) }; return false }
            val y = (c.top + c.height / 2 - ui.dp(11)).toFloat()
            if (animate) { moving = true; indicator.animate().cancel(); indicator.animate().setStartDelay(0L).translationY(y).setDuration(300L).setInterpolator(MtGlass.EXPO_OUT).start(); indicator.removeCallbacks(doneMoving); indicator.postDelayed(doneMoving, 340L) }   // (v1119) من غير withEndAction: أي listener بيخلّي الأنيميشن يمشي على الـUI thread ويتقطّع، من غيره بيمشي على الـRenderThread
            else { indicator.animate().cancel(); moving = false; indicator.translationY = y }
            placeTries = 0
            return true
        }
        if (c.width == 0) { if (placeTries++ < 10) rowLL.post { place(animate) }; return false }
        placeTries = 0
        if (notchOn) { indicator.visibility = View.GONE; notchPlace(c); return true }
        var iw = ui.dp(16)
        if (!glassNav && !rail) indicator.translationY = (c.height - ui.dp(5)).toFloat()
        if (glassNav) {   // (v893) المؤشّر = كبسولة زجاجية مضيئة بعرض الخلية تقريبًا
            iw = minOf(c.width - ui.dp(10), ui.dp(72)); val ih = ui.dp(46)
            val lp = indicator.layoutParams as FrameLayout.LayoutParams
            if (lp.width != iw || lp.height != ih) { lp.width = iw; lp.height = ih; indicator.layoutParams = lp }
            indicator.translationY = ui.dp(5).toFloat()
        }
        val x = (c.left + (c.width - iw) / 2).toFloat()
        if (animate) {
            moving = true
            indicator.animate().cancel()
            Motion.cancelSprings(indicator); capAnim?.cancel()
            val x0 = indicator.translationX
            if (glassNav && !rail && Design.isNew() && Math.abs(x - x0) > ui.dp(8)) {   // (v1252) الانتقال: الكبسولة تصغّر لنقطة صغيرة في النص بين التبويبين وبعدين تكبر حوالين التبويب الجديد
                indicator.pivotX = indicator.width / 2f; indicator.pivotY = indicator.height / 2f
                capAnim = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 420L; interpolator = android.view.animation.PathInterpolator(0.25f, 0.9f, 0.3f, 1f)
                    addUpdateListener { a ->
                        val p = a.animatedValue as Float; val k = Math.sin(Math.PI * Math.min(1f, p).toDouble()).toFloat()
                        indicator.translationX = x0 + (x - x0) * p
                        indicator.scaleX = 1f - 0.68f * k; indicator.scaleY = 1f - 0.3f * k
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() { override fun onAnimationEnd(an: android.animation.Animator) { indicator.scaleX = 1f; indicator.scaleY = 1f } })
                    start()
                }
            } else Motion.spring(indicator, androidx.dynamicanimation.animation.DynamicAnimation.TRANSLATION_X, x, 330f, 0.86f)
            indicator.removeCallbacks(doneMoving); indicator.postDelayed(doneMoving, 360L)   // (v1119) RenderThread
        } else {
            indicator.animate().cancel(); Motion.cancelSprings(indicator); capAnim?.cancel(); moving = false
            indicator.translationX = x
            if (firstShow && glassNav) { firstShow = false; if (indicator.alpha < 1f) indicator.alpha = 1f }
        }
        return true
    }

    /** (v897) عدسة MeeTube: (من خلية · لخلية · لما العدسة تهدى) ← true لو العدسة شغّالة (الكبسولة بتستنى وتظهر بعدها) · false = زحلقة عادية */
    var lensHook: ((View, View, () -> Unit) -> Boolean)? = null

    /** (v2041) رجّع المؤشر لتبويب الشاشة نفسها فورًا من غير حركة (الشاشات الحيّة بتحتفظ بآخر دوسة) */
    fun snapTo(i: Int) {
        active = i; paint(); syncDock()
        indicator.animate().cancel(); Motion.cancelSprings(indicator); capAnim?.cancel(); moving = false
        indicator.scaleX = 1f; indicator.scaleY = 1f; indicator.alpha = 1f
        place(false)
    }

    fun set(i: Int) {
        val before = cellOf(active)
        val changed = cellOf(i) != before
        active = i; paint(); syncDock()
        if (snap) { rowLL.requestLayout(); rowLL.post { if (place(false)) snap = false; showInd() } }
        else if (changed) {
            val from = cells.getOrNull(before); val to = cells.getOrNull(cellOf(i))
            var lensOn = false
            val hook = lensHook
            if (hook != null && !rail && !notchOn && from != null && to != null && to.width > 0 && glassNav) {
                try {
                    lensOn = hook(from, to) { indicator.animate().cancel(); indicator.animate().setStartDelay(0L).alpha(1f).setDuration(180L).start() }
                } catch (e: Throwable) { lensOn = false; LogStore.err("Nav:lens", e) }
            }
            if (lensOn) {
                indicator.animate().cancel(); indicator.alpha = 0f; place(false)
                indicator.postDelayed({ if (indicator.alpha < 1f) { indicator.alpha = 1f; place(false) } }, 900L)
            }
            // الكبسولة تستنى لحد ما العدسة تهدى؛ لو إشعار التهدئة ضاع (الأكتفيتي اتقفلت في النص) الـ900ms دي بترجّعها بدل ما تفضل مختفية
            else { indicator.alpha = 1f; place(true) }
            if (!notchOn) icons.getOrNull(cellOf(i))?.let { Motion.bounce(it) }
        }
    }
    /** (v135) نص تحت أيقونة البوابة (بيتغيّر لـ «المهام (2)» لما فيه مهام شغّالة) */
    fun label(i: Int, t: String) { if (i in labels.indices) labels[i].text = t }
    /** (v198) لون الشريط وهو مشغّل الموسيقى مفتوح (بيتبع لون الغلاف)؛ null = رجّعه للثيم */
    fun tint(c: Int?) {
        tinted = c != null
        // (v923) الشريط العايم: كان بيتلوّن بمربع صلب (ColorDrawable) فوق كبسولة الزجاج = شكل مربع بنفسجي غير منتظم. دلوقتي كبسولة مدوّرة شبه شفافة بنفس استدارة الزجاج
        val soft = if (c != null) (c and 0x00FFFFFF) or 0x55000000.toInt() else 0   // (v927) أشفّ: نفس شفافية الزجاج في باقي الصفحات
        notch?.tint = c
        rowV?.background = if (c != null && !notchOn) { if (floatMode) GradientDrawable().apply { setColor(soft); cornerRadius = ui.dp(28).toFloat() } else android.graphics.drawable.ColorDrawable(c) } else navBgD()
        moreHost?.setBackgroundColor(if (c != null) (if (floatMode) soft else c) else if (floatMode) 0 else navBg())
        lineV?.setBackgroundColor(if (notchOn) 0 else if (c != null) 0x22FFFFFF else if (MtGlass.on()) MtGlass.rim(th) else th.border)
        paint()
    }
    /** (v1482) 📺 والريموت: أخضر لو متصل وأحمر لو لأ، واسم التلفزيون تحت 📺، والريموت أيقونة مرسومة بدل 📱 — ما اتجرّبش على جهاز */
    private fun paintTv() {
        try {
            if (rail || TVB !in icons.indices) return
            val conn = TvModeFab.tvConnected()
            val col = if (conn) th.success else th.danger
            icons[TVB].setTextColor(col); labels[TVB].setTextColor(col)
            // (v2269) زرار واحد: 📺 قبل الاتصال، ويتحوّل «ريموت» بعده
            val nm = if (conn) "ريموت" else "تلفزيون"
            if (labels[TVB].text.toString() != nm) labels[TVB].text = nm
            icons[TVB].text = if (conn) "" else "📺"
            icons[TVB].background = if (conn) RemoteDrawable(col) else null
            if (REMOTE in icons.indices) { icons[REMOTE].text = ""; icons[REMOTE].background = RemoteDrawable(col); labels[REMOTE].setTextColor(col) }
        } catch (e: Throwable) { LogStore.err("Nav:paintTv", e) }
    }
    private fun paint() {
        for (i in icons.indices) {
            val on = i == cellOf(active)
            val off = if (tinted) 0xAAFFFFFF.toInt() else if (notchOn) th.muted else if (glassNav) MtGlass.navInactive(th) else th.muted
            val onC = if (tinted) 0xFFFFFFFF.toInt() else if (glassNav) th.text else th.primary   // (v923) على لون مصبوغ (مخفي/غلاف موسيقى) الأيقونة النشطة بيضا مش لون الثيم
            icons[i].setTextColor(if (notchOn && on && !tinted) th.primary else if (on) onC else off)
            labels[i].setTextColor(if (notchOn && on && !tinted) th.primary else if (on) onC else off)
        }
        paintTv()
        (indicator.background as? GradientDrawable)?.setColor(if (glassNav) (if (tinted) 0x33FFFFFF else MtGlass.selected(th)) else if (tinted) 0xFFFFFFFF.toInt() else th.primary)
        if (glassNav && !tinted && Design.isNew()) {   // (v1250) كبسولة زجاج شفاف فوق زجاج الشريط (طبقتين): لمعة بيضا من فوق وحد مضيء، من غير لون صلب
            (indicator.background as? GradientDrawable)?.apply {
                if (th.isLight) { colors = intArrayOf(0x99FFFFFF.toInt(), 0x33FFFFFF); setStroke(ui.dp(1), 0xCCFFFFFF.toInt()) }
                else { colors = intArrayOf(0x40FFFFFF, 0x14FFFFFF); setStroke(ui.dp(1), 0x66FFFFFF) }
                orientation = GradientDrawable.Orientation.TOP_BOTTOM
            }
        }
    }

    // ── الشكل القديم (قبل v2299) — ممنوع يتعدّل ──
    private fun moreSheetClassic(act: Activity) {
        var d: android.app.Dialog? = null
        val cols = if (rail || act.resources.displayMetrics.widthPixels >= ui.dp(600)) 5 else 4
        val inner = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(10), 0, ui.dp(10), ui.dp(18)) }
        for ((title, tiles) in customGroups(act)) {
            if (tiles.isEmpty()) continue
            inner.addView(ui.text(title, 12.5f, th.muted, true).apply { setPadding(ui.dp(6), ui.dp(10), ui.dp(6), 0) }, LinearLayout.LayoutParams(-1, -2))
            var at = 0
            while (at < tiles.size) {
                val left = tiles.size - at
                val take = if (left == cols + 1) 3 else minOf(cols, left)   // مفيش زرار لوحده في صف
                val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                inner.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
                for (t in tiles.subList(at, at + take)) row.addView(tileViewClassic(act, t) { d?.dismiss() }, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
                at += take
            }
        }
        val sheet = JbSheet.show(act, inner)
        d = sheet
        moreOpen = true; onMoreToggle?.invoke(true)
        sheet.setOnDismissListener { moreOpen = false; onMoreToggle?.invoke(false) }
        TvFocus.attachDialog(act, sheet, th.primary)
    }

    private fun tileViewClassic(act: Activity, t: MoreItem, onDone: () -> Unit): View {
        val inner = tileInnerClassic(act, t, onDone)
        if (t.badge <= 0) return inner
        return FrameLayout(act).apply {
            addView(inner, FrameLayout.LayoutParams(-1, -1))
            addView(android.widget.TextView(act).apply {
                text = if (t.badge > 99) "99+" else t.badge.toString(); textSize = 10f; setTextColor(0xFFFFFFFF.toInt()); gravity = Gravity.CENTER; includeFontPadding = false
                setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(ui.dp(5), 0, ui.dp(5), 0); minWidth = ui.dp(18)
                background = GradientDrawable().apply { setColor(0xFFE53935.toInt()); cornerRadius = ui.dp(9).toFloat() }
            }, FrameLayout.LayoutParams(-2, ui.dp(18), Gravity.TOP or Gravity.END).apply { setMargins(ui.dp(6), ui.dp(6), ui.dp(6), 0) })
        }
    }

    private fun tileInnerClassic(act: Activity, t: MoreItem, onDone: () -> Unit): View = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(ui.dp(2), ui.dp(8), ui.dp(2), ui.dp(7))   // (v991) بلاطات أصغر عشان تتسع كلها (4 في الصف على الموبايل)
        background = if (t.on || tvDev) ui.box(if (t.on) Glass.alpha(th.primary, 0x28) else th.card, if (t.on) th.primary else th.border, 14, if (t.on) 2 else 1) else GlassPanel.cell(ui.dp(20).toFloat(), resources.displayMetrics.density)
        val nw = Design.isNew()   // (v1225) الشكل الجديد: أيقونة جوه دايرة ملوّنة وبلاطة أكبر
        if (nw) setPadding(ui.dp(4), ui.dp(12), ui.dp(4), ui.dp(10))
        val ic = IconTextView(act).apply {
            text = t.emoji; textSize = if (nw) 22f else 21f; gravity = Gravity.CENTER; includeFontPadding = false
            if (nw) background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Glass.alpha(th.primary, 0x26)) }
        }
        val lb = ui.text(t.label, if (nw) 11.5f else 10.5f, if (t.on) th.primary else th.text, true).apply { gravity = Gravity.CENTER; maxLines = 2; setPadding(0, ui.dp(if (nw) 6 else 4), 0, 0) }
        addView(ic, if (nw) LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)) else LinearLayout.LayoutParams(-2, ui.dp(28)))
        addView(lb, LinearLayout.LayoutParams(-1, -2))
        isClickable = true; isFocusable = true
        Glass.pressable(this)
        setOnClickListener { onDone(); t.tap() }
        val lpress = t.longPress
        if (lpress != null) setOnLongClickListener { onDone(); lpress(); true }
    }
}
