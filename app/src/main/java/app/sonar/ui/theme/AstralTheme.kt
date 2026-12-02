package app.sonar.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.sonar.R

internal val LocalAstralLook = staticCompositionLocalOf { false }

internal val AstralNight = Color(0xFF0A1422)
private val AstralCard = Color(0xFF152238)
private val AstralAccent = Color(0xFFFFF3C4)
private val AstralElevated = Color(0xFF1E3250)
private val StarryBlue = Color(0xFF4687D6)

/**
 * Astral's dark palette uses the default Classic look's StarryBlue secondary.
 * Astral defines no custom Shapes, so Sonar inherits its shared Material 3
 * shapes: 4, 8, 12, 16, and 28 dp through extraLarge.
 */
internal fun astralColorScheme(pureBlack: Boolean = false): ColorScheme {
    val background = if (pureBlack) Color.Black else AstralNight
    return darkColorScheme(
        primary = AstralAccent,
        onPrimary = AstralNight,
        primaryContainer = AstralAccent,
        onPrimaryContainer = AstralNight,
        secondary = StarryBlue,
        onSecondary = Color.White,
        secondaryContainer = AstralCard,
        onSecondaryContainer = Color.White,
        tertiary = Color(0xFFB5D4F4),
        onTertiary = AstralNight,
        background = background,
        onBackground = Color.White,
        surface = background,
        onSurface = Color.White,
        surfaceVariant = AstralCard,
        onSurfaceVariant = Color(0xFFADB5BD),
        inverseSurface = Color.White,
        inverseOnSurface = AstralNight,
        inversePrimary = AstralAccent,
        surfaceTint = Color.Transparent,
        surfaceDim = background,
        surfaceBright = AstralElevated,
        surfaceContainerLowest = background,
        surfaceContainerLow = Color(0xFF101C2E),
        surfaceContainer = AstralCard,
        surfaceContainerHigh = AstralElevated,
        surfaceContainerHighest = AstralElevated,
        outline = Color(0xFF3A5270),
        outlineVariant = Color(0xFF243752),
        error = Color(0xFFF3727F),
        onError = Color.Black,
    )
}

/** Manrope is under the SIL Open Font License. See assets/licenses/Manrope-OFL.txt. */
@OptIn(ExperimentalTextApi::class)
private val astralManrope = FontFamily(
    listOf(400, 500, 600, 700).map { weight ->
        Font(
            R.font.astral_manrope,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    },
)

internal fun astralTypography(systemFont: Boolean): Typography {
    val family = if (systemFont) FontFamily.Default else astralManrope
    val defaults = Typography()
    fun TextStyle.astral(bold: Boolean = false) =
        copy(fontFamily = family, fontWeight = if (bold) FontWeight.Bold else fontWeight)
    return with(defaults) {
        copy(
            displayLarge = displayLarge.astral(true),
            displayMedium = displayMedium.astral(true),
            displaySmall = displaySmall.astral(true),
            headlineLarge = headlineLarge.astral(true),
            headlineMedium = headlineMedium.astral(true),
            headlineSmall = headlineSmall.astral(true),
            titleLarge = titleLarge.astral(true),
            titleMedium = titleMedium.astral(true),
            titleSmall = titleSmall.astral(true),
            bodyLarge = bodyLarge.astral(),
            bodyMedium = bodyMedium.astral(),
            bodySmall = bodySmall.astral(),
            labelLarge = labelLarge.astral(),
            labelMedium = labelMedium.astral(),
            labelSmall = labelSmall.astral(),
        )
    }
}
