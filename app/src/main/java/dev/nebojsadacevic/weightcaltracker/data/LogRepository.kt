package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.LogData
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
    val calorieEntries: Flow<List<CalorieEntry>>

    suspend fun allWeighIns(): List<WeighIn>

    suspend fun allCalorieEntries(): List<CalorieEntry>

    /** Adds the weigh-in if its id is 0, otherwise replaces the one with that id. */
    suspend fun saveWeighIn(weighIn: WeighIn): Undo

    suspend fun deleteWeighIn(id: Long): Undo

    /** Adds the entry if its id is 0, otherwise replaces the one with that id. */
    suspend fun saveCalorieEntry(entry: CalorieEntry): Undo

    suspend fun deleteCalorieEntry(id: Long): Undo

    /** Adds all of [data] as new entries. */
    suspend fun add(data: LogData): Undo

    /** Removes every entry and puts [data] in their place. */
    suspend fun replaceAll(data: LogData): Undo

    /** Like [replaceAll], but only for weigh-ins. */
    suspend fun replaceWeighIns(weighIns: List<WeighIn>): Undo
}

class RoomLogRepository(database: AppDatabase) : LogRepository {
    private val weightDao = database.weightDao()
    private val calorieDao = database.calorieDao()
    private val bulkDao = database.bulkDao()

    override val weighIns: Flow<List<WeighIn>> =
        weightDao.observeAll().map { list -> list.map { it.toModel() } }

    override val calorieEntries: Flow<List<CalorieEntry>> =
        calorieDao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun allWeighIns(): List<WeighIn> = weightDao.all().map { it.toModel() }

    override suspend fun allCalorieEntries(): List<CalorieEntry> =
        calorieDao.all().map { it.toModel() }

    override suspend fun add(data: LogData): Undo {
        val (weightIds, calorieIds) = bulkDao.add(
            data.weighIns.map { it.copy(id = 0).toEntity() },
            data.calorieEntries.map { it.copy(id = 0).toEntity() },
        )
        return { bulkDao.remove(weightIds, calorieIds) }
    }

    override suspend fun replaceAll(data: LogData): Undo {
        val (weights, calories) = bulkDao.replaceAll(
            data.weighIns.map { it.copy(id = 0).toEntity() },
            data.calorieEntries.map { it.copy(id = 0).toEntity() },
        )
        return { bulkDao.replaceAll(weights, calories) }
    }

    override suspend fun replaceWeighIns(weighIns: List<WeighIn>): Undo {
        val before = bulkDao.replaceWeights(weighIns.map { it.copy(id = 0).toEntity() })
        return { bulkDao.replaceWeights(before) }
    }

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

    override suspend fun saveCalorieEntry(entry: CalorieEntry): Undo {
        if (entry.id == 0L) {
            val id = calorieDao.insert(entry.toEntity())
            return { calorieDao.delete(id) }
        }
        val previous = calorieDao.find(entry.id)
        if (previous == null) {
            calorieDao.insert(entry.toEntity())
            return { calorieDao.delete(entry.id) }
        }
        calorieDao.update(entry.toEntity())
        return { calorieDao.update(previous) }
    }

    override suspend fun deleteCalorieEntry(id: Long): Undo {
        val previous = calorieDao.find(id) ?: return {}
        calorieDao.delete(id)
        return { calorieDao.insert(previous) }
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

private fun CalorieEntity.toModel() = CalorieEntry(
    id = id,
    date = LocalDate.ofEpochDay(date),
    kcal = kcal,
    expression = expression,
    note = note,
)

private fun CalorieEntry.toEntity() = CalorieEntity(
    id = id,
    date = date.toEpochDay(),
    kcal = kcal,
    expression = expression,
    note = note,
)
