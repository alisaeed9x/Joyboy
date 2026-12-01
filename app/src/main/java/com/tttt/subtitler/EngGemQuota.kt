package com.tttt.subtitler

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// (v1497) S6: كوتة جيميناي اليومية (انتقلت من Core.kt)
/** عدّاد كوتة يومي محلي لكل موديل، بيتصفّر 00:00 بتوقيت المحيط الهادي PT (زي الأصل) */
object Quota {
    @Volatile var load: (() -> String)? = null
    @Volatile var save: ((String) -> Unit)? = null
    fun dayKey(ms: Long): String {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US); f.timeZone = java.util.TimeZone.getTimeZone("America/Los_Angeles"); return f.format(java.util.Date(ms))
    }
    private fun read(now: Long): JSONObject {
        val day = dayKey(now)
        val j = try { JSONObject(load?.invoke().orEmpty().ifEmpty { "{}" }) } catch (_: Exception) { JSONObject() }
        return if (j.optString("d") == day) j else JSONObject().put("d", day).put("m", JSONObject())
    }
    @Synchronized fun hit(model: String, now: Long = System.currentTimeMillis()) {
        if (save == null) return
        val j = read(now); val m = j.getJSONObject("m"); m.put(model, m.optInt(model, 0) + 1); save?.invoke(j.toString())
    }
    @Synchronized fun used(model: String, now: Long = System.currentTimeMillis()): Int = read(now).getJSONObject("m").optInt(model, 0)
}
