package net.ycoo.forum.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * M3 之外、设计系统用得到的额外颜色（卡片分层 / 凹陷 / 琥珀点缀）。
 * 通过 [LocalYcooExtra] 提供给组件，其余仍走 MaterialTheme.colorScheme。
 */
@Immutable
data class YcooExtra(
    val background: Color,
    val card: Color,
    val cardHigh: Color,
    val sunken: Color,
    val faint: Color,
    val amber: Color,
    val onAmber: Color,
    val amberSoft: Color,
    val hairline: Color,
)

val LocalYcooExtra = staticCompositionLocalOf {
    YcooExtra(
        background = LightBackground, card = LightSurface, cardHigh = LightSurfaceHigh,
        sunken = LightSurfaceSunken, faint = LightOnSurfaceFaint, amber = LightAmber,
        onAmber = LightOnAmber, amberSoft = LightAmberSoft, hairline = LightOutlineVariant,
    )
}

private val LightColors = lightColorScheme(
    primary = LightAmber,
    onPrimary = LightOnAmber,
    primaryContainer = LightAmberContainer,
    onPrimaryContainer = LightOnAmberContainer,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnBackground,
    tertiary = LightAmberSoft,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceSunken,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF9F5),
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = Color(0xFFF2ECE0),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorRed,
)

private val DarkColors = darkColorScheme(
    primary = DarkAmber,
    onPrimary = DarkOnAmber,
    primaryContainer = DarkAmberContainer,
    onPrimaryContainer = DarkOnAmberContainer,
    secondary = DarkSecondary,
    onSecondary = Color(0xFF1C1B18),
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnBackground,
    tertiary = DarkAmberSoft,
    onTertiary = DarkOnAmber,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceSunken,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0D0C0B),
    surfaceContainerLow = Color(0xFF181715),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF302C28),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorRedDark,
)

@Composable
fun YcooTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val extra = if (darkTheme) {
        YcooExtra(
            background = DarkBackground, card = DarkSurface, cardHigh = DarkSurfaceHigh,
            sunken = DarkSurfaceSunken, faint = DarkOnSurfaceFaint, amber = DarkAmber,
            onAmber = DarkOnAmber, amberSoft = DarkAmberSoft, hairline = DarkOutlineVariant,
        )
    } else {
        YcooExtra(
            background = LightBackground, card = LightSurface, cardHigh = LightSurfaceHigh,
            sunken = LightSurfaceSunken, faint = LightOnSurfaceFaint, amber = LightAmber,
            onAmber = LightOnAmber, amberSoft = LightAmberSoft, hairline = LightOutlineVariant,
        )
    }
    CompositionLocalProvider(LocalYcooExtra provides extra) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = YcooTypography,
            content = content,
        )
    }
}
