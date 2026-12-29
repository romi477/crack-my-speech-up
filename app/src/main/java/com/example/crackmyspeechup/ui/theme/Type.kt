package com.example.crackmyspeechup.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.crackmyspeechup.R

@OptIn(ExperimentalTextApi::class)
private fun onest(weight: Int) =
    Font(R.font.onest, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val Onest = FontFamily(onest(400), onest(500), onest(600))

private fun style(size: Int, line: Int, weight: Int) =
    TextStyle(fontFamily = Onest, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp)

/** Only the styles the app uses. */
val Typography = Typography(
    headlineSmall = style(26, 36, 500),
    titleLarge = style(20, 25, 500),
    titleMedium = style(16, 22, 600),
    titleSmall = style(14, 20, 600),
    bodyLarge = style(16, 20, 400),
    bodyMedium = style(15, 21, 500),
    bodySmall = style(12, 18, 400),
    labelLarge = style(16, 20, 600),
    labelMedium = style(13, 18, 500),
)
