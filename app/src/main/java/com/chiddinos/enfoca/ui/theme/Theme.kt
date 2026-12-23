package com.chiddinos.enfoca.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.chiddinos.enfoca.data.datastore.ThemeMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object EnfocaColors {
    val Blue = Color(0xFF2563EB)
    val BlueDeep = Color(0xFF1D4ED8)
    val BlueSoft = Color(0xFFDCE8FF)
    val Background = Color(0xFFF6F8FD)
    val PauseTop = Color(0xFF0B1B4D)
    val PauseBottom = Color(0xFF1E3A8A)
    val Success = Color(0xFF16A34A)
    val Warning = Color(0xFFF59E0B)
}

private val LightColors = lightColorScheme(
    primary = EnfocaColors.Blue,
    onPrimary = Color.White,
    primaryContainer = EnfocaColors.BlueSoft,
    onPrimaryContainer = Color(0xFF0B1B4D),
    background = EnfocaColors.Background,
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEAEFFA),
    onSurfaceVariant = Color(0xFF52607A),
    outline = Color(0xFFC5CEDF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BA4FF),
    onPrimary = Color(0xFF0B1B4D),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDCE8FF),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE5EAF5),
    surface = Color(0xFF131C30),
    onSurface = Color(0xFFE5EAF5),
    surfaceVariant = Color(0xFF1B2640),
    onSurfaceVariant = Color(0xFF9AA8C4),
    outline = Color(0xFF334155),
)

private val EnfocaTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
)

private val EnfocaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun EnfocaTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = EnfocaTypography,
        shapes = EnfocaShapes,
        content = content,
    )
}
