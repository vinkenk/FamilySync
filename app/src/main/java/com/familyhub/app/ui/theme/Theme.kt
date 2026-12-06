package com.familyhub.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.familyhub.app.R

/** Fredoka: a rounded, friendly font (SIL Open Font License, see licenses/). */
val Fredoka = FontFamily(
    Font(R.font.fredoka_regular, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

// A bright, playful palette: sunny orange, sea green, grape purple.
val Sunny = Color(0xFFFF8A3D)
val Sea = Color(0xFF00B894)
val Grape = Color(0xFF7C5CFF)
val Bubblegum = Color(0xFFFF5FA2)
val Sky = Color(0xFF3DA9FC)
val Lemon = Color(0xFFFFC93C)
val StarGold = Color(0xFFFFB800)

private val LightColors = lightColorScheme(
    primary = Color(0xFF6A4BF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E0FF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Color(0xFFE8681A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2CF),
    onSecondaryContainer = Color(0xFF3A1600),
    tertiary = Color(0xFF00A383),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC8F5E9),
    onTertiaryContainer = Color(0xFF00382C),
    background = Color(0xFFFFF9F0),
    onBackground = Color(0xFF221A14),
    surface = Color(0xFFFFF9F0),
    onSurface = Color(0xFF221A14),
    surfaceVariant = Color(0xFFF4EAF9),
    onSurfaceVariant = Color(0xFF5E5468),
    surfaceContainerLow = Color(0xFFFFF3E3),
    surfaceContainer = Color(0xFFFCEEDC),
    surfaceContainerHigh = Color(0xFFF8E7D2),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC9BCFF),
    onPrimary = Color(0xFF34138F),
    primaryContainer = Color(0xFF4C2FC6),
    onPrimaryContainer = Color(0xFFE7E0FF),
    secondary = Color(0xFFFFB68C),
    onSecondary = Color(0xFF5A2400),
    secondaryContainer = Color(0xFF7E3600),
    onSecondaryContainer = Color(0xFFFFE2CF),
    tertiary = Color(0xFF6EDBC0),
    onTertiary = Color(0xFF00382C),
    tertiaryContainer = Color(0xFF005141),
    onTertiaryContainer = Color(0xFFC8F5E9),
    background = Color(0xFF1B1626),
    surface = Color(0xFF1B1626),
    surfaceVariant = Color(0xFF332B40),
    surfaceContainerLow = Color(0xFF231C30),
    surfaceContainer = Color(0xFF282036),
    surfaceContainerHigh = Color(0xFF30273F),
)

/** Avatar colours, indexed by Member.colorIndex. */
val AvatarColors = listOf(
    Color(0xFFFF8A3D), Color(0xFF7C5CFF), Color(0xFF00B894), Color(0xFF3DA9FC),
    Color(0xFFFF5FA2), Color(0xFF8BC34A), Color(0xFFFFC93C), Color(0xFFA1785C),
)

/** The current theme's two-colour gradients for headers and cards, picked by index. */
val FunGradients: List<Brush>
    @Composable @ReadOnlyComposable get() = LocalKidTheme.current.gradients

/** The theme the person on this phone picked. */
val LocalKidTheme = staticCompositionLocalOf { KidTheme.RAINBOW }

private fun fredoka(base: TextStyle, weight: FontWeight) = base.copy(fontFamily = Fredoka, fontWeight = weight)

private val Base = Typography()
private val FunTypography = Typography(
    displayLarge = fredoka(Base.displayLarge, FontWeight.Bold),
    displayMedium = fredoka(Base.displayMedium, FontWeight.Bold),
    displaySmall = fredoka(Base.displaySmall, FontWeight.Bold),
    headlineLarge = fredoka(Base.headlineLarge, FontWeight.SemiBold),
    headlineMedium = fredoka(Base.headlineMedium, FontWeight.SemiBold),
    headlineSmall = fredoka(Base.headlineSmall, FontWeight.SemiBold),
    titleLarge = fredoka(Base.titleLarge, FontWeight.SemiBold),
    titleMedium = fredoka(Base.titleMedium, FontWeight.SemiBold),
    titleSmall = fredoka(Base.titleSmall, FontWeight.Medium),
    bodyLarge = fredoka(Base.bodyLarge, FontWeight.Normal),
    bodyMedium = fredoka(Base.bodyMedium, FontWeight.Normal),
    bodySmall = fredoka(Base.bodySmall, FontWeight.Normal),
    labelLarge = fredoka(Base.labelLarge, FontWeight.SemiBold),
    labelMedium = fredoka(Base.labelMedium, FontWeight.Medium),
    labelSmall = fredoka(Base.labelSmall, FontWeight.Medium),
)

private val FunShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun FamilyHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    kidTheme: KidTheme = KidTheme.RAINBOW,
    content: @Composable () -> Unit,
) {
    val dark = darkTheme || kidTheme.alwaysDark
    val colors = when {
        kidTheme == KidTheme.RAINBOW -> if (dark) DarkColors else LightColors
        dark -> themedDark(kidTheme)
        else -> themedLight(kidTheme)
    }
    CompositionLocalProvider(LocalKidTheme provides kidTheme) {
        MaterialTheme(
            colorScheme = colors,
            typography = FunTypography,
            shapes = FunShapes,
            content = content,
        )
    }
}

