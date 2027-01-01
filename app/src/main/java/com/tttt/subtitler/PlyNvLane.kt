package com.tttt.subtitler

import android.app.Activity
import android.app.Dialog
import android.view.View

/**
 * (v2137) وصلة مشغّل Lite بشيت إعدادات الترجمة المشترك (TrLaneUi): حالة التشغيل من محرك الخلفية (BgJobs)،
 * والباقي (الإعدادات والمحركات والشكل) نفس المشغّل الأساسي بالظبط. المسار البصري (قراءة الشاشة) لسه مش متاح في Lite.
 */
class NvLaneHost(override val act: Activity, private val src: String, private val title: String, private val hdr: Map<String, String>) : TrLaneHost {
    override val th: Theme = Themes.current()
    override val ui: Ui = Ui(act, th)
    override var laneOpen: String = ""
    override var laneAskFor: String = ""
    override var laneDlg: Dialog? = null
    override var readyDlg: Dialog? = null
    override var trAnchor: View? = null

    private fun job(): BgJob? = try { BgJobs.find(NvTrImpl.vidOf(act.applicationContext, src)) } catch (_: Throwable) { null }
    private fun audio(lane: String) = lane == TrPure.AUDIO

    override val engineStarted: Boolean get() = job()?.active == true
    override val trPct: Int get() = job()?.pct ?: 0
    override fun say(m: String) { Notice.show(act, m, 2300L) }
    override fun readyDlgGuard(): Boolean = readyDlg?.isShowing != true
    override fun laneEngine(lane: String): EnginePlug? = TrLanes.engine(lane, DeviceUi.isTv(act))
    override fun laneEngines(lane: String): List<EnginePlug> = TrLanes.engines(lane, DeviceUi.isTv(act))
    override fun laneRunning(lane: String): Boolean = audio(lane) && job()?.let { it.active && !it.paused } == true
    override fun lanePaused(lane: String): Boolean = audio(lane) && job()?.let { it.active && it.paused } == true
    override fun laneChangedLive(lane: String): Boolean = false
    override fun lanePause(lane: String) { if (audio(lane)) NvTrImpl.pause(src) }
    override fun laneStart(lane: String) {
        if (!audio(lane)) { say("قراءة الشاشة (المسار البصري) مش متاحة في Lite لسه"); return }
        if (lanePaused(lane)) NvTrImpl.resume(act, src) else NvTrImpl.start(act, src, title, hdr)
    }
    override fun laneStop(lane: String) { if (audio(lane)) NvTrImpl.stop(src) }
    override fun laneToggle(lane: String, on: Boolean) {
        TrState.setLane(lane, on)
        if (TrState.laneOn(lane) != on) { say("لازم مسار واحد شغّال"); return }
        if (!on && (laneRunning(lane) || lanePaused(lane))) laneStop(lane)
    }
    override fun laneStartFlow(lanes: List<String>, closeMain: () -> Unit) {
        closeMain()
        for (ln in lanes) laneStart(ln)
    }
    override fun laneRefreshTitle() {}
    override fun loadEng(k: String) {}
    override fun engSync() {}
    override fun updateTr() {}
    override fun trLiveApply(kind: String, prevMode: Int, prevDia: String) {}
    override fun curEngDia(): String = ""
    override fun syncSessionToEngine() {}
    override fun setSpeedSt(st: Int) { TrState.setSpeedLive(st); try { TrProfile.save() } catch (_: Throwable) {} }
    override fun speedNow(): Pipe.Speed = try { Pipe.speedOf(EngineRegistry.cfg().bool("fastmode", false), EngineRegistry.cfg().bool("tr_bal", false)) } catch (_: Throwable) { Pipe.Speed.BALANCED }
    override fun visualScopeChanged() {}
    override fun touchSubs() {}
    override fun visualCountLabel(): String = ""
    override fun appliedCount(): Int = 0
    override fun clearMarks() {}
    override fun ring(v: View) {}
}
