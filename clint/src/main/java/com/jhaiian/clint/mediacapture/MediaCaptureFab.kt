package com.jhaiian.clint.mediacapture

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.MainUiState
import com.jhaiian.clint.browser.delegates.mountMediaCaptureDialog
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * (v1897) دايرة الاصطياد العايمة: نقطة الدخول اللي كانت في الأداة القديمة.
 * بتفضل ظاهرة وقت التصفح، وبتفتح نفس لوحة الالتقاط، وعليها عدّاد اللي اتلقى في الصفحة دي.
 */
@Composable
internal fun MediaCaptureFab(
    activity: MainActivity,
    state: MainUiState,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalClintColors.current
    val density = LocalDensity.current
    val empty = remember { MutableStateFlow<List<DetectedMedia>>(emptyList()) }
    val tabId = state.activeTabId
    val flow = remember(tabId) { tabId?.let { MediaCaptureStore.observe(it) } ?: empty }
    val items by flow.collectAsState()
    val count = items.size
    val findBottom = if (state.find.open && !state.find.barAtTop) state.find.barHeightPx else 0
    val bottomPx = maxOf(state.contentPaddingBottomPx, state.imeInsetPx) + findBottom
    AnimatedVisibility(
        visible = visible && state.isMediaCaptureEnabled,
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f),
        // (v1909 — سكرين شوت علي) الزرار كان مربّع بكورنر 16dp (شكل FloatingActionButton الافتراضي) وبيلمس
        // زرار التحميل الكبير اللي تحته. بقى دايرة زي باقي أزرار Joyboy، واترفع فوق بفاصل واضح (48dp + 96dp).
        modifier = modifier.padding(end = 16.dp, bottom = with(density) { bottomPx.toDp() } + 96.dp)
    ) {
        BadgedBox(
            badge = {
                if (count > 0) Badge { Text(count.toString()) }
            }
        ) {
            FloatingActionButton(
                onClick = { activity.mountMediaCaptureDialog() },
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
                containerColor = colors.buttonBackground,
                contentColor = colors.buttonIconTint
            ) {
                Icon(
                    Icons.Filled.VideoLibrary,
                    contentDescription = stringResource(R.string.media_capture_fab)
                )
            }
        }
    }
}
