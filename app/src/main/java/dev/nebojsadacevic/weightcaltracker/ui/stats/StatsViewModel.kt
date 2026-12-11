package dev.nebojsadacevic.weightcaltracker.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.SettingsRepository
import dev.nebojsadacevic.weightcaltracker.domain.StatSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The smoothing, prediction and weighting settings behind the Statistics screen. */
class StatsViewModel(private val repository: SettingsRepository) : ViewModel() {
    /** Null until the stored settings have been read, so that the defaults never flash by. */
    val settings: StateFlow<StatSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The daily calorie target; null while none is set (or not yet read). */
    val calorieTarget: StateFlow<Int?> = repository.calorieTarget
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setCalorieTarget(value: Int?) {
        viewModelScope.launch { repository.setCalorieTarget(value) }
    }

    /** The weeks before this one the calorie average starts; null until read. */
    val calorieWeeks: StateFlow<Int?> = repository.calorieWeeks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setCalorieWeeks(value: Int) {
        viewModelScope.launch { repository.setCalorieWeeks(value) }
    }

    fun setSmoothing(value: Int) {
        viewModelScope.launch { repository.setSmoothing(value) }
    }

    fun setPrediction(value: Int) {
        viewModelScope.launch { repository.setPrediction(value) }
    }

    fun setRecentWeight(value: Int) {
        viewModelScope.launch { repository.setRecentWeight(value) }
    }
}
