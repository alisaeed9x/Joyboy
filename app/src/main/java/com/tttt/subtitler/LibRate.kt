package com.tttt.subtitler

import android.content.Context

/** (v1617) ⭐ تقييم الفيديوهات بالنجوم — نفس مخزن المكتبة (Cfg ‏"lib_rates") عشان مرشّح «🌟 المقيّمة عاليًا» يشوفه فورًا.
 *  الصيغة: سطر لكل فيديو «المفتاح=النجوم». المنطق النقي (parse/format/set) بيختبره libratetest على JVM. ما اتجرّبش على جهاز. */
object LibRate {
    const val KEY = "lib_rates"

    fun parse(txt: String): MutableMap<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for (ln in txt.split('\n')) {
            val i = ln.lastIndexOf('=')
            if (i <= 0) continue
            val k = ln.substring(0, i)
            val v = ln.substring(i + 1).toIntOrNull() ?: continue
            if (v in 1..5) out[k] = v
        }
        return out
    }

    fun format(map: Map<String, Int>): String = map.entries.joinToString("\n") { it.key + "=" + it.value }

    /** stars=0 بيشيل التقييم؛ 1..5 بيحط/يحدّث. بيرجّع الخريطة الجديدة. */
    fun set(map: MutableMap<String, Int>, key: String, stars: Int): Map<String, Int> {
        if (stars <= 0) map.remove(key) else map[key] = stars.coerceIn(1, 5)
        return map
    }

    fun get(ctx: Context, key: String): Int = try { parse(Cfg.str(KEY, ""))[key] ?: 0 } catch (_: Throwable) { 0 }

    fun set(ctx: Context, key: String, stars: Int) {
        try {
            val map = parse(Cfg.str(KEY, ""))
            set(map, key, stars)
            Cfg.put(KEY, format(map))
        } catch (e: Throwable) { LogStore.err("LibRate:set", e) }
    }
}
