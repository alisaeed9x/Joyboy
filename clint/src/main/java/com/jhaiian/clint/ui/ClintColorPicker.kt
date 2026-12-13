package com.jhaiian.clint.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.theme.LocalClintColors
import java.util.Locale

// (clint) مشروع Clint الأصلي بيستخدم مكتبة colorpicker-compose المبنية بـKotlin 2.4 (مش متوافقة مع Kotlin المدمج في AGP 9).
// استبدلناها بمنتقي مدمج (شبكة ألوان + HEX) — نفس الواجهة العامة ClintColorPickerDialog، صفر مكتبات زيادة.
private val CLINT_PRESET_COLORS = listOf(
    0xFF000000, 0xFF1A1A1A, 0xFF2D2D2D, 0xFF4A4A4A, 0xFF6E6E6E, 0xFF9E9E9E,
    0xFFFFFFFF, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00ACC1,
    0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA, 0xFFD81B60, 0xFF6D4C41, 0xFF00897B
).map { Color(it) }

private fun colorHexDigits(color: Color): String =
    String.format(Locale.ROOT, "%06X", color.toArgb() and 0xFFFFFF)

@Composable
fun ClintColorPickerDialog(
    initial: Color,
    onDismiss: () -> Unit,
    onPicked: (Color) -> Unit
) {
    val colors = LocalClintColors.current
    var selected by remember(initial) { mutableStateOf(initial) }
    var exactColor by remember(initial) { mutableStateOf<Color?>(initial) }
    var hexText by remember(initial) { mutableStateOf(colorHexDigits(initial)) }
    val current = exactColor ?: selected

    fun onHexChanged(raw: String) {
        val digits = raw
            .filter { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
            .take(6)
            .uppercase(Locale.ROOT)
        hexText = digits
        if (digits.length == 6) {
            val parsed = Color(0xFF000000L or digits.toLong(16))
            exactColor = parsed
            selected = parsed
        }
    }

    fun resetToInitial() {
        exactColor = initial
        hexText = colorHexDigits(initial)
        selected = initial
    }

    ClintPickerDialogShell(
        onDismiss = onDismiss,
        onConfirm = {
            onPicked(exactColor ?: selected.copy(alpha = 1f))
            onDismiss()
        },
        expandable = true
    ) { wide ->
        val wheel: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CLINT_PRESET_COLORS.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { c ->
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                                    .background(c)
                                    .border(2.dp, if (c.toArgb() == current.toArgb()) colors.divider else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { selected = c; exactColor = c; hexText = colorHexDigits(c) }
                            )
                        }
                    }
                }
            }
        }
        val controls: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewShape = RoundedCornerShape(12.dp)
                    Row(
                        Modifier.width(72.dp).height(56.dp).clip(previewShape).border(1.dp, colors.divider, previewShape)
                    ) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(initial).clickable { resetToInitial() })
                        Box(Modifier.weight(1f).fillMaxHeight().background(current))
                    }
                    OutlinedTextField(
                        state = rememberSyncedTextFieldState(hexText) { onHexChanged(it) },
                        modifier = Modifier.weight(1f),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        label = { Text(stringResource(R.string.color_picker_hex_label)) },
                        prefix = { Text("#") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        colors = clintPickerTextFieldColors()
                    )
                }
            }
        }

        PickerTitle(stringResource(R.string.color_picker_select_color))
        if (wide) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { wheel() }
                Box(Modifier.weight(1f)) { controls() }
            }
        } else {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { wheel() }
            controls()
        }
        Spacer(Modifier.height(8.dp))
    }
}
