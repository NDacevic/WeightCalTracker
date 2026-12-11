package dev.nebojsadacevic.weightcaltracker.domain

/** Grams in a tenth of a kilogram, the step of the weights typed into the app. */
const val GRAMS_PER_TENTH_KG = 100

/** A weight in tenths of a kilogram, as the weight field reads it, in grams. */
fun tenthsToGrams(tenths: Int): Int = tenths * GRAMS_PER_TENTH_KG
