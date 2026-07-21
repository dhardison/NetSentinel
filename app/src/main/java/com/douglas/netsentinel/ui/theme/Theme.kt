package com.douglas.netsentinel.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SentinelGreen = Color(0xFF63E67B)
private val SentinelGreenStrong = Color(0xFF22C55E)
private val SentinelNavy = Color(0xFF06111A)
private val SentinelSurface = Color(0xFF0C1A24)
private val SentinelSurfaceRaised = Color(0xFF132530)
private val SentinelBlue = Color(0xFF42A5F5)

private val NetSentinelDark = darkColorScheme(
    primary = SentinelGreen,
    onPrimary = Color(0xFF00210B),
    primaryContainer = Color(0xFF123D24),
    onPrimaryContainer = Color(0xFF9AF7AC),
    secondary = SentinelBlue,
    onSecondary = Color(0xFF001E2F),
    secondaryContainer = Color(0xFF16384C),
    onSecondaryContainer = Color(0xFFC9E6FF),
    tertiary = Color(0xFF9CCC65),
    background = SentinelNavy,
    onBackground = Color(0xFFE4F2EA),
    surface = SentinelSurface,
    onSurface = Color(0xFFE4F2EA),
    surfaceVariant = SentinelSurfaceRaised,
    onSurfaceVariant = Color(0xFFB9C9C0),
    outline = Color(0xFF52665A),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF6B1C1C),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val NetSentinelLight = lightColorScheme(
    primary = Color(0xFF087A35),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7F4C4),
    onPrimaryContainer = Color(0xFF002109),
    secondary = Color(0xFF12669B),
    secondaryContainer = Color(0xFFCDE8FF),
    background = Color(0xFFF4FBF6),
    surface = Color(0xFFFBFEFC),
    surfaceVariant = Color(0xFFE0ECE4),
    outline = Color(0xFF718076)
)

@Composable
fun NetSentinelTheme(content: @Composable () -> Unit) {
    // Deliberately use the NetSentinel palette rather than Material You dynamic
    // color so the green/navy identity remains consistent across devices.
    val colors = if (isSystemInDarkTheme()) NetSentinelDark else NetSentinelLight
    MaterialTheme(colorScheme = colors, content = content)
}
