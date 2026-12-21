package com.devson.nvplayerlite

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import com.devson.nvplayerlite.model.Video
import com.devson.nvplayerlite.ui.screens.VideoScreen
import com.devson.nvplayerlite.ui.theme.NosvedPlayerTheme
import com.devson.nvplayerlite.viewmodel.SettingsViewModel
import com.devson.nvplayerlite.viewmodel.VideoViewModel

/**
 * (Joyboy v2129) مشغّل Nosved-Player-Lite (MIT — الكود الأصلي من DevSon1024) كـActivity واحدة بتفتح فيديو واحد.
 * بتقرا نفس extras المشغّل الأساسي (url / ytid / ref / ua / cookie / title / startms) ولو المصدر مش مدعوم بترجّع للأساسي.
 */
@UnstableApi
class NvLiteActivity : ComponentActivity() {

    private var vm: VideoViewModel? = null
    private var pipRequested = false
    @Volatile private var started = false

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            when (i?.action) {
                ACTION_PIP_PLAY -> { vm?.resumeVideo(); updatePipActions(true) }
                ACTION_PIP_PAUSE -> { vm?.pauseVideo(); updatePipActions(false) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NvLive.act = this
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        val f = IntentFilter().apply { addAction(ACTION_PIP_PLAY); addAction(ACTION_PIP_PAUSE) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) registerReceiver(pipReceiver, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(pipReceiver, f)

        setContent {
            val sv: SettingsViewModel = viewModel()
            val forceDark by sv.isDarkTheme.collectAsState()
            val dynamicColor by sv.dynamicColor.collectAsState()
            val palette by sv.selectedPalette.collectAsState()
            val navTransparent by sv.isNavBarTransparent.collectAsState()
            val amoled by sv.isAmoledTheme.collectAsState()
            NosvedPlayerTheme(forceDark = forceDark, dynamicColor = dynamicColor, palette = palette, isNavBarTransparent = navTransparent, isAmoledTheme = amoled) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val v: VideoViewModel = viewModel()
                    vm = v
                    val cur by v.currentVideo.collectAsState()
                    LaunchedEffect(cur) { if (cur != null) started = true else if (started) finish() }
                    LaunchedEffect(Unit) { handle(intent) }
                    if (cur != null) VideoScreen(viewModel = v) else Box(Modifier.fillMaxSize().background(Color.Black))
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun classic(i: Intent) {
        val h = NvHost.openClassic
        if (h != null) { try { h(this, Intent(i)) } catch (_: Throwable) {} }
        finish()
    }

    private fun handle(i: Intent?) {
        if (i == null) return
        val ytid = i.getStringExtra("ytid").orEmpty()
        val url0 = i.getStringExtra("url").orEmpty().ifEmpty { i.data?.toString().orEmpty() }
        val startMs = i.getLongExtra("startms", 0L)
        val auto = i.getBooleanExtra("autotr", false)
        var title = i.getStringExtra("title").orEmpty()
        if (url0.isEmpty() && ytid.isEmpty()) { finish(); return }

        // هيدرز الطلب
        val hdr = HashMap<String, String>()
        i.getStringExtra("ref")?.takeIf { it.isNotEmpty() }?.let { hdr["Referer"] = it }
        i.getStringExtra("ua")?.takeIf { it.isNotEmpty() }?.let { hdr["User-Agent"] = it }
        i.getStringExtra("cookie")?.takeIf { it.isNotEmpty() }?.let { hdr["Cookie"] = it }
        try { i.getStringArrayExtra("hdrs")?.let { a -> var k = 0; while (k + 1 < a.size) { hdr[a[k]] = a[k + 1]; k += 2 } } } catch (_: Throwable) {}

        if (ytid.isNotEmpty()) {
            val r = NvHost.resolveYoutube
            if (r == null) { classic(i); return }
            Thread {
                val got = try { r(ytid) } catch (_: Throwable) { null }
                runOnUiThread {
                    if (got == null) { classic(i) }
                    else {
                        if (got.ua.isNotEmpty()) {
                            NvHttp.set(got.url, mapOf("User-Agent" to got.ua))
                            if (!got.audio.isNullOrEmpty()) NvHttp.set(got.audio, mapOf("User-Agent" to got.ua))
                        }
                        play(got.url, title.ifEmpty { got.title }, startMs, "YouTube", got.audio?.takeIf { it.isNotEmpty() }, auto)
                    }
                }
            }.start()
            return
        }
        val aurl = i.getStringExtra("aurl")?.takeIf { it.isNotEmpty() }
        if (hdr.isNotEmpty()) { NvHttp.set(url0, hdr); if (aurl != null) NvHttp.set(aurl, hdr) }
        val isNet = url0.startsWith("http://") || url0.startsWith("https://")
        if (title.isEmpty()) title = Uri.parse(url0).lastPathSegment?.takeIf { it.isNotBlank() } ?: if (isNet) "Network Stream" else "Video"
        play(url0, title, startMs, if (isNet) "Network Stream" else "External", aurl, auto)
    }

    private fun play(url: String, title: String, startMs: Long, folder: String, audio: String? = null, auto: Boolean = false) {
        val v = Video(uri = url, title = title, folderName = folder, path = url, audioUri = audio)
        vm?.playVideo(v, emptyList(), startMs)
        if (auto) window.decorView.postDelayed({ try { NvTr.api?.start(this, url, title, NvHttp.forUrl(url) ?: emptyMap()) } catch (_: Throwable) {} }, 700L)   // (v2131) ترجمة تلقائية
    }

    fun enterPipMode(w: Int = 0, h: Int = 0) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            pipRequested = true
            val b = PictureInPictureParams.Builder()
            if (w > 0 && h > 0) b.setAspectRatio(Rational(((w.toFloat() / h).coerceIn(0.41841f, 2.39f) * 1000).toInt(), 1000))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { b.setAutoEnterEnabled(true); b.setSeamlessResizeEnabled(true) }
            b.setActions(pipActions(vm?.playingIntent?.value == true))
            if (!enterPictureInPictureMode(b.build())) pipRequested = false
        } catch (_: Exception) { pipRequested = false }
    }

    private fun updatePipActions(playing: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode) {
            try { setPictureInPictureParams(PictureInPictureParams.Builder().setActions(pipActions(playing)).build()) } catch (_: Exception) {}
        }
    }

    private fun pipActions(playing: Boolean): List<RemoteAction> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        val act = if (playing) ACTION_PIP_PAUSE else ACTION_PIP_PLAY
        val pi = PendingIntent.getBroadcast(this, if (playing) 101 else 102, Intent(act).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val t = if (playing) "Pause" else "Play"
        return listOf(RemoteAction(Icon.createWithResource(this, if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play), t, t, pi))
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipRequested = false
        vm?.setInPipMode(isInPictureInPictureMode)
        if (isInPictureInPictureMode) { vm?.resumeVideo(); updatePipActions(true) }
    }

    override fun onPause() {
        super.onPause()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && (isInPictureInPictureMode || pipRequested)) return
        vm?.pauseVideo()
    }

