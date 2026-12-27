package com.example.ui.sheets

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEditorPalette
import java.util.Locale
import kotlin.math.roundToInt

enum class ColorCodeFormat(val label: String) {
    HEX_RGB("#RRGGBB"),
    HEX_ARGB("#AARRGGBB"),
    KOTLIN_0X("0xFF.."),
    CSS_RGB("rgb()"),
    CSS_RGBA("rgba()"),
    CSS_HSL("hsl()"),
}

private val presetColors = listOf(
    0xFFF44336, 0xFFE91E63, 0xFF9C27B0, 0xFF673AB7,
    0xFF3F51B5, 0xFF2196F3, 0xFF00BCD4, 0xFF009688,
    0xFF4CAF50, 0xFF8BC34A, 0xFFCDDC39, 0xFFFFEB3B,
    0xFFFFC107, 0xFFFF9800, 0xFFFF5722, 0xFF795548,
    0xFF0D1117, 0xFF1E293B, 0xFF64748B, 0xFFE2E8F0,
    0xFFFFFFFF, 0xFF000000, 0xFF7AA2F7, 0xFFBD93F9,
).map { Color(it) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerSheet(
    onInsertCode: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalEditorPalette.current
    var hue by remember { mutableFloatStateOf(36f) }
    var sat by remember { mutableFloatStateOf(0.85f) }
    var value by remember { mutableFloatStateOf(0.96f) }
    var alpha by remember { mutableFloatStateOf(1f) }
    var format by remember { mutableStateOf(ColorCodeFormat.HEX_RGB) }

    val selectedColor = remember(hue, sat, value, alpha) {
        val rgb = AndroidColor.HSVToColor((alpha * 255).roundToInt().coerceIn(0, 255), floatArrayOf(hue, sat, value))
        Color(rgb)
    }

    val formattedCode = remember(selectedColor, hue, sat, value, alpha, format) {
        val argb = selectedColor.toArgb()
        val a = (argb ushr 24) and 0xFF
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        when (format) {
            ColorCodeFormat.HEX_RGB -> String.format(Locale.US, "#%02X%02X%02X", r, g, b)
            ColorCodeFormat.HEX_ARGB -> String.format(Locale.US, "#%02X%02X%02X%02X", a, r, g, b)
            ColorCodeFormat.KOTLIN_0X -> String.format(Locale.US, "0x%02X%02X%02X%02X", a, r, g, b)
            ColorCodeFormat.CSS_RGB -> "rgb($r, $g, $b)"
            ColorCodeFormat.CSS_RGBA -> String.format(Locale.US, "rgba(%d, %d, %d, %.2f)", r, g, b, alpha)
            ColorCodeFormat.CSS_HSL -> {
                val l = value * (1f - sat / 2f)
                val sl = if (l == 0f || l == 1f) 0f else (value - l) / minOf(l, 1f - l)
                String.format(Locale.US, "hsl(%d, %d%%, %d%%)", hue.roundToInt(), (sl * 100).roundToInt(), (l * 100).roundToInt())
            }
        }
    }

    var hexInput by remember(formattedCode) { mutableStateOf(formattedCode) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Colorize, contentDescription = null, tint = palette.primary)
                Text("Color Picker", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            }

            // Live swatch preview
            val previewTextColor = if (selectedColor.luminance() > 0.5f) Color(0xFF111827) else Color.White
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(selectedColor)
                    .border(1.dp, palette.divider, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formattedCode,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = previewTextColor,
                )
            }

            // Format chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ColorCodeFormat.entries) { fmt ->
                    FilterChip(
                        selected = format == fmt,
                        onClick = { format = fmt },
                        label = { Text(fmt.label, fontFamily = JetBrainsMono, fontSize = 11.sp) },
                    )
                }
            }

            // Hue rainbow track + slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Hue: ${hue.roundToInt()}°", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Red, Color.Yellow, Color.Green,
                                    Color.Cyan, Color.Blue, Color.Magenta, Color.Red,
                                )
                            )
                        ),
                )
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Saturation: ${(sat * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Brightness: ${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)
                }
            }

            Column {
                Text("Alpha: ${(alpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Slider(value = alpha, onValueChange = { alpha = it }, valueRange = 0f..1f)
            }

            // Preset swatches
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presetColors) { preset ->
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(preset)
                            .border(1.5.dp, palette.divider, CircleShape)
                            .clickable {
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(preset.toArgb(), hsv)
                                hue = hsv[0]
                                sat = hsv[1]
                                value = hsv[2]
                                alpha = 1f
                            },
                    )
                }
            }

            // Manual hex input
            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    hexInput = raw
                    val clean = raw.trim()
                    runCatching {
                        val parsed = when {
                            clean.startsWith("0x", ignoreCase = true) && clean.length == 10 ->
                                clean.drop(2).toLong(16).toInt()
                            clean.startsWith("#") && (clean.length == 7 || clean.length == 9) ->
                                AndroidColor.parseColor(clean)
                            else -> return@runCatching
                        }
                        val hsv = FloatArray(3)
                        AndroidColor.colorToHSV(parsed, hsv)
                        hue = hsv[0]
                        sat = hsv[1]
                        value = hsv[2]
                        alpha = ((parsed ushr 24) and 0xFF) / 255f
                    }
                },
                label = { Text("Color Code (paste #HEX or 0xAARRGGBB)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                modifier = Modifier.fillMaxWidth().testTag("color_picker_input"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onCopyCode(formattedCode) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
                Button(
                    onClick = {
                        onInsertCode(formattedCode)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("insert_color_code_button"),
                ) {
                    Text("Insert Code")
                }
            }
        }
    }
}
