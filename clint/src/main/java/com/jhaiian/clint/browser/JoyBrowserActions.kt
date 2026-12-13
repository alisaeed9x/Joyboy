package com.jhaiian.clint.browser

import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.browser.delegates.enterVideoTakeover
import com.jhaiian.clint.browser.delegates.onTabGroupsChanged
import com.jhaiian.clint.browser.webview.JoyActions
import com.jhaiian.clint.mediacapture.MediaCaptureStore
import com.jhaiian.clint.mediacapture.MediaKind
import com.jhaiian.clint.mediacapture.VideoPreviewActivity
import kotlinx.coroutines.delay
import org.json.JSONObject

// الطوارئ: الصفحة بتتغطّى فورًا، والمسح بعد ٥ ثواني لو ما اتعملش تراجع (حتى لو سبت الشاشة).
private var panicPending by mutableStateOf(false)
private var wipePending by mutableStateOf(false)
/** الزراير المدموجة: 🚨 أساسي + سهم؛ السهم بيفتح/يقفل (▶ 📺 🛡 والصياد) */
internal var joyExpanded by mutableStateOf(false)
private val panicHandler = Handler(Looper.getMainLooper())
private var panicJob: Runnable? = null

private fun startPanic(activity: MainActivity) {
    if (panicJob != null) return
    panicPending = true
    activity.tabManager.activeTab?.webView?.onPause()
    val job = Runnable {
        panicJob = null
        try {
            val ids = activity.tabManager.previews().map { it.id }
            ids.forEach { MediaCaptureStore.clearForTab(it); activity.onTabClosed(it) }
            activity.onTabGroupsChanged()
        } catch (e: Throwable) {
            Toast.makeText(activity, "التبويبات ما اتقفلتش كلها: ${e.message}", Toast.LENGTH_LONG).show()
        }
        JoyActions.host?.emergency(activity)
        panicPending = false
    }
    panicJob = job
    panicHandler.postDelayed(job, 5000L)
}

private fun undoPanic(activity: MainActivity) {
    panicJob?.let { panicHandler.removeCallbacks(it) }
    panicJob = null
    panicPending = false
    activity.tabManager.activeTab?.webView?.onResume()
}

private fun wipeHistoryAndBookmarks(activity: MainActivity) {
    val app = activity.applicationContext
    Thread {
        val ok = runCatching {
            com.jhaiian.clint.history.SearchHistoryManager.clearAllProfiles(app)
            com.jhaiian.clint.bookmarks.BookmarkManager.getAll(app).forEach { com.jhaiian.clint.bookmarks.BookmarkManager.remove(app, it.url) }
            com.jhaiian.clint.bookmarks.BookmarkManager.getAllFoldersFlat(app).filter { it.parentId == null }
                .forEach { com.jhaiian.clint.bookmarks.BookmarkManager.deleteFolderRecursive(app, it.id) }
        }.isSuccess
        activity.runOnUiThread { Toast.makeText(activity, if (ok) "السجل والمفضلات اتمسحوا" else "المسح ما اكتملش", Toast.LENGTH_SHORT).show() }
    }.start()
}

private class PageVideo(val url: String, val title: String, val headers: Map<String, String>)

// اختيار «تشغّله فين؟» — واحد بس، بيتفتح من الزرار العايم أو من قايمة ⋮ أو من زرار ملء الشاشة.
private var pendingChoice by mutableStateOf<PageVideo?>(null)

private const val PAUSE_PAGE_JS = "(function(){try{document.querySelectorAll('video').forEach(function(v){v.pause()})}catch(e){}})()"

/** ▶ — يشغّل فيديو الصفحة في مشغّل Joyboy (أو يسأل لو التلفزيون متصل). pausePage: يوقّف الفيديو اللي في الصفحة (ملء الشاشة). */
internal fun MainActivity.joyPlayPageVideo(pausePage: Boolean = false) {
    val activity = this
    val web = tabManager.activeTab?.webView
    val pause: () -> Unit = { if (pausePage) web?.evaluateJavascript(PAUSE_PAGE_JS, null) }
    findPageVideo(
        activity,
        onDirect = { v ->
            if (JoyActions.host?.tvConnected() == true) pendingChoice = v
            else { pause(); VideoPreviewActivity.startDirect(activity, v.url, v.title, v.headers["User-Agent"].orEmpty(), v.headers["Referer"].orEmpty(), v.headers["Cookie"].orEmpty(), pageUrl = v.headers["Referer"].orEmpty(), extraHeaders = v.headers) }
        },
        onCaptured = { tab, media -> pause(); VideoPreviewActivity.start(activity, tab, media, autoQuality = true) }
    )
}

