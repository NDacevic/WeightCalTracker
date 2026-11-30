package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.Undo
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps entries in memory. */
class FakeRepository : LogRepository {
    override val weighIns = MutableStateFlow(emptyList<WeighIn>())
    override val calorieEntries = MutableStateFlow(emptyList<CalorieEntry>())
    private var nextId = 1L

    override suspend fun allWeighIns() = weighIns.value

    override suspend fun allCalorieEntries() = calorieEntries.value

    override suspend fun add(data: LogData): Undo {
        val before = weighIns.value to calorieEntries.value
        weighIns.value += data.weighIns.map { it.copy(id = nextId++) }
        calorieEntries.value += data.calorieEntries.map { it.copy(id = nextId++) }
        return {
            weighIns.value = before.first
            calorieEntries.value = before.second
        }
    }

    override suspend fun replaceAll(data: LogData): Undo {
        val before = weighIns.value to calorieEntries.value
        weighIns.value = emptyList()
        calorieEntries.value = emptyList()
        add(data)
        return {
            weighIns.value = before.first
            calorieEntries.value = before.second
        }
    }

    override suspend fun replaceWeighIns(weighIns: List<WeighIn>): Undo {
        val before = this.weighIns.value
        this.weighIns.value = weighIns.map { it.copy(id = nextId++) }
        return { this.weighIns.value = before }
    }

    override suspend fun saveWeighIn(weighIn: WeighIn): Undo {
        val before = weighIns.value
        val saved = if (weighIn.id == 0L) weighIn.copy(id = nextId++) else weighIn
        weighIns.value = before.filterNot { it.id == saved.id } + saved
        return { weighIns.value = before }
    }

    override suspend fun deleteWeighIn(id: Long): Undo {
        val before = weighIns.value
        weighIns.value = before.filterNot { it.id == id }
        return { weighIns.value = before }
    }

    override suspend fun saveCalorieEntry(entry: CalorieEntry): Undo {
        val before = calorieEntries.value
        val saved = if (entry.id == 0L) entry.copy(id = nextId++) else entry
        calorieEntries.value = before.filterNot { it.id == saved.id } + saved
        return { calorieEntries.value = before }
    }

    override suspend fun deleteCalorieEntry(id: Long): Undo {
        val before = calorieEntries.value
        calorieEntries.value = before.filterNot { it.id == id }
        return { calorieEntries.value = before }
    }
}

