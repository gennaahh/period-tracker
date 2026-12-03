package app.privatecycle.ui

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Semantic colors that stay the same whatever the accent. */
object CycleColors {
    val period = Color(0xFFE0405E)
    val fertile = Color(0xFF2A9D8F)
}

enum class ThemeMode(val label: String) { SYSTEM("Auto"), LIGHT("Light"), DARK("Dark") }

class AccentPalette(
    val light: Color, val onLight: Color, val lightContainer: Color, val onLightContainer: Color,
    val dark: Color, val onDark: Color, val darkContainer: Color, val onDarkContainer: Color,
)

enum class Accent(val label: String, val palette: AccentPalette?) {
    ROSE("Rose", AccentPalette(Color(0xFFB0335A), Color.White, Color(0xFFFFD9E1), Color(0xFF3F0019), Color(0xFFFFB1C3), Color(0xFF65002B), Color(0xFF8E1A42), Color(0xFFFFD9E1))),
    CORAL("Coral", AccentPalette(Color(0xFFA8452B), Color.White, Color(0xFFFFDBD1), Color(0xFF3B0900), Color(0xFFFFB59F), Color(0xFF5E1603), Color(0xFF852E17), Color(0xFFFFDBD1))),
    AMBER("Amber", AccentPalette(Color(0xFF8A5100), Color.White, Color(0xFFFFDCBE), Color(0xFF2C1600), Color(0xFFFFB870), Color(0xFF4A2800), Color(0xFF693C00), Color(0xFFFFDCBE))),
    TEAL("Teal", AccentPalette(Color(0xFF006A63), Color.White, Color(0xFF9EF2E7), Color(0xFF00201D), Color(0xFF82D5CB), Color(0xFF003733), Color(0xFF00504A), Color(0xFF9EF2E7))),
    OCEAN("Ocean", AccentPalette(Color(0xFF2F5FA7), Color.White, Color(0xFFD7E3FF), Color(0xFF001B3E), Color(0xFFABC7FF), Color(0xFF002F64), Color(0xFF0F468D), Color(0xFFD7E3FF))),
    LAVENDER("Lavender", AccentPalette(Color(0xFF6B4FA0), Color.White, Color(0xFFEBDDFF), Color(0xFF250059), Color(0xFFD3BBFF), Color(0xFF3B1D6F), Color(0xFF523787), Color(0xFFEBDDFF))),
    /** Material You colors from the wallpaper (Android 12+). */
    WALLPAPER("Wallpaper", null);

    companion object {
        val supportsWallpaper get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val available get() = entries.filter { it != WALLPAPER || supportsWallpaper }
    }
}

data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val accent: Accent = Accent.ROSE,
)

private fun lightScheme(p: AccentPalette) = lightColorScheme(
    primary = p.light, onPrimary = p.onLight,
    primaryContainer = p.lightContainer, onPrimaryContainer = p.onLightContainer,
    secondary = p.light, onSecondary = p.onLight,
    secondaryContainer = p.lightContainer, onSecondaryContainer = p.onLightContainer,
    background = Color(0xFFFCF8F9), onBackground = Color(0xFF1D1B1C),
    surface = Color(0xFFFCF8F9), onSurface = Color(0xFF1D1B1C),
    surfaceVariant = Color(0xFFEDE7E9), onSurfaceVariant = Color(0xFF5A5457),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F2F4),
    surfaceContainer = Color(0xFFF2ECEE),
    surfaceContainerHigh = Color(0xFFECE6E8),
    surfaceContainerHighest = Color(0xFFE6E0E2),
    outline = Color(0xFF8A8386), outlineVariant = Color(0xFFD6CED1),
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
    val context = LocalContext.current
    val palette = appearance.accent.palette
    val base = when {
        palette == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> (palette ?: Accent.ROSE.palette!!).let { if (dark) darkScheme(it) else lightScheme(it) }
    }
    val scheme = if (dark && appearance.pureBlack) base.pureBlack() else base
    MaterialTheme(colorScheme = scheme, shapes = AppShapes, content = content)
}
