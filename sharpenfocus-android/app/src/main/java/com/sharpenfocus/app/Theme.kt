package com.sharpenfocus.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// SharpenFocus brand tokens, the same as the Chrome extension.
object C {
    val bg = Color(0xFF050B05)
    val panel = Color(0xFF0B160B)
    val panel2 = Color(0xFF0F1D0F)
    val line = Color(0xFF22341C)
    val peach = Color(0xFFF6C58C)
    val neon = Color(0xFFA6F03C)
    val neonDim = Color(0xFF6F8F3A)
    val text = Color(0xFFD8C89C)
    val muted = Color(0xFF8A8061)
    val danger = Color(0xFFFF7A5C)
    val ink = Color(0xFF061005)
}

private val scheme = darkColorScheme(
    primary = C.neon, onPrimary = C.ink, secondary = C.peach, onSecondary = C.ink,
    background = C.bg, onBackground = C.text, surface = C.panel, onSurface = C.text,
    surfaceVariant = C.panel2, onSurfaceVariant = C.muted, outline = C.line, error = C.danger,
)

@Composable
fun SFTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, content = content)

val Mono = FontFamily.Monospace

@Composable
fun Eyebrow(text: String, color: Color = C.neon) =
    Text(text.uppercase(), color = color, fontFamily = Mono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 3.sp)

@Composable
fun Heading(text: String, size: Int = 22) =
    Text(text, color = C.peach, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, lineHeight = (size * 1.2).sp)

@Composable
fun Body(text: String, color: Color = C.text, size: Int = 14) = Text(text, color = color, fontSize = size.sp, lineHeight = (size * 1.45).sp)

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(
        modifier.fillMaxWidth().background(C.panel, RoundedCornerShape(8.dp)).border(1.dp, C.line, RoundedCornerShape(8.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content
    )

@Composable
fun NeonButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) =
    Button(
        onClick, modifier, enabled = enabled, shape = RoundedCornerShape(4.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (danger) C.danger else C.neon, contentColor = C.ink, disabledContainerColor = C.line, disabledContentColor = C.muted)
    ) { Text(text.uppercase(), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp) }

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    OutlinedButton(
        onClick, modifier, enabled = enabled, shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, if (enabled) C.neon else C.line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = C.neon, disabledContentColor = C.muted)
    ) { Text(text.uppercase(), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp) }

@Composable
fun sfFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = C.peach, unfocusedTextColor = C.peach, focusedBorderColor = C.neonDim, unfocusedBorderColor = C.line,
    cursorColor = C.neon, focusedContainerColor = Color(0xFF040904), unfocusedContainerColor = Color(0xFF040904),
    focusedLabelColor = C.neon, unfocusedLabelColor = C.muted, focusedPlaceholderColor = Color(0xFF4D5A3C), unfocusedPlaceholderColor = Color(0xFF4D5A3C),
)

@Composable
fun sfSwitchColors() = SwitchDefaults.colors(checkedThumbColor = C.ink, checkedTrackColor = C.neon, uncheckedThumbColor = C.muted, uncheckedTrackColor = C.panel2, uncheckedBorderColor = C.line)

val monoLabel = TextStyle(fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.sp, color = C.muted)

fun fmtDuration(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    val h = t / 3600; val m = (t / 60) % 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
