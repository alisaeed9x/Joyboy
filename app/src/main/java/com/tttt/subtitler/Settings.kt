package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.*

/** مرجع للمحرك الشغّال حاليًا (بيستخدمه تبويب الشخصيات عشان يستورد المكتشفة تلقائيًا) */

/**
 * (v212) مصدر واحد لأقسام الإعدادات: شاشة الإعدادات اللي بره وقايمة ⚙️ الإعدادات في المشغّل الاتنين بيقروا منه (id + الاسم).
 * قسم جديد يتضاف هنا مرة واحدة ويظهر في الاتنين؛ مفيش قسم في المشغّل ملوش قسم بره.
 */
object SettingsTabs {
    class Sec(val id: String, val label: String, val sub: String, val group: String)
    /** (v235) ترتيب واحد لكل أشكال الإعدادات (شاشة الإعدادات · قايمة ⚙️ في المكتبة · قايمة ⚙️ في المشغّل): كل حاجة جنب أخواتها */
    val sections = listOf(
        Sec("players", "🎬 المشغّلات", "المشغّل الافتراضي والتبديل بينهم · إعدادات وأزرار كل مشغّل", "🎬 المشغّل"),   // (v2136) أول قسم
        // (v1393 — بطلب علي، المرحلة C) 16 قسم ← 11 بنفس ترتيب التصميم المعتمد: كل إعداد في المكان اللي المستخدم بيدوّر فيه عليه طبيعي. التفريغ/الأداء جوه «الترجمة»، الصوت جوه «المشغّل»، اللغة/الأمان/النسخ/اللوجات جوه «عام»، تخصيص البلاطات جوه «المظهر والواجهة»
        Sec("general", "🗣 الترجمة", "الخطة · اللهجة والأسلوب والشدة · اللغة الأساسية · المسرد · التفريغ · التقطيع والتنقيح · محرك الترجمة", "🗣 الترجمة"),
        Sec("keys", "🔑 المفاتيح", "مفاتيح ${EngineRegistry.nm} · مفتاح الوضع البصري · الاستهلاك والكوتة", "🗣 الترجمة"),
        Sec("engines", "🧠 المحركات", "الوضع البصري · الوضع الصوتي · الوضع الهجين — إعدادات وموديلات كل محرك لوحده", "🗣 الترجمة"),
        Sec("youtube", "▶ يوتيوب", "فتح يوتيوب · دخول بالكود · الحساب · الجودة · اللغة · الإشعارات", "▶ يوتيوب"),
        // (v1012) قسم المشغّل: كل ما يخص المشغّل في مكان واحد (كان مبعثر بين يوتيوب والمظهر والخلفية)
        Sec("player", "🎬 المشغّل", "الجودة الافتراضية · السلاسة والفريمات · الخروج من المشغّل · الصوت · ترجمة الملفات الجانبية", "🎬 المشغّل"),
        Sec("look", "🔤 شكل الترجمة", "الخط والحجم · الأنيميشن · كبسولات العدّادات · وضع العرض · اللون · الخلفية · مزامنة التوقيت", "🎨 الشكل"),
        Sec("music", "🎵 الموسيقى", "الكلمات (${EngineRegistry.nm}) · الخط والحجم · الكلمات التلقائية · التعرف على الأغاني · فحص الأغاني", "🎵 الموسيقى"),
        Sec("browser", "🌐 المتصفح", "الحماية والإعلانات · التصفح · محرك البحث · الصفحة الرئيسية · الجودة · مسح البيانات", "🌐 المتصفح"),
        Sec("capture", "🔴 الالتقاط والترجمة الحية", "مراقب صفحات الفيديو في المتصفحات · الترجمة الحية فوق أي تطبيق", "🛠 النظام"),
        Sec("tvset", "📺 التلفزيون", "كل إعدادات التلفزيون في مكان واحد: الشكل والسمات · الخلفية · الأيقونات · الرئيسية والصفوف · الفيديوهات · المتصفح · الصلاة", "📺 التلفزيون"),
        Sec("appearance", "🎨 المظهر والواجهة", "الثيم · التصميم (القديم · الجديد) · الشكل · نوع الجهاز · الحركة والوصول · تخصيص البلاطات", "🎨 الشكل"),
        Sec("update", "🔄 مركز التحديث", "التحديث التلقائي · مراقبة فشل البيلد · تحديث التلفزيون · فتح مركز التحديث", "🛠 النظام"),
        Sec("history", "🕘 السجل", "سجل يوتيوب · مسح السجل والتحميلات · سجل اللوجات · التشيك لوج", "🛠 النظام"),
        Sec("more", "⚙️ عام", "اللغة · الخلفية والتشغيل · البطارية · الأمان والنسخ · الشبكة", "🛠 النظام"))
    val video = sections.filter { it.id != "music" }.map { it.id to it.label }
    val all = sections.map { it.id to it.label }
    private fun sec(id: String) = sections.first { it.id == id }
    fun label(id: String): String = sec(id).label
    fun sub(id: String): String = sec(id).sub
    fun group(id: String): String = sec(id).group
}

/** (v836) المحتوى lazy: [build] بتتنده أول مرة القسم يتفتح بس (قبل كده كل الأقسام كانت بتتبني مع فتح التطبيق). */
class TabDef(val id: String, val label: String, private val build: () -> List<View>, val preview: Boolean = false, val sub: String = "", val group: String = "") {
    private var built: List<View>? = null
    val content: List<View> get() = built ?: build().also { built = it }
    /** (v1824) يمسح الكاش عشان القسم يتبني من جديد بعد ما إعداداته اتغيّرت برمجيًا («رجّع الافتراضي») */
    fun invalidate() { built = null }
}

/** إعدادات على طريقة MX Player: قايمة أقسام (أيقونة · عنوان · وصف) ← دوس على قسم يفتح شاشته ← سهم الرجوع يرجّعك للقايمة. preview = معاينة الترجمة بتظهر فوق المحتوى في الأقسام اللي preview=true */
class TabbedDialog(val act: Activity, val ui: Ui, val title: String, val tabs: List<TabDef>, val preview: View?, private val onClose: () -> Unit) {
    /** (v370) لو اتحط: الإعدادات صفحة جوه التطبيق (تبويب ⚙️) مش دايلوج، و«إغلاق/رجوع من القايمة» بينده ده */
    var embedClose: (() -> Unit)? = null
    private var embedded = false
    private lateinit var root: LinearLayout
    private lateinit var scrollBox: MaxHeightScroll
    val dialog = GDialog(act)
    private val listPage = LinearLayout(act)
    private val bodies = ArrayList<LinearLayout>()
    private val filled = BooleanArray(tabs.size)   // (v836) أي قسم جسمه اتملى فعلًا
    private val rowViews = ArrayList<View>()   // (v480 م7) صفوف القايمة (تلفزيون: التركيز يرجع للصف اللي كنت فيه)
    private val headerViews = ArrayList<View>()   // (v820) عناوين المجموعات (بتتخبّى في العرض المفلتر لإعدادات الصفحة)
    private var filter: Set<String>? = null       // (v820) null = كل الأقسام (الإعدادات الشاملة) · غير كده = أقسام صفحة معيّنة بس (PageSettings)
    private var curTitle = title
    private val tvMode = TvFocus.on(act)
    // (v1014) بحث الإعدادات: مربع فوق + نتايج بتنقل الإعداد الحي نفسه (مش نسخة) وبترجّعه مكانه لما البحث يتقفل
    private var searchEt: EditText? = null
    private var searchPage: LinearLayout? = null
    private var searchIdx: List<SHit>? = null
    private val moved = ArrayList<MV>()
    private var searching = false
    private var silent = false
    private val sh = android.os.Handler(android.os.Looper.getMainLooper())
    private lateinit var frameV: LinearLayout
    private val previewBox = FrameLayout(act)
    private val titleTv: TextView
    private val backTv: TextView
    private var cur = -1
    private var directEntry = false   // (v459) القسم اتفتح مباشرة من بره (مثلًا إعدادات يوتيوب من صفحة يوتيوب): أول رجوع يخرج على طول مش يرجّع لقايمة الإعدادات الرئيسية
    private val split = DeviceUi.isTablet(act) || tvMode   // (v462) وضع التابلت: القايمة والمحتوى جنب بعض (Master-Detail زي يوتيوب/إعدادات التابلت)
    private lateinit var bodyCol: LinearLayout
    private lateinit var splitHint: TextView

