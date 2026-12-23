package com.tttt.subtitler

import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** (v2187) أسامي يوتيوب بلغة التطبيق: NewPipe (القنوات) بيطلب إنجليزي دايمًا، والسجل بيحفظ الاسم زي ما وصله.
 *  أي مصدر بيجيب الاسم بلغتنا (المحرك/الحساب) بيسجّله هنا، وأماكن العرض بتاخده من هنا. */
object YtTitles {
    private const val MAX = 3000
    private val map = LinkedHashMap<String, String>()
    private val asked = HashSet<String>()
    private var loadedHl = ""
    private var dirty = false
    private val io = Executors.newSingleThreadScheduledExecutor()
    private val net = Executors.newSingleThreadExecutor()

    private fun file(): File? = JoyApp.inst?.let { File(it.filesDir, "yt_titles.json") }

    private fun ensure() {
        val h = YtLocale.hl()
        if (h == loadedHl) return
        map.clear(); asked.clear(); loadedHl = h
        try {
            val o = JSONObject(file()?.readText() ?: return)
            if (o.optString("hl") != h) return
            val t = o.getJSONObject("t"); val k = t.keys()
            while (k.hasNext()) { val id = k.next(); map[id] = t.getString(id) }
        } catch (_: Throwable) {}
    }

    @Synchronized fun remember(id: String, title: String) {
        if (id.length != 11 || title.isBlank()) return
        ensure()
        if (map[id] == title) return
        map[id] = title
        while (map.size > MAX) map.remove(map.keys.first())
        if (!dirty) { dirty = true; io.schedule({ save() }, 3, TimeUnit.SECONDS) }
    }

    @Synchronized fun of(id: String, fallback: String): String { ensure(); return map[id] ?: fallback }

    @Synchronized private fun save() {
        if (!dirty) return
        dirty = false
        try {
            val t = JSONObject(); for ((k, v) in map) t.put(k, v)
            file()?.writeText(JSONObject().put("hl", loadedHl).put("t", t).toString())
        } catch (_: Throwable) {}
    }

    /** 🚨 الطوارئ */
    @Synchronized fun clear() { map.clear(); asked.clear(); dirty = false; try { file()?.delete() } catch (_: Throwable) {} }

    /** أسامي السجل القديمة: بتتجاب في الخلفية (بحد أقصى 60 في التشغيلة عشان الداتا) وتظهر في الفتحة الجاية */
    @Synchronized fun resolve(ids: List<String>) {
        ensure()
        for (id in ids) {
            if (asked.size >= 60) return
            if (id.length != 11 || map.containsKey(id) || !asked.add(id)) continue
            net.execute { try { YtAccount.localTitle(id) } catch (_: Throwable) {} }
        }
    }
}