/** 🚨 من قايمة ⋮ */
internal fun MainActivity.joyStartPanic() = startPanic(this)

/** 📺 من قايمة ⋮ (بيظهر بس لما التلفزيون متصل أو المرآة شغالة) */
internal fun MainActivity.joyToggleMirror() {
    tabManager.activeTab?.webView?.let { JoyActions.host?.toggleMirror(it) }
}

internal fun joyMenuAvailable(): Boolean = JoyActions.host != null
internal fun joyMirrorEntryVisible(): Boolean = JoyActions.host?.let { it.tvConnected() || it.mirrorOn() } == true
internal fun joyMirrorOn(): Boolean = JoyActions.host?.mirrorOn() == true

private const val FIND_VIDEO_JS = """(function(){
var best=null,score=-1;
function scan(d){try{d.querySelectorAll('video').forEach(function(v){var s=(v.paused?0:1e9)+v.clientWidth*v.clientHeight;if(s>score){score=s;best=v}});d.querySelectorAll('iframe').forEach(function(f){try{if(f.contentDocument)scan(f.contentDocument)}catch(e){}})}catch(e){}}
scan(document);
var u=best?(best.currentSrc||best.src||''):'';
if(best&&!u){var s=best.querySelector('source');if(s)u=s.src}
var live=false;try{live=!!best&&!isFinite(best.duration)}catch(e){}
return {found:!!best,live:live,url:u,frames:document.querySelectorAll('iframe').length};
})()"""

/** يدوّر على فيديو الصفحة: لينك مباشر، وإلا أعلى جودة اتلقطت؛ ولو مفيش يقول السبب. */
private fun findPageVideo(activity: MainActivity, onDirect: (PageVideo) -> Unit, onCaptured: (String, String) -> Unit) {
    val tab = activity.tabManager.activeTab ?: return
    val web = tab.webView
    web.evaluateJavascript(FIND_VIDEO_JS) { raw ->
        val j = try { JSONObject(raw) } catch (_: Throwable) { null }
        val url = j?.optString("url").orEmpty()
        val captured = MediaCaptureStore.observe(tab.id).value
            .filter { it.kind == MediaKind.VIDEO }
            .maxByOrNull { it.height ?: 0 }
        when {
            // اللايف: مشغّل Joyboy بيفشل فيه؛ نشغّله على عنصر الفيديو بتاع الصفحة نفسه وعليه أزرار Joyboy (ترجمة حية)
            j?.optBoolean("live") == true && activity.uiState.video.candidate != null -> activity.enterVideoTakeover(pip = false)
            url.startsWith("http://") || url.startsWith("https://") -> {
                val h = HashMap<String, String>()
                web.settings.userAgentString?.let { h["User-Agent"] = it }
                web.url?.let { h["Referer"] = it }
                CookieManager.getInstance().getCookie(url)?.let { h["Cookie"] = it }
                onDirect(PageVideo(url, web.title.orEmpty(), h))
            }
            captured != null -> onCaptured(tab.id, captured.id)
            else -> {
                val why = when {
                    j?.optBoolean("found") == true -> "الفيديو مبني من مقاطع ولسه ما اتلقطش. شغّله كام ثانية وجرّب تاني."
                    (j?.optInt("frames") ?: 0) > 0 -> "الفيديو غالبًا جوه إطار من موقع تاني ومش شايفه. شغّله كام ثانية وجرّب تاني."
                    else -> "مفيش فيديو في الصفحة دي."
                }
                Toast.makeText(activity, why, Toast.LENGTH_LONG).show()
            }
        }
    }
}

@Composable
private fun Dot(label: String, color: Color, onClick: () -> Unit) {
    FloatingActionButton(onClick = onClick, shape = CircleShape, modifier = Modifier.size(44.dp), containerColor = color) {
        Text(label)
    }
}

