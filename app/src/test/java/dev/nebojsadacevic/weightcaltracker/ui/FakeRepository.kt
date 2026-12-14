package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.Undo
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps entries in memory, and the goals in [goals], like the one database both real repositories use. */
class FakeRepository(val goals: FakeGoalRepository = FakeGoalRepository()) : LogRepository {
    override val weighIns = MutableStateFlow(emptyList<WeighIn>())
    override val calorieEntries = MutableStateFlow(emptyList<CalorieEntry>())
    private var nextId = 1L

    /** While true, saving and deleting fail, as when the phone's storage is full. */
    var failWrites = false

    private fun write() {
        if (failWrites) throw IllegalStateException("disk full")
    }

    override suspend fun allWeighIns() = weighIns.value

    override suspend fun allCalorieEntries() = calorieEntries.value

    override suspend fun snapshot() = LogData(weighIns.value, calorieEntries.value, goals.current.value)

    override suspend fun add(data: LogData): Undo {
        val before = snapshot()
        weighIns.value += data.weighIns.map { it.copy(id = nextId++) }
        calorieEntries.value += data.calorieEntries.map { it.copy(id = nextId++) }
        goals.current.value += data.goals.map { it.copy(id = goals.newId()) }
        return { restore(before) }
    }

    override suspend fun replaceAll(data: LogData): Undo {
        val before = snapshot()
        restore(LogData())
        add(data)
        return { restore(before) }
    }

    private fun restore(data: LogData) {
        weighIns.value = data.weighIns
        calorieEntries.value = data.calorieEntries
        goals.current.value = data.goals
    }

    override suspend fun replaceWeighIns(weighIns: List<WeighIn>): Undo {
        val before = this.weighIns.value
        this.weighIns.value = weighIns.map { it.copy(id = nextId++) }
        return { this.weighIns.value = before }
    }

    override suspend fun saveWeighIn(weighIn: WeighIn): Undo {
        write()
        val before = weighIns.value
        val saved = if (weighIn.id == 0L) weighIn.copy(id = nextId++) else weighIn
        weighIns.value = before.filterNot { it.id == saved.id } + saved
        return { weighIns.value = before }
    }

    override suspend fun deleteWeighIn(id: Long): Undo {
        write()
        val before = weighIns.value
        weighIns.value = before.filterNot { it.id == id }
        return { weighIns.value = before }
    }

    override suspend fun saveCalorieEntry(entry: CalorieEntry): Undo {
        write()
        val before = calorieEntries.value
        val saved = if (entry.id == 0L) entry.copy(id = nextId++) else entry
        calorieEntries.value = before.filterNot { it.id == saved.id } + saved
        return { calorieEntries.value = before }
    }

    override suspend fun deleteCalorieEntry(id: Long): Undo {
        write()
        val before = calorieEntries.value
        calorieEntries.value = before.filterNot { it.id == id }
        return { calorieEntries.value = before }
    }
}
