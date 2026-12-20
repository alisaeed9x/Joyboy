package com.tttt.subtitler

import android.net.Uri
import org.json.JSONObject

/**
 * (v2125 — مرحلة 2) واجهة التحكم الحيّ في أي مشغّل. كل مشغّل بيطبّقها (ClassicPlayerControl للأساسي) ومتسجّلة في PlayerPlug.control.
 * الخارج (تلفزيون · Brain · ريموت الموبايل · الطوارئ · حارس الداتا · الإشعار) مابيكلّمش المشغّل مباشرة — بيكلّم PlayerHub بس.
 */
interface PlayerControl {
    fun hasLive(): Boolean
    fun isMine(a: Any?): Boolean
    fun remoteToggle(): Boolean
    fun pauseForGuard(): Boolean
    fun resumeForGuard()
    fun panicClose(): Boolean
    fun curUri(): Uri?
    fun remoteState(): JSONObject?
    fun remoteAct(a: String, v: Long): Boolean
    fun takeRemoteNote(): String
    fun takePm(): JSONObject?
    fun remoteSubImport(f: java.io.File, name: String, cues: Int, show: Boolean): Boolean
    fun remoteHandoff(): JSONObject?
    fun remoteQueueCur(): JSONObject?
    fun remoteSubTr(jid: String, texts: List<String>, failed: Int, eng: String): Int
    fun brain(op: String, a: JSONObject): JSONObject?
    fun brainFrame(maxDim: Int, q: Int): ByteArray?
    fun finishIfLocal(a: Any?)
    fun isRemoteMode(a: Any?): Boolean
    fun sendCmd(a: Any?, cmd: String, arg: Long)
    fun traceMark(what: String)
}

/**
 * (v2125) المالك الوحيد لسؤال «إيه المشغّل الشغّال دلوقتي وإزاي أكلّمه». مابيذكرش اسم أي مشغّل (بوابة dev-tests/check_player_hub.sh).
 * المشغّل الحيّ = أول مشغّل في PlayerList بيقول hasLive؛ ولو مفيش، الأساسي (أول واحد) عشان السلوك القديم يفضل زي ما هو.
 */
object PlayerHub {
    private fun all(): List<PlayerControl> = try { PlayerRegistry.all.map { it.control } } catch (_: Throwable) { emptyList() }
    private fun live(): PlayerControl? = all().firstOrNull { try { it.hasLive() } catch (_: Throwable) { false } }
    private fun cur(): PlayerControl? = live() ?: all().firstOrNull()
    private fun owner(a: Any?): PlayerControl? = if (a == null) null else all().firstOrNull { try { it.isMine(a) } catch (_: Throwable) { false } }

    fun hasLive(): Boolean = live() != null
    fun isPlayer(a: Any?): Boolean = owner(a) != null
    fun remoteToggle(): Boolean = cur()?.remoteToggle() ?: false
    fun pauseForGuard(): Boolean = cur()?.pauseForGuard() ?: false
    fun resumeForGuard() { cur()?.resumeForGuard() }
    fun panicClose(): Boolean { var r = false; for (c in all()) { try { if (c.panicClose()) r = true } catch (_: Throwable) {} }; return r }
    fun curUri(): Uri? = cur()?.curUri()
    fun remoteState(): JSONObject? = cur()?.remoteState()
    fun remoteAct(a: String, v: Long): Boolean = cur()?.remoteAct(a, v) ?: false
    fun takeRemoteNote(): String = cur()?.takeRemoteNote() ?: ""
    fun takePm(): JSONObject? = cur()?.takePm()
    fun remoteSubImport(f: java.io.File, name: String, cues: Int, show: Boolean = false): Boolean = cur()?.remoteSubImport(f, name, cues, show) ?: false
    fun remoteHandoff(): JSONObject? = cur()?.remoteHandoff()
    fun remoteQueueCur(): JSONObject? = cur()?.remoteQueueCur()
    fun remoteSubTr(jid: String, texts: List<String>, failed: Int, eng: String): Int = cur()?.remoteSubTr(jid, texts, failed, eng) ?: 1
    fun brain(op: String, a: JSONObject): JSONObject? = cur()?.brain(op, a)
    fun brainFrame(maxDim: Int, q: Int): ByteArray? = cur()?.brainFrame(maxDim, q)
    fun finishIfLocal(a: Any?) { owner(a)?.finishIfLocal(a) }
    fun isRemoteMode(a: Any?): Boolean = owner(a)?.isRemoteMode(a) ?: false
    fun sendCmd(a: Any?, cmd: String, arg: Long) { owner(a)?.sendCmd(a, cmd, arg) }
    fun traceMark(what: String) { cur()?.traceMark(what) }
}
