package com.tttt.subtitler

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** (v2374) كروت شريط التلفزيون: بدائل لما المصدر الأساسي يرجع فاضي، وإخفاء العناصر اللي محتاجة الموبايل وهو مش متصل. كله من خيط خلفي. */
object TvRelated {
    fun phoneOn(): Boolean = try { TvLink.remoteList().any { it.alive() } } catch (_: Throwable) { false }

    fun hasSubs(): Boolean = try { phoneOn() || YtFeedStore.subs.isNotEmpty() || YtStore.read(YtStore.SUBS).isNotEmpty() || YtAccount.loggedIn() } catch (_: Throwable) { false }

    /** المقترحات ← تفاصيل الفيديو ← بحث بعنوانه (من غير حساب) */
    fun related(id: String): List<NpItem> {
        // (v2390) مهلة ٩ ثواني: بعدها نعرض فيديوهات الموبايل بدل «بيحمّل» على طول
        val job = java.util.concurrent.FutureTask(java.util.concurrent.Callable { fetchRelated(id) })
        Thread(job).apply { isDaemon = true }.start()
        try { val l = job.get(9, java.util.concurrent.TimeUnit.SECONDS); if (l.isNotEmpty()) return l } catch (_: Exception) {}
        JoyApp.inst?.let { YtFeedStore.load(it) }
        val fromPhone = (YtFeedStore.home + YtFeedStore.subs).filter { it.id != id }
        if (fromPhone.isNotEmpty()) return fromPhone
        return try { job.get(20, java.util.concurrent.TimeUnit.SECONDS) } catch (_: Exception) { emptyList() }
    }

    private fun fetchRelated(id: String): List<NpItem> {
        try { val l = YtNext.fetch(id).first; if (l.isNotEmpty()) return l } catch (e: Throwable) { LogStore.err("TvRelated:next", e) }
        try { val l = YtNp.details(id)?.related.orEmpty(); if (l.isNotEmpty()) return l } catch (e: Throwable) { LogStore.err("TvRelated:details", e) }
        val title = oembed(id)?.optString("title").orEmpty()
        if (title.isNotBlank()) try { return YtNp.searchFirst(title, "videos").items.filter { it.kind == 0 && it.id != id } } catch (e: Throwable) { LogStore.err("TvRelated:search", e) }
        return general()
    }

    /** اقتراحات عامة لفيديو مش من يوتيوب (من غير ما اسم الملف يتبعت لأي حتة) */
    fun general(): List<NpItem> = try { YtNp.home(emptyList()).items.filter { it.kind == 0 } } catch (e: Throwable) { LogStore.err("TvRelated:home", e); emptyList() }

    fun channelUrl(id: String): String {
        try { val u = YtNp.details(id)?.channelUrl.orEmpty(); if (u.isNotBlank()) return u } catch (e: Throwable) { LogStore.err("TvRelated:chan", e) }
        return oembed(id)?.optString("author_url").orEmpty()
    }

    private fun oembed(id: String): JSONObject? = try {
        val page = URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8")
        val c = URL("https://www.youtube.com/oembed?format=json&url=$page").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 7000; c.readTimeout = 8000
            if (c.responseCode == 200) JSONObject(c.inputStream.bufferedReader().readText()) else null
        } finally { c.disconnect() }
    } catch (e: Throwable) { LogStore.err("TvRelated:oembed", e); null }

    /** false = عنصر جاي من الموبايل (ملفه أو لينكه على الشبكة المحلية) وهو مش متاح دلوقتي */
    fun reachable(ctx: Context, r: Recent): Boolean {
        if (Recents.ytIdOf(r) != null) return true
        return try {
            if (r.uri.isNotEmpty()) {
                val u = Uri.parse(r.uri)
                when (u.scheme) {
                    "content" -> ctx.contentResolver.openFileDescriptor(u, "r")?.use { true } ?: false
                    "file", null -> java.io.File(u.path ?: r.uri).exists()
                    else -> !local(u.host) || phoneOn()
                }
            } else r.url.isNotEmpty() && (!local(Uri.parse(r.url).host) || phoneOn())
        } catch (_: Throwable) { false }
    }

    /** عنوان على شبكة البيت (192.168 / 10 / 172.16-31) */
    private fun local(host: String?): Boolean {
        val h = host ?: return false
        return h.startsWith("192.168.") || h.startsWith("10.") || Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(h)
    }
}
