package com.fulfillment.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object FulfillmentColors {
    val Background = Color(0xFF0B1210)
    val Surface = Color(0xFF131E1B)
    val SurfaceElevated = Color(0xFF1B2B26)
    val Outline = Color(0xFF283E37)

    val MintPrimary = Color(0xFF2EE59D)
    val MintSoft = Color(0xFF1A4636)
    val TextPrimary = Color(0xFFF2F7F5)
    val TextSecondary = Color(0xFF9CB2AA)

    val AmberWarning = Color(0xFFF5B841)
    val CoralAlert = Color(0xFFFF6B6B)
    val SkyInfo = Color(0xFF56CCF2)
}

private val DarkScheme = darkColorScheme(
    primary = FulfillmentColors.MintPrimary,
    onPrimary = FulfillmentColors.Background,
    primaryContainer = FulfillmentColors.MintSoft,
    onPrimaryContainer = FulfillmentColors.MintPrimary,
    secondary = FulfillmentColors.SkyInfo,
    onSecondary = FulfillmentColors.Background,
    background = FulfillmentColors.Background,
    onBackground = FulfillmentColors.TextPrimary,
    surface = FulfillmentColors.Surface,
    onSurface = FulfillmentColors.TextPrimary,
    surfaceVariant = FulfillmentColors.SurfaceElevated,
    onSurfaceVariant = FulfillmentColors.TextSecondary,
    outline = FulfillmentColors.Outline,
    error = FulfillmentColors.CoralAlert
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun FulfillmentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = AppTypography,
        content = content
    )
}