    override fun onResume() { super.onResume(); vm?.resumeVideo() }

    override fun onStop() {
        super.onStop()
        if (isFinishing || !(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode)) vm?.pauseVideo()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (NvLive.act === this) NvLive.act = null
        try { unregisterReceiver(pipReceiver) } catch (_: Exception) {}
    }

    // واجهة التحكم الحيّ (بتتنده من NvLive ← PlayerHub)
    fun isPlayingNow(): Boolean = vm?.playingIntent?.value == true
    fun toggleNow(): Boolean { val v = vm ?: return false; if (v.playingIntent.value) v.pauseVideo() else v.resumeVideo(); return true }
    fun pauseNow(): Boolean { val v = vm ?: return false; val was = v.playingIntent.value; v.pauseVideo(); return was }
    fun resumeNow() { vm?.resumeVideo() }
    fun speedNow(): Float = try { vm?.playerInstance?.value?.playbackParameters?.speed ?: 1f } catch (_: Throwable) { 1f }
    fun setSpeedNow(s: Float) { try { vm?.playerInstance?.value?.setPlaybackSpeed(s) } catch (_: Throwable) {} }
    fun uriNow(): String? = vm?.currentVideo?.value?.uri
    fun audioNow(): String? = vm?.currentVideo?.value?.audioUri
    fun posNow(): Long = try { vm?.playerInstance?.value?.currentPosition ?: 0L } catch (_: Throwable) { 0L }
    fun seekNow(ms: Long) { try { vm?.playerInstance?.value?.seekTo(ms) } catch (_: Throwable) {} }
    fun closeNow(): Boolean { try { vm?.stopVideo() } catch (_: Throwable) {}; finish(); return true }

    companion object {
        const val ACTION_PIP_PLAY = "com.devson.nvplayerlite.PIP_PLAY"
        const val ACTION_PIP_PAUSE = "com.devson.nvplayerlite.PIP_PAUSE"
    }
}
