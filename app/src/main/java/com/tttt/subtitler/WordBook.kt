package com.tttt.subtitler

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** (v1611) 📖 قاموس فوري + دفتر كلمات: أي كلمة من سطر الترجمة الظاهر ← معناها بالعربي (جوجل المجاني — من غير مفاتيح)،
 *  وبتتحفظ مع الجملة اللي جات فيها في «دفتر الكلمات» (JSON على الجهاز) مع تصدير نصي.
 *  المنطق النقي (wordsOf / exportText / cleanWord) من غير أندرويد بيختبره wordbooktest على JVM. ما اتجرّبش على جهاز. */
object WordBook {
    data class Entry(val word: String, val meaning: String, val sentence: String, val ts: Long, val src: String = "")   // (v1630) src = عنوان الفيديو اللي الكلمة اتحفظت منه ("" للقديم)

    private var loaded = false
    private val items = ArrayList<Entry>()
    private fun file(ctx: Context) = File(ctx.filesDir, "wordbook.json")

    @Synchronized private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val f = file(ctx); if (!f.isFile) return
            val arr = JSONArray(f.readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val w = o.optString("word"); val m = o.optString("meaning")
                if (w.isNotBlank() && m.isNotBlank()) items.add(Entry(w, m, o.optString("sentence"), o.optLong("ts"), o.optString("src")))
            }
        } catch (e: Throwable) { LogStore.err("WordBook:load", e) }
    }

    @Synchronized private fun save(ctx: Context) {
        try {
            val arr = JSONArray()
            for (e in items) arr.put(JSONObject().put("word", e.word).put("meaning", e.meaning).put("sentence", e.sentence).put("ts", e.ts).put("src", e.src))
            file(ctx).writeText(arr.toString(), Charsets.UTF_8)
        } catch (e: Throwable) { LogStore.err("WordBook:save", e) }
    }

    @Synchronized fun all(ctx: Context): List<Entry> { load(ctx); return items.toList().asReversed() }
    @Synchronized fun size(ctx: Context): Int { load(ctx); return items.size }

    /** نفس الكلمة (بأي حالة أحرف) بتحدث مكانها — مفيش تكرار في الدفتر */
    @Synchronized fun add(ctx: Context, e: Entry) {
        load(ctx)
        items.removeAll { it.word.equals(e.word, ignoreCase = true) }
        items.add(e)
        save(ctx)
    }

    /** (v1632) مسح الدفتر كله (من نافذة إدارة البيانات) */
    @Synchronized fun clear(ctx: Context) { load(ctx); if (items.isNotEmpty()) { items.clear(); save(ctx) } }

    @Synchronized fun remove(ctx: Context, word: String): Boolean {
        load(ctx)
        val n = items.size
        items.removeAll { it.word.equals(word, ignoreCase = true) }
        if (items.size != n) save(ctx)
        return items.size != n
    }

    /** تنضيف كلمة واحدة من علامات الترقيم حوالينها — ترجع فاضي لو مفيش حروف */
    fun cleanWord(w: String): String {
        val c = w.trim(' ', '\t', '.', ',', '!', '?', '،', '؛', ':', ';', '"', '\'', '(', ')', '[', ']', '{', '}', '…', '’', '‘', '“', '”', '«', '»', '-', '_', '*', '/')
        return if (c.length >= 2 && c.any { it.isLetter() } && !c.all { it.isDigit() }) c else ""
    }

    /** كلمات سطر الترجمة للاختيار: منضّافة، من غير تكرار (أول ظهور)، بحد أقصى ٤٠ */
    fun wordsOf(line: String): List<String> {
        val seen = LinkedHashSet<String>()
        val low = HashSet<String>()
        for (w in line.split(Regex("\\s+"))) {
            val c = cleanWord(w)
            if (c.isNotEmpty() && low.add(c.lowercase())) seen.add(c)
        }
        return seen.toList().take(40)
    }

    /** (v1612) أكثر الكلمات تكرارًا في سطور الفيديو كلها: منضّافة، من غير اللي في الدفتر (known بأحرف صغيرة)،
     *  مرتبة تنازلي بالتكرار، بحد أقصى cap. بيفضّل صيغة الحرف الصغير (مش أول جملة). */
    fun freqTop(lines: List<String>, known: Set<String>, cap: Int): List<Pair<String, Int>> {
        val freq = HashMap<String, Int>(); val form = HashMap<String, String>()
        for (ln in lines) for (w0 in ln.split(Regex("\\s+"))) {
            val w = cleanWord(w0); if (w.isEmpty()) continue
            val k = w.lowercase()
            if (known.contains(k)) continue
            freq[k] = (freq[k] ?: 0) + 1
            if (!form.containsKey(k) || w.first().isLowerCase()) form[k] = w
        }
        return freq.entries.sortedByDescending { it.value }.take(cap).map { (form[it.key] ?: it.key) to it.value }
    }

    /** نص التصدير: سطر لكل كلمة «كلمة = معنى · «الجملة»» */
    /** (v1640) تصدير بصيغة Anki: word;meaning;sentence;src — سطر لكل كلمة، الفواصل المنقوطة جوه النصوص بتتبدل بفاصلة عربية */
    fun exportCsv(list: List<Entry>): String = list.joinToString("\n") { e ->
        fun cl(t: String) = t.replace(";", "؛").replace("\n", " ").trim()
        cl(e.word) + ";" + cl(e.meaning) + ";" + cl(e.sentence) + ";" + cl(e.src)
    }

    /** (v1630) كلمات فيديو معين بس */
    fun bySrc(list: List<Entry>, src: String): List<Entry> = list.filter { it.src == src }

    fun exportText(list: List<Entry>): String = list.joinToString("\n") { it.word + " = " + it.meaning + (if (it.sentence.isNotBlank()) "   ·   «" + it.sentence + "»" else "") + (if (it.src.isNotBlank()) "   ·   🎬 " + it.src else "") }

    /** تصدير الدفتر كملف نصي في التنزيلات/Subtitler — بيرجع اسم الملف أو يرمي */
    fun export(ctx: Context): String {
        val list = all(ctx)
        if (list.isEmpty()) throw java.io.IOException("الدفتر فاضي")
        return exportNamed(ctx, "wordbook-" + items.size + ".txt", exportText(list))
    }

    /** (v1612) كتابة أي نص في التنزيلات/Subtitler — بيرجع اسم الملف أو يرمي */
    fun exportNamed(ctx: Context, name: String, text: String): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Subtitler")
            }
            val u: Uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: throw java.io.IOException("ما قدرتش أكتب في التنزيلات")
            ctx.contentResolver.openOutputStream(u, "wt")?.use { it.write(bytes) } ?: throw java.io.IOException("فشل الكتابة")
        } else {
            @Suppress("DEPRECATION") val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Subtitler")
            dir.mkdirs(); val f = File(dir, name); f.writeBytes(bytes)
            try { MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), null, null) } catch (_: Throwable) {}
        }
        return name
    }
}
