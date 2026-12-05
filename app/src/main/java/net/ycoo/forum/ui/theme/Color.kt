package net.ycoo.forum.ui.theme

import androidx.compose.ui.graphics.Color

/** 可选配色。默认 SLATE（浅灰冷）。 */
enum class Palette(val id: String, val label: String) {
    SLATE("slate", "浅灰冷"),
    TEAL("teal", "青色"),
    BLUE("blue", "浅蓝"),
    WARM("warm", "暖琥珀"),
}

/** 深色模式偏好 */
enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色"),
}

/**
 * 一套配色的全部颜色（浅色/深色各一份）。
 * 组件通过 YcooExtra 读取这些；M3 colorScheme 也从这里派生。
 */
data class PaletteColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val sunken: Color,
    val ink: Color,          // 主文字
    val variant: Color,      // 次要文字
    val faint: Color,        // 更弱元信息
    val accent: Color,       // 主点缀
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val accentSoft: Color,   // 浅底上的点缀文字
    val outline: Color,
    val outlineVariant: Color,
)

object PaletteColors_ {
    // ── 暖琥珀 ──
    val warmLight = PaletteColors(
        background = Color(0xFFF5F3EF), surface = Color(0xFFFFFEFB), surfaceHigh = Color(0xFFFFF6E7),
        sunken = Color(0xFFEDE9E2), ink = Color(0xFF1C1B18), variant = Color(0xFF6E6A61), faint = Color(0xFF9A958B),
        accent = Color(0xFFC8862B), onAccent = Color(0xFFFFFFFF), accentContainer = Color(0xFFF7E7C6),
        onAccentContainer = Color(0xFF4A3208), accentSoft = Color(0xFF8A5A12),
        outline = Color(0xFFDDD7CD), outlineVariant = Color(0xFFECE7DF),
    )
    val warmDark = PaletteColors(
        background = Color(0xFF121110), surface = Color(0xFF1C1B18), surfaceHigh = Color(0xFF272320),
        sunken = Color(0xFF141312), ink = Color(0xFFECE8E1), variant = Color(0xFFA8A298), faint = Color(0xFF77726A),
        accent = Color(0xFFE3AC57), onAccent = Color(0xFF2A1C05), accentContainer = Color(0xFF3B2D13),
        onAccentContainer = Color(0xFFF7E7C6), accentSoft = Color(0xFFE3AC57),
        outline = Color(0xFF3A3732), outlineVariant = Color(0xFF2A2724),
    )

    // ── 浅蓝 ──
    val blueLight = PaletteColors(
        background = Color(0xFFF2F5F8), surface = Color(0xFFFFFFFF), surfaceHigh = Color(0xFFE7F0F8),
        sunken = Color(0xFFE4EAF1), ink = Color(0xFF1B2733), variant = Color(0xFF5A6672), faint = Color(0xFF8A94A0),
        accent = Color(0xFF3F7FB0), onAccent = Color(0xFFFFFFFF), accentContainer = Color(0xFFDCEAF5),
        onAccentContainer = Color(0xFF234E70), accentSoft = Color(0xFF2E5E86),
        outline = Color(0xFFD6E1EC), outlineVariant = Color(0xFFE1E9F1),
    )
    val blueDark = PaletteColors(
        background = Color(0xFF0F151B), surface = Color(0xFF161D25), surfaceHigh = Color(0xFF1D2733),
        sunken = Color(0xFF121820), ink = Color(0xFFE1E9F1), variant = Color(0xFF93A2B2), faint = Color(0xFF6C7A8A),
        accent = Color(0xFF6FA9D6), onAccent = Color(0xFF0B2236), accentContainer = Color(0xFF1E3346),
        onAccentContainer = Color(0xFFD6E8F7), accentSoft = Color(0xFF8CBDDF),
        outline = Color(0xFF2A3A4A), outlineVariant = Color(0xFF223040),
    )

    // ── 青色 ──
    val tealLight = PaletteColors(
        background = Color(0xFFF1F6F5), surface = Color(0xFFFFFFFF), surfaceHigh = Color(0xFFE2F1EF),
        sunken = Color(0xFFE1ECEA), ink = Color(0xFF1A2A29), variant = Color(0xFF5A6B69), faint = Color(0xFF8A9A98),
        accent = Color(0xFF2F8F8A), onAccent = Color(0xFFFFFFFF), accentContainer = Color(0xFFD8EEEC),
        onAccentContainer = Color(0xFF1F6E69), accentSoft = Color(0xFF1F6E69),
        outline = Color(0xFFD2E4E1), outlineVariant = Color(0xFFDDEAE8),
    )
    val tealDark = PaletteColors(
        background = Color(0xFF0F1616), surface = Color(0xFF16201F), surfaceHigh = Color(0xFF1C2A28),
        sunken = Color(0xFF121B1A), ink = Color(0xFFE3EDEB), variant = Color(0xFF9DB0AD), faint = Color(0xFF6E827E),
        accent = Color(0xFF5FBDB6), onAccent = Color(0xFF07211F), accentContainer = Color(0xFF1D3330),
        onAccentContainer = Color(0xFFBFF0EB), accentSoft = Color(0xFF7FD3CC),
        outline = Color(0xFF253332), outlineVariant = Color(0xFF1E2A29),
    )

    // ── 浅灰冷（默认）──
    val slateLight = PaletteColors(
        background = Color(0xFFF4F5F7), surface = Color(0xFFFFFFFF), surfaceHigh = Color(0xFFECEFF4),
        sunken = Color(0xFFE7EAEF), ink = Color(0xFF1E2228), variant = Color(0xFF5C6672), faint = Color(0xFF8A929C),
        accent = Color(0xFF5B6B7C), onAccent = Color(0xFFFFFFFF), accentContainer = Color(0xFFE4E9EF),
        onAccentContainer = Color(0xFF42505F), accentSoft = Color(0xFF42505F),
        outline = Color(0xFFD9DEE6), outlineVariant = Color(0xFFE5E8EE),
    )
    val slateDark = PaletteColors(
        background = Color(0xFF101317), surface = Color(0xFF181C21), surfaceHigh = Color(0xFF1E242B),
        sunken = Color(0xFF12161B), ink = Color(0xFFE6EAEF), variant = Color(0xFF9AA4B0), faint = Color(0xFF6B7683),
        accent = Color(0xFF8FA3B8), onAccent = Color(0xFF11161C), accentContainer = Color(0xFF223040),
        onAccentContainer = Color(0xFFCFE0F0), accentSoft = Color(0xFFAEC2D6),
        outline = Color(0xFF262C34), outlineVariant = Color(0xFF20262E),
    )

    fun of(palette: Palette, dark: Boolean): PaletteColors = when (palette) {
        Palette.WARM -> if (dark) warmDark else warmLight
        Palette.BLUE -> if (dark) blueDark else blueLight
        Palette.TEAL -> if (dark) tealDark else tealLight
        Palette.SLATE -> if (dark) slateDark else slateLight
    }
}

val ErrorRed = Color(0xFFB3261E)
val ErrorRedDark = Color(0xFFF2B8B5)
