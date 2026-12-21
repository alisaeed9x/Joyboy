package com.devson.nvplayerlite

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
    /** (v2139) بدء مباشر من غير شيت (الترجمة التلقائية) */
    fun start(act: Activity, src: String, title: String, hdr: Map<String, String>)
    /** (v2141) الكبسولة (kind = count | net) — نفس بتوع المشغّل الأساسي. كل كبسولة زرار مستقل بيتحط في مكانه من الشبكة */
    fun capView(ctx: Context, kind: String): android.view.View?
    fun capShow(v: android.view.View, kind: String, act: Activity, src: String, title: String, hdr: Map<String, String>)
    /** (v2141) شبكة الأزرار اللي المستخدم اختارها (التطبيق هو المالك) */
    fun layout(): NvLayout
    fun stop(src: String)
    fun pause(src: String)
    fun resume(act: Activity, src: String)
    fun settings(act: Activity, src: String, title: String, hdr: Map<String, String>)
    fun sentences(act: Activity, src: String)
    fun log(act: Activity)
    /** (v2144) أي زرار تاني من الكتالوج: التطبيق بيدّي الإيموجي وبينفّذ */
    fun icon(id: String): String
    fun action(id: String, act: Activity, src: String, title: String, hdr: Map<String, String>)
}

/** (v2141) زرار متحط في خانة: col/row من الشمال لفوق، span = عدد الخانات عرضًا */
class NvPlaced(val id: String, val col: Int, val row: Int, val span: Int)
class NvLayout(val cols: Int, val rows: Int, val items: List<NvPlaced>)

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
    verticalOffsetFraction: Float = 0f,
    // (v2145) أزرار المشغّل نفسه: true = المشغّل نفّذها
    onNative: (String) -> Boolean = { false }
) {
    val api = NvTr.api ?: return
    if (src.isEmpty()) return
    val ctx = LocalContext.current
    var snap by remember(src) { mutableStateOf<NvTrSnap?>(null) }
    var subV by remember(src) { mutableStateOf<android.view.View?>(null) }
    var lay by remember(src) { mutableStateOf<NvLayout?>(null) }
    LaunchedEffect(src) {
        NvTr.src = src
        while (true) {
            snap = try { api.snap(src) } catch (_: Throwable) { null }
            lay = try { api.layout() } catch (_: Throwable) { null }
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
        val lo = lay
        if (controlsVisible && s != null && lo != null) {
            fun act(): Activity? = ctx.findActivity()
            val hdr = NvHttp.forUrl(src) ?: emptyMap()
            // (v2141) كل زرار في خانته من الشبكة (LTR ثابت) — الخانات الفاضية مابتاخدش لمس
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                BoxWithConstraints(Modifier.matchParentSize()) {
                    val cw = maxWidth / lo.cols
                    val rh = maxHeight / lo.rows
                    for (p in lo.items) {
                        Box(
                            modifier = Modifier.absoluteOffset(x = cw * p.col, y = rh * p.row).width(cw * p.span).height(rh),
                            contentAlignment = Alignment.Center
                        ) {
                            when (p.id) {
                                "translate" -> TrChip(if (s.running && !s.paused) "⏸ ترجمة" else if (s.paused) "▶ كمّل" else "🌐 ترجم", s.running) {
                                    act()?.let { a ->
                                        if (!s.running && !s.paused) api.start(a, src, title, hdr)
                                        else if (s.paused) api.resume(a, src)
                                        else api.pause(src)
                                    }
                                }
                                "tr_settings" -> TrChip("🎛", false) { act()?.let { a -> api.settings(a, src, title, hdr) } }
                                "tr_stop" -> TrChip("⏹", false) { api.stop(src) }
                                "sentences" -> TrChip("💬", false) { act()?.let { a -> api.sentences(a, src) } }
                                "log" -> TrChip("📜", false) { act()?.let { a -> api.log(a) } }
                                "cap_count", "cap_net" -> {
                                    val kind = if (p.id == "cap_net") "net" else "count"
                                    androidx.compose.ui.viewinterop.AndroidView(
                                        factory = { c -> (try { api.capView(c, kind) } catch (_: Throwable) { null }) ?: android.view.View(c) },
                                        update = { v -> snap; act()?.let { a -> try { api.capShow(v, kind, a, src, title, hdr) } catch (_: Throwable) {} } }
                                    )
                                }
                                else -> TrChip(api.icon(p.id), false) { if (!onNative(p.id)) act()?.let { a -> api.action(p.id, a, src, title, hdr) } }
                            }
                        }
                    }
                }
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
