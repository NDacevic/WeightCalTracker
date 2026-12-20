package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.Backup
import dev.nebojsadacevic.weightcaltracker.domain.BackupFailureReason
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.ui.settings.DataDialog
import dev.nebojsadacevic.weightcaltracker.ui.settings.FileProblem
import dev.nebojsadacevic.weightcaltracker.ui.settings.SettingsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.settings.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val goals = FakeGoalRepository()
    private val repository = FakeRepository(goals)
    private val dispatcher = UnconfinedTestDispatcher()
    private val appMessages = AppMessages(CoroutineScope(dispatcher))
    private val backups = FakeAutoBackup()
    private lateinit var viewModel: SettingsViewModel

    private val libra = ("#Version: 6\n#Units: kg\n" +
        "2026-11-27T07:00:00.000Z;96.0;;;;;;\n" +
        "2026-11-28T07:00:00.000Z;95.5;;;;;;\n").toByteArray()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = SettingsViewModel(
            repository, appMessages, Today { LocalDateTime.parse("2026-12-14T21:30") }, backups, { ZoneOffset.UTC }, dispatcher,
        )
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theBackupIsNamedAfterTheDateAndTime() {
        assertEquals("weightcaltracker-2026-12-14-2130.zip", viewModel.exportFileName())
    }

    private fun weights() = repository.weighIns.value.map { it.grams }

    private suspend fun givenWeight(grams: Int) {
        repository.saveWeighIn(
            WeighIn(measuredAt = LocalDateTime.parse("2026-11-30T07:00"), grams = grams)
        )
    }

    @Test
    fun libraIsImportedOnlyAfterConfirmingAndCanBeUndone() = runTest {
        viewModel.openLibra { libra }
        assertTrue(viewModel.state.value.dialog is DataDialog.Libra)
        assertTrue(weights().isEmpty())

        viewModel.mergeLibra()

        assertEquals(listOf(96_000, 95_500), weights())
        appMessages.undo(appMessages.messages.first())
        assertTrue(weights().isEmpty())
    }

    @Test
    fun importingTheSameLibraFileAgainFindsNothingNew() = runTest {
        viewModel.openLibra { libra }
        viewModel.mergeLibra()

        viewModel.openLibra { libra }

        val dialog = viewModel.state.value.dialog as DataDialog.Libra
        assertTrue(dialog.additions.isEmpty)
    }

    @Test
    fun replacingWithLibraChangesOnlyWeighInsAndCanBeUndone() = runTest {
        givenWeight(95_000)
        val meal = CalorieEntry(date = LocalDate.parse("2026-11-30"), kcal = 500, expression = "500")
        repository.saveCalorieEntry(meal)
        val calories = repository.calorieEntries.value
        viewModel.openLibra { libra }
        assertEquals(1, (viewModel.state.value.dialog as DataDialog.Libra).currentWeighIns)

        viewModel.replaceWithLibra()

        assertEquals(listOf(96_000, 95_500), weights())
        assertEquals(calories, repository.calorieEntries.value)
        appMessages.undo(appMessages.messages.first())
        assertEquals(listOf(95_000), weights())
    }

    @Test
    fun mergingKeepsTheAppsEntries() = runTest {
        givenWeight(95_000)
        val backup = backupWith(94_000)
        viewModel.openBackup { backup }

        viewModel.merge()

        assertEquals(listOf(95_000, 94_000), weights())
        assertNull(viewModel.state.value.dialog)
    }

    @Test
    fun replacingRemovesTheAppsEntriesAndCanBeUndone() = runTest {
        givenWeight(95_000)
        val backup = backupWith(94_000)
        viewModel.openBackup { backup }

        viewModel.replace()

        assertEquals(listOf(94_000), weights())
        appMessages.undo(appMessages.messages.first())
        assertEquals(listOf(95_000), weights())
    }

    @Test
    fun exportedDataCanBeOpenedAgain() = runTest {
        givenWeight(95_000)
        var written = ByteArray(0)

        viewModel.export { written = it }

        assertEquals(listOf(95_000), Backup.read(written).weighIns.map { it.grams })
    }

    @Test
    fun problemsAreReportedAndChangeNothing() = runTest {
        givenWeight(95_000)

        viewModel.openBackup { "nonsense".toByteArray() }
        assertTrue(viewModel.state.value.dialog is DataDialog.Notice)
        viewModel.export { throw IOException("/data/user/0/dev.nebojsadacevic.weightcaltracker: ENOSPC") }

        val notice = viewModel.state.value.dialog as DataDialog.Notice
        // The system's own wording is not shown.
        assertEquals("Something went wrong on the phone, for example its storage is full.", notice.text.en())
        assertEquals(listOf(95_000), weights())
    }

    @Test
    fun aFileProblemIsShownInTheAppsWords() = runTest {
        viewModel.openBackup { throw FileProblem(R.string.file_too_large) }

        val notice = viewModel.state.value.dialog as DataDialog.Notice
        assertEquals("The file could not be read", notice.title.en())
        assertEquals("The file is too large", notice.text.en())
    }

    @Test
    fun aDamagedZipFileDoesNotShowTheSystemsReason() = runTest {
        viewModel.openBackup { byteArrayOf(0x50, 0x4b, 0x03, 0x04, 0x14, 0, 0x08, 0, 0x08, 0, 0, 0) }

        val notice = viewModel.state.value.dialog as DataDialog.Notice
        assertTrue(notice.text.en() in listOf("The file is damaged.", "This is not a WeightCalTracker backup."))
    }

    @Test
    fun anEmptyBackupCannotReplaceAnything() = runTest {
        givenWeight(95_000)
        val empty = Backup.write(LogData())

        viewModel.openBackup { empty }
        viewModel.replace()

        assertEquals(listOf(95_000), weights())
    }

    private fun backupWith(grams: Int) = Backup.write(
        LogData(
            listOf(WeighIn(measuredAt = LocalDateTime.parse("2026-11-29T07:00"), grams = grams))
        )
    )

    private fun backupWithGoal(target: Int): ByteArray = dev.nebojsadacevic.weightcaltracker.data.Backup.write(
        LogData(
            weighIns = listOf(WeighIn(measuredAt = LocalDateTime.parse("2026-11-30T07:00"), grams = 95_000)),
            goals = listOf(Goal(type = GoalType.LOSE, startDate = java.time.LocalDate.parse("2026-11-30"), targetGrams = target, weeklyRateGrams = 500)),
        ),
    )

    @Test
    fun replacingRestoresGoalsAndUndoBringsTheOldOnesBack() = runTest {
        goals.setGoal(Goal(type = GoalType.GAIN, startDate = java.time.LocalDate.parse("2026-10-01"), targetGrams = 99_000, weeklyRateGrams = 300), java.time.LocalDate.parse("2026-10-01"))
        viewModel.openBackup { backupWithGoal(80_000) }
        val message = async { appMessages.messages.first() }
        viewModel.replace()
        assertEquals(listOf(80_000), goals.allGoals().map { it.targetGrams })
        message.await().undo!!()
        assertEquals(listOf(99_000), goals.allGoals().map { it.targetGrams })
    }

    @Test
    fun mergingAddsTheBackupGoalToAnAppWithoutOne() = runTest {
        viewModel.openBackup { backupWithGoal(80_000) }
        viewModel.merge()
        assertEquals(listOf(80_000), goals.allGoals().map { it.targetGrams })
    }

    @Test
    fun mergingAGoalKeepsTheIdsOfTheGoalsAlreadyThere() = runTest {
        val start = LocalDate.parse("2026-10-01")
        goals.setGoal(Goal(type = GoalType.GAIN, startDate = start, targetGrams = 99_000, weeklyRateGrams = 300), start)
        goals.endGoal(start.plusDays(20))
        val before = goals.allGoals()
        viewModel.openBackup { backupWithGoal(80_000) }

        viewModel.merge()

        val after = goals.allGoals()
        assertEquals(listOf(99_000, 80_000), after.map { it.targetGrams })
        assertEquals(before.single(), after.first())
    }

    @Test
    fun undoingAMergeRemovesTheAddedGoalAndEntries() = runTest {
        givenWeight(94_000)
        val before = repository.snapshot()
        viewModel.openBackup { backupWithGoal(80_000) }
        val message = async { appMessages.messages.first() }

        viewModel.merge()
        assertEquals(1, goals.allGoals().size)
        message.await().undo!!()

        assertEquals(before, repository.snapshot())
    }

    @Test
    fun undoingARestorePutsBackExactlyWhatWasThere() = runTest {
        givenWeight(94_000)
        goals.setGoal(Goal(type = GoalType.MAINTAIN, startDate = LocalDate.parse("2026-10-01"), targetGrams = 90_000), LocalDate.parse("2026-10-01"))
        val before = repository.snapshot()
        viewModel.openBackup { backupWithGoal(80_000) }
        val message = async { appMessages.messages.first() }

        viewModel.replace()
        message.await().undo!!()

        assertEquals(before, repository.snapshot())
    }

    @Test
    fun describeNamesGoals() {
        assertEquals("1 weigh-in, 2 calorie entries and 1 goal", describeInEnglish(LogData(
            listOf(WeighIn(measuredAt = LocalDateTime.parse("2026-11-30T07:00"), grams = 1)),
            listOf(CalorieEntry(date = java.time.LocalDate.parse("2026-11-30"), kcal = 1, expression = "1"), CalorieEntry(date = java.time.LocalDate.parse("2026-11-30"), kcal = 2, expression = "2")),
            listOf(Goal(type = GoalType.LOSE, startDate = java.time.LocalDate.parse("2026-11-30"), targetGrams = 1, weeklyRateGrams = 1)),
        )))
    }

    private fun describeInEnglish(data: LogData) = describe(data).en()

    @Test
    fun describeNamesEachKindOnce() {
        val weighIn = WeighIn(measuredAt = LocalDateTime.parse("2026-11-30T07:00"), grams = 1)
        assertEquals("0 weigh-ins", describeInEnglish(LogData()))
        assertEquals("1 weigh-in", describeInEnglish(LogData(listOf(weighIn))))
        assertEquals("2 weigh-ins and 1 goal", describeInEnglish(LogData(
            listOf(weighIn, weighIn.copy(grams = 2)),
            goals = listOf(Goal(type = GoalType.LOSE, startDate = LocalDate.parse("2026-11-30"), targetGrams = 1, weeklyRateGrams = 1)),
        )))
    }

    @Test
    fun aFileThatIsNotABackupSaysSo() = runTest {
        viewModel.openBackup { "nonsense".toByteArray() }

        val notice = viewModel.state.value.dialog as DataDialog.Notice
        assertEquals("The file could not be read", notice.title.en())
        assertEquals("This is not a WeightCalTracker backup.", notice.text.en())
    }

    @Test
    fun theUndoMessageNamesWhatWasRestored() = runTest {
        viewModel.openBackup { backupWith(94_000) }
        val message = async { appMessages.messages.first() }

        viewModel.replace()

        assertEquals("Restored 1 weigh-in", message.await().text.en())
    }

    @Test
    fun choosingAFolderBacksUpAtOnceAndSaysWhere() = runTest {
        viewModel.useBackupFolder("content://backups")

        assertEquals(1, backups.backups)
        assertEquals("content://backups", backups.settings.value.folder)
        val notice = viewModel.state.value.dialog as DataDialog.Notice
        assertEquals("Backup saved", notice.title.en())
        assertEquals("Saved in Backups.", notice.text.en())
    }

    @Test
    fun aBackupThatFailsSaysWhy() = runTest {
        viewModel.useBackupFolder("content://backups")
        backups.failure = BackupFailureReason.FOLDER_GONE

        viewModel.backUpNow()

        val notice = viewModel.state.value.dialog as DataDialog.Notice
        assertEquals("The backup was not saved", notice.title.en())
        assertEquals("The folder can't be reached. Choose it again.", notice.text.en())
    }

    @Test
    fun theTimeAndTheNumberKeptAreSavedAndItCanBeTurnedOff() = runTest {
        viewModel.useBackupFolder("content://backups")
        viewModel.setBackupTime(22, 30)
        viewModel.setBackupsKept(14)
        // A number being typed that is not one yet changes nothing.
        viewModel.setBackupsKept(null)
        assertEquals(LocalTime.of(22, 30), backups.settings.value.time)
        assertEquals(14, backups.settings.value.keep)

        viewModel.turnOffAutoBackup()
        assertEquals(false, backups.settings.value.on)
    }
}