private val Ink = Color(0xFF221A14)

/** A light colour scheme built from a theme's three colours. */
private fun themedLight(t: KidTheme): ColorScheme {
    val bg = t.background
    return lightColorScheme(
        primary = t.primary, onPrimary = Color.White,
        primaryContainer = lerp(t.primary, Color.White, 0.84f), onPrimaryContainer = lerp(t.primary, Color.Black, 0.6f),
        secondary = t.secondary, onSecondary = Color.White,
        secondaryContainer = lerp(t.secondary, Color.White, 0.82f), onSecondaryContainer = lerp(t.secondary, Color.Black, 0.65f),
        tertiary = t.tertiary, onTertiary = Color.White,
        tertiaryContainer = lerp(t.tertiary, Color.White, 0.82f), onTertiaryContainer = lerp(t.tertiary, Color.Black, 0.65f),
        background = bg, onBackground = Ink, surface = bg, onSurface = Ink,
        surfaceVariant = lerp(bg, t.primary, 0.1f), onSurfaceVariant = lerp(Ink, t.primary, 0.3f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(bg, t.primary, 0.04f),
        surfaceContainer = lerp(bg, t.primary, 0.07f),
        surfaceContainerHigh = lerp(bg, t.primary, 0.1f),
        surfaceContainerHighest = lerp(bg, t.primary, 0.13f),
        outline = lerp(Ink, t.primary, 0.4f).copy(alpha = 0.6f),
    )
}

/** A dark scheme: Space always, the others when the phone is in dark mode. */
private fun themedDark(t: KidTheme): ColorScheme {
    val bg = if (t.alwaysDark) t.background else lerp(t.primary, Color.Black, 0.88f)
    val text = Color(0xFFEDE7F6)
    fun light(c: Color) = lerp(c, Color.White, 0.45f)
    return darkColorScheme(
        primary = light(t.primary), onPrimary = lerp(t.primary, Color.Black, 0.65f),
        primaryContainer = lerp(t.primary, Color.Black, 0.35f), onPrimaryContainer = lerp(t.primary, Color.White, 0.85f),
        secondary = light(t.secondary), onSecondary = lerp(t.secondary, Color.Black, 0.7f),
        secondaryContainer = lerp(t.secondary, Color.Black, 0.45f), onSecondaryContainer = lerp(t.secondary, Color.White, 0.85f),
        tertiary = light(t.tertiary), onTertiary = lerp(t.tertiary, Color.Black, 0.7f),
        tertiaryContainer = lerp(t.tertiary, Color.Black, 0.45f), onTertiaryContainer = lerp(t.tertiary, Color.White, 0.85f),
        background = bg, onBackground = text, surface = bg, onSurface = text,
        surfaceVariant = lerp(bg, t.primary, 0.25f), onSurfaceVariant = lerp(text, t.primary, 0.25f),
        surfaceContainerLowest = lerp(bg, Color.Black, 0.3f),
        surfaceContainerLow = lerp(bg, t.primary, 0.08f),
        surfaceContainer = lerp(bg, t.primary, 0.12f),
        surfaceContainerHigh = lerp(bg, t.primary, 0.16f),
        surfaceContainerHighest = lerp(bg, t.primary, 0.2f),
    )
}
