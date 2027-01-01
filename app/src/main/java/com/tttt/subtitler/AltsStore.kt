package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * (v2133 — طلب علي) جودات الفيديو الملقوط من المتصفح بتتحفظ هنا وقت الفتح (مصفوفة «alts»: اسم الجودة · لينك الفيديو · لينك الصوت × كل جودة)،
 * عشان لما الفيديو يتفتح تاني من غير الجودات (رجوع للتطبيق · إشعار · آخر المشاهدات) المشغّل يلاقيها ويظهّر قايمة الجودات.
 * الملف `alts.json` فيه لينكات فيديو ← الأحمر بيمسحه (PanicVault.SWEEP).
 */
object AltsStore {
    private val lock = Any()
    private const val MAX = 100
    private fun file(): File? = JoyApp.inst?.let { File(it.filesDir, "alts.json") }

    private fun read(f: File): JSONArray = try { if (f.isFile) JSONArray(f.readText()) else JSONArray() } catch (_: Throwable) { JSONArray() }

    private fun urlsOf(a: JSONArray): Set<String> { val s = HashSet<String>(); var k = 1; while (k < a.length()) { s.add(a.optString(k)); k += 3 }; return s }

    fun save(alts: Array<String>) {
        if (alts.size < 6) return
        try {
            val f = file() ?: return
            synchronized(lock) {
                val mine = HashSet<String>(); var k = 1; while (k < alts.size) { mine.add(alts[k]); k += 3 }
                val old = read(f); val out = ArrayList<JSONArray>()
                for (i in 0 until old.length()) { val g = old.optJSONArray(i) ?: continue; if (urlsOf(g).none { it in mine }) out.add(g) }
                out.add(JSONArray().apply { alts.forEach { put(it) } })
                val keep = if (out.size > MAX) out.subList(out.size - MAX, out.size) else out
                val arr = JSONArray(); keep.forEach { arr.put(it) }
                val tmp = File(f.path + ".tmp"); tmp.writeText(arr.toString()); if (!tmp.renameTo(f)) { f.writeText(arr.toString()); tmp.delete() }
            }
        } catch (e: Throwable) { LogStore.err("alts:save", e) }
    }

    fun get(url: String): Array<String>? {
        if (url.isEmpty()) return null
        return try {
            val f = file() ?: return null
            synchronized(lock) {
                val a = read(f)
                for (i in a.length() - 1 downTo 0) {
                    val g = a.optJSONArray(i) ?: continue
                    if (url in urlsOf(g)) return Array(g.length()) { g.optString(it) }
                }
            }
            null
        } catch (_: Throwable) { null }
    }
}
