package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.R
import org.junit.Assert.assertEquals
import org.junit.Test

/** The texts in strings.xml come out as the screens need them. */
class StringsTest {
    @Test
    fun textIsReadAsAndroidReadsIt() {
        // Outside quotes, spaces collapse and are dropped at the ends.
        assertEquals("a b", TestStrings.asAndroidReadsIt("  a   \n  b  "))
        // In quotes they are kept, and the quotes go.
        assertEquals("a   b", TestStrings.asAndroidReadsIt("\"a   b\""))
        assertEquals("Today's", TestStrings.asAndroidReadsIt("Today\\'s"))
    }

    @Test
    fun apostrophesAndPercentSignsComeOutRight() {
        assertEquals("Today's weigh-ins", uiText(R.string.todays_weigh_ins).en())
        assertEquals("40 %", uiText(R.string.percent_value, 40).en())
        assertEquals("%", uiText(R.string.unit_percent).en())
        assertEquals("18,0% bf", uiText(R.string.body_fat_value, "18,0").en())
    }
}
