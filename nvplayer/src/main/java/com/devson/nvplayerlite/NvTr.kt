package com.devson.nvplayerlite

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** (Joyboy v2130) لقطة حالة الترجمة للفيديو الحالي — بتتبني في التطبيق وبتتقرا هنا بس */
class NvTrSnap(
    val running: Boolean, val paused: Boolean, val pct: Int,
    val sentences: Int, val translated: Int, val net: String, val note: String
)

/** (Joyboy v2130) وصلة الترجمة: التطبيق بيسجّل تنفيذها في NvTr.api، والمشغّل بيعرض الأزرار والترجمة بس */
interface NvTrApi {
    fun snap(src: String): NvTrSnap
    /** (v2136) الجملة بنفس شكل وأنيميشن المشغّل الأساسي (SubtitleView) — التطبيق بيبنيها والمشغّل بيعرضها بس */
    fun subView(ctx: Context): android.view.View?
    fun subShow(v: android.view.View, src: String, posMs: Long)
    /** (v2137) الجمل الخضرا على شريط التقدّم — نفس رسم المشغّل الأساسي */
    fun marksView(ctx: Context): android.view.View?
    fun marksShow(v: android.view.View, src: String, durMs: Long)
    fun stop(src: String)
    fun pause(src: String)
    fun resume(act: Activity, src: String)
    fun settings(act: Activity, src: String, title: String, hdr: Map<String, String>)
    fun sentences(act: Activity, src: String)
    fun log(act: Activity)
    fun netInfo(act: Activity)
}

object NvTr {
    @Volatile var api: NvTrApi? = null
    @Volatile var src: String = ""
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** أزرار الترجمة (بدء · إعداد · إيقاف · إيقاف مؤقت · الجمل + عدّادها · النت · اللوج) + الجملة المترجمة على الفيديو */
@Composable
fun BoxScope.NvTrLayer(
    positionMs: () -> Long, controlsVisible: Boolean, src: String, title: String,
    // (v2136) شكل وأنيميشن الجملة مشترك مع المشغّل الأساسي (إعدادات «شكل الترجمة»)؛ مكانها الرأسي بس خاص بالمشغّل
    verticalOffsetFraction: Float = 0f
) {
    val api = NvTr.api ?: return
    if (src.isEmpty()) return
    val ctx = LocalContext.current
    var snap by remember(src) { mutableStateOf<NvTrSnap?>(null) }
    var subV by remember(src) { mutableStateOf<android.view.View?>(null) }
    LaunchedEffect(src) {
        NvTr.src = src
        while (true) {
            snap = try { api.snap(src) } catch (_: Throwable) { null }
            val v = subV
            if (v != null) try { api.subShow(v, src, positionMs()) } catch (_: Throwable) {}
            kotlinx.coroutines.delay(250)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val upDp = (verticalOffsetFraction * LocalConfiguration.current.screenHeightDp).dp
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { c ->
                val vv = try { api.subView(c) } catch (_: Throwable) { null }
                (vv ?: android.view.View(c)).also { subV = it }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = (if (controlsVisible) 120.dp else 40.dp) + upDp)
        )
        val s = snap
        if (controlsVisible && s != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = 12.dp)
                    .fillMaxWidth(0.66f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                fun act(): Activity? = ctx.findActivity()
                if (!s.running) {
                    TrChip("▶ ترجم", true) { act()?.let { a -> api.settings(a, src, title, NvHttp.forUrl(src) ?: emptyMap()) } }
                } else {
                    if (s.paused) TrChip("▶ كمّل", true) { act()?.let { a -> api.resume(a, src) } }
                    else TrChip("⏸ مؤقت", false) { api.pause(src) }
                    TrChip("⏹ وقف", false) { api.stop(src) }
                }
                TrChip("⚙", false) { act()?.let { a -> api.settings(a, src, title, NvHttp.forUrl(src) ?: emptyMap()) } }
                TrChip("💬 " + s.translated + "/" + s.sentences, false) { act()?.let { a -> api.sentences(a, src) } }
                if (s.net.isNotEmpty()) TrChip("📶 " + s.net, false) { act()?.let { a -> api.netInfo(a) } }
                TrChip("📜", false) { act()?.let { a -> api.log(a) } }
                if (s.running) TrChip(s.pct.toString() + "%", false) { }
            }
        }
    }
}

/** (v2137) شرايط الجمل الخضرا تحت شريط التقدّم */
@Composable
fun NvTrMarks(durationMs: () -> Long, modifier: Modifier = Modifier) {
    val api = NvTr.api ?: return
    var view by remember { mutableStateOf<android.view.View?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            val v = view
            if (v != null && NvTr.src.isNotEmpty()) try { api.marksShow(v, NvTr.src, durationMs()) } catch (_: Throwable) {}
            kotlinx.coroutines.delay(1000)
        }
    }
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { c -> ((try { api.marksView(c) } catch (_: Throwable) { null }) ?: android.view.View(c)).also { view = it } },
        modifier = modifier
    )
}

@Composable
private fun TrChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (on) Color(0xE61E8E7E) else Color(0x99000000))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1) }
}
