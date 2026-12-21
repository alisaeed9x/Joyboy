package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import com.devson.nvplayerlite.NvLive

/** (v2146) أزرار مشغّل Lite اللي تخزينها ومنطقها برّه Player.kt. بترجّع false لو الزرار مش بتاعها */
object NvTrActions {
    private fun say(a: Activity, m: String) { Notice.show(a, m, 2200L) }
    private fun pos(): Long = try { NvLive.act?.posNow() ?: 0L } catch (_: Throwable) { 0L }
    private fun seek(ms: Long) { try { NvLive.act?.seekNow(ms) } catch (_: Throwable) {} }
    private fun lineAt(subs: List<Sub>, ms: Long): Sub? = subs.firstOrNull { ms / 1000.0 >= it.start - 0.2 && ms / 1000.0 <= it.end + 0.5 }
    private fun text(s: Sub): String = s.translated.ifBlank { s.original }

    private fun pick(a: Activity, head: String, rows: List<String>, on: (Int) -> Unit) {
        AlertDialog.Builder(a).setTitle(head).setItems(rows.toTypedArray()) { _, i -> on(i) }.setNegativeButton("إغلاق", null).show()
    }

    private fun send(a: Activity, txt: String) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, txt)
        a.startActivity(Intent.createChooser(i, "📤 مشاركة"))
    }

    private fun clip(a: Activity, txt: String) {
        try {
            val cm = a.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Joyboy", txt))
            say(a, "📋 اتنسخ")
        } catch (e: Throwable) { LogStore.err("NvTr:clip", e); say(a, "⚠ النسخ فشل — النص كبير") }
    }

    private fun open(a: Activity, uri: String, title: String) {
        a.startActivity(Intent(a, a.javaClass).putExtra("url", uri).putExtra("title", title).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    private fun gotoTime(a: Activity) {
        val et = android.widget.EditText(a).apply { hint = "مثال 1:25:30 أو 12:05" }
        AlertDialog.Builder(a).setTitle("🎯 روح لوقت معيّن").setView(et)
            .setPositiveButton("روح") { _, _ ->
                val p = et.text.toString().trim().split(':').map { it.trim().toLongOrNull() }
                if (p.size in 1..3 && p.all { it != null && it >= 0 }) seek(p.fold(0L) { t, v -> t * 60 + (v ?: 0L) } * 1000L)
                else say(a, "⚠ الوقت مش مفهوم")
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun search(a: Activity, subs: List<Sub>) {
        val et = android.widget.EditText(a).apply { hint = "اكتب كلمة من الترجمة" }
        AlertDialog.Builder(a).setTitle("🔍 ابحث في الترجمة").setView(et)
            .setPositiveButton("دوّر") { _, _ ->
                val q = et.text.toString().trim()
                if (q.isEmpty()) return@setPositiveButton
                val hit = subs.filter { it.translated.contains(q, true) || it.original.contains(q, true) }
                if (hit.isEmpty()) say(a, "مفيش نتايج")
                else pick(a, "🔍 " + hit.size + " نتيجة", hit.map { PlayerLogic.clock((it.start * 1000).toLong()) + "  " + text(it) }) { i -> seek((hit[i].start * 1000).toLong()) }
            }.setNegativeButton("إلغاء", null).show()
    }

    // (v2147) التكرار: حلقة A-B أو الجملة الحالية. بتقف لوحدها لو الفيديو اتغيّر أو المشغّل اتقفل
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var loopSrc = ""; private var abA = -1L; private var abB = -1L
    private var lnA = -1L; private var lnB = -1L; private var lnLeft = 0
    private val tick = object : Runnable {
        override fun run() {
            if (NvLive.act == null || com.devson.nvplayerlite.NvTr.src != loopSrc) { reset(); return }
            val p = pos()
            if (lnLeft > 0) {
                if (p >= lnB) { val (left, back) = LoopLine.onCross(lnLeft); lnLeft = left; if (back) seek(lnA) }
            } else if (abA >= 0 && abB > abA) { if (p >= abB) seek(abA) }
            else return
            h.postDelayed(this, 200L)
        }
    }
    private fun reset() { h.removeCallbacks(tick); abA = -1L; abB = -1L; lnLeft = 0 }
    private fun watch() { h.removeCallbacks(tick); h.post(tick) }
    private fun bind(src: String) { if (loopSrc != src) { reset(); loopSrc = src } }

    private var sleeper: Runnable? = null
    private fun sleep(a: Activity) {
        val mins = listOf(0, 10, 20, 30, 45, 60, 90)
        pick(a, "😴 مؤقت النوم", mins.map { if (it == 0) "إلغاء المؤقت" else "بعد $it دقيقة" }) { i ->
            sleeper?.let { h.removeCallbacks(it) }; sleeper = null
            if (mins[i] == 0) say(a, "المؤقت اتلغى")
            else { val r = Runnable { sleeper = null; try { NvLive.act?.pauseNow() } catch (_: Throwable) {} }; sleeper = r; h.postDelayed(r, mins[i] * 60_000L); say(a, "😴 هيقف بعد " + mins[i] + " دقيقة") }
        }
    }

    private var slowBack: Runnable? = null
    private var slowPrev = 1f
    private fun slow(a: Activity, s: Sub) {
        val act = NvLive.act ?: return
        slowBack?.let { h.removeCallbacks(it); act.setSpeedNow(slowPrev) }
        slowPrev = act.speedNow()
        val sp = (slowPrev * 0.65f).coerceIn(0.5f, 1.0f)
        seek((s.start * 1000).toLong()); act.setSpeedNow(sp); act.resumeNow()
        val r = Runnable { slowBack = null; NvLive.act?.setSpeedNow(slowPrev) }
        slowBack = r; h.postDelayed(r, ((s.end - s.start) * 1000 / sp).toLong().coerceIn(800L, 20_000L))
    }

    fun run(id: String, a: Activity, src: String, title: String, vid: () -> String, subs: () -> List<Sub>): Boolean {
        val app = a.applicationContext
        when (id) {
            "mark_here" -> {
                val ms = pos()
                val label = lineAt(subs(), ms)?.let { text(it) }?.take(80)
                VidMarks.add(app, src, VidMarks.Mark(ms, if (label.isNullOrBlank()) "علامة" else label, System.currentTimeMillis()))
                say(a, "🔖 علامة اتحفظت عند " + PlayerLogic.clock(ms))
            }
            "marks" -> {
                val l = VidMarks.all(app, src)
                if (l.isEmpty()) say(a, "مفيش علامات على الفيديو ده")
                else pick(a, "🏷 علامات الفيديو", l.map { PlayerLogic.clock(it.ms) + "  " + it.label }) { i -> seek(l[i].ms) }
            }
            "save_sent" -> {
                val s = lineAt(subs(), pos())
                if (s == null || s.original.isBlank()) say(a, "قف على جملة الأول")
                else { SavedLines.add(app, src, title, (s.start * 1000).toLong(), s.original.trim(), s.translated.trim()); say(a, "📌 الجملة اتحفظت") }
            }
            "saved_sents" -> {
                val l = SavedLines.all(app).filter { !Protected.hide(it.title, it.uri, it.uri) }.take(50)
                if (l.isEmpty()) say(a, "مفيش جمل محفوظة")
                else pick(a, "📑 الجمل المحفوظة", l.map { PlayerLogic.clock(it.startMs) + "  " + it.translated.ifBlank { it.original } + "\n" + it.title }) { i ->
                    if (l[i].uri == src) seek(l[i].startMs) else open(a, l[i].uri, l[i].title)
                }
            }
            "watch_later" -> { VidQueue.add(app, src, title); say(a, "🛋 اتحفظ في «شوفها بعدين»") }
            "watchlist" -> {
                val l = VidQueue.all(app).filter { !Protected.hide(it.title, it.uri, it.uri) }
                if (l.isEmpty()) say(a, "القايمة فاضية")
                else pick(a, "🗒 قايمة المشاهدة", l.map { it.title }) { i -> open(a, l[i].uri, l[i].title) }
            }
            "add_list" -> PlayQueueUi.add(a, src, title)
            "list" -> PlayQueueUi.show(a)
            "goto_time" -> gotoTime(a)
            "skip_intro" -> {
                val first = subs().minByOrNull { it.start }
                if (first == null) say(a, "مفيش ترجمة على الفيديو ده")
                else if (pos() >= (first.start * 1000).toLong() - 1500L) say(a, "انت عديت أول جملة خلاص")
                else seek((first.start * 1000).toLong())
            }
            "copy_sent", "share_sent" -> {
                val ms = pos()
                val s = lineAt(subs(), ms)
                if (s == null) say(a, "مفيش جملة ظاهرة دلوقتي")
                else { val t = ClipText.build(s.translated, s.original, title, ms); if (id == "share_sent") send(a, t) else clip(a, t) }
            }
            "copy_video" -> {
                val l = subs()
                if (l.isEmpty()) say(a, "مفيش ترجمة على الفيديو ده") else clip(a, l.joinToString("\n") { text(it) })
            }
            "search_tr" -> { val l = subs(); if (l.isEmpty()) say(a, "مفيش ترجمة على الفيديو ده") else search(a, l) }
            "ab_a" -> {
                bind(src); lnLeft = 0
                if (abA >= 0 && abB > abA) { reset(); say(a, "✖ الحلقة اتلغت") }
                else { abA = pos(); abB = -1L; say(a, "🅰 " + PlayerLogic.clock(abA)) }
            }
            "ab_b" -> {
                bind(src); val p = pos()
                if (abA < 0 || p <= abA) say(a, "عيّن نقطة أ الأول")
                else { lnLeft = 0; abB = p; say(a, "🔁 " + PlayerLogic.clock(abA) + " ← " + PlayerLogic.clock(abB) + " · دوس 🅰 تاني للإلغاء"); watch() }
            }
            "ab_save" -> {
                bind(src)
                if (abA < 0 || abB <= abA) say(a, "عيّن أ و ب الأول")
                else {
                    val label = lineAt(subs(), abA)?.let { text(it) }?.take(60) ?: "حلقة"
                    VidLoops.add(app, src, VidLoops.Loop(abA, abB, label, System.currentTimeMillis())); say(a, "🧷 الحلقة اتحفظت")
                }
            }
            "ab_saved" -> {
                val l = VidLoops.all(app, src)
                if (l.isEmpty()) say(a, "مفيش حلقات محفوظة للفيديو ده")
                else pick(a, "🎒 حلقاتي المحفوظة", l.map { PlayerLogic.clock(it.a) + " ← " + PlayerLogic.clock(it.b) + "  " + it.label }) { i ->
                    bind(src); lnLeft = 0; abA = l[i].a; abB = l[i].b; seek(abA); watch()
                }
            }
            "loop_sent" -> {
                bind(src)
                if (lnLeft > 0) { lnLeft = 0; say(a, "✖ تكرار الجملة اتلغى") }
                else {
                    val s = lineAt(subs(), pos())
                    if (s == null) say(a, "مفيش جملة ظاهرة دلوقتي")
                    else { lnA = (s.start * 1000).toLong(); lnB = (s.end * 1000).toLong(); lnLeft = LoopLine.REPS; seek(lnA); say(a, "🔁 الجملة هتتكرر " + LoopLine.REPS + " مرات"); watch() }
                }
            }
            "slow_sent" -> { val s = lineAt(subs(), pos()); if (s == null) say(a, "قف على جملة الأول") else slow(a, s) }
            "sleep" -> sleep(a)
            "rate" -> {
                val key = vid()
                val cur = LibRate.get(app, key)
                pick(a, "⭐ قيّم الفيديو", (0..5).map { (if (it == cur) "✓ " else "") + if (it == 0) "من غير تقييم" else "★".repeat(it) }) { i -> LibRate.set(app, key, i); say(a, "⭐ اتحفظ") }
            }
            else -> return false
        }
        return true
    }
}
