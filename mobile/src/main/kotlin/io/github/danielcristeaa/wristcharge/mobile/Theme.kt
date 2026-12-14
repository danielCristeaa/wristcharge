package io.github.danielcristeaa.wristcharge.mobile

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class WristChargeSemanticColors(
    val isDark: Boolean,
    val good: Color,
    val goodContainer: Color,
    val onGood: Color,
    val goodBadgeContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarning: Color,
    val warningBadgeContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val onError: Color,
    val errorBadgeContainer: Color,
    val neutral: Color,
    val neutralContainer: Color,
    val onNeutral: Color,
    val cardBorder: Color,
    val heroBorder: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val mintSoft: Color,
    val trackBackground: Color,
)

private val DarkSemanticColors = WristChargeSemanticColors(
    isDark = true,
    good = Color(0xFF34D399),
    goodContainer = Color(0xFF13302B),
    onGood = Color(0xFFA7F3D0),
    goodBadgeContainer = Color(0xFF174A3E),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF2E2618),
    onWarning = Color(0xFFFDE68A),
    warningBadgeContainer = Color(0xFFF59E0B),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF311B22),
    onError = Color(0xFFFECACA),
    errorBadgeContainer = Color(0xFFEF4444),
    neutral = Color(0xFF94A3B8),
    neutralContainer = Color(0xFF243044),
    onNeutral = Color(0xFFCBD5E1),
    cardBorder = Color(0x2494A3B8),
    heroBorder = Color(0x38A8E6CF),
    heroStart = Color(0xFF16263B),
    heroEnd = Color(0xFF1E293B),
    mintSoft = Color(0xFFA8E6CF),
    trackBackground = Color(0xFF334155),
)

private val LightSemanticColors = WristChargeSemanticColors(
    isDark = false,
    good = Color(0xFF059669),
    goodContainer = Color(0xFFDCFCE7),
    onGood = Color(0xFF065F46),
    goodBadgeContainer = Color(0xFFBBF7D0),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    onWarning = Color(0xFF92400E),
    warningBadgeContainer = Color(0xFFFDE68A),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    onError = Color(0xFF991B1B),
    errorBadgeContainer = Color(0xFFEF4444),
    neutral = Color(0xFF64748B),
    neutralContainer = Color(0xFFF1F5F9),
    onNeutral = Color(0xFF334155),
    cardBorder = Color(0xFFE2E8F0),
    heroBorder = Color(0xFFA7F3D0),
    heroStart = Color(0xFFF0FDF9),
    heroEnd = Color(0xFFFFFFFF),
    mintSoft = Color(0xFF10B981),
    trackBackground = Color(0xFFE2E8F0),
)

val LocalWristChargeColors = staticCompositionLocalOf { DarkSemanticColors }

private val CalmSlateDarkColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF052E16),
    primaryContainer = Color(0xFF0F2922),
    onPrimaryContainer = Color(0xFFA8E6CF),
    secondary = Color(0xFFA8E6CF),
    onSecondary = Color(0xFF052E16),
    secondaryContainer = Color(0xFF243044),
    onSecondaryContainer = Color(0xFFF8FAFC),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF2E2618),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF273449),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF311B22),
    onErrorContainer = Color(0xFFFECACA),
)

private val CalmSlateLightColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCFCE7),
    onPrimaryContainer = Color(0xFF065F46),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFFD97706),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF92400E),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE2E8F0),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
)

object WristChargeTheme {
    val semanticColors: WristChargeSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalWristChargeColors.current
}

@Composable
fun WristChargeTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) CalmSlateDarkColorScheme else CalmSlateLightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    DisposableEffect(darkTheme, context) {
        val activity = context as? ComponentActivity
        if (activity != null) {
            val style = if (darkTheme) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
            activity.enableEdgeToEdge(
                statusBarStyle = style,
                navigationBarStyle = style,
            )
        }
        onDispose {}
    }

    CompositionLocalProvider(LocalWristChargeColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
