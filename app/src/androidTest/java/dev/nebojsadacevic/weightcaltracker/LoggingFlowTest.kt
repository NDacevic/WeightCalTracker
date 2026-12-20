package dev.nebojsadacevic.weightcaltracker

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click as tap
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_BURN_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.DEFAULT_CALORIE_WEEKS
import dev.nebojsadacevic.weightcaltracker.domain.DietBreakSettings
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.math.abs
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Logs, edits and deletes entries through the real screens and database.
 *
 * Runs in the separate ".uitest" app, which Gradle removes afterwards.
 */
class LoggingFlowTest {
    @get:Rule
    val app = createAndroidComposeRule<MainActivity>()

    /** Every test starts without entries. */
    @Before
    fun clearEntries() {
        val application = app.activity.application as WeightCalApplication
        check(application.packageName.endsWith(".uitest")) {
            "Refusing to delete the entries of the real app"
        }
        runBlocking {
            val repository = application.entries
            repository.allWeighIns().forEach { repository.deleteWeighIn(it.id) }
            repository.allCalorieEntries().forEach { repository.deleteCalorieEntry(it.id) }
            repository.snapshot().foods.forEach { repository.deleteFood(it.id) }
            application.goals.replaceAll(emptyList())
            // The settings are remembered between runs, so every test starts from the defaults.
            application.settings.setSmoothing(7)
            application.settings.setPrediction(14)
            application.settings.setWeighting(0)
            application.settings.setAutoAdjustTarget(false)
            application.settings.setBurnWeeks(DEFAULT_BURN_WEEKS)
            application.settings.setCalorieTarget(null)
            application.settings.setCalorieWeeks(DEFAULT_CALORIE_WEEKS)
            application.settings.setReverseDiet(null)
            application.settings.updateDietBreak { DietBreakSettings() }
        }
    }

