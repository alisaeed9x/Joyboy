package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** عمليات الملف من ⋮ في قايمة الفيديوهات: تفاصيل · إعادة تسمية · نقل · مشاركة · حذف.
 *  على أندرويد 10+ الملفات اللي مش بتاعة التطبيق بتحتاج موافقة النظام (نافذة تأكيد بتظهر مرة لكل عملية). */
class MediaOps(private val act: Activity, private val ui: Ui, private val th: Theme, private val onChanged: () -> Unit) {
    companion object {
        const val REQ = 4721
        @Volatile private var askedAllFiles = false
    }
    /** (v1010) «إدارة كل الملفات» ما بتتطلبش أول تثبيت: أول عملية ملفات في التشغيلة بتشرحها وتسأل، ولو لأ العملية بتكمّل بموافقة النظام كل مرة */
    private fun gate(go: () -> Unit) {
        if (Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager() || askedAllFiles) { go(); return }
        askedAllFiles = true
        PermAsk.allFiles(act, { go() }, { go() })
    }
    private var pending: (() -> Unit)? = null

    /** مع صلاحية «إدارة كل الملفات» (أو أندرويد 9-) بنتعامل مع الملف مباشرة من غير نافذة موافقة النظام */
    private fun fileOps(v: VideoItem) = v.folderKey.startsWith("/") && (Build.VERSION.SDK_INT < 30 && Build.VERSION.SDK_INT < 29 || (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()))
    private fun toast(m: String) = Notice.show(act, (m).toString(), 3600L)
    private fun busy(v: VideoItem): Boolean {
        if (BgJobs.isActive(v.videoId)) { toast("الفيديو ده بيترجم في الخلفية — وقّف الترجمة الأول من ⋮"); return true }
        return false
    }

    /** بينفّذ العملية؛ لو النظام رفض (SecurityException) بيطلب الموافقة ويعيد التنفيذ بعدها */
    private fun access(uri: Uri, delete: Boolean, op: () -> Unit, afterSystemDelete: () -> Unit = {}) = accessMany(listOf(uri), delete, op, afterSystemDelete)

    /** نفس اللي فوق بس لأكتر من ملف في طلب موافقة واحد (أندرويد 11+) — للعمليات على فولدر كامل */
    private fun accessMany(uris: List<Uri>, delete: Boolean, op: () -> Unit, afterSystemDelete: () -> Unit = {}) {
        try { op(); return } catch (e: SecurityException) {
            try {
                val cr = act.contentResolver
                val sender = when {
                    Build.VERSION.SDK_INT >= 30 -> (if (delete) MediaStore.createDeleteRequest(cr, uris) else MediaStore.createWriteRequest(cr, uris)).intentSender
                    Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException && uris.size == 1 -> e.userAction.actionIntent.intentSender
                    else -> throw e
                }
                pending = if (delete && Build.VERSION.SDK_INT >= 30) afterSystemDelete else op
                act.startIntentSenderForResult(sender, REQ, null, 0, 0, 0)
            } catch (e2: Exception) { toast("النظام منع العملية دي: " + (e2.message ?: "").take(80)) }
        } catch (e: Exception) { toast("فشلت العملية: " + (e.message ?: e.javaClass.simpleName).take(100)) }
    }

    fun onResult(code: Int, resultOk: Boolean): Boolean {
        if (code != REQ) return false
        val p = pending; pending = null
        if (!resultOk) { toast("اتلغت العملية"); return true }
        try { p?.invoke() } catch (e: Exception) { toast("فشلت العملية: " + (e.message ?: "").take(100)) }
        return true
    }

