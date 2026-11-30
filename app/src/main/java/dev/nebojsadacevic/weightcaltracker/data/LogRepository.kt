package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieDay
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Reverses the change that returned it. */
typealias Undo = suspend () -> Unit

interface LogRepository {
    val weighIns: Flow<List<WeighIn>>
    val calorieDays: Flow<List<CalorieDay>>

    suspend fun allWeighIns(): List<WeighIn>

    suspend fun caloriesOn(date: LocalDate): CalorieDay?

    /** Adds the weigh-in if its id is 0, otherwise replaces the one with that id. */
    suspend fun saveWeighIn(weighIn: WeighIn): Undo

    suspend fun deleteWeighIn(id: Long): Undo

    /** Sets the calorie total for the day, replacing any earlier one. */
    suspend fun saveCalories(day: CalorieDay): Undo

    suspend fun deleteCalories(date: LocalDate): Undo
}

class RoomLogRepository(database: AppDatabase) : LogRepository {
    private val weightDao = database.weightDao()
    private val calorieDao = database.calorieDao()

    override val weighIns: Flow<List<WeighIn>> =
        weightDao.observeAll().map { list -> list.map { it.toModel() } }

    override val calorieDays: Flow<List<CalorieDay>> =
        calorieDao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun allWeighIns(): List<WeighIn> = weightDao.all().map { it.toModel() }

    override suspend fun caloriesOn(date: LocalDate): CalorieDay? =
        calorieDao.find(date.toEpochDay())?.toModel()

    override suspend fun saveWeighIn(weighIn: WeighIn): Undo {
        if (weighIn.id == 0L) {
            val id = weightDao.insert(weighIn.toEntity())
            return { weightDao.delete(id) }
        }
        val previous = weightDao.find(weighIn.id)
        if (previous == null) {
            weightDao.insert(weighIn.toEntity())
            return { weightDao.delete(weighIn.id) }
        }
        weightDao.update(weighIn.toEntity())
        return { weightDao.update(previous) }
    }

    override suspend fun deleteWeighIn(id: Long): Undo {
        val previous = weightDao.find(id) ?: return {}
        weightDao.delete(id)
        return { weightDao.insert(previous) }
    }

    override suspend fun saveCalories(day: CalorieDay): Undo {
        val previous = calorieDao.find(day.date.toEpochDay())
        calorieDao.upsert(day.toEntity())
        return {
            if (previous == null) calorieDao.delete(day.date.toEpochDay())
            else calorieDao.upsert(previous)
        }
    }

    override suspend fun deleteCalories(date: LocalDate): Undo {
        val previous = calorieDao.find(date.toEpochDay()) ?: return {}
        calorieDao.delete(date.toEpochDay())
        return { calorieDao.upsert(previous) }
    }
}

private fun WeightEntity.toModel() = WeighIn(
    id = id,
    measuredAt = LocalDateTime.ofEpochSecond(measuredAt, 0, ZoneOffset.UTC),
    grams = weightGrams,
    expression = expression,
    bodyFatTenths = bodyFatTenths,
    note = note,
)

private fun WeighIn.toEntity() = WeightEntity(
    id = id,
    measuredAt = measuredAt.toEpochSecond(ZoneOffset.UTC),
    date = measuredAt.toLocalDate().toEpochDay(),
    weightGrams = grams,
    expression = expression,
    bodyFatTenths = bodyFatTenths,
    note = note,
)

private fun CalorieEntity.toModel() = CalorieDay(LocalDate.ofEpochDay(date), kcal, expression)

private fun CalorieDay.toEntity() = CalorieEntity(date.toEpochDay(), kcal, expression)
