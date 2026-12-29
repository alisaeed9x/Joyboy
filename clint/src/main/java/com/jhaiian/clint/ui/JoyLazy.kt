package com.jhaiian.clint.ui

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** سمة «نيو» شغالة؟ التطبيق بيظبطها */
@Volatile var joyNeo = false

private val BOUNCE = CubicBezierEasing(0.35f, 0f, 0.15f, 1.12f)

/** (v2313 — طلب علي) دخول من تحت بتلاشي، مرة واحدة لكل عنصر */
fun Modifier.joyEnter(delay: Int = 0): Modifier = if (!joyNeo) this else composed {
    var done by rememberSaveable { mutableStateOf(false) }
    val anim = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!done) {
            anim.animateTo(1f, tween(380, delay, BOUNCE))
            done = true
        }
    }
    graphicsLayer {
        alpha = anim.value.coerceIn(0f, 1f)
        translationY = (1f - anim.value) * 36.dp.toPx()
    }
}

private class JoyListScope(private val base: LazyListScope) : LazyListScope by base {
    private var next = 0

    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        val delay = minOf(next++, 8) * 45
        base.item(key, contentType) {
            val scope = this
            Column(Modifier.joyEnter(delay)) { scope.content() }
        }
    }

    override fun items(count: Int, key: ((index: Int) -> Any)?, contentType: (index: Int) -> Any?, itemContent: @Composable LazyItemScope.(index: Int) -> Unit) {
        val start = next
        next += count
        base.items(count, key, contentType) { index ->
            val scope = this
            Column(Modifier.joyEnter(minOf(start + index, 8) * 45)) { scope.itemContent(index) }
        }
    }
}

@Composable
fun LazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical = if (!reverseLayout) Arrangement.Top else Arrangement.Bottom,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit
) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        reverseLayout = reverseLayout,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        flingBehavior = flingBehavior,
        userScrollEnabled = userScrollEnabled
    ) {
        JoyListScope(this).content()
    }
}

// (v2317 — طلب علي) سبع حركات لصفحة التحميل، بتتبدّل مع كل فتحة
private val SMOOTH = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val SPRINGY = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
private val PAGE_DUR = intArrayOf(500, 550, 500, 650, 480, 600, 600)
private val PAGE_GAP = intArrayOf(90, 130, 80, 60, 80, 100, 90)
private var joyTurn = 0

class JoyPage(val style: Int) {
    var openedAt = 0L
}

@Composable
fun rememberJoyPage(): JoyPage {
    val style = rememberSaveable { joyTurn++ % 7 }
    return remember { JoyPage(style) }
}

fun Modifier.joyPage(page: JoyPage, order: Int, onlyAtOpen: Boolean = false): Modifier = if (!joyNeo) this else composed {
    val st = page.style
    val atOpen = remember {
        val now = SystemClock.uptimeMillis()
        if (page.openedAt == 0L) page.openedAt = now
        now - page.openedAt < 600L
    }
    var done by rememberSaveable { mutableStateOf(onlyAtOpen && !atOpen) }
    val anim = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!done) {
            val wait = if (atOpen) minOf(order, 8) * PAGE_GAP[st] else 0
            anim.animateTo(1f, tween(PAGE_DUR[st], wait, if (st == 1 || st == 4) SPRINGY else SMOOTH))
            done = true
        }
    }
    val odd = order % 2 == 1
    val layer = graphicsLayer {
        val t = anim.value
        val r = 1f - t
        alpha = if (st == 5) 1f else t.coerceIn(0f, 1f)
        when (st) {
            0 -> translationY = r * 50.dp.toPx()
            1 -> {
                transformOrigin = TransformOrigin(0.5f, 0f)
                cameraDistance = 12f * density
                rotationX = -90f * r
            }
            2 -> translationX = (if (odd) -1.1f else 1.1f) * size.width * r
            3 -> {
                translationY = -minOf(order, 6) * 96.dp.toPx() * r
                rotationZ = (if (odd) 5f else -5f) * r
                scaleX = 1f - 0.08f * r
                scaleY = 1f - 0.08f * r
                alpha = (0.4f + 0.6f * t).coerceIn(0f, 1f)
            }
            4 -> {
                scaleX = 1f - 0.4f * r
                scaleY = 1f - 0.4f * r
            }
            6 -> {
                scaleX = 1f + 0.15f * r
                scaleY = 1f + 0.15f * r
                val blur = 10.dp.toPx() * r
                renderEffect = if (Build.VERSION.SDK_INT >= 31 && blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
            }
        }
    }
    if (st == 5) {
        layer.drawWithContent {
            val t = anim.value.coerceIn(0f, 1f)
            if (t >= 1f) drawContent() else clipRect(left = size.width * (1f - t)) { this@drawWithContent.drawContent() }
        }
    } else layer
}

// (v2318) الممسوح بيطير على الجنب، واللي لسه خالص بينط
private var joyLeaving by mutableStateOf(emptySet<Int>())

fun joyLeaveThen(ids: Set<Int>, action: () -> Unit) {
    if (!joyNeo) { action(); return }
    joyLeaving = ids
    val main = Handler(Looper.getMainLooper())
    main.postDelayed({
        action()
        main.postDelayed({ joyLeaving = emptySet() }, 1500L)
    }, 280L)
}

fun Modifier.joyLeave(id: Int): Modifier = if (!joyNeo) this else composed {
    val x by animateFloatAsState(if (id in joyLeaving) 1f else 0f, tween(280, 0, SMOOTH), label = "leave")
    graphicsLayer {
        translationX = -1.1f * size.width * x
        alpha = (1f - x).coerceIn(0f, 1f)
    }
}

fun Modifier.joyDone(completedAt: Long, color: Color): Modifier = if (!joyNeo) this else composed {
    val fresh = remember { completedAt > 0L && System.currentTimeMillis() - completedAt < 60_000L }
    if (!fresh) return@composed Modifier
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(900, 500, SMOOTH)) }
    graphicsLayer {
        val s = 1f + 0.06f * kotlin.math.sin(Math.PI * a.value).toFloat()
        scaleX = s
        scaleY = s
    }.drawWithContent {
        drawContent()
        val v = a.value.coerceIn(0f, 1f)
        if (v < 1f) drawRoundRect(color.copy(alpha = 1f - v), cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(3.dp.toPx()))
    }
}
