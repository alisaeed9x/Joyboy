package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.util.TypedValue
import android.widget.ArrayAdapter
import android.widget.ScrollView
import android.widget.TextView
import com.devson.nvplayerlite.NvLive
import com.devson.nvplayerlite.NvTrApi
import com.devson.nvplayerlite.NvTrSnap
import java.io.File

/**
 * (v2130) ترجمة مشغّل Lite: بتشتغل على محرك الخلفية (BgJobs) من غير ما تعتمد على شاشة المشغّل الأساسي.
 * الأزرار والجملة المترجمة في :nvplayer؛ هنا التنفيذ بس. التقدّم بيتحفظ في نفس ملف التقدّم بتاع المشغّل الأساسي.
 */
object NvTrImpl : NvTrApi {
    private var cSrc = ""; private var cVid = ""
    private val trace = SentenceTrace("المشغل الجديد (Lite)")
    private var cSubs: List<Sub> = emptyList(); private var cSubsVid = ""; private var cSubsAt = 0L

    private fun split(src: String): Pair<String?, String?> =
        if (src.startsWith("http://") || src.startsWith("https://")) Pair(null, src) else Pair(src, null)

    fun vidOf(ctx: Context, src: String): String {
        if (src == cSrc && cVid.isNotEmpty()) return cVid
        val (u, w) = split(src)
        val v = try { BgJobs.videoId(ctx, u?.let { Uri.parse(it) }, w) } catch (_: Throwable) { "u:$src" }
        cSrc = src; cVid = v
        return v
    }

    private fun subsOf(ctx: Context, vid: String, j: BgJob?): List<Sub> {
        val e = j?.engine
        if (e != null) return try { ArrayList(e.subs) } catch (_: Throwable) { cSubs }
        val now = System.currentTimeMillis()
        if (vid == cSubsVid && now - cSubsAt < 3000L) return cSubs
        cSubsVid = vid; cSubsAt = now
        cSubs = try {
            val f = ProgressDirs.find(ctx, vid)
            if (f != null) Store(f.parentFile ?: File(ctx.filesDir, "progress"), Store.keyFor(vid)).load()?.subs ?: emptyList() else emptyList()
        } catch (_: Throwable) { emptyList() }
        return cSubs
    }

    override fun snap(src: String): NvTrSnap {
        val app = JoyApp.inst ?: return NvTrSnap(false, false, 0, 0, 0, "", "")
        val vid = vidOf(app, src)
        val j = BgJobs.find(vid)
        val subs = subsOf(app, vid, j)
        val net = try { NetUse.sessionText() } catch (_: Throwable) { "" }
        return NvTrSnap(j != null && j.active, j?.paused == true, j?.pct ?: 0, subs.size, LogArchive.translatedCount(subs), net, j?.err ?: "")
    }

    override fun subView(ctx: Context): android.view.View? =
        SubtitleView(ctx).apply { layoutDirection = I18n.pageDir; style = SubStyle.load { k, d -> Cfg.str(k, d) } }

    override fun subShow(v: android.view.View, src: String, posMs: Long) {
        val sv = v as? SubtitleView ?: return
        val app = JoyApp.inst ?: return
        val vid = vidOf(app, src)
        val subs = subsOf(app, vid, BgJobs.find(vid))
        try { val ns = SubStyle.load { k, d -> Cfg.str(k, d) }; if (ns != sv.style) sv.style = ns } catch (_: Throwable) {}   // نفس إعدادات «شكل الترجمة»؛ بتتبدّل بس لو اتغيّرت
        val t = posMs / 1000.0
        val hit = subs.filter { it.start <= t && t <= it.end && (it.translated.isNotBlank() || it.original.isNotBlank()) }
        trace.tick(posMs, true, subs, vid, 0L, true)
        sv.onShown = { trace.shown(it, posMs) }
        sv.show(hit.firstOrNull(), hit)
    }

    override fun start(act: Activity, src: String, title: String, hdr: Map<String, String>) {
        if (!TrWizard.saved()) {
            TrWizard.show(act, false) { _, _, start -> if (start) go(act, src, title, hdr) }
            return
        }
        go(act, src, title, hdr)
    }

