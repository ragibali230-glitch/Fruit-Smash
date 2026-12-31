package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ArcadeLightColorScheme = lightColorScheme(
    primary = ArcadeCoral,
    onPrimary = Color.White,
    primaryContainer = ArcadeCoralSoft,
    onPrimaryContainer = ArcadeCoralDark,
    secondary = ArcadeMint,
    onSecondary = Color.White,
    secondaryContainer = ArcadeMintSoft,
    onSecondaryContainer = ArcadeMintDark,
    tertiary = ArcadeSky,
    onTertiary = Color.White,
    tertiaryContainer = ArcadeSkySoft,
    onTertiaryContainer = ArcadeSkyDark,
    error = ArcadeDanger,
    onError = Color.White,
    errorContainer = ArcadeDangerSoft,
    onErrorContainer = ArcadeDanger,
    background = ArcadeCanvasBottom,
    onBackground = ArcadeInk,
    surface = ArcadeSurface,
    onSurface = ArcadeInk,
    surfaceVariant = ArcadeCanvasTop,
    onSurfaceVariant = ArcadeInkMuted,
    outline = ArcadeOutline,
)

private val ArcadeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun FruitSmashTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ArcadeLightColorScheme,
        typography = Typography,
        shapes = ArcadeShapes,
        content = content,
    )
}
