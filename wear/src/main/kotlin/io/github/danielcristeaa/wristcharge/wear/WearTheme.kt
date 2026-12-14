package io.github.danielcristeaa.wristcharge.wear

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

object WearPalette {
    val Background = Color(0xFF050810)
    val SurfaceContainer = Color(0xFF1E293B)
    val TonalContainer = Color(0xFF0F2922)
    val Mint = Color(0xFF34D399)
    val MintSoft = Color(0xFFA8E6CF)
    val Amber = Color(0xFFFBBF24)
    val CoralRed = Color(0xFFF87171)
    val OnSurface = Color(0xFFF8FAFC)
    val OnSurfaceVariant = Color(0xFF94A3B8)
    val ArcTrack = Color(0x1FFFFFFF)
    val StatusPillBg = Color(0x2634D399)
    val PausedPillBg = Color(0x2494A3B8)
}

private val CalmSlateWearColorScheme = ColorScheme(
    primary = WearPalette.Mint,
    onPrimary = Color(0xFF052E16),
    primaryContainer = WearPalette.TonalContainer,
    onPrimaryContainer = WearPalette.MintSoft,
    secondary = WearPalette.MintSoft,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = WearPalette.SurfaceContainer,
    onSecondaryContainer = WearPalette.OnSurface,
    background = WearPalette.Background,
    onBackground = WearPalette.OnSurface,
    surfaceContainer = WearPalette.SurfaceContainer,
    surfaceContainerLow = Color(0xFF131B2B),
    surfaceContainerHigh = Color(0xFF283548),
    onSurface = WearPalette.OnSurface,
    onSurfaceVariant = WearPalette.OnSurfaceVariant,
    error = WearPalette.CoralRed,
    onError = Color(0xFF450A0A),
)

@Composable
fun WearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CalmSlateWearColorScheme,
        content = content,
    )
}

fun batteryArcColor(percent: Int): Color = when {
    percent <= 15 -> WearPalette.CoralRed
    percent <= 30 -> WearPalette.Amber
    else -> WearPalette.Mint
}

object WearIcons {
    val Pulse: ImageVector by lazy {
        ImageVector.Builder(
            name = "Pulse",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2f, 12f)
                horizontalLineTo(6f)
                lineTo(9f, 5f)
                lineTo(13f, 19f)
                lineTo(16f, 12f)
                horizontalLineTo(22f)
            }
        }.build()
    }

    val Bolt: ImageVector by lazy {
        ImageVector.Builder(
            name = "Bolt",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13f, 2f)
                lineTo(4.5f, 13.5f)
                horizontalLineTo(11.5f)
                lineTo(10.5f, 22f)
                lineTo(19.5f, 10.5f)
                horizontalLineTo(12.5f)
                close()
            }
        }.build()
    }
}
