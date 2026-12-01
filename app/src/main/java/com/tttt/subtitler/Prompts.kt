package com.tttt.subtitler

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * (v288) البرومبتات المعدّلة من المستخدم. كل برومبت ليه مفتاح (key): لو فيه نسخة معدّلة محفوظة بتتستخدم بدل الأصلي فورًا
 * (من غير ريستارت)، ولو مفيش بيتستخدم الأصلي زي ما كان بالظبط. الملفات في Android/media/<الحزمة>/prompts (بتعدّي مسح التطبيق)
 * وبترجع لـ filesDir/prompts_custom لو المسار ده مش متاح.
 * المفاتيح: "prompts/xxx.txt" = ملف من assets · "blk:NAME" = بلوك من كتالوج المحرك · "mp:NAME" = قالب برومبت من كتالوج المحرك · "eng:NAME" = برومبت جوه المحرك.
 */
object PromptStore {
    @Volatile private var dir: File? = null
    private val map = ConcurrentHashMap<String, String>()
    /** بيزيد مع كل تعديل: أي كاش مبني على البرومبتات يقارنه */
    @Volatile var rev = 0; private set

    private fun fname(key: String) = key.replace("/", "--").replace(":", "__") + ".txt"
    private fun keyOf(name: String) = name.removeSuffix(".txt").replace("__", ":").replace("--", "/")

    fun init(c: Context) {
        val app = c.applicationContext
        val d = try {
            app.externalMediaDirs?.firstOrNull { it != null }?.let { File(it, "prompts") }
                ?.takeIf { (it.isDirectory || it.mkdirs()) && it.canWrite() }
        } catch (e: Throwable) { LogStore.err("PromptStore:dir", e); null }
            ?: File(app.filesDir, "prompts_custom").also { it.mkdirs() }
        dir = d
        load()
    }

    fun load() {
        val d = dir ?: return
        val m = HashMap<String, String>()
        try {
            d.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".txt")) {
                    val t = try { f.readText(Charsets.UTF_8) } catch (e: Exception) { LogStore.err("PromptStore:read", e); null }
                    if (t != null && t.isNotBlank()) m[keyOf(f.name)] = t
                }
            }
        } catch (e: Throwable) { LogStore.err("PromptStore:load", e) }
        map.clear(); map.putAll(m); rev++
    }

    /** النسخة المعدّلة أو null لو مفيش */
    fun get(key: String): String? = map[key]
    /** المعدّل لو موجود وإلا الأصلي */
    fun pick(key: String, def: String): String = map[key] ?: def
    fun has(key: String) = map.containsKey(key)
    fun count() = map.size

    fun set(key: String, text: String): Boolean {
        if (text.isBlank()) { reset(key); return true }
        val d = dir ?: return false
        return try {
            d.mkdirs(); File(d, fname(key)).writeText(text, Charsets.UTF_8)
            map[key] = text; rev++; true
        } catch (e: Throwable) { LogStore.err("PromptStore:set", e); false }
    }

    fun reset(key: String) {
        try { dir?.let { File(it, fname(key)).delete() } } catch (e: Throwable) { LogStore.err("PromptStore:reset", e) }
        map.remove(key); rev++
    }

    fun resetAll() {
        for (k in map.keys.toList()) reset(k)
    }

    /** استبدال {{NAME}} بقيمها (للبرومبتات اللي جوه المحرك) */
    fun fill(t: String, vararg kv: Pair<String, String>): String {
        var o = t
        for ((k, v) in kv) o = o.replace("{{$k}}", v)
        return o
    }

    /** علامة سياق القوالب (حرف خفي \u0001) بتتعرض في المحرر كـ {{CTX}} عشان تبان وتتعدّل */
    fun toEditor(t: String) = t.replace("\u0001", "{{CTX}}")
    fun fromEditor(t: String) = t.replace("{{CTX}}", "\u0001")
}

/** برومبتات كانت مكتوبة جوه المحرك (التنقيح) — بقت قوالب فيها {{مكان}} عشان تتعدّل */
class PEntry(val key: String, val title: String, val note: String, val required: List<String>, val default: () -> String)
class PGroup(val title: String, val note: String, val entries: List<PEntry>)

/** (v1519) خطة الفصل W2: الكتالوج بيتبنى من عقد المحرك الحالي — الملف ده مفيهوش أي برومبت أو بنية برومبتات بتاعة محرك */
object PromptCatalog {
    private fun plug() = EngineRegistry.current()
    val langs: List<String> get() = try { plug().promptLangs() } catch (_: Throwable) { emptyList() }
    val styles: List<String> get() = try { plug().promptStyles() } catch (_: Throwable) { emptyList() }
    /** قوالب المحرك (حسب لغة الصوت) للهجة + أسلوب معيّنين. [read] = قارئ assets الأصلي (من غير تعديلات) */
    fun templates(read: (String) -> String, lang: String, style: String): List<PEntry> = try { plug().promptTemplates(read, lang, style) } catch (_: Throwable) { emptyList() }
    fun groups(read: (String) -> String): List<PGroup> = try { plug().promptGroups(read) } catch (_: Throwable) { emptyList() }
}
