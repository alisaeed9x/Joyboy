package com.tttt.subtitler

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.widget.LinearLayout
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.TransferListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.Executors

/** (v2422 — طلب علي) «عرض ونقل»: التلفزيون بينزّل ملف الموبايل وهو بيعرضه، ولما يخلص يعتمد على نسخته */
object TvKeep {
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r).also { it.isDaemon = true } }
    private val pending = Collections.synchronizedSet(HashSet<String>())
    private val dropped = Collections.synchronizedSet(HashSet<String>())
    @Volatile private var app: Context? = null

    private fun dir(c: Context) = File(c.getExternalFilesDir(null) ?: c.filesDir, "tvkept").apply { mkdirs() }
    fun wants(url: String?): Boolean = CastCache.isCast(url) && url!!.contains("&keep=1")
    private fun id(url: String): String = url.substringBefore('?').split('/').let { it.getOrNull(it.size - 2) ?: "" }
    private fun file(c: Context, url: String) = File(dir(c), id(url) + "." + url.substringBefore('?').substringAfterLast('.', "mp4"))

    fun local(url: String?): File? {
        val c = app ?: return null
        if (url == null || !CastCache.isCast(url)) return null
        return file(c, url).takeIf { it.isFile && it.length() > 0L }
    }

    fun note(ctx: Context, url: String) {
        val c = ctx.applicationContext
        app = c
        if (!wants(url) || local(url) != null) return
        val key = id(url)
        dropped.remove(key)
        if (!pending.add(key)) return
        io.execute { try { fetch(c, url, key) } catch (e: Throwable) { LogStore.err("TvKeep", e) } finally { pending.remove(key) } }
    }

    private fun fetch(c: Context, url: String, key: String) {
        val out = file(c, url)
        val part = File(out.path + ".part")
        val q = Uri.parse(url)
        val size = q.getQueryParameter("sz")?.toLongOrNull() ?: return
        val name = q.getQueryParameter("n")?.takeIf { it.isNotBlank() } ?: out.name
        if (dir(c).usableSpace < size - part.length() + 300L * 1024 * 1024) {
            TvNotify.show(c, "keep.full", "💾 مفيش مساحة كفاية على التلفزيون لنقل «$name»", 6000L, TvNotify.P_VIDEO, 30000L); return
        }
        var fails = 0
        while (fails < 120 && part.length() < size && key !in dropped) {
            var h: HttpURLConnection? = null
            val before = part.length()
            try {
                h = URL(url).openConnection() as HttpURLConnection
                h.connectTimeout = 5000; h.readTimeout = 20000
                if (before > 0L) h.setRequestProperty("Range", "bytes=$before-")
                val code = h.responseCode
                if (code != 206 && code != 200) throw java.io.IOException("HTTP $code")
                h.inputStream.use { input ->
                    FileOutputStream(part, code == 206).use { o ->
                        val buf = ByteArray(65536)
                        while (key !in dropped) { val n = input.read(buf); if (n < 0) break; o.write(buf, 0, n) }
                    }
                }
            } catch (e: java.io.IOException) { LogStore.add("📥 نقل «$name» وقف: " + (e.message ?: "")) }
            finally { h?.disconnect() }
            if (part.length() > before) fails = 0 else fails++
            if (part.length() < size && key !in dropped) try { Thread.sleep(5000L) } catch (_: InterruptedException) { return }
        }
        if (key in dropped) { part.delete(); return }
        if (part.length() == size && part.renameTo(out)) {
            try { File(dir(c), "$key.name").writeText(name) } catch (_: Throwable) {}
            LogStore.add("📥 اتنقل للتلفزيون: $name")
            TvNotify.show(c, "keep.done", "✅ اتنقل للتلفزيون: $name", 4000L, TvNotify.P_VIDEO, 2000L)
        }
    }

    /** على التلفزيون: {"del":"id" | "all"} اختياري، وبيرجّع القايمة */
    fun handle(c: Context, body: JSONObject): JSONObject {
        app = c.applicationContext
        val del = body.optString("del")
        if (del.isNotEmpty()) {
            if (del == "all") synchronized(pending) { dropped.addAll(pending) } else dropped.add(del)
            dir(c).listFiles()?.forEach { if (del == "all" || it.name.substringBefore('.') == del) it.delete() }
        }
        val arr = JSONArray()
        dir(c).listFiles()?.filter { !it.name.endsWith(".name") }?.forEach { f ->
            val key = f.name.substringBefore('.')
            val name = try { File(dir(c), "$key.name").readText() } catch (_: Throwable) { f.name }
            arr.put(JSONObject().put("id", key).put("name", name).put("size", f.length()).put("part", f.name.endsWith(".part")))
        }
        return JSONObject().put("items", arr)
    }

    // ===== الموبايل =====
    fun showUi(a: Activity) {
        val th = Themes.current(); val ui = Ui(a, th)
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(12)) }
        fun row(t: String, f: () -> Unit) = col.addView(ui.text(t, 14f, th.text).apply {
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12)); isClickable = true; isFocusable = true; setOnClickListener { f() }
        })
        fun load(del: String) {
            col.removeAllViews(); row("⏳ بوصّل بالتلفزيون…") {}
            Thread {
                var items: JSONArray? = null
                try {
                    RemoteClient.init(a)
                    if (RemoteClient.ensureConnected(a, 8000L)) {
                        val (code, txt) = RemoteClient.postJson("/kept", JSONObject().put("del", del))
                        if (code == 200) items = JSONObject(txt).optJSONArray("items")
                    }
                } catch (e: Throwable) { LogStore.err("TvKeep:ui", e) }
                a.runOnUiThread {
                    col.removeAllViews()
                    val list = items
                    if (list == null) row("⚠ ما قدرتش أوصل للتلفزيون (أو نسخته قديمة)") {}
                    else if (list.length() == 0) row("مفيش ملفات منقولة") {}
                    else {
                        for (i in 0 until list.length()) {
                            val o = list.getJSONObject(i)
                            val mb = o.optLong("size") / (1024 * 1024)
                            val half = if (o.optBoolean("part")) " · لسه بيتنقل" else ""
                            row("🗑  " + o.optString("name") + " · " + mb + " MB" + half) { load(o.optString("id")) }
                        }
                        row("🧹 امسح الكل") { load("all") }
                    }
                }
            }.apply { isDaemon = true }.start()
        }
        val scroll = android.widget.ScrollView(a).apply { addView(col) }
        ui.sheet(a, "🗂 المنقول للتلفزيون (دوس للمسح)", listOf<android.view.View>(scroll)).show()
        load("")
    }
}

