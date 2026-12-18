package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val FreshCartLightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnForestPrimary,
    primaryContainer = SageContainer,
    onPrimaryContainer = OnSageContainer,
    secondary = CitrusSecondary,
    onSecondary = OnCitrusSecondary,
    secondaryContainer = ApricotContainer,
    onSecondaryContainer = OnApricotContainer,
    tertiary = HerbTertiary,
    onTertiary = OnHerbTertiary,
    tertiaryContainer = MintMistContainer,
    onTertiaryContainer = OnMintMistContainer,
    background = CreamBackground,
    onBackground = EspressoOnBackground,
    surface = PaperSurface,
    onSurface = EspressoOnBackground,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = SlateOnSurfaceVariant,
    surfaceContainerLowest = SurfaceContainerLowest,
    surfaceContainerLow = SurfaceContainerLow,
    surfaceContainer = SurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    surfaceContainerHighest = SurfaceContainerHighest,
    outline = HairlineOutline,
    outlineVariant = HairlineOutlineVariant,
    error = BerryError,
    onError = OnBerryError,
    errorContainer = BerryErrorContainer,
    onErrorContainer = OnBerryErrorContainer,
)

private val FreshCartDarkColorScheme = darkColorScheme(
    primary = DarkMintPrimary,
    onPrimary = DarkOnMintPrimary,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = DarkOnForestContainer,
    secondary = DarkPeachSecondary,
    onSecondary = DarkOnPeachSecondary,
    secondaryContainer = DarkTerracottaContainer,
    onSecondaryContainer = DarkOnTerracottaContainer,
    tertiary = DarkSageTertiary,
    onTertiary = DarkOnSageTertiary,
    tertiaryContainer = DarkMossContainer,
    onTertiaryContainer = DarkOnMossContainer,
    background = DarkCharcoalBackground,
    onBackground = DarkOnCharcoal,
    surface = DarkCharcoalBackground,
    onSurface = DarkOnCharcoal,
    surfaceVariant = DarkSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkCharcoalBackground,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = BerryErrorContainer,
    onError = OnBerryErrorContainer,
    errorContainer = BerryError,
    onErrorContainer = OnBerryError,
)

val FreshCartShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FreshCartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FreshCartDarkColorScheme
        else -> FreshCartLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FreshCartTypography,
        shapes = FreshCartShapes,
        content = content,
    )
}
