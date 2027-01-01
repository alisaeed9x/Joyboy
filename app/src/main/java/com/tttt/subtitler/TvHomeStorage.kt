package com.tttt.subtitler

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.view.animation.DecelerateInterpolator
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// (v2377) اتفصل من TvHome.kt من غير تغيير في السلوك: تخزين التلفزيون وفيديوهاته وموسيقاه
/** (v581) عنوان صف + زرار صغير جنبه (ترتيب / تحديث) */
internal fun TvActivity.titleWithBtn(t: String, btn: String, onClick: () -> Unit): LinearLayout {
    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; clipChildren = false }
    row.addView(sectionTitle(t))
    row.addView(pill(btn) { onClick() }.apply { setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8)) },
        LinearLayout.LayoutParams(-2, -2).apply { setMargins(ui.dp(14), ui.dp(24), ui.dp(6), 0) })
    return row
}

internal fun TvActivity.fillStorageHome(fh: LinearLayout) {
    fh.removeAllViews()
    fh.addView(titleWithBtn("🎬 الفيديوهات", "⇅ ترتيب") { sortMenu(fh) { fillStorageHome(fh) } })   // (v581) زرار الترتيب بقى هنا
    if (!VideoScan.hasPermission(this)) { fh.addView(skinEmpty(TvEmpty.NO_PERMISSION) ?: hrow(listOf(tile("🔐", "اسمح بالفيديوهات") { askVideoPermission() }))); return }
    if (!scanned) { fh.addView(try { TvSkins.cur().homeSkeleton(skinHost) } catch (_: Throwable) { null } ?: ui.text("⏳ بقرا الفيديوهات…", 14f, th.muted).apply { setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(6)) }); return }
    val groups = VideoLib.sortFolders(VideoLib.group(lastScan), foldSort())
    if (groups.isEmpty()) { fh.addView(skinEmpty(TvEmpty.NO_VIDEOS) ?: ui.text("مفيش فيديوهات على الفلاشة ولا على الذاكرة الداخلية", 14f, th.muted).apply { setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(6)) }); return }
    val usb = groups.filter { g -> g.videos.firstOrNull()?.let { v -> isSd(v) } == true }
    val internal = groups.filter { g -> g.videos.firstOrNull()?.let { v -> isSd(v) } != true }
    val cards = (usb + internal).take(60).map { homeFolderTile(it) } + listOf(tile("📂", "كل الفيديوهات") { showVideosPage() })
    fh.addView(hrow(cards))
}

/** (v597 م2) كارت فولدر الرئيسية: الصورة بعرض ثابت والنص في عمود جنبها (من سكِن الواجهة الحالي) */
internal fun TvActivity.skinEmpty(kind: TvEmpty): View? = try { TvSkins.cur().emptyState(skinHost, kind) } catch (e: Throwable) { LogStore.err("Tv:empty", e); null }

internal fun TvActivity.homeFolderTile(f: FolderItem): View =
    TvSkins.cur().folderCard(skinHost, f, TvFolderSize.SHELF) { openFolderView(f) }.also { it.tag = "fold:" + f.key }

internal fun TvActivity.showStorage(kind: String) {
    storageKind = kind; openFolder = null; storageQuery = ""
    content.removeAllViews()
    val sv = host(); content.addView(sv)
    fillStorageView(sv, true)
    // (v550) كان بيفتح من غير فحص: لو الفحص ماخلصش بتفضل رسالة «بقرا الفيديوهات» ومفيش غير مربع البحث يتركّز عليه فمتعرفش تتحرك. دلوقتي بنفحص ونرجّع نملا الصفحة ونركّز على أول فولدر
    if (VideoScan.hasPermission(this) && !(scanned && System.currentTimeMillis() - lastScanAt < 20000L)) Thread {
        val items = try { VideoScan.scan(this) } catch (_: Exception) { null }
        if (items != null) runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            lastScan = items; scanned = true; lastScanAt = System.currentTimeMillis()
            if (storageKind == kind && storageQuery.isBlank()) foldersHost?.let { fillStorageView(it, true) }
        }
    }.apply { isDaemon = true }.start()
}

/** (v597 م2) كارت فولدر فيديو (قايمة / شبكة صغيرة / شبكة كبيرة) — صورة ثابتة العرض + عمود نص: الاسم · العدد · الحجم */
internal fun TvActivity.folderCard(f: FolderItem, first: Boolean, fh: LinearLayout, mode: String = "grid"): View {
    val go: () -> Unit = { openFolder = f.key; storageQuery = ""; fillStorageView(fh, true); pageEnter() }
    val c = TvSkins.cur().folderCard(skinHost, f, TvFolderSize.fromView(mode), go)
    c.tag = if (first) "fold:first" else "fold:" + f.key
    return c
}

