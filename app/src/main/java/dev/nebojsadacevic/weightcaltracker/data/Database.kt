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

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal ORDER BY start_date, id")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal ORDER BY start_date, id")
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
    @Query("SELECT * FROM weight_entry ORDER BY measured_at")
    fun observeAll(): Flow<List<WeightEntity>>

    @Query("SELECT * FROM weight_entry ORDER BY measured_at")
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
    @Query("SELECT * FROM calorie_entry ORDER BY date, id")
    fun observeAll(): Flow<List<CalorieEntity>>

    @Query("SELECT * FROM calorie_entry ORDER BY date, id")
    suspend fun all(): List<CalorieEntity>

    @Query("SELECT * FROM calorie_entry WHERE id = :id")
    suspend fun find(id: Long): CalorieEntity?

    @Insert
    suspend fun insert(entity: CalorieEntity): Long

    @Update
    suspend fun update(entity: CalorieEntity)

    @Query("DELETE FROM calorie_entry WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Changes to many entries at once, each applied completely or not at all. */
@Dao
interface BulkDao {
    @Insert
    suspend fun insertWeights(entities: List<WeightEntity>): List<Long>

    @Insert
    suspend fun insertCalories(entities: List<CalorieEntity>): List<Long>

    @Query("DELETE FROM weight_entry WHERE id IN (:ids)")
    suspend fun deleteWeights(ids: List<Long>)

    @Query("DELETE FROM calorie_entry WHERE id IN (:ids)")
    suspend fun deleteCalories(ids: List<Long>)

    @Query("DELETE FROM weight_entry")
    suspend fun clearWeights()

    @Query("DELETE FROM calorie_entry")
    suspend fun clearCalories()

    @Query("SELECT * FROM weight_entry")
    suspend fun weights(): List<WeightEntity>

    @Query("SELECT * FROM calorie_entry")
    suspend fun calories(): List<CalorieEntity>

    /** Returns the ids of the added rows. */
    @Transaction
    suspend fun add(
        weights: List<WeightEntity>,
        calories: List<CalorieEntity>,
    ): Pair<List<Long>, List<Long>> = insertWeights(weights) to insertCalories(calories)

    @Transaction
    suspend fun remove(weightIds: List<Long>, calorieIds: List<Long>) {
        // A statement takes only a limited number of values.
        weightIds.chunked(500).forEach { deleteWeights(it) }
        calorieIds.chunked(500).forEach { deleteCalories(it) }
    }

    /** Returns the weigh-ins that were there before. */
    @Transaction
    suspend fun replaceWeights(entities: List<WeightEntity>): List<WeightEntity> {
        val before = weights()
        clearWeights()
        insertWeights(entities)
        return before
    }

    /** Returns what was there before. */
    @Transaction
    suspend fun replaceAll(
        weights: List<WeightEntity>,
        calories: List<CalorieEntity>,
    ): Pair<List<WeightEntity>, List<CalorieEntity>> {
        val before = weights() to calories()
        clearWeights()
        clearCalories()
        insertWeights(weights)
        insertCalories(calories)
        return before
    }
}

@Database(entities = [WeightEntity::class, CalorieEntity::class, GoalEntity::class], version = 3)
abstract class AppDatabase : RoomDatabase() {
    abstract fun weightDao(): WeightDao

    abstract fun calorieDao(): CalorieDao

    abstract fun bulkDao(): BulkDao

    abstract fun goalDao(): GoalDao

    companion object {
        fun open(context: Context, name: String = "weightcaltracker.db"): AppDatabase =
            Room.databaseBuilder<AppDatabase>(context, name)
                .setDriver(AndroidSQLiteDriver())
                .addMigrations(CaloriesBecomeEntries, AddGoals)
                .build()
    }
}
