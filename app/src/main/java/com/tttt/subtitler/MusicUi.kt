package com.tttt.subtitler

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.graphics.Typeface
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView

/** (v189) ملف صوت من الجهاز */
class Track(val id: Long, val uri: String, val title: String, val artist: String, val durMs: Long, val folderKey: String, val folderName: String)

/** فحص ملفات الصوت (MP3 / M4A / FLAC / OGG / WAV…) عن طريق MediaStore.
 *  (v194) كل أغنية بتتحوّل كمان لـ VideoItem عشان صفحة الموسيقى تستخدم نفس كلاس صفحة الفيديوهات (LibraryUi بوضع الصوت). */
object MusicScan {
    @Volatile var cache: List<Track>? = null
    @Volatile var items: List<VideoItem>? = null
    private val byId = java.util.concurrent.ConcurrentHashMap<Long, Track>()
    fun trackFor(v: VideoItem): Track? = byId[v.id]
    fun permission(): String = if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_AUDIO" else "android.permission.READ_EXTERNAL_STORAGE"
    fun hasPermission(ctx: Context): Boolean = ctx.checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED
    fun invalidate() { cache = null; items = null }
    private val recIds: MutableSet<Long> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<Long, Boolean>())
    /** (v2282) تسجيل أو مكالمة: من غير أي بحث على النت (غلاف/كلمات/تعرّف) */
    fun isRec(t: Track): Boolean = t.id in recIds

    @Suppress("DEPRECATION")
    fun scan(ctx: Context): List<Track> {
        val out = ArrayList<Track>(); val vis = ArrayList<VideoItem>()
        val base: Uri = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL) else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val proj = ArrayList<String>().apply {
            add(MediaStore.Audio.Media._ID); add(MediaStore.Audio.Media.DISPLAY_NAME); add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST); add(MediaStore.Audio.Media.DURATION); add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME); add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED); add(MediaStore.Audio.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= 29) add(MediaStore.MediaColumns.RELATIVE_PATH)
        }
        // من غير النغمات والتنبيهات
        val sel = "${MediaStore.Audio.Media.IS_RINGTONE}=0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION}=0 AND ${MediaStore.Audio.Media.IS_ALARM}=0"
        try {
            ctx.contentResolver.query(base, proj.toTypedArray(), sel, null, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArt = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iData = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val iBuck = c.getColumnIndexOrThrow(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                val iSize = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val iAdd = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val iMod = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val iRel = if (Build.VERSION.SDK_INT >= 29) c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
                while (c.moveToNext()) {
                    val dur = c.getLong(iDur)
                    if (dur in 1..4999) continue   // أصوات قصيرة جدًا (إشعارات / كليكات)
                    val name = c.getString(iName) ?: continue
                    val title = (c.getString(iTitle) ?: "").ifBlank { name.substringBeforeLast('.') }
                    var artist = c.getString(iArt) ?: ""
                    if (artist == "<unknown>") artist = ""
                    val (key, fname, fpath) = VideoLib.folderInfo(c.getString(iData), if (iRel >= 0) c.getString(iRel) else null, c.getString(iBuck))
                    val id = c.getLong(iId)
                    val ov = SongId.override(id)
                    val ttl = ov?.first?.ifBlank { null } ?: title
                    val art = ov?.second?.ifBlank { null } ?: artist
                    val uri = ContentUris.withAppendedId(base, id).toString()
                    out.add(Track(id, uri, ttl, art, dur, key, fname))
                    vis.add(VideoItem(id, uri, name, key, fname, fpath, c.getLong(iSize), dur, c.getLong(iAdd), c.getLong(iMod), 0, 0, ttl, art))
                }
            }
        } catch (_: Exception) {}
        byId.clear(); out.forEach { byId[it.id] = it }
        recIds.clear(); vis.forEach { if (RecKind.of(it) != RecKind.SONG) recIds.add(it.id) }
        cache = out; items = vis
        return out
    }
}

/** (v195) صفحة «🎵 الموسيقى» = نفس صفحة الفيديوهات بالظبط (LibraryUi بوضع الصوت) + شريط مشغّل زجاجي صغير تحت القايمة.
 *  دوسة على أغنية (أو على الشريط) بتفتح المشغّل الكامل: الدايرة الزجاجية (OrbView) بقوس تقدّم الأغنية، والكلمات الحيّة فوقها، وأزرار التحكم تحت.
 *  الصوت/التضخيم والتعرّف والبوستر والريفريش والكلمات الكاملة كلها في قايمة ⋮ فوق. */
class MusicUi(private val act: Activity, private val ui: Ui, private val th: Theme) {
    val root = FrameLayout(act).apply { layoutDirection = com.tttt.subtitler.I18n.pageDir; setBackgroundColor(th.bg) }
    private val body = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
    var onGrant: () -> Unit = {}
    private val h = Handler(Looper.getMainLooper())

    /** نفس كلاس صفحة الفيديوهات بوضع الصوت — Main بيوصّل له الإعدادات والعمليات والبوابة */
    val lib: LibraryUi = LibraryUi(act, ui, th, { emptyMap() }, true) { v -> playFrom(v) }

    private val BLUE = th.primary   // (v912) accent = MeeTube
    private val C_DIM = 0xFFB9AD9F.toInt()   // (v1210) رمادي دافي
    private val OFF = 0x99FFFFFF.toInt()
    private val BLACK = 0xFF000000.toInt()

    // ===== أغلفة الأغاني (الحالية + اللي على الجنبين) =====
    private val artCache = android.util.LruCache<String, Bitmap>(14)
    private val metaNow = java.util.concurrent.ConcurrentHashMap<Long, TrackMeta.Meta>()   // (v1855) فنان/ألبوم/غلاف من نفس مصدر الكلمات
    private val artLoading = HashSet<String>()
    private val artNone = HashSet<String>()
    private val artFrom = HashMap<String, String>()   // (v2377) آخر غلاف موبايل اتحمّل لكل أغنية
    private var curUri: String? = null
    private var tintBmp: Bitmap? = null
    private var tintDone = false

    private val onEngine: () -> Unit = { paint(); refreshNow(); lib.refreshRows(); paintMini() }

    // ===== (v202) الإشعارات الكبيرة اتشالت: الأخطاء بس بتتسجّل ▲ حمرا فوق «إظهار الكلمات» (من الأحدث للأقدم) =====
    private val errLog = ArrayList<Pair<Long, String>>()
    /** (v223) رسالة صغيرة تأكيد للأوامر (كانت فاضية من v202 فكان الزرار بيشتغل من غير أي رد) */
    private fun quiet(m: String, ms: Long = 0L) { if (m.isNotBlank()) try { Notice.show(act, m, if (ms > 0L) ms else 2200L) } catch (_: Throwable) {} }
    private fun errNote(m: String) {
        errLog.add(0, Pair(System.currentTimeMillis(), m)); while (errLog.size > 60) errLog.removeAt(errLog.size - 1)
        LogStore.add("🎵 " + m)
        h.post { paintErr() }
    }
    private val errBtn = ui.text("▲", 15f, 0xFFFF3B30.toInt(), true).apply {
        gravity = Gravity.CENTER; visibility = View.GONE; setPadding(ui.dp(12), ui.dp(2), ui.dp(12), ui.dp(2))
        background = ui.box(0x33FF3B30, 0x99FF3B30.toInt(), 20); setOnClickListener { errDialog() }
    }
    private fun paintErr() { errBtn.visibility = if (errLog.isEmpty()) View.GONE else View.VISIBLE; errBtn.text = "▲ " + errLog.size }
    private fun errDialog() {
        val fmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        for ((tm, m) in errLog) {
            col.addView(ui.text(fmt.format(java.util.Date(tm)), 11f, th.muted), LinearLayout.LayoutParams(-1, -2))
            col.addView(ui.text(m, 13.5f, th.text).apply { setPadding(0, 0, 0, ui.dp(10)) }, LinearLayout.LayoutParams(-1, -2))
        }
        if (errLog.isEmpty()) col.addView(ui.text("مفيش أخطاء", 14f, th.muted))
        val sc = ScrollView(act).apply { addView(col) }
        GAlert(act).setTitle("▲ الأخطاء (من الأحدث للأقدم)").setView(sc)
            .setPositiveButton("تمام", null)
            .setNegativeButton("مسح") { _, _ -> errLog.clear(); paintErr() }.show()
    }

