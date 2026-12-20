package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DakBondhuLightColorScheme = lightColorScheme(
    primary = PostalCrimson,
    onPrimary = CrispIvory,
    primaryContainer = AntiqueBrassSoft,
    onPrimaryContainer = SepiaInk,
    secondary = AirmailIndigo,
    onSecondary = CrispIvory,
    secondaryContainer = AirmailIndigoSoft,
    onSecondaryContainer = AirmailIndigo,
    tertiary = HeritagePostGreen,
    onTertiary = CrispIvory,
    tertiaryContainer = HeritagePostGreenSoft,
    onTertiaryContainer = SepiaInk,
    background = PostcardPaper,
    onBackground = SepiaInk,
    surface = CrispIvory,
    onSurface = SepiaInk,
    surfaceVariant = KraftTan,
    onSurfaceVariant = FadedInk,
    outline = VintageBorder,
    outlineVariant = LedgerRule,
    error = PostalCrimson,
    onError = CrispIvory,
    errorContainer = PostalCrimsonSoft,
    onErrorContainer = SepiaInk
)

// Slightly crisper corners reminiscent of die-cut vintage postcards & stamps
val DakBondhuShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun DakBondhuTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DakBondhuLightColorScheme,
        typography = DakBondhuTypography,
        shapes = DakBondhuShapes,
        content = content
    )
}
