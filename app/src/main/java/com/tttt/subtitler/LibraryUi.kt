package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import java.io.File
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

/**
 * الشاشة الرئيسية: متصفح فيديوهات الجهاز زي MX Player.
 * المستوى الأول: فولدرات في عمود. المستوى التاني: فيديوهات الفولدر بصورة مصغّرة من الفيديو نفسه + ترتيب (الاسم/الأحدث/الأقدم/الحجم).
 */
class LibraryUi(
    private val act: Activity, private val ui: Ui, private val th: Theme,
    private val recents: () -> Map<String, Recent>,
    /** (v194) true = نفس الصفحة بالظبط بس لملفات الصوت (صفحة الموسيقى) */
    private val audio: Boolean = false,
    private val onPlay: (VideoItem) -> Unit
) {
    private val K = if (audio) "mus_" else ""
    private val noun = if (audio) "أغنية" else "فيديو"
    var onPlayFolder: (FolderItem) -> Unit = {}
    /** (v547 م3) مصدر القايمة: الموبايل (الافتراضي) أو التلفزيون. Main هو اللي بيبدّله */
    var backend: LibraryBackend = LocalLibrary
    /** (v547 م3) المستخدم اختار مصدر من القايمة الجانبية (true = التلفزيون) */
    var onSource: (Boolean) -> Unit = {}
    /** (v547 م3) تصفير التنقل لما المصدر يتبدّل (فولدر/مجموعة ذكية/تحديد القديم ما يبقوش موجودين) */
    fun resetNav() { curFolder = null; inRecents = false; sel.clear(); smartFilter = null; contentFp = Long.MIN_VALUE; query = ""; try { searchEt.setText("") } catch (_: Throwable) {} }
    /** (v344) بحث محلي فاضي: اقتراحات يوتيوب (دوسة = تشغيل) ثم «ابحث في المتصفح» */
    var onYtPick: ((NpItem) -> Unit)? = null
    var onWebSearch: ((String) -> Unit)? = null
    var onUniSearch: ((String) -> Unit)? = null   // (v345) 🔎 بحث شامل
    var onNavTab: ((Int) -> Unit)? = null        // (v1537) شريحة «موسيقى» في المفهوم الجديد
    var onOpenDownloads: (() -> Unit)? = null    // (v1537) شريحة «تحميلات» في المفهوم الجديد
    /** (v345) نتايج البحث المحلي (من غير المخفي) — للبحث الشامل */
    fun searchHits(q: String): List<VideoItem> = try { VideoLib.search(if (audio) visible().filter { RecKind.of(it) == RecKind.SONG } else visible(), q) } catch (_: Throwable) { emptyList() }
    fun playItem(v: VideoItem) = playGo(v)
    private fun playGo(v: VideoItem) {
        if (!audio) SubSidecar.prewarm(act, android.net.Uri.parse(v.uri))
        onPlay(v)
    }
    private val ytBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(16)) }
    private val ytScroll = ScrollView(act).apply { visibility = View.GONE; isVerticalScrollBarEnabled = false; addView(ytBox, FrameLayout.LayoutParams(-1, -2)) }
    private var ytTok = 0
    private var ytLastQ = ""
    private val ytH = android.os.Handler(android.os.Looper.getMainLooper())
    private fun hideYtFallback() { ytTok++; if (ytScroll.visibility != View.GONE) ytScroll.visibility = View.GONE }
    private fun showYtFallback() {
        val q = query; val tok = ++ytTok
        ytScroll.visibility = View.VISIBLE
        YtFallback.pending(ui, th, ytBox, q)
        // مهلة صغيرة عشان مانبحثش في يوتيوب مع كل حرف بتكتبه
        ytH.postDelayed({
            if (tok != ytTok || query != q || act.isFinishing || act.isDestroyed) return@postDelayed
            YtFallback.fill(act, ui, th, ytBox, q, { tok != ytTok || query != q }, { n -> onYtPick?.invoke(n) }, { s -> onWebSearch?.invoke(s) })
        }, 700L)
    }
    /** القايمة المعروضة دلوقتي (بترتيبها) — طابور التشغيل للموسيقى */
    fun shownVideos(): List<VideoItem> = rows.filterIsInstance<VideoItem>()
    var onRefresh: () -> Unit = {}
    /** (v468) فحص صامت دوري (المؤقّت تحت بيناديه كل ١٠ ثوانٍ والقائمة ظاهرة بس) — التنفيذ عند المالك (فحص MediaStore في الخلفية ثم showVideos) */
    var onAutoRefresh: () -> Unit = {}
    var onGrant: () -> Unit = {}
    var onSettings: (View) -> Unit = {}
    var onLink: () -> Unit = {}
    var onPick: () -> Unit = {}
    var onPull: () -> Unit = {}
    /** ترجمة في الخلفية: من القايمة (⋮) على الفيديو أو الفولدر */
    var onBg: (VideoItem) -> Unit = {}
    var onBgStop: (VideoItem) -> Unit = {}
    var onBgFolder: (FolderItem) -> Unit = {}
    var onQueue: () -> Unit = {}
    var onTrLib: () -> Unit = {}   // (v2142) كارت «الترجمة في الخلفية» بيفتح مكتبة الترجمات
    var onDash: ((String) -> Unit)? = null   // (v469) D3 بلاطات لوحة البداية (يوتيوب/موسيقى/متصفح) — بيوصّلها Main
    // (v469) D6 مكتبة ذكية: مفضلة + تقييم نجوم لكل عنصر (بيتحفظوا في Cfg) ومرشّح «مجموعة ذكية» بيتركّب على العرض الحالي
    private var favs: MutableSet<String> = Cfg.str(K + "lib_favs", "").split('\n').filter { it.isNotBlank() }.toMutableSet()
    private var rates: MutableMap<String, Int> = Cfg.str(K + "lib_rates", "").split('\n').filter { it.contains('=') }.mapNotNull { l -> l.substringAfter('=', "").toIntOrNull()?.let { l.substringBefore('=') to it } }.toMap().toMutableMap()
    private var smartFilter: String? = null
    private fun saveFavs() { try { Cfg.put(K + "lib_favs", favs.joinToString("\n")) } catch (_: Throwable) {} }
    private fun saveRates() { try { Cfg.put(K + "lib_rates", rates.entries.joinToString("\n") { e -> e.key + "=" + e.value }) } catch (_: Throwable) {} }
    private fun progOf(v: VideoItem): Double { val r = recMap[v.videoId] ?: return 0.0; return if (r.durSec > 0) r.posSec / r.durSec else 0.0 }
    private fun smartList(src: List<VideoItem>): List<VideoItem> = when (smartFilter) {
        "fav" -> src.filter { it.videoId in favs }
        "unwatched" -> src.filter { progOf(it) <= 0.02 }
        "progress" -> src.filter { val p = progOf(it); p > 0.02 && p < 0.95 }
        "top" -> src.filter { (rates[it.videoId] ?: 0) >= 4 }
        else -> src
    }
    private fun smartName(): String = when (smartFilter) { "fav" -> "⭐ المفضلة"; "unwatched" -> "🆕 غير مُشاهَد"; "progress" -> "▶ قيد المشاهدة"; "top" -> "🌟 المقيّمة عاليًا"; else -> "" }
    // (v469) D3 لوحة البداية: بتتبني في updateDash() وبتتعلّق في الـ root تحت صف البحث
    private val dashBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(2), ui.dp(12), ui.dp(4)) }
    private var dashKey = Int.MIN_VALUE
    var onShareMany: (List<VideoItem>) -> Unit = {}
    var onPlayWeb: (WebVid) -> Unit = {}
    var onYtHistory: () -> Unit = {}   // (v407) فتح صفحة «سجل يوتيوب» المنفصلة
    private lateinit var queueBtn: TextView
    var onRename: (VideoItem) -> Unit = {}
    var onMove: (VideoItem) -> Unit = {}
    var onMoveMany: (List<VideoItem>) -> Unit = {}   // (v658) شريط الأزرار السفلي وقت التحديد
    var onSendMany: (List<VideoItem>) -> Unit = {}
    var onTvPlay: (List<VideoItem>) -> Unit = {}
    var onDetails: (VideoItem) -> Unit = {}
    var onShare: (VideoItem) -> Unit = {}
    var onDelete: (VideoItem) -> Unit = {}
    var onRenameFolder: (FolderItem) -> Unit = {}
    var onDeleteFolder: (FolderItem) -> Unit = {}
    fun allFolders(): List<FolderItem> = VideoLib.group(visible())
    var bgJob: (VideoItem) -> BgJob? = { null }
    fun refreshRows() {
        // ظهور/اختفاء صف «مجلد الترجمة في الخلفية» في الرئيسية
        val hasBg = rows.any { it === bgFolder }
        if (!audio && mode == "ready" && curFolder == null && !inHidden && query.isEmpty() && hasBg != BgJobs.jobs.isNotEmpty()) render()
        notifyList()
        if (::queueBtn.isInitialized) { val n = BgJobs.jobs.count { it.active }; queueBtn.text = if (n > 0) "📋$n" else "📋"; queueBtn.textSize = if (n > 0) 13f else 17f }
    }
    private fun dots(f: (View) -> Unit) = IconTextView(act).apply {
        text = "⋮"; textSize = 22f; setTextColor(th.muted); gravity = Gravity.CENTER; setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6))
        setOnClickListener { f(this) }
    }
    private fun popup(anchor: View, items: List<Pair<String, () -> Unit>>) {
        if (Design.isNeo() && !TvFocus.onCtx(act)) { NeoMenu.show(act, ui, th, items); return }
        val pm = PopupMenu(act, anchor)
        items.forEachIndexed { i, it -> pm.menu.add(0, i, i, Icons.convert(it.first)) }
        pm.setOnMenuItemClickListener { m -> items[m.itemId].second(); true }
        MenuFx.show(pm, anchor)
    }

    val root = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setBackgroundColor(th.bg) }
    /** (v658) شريط أزرار سريعة تحت وقت التحديد: تلفزيون · إرسال · تسمية · نقل · حذف */
    private val selBar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER; setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(4)); setBackgroundColor(th.surface); visibility = View.GONE
        tag = MtFloat.LIFT_TAG   // (v1473) شريط أكشنات التحديد يتزحزح فوق الشريط الزجاجي العايم بدل ما يستخبّى تحته — والليستة مبطّنة أصلًا بنفس الارتفاع فآخر صف بيفضل فوقه
    }
    private var all: List<VideoItem> = emptyList()
    private var curFolder: String? = null
    private var mode = "ready"           // perm | ready  · (v1884 — بطلب علي) مفيش وضع «فحص» بياخد الشاشة خلاص
    private var rows: List<Any> = emptyList()
    private var recMap: Map<String, Recent> = emptyMap()
    private var rootPos = 0
    private var query = ""
    // ===== (v299) التوزيع (ذكي / فولدرات / الكل) + وضع الشبكة =====
    private val GRID_ON = "☰ قايمة"
    private val GRID_OFF = "🧩 شبكة"
    /** (v1855) أنواع الترتيب اللي زرار الترتيب بيلف عليها */
    private val SORT_CYCLE = listOf(VideoLib.SORT_NAME, VideoLib.SORT_NEW, VideoLib.SORT_OLD, VideoLib.SORT_DUR)
    private val DISTS = listOf("folders" to "📁 فولدرات", "flat" to "🗂 الكل", "smart" to "🧠 تجميع ذكي")   // (v460) الذكي رجع كاختيار من القايمة الجانبية (محرك SmartGroup موجود في buildTree)
    private var nodeIdx: Map<String, FolderItem> = emptyMap()
    private var gridOn: Boolean? = null
    private lateinit var gridBtn: TextView
    private var dlgRef: android.app.Dialog? = null   // (v1836) مرجع نافذة المكرر (بتتقفل قبل ما يفتح تأكيد الحذف)
    private lateinit var distBtn: TextView   // (v460) بقى فيلد عشان القايمة الجانبية تزامن أيقونته
    private lateinit var smartBtn: TextView   // (v1597) ⭐ فلاتر/أدوات المكتبة (خلفية قايمة ☰)
    private lateinit var sortBtn: TextView    // (v1855) زرار الترتيب الواحد: كل دوسة تغيّر النوع والزرار بيقول النوع الحالي
    /** (v1597) أيقونة زرار التقسيم الثلاثي */
    /** (v1597) ضغطة على distBtn: فولدرات ← الكل ← تجميع ذكي */
    private fun cycleDist() { val order = listOf("folders", "flat", "smart"); setDist(order[(order.indexOf(dist()) + 1) % order.size]) }
    // ===== فولدر «المصطادة من الإنترنت» (بلون مميز) + التحديد المتعدد =====
    private val WEB_KEY = "__web__"
    private val WEBC = 0xFFD4B896.toInt()   // لافندر هادي للعين (مش أخضر)
    private val webFolder = FolderItem(WEB_KEY, "الفيديوهات المصطادة", "", emptyList())
    private var webList: List<WebVid> = emptyList()
    private var webSrc = 0                       // (v337) فولدر المصطادة: 0 الكل · 1 من يوتيوب (اللي اتشغّل من صفحة يوتيوب) · 2 من المتصفح/اللينكات
    private var srcRow: View? = null
    private var neoHead: View? = null
    /** (v2330) مؤقت النوم بييجي من صفحة الموسيقى */
    var onSleep: (() -> Unit)? = null
    /** (v2330) نيو: بطل الصفحة وتحته أزرار بعرض الصفحة */
    /** (v2335) الرسم المعتمد: شريط عرض صغير + تصفية، من غير زحمة */
    private fun neoHeader(): View = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; setPadding(ui.dp(10), ui.dp(2), ui.dp(10), ui.dp(2))
        addView(allRailHost, LinearLayout.LayoutParams(-1, -2))   // «آخر المشغّل» فوق
        addView(neoBar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
        paintNeoBar()
    }
    private val neoBar by lazy { LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir } }
    private fun neoView(): Int = when (dist()) { "folders" -> 2; "smart" -> 3; else -> if (grid()) 1 else 0 }
    private fun setNeoView(n: Int) {
        if (n < 2) { gridOn = n == 1; Cfg.put(K + "lib_grid", if (n == 1) "1" else "0") }
        setDist(if (n == 2) "folders" else if (n == 3) "smart" else "flat")
    }
    /** (v2348) فوق: مستطيل «طريقة العرض» (الفولدرات الأول) · تحته: الترتيب لوحده والتصفية لوحدها */
    private fun paintNeoBar() {
        val d = act.resources.displayMetrics.density
        neoBar.removeAllViews()
        fun chip(text: String, on: Boolean, boxed: Boolean, f: (View) -> Unit) = ui.text(text, 12.5f, if (on) th.primary else th.muted, true).apply {
            gravity = Gravity.CENTER; minHeight = ui.dp(if (boxed) 34 else 36); maxLines = 1; ellipsize = TextUtils.TruncateAt.END; isFocusable = true
            setPadding(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2))
            background = if (on || !boxed) JbUi.surface(th, 12 * d, d, on) else null
            Glass.pressable(this); setOnClickListener { v -> f(v) }
        }
        if (curFolder == null && !inRecents) {
            val box = LinearLayout(act).apply {
                layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2))
                background = JbUi.surface(th, 16 * d, d, false)
            }
            val cur = neoView()
            listOf(Triple(2, "📁", "فولدرات"), Triple(0, "☰", "قايمة"), Triple(1, "🧩", "شبكة"), Triple(3, "🧠", "ذكي")).forEach { (n, icon, name) ->
                box.addView(chip(icon + " " + name, n == cur, true) { setNeoView(n) }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            neoBar.addView(box, LinearLayout.LayoutParams(-1, -2))
        }
        val row = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fun add(v: View, w: Float) = row.addView(v, LinearLayout.LayoutParams(0, -2, w).apply { marginStart = ui.dp(2); marginEnd = ui.dp(2) })
        if (audio && curFolder == null && !inRecents) {
            add(chip("▶ الكل", true, false) { playPool(false) }, 1.1f)
            add(chip("🔀", false, false) { playPool(true) }.apply { contentDescription = "عشوائي" }, 0.6f)
        }
        add(chip(VideoLib.sortLabelOf(sortKey()) + " ▾", false, false) { v -> popup(v, VideoLib.sortLabels.map { p -> p.second to { setSort(p.first) } }) }, 1.2f)
        add(chip(if (smartFilter == null) "تصفية" else "تصفية ✕", smartFilter != null, false) { v ->
            if (smartFilter != null) setSmart(null) else popup(v, listOf("fav" to "⭐ المفضلة", "unwatched" to "🆕 غير مُشاهَد",
                "progress" to "▶ قيد المشاهدة", "top" to "🌟 المقيّمة عاليًا").map { p -> p.second to { setSmart(p.first) } })
        }, 1f)
        add(chip(if (audio) "⋯" else "⋯ المزيد", false, false) { v -> smartMenu(v) }, if (audio) 0.6f else 1f)
        neoBar.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
    }

    /** (v2335) «آخر المشغّل» للموسيقى */
    private fun neoSongRail(show: Boolean) {
        allRailHost.removeAllViews()
        if (!show) return
        val by = all.associateBy { it.uri }
        val list = RecentSongs.list().mapNotNull { by[it] }.filter { RecKind.of(it) == RecKind.SONG }.take(12)
        if (list.isEmpty()) return
        val d = act.resources.displayMetrics.density
        val row = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir }
        list.forEachIndexed { i, v ->
            row.addView(ui.text((if (i == 0) "▶ كمّل: " else "🎵 ") + v.title, 12.5f, th.text, true).apply {
                gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; isFocusable = true
                setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4))
                background = JbUi.surface(th, 14 * d, d, i == 0); Glass.pressable(this); setOnClickListener { playGo(v) }
            }, LinearLayout.LayoutParams(ui.dp(if (i == 0) 190 else 130), ui.dp(42)).apply { marginEnd = ui.dp(8) })
        }
        allRailHost.addView(HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false; tag = SwipeFrame.NO_SWIPE
            setPadding(0, ui.dp(2), 0, ui.dp(2)); addView(row)
        }, FrameLayout.LayoutParams(-1, -2))
    }
    private fun playPool(shuffle: Boolean) {
        val src = try { smartList(visible()) } catch (_: Exception) { visible() }
        if (src.isEmpty()) { toastMsg("🎲 مفيش حاجة تتشغّل"); return }
        val l = if (shuffle) src.shuffled() else src
        val name = (if (shuffle) "عشوائي" else "الكل") + " (" + l.size + ")"
        onPlayFolder(FolderItem(if (shuffle) "__shuffle__" else "__all__", name, "", l))
    }
    private val srcBar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; visibility = View.GONE }
    /** (v565) المربعين السفليين: ظاهرين في وضع التلفزيون بس، والمصدر الحالي ملوّن */
    fun updateSourceBar() { srcBar.visibility = View.GONE }   // (v2266) المربعين اتشالوا: القايمة بقت مدمجة
    /** (v2266) «ده على الموبايل ولا التلفزيون» — بتظهر بس والقايمة مدمجة */
    private fun srcTag(vs: List<VideoItem>): String {
        if (backend !== MergedLibrary || vs.isEmpty()) return ""
        val tv = vs.count { MergedLibrary.isTv(it) }
        return when (tv) { 0 -> "📱 الموبايل"; vs.size -> "📺 التلفزيون"; else -> "📱 الموبايل + 📺 التلفزيون" }
    }
    private fun tagged(vs: List<VideoItem>, text: CharSequence): String = listOf(srcTag(vs), text.toString()).filter { it.isNotEmpty() }.joinToString(" · ")
    private val YT_HIST = "🕘 سجل يوتيوب"
    private val WEB_HID = "🔒 المخفي"
    private val WEB_SRC = listOf("الكل", "▶ من يوتيوب", "🌐 من المتصفح", YT_HIST, WEB_HID)
    private var webHidList: List<WebVid> = emptyList()   // (v433) المصطادة من مواقع محجوبة 🚨 — بتتفتح بالقفل بس
    private val sel = LinkedHashSet<String>()
    private var selLevel = ""
    private val webThumbs = object : android.util.LruCache<String, android.graphics.Bitmap>(8 * 1024) { override fun sizeOf(k: String, v: android.graphics.Bitmap) = v.byteCount / 1024 }   // (v458) كاش بالحجم (KB) بدل عدد صور كاملة الحجم
    private val searchEt = EditText(act).apply {
        hint = if (audio) "🔍 ابحث باسم الأغنية أو الفنان" else "🔍 ابحث باسم الفيديو"; textSize = 14f; setSingleLine(); setTextColor(th.text); setHintTextColor(th.muted)
        layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL or Gravity.START
        setPadding(ui.dp(14), ui.dp(8), ui.dp(14), ui.dp(8)); background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 14))
        imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) { val q = e?.toString()?.trim() ?: ""; if (q != query) { query = q; render() } }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
    }

    private val backV = IconTextView(act).apply {
        text = "→"; textSize = 24f; setTextColor(th.primary); gravity = Gravity.CENTER; visibility = View.GONE
        setPadding(ui.dp(8), 0, ui.dp(12), 0); setOnClickListener { back() }
    }
    private val titleTv = ui.text(if (audio) "🎵 الموسيقى" else "📁 الفيديوهات", 20f, th.primary, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END }
    private val subTv = ui.text("", 11.5f, th.muted).apply { setSingleLine() }
    private val listV = ListView(act).apply { tag = MtFloat.PAD_OWN }   // (v1868) الحشوة السفلية بتتظبط من applyBottomPad — مش من MtFloat.padScrollers
    // (v1696 — بطلب علي) رف «🕘 الكل» (كل المصادر + المخفي مطموس بقفل) بدل كارت «الفيديوهات المصطادة» — هيدر للقايمة
    private val allRailHost = FrameLayout(act)
    private var allRailSig = "-"
    var onOpenRecent: (Recent) -> Unit = {}
    private fun refreshAllRail(show: Boolean) {
        if (audio) return
        if (!show) { if (allRailSig != "-") { allRailHost.removeAllViews(); allRailSig = "-" }; return }
        val sig = AllRail.signature(act, webHidList)
        if (sig == allRailSig) return
        allRailSig = sig; allRailHost.removeAllViews()
        try { AllRail.build(act, ui, th, webHidList, { open -> gate(open) }, { r -> onOpenRecent(r) }, { w -> onPlayWeb(w) }, { allRailSig = "-"; refreshAllRail(true) })?.let { allRailHost.addView(it, FrameLayout.LayoutParams(-1, -2)) } } catch (e: Throwable) { LogStore.err("Lib:allRail", e) }
    }
    private var animLvl = ""
    private val stateBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(ui.dp(28), ui.dp(28), ui.dp(28), ui.dp(28)) }
    private val stateTv = ui.text("", 14f, th.muted).apply { gravity = Gravity.CENTER }
    private val stateBar = LoadUi.view(act, 40, th.primary)   // (v1122) نفس لودينج المشغّل
    private val stateBtn = ui.button("", true) { onGrant() }
    private lateinit var refreshBtn: TextView
    private lateinit var selAllBtn: TextView
    private lateinit var selMenuBtn: TextView
    private lateinit var selCloseBtn: TextView
    private var normalBtns: List<View> = emptyList()

    // ===== ريفريش بالسحب + NEW + إشعار + زرار استكمال =====
    private val knownFile = File(act.filesDir, if (audio) "known_audio.txt" else "known_videos.txt")
    private val newFile = File(act.filesDir, if (audio) "new_audio.txt" else "new_videos.txt")
    // (v1983) كان بيقرا الملف هنا في الـconstructor على خيط الواجهة — بقى قراءة واحدة في الخلفية.
    private var newKeys: MutableSet<String> = mutableSetOf()
    private var userRefresh = false
    private var refreshing = false
    // ===== (v468) تحديث تلقائي كل ١٠ ثوانٍ: بصمة المحتوى (عدد + uri/حجم/تعديل كل عنصر) والمؤقّت =====
    private var contentFp = Long.MIN_VALUE
    private fun fingerprint(list: List<VideoItem>): Long {
        var h = list.size.toLong() * 1000003L
        for (v in list) { h = h * 31L + v.uri.hashCode(); h = h * 31L + v.size; h = h * 31L + v.modified }
        return h
    }
    private val autoH = android.os.Handler(android.os.Looper.getMainLooper())
    private var autoRunning = false
    private val autoTick = object : Runnable {
        override fun run() {
            if (act.isFinishing || act.isDestroyed) { autoRunning = false; return }
            try {
                // بيشتغل بس والقائمة ظاهرة فعلًا (isShown بيعدّي على ظهور الأب كمان — تبويب تاني = واقف)، ومش وقت سحب/تحديد/مخفي
                if (mode == "ready" && !refreshing && !inHidden && sel.isEmpty() && root.isShown) onAutoRefresh()
                applyBottomPad()   // (v1868) شبكة أمان: كبسولة ⚙️ بتظهر وتختفي من غير layout على الشريط
            } catch (_: Throwable) {}
            autoH.postDelayed(this, 10000L)
        }
    }
    private fun startAuto() { if (!autoRunning) { autoRunning = true; autoH.postDelayed(autoTick, 10000L) } }
    private var spinner: ObjectAnimator? = null
    private val ORANGE = th.primary   // (v912) accent = MeeTube
    // ===== المجلد المخفي: إخفاء منطقي بالـ videoId (الملف نفسه ما بيتحركش) =====
    private val hiddenFile = File(act.filesDir, if (audio) "hidden_audio.txt" else "hidden_videos.txt")
    // (v1983) نفس الحكاية: قراءة في الخلفية بدل الـconstructor.
    private val hidden: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private var inHidden = false
    // (v1983) تحميل ملفات الحالة (الجديد/المخفي/المعروف) مرة واحدة في الخلفية — قبل كده كانوا قراءات متزامنة على خيط الواجهة.
    @Volatile private var knownKeys: Set<String>? = null
    @Volatile private var stateLoaded = false
    private fun loadStateBg(onDone: () -> Unit = {}) {
        if (stateLoaded) { onDone(); return }
        Thread {
            try {
                val nk = try { newFile.readLines().filter { it.isNotEmpty() }.toMutableSet() } catch (_: Exception) { mutableSetOf<String>() }
                val hd = try { hiddenFile.readLines().filter { it.isNotEmpty() } } catch (_: Exception) { emptyList<String>() }
                val kn = try { if (knownFile.exists()) knownFile.readLines().toHashSet() else emptySet<String>() } catch (_: Exception) { emptySet<String>() }
                newKeys = nk
                synchronized(hidden) { hidden.clear(); hidden.addAll(hd) }
                knownKeys = kn
                stateLoaded = true
            } catch (_: Throwable) {}
            try { act.runOnUiThread { onDone() } } catch (_: Throwable) {}
        }.also { it.isDaemon = true }.start()
    }
    /** (v295) صفحة الموسيقى: عرض آخر الأغاني المشغّلة بدل الفولدرات */
    private var inRecents = false
    private lateinit var recBtn: TextView
    private fun artRows() = Cfg.bool("mus_art_rows", true)
    /** (v1703) الـListView بقى فيه HeaderView (رف الكل) فـ listV.adapter بيرجع HeaderViewListAdapter مش BaseAdapter — بنفك الغلاف قبل notify (كراش v1700 في render) */
    private fun notifyList() {
        val a: android.widget.ListAdapter? = listV.adapter
        val base: android.widget.ListAdapter? = if (a is android.widget.HeaderViewListAdapter) a.wrappedAdapter else a
        (base as? BaseAdapter)?.notifyDataSetChanged()
    }

    private fun toggleArtRows() { Cfg.put("mus_art_rows", if (artRows()) "0" else "1"); Thumbs.clear(); notifyList(); toastMsg(if (artRows()) "🖼 صور الأغاني في الفولدرات: شغّالة" else "🖼 صور الأغاني في الفولدرات: مقفولة") }
    private fun clearRecents() { RecentSongs.clear(); render(); toastMsg("🧹 اتمسح سجل آخر المشغّل") }
    private fun toggleRecents() {
        if (!audio) return
        if (sel.isNotEmpty()) clearSel()
        if (!inRecents) { rootPos = listV.firstVisiblePosition; inRecents = true; curFolder = null; if (query.isNotEmpty()) searchEt.setText("") }
        else inRecents = false
        render(); listV.setSelection(if (inRecents) 0 else rootPos)
    }
    private fun saveHidden() { try { hiddenFile.writeText(hidden.joinToString("\n")) } catch (_: Exception) {} }
    private fun isHidden(v: VideoItem) = v.videoId in hidden
    /** (v2121) المحمي اللي فضل على الجهاز: بيظهر آخر القايمة مطموس وبيتفتح بالرقم السري (مش داخل البحث ولا المجموعات الذكية) */
    private fun protRows(): List<VideoItem> = if (audio) emptyList() else try { if (ProtBlur.on()) Protected.lastHits else emptyList() } catch (_: Throwable) { emptyList() }
    private fun isProtV(v: VideoItem): Boolean = try { val h = Protected.lastHits; h.isNotEmpty() && ProtBlur.on() && h.any { it.videoId == v.videoId } } catch (_: Throwable) { false }
    private fun visible(): List<VideoItem> = all.filter { !isHidden(it) }
    /** فتح المجلد المخفي بيعدّي على البوابة دي (المرحلة 3 هتحط فيها النمط/البصمة) */
    var gate: (open: () -> Unit) -> Unit = { it() }
    fun hideVideo(v: VideoItem) {
        if (HideBox.hide(act, File(v.folderKey, v.name)) != null) { hidden.remove(v.videoId); saveHidden(); render(); toastMsg("🙈 اتخفى واتنقل لمجلد الإخفاء الخارجي — اسحب لتحت وكمّل السحب لحد 🔒 وسيب عشان تفتح المخفي") }   // (v1314)
        else { hidden.add(v.videoId); saveHidden(); render(); toastMsg("🙈 اتخفى — اسحب لتحت وكمّل السحب لحد 🔒 وسيب عشان تفتح المخفي") }
    }
    fun unhideVideo(v: VideoItem) {
        val f = File(v.folderKey, v.name)
        if (HideBox.isHiddenPath(f.path) && f.exists()) { if (HideBox.unhide(act, f)) toastMsg("👁 رجع مكانه الأصلي") else toastMsg("⚠ ماقدرتش أرجّع الملف") }   // (v1314)
        else { hidden.remove(v.videoId); saveHidden(); toastMsg("👁 رجع للقايمة") }
        render()
    }
    fun openHidden() { inHidden = true; inRecents = false; secure(true); if (query.isNotEmpty()) searchEt.setText(""); render(); listV.setSelection(0) }
    /** قفل المخفي تاني (لما التطبيق يقعد في الخلفية فترة) */
    fun relock() { if (webSrc == 4) { webSrc = 0; secure(false); if (!inHidden) render() }; if (inHidden) { inHidden = false; secure(false); render() } }
    /** وهو المخفي مفتوح: ممنوع لقطة الشاشة وصورة الأخيرة بتبقى سودا */
    private fun secure(on: Boolean) { try { if (on) act.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) else act.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) } catch (_: Exception) {} }
    private val emptyTv = ui.text("", 14f, th.muted).apply { gravity = Gravity.CENTER; setPadding(ui.dp(30), 0, ui.dp(30), 0); visibility = View.GONE }
    private fun keyOf(v: VideoItem) = v.folderKey + "|" + v.name + "|" + v.size

    private val ptr = IconTextView(act).apply {
        text = "🔄"; textSize = 20f; gravity = Gravity.CENTER; background = ui.box(th.surface, th.border, 22)
        elevation = ui.dp(6).toFloat(); alpha = 0f; translationY = -ui.dp(50).toFloat()
    }
    private val toastTv = IconTextView(act).apply {
        textSize = 13f; setTextColor(th.text); setPadding(ui.dp(16), ui.dp(9), ui.dp(16), ui.dp(9))
        background = ui.box(th.surface, ORANGE, 14); elevation = ui.dp(8).toFloat(); translationY = -ui.dp(100).toFloat()
    }
    /** (v1851 — بطلب علي) حشوة سفلية بقد الكروم العايم (شريط الميديا + كبسولة ⚙️ + الشريط السفلي): آخر صف يفضل فوقهم مش تحتهم */
    var bottomInset: Int = 0
        set(v) { if (field != v) { field = v; applyBottomPad() } }
    /** (v1868 — بطلب علي) مالك واحد للحشوة السفلية: أعلى قيمة بين اللي جاية من برّه (Main) وارتفاع الكروم العايم من MtFloat.
     *  قبل كده صفحة الفيديوهات كانت بتاخد الحشوة من Main بس، وصفحة الموسيقى (كل الأغاني/آخر المشغّلة) ماكانتش بتاخدها خالص. */
    private var padApplied = -1
    /** (v1868) صفحة الموسيقى بتحسب حشوتها بنفسها (الكبسولة الصغيرة بتقعد فوق الكروم وبتاخد مكانها) فبتقفل الحساب التلقائي */
    var useChromeInset: Boolean = true
        set(v) { if (field != v) { field = v; applyBottomPad() } }
    private fun applyBottomPad() {
        try {
            val chrome = if (useChromeInset) (try { MtFloat.chromeBottom(act) } catch (_: Throwable) { 0 }) else 0
            val v = maxOf(bottomInset, chrome)
            if (v == padApplied) return
            padApplied = v
            listV.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(16) + v)
            (resumeBtn.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                lp.bottomMargin = ui.dp(24) + (if (MtFloat.barOf(act) != null) 0 else bottomInset); resumeBtn.layoutParams = lp   // الرفع فوق الكروم العايم بيتم بـtranslationY من MtFloat (LIFT_TAG) — إضافة ارتفاع الكروم هنا كانت بترفعه مرتين
            }
        } catch (e: Throwable) { LogStore.err("Lib:inset", e) }
    }
    private val resumeBtn = IconTextView(act).apply {
        text = "▶"; textSize = 24f; setTextColor(th.onPrimary); gravity = Gravity.CENTER; elevation = ui.dp(8).toFloat(); visibility = View.GONE
        tag = MtFloat.LIFT_TAG   // (v910) الشريط الزجاجي العايم: الدايرة تتزحزح لفوقه بدل ما تستخبّى وراه
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(th.primary) }
    }
    private fun newBadge() = IconTextView(act).apply {
        text = "NEW"; textSize = 10f; setTextColor(if (th.isLight) Color.WHITE else 0xFF111111.toInt()); setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(ui.dp(7), ui.dp(1), ui.dp(7), ui.dp(1)); background = ui.box(ORANGE, Color.TRANSPARENT, 10); visibility = View.GONE
    }
    private var toastRun: Runnable? = null
    private fun toastMsg(m: String) {
        toastTv.text = m; toastRun?.let { toastTv.removeCallbacks(it) }
        toastTv.animate().translationY(ui.dp(10).toFloat()).setDuration(300).setInterpolator(DecelerateInterpolator()).start()
        val r = Runnable { toastTv.animate().translationY(-ui.dp(100).toFloat()).setDuration(300).start() }
        toastRun = r; toastTv.postDelayed(r, 3200)
    }
    /** مقارنة القايمة القديمة المحفوظة بالجديدة: (عدد المضاف، عدد المتشال).
     *  (v1884 — بطلب علي) الحذف بقى بيتحسب كمان عشان يظهر مع الإضافة لما نتيجة الفحص الخلفي توصل. */
    /** (v1993 — تصميم علي) سكلتون رمادي ساكن وقت فحص التخزين؛ بيتشال أول ما أي نتيجة توصل أو بعد 4 ثواني كلب أمان */
    private var skel: View? = null
    private var bodyHost: FrameLayout? = null   // (v1999) الحاوية اللي السكلتون بيركب فيها (body كان local جوه دالة البناء)
    private fun skelShow() {
        if (skel != null) return
        val host = bodyHost ?: return
        skel = Skeleton.show(host, 8, th.bg)
        try { host.postDelayed({ skelHide() }, 4000L) } catch (_: Throwable) {}
    }
    private fun skelHide() { val v = skel; skel = null; Skeleton.hide(v) }

    private fun diff(list: List<VideoItem>): Pair<Int, Int> {
        // (v1983) كان بيقرا knownFile ويكتب ملفين في كل نداء على خيط الواجهة. بقى: الحساب من الذاكرة،
        // والكتابة على خيط خلفي. أول نداء قبل ما التحميل يخلص بيرجّع 0/0 (زي ما كان بيحصل لو الملف لسه مش موجود).
        val keys = list.filter { !MergedLibrary.isTv(it) }.map { keyOf(it) }   // (v2266) فيديوهات التلفزيون مش «جديدة»
        var added = 0; var removed = 0
        val old = knownKeys
        if (old != null) {
            val add = keys.filter { it !in old }
            added = add.size
            val now = keys.toHashSet()
            removed = old.count { it !in now }
            if (added > 0) { synchronized(newKeys) { newKeys.addAll(add) } }
        }
        synchronized(newKeys) { newKeys.retainAll(keys.toHashSet()) }
        val snapshotKnown = keys.joinToString("\n")
        val snapshotNew = synchronized(newKeys) { newKeys.joinToString("\n") }
        knownKeys = keys.toHashSet()
        Thread {
            try { knownFile.writeText(snapshotKnown); newFile.writeText(snapshotNew) } catch (_: Exception) {}
        }.also { it.isDaemon = true }.start()
        return added to removed
    }
    private fun endPull() {
        spinner?.cancel(); spinner = null; refreshing = false; ptr.text = "🔄"
        listV.animate().translationY(0f).setDuration(250).start()
        ptr.animate().alpha(0f).translationY(-ui.dp(50).toFloat()).setDuration(250).start()
    }
    private fun dropAnim() {
        listV.post {
            for (i in 0 until listV.childCount) {
                val c = listV.getChildAt(i)
                c.alpha = 0f; c.translationY = -ui.dp(28).toFloat()
                c.animate().alpha(1f).translationY(0f).setStartDelay(i * 45L).setDuration(380).setInterpolator(DecelerateInterpolator()).start()
            }
        }
    }
    private fun markPlayed(v: VideoItem) {
        if (newKeys.remove(keyOf(v))) try { newFile.writeText(newKeys.joinToString("\n")) } catch (_: Exception) {}
        Cfg.put(K + "lib_last", v.uri); Cfg.put(K + "lib_last_f:" + v.folderKey, v.uri)
        var ck = curFolder
        while (ck != null) { Cfg.put(K + "lib_last_f:" + ck, v.uri); ck = nodeIdx[ck]?.parentKey }   // (v299) زرار الاستكمال جوه فولدرات التوزيع الذكي
    }
    private fun updateResume() {
        if (audio) { resumeBtn.visibility = View.GONE; return }   // صفحة الموسيقى: زرار «كمّل آخر فيديو» مالوش لازمة هنا
        val cf = curFolder
        // (v1851 — بطلب علي) على الرئيسية: الزرار بيفتح أحدث حاجة اتشغّلت بأي نوع (يوتيوب/متصفح/محلي)،
        // مش آخر ملف محلي. جوه فولدر بيفضل «كمّل آخر فيديو في الفولدر ده» زي ما هو.
        if (cf == null && !inHidden) {
            // (v1860 — بند ٢٠) الدايرة البنية بقت هي الطريقة الوحيدة للاستكمال: بتكمّل أحدث حاجة لسه فيها كلام فاضل،
            // وبتتخبى خالص لو مفيش حاجة نكمّلها (الفيديو خلص · لسه في أوله · الملف المحلي اتمسح · اتسأل عليه قبل كده)
            val r = try {
                Recents.merged(act, 30).firstOrNull { x ->
                    !LaunchResume.skipped(x.id) &&
                        !(x.uri.isNotEmpty() && LaunchResume.gone(act, x)) &&
                        (x.durSec <= 0.0 || (x.posSec > 5.0 && x.posSec / x.durSec < PlayerLogic.DONE_FRAC))
                }
            } catch (_: Throwable) { null }
            if (r == null) { resumeBtn.visibility = View.GONE; return }
            resumeBtn.visibility = View.VISIBLE
            resumeBtn.setOnClickListener { onOpenRecent(r) }
            return
        }
        val target = if (cf == null) Cfg.str(K + "lib_last") else Cfg.str(K + "lib_last_f:$cf")
        val v = if (inHidden || target.isEmpty()) null else visible().firstOrNull { it.uri == target && (cf == null || inNode(cf, it)) }
        if (v == null) { resumeBtn.visibility = View.GONE; return }
        resumeBtn.visibility = View.VISIBLE
        resumeBtn.setOnClickListener { markPlayed(v); playGo(v) }
    }

    private fun sortKey() = Cfg.str(K + "lib_sort", VideoLib.SORT_NEW)   // (v467) الافتراضي بقى «الأحدث أولًا» بطلب صاحب التطبيق: الإضافات الجديدة تظهر فوق في كل فولدر (الاختيار اليدوي من الشرايح بيتحفظ زي ما هو)

    // ===== (v299) التوزيع الذكي =====
    private fun dist(): String {
        musicDefaults()
        // (v390) الافتراضي بقى «فولدرات» (مرتّبة بالاسم A→Z) بدل «ذكي»؛ مرة واحدة بس بتتطبّق على اللي قبل كده، وبعدها اختيارك بيتحفظ
        if (Cfg.str(K + "lib_dist_mig", "") != "390") { Cfg.put(K + "lib_dist", "folders"); Cfg.put(K + "lib_dist_mig", "390") }
        // (v2348) طلب علي: في «نيو» الفولدرات هي الأساس (مرة واحدة، وبعدها اختيارك بيتحفظ)
        if (!audio && Design.isNeo() && Cfg.str("neo_dist_mig", "") != "1") { Cfg.put(K + "lib_dist", "folders"); Cfg.put("neo_dist_mig", "1") }
        val d = Cfg.str(K + "lib_dist", "folders"); return if (DISTS.any { it.first == d }) d else "folders"
    }
    /** شجرة الفولدرات اللي بتتعرض: ذكي = مسلسلات/مغنيين مجمّعين + باقي الفولدرات الأصلية، غير كده الفولدرات الأصلية */
    private fun buildTree(srcAll: List<VideoItem>): List<FolderItem> {
        // (v1851 — بطلب علي) الفولدرات المخفية (.trashBin وأي اسم بيبدأ بنقطة) مش بتتعرض في المكتبة
        val src = srcAll.filter { v -> !v.folderName.startsWith(".") && v.folderPath.split('/').none { it.startsWith(".") && it.isNotEmpty() } }
        val tops: List<FolderItem> = if (dist() == "smart") {
            val r = try { if (audio) SmartGroup.songs(src) { SongId.looksLikeSite(it) } else SmartGroup.videos(src) } catch (_: Exception) { null }
            if (r != null) r.nodes + VideoLib.group(r.rest) else VideoLib.group(src)
        } else VideoLib.group(src)
        val m = HashMap<String, FolderItem>()
        fun walk(f: FolderItem) { m[f.key] = f; f.kids.forEach { walk(it) } }
        tops.forEach { walk(it) }
        nodeIdx = m
        return tops
    }
    private fun inNode(cf: String, v: VideoItem): Boolean = nodeIdx[cf]?.videos?.any { x -> x.uri == v.uri } == true || v.folderKey == cf

    // ===== (v299) وضع الشبكة =====
    /** (v2282) مرة واحدة: صفحة الموسيقى تبدأ بشبكة وكل الأغاني جنب بعض، وبعدها اختيارك بيتحفظ */
    private fun musicDefaults() {
        if (!audio) return
        // (v2371) طلب علي: الموسيقى تبدأ بنظام القايمة (كل الأغاني) — مرة واحدة، وبعدها اختيارك بيتحفظ
        if (Cfg.str("mus_list_mig", "") != "1") { Cfg.put(K + "lib_grid", "0"); Cfg.put(K + "lib_dist", "flat"); Cfg.put(K + "lib_dist_mig", "390"); Cfg.put("mus_list_mig", "1"); Cfg.put("mus_rec_mig", "1") }
        if (Cfg.str("mus_rec_mig", "") == "1") return
        Cfg.put(K + "lib_grid", "1"); Cfg.put(K + "lib_dist", "flat"); Cfg.put(K + "lib_dist_mig", "390"); Cfg.put("mus_rec_mig", "1")
    }
    private fun grid(): Boolean = musicDefaults().let { gridOn } ?: Cfg.bool(K + "lib_grid", DeviceUi.isTablet(act)).also { gridOn = it }   // (v461) التابلت بيفتح شبكة افتراضيًا
    private fun cols(): Int { val dm = act.resources.displayMetrics; return (dm.widthPixels / dm.density / (if (audio) 112f else 165f)).toInt().coerceIn(2, 5) }
    private fun cellW(n: Int): Int = (act.resources.displayMetrics.widthPixels - ui.dp(24) - n * ui.dp(8)) / n
    private fun toggleGrid() {
        val was = grid(); val c = cols()
        val firstItem = if (was) listV.firstVisiblePosition * c else listV.firstVisiblePosition
        gridOn = !was; Cfg.put(K + "lib_grid", if (!was) "1" else "0")
        gridBtn.text = if (!was) GRID_ON else GRID_OFF
        render(); listV.setSelection(if (!was) firstItem / c else firstItem)
    }

    private fun hbtn(t: String, f: () -> Unit): TextView = ui.circleBtn(t, false, f).apply {
        textSize = 16f; layoutParams = LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)).apply { setMargins(ui.dp(2), 0, ui.dp(2), 0) }
    }
    /** (v1855) زرار بأيقونة + اسم: عرضه الطبيعي، ومفيش قص ولا ضغط مهما ضاقت الشاشة */
    private fun toolBtn(t: String, f: () -> Unit): TextView = IconTextView(act).apply {
        text = t; textSize = 12.5f; gravity = Gravity.CENTER; maxLines = 1
        setTextColor(th.text); setPadding(ui.dp(13), ui.dp(9), ui.dp(13), ui.dp(9))
        background = ui.box(th.card, th.border, 20)
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) }
        setOnClickListener { f() }
    }
    private fun distLabel(d: String) = DISTS.firstOrNull { it.first == d }?.second ?: DISTS[0].second
    /** (v1855) دورة الترتيب بطلب علي: الاسم ← الأحدث ← الأقدم ← المدة ← الاسم (الحجم من الضغطة المطوّلة) */
    private fun cycleSort() {
        val i = SORT_CYCLE.indexOf(sortKey())
        setSort(SORT_CYCLE[(i + 1) % SORT_CYCLE.size])
    }
    private fun setSort(k: String) {
        Cfg.put(K + "lib_sort", k)
        if (::sortBtn.isInitialized) sortBtn.text = VideoLib.sortLabelOf(k)
        render(); try { listV.setSelection(0) } catch (_: Throwable) {}
        toastMsg(VideoLib.sortLabelOf(k))
    }

    init {
        // (v1983) تحميل ملفات الحالة في الخلفية — مفيش I/O على خيط الواجهة هنا
        loadStateBg()
        // الهيدر: العنوان يمين، وأزرار (رابط · فتح من الملفات · إعدادات · ريفريش) — الريفريش في أقصى الشمال
        val head = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(JT.S4), ui.dp(if (audio) JT.S3 else 2), ui.dp(JT.S4), ui.dp(if (audio) JT.S1 else 0)) }
        head.addView(backV)
        // (v1597 — بطلب علي) زرار ☰ والقايمة الجانبية اتشالوا: محتوياتها اتنقلت — المصادر في srcBar، الفولدرات/الكل/تجميع ذكي في distBtn، الفلاتر والاختصارات في ⭐ تحت
        val tcol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; addView(titleTv); addView(subTv) }
        head.addView(tcol, LinearLayout.LayoutParams(0, -2, 1f))
        // ▣ تحديد الكل (ضغطة مطولة: تحديد / إلغاء) · ⋮ و ✕ بيظهروا بس وفيه تحديد
        selAllBtn = hbtn("▣") { toggleAll() }
        selAllBtn.setOnLongClickListener { a -> a.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); popup(a, listOf("☑ تحديد الكل" to { selectAll() }, "☐ إلغاء التحديد" to { clearSel() }) + (if (inWebNow()) listOf("🗑 مسح كل الفيديوهات المصطادة" to { webClearAll() }) else emptyList())); true }
        selMenuBtn = hbtn("⋮") { }.apply { visibility = View.GONE; setOnClickListener { selMenu(it) } }
        selCloseBtn = hbtn("✕") { clearSel() }.apply { visibility = View.GONE }
        selAllBtn.visibility = View.GONE   // (v1198) ▣ تحديد الكل بيظهر وقت التحديد بس (التحديد بالضغطة المطوّلة على أي صف)
        head.addView(selAllBtn); head.addView(selMenuBtn); head.addView(selCloseBtn)
        queueBtn = hbtn("📋") { onQueue() }
        head.addView(queueBtn)
        recBtn = hbtn("🕘") { toggleRecents() }
        recBtn.setOnLongClickListener { a -> a.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); popup(a, listOf((if (artRows()) "🖼 صور الأغاني في الفولدرات: شغّالة (دوس للقفل)" else "🖼 صور الأغاني في الفولدرات: مقفولة (دوس للتشغيل)") to { toggleArtRows() }, "🧹 مسح سجل آخر المشغّل" to { clearRecents() })); true }
        if (audio) head.addView(recBtn)
        val linkBtn = hbtn("🔗") { onLink() }   // (v1198) اتشال من الهيدر — لسه في القايمة الجانبية ☰
        val pickBtn = hbtn("📂") { onPick() }   // (v1198) اتشال من الهيدر
        lateinit var setRef: View
        val setBtn = hbtn("⚙️") { onSettings(setRef) }; setRef = setBtn; head.addView(setBtn)
        var searchRow: View? = null
        val neoCompact = !TvFocus.onCtx(act)
        val findBtn = if (!neoCompact) null else hbtn("🔍") {
            val r = searchRow ?: return@hbtn
            val imm = act.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            if (r.visibility == View.VISIBLE) { r.visibility = View.GONE; imm?.hideSoftInputFromWindow(searchEt.windowToken, 0); if (query.isNotEmpty()) searchEt.setText("") }
            else { r.visibility = View.VISIBLE; searchEt.requestFocus(); searchEt.post { imm?.showSoftInput(searchEt, 0) } }
        }.also { it.contentDescription = "بحث"; head.addView(it) }
        refreshBtn = hbtn("🔄") { refreshBtn.animate().rotationBy(360f).setDuration(600).start(); userRefresh = true; onRefresh() }
        // (v1198) 🔄 اتشال من الهيدر: السحب لتحت من أول القايمة لسه بيعمل ريفريش
        normalBtns = (if (audio) listOf(recBtn, setBtn) else listOf(queueBtn, setBtn)) + listOfNotNull(findBtn)
        if (audio) { queueBtn.visibility = View.GONE; linkBtn.visibility = View.GONE; pickBtn.visibility = View.GONE }
        root.addView(head, LinearLayout.LayoutParams(-1, -2))
        // (v932) مربعين المصدر (📺 فيديوهات التلفزيون | 📱 فيديوهات الموبايل) فوق: تحت الهيدر (فيه ⚙️) وفوق صف الترتيب — كانوا تحت خالص فوق الشريط السفلي
        if (!audio) root.addView(srcBar, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(12), ui.dp(2), ui.dp(12), ui.dp(4)) })

        // (v1855 — بطلب علي) صف الترتيب بقى زرار واحد بيلف على أنواع الترتيب، وباقي الأزرار بأسماء بدل أيقونات صامتة
        sortBtn = toolBtn(VideoLib.sortLabelOf(sortKey())) { cycleSort() }
        sortBtn.setOnLongClickListener { a -> a.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); popup(a, VideoLib.sortLabels.map { p -> p.second to { setSort(p.first) } }); true }
        distBtn = toolBtn(distLabel(dist())) { cycleDist() }
        distBtn.setOnLongClickListener { a -> a.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); popup(a, DISTS.map { it.second to { setDist(it.first) } }); true }
        smartBtn = toolBtn("⋯ المزيد") { smartMenu(smartBtn) }
        smartBtn.setTextColor(if (smartFilter != null) th.primary else th.text)
        gridBtn = toolBtn(if (grid()) GRID_ON else GRID_OFF) { toggleGrid() }
        val toolRow = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2)) }
        toolRow.addView(sortBtn); toolRow.addView(distBtn); toolRow.addView(smartBtn); toolRow.addView(gridBtn)
        // سكرول أفقي بعرض كامل: كل زرار بعرضه الطبيعي — مفيش وزن ولا ضغط ولا زرار بيتقص
        if (TvFocus.onCtx(act)) root.addView(HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; layoutDirection = com.tttt.subtitler.I18n.pageDir; addView(toolRow) }, LinearLayout.LayoutParams(-1, -2))   // (v2348) نيو: الصف ده مكرر مع اللي تحت

        // (v337) تقسيم المصطادة (بيظهر جوه فولدر المصطادة بس): الكل / من يوتيوب / من المتصفح
        if (!audio) {
            val srcChips = ui.chips(WEB_SRC, { WEB_SRC[webSrc] }) { n -> if (n == YT_HIST) { onYtHistory() } else if (n == WEB_HID) { gate { webSrc = 4; secure(true); render(); listV.setSelection(0) } } else { if (webSrc == 4) secure(false); webSrc = WEB_SRC.indexOf(n).coerceAtLeast(0); render(); listV.setSelection(0) } }
            val sr = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(8), 0, ui.dp(8), 0); addView(srcChips); visibility = View.GONE }
            srcRow = sr; root.addView(sr, LinearLayout.LayoutParams(-1, -2))
        }
        // (v345) بحث شامل: 🔎 جنب الخانة بيفتح بحث واحد في الفيديوهات والموسيقى ويوتيوب
        val uniBtn = ui.text("🔎", 20f, if (Design.isNew() && th.isLight) th.text else Color.WHITE).apply {
            gravity = Gravity.CENTER; background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 14))
            setOnClickListener { onUniSearch?.invoke(searchEt.text.toString().trim()) }
        }
        val sRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        sRow.addView(searchEt, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(sRow, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(2)) })
        if (neoCompact) { searchRow = sRow; sRow.visibility = View.GONE }
        if (Design.isNeo() && !TvFocus.onCtx(act)) stateBox.addView(JbHero(act, th, JbUi.fx(act), "🗂", th.primary), 0, LinearLayout.LayoutParams(-1, ui.dp(100)))
        if (!TvFocus.onCtx(act)) neoHead = neoHeader().also { root.addView(it, LinearLayout.LayoutParams(-1, -2)) }
        // (v1537) مفهوم التصميم الجديد: شرائح «الكل · فيديو · موسيقى · تحميلات» تحت البحث — التصميم الجديد بس
        if (Design.isNew() && !audio) {
            val defs = listOf("الكل", "فيديو", "موسيقى", "تحميلات")
            var sel = 0
            val row2 = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL }   // (v1855) صف أفقي عادي — الـFlowRow كان بيلخبط الصف
            val chips2 = ArrayList<android.widget.TextView>()
            defs.forEachIndexed { i, n ->
                val chip = ui.text(n, 13f, th.text, false).apply {
                    gravity = Gravity.CENTER; setPadding(ui.dp(16), ui.dp(7), ui.dp(16), ui.dp(7)); isClickable = true
                    run { val tv = android.util.TypedValue(); if (act.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true) && tv.resourceId != 0) foreground = act.getDrawable(tv.resourceId) }
                    setOnClickListener {
                        when (i) {
                            2 -> onNavTab?.invoke(1)
                            3 -> onOpenDownloads?.invoke()
                            else -> { sel = i; if (curFolder != null || inRecents || query.isNotEmpty()) { curFolder = null; inRecents = false; query = ""; try { searchEt.setText("") } catch (_: Throwable) {} }; render(); listV.setSelection(0) }
                        }
                        chips2.forEachIndexed { j, c -> val bx = ui.box(if (j == sel) th.primary else th.card, if (j == sel) th.primary else th.border, 18, 1); c.background = if (j == sel) bx else JbUi.card(ui, th, 17, false, bx); c.setTextColor(if (j == sel) th.onPrimary else th.text) }
                    }
                }
                chips2.add(chip)
            }
            chips2.forEach { c -> row2.addView(c, LinearLayout.LayoutParams(-2, -2).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) }) }
            chips2[0].background = ui.box(th.primary, th.primary, 18, 1); chips2[0].setTextColor(th.onPrimary)
            chips2.forEachIndexed { j, c -> if (j != 0) { c.background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 18, 1)) } }
            root.addView(HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; layoutDirection = com.tttt.subtitler.I18n.pageDir; addView(row2) }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(12), 0, ui.dp(12), ui.dp(2)) })
        }
        // (v471) لوحة البداية (أكمل المشاهدة + آخر المضافات + البلاطات) اتشالت بطلب صاحب التطبيق — dashBox ما بقاش بيتعلّق في الواجهة
        if (Design.isNew() && !audio) root.addView(dashBox, LinearLayout.LayoutParams(-1, -2))   // (v1222) الشكل الجديد: كارت «كمّل المشاهدة» فوق القايمة

        listV.apply {
            divider = null; dividerHeight = 0; setSelector(android.R.color.transparent); isVerticalScrollBarEnabled = false
            setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(16)); clipToPadding = false; cacheColorHint = Color.TRANSPARENT
            layoutDirection = com.tttt.subtitler.I18n.pageDir
            Motion.listAnim(this)
            if (!audio && neoHead == null) addHeaderView(allRailHost, null, false)   // (v1696) لازم قبل الـadapter
            adapter = object : BaseAdapter() {
                override fun getCount() = if (grid()) (rows.size + cols() - 1) / cols() else rows.size
                override fun getItem(i: Int): Any = rows.getOrNull(if (grid()) i * cols() else i) ?: i
                override fun getItemId(i: Int) = i.toLong()
                override fun getViewTypeCount() = 7
                override fun getItemViewType(i: Int): Int = if (grid()) cols() + 1 else when (rows[i]) { is FolderItem -> 0; is WebVid -> 2; else -> 1 }
                override fun getView(i: Int, cv: View?, p: ViewGroup?): View {
                    if (grid()) { val n = cols(); return (cv ?: newGridRow(n)).also { bindGridRow(it, i, n) } }
                    val r = rows[i]
                    return when (r) {
                        is FolderItem -> (cv ?: newFolderRow()).also { bindFolder(it, r) }
                        is WebVid -> (cv ?: newVideoRow()).also { bindWeb(it, r) }
                        else -> (cv ?: newVideoRow()).also { bindVideo(it, r as VideoItem) }
                    }
                }
            }
        }
        stateBox.addView(stateBar, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)))
        stateBox.addView(stateTv, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(12) })
        stateBox.addView(stateBtn, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(12) })
        val body = FrameLayout(act); bodyHost = body
        // (v1868) أي تغيّر في ارتفاع الكروم العايم (ظهور/اختفاء كبسولة ⚙️ أو زرارين الميديا) يعيد حساب الحشوة السفلية
        try {
            MtFloat.barOf(act)?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> applyBottomPad() }
        } catch (e: Throwable) { LogStore.err("Lib:insetHook", e) }
        listV.post { applyBottomPad() }
        body.addView(listV, FrameLayout.LayoutParams(-1, -1)); body.addView(stateBox, FrameLayout.LayoutParams(-1, -1))
        body.addView(emptyTv, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        body.addView(ytScroll, FrameLayout.LayoutParams(-1, -1))
        body.addView(ptr, FrameLayout.LayoutParams(ui.dp(44), ui.dp(44), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        body.addView(toastTv, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        body.addView(resumeBtn, FrameLayout.LayoutParams(ui.dp(58), ui.dp(58), Gravity.BOTTOM or Gravity.LEFT).apply { setMargins(ui.dp(20), 0, 0, ui.dp(24)) })
        // سحب لتحت من أول القايمة = ريفريش
        var y0 = 0f; var pulling = false; var pd = 0f; var wasLock = false; var heroGesture = false; var startedAtTop = false
        val thr = ui.dp(60).toFloat(); val lockThr = ui.dp(125).toFloat()
        listV.setOnScrollListener(object : AbsListView.OnScrollListener {   // (v1224) السكرول بيرجّع الكارت صغير
            override fun onScrollStateChanged(v: AbsListView?, st: Int) {}
            override fun onScroll(v: AbsListView?, f: Int, c: Int, t: Int) { if (f > 0 && heroExpanded) heroExpand(false, false) }   // (v1245) من غير أنيميشن وقت السكرول (كان بيهنّج)
        })
        listV.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { y0 = e.rawY; pulling = false; wasLock = false; startedAtTop = listV.firstVisiblePosition == 0 && (listV.childCount == 0 || listV.getChildAt(0).top >= listV.paddingTop); heroGesture = false; false }   // (v1314) بطّلنا تكبير كارت كمّل المشاهدة مع السحب لتحت — يفضل صغير زي ما هو
                MotionEvent.ACTION_MOVE -> {
                    if (refreshing) return@setOnTouchListener false
                    val dy = e.rawY - y0
                    val atTop = listV.firstVisiblePosition == 0 && (listV.childCount == 0 || listV.getChildAt(0).top >= listV.paddingTop)
                    if (!pulling && dy > ui.dp(10) && atTop && startedAtTop) {   // (v1245) السحب لتحت بيشتغل بس لو الصباع نزل والقايمة أصلًا فوق — مش لما سكرول لفوق يوصل الأول (كان بيخطف السكرول ويعمل ريفريش)
                        pulling = true; y0 = e.rawY
                        val c = MotionEvent.obtain(e); c.action = MotionEvent.ACTION_CANCEL; listV.onTouchEvent(c); c.recycle()
                    }
                    if (pulling) {
                        val cap = if (inHidden) ui.dp(95).toFloat() else ui.dp(150).toFloat()
                        pd = ((e.rawY - y0) * 0.5f).coerceIn(0f, cap)
                        if (heroGesture) {   // (v1240) أول سحبة بتكبّر الكارت بس، من غير ريفريش — الريفريش في السحبة اللي بعدها
                            if (pd > ui.dp(30)) { heroExpand(true); ptr.alpha = 0f; listV.translationY = 0f; return@setOnTouchListener true }
                            return@setOnTouchListener true
                        }
                        listV.translationY = pd; ptr.translationY = pd - ui.dp(50)
                        ptr.alpha = (pd / ui.dp(40)).coerceIn(0f, 1f)
                        val lock = !inHidden && pd >= lockThr
                        if (lock != wasLock) {
                            wasLock = lock; ptr.text = if (lock) "🔒" else "🔄"
                            if (lock) ptr.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                        }
                        ptr.rotation = if (lock) 0f else pd * 4f
                        true
                    } else false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (pulling) {
                        pulling = false
                        if (heroGesture) { heroGesture = false; endPull(); return@setOnTouchListener true }
                        if (wasLock && e.actionMasked == MotionEvent.ACTION_UP) {
                            wasLock = false; endPull(); gate { openHidden() }
                        } else if (pd >= thr && e.actionMasked == MotionEvent.ACTION_UP) {
                            refreshing = true; userRefresh = true
                            listV.animate().translationY(ui.dp(56).toFloat()).setDuration(150).start()
                            ptr.animate().translationY(ui.dp(6).toFloat()).alpha(1f).setDuration(150).start()
                            spinner = ObjectAnimator.ofFloat(ptr, "rotation", ptr.rotation, ptr.rotation + 360f).apply {
                                duration = 700; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator(); start()
                            }
                            onPull()
                            ptr.postDelayed({ if (refreshing) { userRefresh = false; endPull() } }, 20000)
                        } else { wasLock = false; endPull() }
                        true
                    } else false
                }
                else -> false
            }
        }
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(selBar, LinearLayout.LayoutParams(-1, -2))   // (v658)
        startAuto()   // (v468) بداية مؤقّت التحديث التلقائي (١٠ ثوانٍ)
    }

    // ===== الحالات =====
    /** (v1884 — بطلب علي) مفيش شاشة لودينج: الفحص بيشتغل في الخلفية والقايمة اللي على الشاشة تفضل زي ما هي،
     *  والجديد/المتشال بيظهر لما النتيجة توصل. لو لسه مفيش أي حاجة معروضة بنعرض القايمة فاضية بحالة عادية. */
    fun showScanning() {
        scanning = true
        if (mode != "ready") { mode = "ready"; render() }
        if (all.isEmpty()) {
            try { subTv.text = "⏳ بفحص التخزين في الخلفية…" } catch (_: Throwable) {}
            skelShow()   // (v1993 — تصميم علي) هيكل رمادي ساكن مكان الشاشة الفاضية لحد ما الفحص يخلص
        }
    }
    /** (v2044) أول نتيجة وصلت (فيديوهات أو قايمة فاضية أو طلب صلاحية): شاشة اللودنج تقفل بعدها */
    @Volatile var firstShown = false
    fun showNoPermission() { firstShown = true; mode = "perm"; render() }
    /** (v2012 — بطلب علي) تبديل المصدر (موبايل ↔ تلفزيون): القايمة القديمة تتشال.
     *  كان resetNav بيمسح الفولدر والبحث بس، ففيديوهات الموبايل كانت تفضل معروضة تحت اسم التلفزيون لو التلفزيون فاضي. */
    fun clearList() { all = emptyList(); contentFp = Long.MIN_VALUE; scanning = true; render() }
    /** (v2011) فحص شغّال دلوقتي — بنستخدمه عشان الشاشة تعرض سكلتون بدل «مفيش فيديوهات» */
    private var scanning = false
    fun showVideos(list: List<VideoItem>) {
        firstShown = true
        // (v2013 — عطل علي، فيديو ١٣ ثانية) الحارس القديم كان بيسيب مسار الريفريش يمسح القايمة: userRefresh بيبقى true
        // والكاش بيبقى null بعد invalidate() فـMain بتبعت قايمة فاضية. القاعدة الجديدة: **أي** قايمة فاضية بترجع
        // والقايمة المعروضة مليانة = مابنمسحش حاجة، مهما كان المسار. والجهاز الفاضي فعلًا لسه بياخد حالة «مفيش فيديوهات».
        if (list.isEmpty() && all.isNotEmpty()) {
            LogStore.add("⚠ نتيجة فاضية اتجاهلت — القايمة الحالية فيها " + all.size + " عنصر")
            return
        }
        scanning = false
        skelHide()   // (v1993) النتيجة وصلت
        val fp = fingerprint(list)
        // (v468) نفس المحتوى بالظبط (كاش/فحص تلقائي): لا diff ولا render — من غير وميض ولا فقدان مكان السكرول ولا توست مكرر
        if (mode == "ready" && !userRefresh && fp == contentFp) { all = list; return }
        val keepPos = if (mode == "ready") listV.firstVisiblePosition else -1
        val keepOff = if (keepPos >= 0) (listV.getChildAt(0)?.top ?: 0) else 0
        val (added, removed) = diff(list)
        all = list; contentFp = fp; mode = "ready"; render()
        if (keepPos > 0) try { listV.setSelectionFromTop(keepPos, keepOff) } catch (_: Throwable) {}   // (v468) المحتوى اتغيّر: حافظ على مكان السكرول
        val what = if (added > 0 && removed > 0) "✨ +$added جديد · −$removed اتشال" else if (added > 0) "✨ +$added $noun جديد" else if (removed > 0) "🗑 −$removed $noun اتشال" else ""
        if (userRefresh) {
            userRefresh = false; endPull(); dropAnim()
            toastMsg(if (what.isNotEmpty()) what else if (audio) "✅ مفيش أغاني جديدة" else "✅ مفيش فيديوهات جديدة")
        } else if (what.isNotEmpty()) { toastMsg(what); dropAnim() }
    }
    val hasData: Boolean get() = mode == "ready" && all.isNotEmpty()

    /** رجوع من فولدر للقايمة الرئيسية. بترجّع true لو استهلكت الضغطة */
    fun back(): Boolean {
        if (sel.isNotEmpty()) { clearSel(); return true }
        if (query.isNotEmpty()) { searchEt.setText(""); return true }
        if (inHidden) { inHidden = false; secure(false); render(); listV.setSelection(rootPos); return true }
        if (inRecents) { inRecents = false; render(); listV.setSelection(rootPos); return true }
        if (webSrc == 4) { webSrc = 0; secure(false) }
        val cf = curFolder ?: return false
        curFolder = nodeIdx[cf]?.parentKey; render(); listV.setSelection(if (curFolder == null) rootPos else 0); return true
    }

    /** (v460) تبديل قسم العرض (فولدرات/الكل/تجميع ذكي) — (v1597) أيقونة ثلاثية */
    private fun setDist(d: String) {
        Cfg.put(K + "lib_dist", d)
        if (::distBtn.isInitialized) distBtn.text = distLabel(d)
        curFolder = null; inRecents = false; sel.clear(); render(); listV.setSelection(0)
        toastMsg(DISTS.firstOrNull { it.first == d }?.second ?: d)
    }

    /** (v1597 — بطلب علي) قايمة ⭐: الفلاتر الذكية + الاختصارات اللي كانت في ☰ (آخر المشغّل · تشغيل من رابط · فتح من الملفات) */
    /** (v1827) 📊 إحصائيات المكتبة: أعداد وأحجام ومُدد من غير ما تفتح فولدر فولدر */
    private fun libStats() {
        val vids = try { visible() } catch (_: Exception) { all }
        if (vids.isEmpty()) { toastMsg("📊 مفيش فيديوهات"); return }
        val folders = vids.map { it.folderKey }.toHashSet().size
        val totalMs = vids.sumOf { it.durMs }
        val favN = vids.count { it.videoId in favs }
        val ratedN = vids.count { (rates[it.videoId] ?: 0) > 0 }
        val hiddenN = try { all.count { isHidden(it) } } catch (_: Exception) { 0 }
        val biggest = vids.maxByOrNull { it.size }
        val longest = vids.maxByOrNull { it.durMs }
        val msg = StringBuilder()
        msg.append("الفيديوهات: ").append(vids.size).append('\n')
        msg.append("الفولدرات: ").append(folders).append('\n')
        msg.append("الحجم الكلي: ").append(VideoLib.fmtSize(vids.sumOf { it.size })).append('\n')
        msg.append("المدة الكلية: ").append(VideoLib.fmtDur(totalMs)).append('\n')
        msg.append("مفضلة: ").append(favN).append(" · متقيّمة: ").append(ratedN).append(" · مخفية: ").append(hiddenN)
        if (biggest != null) msg.append('\n').append("أكبر ملف: ").append(biggest.title.take(40)).append(" (").append(VideoLib.fmtSize(biggest.size)).append(')')
        if (longest != null && longest.durMs > 0) msg.append('\n').append("أطول فيديو: ").append(longest.title.take(40)).append(" (").append(VideoLib.fmtDur(longest.durMs)).append(')')
        GAlert(act).setTitle("📊 إحصائيات المكتبة").setMessage(msg.toString()).setPositiveButton("تمام", null).show()
    }

    /** (v1842) فيديوهات لسه ماتشافتش (أقل من ٩٢٪) — لزرار «كمّل» في الفولدر */
    private fun unwatchedIn(vs: List<VideoItem>): List<VideoItem> =
        vs.filter { v -> val r = recMap[v.videoId]; r == null || r.durSec <= 0 || (r.posSec / r.durSec) < PlayerLogic.DONE_FRAC }   // (v1854) نفس عتبة التطبيق ٩٥٪

    // ───────── (v1841) 📈 إحصائيات المشاهدة ─────────

    /** وقت المشاهدة الفعلي لمقطع: الموضع المحفوظ، وبحد أقصى مدة الفيديو نفسها */
    private fun watchedSec(r: Recent): Double = if (r.durSec > 0) Math.min(r.posSec, r.durSec) else Math.max(0.0, r.posSec)

    private fun watchStats() {
        val rs = try { recents() } catch (_: Throwable) { emptyMap<String, Recent>() }.values.toList()
        if (rs.isEmpty()) { toastMsg("📈 مفيش مشاهدة مسجّلة لسه — شغّل أي فيديو وبعدين ارجع هنا"); return }
        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 24 * 3600 * 1000
        val totalSec = rs.sumOf { watchedSec(it) }
        val doneN = rs.count { it.durSec > 0 && it.posSec / it.durSec >= PlayerLogic.DONE_FRAC }
        val wk = rs.filter { it.ts >= weekAgo }
        val wkSec = wk.sumOf { watchedSec(it) }
        val avgPct = if (rs.isEmpty()) 0 else (rs.sumOf { r -> if (r.durSec > 0) Math.min(100.0, r.posSec / r.durSec * 100.0) else 0.0 } / rs.size).toInt()
        val byId = try { all.associateBy { it.videoId } } catch (_: Throwable) { emptyMap<String, VideoItem>() }
        val top = rs.sortedByDescending { watchedSec(it) }.take(5)
        val folderSec = HashMap<String, Double>()
        for (r in rs) { val f = byId[r.id]?.folderName?.ifBlank { null } ?: "يوتيوب"; folderSec[f] = (folderSec[f] ?: 0.0) + watchedSec(r) }
        val topFolders = folderSec.entries.sortedByDescending { it.value }.take(3)
        val msg = StringBuilder()
        msg.append("⏱ تقدّمك في الفيديوهات: ").append(VideoLib.fmtDur((totalSec * 1000).toLong())).append('\n')   // (v1851 — C6) الرقم مجموع مواضع الحفظ، فاسمه «تقدّمك» مش «وقت مشاهدة»
        msg.append("🎬 فيديوهات اتفرّجت عليها: ").append(rs.size).append(" · خلّصتها: ").append(doneN).append('\n')
        msg.append("📊 متوسط الإكمال: ").append(avgPct).append("%\n")
        msg.append("🗓 آخر ٧ أيام: ").append(wk.size).append(" فيديو · ").append(VideoLib.fmtDur((wkSec * 1000).toLong()))
        if (top.isNotEmpty()) {
            msg.append("\n\nأكتر اللي قعدت معاهم:")
            for (r in top) msg.append('\n').append("• ").append(r.title.take(34)).append(" — ").append(VideoLib.fmtDur((watchedSec(r) * 1000).toLong()))
        }
        if (topFolders.isNotEmpty()) {
            msg.append("\n\nأكتر الفولدرات:")
            for (e in topFolders) msg.append('\n').append("• ").append(e.key.take(28)).append(" — ").append(VideoLib.fmtDur((e.value * 1000).toLong()))
        }
        msg.append("\n\n(الأرقام دي مجموع الأماكن اللي وقفت عندها — لو قفزت لآخر فيديو بتتحسب كاملة)")
        GAlert(act).setTitle("📈 إحصائيات المشاهدة").setMessage(msg.toString()).setPositiveButton("تمام", null).show()
        LogStore.add("📈 إحصائيات المشاهدة: " + rs.size + " فيديو · " + VideoLib.fmtDur((totalSec * 1000).toLong()))
    }

    // ───────── (v1836) كاشف المكرر ─────────

    /** مجموعات مكررة: نفس الاسم (بعد شيل «(1)» والامتداد) أو نسخة طبق الأصل بنفس الحجم والمدة */
    private fun dupGroups(): List<List<VideoItem>> {
        val vids = (try { visible() } catch (_: Exception) { all }).filter { !MergedLibrary.isTv(it) }
        fun norm(s0: String) = s0.substringBeforeLast('.').lowercase()
            .replace(Regex("\\(\\d+\\)"), " ").replace(Regex("\\s+"), " ").trim()
        val out = ArrayList<List<VideoItem>>()
        val seen = HashSet<String>()
        for (g in vids.filter { it.name.isNotBlank() }.groupBy { norm(it.name) }.values) {
            if (g.size > 1) { out.add(g); g.forEach { seen.add(it.uri) } }
        }
        val rest = vids.filter { it.uri !in seen && it.size > 0L }
        for (g in rest.groupBy { it.size.toString() + ":" + it.durMs }.values) if (g.size > 1) out.add(g)
        return out.sortedByDescending { g -> g.sumOf { it.size } }
    }

    /** شيت المكرر: كل مجموعة، مين الأكبر (اللي بنسيبه)، والباقي بيتشال من هنا بضغطة مع تأكيده هو */
    private fun dupesSheet() {
        val groups = try { dupGroups() } catch (e: Throwable) { LogStore.err("LibraryUi:dupes", e); emptyList() }
        if (groups.isEmpty()) { toastMsg("🧹 مفيش فيديوهات مكررة — المكتبة نضيفة"); return }
        val extraBytes = groups.sumOf { g -> g.sumOf { it.size } - (g.maxByOrNull { it.size }?.size ?: 0L) }
        val extraN = groups.sumOf { it.size - 1 }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(10)) }
        col.addView(TextView(act).apply {
            text = groups.size.toString() + " مجموعة · " + extraN + " ملف زايد · ممكن توفّر " + VideoLib.fmtSize(extraBytes)
            textSize = 13f; setTextColor(th.muted); setPadding(ui.dp(6), ui.dp(2), ui.dp(6), ui.dp(10))
        }, LinearLayout.LayoutParams(-1, -2))
        val ad = GAlert(act).setTitle("🧹 فيديوهات مكررة")
        for (g in groups) {
            val keeper = g.maxByOrNull { it.size } ?: g.first()
            val extra = g.sumOf { it.size } - keeper.size
            col.addView(TextView(act).apply {
                text = keeper.name; textSize = 13.5f; setTextColor(th.text); maxLines = 2
                ellipsize = TextUtils.TruncateAt.END; setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(1))
            }, LinearLayout.LayoutParams(-1, -2))
            col.addView(TextView(act).apply {
                text = g.size.toString() + " نسخ · " + VideoLib.fmtSize(g.sumOf { it.size }) + " · الزايد " + VideoLib.fmtSize(extra)
                textSize = 11.5f; setTextColor(th.muted); setPadding(ui.dp(6), 0, ui.dp(6), ui.dp(4))
            }, LinearLayout.LayoutParams(-1, -2))
            for (v in g) {
                val keep = v.uri == keeper.uri
                val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6)) }
                val info = TextView(act).apply {
                    text = (if (keep) "✓ سايب: " else "• ") + v.folderName.ifBlank { "—" } + " · " + VideoLib.fmtSize(v.size)
                    textSize = 12f; setTextColor(if (keep) th.primary else th.text); maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
                if (!keep) {
                    val play = TextView(act).apply {
                        text = "▶"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(th.text)
                        setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4))
                        background = GradientDrawable().apply { setColor(th.surface); cornerRadius = ui.dp(10).toFloat() }
                        setOnClickListener { markPlayed(v); playGo(v) }
                    }
                    val del = TextView(act).apply {
                        text = "🗑"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(th.danger)
                        setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(4))
                        background = GradientDrawable().apply { setColor(th.surface); cornerRadius = ui.dp(10).toFloat() }
                        setOnClickListener { LogStore.add("🧹 مكرر: مسح «" + v.name + "»"); dlgRef?.dismiss(); onDelete(v) }   // (v1836) تأكيد الحذف بيجي من شاشة الحذف نفسها
                    }
                    row.addView(play, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(6) })
                    row.addView(del, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(6) })
                }
                col.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
        }
        val sv = ScrollView(act).apply { addView(col, FrameLayout.LayoutParams(-1, -2)) }
        dlgRef = null
        val d = ad.setView(sv).setPositiveButton("تمام", null).show()
        dlgRef = d
        LogStore.add("🧹 كاشف المكرر: " + groups.size + " مجموعة · " + extraN + " زايد · " + VideoLib.fmtSize(extraBytes))
    }

    private fun smartMenu(anchor: View) {
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += (if (smartFilter == "fav") "✓ " else "") + "⭐ المفضلة" to { setSmart("fav") }
        items += (if (smartFilter == "unwatched") "✓ " else "") + "🆕 غير مُشاهَد" to { setSmart("unwatched") }
        items += (if (smartFilter == "progress") "✓ " else "") + "▶ قيد المشاهدة" to { setSmart("progress") }
        items += (if (smartFilter == "top") "✓ " else "") + "🌟 المقيّمة عاليًا" to { setSmart("top") }
        if (smartFilter != null) items += "✖ إلغاء المرشّح" to { setSmart(null) }
        if (!audio) items += "🕘 آخر المشغّل" to { toggleRecents() }
        if (!audio) items += "🔗 تشغيل من رابط" to { onLink() }
        items += "📂 فتح من الملفات" to { onPick() }
        items += "📊 إحصائيات المكتبة" to { libStats() }   // (v1827)
        items += "🧹 فيديوهات مكررة" to { dupesSheet() }   // (v1836)
        items += "📈 إحصائيات المشاهدة" to { watchStats() }   // (v1841)
        // (v1824) 🎲 تشغيل عشوائي: بيخلط المكتبة (أو المرشّح الحالي) ويشغّلها بترتيب عشوائي
        items += "🎲 شغّل عشوائي" to {
            val pool = try { smartList(visible()) } catch (_: Exception) { visible() }
            if (pool.isEmpty()) toastMsg("🎲 مفيش فيديوهات تتشغّل")
            else { val sh = pool.shuffled(); toastMsg("🎲 عشوائي (${sh.size})"); onPlayFolder(FolderItem("__shuffle__", "🎲 عشوائي (${sh.size})", "", sh)) }
        }
        // (v2336) نيو: المرشحات في زرار «تصفية» فمش مكررة هنا
        popup(anchor, if (!TvFocus.onCtx(act)) items.filterNot { p -> listOf("المفضلة", "غير مُشاهَد", "قيد المشاهدة", "المقيّمة", "المرشّح", "آخر المشغّل").any { p.first.contains(it) } } else items)
    }

    fun render() {
        updateSourceBar()
        neoHead?.visibility = if (mode != "perm") View.VISIBLE else View.GONE   // (v2348) الترتيب يفضل ظاهر جوه الفولدر
        if (neoHead != null) paintNeoBar()
        resumeBtn.visibility = View.GONE
        recMap = try { recents() } catch (_: Exception) { emptyMap() }
        val sort = sortKey()
        when (mode) {
            "perm" -> { setState(false, if (audio) "محتاج إذن الوصول لملفات الصوت عشان أعرض الموسيقى اللي على الجهاز." else "محتاج إذن الوصول للفيديوهات عشان أعرض فولدرات الجهاز.", "السماح بالوصول"); return }
        }
        if (all.isEmpty()) {
            // (v2011) فحص شغّال: سكلتون بدل حالة «مفيش فيديوهات» الكاذبة
            if (scanning) { emptyTv.visibility = View.GONE; stateBox.visibility = View.GONE; bodyHost?.visibility = View.VISIBLE; listV.visibility = View.VISIBLE; skelShow(); return }
            emptyTv.visibility = View.GONE; setState(false, if (audio) "مفيش ملفات صوت اتلاقت على الجهاز.\nلو أغانيك موجودة دوس 🔄 للفحص من جديد." else "مفيش فيديوهات اتلاقت على الجهاز.\nلو فيديوهاتك موجودة دوس 🔄 للفحص من جديد، أو افتح فيديو من 📂.", null); return
        }
        val src = if (inHidden) all.filter { isHidden(it) } + HideBox.items(act).filter { hb -> all.none { it.videoId == hb.videoId } } else visible()   // (v1314) المخفي = المنطقي (القديم) + المنقولين فعليًا لفولدر الإخفاء
        val cf = curFolder
        val inWeb = !inHidden && query.isEmpty() && cf == WEB_KEY
        srcRow?.visibility = if (inWeb) View.VISIBLE else View.GONE
        if (!audio && !inHidden && query.isEmpty() && (cf == null || inWeb)) WebVideos.load(act).let { all0 ->
            // (v467) بطلب صاحب التطبيق: أي فيديو مصطاد من موقع اتحظر بعد الاصطياد بيختفي من القايمة العادية وبيروح «المخفي من الإنترنت» (المقفول بالقفل/البصمة) — ولو الحظر اتشال بيرجع لوحده
            val fromBlocked = { w: WebVid -> try { SiteBlock.keyOf(w.page.ifEmpty { w.ref })?.let { k -> SiteBlock.has(act, k) } == true } catch (_: Throwable) { false } }
            webList = all0.filter { !it.hidden && !fromBlocked(it) && !Protected.hide(it.title, it.page.ifEmpty { it.ref }, it.url, it.id) }; webHidList = all0.filter { it.hidden || fromBlocked(it) } }
        refreshAllRail(!audio && !inHidden && query.isEmpty() && cf == null && mode == "ready")   // (v1696)
        if (audio && neoHead != null) neoSongRail(!inHidden && !inRecents && query.isEmpty() && cf == null && smartFilter == null && mode == "ready")
        // (v2282) الموسيقى: التسجيلات والمكالمات في فولدرين لوحدهم ومش داخلين مع الأغاني
        val split = audio && !inHidden
        val songs = if (split) src.filter { RecKind.of(it) == RecKind.SONG } else src
        val recFolders: List<FolderItem> = if (!split) emptyList() else listOf(RecKind.VOICE to "تسجيلات", RecKind.CALL to "تسجيلات المكالمات").mapNotNull { (kind, title) ->
            val vs = src.filter { RecKind.of(it) == kind }
            if (vs.isEmpty()) null else FolderItem(if (kind == RecKind.CALL) RecKind.CALL_KEY else RecKind.VOICE_KEY, title, "", VideoLib.sortVideos(vs, sort), icon = RecKind.icon(kind), virtual = true)
        }
        val folders = buildTree(songs)
        // (v2335) نيو: المكالمات والتسجيلات جوه فولدر واحد «الريكوردات» فوق
        val recTop: List<FolderItem> = if (Design.isNeo() && recFolders.isNotEmpty()) listOf(FolderItem(RecKind.ROOT_KEY, "الريكوردات", "",
            recFolders.flatMap { it.videos }, icon = "🎙", virtual = true,
            kids = recFolders.map { f -> FolderItem(f.key, f.name, "", f.videos, icon = f.icon, parentKey = RecKind.ROOT_KEY, virtual = true) })) else recFolders
        if (recTop.isNotEmpty()) nodeIdx = nodeIdx + (recTop + recTop.flatMap { it.kids }).associateBy { it.key }
        val folder = if (!inHidden && cf != null && !inWeb) nodeIdx[cf] else null
        if (!inHidden && cf != null && !inWeb && folder == null) curFolder = null
        if (smartFilter != null && query.isEmpty() && !inHidden && !inRecents && !inWeb) {
            rows = VideoLib.sortVideos(smartList(songs), sort)   // (v469) D6 عرض مجموعة ذكية (مفضلة/غير مشاهد/قيد المشاهدة/مقيمة عاليًا)
            titleTv.text = smartName(); subTv.text = "${rows.size} $noun"; backV.visibility = View.VISIBLE
        } else if (query.isNotEmpty()) {
            val hits = VideoLib.search(if (folder != null && RecKind.isFolder(folder)) folder.videos else songs, query)
            rows = hits
            titleTv.text = "🔍 نتائج البحث"; subTv.text = "${hits.size} $noun"; backV.visibility = if (inHidden) View.VISIBLE else View.GONE
        } else if (inHidden) {
            rows = VideoLib.sortVideos(src, sort)
            titleTv.text = "🙈 المخفي"; subTv.text = "${src.size} $noun · ${VideoLib.fmtSize(src.sumOf { it.size })}"; backV.visibility = View.VISIBLE
        } else if (inWeb) {
            val yIds = emptySet<String>()
            fun fromYt(w: WebVid) = w.id.startsWith("yt:") && w.id.removePrefix("yt:") in yIds
            val shown = when (webSrc) { 1 -> webList.filter { fromYt(it) }; 2 -> webList.filter { !fromYt(it) }; 4 -> webHidList; else -> webList }
            rows = shown
            titleTv.text = if (webSrc == 4) "🔒 المخفي من الإنترنت" else "🌐 المصطادة من الإنترنت"; subTv.text = if (webSrc == 0) "${webList.size} فيديو" else if (webSrc == 4) "${shown.size} فيديو" else "${shown.size} من ${webList.size} فيديو"; backV.visibility = View.VISIBLE
        } else if (inRecents) {
            val byUri = src.associateBy { it.uri }
            rows = RecentSongs.list().mapNotNull { byUri[it] }
            titleTv.text = "🕘 آخر المشغّل"; subTv.text = "${rows.size} $noun"; backV.visibility = View.VISIBLE
        } else if (folder != null) {
            val mix = ArrayList<Any>(); mix.addAll(VideoLib.sortFolders(folder.kids, sort)); mix.addAll(VideoLib.sortVideos(folder.own, sort)); rows = mix
            titleTv.text = (if (folder.icon.isNotEmpty()) folder.icon + " " else "📂 ") + folder.name; subTv.text = "${folder.videos.size} $noun · ${VideoLib.fmtSize(folder.totalSize)}"; backV.visibility = View.VISIBLE
        } else if (dist() == "flat") {
            val head0: List<Any> = if (audio) emptyList() else (if (BgJobs.jobs.isNotEmpty()) listOf<Any>(bgFolder) else emptyList<Any>())
            rows = head0 + recTop + VideoLib.sortVideos(songs, sort) + protRows()
            titleTv.text = if (audio) "🗂 كل الأغاني" else "🗂 كل الفيديوهات"; subTv.text = "${songs.size} $noun · ${VideoLib.fmtSize(songs.sumOf { it.size })}"; backV.visibility = View.GONE
        } else {
            // (v432) التوزيع الذكي: المسلسلات/الفنانين المجمّعين الأول (مرتّبين لوحدهم) وبعدهم الفولدرات العادية — مش مخلوطين بالأبجدية
            val smart = dist() == "smart"
            val (grp, plain) = if (smart) folders.partition { it.virtual } else Pair(emptyList<FolderItem>(), folders)
            val ordered = VideoLib.sortFolders(grp, sort) + VideoLib.sortFolders(plain, sort)
            rows = (if (audio) emptyList<Any>() else (if (BgJobs.jobs.isNotEmpty()) listOf<Any>(bgFolder) else emptyList<Any>())) + recTop + ordered + protRows()
            titleTv.text = if (audio) "🎵 الموسيقى" else "📁 الفيديوهات"
            subTv.text = if (smart && grp.isNotEmpty()) "${grp.size} ${if (audio) "فنان" else "مسلسل"} · ${plain.size} مجلد · ${songs.size} $noun" else "${folders.size} مجلد · ${songs.size} $noun"
            backV.visibility = View.GONE
        }
        applyBottomPad()   // (v1868) الحشوة السفلية بتتظبط مع كل رسم (الكروم العايم ممكن يكون اتغيّر: كبسولة ⚙️/الشريط)
        val rootHead = !audio && curFolder == null && query.isEmpty() && !inHidden && !inRecents && smartFilter == null   // (v2371) عنوان الجذر صغير عشان رف آخر المشاهدة يكبر
        titleTv.textSize = if (rootHead) 14f else 20f
        subTv.visibility = if (rootHead) View.GONE else View.VISIBLE
        val lvl = if (query.isNotEmpty()) "q" else if (inHidden) "h" else if (inRecents) "r" else if (inWeb) "w" else "f:" + (curFolder ?: "")
        if (lvl != selLevel) { selLevel = lvl; sel.clear() }
        sel.retainAll(selectableKeys().toSet())
        emptyTv.text = if (rows.isNotEmpty()) "" else if (inWeb) "مفيش فيديوهات مصطادة لسه.\nأي فيديو تفتحه من لينك أو من المتصفح بيتسجل هنا لوحده بالاسم والتقدم." else if (inRecents && query.isEmpty()) "🕘 لسه ما شغّلتش أي أغنية.\nأي أغنية تشغّلها هتظهر هنا بالأحدث فوق." else if (inHidden && query.isEmpty()) "مفيش $noun مخفية.\nدوس ⋮ أو اضغط ضغطة مطولة على أي $noun واختار 🙈 الإخفاء." else if (query.isEmpty()) "كل الملفات مخفية.\nاسحب لتحت وكمّل لحد 🔒 وسيب عشان تفتح المخفي." else "مفيش نتائج."
        emptyTv.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        // (v344) بحث محلي فاضي → اقتراحات يوتيوب / البحث في المتصفح (لو مربوطين)
        if (query.isNotEmpty() && rows.isEmpty() && onYtPick != null && onWebSearch != null) { emptyTv.visibility = View.GONE; if (ytScroll.visibility != View.VISIBLE || ytBox.childCount == 0 || ytLastQ != query) { ytLastQ = query; showYtFallback() } }
        else { ytLastQ = ""; hideYtFallback() }
        stateBox.visibility = View.GONE; listV.visibility = View.VISIBLE
        updateDash()
        notifyList()
        if (lvl != animLvl) { animLvl = lvl; Motion.replay(listV) }   // (v312) أنيميشن الصفوف مع كل مستوى جديد بس (مش مع كل حرف بحث)
        applySelHeader()
        updateResume()
        if (::recBtn.isInitialized) recBtn.text = if (inRecents) "📂" else "🕘"
    }

    /** (v1224) الشكل الجديد: كارت «كمّل المشاهدة» مصغّر فوق القايمة (صورة الفيديو + شريط تقدّم من الشمال لليمين). بالسحب لتحت من أول القايمة بيتكبّر ويبيّن لقطة من الفيديو عند اللحظة اللي وقفت عندها، وبالسكرول بيرجع صغير. */
    @Volatile private var heroExpanded = false
    private val frameCache = HashMap<String, android.graphics.Bitmap>()
    private fun heroExpand(on: Boolean, animate: Boolean = true) {
        if (!Design.isNew() || on == heroExpanded) return
        heroExpanded = on; dashKey = Int.MIN_VALUE
        if (animate) try { android.transition.TransitionManager.beginDelayedTransition(dashBox, android.transition.AutoTransition().apply { duration = 300; interpolator = android.view.animation.DecelerateInterpolator(1.6f) }) } catch (_: Throwable) {}
        updateHero()
    }
    private fun roundClip(v: View, rDp: Int) {
        v.outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(vw: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, vw.width, vw.height, ui.dp(rDp).toFloat()) } }
        v.clipToOutline = true
    }
    private fun fmtT(sec: Double): String { val t = sec.toInt(); return "%d:%02d".format(t / 60, t % 60) }
    private fun loadFrame(v: VideoItem, posSec: Double, iv: ImageView) {
        val k = v.uri + "@" + posSec.toInt()
        frameCache[k]?.let { iv.setImageBitmap(it); return }
        Thumbs.load(act, v) { b -> if (b != null && iv.drawable == null) iv.setImageBitmap(b) }
        Thread {
            var out: android.graphics.Bitmap? = null
            try {
                val r = android.media.MediaMetadataRetriever()
                try {
                    r.setDataSource(act, android.net.Uri.parse(v.uri))
                    val fr = r.getFrameAtTime((posSec * 1000000.0).toLong(), android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (fr != null) out = if (fr.width > 960) android.graphics.Bitmap.createScaledBitmap(fr, 960, (fr.height * 960L / fr.width).toInt().coerceAtLeast(1), true) else fr
                } finally { try { r.release() } catch (_: Throwable) {} }
            } catch (_: Throwable) {}
            val bb = out
            if (bb != null) act.runOnUiThread { try { frameCache[k] = bb; iv.setImageBitmap(bb) } catch (_: Throwable) {} }
        }.start()
    }
    private fun updateHero() {
        if (audio) return
        val showDash = !inHidden && !inRecents && query.isEmpty() && curFolder == null && smartFilter == null && mode == "ready"
        if (!showDash) { dashBox.visibility = View.GONE; return }
        val src = visible()
        val cont = src.mapNotNull { v -> val r = recMap[v.videoId]; if (r != null && r.durSec > 0 && r.posSec > 5 && r.posSec / r.durSec < 0.95) Triple(v, r, (r.posSec / r.durSec * 100).toInt()) else null }.sortedByDescending { it.second.ts }.take(1)
        if (cont.isEmpty()) { dashBox.visibility = View.GONE; return }
        val hv = cont[0].first; val hr = cont[0].second
        val hp = cont[0].third.coerceIn(1, 99)
        val key = (hv.videoId + ":" + hp + "|" + heroExpanded + "|hero2").hashCode()
        dashBox.visibility = View.VISIBLE
        if (key == dashKey) return
        dashKey = key
        dashBox.removeAllViews()
        val exp = heroExpanded
        val card = LinearLayout(act).apply {
            orientation = if (exp) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ui.dp(JT.S3), ui.dp(JT.S3), ui.dp(JT.S3), ui.dp(JT.S3))   // (v1872) حشوة من سلّم المسافات — الإطار حوالين الصورة متساوي
            // (v1872) تدرّج فحمي من الهوية بدل mint/violet — السبيك بيمنع أي لون خارج AMOLED/فحمي/كريمي
            val cols = if (th.isLight) intArrayOf(th.card, th.surface) else intArrayOf(JT.SURF2, JT.SURF1)
            background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, cols).apply { cornerRadius = ui.dp(JT.R_LG).toFloat(); setStroke(ui.dp(1), th.border) }
            isClickable = true
            setOnClickListener { markPlayed(hv); playGo(hv) }
        }
        roundClip(card, JT.R_LG)
        val iv = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(th.border) }
        roundClip(iv, JT.R_SM)   // (v1872) زوايا الصورة من سلّم الأنصاف
        val info = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(4), ui.dp(8), ui.dp(4)) }
        info.addView(ui.text("▶ كمّل المشاهدة" + (if (exp) "  ·  وقفت عند " + fmtT(hr.posSec) else ""), 12f, th.primary, true))
        info.addView(ui.text(hv.title, if (exp) 16f else 14.5f, th.text, true).apply { maxLines = if (exp) 2 else 1; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(3) })
        val bar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; background = ui.box(th.border, th.border, 3) }
        bar.addView(View(act).apply { background = ui.box(th.primary, th.primary, 3) }, LinearLayout.LayoutParams(0, ui.dp(5), hp.toFloat()))
        bar.addView(View(act), LinearLayout.LayoutParams(0, ui.dp(5), (100 - hp).toFloat()))
        info.addView(bar, LinearLayout.LayoutParams(-1, ui.dp(5)).apply { topMargin = ui.dp(JT.S2) })
        if (exp) {
            card.addView(iv, LinearLayout.LayoutParams(-1, ui.dp(196)))
            card.addView(info, LinearLayout.LayoutParams(-1, -2))
            loadFrame(hv, hr.posSec, iv)
        } else {
            card.addView(iv, LinearLayout.LayoutParams(ui.dp(104), ui.dp(72)))
            card.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            Thumbs.load(act, hv) { b -> if (b != null) iv.setImageBitmap(b) }
        }
        dashBox.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(JT.S2) })
    }

    /** (v469) D3 لوحة البداية: أكمل المشاهدة (من سجل الاستئناف) + آخر المضافات + بلاطات إجراءات سريعة — بتتحدّث بس لما محتواها يتغيّر فعليًا (مفتاح بصمة) عشان التحديث التلقائي كل ١٠ ثوانٍ ما يومضهاش */
    private fun updateDash() {
        if (!Design.isNew()) return   // (v471) القديم: اللوحة مقفولة زي ما كانت
        updateHero(); return   // (v1222) الجديد: كارت كمّل المشاهدة (الكود تحتها متسيب من غير حذف)
        if (audio) return
        val showDash = !inHidden && !inRecents && query.isEmpty() && curFolder == null && smartFilter == null && mode == "ready"
        if (!showDash) { dashBox.visibility = View.GONE; return }
        val src = visible()
        val cont = src.mapNotNull { v -> val r = recMap[v.videoId]; if (r != null && r.durSec > 0 && r.posSec > 5 && r.posSec / r.durSec < 0.95) Triple(v, r, (r.posSec / r.durSec * 100).toInt()) else null }.sortedByDescending { it.second.ts }.take(6)
        val fresh = src.sortedByDescending { it.added }.take(4)
        val key = (cont.joinToString(",") { it.first.videoId + ":" + it.third } + "|" + fresh.joinToString(",") { it.videoId } + "|" + (onDash != null)).hashCode()
        dashBox.visibility = View.VISIBLE
        if (key == dashKey) return
        dashKey = key
        dashBox.removeAllViews()
        dashBox.addView(ui.text("🏠 لوحة البداية", 13f, th.primary, true).apply { setPadding(0, ui.dp(4), 0, ui.dp(2)) })
        if (cont.isNotEmpty()) {
            dashBox.addView(ui.text("▶ أكمل المشاهدة", 12f, th.muted, true))
            val hs = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false }
            val hr = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            cont.forEach { (v, _, pc) ->
                val chip = ui.text("▶ " + v.title + " · $pc%", 12.5f, th.text, true).apply {
                    setSingleLine(); ellipsize = TextUtils.TruncateAt.END; maxWidth = ui.dp(210)
                    setPadding(ui.dp(12), ui.dp(9), ui.dp(12), ui.dp(9)); background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 12))
                    setOnClickListener { markPlayed(v); playGo(v) }
                }
                hr.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(8) })
            }
            hs.addView(hr); dashBox.addView(hs, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        }
        if (fresh.isNotEmpty()) {
            dashBox.addView(ui.text("🆕 آخر المضافات", 12f, th.muted, true))
            fresh.forEach { v ->
                val row = ui.text("🎞 " + v.title, 13f, th.text).apply {
                    setSingleLine(); ellipsize = TextUtils.TruncateAt.END
                    setPadding(ui.dp(10), ui.dp(7), ui.dp(10), ui.dp(7)); background = JbUi.card(ui, th, 16, false, ui.box(th.surface, th.border, 10))
                    setOnClickListener { markPlayed(v); playGo(v) }
                }
                dashBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(4) })
            }
        }
        val tiles = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fun tile(t: String, f: () -> Unit) {
            val b = ui.text(t, 13f, th.primary, true).apply { gravity = Gravity.CENTER; setPadding(ui.dp(6), ui.dp(11), ui.dp(6), ui.dp(11)); background = JbUi.card(ui, th, 16, true, ui.box(th.surface, th.primary, 12)); setOnClickListener { f() } }
            tiles.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), ui.dp(4), ui.dp(3), ui.dp(2)) })
        }
        tile("🌙 ترجم") { onQueue() }
        tile("▶ يوتيوب") { onDash?.invoke("yt") }
        tile("🎵 موسيقى") { onDash?.invoke("music") }
        tile("🌐 متصفح") { onDash?.invoke("browser") }
        // (v1048) بلاطة «📤 نقل» اتشالت
        dashBox.addView(tiles, LinearLayout.LayoutParams(-1, -2))
        // (v610) مربعات كبيرة: تصفح الملفات · ملفات التلفزيون · فيديوهات التلفزيون
        val squares = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
        fun square(emoji: String, t: String, key: String) {
            val col = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8))
                background = JbUi.card(ui, th, 16, false, ui.box(th.surface, th.border, 14)); isClickable = true; setOnClickListener { onDash?.invoke(key) }
            }
            col.addView(IconTextView(act).apply { text = emoji; textSize = 26f; gravity = Gravity.CENTER; includeFontPadding = false })
            col.addView(ui.text(t, 12f, th.text, true).apply { gravity = Gravity.CENTER; setSingleLine() })
            squares.addView(col, LinearLayout.LayoutParams(0, ui.dp(84), 1f).apply { setMargins(ui.dp(3), ui.dp(4), ui.dp(3), ui.dp(2)) })
        }
        // (v1048) مربع «📂 تصفح الملفات» اتشال
        square("📺", "ملفات التلفزيون", "tvfiles")
        square("🎬", "فيديوهات التلفزيون", "tvvideos")
        dashBox.addView(squares, LinearLayout.LayoutParams(-1, -2))
    }

    /** (v469) D6 تفعيل/إلغاء مرشّح مجموعة ذكية من درج المكتبة */
    private fun setSmart(f: String?) { smartFilter = f; if (::smartBtn.isInitialized) smartBtn.setTextColor(if (f != null) th.primary else th.text); curFolder = null; inRecents = false; sel.clear(); render(); listV.setSelection(0); if (f != null) toastMsg(smartName()) }

    private fun setState(busy: Boolean, msg: String, btn: String?) {
        titleTv.text = if (audio) "🎵 الموسيقى" else "📁 الفيديوهات"; subTv.text = ""; backV.visibility = View.GONE
        emptyTv.visibility = View.GONE; listV.visibility = View.GONE
        stateBox.visibility = if (busy) View.GONE else View.VISIBLE   // (v2001 — طلب علي) مفيش صفحة لودنج (سبينر + مستطيل): الهيكل الرمادي بس لحد ما القايمة تيجي
        stateBar.visibility = View.GONE
        stateTv.text = if (LoadUi.isLoad(msg)) LoadUi.strip(msg) else msg   // اللودينج فوق = بدل ⏳
        stateBtn.visibility = if (btn != null && btn.isNotEmpty()) View.VISIBLE else View.GONE
        if (btn != null) stateBtn.text = btn
    }

    // ===== (v299) وضع الشبكة: كل صف في الـ ListView فيه n خلية (فولدر / فيديو / مصطاد) =====
    private fun tgtChip() = IconTextView(act).apply {
        textSize = 10f; setTypeface(typeface, android.graphics.Typeface.BOLD); setSingleLine(); setPadding(ui.dp(7), ui.dp(2), ui.dp(7), ui.dp(2)); visibility = View.GONE
    }

    private fun tgtBind(ch: TextView) {
        if (audio) { ch.visibility = View.GONE; return }
        val tv = PlayTarget.enabled()
        val ok = tv && (try { RemoteClient.state == RemoteClient.St.CONNECTED } catch (_: Throwable) { false })
        ch.text = if (!tv) "📱 على الموبايل" else if (ok) "📺 على التلفزيون" else "📺 التلفزيون مش متصل"
        val col = if (tv) (if (ok) th.primary else 0xFFE0A030.toInt()) else th.muted
        ch.setTextColor(if (tv) col else th.text)
        val fill = (col and 0x00FFFFFF) or 0x22000000
        ch.background = if (MtGlass.on()) MtGlass.shapePx(fill, col, ui.dp(8).toFloat(), ui.dp(1)) else ui.box(fill, col, 8)
        ch.visibility = View.VISIBLE
    }

    private class GC(val root: LinearLayout, val iv: ImageView, val ph: TextView, val dur: TextView, val tick: TextView, val cb: View, val badge: TextView,
                     val title: TextView, val sub: TextView, val bar: View, val fill: View, val rest: View, val dots: TextView, val chip: TextView)

    private fun newGridCell(n: Int): GC {
        val ph = IconTextView(act).apply { textSize = 28f; gravity = Gravity.CENTER; alpha = 0.45f; text = if (audio) "🎵" else "🎞" }
        val iv = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val dur = IconTextView(act).apply { textSize = 10f; setTextColor(Color.WHITE); setPadding(ui.dp(5), ui.dp(1), ui.dp(5), ui.dp(1)); background = ui.box(0xCC000000.toInt(), Color.TRANSPARENT, 4); visibility = View.GONE }
        val tick = IconTextView(act).apply { text = "✓"; textSize = 12f; setTextColor(th.onPrimary); gravity = Gravity.CENTER; background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(th.primary) }; visibility = View.GONE }
        val cb = newCheck()
        val badge = newBadge()
        val tw = cellW(n) - ui.dp(8)
        val thumbH = if (audio) tw else tw * 9 / 16
        val thumb = FrameLayout(act).apply {
            background = ui.box(0xFF000000.toInt(), th.border, 10); clipToOutline = true
            addView(ph, FrameLayout.LayoutParams(-1, -1)); addView(iv, FrameLayout.LayoutParams(-1, -1))
            addView(dur, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
            addView(badge, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
            addView(tick, FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.TOP or Gravity.END).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), 0) })
            addView(cb, FrameLayout.LayoutParams(ui.dp(40), ui.dp(40), Gravity.TOP or Gravity.START))
        }
        val tabUi = DeviceUi.isTablet(act)   // (v462) كروت التابلت بخطوط أريح زي يوتيوب التابلت
        val title = ui.text("", if (tabUi) 14.5f else 13f, th.text, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        val sub = ui.text("", if (tabUi) 12f else 11f, th.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END }
        val chip = tgtChip()
        val dts = dots { }.apply { setPadding(ui.dp(6), ui.dp(2), ui.dp(2), ui.dp(2)) }
        val fill = View(act).apply { setBackgroundColor(th.progress) }
        val rest = View(act)
        val bar = LinearLayout(act).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR; background = ui.box(th.border, Color.TRANSPARENT, 2); clipToOutline = true
            addView(fill, LinearLayout.LayoutParams(0, -1, 0f)); addView(rest, LinearLayout.LayoutParams(0, -1, 1f)); visibility = View.GONE
        }
        val trow = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL; addView(title, LinearLayout.LayoutParams(0, -2, 1f)); addView(dts, LinearLayout.LayoutParams(-2, -2)) }
        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir
            setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(6)); background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 12))
            addView(thumb, LinearLayout.LayoutParams(-1, thumbH))
            addView(trow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
            addView(sub, LinearLayout.LayoutParams(-1, -2))
            addView(chip, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(3) })
            addView(bar, LinearLayout.LayoutParams(-1, ui.dp(3)).apply { topMargin = ui.dp(4) })
        }
        Glass.pressable(root)
        return GC(root, iv, ph, dur, tick, cb, badge, title, sub, bar, fill, rest, dts, chip)
    }

    private fun newGridRow(n: Int): View {
        val row = LinearLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(0, ui.dp(4), 0, ui.dp(4)) }
        val cells = ArrayList<GC>()
        for (k in 0 until n) {
            val c = newGridCell(n)
            row.addView(c.root, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
            cells.add(c)
        }
        row.tag = cells
        return row
    }

    @Suppress("UNCHECKED_CAST")
    private fun bindGridRow(v: View, i: Int, n: Int) {
        val cells = v.tag as ArrayList<GC>
        for (k in 0 until n) bindCell(cells[k], rows.getOrNull(i * n + k))
    }

    private fun gridBar(c: GC, frac: Double) {
        c.bar.visibility = if (frac > 0.01) View.VISIBLE else View.GONE
        (c.fill.layoutParams as LinearLayout.LayoutParams).weight = frac.toFloat(); (c.rest.layoutParams as LinearLayout.LayoutParams).weight = (1.0 - frac).toFloat(); c.bar.requestLayout()
    }

    private fun bindCell(c: GC, item: Any?) {
        if (item == null) { c.root.visibility = View.INVISIBLE; c.root.setOnClickListener(null); c.root.setOnLongClickListener(null); return }
        c.root.visibility = View.VISIBLE
        c.iv.setImageDrawable(null); c.tick.visibility = View.GONE; c.badge.visibility = View.GONE; c.bar.visibility = View.GONE; c.chip.visibility = View.GONE
        c.cb.visibility = View.VISIBLE; c.dots.visibility = View.VISIBLE; c.dur.visibility = View.GONE
        c.ph.text = if (audio) "🎵" else "🎞"; c.title.setTextColor(th.text)
        when (item) {
            is FolderItem -> bindGridFolder(c, item)
            is WebVid -> bindGridWeb(c, item)
            is VideoItem -> bindGridVideo(c, item)
        }
    }

    private fun bindGridFolder(c: GC, f: FolderItem) {
        if (f === webFolder || f === bgFolder) {
            val web = f === webFolder
            c.ph.text = if (web) "🌐" else "🌙"
            c.cb.visibility = View.GONE; c.dots.visibility = View.GONE
            if (web) {
                val n = webList.size
                c.title.text = "الفيديوهات المصطادة"; c.sub.text = if (n > 0) "$n فيديو" else "لسه مفيش"
                c.root.background = if (MtGlass.on()) MtGlass.shapePx((WEBC and 0x00FFFFFF) or 0x22000000, WEBC, MtGlass.radPx(ui.dp(12).toFloat(), ui.ctx.resources.displayMetrics.density), ui.dp(1)) else GradientDrawable().apply { cornerRadius = ui.dp(12).toFloat(); setColor((WEBC and 0x00FFFFFF) or 0x22000000); setStroke(ui.dp(2), WEBC) }
                c.root.setOnClickListener { if (sel.isEmpty()) { rootPos = listV.firstVisiblePosition; curFolder = WEB_KEY; render(); listV.setSelection(0) } }
            } else {
                val run = BgJobs.jobs.firstOrNull { it.state == "running" }
                c.title.text = "🌙 الترجمة في الخلفية"
                c.sub.text = "${BgJobs.jobs.count { it.active }} في الطابور" + (if (run != null) " · ${run.pct}%" else "")
                c.root.background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 12))
                c.root.setOnClickListener { onTrLib() }
            }
            c.root.setOnLongClickListener(null)
            return
        }
        if (RecKind.isFolder(f)) {
            c.ph.text = f.icon; c.cb.visibility = View.GONE; c.dots.visibility = View.GONE
            c.title.text = f.name; c.sub.text = "${f.videos.size} تسجيل"
            c.root.background = JbUi.card(ui, th, 16, true, ui.box(th.card, th.primary, 12))
            c.root.setOnClickListener { if (sel.isEmpty()) { rootPos = listV.firstVisiblePosition; curFolder = f.key; render(); listV.setSelection(0) } }
            c.root.setOnLongClickListener(null)
            return
        }
        val on = f.key in sel
        bindCheck(c.cb, on) { toggleSel(f.key) }
        c.root.background = if (on) ui.box(th.card, th.primary, 12, 2) else JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 12))
        c.ph.text = f.icon.ifEmpty { "📁" }
        c.title.text = f.name
        c.sub.text = tagged(f.videos, (if (f.kids.isNotEmpty()) "${f.kids.size} أجزاء · " else "") + "${f.videos.size} $noun · ${VideoLib.fmtSize(f.totalSize)}")
        c.dur.text = f.icon.ifEmpty { "📁" } + " " + f.videos.size; c.dur.visibility = View.VISIBLE
        val nn = f.videos.count { keyOf(it) in newKeys }
        c.badge.text = if (nn > 1) "NEW $nn" else "NEW"; c.badge.visibility = if (nn > 0) View.VISIBLE else View.GONE
        val first = f.videos.firstOrNull()
        if (first != null && (!audio || (artRows() && RecKind.of(first) == RecKind.SONG))) {
            c.iv.tag = first.uri
            val bm = backend.peekThumb(first)
            if (bm != null) c.iv.setImageBitmap(bm) else backend.thumb(act, first, audio) { b -> if (b != null && c.iv.tag == first.uri) c.iv.setImageBitmap(b) }
        }
        c.dots.setOnClickListener { x -> folderMenu(x, f, false) }
        c.root.setOnClickListener { if (sel.isNotEmpty()) toggleSel(f.key) else { rootPos = listV.firstVisiblePosition; curFolder = f.key; render(); listV.setSelection(0) } }
        c.root.setOnLongClickListener { cc -> cc.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); if (sel.isNotEmpty()) toggleSel(f.key) else folderMenu(c.dots, f, true); true }
    }

    private fun bindGridVideo(c: GC, vi: VideoItem) {
        c.title.text = vi.title
        tgtBind(c.chip)
        val on = vi.videoId in sel
        bindCheck(c.cb, on) { toggleSel(vi.videoId) }
        c.root.background = if (on) ui.box(th.card, th.primary, 12, 2) else JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 12))
        c.badge.visibility = if (keyOf(vi) in newKeys) View.VISIBLE else View.GONE
        c.dur.text = VideoLib.fmtDur(vi.durMs); c.dur.visibility = if (vi.durMs > 0) View.VISIBLE else View.GONE
        val nowPlaying = audio && MusicEngine.current?.uri == vi.uri
        c.title.setTextColor(if (nowPlaying) th.primary else th.text)
        val r = recMap[vi.videoId]
        val parts = ArrayList<String>()
        if (nowPlaying) parts.add(if (MusicEngine.isPlaying) "🔊 شغّالة" else "⏸ واقفة")
        if (r != null && r.subs > 0) parts.add("✓ مترجم ${r.percent}%")
        val bj = bgJob(vi)
        if (bj != null && bj.active) parts.add("🌙 ${bj.pct}%")
        parts.add(if (inHidden || inRecents) vi.folderName else if (audio) vi.artist else VideoLib.fmtSize(vi.size))
        c.sub.text = tagged(listOf(vi), parts.filter { it.isNotEmpty() }.joinToString(" · "))
        val d = if (r != null && r.durSec > 0) r.durSec else vi.durMs / 1000.0
        gridBar(c, if (r != null && d > 0) (r.posSec / d).coerceIn(0.0, 1.0) else 0.0)
        c.tick.visibility = if (r != null && r.percent >= 97) View.VISIBLE else View.GONE
        c.iv.tag = vi.uri
        if (audio) RecKind.of(vi).let { if (it != RecKind.SONG) c.ph.text = RecKind.icon(it) }
        if (!audio || (artRows() && RecKind.of(vi) == RecKind.SONG)) {
            val bm = backend.peekThumb(vi)
            if (bm != null) c.iv.setImageBitmap(bm) else backend.thumb(act, vi, audio) { b -> if (b != null && c.iv.tag == vi.uri) c.iv.setImageBitmap(b) }
        }
        c.dots.setOnClickListener { x -> videoMenu(x, vi, false) }
        c.root.setOnLongClickListener { cc -> cc.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); if (sel.isNotEmpty()) toggleSel(vi.videoId) else videoMenu(c.dots, vi, true); true }
        c.root.setOnClickListener { if (sel.isNotEmpty()) toggleSel(vi.videoId) else { TvDl.tvItemChoice(act, vi.title.ifBlank { vi.name }, vi.uri) { markPlayed(vi); playGo(vi) } } }   // (v1486)
        if (isProtV(vi)) {   // (v2121) محمي: مطموس + رقم سري قبل أي فتح أو قايمة
            c.title.text = ProtBlur.LABEL; c.sub.text = ""
            if (ProtBlur.canBlur) ProtBlur.obscure(c.iv) else { c.iv.tag = "prot"; c.iv.setImageDrawable(null); backend.peekThumb(vi)?.let { b -> ProtBlur.mosaic(b)?.let { m -> c.iv.setImageBitmap(m) } } }
            c.dots.setOnClickListener { x -> ProtBlur.gate(act) { videoMenu(x, vi, false) } }
            c.root.setOnLongClickListener { _ -> if (sel.isNotEmpty()) toggleSel(vi.videoId) else ProtBlur.gate(act) { videoMenu(c.dots, vi, true) }; true }
            c.root.setOnClickListener { if (sel.isNotEmpty()) toggleSel(vi.videoId) else ProtBlur.gate(act) { markPlayed(vi); playGo(vi) } }
        } else ProtBlur.clear(c.iv)
    }

    private fun bindGridWeb(c: GC, w: WebVid) {
        val onSel = w.id in sel
        bindCheck(c.cb, onSel) { toggleSel(w.id) }
        c.title.text = if (w.named) w.title else "🔎 " + w.title
        val r = recMap[w.id]
        val d = r?.durSec ?: 0.0
        c.dur.text = VideoLib.fmtDur((d * 1000).toLong()); c.dur.visibility = if (d > 0) View.VISIBLE else View.GONE
        c.sub.text = w.url.substringAfter("://").substringBefore('/').removePrefix("www.")
        gridBar(c, if (r != null && d > 0) (r.posSec / d).coerceIn(0.0, 1.0) else 0.0)
        c.tick.visibility = if (r != null && r.percent >= 97) View.VISIBLE else View.GONE
        c.root.background = if (MtGlass.on()) MtGlass.shapePx(th.card, if (onSel) th.primary else WEBC, MtGlass.radPx(ui.dp(12).toFloat(), ui.ctx.resources.displayMetrics.density), ui.dp(if (onSel) 2 else 1)) else GradientDrawable().apply { cornerRadius = ui.dp(12).toFloat(); setColor(th.card); setStroke(ui.dp(2), if (onSel) th.primary else WEBC) }
        c.iv.tag = w.id; c.iv.setImageBitmap(webThumb(w))
        c.dots.setOnClickListener { x -> webMenu(x, w) }
        c.root.setOnLongClickListener { cc -> cc.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); if (sel.isNotEmpty()) toggleSel(w.id) else webMenu(c.dots, w, true); true }
        c.root.setOnClickListener { if (sel.isNotEmpty()) toggleSel(w.id) else onPlayWeb(w) }
    }

    // ===== صف الفولدر =====
    private fun newFolderRow(): View {
        val cb = newCheck()
        val icon = IconTextView(act).apply { text = "📁"; textSize = 23f; gravity = Gravity.CENTER; background = JbUi.card(ui, th, 14, false, ui.box(th.surface, th.border, JT.R_SM)) }
        // (v432) صورة أول فيديو/أغنية جوه الفولدر (زي وضع الشبكة) بدل أيقونة 📁 بس — عشان تشوف إيه جواه
        val thumbIv = ImageView(act).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, ui.dp(12).toFloat()) } }
        }
        val iconBox = FrameLayout(act).apply { addView(icon, FrameLayout.LayoutParams(-1, -1)); addView(thumbIv, FrameLayout.LayoutParams(-1, -1)) }
        val name = ui.text("", 15f, th.text, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END }
        val info = ui.text("", 12f, th.primary)
        val path = ui.text("", 10f, th.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE }
        val fBadge = newBadge()
        val nameRow = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL; addView(name, LinearLayout.LayoutParams(-2, -2, 1f)); addView(fBadge, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(8) }) }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; addView(nameRow); addView(info); addView(path) }
        val chev = IconTextView(act).apply { text = "‹"; textSize = 26f; setTextColor(th.muted); gravity = Gravity.CENTER; setPadding(ui.dp(8), 0, ui.dp(4), 0) }
        val fDots = dots { }
        val card = LinearLayout(act).apply {
            layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(JT.S1), ui.dp(11), ui.dp(6), ui.dp(11)); background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, JT.R_MD))
            addView(cb, LinearLayout.LayoutParams(ui.dp(38), ui.dp(48)))
            addView(iconBox, LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)))
            addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(JT.S3) })
            addView(fDots)
            addView(chev)
        }
        Glass.pressable(card)
        val wrap = FrameLayout(act).apply { setPadding(0, ui.dp(3), 0, ui.dp(3)); addView(card, FrameLayout.LayoutParams(-1, -2)); tag = arrayOf(name, info, path, card, fBadge, fDots, cb, icon, thumbIv) }
        return wrap
    }

    @Suppress("UNCHECKED_CAST")
    private fun bindFolder(v: View, f: FolderItem) {
        val t = v.tag as Array<View>
        (t[8] as ImageView).apply { visibility = View.GONE; tag = null }   // (v432)
        if (f === webFolder) {
            val n = webList.size
            (t[7] as TextView).text = "🌐"
            (t[0] as TextView).text = "الفيديوهات المصطادة من الإنترنت"
            (t[1] as TextView).text = if (n > 0) "$n فيديو · اللينك والاسم والتقدم محفوظين" else "لسه مفيش — أي فيديو تفتحه من لينك بيتسجل هنا لوحده"
            (t[2] as TextView).text = "اضغط على أي فيديو يكمّل من آخر مكان وقفت عنده"
            (t[4] as TextView).visibility = View.GONE
            t[5].visibility = View.GONE; t[6].visibility = View.GONE
            t[3].background = if (MtGlass.on()) MtGlass.shapePx((WEBC and 0x00FFFFFF) or 0x22000000, WEBC, MtGlass.radPx(ui.dp(14).toFloat(), ui.ctx.resources.displayMetrics.density), ui.dp(1)) else GradientDrawable().apply { cornerRadius = ui.dp(14).toFloat(); setColor((WEBC and 0x00FFFFFF) or 0x22000000); setStroke(ui.dp(2), WEBC) }
            t[3].setOnClickListener { if (sel.isEmpty()) { rootPos = listV.firstVisiblePosition; curFolder = WEB_KEY; render(); listV.setSelection(0) } }
            t[3].setOnLongClickListener(null)
            return
        }
        (t[7] as TextView).text = if (f === bgFolder) "🌙" else f.icon.ifEmpty { "📁" }
        if (f === bgFolder) {
            val act = BgJobs.jobs.count { it.active }; val run = BgJobs.jobs.firstOrNull { it.state == "running" }
            (t[0] as TextView).text = "🌙 مجلد الترجمة في الخلفية"
            (t[1] as TextView).text = "$act في الطابور" + (if (run != null) " · بيترجم: ${run.title} ${run.pct}%" else "")
            (t[2] as TextView).text = "اللي فوق بيترجم الأول · رتّبهم بـ ⬆ ⬇"
            (t[4] as TextView).visibility = View.GONE
            t[5].visibility = View.GONE; t[6].visibility = View.GONE
            t[3].background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 14))
            t[3].setOnClickListener { onTrLib() }
            t[3].setOnLongClickListener(null)
            return
        }
        if (RecKind.isFolder(f)) {
            (t[0] as TextView).text = f.name; (t[1] as TextView).text = "${f.videos.size} تسجيل"
            (t[2] as TextView).text = ""; (t[4] as TextView).visibility = View.GONE
            t[5].visibility = View.GONE; t[6].visibility = View.GONE
            t[3].background = JbUi.card(ui, th, 16, true, ui.box(th.card, th.primary, 14))
            t[3].setOnClickListener { if (sel.isEmpty()) { rootPos = listV.firstVisiblePosition; curFolder = f.key; render(); listV.setSelection(0) } }
            t[3].setOnLongClickListener(null)
            return
        }
        t[5].visibility = View.VISIBLE
        t[6].visibility = if (sel.isNotEmpty()) View.VISIBLE else View.GONE   // (v432) المربع بيظهر بس لما التحديد يتفعّل (ضغطة مطوّلة ← تحديد) — الصف أنضف
        val on = f.key in sel
        bindCheck(t[6], on) { toggleSel(f.key) }
        t[3].background = if (on) ui.box(th.card, th.primary, 14, 2) else JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 14))
        (t[0] as TextView).text = f.name
        val unit = if (f.virtual && !audio) "حلقة" else noun
        (t[1] as TextView).text = tagged(f.videos, (if (f.kids.isNotEmpty()) "${f.kids.size} مواسم · " else "") + "${f.count} $unit · ${VideoLib.fmtSize(f.totalSize)}")
        run {   // (v432) صورة أول عنصر
            val first = f.videos.firstOrNull(); val iv = t[8] as ImageView
            if (first != null && (!audio || (artRows() && RecKind.of(first) == RecKind.SONG))) {
                iv.tag = first.uri
                val bm = backend.peekThumb(first)
                if (bm != null) { iv.setImageBitmap(bm); iv.visibility = View.VISIBLE }
                else backend.thumb(act, first, audio) { b -> if (b != null && iv.tag == first.uri) { iv.setImageBitmap(b); iv.visibility = View.VISIBLE } }
            }
        }
        (t[2] as TextView).text = f.path
        val nn = f.videos.count { keyOf(it) in newKeys }
        (t[4] as TextView).apply { text = if (nn > 1) "NEW $nn" else "NEW"; visibility = if (nn > 0) View.VISIBLE else View.GONE }
        t[3].setOnClickListener { if (sel.isNotEmpty()) toggleSel(f.key) else { rootPos = listV.firstVisiblePosition; curFolder = f.key; render(); listV.setSelection(0) } }
        t[5].setOnClickListener { v -> folderMenu(v, f, false) }
        t[3].setOnLongClickListener { c -> c.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); if (sel.isNotEmpty()) toggleSel(f.key) else folderMenu(t[5], f, true); true }
    }
    /** قايمة الفولدر (⋮ أو ضغطة مطولة): نفس أفعال قايمة الفيديو بس على الفولدر كله */
    private fun folderMenu(anchor: View, f: FolderItem, withSel: Boolean) {
        if (!withSel && sel.isNotEmpty()) { selMenu(anchor); return }
        val items = ArrayList<Pair<String, () -> Unit>>()
        if (withSel) { items += "☑ تحديد" to { toggleSel(f.key) }; items += "☑ تحديد الكل" to { selectAll() } }
        if (audio) { items += "▶ تشغيل الفولدر (${f.videos.size})" to { onPlayFolder(f) }; items += (if (artRows()) "🖼 صور الأغاني: شغّالة (قفل)" else "🖼 صور الأغاني: مقفولة (تشغيل)") to { toggleArtRows() } }
        else {
            items += "▶ شغّل الفولدر (${f.videos.size})" to { onPlayFolder(f) }   // (v1842) تشغيل الفولدر كامل بالترتيب
            val left = unwatchedIn(f.videos)
            if (left.isNotEmpty() && left.size < f.videos.size)
                items += "⏭ كمّل من أول فيديو ماتشافش (${left.size})" to { onPlayFolder(FolderItem("__cont__", "كمّل " + f.name, f.path, left)) }   // (v1842)
            items += "🌙 ترجمة كل فيديوهات الفولدر في الخلفية (${f.videos.size})" to { onBgFolder(f) }
        }
        items += "🙈 إخفاء الفولدر" to { gate { hideFolder(f) } }   // (v1314) قفل بالنمط/البصمة
        if (!f.virtual) items += "✏ إعادة تسمية الفولدر" to { onRenameFolder(f) }
        items += "ℹ تفاصيل الفولدر" to { folderDetails(f) }
        items += "🗑 مسح الفولدر بكل اللي فيه" to { onDeleteFolder(f) }
        popup(anchor, items)
    }
    private fun hideFolder(f: FolderItem) {
        var moved = 0; var logical = 0   // (v1314) نقل فعلي لكل ملفات الفولدر لمجلد الإخفاء الخارجي
        f.videos.forEach { v -> if (HideBox.hide(act, File(v.folderKey, v.name)) != null) moved++ else { hidden.add(v.videoId); logical++ } }
        saveHidden(); render()
        val extra = if (logical > 0) " · $logical اتخفّوا من القايمة بس" else ""
        toastMsg("🙈 اتخفى الفولدر ($moved $noun اتنقلوا لمجلد الإخفاء$extra) — اسحب لتحت وكمّل السحب لحد 🔒 وسيب عشان تفتح المخفي")
    }
    private fun folderDetails(f: FolderItem) {
        val tr = f.videos.count { recMap[it.videoId]?.let { r -> r.subs > 0 } == true }
        GAlert(act).setTitle("ℹ " + f.name)
            .setMessage("المسار: ${f.path}\nعدد الفيديوهات: ${f.videos.size}\nالحجم: ${VideoLib.fmtSize(f.totalSize)}\nالمترجم منهم (كله أو جزء): $tr")
            .setPositiveButton("تمام", null).show()
    }
    private val FolderItem.count: Int get() = videos.size
    private val bgFolder = FolderItem("__bg__", "مجلد الترجمة في الخلفية", "", emptyList())

    // ===== صف الفيديو =====
    private class VH(val iv: ImageView, val dur: TextView, val title: TextView, val meta: TextView, val state: TextView, val card: View, val badge: TextView, val fill: View, val rest: View, val tick: TextView, val dots: TextView, val cb: View, val chip: TextView, val play: View)

    private fun newVideoRow(): View {
        val ph = IconTextView(act).apply { text = if (audio) "🎵" else "🎞"; textSize = 24f; gravity = Gravity.CENTER; alpha = 0.45f }
        val iv = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val dur = IconTextView(act).apply {
            textSize = 10f; setTextColor(Color.WHITE); setPadding(ui.dp(5), ui.dp(1), ui.dp(5), ui.dp(1)); background = ui.box(0xCC000000.toInt(), Color.TRANSPARENT, 4)
        }
        val tick = IconTextView(act).apply { text = "✓"; textSize = 12f; setTextColor(th.onPrimary); gravity = Gravity.CENTER; background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(th.primary) }; visibility = View.GONE }
        val thumb = FrameLayout(act).apply {
            background = ui.box(0xFF000000.toInt(), th.border, 10); clipToOutline = true
            addView(ph, FrameLayout.LayoutParams(-1, -1)); addView(iv, FrameLayout.LayoutParams(-1, -1))
            addView(dur, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
            addView(tick, FrameLayout.LayoutParams(ui.dp(20), ui.dp(20), Gravity.TOP or Gravity.START).apply { setMargins(ui.dp(4), ui.dp(4), 0, 0) })
        }
        val title = ui.text("", 14.5f, th.text, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }
        val meta = ui.text("", 11.5f, th.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END }
        val state = ui.text("", 11f, th.primary).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END }
        val vBadge = newBadge()
        val vChip = tgtChip()
        val titleRow = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL; addView(title, LinearLayout.LayoutParams(0, -2, 1f)); addView(vBadge, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(6) }) }
        val fill = View(act).apply { setBackgroundColor(th.progress) }
        val rest = View(act)
        val bar = LinearLayout(act).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; background = ui.box(th.border, Color.TRANSPARENT, 2); clipToOutline = true
            addView(fill, LinearLayout.LayoutParams(0, -1, 0f)); addView(rest, LinearLayout.LayoutParams(0, -1, 1f)); visibility = View.GONE }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; addView(titleRow); addView(meta, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(3) }); addView(state, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(2) }); addView(vChip, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(3) })
            addView(bar, LinearLayout.LayoutParams(-1, ui.dp(3)).apply { topMargin = ui.dp(5) }) }
        val vDots = dots { }
        // (v1869) زرار تشغيل/إيقاف الأغنية جوه الصف (الموسيقى بس) — مربوط بمحرك الموسيقى نفسه مش بشكل
        val vPlay = GlyphBtn(act, "play", 20).apply {
            visibility = View.GONE; contentDescription = "تشغيل/إيقاف الأغنية"
            background = ui.box(0x1FFFFFFF, 0x33FFFFFF, 20)
        }
        val vcb = newCheck()
        val card = LinearLayout(act).apply {
            layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(JT.S1), ui.dp(10), ui.dp(6), ui.dp(10)); background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, JT.R_MD))
            addView(vcb, LinearLayout.LayoutParams(ui.dp(38), ui.dp(48)))
            addView(thumb, LinearLayout.LayoutParams(ui.dp(if (audio) 72 else 132), ui.dp(if (audio) 72 else 74)))
            addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(10) })
            addView(vPlay, LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)).apply { marginEnd = ui.dp(JT.S1) })   // (v1874) مساحة لمس 44dp لزرار تشغيل الأغنية
            addView(vDots)
        }
        Glass.pressable(card)
        return FrameLayout(act).apply { setPadding(0, ui.dp(3), 0, ui.dp(3)); addView(card, FrameLayout.LayoutParams(-1, -2)); tag = VH(iv, dur, title, meta, state, card, vBadge, fill, rest, tick, vDots, vcb, vChip, vPlay) }
    }

    /** قايمة الفيديو: بتظهر من ⋮ ومن الضغطة المطولة على الفيديو */
    /** (v1834) معاينة سريعة: ١٢ ثانية من نص الفيديو، صامتة، في نافذة صغيرة — من غير ما تفتح المشغّل الكامل */
    private fun quickPeek(vi: VideoItem) {
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        val w = try { act.resources.displayMetrics.widthPixels } catch (_: Throwable) { 720 }
        val vw = if (w > 0) Math.min(w - ui.dp(32), ui.dp(520)) else ui.dp(360)
        val vh = vw * 9 / 16
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 16))
            setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8))
        }
        val stage = FrameLayout(act)
        val vv = VideoView(act)
        // (v1853 — C5) «معاينة صامتة» كانت بتطلع بصوت: مفيش حاجة كانت بتصفّر الصوت. دلوقتي بتفضل صامتة فعلاً
        try { vv.setOnPreparedListener { mp -> try { mp.setVolume(0f, 0f) } catch (_: Throwable) {} } } catch (_: Throwable) {}
        stage.addView(vv, FrameLayout.LayoutParams(vw, vh))
        val tag = TextView(act).apply {
            text = "👁 معاينة صامتة"; textSize = 12f; setTextColor(android.graphics.Color.WHITE)
            setPadding(ui.dp(8), ui.dp(3), ui.dp(8), ui.dp(3))
            background = GradientDrawable().apply { setColor(0x99000000.toInt()); cornerRadius = ui.dp(10).toFloat() }
        }
        stage.addView(tag, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
        card.addView(stage, LinearLayout.LayoutParams(vw, vh))
        val title = TextView(act).apply {
            text = vi.title.ifBlank { vi.name }; textSize = 13f; setTextColor(th.text); maxLines = 2
            ellipsize = TextUtils.TruncateAt.END; setPadding(ui.dp(6), ui.dp(8), ui.dp(6), ui.dp(4))
        }
        card.addView(title, LinearLayout.LayoutParams(-1, -2))
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val open = TextView(act).apply {
            text = "▶ تشغيل كامل"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(th.onPrimary)
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
            background = GradientDrawable().apply { setColor(th.primary); cornerRadius = ui.dp(12).toFloat() }
        }
        val close = TextView(act).apply {
            text = "✖ إغلاق"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(th.text)
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
            background = GradientDrawable().apply { setColor(th.surface); cornerRadius = ui.dp(12).toFloat() }
        }
        row.addView(open, LinearLayout.LayoutParams(0, -2, 1f)); row.addView(close, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(8) })
        card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(2) })

        val dlg = android.app.Dialog(act)
        JoyFx.hook(dlg.window)
        Glass.unify(dlg)   // (v2002)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dlg.setContentView(card)
        dlg.setCanceledOnTouchOutside(true)
        var dead = false
        fun stopAll() { if (dead) return; dead = true; h.removeCallbacksAndMessages(null); try { vv.stopPlayback() } catch (_: Throwable) {} }
        vv.setOnPreparedListener { mp ->
            try { mp.setVolume(0f, 0f); mp.isLooping = true } catch (_: Throwable) {}
            try { if (vi.durMs > 4000L) vv.seekTo((vi.durMs / 4).toInt()) } catch (_: Throwable) {}
            try { vv.start() } catch (_: Throwable) {}
        }
        vv.setOnErrorListener { _, _, _ ->
            tag.text = "⚠ مش قادر أعرض الملف ده — جرّب «▶ تشغيل كامل»"
            LogStore.add("👁 معاينة سريعة فشلت: " + vi.name)   // (v1834) مفيش فشل صامت
            true
        }
        open.setOnClickListener { dlg.dismiss(); markPlayed(vi); playGo(vi) }
        close.setOnClickListener { dlg.dismiss() }
        vv.setOnClickListener { dlg.dismiss(); markPlayed(vi); playGo(vi) }
        dlg.setOnDismissListener { stopAll() }
        try { vv.setVideoURI(android.net.Uri.parse(vi.uri)) } catch (e: Throwable) {
            LogStore.err("LibraryUi:quickPeek", e); stopAll()
            toastMsg("⚠ مش قادر أفتح الملف للمعاينة")
            return
        }
        h.postDelayed({ if (!dead && dlg.isShowing) dlg.dismiss() }, 12000L)
        dlg.show()
        try { Glass.enter(dlg) } catch (_: Throwable) {}   // (v1896) المعاينة السريعة بتظهر بحركة الشيتس بدل ما تظهر فجأة
        LogStore.add("👁 معاينة سريعة: " + vi.name)
    }

    private fun videoMenu(anchor: View, vi: VideoItem, withSel: Boolean) {
        if (!withSel && sel.isNotEmpty()) { selMenu(anchor); return }   // (v2211) وقت التحديد ⋮ بتشتغل على كل المحدد
        val bj = bgJob(vi); val running = bj != null && bj.active
        val items = ArrayList<Pair<String, () -> Unit>>()
        if (withSel) { items += "☑ تحديد" to { toggleSel(vi.videoId) }; items += "☑ تحديد الكل" to { selectAll() } }
        if (!audio) items += (if (running) "⏹ إيقاف الترجمة في الخلفية" else if (bj?.state == "stopped") "▶ استئناف الترجمة في الخلفية (من مكان ما وقفت)" else "🌙 نقل لمجلد الترجمة في الخلفية") to { if (running) onBgStop(vi) else onBg(vi) }
        items += "▶ تشغيل" to { markPlayed(vi); playGo(vi) }
        if (!audio) items += "👁 معاينة سريعة (١٢ ثانية صامتة)" to { quickPeek(vi) }   // (v1834)
        if (TvDl.ready() && vi.uri.startsWith(LibraryCore.SCHEME, true)) items += "⬇ تحميل على الموبايل" to { TvDl.pullFromTv(act, vi.title.ifBlank { vi.name }, vi.uri) }   // (v1486)
        if (TvDl.ready() && !vi.uri.startsWith(LibraryCore.SCHEME, true)) {   // (v1484) متصل بالتلفزيون: تشغيل عليه · أو إرساله ليفضل هناك
            items += "📺 تشغيل على التلفزيون" to { if (!PlayTarget.force(act, MediaSpec(uri = vi.uri, title = vi.title))) Notice.show(act, "📺 ما اتبعتش للتلفزيون", 3000L) }
            items += "⬇📺 إرسال للتلفزيون (يفضل هناك)" to { TvDl.local(act, vi.uri, vi.name) }
        }
        if (audio) {   // (v2211) الأغاني بتروح لطابور مشغّل الموسيقى نفسه
            items += "⏭ شغّلها بعد الحالية" to { queueSong(vi, true) }
            items += "➕ آخر قايمة التشغيل" to { queueSong(vi, false) }
        } else items += "➕ إضافة للليستة" to { PlayQueueUi.add(act, vi.uri, vi.title) }   // (v694)
        items += "📋 نسخ اسم الفيديو" to {   // (v1822) نسخ الاسم بدل ما تكتبه بالإيد
            try { (act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("name", vi.title)); toastMsg("📋 اتنسخ الاسم") } catch (_: Exception) {}
        }
        items += "📋 نسخ مسار الملف" to {   // (v1826) المسار الكامل — مفيد لو هتشغّله في برنامج تاني أو تبعته
            try { (act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("path", vi.uri)); toastMsg("📋 اتنسخ المسار") } catch (_: Exception) {}
        }
        items += (if (vi.videoId in favs) "⭐ شيل من المفضلة" else "⭐ ضيف للمفضلة") to { if (vi.videoId in favs) favs.remove(vi.videoId) else favs.add(vi.videoId); saveFavs(); render() }
        items += "🌟 قيّم: ★★★★★" to { rates[vi.videoId] = 5; saveRates(); render() }
        items += "🌟 قيّم: ★★★★" to { rates[vi.videoId] = 4; saveRates(); render() }
        items += "🌟 قيّم: ★★★" to { rates[vi.videoId] = 3; saveRates(); render() }
        if ((rates[vi.videoId] ?: 0) > 0) items += "🚫 شيل التقييم" to { rates.remove(vi.videoId); saveRates(); render() }
        if (inHidden) items += "👁 إظهار الفيديو (يرجع للقايمة)" to { gate { unhideVideo(vi) } }   // (v1314) قفل بالنمط/البصمة
        else {
            items += "🙈 إخفاء الفيديو" to { gate { hideVideo(vi) } }   // (v1314) قفل بالنمط/البصمة
            items += "✏ إعادة تسمية" to { onRename(vi) }
            items += "📁 نقل" to { onMove(vi) }
        }
        items += "ℹ تفاصيل" to { onDetails(vi) }
        items += "📤 مشاركة" to { onShare(vi) }
        items += "🗑 حذف" to { onDelete(vi) }
        popup(anchor, items)
    }

    private fun bindVideo(v: View, vi: VideoItem) {
        val h = v.tag as VH
        h.title.text = (if (vi.videoId in favs) "⭐ " else "") + vi.title + ((rates[vi.videoId] ?: 0).let { if (it > 0) " · " + "★".repeat(it) else "" })   // (v469) D6 علامة المفضلة والتقييم على العنوان
        h.cb.visibility = View.VISIBLE
        tgtBind(h.chip)
        val on = vi.videoId in sel
        bindCheck(h.cb, on) { toggleSel(vi.videoId) }
        // (v1869) الأغنية النشطة = نفس حالة المحرك المركزي (مش حالة محلية في الصف)
        val curTrack = MusicEngine.current
        val nowPlaying = audio && curTrack != null && (curTrack.uri == vi.uri || curTrack.id == vi.id)
        h.card.background = when { on -> JbUi.card(ui, th, 16, true, ui.box(th.card, th.primary, 12, 2)); nowPlaying -> JbUi.card(ui, th, 16, true, ui.box(th.surface, th.primary, 12, 2)); else -> if (Design.isNeo() && !TvFocus.onCtx(act)) null else JbUi.card(ui, th, 16, false, ui.box(th.card, th.border, 12)) }
        if (audio) {
            h.play.visibility = View.VISIBLE
            (h.play as? GlyphBtn)?.set(if (nowPlaying && MusicEngine.isPlaying) "pause" else "play", if (nowPlaying) th.primary else th.text)
            h.play.setOnClickListener {
                val c = MusicEngine.current
                if (c != null && (c.uri == vi.uri || c.id == vi.id)) MusicEngine.toggle()
                else { markPlayed(vi); playGo(vi) }
            }
        } else h.play.visibility = View.GONE
        h.badge.visibility = if (keyOf(vi) in newKeys) View.VISIBLE else View.GONE
        h.dur.text = VideoLib.fmtDur(vi.durMs); h.dur.visibility = if (vi.durMs > 0) View.VISIBLE else View.GONE
        h.meta.text = listOf(srcTag(listOf(vi)), if (inHidden || inRecents) vi.folderName else "", vi.artist, VideoLib.fmtSize(vi.size), vi.ext.uppercase(), VideoLib.fmtDate(vi.dateMs)).filter { it.isNotEmpty() }.joinToString(" · ")
        h.title.setTextColor(if (nowPlaying) th.primary else th.text)
        val r = recMap[vi.videoId]
        val parts = ArrayList<String>()
        if (r != null && r.posSec > 5) parts.add("▶ وقف عند " + PlayerLogic.clock((r.posSec * 1000).toLong()))
        if (r != null && r.subs > 0) parts.add("✓ مترجم ${r.percent}%")
        val d = if (r != null && r.durSec > 0) r.durSec else vi.durMs / 1000.0
        val frac = if (r != null && d > 0) (r.posSec / d).coerceIn(0.0, 1.0) else 0.0
        val bar = h.fill.parent as View
        bar.visibility = if (frac > 0.01) View.VISIBLE else View.GONE
        (h.fill.layoutParams as LinearLayout.LayoutParams).weight = frac.toFloat(); (h.rest.layoutParams as LinearLayout.LayoutParams).weight = (1.0 - frac).toFloat(); bar.requestLayout()
        h.tick.visibility = if (r != null && r.percent >= 97) View.VISIBLE else View.GONE
        if (nowPlaying) parts.add(if (MusicEngine.isPlaying) "🔊 شغّالة دلوقتي" else "⏸ واقفة مؤقتًا")
        val bj = bgJob(vi)
        if (bj != null && bj.active) {
            parts.add(if (bj.state == "queued") "⏳ في طابور الترجمة بالخلفية" else "🌙 بيترجم في الخلفية ${bj.pct}%" + (BgJobs.fmtRemain(bj.remainSec).let { if (it.isEmpty()) "" else " · باقي $it" }))
        } else if (bj != null && bj.state == "failed") parts.add("⚠ ترجمة الخلفية وقفت: " + bj.err)
        h.state.text = parts.joinToString(" · "); h.state.visibility = if (parts.isEmpty()) View.GONE else View.VISIBLE
        h.dots.setOnClickListener { v -> videoMenu(v, vi, false) }
        h.card.setOnLongClickListener { c -> c.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); if (sel.isNotEmpty()) toggleSel(vi.videoId) else videoMenu(h.dots, vi, true); true }
        h.iv.tag = vi.uri; h.iv.setImageDrawable(null)
        if (!audio || (artRows() && RecKind.of(vi) == RecKind.SONG)) {
            val c = backend.peekThumb(vi)
            if (c != null) h.iv.setImageBitmap(c)
            else backend.thumb(act, vi, audio) { b -> if (b != null && h.iv.tag == vi.uri) h.iv.setImageBitmap(b) }
        }
        h.card.setOnClickListener { if (sel.isNotEmpty()) toggleSel(vi.videoId) else { TvDl.tvItemChoice(act, vi.title.ifBlank { vi.name }, vi.uri) { markPlayed(vi); playGo(vi) } } }   // (v1486)
        if (isProtV(vi)) {   // (v2121) محمي: مطموس + رقم سري قبل أي فتح أو قايمة
            h.title.text = ProtBlur.LABEL; h.meta.text = ""
            if (ProtBlur.canBlur) ProtBlur.obscure(h.iv) else { h.iv.tag = "prot"; h.iv.setImageDrawable(null); backend.peekThumb(vi)?.let { b -> ProtBlur.mosaic(b)?.let { m -> h.iv.setImageBitmap(m) } } }
            h.dots.setOnClickListener { x -> ProtBlur.gate(act) { videoMenu(x, vi, false) } }
            h.card.setOnLongClickListener { _ -> if (sel.isNotEmpty()) toggleSel(vi.videoId) else ProtBlur.gate(act) { videoMenu(h.dots, vi, true) }; true }
            h.card.setOnClickListener { if (sel.isNotEmpty()) toggleSel(vi.videoId) else ProtBlur.gate(act) { markPlayed(vi); playGo(vi) } }
        } else ProtBlur.clear(h.iv)
    }

    // ===== صف فيديو مصطاد (بإطار لافندر) =====
    private fun webThumb(w: WebVid): android.graphics.Bitmap? {
        val f = WebVideos.thumbFile(act, w.id); if (!f.exists()) return null
        val k = f.path + f.lastModified()
        webThumbs.get(k)?.let { return it }
        // (v458) فكّ مصغّر (inSampleSize) بدل الصورة كاملة على الـ main thread أثناء السكرول
        val b = (try {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(f.path, o)
            var ss = 1; while ((o.outWidth / ss) > 480 || (o.outHeight / ss) > 480) ss *= 2
            o.inJustDecodeBounds = false; o.inSampleSize = ss
            android.graphics.BitmapFactory.decodeFile(f.path, o)
        } catch (_: Throwable) { null }) ?: return null
        webThumbs.put(k, b); return b
    }
    private fun bindWeb(v: View, w: WebVid) {
        val h = v.tag as VH
        h.cb.visibility = View.VISIBLE
        val onSel = w.id in sel
        bindCheck(h.cb, onSel) { toggleSel(w.id) }
        h.title.text = if (w.named) w.title else "🔎 " + w.title
        h.badge.visibility = View.GONE; h.chip.visibility = View.GONE
        val r = recMap[w.id]
        val d = r?.durSec ?: 0.0
        h.dur.text = VideoLib.fmtDur((d * 1000).toLong()); h.dur.visibility = if (d > 0) View.VISIBLE else View.GONE
        val host = w.url.substringAfter("://").substringBefore('/').removePrefix("www.")
        h.meta.text = listOf(host, w.kind, VideoLib.fmtDate(w.ts)).filter { it.isNotEmpty() }.joinToString(" · ")
        val parts = ArrayList<String>()
        if (r != null && r.posSec > 5) parts.add("▶ وقف عند " + PlayerLogic.clock((r.posSec * 1000).toLong()))
        if (r != null && r.subs > 0) parts.add("✓ مترجم ${r.percent}%")
        h.state.text = parts.joinToString(" · "); h.state.visibility = if (parts.isEmpty()) View.GONE else View.VISIBLE
        val frac = if (r != null && d > 0) (r.posSec / d).coerceIn(0.0, 1.0) else 0.0
        val bar = h.fill.parent as View
        bar.visibility = if (frac > 0.01) View.VISIBLE else View.GONE
        (h.fill.layoutParams as LinearLayout.LayoutParams).weight = frac.toFloat(); (h.rest.layoutParams as LinearLayout.LayoutParams).weight = (1.0 - frac).toFloat(); bar.requestLayout()
        h.tick.visibility = if (r != null && r.percent >= 97) View.VISIBLE else View.GONE
        h.card.background = if (MtGlass.on()) MtGlass.shapePx(th.card, if (onSel) th.primary else WEBC, MtGlass.radPx(ui.dp(12).toFloat(), ui.ctx.resources.displayMetrics.density), ui.dp(if (onSel) 2 else 1)) else GradientDrawable().apply { cornerRadius = ui.dp(12).toFloat(); setColor(th.card); setStroke(ui.dp(2), if (onSel) th.primary else WEBC) }
        h.iv.tag = w.id; h.iv.setImageBitmap(webThumb(w))
        h.dots.setOnClickListener { x -> webMenu(x, w) }
        h.card.setOnLongClickListener { c -> c.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); if (sel.isNotEmpty()) toggleSel(w.id) else webMenu(h.dots, w, true); true }
        h.card.setOnClickListener { if (sel.isNotEmpty()) toggleSel(w.id) else onPlayWeb(w) }
    }
    private fun webMenu(anchor: View, w: WebVid, withSel: Boolean = false) {
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "☑ تحديد" to { toggleSel(w.id) }
        items += "☑ تحديد الكل" to { selectAll() }
        items += "▶ تشغيل (من آخر مكان وقفت عنده)" to { onPlayWeb(w) }
        items += "✏ إعادة تسمية" to { webRename(w) }
        items += "📋 نسخ الرابط" to {
            try { (act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("url", w.url)); toastMsg("📋 اتنسخ الرابط") } catch (_: Exception) {}
        }
        items += "📋 نسخ اسم الفيديو" to {   // (v1822)
            try { (act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("name", w.title)); toastMsg("📋 اتنسخ الاسم") } catch (_: Exception) {}
        }
        items += "🔧 تحديث اللينك من الصفحة" to { repairWeb(w) }
        items += "🔗 حفظ لينك الصفحة" to { webPageLink(w) }
        items += "🗑 مسح من السجل" to {
            GAlert(act).setTitle("🗑 مسح من المصطادة").setMessage("هيتمسح «${w.title}» من السجل (الترجمة المحفوظة مش هتتمسح). تمام؟")
                .setPositiveButton("امسح") { _, _ -> WebVideos.remove(act, w.id); render() }.setNegativeButton("إلغاء", null).show()
            Unit
        }
        items += "🗑 مسح كل الفيديوهات المصطادة (${(if (webSrc == 4) webHidList else webList).size})" to { webClearAll() }
        popup(anchor, items)
    }
    /** (v157) مسح كل المصطادة (من السجل بس — الترجمة المحفوظة مش بتتمسح) بعد تأكيد */
    private fun webClearAll() {
        val all = (if (webSrc == 4) webHidList else webList).map { it.id }.toSet()
        if (all.isEmpty()) return
        GAlert(act).setTitle("🗑 مسح كل المصطادة").setMessage("هيتمسح ${all.size} فيديو من سجل المصطادة (الترجمة المحفوظة مش هتتمسح). تمام؟")
            .setPositiveButton("امسح الكل") { _, _ -> WebVideos.removeMany(act, all); sel.clear(); render() }.setNegativeButton("إلغاء", null).show()
    }
    private fun webClearSelected(ws: List<WebVid>) {
        val ids = ws.map { it.id }.toSet()
        GAlert(act).setTitle("🗑 مسح المحدد").setMessage("هيتمسح ${ids.size} فيديو من سجل المصطادة (الترجمة المحفوظة مش هتتمسح). تمام؟")
            .setPositiveButton("امسح") { _, _ -> WebVideos.removeMany(act, ids); sel.clear(); render() }.setNegativeButton("إلغاء", null).show()
    }
    /** يحفظ لينك صفحة الفيديو (من الكليبورد أو بالكتابة) — ده اللي بيتفتح في الخلفية لما لينك التحميل يفشل */
    /** (v203) بيفتح صفحة الفيديو في المتصفح: تدوس تشغيل وهو يلقط اللينك الجديد ويرجّعك للمشغّل بنفس ترجمة الفيديو وتقدمه */
    private fun repairWeb(w: WebVid) {
        val page = w.page.ifEmpty { if (WebIdent.specific(w.ref)) w.ref else "" }
        if (page.isEmpty()) { webPageLink(w); return }   // مفيش صفحة محفوظة: احفظها الأول
        act.openJoyboyBrowser(page)
    }
    private fun webPageLink(w: WebVid) {
        val clip = try { (act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: "" } catch (_: Exception) { "" }
        val start = if (clip.startsWith("http", true)) clip else w.page.ifEmpty { w.ref }
        val et = EditText(act).apply { setText(start); setSelection(text.length); layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12)); maxLines = 4 }
        GAlert(act).setTitle("🔗 لينك صفحة الفيديو").setMessage("الصق لينك الصفحة اللي بيتشغّل فيها الفيديو في الموقع. لو الفيديو ماشتغلش بعد كده هقدر أحدّث لينك التحميل منها.").setView(et)
            .setPositiveButton("حفظ") { _, _ ->
                val u = et.text.toString().trim()
                if (u.startsWith("http", true)) { WebVideos.update(act, w.id) { it.copy(page = u) }; render(); toastMsg("✓ اتحفظ لينك الصفحة") }
                else toastMsg("اللينك لازم يبدأ بـ http")
            }.setNegativeButton("إلغاء", null).show()
    }
    private fun webRename(w: WebVid) {
        val et = EditText(act).apply { setText(w.title); setSelection(text.length); layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12)) }
        GAlert(act).setTitle("✏ اسم الفيديو").setView(et)
            .setPositiveButton("حفظ") { _, _ ->
                val t = et.text.toString().trim()
                if (t.isNotEmpty()) { WebVideos.update(act, w.id) { it.copy(title = t, named = true) }; render() }
            }.setNegativeButton("إلغاء", null).show()
    }
    private fun queueSong(vi: VideoItem, next: Boolean) {
        val t = MusicScan.trackFor(vi) ?: run { toastMsg("الأغنية دي مش موجودة في الفحص — دوس 🔄"); return }
        if (MusicEngine.enqueue(t, next)) toastMsg(if (next) "⏭ هتشتغل بعد الحالية" else "➕ اتضافت لآخر القايمة") else playGo(vi)
    }
    private fun copyNames(l: List<VideoItem>) {
        try {
            (act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("names", l.joinToString("\n") { it.title }))
            toastMsg("📋 اتنسخ " + l.size + " اسم")
        } catch (e: Exception) { LogStore.err("LibraryUi:copyNames", e) }
    }

    // ===== التحديد المتعدد =====
    private fun newCheck(): FrameLayout {
        val tv = IconTextView(act).apply { textSize = 14f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD) }
        return FrameLayout(act).apply { addView(tv, FrameLayout.LayoutParams(ui.dp(24), ui.dp(24), Gravity.CENTER)); tag = tv }
    }
    private fun bindCheck(w: View, on: Boolean, f: () -> Unit) {
        val tv = w.tag as TextView
        tv.text = if (on) "✓" else ""
        tv.background = GradientDrawable().apply { cornerRadius = ui.dp(7).toFloat(); setStroke(ui.dp(2), if (on) th.primary else th.muted); setColor(if (on) th.primary else Color.TRANSPARENT) }
        w.setOnClickListener { f() }
    }
    private fun selectableKeys(): List<String> =
        rows.filterIsInstance<FolderItem>().filter { it !== bgFolder && it !== webFolder && !RecKind.isFolder(it) }.map { it.key } + rows.filterIsInstance<VideoItem>().map { it.videoId } + rows.filterIsInstance<WebVid>().map { it.id }
    private fun inWebNow() = rows.isNotEmpty() && rows.all { it is WebVid }
    private fun selWebs(): List<WebVid> = rows.filterIsInstance<WebVid>().filter { it.id in sel }
    private fun selFolders(): List<FolderItem> = rows.filterIsInstance<FolderItem>().filter { it.key in sel && it !== bgFolder && it !== webFolder && !RecKind.isFolder(it) }
    private fun selVideos(): List<VideoItem> = rows.filterIsInstance<VideoItem>().filter { it.videoId in sel }
    private fun toggleSel(key: String) { if (!sel.remove(key)) sel.add(key); render() }
    private fun selectAll() { sel.clear(); sel.addAll(selectableKeys()); render() }
    private fun clearSel() { sel.clear(); render() }
    private fun toggleAll() { val all = selectableKeys(); if (all.isNotEmpty() && sel.size >= all.size) clearSel() else selectAll() }
    private fun applySelHeader() {
        val on = sel.isNotEmpty()
        normalBtns.forEach { it.visibility = if (on) View.GONE else View.VISIBLE }
        selMenuBtn.visibility = if (on) View.VISIBLE else View.GONE
        selCloseBtn.visibility = if (on) View.VISIBLE else View.GONE
        selAllBtn.visibility = if (on && selectableKeys().isNotEmpty()) View.VISIBLE else View.GONE
        if (on) {
            val fs = selFolders(); val vs = selVideos()
            titleTv.text = "☑ " + sel.size + (if (fs.isNotEmpty()) " فولدر محدد" else " $noun محدد")
            subTv.text = ""   // (v1473) سطر التلميح النصي كان بيزحم الهيدر ويكرر الأزرار اللي فوقه بالظبط
        }
        applySelBar()
    }
    private fun selBtn(icon: String, label: String, color: Int, f: () -> Unit): View = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; isClickable = true; isFocusable = true
        setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(4))
        addView(IconTextView(act).apply { text = icon; textSize = 20f; gravity = Gravity.CENTER; setTextColor(color) }, LinearLayout.LayoutParams(-1, -2))
        addView(IconTextView(act).apply { text = label; textSize = 11f; gravity = Gravity.CENTER; maxLines = 1; setTextColor(color) }, LinearLayout.LayoutParams(-1, -2))
        setOnClickListener { f() }
    }
    /** (v658) بيتبني من جديد مع كل تغيير في التحديد: الأزرار بتتغيّر حسب المحدد (فيديو واحد = تسمية · فولدر = من غير نقل/تسمية) */
    private fun applySelBar() {
        val fs = selFolders(); val vs = selVideos()
        val vids = (fs.flatMap { it.videos } + vs).distinctBy { it.videoId }   // (v2211) فولدرات وملفات مع بعض
        val show = sel.isNotEmpty() && selWebs().isEmpty() && !backend.remote && !inHidden && vids.isNotEmpty()
        selBar.removeAllViews()
        selBar.visibility = if (show) View.VISIBLE else View.GONE
        if (!show) return
        val synth = FolderItem("__sel__", if (fs.isNotEmpty()) "المحدد (${fs.size} فولدر)" else "المحدد (${vs.size} $noun)", "", vids)
        fun add(icon: String, label: String, color: Int, f: () -> Unit) { selBar.addView(selBtn(icon, label, color, f), LinearLayout.LayoutParams(0, -2, 1f)) }
        if (!audio) add("📺", "تلفزيون", th.primary) { val l = vids; clearSel(); onTvPlay(l) }
        add("▶", "تشغيل", th.primary) { val l = vids; clearSel(); onPlayFolder(FolderItem("__sel__", "المحدد (" + l.size + ")", "", l)) }   // (v1842) كان للموسيقى بس
        if (fs.isEmpty() && vs.size == 1) add("✏", "تسمية", th.text) { val v = vs[0]; clearSel(); onRename(v) }
        if (fs.isEmpty()) add("📁", "نقل", th.text) { val l = vs; clearSel(); onMoveMany(l) }
        add("📤", "مشاركة", th.text) { val l = vids; clearSel(); onShareMany(l) }   // (v2211)
        add("📋", "نسخ", th.text) { val l = vids; clearSel(); copyNames(l) }
        add("🗑", "حذف", th.danger) { clearSel(); onDeleteFolder(synth) }
    }
    private fun hideMany(vs: List<VideoItem>) {
        var moved = 0   // (v1314) نقل فعلي
        vs.forEach { v -> if (HideBox.hide(act, File(v.folderKey, v.name)) != null) moved++ else hidden.add(v.videoId) }
        saveHidden(); sel.clear(); render()
        toastMsg("🙈 اتخفى ${vs.size} $noun ($moved اتنقلوا لمجلد الإخفاء) — اسحب لتحت وكمّل السحب لحد 🔒 وسيب عشان تفتح المخفي")
    }
    private fun unhideMany(vs: List<VideoItem>) {
        vs.forEach { v ->
            val f = File(v.folderKey, v.name)   // (v1314) المنقول فعليًا يرجع مكانه الأصلي
            if (HideBox.isHiddenPath(f.path) && f.exists()) HideBox.unhide(act, f) else hidden.remove(v.videoId)
        }
        saveHidden(); sel.clear(); render(); toastMsg("👁 رجع ${vs.size} $noun للقايمة")
    }
    private fun selDetails(vids: List<VideoItem>, folders: Int) {
        val tr = vids.count { recMap[it.videoId]?.let { r -> r.subs > 0 } == true }
        val dur = vids.sumOf { it.durMs }
        GAlert(act).setTitle("ℹ تفاصيل المحدد")
            .setMessage((if (folders > 0) "الفولدرات: $folders\n" else "") + "عدد الفيديوهات: ${vids.size}\nالحجم: ${VideoLib.fmtSize(vids.sumOf { it.size })}\nالمدة الكلية: ${VideoLib.fmtDur(dur)}\nالمترجم منهم (كله أو جزء): $tr")
            .setPositiveButton("تمام", null).show()
    }
    /** ⋮ العلوي وقت التحديد: نفس قايمة الفولدر/الفيديو بس على كل المحدد */
    private fun selMenu(anchor: View) {
        val ws = selWebs()
        if (ws.isNotEmpty()) {
            popup(anchor, listOf("📤 مشاركة الروابط (${ws.size})" to {
                try { act.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, ws.joinToString("\n\n") { it.title + "\n" + it.url }), "مشاركة")) } catch (_: Exception) { toastMsg("ماقدرتش أشارك") }
            }, "🗑 مسح المحدد من السجل (${ws.size})" to { webClearSelected(ws) }, "☑ تحديد الكل" to { selectAll() }, "🗑 مسح كل الفيديوهات المصطادة" to { webClearAll() }))
            return
        }
        val fs = selFolders(); val vs = selVideos()
        val vids = (fs.flatMap { it.videos } + vs).distinctBy { it.videoId }   // (v2211) فولدرات وملفات مع بعض
        if (vids.isEmpty()) return
        val synth = FolderItem("__sel__", if (fs.isNotEmpty()) "المحدد (${fs.size} فولدر)" else "المحدد (${vs.size} فيديو)", "", vids)
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "▶ تشغيل المحدد (${vids.size})" to { clearSel(); onPlayFolder(synth) }   // (v1842) بقى للفيديوهات كمان
        items += "🌙 ترجمة المحدد في الخلفية (${vids.size})" to { clearSel(); onBgFolder(synth) }   // (v1843) اتشال else معلّق — v1842 شالت الـ if اللي قبله والبيلد بقى أحمر
        if (inHidden) items += "👁 إظهار المحدد (يرجع للقايمة)" to { gate { unhideMany(vids) } }   // (v1314)
        else items += "🙈 إخفاء المحدد" to { gate { hideMany(vids) } }   // (v1314)
        if (fs.size == 1 && vs.isEmpty() && !fs[0].virtual) items += "✏ إعادة تسمية الفولدر" to { clearSel(); onRenameFolder(fs[0]) }
        if (fs.isEmpty() && vs.size == 1 && !inHidden) {
            items += "✏ إعادة تسمية" to { clearSel(); onRename(vs[0]) }
            items += "📁 نقل" to { clearSel(); onMove(vs[0]) }
        }
        items += "ℹ تفاصيل" to { if (fs.isEmpty() && vs.size == 1) { clearSel(); onDetails(vs[0]) } else selDetails(vids, fs.size) }
        items += "📤 مشاركة" to { clearSel(); onShareMany(vids) }
        items += "📋 نسخ الأسماء" to { clearSel(); copyNames(vids) }
        items += "🗑 مسح المحدد" to { clearSel(); onDeleteFolder(synth) }
        popup(anchor, items)
    }
}
