package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Food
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

    /** The saved foods, in the order they were saved. */
    val foods: Flow<List<Food>>

    /** Adds the food if its id is 0, otherwise replaces the one with that id. Returns its id. */
    suspend fun saveFood(food: Food): Long

    suspend fun deleteFood(id: Long): Undo

    /** Notes that the food was picked [at] that time, for the recently used foods. */
    suspend fun markFoodUsed(id: Long, at: LocalDateTime)

    /** Every weigh-in, calorie entry, goal and saved food, read at one moment. */
    suspend fun snapshot(): LogData

    /** Adds the weigh-in if its id is 0, otherwise replaces the one with that id. */
    suspend fun saveWeighIn(weighIn: WeighIn): Undo

    suspend fun deleteWeighIn(id: Long): Undo

    /** Adds the entry if its id is 0, otherwise replaces the one with that id. */
    suspend fun saveCalorieEntry(entry: CalorieEntry): Undo

    suspend fun deleteCalorieEntry(id: Long): Undo

    /** Marks all of [date]'s calorie entries as a guess, or none of them. */
    suspend fun setDayGuess(date: LocalDate, guess: Boolean)

    /** Adds all of [data], goals and foods included, as new entries in one step. */
    suspend fun add(data: LogData): Undo

    /** Removes every weigh-in, calorie entry, goal and food and puts [data] in their place, in one step. */
    suspend fun replaceAll(data: LogData): Undo

    /** Like [replaceAll], but only for weigh-ins. */
    suspend fun replaceWeighIns(weighIns: List<WeighIn>): Undo
}

class RoomLogRepository(database: AppDatabase) : LogRepository {
    private val weightDao = database.weightDao()
    private val calorieDao = database.calorieDao()
    private val bulkDao = database.bulkDao()
    private val foodDao = database.foodDao()

    override val foods: Flow<List<Food>> = foodDao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun saveFood(food: Food): Long {
        val entity = food.toEntity()
        if (food.id != 0L && foodDao.find(food.id) != null) {
            foodDao.update(entity)
            return food.id
        }
        return foodDao.insert(entity.copy(id = 0))
    }

    override suspend fun deleteFood(id: Long): Undo =
        delete(id, foodDao::find, foodDao::delete, foodDao::insert)

    override suspend fun markFoodUsed(id: Long, at: LocalDateTime) =
        foodDao.markUsed(id, at.toEpochSecond(ZoneOffset.UTC))

    override val weighIns: Flow<List<WeighIn>> =
        weightDao.observeAll().map { list -> list.map { it.toModel() } }

    override val calorieEntries: Flow<List<CalorieEntry>> =
        calorieDao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun allWeighIns(): List<WeighIn> = weightDao.all().map { it.toModel() }

    override suspend fun allCalorieEntries(): List<CalorieEntry> =
        calorieDao.all().map { it.toModel() }

    override suspend fun snapshot(): LogData = bulkDao.snapshot().toModel()

    override suspend fun add(data: LogData): Undo {
        val ids = bulkDao.add(data.toNewRows())
        return { bulkDao.remove(ids) }
    }

    override suspend fun replaceAll(data: LogData): Undo {
        // The rows from before keep their ids, so that undo puts back exactly what was there.
        val before = bulkDao.replaceAll(data.toNewRows())
        return { bulkDao.replaceAll(before) }
    }

    override suspend fun replaceWeighIns(weighIns: List<WeighIn>): Undo {
        val before = bulkDao.replaceWeights(weighIns.map { it.copy(id = 0).toEntity() })
        return { bulkDao.replaceWeights(before) }
    }

    override suspend fun saveWeighIn(weighIn: WeighIn): Undo = save(
        weighIn.id, weighIn.toEntity(),
        weightDao::find, weightDao::insert, weightDao::update, weightDao::delete,
    )

    override suspend fun deleteWeighIn(id: Long): Undo =
        delete(id, weightDao::find, weightDao::delete, weightDao::insert)

    override suspend fun saveCalorieEntry(entry: CalorieEntry): Undo = save(
        entry.id, entry.toEntity(),
        calorieDao::find, calorieDao::insert, calorieDao::update, calorieDao::delete,
    )

    override suspend fun deleteCalorieEntry(id: Long): Undo =
        delete(id, calorieDao::find, calorieDao::delete, calorieDao::insert)

    override suspend fun setDayGuess(date: LocalDate, guess: Boolean) = calorieDao.setGuess(date.toEpochDay(), guess)

    /** Adds [entity] if [id] is 0 or no longer exists, otherwise replaces the saved one. */
    private suspend fun <E> save(
        id: Long,
        entity: E,
        find: suspend (Long) -> E?,
        insert: suspend (E) -> Long,
        update: suspend (E) -> Unit,
        delete: suspend (Long) -> Unit,
    ): Undo {
        val previous = if (id == 0L) null else find(id)
        if (previous == null) {
            val newId = insert(entity)
            return { delete(newId) }
        }
        update(entity)
        return { update(previous) }
    }

    private suspend fun <E> delete(
        id: Long,
        find: suspend (Long) -> E?,
        delete: suspend (Long) -> Unit,
        insert: suspend (E) -> Long,
    ): Undo {
        val previous = find(id) ?: return {}
        delete(id)
        return { insert(previous) }
    }
}