    private fun askText(title: String, value: String, hint: String, okLabel: String, f: (String) -> Unit) {
        val et = EditText(act).apply {
            setText(value); setSelection(text.length); this.hint = hint; inputType = InputType.TYPE_CLASS_TEXT; layoutDirection = View.LAYOUT_DIRECTION_LTR
            setTextColor(th.text); setHintTextColor(th.muted); setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10)); background = ui.box(th.surface, th.border, 10)
        }
        val box = LinearLayout(act).apply { setPadding(ui.dp(18), ui.dp(8), ui.dp(18), 0); addView(et, LinearLayout.LayoutParams(-1, -2)) }
        GAlert(act).setTitle(title).setView(box).setPositiveButton(okLabel) { _, _ -> f(et.text.toString().trim()) }.setNegativeButton("إلغاء", null).show()
    }

    // ===== إعادة تسمية =====
    fun rename(v: VideoItem) = gate { rename0(v) }
    private fun rename0(v: VideoItem) {
        if (busy(v)) return
        val ext = v.name.substringAfterLast('.', "")
        val base = v.name.substringBeforeLast('.', v.name)
        askText("✏ إعادة تسمية", base, "الاسم الجديد (من غير الامتداد)", "تغيير") { nn ->
            val clean = nn.replace(Regex("[\\\\/:*?\"<>|]"), "").trim()
            if (clean.isEmpty()) { toast("الاسم فاضي أو فيه رموز ممنوعة"); return@askText }
            val newName = if (ext.isEmpty()) clean else "$clean.$ext"
            if (newName == v.name) return@askText
            val uri = Uri.parse(v.uri)
            val op = {
                if (!fileOps(v)) {
                    val cv = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newName) }
                    if (act.contentResolver.update(uri, cv, null, null) <= 0) throw Exception("النظام ماغيّرش الاسم")
                } else {
                    val old = File(v.folderKey, v.name); val nw = File(v.folderKey, newName)
                    if (nw.exists() || !old.renameTo(nw)) throw Exception("ماقدرتش أغيّر اسم الملف")
                    android.media.MediaScannerConnection.scanFile(act, arrayOf(old.path, nw.path), null, null)
                }
                migrateProgress(v, newName)
                toast("✅ اتغير الاسم: $newName"); onChanged()
            }
            access(uri, false, op)
        }
    }

    /** الترجمة المحفوظة مربوطة باسم+حجم الملف — لازم تتنقل للاسم الجديد */
    private fun migrateProgress(v: VideoItem, newName: String) {
        try {
            val oldId = v.videoId; val newId = "f:$newName:${v.size}"
            for (dir in ProgressDirs.dirs(act)) {
                val o = File(dir, Store.keyFor(oldId) + ".json"); val n = File(dir, Store.keyFor(newId) + ".json")
                if (o.exists() && !n.exists()) o.renameTo(n)
            }
            Recents.rename(act, oldId, newId, Recents.titleOf(newId))
        } catch (e: Exception) { LogStore.err("MediaOps:114", e) }
    }

    // ===== نقل =====
    private fun relOf(key: String): String? {
        val r = when {
            key.startsWith("rel:") -> key.removePrefix("rel:")
            key.startsWith("/storage/emulated/0/") -> key.removePrefix("/storage/emulated/0/")
            else -> return null
        }.trim('/')
        return if (r.isEmpty()) null else "$r/"
    }

    // ===== عمليات الفولدر كله (من ⋮ الفولدر) =====
    private fun folderBusy(f: FolderItem): Boolean = f.videos.any { busy(it) }

    /** إعادة تسمية الفولدر: بتنقل كل فيديوهاته للمسار الجديد (الترجمات مربوطة بالاسم+الحجم فمابتتأثرش) */
    fun renameFolder(f: FolderItem) = gate { renameFolder0(f) }
    private fun renameFolder0(f: FolderItem) {
        if (f.videos.isEmpty()) { toast("الفولدر فاضي"); return }
        if (folderBusy(f)) return
        val rel = relOf(f.key) ?: run { toast("مقدرش أغيّر اسم الفولدر ده (مش على الذاكرة الداخلية)"); return }
        val parent = rel.trimEnd('/').substringBeforeLast('/', "")
        val cur = rel.trimEnd('/').substringAfterLast('/')
        askText("✏ إعادة تسمية الفولدر", cur, "الاسم الجديد", "تغيير") { nn ->
            val clean = nn.replace(Regex("[\\\\/:*?\"<>|]"), "").trim()
            if (clean.isEmpty()) { toast("الاسم فاضي أو فيه رموز ممنوعة"); return@askText }
            if (clean == cur) return@askText
            val newRel = (if (parent.isEmpty()) "" else "$parent/") + clean + "/"
            val uris = f.videos.map { Uri.parse(it.uri) }
            val op = {
                if (f.videos.all { fileOps(it) }) {
                    val root = Environment.getExternalStorageDirectory()
                    val old = File(root, rel); val nw = File(root, newRel)
                    if (nw.exists() || !old.renameTo(nw)) throw Exception("ماقدرتش أغيّر اسم الفولدر")
                    android.media.MediaScannerConnection.scanFile(act, f.videos.flatMap { listOf(File(old, it.name).path, File(nw, it.name).path) }.toTypedArray(), null, null)
                } else {
                    for (u in uris) {
                        val cv = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, newRel) }
                        if (act.contentResolver.update(u, cv, null, null) <= 0) throw Exception("النظام ماقدرش ينقل الملفات")
                    }
                }
                toast("✅ اتغير اسم الفولدر: $clean"); onChanged()
            }
            accessMany(uris, false, op)
        }
    }

    /** مسح الفولدر بكل فيديوهاته (ومعاهم الترجمات المحفوظة) */
    fun deleteFolder(f: FolderItem) = gate { deleteFolder0(f) }
    private fun deleteFolder0(f: FolderItem) {
        if (f.videos.isEmpty()) { toast("الفولدر فاضي"); return }
        if (folderBusy(f)) return
        GAlert(act).setTitle("🗑 مسح الفولدر").setMessage("هتمسح «${f.name}» بكل اللي فيه (${f.videos.size} فيديو) من الجهاز نهائيًا ومعاهم الترجمات المحفوظة. متأكد؟")
            .setPositiveButton("امسح الكل") { _, _ ->
                val uris = f.videos.map { Uri.parse(it.uri) }
                val cleanup = {
                    for (v in f.videos) {
                        try { ProgressDirs.deleteAll(act, v.videoId) } catch (e: Exception) { LogStore.err("MediaOps:170", e) }
                        Recents.drop(act, v.videoId)
                    }
                    toast("🗑 اتمسح الفولدر"); onChanged()
                }
                val op = {
                    for (v in f.videos) {
                        if (!fileOps(v)) { if (act.contentResolver.delete(Uri.parse(v.uri), null, null) <= 0) throw Exception("النظام ماحذفش ${v.name}") }
                        else { val ff = File(v.folderKey, v.name); if (!ff.delete()) throw Exception("ماقدرتش أمسح ${v.name}"); android.media.MediaScannerConnection.scanFile(act, arrayOf(ff.path), null, null) }
                    }
                    cleanup()
                }
                accessMany(uris, true, op, cleanup)
            }.setNegativeButton("إلغاء", null).show()
    }

    fun move(v: VideoItem, folders: List<FolderItem>) = gate { move0(v, folders) }
    private fun move0(v: VideoItem, folders: List<FolderItem>) {
        if (busy(v)) return
        val cur = relOf(v.folderKey)
        val opts = folders.mapNotNull { f -> relOf(f.key)?.let { f.name to it } }.filter { it.second != cur }.distinctBy { it.second }
        val labels = (opts.map { "📁 " + it.first + "   (" + it.second + ")" } + "➕ مجلد جديد…").toTypedArray()
        GAlert(act).setTitle("📁 نقل «${v.title}» إلى").setItems(labels) { _, i ->
            if (i < opts.size) doMove(v, opts[i].second)
            else askText("مجلد جديد", "Movies/", "المسار بالنسبة للذاكرة (مثال: Movies/أنمي)", "نقل") { p ->
                val rel = p.trim().trim('/').replace(Regex("/+"), "/")
                if (rel.isEmpty() || rel.contains("..")) { toast("مسار غير صالح"); return@askText }
                doMove(v, "$rel/")
            }
        }.setNegativeButton("إلغاء", null).show()
    }
    private fun doMove(v: VideoItem, rel: String) {
        val uri = Uri.parse(v.uri)
        val op = {
            if (!fileOps(v)) {
                val cv = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, rel) }
                if (act.contentResolver.update(uri, cv, null, null) <= 0) throw Exception("النظام ماقدرش ينقل الملف")
            } else {
                val dir = File(Environment.getExternalStorageDirectory(), rel); dir.mkdirs()
                val old = File(v.folderKey, v.name); val nw = File(dir, v.name)
                if (nw.exists() || !old.renameTo(nw)) throw Exception("ماقدرتش أنقل الملف")
                android.media.MediaScannerConnection.scanFile(act, arrayOf(old.path, nw.path), null, null)
            }
            toast("✅ اتنقل إلى $rel"); onChanged()
        }
        access(uri, false, op)
    }

    /** (v658) نقل أكتر من فيديو مرة واحدة: قايمة بأسماء الفولدرات (+ فولدر جديد) ثم نقل الكل بطلب موافقة واحد */
    fun moveMany(vs: List<VideoItem>, folders: List<FolderItem>) = gate { moveMany0(vs, folders) }
    private fun moveMany0(vs: List<VideoItem>, folders: List<FolderItem>) {
        if (vs.isEmpty()) return
        if (vs.size == 1) { move(vs[0], folders); return }
        if (vs.any { busy(it) }) return
        val curs = vs.mapNotNull { relOf(it.folderKey) }.toSet()
        val opts = folders.mapNotNull { f -> relOf(f.key)?.let { f.name to it } }.filter { !(curs.size == 1 && it.second == curs.first()) }.distinctBy { it.second }
        val labels = (opts.map { "📁 " + it.first + "   (" + it.second + ")" } + "➕ مجلد جديد…").toTypedArray()
        GAlert(act).setTitle("📁 نقل ${vs.size} إلى").setItems(labels) { _, i ->
            if (i < opts.size) doMoveMany(vs, opts[i].second)
            else askText("مجلد جديد", "Movies/", "المسار بالنسبة للذاكرة (مثال: Movies/أنمي)", "نقل") { p ->
                val rel = p.trim().trim('/').replace(Regex("/+"), "/")
                if (rel.isEmpty() || rel.contains("..")) { toast("مسار غير صالح"); return@askText }
                doMoveMany(vs, "$rel/")
            }
        }.setNegativeButton("إلغاء", null).show()
    }
    private fun doMoveMany(vs: List<VideoItem>, rel: String) {
        val uris = vs.map { Uri.parse(it.uri) }
        val op = {
            var n = 0
            for (v in vs) {
                if (!fileOps(v)) {
                    val cv = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, rel) }
                    if (act.contentResolver.update(Uri.parse(v.uri), cv, null, null) <= 0) throw Exception("النظام ماقدرش ينقل ${v.name}")
                } else {
                    val dir = File(Environment.getExternalStorageDirectory(), rel); dir.mkdirs()
                    val old = File(v.folderKey, v.name); val nw = File(dir, v.name)
                    if (nw.exists() || !old.renameTo(nw)) throw Exception("ماقدرتش أنقل ${v.name}")
                    android.media.MediaScannerConnection.scanFile(act, arrayOf(old.path, nw.path), null, null)
                }
                n++
            }
            toast("✅ اتنقل $n إلى $rel"); onChanged()
        }
        accessMany(uris, false, op)
    }



    /** (v2211) نوع المشاركة من الملفات نفسها: الأغاني ماتتبعتش على إنها فيديو */
    private fun shareType(vs: List<VideoItem>): String {
        val kinds = vs.map { v -> (try { act.contentResolver.getType(Uri.parse(v.uri)) } catch (_: Exception) { null })?.substringBefore('/') ?: "video" }.distinct()
        return if (kinds.size == 1) kinds[0] + "/*" else "*/*"
    }

    fun share(v: VideoItem) {
        try {
            act.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(shareType(listOf(v))).putExtra(Intent.EXTRA_STREAM, Uri.parse(v.uri))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "مشاركة الفيديو"))
        } catch (_: Exception) { toast("ماقدرتش أشارك الملف ده") }
    }

    /** مشاركة أكتر من فيديو مرة واحدة */
    fun shareMany(vs: List<VideoItem>) {
        if (vs.isEmpty()) return
        if (vs.size == 1) { share(vs[0]); return }
        try {
            val si = Intent(Intent.ACTION_SEND_MULTIPLE).setType(shareType(vs))
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(vs.map { v -> Uri.parse(v.uri) }))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            act.startActivity(Intent.createChooser(si, "مشاركة ${vs.size} فيديو"))
        } catch (_: Exception) { toast("ماقدرتش أشارك الملفات دي") }
    }

    // ===== حذف =====
    fun delete(v: VideoItem) = gate { delete0(v) }
    private fun delete0(v: VideoItem) {
        if (busy(v)) return
        GAlert(act).setTitle("🗑 حذف الملف").setMessage("هتمسح «${v.name}» من الجهاز نهائيًا (ومعاه الترجمة/الكلمات المحفوظة له). متأكد؟")
            .setPositiveButton("احذف") { _, _ ->
                val uri = Uri.parse(v.uri)
                val cleanup = {
                    try { ProgressDirs.deleteAll(act, v.videoId) } catch (e: Exception) { LogStore.err("MediaOps:244", e) }
                    Recents.drop(act, v.videoId)
                    toast("🗑 اتمسح"); onChanged()
                }
                val op = {
                    if (!fileOps(v)) { if (act.contentResolver.delete(uri, null, null) <= 0) throw Exception("النظام ماحذفش الملف") }
                    else { val f = File(v.folderKey, v.name); if (!f.delete()) throw Exception("ماقدرتش أمسح الملف"); android.media.MediaScannerConnection.scanFile(act, arrayOf(f.path), null, null) }
                    cleanup()
                }
                access(uri, true, op, cleanup)
            }.setNegativeButton("إلغاء", null).show()
    }

    // ===== تفاصيل =====
    fun details(v: VideoItem, rec: Recent?) {
        Thread {
            val L = ArrayList<Pair<String, String>>()
            val fmt = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.US)
            L += "الاسم" to v.name
            L += "المكان" to (if (v.folderKey.startsWith("/")) v.folderKey else v.folderPath) + "/" + v.name
            L += "الحجم" to VideoLib.fmtSize(v.size) + "  (" + String.format(Locale.US, "%,d", v.size) + " بايت)"
            if (v.durMs > 0) L += "المدة" to VideoLib.fmtDur(v.durMs)
            if (v.added > 0) L += "تاريخ الإضافة" to fmt.format(Date(v.added * 1000L))
            if (v.modified > 0) L += "آخر تعديل" to fmt.format(Date(v.modified * 1000L))
            L += "الصيغة" to v.ext.uppercase()
            var w = v.w; var h = v.h
            try {
                val mr = MediaMetadataRetriever()
                try {
                    mr.setDataSource(act, Uri.parse(v.uri))
                    if (w <= 0) w = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    if (h <= 0) h = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { L += "معدل البت الكلي" to String.format(Locale.US, "%.2f Mbps", it / 1_000_000.0) }
                    if (Build.VERSION.SDK_INT >= 23) mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()?.let { L += "الإطارات/ثانية" to String.format(Locale.US, "%.2f", it) }
                    mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.takeIf { it != "0" }?.let { L += "الدوران" to "$it°" }
                } finally { try { mr.release() } catch (e: Exception) { LogStore.err("MediaOps:279", e) } }
            } catch (e: Exception) { LogStore.err("MediaOps:280", e) }
            if (w > 0 && h > 0) L.add(4.coerceAtMost(L.size), "الأبعاد" to "$w × $h")
            try {
                val ex = MediaExtractor()
                try {
                    ex.setDataSource(act, Uri.parse(v.uri), null)
                    var ai = 0
                    for (i in 0 until ex.trackCount) {
                        val f = ex.getTrackFormat(i); val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                        when {
                            mime.startsWith("video/") -> L += "فيديو" to mime.removePrefix("video/").uppercase() + (if (f.containsKey(MediaFormat.KEY_FRAME_RATE)) "  ·  " + f.getInteger(MediaFormat.KEY_FRAME_RATE) + " fps" else "")
                            mime.startsWith("audio/") -> {
                                ai++
                                val lang = if (f.containsKey(MediaFormat.KEY_LANGUAGE)) f.getString(MediaFormat.KEY_LANGUAGE) else null
                                val ch = if (f.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).toString() + " قناة" else ""
                                val sr = if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE)) f.getInteger(MediaFormat.KEY_SAMPLE_RATE).toString() + " Hz" else ""
                                L += "صوت $ai" to listOfNotNull(mime.removePrefix("audio/").uppercase(), lang?.takeIf { it != "und" }, ch.ifEmpty { null }, sr.ifEmpty { null }).joinToString("  ·  ")
                            }
                            else -> L += "ترجمة/نص" to mime
                        }
                    }
                } finally { try { ex.release() } catch (e: Exception) { LogStore.err("MediaOps:301", e) } }
            } catch (e: Exception) { LogStore.err("MediaOps:302", e) }
            if (rec != null && rec.subs > 0) L += "ترجمة التطبيق" to "${rec.subs} جملة · تغطية ${rec.percent}%"
            val body = L.joinToString("\n\n") { it.first + ":\n" + it.second }
            act.runOnUiThread {
                if (act.isDestroyed) return@runOnUiThread
                val tv = IconTextView(act).apply { this.text = body; textSize = 13f; setTextColor(th.text); setTextIsSelectable(true); layoutDirection = com.tttt.subtitler.I18n.pageDir; setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(10)) }
                GAlert(act).setTitle("ℹ تفاصيل الملف").setView(ScrollView(act).apply { addView(tv) })
                    .setPositiveButton("تمام", null)
                    .setNeutralButton("نسخ المسار") { _, _ ->
                        val p = (if (v.folderKey.startsWith("/")) v.folderKey else v.folderPath) + "/" + v.name
                        (act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("path", p)); toast("اتنسخ المسار")
                    }.show()
            }
        }.apply { isDaemon = true }.start()
    }
}

