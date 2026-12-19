package dev.nebojsadacevic.weightcaltracker

import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import dev.nebojsadacevic.weightcaltracker.data.AppDatabase
import dev.nebojsadacevic.weightcaltracker.data.RoomGoalRepository
import dev.nebojsadacevic.weightcaltracker.data.RoomLogRepository
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Opens a database as an earlier version of the app left it. */
class MigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "migration-test.db"

    @Before
    @After
    fun deleteDatabase() {
        context.deleteDatabase(name)
    }

    @Test
    fun dailyCalorieTotalsBecomeEntries() {
        val first = LocalDate.parse("2026-11-29")
        val second = LocalDate.parse("2026-11-30")
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val connection = AndroidSQLiteDriver().open(file.path)
        // Version 1, as in app/schemas/.../1.json
        listOf(
            "CREATE TABLE `weight_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`measured_at` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
                "`weight_grams` INTEGER NOT NULL, `expression` TEXT, " +
                "`body_fat_tenths` INTEGER, `note` TEXT)",
            "CREATE INDEX `index_weight_entry_date` ON `weight_entry` (`date`)",
            "CREATE TABLE `calorie_day` (`date` INTEGER NOT NULL, `kcal` INTEGER NOT NULL, " +
                "`expression` TEXT NOT NULL, PRIMARY KEY(`date`))",
            "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT INTO room_master_table VALUES (42, 'ec5ba363f0ddeba8bdc8dcdc714d62cc')",
            "INSERT INTO weight_entry (measured_at, date, weight_grams) " +
                "VALUES (0, 0, 95400)",
            "INSERT INTO calorie_day VALUES (${second.toEpochDay()}, 1800, '1800')",
            "INSERT INTO calorie_day VALUES (${first.toEpochDay()}, 1070, '450+620')",
            "PRAGMA user_version = 1",
        ).forEach(connection::execSQL)
        connection.close()

        val database = AppDatabase.open(context, name)
        try {
            runBlocking {
                val repository = RoomLogRepository(database)
                assertEquals(
                    listOf(
                        CalorieEntry(1, first, 1070, "450+620"),
                        CalorieEntry(2, second, 1800, "1800"),
                    ),
                    repository.allCalorieEntries(),
                )
                assertEquals(listOf(95_400), repository.allWeighIns().map { it.grams })
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun goalsAreAddedWithoutTouchingTheEntries() {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val connection = AndroidSQLiteDriver().open(file.path)
        // Version 2, as in app/schemas/.../2.json
        listOf(
            "CREATE TABLE `weight_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`measured_at` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
                "`weight_grams` INTEGER NOT NULL, `expression` TEXT, " +
                "`body_fat_tenths` INTEGER, `note` TEXT)",
            "CREATE INDEX `index_weight_entry_date` ON `weight_entry` (`date`)",
            "CREATE TABLE `calorie_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` INTEGER NOT NULL, `kcal` INTEGER NOT NULL, " +
                "`expression` TEXT NOT NULL, `note` TEXT)",
            "CREATE INDEX `index_calorie_entry_date` ON `calorie_entry` (`date`)",
            "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT INTO weight_entry (measured_at, date, weight_grams) VALUES (0, 0, 95400)",
            "PRAGMA user_version = 2",
        ).forEach(connection::execSQL)
        connection.close()

        val database = AppDatabase.open(context, name)
        try {
            runBlocking {
                assertEquals(listOf(95_400), RoomLogRepository(database).allWeighIns().map { it.grams })
                val goals = RoomGoalRepository(database)
                assertEquals(emptyList<Goal>(), goals.allGoals())
                goals.setGoal(Goal(type = GoalType.LOSE, startDate = LocalDate.parse("2026-12-01"), targetGrams = 80_000, weeklyRateGrams = 500), LocalDate.parse("2026-12-01"))
                assertEquals(1, goals.allGoals().size)
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun foodsAreAddedWithoutTouchingTheGoals() {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val connection = AndroidSQLiteDriver().open(file.path)
        // Version 3, as in app/schemas/.../3.json
        listOf(
            "CREATE TABLE `weight_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`measured_at` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
                "`weight_grams` INTEGER NOT NULL, `expression` TEXT, " +
                "`body_fat_tenths` INTEGER, `note` TEXT)",
            "CREATE INDEX `index_weight_entry_date` ON `weight_entry` (`date`)",
            "CREATE TABLE `calorie_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` INTEGER NOT NULL, `kcal` INTEGER NOT NULL, " +
                "`expression` TEXT NOT NULL, `note` TEXT)",
            "CREATE INDEX `index_calorie_entry_date` ON `calorie_entry` (`date`)",
            "CREATE TABLE `goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, " +
                "`start_date` INTEGER NOT NULL, `end_date` INTEGER, `target_grams` INTEGER NOT NULL, " +
                "`weekly_rate_grams` INTEGER NOT NULL, `range_grams` INTEGER NOT NULL)",
            "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT INTO goal (type, start_date, target_grams, weekly_rate_grams, range_grams) " +
                "VALUES ('LOSE', 20000, 80000, 500, 1000)",
            "PRAGMA user_version = 3",
        ).forEach(connection::execSQL)
        connection.close()

        val database = AppDatabase.open(context, name)
        try {
            runBlocking {
                assertEquals(1, RoomGoalRepository(database).allGoals().size)
                val log = RoomLogRepository(database)
                assertEquals(emptyList<Food>(), log.foods.first())
                val id = log.saveFood(Food(name = "Kiwi", unit = FoodUnit.PER_100_G, kcal = 56))
                log.markFoodUsed(id, LocalDateTime.parse("2026-12-16T12:00"))
                assertEquals(LocalDateTime.parse("2026-12-16T12:00"), log.foods.first().single().lastUsed)
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun calorieEntriesAreCountedUntilMarkedAsAGuess() {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val connection = AndroidSQLiteDriver().open(file.path)
        // Version 4, as in app/schemas/.../4.json
        listOf(
            "CREATE TABLE `weight_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`measured_at` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
                "`weight_grams` INTEGER NOT NULL, `expression` TEXT, " +
                "`body_fat_tenths` INTEGER, `note` TEXT)",
            "CREATE INDEX `index_weight_entry_date` ON `weight_entry` (`date`)",
            "CREATE TABLE `calorie_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` INTEGER NOT NULL, `kcal` INTEGER NOT NULL, " +
                "`expression` TEXT NOT NULL, `note` TEXT)",
            "CREATE INDEX `index_calorie_entry_date` ON `calorie_entry` (`date`)",
            "CREATE TABLE `goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, " +
                "`start_date` INTEGER NOT NULL, `end_date` INTEGER, `target_grams` INTEGER NOT NULL, " +
                "`weekly_rate_grams` INTEGER NOT NULL, `range_grams` INTEGER NOT NULL)",
            "CREATE TABLE `food` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`category` TEXT, `unit` TEXT NOT NULL, `kcal` INTEGER NOT NULL, " +
                "`item_name` TEXT, `last_used` INTEGER)",
            "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT INTO calorie_entry (date, kcal, expression, note) VALUES (20435, 850, '850', 'Lunch')",
            "PRAGMA user_version = 4",
        ).forEach(connection::execSQL)
        connection.close()

        val database = AppDatabase.open(context, name)
        try {
            runBlocking {
                val log = RoomLogRepository(database)
                val day = LocalDate.ofEpochDay(20435)
                assertEquals(
                    listOf(CalorieEntry(id = 1, date = day, kcal = 850, expression = "850", note = "Lunch")),
                    log.allCalorieEntries(),
                )
                log.setDayGuess(day, true)
                assertEquals(listOf(true), log.allCalorieEntries().map { it.guess })
            }
        } finally {
            database.close()
        }
    }
}
