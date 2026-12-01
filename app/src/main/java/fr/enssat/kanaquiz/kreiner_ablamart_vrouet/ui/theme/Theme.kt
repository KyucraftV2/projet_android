package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AiDark,
    onPrimary = Color(0xFF14204A),
    primaryContainer = AiContainerDark,
    onPrimaryContainer = OnAiContainerDark,
    secondary = ShuDark,
    onSecondary = Color(0xFF561003),
    secondaryContainer = ShuContainerDark,
    onSecondaryContainer = OnShuContainerDark,
    tertiary = MatchaDark,
    onTertiary = Color(0xFF1F3314),
    tertiaryContainer = MatchaContainerDark,
    onTertiaryContainer = OnMatchaContainerDark,
    background = NightInk,
    onBackground = NightText,
    surface = NightSurface,
    onSurface = NightText,
    surfaceVariant = NightVariant,
    onSurfaceVariant = NightTextVariant,
    surfaceContainerLowest = NightVariant,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightVariant,
    surfaceContainerHigh = NightHigh,
    surfaceContainerHighest = NightHigh,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = Ai,
    onPrimary = Color.White,
    primaryContainer = AiContainer,
    onPrimaryContainer = OnAiContainer,
    secondary = Shu,
    onSecondary = Color.White,
    secondaryContainer = ShuContainer,
    onSecondaryContainer = OnShuContainer,
    tertiary = Matcha,
    onTertiary = Color.White,
    tertiaryContainer = MatchaContainer,
    onTertiaryContainer = OnMatchaContainer,
    background = Washi,
    onBackground = Sumi,
    surface = Washi,
    onSurface = Sumi,
    surfaceVariant = WashiVariant,
    onSurfaceVariant = SumiVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = WashiSurface,
    surfaceContainer = WashiVariant,
    surfaceContainerHigh = WashiHigh,
    surfaceContainerHighest = WashiHigh,
    outline = WashiOutline,
    outlineVariant = WashiOutlineVariant,
)

/** Des coins plus généreux que ceux de Material par défaut : l'ensemble est plus doux. */
private val KanaQuizShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Le thème de l'application.
 *
 * Les couleurs dynamiques d'Android 12 sont **désactivées** : elles
 * remplaceraient la palette indigo/vermillon par celle du fond d'écran de
 * l'utilisateur, et l'application n'aurait plus d'identité propre.
 */
@Composable
fun KanaQuizTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = KanaQuizShapes,
        content = content
    )
}
