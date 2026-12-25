package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WebAppTheme(
    accentTheme: AppAccentTheme = AppAccentTheme.AEGEAN,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentTheme.primaryDark,
            onPrimary = accentTheme.onPrimaryDark,
            primaryContainer = accentTheme.primaryContainerDark,
            onPrimaryContainer = accentTheme.onPrimaryContainerDark,
            secondary = accentTheme.secondaryDark,
            onSecondary = NightBackground,
            background = NightBackground,
            onBackground = CrispLightInk,
            surface = NightSurface,
            onSurface = CrispLightInk,
            surfaceVariant = NightSurfaceVariant,
            onSurfaceVariant = MutedLightInk,
            outline = NightOutline,
            outlineVariant = NightOutlineVariant,
            error = SemanticErrorDark,
            onError = NightBackground
        )
    } else {
        lightColorScheme(
            primary = accentTheme.primaryLight,
            onPrimary = accentTheme.onPrimaryLight,
            primaryContainer = accentTheme.primaryContainerLight,
            onPrimaryContainer = accentTheme.onPrimaryContainerLight,
            secondary = accentTheme.secondaryLight,
            onSecondary = Color.White,
            background = AlabasterBackground,
            onBackground = DeepAegeanInk,
            surface = PureWhiteSurface,
            onSurface = DeepAegeanInk,
            surfaceVariant = SoftSurfaceVariant,
            onSurfaceVariant = MutedSlateText,
            outline = SubtleOutline,
            outlineVariant = SubtleOutlineVariant,
            error = SemanticErrorLight,
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
