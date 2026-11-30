package com.tttt.subtitler

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** (v1480) سجل التحميلات الدايم — بيتكتب لما أي مهمة تحميل تخلص أو تفشل (من TaskCenter.runOne) ويفضل بعد ما القايمة الحيّة تتمسح */
class DlRec(val key: String, val title: String, val kind: String, val uri: String, val path: String, val size: Long,
            val mime: String, val ok: Boolean, val msg: String, val ts: Long)

object DlHistory {
    private val lock = Any()
    private const val MAX = 200
    private fun file(ctx: Context) = File(ctx.filesDir, "dl_history.json")

    fun list(ctx: Context): List<DlRec> = synchronized(lock) { read(ctx) }

    private fun read(ctx: Context): List<DlRec> = try {
        val a = JSONArray(try { file(ctx).readText() } catch (_: Exception) { "[]" })
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            DlRec(it.optString("key"), it.optString("title"), it.optString("kind"), it.optString("uri"), it.optString("path"),
                it.optLong("size"), it.optString("mime"), it.optBoolean("ok"), it.optString("msg"), it.optLong("ts"))
        }
    } catch (_: Exception) { emptyList() }

    private fun write(ctx: Context, l: List<DlRec>) {
        val a = JSONArray()
        for (r in l) a.put(JSONObject().put("key", r.key).put("title", r.title).put("kind", r.kind).put("uri", r.uri).put("path", r.path)
            .put("size", r.size).put("mime", r.mime).put("ok", r.ok).put("msg", r.msg).put("ts", r.ts))
        try { file(ctx).writeText(a.toString()) } catch (_: Exception) {}
    }

    /** بيتنادى لما المهمة تنتهي: خلص (state 2) أو فشل (state 3). الباقي (إلغاء/إيقاف) مش بيتسجّل */
    fun record(ctx: Context, t: TaskItem) {
        try {
            if (t.kind != "download" && t.kind != "dm") return
            if (t.state != 2 && t.state != 3) return
            val uri = t.outUri?.toString() ?: ""
            val path = t.outPath
            val ok = t.state == 2
            val title = t.title.removePrefix("⬇ ").removePrefix("🎧 ").removePrefix("📥 ").removePrefix("📤 ").removePrefix("💾 ").trim()
            val now = System.currentTimeMillis()
            val r = DlRec(t.kind + ":" + t.id + ":" + now, title, t.kind, uri, path, t.outSize, t.mime, ok, if (ok) "" else t.msg, now)
            synchronized(lock) {
                // نجاح بعد فشل بنفس الاسم يشيل سطر الفشل القديم
                val old = read(ctx).filter { !(ok && !it.ok && it.title == title) }
                write(ctx, (listOf(r) + old).take(MAX))
            }
        } catch (_: Throwable) {}
    }

    fun remove(ctx: Context, key: String) { synchronized(lock) { write(ctx, read(ctx).filter { it.key != key }) } }
    fun clear(ctx: Context) { synchronized(lock) { write(ctx, emptyList()) } }
    /** الفايل لسه موجود؟ (مسار مباشر أو content uri بيتفتح) */
    fun exists(ctx: Context, r: DlRec): Boolean = try {
        if (r.path.isNotEmpty() && File(r.path).exists()) true
        else if (r.uri.startsWith("content:")) { ctx.contentResolver.openFileDescriptor(android.net.Uri.parse(r.uri), "r")?.use { true } ?: false }
        else if (r.uri.startsWith("file:")) File(android.net.Uri.parse(r.uri).path ?: "").exists()
        else false
    } catch (_: Throwable) { false }
    fun deleteFile(ctx: Context, r: DlRec) {
        try { if (r.path.isNotEmpty()) File(r.path).delete() } catch (_: Throwable) {}
        try { if (r.uri.startsWith("content:")) ctx.contentResolver.delete(android.net.Uri.parse(r.uri), null, null) } catch (_: Throwable) {}
        try { if (r.uri.startsWith("file:")) File(android.net.Uri.parse(r.uri).path ?: "").delete() } catch (_: Throwable) {}
    }
}
