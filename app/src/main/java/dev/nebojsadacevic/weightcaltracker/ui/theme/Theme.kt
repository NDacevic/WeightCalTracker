package dev.nebojsadacevic.weightcaltracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * The Deep Ocean colours as Material roles, so that every screen and every Material component
 * takes them on. Dark only for now; a light version may come later.
 */
private val OceanColors = darkColorScheme(
    primary = Ocean.Sky,
    onPrimary = Ocean.Abyss,
    primaryContainer = Ocean.Cobalt,
    onPrimaryContainer = Ocean.Ice,
    inversePrimary = Ocean.Cobalt,
    secondary = Ocean.Sky,
    onSecondary = Ocean.Abyss,
    secondaryContainer = Ocean.CyanSoft,
    onSecondaryContainer = Ocean.Sky,
    tertiary = Ocean.SkySoft,
    onTertiary = Ocean.Abyss,
    tertiaryContainer = Ocean.Elevated,
    onTertiaryContainer = Ocean.Ice,
    background = Ocean.Abyss,
    onBackground = Ocean.Ice,
    surface = Ocean.Abyss,
    onSurface = Ocean.Ice,
    surfaceVariant = Ocean.Elevated,
    onSurfaceVariant = Ocean.Mist,
    surfaceTint = Ocean.Abyss,
    surfaceDim = Ocean.Abyss,
    surfaceBright = Ocean.Elevated,
    surfaceContainerLowest = Ocean.Abyss,
    surfaceContainerLow = Ocean.Surface,
    surfaceContainer = Ocean.Surface,
    surfaceContainerHigh = Ocean.Elevated,
    surfaceContainerHighest = Ocean.Elevated,
    inverseSurface = Ocean.SnackSurface,
    inverseOnSurface = Ocean.SnackInk,
    // Text field borders need to stand out more than the hairlines between parts.
    outline = Ocean.Mist,
    outlineVariant = Ocean.Border,
    scrim = Ocean.Abyss,
)

@Composable
fun WeightCalTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OceanColors,
        typography = Typography,
        content = content,
    )
}
