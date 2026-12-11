package dev.nebojsadacevic.weightcaltracker.ui.theme

import dev.nebojsadacevic.weightcaltracker.R
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** A weight of a variable font, with the font's weight axis set to match. */
private fun variable(resource: Int, weight: Int) = Font(
    resource,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Headlines and figures: Space Grotesk (res/font, SIL Open Font License, assets/licenses). */
val Headline = FontFamily(
    variable(R.font.space_grotesk, 400),
    variable(R.font.space_grotesk, 500),
    variable(R.font.space_grotesk, 600),
    variable(R.font.space_grotesk, 700),
)

/** Body text and labels: Inter (res/font, SIL Open Font License, assets/licenses). */
val Body = FontFamily(
    variable(R.font.inter, 400),
    variable(R.font.inter, 500),
    variable(R.font.inter, 600),
    variable(R.font.inter, 700),
)

/** Digits of equal width everywhere, so that figures line up and do not jitter as they change. */
private const val TABULAR = "tnum"

private fun TextStyle.ocean(family: FontFamily) = copy(fontFamily = family, fontFeatureSettings = TABULAR)

private val Default = Typography()

/** Material's type scale in the design's fonts: headlines in [Headline], the rest in [Body]. */
val Typography = Typography(
    displayLarge = Default.displayLarge.ocean(Headline),
    displayMedium = Default.displayMedium.ocean(Headline),
    displaySmall = Default.displaySmall.ocean(Headline),
    headlineLarge = Default.headlineLarge.ocean(Headline),
    headlineMedium = Default.headlineMedium.ocean(Headline),
    headlineSmall = Default.headlineSmall.ocean(Headline),
    titleLarge = Default.titleLarge.ocean(Headline),
    titleMedium = Default.titleMedium.ocean(Body),
    titleSmall = Default.titleSmall.ocean(Body),
    bodyLarge = Default.bodyLarge.ocean(Body),
    bodyMedium = Default.bodyMedium.ocean(Body),
    bodySmall = Default.bodySmall.ocean(Body),
    labelLarge = Default.labelLarge.ocean(Body),
    labelMedium = Default.labelMedium.ocean(Body),
    labelSmall = Default.labelSmall.ocean(Body),
)

/** The design's own sizes, used by the redesigned screens. */
object OceanType {
    /** The big figures: "500" kcal, "98.0" kg. */
    val DisplayHero = TextStyle(
        fontFamily = Headline, fontWeight = FontWeight.Bold, fontSize = 40.sp,
        lineHeight = 42.sp, letterSpacing = (-0.03).em, fontFeatureSettings = TABULAR,
    )

    /** A secondary figure, such as the distance to the goal. */
    val MetricMedium = TextStyle(
        fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 28.sp,
        lineHeight = 31.sp, letterSpacing = (-0.02).em, fontFeatureSettings = TABULAR,
    )

    /** Units next to a big figure, and screen titles. */
    val TitleLarge = TextStyle(
        fontFamily = Headline, fontWeight = FontWeight.SemiBold, fontSize = 24.sp,
        lineHeight = 29.sp, letterSpacing = (-0.02).em, fontFeatureSettings = TABULAR,
    )

    /** Card titles, the date, the snackbar. */
    val LabelMedium = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 14.sp,
        lineHeight = 19.sp, fontFeatureSettings = TABULAR,
    )

    /** Averages, footers, pills, tab names. */
    val LabelSmall = TextStyle(
        fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 12.sp,
        lineHeight = 16.sp, fontFeatureSettings = TABULAR,
    )
}
