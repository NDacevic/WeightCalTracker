package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.Burn
import dev.nebojsadacevic.weightcaltracker.domain.DietPhase
import dev.nebojsadacevic.weightcaltracker.domain.FixedPart
import dev.nebojsadacevic.weightcaltracker.domain.TargetAverage
import dev.nebojsadacevic.weightcaltracker.domain.weekTotal
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import kotlin.math.abs

/** What the open calculator answers, at the top of its sheet. */
@Composable
internal fun Answer(calculator: Calculator, state: CalculatorsUiState) {
    when (calculator) {
        Calculator.TARGET_AVERAGE -> TargetAverageAnswer(state)
        Calculator.WHAT_IF -> WhatIfAnswer(state)
        Calculator.WEEK_SPLIT -> WeekSplitAnswer(state)
        Calculator.TRAINING -> TrainingAnswer(state)
        Calculator.DIET_BREAK -> DietBreakAnswer(state)
        Calculator.REVERSE_DIET -> ReverseDietAnswer(state)
    }
}

@Composable
internal fun NeedsInput() {
    MessageBanner(null, stringResource(R.string.fill_in_inputs), alert = false)
}

@Composable
private fun TargetAverageAnswer(state: CalculatorsUiState) {
    when (val answer = state.targetAverage) {
        null -> NeedsInput()
        is TargetAverage.PerDay -> {
            val left = state.input(CalcInput.TARGET_DAYS_LEFT).number ?: 0
            AnswerBanner(
                label = stringResource(R.string.remaining_daily_allowance),
                value = answer.kcal.toString(),
                unit = stringResource(R.string.kcal_per_day_unit),
                detail = stringResource(R.string.kcal_total_over, answer.totalKcal, pluralStringResource(R.plurals.days, left, left)),
            )
        }
        is TargetAverage.AlreadyOver -> MessageBanner(
            stringResource(R.string.already_over),
            stringResource(R.string.ends_above_target, answer.endAverage, answer.overBy),
            alert = true,
        )
    }
}

@Composable
private fun WhatIfAnswer(state: CalculatorsUiState) {
    val average = state.whatIf ?: return NeedsInput()
    AnswerBanner(
        label = stringResource(R.string.projected_average),
        value = average.toString(),
        unit = stringResource(R.string.kcal_per_day_unit),
        detail = state.app.target?.let { target ->
            val difference = average - target
            when {
                difference > 0 -> stringResource(R.string.above_target_by, difference)
                difference < 0 -> stringResource(R.string.below_target_by, abs(difference))
                else -> stringResource(R.string.on_the_target)
            }
        },
    )
}

@Composable
private fun WeekSplitAnswer(state: CalculatorsUiState) {
    val average = state.input(CalcInput.SPLIT_AVERAGE).number
    val split = state.weekSplit
    when {
        split != null && average != null -> AnswerBanner(
            label = stringResource(if (state.fixedPart == FixedPart.WEEKDAYS) R.string.per_weekend_day else R.string.per_weekday),
            value = split.toString(),
            unit = stringResource(R.string.unit_kcal),
            detail = stringResource(R.string.week_total, weekTotal(average)),
        )
        state.complete(Calculator.WEEK_SPLIT) && average != null -> MessageBanner(
            stringResource(R.string.not_possible),
            stringResource(R.string.fixed_part_too_much, weekTotal(average)),
            alert = true,
        )
        else -> NeedsInput()
    }
}

@Composable
private fun TrainingAnswer(state: CalculatorsUiState) {
    val split = state.training
    val days = state.input(CalcInput.TRAINING_DAYS).number
    when {
        split != null && days != null -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnswerBanner(
                label = stringResource(R.string.rest_days_label, 7 - days),
                value = split.restKcal.toString(),
                unit = stringResource(R.string.unit_kcal),
                detail = null,
                modifier = Modifier.weight(1f),
                container = Ocean.Elevated,
            )
            AnswerBanner(
                label = stringResource(R.string.training_days_label, days),
                value = split.trainingKcal.toString(),
                unit = stringResource(R.string.unit_kcal),
                detail = null,
                modifier = Modifier.weight(1f),
            )
        }
        state.complete(Calculator.TRAINING) -> MessageBanner(
            stringResource(R.string.not_possible),
            stringResource(R.string.rest_too_little),
            alert = true,
        )
        else -> NeedsInput()
    }
}

@Composable
private fun DietBreakAnswer(state: CalculatorsUiState) {
    val plan = state.dietBreak ?: return NeedsInput()
    val breakDate = Formats.date(plan.breakStart)
    val burn = (state.app.burn as? Burn.Estimated)?.estimate?.kcal
    AnswerBanner(
        label = stringResource(R.string.diet_progress),
        value = when (plan.phase) {
            DietPhase.NOT_STARTED -> stringResource(R.string.not_started)
            else -> stringResource(R.string.week_of_weeks, plan.week, plan.weeks)
        },
        unit = null,
        detail = listOfNotNull(
            when (plan.phase) {
                DietPhase.NOT_STARTED -> stringResource(R.string.diet_starts_on, state.dietStart.date?.let(Formats::date).orEmpty())
                DietPhase.DIETING -> stringResource(
                    R.string.break_in,
                    pluralStringResource(R.plurals.weeks_count, plan.weeksToBreak, plan.weeksToBreak),
                    breakDate,
                )
                DietPhase.BREAK_DUE -> stringResource(R.string.break_due_now, breakDate)
                DietPhase.BREAK_PASSED -> stringResource(R.string.break_was_due, breakDate)
            },
            burn?.let { stringResource(R.string.break_kcal, it) },
        ).joinToString("\n"),
    )
}

/** Weekdays fixed or weekends fixed, above the weekdays and weekends inputs. */
@Composable
internal fun FixedPartChoice(selected: FixedPart, onSelect: (FixedPart) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FixedPart.entries.forEach { part ->
            val on = part == selected
            Surface(
                selected = on,
                onClick = { onSelect(part) },
                modifier = Modifier.weight(1f).height(36.dp).testTag("fixed ${part.name.lowercase()}"),
                shape = RoundedCornerShape(12.dp),
                color = if (on) Ocean.CyanSoft else Ocean.Abyss,
                contentColor = if (on) Ocean.Sky else Ocean.Mist,
                border = BorderStroke(1.dp, if (on) Ocean.Sky else Ocean.Border),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(if (part == FixedPart.WEEKDAYS) R.string.weekdays_fixed else R.string.weekends_fixed),
                        style = OceanType.LabelSmall,
                    )
                }
            }
        }
    }
}