    /**
     * Waits for a node. A tappable card reads out as one node, so what is inside it is only
     * found by its own tag in the [unmerged] tree.
     */
    private fun waitFor(matcher: SemanticsMatcher, unmerged: Boolean = false) {
        app.waitUntil(timeoutMillis = 10_000) {
            app.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** The editor fades out, so it is still there for a moment after it closes. */
    private fun waitForNoText(text: String) = app.waitUntil(timeoutMillis = 10_000) {
        app.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isEmpty()
    }

    private fun waitForText(text: String) = waitFor(hasText(text, substring = true))

    private fun click(matcher: SemanticsMatcher) {
        waitFor(matcher)
        val node = app.onAllNodes(matcher).onLast()
        // Something further down a scrolling screen can be below its visible part, where a
        // tap at its centre would miss, so it is scrolled into view first.
        if (hasAnyAncestor(hasScrollAction()).matches(node.fetchSemanticsNode())) node.performScrollTo()
        node.performClick()
    }

    private fun press(keys: String) {
        // The keypad is hidden while the system keyboard is still closing.
        waitFor(hasTestTag("key 0"))
        keys.forEach { app.onNodeWithTag("key $it").performClick() }
    }

    private fun save() = app.onNodeWithTag("save button").performClick()

    /**
     * Types a note with the system keyboard. While the keyboard opens, the keypad gives way to
     * it and the Save button slides up, and a tap during the slide can miss. So this waits
     * until the keypad is gone and the Save button has stopped moving.
     */
    private fun typeNote(text: String) {
        waitFor(hasSetTextAction())
        app.onNode(hasSetTextAction()).performTextInput(text)
        app.waitUntil(timeoutMillis = 10_000) {
            app.onAllNodes(hasTestTag("key 0")).fetchSemanticsNodes().isEmpty()
        }
        waitUntilStill(hasTestTag("save button"))
    }

    /** Waits until the node has kept the same place for a moment. */
    private fun waitUntilStill(matcher: SemanticsMatcher) {
        var last: Rect? = null
        var since = 0L
        app.waitUntil(timeoutMillis = 10_000) {
            val bounds = app.onNode(matcher).fetchSemanticsNode().boundsInRoot
            val now = SystemClock.uptimeMillis()
            if (bounds != last) {
                last = bounds
                since = now
            }
            now - since >= 300
        }
    }

    /** Saves a picture of this app's screen if the test runner collects output files. */
    private fun screenshot(name: String) {
        val folder = InstrumentationRegistry.getArguments()
            .getString("additionalTestOutputDir") ?: return
        app.waitForIdle()
        val image = app.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        File(folder, "$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun logEditAndDelete() {
        waitFor(hasContentDescription("Not logged today"))
        screenshot("1-today-empty")

        // Weight
        click(hasTestTag("weight card"))
        waitForText("New weigh-in")
        press("95,4")
        screenshot("2-weight-editor")
        save()
        waitForText("95,4 kg")
        waitForText("Saved 95,4 kg")

        // The count opens the list, where a row opens a weigh-in for editing
        click(hasText("1 weigh-in"))
        waitForText("Avg: 95,4 kg")
        click(hasText("95,4 kg") and hasClickAction())
        waitForText("Edit weigh-in")
        click(hasContentDescription("Close without saving"))
        click(hasContentDescription("Back"))

        // An empty day goes straight to a new entry, typed as a calculation
        click(hasTestTag("calories card"))
        waitForText("New calorie entry")
        press("450+620")
        waitForText("= 1070 kcal")
        screenshot("3-calorie-editor")
        save()
        waitForText("Saved 1070 kcal")

        // The count opens the day's list, where more is added
        click(hasText("1 entry"))
        click(hasText("Add entry"))
        press("350")
        save()
        waitForText("1420 kcal")
        screenshot("4-calorie-day")
        click(hasText("450+620"))
        waitForText("Edit calorie entry")
        click(hasContentDescription("Close without saving"))
        click(hasContentDescription("Back"))
        waitForText("1420 kcal")
        screenshot("4-today-logged")

        // History, then delete and undo
        openHistory()
        waitForText("1420 kcal")
        screenshot("5-history")
        click(hasText("1420 kcal"))
        waitForText("Add entry")
        click(hasContentDescription("Back"))
        click(hasText("95,4 kg"))
        waitForText("Edit weigh-in")
        screenshot("6-weight-edit")
        click(hasText("Delete") and hasClickAction())
        waitForText("+ kg")
        click(hasText("Undo"))
        waitForText("95,4 kg")
    }

    @Test
    fun settingsOffersImportAndBackup() {
        click(hasContentDescription("Settings"))
        waitForText("Import from Libra")
        waitForText("Export backup")
        waitForText("Restore backup")
        // The daily backup is off until a folder is chosen (PLAN 7.3).
        waitFor(hasTestTag("choose backup folder"))
        screenshot("11-settings")
        click(hasContentDescription("Back"))
        waitFor(hasContentDescription("Not logged today"))
    }

    @Test
    fun calorieEntriesWithMealNotes() {
        click(hasTestTag("calories card"))
        press("500")
        typeNote("Porridge")
        screenshot("10-calorie-note")
        save()
        waitForText("Saved 500 kcal")

        click(hasText("1 entry"))
        click(hasText("Porridge"))
        waitForText("Edit calorie entry")
        // = turns the calculation into its result before saving
        press("600+50")
        waitForText("= 650 kcal")
        press("=")
        waitForNoText("= 650 kcal")
        save()
        waitForText("Saved 650 kcal")

        click(hasText("Porridge"))
        click(hasText("Delete") and hasClickAction())
        waitForText("No calories logged on this day")
        click(hasText("Undo"))
        waitForText("Porridge")
    }

    @Test
    fun aDayMarkedAsAGuessMarksItsEntriesAndTheNextOne() {
        click(hasTestTag("calories card"))
        press("2500")
        save()
        waitForText("Saved 2500 kcal")
        click(hasText("1 entry"))
        waitFor(hasTestTag("day guess") and isOff())

        click(hasTestTag("day guess"))
        waitFor(hasTestTag("day guess") and isOn())
        // The total and the entry both show the calories as a guess
        waitForText("~2500 kcal")
        app.onAllNodes(hasText("~2500 kcal")).assertCountEquals(2)
        screenshot("19-guessed-day")

        // A new entry on the marked day starts as a guess; unmarking it unmarks the day.
        click(hasText("Add entry"))
        waitFor(hasTestTag("entry guess") and isOn())
        click(hasTestTag("entry guess"))
        waitFor(hasTestTag("entry guess") and isOff())
        press("300")
        save()
        waitForText("Saved 300 kcal")
        waitFor(hasTestTag("day guess") and isOff())
        // The first entry keeps its mark, so the day's total is still a guess
        waitForText("~2800 kcal")
        app.onAllNodes(hasText("~2500 kcal")).assertCountEquals(1)
        waitForText("300 kcal")
    }

    @Test
    fun optionalValuesPickersAndWarnings() {
        click(hasTestTag("weight card"))
        press("95")

        // Date and time pickers open and close
        app.onAllNodes(hasText("Today") and hasClickAction()).onLast().performClick()
        waitForText("Cancel")
        screenshot("7-date-picker")
        click(hasText("Cancel"))
        click(hasText(":", substring = true) and hasClickAction())
        waitForText("Cancel")
        click(hasText("Cancel"))

        // Body fat sits beside the weight from the start; its × appears once something is typed
        app.onAllNodes(hasContentDescription("Remove body fat")).assertCountEquals(0)
        click(hasText("Body fat"))
        press("12,5")
        app.onNode(hasContentDescription("Remove body fat")).assertIsDisplayed()
        app.onAllNodes(hasContentDescription("Clear note")).assertCountEquals(0)
        typeNote("Salty dinner")
        // With a note, an × clears it
        app.onNode(hasContentDescription("Clear note")).assertIsDisplayed()
        screenshot("8-weight-with-extras")
        save()

        // Body fat and note are shown in the list of weigh-ins
        click(hasText("1 weigh-in"))
        waitForText("12,5% bf")
        waitForText("Salty dinner")

        // A likely typo asks before saving
        click(hasText("Add weigh-in"))
        press("59")
        save()
        waitForText("Unusual weight")
        click(hasText("Correct it"))
        click(hasContentDescription("Close without saving"))
        click(hasContentDescription("Back"))

        openHistory()
        waitForText("Salty dinner")
        screenshot("9-history-details")
        click(hasContentDescription("Jump to month"))
        waitForText("Jump to month")
        // Month names are written in the language the app's text sets (R.string.date_locale).
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locale = Locale.forLanguageTag(context.getString(R.string.date_locale))
        click(hasText(LocalDate.now().format(DateTimeFormatter.ofPattern("MMM", locale))))
        waitForText("Salty dinner")
    }

    /** The (i) sits at the right edge of the card, inside its 20 dp padding, on the title's line. */
    private fun assertInfoInCorner(card: String, description: String) {
        waitFor(hasContentDescription(description))
        val cardBounds = app.onNodeWithTag(card).fetchSemanticsNode().boundsInRoot
        val info = app.onNode(hasContentDescription(description)).fetchSemanticsNode().boundsInRoot
        val padding = with(app.density) { 20.dp.toPx() }
        val slack = with(app.density) { 3.dp.toPx() }
        assertEquals(cardBounds.right - padding, info.right, slack)
        assertEquals(cardBounds.top + padding, info.top, slack)
    }

    /** The summary sits on the same line as the card's title, not below it. */
    private fun assertOnTitleLine(card: String, title: String, summary: String) {
        fun centreY(text: String) = app.onNode(
            hasText(text, substring = true) and hasAnyAncestor(hasTestTag(card)),
            useUnmergedTree = true,
        ).fetchSemanticsNode().boundsInRoot.center.y
        assertTrue(abs(centreY(title) - centreY(summary)) < 20f)
    }

    private fun seedWeights(vararg gramsByDaysAgo: Pair<Int, Int>) = runBlocking {
        val repository = (app.activity.application as WeightCalApplication).entries
        gramsByDaysAgo.forEach { (daysAgo, grams) ->
            repository.saveWeighIn(
                WeighIn(measuredAt = LocalDate.now().minusDays(daysAgo.toLong()).atTime(7, 0), grams = grams),
            )
        }
    }

    private fun seedCalories(vararg kcalByDaysAgo: Pair<Int, Int>) = runBlocking {
        val repository = (app.activity.application as WeightCalApplication).entries
        kcalByDaysAgo.forEach { (daysAgo, kcal) ->
            repository.saveCalorieEntry(
                CalorieEntry(date = LocalDate.now().minusDays(daysAgo.toLong()), kcal = kcal, expression = "$kcal"),
            )
        }
    }

    @Test
    fun calorieCardShowsTheAverageOfLoggedDays() {
        // Nothing logged: no average yet
        waitFor(hasContentDescription("Not logged today"))
        app.onAllNodes(hasText("Avg", substring = true)).assertCountEquals(0)

        // A fasting day (0) counts; the day in between has no entry and does not
        seedCalories(1 to 1000, 2 to 0, 4 to 2000)
        waitForText("Avg 1000")
        assertOnTitleLine("calories card", "Calories", "Avg 1000")

        // The first figure leaves today out, however much is logged; the second has it in
        click(hasTestTag("calories card"))
        press("5000")
        save()
        waitForText("Saved 5000 kcal")
        waitForText("Avg 1000 \u2192 2000")
    }

    @Test
    fun weightCardShowsAFallingTrend() {
        seedWeights(3 to 92_000, 2 to 91_000, 1 to 90_000)
        waitForText("\u22121,0 kg (2 days)")
        waitFor(hasContentDescription("Falling"))
        assertOnTitleLine("weight card", "Weight", "\u22121,0 kg (2 days)")
    }

    @Test
    fun weightCardShowsARisingTrend() {
        seedWeights(2 to 90_000, 1 to 91_000)
        waitForText("+0,5 kg (1 day)")
        waitFor(hasContentDescription("Rising"))
    }

    @Test
    fun weightCardShowsASteadyTrend() {
        seedWeights(2 to 90_000, 1 to 90_000)
        waitForText("Steady (1 day)")
        waitFor(hasContentDescription("Steady"))
    }

    @Test
    fun weightCardShowsNoTrendWithOneWeighedDay() {
        seedWeights(1 to 90_000)
        waitForText("Last: 90,0 kg")
        app.onAllNodes(
            hasContentDescription("Rising") or hasContentDescription("Falling") or
                hasContentDescription("Steady"),
        ).assertCountEquals(0)
    }

    @Test
    fun historyKeepsOlderMonthsClosedUntilTapped() {
        runBlocking {
            val repository = (app.activity.application as WeightCalApplication).entries
            repository.saveWeighIn(WeighIn(measuredAt = LocalDate.now().atTime(7, 0), grams = 95_600, bodyFatTenths = 180, note = "A long note"))
            // Two days in March, months before the last one, on a weekday other than today's
            marchDays.forEach { repository.saveWeighIn(WeighIn(measuredAt = it.atTime(7, 0), grams = 90_000)) }
        }
        openHistory()
        // Today: the weight, body fat and note, and a button to add calories
        waitForText("95,6 kg")
        waitForText("18,0% bf")
        waitForText("A long note")
        waitFor(hasContentDescription("Add calories for ", substring = true))
        // March is one row with its average, its days hidden
        waitFor(hasTestTag("month 2026-03") and hasText("90,0 kg", substring = true))
        val weekday = Formats.weekday(marchDays.first())
        app.onAllNodes(hasText(weekday)).assertCountEquals(0)
        screenshot("5b-history-closed-month")

        click(hasTestTag("month 2026-03"))
        waitForText(weekday)
        app.onAllNodes(hasText(weekday)).assertCountEquals(2)
        click(hasTestTag("month 2026-03"))
        waitUntilGone(hasText(weekday))
    }

    /**
     * Two days a week apart in March 2026, three weekdays after today's, so that today's row
     * never shows the same weekday.
     */
    private val marchDays: List<LocalDate> by lazy {
        val weekday = LocalDate.now().dayOfWeek.plus(3)
        val first = generateSequence(LocalDate.of(2026, 3, 2)) { it.plusDays(1) }.first { it.dayOfWeek == weekday }
        listOf(first, first.plusWeeks(1))
    }

    /** Ten weigh-ins, one a day, each 100 g heavier than the day after it. */
    private fun seedTenDays() = seedWeights(*Array(10) { (it + 1) to 90_000 + it * 100 })

    /** The trend card's dates after [seedTenDays], when the trend is made of [days] weigh-ins. */
    private fun trendBasisOf(days: Long) = hasTestTag("trend basis") and hasText(
        "${Formats.shortDate(LocalDate.now().minusDays(days))} – ${Formats.shortDate(LocalDate.now().minusDays(1))}",
    )

    /** History, opened from the Graph tab's top bar. */
    private fun openHistory() {
        click(hasText("Graph") and hasClickAction())
        click(hasContentDescription("History"))
    }

    /** The Graph tab, then its Details screen with the figures behind the charts. */
    private fun openStatisticsDetails() {
        click(hasText("Graph") and hasClickAction())
        click(hasContentDescription("Details"))
    }

    @Test
    fun statisticsScreenShowsTheTrendAverageAndRate() {
        seedTenDays()
        click(hasText("Graph") and hasClickAction())
        waitFor(hasTestTag("weight chart"))
        // Only the charts: the figures are behind the Details button
        app.onAllNodes(hasText("Trend weight")).assertCountEquals(0)
        click(hasContentDescription("Details"))
        waitFor(hasTestTag("trend card"))
        // Seven days of 90.0 to 90.6 kg
        waitForText("90,3 kg")
        waitFor(trendBasisOf(7))
        waitFor(hasTestTag("change 7"))
        waitForText("Averages")
        waitForText("Last 7 days")
        // Without a goal, the pace card has the rate and the projections
        waitFor(hasTestTag("pace card"))
        waitForText("kg/week")
        waitFor(hasTestTag("projections") and hasText("2w: ", substring = true) and hasText("12w: ", substring = true))
        screenshot("12-details")

        // Every card has its (i) in the top right corner
        assertInfoInCorner("pace card", "About pace")
        assertInfoInCorner("calorie average card", "About calorie average")
        assertInfoInCorner("trend card", "About trend weight")
        assertInfoInCorner("averages card", "About rolling averages")

        // An (i) opens the explanation from the bottom
        click(hasContentDescription("About rolling averages"))
        waitFor(hasTestTag("info sheet"))
        waitForText("Each row averages the last 7, 14 or 30 days")
    }

    @Test
    fun theEstimatedBurnShowsOnHomeAndDetailsOnceThereAreWeeksOfLogging() {
        // Four weeks before this one at a steady 90 kg and 2000 kcal a day: the burn is 2000.
        val past = 8..35
        seedWeights(*past.map { it to 90_000 }.toTypedArray())
        seedCalories(*past.map { it to 2000 }.toTypedArray())
        waitFor(hasTestTag("estimated burn") and hasText("Est. burn 2000 kcal/day"), unmerged = true)
        screenshot("14b-home-burn")

        openStatisticsDetails()
        waitFor(hasTestTag("estimated burn") and hasText("2000 kcal/day", substring = true))
    }

    @Test
    fun autoAdjustSetsTheTargetFromTheEstimatedBurn() {
        val past = 8..35
        seedWeights(*past.map { it to 90_000 }.toTypedArray())
        seedCalories(*past.map { it to 2000 }.toTypedArray())
        click(hasContentDescription("Settings"))
        waitFor(hasTestTag("auto adjust"))
        click(hasTestTag("auto adjust"))
        // The target follows the burn of 2000 and cannot be typed in meanwhile
        waitFor(hasTestTag("calorie target field") and hasText("2000", substring = true))
        waitForText("Set by auto-adjust")
        screenshot("11c-settings-auto-adjust")
        click(hasContentDescription("Back"))
        waitFor(hasTestTag("calorie need") and hasText("Eat 2000"), unmerged = true)

        // Turned off, the target it set stays and can be typed in again
        click(hasContentDescription("Settings"))
        click(hasTestTag("auto adjust"))
        waitForNoText("Set by auto-adjust")
        waitFor(hasTestTag("calorie target field") and hasText("2000", substring = true))
    }

    @Test
    fun theEstimatedBurnSaysHowManyWeeksItNeeds() {
        click(hasText("Graph") and hasClickAction())
        click(hasContentDescription("Details"))
        waitFor(hasTestTag("estimated burn") and hasText("Log 2 more weeks", substring = true))
        // Home shows nothing until there is an estimate
        click(hasContentDescription("Back"))
        click(hasText("Home") and hasClickAction())
        waitFor(hasTestTag("calories card"))
        app.onAllNodes(hasTestTag("estimated burn"), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun statisticsScreenWithoutWeighInsSaysSo() {
        click(hasText("Graph") and hasClickAction())
        waitForText("No weigh-ins yet")
        click(hasContentDescription("Details"))
        waitFor(hasTestTag("trend card"))
        waitForText("No weigh-ins yet")
        // No rate yet, so no pace card
        app.onAllNodes(hasTestTag("pace card")).assertCountEquals(0)
    }

    @Test
    fun steppingSmoothingChangesTheTrendAndIsRemembered() {
        seedTenDays()
        openStatisticsDetails()
        waitFor(trendBasisOf(7))
        click(hasContentDescription("Back"))

        // The settings are on the Settings screen
        click(hasContentDescription("Settings"))
        waitFor(hasTestTag("trend settings"))
        click(hasTestTag("smoothing plus"))
        waitFor(hasTestTag("smoothing value") and hasText("8"))
        // Typing works as well as the buttons
        app.onNodeWithTag("smoothing value").performTextReplacement("3")
        // A value out of range is refused and says so
        app.onNodeWithTag("smoothing value").performTextReplacement("0")
        waitForText("1 to 60")
        app.onNodeWithTag("smoothing value").performTextReplacement("3")
        screenshot("11b-settings-statistics")
        click(hasContentDescription("Back"))

        // Used by the figures, and remembered when Settings is opened again
        click(hasContentDescription("Details"))
        waitFor(trendBasisOf(3))
        click(hasContentDescription("Back"))
        click(hasContentDescription("Settings"))
        waitFor(hasTestTag("smoothing value") and hasText("3"))
    }

    @Test
    fun theWeightingSliderChangesTheTrend() {
        seedTenDays()
        openStatisticsDetails()
        waitForText("90,3 kg")
        click(hasContentDescription("Back"))
        click(hasContentDescription("Settings"))
        waitFor(hasTestTag("weighting slider"))
        app.onNodeWithTag("weighting slider").performSemanticsAction(SemanticsActions.SetProgress) { it(100f) }
        waitForText("100 %")
        click(hasContentDescription("Back"))
        // Newer values are lighter, so weighting them more lowers the trend
        click(hasContentDescription("Details"))
        waitForText("90,1 kg")
    }

    @Test
    fun theWeightChartShowsTheLatestDayAndCanBeMovedZoomedAndTapped() {
        seedTenDays()
        click(hasText("Graph") and hasClickAction())
        waitFor(hasTestTag("weight chart"))
        // The readout opens on the latest weighed day: yesterday's 90.0 kg, trend of 90.0 to 90.6
        waitFor(hasTestTag("chart readout trend") and hasText("Trend 90,3 kg"))
        waitFor(hasTestTag("chart readout weigh-ins") and hasText("90,0 kg"))
        screenshot("13-weight-chart")
        // No calories logged, so no calorie chart and no calories in the readout
        app.onAllNodes(hasTestTag("calorie chart")).assertCountEquals(0)
        app.onAllNodes(hasTestTag("chart readout kcal")).assertCountEquals(0)

        val chart = app.onNodeWithTag("weight chart")
        chart.performTouchInput { swipeRight() }
        chart.performTouchInput { swipeLeft() }
        chart.performTouchInput {
            val middle = center
            pinch(middle - Offset(20f, 0f), middle - Offset(200f, 0f), middle + Offset(20f, 0f), middle + Offset(200f, 0f))
        }
        // A tap picks the nearest weighed day, so the readout still shows one
        chart.performTouchInput { tap(center) }
        waitFor(hasTestTag("chart readout weigh-ins") and hasText(" kg", substring = true))
        waitFor(hasTestTag("chart readout trend") and hasText("Trend 9", substring = true))
    }

    @Test
    fun anArrowFindsTheWeightLineWhenItIsMovedOffTheChart() {
        seedTenDays()
        // A goal of 60 kg lets the weights reach far below the line, at about 90 kg
        openGoalSettings()
        setLoseGoal("60")
        waitForText("Lose · 60,0 kg")
        click(hasContentDescription("Back"))
        click(hasText("Graph") and hasClickAction())
        waitFor(hasTestTag("weight chart"))
        // Fitted to the line and the target, it is on the chart
        app.onAllNodes(hasTestTag("find weight line")).assertCountEquals(0)

        // Dragging up moves the chart up with the finger, towards the 60s, until the line is above
        moveTheWeightsDown()
        waitFor(hasContentDescription("The weight line is above"))
        screenshot("13c-weight-chart-find-line")
        click(hasTestTag("find weight line"))
        waitUntilGone(hasTestTag("find weight line"))

        // A double tap fits it as well
        moveTheWeightsDown()
        waitFor(hasTestTag("find weight line"))
        app.onNodeWithTag("weight chart").performTouchInput { doubleClick(center) }
        waitUntilGone(hasTestTag("find weight line"))

        // Spreading two fingers up and down zooms the weights, and the line can stay on the chart
        app.onNodeWithTag("weight chart").performTouchInput {
            pinch(
                center - Offset(0f, height * 0.05f), center - Offset(0f, height * 0.25f),
                center + Offset(0f, height * 0.05f), center + Offset(0f, height * 0.25f),
            )
        }
        app.waitForIdle()
        app.onAllNodes(hasTestTag("find weight line")).assertCountEquals(0)
    }

    /** Four drags up, each the height of the chart, take the weights a good way down. */
    private fun moveTheWeightsDown() = repeat(4) {
        app.onNodeWithTag("weight chart").performTouchInput { swipeUp() }
    }

    private fun waitUntilGone(matcher: SemanticsMatcher) = app.waitUntil(timeoutMillis = 10_000) {
        app.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()
    }

    @Test
    fun theCalorieChartSitsUnderTheWeightChartAndTheReadoutShowsTheDaysCalories() {
        seedTenDays()
        seedCalories(1 to 1_800, 2 to 2_100, 0 to 600)
        click(hasText("Graph") and hasClickAction())
        waitFor(hasTestTag("weight chart"))
        waitFor(hasTestTag("calorie chart"))
        // The readout is on yesterday, the latest weighed day, which had 1800 kcal
        waitFor(hasTestTag("chart readout kcal") and hasText("1800 kcal"))
        screenshot("15-calorie-chart")

        // Moving the calorie chart moves both: the range button goes out
        app.onNodeWithTag("calorie chart").performTouchInput { swipeRight() }
        app.onNodeWithTag("range three_months").assertIsNotSelected()
    }

    @Test
    fun theRangeButtonsMoveTheWeightChart() {
        seedTenDays()
        click(hasText("Graph") and hasClickAction())
        waitFor(hasTestTag("weight chart"))
        // It opens on three months, which with ten days of data starts at the first one
        app.onNodeWithTag("range three_months").assertIsSelected()
        val firstDay = Formats.shortDate(LocalDate.now().minusDays(10))
        waitFor(hasTestTag("weight chart") and hasContentDescription("Weight chart, $firstDay to", substring = true))

        // A month from the first day: ten days of data and twenty of the projection
        click(hasTestTag("range one_month"))
        app.onNodeWithTag("range one_month").assertIsSelected()
        app.onNodeWithTag("range three_months").assertIsNotSelected()
        val monthLater = Formats.shortDate(LocalDate.now().plusDays(19))
        waitFor(hasTestTag("weight chart") and hasContentDescription("Weight chart, $firstDay to $monthLater"))
        screenshot("14-weight-chart-month")

        // Moving the chart by hand lights no button; picking one again jumps back
        app.onNodeWithTag("weight chart").performTouchInput { swipeLeft() }
        app.onNodeWithTag("range one_month").assertIsNotSelected()
        click(hasTestTag("range all"))
        app.onNodeWithTag("range all").assertIsSelected()
        waitFor(hasTestTag("weight chart") and hasContentDescription("Weight chart, $firstDay to", substring = true))
    }

    @Test
    fun cardsAddTheFirstEntryAndThenOpenTheList() {
        waitFor(hasContentDescription("Not logged today"))

        // Weight: an empty day goes straight to a new weigh-in, then the card opens the list
        click(hasTestTag("weight card"))
        waitForText("New weigh-in")
        press("90")
        save()
        waitForText("1 weigh-in")
        click(hasTestTag("weight card"))
        waitForText("Today's weigh-ins")
        waitForText("Add weigh-in")
        waitForNoText("New weigh-in")
        click(hasContentDescription("Back"))

        // Calories work the same way
        click(hasTestTag("calories card"))
        waitForText("New calorie entry")
        press("500")
        save()
        waitForText("1 entry")
        click(hasTestTag("calories card"))
        waitForText("Today's calories")
        waitForText("Add entry")
        waitForNoText("New calorie entry")
    }

    @Test
    fun todaysTrendFollowsTheSmoothingSetting() {
        seedTenDays()
        // Newest values are the lightest, so the trend is falling
        waitForText("\u22120,5 kg (7 days)")

        click(hasContentDescription("Settings"))
        waitFor(hasTestTag("smoothing value"))
        app.onNodeWithTag("smoothing value").performTextReplacement("3")
        click(hasContentDescription("Back"))
        waitForText("\u22120,3 kg (3 days)")
    }

    /** Settings, with the Goal card at the top. */
    private fun openGoalSettings() {
        click(hasContentDescription("Settings"))
        waitFor(hasTestTag("goal settings"))
    }

    /** Opens the form in the Goal card and saves a goal to lose down to [kg]. */
    private fun setLoseGoal(kg: String) {
        click(hasTestTag("set goal"))
        waitForText("Set a goal")
        app.onNodeWithTag("goal target").performTextInput(kg)
        click(hasTestTag("save goal"))
    }

    @Test
    fun aGoalSetInSettingsShowsOnHomeAndItsProgressOnDetails() {
        seedTenDays()
        openGoalSettings()
        waitForText("No goal set.")
        setLoseGoal("80")
        // Saving closes the form and shows the goal with its buttons
        waitForText("Lose · 80,0 kg")
        waitFor(hasTestTag("change goal"))
        waitFor(hasTestTag("end goal"))
        app.onAllNodes(hasTestTag("goal form")).assertCountEquals(0)
        screenshot("13-goal-settings")
        click(hasContentDescription("Back"))

        // Home's goal card opens Details, where the progress is
        waitFor(hasTestTag("goal card"))
        waitForText("Lose · ")
        click(hasTestTag("goal card"))
        waitFor(hasTestTag("goal progress"))
        waitFor(hasTestTag("goal status"))
        waitFor(hasTestTag("goal rate") and hasText("kg/week", substring = true))
        waitFor(hasTestTag("goal progress bar"))
        waitForText("Started → Now")
        waitForText("Planned target")
        // With a goal, the pace sits in its card, not in a card of its own
        app.onAllNodes(hasTestTag("pace card")).assertCountEquals(0)
        // The (i) stays in the corner, even when the badge moves below the title
        assertInfoInCorner("goal progress", "About goal and pace")
        screenshot("13b-goal-details")
    }

    @Test
    fun theGoalFormNamesTheFieldsThatAreWrongAndCanBeCancelled() {
        openGoalSettings()
        click(hasTestTag("set goal"))
        click(hasTestTag("save goal"))
        waitForText("Required")
        click(hasTestTag("cancel goal"))
        waitFor(hasTestTag("set goal"))
        app.onAllNodes(hasTestTag("goal form")).assertCountEquals(0)
    }

    @Test
    fun changingTheGoalReplacesIt() {
        seedTenDays()
        openGoalSettings()
        setLoseGoal("80")
        click(hasTestTag("change goal"))
        waitForText("Change goal")
        click(hasTestTag("type maintain"))
        app.onNodeWithTag("goal target").performTextReplacement("90")
        click(hasTestTag("save goal"))
        waitForText("Maintain · 90,0 kg")
        waitForNoText("Lose · 80,0 kg")
        click(hasContentDescription("Back"))

        // Details shows how the new goal is going, and nothing of the old one
        openStatisticsDetails()
        waitFor(hasTestTag("goal progress"))
        waitForText("Maintain · 90,0 kg")
        waitForNoText("Lose · 80,0 kg")
    }

    @Test
    fun endingTheGoalBringsBackSetGoal() {
        openGoalSettings()
        setLoseGoal("80")
        click(hasTestTag("end goal"))
        waitFor(hasTestTag("set goal"))
        waitForText("No goal set.")
    }

    @Test
    fun calculatorsStartFromTheLogAndAnswerAsYouType() {
        seedCalories(1 to 2400, 2 to 2500)
        click(hasText("Calculators") and hasClickAction())
        // The period's average from the log
        waitFor(hasText("2450") and hasAnyAncestor(hasTestTag("app values strip")))
        screenshot("16-calculators")

        click(hasTestTag("tile target_average"))
        // Without a target, the answer waits for one
        waitForText("Fill in the inputs")
        click(hasTestTag("calc input target_target"))
        press("2300")
        waitForText("Remaining daily allowance")
        screenshot("16b-calculator-sheet")

        // Closed, the tile shows the answer in short, and what was typed stays
        click(hasContentDescription("Close calculator"))
        waitForNoText("Remaining daily allowance")
        waitFor(hasTestTag("tile target_average") and hasText("left", substring = true))
    }

    @Test
    fun aStartedReverseDietRunsUntilItIsStopped() {
        runBlocking { (app.activity.application as WeightCalApplication).settings.setCalorieTarget(2000) }
        click(hasText("Calculators") and hasClickAction())
        click(hasTestTag("tile reverse_diet"))
        // Without an estimated burn, where it ends is typed
        click(hasTestTag("calc input reverse_to"))
        press("2100")
        click(hasTestTag("start reverse diet"))
        waitForText("Reverse diet running")
        screenshot("16c-reverse-diet-running")

        // Stopping asks first
        click(hasTestTag("stop reverse diet"))
        click(hasTestTag("confirm stop"))
        waitFor(hasTestTag("start reverse diet"))
    }

    @Test
    fun aSavedFoodIsAddedToACalorieEntry() {
        click(hasText("Foods") and hasClickAction())
        waitForText("No saved foods yet")
        click(hasTestTag("foods message action"))
        app.onNodeWithTag("food name").performTextInput("Grilled chicken")
        click(hasTestTag("food kcal"))
        press("239")
        click(hasTestTag("save food"))
        waitForText("239 kcal / 100 g")
        screenshot("17-foods")

        // Picked in the calorie editor, its portion goes into the calculation and names the meal
        click(hasText("Home") and hasClickAction())
        click(hasTestTag("calories card"))
        click(hasTestTag("foods button"))
        waitForText("Pick a food")
        screenshot("17b-food-picker")
        click(hasTestTag("food Grilled chicken"))
        press("150")
        waitForText("= 359 kcal")
        screenshot("17c-food-amount")
        click(hasTestTag("add to entry"))
        waitForText("239×1,5")
        waitForText("Grilled chicken")
        save()
        waitForText("Saved 359 kcal")
    }

    @Test
    fun aDietBreakSetsTheTargetWhileItRuns() {
        runBlocking {
            val settings = (app.activity.application as WeightCalApplication).settings
            settings.setCalorieTarget(2000)
            // Eight weeks before today, so the break starts today
            settings.updateDietBreak {
                DietBreakSettings(start = LocalDate.now().minusWeeks(8), weeks = 8, breakWeeks = 2, kcal = 2600, setsTarget = true)
            }
        }
        waitFor(hasTestTag("diet break flag"), unmerged = true)
        waitFor(hasTestTag("calorie need") and hasText("Eat 2600"), unmerged = true)
        screenshot("18-diet-break")

        // Settings shows the target as set by the break
        click(hasContentDescription("Settings"))
        waitForText("Set by the diet break in Calculators")
    }
}
