package com.tttt.subtitler

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.devson.nvplayerlite.NvHost
import com.devson.nvplayerlite.NvLive
import com.devson.nvplayerlite.NvLiteActivity

/**
 * (v2129) مشغّل Nosved-Player-Lite (MIT) — الافتراضي. الكود الأصلي في موديول :nvplayer.
 * أي مصدر مش مدعوم (ترجمة تلقائية · صوت منفصل · يوتيوب مالوش لينك مباشر) بيتحوّل للمشغّل الأساسي بنفس الـextras.
 */
object NvLitePlug : PlayerPlug {
    override val id = "nvlite"
    override val nameAr = "مشغّل Lite (Nosved)"
    override val icon = "🎬"
    override val activityClass: Class<out Activity> = NvLiteActivity::class.java
    override val caps: Set<String> = setOf(PlayerCaps.URL, PlayerCaps.LOCAL, PlayerCaps.HLS, PlayerCaps.LIVE, PlayerCaps.YOUTUBE, PlayerCaps.PIP, PlayerCaps.TR_AUDIO)
    override val slots: List<String> = listOf(PlayerSlots.TOP, PlayerSlots.OVERLAY)   // (v2130) أزرار الترجمة فوق + الجملة على الفيديو
    override val gridLayout: Boolean = true   // (v2141) أماكن الأزرار على شبكة بيحطها المستخدم
    override val control: PlayerControl = NvLiteControl
    override val settingsNote: String get() = "إعدادات Lite الخاصة (الثيم · شريط التقدّم · الأزرار · التشغيل) من ⚙ جوه المشغّل نفسه. شكل الترجمة نفسه من «شكل الترجمة» المشترك."
}

object NvLiteControl : PlayerControl {
    private fun a(): NvLiteActivity? = NvLive.act
    override fun hasLive(): Boolean = a() != null
    override fun isMine(a: Any?): Boolean = a is NvLiteActivity
    override fun remoteToggle(): Boolean = a()?.toggleNow() ?: false
    override fun pauseForGuard(): Boolean = a()?.pauseNow() ?: false
    override fun resumeForGuard() { a()?.resumeNow() }
    override fun panicClose(): Boolean = a()?.closeNow() ?: false
    override fun curUri(): Uri? = a()?.uriNow()?.let { try { Uri.parse(it) } catch (_: Throwable) { null } }
    override fun remoteState(): org.json.JSONObject? = null
    override fun remoteAct(a: String, v: Long): Boolean = false
    override fun takeRemoteNote(): String = ""
    override fun takePm(): org.json.JSONObject? = null
    override fun remoteSubImport(f: java.io.File, name: String, cues: Int, show: Boolean): Boolean = false
    override fun remoteHandoff(): org.json.JSONObject? = null
    override fun remoteQueueCur(): org.json.JSONObject? = null
    override fun remoteSubTr(jid: String, texts: List<String>, failed: Int, eng: String): Int = 1
    override fun brain(op: String, a: org.json.JSONObject): org.json.JSONObject? = null
    override fun brainFrame(maxDim: Int, q: Int): ByteArray? = null
    override fun finishIfLocal(a: Any?) { try { (a as? NvLiteActivity)?.finish() } catch (_: Throwable) {} }
    override fun isRemoteMode(a: Any?): Boolean = false
    override fun sendCmd(a: Any?, cmd: String, arg: Long) {}
    override fun traceMark(what: String) {}
}

/** يتنده من JoyApp.onCreate: جسر المشغّل الجديد ← يوتيوب (MtYt) + الرجوع للأساسي */
object NvLiteBridge {
    fun install() {
        com.devson.nvplayerlite.NvTr.api = NvTrImpl   // (v2130) ترجمة Lite
        com.devson.nvplayerlite.NvAppTheme.provider = {   // (v2135) مشغّل Lite بيتبع ثيم التطبيق
            try { val t = Themes.current(); intArrayOf(if (t.isLight) 0 else 1, t.primary, t.bg, t.surface, t.card, t.text, t.muted) } catch (_: Throwable) { null }
        }
        NvHost.resolveYoutube = { id ->
            MtYt.video(id, Cfg.int("yt_maxh", 0))?.let { NvHost.Resolved(it.url, it.audio, it.ua, it.title) }
        }
        NvHost.openClassic = { act, i ->
            val ni = Intent(act, ClassicPlayerPlug.activityClass)
            ni.putExtras(i); ni.data = i.data
            ni.pipTask(act)
            act.startActivity(ni)
        }
    }
}
