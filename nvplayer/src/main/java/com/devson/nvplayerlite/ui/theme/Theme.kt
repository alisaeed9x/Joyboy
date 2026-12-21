package com.devson.nvplayerlite.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val NosvedShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small      = RoundedCornerShape(4.dp),
    medium     = RoundedCornerShape(6.dp),
    large      = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

@Composable
fun NosvedPlayerTheme(
    forceDark: Boolean? = null,
    dynamicColor: Boolean = false,
    palette: AppThemePalette = AppThemePalette.CINEMATIC,
    isNavBarTransparent: Boolean = true,
    isAmoledTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val app = com.devson.nvplayerlite.NvAppTheme.get()   // (v2135) ثيم التطبيق
    val darkTheme  = if (app != null) app[0] == 1 else (forceDark ?: systemDark)

    val baseColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> palette.darkScheme()
        else      -> palette.lightScheme()
    }

    val themedScheme = if (app != null) {
        val pri = Color(app[1]); val txt = Color(app[5]); val mut = Color(app[6])
        baseColorScheme.copy(
            primary = pri, onPrimary = if (pri.luminance() > 0.5f) Color(0xFF0F0F0F) else Color.White,
            background = Color(app[2]), surface = Color(app[3]), surfaceVariant = Color(app[4]),
            surfaceContainerLowest = Color(app[2]), surfaceContainerLow = Color(app[3]), surfaceContainer = Color(app[3]),
            surfaceContainerHigh = Color(app[4]), surfaceContainerHighest = Color(app[4]),
            onBackground = txt, onSurface = txt, onSurfaceVariant = mut
        )
    } else baseColorScheme

    val colorScheme = if (darkTheme && isAmoledTheme && app == null) {
        themedScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceVariant = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color.Black,
            surfaceContainer = Color(0xFF0A0A0A),
            surfaceContainerHigh = Color(0xFF111111),
            surfaceContainerHighest = Color(0xFF181818)
        )
    } else {
        themedScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as android.app.Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = if (isNavBarTransparent)
                Color.Transparent.toArgb()
            else
                colorScheme.background.toArgb()
            insetsController.isAppearanceLightStatusBars     = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography  = Typography,
        shapes      = NosvedShapes,
        content     = content
    )
}

@Composable
fun DialogNavigationBarThemeFix() {
    val view      = LocalView.current
    val darkTheme = isSystemInDarkTheme()
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}