package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.Undo
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import java.time.LocalDateTime

/** Keeps entries and foods in memory, and the goals in [goals], like the one database both real repositories use. */
class FakeRepository(val goals: FakeGoalRepository = FakeGoalRepository()) : LogRepository {
    override val weighIns = MutableStateFlow(emptyList<WeighIn>())
    override val calorieEntries = MutableStateFlow(emptyList<CalorieEntry>())
    override val foods = MutableStateFlow(emptyList<Food>())
    private var nextId = 1L

    /** While true, saving and deleting fail, as when the phone's storage is full. */
    var failWrites = false

    private fun write() {
        if (failWrites) throw IllegalStateException("disk full")
    }

    override suspend fun allWeighIns() = weighIns.value

    override suspend fun allCalorieEntries() = calorieEntries.value

    override suspend fun snapshot() = LogData(weighIns.value, calorieEntries.value, goals.current.value, foods.value)

    override suspend fun saveFood(food: Food): Long {
        write()
        val saved = if (food.id == 0L) food.copy(id = nextId++) else food
        foods.value = foods.value.filterNot { it.id == saved.id } + saved
        return saved.id
    }

    override suspend fun deleteFood(id: Long): Undo {
        write()
        val before = foods.value
        foods.value = before.filterNot { it.id == id }
        return { foods.value = before }
    }

    override suspend fun markFoodUsed(id: Long, at: LocalDateTime) {
        foods.value = foods.value.map { if (it.id == id) it.copy(lastUsed = at) else it }
    }

    override suspend fun add(data: LogData): Undo {
        val before = snapshot()
        weighIns.value += data.weighIns.map { it.copy(id = nextId++) }
        calorieEntries.value += data.calorieEntries.map { it.copy(id = nextId++) }
        goals.current.value += data.goals.map { it.copy(id = goals.newId()) }
        foods.value += data.foods.map { it.copy(id = nextId++) }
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
        foods.value = data.foods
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

    override suspend fun setDayGuess(date: LocalDate, guess: Boolean) {
        write()
        calorieEntries.value = calorieEntries.value.map { if (it.date == date) it.copy(guess = guess) else it }
    }
}