/** (v597 م2) شبكة/قايمة كروت الفولدرات بعدد الأعمدة المناسب لحجم الكارت */
internal fun TvActivity.addFolderCards(body: LinearLayout, cards: List<View>, mode: String) {
    val size = TvFolderSize.fromView(mode)
    if (size == TvFolderSize.LIST) cards.forEach { body.addView(it) } else gridInto(body, cards, TvFolderCard.perRow(size, resources.displayMetrics))
}

/** (v493 م3) جوه الفلاشة/الذاكرة: شريط بحث فوق، وتحته فولدرات الفيديو بس؛ ولما تدخل فولدر تظهر فيديوهاته */
internal fun TvActivity.fillStorageView(fh: LinearLayout, focusFirst: Boolean = false) {
    val kind = storageKind ?: return
    if (kind == "all" && openFolder == null && storageQuery.isBlank()) { fillVideosPage(fh, focusFirst); return }   // (v531) تصميم صفحة الفيديوهات الجديد
    foldersHost = fh
    fh.removeAllViews()
    val label = if (kind == "sd") "الفلاشة" else if (kind == "all") "الفيديوهات" else "الذاكرة الداخلية"
    val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(4), ui.dp(10), ui.dp(4), ui.dp(4)) }
    head.addView(pill("→ رجوع") { if (openFolder != null) closeFolder() else showHome(true, true) }.apply { setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9)); tag = "stor:back" })
    val et = EditText(this).apply {
        setText(storageQuery); setSingleLine(); textSize = 16f; setTextColor(th.text); setHintTextColor(th.muted)
        hint = "🔍 ابحث في $label…"; setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10)); background = ui.box(th.surface, th.border, 22)
        setOnFocusChangeListener { v, f -> v.background = ui.box(if (f) th.card else th.surface, if (f) Color.WHITE else th.border, 22, if (f) 3 else 1) }
    }
    head.addView(et, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(10), 0, ui.dp(10), 0) })
    head.addView(pill("⇅ ترتيب") { sortMenu(fh) }.apply { setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9)) })
    head.addView(pill("▦ عرض") { viewMenu(fh) }.apply { setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9)) })
    fh.addView(head, LinearLayout.LayoutParams(-1, -2))
    val body = host()
    fh.addView(body)
    fun msg(t: String) {
        body.addView(ui.text(t, 13f, th.muted).apply { setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(6)) })
        if (focusFirst) fh.post { try { fh.findViewWithTag<View>("stor:back")?.requestFocus() } catch (_: Throwable) {} }   // (v550) مفيش كروت: التركيز على «رجوع» مش على مربع البحث
    }
    fun render(focus: Boolean) {
        body.removeAllViews()
        if (!VideoScan.hasPermission(this)) { msg("محتاج إذن الوصول للفيديوهات — افتح «الفيديوهات» مرة واحدة وادّي الإذن"); return }
        if (!scanned) { msg("⏳ بقرا الفيديوهات…"); return }
        val vids0 = storageVideos(kind)
        if (vids0.isEmpty()) { msg(if (kind == "sd") "مفيش فلاشة متوصلة أو مفيش فيديوهات عليها" else "مفيش فيديوهات على الذاكرة الداخلية"); return }
        val q = storageQuery.trim()
        if (q.isNotEmpty()) {
            val hits = VideoLib.search(vids0, q)
            if (hits.isEmpty()) { msg("مفيش نتائج لـ «$q»"); return }
            val vm = vidView()
            val cards = hits.take(120).map { videoItemView(it, vm) }
            addCards(body, cards, vm)
            if (focus) body.post { try { cards.firstOrNull()?.requestFocus() } catch (_: Throwable) {} }
            return
        }
        val all = VideoLib.sortFolders(VideoLib.group(vids0), foldSort())
        val open = openFolder?.let { k -> all.firstOrNull { it.key == k } }
        if (open == null) {
            openFolder = null
            val fm = foldView()
            body.addView(ui.text("📁 " + all.size + " فولدر · 🎞 " + vids0.size + " فيديو · الترتيب: " + VideoLib.sortLabelOf(foldSort()) + " · العرض: " + (viewLabels[fm] ?: ""), 13f, th.muted).apply { setPadding(ui.dp(10), ui.dp(4), ui.dp(10), ui.dp(2)) })
            val cards = all.take(300).mapIndexed { i, f -> folderCard(f, i == 0, fh, fm) }
            addFolderCards(body, cards, fm)
            if (focus) body.post { try { cards.firstOrNull()?.requestFocus() } catch (_: Throwable) {} }
            return
        }
        // (v525) شريط فولدرات فوق: بدّل بين فولدرات الفلاشة والذاكرة الداخلية من غير ما ترجع للرئيسية
        val sibs = VideoLib.sortFolders(VideoLib.group(lastScan), foldSort())
        if (sibs.size > 1) body.addView(hrow(sibs.take(60).map { sf ->
            pill((if (sf.key == open.key) "● " else "") + (if (sf.videos.firstOrNull()?.let { v -> isSd(v) } == true) "💾 " else "📱 ") + sf.name) {
                storageKind = if (kind == "all") "all" else if (sf.videos.firstOrNull()?.let { v -> isSd(v) } == true) "sd" else "int"
                openFolder = sf.key; storageQuery = ""; fillStorageView(fh, true); pageEnter()
            }
        }))
        body.addView(ui.text("📁 ${open.name} · ${open.videos.size} فيديو · الترتيب: " + VideoLib.sortLabelOf(vidSort()), 16f, th.primary, true).apply { setPadding(ui.dp(10), ui.dp(8), 0, ui.dp(2)) })
        val vids = VideoLib.sortVideos(open.videos, vidSort())
        val vm = vidView()
        val vcards = vids.take(400).map { videoItemView(it, vm) }
        addCards(body, vcards, vm)
        if (focus) body.post { try { vcards.firstOrNull()?.requestFocus() } catch (_: Throwable) {} }
    }
    et.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(e: android.text.Editable?) { storageQuery = e?.toString() ?: ""; render(false) }
    })
    render(focusFirst)
}

