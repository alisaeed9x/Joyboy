package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** (v1631) 💾 حلقات A-B محفوظة لكل فيديو: احفظ مقطع صعب/مفضل وارجع شغّله بحلقة في أي وقت.
 *  تخزين JSON على الجهاز (video_loops.json) بنفس نمط علامات الفيديو. المنطق النقي بيختبره vidloopstest. */
object VidLoops {
    data class Loop(val a: Long, val b: Long, val label: String, val ts: Long)

    private var loaded = false
    private val map = HashMap<String, ArrayList<Loop>>()
    private fun file(ctx: Context) = File(ctx.filesDir, "video_loops.json")

    /** دمج حلقة جديدة: لو بدايتها أقرب من ثانيتين لحلقة موجودة ← بيحدّثها، وإلا بيضيف ويرتّب. بيرفض المقلوبة/الصفرية. */
    fun merge(list: ArrayList<Loop>, l: Loop): Boolean {
        if (l.b <= l.a) return false
        val i = list.indexOfFirst { Math.abs(it.a - l.a) < 2000L }
        if (i >= 0) { list[i] = l; return false }
        list.add(l); list.sortBy { it.a }; return true
    }

    /** (v1671) ▶ قايمة تشغيل الحلقات بالتتابع: كل حلقة متكررة times مرة، بالترتيب — بترجع القايمة المفرّدة */
    fun playlist(loops: List<Loop>, times: Int): List<Loop> {
        if (times <= 0) return emptyList()
        val out = ArrayList<Loop>()
        for (l in loops.sortedBy { it.a }) repeat(times) { out.add(l) }
        return out
    }

    fun toJson(all: Map<String, List<Loop>>): String {
        val root = JSONObject()
        for ((k, ls) in all) {
            val arr = JSONArray()
            for (l in ls) arr.put(JSONObject().put("a", l.a).put("b", l.b).put("label", l.label).put("ts", l.ts))
            root.put(k, arr)
        }
        return root.toString()
    }

    fun fromJson(txt: String): Map<String, ArrayList<Loop>> {
        val out = HashMap<String, ArrayList<Loop>>()
        val root = JSONObject(txt)
        for (k in root.keys()) {
            val arr = root.optJSONArray(k) ?: continue
            val list = ArrayList<Loop>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val a = o.optLong("a", -1L); val b = o.optLong("b", -1L)
                if (a >= 0 && b > a) list.add(Loop(a, b, o.optString("label"), o.optLong("ts")))
            }
            if (list.isNotEmpty()) { list.sortBy { it.a }; out[k] = list }
        }
        return out
    }

    @Synchronized private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val f = file(ctx); if (!f.isFile) return
            map.putAll(fromJson(f.readText(Charsets.UTF_8)))
        } catch (e: Throwable) { LogStore.err("VidLoops:load", e) }
    }

    @Synchronized private fun save(ctx: Context) {
        try { file(ctx).writeText(toJson(map), Charsets.UTF_8) } catch (e: Throwable) { LogStore.err("VidLoops:save", e) }
    }

    @Synchronized fun all(ctx: Context, key: String): List<Loop> { load(ctx); return map[key]?.toList() ?: emptyList() }
    @Synchronized fun count(ctx: Context, key: String): Int { load(ctx); return map[key]?.size ?: 0 }

    @Synchronized fun add(ctx: Context, key: String, l: Loop): Boolean {
        load(ctx)
        val list = map.getOrPut(key) { ArrayList() }
        val fresh = merge(list, l)
        save(ctx)
        return fresh
    }

    /** (v1632) مسح كل حلقات فيديو */
    @Synchronized fun clear(ctx: Context, key: String) { load(ctx); if (map.remove(key) != null) save(ctx) }

    @Synchronized fun remove(ctx: Context, key: String, a: Long) {
        load(ctx)
        val list = map[key] ?: return
        list.removeAll { it.a == a }
        if (list.isEmpty()) map.remove(key)
        save(ctx)
    }
}
