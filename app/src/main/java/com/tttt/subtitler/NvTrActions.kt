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

    fun run(id: String, a: Activity, src: String, title: String, subs: () -> List<Sub>): Boolean {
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
            else -> return false
        }
        return true
    }
}