/** (v531) صفحة «الفيديوهات»: شريط أفقي لآخر الفيديوهات المشاهدة، وتحته الفولدرات مربعات صغيرة والاسم جنب كل مربع */
internal fun TvActivity.fillVideosPage(fh: LinearLayout, focus: Boolean) {
    foldersHost = fh
    fh.removeAllViews()
    val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(4), ui.dp(10), ui.dp(4), ui.dp(2)) }
    head.addView(ui.text("🎬 الفيديوهات", 20f, th.text, true), LinearLayout.LayoutParams(0, -2, 1f))
    head.addView(pill("⇅ ترتيب") { sortMenu(fh) }.apply { setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9)) })
    fh.addView(head, LinearLayout.LayoutParams(-1, -2))
    if (!VideoScan.hasPermission(this)) { fh.addView(hrow(listOf(tile("🔐", "اسمح بالفيديوهات") { askVideoPermission() }))); return }
    val hh = host(); fh.addView(hh); fillHistory(hh)
    if (!scanned) { fh.addView(ui.text("⏳ بقرا الفيديوهات…", 14f, th.muted).apply { setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(6)) }); return }
    val groups = VideoLib.sortFolders(VideoLib.group(lastScan), foldSort())
    if (groups.isEmpty()) { fh.addView(ui.text("مفيش فيديوهات على الفلاشة ولا على الذاكرة الداخلية", 14f, th.muted).apply { setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(6)) }); return }
    fh.addView(sectionTitle("📁 الفولدرات (" + groups.size + ")"))
    val dm = resources.displayMetrics
    val perRow = TvFolderCard.perRow(TvFolderSize.GRID_S, dm)
    val cards = groups.take(120).mapIndexed { i, f -> miniFolder(f, i == 0) }
    var k = 0
    while (k < cards.size) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir; clipChildren = false }
        for (j in 0 until perRow) {
            val cc = cards.getOrNull(k + j)
            if (cc != null) row.addView(cc, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
            else row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { setMargins(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4)) })
        }
        fh.addView(row, LinearLayout.LayoutParams(-1, -2))
        k += perRow
    }
    if (focus) fh.post { try { firstFocusable(fh)?.requestFocus() } catch (_: Throwable) {} }
}

/** (v597 م2) فولدر صفحة «الفيديوهات»: نفس كارت الفولدر (شبكة صغيرة) — كان الحشو على الناحية الغلط فالاسم العربي بيلزق في الصورة */
internal fun TvActivity.miniFolder(f: FolderItem, first: Boolean): View =
    TvSkins.cur().folderCard(skinHost, f, TvFolderSize.GRID_S) { openFolderView(f) }.also { it.tag = if (first) "fold:first" else "fold:" + f.key }

