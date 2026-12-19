package dev.nebojsadacevic.weightcaltracker.data

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Version 2: a day's single calorie total becomes the first of its calorie entries. */
object CaloriesBecomeEntries : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `calorie_entry` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` INTEGER NOT NULL, " +
                "`kcal` INTEGER NOT NULL, `expression` TEXT NOT NULL, `note` TEXT)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_calorie_entry_date` ON `calorie_entry` (`date`)"
        )
        connection.execSQL(
            "INSERT INTO `calorie_entry` (`date`, `kcal`, `expression`) " +
                "SELECT `date`, `kcal`, `expression` FROM `calorie_day` ORDER BY `date`"
        )
        connection.execSQL("DROP TABLE `calorie_day`")
    }
}

/** Version 3: goals (PLAN 6). */
object AddGoals : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, " +
                "`start_date` INTEGER NOT NULL, `end_date` INTEGER, " +
                "`target_grams` INTEGER NOT NULL, `weekly_rate_grams` INTEGER NOT NULL, " +
                "`range_grams` INTEGER NOT NULL)"
        )
    }
}

/** Version 4: saved foods (PLAN 3.2). */
object AddFoods : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `food` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`category` TEXT, `unit` TEXT NOT NULL, `kcal` INTEGER NOT NULL, " +
                "`item_name` TEXT, `last_used` INTEGER)"
        )
    }
}

/** Version 5: a calorie entry can be a guess (PLAN 3.3); every earlier one was counted. */
object AddGuesses : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `calorie_entry` ADD COLUMN `guess` INTEGER NOT NULL DEFAULT 0")
    }
}
