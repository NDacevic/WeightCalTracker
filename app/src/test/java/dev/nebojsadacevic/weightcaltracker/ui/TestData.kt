package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import java.time.LocalDate

/** Watches [flow] for the rest of the test, as a screen would, so that a view model's state is worked out. */
fun TestScope.watch(flow: Flow<*>, dispatcher: TestDispatcher): Job =
    backgroundScope.launch(dispatcher) { flow.collect {} }

/** One weigh-in at 07:00 on each of [count] days up to [last], the newest the lightest. */
suspend fun FakeRepository.givenWeighIns(last: LocalDate, count: Int, newestGrams: Int = 90_000, stepGrams: Int = 100) {
    repeat(count) { age ->
        saveWeighIn(WeighIn(measuredAt = last.minusDays(age.toLong()).atTime(7, 0), grams = newestGrams + age * stepGrams))
    }
}

suspend fun FakeRepository.givenCalories(date: LocalDate, kcal: Int) {
    saveCalorieEntry(CalorieEntry(date = date, kcal = kcal, expression = "$kcal"))
}
