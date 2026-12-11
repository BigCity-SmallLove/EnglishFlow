package com.englishflow.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val BrandEmerald = Color(0xFF0F6E5D)
val BrandEmeraldDark = Color(0xFF55C6AE)
val BrandSageContainer = Color(0xFFD5EFE8)
val BrandAmberAccent = Color(0xFFD97706)
val BrandIndigoAccent = Color(0xFF3B5BDB)

val LightColorScheme = lightColorScheme(
    primary = BrandEmerald,
    onPrimary = Color.White,
    primaryContainer = BrandSageContainer,
    onPrimaryContainer = Color(0xFF052E26),
    secondary = Color(0xFF3E6259),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3ECE9),
    onSecondaryContainer = Color(0xFF172C27),
    tertiary = BrandAmberAccent,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF161D1B),
    surface = Color.White,
    onSurface = Color(0xFF161D1B),
    surfaceVariant = Color(0xFFEAEFED),
    onSurfaceVariant = Color(0xFF495653),
    outline = Color(0xFFCBD4D1),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

val DarkColorScheme = darkColorScheme(
    primary = BrandEmeraldDark,
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF0A4D41),
    onPrimaryContainer = Color(0xFFD5EFE8),
    secondary = Color(0xFFA8C5BD),
    onSecondary = Color(0xFF1A332D),
    secondaryContainer = Color(0xFF283D38),
    onSecondaryContainer = Color(0xFFD7E6E1),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF5C3A06),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF101514),
    onBackground = Color(0xFFE3EAE8),
    surface = Color(0xFF161D1B),
    onSurface = Color(0xFFE3EAE8),
    surfaceVariant = Color(0xFF232C29),
    onSurfaceVariant = Color(0xFFAEB9B6),
    outline = Color(0xFF3A4643),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)
