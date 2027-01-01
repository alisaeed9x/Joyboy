package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * (v472) آخر نسخة سليمة من قايمة الاشتراكات على القرص: صفحة الاشتراكات بتفتح منها فورًا (من غير شاشة فاضية ولا «مفيش نتايج»)
 * والتحديث بيشتغل في الخلفية؛ لو فشل أو رجع فاضي النسخة القديمة بتفضل ظاهرة. بتتحدّث بس لما التحديث يجيب فيديوهات فعلًا.
 */
object YtSnap {
    private const val MAX = 150
    private fun file(ctx: Context, tab: Int) = File(ctx.applicationContext.filesDir, "yt_snap_$tab.json")
    // (v1983) كاش في الذاكرة: كان بيعمل readText + parse JSON لكل تبويب في كل attach.
    private val mem = java.util.concurrent.ConcurrentHashMap<Int, List<NpItem>>()

    @Synchronized fun save(ctx: Context, tab: Int, items: List<NpItem>) {
        try {
            val vids = items.filter { (it.kind == 0 || it.kind == 4) && it.id.isNotBlank() }.take(MAX)
            if (vids.isEmpty()) return
            mem[tab] = vids   // (v1983) الكاش يفضل متطابق مع اللي اتكتب
            val a = JSONArray()
            for (x in vids) a.put(JSONObject().put("i", x.id).put("t", x.title).put("c", x.channel).put("cu", x.channelUrl).put("th", x.thumb)
                .put("d", x.dur).put("n", x.count).put("a", x.age).put("k", x.kind).put("u", x.url).put("ts", x.ts).put("av", x.avatar).put("cid", x.channelId).put("sh", if (YtRss.isShort(x.id)) 1 else 0))
            val f = file(ctx, tab); val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(JSONObject().put("at", System.currentTimeMillis()).put("items", a).toString()); tmp.renameTo(f)
        } catch (_: Throwable) {}
    }

    @Synchronized fun load(ctx: Context, tab: Int): List<NpItem>? {
        mem[tab]?.let { return it }
        return try {
            val f = file(ctx, tab); if (!f.isFile) return null
            val a = JSONObject(f.readText()).getJSONArray("items"); val l = ArrayList<NpItem>()
            for (n in 0 until a.length()) {
                val x = a.getJSONObject(n); val ts = x.optLong("ts", 0L)
                if (x.optInt("sh", 0) == 1) YtRss.shortIds.add(x.optString("i"))
                l.add(NpItem(x.optString("i"), x.optString("t"), x.optString("c"), x.optString("cu"), x.optString("th"), x.optLong("d", -1L), x.optLong("n", -1L),
                    if (ts > 0L) YtRss.ageOf(ts) else x.optString("a"), x.optInt("k", 0), x.optString("u"), ts, x.optString("av"), x.optString("cid")))
            }
            if (l.isEmpty()) null else l.also { mem[tab] = it }   // (v1983) بنكاش النتيجة
        } catch (_: Throwable) { null }
    }
}
