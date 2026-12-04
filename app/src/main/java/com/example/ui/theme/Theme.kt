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

private val DarkColorScheme = darkColorScheme(
    primary = SoftMint,
    onPrimary = DeepEvergreen,
    primaryContainer = ForestGreen,
    onPrimaryContainer = MintContainer,
    secondary = WarmGold,
    onSecondary = Color(0xFF261A00),
    secondaryContainer = DeepBronzeGold,
    onSecondaryContainer = HarvestGoldContainer,
    tertiary = LeafGreen,
    onTertiary = Color.White,
    background = DarkBg,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA8BDB1),
    outline = DarkOutline,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = Color.White,
    primaryContainer = MintContainer,
    onPrimaryContainer = DeepEvergreen,
    secondary = BurnishedGold,
    onSecondary = Color.White,
    secondaryContainer = HarvestGoldContainer,
    onSecondaryContainer = DarkGoldText,
    tertiary = EmeraldMeadow,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6F4EA),
    onTertiaryContainer = DeepEvergreen,
    background = IvoryBackground,
    onBackground = InkForest,
    surface = SurfaceWhite,
    onSurface = InkForest,
    surfaceVariant = SoftSageVariant,
    onSurfaceVariant = MutedSageText,
    outline = OutlineSage,
    error = LossRed,
    onError = Color.White,
    errorContainer = LossRedContainer,
    onErrorContainer = Color(0xFF410002)
)

val FarmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun IsmailFarmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isBengali: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildAppTypography(isBengali),
        shapes = FarmShapes,
        content = content
    )
}