internal fun TvActivity.sortMenu(fh: LinearLayout, refill: () -> Unit = { fillStorageView(fh, true) }) {
    fun lab(k: String) = VideoLib.sortLabelOf(k)
    val items = arrayOf("📁 ترتيب الفولدرات: " + lab(foldSort()), "🎞 ترتيب الفيديوهات جوه الفولدر: " + lab(vidSort()))
    GAlert(this).setTitle("⋮ الترتيب").setItems(items) { _, which ->
        val key = if (which == 0) "tv_fold_sort" else "tv_vid_sort"
        val cur = if (which == 0) foldSort() else vidSort()
        val labels = VideoLib.sortLabels.map { (if (it.first == cur) "✓ " else "") + it.second }.toTypedArray()
        GAlert(this).setTitle(if (which == 0) "📁 رتّب الفولدرات حسب" else "🎞 رتّب الفيديوهات جوه حسب")
            .setItems(labels) { _, i -> Cfg.put(key, VideoLib.sortLabels[i].first); refill() }
            .setNegativeButton("إلغاء", null).show()
    }.setNegativeButton("إغلاق", null).show()
}

internal fun TvActivity.viewMenu(fh: LinearLayout) {
    val items = arrayOf("📁 عرض الفولدرات: " + (viewLabels[foldView()] ?: ""), "🎞 عرض الفيديوهات جوه الفولدر: " + (viewLabels[vidView()] ?: ""))
    GAlert(this).setTitle("▦ شكل العرض").setItems(items) { _, which ->
        val key = if (which == 0) "tv_fold_view" else "tv_vid_view"
        val cur = if (which == 0) foldView() else vidView()
        val keys = viewLabels.keys.toList()
        val labels = keys.map { (if (it == cur) "✓ " else "") + (viewLabels[it] ?: it) }.toTypedArray()
        GAlert(this).setTitle(if (which == 0) "📁 شكل الفولدرات" else "🎞 شكل الفيديوهات")
            .setItems(labels) { _, i -> Cfg.put(key, keys[i]); fillStorageView(fh, true) }
            .setNegativeButton("إلغاء", null).show()
    }.setNegativeButton("إغلاق", null).show()
}

/** (v530) صفحة «الفيديوهات»: كل فولدرات الفيديو (الفلاشة + الداخلية) مترتبة بنفس شكل الرئيسية — جوه الفولدر فيديوهاته، وبتبدّل الشكل والترتيب */
// ===== (v2348) موسيقى التلفزيون: أغاني التلفزيون والفلاشة من غير موبايل =====
internal fun TvActivity.showMusicPage(folder: String? = null) {
    if (!MusicScan.hasPermission(this)) { try { requestPermissions(arrayOf(MusicScan.permission()), 12) } catch (e: Throwable) { LogStore.err("Tv:musicPerm", e) }; return }
    val tracks = MusicScan.cache
    if (tracks == null) {
        Notice.show(this, "⏳ بقرا الأغاني…", 1800L)
        Thread {
            val ok = try { MusicScan.scan(this); true } catch (e: Throwable) { LogStore.err("Tv:musicScan", e); false }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                if (ok) showMusicPage(folder) else Notice.show(this, "⚠ ما قدرتش أقرا الأغاني", 2400L)
            }
        }.apply { isDaemon = true }.start()
        return
    }
    val inFolder = if (folder == null) emptyList<Track>() else tracks.filter { it.folderKey == folder }.sortedBy { it.title.lowercase() }
    skinPage { body ->
        val name = inFolder.firstOrNull()?.folderName
        val head = titleWithBtn("🎵 " + (name ?: "الموسيقى"), "🔄 تحديث") { MusicScan.invalidate(); showMusicPage(folder) }
        if (name != null) head.tag = "tvmusic:in"
        body.addView(head)
        val cards = ArrayList<View>()
        MusicEngine.current?.let { cur -> cards.add(musicCard("▶", "شغّال: " + cur.title) { openMusicPlayer() }) }
        if (name != null) inFolder.forEachIndexed { i, t -> cards.add(musicCard("🎵", t.title) { playTvMusic(inFolder, i) }) }
        else if (tracks.isNotEmpty()) {
            cards.add(musicCard("🔀", "شغّل الكل عشوائي") { playTvMusic(tracks.shuffled(), 0) })
            tracks.groupBy { it.folderKey }.values.sortedBy { it.first().folderName.lowercase() }.forEach { g ->
                cards.add(musicCard("📁", g.first().folderName + " (" + g.size + ")") { showMusicPage(g.first().folderKey) })
            }
        }
        // (v2386) أغاني الموبايل المتصل
        if (name == null && TvLink.phoneOn()) {
            val lib = TvAudio.lib
            cards.add(musicCard("📱", if (lib.isEmpty()) "أغاني الموبايل" else "تحديث أغاني الموبايل") {
                TvAudio.onLib = { if (!isDestroyed && !isFinishing) showMusicPage() }
                TvAudio.wantLib = true
                Notice.show(this, "⏳ بجيب أغاني الموبايل…", 2500L)
            })
            lib.forEachIndexed { i, t -> cards.add(musicCard("🎵", "📱 " + t.title) { playTvMusic(lib, i) }) }
        }
        if (cards.isEmpty()) body.addView(ui.text("مفيش أغاني على التلفزيون ولا على الفلاشة", 14f, th.muted).apply { setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(6)) })
        else {
            cards.first().tag = "skin:first"
            val dm = resources.displayMetrics
            gridInto(body, cards, (dm.widthPixels / dm.density / 190f).toInt().coerceIn(2, 6))
        }
    }
}