    private fun iconOf(l: String): String { val i = l.indexOf(' '); return if (i in 1..4) l.substring(0, i) else "⚙️" }
    private fun nameOf(l: String): String { val i = l.indexOf(' '); return if (i in 1..4) l.substring(i + 1) else l }

    init {
        val th = ui.th
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val dm = act.resources.displayMetrics
        root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(12)); background = ui.jbCard()
            if (Design.isNeo() && !tvMode) background = JbUi.sheetBg(th, act.resources.displayMetrics.density)
        }
        val head = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(0, 0, 0, ui.dp(6)) }
        backTv = IconTextView(act).apply {
            text = "→"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(th.primary); visibility = View.GONE
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10)); background = ui.box(th.surface, th.border, 20)
            Glass.pressable(this)
            setOnClickListener { back() }
        }
        head.addView(backTv, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(10) })
        titleTv = ui.text(title, 17f, th.primary, true)
        head.addView(titleTv, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(IconTextView(act).apply { text = "✕"; textSize = 18f; setTextColor(th.muted); setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)); setOnClickListener { embedClose?.invoke() ?: dialog.dismiss() } })
        root.addView(head, LinearLayout.LayoutParams(-1, -2))
        // (v1014) 🔎 بحث في كل الإعدادات (مطابقة مرنة: تشكيل/همزات/ال/غلطات إملائية بسيطة/مرادفات)
        searchPage = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val sEt = ui.input("🔎 ابحث عن أي إعداد…  (مثلًا: مشغل · صوت · بطارية)", "")
        searchEt = sEt
        sEt.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) {
                if (silent) return
                sh.removeCallbacksAndMessages(null)
                val q = e?.toString() ?: ""
                sh.postDelayed({ runSearch(q) }, 200L)
            }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
        root.addView(sEt, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(4) })

        if (preview != null) { previewBox.addView(preview); previewBox.visibility = View.GONE; root.addView(previewBox, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) }) }

        // صفحة القايمة الرئيسية
        listPage.apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        // (v370) الأقسام صفوف على طريقة MX Player (أيقونة · عنوان · وصف) بدل المربعات — نفس الشكل في الصفحة الكاملة وفي الدايلوج
        var lastGroup = ""
        val tiles = Design.isNeo() && !tvMode && !split   // نيو: كروت اتنين في الصف، والكارت اللي لوحده بياخد العرض كله
        var line: LinearLayout? = null
        tabs.forEachIndexed { i, t ->
            if (t.group.isNotBlank() && t.group != lastGroup) {
                lastGroup = t.group
                line = null
                if (tabs.map { it.group }.distinct().size > 1 && tabs.count { x -> x.group == t.group } > 1) {   // (v454) عنوان المجموعة بشريط لون جنبه · (v459) مجموعة من قسم واحد مالهاش عنوان (كان بيكرر اسم القسم نفسه)
                    val hd = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(6), ui.dp(16), ui.dp(6), ui.dp(4)) }
                    if (!tiles) hd.addView(View(act).apply { background = ui.box(th.primary, th.primary, 3) }, LinearLayout.LayoutParams(ui.dp(4), ui.dp(16)).apply { marginEnd = ui.dp(8) })
                    hd.addView(ui.text(t.group, 13.5f, if (tiles) th.muted else th.primary, true), LinearLayout.LayoutParams(0, -2, 1f))
                    listPage.addView(hd, LinearLayout.LayoutParams(-1, -2))
                    headerViews.add(hd)
                }
            }
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
                setPadding(ui.dp(12), ui.dp(if (tvMode) 15 else 12), ui.dp(12), ui.dp(if (tvMode) 15 else 12)); background = ui.box(th.surface, th.border, 16)
                Glass.pressable(this)
                setOnClickListener { directEntry = false; select(i) }
                // (v487) تلفزيون: مجرد التركيز على قسم بالأسهم بيعرض محتواه جنبه؛ OK أو → بيدخل جواه
                if (tvMode) setOnFocusChangeListener { _, f -> if (f && cur != i) { directEntry = false; select(i, true) } }
            }
            row.addView(IconTextView(act).apply {   // (v454) الأيقونة جوه دايرة بلون الثيم الخفيف
                text = iconOf(t.label); textSize = 20f; gravity = Gravity.CENTER
                background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor((th.primary and 0x00FFFFFF) or (0x26 shl 24)) }
            }, LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)))
            val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            col.addView(ui.text(nameOf(t.label), if (tvMode) 17f else 15.5f, th.text, true))
            // (v927) وصف القسم اتشال (نص شارح)
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(6) })
            row.addView(IconTextView(act).apply { text = "‹"; textSize = 20f; setTextColor(th.muted); gravity = Gravity.CENTER })
            rowViews.add(row)
            if (tiles) {
                row.orientation = LinearLayout.VERTICAL; row.gravity = Gravity.CENTER; row.minimumHeight = ui.dp(104); row.isFocusable = true
                row.background = JbUi.surface(th, ui.dp(18).toFloat(), act.resources.displayMetrics.density)
                row.removeViewAt(row.childCount - 1)   // السهم
                col.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) }
                (col.getChildAt(0) as android.widget.TextView).gravity = Gravity.CENTER
                val cur2 = line?.takeIf { it.childCount < 2 } ?: LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                    .also { listPage.addView(it, LinearLayout.LayoutParams(-1, -2)); line = it }
                cur2.addView(row, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
            } else listPage.addView(row, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(4)) })
        }

        val frame = LinearLayout(act).apply { orientation = if (split) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        frameV = frame
        frame.addView(listPage, if (split) LinearLayout.LayoutParams(ui.dp(if (tvMode) 360 else 300), -2) else LinearLayout.LayoutParams(-1, -2))
        bodyCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        splitHint = ui.text("👈 اختار قسم من القايمة", 14f, th.muted).apply { setPadding(ui.dp(16), ui.dp(24), ui.dp(16), ui.dp(24)) }
        if (split) bodyCol.addView(splitHint)
        tabs.forEach { t ->
            val b = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; visibility = View.GONE }
            bodies.add(b); bodyCol.addView(b, LinearLayout.LayoutParams(-1, -2))
        }
        frame.addView(bodyCol, if (split) LinearLayout.LayoutParams(0, -2, 1f) else LinearLayout.LayoutParams(-1, -2))
        scrollBox = MaxHeightScroll(act, (dm.heightPixels * 0.66f).toInt()).apply { addView(frame) }
        root.addView(scrollBox, LinearLayout.LayoutParams(-1, -2))
        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.CENTER)
            setLayout((dm.widthPixels * 0.95f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        // رجوع (زرار أو سويب): لو جوه قسم يرجع للقايمة، لو في القايمة يقفل الإعدادات
        dialog.onBack = { if (searching) { endSearch(); true } else if (cur >= 0) { back(); true } else false }
        dialog.setOnDismissListener { onClose() }
        showList()
    }

    private fun swapIn(v: View, fromLeft: Boolean) {
        try {
            v.animate().cancel()
            v.alpha = 0f; v.translationX = (if (fromLeft) -1f else 1f) * ui.dp(28).toFloat()
            v.animate().alpha(1f).translationX(0f).setDuration(230).setInterpolator(android.view.animation.DecelerateInterpolator(1.5f)).start()
        } catch (_: Exception) {}
    }

    private fun showList() {
        if (searching) endSearch()
        val prev = cur
        cur = -1; directEntry = false
        if (::splitHint.isInitialized) splitHint.visibility = if (split) View.VISIBLE else View.GONE
        listPage.visibility = View.VISIBLE
        swapIn(listPage, false)
        try { Motion.stagger(listPage, 12, 22L) } catch (_: Throwable) {}
        bodies.forEach { it.visibility = View.GONE }
        previewBox.visibility = View.GONE
        backTv.visibility = View.GONE
        titleTv.text = curTitle
        if (tvMode && split && tabs.isNotEmpty()) select((if (prev >= 0 && isShown(prev)) prev else firstShown()), true)   // (v487) تلفزيون: أول قسم معروض على طول
        if (tvMode && rowViews.isNotEmpty()) TvFocus.focusIn(rowViews.getOrNull(if (isShown(prev)) prev else firstShown()) ?: rowViews[0])   // (v480 م7)
    }

    fun back() {
        if (searching) { endSearch(); return }
        if (tvMode && split) {   // (v487) تلفزيون: Back من جوه القسم = رجوع لقايمة الأقسام؛ ومن القايمة = خروج
            val f = if (embedded) act.currentFocus else (dialog.currentFocus ?: act.currentFocus)
            if (f != null && cur >= 0 && isInBody(f)) { rowViews.getOrNull(cur)?.let { TvFocus.focusIn(it) }; return }
            embedClose?.invoke() ?: dialog.dismiss(); return
        }
        if (split && cur >= 0) { showList(); return }; if (cur >= 0 && !directEntry) showList() else (embedClose?.invoke() ?: dialog.dismiss()) }   // (v459) دخول مباشر: رجوع واحد يخرج · (v462) التابلت: الرجوع بيفرّغ الاختيار بس

    private fun isInBody(v: View): Boolean { var p: android.view.ViewParent? = v.parent; while (p != null) { if (p === bodyCol) return true; p = p.parent }; return false }

    /** (v1824) إعادة بناء قسم بعد «رجّع القسم لافتراضياته» — يشيل جسمه ويبنيه تاني بالقيم الجديدة */
    fun reloadTab(i: Int) {
        if (i !in tabs.indices) return
        try { bodies[i].removeAllViews() } catch (e: Throwable) { LogStore.err("Settings:reload", e) }
        filled[i] = false
        try { tabs[i].invalidate() } catch (e: Throwable) { LogStore.err("Settings:reload", e) }
        searchIdx = null
        if (cur == i) ensureBody(i)
    }

    /** (v836) بيبني محتوى القسم أول مرة بس ويحطه في جسمه الفاضي */
    private fun ensureBody(i: Int) {
        if (filled[i]) return
        filled[i] = true
        try { tabs[i].content.forEach { bodies[i].addView(it) } } catch (e: Throwable) { LogStore.err("Settings:tab:" + tabs[i].id, e) }
    }

    // ===================== (v1014) بحث الإعدادات =====================
    private fun moveInto(v: View, to: android.view.ViewGroup) {
        val p = v.parent as? android.view.ViewGroup ?: return
        moved.add(MV(v, p, p.indexOfChild(v), v.layoutParams))
        p.removeView(v); to.addView(v)
    }

    /** بيرجّع كل إعداد اتنقل لنتايج البحث مكانه الأصلي بالظبط (عكس ترتيب النقل عشان الـindex يفضل صح) */
    private fun restoreMoved() {
        for (m in moved.asReversed()) {
            try {
                (m.v.parent as? android.view.ViewGroup)?.removeView(m.v)
                val at = m.idx.coerceIn(0, m.p.childCount)
                if (m.lp != null) m.p.addView(m.v, at, m.lp) else m.p.addView(m.v, at)
            } catch (e: Throwable) { LogStore.err("Settings:restore", e) }
        }
        moved.clear()
    }

    fun endSearch(clearText: Boolean = true) {
        sh.removeCallbacksAndMessages(null)
        restoreMoved()
        if (searching) {
            searching = false
            try { scrollBox.removeAllViews(); scrollBox.addView(frameV) } catch (_: Throwable) {}
        }
        searchPage?.removeAllViews()
        if (clearText) { silent = true; try { if (!searchEt?.text.isNullOrEmpty()) searchEt?.setText("") } finally { silent = false } }
    }

    private fun walkIdx(g: android.view.ViewGroup, tab: Int, secT: String, out: MutableList<SHit>) {
        var pending: TextView? = null
        val kids = ArrayList<View>(); for (k in 0 until g.childCount) kids.add(g.getChildAt(k))
        for (c in kids) {
            val m = SettingsIdx.meta[c]
            val st = SettingsIdx.sec[c]
            if (m != null) {
                val lab = pending
                out.add(SHit(tab, secT, lab, c, SettingsFuzzy.words(m + " " + (lab?.text ?: "")), SettingsFuzzy.words(secT)))
                pending = null
            } else if (st != null) {
                pending = null
                if (c is android.view.ViewGroup) walkIdx(c, tab, st, out)
            } else if (c is EditText) {
                pending = null
            } else if (c is TextView) {
                if (c.text.isNotBlank() && c.text.length < 160) pending = c
            } else if (c is android.view.ViewGroup) {
                pending = null
                walkIdx(c, tab, secT, out)
            } else pending = null
        }
    }

    private fun buildSearchIndex(): List<SHit> {
        val out = ArrayList<SHit>()
        for (i in tabs.indices) {
            if (!isShown(i)) continue
            ensureBody(i)
            try { walkIdx(bodies[i], i, "", out) } catch (e: Throwable) { LogStore.err("Settings:idx:" + tabs[i].id, e) }
        }
        return out
    }

    private class Sc(val h: SHit, val own: Int, val sec: Int, val tab: Int)

    private fun runSearch(q0: String) {
        val q = q0.trim()
        if (q.isEmpty()) { endSearch(false); return }
        val pg = searchPage ?: return
        restoreMoved()
        if (!searching) { searching = true; try { scrollBox.removeAllViews(); scrollBox.addView(pg) } catch (_: Throwable) {} }
        pg.removeAllViews()
        var idx = searchIdx
        if (idx == null) {
            idx = try { buildSearchIndex() } catch (e: Throwable) { LogStore.err("Settings:index", e); emptyList() }
            searchIdx = idx
        }
        val toks = SettingsFuzzy.queryTokens(q)
        val tabWords = tabs.map { SettingsFuzzy.words(it.label) }
        val scored = ArrayList<Sc>()
        if (toks.isNotEmpty()) for (h in idx) {
            var o = 0; var s = 0; var t = 0
            for (alts in toks) {
                if (SettingsFuzzy.hit(alts, h.ownW)) o++
                else if (SettingsFuzzy.hit(alts, h.secW)) s++
                else if (SettingsFuzzy.hit(alts, tabWords[h.tab])) t++
            }
            if (o + s + t > 0) scored.add(Sc(h, o, s, t))
        }
        var pick: List<Sc> = scored.filter { it.own + it.sec + it.tab == toks.size }.ifEmpty { scored }   // كل الكلمات أولًا، وإلا أي كلمة
        if (pick.any { it.own + it.sec > 0 }) pick = pick.filter { it.own + it.sec > 0 }                 // تطابق على التبويب بس مايزاحمش
        pick = pick.sortedWith(compareByDescending<Sc> { it.own * 4 + it.sec * 2 + it.tab }.thenBy { it.h.tab })
        if (pick.isEmpty()) {
            pg.addView(ui.text("مفيش إعداد مطابق — جرّب كلمة تانية", 13f, ui.th.muted).apply { setPadding(ui.dp(8), ui.dp(22), ui.dp(8), ui.dp(8)) })
            return
        }
        for (sc in pick.take(30)) {
            val h = sc.h
            val card = ui.card()
            val path = tabs[h.tab].label + (if (h.secTitle.isNotBlank()) "  ›  " + h.secTitle.replace(Regex("^[▸▾]\\s*"), "") else "")
            card.addView(ui.text(path, 11.5f, ui.th.primary, true).apply {
                setPadding(0, 0, 0, ui.dp(6)); Glass.pressable(this)
                setOnClickListener { val t = h.tab; endSearch(); select(t) }   // فتح القسم نفسه
            })
            h.label?.let { moveInto(it, card) }
            moveInto(h.ctl, card)
            pg.addView(card)
        }
        if (pick.size > 30) pg.addView(ui.text("＋ " + (pick.size - 30) + " نتيجة تانية — حدّد كلمة البحث أكتر", 12f, ui.th.muted).apply { setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8)) })
    }

    fun select(i: Int, fromFocus: Boolean = false) {
        if (i !in tabs.indices) return
        if (searching) endSearch()
        ensureBody(i)
        cur = i
        if (::splitHint.isInitialized) splitHint.visibility = View.GONE
        listPage.visibility = if (split) View.VISIBLE else View.GONE
        bodies.forEachIndexed { k, b -> b.visibility = if (k == i) View.VISIBLE else View.GONE }
        previewBox.visibility = if (preview != null && tabs[i].preview) View.VISIBLE else View.GONE
        backTv.visibility = View.VISIBLE
        if (!fromFocus) swapIn(bodies[i], true)
        titleTv.text = tabs[i].label
        if (tvMode && !fromFocus) TvFocus.focusIn(bodies[i])   // (v480 م7) أول عنصر في القسم، مش ✕
    }

    fun show(tabId: String? = null) {
        val f = filter
        val tid = tabId ?: if (f != null && f.size == 1) f.first() else null   // (v820) إعدادات صفحة فيها قسم واحد (الموسيقى) بتفتح عليه على طول
        if (tid == null) showList() else tabs.indexOfFirst { it.id == tid }.takeIf { it >= 0 }?.let { directEntry = true; select(it) } ?: showList()
        if (!embedded) dialog.show()
    }

    private fun isShown(i: Int): Boolean { val f = filter; return i in tabs.indices && (f == null || tabs[i].id in f) }
    private fun firstShown(): Int = tabs.indices.firstOrNull { isShown(it) } ?: 0

    /**
     * (v820) عرض مفلتر: بيعرض أقسام معيّنة بس من نفس القايمة (إعدادات الصفحة — PageSettings) ويخبّي الباقي، من غير ما يلمس محتوى الأقسام نفسها.
     * ids = null بيرجّع القايمة الكاملة (الإعدادات الشاملة) — الشاشة الشاملة بتنده كده في كل مرة بتفتح.
     */
    fun setFilter(ids: List<String>?, ttl: String? = null) {
        endSearch()
        searchIdx = null
        searchEt?.visibility = if (ids == null) View.VISIBLE else View.GONE
        filter = ids?.toSet()
        curTitle = if (ids != null && ttl != null) ttl else title
        rowViews.forEachIndexed { i, r -> r.visibility = if (isShown(i)) View.VISIBLE else View.GONE }
        headerViews.forEach { it.visibility = if (filter == null) View.VISIBLE else View.GONE }
        if (cur < 0) titleTv.text = curTitle
    }

    /** (v370) بيطلّع الإعدادات من الدايلوج ويحطها صفحة كاملة جوه [parent] (تبويب ⚙️ في الشريط السفلي) */
    fun embedInto(parent: android.view.ViewGroup) {
        (root.parent as? android.view.ViewGroup)?.removeView(root)
        embedded = true
        root.background = ColorDrawable(ui.th.bg)
        scrollBox.maxH = act.resources.displayMetrics.heightPixels
        root.removeView(scrollBox)
        root.addView(scrollBox, LinearLayout.LayoutParams(-1, 0, 1f))
        parent.addView(root, FrameLayout.LayoutParams(-1, -1))
    }

    /** (v370) في الوضع المدمج: يفتح قسم (أو القايمة لو null) */
    fun showEmbedded(tabId: String? = null) = show(tabId)
}



