package com.sortpuzzle.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sortpuzzle.studio.R

/** Colours of the shared "candy button and cream paper" interface. */
object GameColors {
    val Cream = Color(0xFFFFF8E7)
    val CreamDeep = Color(0xFFFBE6BF)
    val PanelEdge = Color(0xFFE0A85C)
    val Ink = Color(0xFF5B3418)
    val InkSoft = Color(0xFF85603F)
    val Green = Color(0xFF4FB83D)
    val Orange = Color(0xFFFF9A1F)
    val Red = Color(0xFFF0554B)
    val Blue = Color(0xFF2FA3E6)
    val Purple = Color(0xFF9462DD)
    val Gold = Color(0xFFFFC928)
    val GoldDeep = Color(0xFFE08E0B)
    val Disabled = Color(0xFFB9AC9A)
    val Scrim = Color(0xB3281508)
}

@OptIn(ExperimentalTextApi::class)
private fun baloo(weight: FontWeight) =
    Font(R.font.baloo2, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Baloo = FontFamily(baloo(FontWeight.Medium), baloo(FontWeight.Bold), baloo(FontWeight.ExtraBold))

private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = Baloo, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val GameTypography = Typography(
    displayMedium = style(50, 54, FontWeight.ExtraBold),
    headlineLarge = style(32, 36, FontWeight.ExtraBold),
    headlineSmall = style(24, 28, FontWeight.ExtraBold),
    titleLarge = style(20, 24, FontWeight.Bold),
    titleMedium = style(17, 21, FontWeight.Bold),
    bodyLarge = style(16, 21, FontWeight.Medium),
    bodyMedium = style(14, 18, FontWeight.Medium),
    labelLarge = style(17, 20, FontWeight.ExtraBold),
    labelMedium = style(13, 16, FontWeight.Bold),
)

private val Scheme = lightColorScheme(
    primary = GameColors.Green,
    onPrimary = Color.White,
    secondary = GameColors.Orange,
    background = GameColors.Cream,
    onBackground = GameColors.Ink,
    surface = GameColors.Cream,
    onSurface = GameColors.Ink,
    error = GameColors.Red,
)

@Composable
fun SortTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Scheme, typography = GameTypography, content = content)
