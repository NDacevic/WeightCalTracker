package dev.nebojsadacevic.weightcaltracker.data

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodUnit
import dev.nebojsadacevic.weightcaltracker.domain.Goal
import dev.nebojsadacevic.weightcaltracker.domain.GoalType
import dev.nebojsadacevic.weightcaltracker.domain.LogData
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

// Conversions between the database rows and the app's models.

internal fun WeightEntity.toModel() = WeighIn(
    id = id,
    measuredAt = LocalDateTime.ofEpochSecond(measuredAt, 0, ZoneOffset.UTC),
    grams = weightGrams,
    expression = expression,
    bodyFatTenths = bodyFatTenths,
    note = note,
)

internal fun WeighIn.toEntity() = WeightEntity(
    id = id,
    measuredAt = measuredAt.toEpochSecond(ZoneOffset.UTC),
    date = measuredAt.toLocalDate().toEpochDay(),
    weightGrams = grams,
    expression = expression,
    bodyFatTenths = bodyFatTenths,
    note = note,
)

internal fun CalorieEntity.toModel() = CalorieEntry(
    id = id,
    date = LocalDate.ofEpochDay(date),
    kcal = kcal,
    expression = expression,
    note = note,
    guess = guess,
)

internal fun CalorieEntry.toEntity() = CalorieEntity(
    id = id,
    date = date.toEpochDay(),
    kcal = kcal,
    expression = expression,
    note = note,
    guess = guess,
)

internal fun GoalEntity.toModel() = Goal(
    id = id,
    type = GoalType.valueOf(type),
    startDate = LocalDate.ofEpochDay(startDate),
    endDate = endDate?.let(LocalDate::ofEpochDay),
    targetGrams = targetGrams,
    weeklyRateGrams = weeklyRateGrams,
    rangeGrams = rangeGrams,
)

internal fun Goal.toEntity() = GoalEntity(
    id = id,
    type = type.name,
    startDate = startDate.toEpochDay(),
    endDate = endDate?.toEpochDay(),
    targetGrams = targetGrams,
    weeklyRateGrams = weeklyRateGrams,
    rangeGrams = rangeGrams,
)

internal fun FoodEntity.toModel() = Food(
    id = id,
    name = name,
    category = category,
    unit = FoodUnit.valueOf(unit),
    kcal = kcal,
    itemName = itemName,
    lastUsed = lastUsed?.let { LocalDateTime.ofEpochSecond(it, 0, ZoneOffset.UTC) },
)

internal fun Food.toEntity() = FoodEntity(
    id = id,
    name = name,
    category = category,
    unit = unit.name,
    kcal = kcal,
    itemName = itemName,
    lastUsed = lastUsed?.toEpochSecond(ZoneOffset.UTC),
)

internal fun Rows.toModel() = LogData(
    weighIns = weights.map { it.toModel() },
    calorieEntries = calories.map { it.toModel() },
    goals = goals.map { it.toModel() },
    foods = foods.map { it.toModel() },
)

/** Rows for everything in [LogData], as new rows that the database gives ids to. */
internal fun LogData.toNewRows() = Rows(
    weights = weighIns.map { it.copy(id = 0).toEntity() },
    calories = calorieEntries.map { it.copy(id = 0).toEntity() },
    goals = goals.map { it.copy(id = 0).toEntity() },
    foods = foods.map { it.copy(id = 0).toEntity() },
)
