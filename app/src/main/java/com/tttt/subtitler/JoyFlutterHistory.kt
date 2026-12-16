package com.tttt.subtitler

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import io.flutter.embedding.android.FlutterTextureView
import io.flutter.embedding.android.FlutterView
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.engine.dart.DartExecutor
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream
import java.io.File

/** صفحة «السجل» بـFlutter. البيانات والتشغيل فاضلين نيتف؛ Dart بيرسم بس. */
class JoyFlutterHistory : Activity() {
    private var engine: FlutterEngine? = null
    private var view: FlutterView? = null
    private var channel: MethodChannel? = null
    private var sheetOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val e = cached
        val open = onOpen
        if (e == null || open == null) { finish(); return }   // العملية اتقتلت واتعمل استرجاع للشاشة
        engine = e
        val th = Themes.current()
        val root = FrameLayout(this).apply { setBackgroundColor(th.bg) }
        val fv = FlutterView(this, FlutterTextureView(this))
        view = fv
        root.addView(fv, FrameLayout.LayoutParams(-1, -1))
        val nav = onNav
        if (nav != null) {
            try {
                val ui = Ui(this, th)
                val bar = BottomNav(this, ui, th, BottomNav.HIST, false) { i -> nav(i); finish() }
                bar.onHist = {}
                root.addView(MtFloat.capsule(this, th, ui, bar), FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            } catch (t: Throwable) { LogStore.err("FlutterHist:bar", t) }
        }
        setContentView(root)
        val ch = MethodChannel(e.dartExecutor.binaryMessenger, "joy/history")
        channel = ch
        ch.setMethodCallHandler { call, result ->
            try { handle(call, result) } catch (t: Throwable) { LogStore.err("FlutterHist:" + call.method, t); result.success(null) }
        }
        fv.attachToFlutterEngine(e)
        if (!e.dartExecutor.isExecutingDart) e.dartExecutor.executeDartEntrypoint(DartExecutor.DartEntrypoint.createDefault())
        else ch.invokeMethod("reload", intent.getIntExtra("page", 0))
    }

    override fun onResume() { super.onResume(); engine?.lifecycleChannel?.appIsResumed() }
    override fun onPause() { engine?.lifecycleChannel?.appIsInactive(); super.onPause() }
    override fun onStop() { engine?.lifecycleChannel?.appIsPaused(); super.onStop() }

    override fun onDestroy() {
        channel?.setMethodCallHandler(null)
        view?.detachFromFlutterEngine()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (sheetOpen) engine?.navigationChannel?.popRoute() else finish()
    }

    private fun recents(): List<Recent> = try { Recents.parse(File(filesDir, "recent.json").readText()) } catch (_: Throwable) { emptyList() }
    private fun uriOf(r: DlRec): String = if (r.uri.isNotEmpty()) r.uri else if (r.path.isNotEmpty()) "file://" + r.path else ""
    private fun isVideo(r: DlRec): Boolean = r.mime.startsWith("video/") || Regex("\\.(mp4|mkv|webm|mov|avi|m4v|3gp|ts)(\\b|$)").containsMatchIn((r.title + " " + r.path + " " + r.uri).lowercase())
    private fun isAudio(r: DlRec): Boolean = r.mime.startsWith("audio/") || Regex("\\.(mp3|m4a|aac|opus|ogg|wav|flac)(\\b|$)").containsMatchIn((r.title + " " + r.path + " " + r.uri).lowercase())

    private fun ago(ts: Long): String {
        if (ts <= 0L) return ""
        val m = (System.currentTimeMillis() - ts) / 60000L
        return when { m < 1 -> "دلوقتي"; m < 60 -> "من $m د"; m < 1440 -> "من " + (m / 60) + " س"; else -> "من " + (m / 1440) + " يوم" }
    }

    private fun sizeTxt(b: Long): String = when {
        b <= 0L -> ""
        b >= 1073741824L -> String.format(java.util.Locale.US, "%.1f GB", b / 1073741824.0)
        b >= 1048576L -> String.format(java.util.Locale.US, "%.1f MB", b / 1048576.0)
        else -> (b / 1024L).toString() + " KB"
    }

    private fun load(): Map<String, Any?> {
        val th = Themes.current()
        val watch = recents().sortedByDescending { it.ts }.map { r ->
            val yid = Recents.ytIdOf(r)
            val group = if (r.uri.isNotEmpty()) "media" else if (yid != null) "yt" else if (r.url.isNotEmpty()) "web" else ""
            mapOf<String, Any?>(
                "id" to r.id, "title" to r.title.ifBlank { Recents.titleOf(r.id) }, "group" to group,
                "meta" to listOf(AllRail.minutesTxt(r.durSec).removePrefix("⏱ "), ago(r.ts)).filter { it.isNotEmpty() }.joinToString(" · "),
                "pct" to if (r.durSec > 0.0 && r.posSec > 0.0) (r.posSec * 100.0 / r.durSec).toInt() else 0,
                "emoji" to if (yid != null) "▶" else if (r.uri.isNotEmpty()) "🎬" else "🌐",
                "yt" to yid?.let { LinkThumb.ytThumb(it) },
                "thumb" to (r.uri.isNotEmpty() || LinkThumb.fileFor(this, r.id).exists()))
        }
        val dl = DlHistory.list(this).map { r ->
            val vid = isVideo(r); val aud = isAudio(r)
            mapOf<String, Any?>(
                "id" to r.key, "title" to r.title, "ok" to r.ok, "group" to if (vid) "vid" else if (aud) "aud" else "file",
                "meta" to if (r.ok) listOf(sizeTxt(r.size), ago(r.ts)).filter { it.isNotEmpty() }.joinToString(" · ") else r.msg.ifBlank { "فشل" }.take(48),
                "emoji" to if (!r.ok) "⚠" else if (vid) "🎬" else if (aud) "🎧" else "📦",
                "thumb" to (r.ok && vid))
        }
        return mapOf("watch" to watch, "dl" to dl, "page" to intent.getIntExtra("page", 0),
            "colors" to mapOf("bg" to th.bg, "surface" to th.surface, "text" to th.text, "muted" to th.muted,
                "primary" to th.primary, "onPrimary" to th.onPrimary, "danger" to th.danger))
    }

