package dev.nebojsadacevic.weightcaltracker.data

import android.content.Context
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import androidx.room3.Update
import androidx.sqlite.driver.AndroidSQLiteDriver
import kotlinx.coroutines.flow.Flow

// Any change to these tables needs a new database version and a migration,
// otherwise logged data cannot be read by the updated app.

@Entity(tableName = "weight_entry", indices = [Index("date")])
data class WeightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Local wall-clock time as seconds since 1970, without any time zone. */
    @ColumnInfo(name = "measured_at") val measuredAt: Long,
    /** Epoch day of [measuredAt]. */
    val date: Long,
    @ColumnInfo(name = "weight_grams") val weightGrams: Int,
    val expression: String?,
    @ColumnInfo(name = "body_fat_tenths") val bodyFatTenths: Int?,
    val note: String?,
)

@Entity(tableName = "calorie_entry", indices = [Index("date")])
data class CalorieEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Epoch day. */
    val date: Long,
    val kcal: Int,
    val expression: String,
    val note: String?,
    /** The calories are a guess (version 5). */
    @ColumnInfo(defaultValue = "0") val guess: Boolean = false,
)

@Entity(tableName = "goal")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The name of a [dev.nebojsadacevic.weightcaltracker.domain.GoalType]. */
    val type: String,
    /** Epoch day. */
    @ColumnInfo(name = "start_date") val startDate: Long,
    /** Epoch day; null while the goal is active. */
    @ColumnInfo(name = "end_date") val endDate: Long?,
    @ColumnInfo(name = "target_grams") val targetGrams: Int,
    @ColumnInfo(name = "weekly_rate_grams") val weeklyRateGrams: Int,
    @ColumnInfo(name = "range_grams") val rangeGrams: Int,
)

/** A saved food (PLAN 3.2). */
@Entity(tableName = "food")
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Null when the food has no category. */
    val category: String?,
    /** The name of a [dev.nebojsadacevic.weightcaltracker.domain.FoodUnit]. */
    val unit: String,
    val kcal: Int,
    @ColumnInfo(name = "item_name") val itemName: String?,
    /** Local wall-clock time as seconds since 1970, without any time zone; null if never picked. */
    @ColumnInfo(name = "last_used") val lastUsed: Long?,
)

/** Every goal, oldest first. */
private const val ALL_GOALS = "SELECT * FROM goal ORDER BY start_date, id"

/** Every weigh-in, oldest first. */
private const val ALL_WEIGHTS = "SELECT * FROM weight_entry ORDER BY measured_at"

/** Every calorie entry, in the order they were logged. */
private const val ALL_CALORIES = "SELECT * FROM calorie_entry ORDER BY date, id"

/** Every saved food, in the order they were saved. */
private const val ALL_FOODS = "SELECT * FROM food ORDER BY id"

@Dao
interface FoodDao {
    @Query(ALL_FOODS)
    fun observeAll(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun find(id: Long): FoodEntity?

    @Insert
    suspend fun insert(entity: FoodEntity): Long

    @Update
    suspend fun update(entity: FoodEntity)

    @Query("DELETE FROM food WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE food SET last_used = :lastUsed WHERE id = :id")
    suspend fun markUsed(id: Long, lastUsed: Long)
}

@Dao
interface GoalDao {
    @Query(ALL_GOALS)
    fun observeAll(): Flow<List<GoalEntity>>

    @Query(ALL_GOALS)
    suspend fun all(): List<GoalEntity>

    @Insert
    suspend fun insert(entity: GoalEntity): Long

    @Query("UPDATE goal SET end_date = :endDate WHERE end_date IS NULL")
    suspend fun endActive(endDate: Long)

    @Query("DELETE FROM goal")
    suspend fun clear()

    /** Ends the active goal, if there is one, and makes [entity] the active goal. */
    @Transaction
    suspend fun replaceActive(entity: GoalEntity, today: Long): Long {
        endActive(today)
        return insert(entity)
    }

    /** Puts [entities] in place of every goal. */
    @Transaction
    suspend fun replaceAll(entities: List<GoalEntity>) {
        clear()
        entities.forEach { insert(it.copy(id = 0)) }
    }
}

@Dao
interface WeightDao {
    @Query(ALL_WEIGHTS)
    fun observeAll(): Flow<List<WeightEntity>>

    @Query(ALL_WEIGHTS)
    suspend fun all(): List<WeightEntity>

    @Query("SELECT * FROM weight_entry WHERE id = :id")
    suspend fun find(id: Long): WeightEntity?

    @Insert
    suspend fun insert(entity: WeightEntity): Long

    @Update
    suspend fun update(entity: WeightEntity)

