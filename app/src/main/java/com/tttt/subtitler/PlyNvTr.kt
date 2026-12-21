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
        val t = (posMs - NvTrActions.offset(vid)) / 1000.0   // (v2148) تزامن التوقيت
        if (Cfg.str("songskip", "0") == "1") SongSkip.skipTarget(subs, t)?.let { try { NvLive.act?.seekNow((it * 1000).toLong() + NvTrActions.offset(vid)) } catch (_: Throwable) {} }
        val hit = subs.filter { it.start <= t && t <= it.end && (it.translated.isNotBlank() || it.original.isNotBlank()) }
        val shown = if (TrProfile.mode() == TrProfile.TX) hit.map { if (it.original.isBlank()) it else it.copy(translated = "( " + it.original + " )") } else hit
        sv.show(shown.firstOrNull(), shown)
    }

    // (v2137) «ترجم» و⚙ بيفتحوا نفس شيت المشغّل الأساسي (TrLaneUi)
    override fun settings(act: Activity, src: String, title: String, hdr: Map<String, String>) {
        try { TrLaneUi(LiteHost(act, src, title, hdr)).show() } catch (e: Throwable) { LogStore.err("NvTr:sheet", e) }
    }

    override fun start(act: Activity, src: String, title: String, hdr: Map<String, String>) { go(act, src, title, hdr) }

    override fun capView(ctx: Context, kind: String): android.view.View? =
        if (kind == "net") NetBadge(ctx) else TransBadge(ctx, Themes.current())

    override fun capShow(v: android.view.View, kind: String, act: Activity, src: String, title: String, hdr: Map<String, String>) {
        val s = snap(src)
        if (v is TransBadge) {
            v.set("🔊 " + s.pct + "% · " + s.sentences + " جملة ▾", "")
            v.setOn(s.running && !s.paused, false)
            v.setOnClickListener { settings(act, src, title, hdr) }
        } else if (v is NetBadge) v.set(NetUse.fmt(NetUse.localTotal()), NetUse.fmt(NetUse.onlineTotal()))
    }

    override fun layout(): com.devson.nvplayerlite.NvLayout = JoyLayout.forPlayer(NvLitePlug.id)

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
        private fun vid(): String = NvTrImpl.vidOf(act.applicationContext, src)
        override fun laneChangedLive(lane: String): Boolean {
            val old = NvTrImpl.snaps[vid()] ?: return false
            return (laneRunning(lane) || lanePaused(lane)) && old != TrState.laneSnapshot(lane)
        }
        override fun markSnap(lane: String) { NvTrImpl.snaps[vid()] = TrState.laneSnapshot(lane) }
        override fun laneHasOld(lane: String): Boolean = on(lane) && NvTrImpl.subsOf(act.applicationContext, vid(), job()).isNotEmpty()
        override fun positionMs(): Long = try { NvLive.act?.posNow() ?: 0L } catch (_: Throwable) { 0L }
        override fun laneToggle(lane: String, on: Boolean) { TrState.setLane(lane, on); if (!on) laneStop(lane, null) }
        override fun laneStart(lane: String, fresh: Boolean, keepAudio: Boolean) {
            if (!fresh && lanePaused(lane)) { BgJobs.resume(act.applicationContext, vid()); return }
            markSnap(lane)
            if (fresh && job()?.active == true) laneStop(lane) { NvTrImpl.go(act, src, title, hdr, true) }
            else NvTrImpl.go(act, src, title, hdr, fresh)
        }
        override fun lanePause(lane: String) { BgJobs.pause(vid()) }
        override fun laneStop(lane: String, then: (() -> Unit)?) {
            val id = vid()
            if (then == null) { BgJobs.stop(id); return }
            Thread {   // الإيقاف بياخد وقت لحد ما التقدّم يتحفظ
                val done = BgJobs.stopAndWait(id, 8000L)
                act.runOnUiThread { if (done) then() else Notice.show(act, "الترجمة لسه بتقف — جرّب تاني", 2600L) }
            }.start()
        }
        /** تغيير اللهجة / «تفريغ بس» وهي شغّالة: بيسري على الجمل الجاية */
        override fun liveApply(kind: String, prevMode: Int, prevDia: String) {
            val e = job()?.engine ?: return
            try {
                val tx = TrProfile.mode() == TrProfile.TX
                e.transOnly = tx; e.origView = tx
                if (!tx) e.setDialect(if (TrProfile.mode() == TrProfile.DIA) TrProfile.dialect() else "")
            } catch (t: Throwable) { LogStore.err("NvTr:live", t) }
        }
        override fun curEngDia(): String = job()?.engine?.convDialect?.ifBlank { "فصحى" } ?: ""
        override fun engSync() { try { job()?.engine?.convDialect = Cfg.str("conv_dialect", "") } catch (_: Throwable) {} }
    }

    private val snaps = HashMap<String, String>()

    private fun go(act: Activity, src: String, title: String, hdr: Map<String, String>, fresh: Boolean = false) {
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
        val ok = if (!fresh && old != null && old.state == "stopped") BgJobs.resumeStopped(app, old)
        else BgJobs.enqueue(app, BgJob(vid, title, u, w, HashMap(hdr)).also { it.fresh = fresh }, "مشغّل Lite")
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
            .setNeutralButton("📋 نسخ كل الترجمات") { _, _ -> copy(act, rows.joinToString("\n")) }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun copy(act: Activity, text: String) {
        try {
            val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Joyboy", text))
            Notice.show(act, "📋 اتنسخ", 1600L)
        } catch (e: Throwable) { LogStore.err("NvTr:copy", e); Notice.show(act, "⚠ النسخ فشل — النص كبير", 2200L) }
    }

    override fun icon(id: String): String = JoyLayout.item(id)?.icon ?: "?"

    /** (v2144) أزرار منطقها برّه Player.kt */
    override fun action(id: String, act: Activity, src: String, title: String, hdr: Map<String, String>) {
        try {
            val app0 = act.applicationContext
            if (NvTrActions.run(id, act, src, title, { vidOf(app0, src) }, { BgJobs.find(vidOf(app0, src))?.engine }) { val v = vidOf(app0, src); subsOf(app0, v, BgJobs.find(v)) }) return
            when (id) {
                "engine", "dialect", "keys" -> settings(act, src, title, hdr)   // الصفوف دي جوه شيت الترجمة المشترك
                "bg_tr" -> start(act, src, title, hdr)
                "versions" -> { val th = Themes.current(); TrLibUi(act, Ui(act, th), th).show() }
                "export_srt" -> {
                    val app = act.applicationContext
                    val txt = TrLib.srtText(app, vidOf(app, src))
                    if (txt == null) Notice.show(act, "مفيش ترجمة محفوظة للفيديو ده", 2200L) else copy(act, txt)
                }
            }
        } catch (e: Throwable) { LogStore.err("NvTr:action:" + id, e) }
    }

    override fun log(act: Activity) {
        val f = File(act.applicationContext.filesDir, "session_log.txt")
        val all = try { if (f.exists()) f.readText(Charsets.UTF_8).takeLast(150000) else "" } catch (_: Throwable) { "" }
        val tv = android.widget.TextView(act).apply {
            text = all.takeLast(12000).ifBlank { "اللوج فاضي" }
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(24, 16, 24, 16)
        }
        val sv = android.widget.ScrollView(act).apply { addView(tv) }
        AlertDialog.Builder(act).setTitle("📜 اللوج").setView(sv)
            .setNeutralButton("📋 نسخ اللوج") { _, _ -> copy(act, all) }
            .setNegativeButton("إغلاق", null).show()
        sv.post { sv.fullScroll(android.view.View.FOCUS_DOWN) }
    }
}
