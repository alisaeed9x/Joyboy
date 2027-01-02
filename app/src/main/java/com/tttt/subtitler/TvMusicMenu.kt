package com.tttt.subtitler

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

/**
 * (v2430 — طلب علي) نوافذ موسيقى التلفزيون: لوحة التحكم، قائمة الموسيقى (تلفزيون + موبايل في فولدرات)،
 * إنشاء قائمة، والطابور. كلها Dialog: «رجوع» يقفلها، ومفيش حاجة وراها بتتداس.
 */
object TvMusicMenu {
    private const val KEY = "tv_playlists"

    private class Win(val a: Activity, title: String, widthDp: Int) {
        val th = Themes.current()
        val ui = Ui(a, th)
        val d = GDialog(a)
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        private var first: View? = null

        init {
            d.plain = true
            d.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val root = LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                background = ui.box(Glass.alpha(th.card, 0xF4), th.border, 18)
                setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(14))
            }
            root.addView(ui.text(title, 15f, th.primary, true).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, ui.dp(8)) })
            val sv = MaxHeightScroll(a, (a.resources.displayMetrics.heightPixels * 0.72f).toInt()).apply { addView(col) }
            root.addView(sv, LinearLayout.LayoutParams(-1, -2))
            d.setContentView(root)
            d.window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setGravity(Gravity.CENTER)
            }
            d.setOnShowListener {
                d.window?.setLayout(ui.dp(widthDp).coerceAtMost(a.resources.displayMetrics.widthPixels - ui.dp(40)), -2)
                first?.requestFocus()
            }
        }

        fun button(label: String, focus: Boolean = false, f: (TextView) -> Unit): TextView {
            val v = ui.text(label, 14f, th.text, true).apply {
                gravity = Gravity.CENTER
                setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END
                textDirection = View.TEXT_DIRECTION_FIRST_STRONG
                setPadding(ui.dp(10), ui.dp(11), ui.dp(10), ui.dp(11))
                background = ui.box(th.surface, th.border, 14)
                isFocusable = true; isClickable = true
            }
            v.setOnClickListener { try { f(v) } catch (e: Throwable) { LogStore.err("TvMusicMenu", e) } }
            TvFocus.selfRing(v, th.primary, a.resources.displayMetrics.density)
            if (focus || first == null) first = v
            return v
        }

        fun line(label: String, focus: Boolean = false, f: (TextView) -> Unit): TextView {
            val v = button(label, focus, f)
            col.addView(v, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(5) })
            return v
        }

        fun row(vararg views: View) {
            val r = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
            for (v in views) r.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = ui.dp(3); marginEnd = ui.dp(3) })
            col.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(8) })
        }

        fun note(t: String) { col.addView(ui.text(t, 12f, th.muted).apply { gravity = Gravity.CENTER; setPadding(0, ui.dp(4), 0, ui.dp(8)) }) }
        fun show() = d.show()
    }

    private fun repeatLabel() = when (MusicEngine.mode) { 1 -> "🔁 الكل"; 2 -> "🔂 دي بس"; else -> "➡ من غير تكرار" }
    private fun shuffleLabel() = if (MusicEngine.shuffle) "🔀 عشوائي ✓" else "🔀 عشوائي"
    private fun playLabel() = if (MusicEngine.isPlaying) "⏸" else "▶"

    /** لوحة التحكم — ٣ صفوف */
    fun controls(a: Activity, full: () -> Unit, exit: () -> Unit) {
        val w = Win(a, MusicEngine.current?.title ?: "الموسيقى", 460)
        val play = w.button(playLabel(), true) { v -> MusicEngine.toggle(); v.postDelayed({ v.text = playLabel() }, 250L) }
        w.row(w.button("⏮") { MusicEngine.step(-1) }, play, w.button("⏭") { MusicEngine.step(1) })
        w.row(
            w.button(shuffleLabel()) { v -> MusicEngine.toggleShuffle(); v.text = shuffleLabel() },
            w.button(repeatLabel()) { v -> MusicEngine.cycleMode(); v.text = repeatLabel() },
            w.button("🎵 قائمة الموسيقى") { library(a) },
            w.button("➕ إنشاء قائمة") { create(a) }
        )
        w.row(
            w.button("⤢ المشغّل الكامل") { w.d.dismiss(); full() },
            w.button("✖ خروج من الموسيقى") { w.d.dismiss(); exit() }
        )
        w.show()
    }

    private fun tvTracks(a: Activity): List<Track> =
        try { if (MusicScan.hasPermission(a)) MusicScan.cache ?: MusicScan.scan(a) else emptyList() } catch (e: Throwable) { LogStore.err("TvMusicMenu:scan", e); emptyList() }

    /** قائمة بأغاني: اختيار أغنية يشغّل من عندها */
    fun songs(a: Activity, title: String, list: List<Track>, current: Int = -1) {
        val w = Win(a, title, 420)
        if (list.isEmpty()) w.note("القايمة فاضية")
        list.forEachIndexed { i, t ->
            w.line((if (i == current) "▶ " else "") + t.title, i == current) {
                w.d.dismiss(); TvAudio.set("", ""); MusicEngine.play(a, list, i)
            }
        }
        w.show()
    }

    /** (v2431 — طلب علي) كل الموسيقى بتابات زي صفحة موسيقى الموبايل: الأغاني · الفولدرات · الفنانين · قوايمي */
    fun library(a: Activity, ask: Boolean = true, tab: Int = 0) {
        val w = Win(a, "🎵 قائمة الموسيقى", 520)
        val tv = tvTracks(a)
        val phone = TvAudio.lib
        val all = tv.map { it to "📺 " } + phone.map { it to "📱 " }
        val tabs = listOf("🎵 الأغاني", "📁 الفولدرات", "🎤 الفنانين", "⭐ قوايمي")
        w.row(*tabs.mapIndexed { i, n ->
            w.button((if (i == tab) "● " else "") + n, i == tab) { if (i != tab) { w.d.dismiss(); library(a, false, i) } }
        }.toTypedArray())
        fun group(name: String, list: List<Track>) = w.line("$name (${list.size})") { songs(a, name, list) }
        when (tab) {
            0 -> {
                val sorted = all.sortedBy { it.first.title.lowercase() }
                val list = sorted.map { it.first }
                sorted.take(400).forEachIndexed { i, (t, src) ->
                    w.line(src + t.title + if (t.artist.isNotBlank()) " — " + t.artist else "") { w.d.dismiss(); TvAudio.set("", ""); MusicEngine.play(a, list, i) }
                }
                if (list.size > 400) w.note("… و ${list.size - 400} كمان: افتحهم من الفولدرات أو الفنانين")
            }
            1 -> {
                for ((name, list) in tv.groupBy { it.folderName }) group("📺 $name", list)
                for ((name, list) in phone.groupBy { it.folderName }) group("📱 $name", list)
            }
            2 -> for ((name, list) in all.map { it.first }.groupBy { it.artist.ifBlank { "فنان غير معروف" } }.toSortedMap()) group("🎤 $name", list)
            else -> {
                val mine = saved(tv, phone)
                for ((name, list) in mine) group("⭐ $name", list)
                if (mine.isEmpty()) w.note("مفيش قوايم لسه")
                w.line("➕ إنشاء قائمة") { w.d.dismiss(); create(a) }
            }
        }
        // أغاني الموبايل بتتجاب لوحدها
        if (phone.isEmpty() && TvLink.phoneOn()) {
            if (ask) {
                TvAudio.onLib = { if (w.d.isShowing && !a.isDestroyed) { w.d.dismiss(); library(a, false, tab) } }
                TvAudio.wantLib = true
                w.note("⏳ بجيب أغاني الموبايل…")
            } else w.line("📱 هات أغاني الموبايل") { w.d.dismiss(); library(a, true, tab) }
        } else if (phone.isEmpty()) w.note("📱 الموبايل مش متصل")
        if (all.isEmpty()) w.note("مفيش أغاني")
        w.show()
    }

    /** إنشاء قائمة: علّم على الأغاني واحفظ */
    private fun create(a: Activity) {
        val w = Win(a, "➕ علّم على الأغاني", 420)
        val tv = tvTracks(a)
        val all = tv.map { it to false } + TvAudio.lib.map { it to true }
        val picked = LinkedHashSet<Int>()
        w.line("✔ حفظ القائمة", true) {
            if (picked.isEmpty()) { Notice.show(a, "علّم على أغنية الأول", 2000L); return@line }
            val arr = try { JSONArray(Cfg.str(KEY, "[]")) } catch (_: Exception) { JSONArray() }
            val items = JSONArray()
            for (i in picked) items.put(JSONObject().put("t", all[i].first.title).put("p", all[i].second))
            val name = "قائمة " + (arr.length() + 1)
            arr.put(JSONObject().put("n", name).put("s", items))
            Cfg.put(KEY, arr.toString())
            w.d.dismiss()
            Notice.show(a, "✅ اتحفظت «$name»", 2500L)
        }
        if (all.isEmpty()) w.note("مفيش أغاني — هات أغاني الموبايل من «قائمة الموسيقى»")
        all.forEachIndexed { i, (t, phone) ->
            val label = (if (phone) "📱 " else "📺 ") + t.title
            w.line("⬜ $label") { v -> if (!picked.add(i)) picked.remove(i); v.text = (if (i in picked) "✅ " else "⬜ ") + label }
        }
        w.show()
    }

    private fun saved(tv: List<Track>, phone: List<Track>): List<Pair<String, List<Track>>> = try {
        val arr = JSONArray(Cfg.str(KEY, "[]"))
        (0 until arr.length()).mapNotNull { n ->
            val o = arr.optJSONObject(n) ?: return@mapNotNull null
            val s = o.optJSONArray("s") ?: return@mapNotNull null
            val list = (0 until s.length()).mapNotNull { k ->
                val it0 = s.optJSONObject(k) ?: return@mapNotNull null
                (if (it0.optBoolean("p")) phone else tv).firstOrNull { t -> t.title == it0.optString("t") }
            }
            if (list.isEmpty()) null else o.optString("n") to list
        }
    } catch (e: Exception) { LogStore.err("TvMusicMenu:saved", e); emptyList() }
}
