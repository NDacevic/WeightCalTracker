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

@Database(entities = [WeightEntity::class, CalorieEntity::class], version = 2)
abstract class AppDatabase : RoomDatabase() {
    abstract fun weightDao(): WeightDao

    abstract fun calorieDao(): CalorieDao

    companion object {
        fun open(context: Context, name: String = "weightcaltracker.db"): AppDatabase =
            Room.databaseBuilder<AppDatabase>(context, name)
                .setDriver(AndroidSQLiteDriver())
                .addMigrations(CaloriesBecomeEntries)
                .build()
    }
}
