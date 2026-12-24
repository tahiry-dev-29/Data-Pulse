package com.example.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val AlataFontFamily = FontFamily(
    Font(R.font.alata, FontWeight.Normal),
    Font(R.font.alata, FontWeight.Medium),
    Font(R.font.alata, FontWeight.SemiBold),
    Font(R.font.alata, FontWeight.Bold)
)

val InstrumentSansFontFamily = FontFamily(
    Font(R.font.instrument_sans, FontWeight.Normal),
    Font(R.font.instrument_sans, FontWeight.Medium),
    Font(R.font.instrument_sans, FontWeight.SemiBold),
    Font(R.font.instrument_sans, FontWeight.Bold)
)

val SplineSansMonoFontFamily = FontFamily(
    Font(R.font.spline_sans_mono, FontWeight.Normal),
    Font(R.font.spline_sans_mono, FontWeight.Medium),
    Font(R.font.spline_sans_mono, FontWeight.SemiBold),
    Font(R.font.spline_sans_mono, FontWeight.Bold)
)

@Immutable
data class DataPulseMonoStyles(
    val monoLg: TextStyle = TextStyle(
        fontFamily = SplineSansMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum"
    ),
    val monoMd: TextStyle = TextStyle(
        fontFamily = SplineSansMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    val monoSm: TextStyle = TextStyle(
        fontFamily = SplineSansMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    val monoXs: TextStyle = TextStyle(
        fontFamily = SplineSansMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    )
)

@Immutable
data class DataPulseAccents(
    val downloadTeal: Color = Color(0xFF005C55),
    val downloadTint: Color = Color(0xFFE5EEFF),
    val uploadAmber: Color = Color(0xFF904D00),
    val uploadTint: Color = Color(0xFFEFF4FF),
    val success: Color = Color(0xFF15803D),
    val warning: Color = Color(0xFFAE5F05),
    val border: Color = Color(0xFFBDC9C6),
    val dividerSubtle: Color = Color(0xFFD9E5E2),
    val mono: DataPulseMonoStyles = DataPulseMonoStyles()
)

val LocalDataPulseAccents = staticCompositionLocalOf { DataPulseAccents() }

/**
 * Exact Light-only color palette from the DataPulse HTML mockups.
 */
private val DataPulseLightColorScheme = lightColorScheme(
    primary = Color(0xFF005C55),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF0F766E),
    onPrimaryContainer = Color(0xFFA3FAEF),
    secondary = Color(0xFF904D00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFE932C),
    onSecondaryContainer = Color(0xFF663500),
    tertiary = Color(0xFF7F4025),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF9C573A),
    onTertiaryContainer = Color(0xFFFFE5DB),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFF8F9FF),
    onBackground = Color(0xFF0B1C30),
    surface = Color(0xFFF8F9FF),
    onSurface = Color(0xFF0B1C30),
    surfaceVariant = Color(0xFFD9E5E2),
    onSurfaceVariant = Color(0xFF3E4947),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF4FF),
    surfaceContainer = Color(0xFFE5EEFF),
    surfaceContainerHigh = Color(0xFFDCE9FF),
    surfaceContainerHighest = Color(0xFFD3E4FE),
    outline = Color(0xFF6E7977),
    outlineVariant = Color(0xFFBDC9C6),
    inverseSurface = Color(0xFF213145),
    inverseOnSurface = Color(0xFFEAF1FF),
    inversePrimary = Color(0xFF80D5CB)
)

private val DataPulseTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = AlataFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = AlataFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = AlataFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)

private val DataPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/**
 * Light-only Material 3 design system faithfully matching the DataPulse mockups.
 * Uses Alata (display/headlines), Instrument Sans (UI/body), and Spline Sans Mono (tabular metrics).
 */
@Composable
fun DataPulseTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDataPulseAccents provides DataPulseAccents()) {
        MaterialTheme(
            colorScheme = DataPulseLightColorScheme,
            typography = DataPulseTypography,
            shapes = DataPulseShapes,
            content = content
        )
    }
}
