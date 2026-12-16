package dev.nebojsadacevic.weightcaltracker.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The colours of the "Deep Ocean" design (ui_implementation_spec_coding_agent.md). Dark only:
 * deep navy surfaces that step up in tone, hairline borders instead of shadows, and one cobalt
 * card that stands out on Today.
 */
object Ocean {
    /** The screen background. Never pure black, which makes light text bleed on OLED screens. */
    val Abyss = Color(0xFF060D1A)

    /** Cards, the settings button and the bottom navigation. */
    val Surface = Color(0xFF0D192B)

    /** Raised parts: the date pill, the goal card, pills on dark cards. */
    val Elevated = Color(0xFF13233C)

    /** Hairline borders and dividers on dark surfaces. */
    val Border = Color(0xFF1E3557)

    /** The Calories card, the selected tab, and the Save and Add buttons. */
    val Cobalt = Color(0xFF1D4ED8)

    /** The progress track and divider on the Calories card. */
    val CobaltSoft = Color(0xFF3B82F6)

    /** Tinted pill backgrounds, such as the trend and the goal's pace. */
    val CyanSoft = Color(0xFF163459)

    /** Card titles and icons on dark cards, the sparkline, the trend. */
    val Sky = Color(0xFF38BDF8)

    /** Secondary text and units on the Calories card. */
    val SkySoft = Color(0xFFDBEAFE)

    /** The main text and big figures. */
    val Ice = Color(0xFFF0F6FF)

    /** Quieter text: units, details, unselected tabs. */
    val Mist = Color(0xFF93AECA)

    /** Past the daily target: the second, red fill of the Calories card's ring. */
    val Over = Color(0xFFF43F5E)

    /** Bad news as text and in pills on dark: off pace, over the calorie target. */
    val Rose = Color(0xFFFB7185)

    /** The background of a rose pill. */
    val RoseSoft = Color(0xFF3B1526)

    /** Good news and the estimated burn on Calculators, and the reverse diet. */
    val Emerald = Color(0xFF34D399)

    /** The background of an emerald pill. */
    val EmeraldSoft = Color(0xFF0E3328)
}
