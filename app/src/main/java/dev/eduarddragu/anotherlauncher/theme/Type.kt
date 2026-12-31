package dev.eduarddragu.anotherlauncher.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.eduarddragu.anotherlauncher.R

// Bundled as variable fonts (SIL OFL 1.1, licenses in assets/licenses).
// Variation settings on resource fonts are still marked experimental.
@OptIn(ExperimentalTextApi::class)
private fun variable(resource: Int, weight: FontWeight) = Font(resource, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

// Titles and numbers. The siblings use Cormorant Garamond here; its figures don't hold up at a clock's size.
private val Outfit = FontFamily(variable(R.font.outfit, FontWeight.Normal), variable(R.font.outfit, FontWeight.Medium))
private val DmSans = FontFamily(variable(R.font.dm_sans, FontWeight.Normal), variable(R.font.dm_sans, FontWeight.Medium))
private val GeistMono = FontFamily(variable(R.font.geist_mono, FontWeight.Medium))

/** Light text on dark looks bolder than the same text the other way round, so titles are a step thinner at night. */
fun typography(dark: Boolean): Typography {
  val title = TextStyle(fontFamily = Outfit, fontWeight = if (dark) FontWeight.Normal else FontWeight.Medium)
  return Typography(
    displayLarge = title.copy(fontSize = 56.sp, lineHeight = 56.sp, letterSpacing = (-2).sp),
    displaySmall = title.copy(fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.9).sp),
    titleLarge = title.copy(fontSize = 21.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = title.copy(fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = DmSans, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = DmSans, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = DmSans, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = DmSans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.28.sp),
    labelMedium = TextStyle(fontFamily = GeistMono, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 1.6.sp),
  )
}
