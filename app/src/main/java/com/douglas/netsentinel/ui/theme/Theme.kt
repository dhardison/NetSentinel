package com.douglas.netsentinel.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val NetSentinelDark = darkColorScheme(
    primary = Color(0xFF6DDB8A),
    onPrimary = Color(0xFF003917),
    primaryContainer = Color(0xFF005226),
    onPrimaryContainer = Color(0xFF91F7A9),
    secondary = Color(0xFF64B5F6),
    secondaryContainer = Color(0xFF123B59),
    background = Color(0xFF07121B),
    surface = Color(0xFF0D1B25),
    surfaceVariant = Color(0xFF1A2A35),
    error = Color(0xFFFFB4AB)
)

private val NetSentinelLight = lightColorScheme(
    primary = Color(0xFF006D32),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF8CF6A6),
    secondary = Color(0xFF1565C0),
    secondaryContainer = Color(0xFFD4E5FF)
)

@Composable
fun NetSentinelTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !dark -> dynamicLightColorScheme(context)
        dark -> NetSentinelDark
        else -> NetSentinelLight
    }
    MaterialTheme(colorScheme = colors, content = content)
}
