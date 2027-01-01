package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** (v1648) 📺 قايمة «شوفها بعدين»: علّم أي فيديو وارجع له من المشغّل في أي وقت — ▶ يشغّله مكان الحالي، 🗑 يشيله.
 *  تخزين JSON على الجهاز (watch_queue.json) بنفس نمط الحلقات المحفوظة. المنطق النقي بيختبره vidqueuetest. */
object VidQueue {
    data class Item(val uri: String, val title: String, val ts: Long)

    private var loaded = false
    private val list = ArrayList<Item>()
    private fun file(ctx: Context) = File(ctx.filesDir, "watch_queue.json")

    /** إضافة للقايمة: الموجود بنفس الـ URI بيتحدث عنوانه ووقته، والجديد بيتضاف في الآخر. بيرفض URI الفاضي. */
    fun put(l: ArrayList<Item>, it: Item): Boolean {
        if (it.uri.isBlank()) return false
        val i = l.indexOfFirst { o -> o.uri == it.uri }
        if (i >= 0) { l[i] = it; return false }
        l.add(it); return true
    }

    fun toJson(l: List<Item>): String {
        val arr = JSONArray()
        for (it in l) arr.put(JSONObject().put("uri", it.uri).put("title", it.title).put("ts", it.ts))
        return arr.toString()
    }

    /** (v1673) ▶ تشغيل القايمة بالتتابع: الفيديو اللي بعد الحالي في القايمة (null لو الحالي مش فيها أو هو الأخير). */
    fun nextAfter(l: List<Item>, current: String?): Item? {
        if (current == null) return null
        val i = l.indexOfFirst { it.uri == current }
        if (i < 0) return null
        return l.getOrNull(i + 1)
    }

    fun fromJson(txt: String): ArrayList<Item> {
        val out = ArrayList<Item>()
        val arr = JSONArray(txt)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val u = o.optString("uri")
            if (u.isNotBlank()) out.add(Item(u, o.optString("title"), o.optLong("ts")))
        }
        return out
    }

    private fun ensure(ctx: Context) {
        if (loaded) return
        loaded = true
        try { val f = file(ctx); if (f.exists()) list.addAll(fromJson(f.readText())) } catch (e: Throwable) { LogStore.err("VidQueue:load", e) }
    }

    private fun persist(ctx: Context) {
        try { file(ctx).writeText(toJson(list)) } catch (e: Throwable) { LogStore.err("VidQueue:save", e) }
    }

    fun all(ctx: Context): List<Item> { ensure(ctx); return ArrayList(list) }
    fun size(ctx: Context): Int { ensure(ctx); return list.size }

    /** بيرجع true لو اتضاف جديد، false لو تحدّث موجود */
    fun add(ctx: Context, uri: String, title: String): Boolean {
        ensure(ctx)
        val fresh = put(list, Item(uri, title, System.currentTimeMillis()))
        persist(ctx)
        LogStore.add("📺 شوفها بعدين: " + (if (fresh) "اتضاف" else "اتحدّث") + " «" + title.take(40) + "» — القايمة " + list.size)
        return fresh
    }

    fun remove(ctx: Context, uri: String) {
        ensure(ctx)
        list.removeAll { it.uri == uri }
        persist(ctx)
        LogStore.add("📺 شوفها بعدين: اتشال «" + uri.takeLast(30) + "» — القايمة " + list.size)
    }

    fun clear(ctx: Context) { ensure(ctx); list.clear(); try { file(ctx).delete() } catch (_: Throwable) {} }
}
