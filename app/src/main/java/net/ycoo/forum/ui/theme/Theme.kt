package net.ycoo.forum.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 设计系统额外颜色（组件通过 LocalYcooExtra 读取），字段名保持稳定。 */
@Immutable
data class YcooExtra(
    val background: Color,
    val card: Color,
    val cardHigh: Color,
    val sunken: Color,
    val faint: Color,
    /** 次级文字色；引用正文与竖条都用它，与正文（[ink]/onSurface）拉开层次 */
    val variant: Color,
    val amber: Color,      // 主点缀
    val onAmber: Color,
    val amberSoft: Color,
    val hairline: Color,
    /**
     * 引用块的左侧竖条。
     *
     * 用 [variant] 而不是点缀色：引用只是「转述别人的话」，
     * 不应和主操作（点赞、发布）抢注意力。
     */
    val quoteBar: Color = variant,
    /** 引用块作者行（小一号、明显淡于正文） */
    val quoteHeader: Color = faint,
    /** 被引用的正文：比正文本色淡一档，表明不是本人发言，但保持可读 */
    val quoteText: Color = variant,
)

val LocalYcooExtra = staticCompositionLocalOf {
    PaletteColors_.slateLight.toExtra()
}

/** 当前主题偏好 */
data class ThemePrefs(val palette: Palette = Palette.SLATE, val mode: ThemeMode = ThemeMode.SYSTEM)

/** 主题控制器：全局单例，持久化到 SharedPreferences。 */
object ThemeController {
    private const val SP = "ycoo_theme"
    private val _state = MutableStateFlow(ThemePrefs())
    val state: StateFlow<ThemePrefs> = _state.asStateFlow()

    fun init(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(SP, Context.MODE_PRIVATE)
        val p = Palette.entries.firstOrNull { it.id == sp.getString("palette", null) } ?: Palette.SLATE
        val m = ThemeMode.entries.firstOrNull { it.id == sp.getString("mode", null) } ?: ThemeMode.SYSTEM
        _state.value = ThemePrefs(p, m)
    }

    fun setPalette(p: Palette) { _state.value = _state.value.copy(palette = p); persist() }
    fun setMode(m: ThemeMode) { _state.value = _state.value.copy(mode = m); persist() }

    private var appContext: Context? = null
    fun attach(context: Context) { appContext = context.applicationContext }
    private fun persist() {
        val c = appContext ?: return
        c.getSharedPreferences(SP, Context.MODE_PRIVATE).edit()
            .putString("palette", _state.value.palette.id)
            .putString("mode", _state.value.mode.id)
            .apply()
    }
}

private fun PaletteColors.toExtra() = YcooExtra(
    background = background, card = surface, cardHigh = surfaceHigh, sunken = sunken,
    faint = faint, variant = variant, amber = accent, onAmber = onAccent, amberSoft = accentSoft, hairline = outlineVariant,
)

private fun PaletteColors.toColorScheme(dark: Boolean): ColorScheme {
    val neutralLow = if (dark) Color(0xFF14171B) else Color(0xFFFBFCFD)
    val neutralHi = if (dark) Color(0xFF242A31) else Color(0xFFF1F3F6)
    return if (dark) darkColorScheme(
        primary = accent, onPrimary = onAccent,
        primaryContainer = accentContainer, onPrimaryContainer = onAccentContainer,
        secondary = variant, onSecondary = onAccent,
        secondaryContainer = sunken, onSecondaryContainer = ink,
        tertiary = accentSoft, onTertiary = onAccent,
        background = background, onBackground = ink,
        surface = background, onSurface = ink,
        surfaceVariant = sunken, onSurfaceVariant = variant,
        surfaceContainerLowest = Color(0xFF0B0D10),
        surfaceContainerLow = neutralLow,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = neutralHi,
        outline = outline, outlineVariant = outlineVariant,
        error = ErrorRedDark,
    ) else lightColorScheme(
        primary = accent, onPrimary = onAccent,
        primaryContainer = accentContainer, onPrimaryContainer = onAccentContainer,
        secondary = variant, onSecondary = Color.White,
        secondaryContainer = sunken, onSecondaryContainer = ink,
        tertiary = accentSoft, onTertiary = Color.White,
        background = background, onBackground = ink,
        surface = background, onSurface = ink,
        surfaceVariant = sunken, onSurfaceVariant = variant,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = neutralLow,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = neutralHi,
        outline = outline, outlineVariant = outlineVariant,
        error = ErrorRed,
    )
}

@Composable
fun YcooTheme(
    content: @Composable () -> Unit,
) {
    val prefs by ThemeController.state.collectAsState()
    val dark = when (prefs.mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = PaletteColors_.of(prefs.palette, dark)
    val scheme = colors.toColorScheme(dark)
    val extra = colors.toExtra()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !dark
            ctrl.isAppearanceLightNavigationBars = !dark
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    CompositionLocalProvider(LocalYcooExtra provides extra) {
        MaterialTheme(colorScheme = scheme, typography = YcooTypography, content = content)
    }
}