// ===================== (v1014) فهرس بحث الإعدادات =====================
/** كل ui.switchRow/chips/slider/button بيسجّل نصه هنا، وكل ui.section بيسجّل عنوانه — بحث الإعدادات بيمشي على الـViews الحيّة دي */
object SettingsIdx {
    val meta = java.util.WeakHashMap<View, String>()
    val sec = java.util.WeakHashMap<View, String>()
    fun reg(v: View, text: String) { try { meta[v] = text } catch (_: Throwable) {} }
}

internal class SHit(val tab: Int, val secTitle: String, val label: TextView?, val ctl: View, val ownW: List<String>, val secW: List<String>)
internal class MV(val v: View, val p: android.view.ViewGroup, val idx: Int, val lp: android.view.ViewGroup.LayoutParams?)

/** مطابقة مرنة عربي/إنجليزي: بيشيل التشكيل والتطويل، يوحّد الهمزات (أإآ→ا) والياء/الألف المقصورة والتاء المربوطة، يشيل «ال»، يسامح في غلطة إملائية واحدة (اتنين في الكلمات الطويلة)، ومرادفات قليلة (مشغل=player…) */
object SettingsFuzzy {
    private val STOP = setOf("نوع", "اعداد", "اعدادات", "عايز", "عاوز", "ابحث", "عن", "في", "من", "علي", "على", "ده", "دي", "بتاع", "بتاعه", "اختيار", "setting", "settings", "the")
    private val SYN = mapOf(   // (v1391) اتوسّعت: مرادفات عربي↔إنجليزي لكل تبويب (بند البحث في إعادة التنظيم)
        "مشغل" to listOf("player", "بلاير"), "player" to listOf("مشغل"),
        "ترجمه" to listOf("سبتايتل", "subtitle", "translation"), "سبتايتل" to listOf("ترجمه"), "subtitle" to listOf("ترجمه"), "translation" to listOf("ترجمه"),
        "صوت" to listOf("audio", "volume"), "audio" to listOf("صوت"), "volume" to listOf("صوت"),
        "فيديو" to listOf("video"), "video" to listOf("فيديو"),
        "خلفيه" to listOf("background"), "background" to listOf("خلفيه"), "بطاريه" to listOf("battery"), "battery" to listOf("بطاريه"),
        "مفتاح" to listOf("key", "keys", "مفاتيح"), "مفاتيح" to listOf("مفتاح", "key"), "key" to listOf("مفتاح", "مفاتيح"),
        "جوده" to listOf("quality"), "quality" to listOf("جوده"), "سرعه" to listOf("speed"), "speed" to listOf("سرعه"),
        "ثيم" to listOf("مظهر", "theme"), "مظهر" to listOf("ثيم", "theme"), "theme" to listOf("مظهر", "ثيم"),
        "خط" to listOf("font"), "font" to listOf("خط"), "حجم" to listOf("size"), "لون" to listOf("color"), "color" to listOf("لون"),
        "لهجه" to listOf("dialect"), "dialect" to listOf("لهجه"), "تحميل" to listOf("download"), "download" to listOf("تحميل"),
        "اشعار" to listOf("notification"), "notification" to listOf("اشعار", "تنبيه"), "تنبيه" to listOf("اشعار", "notification"),
        "كلمات" to listOf("lyrics", "اغاني"), "lyrics" to listOf("كلمات"), "موسيقي" to listOf("music", "اغاني", "كلمات"), "music" to listOf("موسيقي", "اغاني"), "اغاني" to listOf("music", "موسيقي"),
        "تلفزيون" to listOf("tv", "تلفاز", "كاست", "شاشه"), "تلفاز" to listOf("تلفزيون", "tv"), "tv" to listOf("تلفزيون", "تلفاز"), "كاست" to listOf("cast", "تلفزيون"), "cast" to listOf("كاست"),
        "ريموت" to listOf("remote", "تلفزيون"), "remote" to listOf("ريموت"),
        "اصطياد" to listOf("capture", "التقاط"), "التقاط" to listOf("capture", "اصطياد"), "capture" to listOf("اصطياد", "التقاط"),
        "متصفح" to listOf("browser"), "browser" to listOf("متصفح"), "تصفح" to listOf("browser", "متصفح"),
        "امان" to listOf("security", "قفل", "بصمه"), "security" to listOf("امان", "قفل"), "قفل" to listOf("lock", "بصمه", "امان"), "lock" to listOf("قفل"), "بصمه" to listOf("fingerprint", "قفل"), "fingerprint" to listOf("بصمه"),
        "نسخ" to listOf("backup", "احتياطي"), "احتياطي" to listOf("backup", "نسخ"), "backup" to listOf("نسخ", "احتياطي"),
        "لوج" to listOf("log", "سجل"), "log" to listOf("لوج", "سجل"), "سجل" to listOf("log", "history", "لوج", "تاريخ"), "تاريخ" to listOf("history", "سجل"), "history" to listOf("تاريخ", "سجل"),
        "موديل" to listOf("model", "موديلات"), "model" to listOf("موديل"),
        "${EngineRegistry.nm}" to listOf(EngineRegistry.current().id), EngineRegistry.current().id to listOf("${EngineRegistry.nm}"),
        "مسرد" to listOf("قاموس", "glossary"), "قاموس" to listOf("مسرد", "glossary", "dictionary"), "glossary" to listOf("مسرد", "قاموس"),
        "ايماات" to listOf("gestures", "سحب"), "gestures" to listOf("ايماات", "سحب"), "سحب" to listOf("swipe", "ايماات"), "swipe" to listOf("سحب"),
        "زوم" to listOf("zoom", "تكبير"), "zoom" to listOf("زوم", "تكبير"), "تكبير" to listOf("zoom", "زوم"),
        "انيميشن" to listOf("animation", "حركه"), "animation" to listOf("انيميشن", "حركه"), "حركه" to listOf("animation", "انيميشن", "انتقالات"),
        "اهتزاز" to listOf("haptic", "هابتك", "حافظ"), "haptic" to listOf("اهتزاز"),
        "بلاطات" to listOf("tiles", "تخصيص"), "tiles" to listOf("بلاطات"), "تخصيص" to listOf("customize", "بلاطات"),
        "تحديث" to listOf("update", "اپديت"), "update" to listOf("تحديث"),
        "لغه" to listOf("language"), "language" to listOf("لغه"),
        "توقيت" to listOf("timing", "مزامنه"), "timing" to listOf("توقيت", "مزامنه"), "مزامنه" to listOf("sync", "توقيت"), "sync" to listOf("مزامنه"),
        "كاش" to listOf("cache", "ذاكره"), "cache" to listOf("كاش"),
        "خصوصيه" to listOf("privacy"), "privacy" to listOf("خصوصيه"), "اعلان" to listOf("ads", "اعلانات"), "ads" to listOf("اعلان", "اعلانات"),
        "تشغيل" to listOf("play", "playback"), "play" to listOf("تشغيل"), "playback" to listOf("تشغيل"),
        "فريم" to listOf("fps", "فريمات", "سلاسه"), "فريمات" to listOf("fps", "فريم"), "fps" to listOf("فريم", "فريمات", "سلاسه"), "سلاسه" to listOf("smooth", "فريمات", "fps"), "smooth" to listOf("سلاسه"),
        "اختصار" to listOf("shortcut"), "shortcut" to listOf("اختصار"),
        "صوره" to listOf("thumbnail", "صور", "غلاف"), "thumbnail" to listOf("صوره", "غلاف"), "غلاف" to listOf("cover", "صوره"), "cover" to listOf("غلاف"),
        "وضع" to listOf("mode"), "mode" to listOf("وضع"))

