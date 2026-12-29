package com.sonora.hifi.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ObsidianVoid = Color(0xFF0B0B0D)
val ObsidianBase = Color(0xFF101013)
val ObsidianCard = Color(0xFF17171B)
val ObsidianCardHigh = Color(0xFF1E1E24)
val Hairline = Color(0x14F2EFE9)
val HairlineStrong = Color(0x24F2EFE9)

val Alabaster = Color(0xFFF2EFE9)
val Pewter = Color(0xFFA9A59D)
val Ash = Color(0xFF706D66)

val Champagne = Color(0xFFD6A360)
val ChampagneSoft = Color(0x26D6A360)
val ChampagneHover = Color(0xFFE2B578)
val StatusOk = Color(0xFF68A882)
val StatusWarn = Color(0xFFD88F4C)
val StatusErr = Color(0xFFD1685F)
val DriveGreen = Color(0xFF6AA98C)
val TelegramBlue = Color(0xFF6CA4CC)

private val SonoraColorScheme = darkColorScheme(
    primary = Champagne,
    onPrimary = Color(0xFF12100C),
    secondary = Alabaster,
    onSecondary = Color(0xFF12100C),
    background = ObsidianBase,
    onBackground = Alabaster,
    surface = ObsidianCard,
    onSurface = Alabaster,
    surfaceVariant = ObsidianCardHigh,
    onSurfaceVariant = Pewter,
    outline = HairlineStrong,
    error = StatusErr
)

private val SonoraTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 35.sp,
        color = Alabaster
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        color = Alabaster
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = Alabaster
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = Pewter
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.6.sp,
        color = Pewter
    )
)

@Composable
fun SonoraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SonoraColorScheme,
        typography = SonoraTypography,
        content = content
    )
}