/** بيقرا من الموبايل، وأول ما النسخة المنقولة تجهز يحوّل عليها من نفس البايت */
class KeepDataSource(private val ctx: Context, private val net: DataSource) : DataSource {
    private val disk = FileDataSource()
    private var cur: DataSource = net
    private var spec: DataSpec? = null
    private var done = 0L
    private var checked = 0L

    override fun addTransferListener(transferListener: TransferListener) { net.addTransferListener(transferListener); disk.addTransferListener(transferListener) }

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec; done = 0L
        val url = dataSpec.uri.toString()
        TvKeep.note(ctx, url)
        val f = TvKeep.local(url)
        return if (f != null) { cur = disk; disk.open(dataSpec.buildUpon().setUri(Uri.fromFile(f)).build()) } else { cur = net; net.open(dataSpec) }
    }

    private fun swap(): Boolean {
        val s = spec ?: return false
        val f = TvKeep.local(s.uri.toString()) ?: return false
        try { net.close() } catch (_: Exception) {}
        cur = disk
        disk.open(s.buildUpon().setUri(Uri.fromFile(f)).build().subrange(done))
        return true
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (cur === net) {
            val now = System.currentTimeMillis()
            if (now - checked > 2000L) { checked = now; swap() }
        }
        val n = try { cur.read(buffer, offset, length) } catch (e: java.io.IOException) {
            if (cur !== net || !swap()) throw e
            cur.read(buffer, offset, length)
        }
        if (n > 0) done += n
        return n
    }

    override fun getUri(): Uri? = spec?.uri
    override fun getResponseHeaders(): Map<String, List<String>> = cur.responseHeaders
    override fun close() { try { cur.close() } finally { spec = null } }
}