/**
 * (v658) «تشغيل على التلفزيون» لأكتر من فيديو: الموبايل بيحتفظ بالقايمة وبيبعت فيديو واحد للتلفزيون كل مرة.
 * ⏮ ⏭ في شاشة التحكم بتنقل بين فيديوهات القايمة (لفّة لا نهائية). مفيش تغيير على كود التلفزيون.
 */
object TvQueue {
    @Volatile var items: List<VideoItem> = emptyList()
    @Volatile var startAt = 0L   // (v2383) مكان البداية لأول أغنية بس
    @Volatile var idx = 0
    @Volatile private var how = ""
    private var host: java.lang.ref.WeakReference<Activity>? = null
    @Volatile private var lastRemote = 0L
    val active: Boolean get() = items.size > 1

    fun start(act: Activity, vs: List<VideoItem>, i: Int = 0, how: String = "") {
        if (vs.isEmpty()) return
        items = vs; idx = i.coerceIn(0, vs.size - 1); this.how = how
        playCur(act)
    }

    @Volatile var tvShuffle = false
    private val shuffled = HashSet<String>()   // (v2431) اللي اتشغّل في اللفة دي: ما يتكررش لحد ما يخلصوا
    fun step(act: Activity, d: Int) {
        if (items.isEmpty()) return
        // (v2430) قايمة موسيقى على التلفزيون والعشوائي شغّال: التالي عشوائي مش بالترتيب
        idx = if ((MusicEngine.shuffle || tvShuffle) && how == "audio" && d > 0 && items.size > 1) {
            items.getOrNull(idx)?.let { shuffled.add(it.uri) }
            var pool = items.indices.filter { it != idx && items[it].uri !in shuffled }
            if (pool.isEmpty()) { shuffled.clear(); pool = items.indices.filter { it != idx } }
            pool.random()
        } else (((idx + d) % items.size) + items.size) % items.size
        playCur(act)
    }

