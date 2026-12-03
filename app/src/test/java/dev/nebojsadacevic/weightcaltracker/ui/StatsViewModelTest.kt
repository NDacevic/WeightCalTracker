package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {
    private val repository = FakeSettingsRepository()
    private lateinit var viewModel: StatsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = StatsViewModel(repository)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun settingsAreUnknownUntilSomeoneWatches() {
        assertNull(viewModel.settings.value)
    }

    @Test
    fun showsTheStoredSettings() = runTest {
        val job = viewModel.settings.launchIn(kotlinx.coroutines.CoroutineScope(Dispatchers.Main))
        assertEquals(StatSettings(7, 14, 0), viewModel.settings.value)
        job.cancel()
    }

    @Test
    fun changesAreSavedAndShown() = runTest {
        val job = viewModel.settings.launchIn(kotlinx.coroutines.CoroutineScope(Dispatchers.Main))
        viewModel.setSmoothing(10)
        viewModel.setPrediction(21)
        viewModel.setRecentWeight(40)
        assertEquals(StatSettings(10, 21, 40), repository.settings.first())
        assertEquals(StatSettings(10, 21, 40), viewModel.settings.value)
        job.cancel()
    }
}