    fun norm(s: String): String {
        val sb = StringBuilder(s.length)
        for (c0 in s.lowercase()) {
            if (c0 in '\u064B'..'\u0652' || c0 == '\u0670' || c0 == '\u0640') continue
            val c = when (c0) { 'أ', 'إ', 'آ', 'ٱ' -> 'ا'; 'ى' -> 'ي'; 'ة' -> 'ه'; 'ؤ' -> 'و'; 'ئ' -> 'ي'; else -> c0 }
            sb.append(if (c.isLetterOrDigit()) c else ' ')
        }
        return sb.toString()
    }

    fun words(s: String): List<String> = norm(s).split(' ').filter { it.isNotBlank() }.map { if (it.length > 4 && it.startsWith("ال")) it.substring(2) else it }

    /** كل عنصر = كلمة بحث + مرادفاتها (أي واحدة منهم تكفي) */
    fun queryTokens(q: String): List<List<String>> {
        val w = words(q)
        val keep = w.filter { it !in STOP }.ifEmpty { w }
        return keep.map { t -> listOf(t) + (SYN[t] ?: emptyList()) }
    }

    private fun lev(a: String, b: String, lim: Int): Int {
        if (Math.abs(a.length - b.length) > lim) return lim + 1
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (if (a[i - 1] == b[j - 1]) 0 else 1))
            prev = cur
        }
        return prev[b.length]
    }

    private fun one(t: String, words: List<String>): Boolean {
        for (w in words) {
            if (w == t) return true
            if (t.length >= 3 && (w.contains(t) || (w.length >= 3 && t.contains(w)))) return true
            if (t.length >= 4 && w.length >= 4 && lev(t, w, if (t.length >= 8) 2 else 1) <= (if (t.length >= 8) 2 else 1)) return true
        }
        return false
    }

    fun hit(alts: List<String>, words: List<String>): Boolean = alts.any { one(it, words) }
}


