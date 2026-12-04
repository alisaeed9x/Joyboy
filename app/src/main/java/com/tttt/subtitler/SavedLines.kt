package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** (v1664) 📌 الجمل المحفوظة: احفظ أي جملة (أصلي + ترجمة + الفيديو + مكانها) وارجع ليها —
 *  أوسع من دفتر الكلمات: الجملة كلها بسياقها. تخزين JSON (saved_lines.json). المنطق النقي بيختبره savedlinestest. */
object SavedLines {
    data class Line(val uri: String, val title: String, val startMs: Long, val original: String, val translated: String, val ts: Long)

    private var loaded = false
    private val list = ArrayList<Line>()
    private fun file(ctx: Context) = File(ctx.filesDir, "saved_lines.json")

    /** إضافة: نفس الفيديو+الجملة الأصلية (±ثانية) ← بيحدّث بدل التكرار. بيرفض الفاضي */
    fun put(l: ArrayList<Line>, it: Line): Boolean {
        if (it.original.isBlank()) return false
        val i = l.indexOfFirst { o -> o.uri == it.uri && o.original == it.original && Math.abs(o.startMs - it.startMs) < 1000L }
        if (i >= 0) { l[i] = it; return false }
        l.add(0, it)   // الأحدث فوق
        return true
    }

    fun toJson(l: List<Line>): String {
        val arr = JSONArray()
        for (it in l) arr.put(JSONObject().put("uri", it.uri).put("title", it.title).put("startMs", it.startMs).put("original", it.original).put("translated", it.translated).put("ts", it.ts))
        return arr.toString()
    }

    fun fromJson(txt: String): ArrayList<Line> {
        val out = ArrayList<Line>()
        val arr = JSONArray(txt)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val og = o.optString("original")
            if (og.isNotBlank()) out.add(Line(o.optString("uri"), o.optString("title"), o.optLong("startMs"), og, o.optString("translated"), o.optLong("ts")))
        }
        return out
    }

    /** تصدير نصي للمشاركة */
    fun exportText(l: List<Line>): String {
        val sb = StringBuilder("📌 جمل محفوظة (" + l.size + ")")
        for (it in l) {
            sb.append('\n').append("— «").append(it.original.trim()).append('»')
            if (it.translated.isNotBlank()) sb.append('\n').append("  ").append(it.translated.trim())
            sb.append('\n').append("  🎬 ").append(it.title).append(" · ").append(PlayerLogic.clock(it.startMs))
        }
        return sb.toString()
    }

    private fun ensure(ctx: Context) {
        if (loaded) return
        loaded = true
        try { val f = file(ctx); if (f.isFile) list.addAll(fromJson(f.readText(Charsets.UTF_8))) } catch (e: Throwable) { LogStore.err("SavedLines:load", e) }
    }

    private fun persist(ctx: Context) { try { file(ctx).writeText(toJson(list), Charsets.UTF_8) } catch (e: Throwable) { LogStore.err("SavedLines:save", e) } }

    fun all(ctx: Context): List<Line> { ensure(ctx); return ArrayList(list) }
    fun size(ctx: Context): Int { ensure(ctx); return list.size }

    fun add(ctx: Context, uri: String, title: String, startMs: Long, original: String, translated: String): Boolean {
        ensure(ctx)
        val fresh = put(list, Line(uri, title, startMs, original, translated, System.currentTimeMillis()))
        persist(ctx)
        LogStore.add("📌 جملة " + (if (fresh) "اتحفظت" else "اتحدّثت") + " («" + original.take(40) + "») — المجموع " + list.size)
        return fresh
    }

    fun remove(ctx: Context, it: Line) {
        ensure(ctx)
        list.removeAll { o -> o.uri == it.uri && o.original == it.original && o.startMs == it.startMs }
        persist(ctx)
    }

    fun clear(ctx: Context) { ensure(ctx); list.clear(); try { file(ctx).delete() } catch (_: Throwable) {} }
}
