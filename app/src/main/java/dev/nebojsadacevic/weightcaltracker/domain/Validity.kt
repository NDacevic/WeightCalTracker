package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal

/*
 * The limits every stored entry keeps to: the same as the editor and the goal form enforce.
 * Entries that come from a file, such as a restored backup, are checked against them, so
 * that a damaged or edited file cannot put values into the app that it could not hold.
 */

/** The longest note a weigh-in or calorie entry can have, in characters. */
const val MAX_NOTE_LENGTH = 1_000

/** Whether this weigh-in keeps to the limits of the weight, body fat and note fields. */
fun WeighIn.isValid(): Boolean =
    BigDecimal(grams).movePointLeft(3) in NumberField.WEIGHT &&
        (bodyFatTenths == null || BigDecimal(bodyFatTenths).movePointLeft(1) in NumberField.BODY_FAT) &&
        (expression == null || expression.length <= Expression.MAX_LENGTH) &&
        (note == null || note.length <= MAX_NOTE_LENGTH)

/** Whether this calorie entry keeps to the limits of the calorie and note fields. */
fun CalorieEntry.isValid(): Boolean =
    BigDecimal(kcal) in NumberField.CALORIES && expression.length <= Expression.MAX_LENGTH &&
        (note == null || note.length <= MAX_NOTE_LENGTH)

/**
 * Whether this goal could have come from the goal form: a target weight the weight field
 * accepts, a rate (lose and gain) and range from 0.1 kg up to their limits, and an end
 * that is not before the start.
 */
fun Goal.isValid(): Boolean {
    val minRate = if (type == GoalType.MAINTAIN) 0 else GRAMS_PER_TENTH_KG
    return BigDecimal(targetGrams).movePointLeft(3) in NumberField.WEIGHT &&
        weeklyRateGrams in minRate..MAX_WEEKLY_RATE_GRAMS &&
        rangeGrams in GRAMS_PER_TENTH_KG..MAX_RANGE_GRAMS &&
        (endDate == null || !endDate.isBefore(startDate))
}

/** Whether this food could have come from the food form. */
fun Food.isValid(): Boolean =
    name.isNotBlank() && name.length <= MAX_FOOD_NAME_LENGTH &&
        (category == null || (category.isNotBlank() && category.length <= MAX_FOOD_NAME_LENGTH)) &&
        kcal in 0..MAX_FOOD_KCAL &&
        (itemName == null || (unit == FoodUnit.PER_ITEM && itemName.isNotBlank() && itemName.length <= MAX_FOOD_NAME_LENGTH))
