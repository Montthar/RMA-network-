package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RmaDarkColorScheme = darkColorScheme(
    primary = RmaCyberBlue,
    onPrimary = RmaVoidBlack,
    primaryContainer = RmaDeepBlue,
    onPrimaryContainer = RmaTextPrimary,
    secondary = RmaNeonPurple,
    onSecondary = RmaVoidBlack,
    secondaryContainer = RmaDeepPurple,
    onSecondaryContainer = RmaTextPrimary,
    tertiary = RmaOnlineGreen,
    onTertiary = RmaVoidBlack,
    tertiaryContainer = RmaOnlineContainer,
    onTertiaryContainer = RmaTextPrimary,
    background = RmaVoidBlack,
    onBackground = RmaTextPrimary,
    surface = RmaSurfaceDark,
    onSurface = RmaTextPrimary,
    surfaceVariant = RmaSurfaceElevated,
    onSurfaceVariant = RmaTextSecondary,
    surfaceContainerLowest = RmaVoidBlack,
    surfaceContainerLow = RmaSurfaceDark,
    surfaceContainer = RmaSurfaceElevated,
    surfaceContainerHigh = RmaSurfaceHigh,
    surfaceContainerHighest = RmaOutlineSubtle,
    outline = RmaOutline,
    outlineVariant = RmaOutlineSubtle,
    error = RmaAlertRed,
    onError = RmaVoidBlack,
    errorContainer = RmaAlertContainer,
    onErrorContainer = RmaTextPrimary
)

val RmaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RmaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RmaDarkColorScheme,
        typography = RmaTypography,
        shapes = RmaShapes,
        content = content
    )
}
