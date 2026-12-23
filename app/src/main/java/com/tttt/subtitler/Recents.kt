package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject

/** آخر الفيديوهات (للشاشة الرئيسية) — فهرس صغير recent.json */
class Recent(val id: String, val title: String, val url: String, val uri: String, val posSec: Double, val durSec: Double,
             val subs: Int, val coverSec: Double, val ts: Long) {
    val percent: Int get() = PlayerLogic.percent(coverSec, durSec)
}

object Recents {
    fun parse(s: String): List<Recent> = try {
        val a = JSONArray(s.ifEmpty { "[]" })
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            Recent(it.optString("id"), it.optString("title"), it.optString("url"), it.optString("uri"), it.optDouble("pos", 0.0),
                it.optDouble("dur", 0.0), it.optInt("subs", 0), it.optDouble("cover", 0.0), it.optLong("ts", 0))
        }.filter { it.id.isNotEmpty() }
    } catch (_: Exception) { emptyList() }

    fun toJson(l: List<Recent>): String {
        val a = JSONArray()
        for (r in l) a.put(JSONObject().put("id", r.id).put("title", r.title).put("url", r.url).put("uri", r.uri).put("pos", r.posSec)
            .put("dur", r.durSec).put("subs", r.subs).put("cover", r.coverSec).put("ts", r.ts))
        return a.toString()
    }
    /** (v1853) قراءة آمنة: null = الملف موجود بس تالف ومفيش نسخة احتياطية صالحة (ساعتها ممنوع نكتب فوقه) */
    // (v1983) كاش في الذاكرة: كل دوسة كانت بتقرا recent.json (ولو تلف، النسخة الاحتياطية كمان) على خيط الواجهة.
    @Volatile private var cache: List<Recent>? = null
    fun invalidate() { cache = null }

    fun load(ctx: android.content.Context): List<Recent>? {
        cache?.let { return it }
        val f = java.io.File(ctx.filesDir, "recent.json")
        if (!f.isFile) { cache = emptyList(); return emptyList() }
        val txt = try { f.readText() } catch (_: Exception) { "" }
        try { org.json.JSONArray(txt.ifEmpty { "[]" }); return parse(txt).also { cache = it } } catch (_: Throwable) {}
        val bak = java.io.File(ctx.filesDir, "recent.json.bak")
        try { if (bak.isFile) { val b = bak.readText(); org.json.JSONArray(b.ifEmpty { "[]" }); return parse(b).also { cache = it } } } catch (_: Throwable) {}
        return null   // (v1983) تالف فعلاً — مش بنكاشش الفاضي عشان محاولة القراءة الجاية تجرّب تاني
    }
    // (v1853) الكتابة على السجل بقت atomic مع نسخة احتياطية — قفل التطبيق في نص الحفظ مابقاش يمسح السجل
    /** (v1853) كتابة آمنة: ملف مؤقت + rename + نسخة .bak — عشان قفل التطبيق في نص الكتابة ما يمسحش السجل كله */
    fun save(ctx: android.content.Context, l: List<Recent>) {
        cache = l   // (v1983) الكاش بيتحدّث مع أي كتابة
        val dir = ctx.filesDir
        val f = java.io.File(dir, "recent.json")
        val tmp = java.io.File(dir, "recent.json.tmp")
        tmp.writeText(toJson(l))
        try { if (f.isFile && f.length() > 2) f.copyTo(java.io.File(dir, "recent.json.bak"), true) } catch (_: Throwable) {}
        if (!tmp.renameTo(f)) { f.writeText(tmp.readText()); tmp.delete() }
    }
    fun remove(l: List<Recent>, id: String): List<Recent> = l.filter { it.id != id }
    /** (v568) معرّف يوتيوب (11 حرف) لو الفيديو ده يوتيوب — من الـid المحفوظ أو من اللينك. لينك الستريم المحفوظ بيتنتهي، فيوتيوب لازم يتفتح بالمعرّف في قسم يوتيوب مش باللينك */
    fun ytIdOf(r: Recent): String? =
        r.id.takeIf { it.startsWith("yt:") }?.removePrefix("yt:")?.takeIf { it.length == 11 } ?: YT_URL_RE.find(r.url)?.groupValues?.get(1)
    private val YT_URL_RE = Regex("(?:youtu\\.be/|youtube\\.com/(?:watch\\?(?:[^\\s#]*&)?v=|shorts/|live/|embed/))([A-Za-z0-9_-]{11})")
    /** (v1868 — بطلب علي) هوية ثابتة للفيديو مهما اتفتح منين: معرّف يوتيوب لو موجود (من الـid أو اللينك)، وإلا مسار الملف،
     *  وإلا اللينك بعد شيل الباراميترات اللي بتتغيّر كل مرة (expire/range/sig)، وإلا الـid نفسه.
     *  قبل كده الصفوف كانت بتتكرر لأن نفس الفيديو كان بياخد id مختلف حسب مصدر الفتح (يوتيوب · متصفح · لينك). */
    fun keyOf(r: Recent): String {
        ytIdOf(r)?.let { return "yt:" + it }
        if (r.uri.isNotEmpty()) return "uri:" + r.uri
        if (r.url.isNotEmpty()) return "url:" + normUrl(r.url)
        return "id:" + r.id
    }
    /** اللينك من غير أي باراميتر متغيّر — الثابت بس (v · id · docid …) */
    private fun normUrl(u: String): String {
        val noFrag = u.substringBefore('#')
        val base = noFrag.substringBefore('?').lowercase()
        val q = noFrag.substringAfter('?', "")
        if (q.isEmpty()) return base
        val keep = listOf("v", "id", "docid", "vid", "video_id")
        val parts = q.split('&').filter { kv -> kv.substringBefore('=').trim().lowercase() in keep }
        return if (parts.isEmpty()) base else base + "?" + parts.joinToString("&").lowercase()
    }
    /** نفس الفيديو بيتحدّث ويطلع فوق (بمفتاح الهوية مش بالـid الخام)؛ والقايمة محدودة */
    fun upsert(l: List<Recent>, r: Recent, max: Int = 15): List<Recent> {
        val k = keyOf(r)
        return (listOf(r) + l.filter { it.id != r.id && keyOf(it) != k }).take(max)
    }
    /** (v1868) تنظيف التكرار: صف واحد لكل فيديو — الأحدث (آخر مشاهدة) بيكسب، وترتيبه بالأحدث */
    fun dedupe(l: List<Recent>): List<Recent> {
        val seen = HashSet<String>()
        val out = ArrayList<Recent>(l.size)
        for (r in l.sortedByDescending { it.ts }) if (seen.add(keyOf(r))) out.add(r)
        return out
    }
    /** (v1868) قراءة السجل منظّف من التكرار — للعرض (رف آخر المشغّلة · صفحة آخر المشغّل) */
    fun loadAll(ctx: android.content.Context, keepProtected: Boolean = false): List<Recent> = dedupe(load(ctx) ?: emptyList()).let { l -> if (keepProtected) l else l.filter { !Protected.hide(it) } }
        .let { l -> localized(l) }   // (v2118) المحمي متخبّي · (v2121) keepProtected = الشاشات اللي بتعرضه مطموس (ProtBlur)

    /** (v2187) أسامي يوتيوب بلغة التطبيق (للعرض بس، بعد فلتر المحمي) */
    private fun localized(l: List<Recent>): List<Recent> {
        YtTitles.resolve(l.take(30).mapNotNull { ytIdOf(it) })
        return l.map { r ->
            val t = ytIdOf(r)?.let { YtTitles.of(it, r.title) } ?: r.title
            if (t == r.title) r else Recent(r.id, t, r.url, r.uri, r.posSec, r.durSec, r.subs, r.coverSec, r.ts)
        }
    }

    val ioLock = Any()   // (v664) عام: المشغّل بيكتب recent.json بنفس القفل عشان مايحصلش تداخل مع حفظ الخلفية
    /** تحديث تقدم فيديو من الخلفية: بيحافظ على مكان الوقوف القديم ومابيخبّيش باقي الفيديوهات (حد أقصى 300) */
    fun saveProgress(ctx: android.content.Context, id: String, title: String, url: String, uri: String, durSec: Double, subs: Int, coverSec: Double) {
        synchronized(ioLock) {
            try {
                val old = load(ctx) ?: throw IllegalStateException("recent.json تالف ومفيش نسخة احتياطية — مش بنكتب فوقه")
                val prev = old.firstOrNull { it.id == id }
                val idx = old.indexOfFirst { it.id == id }
                // (v664) تحديث من الخلفية (ترجمة فيديو قديم لسه شغّالة) ما بيرفعش الفيديو لأول القايمة: يتحدّث مكانه بنفس ترتيبه ووقته. كان بيطلّع الفيديو الأول فوق «آخر المشغّلة» كل ٦ ثواني فوق الفيديو الجديد
                val r = Recent(id, title, url, uri, prev?.posSec ?: 0.0, if (durSec > 0) durSec else (prev?.durSec ?: 0.0), subs, coverSec, prev?.ts ?: System.currentTimeMillis())
                val out = if (idx >= 0) old.toMutableList().also { it[idx] = r }.toList() else upsert(old, r, 300)
                save(ctx, out)
            } catch (e: Exception) { LogStore.err("Recents:saveProgress", e) }
        }
        try { HistBackup.tick(ctx) } catch (_: Throwable) {}   // (v1718) نسخة احتياطية للسجلات مع تقدم المشاهدة (مخنوقة لـ٥ دقايق)
    }

    /** فيديو اتسمّى من جديد: نفس التقدم بمعرّف واسم جديدين */
    fun rename(ctx: android.content.Context, oldId: String, newId: String, newTitle: String) {
        synchronized(ioLock) {
            try {
                val l = (load(ctx) ?: throw IllegalStateException("recent.json تالف — مش بنكتب فوقه")).map { if (it.id == oldId) Recent(newId, newTitle, it.url, it.uri, it.posSec, it.durSec, it.subs, it.coverSec, it.ts) else it }
                save(ctx, l)
            } catch (e: Exception) { LogStore.err("Recents:rename", e) }
        }
    }
    fun drop(ctx: android.content.Context, id: String) {
        synchronized(ioLock) {
            try { save(ctx, remove(load(ctx) ?: throw IllegalStateException("recent.json تالف — مش بنكتب فوقه"), id)) } catch (e: Exception) { LogStore.err("Recents:drop", e) }
        }
    }

    /** (v558) مسح كل آخر المشغّلة */
    fun clearAll(ctx: android.content.Context) {
        synchronized(ioLock) { try { save(ctx, emptyList()) } catch (e: Exception) { LogStore.err("Recents:clearAll", e) } }
        try { HistBackup.force(ctx) } catch (_: Throwable) {}   // (v2059) المسح لازم يمسح النسخة الاحتياطية كمان
    }
    /** (v2072) 🚨 الطوارئ: امسح اللي اتشغّل من وقت since (الجلسة دي) وسيب القديم */
    fun clearSince(ctx: android.content.Context, since: Long) {
        synchronized(ioLock) {
            try { val l = load(ctx); if (l != null) save(ctx, l.filter { it.ts < since }) } catch (e: Exception) { LogStore.err("Recents:clearSince", e) }
        }
        try { HistBackup.force(ctx) } catch (_: Throwable) {}
    }
    /** (v558) شيل اللي يطابق الشرط (مثلًا فيديوهات المتصفح/يوتيوب = اللي ليها url ومالهاش uri) */
    fun dropWhere(ctx: android.content.Context, pred: (Recent) -> Boolean) {
        synchronized(ioLock) {
            try { save(ctx, (load(ctx) ?: throw IllegalStateException("recent.json تالف — مش بنكتب فوقه")).filter { !pred(it) }) } catch (e: Exception) { LogStore.err("Recents:dropWhere", e) }
        }
    }

    /** (v712) سجل المشاهدة الكامل: آخر المشغّلة (recent.json) + سجل المشاهدة (PubHistory: متصفح / يوتيوب / ملفات) — مرتّب بالأحدث ومن غير تكرار */
    fun merged(ctx: android.content.Context, max: Int = 60): List<Recent> {
        val base = dedupe(load(ctx) ?: emptyList())   // (v1868) صف واحد لكل فيديو
        val out = ArrayList<Recent>(base)
        val seen = HashSet<String>(); for (r in base) { seen.add(r.id); seen.add(keyOf(r)); ytIdOf(r)?.let { seen.add("yt:" + it) }; if (r.uri.isNotEmpty()) seen.add(r.uri); if (r.url.isNotEmpty()) seen.add(r.url) }
        try {
            for (src in listOf("youtube", "browser", "local")) for (x in PubHistory.list("v", src)) {
                val ref = x.ref
                val r: Recent = when (src) {
                    "youtube" -> { if ("yt:" + ref in seen) continue; Recent("yt:" + ref, x.title, "", "", 0.0, 0.0, 0, 0.0, x.ts) }
                    "local" -> { if (ref in seen) continue; Recent(ref, x.title, "", ref, 0.0, 0.0, 0, 0.0, x.ts) }
                    else -> { if (ref in seen) continue; Recent(ref, x.title, ref, "", 0.0, 0.0, 0, 0.0, x.ts) }
                }
                if (!seen.add(keyOf(r))) continue   // (v1868) نفس الفيديو موجود في السجل خلاص
                seen.add(if (src == "youtube") "yt:" + ref else ref); out.add(r)
            }
        } catch (_: Throwable) {}
        return out.filter { !Protected.hide(it) }.sortedByDescending { it.ts }.take(max)   // (v2118) المحمي متخبّي
    }

    fun titleOf(videoId: String): String {
        if (videoId.startsWith("yt:")) return "يوتيوب · " + videoId.removePrefix("yt:")
        val raw = videoId.removePrefix("f:").removePrefix("u:")
        val name = if (videoId.startsWith("f:")) raw.substringBeforeLast(':') else raw.substringBefore('?').substringAfterLast('/')
        return name.ifBlank { raw }
    }
}
