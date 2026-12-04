package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** (v1613) 🔖 علامات الفيديو: احفظ أي لحظة (الجملة الظاهرة بتتحط وصفًا تلقائيًا) وارجع لها بضغطة.
 *  التخزين JSON على الجهاز لكل فيديو (مفتاح = الـuri). المنطق النقي (merge/parse/serialize) بيختبره vidmarkstest على JVM. ما اتجرّبش على جهاز. */
object VidMarks {
    data class Mark(val ms: Long, val label: String, val ts: Long, val note: String = "")   // (v1650) note: ملاحظة المستخدم على العلامة (اختيارية)

    private var loaded = false
    /** مفتاح الفيديو ← قايمة علاماته (مرتبة بالزمن) */
    private val map = HashMap<String, ArrayList<Mark>>()
    private fun file(ctx: Context) = File(ctx.filesDir, "video_marks.json")

    /** دمج علامة جديدة: أقرب من ٥ ثواني لعلامة موجودة ← بيحدّثها (مكانها + وصفها)، وإلا بيضيف ويرتّب */
    /** (v1627) تصدير العلامات كنص للمشاركة/النسخ: عنوان + سطر لكل علامة (وقت · وصف) */
    fun exportText(title: String, marks: List<Mark>): String {
        val sb = StringBuilder("🔖 علامات «" + title.trim() + "»")
        for (m in marks) {
            sb.append('\n').append(PlayerLogic.clock(m.ms)).append("  ·  ").append(m.label)
            if (m.note.isNotBlank()) sb.append('\n').append("    📝 ").append(m.note)
        }
        return sb.toString()
    }

    fun merge(list: ArrayList<Mark>, m: Mark): Boolean {
        val i = list.indexOfFirst { Math.abs(it.ms - m.ms) < 5000L }
        if (i >= 0) { list[i] = m; return false }
        list.add(m); list.sortBy { it.ms }; return true
    }

    fun toJson(all: Map<String, List<Mark>>): String {
        val root = JSONObject()
        for ((k, ms) in all) {
            val arr = JSONArray()
            for (m in ms) arr.put(JSONObject().put("ms", m.ms).put("label", m.label).put("ts", m.ts).put("note", m.note))
            root.put(k, arr)
        }
        return root.toString()
    }

    fun fromJson(txt: String): Map<String, ArrayList<Mark>> {
        val out = HashMap<String, ArrayList<Mark>>()
        val root = JSONObject(txt)
        for (k in root.keys()) {
            val arr = root.optJSONArray(k) ?: continue
            val list = ArrayList<Mark>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optLong("ms", -1L) >= 0) list.add(Mark(o.optLong("ms"), o.optString("label"), o.optLong("ts"), o.optString("note")))   // note غايبة في النسخ القديمة ← ""
            }
            list.sortBy { it.ms }
            if (list.isNotEmpty()) out[k] = list
        }
        return out
    }

    @Synchronized private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val f = file(ctx); if (!f.isFile) return
            map.putAll(fromJson(f.readText(Charsets.UTF_8)))
        } catch (e: Throwable) { LogStore.err("VidMarks:load", e) }
    }

    @Synchronized private fun save(ctx: Context) {
        try { file(ctx).writeText(toJson(map), Charsets.UTF_8) } catch (e: Throwable) { LogStore.err("VidMarks:save", e) }
    }

    @Synchronized fun all(ctx: Context, key: String): List<Mark> { load(ctx); return map[key]?.toList() ?: emptyList() }
    @Synchronized fun count(ctx: Context, key: String): Int { load(ctx); return map[key]?.size ?: 0 }

    /** بيرجّع true لو علامة جديدة، false لو حدّث واحدة قريبة */
    @Synchronized fun add(ctx: Context, key: String, m: Mark): Boolean {
        load(ctx)
        val list = map.getOrPut(key) { ArrayList() }
        val fresh = merge(list, m)
        save(ctx)
        return fresh
    }

    @Synchronized fun remove(ctx: Context, key: String, ms: Long) {
        load(ctx)
        val list = map[key] ?: return
        list.removeAll { it.ms == ms }
        if (list.isEmpty()) map.remove(key)
        save(ctx)
    }

    /** (v1650) ✏ تحديث ملاحظة علامة: الفاضية بتمسح الملاحظة. بيرجّع false لو العلامة مش موجودة */
    @Synchronized fun setNote(ctx: Context, key: String, ms: Long, note: String): Boolean {
        load(ctx)
        val list = map[key] ?: return false
        val i = list.indexOfFirst { it.ms == ms }
        if (i < 0) return false
        list[i] = list[i].copy(note = note.trim())
        save(ctx)
        return true
    }

    @Synchronized fun clear(ctx: Context, key: String) {
        load(ctx)
        if (map.remove(key) != null) save(ctx)
    }
}
