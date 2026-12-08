package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BoardLogDarkColorScheme =
  darkColorScheme(
    primary = AmberGold,
    onPrimary = OnAmber,
    primaryContainer = AmberContainer,
    onPrimaryContainer = OnAmberContainer,
    secondary = EmeraldSync,
    onSecondary = OnEmerald,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = OnEmeraldContainer,
    tertiary = CoralRivalry,
    onTertiary = OnCoral,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = OnCoralContainer,
    background = ObsidianBg,
    onBackground = TextWarmWhite,
    surface = SlateSurface,
    onSurface = TextWarmWhite,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSlateMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    surfaceContainerHighest = SlateSurfaceHighest,
    outline = OutlineSubtle,
    outlineVariant = OutlineSubtle,
    error = CoralRivalry,
    onError = OnCoral,
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer,
  )

val BoardLogShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun BoardLogTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = BoardLogDarkColorScheme,
    typography = BoardLogTypography,
    shapes = BoardLogShapes,
    content = content,
  )
}
