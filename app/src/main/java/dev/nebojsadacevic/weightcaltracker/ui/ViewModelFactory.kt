package dev.nebojsadacevic.weightcaltracker.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.nebojsadacevic.weightcaltracker.WeightCalApplication
import dev.nebojsadacevic.weightcaltracker.ui.editor.EditorViewModel
import dev.nebojsadacevic.weightcaltracker.ui.goal.GoalViewModel
import dev.nebojsadacevic.weightcaltracker.ui.history.HistoryViewModel
import dev.nebojsadacevic.weightcaltracker.ui.settings.SettingsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.stats.StatisticsViewModel
import dev.nebojsadacevic.weightcaltracker.ui.today.TodayViewModel

/**
 * Creates the app's view models from what [WeightCalApplication] holds. Each screen gets
 * its own, tied to its place in the navigation; the editor's belongs to the activity.
 */
val AppViewModels: ViewModelProvider.Factory = viewModelFactory {
    initializer { with(app()) { EditorViewModel(repository, logStore, today, undoMessages) } }
    initializer { with(app()) { TodayViewModel(logStore, today, settings, goals) } }
    initializer { with(app()) { HistoryViewModel(logStore) } }
    initializer { with(app()) { StatisticsViewModel(logStore, today, settings, goals, saves = scope) } }
    initializer { with(app()) { GoalViewModel(goals, logStore, today, settings) } }
    initializer { with(app()) { SettingsViewModel(repository, undoMessages) } }
}

private fun CreationExtras.app() = this[APPLICATION_KEY] as WeightCalApplication