/**
 * (v1246) مراجعة الإعدادات: إعدادات كانت بتتقرأ في الكود ومالهاش زرار في أي شاشة (بتشتغل بالقيمة الافتراضية بس).
 * هنا كل واحدة ليها صف في القسم المناسب من الإعدادات الموجودة (نفس القيم الافتراضية بالظبط، فمفيش حاجة بتتغيّر لحد ما تغيّرها).
 */
object AdvRows {
    private class R(val tab: String, val key: String, val label: String, val kind: String, val d: Int = 1, val lo: Int = 0, val hi: Int = 0, val unit: String = "", val scale: Int = 1, val parent: String = "", val parentHideVal: String = "", val sdef: String = "", val inline: Boolean = false)   // (v1391) parent/parentHideVal: صف شرطي — يتخبّى لما مفتاح الأب يساوي القيمة دي (قيمته المحفوظة مش بتتمسح) · (v1398) sdef: الافتراضي النصي لنوع txt · (v1401) inline: الصف اترسم جوه قسم معنوي في التبويب — مش بيظهر في ذيل «إعدادات إضافية» بس التثبيت 📌 في الشريط (labelOf/isOnKey/toggleKey) يفضل شغّال
    private val rows: List<R> get() = listOf(
        R("music", "song_auto_id", "🎵 التعرف التلقائي على اسم الأغنية", "s01", 1, inline = true),   // (v1393) منقول من التفريغ للموسيقى · (v1404) بيترسم inline في قسم «التعرف على الأغاني»
        R("general", "auto_requal", "🔁 إعادة الباتش تلقائيًا لو جودته ضعيفة", "b", 1),   // (v1393) منقول من تبويب الأداء الملغى
        R("general", "ramp_all", "⚡ تسريع بداية الترجمة (باتشات صغيرة الأول)", "b", 1),   // (v1393) منقول من الأداء
        R("general", "onekey_rest_ms", "⏱ راحة المفتاح الواحد بين الطلبات (ثانية)", "int", 8, 0, 60, "ث", 1000),   // (v1393) منقول من الأداء
        R("general", "auto_hard", "🤖 اقتراح الترجمة الصعبة تلقائيًا لو مفيش ترجمة", "s01", 1),
        R("player", "auto_sub", "💬 فتح ملف ترجمة جنب الفيديو تلقائيًا", "s01", 1, inline = true),   // (v1393) منقول للمشغّل · (v1401) بيترسم inline في قسم «ترجمة الملفات الجانبية»
        ) + listOf(   // (v1530) صف «البصري التلقائي» اتلغى مع التوجل — المصدر بقى tr_src في معالج الترجمة
        R("player", "subnet_autosync", "⏱ ضبط توقيت ملف الترجمة من النت تلقائيًا", "b", 1, inline = true),   // (v1393) منقول للمشغّل · (v1401) بيترسم inline في قسم «ترجمة الملفات الجانبية»
        R("player", "player_rot_anim", "🔄 أنيميشن تدوير الشاشة في مشغّل يوتيوب", "s01", 1),
        R("player", "yt_fs_inplace", "⛶ التكبير جوه نفس المشغّل (يوتيوب)", "s01", 1),
        R("player", "yt_page_in_player", "▶ صفحة الفيديو جوه المشغّل (يوتيوب)", "s01", 1),
        R("player", "yt_next_delay", "⏭ ثواني عد «الفيديو الجاي» في يوتيوب", "int", 20, 3, 120, "ث"),
        R("youtube", "yt_prewarm", "🔥 تسخين يوتيوب في الخلفية", "b", 1, inline = true),   // (v1406) بيترسم inline جوه قسم «▶ يوتيوب"
        R("browser", "prewarm_tabs", "🔥 تسخين التبويبات عند فتح التطبيق", "b", 1),
        R("browser", "prot_on", "🔒 إخفاء المحتوى المحمي (للكبار/المخالف) من آخر المشاهدات والسجل والمكتبة — بالاسم والدومين", "b", 1),   // (v2118) افتراضي شغّال
        R("browser", "prot_move", "📂 نقل الفيديوهات المحلية المخالفة (بالاسم) للفولدر الآمن تلقائيًا — محتاج إذن «كل الملفات». الفولدر بيتفتح بـ5 دوسات على المتصفح ← الرقم السري", "b", 1),   // (v2119)
        R("browser", "prot_blur", "🌫 المحمي يظهر مطموس (بلور) باسم «🔒 محتوى محمي» ويتفتح بالرقم السري — في آخر المشاهدات ومكتبة الترجمات وسجل اللوجات. مقفول = يتخبّى خالص. أندرويد أقدم من 12: موزاييك أو بلاطة 🔒 بدل البلور", "b", 1),   // (v2121) افتراضي شغّال
        R("browser", "prot_img", "🖼 كشف المحتوى المخالف من الصورة (محتاج تنزّل موديل الصور من مركز الموديلات ← 🔒 الحماية)", "b", 1),   // (v2120) افتراضي شغّال ولا بيعمل حاجة قبل التنزيل
        R("browser", "pv_on", "🔐 استرجاع آخر جلسة بعد الأحمر (5 دوسات على المتصفح في 3 ثواني ← رقم سري · أو ضغطة 5 ثواني ← بصمة)", "b", 0),   // (v2105) مقفول افتراضيًا — لما يتقفل المخزن بيتمسح   // (v1393) منقول للمتصفح — تسخين تبويبات = سلوك متصفح
        R("capture", "lw_toast_off", "🔕 إخفاء إشعارات الترجمة الحية", "b", 0, parent = "lw_web_off", parentHideVal = "1", inline = true),   // (v1405) بيترسم inline جوه قسم المراقب
        R("capture", "lw_hist_off", "🗑 عدم حفظ سجل الروابط المنسوخة", "b", 0, parent = "lw_web_off", parentHideVal = "1", inline = true),   // (v1405) بيترسم inline جوه قسم المراقب
        R("capture", "lw_clip_off", "⏸ قفل لقط الروابط المنسوخة (السجل يفضل شغّال لوحده)", "b", 0, parent = "lw_web_off", parentHideVal = "1", inline = true),   // (v1398) المفتاح كان شغّال بلا زرار (قرارات علي 28/11) · (v1405) بيترسم inline جوه قسم المراقب
        R("player", "gh_audio_enhance", "🎼 استخراج الصوت الكامل بجودة Opus الأعلى", "b", 0),   // (v1398) المفتاح كان شغّال بلا زرار
        R("update", "gh_every", "⏱ فترة فحص بيلدات GitHub", "int", 30, 15, 720, "د", inline = true),   // (v1398) المفتاح كان شغّال بلا واجهة — القيمة الجديدة بتتطبّق عند إعادة الجدولة التلقائية · (v1410) بيترسم inline جوه قسم التحديثات
        R("player", "subnet_langs", "🌍 لغات البحث عن ترجمة أونلاين", "txt", sdef = "ar,en"),   // (v1398) المفتاح كان شغّال بلا واجهة
        R("capture", "pub_hist_on", "📜 حفظ سجل الصفحات المعروضة", "s01", 1),
        R("tvset", "tv_autoscale", "📺 تكبير الواجهة تلقائيًا على شاشة التلفزيون", "s01", 1)) + listOf(   // (v1782 — بطلب علي) تدقيق الإعدادات: مفاتيح شغّالة في الكود وكانت مخفية عن الواجهة
        R("music", "music_shuffle", "🔀 خلط الأغاني عشوائيًا", "s01", 0),
        R("music", "music_vol", "🔊 صوت الموسيقى", "int", 100, 0, 200, "%"),
        R("player", "loop", "🔂 تكرار الفيديو", "s01", 0),
        R("more", "daily_goal_min", "🎯 هدف المشاهدة اليومي (دقيقة · 0 = مقفول)", "int", 0, 0, 600, "د"),
        R("engines", "dev_engines", "🧪 إظهار المحركات التجريبية", "b", 0),
        R("general", "chunk", "📦 حجم مقطع الترجمة (ثانية)", "int", 45, 10, 600, "ث"),   // (v1783) بيتقري في Core.kt بافتراضي 45 — مشتقش في الواجهة
        R("player", "loader_style", "🎨 شكل المشغّل: الأكسنت · اللودنج · خط وخلفية الترجمة", "int", 4, 1, 6, ""),
        R("player", "vol_boost", "🔊 تضخيم الصوت فوق 100%", "int", 0, 0, 100, "%"),
        R("player", "mt_enh_level", "✨ تحسين الصورة (0 إيقاف — 3 قوي)", "int", 0, 0, 3, ""),   // (v1785) MtEnhance اتوصّل في المشغّل — بيشتغل على الفيديو المحلي
        R("player", "mt_enh_vivid", "🎨 ألوان أوضح (مع تحسين الصورة)", "b", 0),
        R("player", "mt_enh_hdr", "🌈 HDR وهمي (0 إيقاف — 3 قوي)", "int", 0, 0, 3, ""))   // (v1783) setBoostPct شغّالة — مفيش سلايدر في الإعدادات