    // ===== الشريط الصغير (كبسولة زجاجية تحت القايمة، وتقدّم الأغنية كتعبئة فيها) =====
    private val nowTitle = ui.text("", 15f, Color.WHITE, true).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END; textAlignment = View.TEXT_ALIGNMENT_TEXT_START }
    private val nowSub = ui.text("", 11.5f, C_DIM).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END; textAlignment = View.TEXT_ALIGNMENT_TEXT_START }
    private val miniArt = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP; background = ui.box(0xFF1A1A1A.toInt(), Color.TRANSPARENT, JT.R_SM); clipToOutline = true }
    private val miniFill = View(act).apply { setBackgroundColor(0x40C9AE82) }   // (v1869) شامبين شفاف بدل التركواز
    private val miniPlay = GlyphBtn(act, "play", 22)
    private val miniNext = GlyphBtn(act, "next", 20)
    private val miniBar = FrameLayout(act).apply {
        layoutDirection = View.LAYOUT_DIRECTION_LTR; visibility = View.GONE
        background = ui.box(0xFF0A0A0A.toInt(), 0x30F5F0E7, 30); clipToOutline = true
    }
    private var miniFillW = -1

    // ===== المشغّل الكامل =====
    // (v357) سحب لفوق من أي مكان في المشغّل الكامل = لوحة «التالي» (بنتجاهل السحب جوه الكلمات عشان سكرول الكلمات يفضل شغّال)
    private var fullCtl: LinearLayout? = null   // (v1327) صف أزرار التحكم في المشغّل الكامل (بيترفع فوق الشريط العايم)
    private val full = object : FrameLayout(act) {
        private var x0 = 0f; private var y0 = 0f; private var armed = false
        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    x0 = e.rawX; y0 = e.rawY
                    armed = !(lyrOn && lyrPanel.visibility == View.VISIBLE && touchIn(lyrPanel, e))
                }
                MotionEvent.ACTION_MOVE -> if (armed) {
                    val dy = e.rawY - y0; val dx = e.rawX - x0
                    if (-dy > ui.dp(80) && -dy > Math.abs(dx) * 2f) { armed = false; post { openNext() }; return true }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> armed = false
            }
            return false
        }
        private fun touchIn(v: View, e: MotionEvent): Boolean {
            val loc = IntArray(2); v.getLocationOnScreen(loc)
            return e.rawX >= loc[0] && e.rawX <= loc[0] + v.width && e.rawY >= loc[1] && e.rawY <= loc[1] + v.height
        }
    }.apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; isClickable = true }
    // (v1869 — هوية علي) مفيش أورورا بنفسجي: تدرّج فحمي دافي على أسود AMOLED في كل الأوضاع
    private val bg = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF1E1A16.toInt(), 0xFF121010.toInt(), 0xFF070707.toInt(), BLACK))
    private var bgColor = 0xFF1E1A16.toInt()   // (v1869) نفس أول لون في التدرّج
    private var bgAnim: ValueAnimator? = null
    private val artBg: android.widget.ImageView by lazy { android.widget.ImageView(act).apply { scaleType = android.widget.ImageView.ScaleType.CENTER_CROP; alpha = 0.5f
        if (android.os.Build.VERSION.SDK_INT < 0) try { setRenderEffect(android.graphics.RenderEffect.createBlurEffect(60f, 60f, android.graphics.Shader.TileMode.CLAMP)) } catch (_: Throwable) {} } }
    private val orb = OrbView(act).apply { accent = if (Design.hasAccent()) Design.mint(0xFF) else JT.CHAMP }   // (v1869) شامبين — مفيش بنفسجي/نعناعي
    private val fTitle = ui.text("مفيش حاجة شغّالة", 16f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
    private val fArtist = ui.text("", 12f, C_DIM).apply { gravity = Gravity.CENTER; setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
    private val idState = ui.text("", 10.5f, C_DIM).apply { gravity = Gravity.CENTER; setSingleLine(); visibility = View.GONE }
    private val bShuffle = GlyphBtn(act, "shuffle", 24)
    private val bPrev = GlyphBtn(act, "prev", 28)
    private val bPlay = GlyphBtn(act, "play", 40)
    private val bNext = GlyphBtn(act, "next", 28)
    private val bRepeat = GlyphBtn(act, "repeat", 24)
    private var fullOn = false
    // (v339) صوت يوتيوب: المشغّل الكامل بيفتح على طول ولودينج مكان الألبوم لحد ما رابط الصوت يوصل · وزرار ⬇ تحميل الصوت
    var onYtDownload: ((NpItem) -> Unit)? = null
    var onYtPlay: ((NpItem) -> Unit)? = null     // (v340) اختيار فيديو من لوحة «التالي» = يشتغل كصوت
    var onFullClosed: (() -> Unit)? = null       // المشغّل الكامل اتقفل (رجوع/⌄/سحب) — Main بيرجّعك للصفحة اللي جيت منها
    var onFullToggle: ((Boolean) -> Unit)? = null   // (v1309) المشغّل الكامل اتفتح/اتقفل — Main بيخفي كبسولة «فيديوهات/موسيقى» عشان متغطّيش شريط التقدّم
    var onLoadCancel: (() -> Unit)? = null       // قفلت المشغّل وإحنا لسه بنجيب الصوت
    private var ytLoading = false
    private lateinit var fullCol: LinearLayout
    private lateinit var ytLoadV: FrameLayout
    private lateinit var ytDlBtn: TextView
    private val ytSpin = WinSpinnerDrawable()
    private val ytLoadTitle = ui.text("", 18f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 2; setPadding(ui.dp(24), ui.dp(18), ui.dp(24), 0) }
    private val ytLoadSub = ui.text("", 13.5f, 0xB3FFFFFF.toInt()).apply { gravity = Gravity.CENTER; maxLines = 1; setPadding(ui.dp(24), ui.dp(4), ui.dp(24), 0) }
    val isFullOpen: Boolean get() = fullOn
    private val middle = FrameLayout(act)
    private val eq = EqView(act).apply {
        accent = BLUE
        onFrame = { bass, pulse -> try { danceFrame(bass, pulse) } catch (_: Throwable) {} }
        center = { orbCenter() }
    }
    /** (v320) مركز دايرة الألبوم ونص قطرها (بعد التصغير/الانزلاق وقت الكلمات) بإحداثيات middle — الإيكولايزر بقى خلفية ورا الدايرة والكلمات */
    private fun orbCenter(): FloatArray? {
        if (orb.width <= 0 || orb.height <= 0) return null
        val pts = floatArrayOf(orb.width / 2f, orb.ringCy); orb.matrix.mapPoints(pts)
        return floatArrayOf(orb.left + orb.translationX + pts[0], orb.top + orb.translationY + pts[1], orb.ringR * orb.scaleX)
    }
    // (v306) الكلمات بترقص على إيقاع الأغنية: السطر الشغّال بيكبّر ويهتز مع ضربة الباص (من Visualizer، ولو مفيش إذن حركة هادية)
    private fun danceOn() = Cfg.str("lyr_dance", "1") != "0"
    private fun lyrSyncMode() = Cfg.str("lyr_mode", "sync") != "static"   // (v1404) نمط عرض الكلمات من الإعدادات (موكاب المرحلة C): «ثابت» = الكلمات المتزامنة بتتعرض من غير تحديد السطر ولا تمرير تلقائي ولا سيك بالدوس
    private var danceViews: List<View?> = emptyList()
    private fun danceReset() { for (v in danceViews) v?.apply { scaleX = 1f; scaleY = 1f; rotation = 0f; translationY = 0f; (this as? TextView)?.setShadowLayer(0f, 0f, 0f, 0) }; danceViews = emptyList() }
    private fun danceFrame(bass: Float, pulse: Float) {
        if (!fullOn || !danceOn()) { if (danceViews.isNotEmpty()) danceReset(); return }
        val tg = ArrayList<View?>()
        if (lyrOn) { tg.add(lyrViews.getOrNull(lyrIdx)); tg.add(trViews.getOrNull(lyrIdx)) } else if (lyrCurTv.visibility == View.VISIBLE) tg.add(lyrCurTv)
        for (v in danceViews) if (v != null && v !in tg) v.apply { scaleX = 1f; scaleY = 1f; rotation = 0f; translationY = 0f; (this as? TextView)?.setShadowLayer(0f, 0f, 0f, 0) }
        danceViews = tg
        val t = System.nanoTime() / 1e9
        val sc = 1f + 0.05f * pulse + 0.025f * bass
        val sway = (Math.sin(t * 3.1) * 1.1 * bass).toFloat()
        for ((k, v) in tg.withIndex()) {
            if (v == null) continue
            val s = if (k == 1) 1f + (sc - 1f) * 0.6f else sc   // سطر الترجمة بيتحرك أخف
            v.pivotX = v.width / 2f; v.pivotY = v.height / 2f
            v.scaleX = s; v.scaleY = s; v.rotation = sway; v.translationY = -ui.dp(3) * pulse
            (v as? TextView)?.setShadowLayer(4f + 18f * bass + 10f * pulse, 0f, 0f, (BLUE and 0x00FFFFFF) or 0xAA000000.toInt())
        }
    }
    var onNavTint: (Int?) -> Unit = {}          // (v198) لون الشريط السفلي (البوابات) وهو المشغّل مفتوح؛ null = الشكل العادي
    private fun navCol(c: Int) = blend(c, BLACK, 0.80f)
    fun applyNavTint() { onNavTint(if (fullOn) navCol(bgColor) else null) }
    // شريط التقدم الطولي (v198): الوقت الحالي · السلايدر · مدة الأغنية
    private val seekBar = (if (Design.isNew()) WaveSeek(act) else SeekBar(act)).apply { layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR;
        max = 1000; layoutDirection = View.LAYOUT_DIRECTION_LTR; splitTrack = false
        progressTintList = android.content.res.ColorStateList.valueOf(BLUE)
        progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x40FFFFFF)
        thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        setPadding(ui.dp(JT.S4), 0, ui.dp(JT.S4), 0)
    }
    private val tCur = ui.text("0:00", 12f, 0xCCFFFFFF.toInt()).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER; gravity = Gravity.CENTER }
    private val tTot = ui.text("0:00", 12f, 0xCCFFFFFF.toInt()).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER; gravity = Gravity.CENTER }
    private var seeking = false
    private val lyrBtn = ui.text("📝 إظهار الكلمات", 11.5f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER; setPadding(ui.dp(JT.S3), ui.dp(7), ui.dp(JT.S3), ui.dp(7)); background = ui.box(0x33FFFFFF, 0x55FFFFFF, 20)
        setOnClickListener { toggleLyrics() }
    }
    private var lyrFontBtn: TextView? = null
    private var srcBtn: TextView? = null
    private var srcNoteKey = ""
    // ===== (v200) أدوات المشغّل: ⏱ مؤقت النوم · ⏩ السرعة · 📃 التالي =====
    private fun pillBg(on: Boolean) = NeoPlayer.item(act, on, if (on) ui.box(Glass.alpha(th.primary, 0x44), BLUE, 15) else ui.box(0x22FFFFFF, 0x33FFFFFF, 15))
    private fun toolPill(t: String, f: () -> Unit) = ui.text(t, 11.5f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER; setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(ui.dp(JT.S2), ui.dp(7), ui.dp(JT.S2), ui.dp(7))
        background = pillBg(false); setOnClickListener { f() }
    }
    private val bSleep = toolPill("⏱ نوم") { sleepDialog() }
    private val bSpeed = toolPill("⏩ 1×") { speedDialog() }
    private val bQueue = toolPill("📃 التالي") { openNext() }
    /** (v357) «التالي»: صوت يوتيوب ← قايمة البلاي ليست/المقترحة · غير كده ← قايمة التشغيل الحالية. بتتفتح من الزرار أو بسحب لفوق من أي مكان */
    private fun openNext() { val yi = YtAudio.itemOf(MusicEngine.current); if (yi != null && onYtPlay != null) YtNext.show(act, ui, th, yi.id) { n -> onYtPlay?.invoke(n) } else queueDialog() }
    private var lastToolSig = ""
    private var lastVp = -1
    private fun speedLabel(s: Float): String = if (s == s.toInt().toFloat()) s.toInt().toString() + "×" else String.format(java.util.Locale.US, "%.2f", s).trimEnd('0') + "×"
    private fun paintTools() {
        val left = MusicEngine.sleepLeftMs(); val sec = (left + 999L) / 1000L
        val eot = MusicEngine.sleepEndOfTrack; val sp = MusicEngine.speed
        val rest = (MusicEngine.queue.size - MusicEngine.idx - 1).coerceAtLeast(0)
        tvCount?.let { val t = "أغنية ${MusicEngine.idx + 1} من ${MusicEngine.queue.size}"; if (MusicEngine.idx >= 0 && it.text.toString() != t) it.text = t }
        MusicEngine.syncSys()   // (v270) زراري الفوليوم ↔ السلايدر
        val vp = MusicEngine.volPct
        val sig = "$sec|$eot|$sp|$rest|$vp"
        if (sig == lastToolSig) return
        lastToolSig = sig
        bSleep.text = when { eot -> "⏱ بعد دي"; sec > 0L -> "⏱ " + VideoLib.fmtDur(left); else -> "⏱ نوم" }
        bSleep.background = pillBg(eot || sec > 0L)
        bSpeed.text = "⏩ " + speedLabel(sp); bSpeed.background = pillBg(sp != 1f)
        bQueue.text = if (rest > 0) "📃 التالي ($rest)" else "📃 التالي"
        // (v302) إشعار صغير بنسبة الصوت لما تدوس فوليوم أب/داون (من 0 لـ 200%؛ فوق 100% = تضخيم)
        if (lastVp >= 0 && vp != lastVp && fullOn) quiet("🔊 $vp%" + (if (vp > 100) " — تضخيم " + MusicEngine.boostDbText() else ""), 900L)
        lastVp = vp
    }
    private fun optRow(label: String, on: Boolean, f: () -> Unit) = ui.text(label, 15f, th.text, on).apply {
        gravity = Gravity.CENTER; setPadding(ui.dp(JT.S3), ui.dp(JT.S3), ui.dp(JT.S3), ui.dp(JT.S3))
        background = JbUi.card(ui, th, 16, on, ui.box(if (on) Glass.alpha(th.primary, 0x44) else 0x14808080, if (on) BLUE else th.border, 12)); setOnClickListener { f() }
    }
    private fun sleepDialog() {
        var dlg: android.app.Dialog? = null
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        fun add(label: String, on: Boolean, f: () -> Unit) {
            col.addView(optRow(label, on) { f(); lastToolSig = ""; paintTools(); dlg?.dismiss() }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        }
        if (MusicEngine.sleepLeftMs() > 0L || MusicEngine.sleepEndOfTrack) add("🚫 إلغاء المؤقت", false) { MusicEngine.setSleep(0); quiet("المؤقت اتلغى", 1500L) }
        for (m in intArrayOf(5, 10, 15, 30, 45, 60)) add("⏱ بعد $m دقيقة", false) { MusicEngine.setSleep(m); quiet("😴 هتقف بعد $m دقيقة (بفيد هادي)", 2200L) }
        add("🎵 لما الأغنية دي تخلص", MusicEngine.sleepEndOfTrack) { MusicEngine.setSleep(-1); quiet("😴 هتقف في آخر الأغنية دي", 2200L) }
        dlg = ui.sheet(act, "⏱ مؤقت النوم", listOf<View>(col)); dlg.show()
    }
    private fun speedDialog() {
        var dlg: android.app.Dialog? = null
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        for (sp in floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)) {
            val lbl = speedLabel(sp) + (if (sp == 1f) "  (عادي)" else "")
            col.addView(optRow(lbl, MusicEngine.speed == sp) { MusicEngine.setSpeed(sp); lastToolSig = ""; paintTools(); quiet("⏩ السرعة " + speedLabel(sp), 1300L); dlg?.dismiss() }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        }
        col.addView(ui.text("الصوت بيفضل بنفس الدرجة (من غير تخين أو رفع)", 11.5f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(2), 0, 0) })
        dlg = ui.sheet(act, "⏩ سرعة التشغيل", listOf<View>(col)); dlg.show()
    }
    // ===== (v469) D10 قوائم تشغيل موسيقى محلية: إنشاء/إعادة تسمية/حذف/إضافة أغاني/تشغيل بالترتيب أو عشوائي — بتتحفظ في Cfg كـ JSON =====
    private class Pl(var name: String, val ids: MutableList<Long>)
    private fun loadPls(): MutableList<Pl> { val out = ArrayList<Pl>(); try { val a = org.json.JSONArray(Cfg.str("mus_playlists", "[]")); for (i in 0 until a.length()) { val o = a.optJSONObject(i) ?: continue; val ids = ArrayList<Long>(); val ia = o.optJSONArray("ids"); if (ia != null) for (j in 0 until ia.length()) ids.add(ia.optLong(j)); out.add(Pl(o.optString("n", "قائمة"), ids)) } } catch (_: Throwable) {}; return out }
    private fun savePls(l: List<Pl>) { try { val a = org.json.JSONArray(); for (pl in l) { val o = org.json.JSONObject(); o.put("n", pl.name); val ia = org.json.JSONArray(); for (id in pl.ids) ia.put(id); o.put("ids", ia); a.put(o) }; Cfg.put("mus_playlists", a.toString()) } catch (_: Throwable) {} }
    private fun allTracks(): List<Track> = MusicScan.cache ?: try { MusicScan.scan(act) } catch (_: Throwable) { emptyList() }
    private fun playPl(pl: Pl, shuffle: Boolean) { val byId = allTracks().associateBy { it.id }; var list = pl.ids.mapNotNull { byId[it] }; if (list.isEmpty()) { quiet("القايمة فاضية أو أغانيها مش موجودة على الجهاز", 2400L); return }; if (shuffle) list = list.shuffled(); MusicEngine.play(act, list, 0); showFull() }
    private fun plNamePrompt(title: String, cur: String, done: (String) -> Unit) {
        val et = ui.input("اسم القائمة", cur)
        var dlg: android.app.Dialog? = null
        val ok = ui.button("✔ حفظ", true) { val n = et.text.toString().trim(); if (n.isNotEmpty()) { done(n); dlg?.dismiss() } }
        dlg = ui.sheet(act, title, listOf<View>(et, ok)); dlg.show()
    }
    private fun plPickTracks(pl: Pl, save: () -> Unit, done: () -> Unit) {
        val tracks = allTracks(); if (tracks.isEmpty()) { quiet("مفيش أغاني على الجهاز", 2000L); return }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        var dlg: android.app.Dialog? = null
        fun addRow(t: Track) {
            val label = t.title + if (t.artist.isNotBlank()) " — " + t.artist else ""
            val r = ui.text((if (t.id in pl.ids) "✓ " else "＋ ") + label, 13.5f, if (t.id in pl.ids) th.primary else th.text).apply { setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10)) }
            r.setOnClickListener { if (t.id in pl.ids) pl.ids.remove(t.id) else pl.ids.add(t.id); save(); r.text = (if (t.id in pl.ids) "✓ " else "＋ ") + label; r.setTextColor(if (t.id in pl.ids) th.primary else th.text) }
            JbUi.frameRow(ui, r)
            col.addView(r)
        }
        // (v2212) كل الأغاني، على دفعات عشان الشاشة ماتتجمدش
        fun addFrom(start: Int) {
            val end = minOf(start + 150, tracks.size)
            for (k in start until end) addRow(tracks[k])
            if (end < tracks.size) col.post { if (dlg?.isShowing == true) addFrom(end) }
        }
        col.post { addFrom(0) }
        dlg = ui.sheet(act, "➕ أغاني «" + pl.name + "»", listOf<View>(ScrollView(act).apply { addView(col) }, ui.button("✔ خلاص", true) { dlg?.dismiss(); done() })); dlg.show()
    }
    private fun confirmDo(msg: String, ok: String, go: () -> Unit) {
        var d: android.app.Dialog? = null
        val tv = ui.text(msg, 14f, th.text).apply { setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(12)) }
        d = ui.sheet(act, "تأكيد", listOf<View>(tv, ui.button(ok, true) { d?.dismiss(); go() }, ui.button("إلغاء") { d?.dismiss() })); d.show()
    }
    private fun addToPlaylist(t: Track) {
        val pls = loadPls()
        var d: android.app.Dialog? = null
        fun put(pl: Pl) {
            if (t.id !in pl.ids) pl.ids.add(t.id)
            savePls(pls); d?.dismiss(); quiet("✓ اتضافت لـ «" + pl.name + "»", 1800L)
        }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        for (pl in pls) col.addView(ui.button((if (t.id in pl.ids) "✓ " else "🎶 ") + pl.name) { put(pl) })
        col.addView(ui.button("➕ قائمة جديدة", true) { plNamePrompt("🎶 قائمة جديدة", "") { n -> val pl = Pl(n, ArrayList()); pls.add(pl); put(pl) } })
        d = ui.sheet(act, "➕ ضيف لقايمة", listOf<View>(ScrollView(act).apply { addView(col) })); d.show()
    }
    private fun playlistsDialog() {
        val pls = loadPls()
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        var dlg: android.app.Dialog? = null
        fun rebuild() {
            col.removeAllViews()
            if (pls.isEmpty()) col.addView(ui.text("مفيش قوائم لسه — اعمل أول قائمة من الزرار اللي تحت، وبعدين ➕ ضيف لها أغاني", 13f, th.muted).apply { setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10)) })
            for (pl in pls) {
                val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)); background = JbUi.card(ui, th, 16, false, ui.box(th.surface, th.border, 12)) }
                val c = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
                c.addView(ui.text("🎶 " + pl.name, 14.5f, th.text, true)); c.addView(ui.text(pl.ids.size.toString() + " أغنية", 11f, th.muted))
                row.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
                fun tb(t: String, f: () -> Unit): TextView { val v = ui.text(t, 16f, th.primary); v.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6)); v.setOnClickListener { f() }; return v }
                row.addView(tb("▶") { dlg?.dismiss(); playPl(pl, false) })
                row.addView(tb("🔀") { dlg?.dismiss(); playPl(pl, true) })
                row.addView(tb("➕") { plPickTracks(pl, { savePls(pls) }, { rebuild() }) })
                row.addView(tb("✏") { plNamePrompt("✏ إعادة تسمية القائمة", pl.name) { n -> pl.name = n; savePls(pls); rebuild() } })
                row.addView(tb("🗑") { confirmDo("تمسح قايمة «" + pl.name + "»؟ الأغاني نفسها مش هتتمسح.", "🗑 امسح القايمة") { pls.remove(pl); savePls(pls); rebuild() } })
                col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
            }
            col.addView(ui.button("➕ قائمة جديدة", true) { plNamePrompt("🎶 قائمة جديدة", "") { n -> pls.add(Pl(n, ArrayList())); savePls(pls); rebuild() } })
        }
        rebuild()
        dlg = ui.sheet(act, "🎶 قوائم التشغيل", listOf<View>(ScrollView(act).apply { addView(col) })); dlg.show()
    }

    private fun queueDialog() {
        val q = MusicEngine.queue; val cur = MusicEngine.idx
        if (q.isEmpty() || cur !in q.indices) { quiet("مفيش حاجة شغّالة", 1500L); return }
        var dlg: android.app.Dialog? = null
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        if (MusicEngine.shuffle) col.addView(ui.text("🔀 العشوائي شغّال — الترتيب هنا مش بالضرورة اللي هيشتغل", 11.5f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, ui.dp(6)) })
        val from = (cur - 1).coerceAtLeast(0); val to = minOf(q.size, cur + 60)
        for (i in from until to) {
            val t = q[i]; val nm = nameOf(t); val on = i == cur
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL; setPadding(ui.dp(12), ui.dp(9), ui.dp(12), ui.dp(9))
                background = ui.box(if (on) Glass.alpha(th.primary, 0x44) else 0x14808080, if (on) BLUE else th.border, 12)
                setOnClickListener { MusicEngine.play(act, q, i); dlg?.dismiss() }
                setOnLongClickListener { dlg?.dismiss(); queueItemMenu(i, nm.first); true }
            }
            row.addView(ui.text((if (on) "▶ " else "") + nm.first, 14.5f, th.text, on).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
            if (nm.second.isNotBlank()) row.addView(ui.text(nm.second, 12f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
            col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        }
        col.addView(ui.text("ضغطة مطوّلة على أغنية: ترتيب أو شيل", 11.5f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(4), 0, 0) })
        if (to < q.size) col.addView(ui.text("… و " + (q.size - to) + " أغنية كمان", 12f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(4), 0, 0) })
        dlg = ui.sheet(act, "📃 التالي في القايمة", listOf<View>(col)); dlg.show()
    }
    private fun queueItemMenu(i: Int, title: String) {
        var d: android.app.Dialog? = null
        val cur = MusicEngine.idx
        val rows = ArrayList<View>()
        fun add(label: String, to: Int) { rows.add(ui.button(label) { d?.dismiss(); MusicEngine.editQueue(i, to); queueDialog() }) }
        if (i > 0) add("⬆ لفوق", i - 1)
        if (i < MusicEngine.queue.size - 1) add("⬇ لتحت", i + 1)
        if (i != cur) {
            val next = if (i < cur) cur else cur + 1
            if (next != i && next < MusicEngine.queue.size) add("⏭ خليها اللي بعد الحالية", next)
            add("✕ شيلها من القايمة", -1)
        }
        if (rows.isEmpty()) { queueDialog(); return }
        d = ui.sheet(act, title, rows); d.show()
    }
    /** (v200) سحب لتحت من الشريط العلوي = قفل المشغّل الكامل */
    private fun attachSwipeDown(handle: View) {
        var y0 = 0f; var dragging = false; var vt: VelocityTracker? = null
        val slop = android.view.ViewConfiguration.get(act).scaledTouchSlop
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { y0 = e.rawY; dragging = false; vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(e) }
                MotionEvent.ACTION_MOVE -> {
                    vt?.addMovement(e)
                    val dy = e.rawY - y0
                    if (!dragging && dy > slop) { dragging = true; handle.parent?.requestDisallowInterceptTouchEvent(true) }
                    if (dragging) { full.translationY = dy.coerceAtLeast(0f); full.alpha = 1f - (dy / full.height.coerceAtLeast(1)).coerceIn(0f, 0.6f) }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        vt?.addMovement(e); vt?.computeCurrentVelocity(1000)
                        val dy = e.rawY - y0; val vy = vt?.yVelocity ?: 0f
                        if (e.actionMasked == MotionEvent.ACTION_UP && (dy > full.height * 0.22f || vy > 1400f)) {
                            full.animate().translationY(full.height.toFloat()).alpha(0f).setDuration(180L).withEndAction { hideFull(); full.translationY = 0f; full.alpha = 1f }.start()
                        } else full.animate().translationY(0f).alpha(1f).setDuration(160L).start()
                    }
                    vt?.recycle(); vt = null; dragging = false
                }
            }
            true
        }
    }
    private fun canEq() = !tvMode && act.checkSelfPermission("android.permission.RECORD_AUDIO") == PackageManager.PERMISSION_GRANTED
    private fun askEq() {
        try { act.requestPermissions(arrayOf("android.permission.RECORD_AUDIO"), 14) } catch (_: Throwable) {}
    }


    /** اكتب اسم الأغنية والفنان بإيدك (لو التعرّف غلط) — بيتحفظ وبيعيد الكلمات والبوستر */
    private fun renameSong() {
        val t = MusicEngine.current ?: run { quiet("شغّل أغنية الأول", 1800L); return }
        val n = nameOf(t)
        val etT = ui.input("اسم الأغنية", n.first)
        val etA = ui.input("اسم الفنان", n.second)
        val etAl = ui.input("اسم الألبوم (بيتدوّر بيه على البوستر)", SongId.albumOf(t.id))
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        col.addView(ui.noHint())
        col.addView(etT); col.addView(etA); col.addView(etAl)
        // (v251) Generate: المحرك يسمع مقطع من الأغنية ويكتب الاسم والفنان في الخانتين
        var gen: TextView? = null
        gen = ui.text("✨ Generate (${EngineRegistry.nm} يسمع ويكتب الاسم)", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; minHeight = ui.dp(44); background = ui.box(BLUE, BLUE, 12)
            setOnClickListener {
                if (genBusy) return@setOnClickListener
                genBusy = true; LoadUi.set(this, "⏳ ${EngineRegistry.nm} بيسمع…")
                val start = t.durMs / 1000.0 * (0.25 + 0.4 * Math.random())
                SongId.aiMatch(act, t, start, emptyList()) { m, msg ->
                    act.runOnUiThread {
                        genBusy = false; gen?.text = "✨ Generate (${EngineRegistry.nm} يسمع ويكتب الاسم)"
                        if (act.isDestroyed || act.isFinishing) return@runOnUiThread
                        if (m == null) quiet("🔎 " + msg, 3000L) else { etT.setText(m.title); etA.setText(m.artist); if (m.album.isNotBlank()) etAl.setText(m.album) }
                    }
                }
            }
        }
        col.addView(gen, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(6); bottomMargin = ui.dp(4) })
        GAlert(act).setTitle("✏️ اسم الأغنية والفنان").setView(col)
            .setPositiveButton("💾 احفظ") { _, _ ->
                val a = etT.text.toString().trim(); val b = etA.text.toString().trim()
                if (a.isEmpty()) quiet("اكتب اسم الأغنية", 2000L) else { applyIdentified(t, SongMatch(a, b, etAl.text.toString().trim())); SongId.setVerified(t.id, true); paintIdState(); loadLyrics(force = true, manual = true) }
            }
            .setNegativeButton("إلغاء", null).show()
    }

    // ===== (v250) نسخ بديلة للكلمات + ترجمة عربية للسطور الأجنبية =====
    private var verBusy = false

    /** قايمة النسخ المحفوظة محليًا للأغنية: اختار نسخة تانية، أو دوّر على نسخ إضافية (المحرك يقترح صيغ الاسم من غير Google Search) */
    private fun versionsDialog() {
        val t = MusicEngine.current ?: run { quiet("شغّل أغنية الأول", 1500L); return }
        var dlg: android.app.Dialog? = null
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(2), 0, ui.dp(2), 0) }
        val list = LyricsEngine.candidates(act, t)
        val picked = LyricsEngine.pickedId(act, t)
        col.addView(ui.noHint().apply { setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(8)) })
        if (list.isEmpty()) col.addView(ui.text("لسه مفيش نسخ محفوظة. دوس «🔎 دوّر على نسخ تانية» تحت.", 13.5f, th.text).apply { setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(10)) })
        for (c in list) {
            val on = c.key() == picked
            val diff = if (t.durMs > 0 && c.dur > 0) Math.round(Math.abs(c.dur - t.durMs / 1000.0)).toInt() else -1
            val label = (if (on) "✅ " else "") + c.title + (if (c.artist.isNotBlank()) " — " + c.artist else "") + "\n" +
                LyricsEngine.srcLabel(c.src) + " · " + (if (c.synced.isNotBlank()) "⏱ متزامنة" else "📄 من غير توقيت") + " · " + LyricsEngine.lineCount(t, c) + " سطر" +
                (if (diff >= 0) " · فرق المدة " + diff + "ث" else "")
            col.addView(ui.text(label, 13.5f, th.text, on).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START; minHeight = ui.dp(52); setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
                background = ui.box(if (on) Glass.alpha(th.primary, 0x44) else 0x14808080, if (on) BLUE else th.border, 12)
                setOnClickListener { dlg?.dismiss(); pickVersion(t, c) }
            }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(5) })
        }
        col.addView(ui.text("🔎 دوّر على نسخ تانية (${EngineRegistry.nm} يقترح صيغ الاسم)", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; minHeight = ui.dp(48); setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
            background = ui.box(BLUE, BLUE, 12)
            setOnClickListener { dlg?.dismiss(); searchMoreVersions() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(8); bottomMargin = ui.dp(4) })
        dlg = ui.sheet(act, "🎼 نسخ الكلمات", listOf<View>(col)); dlg.show()
    }

    /** (v250) زرار التبديل: بيلف على النسخ المحفوظة من المصادر المختلفة واحدة واحدة (1/3 ← 2/3 ← 3/3 ← 1/3…) */
    private fun cycleVersion() {
        val t = MusicEngine.current ?: run { quiet("شغّل أغنية الأول", 1500L); return }
        val list = LyricsEngine.candidates(act, t)
        if (list.size < 2) { quiet("لقيت مصدر واحد بس — اختار «دوّر على نسخ تانية»", 2400L); versionsDialog(); return }
        val picked = LyricsEngine.pickedId(act, t)   // (v458) كانت بتتنده جوه المقارنة فالملف بيتقري ويتحلّل مع كل عنصر
        val cur = list.indexOfFirst { it.key() == picked }
        val nx = (cur + 1) % list.size
        pickVersion(t, list[nx], (nx + 1).toString() + "/" + list.size)
    }

    private fun pickVersion(t: Track, c: LyrCand, pos: String = "") {
        if (LyricsEngine.isRunning(t, LyricsEngine.mode())) { quiet("لسه شغّال… استنى شوية", 1500L); return }
        val r = LyricsEngine.applyCand(act, t, nameHint(t), c)
        if (r == null) { quiet("النسخة دي فاضية", 1800L); return }
        lyrKey = null; lyr = null
        if (fullOn) loadLyrics(force = true)
        try { paintSrc() } catch (_: Throwable) {}
        quiet("🎼 " + (if (pos.isNotEmpty()) "$pos · " else "") + LyricsEngine.srcLabel(c.src) + " — " + (if (c.synced.isNotBlank()) "متزامنة" else "من غير توقيت"), 2000L)
    }

    private fun searchMoreVersions() {
        val t = MusicEngine.current ?: run { quiet("شغّل أغنية الأول", 1500L); return }
        if (verBusy || LyricsEngine.isRunning(t, LyricsEngine.mode())) { quiet("لسه شغّال… استنى شوية", 1500L); return }
        verBusy = true
        quiet("🤖 ${EngineRegistry.nm} بيقترح صيغ تانية للاسم…", 2500L)
        LyricsEngine.moreVersions(act, t, nameHint(t), { st -> act.runOnUiThread { if (fullOn) setStatus(st) } }) { n, msg ->
            act.runOnUiThread {
                verBusy = false
                if (act.isDestroyed || act.isFinishing) return@runOnUiThread
                if (fullOn) setStatus("")
                quiet("🎼 " + msg, 2400L)
                if (n > 0 && fullOn) versionsDialog()
            }
        }
    }

    private fun startTranslation(r: LyricsResult, t: Track) {
        if (LyricsEngine.trRunning(t)) return
        if (r.lines.none { LyricsEngine.isForeign(it.text) }) return
        val sk = t.uri + "|" + r.lines.size + "|" + r.source
        if (trSkipKey == sk) return
        trSkipKey = sk
        quiet("🌐 بترجم السطور الأجنبية…", 1800L)
        LyricsEngine.translate(act, t, r, { st -> act.runOnUiThread { if (fullOn && lyr === r) setStatus(st) } }) { ok, msg ->
            act.runOnUiThread {
                if (act.isDestroyed || act.isFinishing) return@runOnUiThread
                if (fullOn) setStatus("")
                if (!ok) { if (msg.isNotBlank()) errNote("🌐 " + t.title + ": " + msg); return@runOnUiThread }
                if (lyr === r && trOn()) { showLyrics(r); quiet("🌐 اتضافت الترجمة ✅", 1600L) }
            }
        }
    }

    // ===== (v196) خط وحجم الكلمات =====
    private fun lsz(): Float = (Cfg.str("lyr_size", "20").trim().toIntOrNull() ?: 20).coerceIn(14, 36).toFloat()
    private fun fontOpt(): FontOpt = SubStyle.fonts.firstOrNull { it.id == Cfg.str("lyr_font", "Noto Sans Arabic") } ?: SubStyle.fonts[0]
    private val lyrTfCache = HashMap<String, Typeface>()
    private fun lyrTfFor(f: FontOpt): Typeface {
        lyrTfCache[f.id]?.let { return it }
        var tf: Typeface? = null
        f.file?.let { fn -> tf = FontStore.load(act, fn, f.weight) }
        val out = tf ?: Typeface.create(if (f.serif) "serif" else "sans-serif", Typeface.BOLD)
        if (tf != null || f.file == null) lyrTfCache[f.id] = out
        return out
    }
    private fun lyrTf(): Typeface = lyrTfFor(fontOpt())
    private fun restyleLyrics() { val r = lyr ?: return; showLyrics(r) }
    private fun bumpSize(dlt: Int) {
        val n = (lsz().toInt() + dlt).coerceIn(14, 36)
        Cfg.put("lyr_size", n.toString()); restyleLyrics()
        quiet("حجم الكلمات: $n", 900L)
    }
    private fun fontDialog() {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(4)) }
        val rows = ArrayList<Pair<FontOpt, TextView>>()
        var fdlg: android.app.Dialog? = null
        // (v201) الحجم جنب الخط في نفس النافذة (A− / A+ طلعوا من شريط الكلمات)
        val sizeLbl = ui.text("", 15f, th.text, true).apply { gravity = Gravity.CENTER }
        fun paintSize() { sizeLbl.text = "حجم الكلمات: " + lsz().toInt() }
        fun sizeBtn(t: String, d: Int) = ui.text(t, 18f, th.text, true).apply { gravity = Gravity.CENTER; background = ui.box(0x14808080, th.border, 12); setOnClickListener { bumpSize(d); paintSize() } }
        paintSize()
        val sizeRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        sizeRow.addView(sizeBtn("A−", -2), LinearLayout.LayoutParams(ui.dp(64), ui.dp(48)))
        sizeRow.addView(sizeLbl, LinearLayout.LayoutParams(0, -2, 1f))
        sizeRow.addView(sizeBtn("A+", 2), LinearLayout.LayoutParams(ui.dp(64), ui.dp(48)))
        col.addView(sizeRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
        fun paintRows() { val cur = fontOpt().id; rows.forEach { (f, tv) -> tv.background = ui.box(if (f.id == cur) Glass.alpha(th.primary, 0x44) else 0x14808080, if (f.id == cur) BLUE else th.border, 10) } }
        SubStyle.fonts.forEach { f ->
            val tv = ui.text(f.label + " — كلمات الأغنية", 18f, th.text).apply {
                gravity = Gravity.CENTER; setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10)); typeface = lyrTfFor(f)
                setOnClickListener { Cfg.put("lyr_font", f.id); paintRows(); restyleLyrics(); fdlg?.dismiss() }   // (v223) اختيار الخط بيقفل النافذة
            }
            rows.add(f to tv); col.addView(tv, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        }
        paintRows()
        val sc = ScrollView(act).apply { addView(col) }
        fdlg = GAlert(act).setTitle("🔤 خط وحجم الكلمات").setView(sc).setPositiveButton("تمام", null).show()
    }

    // ===== الكلمات: حيّة فوق الدايرة + صفحة كاملة (مصدرها الإنترنت + توقيت) =====
    private val lyrPrevTv = ui.text("", 13f, 0x80FFFFFF.toInt()).apply { setLineSpacing(0f, 1.1f); maxLines = 2; textDirection = View.TEXT_DIRECTION_FIRST_STRONG; textAlignment = View.TEXT_ALIGNMENT_TEXT_START }
    private val lyrCurTv = ui.text("", 25f, Color.WHITE).apply { setLineSpacing(0f, 1.08f); maxLines = 5; textDirection = View.TEXT_DIRECTION_FIRST_STRONG; textAlignment = View.TEXT_ALIGNMENT_TEXT_START }
    private val lyrNextTv = ui.text("", 13f, 0x80FFFFFF.toInt()).apply { setLineSpacing(0f, 1.1f); maxLines = 2; textDirection = View.TEXT_DIRECTION_FIRST_STRONG; textAlignment = View.TEXT_ALIGNMENT_TEXT_START }
    private val liveStatus = ui.text("", 12f, 0xB3FFFFFF.toInt()).apply { textDirection = View.TEXT_DIRECTION_FIRST_STRONG; textAlignment = View.TEXT_ALIGNMENT_TEXT_START }
    private val liveBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM; minimumHeight = ui.dp(120); setPadding(ui.dp(22), ui.dp(4), ui.dp(22), ui.dp(10)) }
    private val inner = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
    private val lyrPanel = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
    private val lyrStatus = ui.text("", 12.5f, 0xFFD8CFC3.toInt()).apply { gravity = Gravity.CENTER; setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4)) }
    private val lyrBox = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(JT.S3), ui.dp(JT.S2), ui.dp(JT.S3), ui.dp(40)) }
    private val lyrScroll = ScrollView(act).apply { overScrollMode = View.OVER_SCROLL_NEVER; isVerticalScrollBarEnabled = false; addView(lyrBox) }
    private val lyrViews = ArrayList<TextView>()
    private val trViews = ArrayList<TextView?>()   // (v250) ترجمة كل سطر (أو null) — بنفس ترتيب lyrViews
    private var lyrTr: List<String>? = null        // (v250) الترجمة العربية المحمّلة للكلمات المعروضة (بنفس ترتيب السطور)
    private var trSkipKey = ""                     // (v250) كلمات جرّبنا نترجمها وخلصت/فشلت — ما نكررش تلقائي
    /** (v270) الترجمة العربية للسطور الأجنبية أوتوماتيك دايمًا (السطور العربي/المصري ما بتتترجمش) */
    private fun trOn() = true
    private var lyrOn = false
    private var lyr: LyricsResult? = null
    private var lyrKey: String? = null        // uri|mode للي معروض دلوقتي
    private var lyrIdx = -2
    private var lyrWordKey = ""
    private var liveKey = ""
    private var liveIdx = -3
    private var shownVer = -1

    private fun autoLyr() = Cfg.str("music_auto_lyr", "1") != "0"

    private var autoOpenFor = ""
    /** (v270) الكلمات جت (أو كانت محفوظة) والمشغّل مفتوح ← يفتح صفحة الكلمات لوحده (نفس دوسة «إظهار الكلمات»)؛ ولو ما جتش ما بيحصلش حاجة. مرة واحدة لكل أغنية */
    private fun maybeAutoOpen(ck: String) {
        return   // (v343) الدواير التلاتة ماتتصغّرش لوحدها لما الكلمات تظهر — بإيدك بس (زرار 📝 إظهار الكلمات)
        @Suppress("UNREACHABLE_CODE")
        if (!autoLyr() || !fullOn || lyrOn || autoOpenFor == ck) return
        autoOpenFor = ck
        orb.postDelayed({
            val t = MusicEngine.current
            if (t != null && fullOn && !lyrOn && !act.isDestroyed && !act.isFinishing && lyrKey == ck && (lyr?.lines?.isNotEmpty() == true)) toggleLyrics()
        }, 450L)
    }

    private fun buildLyricsPanel() {
        // (v198) صف واحد متحرك أفقيًا فيه كل الأزرار: وضعي الكلمات · التصحيح · الخط والحجم — عشان الكلمات تاخد أكبر مساحة
        val tools = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(JT.S3), ui.dp(JT.S1), ui.dp(JT.S3), ui.dp(JT.S1)) }
        fun fb(t: String, f: () -> Unit) = ui.text(t, 12f, Color.WHITE).apply {
            gravity = Gravity.CENTER; minHeight = ui.dp(46); setPadding(ui.dp(JT.S3), ui.dp(JT.S3), ui.dp(JT.S3), ui.dp(JT.S3)); background = ui.box(0x22FFFFFF, 0x33FFFFFF, JT.R_SM); setOnClickListener { f() }
        }
        fun add(v: View) { tools.addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = ui.dp(JT.S2) }) }
        // (v270) أول زرار (أقصى اليمين): ريفريش الاسم والكلمات والبوستر
        add(ui.text("📝 جلب الكلمات", 12.5f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(ui.dp(12), ui.dp(11), ui.dp(12), ui.dp(11)); background = ui.box(BLUE, BLUE, 10)
            setOnClickListener { loadLyrics(force = true, manual = true) }
        })
        add(fb("🔁 إعادة") { redoLyrics(false) })
        add(ui.text("🚫 كلمات الأغنية غلط", 13.5f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12)); background = ui.box(0x55E53935, 0x99E53935.toInt(), 10)
            setOnClickListener { renameSong() }
        })
        // (v270) دوسة = المصدر اللي بعده، دوسة طويلة = قايمة النسخ + البحث عن نسخ تانية؛ n/N = رقم المصدر من إجمالي المصادر
        srcBtn = fb("🔀 المصدر") { cycleVersion() }.apply { setOnLongClickListener { versionsDialog(); true } }; add(srcBtn!!)
        val fbtn = fb("🔤 خط وحجم") { fontDialog() }; lyrFontBtn = fbtn; add(fbtn)
        add(fb("⋯ المزيد") { moreSheet() })
        val hs = android.widget.HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER; layoutDirection = com.tttt.subtitler.I18n.pageDir; addView(tools) }
        lyrPanel.addView(hs, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(4) })
        if (DeviceUi.isTv(act)) hs.visibility = View.GONE   // (v2392 — طلب علي) التلفزيون: من غير صف جلب/إعادة/المصدر/المزيد
        lyrPanel.addView(lyrStatus, LinearLayout.LayoutParams(-1, -2))
        lyrScroll.apply { isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(ui.dp(46)) }
        lyrPanel.addView(lyrScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        lyrPanel.setBackgroundColor(0x00000000)
    }
    private fun setStatus(t: String) {
        lyrStatus.text = t; lyrStatus.visibility = if (t.isBlank()) View.GONE else View.VISIBLE
        liveStatus.text = t; liveStatus.visibility = if (t.isBlank()) View.GONE else View.VISIBLE
    }
    /** مفيش كلمات حاليًا: امسح السطور الحيّة (الرسالة بتظهر في سطر الحالة) */
    private fun liveReset() {
        liveKey = ""; liveIdx = -3
        lyrPrevTv.text = ""; lyrCurTv.text = ""; lyrNextTv.text = ""
        lyrPrevTv.visibility = View.GONE; lyrCurTv.visibility = View.GONE; lyrNextTv.visibility = View.GONE
    }
    private val winSpin = WinSpinnerDrawable()
    private fun bigMsg(t: String, loading: Boolean = false) {
        lyrBox.animate().cancel(); lyrBox.alpha = 1f
        lyrBox.removeAllViews(); lyrViews.clear(); trViews.clear(); lyrTr = null; lyrIdx = -2; lyr = null
        winSpin.stop()
        if (loading) {
            // (v298) لودينج بتاع ويندوز: 5 نقط بتلف وهو بيجيب الكلمات
            lyrBox.addView(ImageView(act).apply { setImageDrawable(winSpin) }, LinearLayout.LayoutParams(ui.dp(64), ui.dp(64)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = ui.dp(36) })
            winSpin.start()
        }
        lyrBox.addView(ui.text(t, 15f, C_DIM).apply { gravity = Gravity.CENTER; setPadding(ui.dp(8), if (loading) ui.dp(8) else ui.dp(40), ui.dp(8), ui.dp(12)) })
        liveReset()
    }
    // ===== (v333) أعمدة الإيكولايزر: بتختفي بفيد وقت إظهار الكلمات وبترجع وقت إخفائها =====
    private var eqAnim: android.animation.ValueAnimator? = null
    private fun fadeEq(to: Float, ms: Long = 320L) {
        eqAnim?.cancel()
        if (eq.alphaMul == to) return
        eqAnim = android.animation.ValueAnimator.ofFloat(eq.alphaMul, to).apply {
            duration = ms
            addUpdateListener { eq.alphaMul = it.animatedValue as Float; eq.invalidate() }
            start()
        }
    }

    // ===== (v333) سطر الكلمات الحيّ فوق الدايرة (وقت إخفاء الكلمات): السطر اللي بيتغنّى بس، وبيتبدّل بأنيميشن لما المغني ينقل للسطر اللي بعده =====
    private val topTv = ui.text("", 19f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setLineSpacing(0f, 1.1f)
        setShadowLayer(10f, 0f, 2f, 0xAA000000.toInt()); setPadding(ui.dp(26), 0, ui.dp(26), 0)
        textDirection = View.TEXT_DIRECTION_FIRST_STRONG; alpha = 0f; visibility = View.GONE
    }
    private var topIdx = -3
    private var topKey = ""
    private fun topHide() {
        topIdx = -3; topKey = ""
        topTv.animate().cancel(); topTv.alpha = 0f; topTv.visibility = View.GONE
    }
    private fun topLineTick(r: LyricsResult, i: Int) {
        val show = !lyrOn && fullOn && r.synced && r.lines.isNotEmpty() && lyrPanel.visibility != View.VISIBLE
        if (!show) { if (topTv.visibility == View.VISIBLE || topIdx != -3) topHide(); return }
        val key = (lyrKey ?: "") + "|" + r.lines.size
        if (key != topKey) { topKey = key; topIdx = -3; topTv.animate().cancel(); topTv.alpha = 0f }
        if (i == topIdx) return
        topIdx = i
        val txt = if (i >= 0) r.lines[i].text.trim() else ""
        val dy = ui.dp(16).toFloat()
        topTv.animate().cancel()
        fun enter() {
            if (txt.isEmpty()) { topTv.visibility = View.GONE; return }
            topTv.typeface = lyrTf(); topTv.textSize = (lsz() * 0.95f).coerceIn(15f, 26f)
            topTv.text = txt; topTv.visibility = View.VISIBLE
            topTv.translationY = dy; topTv.alpha = 0f
            topTv.animate().alpha(1f).translationY(0f).setDuration(360L).setInterpolator(android.view.animation.DecelerateInterpolator(1.8f)).start()
        }
        if (topTv.visibility == View.VISIBLE && topTv.alpha > 0.05f) {
            // السطر القديم يطلع لفوق ويتلاشى، وبعدها الجديد يطلع من تحت
            topTv.animate().alpha(0f).translationY(-dy).setDuration(170L).withEndAction { if (!lyrOn && topIdx == i) enter() }.start()
        } else enter()
    }

    /** (v198) المسافة اللي الدواير بتنزلها: من أسفل الحلقة لحد ما تلمس اسم الأغنية بالظبط — من غير تصغير (فمفيش قص للأغلفة اللي على الجنبين) */
    private fun lyrShift(): Float = (orb.height / 2f - orb.ringR - ui.dp(3)).coerceAtLeast(0f)
    /** فتح/قفل صفحة الكلمات (بتتفتح بزرار «إظهار الكلمات» أو من ⋮) */
    private val LYR_SCALE = 0.52f    // (v298) حجم الدواير وقت الكلمات = 52% من الأصل (كان 30%)
    private fun toggleLyrics() {
        if (MusicEngine.current == null) { quiet("شغّل أغنية الأول وبعدين دوس على الكلمات", 2200L); return }
        if (tvMode) { tvToggleLyrics(); return }
        if (lyrOn) { hideLyrics(); return }
        lyrOn = true; fadeEq(0f); topHide(); lyrIdx = -2; lyrWordKey = ""   // (v333) الأعمدة اللي حوالين الدايرة بتختفي وقت إظهار الكلمات
        paintLyrBtn()
        // الدواير بنفس حجمها بتنزل لتحت لحد اسم الأغنية، والكلمات بتظهر من وراها بفيد
        val shift = lyrShift()
        orb.pivotX = orb.width / 2f; orb.pivotY = orb.ringCy + orb.ringR      // (v201) بتصغر ناحية أسفل الحلقة
        val ringTop = orb.top + shift + (orb.ringCy + orb.ringR) - 2f * orb.ringR * LYR_SCALE
        (lyrPanel.layoutParams as FrameLayout.LayoutParams).bottomMargin = (middle.height - ringTop + ui.dp(4)).toInt().coerceIn(0, (middle.height - ui.dp(140)).coerceAtLeast(0))
        lyrPanel.requestLayout()
        orb.passThrough = true
        lyrPanel.animate().cancel(); lyrPanel.alpha = 0f; lyrPanel.visibility = View.VISIBLE
        lyrPanel.animate().alpha(1f).setStartDelay(120L).setDuration(340L).start()
        orb.animate().cancel(); orb.animate().translationY(shift).scaleX(LYR_SCALE).scaleY(LYR_SCALE).setDuration(520L).setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
        loadLyrics(manual = true)
    }
    /** (v2385 — طلب علي) التلفزيون: الكلمات مكان الأسطوانة، من غير حركة */
    private fun tvToggleLyrics() {
        lyrOn = !lyrOn
        tvLyrLayout(lyrOn)
        if (lyrOn) {
            lyrIdx = -2; lyrWordKey = ""
            lyrBox.animate().cancel(); lyrBox.alpha = 1f   // (v2396) من أول ضغطة: مايفضلش شفاف من تغيير الأغنية
            loadLyrics(manual = true)
        }
    }
    private var tvLyrBtn: TextView? = null
    private var tvCount: TextView? = null
    /** (v2396) الكلمات: الدواير فوق بعض على الشمال والكلمات في الباقي · الغلاف: الدواير بالعرض */
    private fun tvLyrLayout(on: Boolean) {
        val w = middle.width
        (orb.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = if (on && w > 0) w / 3 else -1; it.gravity = Gravity.LEFT; orb.layoutParams = it }
        orb.stacked = on
        (lyrPanel.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.leftMargin = if (on) w / 3 else 0
            it.bottomMargin = if (on) ((orb.parent as View).height - orb.bottom).coerceAtLeast(0) else 0
            lyrPanel.layoutParams = it
        }
        lyrPanel.alpha = 1f; lyrPanel.visibility = if (on) View.VISIBLE else View.GONE
        orb.visibility = View.VISIBLE
        tvLyrBtn?.text = if (on) "◉ غلاف" else "📝 كلمات"
    }
    private fun tvListsSheet() {
        var dlg: android.app.Dialog? = null
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        col.addView(optRow("🎵 الأغاني الشغّالة", false) { dlg?.dismiss(); queueDialog() }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
        col.addView(optRow("📃 قوايم التشغيل", false) { dlg?.dismiss(); playlistsDialog() }, LinearLayout.LayoutParams(-1, -2))
        dlg = ui.sheet(act, "القوايم", listOf<View>(col)); dlg.show()
    }
    private fun paintLyrBtn() { lyrBtn.text = if (lyrOn) "🙈 إخفاء الكلمات" else "📝 إظهار الكلمات" }
    private fun hideLyrics() {
        if (!lyrOn || tvMode) return
        lyrOn = false; fadeEq(1f); paintLyrBtn(); orb.passThrough = false
        lyrPanel.animate().cancel(); lyrPanel.animate().setStartDelay(0L).alpha(0f).setDuration(220L).withEndAction { if (!lyrOn) lyrPanel.visibility = View.GONE }.start()
        orb.animate().cancel(); orb.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(460L).setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
    }
    /** لما المشغّل نفسه يتقفل: رجّع الدايرة والكلمات لوضعهم فورًا (الأنيميشن مابيشتغلش على view مخفي) */
    private fun snapLyrReset() {
        lyrOn = false; eqAnim?.cancel(); eq.alphaMul = 1f; topHide(); paintLyrBtn(); orb.passThrough = false
        lyrPanel.animate().cancel(); lyrPanel.visibility = View.GONE; lyrPanel.alpha = 1f
        if (tvMode) tvLyrLayout(false)
        orb.animate().cancel(); orb.translationY = 0f; orb.scaleX = 1f; orb.scaleY = 1f
    }
    private fun nameHint(t: Track): Pair<String, String>? = nameOf(t).let { if (it.first.isBlank()) null else it }

    /** يعرض الكلمات المحفوظة للأغنية والوضع الحاليين، أو يبدأ الكتابة (تلقائيًا لو الكلمات التلقائية شغّالة) — ودايمًا فيه رسالة حالة ظاهرة */
    private fun loadLyrics(force: Boolean = false, manual: Boolean = false) {
        val t = MusicEngine.current ?: run { bigMsg("شغّل أغنية الأول"); setStatus(""); return }
        val m = LyricsEngine.mode()
        val ck = t.uri + "|" + m
        if (!force && lyrKey == ck && lyr != null) { lyrBox.animate().cancel(); lyrBox.alpha = 1f; return }
        lyrKey = ck; lyr = null; shownVer = LyricsEngine.version
        val c = LyricsEngine.cached(act, t, m)
        if (c != null && c.lines.isNotEmpty()) {
            showLyrics(c)
            if (!c.complete && !LyricsEngine.isRunning(t, m)) { setStatus("🎧 الكلمات ناقصة — بكمّلها…"); startLyrics(t, m, false, false) }
            else if (!c.complete) setStatus("🎧 بتتكتب… (${c.done} من ${c.total} مقطع)")
            else setStatus("")
            maybeAutoOpen(ck)
            return
        }
        if (c != null && c.complete) { bigMsg("ما لقيتش كلام لأغنية دي."); setStatus("جرّب 🔁 إعادة، أو ✍ كلمات يدوي (الصق الكلمات بنفسك)"); return }
        if (!manual && !autoLyr() && !LyricsEngine.isRunning(t, m)) { bigMsg("دوس على المكان ده عشان تجيب الكلمات."); setStatus("🎤 اضغط هنا للكلمات (الكلمات التلقائية مقفولة)"); return }
        if (!manual && MusicScan.isRec(t)) { bigMsg("ده تسجيل — دوس هنا لو عايز تكتب الكلام اللي فيه."); setStatus(""); return }
        // (v2397) الكلمات بتبدأ على طول باسم الملف؛ لو التعرّف جاب اسم مختلف بيتعاد البحث
        startLyrics(t, m, false, false)
    }
    /** (v331) لسه الأغنية متعرفتش (شغّال دلوقتي أو لسه هيبدأ) — ممنوع المحرك يولّد الكلمات والبحث بيستنى */
    private fun idPending(t: Track): Boolean {
        if (autoBusy.contains(t.id)) return true
        if (MusicScan.isRec(t)) return false
        if (!SongId.autoOn() || SongId.searched(t.id) || SongId.override(t.id) != null || SongId.verified(t.id)) return false
        if (SongId.tagsLookGood(t.title, t.artist)) return false
        return EngineRegistry.current().keys.all().isNotEmpty()
    }
    private var lyrPendingKey = ""
    private var lyrRunnable: Runnable? = null
    /** (v316) تغيير أغنية: الكلمات القديمة تختفي بفيد فورًا، وبناء الكلمات الجديدة (مئات الـ TextView على خيط الشاشة) يستنى لحد ما أنيميشن الكاروسيل يخلص — ده اللي كان بيسبّب التقطيع */
    private fun scheduleLoadLyrics(t: Track) {
        val ck = t.uri + "|" + LyricsEngine.mode()
        if (lyrPendingKey == ck) return
        lyrPendingKey = ck
        lyrRunnable?.let { idHandler.removeCallbacks(it) }
        lyrBox.animate().cancel(); lyrBox.animate().alpha(0f).setDuration(130L).start()
        val r = Runnable {
            lyrRunnable = null; lyrPendingKey = ""
            if (!act.isDestroyed && !act.isFinishing && fullOn && MusicEngine.current?.uri == t.uri) loadLyrics()
        }
        lyrRunnable = r; idHandler.postDelayed(r, 320L)
    }
    private fun redoLyrics(wrong: Boolean) {
        val t = MusicEngine.current ?: run { quiet("شغّل أغنية الأول", 1500L); return }
        val m = LyricsEngine.mode()
        if (LyricsEngine.isRunning(t, m)) { quiet("لسه بكتب الكلام… استنى شوية", 1800L); return }
        LyricsEngine.clear(act, t, m); lyrKey = t.uri + "|" + m; lyr = null
        startLyrics(t, m, wrong, true)
    }
    private fun startLyrics(t: Track, m: String, retry: Boolean, fresh: Boolean, gem: Boolean = false) {
        val ck = t.uri + "|" + m
        lyrKey = ck
        if (LyricsEngine.isRunning(t, m)) { setStatus("🎧 بتتكتب في الخلفية… استنى"); if (lyr == null) bigMsg("بتتكتب… هتظهر هنا أول ما تجهز", true); return }
        if (lyr == null) bigMsg("📝 بجيب الكلمات…", true)
        setStatus("📝 بجهّز الطلب…")
        val albBefore = SongId.albumOf(t.id)   // (v1337) لو الألبوم اتملّى من LRCLIB أثناء الجلب بنحدّث الغلاف في الرد
        LyricsEngine.start(act, t, m, nameHint(t), retry, fresh, !idPending(t), { stage ->
            act.runOnUiThread { if (fullOn && lyrKey == ck) setStatus(stage) }
        }, { r, msg ->
            act.runOnUiThread {
                if (act.isDestroyed || act.isFinishing) return@runOnUiThread
                if (!fullOn || lyrKey != ck) { if (msg.isNotBlank()) errNote("🎤 " + t.title + ": " + msg); return@runOnUiThread }
                if (SongId.albumOf(t.id) != albBefore) { forgetArt(t); ensureArt(t) }   // (v1337) الألبوم جه من LRCLIB: الغلاف يتجاب تاني باسم الألبوم
                val c = LyricsEngine.cached(act, t, m)
                if (msg.isNotBlank()) errNote("🎤 " + t.title + ": " + msg)
                if (c != null && c.lines.isNotEmpty()) { showLyrics(c); setStatus(""); maybeAutoOpen(ck) }
                else { bigMsg("⚠ " + msg.ifBlank { "ما لقيتش كلام" }); setStatus("جرّب 🔁 إعادة، أو ✍ كلمات يدوي (الصق الكلمات بنفسك)") }
            }
        }, gem)
    }
    /** لو الكلمات اتحفظت منها حتة جديدة وانت فاتحها (وضع الصوت بيتكتب مقطع مقطع) */
    private fun lyricsPoll() {
        val t = MusicEngine.current ?: return
        val m = LyricsEngine.mode()
        if (lyrKey != t.uri + "|" + m || LyricsEngine.version == shownVer) return
        shownVer = LyricsEngine.version
        val c = LyricsEngine.cached(act, t, m) ?: return
        if (c.lines.isNotEmpty() && c.lines.size != (lyr?.lines?.size ?: -1)) { showLyrics(c); if (!c.complete) setStatus("🎧 اتكتب ${c.done} من ${c.total} مقطع…") }
    }
    /** (v270) عدّاد المصادر على الزرار (1/3) + إشعار مرة واحدة لما الكلمات تتلاقي من أكتر من مصدر */
    private fun paintSrc() {
        val t = MusicEngine.current ?: return
        val list = LyricsEngine.candidates(act, t)
        val picked = LyricsEngine.pickedId(act, t)   // (v458) قراءة واحدة بدل قراءة لكل عنصر
        val cur = list.indexOfFirst { it.key() == picked }
        srcBtn?.text = if (list.isEmpty()) "🔀 المصدر" else "🔀 المصدر " + (if (cur >= 0) cur + 1 else 1) + "/" + list.size
        val nk = t.uri + "|" + list.size
        if (list.size >= 2 && srcNoteKey != nk) { srcNoteKey = nk; quiet("🎼 الكلمات اتلقت من ${list.size} مصادر — دوس 🔀 للتبديل بينهم", 3200L) }
    }
    private fun showLyrics(r: LyricsResult) {
        winSpin.stop()
        val trk = MusicEngine.current
        try { paintSrc() } catch (_: Throwable) {}
        val fresh = lyrBox.childCount == 0 || lyr == null   // (v315) أول ظهور (أو بعد لودينج/أغنية تانية): فيد ناعم بدل ما الكلمات تنط فجأة
        lyr = r; lyrBox.removeAllViews(); lyrViews.clear(); trViews.clear(); lyrIdx = -2; lyrWordKey = ""; liveKey = ""; liveIdx = -3
        lyrTr = if (trOn() && trk != null) LyricsEngine.translation(act, trk, r) else null
        val tr = lyrTr
        if (r.title.isNotBlank() || r.artist.isNotBlank())
            lyrBox.addView(ui.text("🎵 " + listOf(r.title, r.artist).filter { it.isNotBlank() }.joinToString(" — ") + (if (r.source.isNotBlank()) "  ·  " + LyricsEngine.srcLabel(r.source) else ""), 12f, C_DIM).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, ui.dp(14)) })
        if (!r.synced) lyrBox.addView(ui.text("📄 كلمات من غير توقيت (مش متزامنة مع الصوت)", 11f, C_DIM).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, ui.dp(10)) })
        r.lines.forEachIndexed { i, l ->
            val seek = View.OnClickListener { if (r.synced && lyrSyncMode()) MusicEngine.seekTo(((l.start - lyrOffMs / 1000.0) * 1000).toInt().coerceAtLeast(0)) }   // (v1404) نمط «ثابت»: الدوس على السطر مش بيعمل سيك
            val tx = tr?.getOrNull(i).orEmpty()
            val tv = ui.text(l.text, lsz(), C_DIM, true).apply {
                typeface = lyrTf(); gravity = Gravity.CENTER; setPadding(0, ui.dp(9), 0, if (tx.isNotBlank()) ui.dp(1) else ui.dp(9)); alpha = 0.6f
                setOnClickListener(seek)
            }
            lyrViews.add(tv); lyrBox.addView(tv, LinearLayout.LayoutParams(-1, -2))
            // (v250) الترجمة العربية بين قوسين تحت السطر الأجنبي (السطر الأصلي بيفضل زي ما هو)
            if (tx.isNotBlank()) {
                val tt = ui.text("(" + tx + ")", (lsz() * 0.72f).coerceAtLeast(12f), C_DIM).apply {
                    gravity = Gravity.CENTER; setPadding(0, 0, 0, ui.dp(9)); alpha = 0.5f; setOnClickListener(seek)
                }
                trViews.add(tt); lyrBox.addView(tt, LinearLayout.LayoutParams(-1, -2))
            } else trViews.add(null)
        }
        lyricsTick()
        lyrBox.animate().cancel()
        if (fresh || lyrBox.alpha < 1f) { lyrBox.alpha = 0f; lyrBox.animate().alpha(1f).setDuration(220L).start() } else lyrBox.alpha = 1f
        if (trOn() && tr == null && trk != null) startTranslation(r, trk)
    }
    private var lyrOffId = -1L
    private var lyrOffMs = 0
    /** (v2309) انتقال السطر: السطر الجديد بيطلع من تحت ويكبر وينوّر */
    private fun lineIn(v: View) {
        v.animate().cancel()
        v.pivotX = v.width / 2f; v.pivotY = v.height / 2f
        v.alpha = 0.3f; v.scaleX = 0.86f; v.scaleY = 0.86f; v.translationY = ui.dp(14).toFloat()
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(380L).start()
    }

    private fun lyricsTick() {
        val r = lyr ?: run { topHide(); return }
        val tid = MusicEngine.current?.id ?: -1L
        if (tid != lyrOffId) { lyrOffId = tid; lyrOffMs = Cfg.int("lyoff_$tid", 0) }   // (v223) إزاحة التوقيت لكل أغنية (+ = الكلمات أبكر)
        val sec = MusicEngine.posMs / 1000.0 + lyrOffMs / 1000.0
        val i = if (r.synced && lyrSyncMode()) LyricsEngine.indexAt(r.lines, sec) else -1   // (v243) كلمات من غير توقيت: من غير تحديد سطر · (v1404) نمط «ثابت»: من غير تحديد برضه
        topLineTick(r, i)
        if (!lyrOn) return
        if (i != lyrIdx) {
            lyrViews.getOrNull(lyrIdx)?.let { v -> v.text = r.lines[lyrIdx].text; v.setTextColor(C_DIM); v.alpha = 0.6f; v.textSize = lsz() }
            trViews.getOrNull(lyrIdx)?.alpha = 0.5f
            lyrIdx = i; lyrWordKey = ""
            trViews.getOrNull(i)?.alpha = 0.95f
            lyrViews.getOrNull(i)?.let { v -> v.textSize = lsz() + 4f; lineIn(v); v.post { lyrScroll.smoothScrollTo(0, (v.top + (v.height + (trViews.getOrNull(i)?.height ?: 0)) / 2 - lyrScroll.height / 2).coerceAtLeast(0)) } }
        }
        // تلوين الكلمات تدريجيًا جوه السطر الشغّال (تقريبي: وقت السطر متقسّم على كلماته بالتساوي)
        if (i >= 0) {
            val l = r.lines[i]; val v = lyrViews[i]
            val words = l.text.split(" ").filter { it.isNotEmpty() }
            val frac = ((sec - l.start) / (l.end - l.start).coerceAtLeast(0.5)).coerceIn(0.0, 1.0)
            val k = Math.ceil(frac * words.size).toInt().coerceIn(0, words.size)
            val key = "$i:$k"
            if (key != lyrWordKey) {
                lyrWordKey = key
                var chars = 0; var seen = 0
                for (w in words) { if (seen >= k) break; val at = l.text.indexOf(w, chars); chars = at + w.length; seen++ }
                val sp = SpannableString(l.text)
                sp.setSpan(ForegroundColorSpan(BLUE), 0, chars.coerceIn(0, l.text.length), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sp.setSpan(ForegroundColorSpan(Color.WHITE), chars.coerceIn(0, l.text.length), l.text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                v.text = sp
            }
        }
    }

    // ===== بناء المشغّل الكامل =====
    /** التلفزيون: الدواير رأسي في تلت الشاشة الشمال، والكلمات في التلتين ودايمًا ظاهرة */
    private val tvMode = DeviceUi.isTv(act)
    // (v2377) تلفزيون: قايمة الأغاني الجانبية (طلب علي: قايمة جنب الغلاف + تركيز عليها)
    private var tvListCol: LinearLayout? = null
    private var tvQueuePanel: FrameLayout? = null   // (v2408) لوحة الطابور: نص الشاشة، زجاج
    private var tvListSig = ""

    /** (v2357) شكل العرض على التلفزيون (نيو): 0 غلاف وكلمات · 1 كلمات كبيرة · 2 غلاف بس */
    private var tvViewBtn: TextView? = null
    private val tvViewNames = arrayOf("▦ غلاف وكلمات", "▤ كلمات كبيرة", "◉ غلاف بس")
    private fun tvViewMode(): Int = (Cfg.str("tv_music_view", "0").toIntOrNull() ?: 0).coerceIn(0, 2)
    /** (v2377) تلفزيون: ترتيب تركيز ثابت لأزرار المشغّل — الريموت يمين/شمال بين الأزرار، و↓ ما يضيّعش التركيز */
    /** (v2377) تلفزيون: قايمة الأغاني الحالية — تتحدّث لما القايمة أو الأغنية تتغيّر */
    private fun tvSongs(col: LinearLayout) {
        val q = MusicEngine.queue
        val sig = q.joinToString("|") { it.uri } + "#" + MusicEngine.idx
        if (sig == tvListSig) return
        tvListSig = sig
        try { col.removeAllViews() } catch (_: Throwable) {}
        if (q.isEmpty()) { col.addView(ui.text("مفيش قايمة", 12f, th.muted).apply { setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8)) }); return }
        val d = act.resources.displayMetrics.density
        q.forEachIndexed { i, t ->
            val cur = i == MusicEngine.idx
            val row = ui.text((if (cur) "▶ " else "") + t.title, 12.5f, if (cur) th.primary else th.text, cur).apply {
                setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(ui.dp(12), ui.dp(9), ui.dp(12), ui.dp(9))
                background = ui.box(if (cur) Glass.alpha(th.primary, 0x33) else 0x14808080, if (cur) th.primary else th.border, 10)
                isFocusable = true; isClickable = true
                setOnClickListener { try { MusicEngine.play(act, q, i) } catch (e: Throwable) { LogStore.err("MusicUi:tvSongs", e) } }
            }
            TvFocus.selfRing(row, th.primary, d)
            row.id = View.generateViewId()
            col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(4) })
        }
    }

    /** (v2408) فتح/قفل لوحة الطابور — والتركيز بيرجع لزرار الفتح، والموسيقى ما بتتأثرش */
    private fun tvQueueToggle(anchor: View?) {
        val p = tvQueuePanel ?: return
        val open = p.visibility != View.VISIBLE
        p.visibility = if (open) View.VISIBLE else View.GONE
        if (open) {
            tvListSig = ""
            tvListCol?.let { tvSongs(it) }
            p.post { try { (tvListCol?.getChildAt(MusicEngine.idx.coerceAtLeast(0)) ?: tvListCol?.getChildAt(0) ?: p).requestFocus() } catch (_: Throwable) {} }
        } else {
            p.post { try { anchor?.requestFocus() } catch (_: Throwable) {} }
        }
    }

    private fun tvFocusGraph() {
        if (!tvMode) return
        // (v2377) الغلاف نفسه هدف تركيز: OK عليه = تشغيل/إيقاف، والشمال/اليمين يودّي على القايمة
        try {
            orb.isFocusable = true
            if (orb.id == View.NO_ID) orb.id = View.generateViewId()
            TvFocus.selfRing(orb, th.primary, act.resources.displayMetrics.density)
            orb.setOnKeyListener { _, k, e ->
                if (e.action == android.view.KeyEvent.ACTION_DOWN && (k == android.view.KeyEvent.KEYCODE_DPAD_CENTER || k == android.view.KeyEvent.KEYCODE_ENTER)) { toggle(); true } else false
            }
        } catch (_: Throwable) {}
        val ctl = fullCtl ?: return
        try {
            val d = act.resources.displayMetrics.density
            val chain = ArrayList<View>()
            for (i in 0 until ctl.childCount) {
                val v = ctl.getChildAt(i) ?: continue
                if (v.visibility != View.VISIBLE) continue
                if (v.id == View.NO_ID) v.id = View.generateViewId()
                v.isFocusable = true
                v.isClickable = true
                TvFocus.selfRing(v, th.primary, d)   // حلقة تركيز تبان — قبل كده الأزرار المرسومة بإيد مكانت بتورّي التركيز
                chain.add(v)
            }
            for (i in chain.indices) {
                val v = chain[i]
                if (i > 0) v.nextFocusLeftId = chain[i - 1].id
                if (i < chain.size - 1) v.nextFocusRightId = chain[i + 1].id
                v.nextFocusDownId = v.id   // مفيش حاجة تحت: التركيز يفضل مكانه بدل ما يضيع
            }
            seekBar.isFocusable = false   // السلايدر مش هدف ريموت
        } catch (e: Throwable) { LogStore.err("MusicUi:tvFocus", e) }
    }
    private fun applyTvView() {
        if (!tvMode) return
        val m = tvViewMode()
        tvViewBtn?.text = tvViewNames[m]
        orb.visibility = if (m == 1) View.INVISIBLE else View.VISIBLE
        lyrPanel.visibility = if (m == 2) View.GONE else View.VISIBLE
        (lyrPanel.layoutParams as? LinearLayout.LayoutParams)?.let { it.weight = if (m == 1) 3f else 2f; lyrPanel.layoutParams = it }
    }
    /** غلاف الأغنية اللي جنب الحالية لما القايمة على الموبايل (مش على التلفزيون) */
    private fun tvqArt(title: String): Bitmap? {
        if (title.isBlank()) return null
        val k = "tvq:" + title
        artCache.get(k)?.let { return it }
        if (artLoading.add(k)) Thread {
            val b = try { Poster.fetchSync(act, title, "") } catch (_: Throwable) { null }
                ?: try { TrackMeta.letterBitmap(title, 256, 0xFF1A1A1A.toInt(), 0xFFE6D8C5.toInt()) } catch (_: Throwable) { null }
            act.runOnUiThread { artLoading.remove(k); if (b != null && !act.isDestroyed && !act.isFinishing) { artCache.put(k, b); refreshArts() } }
        }.apply { isDaemon = true }.start()
        return null
    }
    private fun buildFull() {
        full.background = bg
        orb.vertical = tvMode
        if (Design.isNew()) full.addView(artBg, 0, FrameLayout.LayoutParams(-1, -1))
        full.setPadding(0, ui.dp(6), 0, ui.dp(14))
        // شريط علوي: ⌄ · مقبض · ⋮
        val top = FrameLayout(act)
        top.addView(GlyphBtn(act, "chev", 24).apply { setOnClickListener { hideFull() } }, FrameLayout.LayoutParams(ui.dp(56), ui.dp(48), Gravity.START or Gravity.CENTER_VERTICAL))
        top.addView(View(act).apply { background = ui.box(0x59FFFFFF, Color.TRANSPARENT, 3) }, FrameLayout.LayoutParams(ui.dp(40), ui.dp(5), Gravity.CENTER))
        val dots = GlyphBtn(act, "dots", 24).apply { setOnClickListener { v -> menu(v) } }
        top.addView(dots, FrameLayout.LayoutParams(ui.dp(56), ui.dp(48), Gravity.END or Gravity.CENTER_VERTICAL))
        // (v339) ⬇ تحميل الصوت — بيظهر بس لو الأغنية الحالية صوت فيديو يوتيوب
        ytDlBtn = ui.text("⬇", 20f, Color.WHITE).apply { gravity = Gravity.CENTER; visibility = View.GONE
            setOnClickListener { YtAudio.itemOf(MusicEngine.current)?.let { onYtDownload?.invoke(it) } ?: quiet("التحميل متاح لصوت يوتيوب بس", 1600L) } }
        top.addView(ytDlBtn, FrameLayout.LayoutParams(ui.dp(56), ui.dp(48), Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = ui.dp(112) })
        attachSwipeDown(top)

        liveReset(); liveStatus.visibility = View.GONE

        // الدايرة
        orb.onToggle = { toggle() }
        orb.onStep = { d -> userStep(d) }
        orb.onSeek = { f -> val r = remoteTv(); if (r != null) TvMiniBar.tvMusic("seekto", (r.dur * f).toLong()) else if (MusicEngine.durMs > 0) MusicEngine.seekTo((MusicEngine.durMs.toLong() * f).toInt()) }
        orb.seekLabel = { f -> VideoLib.fmtDur((MusicEngine.durMs.toLong() * f).toLong()) }

        // الأزرار
        val ctl = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(ui.dp(14), 0, ui.dp(14), 0) }
        fullCtl = ctl
        bShuffle.setOnClickListener { val on = MusicEngine.toggleShuffle(); paintMode(); quiet(if (on) "🔀 العشوائي شغّال" else "➡️ العشوائي اتقفل", 1300L) }
        bRepeat.setOnClickListener { cycleMode() }
        bPrev.setOnClickListener { if (MusicEngine.current != null || remoteTv() != null) orb.commit(-1) }
        bNext.setOnClickListener { if (MusicEngine.current != null || remoteTv() != null) orb.commit(1) }
        bPlay.setOnClickListener { toggle() }
        val tvNeo = tvMode   // (v2357) التلفزيون نيو: النوم والشكل والقايمة في نفس صف التشغيل
        fun side(v: View) = ctl.addView(v, LinearLayout.LayoutParams(0, ui.dp(40), 1.6f).apply { marginStart = ui.dp(4); marginEnd = ui.dp(4) })
        if (tvMode) {   // (v2396) أزرار علي بس: خروج · خلفية · القوايم · … · السرعة · كلمات/غلاف
            side(toolPill("✕ خروج") { try { MusicEngine.stopAll(); MusicService.stop(act) } catch (e: Throwable) { LogStore.err("MusicUi:tvExit", e) }; hideFull() })
            side(toolPill("🎧 خلفية") { hideFull() })
            val qb = toolPill("📃 الطابور") { }
            qb.setOnClickListener { tvQueueToggle(qb) }   // (v2408) لوحة الطابور بنص الشاشة، والقفل بيرجّع التركيز هنا
            side(qb)
        }
        ctl.addView(bShuffle, LinearLayout.LayoutParams(0, ui.dp(52), 1f))
        ctl.addView(bPrev, LinearLayout.LayoutParams(0, ui.dp(52), 1f))
        ctl.addView(bPlay, LinearLayout.LayoutParams(0, ui.dp(58), 1.3f))
        ctl.addView(bNext, LinearLayout.LayoutParams(0, ui.dp(52), 1f))
        ctl.addView(bRepeat, LinearLayout.LayoutParams(0, ui.dp(52), 1f))
        if (tvMode) {
            bSpeed.setOnClickListener {
                val v = MusicEngine.speed; val nx = if (v < 2f) 2f else if (v < 3f) 3f else if (v < 4f) 4f else 1f
                MusicEngine.setSpeed(nx); lastToolSig = ""; paintTools()
            }
            side(bSpeed)
            val lb = toolPill("📝 كلمات") { toggleLyrics() }
            tvLyrBtn = lb; side(lb)
        }

        inner.clipChildren = false; middle.clipChildren = false
        // الترتيب: [الكلمات] [الدايرة] [اسم الأغنية] — والوسط (inner) بيتغطى بصفحة الكلمات الكاملة لما تتفتح
        inner.addView(orb, LinearLayout.LayoutParams(-1, 0, 1f))
        // اسم الأغنية والفنان + زرار إظهار الكلمات جنبهم
        val titleCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(fTitle, LinearLayout.LayoutParams(-1, -2)); titleCol.addView(fArtist, LinearLayout.LayoutParams(-1, -2)); titleCol.addView(idState, LinearLayout.LayoutParams(-1, -2))
        val titleRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(ui.dp(18), 0, ui.dp(14), 0) }
        titleRow.addView(titleCol, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = ui.dp(8) })
        val rightCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        if (!tvMode) rightCol.addView(errBtn, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = ui.dp(4) })   // (v2406 — طلب علي) التلفزيون: مفيش زرار «الإبلاغ عن خطأ» الأحمر
        if (!tvMode) rightCol.addView(lyrBtn, LinearLayout.LayoutParams(-2, -2))   // (v2378) التلفزيون: مفيش زرار كلمات
        titleRow.addView(rightCol, LinearLayout.LayoutParams(-2, -2))
        // (v241) اسم الأغنية + زرار الكلمات + أدوات (نوم/سرعة/التالي) في عمود، وسلايدر الصوت الطولي جنب زرار الكلمات على اليمين
        val infoCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        infoCol.addView(titleRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(2); bottomMargin = ui.dp(2) })
        val toolsRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), 0, ui.dp(12), 0) }
        for (p in (if (tvNeo) emptyList<View>() else listOf<View>(bSleep, bSpeed, bQueue))) toolsRow.addView(p, LinearLayout.LayoutParams(0, ui.dp(30), 1f).apply { marginStart = ui.dp(3); marginEnd = ui.dp(3) })
        infoCol.addView(toolsRow, LinearLayout.LayoutParams(-1, ui.dp(34)).apply { topMargin = ui.dp(2) })
        // (v302) سلايدر الصوت اتشال: الصوت بزراري الفوليوم (0–200%)
        val infoRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        infoRow.addView(infoCol, LinearLayout.LayoutParams(0, -2, 1f))
        inner.addView(infoRow, LinearLayout.LayoutParams(-1, -2))
        // (v198) شريط تقدّم طولي: الوقت الحالي · السلايدر (أول الأغنية وآخرها) · المدة الكلية
        val seekRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(ui.dp(10), 0, ui.dp(10), 0) }
        seekRow.addView(tCur, LinearLayout.LayoutParams(ui.dp(44), -2))
        seekRow.addView(seekBar, LinearLayout.LayoutParams(0, ui.dp(34), 1f))
        seekRow.addView(tTot, LinearLayout.LayoutParams(ui.dp(44), -2))
        if (!tvMode) inner.addView(seekRow, LinearLayout.LayoutParams(-1, ui.dp(34)))   // (v2310) التلفزيون: الشريط سطر لوحده تحت
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser && MusicEngine.durMs > 0) tCur.text = VideoLib.fmtDur((MusicEngine.durMs.toLong() * p / 1000L))
            }
            override fun onStartTrackingTouch(sb: SeekBar?) { seeking = true }
            override fun onStopTrackingTouch(sb: SeekBar?) {
                seeking = false
                val d = MusicEngine.durMs
                val r = remoteTv()
                if (r != null) TvMiniBar.tvMusic("seekto", r.dur * (sb?.progress ?: 0) / 1000L)
                else if (d > 0) MusicEngine.seekTo((d.toLong() * (sb?.progress ?: 0) / 1000L).toInt())
            }
        })
        buildLyricsPanel(); lyrPanel.visibility = View.GONE
        if (tvMode) {   // (v2396) الريموت على الأزرار بس، ومفيش أعمدة (بتهنّج) ولا شريط علوي غير العدّاد
            (lyrPanel as? android.view.ViewGroup)?.descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
            lyrPanel.isFocusable = false; eq.visibility = View.GONE
            for (i in 0 until top.childCount) if (top.getChildAt(i) !== ytDlBtn) top.getChildAt(i).visibility = View.GONE
            val c = ui.text("", 13f, 0xCCFFFFFF.toInt()); tvCount = c
            top.addView(c, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        }
        // الكلمات ورا الدواير: لوحة الكلمات تحت، والدايرة (inner) فوقها
        middle.addView(eq, FrameLayout.LayoutParams(-1, -1))      // (v320) الإيكولايزر أول طبقة: ورا الكلمات وورا الدايرة
        if (tvMode) {
            // (v2377) تلفزيون: الغلاف والتحكم في ناحية، وقايمة الأغاني الحالية في ناحية — الريموت بيتنقّل بينهم
            middle.addView(inner, FrameLayout.LayoutParams(-1, -1))
            // (v2408) لوحة الطابور: نص الشاشة تقريبًا، خلفية زجاج، مقفولة افتراضيًا — الموسيقى ما بتتوقفش وهي بتتفتح
            val panel = FrameLayout(act).apply {
                visibility = View.GONE
                background = ui.box(Glass.alpha(th.card, 0xE6), th.border, 18)
                isClickable = true
                clipChildren = false
            }
            val listCol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(10)) }
            val sv = ScrollView(act).apply { isVerticalScrollBarEnabled = false; addView(listCol) }
            panel.addView(ui.text("📃 الطابور", 13f, th.text, true).apply { setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6)) }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP))
            panel.addView(sv, FrameLayout.LayoutParams(-1, -1).apply { topMargin = ui.dp(34) })
            tvQueuePanel = panel
            tvListCol = listCol
            val pw = (act.resources.displayMetrics.widthPixels * 0.46f).toInt()
            middle.addView(panel, FrameLayout.LayoutParams(pw, -1, Gravity.END).apply { topMargin = ui.dp(4); bottomMargin = ui.dp(4); marginEnd = ui.dp(8) })
            middle.addView(lyrPanel, FrameLayout.LayoutParams(-1, -1))   // (v2385) «📝 كلمات» لسه فوق
            tvSongs(listCol)
        } else { middle.addView(lyrPanel, FrameLayout.LayoutParams(-1, -1)); middle.addView(inner, FrameLayout.LayoutParams(-1, -1)) }
        if (!tvMode) middle.addView(topTv, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { topMargin = ui.dp(10) })   // (v333) سطر الكلمات الحيّ فوق الدايرة
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        fullCol = col
        col.addView(top, LinearLayout.LayoutParams(-1, ui.dp(if (tvMode) 44 else 56)))
        // (v2383) زرار «تشغيل على التلفزيون»: الأغنية الشغالة والقايمة كلها
        if (!tvMode) col.addView(ui.button("📺 تشغيل على التلفزيون") { if (TvMiniBar.tvNow() != null) backToPhone() else sendQueueToTv() }.also { tvSwitch = it }, LinearLayout.LayoutParams(-2, ui.dp(44)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(middle, LinearLayout.LayoutParams(-1, 0, 1f))
        // (v2310) التلفزيون: شريط التقدّم بعرض الشاشة تحت اسم الأغنية والمغني — كان بيغطّيهم
        if (tvMode) col.addView(seekRow, LinearLayout.LayoutParams(-1, ui.dp(34)).apply { marginStart = ui.dp(32); marginEnd = ui.dp(32); topMargin = ui.dp(6) })
        col.addView(ctl, LinearLayout.LayoutParams(-1, ui.dp(60)).apply { bottomMargin = ui.dp(2) })
        full.post { liftFullCtl() }
        full.addView(col, FrameLayout.LayoutParams(-1, -1))
        // (v339) طبقة «بجيب الصوت…»: ⌄ فوق، ودايرة بلودينج في نفس مكان الدواير/الألبوم، واسم الفيديو تحتها
        ytLoadV = FrameLayout(act).apply { visibility = View.GONE; isClickable = true }
        val lcol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val ltop = FrameLayout(act)
        ltop.addView(GlyphBtn(act, "chev", 24).apply { setOnClickListener { hideFull() } }, FrameLayout.LayoutParams(ui.dp(56), ui.dp(48), Gravity.START or Gravity.CENTER_VERTICAL))
        lcol.addView(ltop, LinearLayout.LayoutParams(-1, ui.dp(56)))
        val mid = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val circle = FrameLayout(act).apply { background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x24FFFFFF) } }
        circle.addView(View(act).apply { foreground = ytSpin }, FrameLayout.LayoutParams(ui.dp(96), ui.dp(96), Gravity.CENTER))
        mid.addView(circle, LinearLayout.LayoutParams(ui.dp(230), ui.dp(230)))
        mid.addView(ytLoadTitle, LinearLayout.LayoutParams(-1, -2)); mid.addView(ytLoadSub, LinearLayout.LayoutParams(-1, -2))
        lcol.addView(mid, LinearLayout.LayoutParams(-1, 0, 1f))
        lcol.addView(View(act), LinearLayout.LayoutParams(-1, ui.dp(70)))
        ytLoadV.addView(lcol, FrameLayout.LayoutParams(-1, -1))
        full.addView(ytLoadV, FrameLayout.LayoutParams(-1, -1))
        setBg(bgColor)
    }
    private fun setBg(col: Int) {
        bg.setColors(intArrayOf(col, blend(col, BLACK, 0.55f), blend(col, BLACK, 0.88f), BLACK))
        if (fullOn) onNavTint(navCol(col))
    }
    private fun animateBg(to: Int) {
        bgAnim?.cancel()
        val from = bgColor
        bgAnim = ValueAnimator.ofObject(ArgbEvaluator(), from, to).apply {
            duration = 450L
            addUpdateListener { bgColor = it.animatedValue as Int; setBg(bgColor) }
            start()
        }
    }
    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }
    /** لون الخلفية واللون المميّز للكبسولة من الغلاف الحالي */
    private fun tint(b: Bitmap?) {
        if (tintDone && b === tintBmp) return
        tintDone = true; tintBmp = b
        val col = ArtColor.dominant(b) ?: 0xFF8B6B50.toInt()       // من غير غلاف: بنفسجي زي التصميم
        animateBg(col)
        if (Design.isNew()) try { artBg.setImageBitmap(b); artBg.visibility = if (b != null && android.os.Build.VERSION.SDK_INT >= 31) View.VISIBLE else View.GONE } catch (_: Throwable) {}
        miniFill.setBackgroundColor((col and 0x00FFFFFF) or 0x4A000000)
    }

    // ===== قايمة ⋮ =====
    private fun menu(anchor: View) { moreSheet() }
    /** (v201) «⋮ المزيد»: 3 مجموعات (الكلمات · الأغنية · المشغّل) بدل 11 بند مخلوطين — وكل أمر في مكان واحد بس */
    private fun moreSheet() {
        var dlg: android.app.Dialog? = null
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(2), 0, ui.dp(2), 0) }
        fun head(t: String) { col.addView(ui.text(t, 12.5f, th.muted, true).apply { setPadding(ui.dp(6), ui.dp(10), ui.dp(6), ui.dp(4)) }) }
        fun item(label: String, on: Boolean = false, f: () -> Unit) {
            col.addView(ui.text(label, 14.5f, th.text, on).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START; minHeight = ui.dp(48); setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
                background = ui.box(if (on) Glass.alpha(th.primary, 0x44) else 0x14808080, if (on) BLUE else th.border, 12)
                setOnClickListener { dlg?.dismiss(); f() }
            }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(5) })
        }
        // (v2378) التلفزيون: مفيش أي بند كلمات ولا خطوط — الكلمات على الموبايل بس
        if (!tvMode) {
            head("📝 الكلمات")
            item(if (autoLyr()) "⏹ إيقاف الكلمات التلقائية" else "▶ تشغيل الكلمات التلقائية") {
                Cfg.put("music_auto_lyr", if (autoLyr()) "0" else "1")
                quiet(if (autoLyr()) "🎤 الكلمات هتتجاب تلقائيًا لما تفتح المشغّل" else "🎤 الكلمات مش هتتجاب إلا لما تدوس عليها", 2400L)
            }
            item(if (danceOn()) "💃 إيقاف حركة الكلمات مع الإيقاع" else "💃 تشغيل حركة الكلمات مع الإيقاع") {
                Cfg.put("lyr_dance", if (danceOn()) "0" else "1"); danceReset()
                quiet(if (danceOn()) "💃 الكلمات هترقص مع إيقاع الأغنية" else "الكلمات هتثبت", 2200L)
            }
        }
        head("🎵 الأغنية")
        YtAudio.itemOf(MusicEngine.current)?.let { yi -> item("⬇ تحميل الصوت (من يوتيوب)") { onYtDownload?.invoke(yi) } }
        MusicEngine.current?.let { t ->
            if (!YtAudio.isRemote(t.uri)) {
                val v = MusicScan.items?.firstOrNull { it.uri == t.uri }
                item("➕ ضيف لقايمة تشغيل") { addToPlaylist(t) }
                if (v != null) {
                    item("📤 مشاركة") { lib.onShare?.invoke(v) }
                    item("🗑 حذف من الجهاز") { lib.onDelete?.invoke(v) }
                }
            }
        }
        dlg = ui.sheet(act, "⋮ المزيد", listOf<View>(col)); dlg.show()
    }
    private val repeatNames = arrayOf("➡️ تشغيل بالترتيب (من غير تكرار)", "🔁 تكرار الكل", "🔂 تكرار الأغنية دي")
    private fun cycleMode() {
        val m = MusicEngine.cycleMode(); paintMode()
        quiet(repeatNames[m], 1400L)
    }
    private fun paintMode() {
        bShuffle.set("shuffle", if (MusicEngine.shuffle) BLUE else OFF)
        val m = MusicEngine.mode
        bRepeat.set(if (m == 2) "repeat1" else "repeat", if (m == 0) OFF else BLUE)
    }
    /** (v1327) بيرفع صف أزرار التشغيل فوق الشريط الزجاجي العايم مسافة صغيرة (بطلب علي: أي زرار مستخبي ورا الشريط يترفع، مش لأعلى الشاشة) */
    private fun liftFullCtl() {
        val c = fullCtl ?: return
        val lp = c.layoutParams as? LinearLayout.LayoutParams ?: return
        // (بند F) كان: 8dp + ارتفاع شريط التنقل كامل (بيطلع ~98dp على الجهاز) فالصف كان بيقف عالي ويسيب فراغ.
        //   دلوقتي: نفس الحساب بس بسقف 64dp — الصف ينزل تحت ويقرب من شريط التقدّم، ولسه فوق شريط التنقل.
        val m = minOf(ui.dp(8) + (try { MtFloat.barTop(act) } catch (_: Throwable) { 0 }), ui.dp(64))
        if (lp.bottomMargin != m) { lp.bottomMargin = m; c.layoutParams = lp }
    }

    fun showFull() {
        if (MusicEngine.current == null && remoteTv() == null) return   // (v2397) الأغنية على التلفزيون: المشغّل بيفتح كتحكم فيها
        fullOn = true; full.visibility = View.VISIBLE; onNavTint(navCol(bgColor)); onFullToggle?.invoke(true)   // (v1309)
        full.post { liftFullCtl() }   // (v1327) الأزرار بتترفع فوق الشريط كل مرة يتفتح فيها المشغّل
        if (!tvMode && !canEq() && Cfg.str("eq_asked", "") != "1") {
            Cfg.put("eq_asked", "1"); quiet("📊 المؤثر الموسيقي محتاج إذن «تسجيل الصوت» (للتحليل بس، مفيش تسجيل)", 3200L); askEq()
        }
        if (tvMode) tvFocusGraph()   // (v2377) تركيز الريموت — التلفزيون مفيش فيه كلمات (v2378)
        if (tvMode) { full.post { try { bPlay.requestFocus() } catch (_: Throwable) {} } }
        paint(); refreshNow(); lastToolSig = ""; paintTools()
        if (MusicEngine.current == null) { refreshArts(); paintRemote() }
        if (MusicEngine.current?.let { autoBusy.contains(it.id) } == true) { bigMsg("🔎 بتعرّف على الأغنية الأول… وبعدها الغلاف والكلمات"); setStatus("🔎 المفاتيح بتسمع أجزاء مختلفة من الأغنية") } else if (!tvMode) loadLyrics(manual = false)   // (v2378) التلفزيون: مفيش كلمات ولا طلب مفاتيح لليوتيوب
        MusicEngine.current?.let { cur -> if (!tvMode && pendingNoKeys == cur.id) { pendingNoKeys = -1L; noKeysDialog(cur) } }   // (v294) كنا مستنيين تفتح المشغّل عشان نسألك عن المفتاح/الاسم
    }
    /** (v339) يفتح المشغّل الكامل فورًا بلودينج مكان الألبوم — لحد ما رابط صوت يوتيوب يتجاب (endYtLoading + showFull بعدها) */
    fun showYtLoading(title: String, channel: String) {
        ytLoading = true
        ytLoadTitle.text = title; LoadUi.set(ytLoadSub, channel.ifBlank { "يوتيوب" } + " · ⏳ بجيب الصوت…")
        fullCol.visibility = View.INVISIBLE; ytLoadV.visibility = View.VISIBLE; ytSpin.start()
        fullOn = true; full.visibility = View.VISIBLE; onNavTint(navCol(bgColor)); onFullToggle?.invoke(true)   // (v1309)
    }
    fun endYtLoading() {
        if (!ytLoading) return
        ytLoading = false; ytSpin.stop(); ytLoadV.visibility = View.GONE; fullCol.visibility = View.VISIBLE
    }
    /** يقفل المشغّل الكامل من بره (مثلًا لو جلب الصوت فشل) */
    fun closeFull() { if (fullOn) hideFull() }
    /** (v2180) الخروج من الصفحة: المشغّل الكامل بيتصغّر من غير ما يرجّع لأي تبويب، والأغنية مكمّلة */
    fun collapseFull() {
        if (!fullOn || ytLoading) return
        val c = onFullClosed; onFullClosed = null
        try { hideFull() } finally { onFullClosed = c }
    }
    private fun hideFull() {
        val wasLoading = ytLoading
        if (wasLoading) endYtLoading()
        autoOpenFor = ""; snapLyrReset(); topHide(); eq.release(); fullOn = false; full.visibility = View.GONE; onNavTint(null); onFullToggle?.invoke(false)   // (v1309)
        if (wasLoading) onLoadCancel?.invoke()
        onFullClosed?.invoke()
    }
    /** الاسم المعروض: الاسم اللي اتحفظ من التعرف لو موجود، وإلا بيانات الملف */
    // (v1309) تنضيف تاجات ملفات التحميل: «- Vocal» وأشباهها + جملة/سطر كلمات متحطوط في خانة المغني
    private fun cleanTagTitle(raw: String, uri: String): String {
        var s = raw.trim()
        s = s.replace(Regex("(?i)\\s*[-–—_]\\s*(vocal|vocals|karaoke|instrumental|audio|official)\\s*$"), "").trim()
        s = s.replace(Regex("(?i)^(vocal|vocals|karaoke|instrumental)\\s*[-–—_]\\s*"), "").trim()
        if (s.length < 2 || s.all { it == '-' || it == '–' || it == '—' || it == '_' || it == ' ' }) {
            val fn = try { Uri.parse(uri).lastPathSegment ?: "" } catch (_: Throwable) { "" }
            s = fn.substringAfterLast('/').substringBeforeLast('.').trim()
        }
        return s
    }
    private fun cleanTagArtist(raw: String): String {
        val s = raw.trim()
        if (s.isEmpty()) return ""
        if (s.length > 40) return ""   // جملة طويلة (سطر كلمات مثلًا) مش اسم مغني
        if (s.contains('،') || s.contains('…') || s.count { it == ' ' } > 5) return ""
        return s
    }

    private fun nameOf(t: Track): Pair<String, String> {
        val o = SongId.override(t.id)
        // (v298) اسم الموقع في التاج (Albumaty.Com…) مش اسم مغني — لو مفيش مغني متعرّف عليه نسيب الخانة فاضية بدل ما نعرض الموقع
        val tagArtist = cleanTagArtist(if (SongId.looksLikeSite(t.artist)) "" else t.artist)   // (v1309) + تنضيف الجمل
        val pt = FastId.partial[t.id]   // (v314) اللي اتعرف لحد دلوقتي أثناء التعرّف السريع (المغني أول ما يوصل)
        return (o?.first?.ifBlank { null } ?: pt?.first?.ifBlank { null } ?: cleanTagTitle(t.title, t.uri)) to (o?.second?.ifBlank { null } ?: pt?.second?.ifBlank { null } ?: tagArtist)
    }

    // ===== الأغلفة =====
    /** غلاف المدمج في الملف، وإلا من الإنترنت (iTunes ← Deezer ← MusicBrainz/Cover Art Archive ← صورة المغني) */
    /** (v300) غلاف الملف نفسه (مدمج أو من فهرس الموبايل). [force] = حتى لو الغلاف المدمج اتعلّم «غلط» */
    private fun localArt(t: Track, force: Boolean): Bitmap? {
        var bmp: Bitmap? = null
        if (YtAudio.isRemote(t.uri)) return null   // (v337) ستريم يوتيوب: مفيش غلاف مدمج
        val blocked = !force && Cfg.str("noemb_${t.id}", "").isNotEmpty()
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(act, Uri.parse(t.uri))
            val b = if (!blocked) r.embeddedPicture else null
            if (b != null) {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(b, 0, b.size, o)
                var ss = 1; while (o.outWidth / ss > 900 || o.outHeight / ss > 900) ss *= 2
                bmp = BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = ss })
            }
        } catch (_: Throwable) {} finally { try { r.release() } catch (_: Throwable) {} }
        // (v268) غلاف الألبوم اللي الموبايل نفسه مفهرسه (MediaStore: مدمج أو cover.jpg/folder.jpg في فولدر الأغنية) — أوفلاين، قبل أي نت
        if (bmp == null && android.os.Build.VERSION.SDK_INT >= 29 && !blocked) {
            try { bmp = act.contentResolver.loadThumbnail(Uri.parse(t.uri), android.util.Size(600, 600), null) } catch (_: Throwable) {}
        }
        return bmp
    }
    /**
     * noemb_<id>: "" = غلاف الملف الأول · "1" = «البوستر غلط» (غلاف الملف مرفوض نهائيًا) ·
     * "2" = (v300) الاسم اتصحّح: النت الأول بالاسم الجديد (الأصلي + الإنجليزي)، وغلاف الملف احتياطي بس لو النت ملقاش حاجة
     */
    private fun fetchArt(t: Track, online: Boolean = true): Bitmap? {
        TvAudio.arts[t.uri]?.let { url ->   // (v2377) التلفزيون: غلاف الموبايل له الأولوية
            try {
                val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 4000; c.readTimeout = 8000
                try { c.inputStream.use { BitmapFactory.decodeStream(it) } } finally { c.disconnect() }
            } catch (_: Throwable) { null }?.let { return it }
        }
        // (v2402) نسجّل مصدر الغلاف مرة واحدة لكل أغنية: مشغّل/محفوظ/محلي/أونلاين — عشان الغلاف الغلط يبان سببه من اللوج
        val flag = Cfg.str("noemb_${t.id}", "")
        // (v2397) الغلاف اللي اتجاب قبل كده محفوظ بمعرّف الأغنية: بنستعمله من غير نت، إلا لو الاسم اتغيّر
        val saved = Thumbs.trackArtPath(act, t.id)?.let { try { BitmapFactory.decodeFile(it) } catch (_: Throwable) { null } }
        if (saved != null && Cfg.str("artold_${t.id}", "") != "1") { LogStore.add("🎵 غلاف «" + t.title.take(40) + "»: محفوظ"); return saved }
        var bmp: Bitmap? = if (flag == "2") null else localArt(t, false)
        if (bmp == null && online) { val n = nameOf(t); Poster.albumHint(n.first, n.second, SongId.albumOf(t.id)); bmp = Poster.fetchSync(act, n.first, n.second, SongId.alt(t.id)) }   // (v293) أونلاين بعد ما الاسم يتحدد
        if (bmp == null && online && flag == "2") bmp = localArt(t, true)
        if (bmp == null && online && YtAudio.isRemote(t.uri)) bmp = YtAudio.thumb(t)   // (v337) احتياطي: صورة فيديو يوتيوب
        if (bmp != null && online) Cfg.put("artold_${t.id}", "")
        try { LogStore.add("🎵 غلاف «" + t.title.take(40) + "»: " + (if (bmp != null) "أونلاين/ملف" else if (saved != null) "قديم" else "مفيش")) } catch (_: Throwable) {}
        return bmp ?: saved   // مفيش جديد؟ نسيب القديم بدل ما يختفي
    }
    private fun ensureArt(t: Track?) {
        if (t == null) return
        val k = t.uri
        val pushed = TvAudio.arts[k]
        if (pushed != null && artFrom[k] != pushed && k !in artLoading) { artFrom[k] = pushed; artCache.remove(k); artNone.remove(k); tintDone = false }
        if (artCache.get(k) != null || k in artNone || !artLoading.add(k)) return
        val online = !autoBusy.contains(t.id) && !MusicScan.isRec(t)
        Thread {
            var b = try { fetchArt(t, online) } catch (_: Throwable) { null }
            var gotMeta = false
            if (!MusicScan.isRec(t) && (b == null || t.artist.isBlank())) {   // (v1855) مفيش غلاف بالاسم القديم: نفس مصدر الكلمات (فنان/ألبوم) + غلاف من Deezer/iTunes
                try {
                    val nm = nameOf(t)
                    val m = TrackMeta.load(act, t, nm.first, nm.second)
                    if (m != null) { metaNow[t.id] = m; gotMeta = true }
                    if (b == null) b = TrackMeta.coverBitmap(act, t)
                } catch (_: Throwable) {}
            }
            if (b != null) try { FaceFocus.compute(b) } catch (_: Throwable) {}
            if (b != null) try { Thumbs.saveTrackArt(act, t.id, b, t.uri) } catch (_: Throwable) {}   // نفس الغلاف يظهر في صف الأغنية بالقايمة
            if (b != null) try { pushTvArt(t) } catch (_: Throwable) {}   // (v2414 — طلب علي #5) الغلاف اللي لسه اتجاب يروح للتلفزيون فورًا
            act.runOnUiThread {
                if (gotMeta) try { refreshNow() } catch (_: Throwable) {}
                artLoading.remove(k)
                if (act.isDestroyed || act.isFinishing) return@runOnUiThread
                if (b != null) artCache.put(k, b) else if (online) artNone.add(k)
                refreshArts()
            }
        }.apply { isDaemon = true }.start()
    }
    /** (v2414 — طلب علي #5) التلفزيون شغّال على الأغنية دي: نبعته الغلاف اللي اتجاب دلوقتي (مش نسيب غلاف الأغنية اللي قبلها) */
    private fun pushTvArt(t: Track) {
        if (RemoteClient.state != RemoteClient.St.CONNECTED) return
        if (!CastCache.isCast(t.uri)) return
        val p = Thumbs.trackArtPath(act, t.id) ?: return
        val url = CastServer.publishMore(act.applicationContext, p) ?: return
        Thread { try { RemoteClient.postJson("/music", org.json.JSONObject().put("a", "art").put("u", t.uri).put("art", url)) } catch (_: Throwable) {} }.also { it.isDaemon = true }.start()
    }
    private val artPrefetchOn = java.util.concurrent.atomic.AtomicBoolean(false)
    /** يجيب أغلفة كل الأغاني اللي لسه مالهاش غلاف محفوظ (بنفس مسار الميني بلاير) في الخلفية: Wi‑Fi بس، طلب كل نص ثانية، ويقف لو الشاشة اتقفلت.
     *  الأغلفة بتتحفظ في filesDir/trackart (بتفضل بعد تحديث التطبيق)، والأغاني الجديدة بتتجاب في أول مرة تتفتح فيها الموسيقى بعد الإضافة. */
    private fun prefetchArts() {
        if (!artPrefetchOn.compareAndSet(false, true)) return
        Thread {
            try {
                val cm = act.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                for (t in allTracks().toList()) {
                    if (act.isDestroyed || act.isFinishing) break
                    if (cm == null || cm.isActiveNetworkMetered || cm.activeNetwork == null) break   // داتا موبايل أو مفيش نت: نوقف ونحاول تاني في التحميل الجاي
                    if (YtAudio.isRemote(t.uri) || MusicScan.isRec(t) || Thumbs.hasTrackArt(act, t.id)) continue
                    val b = try { fetchArt(t, true) } catch (_: Throwable) { null }
                    if (b != null) Thumbs.saveTrackArt(act, t.id, b, t.uri)
                    try { Thread.sleep(500L) } catch (_: InterruptedException) { break }
                }
            } catch (e: Throwable) { LogStore.err("Music:prefetchArts", e) }
            finally { artPrefetchOn.set(false) }
        }.apply { isDaemon = true }.start()
    }
    private fun forgetArt(t: Track) { artCache.remove(t.uri); artNone.remove(t.uri); tintDone = false }
    var onArt: (() -> Unit)? = null
    private fun refreshArts() {
        val cur = MusicEngine.current
        val pv = MusicEngine.neighbor(-1); val nx = MusicEngine.neighbor(1)
        ensureArt(cur)
        // (v316) أغلفة الأغاني المجاورة (للكاروسيل) بتتجاب بعد ما غلاف الأغنية الحالية يخلص (اتجاب أو اتأكد إنه مفيش) — عشان ما تزاحمش الغلاف والكلمات على النت
        if (fullOn && cur != null && (artCache.get(cur.uri) != null || cur.uri in artNone)) { ensureArt(pv); ensureArt(nx) }
        val cb = if (cur != null) artCache.get(cur.uri) else remoteTv()?.let { tvqArt(it.title) }
        if (tvMode && TvAudio.remote()) orb.setArts(tvqArt(TvAudio.prev), cb, tvqArt(TvAudio.next), TvAudio.prev.isNotBlank(), TvAudio.next.isNotBlank())
        else orb.setArts(pv?.let { artCache.get(it.uri) }, cb, nx?.let { artCache.get(it.uri) }, pv != null, nx != null)
        if (tvMode) {
            val far = !TvAudio.remote() && !MusicEngine.shuffle && MusicEngine.queue.size >= 5
            val p2 = if (far) MusicEngine.neighbor(-2) else null; val n2 = if (far) MusicEngine.neighbor(2) else null
            if (fullOn) { ensureArt(p2); ensureArt(n2) }
            orb.setFar(p2?.let { artCache.get(it.uri) }, n2?.let { artCache.get(it.uri) }, p2 != null, n2 != null)
        }
        if (cb == null) try { miniArt.setImageBitmap(TrackMeta.letterBitmap(cur?.title ?: "♪", ui.dp(48).coerceAtLeast(24), 0xFF1A1A1A.toInt(), 0xFFE6D8C5.toInt())) } catch (_: Throwable) {} else miniArt.setImageBitmap(cb)
        tint(cb)
        onArt?.invoke()
    }

    // ===== التشغيل =====
    /** دوسة على أغنية: طابور التشغيل = القايمة المعروضة بترتيبها (فولدر/بحث/كل الأغاني) */
    private fun playFrom(v: VideoItem) {
        val q = lib.shownVideos().ifEmpty { listOf(v) }
        val tracks = q.mapNotNull { MusicScan.trackFor(it) }
        val i = tracks.indexOfFirst { it.id == v.id }
        if (i < 0) { errNote("الأغنية دي مش موجودة في الفحص — دوس 🔄"); return }
        playOrTv(v.title, q, i) { MusicEngine.play(act, tracks, i); showFull() }
    }
    // (v2386 — طلب علي) الأغنية على التلفزيون ← نفس المشغّل بيتحكم فيها، وزرار يرجّعها للموبايل
    private var tvSwitch: TextView? = null
    private var wasRemote = false
    private fun remoteTv(): TvMiniBar.TvNow? = if (tvMode) null else TvMiniBar.tvNow()
    private fun backToPhone() {
        val r = TvMiniBar.tvNow() ?: return
        if (r.playing) TvMiniBar.tvMusic("toggle")
        val q = MusicEngine.queue
        val i = q.indexOfFirst { it.title == r.title }.let { if (it >= 0) it else q.indexOfFirst { t -> t.uri == MusicEngine.current?.uri } }
        if (i >= 0) MusicEngine.play(act, q, i, startMs = r.pos.toInt())
    }
    private fun paintRemote() {
        val r = remoteTv()
        if (r == null) {
            if (wasRemote) { wasRemote = false; tvSwitch?.text = "📺 تشغيل على التلفزيون"; curUri = null; refreshNow(); paint() }
            return
        }
        wasRemote = true
        tvSwitch?.text = "📱 شغّل على الموبايل"
        if (fTitle.text.toString() != r.title) { fTitle.text = r.title; nowTitle.text = r.title; fArtist.text = "📺 على التلفزيون"; if (MusicEngine.current == null) refreshArts() }
        val g = if (r.playing) "pause" else "play"
        bPlay.set(g); miniPlay.set(g); orb.playing = r.playing; eq.playing = false
        if (r.dur > 0L) {
            val f = r.pos.toFloat() / r.dur
            orb.progress = f; orb.timeText = VideoLib.fmtDur(r.pos)
            if (!seeking) { seekBar.progress = (f * 1000f).toInt().coerceIn(0, 1000); tCur.text = VideoLib.fmtDur(r.pos) }
            tTot.text = VideoLib.fmtDur(r.dur)
        }
    }
    private fun sendQueueToTv() {
        val cur = MusicEngine.current ?: return
        if (RemoteClient.state != RemoteClient.St.CONNECTED) { errNote("وصّل التلفزيون الأول"); return }
        fun local(u: String) = u.startsWith("content:") || u.startsWith("file:") || u.startsWith("/")
        if (!local(cur.uri)) { errNote("دي أغنية من النت — ابعت أغنية من الموبايل"); return }
        val vs = MusicEngine.queue.filter { local(it.uri) }.map { t ->
            VideoItem(t.id, t.uri, t.title, t.folderKey, t.folderName, "", 0L, t.durMs, 0L, 0L, label = t.title, artist = t.artist)
        }
        val i = vs.indexOfFirst { it.uri == cur.uri }
        if (i < 0) return
        fun go(keep: Boolean) { CastServer.keepNext = keep; TvQueue.startAt = MusicEngine.posMs.toLong(); TvQueue.start(act, vs, i, Links.AUDIO) }
        GAlert(act).setTitle("تشغيل على التلفزيون").setMessage("«عرض ونقل» بينسخ الأغاني على التلفزيون وهي شغّالة")
            .setPositiveButton("📺 عرض") { _, _ -> go(false) }
            .setNeutralButton("📥 عرض ونقل") { _, _ -> go(true) }
            .show()
    }
    /** وضع التلفزيون: «تشغّله فين؟» زي الفيديو */
    private fun playOrTv(title: String, vs: List<VideoItem>, i: Int, onPhone: () -> Unit) {
        if (!PlayTarget.enabled() || DeviceUi.isTv(act)) { onPhone(); return }
        PlayTarget.askWhere(act, title, { TvQueue.start(act, vs, i, Links.AUDIO) }, onPhone)
    }
    private fun playFolder(f: FolderItem) {
        val vs = f.videos.sortedWith { a, b -> VideoLib.natural(a.name, b.name) }
        val tracks = vs.mapNotNull { MusicScan.trackFor(it) }
        if (tracks.isEmpty()) return
        playOrTv(f.videos.size.toString() + " أغنية", vs, 0) { MusicEngine.play(act, tracks, 0); showFull() }
    }
    private fun step(d: Int) { MusicEngine.step(d) }
    /** تالي/سابق من الدايرة (سحب أو زرار): بيرجّع true لو الأغنية اتغيّرت فعلًا (السابق بعد 3 ثواني بيرجّع لأول الأغنية بس) */
    private fun userStep(d: Int): Boolean {
        if (remoteTv() != null) { TvMiniBar.tvMusic(if (d > 0) "next" else "prev"); return false }
        val before = MusicEngine.current?.uri
        step(d)
        val a = MusicEngine.current?.uri
        return a != null && a != before
    }
    private fun toggle() { if (remoteTv() != null) TvMiniBar.tvMusic("toggle") else MusicEngine.toggle() }
    private fun paint() {
        val pl = MusicEngine.isPlaying
        val g = if (pl) "pause" else "play"
        bPlay.set(g); miniPlay.set(g); orb.playing = pl; eq.playing = pl
        paintMode()
    }
    private fun paintMini() { miniBar.visibility = if (MusicEngine.current == null || !DeviceUi.isTv(act)) View.GONE else View.VISIBLE; liftMini() }
    /** (v1868 — بطلب علي) الكبسولة الصغيرة بتترفع فوق الكروم العايم (كبسولة فيديوهات/موسيقى + الشريط السفلي) — الرقم من MtFloat.chromeBottom بس.
     *  ولما تكون ظاهرة، هي بتحجز مكانها فوق الكروم فالليستة مش محتاجة حشوة الكروم كلها؛ ولما تكون مختفية الليستة بتاخدها. */
    private fun liftMini() {
        try {
            val chrome = try { MtFloat.chromeBottom(act) } catch (_: Throwable) { 0 }
            val shown = miniBar.visibility == View.VISIBLE
            // الميني بلاير لازق فوق كبسولة الميديا مباشرة (من غير مكان ⚙️ بينهم)، و⚙️ بتطلع فوقه
            val m = ui.dp(8) + chrome
            val lp = miniBar.layoutParams as? FrameLayout.LayoutParams
            if (lp != null && lp.bottomMargin != m) { lp.bottomMargin = m; miniBar.layoutParams = lp }
            lib.bottomInset = if (shown) m + ui.dp(62) + ui.dp(8) else chrome
        } catch (e: Throwable) { LogStore.err("Music:liftMini", e) }
    }
    private fun updateMiniFill(frac: Float) {
        val w = (miniBar.width * frac.coerceIn(0f, 1f)).toInt()
        if (Math.abs(w - miniFillW) < 2) return
        miniFillW = w
        val lp = miniFill.layoutParams as FrameLayout.LayoutParams
        lp.width = w; miniFill.layoutParams = lp
    }
    /** (v1855) اسم الأغنية + سطر «المغني · الألبوم»: من الملف الأول، ولو فاضي من ميتاداتا الأغنية (نفس مصدر الكلمات) */
    private fun dispName(t: Track?): Pair<String, String> {
        if (t == null) return "" to ""
        val nm = nameOf(t)
        val m = metaNow[t.id] ?: try { TrackMeta.cached(act, t) } catch (_: Throwable) { null }
        if (m != null) metaNow[t.id] = m
        val artist = nm.second.ifBlank { m?.artist ?: "" }
        val alb = m?.album ?: ""
        return nm.first to listOf(artist, alb).filter { it.isNotBlank() }.distinct().joinToString(" · ")
    }
    private fun refreshNow() {
        val t = MusicEngine.current
        val nm = t?.let { dispName(it) }
        nowTitle.text = nm?.first ?: ""; nowSub.text = nm?.second ?: ""
        fTitle.text = nm?.first ?: "مفيش حاجة شغّالة"; fArtist.text = nm?.second ?: ""
        orb.initial = (nm?.first ?: "♪").trim().take(1).ifEmpty { "♪" }
        if (::ytDlBtn.isInitialized) ytDlBtn.visibility = if (YtAudio.itemOf(t) != null) View.VISIBLE else View.GONE
        bPrev.visibility = if (YtAudio.itemOf(t) != null) View.GONE else View.VISIBLE   // (v341) صوت يوتيوب: مفيش «سابق»
        if (t?.uri != curUri) {
            curUri = t?.uri
            // (v315) الأغنية اتغيّرت: العملية الجارية على القديمة توقف عند أول فاصل (من غير ما نحرق طلبات)، والجديدة تستنى ثانيتين ونص (لو بتعدّي بسرعة مفيش طلب يتبعت)
            if (curTrackId != -1L && curTrackId != (t?.id ?: -1L)) FastId.abandon(curTrackId)
            curTrackId = t?.id ?: -1L
            if (t != null) {
                artNone.remove(t.uri); tintDone = false; scheduleAutoId(t)
                // (v1855) ميتاداتا الأغنية (فنان/ألبوم/غلاف) بتتجاب في الخلفية أول ما الأغنية تتغيّر — للواجهة والإشعار
                if (metaNow[t.id] == null && !MusicScan.isRec(t)) Thread {
                    try {
                        val nm2 = nameOf(t)
                        val m = TrackMeta.load(act, t, nm2.first, nm2.second)
                        if (m != null) { metaNow[t.id] = m; act.runOnUiThread { try { if (MusicEngine.current?.id == t.id) { refreshNow(); onArt?.invoke() } } catch (_: Throwable) {} } }
                    } catch (_: Throwable) {}
                }.apply { isDaemon = true }.start()
            }
            // (v316) أنيميشن تنقّل: الاسم والمغني يدخلوا بفيد + نزلة خفيفة بدل ما يتبدّلوا فجأة
            if (t != null) for (v in listOf<View>(fTitle, fArtist, nowTitle, nowSub)) { v.animate().cancel(); v.alpha = 0f; v.translationY = ui.dp(10).toFloat(); v.animate().alpha(1f).translationY(0f).setDuration(280L).start() }
            if (t == null) { orb.progress = 0f; orb.timeText = "0:00"; miniFillW = -1; updateMiniFill(0f); liveReset() }
        }
        refreshArts(); paintIdState()
        // أغنية اتغيّرت والمشغّل مفتوح → حمّل كلماتها
        if (fullOn && t != null && lyrKey != t.uri + "|" + LyricsEngine.mode() && !autoBusy.contains(t.id)) scheduleLoadLyrics(t)   // (v293) لو لسه بيتعرّف على الأغنية، الكلمات بتستنى الاسم الصح
    }
    private fun tick() {
        if (MusicEngine.ready) {
            val d = MusicEngine.durMs; val p = MusicEngine.posMs
            if (d > 0) {
                val f = p.toFloat() / d
                orb.progress = f; orb.timeText = VideoLib.fmtDur(p.toLong())
                updateMiniFill(f)
                if (fullOn) {
                    if (!seeking) { seekBar.progress = (f * 1000f).toInt().coerceIn(0, 1000); tCur.text = VideoLib.fmtDur(p.toLong()) }
                    tTot.text = VideoLib.fmtDur(d.toLong())
                }
            }
            paint()
            if (fullOn) { if (!tvMode || lyrOn) { lyricsTick(); lyricsPoll() }; eq.bind(MusicEngine.sessionId, canEq()) }
            if (fullOn && tvMode && tvQueuePanel?.visibility == View.VISIBLE) tvListCol?.let { tvSongs(it) }   // (v2377) القايمة الجانبية تتحدّث مع الأغنية   // (v2378) التلفزيون: مفيش كلمات تتحدّث
        }
        try { paintRemote() } catch (e: Throwable) { LogStore.err("MusicUi:remote", e) }
        if (fullOn) paintTools()
        if (!fullOn) liftMini()   // (v1868) شبكة أمان: الكروم العايم بيتغيّر من غير layout (كبسولة ⚙️ بتظهر/تختفي)
        h.postDelayed({ tick() }, if (fullOn) 120L else 300L)
    }

    // ===== الفحص (نفس طريقة الفيديوهات: كاش فوري + فحص في الخلفية) =====
    private var started = false
    fun ensureLoaded() { if (!started) { started = true; load() } }
    fun load() {
        if (!MusicScan.hasPermission(act)) { lib.showNoPermission(); return }
        val c = MusicScan.items
        lib.showVideos(c ?: emptyList())   // (v1884 — بطلب علي) آخر نتيجة تظهر فورًا، ومفيش شاشة لودينج؛ الفحص في الخلفية
        Thread {
            val res = try { MusicScan.scan(act); MusicScan.items ?: emptyList() } catch (_: Exception) { emptyList<VideoItem>() }
            act.runOnUiThread { if (!act.isDestroyed && !act.isFinishing) lib.showVideos(res) }
        }.apply { isDaemon = true }.start()
    }
    /** ريفريش (الزرار فوق أو السحب): يمسح الكاش ويفحص من الأول */
    fun reload(full: Boolean = false) {
        MusicScan.invalidate(); started = true
        h.postDelayed({ try { prefetchArts() } catch (_: Throwable) {} }, 6000L)   // أغاني اتضافت: نجيب أغلفتها
        if (full) { Thumbs.clear(); lib.showScanning() }
        load()
    }
    // ===== (v192) التعرف على الأغنية =====
    private var genBusy = false
    private val autoBusy = HashSet<Long>()
    private fun nameLine(m: SongMatch) = listOf(m.title, m.artist).filter { it.isNotBlank() }.joinToString(" — ")

    private fun paintIdState() {
        val t = MusicEngine.current
        val s = when {
            t == null -> ""
            autoBusy.contains(t.id) -> FastId.stage[t.id] ?: "🔎 ${EngineRegistry.nm} بيسمع الأغنية…"
            SongId.verified(t.id) -> "✔ الاسم مؤكد"
            SongId.known(t.id) -> "✅ اتعرفت قبل كده"
            else -> ""
        }
        if (idState.text.toString() != s) idState.text = s
        idState.visibility = if (s.isEmpty()) View.GONE else View.VISIBLE
    }
    /** (v294) مفيش مفاتيح المحرك والاسم مش اسم أغنية: بنقول لليوزر يوصّل مفتاح أو يكتب الاسم بنفسه */
    private var pendingNoKeys = -1L
    private fun noKeysDialog(t: Track) {
        if (act.isDestroyed || act.isFinishing) return
        GAlert(act).setTitle("🔎 مش عارف اسم الأغنية دي")
            .setMessage("اسم الملف مش باين إنه اسم أغنية، ومفيش مفتاح ${EngineRegistry.nm} متوصّل عشان يسمعها ويعرفها. وصّل مفتاح، أو اكتب الاسم والمغني بنفسك.")
            .setPositiveButton("🔑 وصّل مفتاح") { _, _ ->
                act.showKeyGuide { k ->
                    // (v1517) R4: فحص وحفظ عبر واجهة المحرك الحالي
                    if (EngineRegistry.current().keys.has(k)) quiet("⚠ المفتاح ده موجود قبل كده", 2400L)
                    else { EngineRegistry.current().keys.add(k); quiet("✓ اتحفظ المفتاح — بعرّف على الأغنية…", 2400L) }
                    SongId.resetKnown(t.id)
                    if (MusicEngine.current?.id == t.id) autoIdentify(t)
                }
            }
            .setNeutralButton("✏️ اكتب بنفسي") { _, _ -> renameSong() }
            .setNegativeButton("لاحقًا", null).show()
    }
    private var curTrackId = -1L
    private val idHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var idRunnable: Runnable? = null
    /** (v315) التعرّف التلقائي بعد ما الأغنية تفضل شغّالة ~2.5ث؛ أي تغيير أغنية قبلها بيلغي الانتظار */
    private fun scheduleAutoId(t: Track) {
        idRunnable?.let { idHandler.removeCallbacks(it) }
        val r = Runnable { idRunnable = null; if (!act.isDestroyed && !act.isFinishing && MusicEngine.current?.id == t.id) autoIdentify(t) }
        idRunnable = r; idHandler.postDelayed(r, 2500L)
    }
    /** (v251) أغنية جديدة اتشغّلت ولسه ما اتعرفتش: المحرك يسمع مقاطع منها ويغيّر الاسم تلقائي (مرة واحدة بس).
     *  (v294) الاسم المش اسم أغنية (موقع/رقم/من غير مغني) بيتعامل كأنه مش موجود؛ مفيش اتفاق ← أحسن تخمين بثقة 60%+ بدل ما نسيب اسم الموقع. */
    private fun autoIdentify(t: Track) {
        if (!SongId.autoOn() || MusicScan.isRec(t) || SongId.searched(t.id) || autoBusy.contains(t.id)) return
        if (SongId.override(t.id) != null || SongId.verified(t.id)) return          // اتسمّت قبل كده أو اليوزر أكّدها: ما نلمسهاش
        if (SongId.tagsLookGood(t.title, t.artist)) return                          // اسم الملف/التاج كويس (عنوان + فنان): مفيش حاجة تتبعت لالمحرك
        FastId.resume(t.id)
        SongId.markTried(t.id)                                                       // نسجّل المحاولة من البداية: مفيش تكرار لو خرجت أو الطلب فشل
        if (EngineRegistry.current().keys.all().isEmpty()) { if (fullOn) noKeysDialog(t) else pendingNoKeys = t.id; return }
        autoBusy.add(t.id); paintIdState()
        val start = maxOf(10.0, t.durMs / 2000.0)
        // (v314) الأول التعرّف السريع (مغني ← اسم ← ألبوم)؛ لو فشل نكمّل بالطريقة القديمة الموزّعة على المفاتيح
        FastId.run(act, t, start, { act.runOnUiThread { if (!act.isDestroyed && !act.isFinishing && MusicEngine.current?.id == t.id) { refreshNow(); paintIdState() } } }) { fm, fmsg ->
            act.runOnUiThread {
                FastId.clear(t.id)
                if (act.isDestroyed || act.isFinishing) { autoBusy.remove(t.id); return@runOnUiThread }
                if (fm == null && fmsg == FastId.CANCELLED) {   // (v315) اليوزر سابها في النص: نسيب الحالة «ما اتدوّرش» عشان يكمّل (من مرحلة الاسم) لما يرجع لها
                    autoBusy.remove(t.id); Cfg.put("mknown_${t.id}", ""); return@runOnUiThread
                }
                if (fm == null || SongId.verified(t.id)) { autoBusy.remove(t.id); paintIdState(); if (MusicEngine.current?.id == t.id) { refreshArts(); if (fullOn) loadLyrics() }; return@runOnUiThread }
                autoBusy.remove(t.id)
                if (MusicEngine.current?.id == t.id) applyIdentified(t, fm, skipRepair = true)
                else {
                    val old = nameBefore(t); SongId.saveOverride(t.id, fm); SongId.markKnown(t.id)
                    if (!sameName(old, fm)) {
                        LyricsEngine.clearAll(act, t); Cfg.put("artold_${t.id}", "1")
                        if (Cfg.str("noemb_${t.id}", "").isEmpty()) Cfg.put("noemb_${t.id}", "2")
                    }
                }
                paintIdState()
                quiet("🔎 اتعرفت: " + nameLine(fm), 3000L)
            }
        }
    }
    /** اسم جديد اتأكد: احفظه، صفّر الغلاف القديم وهات الجديد، وعيد الكلمات */
    private fun applyIdentified(t: Track, m: SongMatch, skipRepair: Boolean = false) {
        val old = nameOf(t); val oldAlbum = SongId.albumOf(t.id)
        val keys = EngineRegistry.current().keys.all().isNotEmpty()
        val needLat = m.tLat.isBlank() && m.aLat.isBlank() && SongId.hasArabic(m.title + m.artist) && keys
        if (skipRepair || !needLat) { applyNow(t, m, old, oldAlbum); return }   // (v314) skipRepair: التعرّف السريع جاب الألبوم والصيغة الإنجليزي بالفعل · (v1337) الألبوم الفاضي بيتملّى من LRCLIB مع الكلمات بدل طلب المحرك
        // (v305) الاسم عربي من غير صيغة إنجليزي: الاسم يظهر على طول، والمحرك يكمّل الصيغة الإنجليزي (والألبوم/السنة لو لقاهم) في طلب نصي واحد قبل ما نجيب الغلاف والكلمات
        SongId.saveOverride(t.id, m); refreshNow()
        quiet("🔎 بجيب المعلومات الكاملة…", 2200L)
        SongId.repair(m, false, false, false, "", t.durMs / 1000.0) { r, _ ->
            act.runOnUiThread {
                if (act.isDestroyed || act.isFinishing) return@runOnUiThread
                val m2 = if (r == null) m else SongMatch(m.title, m.artist, m.album.ifBlank { r.album }, m.conf, m.tLat.ifBlank { r.tLat }, m.aLat.ifBlank { r.aLat }, m.votes, m.albLat.ifBlank { r.albLat })
                applyNow(t, m2, old, oldAlbum)
            }
        }
    }
    /** (v2397) الاسم المحفوظ/اسم الملف قبل أي تعرّف جديد */
    private fun nameBefore(t: Track): Pair<String, String> =
        SongId.override(t.id) ?: (cleanTagTitle(t.title, t.uri) to cleanTagArtist(if (SongId.looksLikeSite(t.artist)) "" else t.artist))
    private fun sameName(old: Pair<String, String>, m: SongMatch) =
        Poster.clean(old.first).trim().lowercase() == Poster.clean(m.title).trim().lowercase() && old.second.trim().lowercase() == m.artist.trim().lowercase()

    private fun applyNow(t: Track, m: SongMatch, old: Pair<String, String>, oldAlbum: String) {
        val before = nameBefore(t)
        SongId.saveOverride(t.id, m); SongId.markKnown(t.id)
        // (v2397) بنمسح بس اللي اتغيّر فعلًا: نفس الاسم = الكلمات والغلاف يفضلوا
        val renamed = !sameName(before, m)
        val changed = renamed || (oldAlbum.isNotBlank() && m.album.isNotBlank() && !oldAlbum.trim().equals(m.album.trim(), true))
        Poster.albumHint(m.title, m.artist, m.album)
        if (changed) {
            if (Cfg.str("noemb_${t.id}", "").isEmpty()) Cfg.put("noemb_${t.id}", "2")
            Cfg.put("artold_${t.id}", "1")
            Poster.resetSkip(m.title, m.artist)
        }
        if (renamed || LyricsEngine.cached(act, t, LyricsEngine.mode())?.lines.isNullOrEmpty()) { LyricsEngine.clearAll(act, t); lyrKey = null; lyr = null }
        forgetArt(t); refreshNow()
        reload()
        if (fullOn) loadLyrics(force = true)
    }

    init {
        // الجسم: صفحة الفيديوهات-بتاعة-الصوت فوق + الكبسولة الصغيرة تحت
        // (v469) D10 شريط قوائم التشغيل فوق مكتبة الموسيقى
        val plBar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(12), ui.dp(6), ui.dp(12), 0) }
        plBar.addView(ui.button("🎶 قوائم التشغيل") { playlistsDialog() }, LinearLayout.LayoutParams(0, -2, 1f))
        if (TvFocus.onCtx(act)) body.addView(plBar, LinearLayout.LayoutParams(-1, -2))   // (v2424) على الموبايل الزرار في صف أزرار الصفحة
        body.addView(lib.root, LinearLayout.LayoutParams(-1, 0, 1f))
        miniBar.addView(miniFill, FrameLayout.LayoutParams(0, -1, Gravity.START))
        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL; setPadding(ui.dp(9), 0, ui.dp(6), 0) }
        row.addView(miniArt, LinearLayout.LayoutParams(ui.dp(46), ui.dp(46)))
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        col.addView(nowTitle, LinearLayout.LayoutParams(-1, -2)); col.addView(nowSub, LinearLayout.LayoutParams(-1, -2))
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(10); marginEnd = ui.dp(6) })
        row.addView(miniPlay, LinearLayout.LayoutParams(ui.dp(44), ui.dp(48)))
        row.addView(miniNext, LinearLayout.LayoutParams(ui.dp(44), ui.dp(48)))
        miniBar.addView(row, FrameLayout.LayoutParams(-1, -1))
        miniPlay.setOnClickListener { toggle() }
        miniNext.setOnClickListener { step(1) }
        miniBar.setOnClickListener { showFull() }
        // (v1868 — بطلب علي) الكبسولة الصغيرة كانت ملزوقة 8dp تحت الصفحة فبتقع ورا الكروم العايم (كبسولة فيديوهات/موسيقى + الشريط السفلي).
        // دلوقتي بتقعد فوق الكروم بالظبط، ونفس الرقم جاي من مالك واحد: MtFloat.chromeBottom.
        lib.useChromeInset = false   // (v1868) الحشوة بقت من liftMini (الكبسولة بتاخد مكانها فوق الكروم)
        miniBar.post { liftMini() }
        h.postDelayed({ try { prefetchArts() } catch (_: Throwable) {} }, 8000L)   // بعد ما الشاشة تستقر
        try { MtFloat.barOf(act)?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> liftMini() } } catch (e: Throwable) { LogStore.err("Music:miniHook", e) }
        root.addView(body, FrameLayout.LayoutParams(-1, -1))
        root.addView(miniBar, FrameLayout.LayoutParams(-1, ui.dp(62), Gravity.BOTTOM).apply { setMargins(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(8)) })   // طبقة فوق القايمة (مش صف تحتها): القايمة بتكمّل ورا الميني بلاير والكروم من غير شريط أسود
        MusicEngine.loadPrefs()
        MusicEngine.restoreQueue(act)
        LyricsEngine.onSynced = { id -> act.runOnUiThread { if (!act.isDestroyed && fullOn && MusicEngine.current?.id == id) loadLyrics(force = true) } }
        buildFull()
        root.addView(full, FrameLayout.LayoutParams(-1, -1)); full.visibility = View.GONE

        lib.onPlayFolder = { f -> playFolder(f) }
        lib.onSleep = { sleepDialog() }
        lib.onPlaylists = { playlistsDialog() }
        lib.onGrant = { onGrant() }
        lib.onPull = { reload() }
        lib.onRefresh = { reload(true) }
        lib.onAutoRefresh = { load() }   // (v468) تحديث تلقائي كل ١٠ ثوانٍ والقائمة ظاهرة: فحص خلفي صامت و showVideos بتتجاهل النتيجة لو البصمة ما اتغيّرتش
        MusicEngine.listeners.add(onEngine)
        refreshNow(); paint(); paintMini()
        tick()
    }

    /** معرّف جلسة الصوت الحالية (للإيكولايزر لاحقًا) — 0 لو مفيش مشغّل */
    val sessionId: Int get() = MusicEngine.sessionId

    /** زرار الرجوع: يقفل الكلمات الكاملة، بعدين المشغّل، وبعدين يرجع من الفولدر/البحث/المخفي (زي الفيديوهات) */
    fun onBack(): Boolean {
        if (fullOn) { if (lyrOn && !tvMode) hideLyrics() else hideFull(); return true }
        return lib.back()
    }
    /** بيفصل الشاشة عن المحرك — الموسيقى بتكمّل في الخلفية (الإيقاف من ✕ في الإشعار) */
    fun destroy() { h.removeCallbacksAndMessages(null); MusicEngine.listeners.remove(onEngine) }
    /** بيوقف مؤقتًا لو فيه حاجة شغّالة (مثلًا لما فيديو يتفتح) */
    fun pause() { MusicEngine.pause() }
}