    @Query("DELETE FROM weight_entry WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface CalorieDao {
    @Query(ALL_CALORIES)
    fun observeAll(): Flow<List<CalorieEntity>>

    @Query(ALL_CALORIES)
    suspend fun all(): List<CalorieEntity>

    @Query("SELECT * FROM calorie_entry WHERE id = :id")
    suspend fun find(id: Long): CalorieEntity?

    @Insert
    suspend fun insert(entity: CalorieEntity): Long

    @Update
    suspend fun update(entity: CalorieEntity)

    @Query("DELETE FROM calorie_entry WHERE id = :id")
    suspend fun delete(id: Long)

    /** Marks every entry of [date] (an epoch day) as a guess, or none of them. */
    @Query("UPDATE calorie_entry SET guess = :guess WHERE date = :date")
    suspend fun setGuess(date: Long, guess: Boolean)
}

/** Rows of the four tables, as read or to be written together. */
data class Rows(
    val weights: List<WeightEntity> = emptyList(),
    val calories: List<CalorieEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val foods: List<FoodEntity> = emptyList(),
)

/** The ids of rows added together, so that they can be removed together. */
data class RowIds(
    val weights: List<Long>,
    val calories: List<Long>,
    val goals: List<Long>,
    val foods: List<Long> = emptyList(),
)

/**
 * Changes to many entries at once. Each change covers weigh-ins, calorie entries, goals
 * and saved foods in one transaction, so it is applied completely or not at all.
 */
@Dao
interface BulkDao {
    @Insert
    suspend fun insertWeights(entities: List<WeightEntity>): List<Long>

    @Insert
    suspend fun insertCalories(entities: List<CalorieEntity>): List<Long>

    @Insert
    suspend fun insertGoals(entities: List<GoalEntity>): List<Long>

    @Insert
    suspend fun insertFoods(entities: List<FoodEntity>): List<Long>

    @Query("DELETE FROM weight_entry WHERE id IN (:ids)")
    suspend fun deleteWeights(ids: List<Long>)

    @Query("DELETE FROM calorie_entry WHERE id IN (:ids)")
    suspend fun deleteCalories(ids: List<Long>)

    @Query("DELETE FROM goal WHERE id IN (:ids)")
    suspend fun deleteGoals(ids: List<Long>)

    @Query("DELETE FROM food WHERE id IN (:ids)")
    suspend fun deleteFoods(ids: List<Long>)

    @Query("DELETE FROM weight_entry")
    suspend fun clearWeights()

    @Query("DELETE FROM calorie_entry")
    suspend fun clearCalories()

    @Query("DELETE FROM goal")
    suspend fun clearGoals()

    @Query("DELETE FROM food")
    suspend fun clearFoods()

    @Query(ALL_WEIGHTS)
    suspend fun weights(): List<WeightEntity>

    @Query(ALL_CALORIES)
    suspend fun calories(): List<CalorieEntity>

    @Query(ALL_GOALS)
    suspend fun goals(): List<GoalEntity>

    @Query(ALL_FOODS)
    suspend fun foods(): List<FoodEntity>

    /** Everything, read at one moment. */
    @Transaction
    suspend fun snapshot(): Rows = Rows(weights(), calories(), goals(), foods())

    /** Returns the ids of the added rows. */
    @Transaction
    suspend fun add(rows: Rows): RowIds = RowIds(
        insertWeights(rows.weights), insertCalories(rows.calories), insertGoals(rows.goals), insertFoods(rows.foods),
    )

    @Transaction
    suspend fun remove(ids: RowIds) {
        // A statement takes only a limited number of values.
        ids.weights.chunked(500).forEach { deleteWeights(it) }
        ids.calories.chunked(500).forEach { deleteCalories(it) }
        ids.goals.chunked(500).forEach { deleteGoals(it) }
        ids.foods.chunked(500).forEach { deleteFoods(it) }
    }

    /** Returns the weigh-ins that were there before. */
    @Transaction
    suspend fun replaceWeights(entities: List<WeightEntity>): List<WeightEntity> {
        val before = weights()
        clearWeights()
        insertWeights(entities)
        return before
    }

    /** Puts [rows] in place of every row of the four tables. Returns what was there before. */
    @Transaction
    suspend fun replaceAll(rows: Rows): Rows {
        val before = snapshot()
        clearWeights()
        clearCalories()
        clearGoals()
        clearFoods()
        add(rows)
        return before
    }
}

@Database(entities = [WeightEntity::class, CalorieEntity::class, GoalEntity::class, FoodEntity::class], version = 5)
abstract class AppDatabase : RoomDatabase() {
    abstract fun weightDao(): WeightDao

    abstract fun calorieDao(): CalorieDao

    abstract fun bulkDao(): BulkDao

    abstract fun goalDao(): GoalDao

    abstract fun foodDao(): FoodDao

    companion object {
        fun open(context: Context, name: String = "weightcaltracker.db"): AppDatabase =
            Room.databaseBuilder<AppDatabase>(context, name)
                .setDriver(AndroidSQLiteDriver())
                .addMigrations(CaloriesBecomeEntries, AddGoals, AddFoods, AddGuesses)
                .build()
    }
}