    private fun isOn(r: R): Boolean = when (r.kind) {
        "s01" -> Cfg.str(r.key, if (r.d == 1) "1" else "0") != "0"
        "i01" -> Cfg.int(r.key, r.d) != 0
        "b" -> Cfg.bool(r.key, r.d == 1)
        else -> Cfg.str(r.key, "off") == "on"
    }
    private fun setOn(r: R, on: Boolean) {
        if (r.kind == "ext") Cfg.put(r.key, if (on) "on" else "off") else Cfg.put(r.key, if (on) "1" else "0")
    }
    /** (v1305) لثبيت الإعدادات في الشريط */
    fun labelOf(key: String): String = rows.firstOrNull { it.key == key }?.label ?: key
    fun isOnKey(key: String): Boolean = rows.firstOrNull { it.key == key }?.let { isOn(it) } ?: false
    /** قلب قيمة إعداد بوليان. بيرجّع الحالة الجديدة، أو null لو المفتاح مش موجود أو سلايدر */
    fun toggleKey(key: String): Boolean? {
        val r = rows.firstOrNull { it.key == key } ?: return null
        if (r.kind == "int" || r.kind == "txt") return null   // (v1398) txt برضه مش توجّل
        val n = !isOn(r); setOn(r, n); return n
    }
    // ═══════ (v1306) إدارة المخفي «مش مهتم»: شاشة تراجع (كانت ميزة يتيمة مالهاش وصول) ═══════
    fun hiddenManagerButton(act: Activity, ui: Ui, th: Theme): View =
        ui.button("🚫 المخفي من الرئيسية (مش مهتم) — إدارة وتراجع") { hiddenManager(act, ui, th) }

