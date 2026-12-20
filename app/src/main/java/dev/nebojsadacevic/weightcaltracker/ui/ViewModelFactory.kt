package dev.nebojsadacevic.weightcaltracker.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.nebojsadacevic.weightcaltracker.WeightCalApplication
import dev.nebojsadacevic.weightcaltracker.ui.calculators.CalculatorsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryViewModel
import dev.nebojsadacevic.weightcaltracker.ui.settings.SettingsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.today.DayViewModel
import dev.nebojsadacevic.weightcaltracker.ui.today.TodayViewModel

/**
 * Creates the app's view models from what [WeightCalApplication] holds. Each screen gets
 * its own, tied to its place in the navigation; the editor's belongs to the activity.
 * A day's list reads its date from the route, and shows today without one.
 */
val AppViewModels: ViewModelProvider.Factory = viewModelFactory {
    initializer { with(app()) { EditorViewModel(entries, logStore, today, appMessages) } }
    initializer { with(app()) { TodayViewModel(logStore, today, settings, goals) } }
    initializer { with(app()) { HistoryViewModel(logStore, today) } }
    initializer {
        val date = dateFromArgument(createSavedStateHandle().get<String>(DATE_ARGUMENT))
        with(app()) { DayViewModel(entries, logStore, today, date) }
    }
    initializer { with(app()) { StatisticsViewModel(logStore, today, settings, goals, appMessages, saves = scope) } }
    initializer { with(app()) { GoalViewModel(goals, logStore, today, settings, appMessages) } }
    initializer { with(app()) { SettingsViewModel(entries, appMessages, today, autoBackup) } }
    initializer { with(app()) { CalculatorsViewModel(logStore, today, settings, goals, appMessages) } }
    initializer { with(app()) { FoodsViewModel(entries, appMessages) } }
}

private fun CreationExtras.app() = this[APPLICATION_KEY] as WeightCalApplication
