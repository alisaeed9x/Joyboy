package com.jhaiian.clint.mediacapture

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.ui.theme.LocalClintColors

internal class MediaAction(val label: String, val icon: ImageVector, val run: () -> Unit)

/** (v1989 — بطلب علي) صفحة اختيارات الفيديو: تشغيل · الترجمة · التنزيل — كل صف زراير جنب بعض */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MediaActionSheet(
    title: String,
    play: List<MediaAction>,
    translate: List<MediaAction>,
    download: List<MediaAction>,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.popupBackground) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 16.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            listOf("التشغيل" to play, "الترجمة" to translate, "التنزيل" to download).forEach { (name, actions) ->
                if (actions.isNotEmpty()) {
                    Text(name, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        actions.forEach { a ->
                            Column(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.cardBackground)
                                    .clickable { onDismiss(); a.run() }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(a.icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(24.dp))
                                Text(a.label, color = colors.onSurface, fontSize = 11.sp, lineHeight = 15.sp,
                                    textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