    private fun go(act: Activity, src: String, title: String, hdr: Map<String, String>) {
        val app = act.applicationContext
        val blk = try { EngineRegistry.startBlockReason() } catch (_: Throwable) { null }
        if (blk != null) {
            Notice.show(act, if (blk == "key") "مفيش مفاتيح ${EngineRegistry.nm}" else "موديل ${EngineRegistry.nm} مش منزّل — نزّله من مركز الموديلات", 3200L)
            return
        }
        val (u, w0) = split(src)
        val aud = try { NvLive.act?.audioNow() } catch (_: Throwable) { null }   // (v2131) يوتيوب بصوت منفصل: التفريغ من لينك الصوت
        val w = aud ?: w0
        val vid = vidOf(app, src)
        val old = BgJobs.find(vid)
        val ok = if (old != null && old.state == "stopped") BgJobs.resumeStopped(app, old)
        else BgJobs.enqueue(app, BgJob(vid, title, u, w, HashMap(hdr)), "مشغّل Lite")
        Notice.show(act, if (ok) "🌐 الترجمة بدأت" else "الترجمة شغّالة بالفعل", 2200L)
    }

    override fun stop(src: String) { val app = JoyApp.inst ?: return; BgJobs.stop(vidOf(app, src)) }
    override fun pause(src: String) { val app = JoyApp.inst ?: return; BgJobs.pause(vidOf(app, src)) }
    override fun resume(act: Activity, src: String) { BgJobs.resume(act.applicationContext, vidOf(act.applicationContext, src)) }

    override fun settings(act: Activity, src: String, title: String, hdr: Map<String, String>) {
        try { TrLaneUi(NvLaneHost(act, src, title, hdr)).show(act.window.decorView) } catch (e: Throwable) { LogStore.err("NvTr:settings", e) }   // (v2137) نفس شيت إعدادات الترجمة بتاع المشغّل الأساسي
    }

    override fun netInfo(act: Activity) {
        Notice.show(act, "📶 استهلاك النت في الجلسة: " + (try { NetUse.sessionText() } catch (_: Throwable) { "—" }), 2600L)
    }

    private fun mmss(sec: Double): String {
        val t = sec.toInt().coerceAtLeast(0)
        return String.format(java.util.Locale.US, "%d:%02d", t / 60, t % 60)
    }

    override fun sentences(act: Activity, src: String) {
        val app = act.applicationContext
        val vid = vidOf(app, src)
        val subs = subsOf(app, vid, BgJobs.find(vid))
        if (subs.isEmpty()) { Notice.show(act, "مفيش جمل لسه — ابدأ الترجمة", 2000L); return }
        val rows = subs.map { mmss(it.start) + "   " + it.translated.ifBlank { it.original } }
        val ad = ArrayAdapter(act, android.R.layout.simple_list_item_1, rows)
        val lv = android.widget.ListView(act).apply { adapter = ad }
        val box = GAlert(act).setTitle("💬 الجمل (" + LogArchive.translatedCount(subs) + " مترجمة من " + subs.size + ")").setView(lv).setNegativeButton("إغلاق", null).create()
        lv.setOnItemClickListener { _, _, i, _ -> box.dismiss(); try { NvLive.act?.seekNow((subs[i].start * 1000).toLong()) } catch (_: Throwable) {} }
        box.show()
    }

    override fun log(act: Activity) {
        val f = File(act.applicationContext.filesDir, "general_log.txt")
        val txt = try { if (f.exists()) f.readText(Charsets.UTF_8).let { if (it.length > 12000) it.takeLast(12000) else it } else "" } catch (_: Throwable) { "" }
        val tv = TextView(act).apply {
            text = trace.text() + "\n\n──── اللوج العام ────\n" + txt.ifBlank { "اللوج فاضي" }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(24, 16, 24, 16)
        }
        val sv = ScrollView(act).apply { addView(tv) }
        GAlert(act).setTitle("📜 اللوج").setView(sv).setNegativeButton("إغلاق", null).show()
        sv.post { sv.fullScroll(android.view.View.FOCUS_DOWN) }
    }
}
