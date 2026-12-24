package id.senryuu.vmremote.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF0B0F14)
val Surface = Color(0xFF121821)
val SurfaceHigh = Color(0xFF1A2230)
val Outline = Color(0xFF2A3444)
val TextMain = Color(0xFFE6EDF3)
val TextMuted = Color(0xFF8B98A9)
val Blue = Color(0xFF5B9DFF)
val Green = Color(0xFF3DDC97)
val Amber = Color(0xFFFFB454)
val Red = Color(0xFFFF5D5D)
val Purple = Color(0xFFB18CFF)

private val VmColors = darkColorScheme(
    primary = Blue,
    onPrimary = Color(0xFF06121F),
    primaryContainer = Color(0xFF17304F),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Green,
    onSecondary = Color(0xFF052016),
    secondaryContainer = Color(0xFF16362A),
    onSecondaryContainer = Color(0xFFCFF5E3),
    background = Bg,
    onBackground = TextMain,
    surface = Surface,
    onSurface = TextMain,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextMuted,
    outline = Outline,
    outlineVariant = Color(0xFF1F2937),
    error = Red,
    onError = Color(0xFF2A0707),
)

private val VmTypography = Typography().let { base ->
    base.copy(
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
    )
}

@Composable
fun VmRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VmColors,
        typography = VmTypography,
        content = content,
    )
}