    /** التالي/السابق من المصغّر أو الريموت أو من التلفزيون نفسه: القايمة على الموبايل هي صاحبة الترتيب */
    fun remoteStep(d: Int): Boolean {
        if (!active) return false
        // (v2387) الشاشة اللي بعتت القايمة ممكن تكون اتقفلت: ناخد الشاشة المفتوحة بدل ما الأمر يروح للتلفزيون ويقدّم ١٠ث
        val a = host?.get()?.takeIf { !it.isDestroyed } ?: TvMiniBar.activity() ?: return false
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastRemote < 1500L) return true
        lastRemote = now
        a.runOnUiThread { step(a, d) }
        return true
    }

    fun clear() { items = emptyList(); idx = 0; how = "" }
    /** اتبعت للتلفزيون حاجة تانية من برّه القايمة */
    fun keep(uri: String?) { if (items.getOrNull(idx)?.uri != uri) clear() }

    private fun playCur(act: Activity) {
        val v = items.getOrNull(idx) ?: return
        host = java.lang.ref.WeakReference(act)
        val audio = how == Links.AUDIO || Links.kind(v.uri) == Links.Kind.AUDIO ||
            (try { act.contentResolver.getType(android.net.Uri.parse(v.uri))?.startsWith("audio/") == true } catch (_: Throwable) { false })   // (v2363) القايمة تتبعت من أي مكان
        val n = items.size
        val before = if (n > 1) items[(idx - 1 + n) % n].title else ""
        val after = if (n > 1) items[(idx + 1) % n].title else ""
        val sent = PlayTarget.force(act, MediaSpec(uri = v.uri, title = v.title, startMs = startAt.also { startAt = 0L }, how = how)) {
            if (audio) {
                MusicEngine.stopAll()
                // (v2351) القايمة كلها تروح للتلفزيون؛ لو نسخته قديمة نرجع للطريقة القديمة (العناوين بس)
                val all = items; val at = idx; val app = act.applicationContext
                Thread {
                    try {
                        val arr = org.json.JSONArray()
                        val from = (at - 100).coerceAtLeast(0)
                        var cur = -1   // (v2377) مكان الأغنية الشغالة جوه القايمة المبعوتة نفسها
                        val known = MusicScan.cache?.associateBy { it.uri } ?: emptyMap()   // (v2355) المغني والمدة
                        for (t in all.subList(from, (from + 300).coerceAtMost(all.size))) {
                            val url = CastServer.publishMore(app, t.uri) ?: continue
                            val m = known[t.uri]
                            val fx = m?.let { SongId.override(it.id) }
                            if (t === all.getOrNull(at)) cur = arr.length()
                            val art = m?.let { x -> Thumbs.trackArtPath(app, x.id) }?.let { p -> CastServer.publishMore(app, p) } ?: ""   // (v2377) غلاف الموبايل
                            arr.put(org.json.JSONObject().put("url", url).put("title", fx?.first ?: t.title)
                                .put("artist", fx?.second ?: m?.artist ?: "").put("dur", m?.durMs ?: 0L).put("art", art))
                        }
                        if (arr.length() > 1) {
                            // (v2377) + مكان الأغنية الشغالة: التلفزيون يروح لنفس الأغنية بدل ما يفضل على اللي قبله
                            val (c, body) = RemoteClient.postJson("/music", org.json.JSONObject().put("a", "list").put("items", arr).put("i", cur))
                            if (c == 200 && body.contains("\"list\"")) { if (items === all) clear(); return@Thread }
                        }
                    } catch (e: Throwable) { LogStore.err("TvQueue:list", e) }
                    try { RemoteClient.postJson("/music", org.json.JSONObject().put("a", "queue").put("prev", before).put("next", after)) } catch (e: Throwable) { LogStore.err("TvQueue:titles", e) } }.apply { isDaemon = true }.start()
            }
        }
        if (sent && n > 1) Notice.show(act, "📺 ${idx + 1}/$n — ${v.title}", 2600L)
    }
}
