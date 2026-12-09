package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

object DreadColors {
    val OceanBlue = Color(0xFF3498DB)
    val SlateDark = Color(0xFF2C3E50)
    val SlateMid = Color(0xFF34495E)
    val SlateDeep = Color(0xFF17232F)
    val MapOcean = Color(0xFF1A252F)
    val Gold = Color(0xFFF1C40F)
    val GoldDark = Color(0xFFB7950B)
    val Emerald = Color(0xFF2ECC71)
    val EmeraldBtn = Color(0xFF27AE60)
    val EmeraldEquipped = Color(0xFF1E8449)
    val Crimson = Color(0xFFE74C3C)
    val CrimsonDark = Color(0xFFC0392B)
    val Orange = Color(0xFFE67E22)
    val OrangeBtn = Color(0xFFD35400)
    val Amber = Color(0xFFF39C12)
    val PurplePort = Color(0xFF8E44AD)
    val PurpleLight = Color(0xFFBB8FCE)
    val PurpleBtn = Color(0xFF6C3483)
    val SilverText = Color(0xFFBDC3C7)
    val LightText = Color(0xFFECF0F1)
    val WoodTop = Color(0xFF6E411D)
    val WoodMid = Color(0xFF542F12)
    val WoodBottom = Color(0xFF3F210A)
    val WoodBorder = Color(0xFF3B1E08)
    val Parchment = Color(0xFFF8C471)
    val LoadSeaBg = Color(0xFF0B1A2B)
    val LoadSeaTop = Color(0xFF1B4A6B)
}

private val DreadColorScheme = darkColorScheme(
    primary = DreadColors.Gold,
    onPrimary = Color.Black,
    secondary = DreadColors.EmeraldBtn,
    onSecondary = Color.White,
    tertiary = DreadColors.PurplePort,
    background = DreadColors.SlateDark,
    onBackground = Color.White,
    surface = DreadColors.SlateMid,
    onSurface = Color.White,
    error = DreadColors.Crimson,
    onError = Color.White
)

val DreadTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp
    ),
    titleMedium = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp
    )
)

@Composable
fun DreadwaterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DreadColorScheme,
        typography = DreadTypography,
        content = content
    )
}
