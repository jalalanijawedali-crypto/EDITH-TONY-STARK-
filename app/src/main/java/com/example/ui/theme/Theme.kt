package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EdithDarkColorScheme = darkColorScheme(
    primary = EdithEmerald,
    onPrimary = EdithVoidBlack,
    primaryContainer = Color(0xFF073B26),
    onPrimaryContainer = EdithEmerald,
    secondary = EdithHoloCyan,
    onSecondary = EdithVoidBlack,
    secondaryContainer = Color(0xFF0A2E46),
    onSecondaryContainer = EdithHoloCyan,
    tertiary = EdithHoloBlue,
    onTertiary = EdithTextPrimary,
    background = EdithVoidBlack,
    onBackground = EdithTextPrimary,
    surface = EdithDarkNavy,
    onSurface = EdithTextPrimary,
    surfaceVariant = EdithPanelSurface,
    onSurfaceVariant = EdithTextSecondary,
    outline = EdithBorderSubtle,
    outlineVariant = EdithBorderCyan,
    error = EdithErrorCoral,
    onError = EdithVoidBlack
)

private val EdithShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class EdithHudTokens(
    val glassPanel: Color = EdithPanelSurface,
    val glassPanelElevated: Color = EdithPanelElevated,
    val greenGlow: Color = EdithEmeraldGlow,
    val cyanGlow: Color = EdithHoloBlueGlow,
    val warning: Color = EdithWarningAmber
)

val LocalEdithHudTokens = staticCompositionLocalOf { EdithHudTokens() }

@Composable
fun EdithTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalEdithHudTokens provides EdithHudTokens()) {
        MaterialTheme(
            colorScheme = EdithDarkColorScheme,
            typography = EdithTypography,
            shapes = EdithShapes,
            content = content
        )
    }
}
