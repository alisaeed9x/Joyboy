package com.tttt.subtitler

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.net.Uri
import android.widget.ArrayAdapter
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
    private var cSubs: List<Sub> = emptyList(); private var cSubsVid = ""; private var cSubsAt = 0L

    private fun split(src: String): Pair<String?, String?> =
        if (src.startsWith("http://") || src.startsWith("https://")) Pair(null, src) else Pair(src, null)

    private fun vidOf(ctx: Context, src: String): String {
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
        sv.show(hit.firstOrNull(), hit)
    }

    // (v2137) «ترجم» و⚙ بيفتحوا نفس شيت المشغّل الأساسي (TrLaneUi)
    override fun settings(act: Activity, src: String, title: String, hdr: Map<String, String>) {
        try { TrLaneUi(LiteHost(act, src, title, hdr)).show() } catch (e: Throwable) { LogStore.err("NvTr:sheet", e) }
    }

    override fun start(act: Activity, src: String, title: String, hdr: Map<String, String>) { go(act, src, title, hdr) }

    override fun badgeView(ctx: Context): android.view.View? = android.widget.LinearLayout(ctx).apply {
        orientation = android.widget.LinearLayout.HORIZONTAL; layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR; gravity = android.view.Gravity.CENTER_VERTICAL
        val gap = (6 * ctx.resources.displayMetrics.density).toInt()
        addView(TransBadge(ctx, Themes.current()), android.widget.LinearLayout.LayoutParams(-2, -2).apply { marginEnd = gap })
        addView(NetBadge(ctx), android.widget.LinearLayout.LayoutParams(-2, -2))
    }

    override fun badgeShow(v: android.view.View, act: Activity, src: String, title: String, hdr: Map<String, String>) {
        val row = v as? android.widget.LinearLayout ?: return
        val tr = row.getChildAt(0) as? TransBadge ?: return
        val s = snap(src)
        tr.set("🔊 " + s.pct + "% · " + s.sentences + " جملة ▾", "")
        tr.setOn(s.running && !s.paused, false)
        tr.setOnClickListener { settings(act, src, title, hdr) }
        (row.getChildAt(1) as? NetBadge)?.set(NetUse.fmt(NetUse.localTotal()), NetUse.fmt(NetUse.onlineTotal()))
    }

    /** المشغّل الخفيف: مسار الصوت بس، وشغله على محرك الخلفية */
    private class LiteHost(override val act: Activity, val src: String, val title: String, val hdr: Map<String, String>) : TrLaneHost {
        private fun job(): BgJob? = BgJobs.find(NvTrImpl.vidOf(act.applicationContext, src))
        private fun on(lane: String) = lane == TrPure.AUDIO
        override val lanes: List<String> get() = listOf(TrPure.AUDIO)
        override val engineStarted: Boolean get() = job()?.active == true
        override val trPct: Int get() = job()?.pct ?: 0
        override val visCount: Int get() = 0
        override fun laneRunning(lane: String): Boolean = on(lane) && job()?.let { it.active && !it.paused } == true
        override fun lanePaused(lane: String): Boolean = on(lane) && job()?.let { it.active && it.paused } == true
        override fun laneChangedLive(lane: String): Boolean = false
        override fun laneHasOld(lane: String): Boolean = false
        override fun positionMs(): Long = 0L
        override fun laneToggle(lane: String, on: Boolean) { TrState.setLane(lane, on); if (!on) laneStop(lane, null) }
        override fun laneStart(lane: String, fresh: Boolean, keepAudio: Boolean) {
            if (lanePaused(lane)) BgJobs.resume(act.applicationContext, NvTrImpl.vidOf(act.applicationContext, src)) else NvTrImpl.go(act, src, title, hdr)
        }
        override fun lanePause(lane: String) { BgJobs.pause(NvTrImpl.vidOf(act.applicationContext, src)) }
        override fun laneStop(lane: String, then: (() -> Unit)?) { BgJobs.stop(NvTrImpl.vidOf(act.applicationContext, src)); then?.invoke() }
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

    override fun marksView(ctx: Context): android.view.View? =
        DualProgress(ctx, Themes.current()).apply { marksOnly = true }

    override fun marksShow(v: android.view.View, src: String, durMs: Long) {
        val bar = v as? DualProgress ?: return
        val app = JoyApp.inst ?: return
        if (durMs <= 0L) return
        val vid = vidOf(app, src)
        bar.durSec = durMs / 1000.0
        bar.cov = Coverage.spans(subsOf(app, vid, BgJobs.find(vid)), 2.0)
        bar.invalidate()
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
        AlertDialog.Builder(act)
            .setTitle("💬 الجمل (" + LogArchive.translatedCount(subs) + " مترجمة من " + subs.size + ")")
            .setAdapter(ad) { _, i -> try { NvLive.act?.seekNow((subs[i].start * 1000).toLong()) } catch (_: Throwable) {} }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    // (v2139) نفس شاشة «اللوج العام» بتاعة البرنامج
    override fun log(act: Activity) {
        try { val th = Themes.current(); LogArchiveUi(act, Ui(act, th), th).showGeneral() } catch (e: Throwable) { LogStore.err("NvTr:log", e) }
    }
}
