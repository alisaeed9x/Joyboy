package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bumptech.glide.Glide
import java.util.Locale

/**
 * (v1844 — بطلب علي) الأزرار التلاتة على أقصى يسار المشغّل: «شاهد أيضاً» · «اشتراكاتك» · «اكمل المشاهدة».
 * بتتحط جوه chromeFrame فبتظهر وتختفي مع أزرار المشغّل زيها بالظبط (ومش موجودة خالص في PiP).
 * مفيش منطق تشغيل هنا: كل صف بيرجّع للمشغّل اللي يعمل اللي هو عارفه أصلًا،
 * وكل مصدر بيانات مستخدم هنا هو نفس مصدره الموجود في التطبيق (YtNext / YtMtFeed / YtRss / Recents).
 */
object PlayerRail {

    /** صف واحد في أي قايمة من التلاتة — header = عنوان مجموعة (مش فيديو) · localUri = صورة مصغّرة من الفيديو نفسه */
    class Row(val title: String, val meta: String, val thumb: String,
              val header: Boolean = false, val localUri: String = "", val durMs: Long = 0L, val onPick: () -> Unit)

    /** الأزرار: كبسولة صغيرة فوق بعض، بنفس ستايل كبسولة «وضع الصوت» في المشغّل */
    fun build(ui: Ui, showSee: Boolean, onNext: () -> Unit, onSubs: () -> Unit, onCont: () -> Unit): LinearLayout {
        val col = LinearLayout(ui.ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.START
        }
        // (v1851 — بطلب علي) بنفس شكل ومساحة أزرار المشغّل: أيقونة + نص، نفس الحجم والحدّ والحشو، وكلها بنفس العرض
        fun pill(icon: String, label: String, f: () -> Unit): TextView = ui.text(icon + "  " + label, 13f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START; includeFontPadding = false
            setPadding(ui.dp(14), ui.dp(9), ui.dp(14), ui.dp(9))
            background = ui.box(0xCC242832.toInt(), 0x33FFFFFF, 20)
            alpha = 0.96f; minWidth = ui.dp(132); layoutDirection = View.LAYOUT_DIRECTION_RTL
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
        if (showSee) col.addView(pill("👀", "شاهد أيضاً", onNext), LinearLayout.LayoutParams(-2, -2))   // (v1849 — A1) الزرار مابيظهرش غير لما يبقى فيه حاجة يعرضها
        val top0 = if (showSee) 6 else 0
        col.addView(pill("📺", "اشتراكاتك", onSubs), LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(top0) })
        col.addView(pill("▶", "اكمل المشاهدة", onCont), LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(6) })
        return col
    }

    /** قايمة واحدة للثلاثة: بتفتح فاضية بحالة «بجيب…» وتملّى نفسها من خيط خلفي. فاضية = رسالة صريحة، مش صمت */
    private fun sheet(act: Activity, ui: Ui, th: Theme, title: String, loading: String, emptyMsg: () -> String, failMsg: String, retry: (() -> Unit)?, load: () -> List<Row>?): Dialog {
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2)) }
        val st = ui.text(loading, 14f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(22), 0, ui.dp(22)) }
        col.addView(st)
        val dlg = ui.sheet(act, title, listOf<View>(col))
        dlg.show()
        Thread {
            val rows = try { load() } catch (e: Throwable) { LogStore.err("PlayerRail:load", e); null }
            act.runOnUiThread {
                if (act.isFinishing || act.isDestroyed || !dlg.isShowing) return@runOnUiThread
                col.removeAllViews()
                // (v1851 — A2/A7) «فشل الجلب» و«مفيش حاجة فعلًا» بقوا رسالتين مختلفين، والفشل فيه «جرّب تاني»
                if (rows == null) {
                    st.text = "⚠ " + failMsg + (if (retry != null) "\n(دوس هنا تجرّب تاني)" else "")
                    st.setOnClickListener { if (retry != null) { try { dlg.dismiss() } catch (_: Throwable) {}; retry.invoke() } }
                    col.addView(st); return@runOnUiThread
                }
                if (rows.isEmpty()) { st.text = emptyMsg(); st.setOnClickListener(null); col.addView(st); return@runOnUiThread }
                for (r in rows.take(300)) {   // (v1854) كان بيقف عند ٦٠ صف
                    if (r.header) col.addView(head(act, ui, th, r.title), LinearLayout.LayoutParams(-1, -2).apply { topMargin = ui.dp(10); bottomMargin = ui.dp(2) })
                    else col.addView(row(act, ui, th, r, dlg), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
                }
            }
        }.apply { isDaemon = true }.start()
        return dlg
    }

    private fun row(act: Activity, ui: Ui, th: Theme, r: Row, dlg: Dialog): View {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(ui.dp(8), ui.dp(7), ui.dp(8), ui.dp(7))
            background = ui.box(0x14808080, th.border, 12)
            setOnClickListener {
                try { dlg.dismiss() } catch (_: Throwable) {}
                try { r.onPick() } catch (e: Throwable) { LogStore.err("PlayerRail:pick", e) }
            }
        }
        if (r.thumb.isNotBlank()) {
            val img = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.BLACK) }
            try { Glide.with(act).load(r.thumb).into(img) } catch (_: Throwable) {}
            row.addView(img, LinearLayout.LayoutParams(ui.dp(112), ui.dp(63)))
        } else if (r.localUri.isNotBlank()) {   // (v1856 — بند ١٦) صورة مصغّرة من الفيديو المحلي نفسه (بتتولّد وتتكاش في الخلفية)
            val img = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(0xFF15161A.toInt()) }
            row.addView(img, LinearLayout.LayoutParams(ui.dp(112), ui.dp(63)))
            val u = r.localUri; val d = r.durMs
            Thread { val f = LocalThumb.get(act, u, d); if (f.isNotBlank()) act.runOnUiThread { try { Glide.with(act).load(java.io.File(f)).centerCrop().into(img) } catch (_: Throwable) {} } }.apply { isDaemon = true }.start()
        }
        val tc = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(ui.dp(10), 0, 0, 0) }
        tc.addView(ui.text(r.title, 13.5f, th.text, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        if (r.meta.isNotBlank()) tc.addView(ui.text(r.meta, 11.5f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
        row.addView(tc, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    /** عنوان مجموعة جوه الشيت */
    private fun head(act: Activity, ui: Ui, th: Theme, t: String): TextView = ui.text(t, 13f, th.text, true).apply {
        setPadding(ui.dp(8), ui.dp(2), ui.dp(8), ui.dp(2))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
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

    /** «شاهد أيضاً» لفيديو محلي — باقي فيديوهات نفس الفولدر */
    fun showLocal(act: Activity, ui: Ui, th: Theme, curUri: String, items: List<VideoItem>, onPick: (VideoItem) -> Unit) {
        sheet(act, ui, th, "👀 شاهد أيضاً", "⏳ بجهّز القايمة…", { "مفيش فيديوهات تانية في نفس الفولدر" }, "ما قدرتش أجهّز القايمة", null) {
            val others = items.filter { it.uri != curUri }
            if (others.isEmpty()) return@sheet emptyList()
            fun r1(v: VideoItem) = Row(v.name, listOf(v.folderName, fmtDur(v.durMs / 1000L)).filter { it.isNotBlank() }.joinToString(" · "), "", false, v.uri, v.durMs) { onPick(v) }
            val curEp = items.firstOrNull { it.uri == curUri }?.let { epOf(it.name) }
            val tagged = others.map { it to epOf(it.name) }
            // (v1856 — بند ١٦) تجميع الحلقات المتتالية في فولدرات — بس لما يكون فيه ترقيم حلقات فعلي
            if (curEp == null || tagged.count { it.second != null } < 2) return@sheet others.map { r1(it) }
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
            out
        }
    }

    /** «اشتراكاتك» — اشتراكات المحرك (MeeTube) الأول، وبعده فيد الحساب، وبعده RSS. كل مصدر منهم موجود في التطبيق أصلًا */
    fun showSubs(act: Activity, ui: Ui, th: Theme, onPick: (NpItem) -> Unit) {
        val open = { showSubs(act, ui, th, onPick) }
        var logged = false; var anyOk = false
        sheet(act, ui, th, "📺 اشتراكاتك", "⏳ بجيب اشتراكاتك…", {
            when {
                !logged -> "مش مسجّل دخول يوتيوب — سجّل دخولك عشان تشوف اشتراكاتك"
                !anyOk -> "ما قدرتش أجيب الاشتراكات دلوقتي — يمكن النت قطع"
                else -> "حسابك مفيهوش اشتراكات لسه"
            }
        }, "ما قدرتش أجيب اشتراكاتك", open) {
            // (v1851 — A6) المصادر التلاتة بتتدمج مع بعض بدل ما يكونوا بدائل: مصدر قصير مكانش بيغطّي على الباقي
            // (v1856 — بند ١٥) سقف زمني: الزرار مايفضلش واقف على «بجيب اشتراكاتك» لو النت معلّق (بتحصل مع الفيديو المحلي)
            val out = LinkedHashMap<String, NpItem>()
            logged = try { YtAccount.loggedIn() } catch (_: Throwable) { false }
            val work = Thread {
            try {
                if (YtMtFeed.usableCached()) {
                    var r = YtMtFeed.subs()
                    if (r != null) {
                        anyOk = true
                        r.items.filter { it.kind == 0 }.forEach { out[it.id] = it }
                        // (v1851 — A4) بتكمّل لآخر الصفحات — كانت بتجيب أول صفحة بس (١٠–١٥ فيديو) وبعدها تقف
                        var guard = 0
                        while (r != null && r.next != null && out.size < 80 && guard++ < 8) {
                            val nx = try { YtMtFeed.more(r!!.next!!) } catch (e: Throwable) { LogStore.err("PlayerRail:subsMore", e); null } ?: break
                            if (nx.items.isEmpty()) break
                            nx.items.filter { it.kind == 0 }.forEach { out[it.id] = it }
                            r = nx
                        }
                    }
                }
            } catch (e: Throwable) { LogStore.err("PlayerRail:mtSubs", e) }
            try {
                if (logged) { val a = YtAccount.listFirst("FEsubscriptions"); anyOk = true; a.items.filter { it.kind == 0 || it.kind == 4 }.forEach { out[it.id] = it } }
            } catch (e: Throwable) { LogStore.err("PlayerRail:subsFeed", e) }
            try { val f = YtRss.feed(YtStore.read(YtStore.SUBS), false, true); anyOk = true; f.items.filter { it.kind == 0 }.forEach { out[it.id] = it } } catch (e: Throwable) { LogStore.err("PlayerRail:rss", e) }
            }
            work.isDaemon = true; work.start()
            try { work.join(7000L) } catch (_: Throwable) {}   // (v1856 — بند ١٥) أقصى ٧ ثواني وبعدها بنعرض اللي وصل
            if (out.isEmpty() && !anyOk) return@sheet null
            val list = out.values.toList().distinctBy { it.id }.sortedByDescending { it.ts }   // (v1854) الدمج بالتاريخ مش بترتيب المصدر
            list.map { v ->
                Row(v.title, YtAge.line(v.channel, YtAge.label(v)), v.thumb) { onPick(v) }
            }
        }
    }

    /** «اكمل المشاهدة» — يوتيوب + متصفح + محلي من سجل واحد مرتّب بآخر مشاهدة، والمخلص (٩٥٪+) بيتشال */
    fun showContinue(act: Activity, ui: Ui, th: Theme, curYt: String?, curUri: String, onPick: (Recent) -> Unit) {
        sheet(act, ui, th, "▶ اكمل المشاهدة", "⏳ بجمع اللي مكملتوش…", { "مفيش حاجة مكملتوهاش — كل اللي بدأته خلص" }, "ما قدرتش أقرا سجل المشاهدة", null) {
            Recents.merged(act, 60).filter { r ->
                val frac = if (r.durSec > 0.0 && r.posSec > 0.0) r.posSec / r.durSec else 0.0
                // (v1851 — A8) اللي ليه تقدّم حقيقي بس: مش صفر ومش خلص — كان بيحط فيديوهات لسه ما اتفرجتش خالص
                frac >= 0.02 && frac < PlayerLogic.DONE_FRAC && r.posSec > 10.0
            }.filter { r ->
                // (v1851 — A9) الفيديو اللي شغّال دلوقتي مش بيتعرض جوه القايمة
                val yid = Recents.ytIdOf(r)
                !(curYt != null && curYt.length == 11 && yid == curYt) && !(curUri.isNotEmpty() && r.uri == curUri)
            }.map { r ->
                val yid = Recents.ytIdOf(r)
                val meta = listOf(
                    if (yid != null) "يوتيوب" else if (r.uri.isNotEmpty()) "🎬 محلي" else "🌐 متصفح",
                    if (r.posSec > 0.0 && r.durSec > 0.0) "وقفت عند " + fmtT(r.posSec) else "",
                    YtAge.ageOf(r.ts)
                ).filter { it.isNotBlank() }.joinToString(" · ")
                Row(r.title.ifBlank { Recents.titleOf(r.id) }, meta, if (yid != null) "https://i.ytimg.com/vi/$yid/mqdefault.jpg" else "") { onPick(r) }
            }
        }
    }

    private fun fmtDur(s: Long): String = if (s <= 0) "" else if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60) else String.format(Locale.US, "%d:%02d", s / 60, s % 60)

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

    private fun fmtT(sec: Double): String {
        val t = sec.toLong().coerceAtLeast(0L)
        return if (t >= 3600) String.format(Locale.US, "%d:%02d:%02d", t / 3600, t % 3600 / 60, t % 60) else String.format(Locale.US, "%d:%02d", t / 60, t % 60)
    }
}