    fun hiddenManager(act: Activity, ui: Ui, th: Theme) {
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val dlg = ui.sheet(act, "🚫 المخفي (مش مهتم)", listOf(box), false)
        fun fill() {
            box.removeAllViews()
            val tags = try { YtStore.notInt().toList().sorted() } catch (_: Throwable) { emptyList<String>() }
            if (tags.isEmpty()) {
                box.addView(ui.text("مفيش حاجة مخفية — لما تدوس «مش مهتم» أو «ماتقترحش القناة» من قائمة الفيديو بتتخبّى من الرئيسية وبتتلاقي هنا.", 13f, th.muted).apply { setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)) })
                return
            }
            tags.forEach { tg ->
                val isCh = tg.startsWith("c:")
                val name = tg.substringAfter(':')
                val rowL = LinearLayout(act).apply {
                    orientation = LinearLayout.HORIZONTAL
                    addView(ui.text((if (isCh) "📺 قناة: " else "🎞 فيديو: ") + name, 13.5f, th.text).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        setPadding(ui.dp(12), ui.dp(10), ui.dp(4), ui.dp(10))
                    })
                    addView(ui.button("↩ تراجع") {
                        try { YtStore.unhide(tg) } catch (_: Throwable) {}
                        Notice.show(act, "↩ رجع تاني في الرئيسية", 1600L)
                        fill()
                    })
                }
                box.addView(rowL)
            }
            box.addView(ui.text("التراجع بيرجّع العنصر لاقتراحات الرئيسية من أول تحديث.", 12f, th.muted).apply { setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6)) })
        }
        fill()
        dlg.show()
    }

    fun tabOf(key: String): String = rows.firstOrNull { it.key == key }?.tab ?: "general"

    /** (v2285 — طلب علي) اختيار شكل اللودينج بزراير فيها معاينة متحركة */
    fun loaderPicker(ui: Ui, onPick: () -> Unit = {}): View {
        val names = listOf("قوس", "حلقتين", "تشغيل", "أعمدة صوت", "بكرة", "نبضة")
        val box = LinearLayout(ui.ctx).apply { orientation = LinearLayout.VERTICAL }
        box.addView(ui.text("⏳ شكل لودنج الفيديو", 13f, ui.th.text, true))
        val tiles = ArrayList<View>()
        fun paint() {
            val cur = Cfg.int("loader_style", 4).coerceIn(1, 6)
            tiles.forEachIndexed { i, t -> t.background = ui.box(if (i + 1 == cur) 0xFF2A2A2A.toInt() else 0xFF000000.toInt(), if (i + 1 == cur) ui.th.primary else ui.th.border, 12, if (i + 1 == cur) 2 else 1) }
        }
        var row: LinearLayout? = null
        names.forEachIndexed { i, name ->
            if (i % 3 == 0) {
                val nr = LinearLayout(ui.ctx).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
                box.addView(nr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8) })
                row = nr
            }
            val spin = WinSpinnerDrawable(i + 1)
            val img = android.widget.ImageView(ui.ctx).apply { setImageDrawable(spin) }
            img.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { spin.start() }
                override fun onViewDetachedFromWindow(v: View) { spin.stop() }
            })
            val tile = LinearLayout(ui.ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = android.view.Gravity.CENTER; setPadding(0, ui.dp(10), 0, ui.dp(8))
                addView(img, LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)))
                addView(ui.text(name, 11f, -1, true).apply { gravity = android.view.Gravity.CENTER })
                isClickable = true; isFocusable = true; contentDescription = name
                setOnClickListener { Cfg.put("loader_style", (i + 1).toString()); paint(); onPick() }
            }
            tiles.add(tile)
            row?.addView(tile, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
        }
        paint()
        return box
    }

    /** (v1824) onReset: بينده بعد «رجّع القسم لافتراضياته» عشان الشاشة تعيد بناء القسم بالقيم الجديدة */
    fun forTab(ui: Ui, tab: String, onReset: ((String) -> Unit)? = null): List<View> {
        val rs = rows.filter { it.tab == tab && !it.inline && (it.parent.isEmpty() || Cfg.str(it.parent, "") != it.parentHideVal) }   // (v1391) الصفوف الشرطية بتتخبّى لما الأب مقفول · (v1401) inline بتتخطى لأنها اترسمت في قسمها
        if (rs.isEmpty()) return emptyList()
        val out = ArrayList<View>()
        out.add(ui.text("🧩 إعدادات إضافية", 13f, ui.th.muted, true))
        for (r in rs) {
            if (r.key == "loader_style") { (ui.ctx as? android.app.Activity)?.let { a -> out.add(ui.button("🎨 شكل المشغّل") { AppearanceUi.show(a) }) }; continue }
            val rowV: View = if (r.kind == "int") ui.slider(r.label, (Cfg.int(r.key, r.d * r.scale) / r.scale), r.lo, r.hi, r.unit) { v -> Cfg.put(r.key, (v * r.scale).toString()) }
            else if (r.kind == "txt") LinearLayout(ui.ctx).apply {   // (v1398) صف نصي — بيتحفظ أول ما يفقد التركيز
                orientation = LinearLayout.VERTICAL
                addView(ui.text(r.label, 13f, ui.th.text, true))
                val et = ui.input(r.sdef, Cfg.str(r.key, r.sdef))
                et.setOnFocusChangeListener { v, f -> v.background = ui.box(ui.th.surface, if (f) ui.th.primary else ui.th.border, 10); if (!f) Cfg.put(r.key, et.text.toString().trim()) }
                addView(et)
            }
            else ui.switchRow(r.label, isOn(r)) { on -> setOn(r, on) }
            // (v1305) 📌 تثبيت الإعداد في الشريط السفلي (بيطلب منه: دوسة «أضف للشريط» جنب أي إعداد)
            val pin = ui.text(if (NavCustom.isPinned(r.key)) "📌" else "📍", 15f, ui.th.muted).apply {
                gravity = android.view.Gravity.CENTER; setPadding(ui.dp(6), 0, ui.dp(2), 0)
                setOnClickListener {
                    if (NavCustom.isPinned(r.key)) { NavCustom.removePin(r.key); text = "📍"; Notice.show(ui.ctx, "اتشال من الشريط", 1600L) }
                    else if (NavCustom.addPin(r.key)) { text = "📌"; Notice.show(ui.ctx, "📌 اتثبّت في الشريط — هتلاقيه بعد إعادة فتح الشاشة", 2400L) }
                    else Notice.show(ui.ctx, "الشريط ممتلئ (" + NavCustom.BAR_MAX + " أزرار بالكتير)", 2200L)
                }
            }
            out.add(LinearLayout(ui.ctx).apply {
                orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = android.view.Gravity.CENTER_VERTICAL
                addView(rowV, LinearLayout.LayoutParams(0, -2, 1f)); addView(pin, LinearLayout.LayoutParams(-2, -2))
            })
        }
        // (v1824) ↩ رجّع القسم لافتراضياته: زرار واحد بدل ما تلف سطر سطر
        out.add(ui.button("↩ رجّع قسم «" + SettingsTabs.label(tab) + "» لافتراضياته") {
            GAlert(ui.ctx).setTitle("↩ رجّع الافتراضي")
                .setMessage("هيرجع كل إعدادات القسم ده لأصلها (" + rs.size + " إعداد). الملفات والمفاتيح مش بتتمسح — الإعدادات بس.")
                .setPositiveButton("رجّع") { _, _ ->
                    val n = resetTab(tab)
                    Notice.show(ui.ctx, "↩ اترجع " + n + " إعداد لأصله", 2600L)
                    onReset?.invoke(tab)
                }.setNegativeButton("إلغاء", null).show()
        })
        return out
    }

    /** (v1824) بيرجّع كل صفوف القسم لقيمتها الافتراضية المكتوبة في تعريف الصف. بيرجّع عدد اللي اتغيّر */
    fun resetTab(tab: String): Int {
        var n = 0
        for (r in rows.filter { it.tab == tab }) {
            val def = when (r.kind) {
                "int" -> (r.d * r.scale).toString()
                "txt" -> r.sdef
                "ext" -> if (r.d == 1) "on" else "off"
                else -> if (r.d == 1) "1" else "0"
            }
            try { if (Cfg.str(r.key, def) != def) { Cfg.put(r.key, def); n++ } } catch (e: Throwable) { LogStore.err("Settings:reset:" + r.key, e) }
        }
        return n
    }
}