internal fun TvActivity.musicCard(icon: String, label: String, f: () -> Unit): View = card(168, 112, { c ->
    c.gravity = Gravity.CENTER
    c.addView(ui.text(icon, 26f, th.text).apply { gravity = Gravity.CENTER })
    c.addView(ui.text(label, 13f, th.text, true).apply { gravity = Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, ui.dp(4), 0, 0) })
}, f)

internal fun TvActivity.playTvMusic(list: List<Track>, i: Int) {
    try { TvAudio.set("", ""); MusicEngine.play(this, list, i); openMusicPlayer() }
    catch (e: Throwable) { LogStore.err("Tv:musicPlay", e); Notice.show(this, "⚠ ما قدرتش أشغّل الأغنية", 2400L) }
}

// (v2377) المشغّل المصغّر: مساحة تحت الكارت عشان ما يغطّيش آخر صف في أي سكِن
internal fun TvActivity.applyMiniPad(px: Int) {
    try {
        val side = if (compactUi) ui.dp(12) else ui.dp(34)
        content.setPadding(side, ui.dp(2), side, ui.dp(80) + px)
    } catch (e: Throwable) { LogStore.err("Tv:miniPad", e) }
}

// (v2377) دايرة الفيديو في المصغّر: الفيديو الشغّال على التلفزيون لو موجود، وإلا صفحة الفيديوهات
internal fun TvActivity.miniVideo() {
    val live = try { PlayerHub.hasLive() } catch (_: Throwable) { false }
    val u = try { PlayerHub.curUri() } catch (_: Throwable) { null }
    if (live && u != null) playFile(u.toString(), true) else showVideosPage()
}

internal fun TvActivity.openMusicPlayer() {
    startActivity(Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        putExtra("force_phone", true); putExtra("from_tv", true)
        putExtra("tab", "music"); putExtra("fullmusic", true); putExtra("tv_music", true)
    })
    try { overridePendingTransition(0, 0) } catch (_: Throwable) { }
}

internal fun TvActivity.showVideosPage(focus: Boolean = true) {
    h.removeCallbacks(searchRun)
    muteSearch = true; searchEt?.setText(""); muteSearch = false; inSearch = false
    storageKind = "all"; openFolder = null; storageQuery = ""; setTab(1)
    content.removeAllViews(); heroBtn = null; heroImg = null
    val sv = host(); content.addView(sv)
    fillStorageView(sv, focus)
    pageEnter()
    if (VideoScan.hasPermission(this) && !(scanned && System.currentTimeMillis() - lastScanAt < 20000L)) Thread {   // فحص جديد (مش لو لسه فاحصين من أقل من 20ث — التنقّل بين التابات يفضل سلس)
        val items = try { VideoScan.scan(this) } catch (_: Exception) { null }
        if (items != null) runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            val changed = !scanned || items.size != lastScan.size
            lastScan = items; scanned = true; lastScanAt = System.currentTimeMillis()
            if (changed && storageKind == "all") foldersHost?.let { fillStorageView(it) }
        }
    }.apply { isDaemon = true }.start()
}