    private fun thumb(id: String, dl: Boolean, result: MethodChannel.Result) {
        val r: Recent? = if (dl) DlHistory.list(this).firstOrNull { it.key == id }?.let { d ->
            val u = uriOf(d)
            if (u.isEmpty()) null else Recent("dl:" + u, d.title, "", u, 0.0, 0.0, 0, 0.0, d.ts)
        } else recents().firstOrNull { it.id == id }
        if (r == null) { result.success(null); return }
        var done = false
        LinkThumb.forRecent(this, r) { b: Bitmap ->
            runOnUiThread {
                if (!done) {
                    done = true
                    val out = ByteArrayOutputStream()
                    b.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    result.success(out.toByteArray())
                }
            }
        }
    }

    private fun play(kind: String, src: String, ref: String, title: String) {
        onOpen?.invoke(kind, src, ref, title)
        finish()
    }

    private fun handle(call: MethodCall, result: MethodChannel.Result) {
        val id = call.argument<String>("id") ?: ""
        when (call.method) {
            "load" -> { result.success(load()); return }
            "thumb" -> { thumb(id, call.argument<Boolean>("dl") == true, result); return }
            "sheet" -> sheetOpen = call.argument<Boolean>("open") == true
            "close" -> finish()
            "open" -> recents().firstOrNull { it.id == id }?.let { r ->
                val yid = Recents.ytIdOf(r)
                when {
                    yid != null -> play("v", "youtube", yid, r.title)
                    r.uri.isNotEmpty() -> play("v", "local", r.uri, r.title)
                    else -> play("v", "browser", r.url, r.title)
                }
            }
            "remove" -> Recents.drop(this, id)
            "clear" -> if (call.argument<Int>("page") == 0) Recents.clearAll(this) else DlHistory.clear(this)
            else -> DlHistory.list(this).firstOrNull { it.key == id }?.let { dlAction(call.method, it) }
        }
        result.success(null)
    }

    private fun dlAction(method: String, r: DlRec) {
        val u = uriOf(r)
        when (method) {
            "removeDl" -> DlHistory.remove(this, r.key)
            "deleteFile" -> { DlHistory.deleteFile(this, r); DlHistory.remove(this, r.key) }
            "openDl" -> {
                if (!r.ok) Notice.show(this, r.msg.ifBlank { "التحميل ده فشل" }, 2600L)
                else if (u.isEmpty() || !DlHistory.exists(this, r)) Notice.show(this, "الملف اتمسح أو اتنقل من مكانه", 2400L)
                else if (isVideo(r)) play("v", "local", u, r.title)
                else try {
                    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(u), r.mime.ifEmpty { "*/*" }).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                } catch (_: Throwable) { Notice.show(this, "مفيش تطبيق يفتح الملف ده", 2400L) }
            }
            "share" -> if (!u.startsWith("content:")) Notice.show(this, "المشاركة متاحة للملفات اللي في معرض الجهاز بس", 2600L) else try {
                val i = Intent(Intent.ACTION_SEND).setType(r.mime.ifEmpty { "*/*" }).putExtra(Intent.EXTRA_STREAM, Uri.parse(u)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(i, "مشاركة"))
            } catch (_: Throwable) { Notice.show(this, "ما قدرتش أشارك الملف", 2400L) }
            "retry" -> {
                val tid = r.key.split(":").getOrNull(1)?.toIntOrNull()
                val t = TaskCenter.items.firstOrNull { it.id == tid && it.state == 3 && it.title.contains(r.title) }
                if (t != null) { TaskCenter.retry(t); Notice.show(this, "🔁 بدأت إعادة المحاولة", 1800L) }
                else {
                    val w = if (r.src.isNotBlank()) TaskCenter.rebuildDl(applicationContext, r.src) else null
                    if (w != null) { TaskCenter.add(applicationContext, r.kind, "⬇ " + r.title, r.src, w); Notice.show(this, "🔁 بدأت إعادة التحميل", 1800L) }
                    else Notice.show(this, "الإعادة مش متاحة للتحميل ده — نزّله من مكانه تاني", 2800L)
                }
            }
        }
    }

    companion object {
        private var cached: FlutterEngine? = null
        private var onOpen: ((String, String, String, String) -> Unit)? = null
        private var onNav: ((Int) -> Unit)? = null

        /** true = اتفتحت بـFlutter. false = استخدم الشاشة النيتف (تلفزيون · تلفزيون متصل · المحرك ما اشتغلش). */
        fun open(act: Activity, page: Int, open: (String, String, String, String) -> Unit, nav: ((Int) -> Unit)?): Boolean {
            if (DeviceUi.isTv(act)) return false
            if (try { RemoteClient.state == RemoteClient.St.CONNECTED } catch (_: Throwable) { false }) return false
            return try {
                if (cached == null) cached = FlutterEngine(act.applicationContext)
                onOpen = open; onNav = nav
                act.startActivity(Intent(act, JoyFlutterHistory::class.java).putExtra("page", page))
                true
            } catch (t: Throwable) { LogStore.err("FlutterHist:open", t); false }
        }
    }
}
