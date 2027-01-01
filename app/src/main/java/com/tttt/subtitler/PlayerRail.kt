package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/**
 * (v1844 — بطلب علي) الأزرار التلاتة على أقصى يسار المشغّل: «شاهد أيضاً» · «اشتراكاتك» · «اكمل المشاهدة».
 * بتتحط جوه chromeFrame فبتظهر وتختفي مع أزرار المشغّل زيها بالظبط (ومش موجودة خالص في PiP).
 * (v1858 — بند ١٩) النتيجة بقت تنزل في شريط «التالي» الأفقي تحت الفيديو، مش شاشة كبيرة — المكان ده بقى بيجهّز الصفوف بس،
 * والعرض والتحميل التدريجي مسؤولية NextPanel. مفيش منطق تشغيل هنا.
 */
object PlayerRail {

    /** صف واحد: عنوان + سطر ميتاداتا + صورة (رابط، أو ملف محلي بيتولّد منه فريم) · header = عنوان مجموعة */
    class Row(val title: String, val meta: String, val thumb: String,
              val header: Boolean = false, val localUri: String = "", val durMs: Long = 0L, val onPick: () -> Unit)

    /** (v2113) حالة الريل: الأزرار بترتيبها + الوضع الحالي. mode 0 = أيقونة+اسم كامل (2×2) · 1 = أيقونة+اسم مختصر (2×2) · 2 = أيقونات بس في صف واحد */
    private class Holder(val ui: Ui, val col: LinearLayout, val see: TextView?, val cont: TextView, val subs: TextView, val chan: TextView?) { var mode = -1 }

