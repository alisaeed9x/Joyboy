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

    /** صف واحد في أي قايمة من التلاتة */
    class Row(val title: String, val meta: String, val thumb: String, val onPick: () -> Unit)

    /** الأزرار: كبسولة صغيرة فوق بعض، بنفس ستايل كبسولة «وضع الصوت» في المشغّل */
    fun build(ui: Ui, showSee: Boolean, onNext: () -> Unit, onSubs: () -> Unit, onCont: () -> Unit): LinearLayout {
        val col = LinearLayout(ui.ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.START
        }
        fun pill(label: String, f: () -> Unit): TextView = ui.text(label, 12.5f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; includeFontPadding = false
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
            background = ui.box(0xCC242832.toInt(), 0x33FFFFFF, 20)
            alpha = 0.94f
            setOnClickListener { try { f() } catch (e: Throwable) { LogStore.err("PlayerRail:pill", e) } }
        }
        if (showSee) col.addView(pill("شاهد أيضاً", onNext), LinearLayout.LayoutParams(-2, -2))   // (v1849 — A1) الزرار مابيظهرش غير لما يبقى فيه حاجة يعرضها
        val top0 = if (showSee) 6 else 0
        col.addView(pill("اشتراكاتك", onSubs), LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(top0) })
        col.addView(pill("اكمل المشاهدة", onCont), LinearLayout.LayoutParams(-2, -2).apply { topMargin = ui.dp(6) })
        return col
    }

    /** قايمة واحدة للثلاثة: بتفتح فاضية بحالة «بجيب…» وتملّى نفسها من خيط خلفي. فاضية = رسالة صريحة، مش صمت */
    private fun sheet(act: Activity, ui: Ui, th: Theme, title: String, loading: String, load: () -> List<Row>?): Dialog {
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
                if (rows.isNullOrEmpty()) { st.text = "ما لقيتش حاجة هنا"; col.addView(st); return@runOnUiThread }
                for (r in rows.take(60)) col.addView(row(act, ui, th, r, dlg), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(6) })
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
        }
        val tc = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(ui.dp(10), 0, 0, 0) }
        tc.addView(ui.text(r.title, 13.5f, th.text, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        if (r.meta.isNotBlank()) tc.addView(ui.text(r.meta, 11.5f, th.muted).apply { setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END })
        row.addView(tc, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    /** «شاهد أيضاً» ليوتيوب — نفس مصدر لوحة «التالي» الموجود (مقترحات أو قايمة التشغيل اللي جاي منها) */
    fun showYtNext(act: Activity, ui: Ui, th: Theme, ytId: String, onPick: (NpItem) -> Unit) {
        sheet(act, ui, th, "👀 شاهد أيضاً", "⏳ بجيب الفيديوهات…") {
            val r = YtNext.fetch(ytId)
            r.first.filter { it.id != ytId }.map { v ->
                Row(v.title, listOf(v.channel, fmtDur(v.dur)).filter { it.isNotBlank() }.joinToString(" · "), v.thumb) { onPick(v) }
            }
        }
    }

    /** «شاهد أيضاً» لفيديو محلي — باقي فيديوهات نفس الفولدر */
    fun showLocal(act: Activity, ui: Ui, th: Theme, curUri: String, items: List<VideoItem>, onPick: (VideoItem) -> Unit) {
        sheet(act, ui, th, "👀 شاهد أيضاً", "⏳ بجهّز القايمة…") {
            items.filter { it.uri != curUri }.map { v -> Row(v.name, v.folderName, "") { onPick(v) } }
        }
    }

    /** «اشتراكاتك» — اشتراكات المحرك (MeeTube) الأول، وبعده فيد الحساب، وبعده RSS. كل مصدر منهم موجود في التطبيق أصلًا */
    fun showSubs(act: Activity, ui: Ui, th: Theme, onPick: (NpItem) -> Unit) {
        sheet(act, ui, th, "📺 اشتراكاتك", "⏳ بجيب اشتراكاتك…") {
            var list: List<NpItem> = emptyList()
            try { if (YtMtFeed.usableCached()) list = YtMtFeed.subs()?.items?.filter { it.kind == 0 } ?: emptyList() } catch (e: Throwable) { LogStore.err("PlayerRail:mtSubs", e) }
            if (list.isEmpty()) try {
                if (YtAccount.loggedIn()) { val a = YtAccount.listFirst("FEsubscriptions"); list = a.items.filter { it.kind == 0 || it.kind == 4 } }
            } catch (e: Throwable) { LogStore.err("PlayerRail:subsFeed", e) }
            if (list.isEmpty()) try { list = YtRss.feed(YtStore.read(YtStore.SUBS), false, true).items.filter { it.kind == 0 } } catch (e: Throwable) { LogStore.err("PlayerRail:rss", e) }
            list.distinctBy { it.id }.map { v ->
                Row(v.title, listOf(v.channel, YtAge.label(v)).filter { it.isNotBlank() }.joinToString(" · "), v.thumb) { onPick(v) }
            }
        }
    }

    /** «اكمل المشاهدة» — يوتيوب + متصفح + محلي من سجل واحد مرتّب بآخر مشاهدة، والمخلص (٩٥٪+) بيتشال */
    fun showContinue(act: Activity, ui: Ui, th: Theme, onPick: (Recent) -> Unit) {
        sheet(act, ui, th, "▶ اكمل المشاهدة", "⏳ بجمع اللي مكملتوش…") {
            Recents.merged(act, 60).filter { r ->
                val pct = if (r.durSec > 0.0 && r.posSec > 0.0) r.posSec * 100.0 / r.durSec else 0.0
                pct < 95.0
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

    private fun fmtT(sec: Double): String {
        val t = sec.toLong().coerceAtLeast(0L)
        return if (t >= 3600) String.format(Locale.US, "%d:%02d:%02d", t / 3600, t % 3600 / 60, t % 60) else String.format(Locale.US, "%d:%02d", t / 60, t % 60)
    }
}
