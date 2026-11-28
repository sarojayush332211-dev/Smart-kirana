package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KiranaLightColorScheme = lightColorScheme(
    primary = KiranaGreen,
    onPrimary = PureWhite,
    primaryContainer = KiranaGreenLight,
    onPrimaryContainer = KiranaGreenDark,
    secondary = KiranaAmber,
    onSecondary = PureWhite,
    secondaryContainer = KiranaAmberLight,
    onSecondaryContainer = KiranaAmberDark,
    tertiary = KiranaTeal,
    onTertiary = PureWhite,
    tertiaryContainer = KiranaTealLight,
    onTertiaryContainer = InkPrimary,
    background = PureWhite,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = OffWhite,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = OutlineHairline,
    outlineVariant = OutlineHairline,
    error = AlertRed,
    onError = PureWhite,
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRed
)

private val KiranaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SmartKiranaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KiranaLightColorScheme,
        typography = KiranaTypography,
        shapes = KiranaShapes,
        content = content
    )
}
