package com.tttt.subtitler

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// (v1497) S6: أوضاع مفاتيح جيميناي (انتقلت من Core.kt)
/** (v208) أوضاع استخدام المفاتيح — بتتغيّر من الإعدادات ومن زرار «🔑 وضع» جنب زرار الترجمة في المشغّل. (v218) 3 أوضاع · (v219) وضع رابع: ترانسكريبشن كامل ثم ترجمة سياقية */
object KeyMode {
    const val TEMPLATE_FIRST = 1   // أول باتش على مفتاح لوحده (يعرف اللغة + يترجم قالب البرومبت) ثم باقي المفاتيح بالتوازي
    const val ALL_PARALLEL = 2     // كل المفاتيح بالتوازي من الأول، من غير ترجمة قالب، وبرومبت إنجليزي
    const val SPLIT_A = 3          // ٧٥٪ مفاتيح ترانسكريبشن بس + ٢٥٪ بتترجم كل ٣–٥ باتشات (برومبت إنجليزي)
    const val TRANSCRIBE_ALL = 4   // (v219) كل المفاتيح ترانسكريبشن بس، وبعد ما كل الباتشات تتنسخ الكلام كله يتبعت لجيميناي يترجمه بالسياق (مرة واحدة أو على أجزاء)
    val names = listOf("1 · قالب ثم متوازي", "2 · الكل متوازي + برومبت إنجليزي", "3 · نسخ ٧٥٪ + ترجمة ٢٥٪", "4 · نسخ كامل ثم ترجمة سياقية")
    val shortNames = listOf("قالب ثم متوازي", "الكل متوازي", "٧٥٪ / ٢٥٪", "نسخ ثم سياق")
    val descs = listOf(
        "أول باتش على مفتاح لوحده: يعرف لغة الفيديو ويترجم قالب البرومبت، وبعدها باقي الباتشات على كل المفاتيح بالتوازي (برومبت القالب الأصلي).",
        "كل المفاتيح بالتوازي من أول باتش، من غير ما نستنى. برومبت إنجليزي ثابت (مفيش قالب يتترجم).",
        "٧٥٪ من المفاتيح بتنسخ الكلام بس، و٢٥٪ بتترجم كل ٣–٥ باتشات مع بعض. برومبت إنجليزي.",
        "كل المفاتيح بتنسخ الكلام بس. بعد ما كل الباتشات تخلص، النص كله يتبعت لجيميناي يترجمه بالسياق الكامل (واقعي، مع ضبط الضمائر والأجناس) — مرة واحدة أو على أجزاء. الترجمة بتظهر في الآخر.")
    val count get() = names.size
    /** أي قيمة برّه 1..4 بتتقصّ (القديمة اللي كانت 4 = «٧٥٪/٢٥٪ تاني» اتغيّر معناها في v219 لـ «نسخ كامل ثم سياق») */
    fun clamp(m: Int) = m.coerceIn(1, 4)
    /** (v210) عدد مفاتيح الترانسكريبشن والترجمة من n مفتاح أساسي: الوضع 3 = ربع للترجمة (بالتقريب). الوضع 4 وأي مفتاح واحد: الكل بيعمل الاتنين (n, n) */
    fun txTrCounts(n: Int, mode: Int): Pair<Int, Int> {
        if (n <= 1 || mode >= TRANSCRIBE_ALL) return n to n
        val tr = Math.round(n * 0.25).toInt().coerceIn(1, n - 1)
        return (n - tr) to tr
    }
    fun short(m: Int) = shortNames[clamp(m) - 1]
    fun name(m: Int) = names[clamp(m) - 1]
}

/** أوضاع المفاتيح: both = شغّال في الحوض الأساسي، backup = احتياطي. (باقي أوضاع الأصل خاصة بميزات اتشالت) */
object KeyModes {
    fun parse(s: String): List<String> = try {
        val a = JSONArray(s.ifBlank { "[]" }); (0 until a.length()).map { if (a.optString(it) == "backup") "backup" else "both" }
    } catch (_: Exception) { emptyList() }
    fun toJson(l: List<String>): String { val a = JSONArray(); l.forEach { a.put(it) }; return a.toString() }
    fun modeOf(modes: List<String>, i: Int) = modes.getOrNull(i) ?: "both"
    fun next(m: String) = if (m == "backup") "both" else "backup"
    /** (أساسي، احتياطي من الأوضاع) */
    fun split(all: List<String>, modes: List<String>): Pair<List<String>, List<String>> {
        val main = ArrayList<String>(); val bk = ArrayList<String>()
        all.forEachIndexed { i, k -> if (modeOf(modes, i) == "backup") bk.add(k) else main.add(k) }
        return main to bk
    }
}
