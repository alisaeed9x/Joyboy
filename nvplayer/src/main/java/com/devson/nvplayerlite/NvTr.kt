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
    fun cueAt(src: String, posMs: Long): String?
    fun start(act: Activity, src: String, title: String, hdr: Map<String, String>)
    fun stop(src: String)
    fun pause(src: String)
    fun resume(act: Activity, src: String)
    fun settings(act: Activity)
    fun sentences(act: Activity, src: String)
    fun log(act: Activity)
    fun netInfo(act: Activity)
}

object NvTr {
    @Volatile var api: NvTrApi? = null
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
    // (v2135) نفس إعدادات شكل الترجمة بتاعة المشغّل (حجم · لون · خلفية · خط · عريض · مكان) بتتطبّق على جملة المحرك
    textSizeScale: Float = 1f, bgStyle: Int = 1,
    font: com.devson.nvplayerlite.repository.SubtitleFont = com.devson.nvplayerlite.repository.SubtitleFont.DEFAULT,
    bold: Boolean = false, textColor: Color = Color.White, verticalOffsetFraction: Float = 0f
) {
    val api = NvTr.api ?: return
    if (src.isEmpty()) return
    val ctx = LocalContext.current
    var snap by remember(src) { mutableStateOf<NvTrSnap?>(null) }
    var cue by remember(src) { mutableStateOf<String?>(null) }
    LaunchedEffect(src) {
        while (true) {
            snap = try { api.snap(src) } catch (_: Throwable) { null }
            cue = try { api.cueAt(src, positionMs()) } catch (_: Throwable) { null }
            kotlinx.coroutines.delay(400)
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val c = cue
        if (!c.isNullOrBlank()) {
            val bg = when (bgStyle) { 1 -> Color(0x80000000); 2 -> Color.Black; else -> Color.Transparent }
            val fam = when (font) {
                com.devson.nvplayerlite.repository.SubtitleFont.MONOSPACE -> androidx.compose.ui.text.font.FontFamily.Monospace
                com.devson.nvplayerlite.repository.SubtitleFont.SANS_SERIF -> androidx.compose.ui.text.font.FontFamily.SansSerif
                com.devson.nvplayerlite.repository.SubtitleFont.SERIF -> androidx.compose.ui.text.font.FontFamily.Serif
                else -> androidx.compose.ui.text.font.FontFamily.Default
            }
            val upDp = (verticalOffsetFraction * androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp).dp
            Text(
                text = c, color = if (textColor == Color.Unspecified) Color.White else textColor,
                fontSize = (16 * textSizeScale).sp, fontFamily = fam,
                fontWeight = if (bold) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 24.dp, end = 24.dp, bottom = (if (controlsVisible) 120.dp else 40.dp) + upDp)
                    .background(bg, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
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
                    TrChip("▶ ترجم", true) { act()?.let { a -> api.start(a, src, title, NvHttp.forUrl(src) ?: emptyMap()) } }
                } else {
                    if (s.paused) TrChip("▶ كمّل", true) { act()?.let { a -> api.resume(a, src) } }
                    else TrChip("⏸ مؤقت", false) { api.pause(src) }
                    TrChip("⏹ وقف", false) { api.stop(src) }
                }
                TrChip("⚙", false) { act()?.let { a -> api.settings(a) } }
                TrChip("💬 " + s.translated + "/" + s.sentences, false) { act()?.let { a -> api.sentences(a, src) } }
                if (s.net.isNotEmpty()) TrChip("📶 " + s.net, false) { act()?.let { a -> api.netInfo(a) } }
                TrChip("📜", false) { act()?.let { a -> api.log(a) } }
                if (s.running) TrChip(s.pct.toString() + "%", false) { }
            }
        }
    }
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
