package com.douglas.netsentinel.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.douglas.netsentinel.R

// Oxanium is the "data voice": scores, addresses, timings, and clocks —
// fixed-width digits keep columns stable without a monospace look.
val DataFont = FontFamily(
    Font(R.font.oxanium_regular, FontWeight.Normal),
    Font(R.font.oxanium_semibold, FontWeight.SemiBold),
    Font(R.font.oxanium_bold, FontWeight.Bold)
)

// NetSentinel brand palette — deep navy surfaces, signal green primary, link blue accent.
val SignalGreen = Color(0xFF3DDC84)
val OnSignalGreen = Color(0xFF04270F)
val LinkBlue = Color(0xFF3E8BFF)
val WarnAmber = Color(0xFFF5A623)
val AlertRed = Color(0xFFEF5350)
val NightBackground = Color(0xFF050D17)
val NightSurface = Color(0xFF0B1622)
val NightSurfaceHigh = Color(0xFF122334)
val NightOutline = Color(0xFF1E3248)
val TextPrimary = Color(0xFFE8F1F8)
val TextSecondary = Color(0xFF8CA3B8)

private val NetSentinelDark = darkColorScheme(
    primary = SignalGreen,
    onPrimary = OnSignalGreen,
    primaryContainer = Color(0xFF0E3B22),
    onPrimaryContainer = Color(0xFF91F7A9),
    secondary = LinkBlue,
    onSecondary = Color(0xFF04182E),
    secondaryContainer = Color(0xFF12304F),
    onSecondaryContainer = Color(0xFFBBD8FF),
    tertiary = WarnAmber,
    onTertiary = Color(0xFF2B1D00),
    tertiaryContainer = Color(0xFF3D2E08),
    onTertiaryContainer = Color(0xFFFFDFA0),
    background = NightBackground,
    onBackground = TextPrimary,
    surface = NightSurface,
    onSurface = TextPrimary,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerLow = Color(0xFF081220),
    outline = NightOutline,
    outlineVariant = NightOutline,
    error = AlertRed,
    onError = Color(0xFF330A08),
    errorContainer = Color(0xFF4A1210),
    onErrorContainer = Color(0xFFFFB4AB)
)

// The NetSentinel interface is dark by design, matching the ops-dashboard mockup.
@Composable
fun NetSentinelTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NetSentinelDark, content = content)
}
