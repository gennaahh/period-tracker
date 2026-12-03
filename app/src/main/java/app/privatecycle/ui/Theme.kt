package app.privatecycle.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Semantic colors that stay the same whatever the accent. */
object CycleColors {
    val period = Color(0xFFE0405E)
    val fertile = Color(0xFF2A9D8F)
}

enum class ThemeMode(val label: String) { SYSTEM("Auto"), LIGHT("Light"), DARK("Dark") }

/**
 * One accent colour, tuned separately for light and dark so it reads well on both.
 * [swatch] is the plain colour shown in the picker, the same in both modes.
 * Dark containers are the accent blended about a third of the way into the dark surface,
 * so cards are tinted rather than glaring.
 */
class AccentPalette(
    val swatch: Color, val onSwatch: Color,
    val light: Color, val lightContainer: Color, val onLightContainer: Color,
    val dark: Color, val onDark: Color, val darkContainer: Color, val onDarkContainer: Color,
)

private fun palette(
    swatch: Long, light: Long, lightContainer: Long, deep: Long,
    dark: Long, darkContainer: Long, onSwatch: Color = Color.White,
) = AccentPalette(
    swatch = Color(swatch), onSwatch = onSwatch,
    light = Color(light), lightContainer = Color(lightContainer), onLightContainer = Color(deep),
    dark = Color(dark), onDark = Color(deep), darkContainer = Color(darkContainer), onDarkContainer = Color(lightContainer),
)

enum class Accent(val label: String, val palette: AccentPalette) {
    PINK("Pink", palette(0xFFEC4899, 0xFFDB2777, 0xFFFCE7F3, 0xFF500724, 0xFFF472B6, 0xFF5C1E3C)),
    RED("Red", palette(0xFFEF4444, 0xFFDC2626, 0xFFFEE2E2, 0xFF450A0A, 0xFFF87171, 0xFF5C1E20)),
    ORANGE("Orange", palette(0xFFF97316, 0xFFEA580C, 0xFFFFEDD5, 0xFF431407, 0xFFFB923C, 0xFF612F17)),
    YELLOW("Yellow", palette(0xFFEAB308, 0xFFA16207, 0xFFFEF9C3, 0xFF422006, 0xFFFACC15, 0xFF564014, onSwatch = Color(0xFF422006))),
    GREEN("Green", palette(0xFF22C55E, 0xFF15803D, 0xFFDCFCE7, 0xFF052E16, 0xFF4ADE80, 0xFF19492C)),
    BLUE("Blue", palette(0xFF3B82F6, 0xFF2563EB, 0xFFDBEAFE, 0xFF172554, 0xFF60A5FA, 0xFF1E3363)),
    PURPLE("Purple", palette(0xFF8B5CF6, 0xFF7C3AED, 0xFFEDE9FE, 0xFF2E1065, 0xFFA78BFA, 0xFF3B2564));

    companion object {
        val DEFAULT = PINK

        /** Reads the saved name, mapping accents from earlier versions to the closest current one. */
        fun fromPref(name: String?): Accent = when (name) {
            null -> DEFAULT
            "ROSE", "WALLPAPER" -> PINK
            "CORAL" -> ORANGE
            "AMBER" -> YELLOW
            "TEAL" -> GREEN
            "OCEAN" -> BLUE
            "LAVENDER" -> PURPLE
            else -> entries.firstOrNull { it.name == name } ?: DEFAULT
        }
    }
}

data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val accent: Accent = Accent.DEFAULT,
)

private fun lightScheme(p: AccentPalette) = lightColorScheme(
    primary = p.light, onPrimary = Color.White,
    primaryContainer = p.lightContainer, onPrimaryContainer = p.onLightContainer,
    secondary = p.light, onSecondary = Color.White,
    secondaryContainer = p.lightContainer, onSecondaryContainer = p.onLightContainer,
    // Neutral greys, so every accent sits on the same clean background.
    background = Color(0xFFFAFAFB), onBackground = Color(0xFF1B1B1F),
    surface = Color(0xFFFAFAFB), onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFE7E7EB), onSurfaceVariant = Color(0xFF5C5C66),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F4F6),
    surfaceContainer = Color(0xFFEFEFF2),
    surfaceContainerHigh = Color(0xFFE9E9EC),
    surfaceContainerHighest = Color(0xFFE3E3E7),
    outline = Color(0xFF85858F), outlineVariant = Color(0xFFD4D4DA),
)

/** Soft dark: dark grey surfaces, easy on the eyes. */
private fun darkScheme(p: AccentPalette) = darkColorScheme(
    primary = p.dark, onPrimary = p.onDark,
    primaryContainer = p.darkContainer, onPrimaryContainer = p.onDarkContainer,
    secondary = p.dark, onSecondary = p.onDark,
    secondaryContainer = p.darkContainer, onSecondaryContainer = p.onDarkContainer,
    background = Color(0xFF1A1A1D), onBackground = Color(0xFFE6E1E4),
    surface = Color(0xFF1A1A1D), onSurface = Color(0xFFE6E1E4),
    surfaceVariant = Color(0xFF2C2B30), onSurfaceVariant = Color(0xFFB9B4BA),
    surfaceContainerLowest = Color(0xFF141416),
    surfaceContainerLow = Color(0xFF1F1F22),
    surfaceContainer = Color(0xFF232326),
    surfaceContainerHigh = Color(0xFF2B2B2F),
    surfaceContainerHighest = Color(0xFF353539),
    outline = Color(0xFF86818A), outlineVariant = Color(0xFF45434A),
)

/** True dark: pure black for AMOLED screens. */
private fun ColorScheme.pureBlack() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF1C1C1E),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0B),
    surfaceContainer = Color(0xFF111113),
    surfaceContainerHigh = Color(0xFF19191B),
    surfaceContainerHighest = Color(0xFF222225),
    outlineVariant = Color(0xFF333336),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CycleTheme(appearance: Appearance, dark: Boolean, content: @Composable () -> Unit) {
    val palette = appearance.accent.palette
    val base = if (dark) darkScheme(palette) else lightScheme(palette)
    val scheme = if (dark && appearance.pureBlack) base.pureBlack() else base
    MaterialTheme(colorScheme = scheme, shapes = AppShapes, content = content)
}
