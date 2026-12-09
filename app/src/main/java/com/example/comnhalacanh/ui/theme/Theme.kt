package com.example.comnhalacanh.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val BrandLightColors = lightColorScheme(
    primary = BrandTerracotta, onPrimary = BackgroundCream,
    primaryContainer = SurfaceBeige, onPrimaryContainer = TextCocoa,
    inversePrimary = BrandHoney,
    secondary = BrandTangerine, onSecondary = TextCocoa,
    secondaryContainer = SurfaceBeige, onSecondaryContainer = TextCocoa,
    tertiary = BrandHoney, onTertiary = TextCocoa,
    tertiaryContainer = OrganicOlive, onTertiaryContainer = TextCocoa,
    background = BackgroundCream, onBackground = TextCocoa,
    surface = BackgroundCream, onSurface = TextCocoa,
    surfaceVariant = SurfaceBeige, onSurfaceVariant = TextSecondary,
    surfaceTint = BrandTerracotta,
    inverseSurface = TextCocoa, inverseOnSurface = BackgroundCream,
    surfaceBright = BackgroundCream, surfaceDim = SurfaceBeige,
    surfaceContainerLowest = BackgroundCream, surfaceContainerLow = BackgroundCream,
    surfaceContainer = SurfaceBeige, surfaceContainerHigh = SurfaceBeige,
    surfaceContainerHighest = DecorativeOutline,
    outline = TextMutedBrand, outlineVariant = DecorativeOutline,
    error = StatusError, onError = BackgroundCream,
    errorContainer = ErrorContainer, onErrorContainer = TextCocoa,
    scrim = TextCocoa,
)

/** First release: a consistent, deliberately light brand palette on every device. */
@Composable
fun ComNhaLaCanhTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrandLightColors,
        typography = Typography,
        shapes = BrandShapes,
        content = content,
    )
}
