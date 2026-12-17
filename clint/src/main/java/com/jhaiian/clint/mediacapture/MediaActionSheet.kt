package com.jhaiian.clint.mediacapture

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.ui.theme.LocalClintColors

internal class MediaAction(val label: String, val icon: ImageVector, val run: () -> Unit)

internal class MediaAction(val label: String, val icon: ImageVector, val run: () -> Unit)

/** (v2063) قايمة «اختيارات تانية» لجودة واحدة: كل قسم تحته الأوامر المدعومة فعلًا بس. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MediaActionSheet(
    title: String,
    sections: List<Pair<String, List<MediaAction>>>,
    onDismiss: () -> Unit
) {
    val colors = LocalClintColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.popupBackground) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 16.dp)
        ) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            sections.filter { it.second.isNotEmpty() }.forEach { (name, actions) ->
                Text(name, color = colors.primary, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.cardBackground)) {
                    actions.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onDismiss(); a.run() }.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(a.icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
                            Text(a.label, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        }
    }
}
