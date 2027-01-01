package com.tttt.subtitler

import android.app.Activity

/** (v2124) المشغّل الحالي بالظبط — نفس PlayerActivity من غير أي تغيير، متسجّل كأول مشغّل */
object ClassicPlayerPlug : PlayerPlug {
    override val id = "classic"
    override val nameAr = "المشغّل الأساسي"
    override val icon = "▶"
    override val activityClass: Class<out Activity> = PlayerActivity::class.java
    override val caps: Set<String> = PlayerCaps.ALL
    override val slots: List<String> = PlayerSlots.ALL
    override val ytPageClass: Class<out Activity>? get() = PlayerYtActivity::class.java
    override val settingsTab: String? get() = "player"
    override val control: PlayerControl = ClassicPlayerControl
}

/** (v2125) وصلة التحكم الحيّ للمشغّل الأساسي: كل دالة بتنده الدالة الـstatic اللي كانت موجودة في PlayerActivity (من غير تغيير سلوك) */
object ClassicPlayerControl : PlayerControl {
    override fun hasLive(): Boolean = PlayerActivity.hasLive()
    override fun isMine(a: Any?): Boolean = a is PlayerActivity
    override fun remoteToggle(): Boolean = PlayerActivity.remoteToggle()
    override fun pauseForGuard(): Boolean = PlayerActivity.pauseForGuard()
    override fun resumeForGuard() { PlayerActivity.resumeForGuard() }
    override fun panicClose(): Boolean = PlayerActivity.panicClose()
    override fun curUri(): android.net.Uri? = PlayerActivity.curUri()
    override fun remoteState(): org.json.JSONObject? = PlayerActivity.remoteState()
    override fun remoteAct(a: String, v: Long): Boolean = PlayerActivity.remoteAct(a, v)
    override fun takeRemoteNote(): String = PlayerActivity.takeRemoteNote()
    override fun takePm(): org.json.JSONObject? = PlayerActivity.takePm()
    override fun remoteSubImport(f: java.io.File, name: String, cues: Int, show: Boolean): Boolean = PlayerActivity.remoteSubImport(f, name, cues, show)
    override fun remoteHandoff(): org.json.JSONObject? = PlayerActivity.remoteHandoff()
    override fun remoteQueueCur(): org.json.JSONObject? = PlayerActivity.remoteQueueCur()
    override fun remoteSubTr(jid: String, texts: List<String>, failed: Int, eng: String): Int = PlayerActivity.remoteSubTr(jid, texts, failed, eng)
    override fun brain(op: String, a: org.json.JSONObject): org.json.JSONObject? = PlayerActivity.brain(op, a)
    override fun brainFrame(maxDim: Int, q: Int): ByteArray? = PlayerActivity.brainFrame(maxDim, q)
    override fun finishIfLocal(a: Any?) { try { (a as? PlayerActivity)?.let { if (!it.remote) it.finish() } } catch (_: Throwable) {} }
    override fun isRemoteMode(a: Any?): Boolean = (a as? PlayerActivity)?.remote == true
    override fun sendCmd(a: Any?, cmd: String, arg: Long) { (a as? PlayerActivity)?.remote(cmd, arg) }
    override fun traceMark(what: String) {
        if (!PlayerActivity.OpenTrace.on) PlayerActivity.OpenTrace.on = Cfg.bool("open_trace", false)
        PlayerActivity.OpenTrace.mark(what)
    }
}
