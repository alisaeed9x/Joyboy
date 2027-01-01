package com.tttt.subtitler

import android.content.Context
import org.json.JSONObject
import java.io.File

/** (v1666) 💾 نسخة احتياطية لكل بيانات التعلّم في ملف واحد: دفتر الكلمات + إحصائيات المشاهدة +
 *  التقييمات + العلامات + الحلقات + قايمة المشاهدة + الجمل المحفوظة + جدول التكرار المتباعد.
 *  المنطق النقي (تجميع/فك الحزمة) بيختبره learnbackuptest. */
object LearnBackup {
    /** ملفات بيانات التعلّم على الجهاز */
    val FILES = listOf("wordbook.json", "watch_stats.json", "video_marks.json", "video_loops.json", "watch_queue.json", "saved_lines.json", "srs_deck.json")   // + التقييمات من الإعدادات (lib_rates)

    /** تجميع محتويات الملفات الموجودة في حزمة JSON واحدة {اسم: محتوى} — الفاضي بيتخطى */
    fun bundle(contents: Map<String, String>): String {
        val root = JSONObject()
        root.put("format", "joyboy-learn-backup")
        root.put("version", 1)
        val data = JSONObject()
        for ((k, v) in contents) if (v.isNotBlank()) data.put(k, v)
        root.put("files", data)
        return root.toString()
    }

    /** فك الحزمة: بيرجع خريطة اسم←محتوى، وبيتحقق من التنسيق */
    fun unbundle(txt: String): Map<String, String> {
        val root = JSONObject(txt)
        if (root.optString("format") != "joyboy-learn-backup") throw IllegalArgumentException("مش ملف نسخة احتياطية للبرنامج")
        val data = root.optJSONObject("files") ?: return emptyMap()
        val out = HashMap<String, String>()
        for (k in data.keys()) out[k] = data.optString(k)
        return out
    }

    /** قراءة محتويات الملفات الموجودة على الجهاز */
    fun collect(ctx: Context): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (name in FILES) {
            try { val f = File(ctx.filesDir, name); if (f.isFile) out[name] = f.readText(Charsets.UTF_8) } catch (_: Throwable) {}
        }
        try { val rates = Cfg.str("lib_rates", ""); if (rates.isNotBlank()) out["lib_rates"] = rates } catch (_: Throwable) {}
        return out
    }
}
