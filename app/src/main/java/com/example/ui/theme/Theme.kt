package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ArcticDarkColorScheme = darkColorScheme(
    primary = GlacierBlue,
    onPrimary = OnGlacierDark,
    primaryContainer = GlacierContainer,
    onPrimaryContainer = GlacierGlow,
    secondary = CabinAmber,
    onSecondary = ColorTokens.DarkAmberInk,
    secondaryContainer = CabinAmberContainer,
    onSecondaryContainer = CabinAmber,
    tertiary = AuroraMint,
    onTertiary = ColorTokens.DarkMintInk,
    tertiaryContainer = AuroraContainer,
    onTertiaryContainer = AuroraMint,
    background = MidnightCanvas,
    onBackground = FrostWhite,
    surface = MidnightDeep,
    onSurface = FrostWhite,
    surfaceVariant = SlateCard,
    onSurfaceVariant = FrostMuted,
    surfaceContainerLowest = MidnightCanvas,
    surfaceContainerLow = MidnightDeep,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    surfaceContainerHighest = FrostBorder,
    outline = FrostBorder,
    outlineVariant = FrostBorder,
    error = SoftCoral,
    onError = ColorTokens.DarkErrorInk,
    errorContainer = SoftCoralContainer,
    onErrorContainer = SoftCoral
)

private object ColorTokens {
    val DarkAmberInk = androidx.compose.ui.graphics.Color(0xFF2B1800)
    val DarkMintInk = androidx.compose.ui.graphics.Color(0xFF062722)
    val DarkErrorInk = androidx.compose.ui.graphics.Color(0xFF3E0A0E)
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NieveVivaTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = ArcticDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