@Composable
internal fun BoxScope.JoyBrowserActions(activity: MainActivity, state: MainUiState, visible: Boolean) {
    var tv by remember { mutableStateOf(false) }
    var mirror by remember { mutableStateOf(false) }
    var ads by remember { mutableStateOf(true) }
    var pop by remember { mutableStateOf(true) }

    LaunchedEffect(visible) {
        while (visible) {
            JoyActions.host?.let { tv = it.tvConnected(); mirror = it.mirrorOn(); ads = it.adBlockOn(); pop = it.popupBlockOn() }
            delay(1500L)
        }
    }

    if (visible && JoyActions.host != null) {
        val bottom = with(LocalDensity.current) { maxOf(state.contentPaddingBottomPx, state.imeInsetPx).toDp() }
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = bottom + 152.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = joyExpanded, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dot("▶", Color(0xFF3D5AFE)) { activity.joyPlayPageVideo() }
                    Dot("🗑", Color(0xCC222222)) { wipePending = true }
                    Dot("🛡", if (ads) Color(0xFF3F7FBF) else Color(0xCC222222)) {
                        JoyActions.host?.let { h ->
                            ads = h.toggleAdBlock()
                            Toast.makeText(activity, if (ads) "مانع الإعلانات اشتغل — بحمّل الصفحة تاني" else "مانع الإعلانات اتقفل — بحمّل الصفحة تاني", Toast.LENGTH_SHORT).show()
                            activity.tabManager.activeTab?.webView?.reload()
                        }
                    }
                    Dot("🚫", if (pop) Color(0xFF3F7FBF) else Color(0xCC222222)) {
                        JoyActions.host?.let { h ->
                            pop = h.togglePopupBlock()
                            Toast.makeText(activity, if (pop) "مانع البوب-أب اشتغل" else "مانع البوب-أب اتقفل", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            Dot(if (joyExpanded) "▼" else "▲", Color(0xCC222222)) { joyExpanded = !joyExpanded }
            Dot("🚨", Color(0xFFD32F2F)) { startPanic(activity) }
        }
    }

    if (wipePending) {
        AlertDialog(
            onDismissRequest = { wipePending = false },
            title = { Text("تمسح السجل والمفضلات؟") },
            text = { Text("مش هينفع ترجّعهم.") },
            confirmButton = { TextButton(onClick = { wipePending = false; wipeHistoryAndBookmarks(activity) }) { Text("امسح") } },
            dismissButton = { TextButton(onClick = { wipePending = false }) { Text("إلغاء") } }
        )
    }

    pendingChoice?.let { v ->
        AlertDialog(
            onDismissRequest = { pendingChoice = null },
            title = { Text("تشغّله فين؟") },
            confirmButton = {
                TextButton(onClick = {
                    pendingChoice = null
                    if (JoyActions.host?.cast(activity, v.url, v.title, v.headers) != true) {
                        Toast.makeText(activity, "ما اتبعتش للتلفزيون — اتأكد من الاتصال.", Toast.LENGTH_LONG).show()
                    }
                }) { Text("📺 التلفزيون") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingChoice = null
                    VideoPreviewActivity.startDirect(activity, v.url, v.title, v.headers["User-Agent"].orEmpty(), v.headers["Referer"].orEmpty(), v.headers["Cookie"].orEmpty(), pageUrl = v.headers["Referer"].orEmpty(), extraHeaders = v.headers)
                }) { Text("📱 الموبايل") }
            }
        )
    }

    if (panicPending) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable { }, contentAlignment = Alignment.Center) {
            TextButton(onClick = { undoPanic(activity) }) { Text("↩ تراجع", color = Color.White) }
        }
    }
}

/** ▶ في ملء شاشة الموقع — بيتحط فوق عرض الفيديو (بعد طبقة ملء الشاشة في MainScreen). */
@Composable
internal fun BoxScope.JoyFullscreenPlay(activity: MainActivity, visible: Boolean) {
    if (!visible || JoyActions.host == null || panicPending || activity.uiState.video.active) return
    Box(
        Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 12.dp)
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0x99000000))
            .clickable { activity.joyPlayPageVideo(pausePage = true) },
        contentAlignment = Alignment.Center
    ) { Text("▶", color = Color.White) }
}
