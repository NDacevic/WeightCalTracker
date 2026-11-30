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