    /** الأزرار: شبكة 2×2 (v2106 — طلب علي): صف فوق «شاهد أيضاً» + «اكمل المشاهدة»، وصف تحت «اشتراكاتك» + «فيديوهات القناة».
     *  الأول في كل صف على اليمين (RTL). لو زرار مش ظاهر بيتساب مكانه فاضي عشان الأعمدة تفضل متحاذية.
     *  (v2113 — طلب علي) المساحة الضيقة: اسم مختصر ← أيقونات بس (setMode) بدل ما الأزرار تختفي. */
    fun build(ui: Ui, showSee: Boolean, showChan: Boolean, onNext: () -> Unit, onChan: () -> Unit, onSubs: () -> Unit, onCont: () -> Unit): LinearLayout {
        val col = LinearLayout(ui.ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = com.tttt.subtitler.I18n.pageDir
            gravity = Gravity.START
        }
        // بنفس شكل أزرار المشغّل بس أصغر: أيقونة + نص، حدّ وحشو أقل عشان اتنين جنب بعض ما ياخدوش مساحة كبيرة
        fun pill(icon: String, full: String, short: String, f: () -> Unit): TextView = ui.text(icon + " " + full, 12f, Color.WHITE, true).apply {
            tag = arrayOf(icon, full, short)
            gravity = Gravity.CENTER; includeFontPadding = false
            maxLines = 1
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            background = NeoPlayer.btn(ui.ctx, 0xCC242832.toInt(), ui.box(0xCC242832.toInt(), 0x33FFFFFF, 20))
            alpha = 0.96f; minWidth = ui.dp(118); layoutDirection = com.tttt.subtitler.I18n.pageDir
            // (v1853 — A14) على التلفزيون/الريموت: الكبسولة لازم تبقى قابلة للتركيز بالـD-pad وإلا تبان ومش تتضغط
            isFocusable = true
            setOnFocusChangeListener { v, has ->
                try {
                    (v as TextView).background = ui.box(if (has) 0xF0242832.toInt() else 0xCC242832.toInt(), if (has) 0xFFFFFFFF.toInt() else 0x33FFFFFF, 20)
                    v.alpha = if (has) 1f else 0.96f
                } catch (_: Throwable) {}
            }
            setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("PlayerRail:pill", e) } }
        }
        // (v1849 — A1) «شاهد أيضاً» مابيظهرش غير لما يبقى فيه حاجة يعرضها · (v1883) «فيديوهات القناة» لفيديوهات يوتيوب بس
        // (v2113) الأسماء المختصرة: شاهد · أكمل · اشتراكات · قناة
        val see = if (showSee) pill("👀", "شاهد أيضاً", "شاهد", onNext) else null
        val cont = pill("▶", "اكمل المشاهدة", "أكمل", onCont)
        val subs = pill("📺", "اشتراكاتك", "اشتراكات", onSubs)
        val chan = if (showChan) pill("🎬", "فيديوهات القناة", "قناة", onChan) else null
        col.tag = Holder(ui, col, see, cont, subs, chan)
        setMode(col, 0)
        return col
    }

    /** (v2113 — طلب علي) غيّر شكل الريل حسب المساحة: 0 كامل · 1 اسم مختصر · 2 أيقونات بس في صف واحد. بيرجّع true لو الوضع اتغيّر */
    fun setMode(col: View, mode: Int): Boolean {
        val h = col.tag as? Holder ?: return false
        if (h.mode == mode) return false
        h.mode = mode
        val ui = h.ui
        val c = h.col
        c.removeAllViews()
        fun style(t: TextView?) {
            if (t == null) return
            val a = t.tag as Array<*>
            val icon = a[0] as String; val full = a[1] as String; val short = a[2] as String
            when (mode) {
                0 -> { t.text = icon + " " + full; t.minWidth = ui.dp(118); t.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8)) }
                1 -> { t.text = icon + " " + short; t.minWidth = ui.dp(84); t.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6)) }
                else -> { t.text = icon; t.minWidth = ui.dp(40); t.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(6)) }
            }
            (t.parent as? ViewGroup)?.removeView(t)
        }
        listOf(h.see, h.cont, h.subs, h.chan).forEach { style(it) }
        val cellW = if (mode == 0) ui.dp(118) else ui.dp(84)
        fun gap(): View = View(ui.ctx).apply { minimumWidth = cellW }
        fun row(first: View?, second: View?, top: Int) {
            val r = LinearLayout(ui.ctx).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            r.addView(first ?: gap(), LinearLayout.LayoutParams(-2, -2))
            r.addView(second ?: gap(), LinearLayout.LayoutParams(-2, -2).apply { marginStart = ui.dp(6) })
            c.addView(r, LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(top) })
        }
        if (mode < 2) {
            row(h.see, h.cont, 0)
            row(h.subs, h.chan, 6)
        } else {
            val r = LinearLayout(ui.ctx).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = com.tttt.subtitler.I18n.pageDir }
            listOf(h.see, h.cont, h.subs, h.chan).filterNotNull().forEachIndexed { i, t ->
                r.addView(t, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginStart = ui.dp(6) })
            }
            c.addView(r, LinearLayout.LayoutParams(-2, -2))
        }
        return true
    }

    /** (v1858 — بند ١٩) «شاهد أيضاً» للمحتوى المحلي: باقي فيديوهات نفس الفولدر، والحلقات المتتالية بتتجمّع في مجموعات */
    fun localRows(curUri: String, items: List<VideoItem>, onPick: (VideoItem) -> Unit): List<Row> {
        val others = items.filter { it.uri != curUri }
        if (others.isEmpty()) return emptyList()
        fun r1(v: VideoItem) = Row(v.name, listOf(v.folderName, fmtDur(v.durMs / 1000L)).filter { it.isNotBlank() }.joinToString(" · "),
            "", false, v.uri, v.durMs) { onPick(v) }
        val curEp = items.firstOrNull { it.uri == curUri }?.let { epOf(it.name) }
        val tagged = others.map { it to epOf(it.name) }
        // (v1856 — بند ١٦) تجميع الحلقات — بس لما يكون فيه ترقيم حلقات فعلي
        if (curEp == null || tagged.count { it.second != null } < 2) return others.map { r1(it) }
        val out = ArrayList<Row>()
        fun add(t: String, l: List<Pair<VideoItem, Ep?>>) {
            if (l.isEmpty()) return
            out.add(Row(t, "", "", header = true) {})
            l.forEach { out.add(r1(it.first)) }
        }
        val same = tagged.filter { it.second != null && it.second!!.season == curEp.season }
        add("اللي بعد الحلقة دي", same.filter { it.second!!.ep > curEp.ep }.sortedBy { it.second!!.ep }.take(20))
        add("اللي قبل الحلقة دي", same.filter { it.second!!.ep < curEp.ep }.sortedByDescending { it.second!!.ep }.take(20))
        tagged.filter { it.second != null && it.second!!.season != curEp.season }
            .groupBy { it.second!!.season }.toSortedMap()
            .forEach { (s, l) -> add("الموسم " + seasonName(s), l.sortedBy { it.second!!.ep }) }
        add("فيديوهات تانية", tagged.filter { it.second == null })
        return out
    }

    /** (v1883 — طلب علي) صفوف من عناصر جاهزة (اشتراكات أو قناة) — الكاش بيخزّن العناصر بس عشان مفيش لامبدا بتاعة أكتر من شاشة */
    fun itemRows(items: List<NpItem>, onPick: (NpItem) -> Unit): List<Row> = items.map { v ->
        Row(v.title, YtAge.line(v.channel, YtAge.label(v)), v.thumb) { onPick(v) }
    }

    /** (v1883) فيديوهات قناة من رابطها — بيرجّع عناصر خام عشان تتخزّن في الكاش */
    fun channelItems(chUrl: String): List<NpItem> {
        if (chUrl.isBlank()) { LogStore.add("🎬 القناة: مفيش رابط قناة للفيديو"); return emptyList() }
        // (v2106 — طلب علي) «فيديوهات القناة» كانت فاضية دايمًا: RSS يوتيوب بيفشل/بيرجع فاضي كتير، وماكانش فيه بديل.
        // دلوقتي: 1) RSS الخفيف  2) لو فاضي أو فشل → صفحة القناة نفسها (NewPipe) بدل ما نسيب القايمة فاضية
        var cid: String? = null
        try { cid = YtRss.chanId(chUrl) ?: YtChanId.resolveNow(chUrl) } catch (e: Throwable) { LogStore.err("PlayerRail:chanId", e) }
        if (cid != null) {
            try {
                val l = YtRss.channelVideos(cid, chUrl).filter { it.kind == 0 }
                if (l.isNotEmpty()) return l
                LogStore.add("🎬 القناة: RSS فاضي لـ " + cid.take(10) + " — بجرّب صفحة القناة")
            } catch (e: Throwable) { LogStore.err("PlayerRail:chanRss", e) }
        } else LogStore.add("🎬 القناة: معرّف القناة مش معروف لـ " + chUrl.take(60) + " — بجرّب صفحة القناة")
        return try {
            val url = if (cid != null) "https://www.youtube.com/channel/" + cid else chUrl
            val l = YtNp.channel(url).first.items.filter { it.kind == 0 }.take(40)
            if (l.isEmpty()) LogStore.add("🎬 القناة: صفحة القناة رجعت فاضية لـ " + url.take(60))
            l
        } catch (e: Throwable) { LogStore.err("PlayerRail:chanPage", e); emptyList() }
    }

    /** (v2110 — طلب علي) «شاهد أيضاً» للفيديو الملتقط من المتصفح أو المحلي: عناصر يوتيوب (من قنوات اشتراكاتك بترتيب عشوائي) */
    fun seeAlsoYt(onPick: (NpItem) -> Unit): List<Row> {
        val (items, _) = subsItemsRaw()
        return itemRows(items.filter { it.kind == 0 }.shuffled().take(30), onPick)
    }

    /** (v1858 — بند ١٩) «اشتراكاتك»: اشتراكات المحرك (MeeTube) + فيد الحساب + RSS — بسقف زمني. null = فشل */
    fun subsRows(onPick: (NpItem) -> Unit): List<Row>? {
        val (items, anyOk) = subsItemsRaw()
        if (items.isEmpty()) return if (anyOk) emptyList() else null
        return itemRows(items, onPick)
    }

    /** (v1883 — طلب علي) نفس الجلب بس بيرجّع العناصر نفسها (بدون لامبدا) عشان الكاش الخلفي يخزّنها.
     *  second = المصادر ردّت فعلًا (حتى لو القايمة فاضية) — نفس تمييز subsRows بين «فاضي» و«فشل». */
    fun subsItemsRaw(): Pair<List<NpItem>, Boolean> {
        // (v2390) التلفزيون: اشتراكات الموبايل اللي وصلت هي المصدر الأول
        JoyApp.inst?.let { app ->
            if (DeviceUi.isTv(app)) {
                YtFeedStore.load(app); YtFeedStore.requestRefresh()
                val fromPhone = YtFeedStore.subs
                if (fromPhone.isNotEmpty()) return fromPhone to true
            }
        }
        val out = LinkedHashMap<String, NpItem>()
        var logged = false
        var anyOk = false
        val work = Thread {
            logged = try { YtAccount.loggedIn() } catch (_: Throwable) { false }
            try {
                if (YtMtFeed.usableCached()) {
                    var r = YtMtFeed.subs()
                    if (r != null) {
                        anyOk = true
                        r.items.filter { it.kind == 0 }.forEach { out[it.id] = it }
                        var guard = 0
                        while (r != null && r.next != null && out.size < 80 && guard++ < 8) {
                            val nx = try { YtMtFeed.more(r!!.next!!) } catch (e: Throwable) { LogStore.err("PlayerRail:subsMore2", e); null } ?: break
                            if (nx.items.isEmpty()) break
                            nx.items.filter { it.kind == 0 }.forEach { out[it.id] = it }
                            r = nx
                        }
                    }
                }
            } catch (e: Throwable) { LogStore.err("PlayerRail:mtSubs2", e) }
            try {
                if (logged) { val a = YtAccount.listFirst("FEsubscriptions"); anyOk = true; a.items.filter { it.kind == 0 || it.kind == 4 }.forEach { out[it.id] = it } }
            } catch (e: Throwable) { LogStore.err("PlayerRail:subsFeed2", e) }
            try {
                val f = YtRss.feed(YtStore.read(YtStore.SUBS), false, true)
                anyOk = true
                f.items.filter { it.kind == 0 }.forEach { out[it.id] = it }
            } catch (e: Throwable) { LogStore.err("PlayerRail:rss2", e) }
        }
        work.isDaemon = true; work.start()
        try { work.join(7000L); if (out.isEmpty()) work.join(20_000L) } catch (_: Throwable) {}   // (v2345) أول مرة الخلاصة بتاخد وقت
        return out.values.toList().distinctBy { it.id }.sortedByDescending { it.ts } to anyOk
    }

    /** (v1858 — بند ١٩) «اكمل المشاهدة» — يوتيوب + متصفح + محلي من سجل واحد مرتّب بآخر مشاهدة، والمخلص (٩٥٪+) بيتشال */
    fun continueRows(act: Activity, curYt: String?, curUri: String, onPick: (Recent) -> Unit): List<Row> {
        return Recents.merged(act, 60).filter { r ->
            val frac = if (r.durSec > 0.0 && r.posSec > 0.0) r.posSec / r.durSec else 0.0
            // (v1851 — A8) اللي ليه تقدّم حقيقي بس: مش صفر ومش خلص
            frac >= 0.02 && frac < PlayerLogic.DONE_FRAC && r.posSec > 10.0
        }.filter { r ->
            // (v1851 — A9) الفيديو اللي شغّال دلوقتي مش بيتعرض جوه القايمة
            val yid = Recents.ytIdOf(r)
            !(curYt != null && curYt.length == 11 && yid == curYt) && !(curUri.isNotEmpty() && r.uri == curUri)
        }.filter { r -> !DeviceUi.isTv(act) || TvRelated.reachable(act, r) }.map { r ->   // (v2374) عناصر الموبايل تظهر وهو متصل بس
            val yid = Recents.ytIdOf(r)
            val meta = listOf(
                if (yid != null) "يوتيوب" else if (r.uri.isNotEmpty()) "🎬 محلي" else "🌐 متصفح",
                if (r.posSec > 0.0 && r.durSec > 0.0) "وقفت عند " + fmtT(r.posSec) else "",
                YtAge.ageOf(r.ts)
            ).filter { it.isNotBlank() }.joinToString(" · ")
            // (v1857 — بند ١٦) العناصر المحلية كمان بتاخد صورة من الفيديو نفسه (كانت نص بس)
            Row(r.title.ifBlank { Recents.titleOf(r.id) }, meta,
                if (yid != null) "https://i.ytimg.com/vi/$yid/mqdefault.jpg" else "",
                false, if (yid == null) r.uri else "", (r.durSec * 1000.0).toLong()) { onPick(r) }
        }
    }

    /** (v1856 — بند ١٦) رقم الموسم/الحلقة من اسم الملف — عربي وإنجليزي. null = مش حلقة مسلسل */
    private class Ep(val season: Int, val ep: Int)

    private fun epOf(name0: String): Ep? {
        val t = StringBuilder(name0.length)
        for (c in name0) t.append(if (c in '\u0660'..'\u0669') ('0' + (c - '\u0660')) else c)
        val n = t.toString()
        Regex("(?i)s\\s*(\\d{1,2})\\s*[ ._-]*e\\s*(\\d{1,3})").find(n)?.let { m ->
            return Ep(m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
        Regex("(?i)(?<![0-9])(\\d{1,2})x(\\d{1,3})(?![0-9])").find(n)?.let { m ->
            return Ep(m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
        val ms = Regex("(?:الموسم|season)\\s*(\\d{1,2})", RegexOption.IGNORE_CASE).find(n)?.groupValues?.get(1)?.toIntOrNull()
        val he = Regex("(?:الحلقة|حلقة|episode|ep)\\s*[.\\-]?\\s*(\\d{1,3})", RegexOption.IGNORE_CASE).find(n)?.groupValues?.get(1)?.toIntOrNull()
        if (he != null) return Ep(ms ?: 1, he)
        return null
    }

    private fun seasonName(s: Int): String = when (s) {
        1 -> "الأول"; 2 -> "الثاني"; 3 -> "الثالث"; 4 -> "الرابع"; 5 -> "الخامس"
        6 -> "السادس"; 7 -> "السابع"; 8 -> "الثامن"; 9 -> "التاسع"; 10 -> "العاشر"
        else -> YtAge.num(s.toLong())
    }

    private fun fmtDur(s: Long): String = if (s <= 0) "" else if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60) else String.format(Locale.US, "%d:%02d", s / 60, s % 60)

    private fun fmtT(sec: Double): String {
        val t = sec.toLong().coerceAtLeast(0L)
        return if (t >= 3600) String.format(Locale.US, "%d:%02d:%02d", t / 3600, t % 3600 / 60, t % 60) else String.format(Locale.US, "%d:%02d", t / 60, t % 60)
    }

    /** (v1856 — بند ١٦) صورة مصغّرة من الفيديو المحلي نفسه: أول مرة بتتولّد، وبعدها متكاشة على الجهاز */
    object LocalThumb {
        private val memo = java.util.concurrent.ConcurrentHashMap<String, String>()
        fun get(ctx: android.content.Context, uri: String, durMs: Long): String {
            memo[uri]?.let { if (java.io.File(it).exists()) return it }
            val d = java.io.File(ctx.cacheDir, "lt").apply { try { mkdirs() } catch (_: Throwable) {} }
            val f = java.io.File(d, Integer.toHexString(uri.hashCode()) + ".jpg")
            if (f.exists() && f.length() > 1024L) { memo[uri] = f.absolutePath; return f.absolutePath }
            var r: android.media.MediaMetadataRetriever? = null
            try {
                r = android.media.MediaMetadataRetriever()
                r.setDataSource(ctx, android.net.Uri.parse(uri))
                val at = if (durMs > 8000L) durMs * 1000L / 10 else 2_000_000L
                val bmp = r.getFrameAtTime(at, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: r.frameAtTime ?: return ""
                val w = 320
                val h = (bmp.height * w / bmp.width.toFloat()).toInt().coerceAtLeast(1)
                val sc = android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true)
                java.io.FileOutputStream(f).use { sc.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, it) }
                try { bmp.recycle() } catch (_: Throwable) {}
                try { if (sc !== bmp) sc.recycle() } catch (_: Throwable) {}
                memo[uri] = f.absolutePath
                return f.absolutePath
            } catch (e: Throwable) { return "" } finally { try { r?.release() } catch (_: Throwable) {} }
        }
    }
}
