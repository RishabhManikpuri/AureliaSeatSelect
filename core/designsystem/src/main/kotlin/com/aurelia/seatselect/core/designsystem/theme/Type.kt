package com.aurelia.seatselect.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * One sans family, large and sparse. The FigCraft design uses Avenir Next; Android ships
 * no Avenir, so this uses the system sans at Thin/Light weights. Drop a licensed geometric
 * font (e.g. Jost or Outfit) into res/font and point [Display] at it to match exactly.
 */
private val Display = FontFamily.SansSerif

object AureliaType {
    val Hero = TextStyle(fontFamily = Display, fontWeight = FontWeight.Thin, fontSize = 56.sp, lineHeight = 58.sp, letterSpacing = (-0.02).em)
    val SeatNumber = TextStyle(fontFamily = Display, fontWeight = FontWeight.Thin, fontSize = 64.sp, lineHeight = 64.sp, letterSpacing = (-0.03).em)
    val Title = TextStyle(fontFamily = Display, fontWeight = FontWeight.Thin, fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-0.01).em)
    val Price = TextStyle(fontFamily = Display, fontWeight = FontWeight.Thin, fontSize = 30.sp, lineHeight = 34.sp)
    val PriceSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Light, fontSize = 26.sp, lineHeight = 30.sp)
    val Value = TextStyle(fontFamily = Display, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 22.sp)
    val Body = TextStyle(fontFamily = Display, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp)
    val Button = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 16.sp, letterSpacing = 0.02.em)
    val Small = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.02.em)
    val Eyebrow = TextStyle(fontFamily = Display, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.2.em)
    val Wordmark = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.42.em)
}

val Typography = Typography(bodyLarge = AureliaType.Body)