/** (v1234) شريط تقدم متموج (الشكل الجديد): الجزء اللي اتشغّل موجة نعناعية، والباقي خط رمادي، والإبهام دايرة بيضا. LTR دايمًا */
class WaveSeek(ctx: Context) : SeekBar(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val path = android.graphics.Path()
    init { max = 1000; layoutDirection = View.LAYOUT_DIRECTION_LTR }
    override fun onDraw(c: android.graphics.Canvas) {
        val l = paddingLeft.toFloat(); val r = (width - paddingRight).toFloat(); val cy = height / 2f
        val x = l + (r - l) * progress / max.coerceAtLeast(1)
        pt.style = android.graphics.Paint.Style.STROKE; pt.strokeCap = android.graphics.Paint.Cap.ROUND; pt.strokeWidth = 3 * d
        pt.color = 0x40FFFFFF; c.drawLine(x, cy, r, cy, pt)
        pt.color = Design.mint(0xFF); pt.strokeWidth = 3.2f * d
        val amp = 3.2f * d; val wl = 22f * d
        path.reset(); path.moveTo(l, cy)
        var px = l
        while (px < x) { px = minOf(x, px + 2f * d); val k = ((px - l) / wl * 2.0 * Math.PI); path.lineTo(px, cy + (Math.sin(k) * amp).toFloat()) }
        c.drawPath(path, pt)
        pt.style = android.graphics.Paint.Style.FILL; pt.color = Color.WHITE
        c.drawCircle(x, cy, 7 * d, pt)
    }
}
