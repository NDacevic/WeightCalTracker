package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.compose.ui.graphics.Color
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.DietPhase
import dev.nebojsadacevic.weightcaltracker.domain.FixedPart
import dev.nebojsadacevic.weightcaltracker.domain.ReverseSchedule
import dev.nebojsadacevic.weightcaltracker.domain.TargetAverage
import dev.nebojsadacevic.weightcaltracker.domain.weekTotal
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.UiText
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.uiPlural
import dev.nebojsadacevic.weightcaltracker.ui.uiText

/** How a tile's status or detail is coloured. */
enum class Tone { QUIET, SKY, EMERALD, ROSE }

/** A small status in a tile's corner, such as "Needs input". */
data class TilePill(val text: UiText, val tone: Tone)

/**
 * What a tile shows of its calculator: a [figure], a [detail] line under it, and a [pill] in
 * place of the chevron.
 *
 * @param hero the figure is the answer, shown big; otherwise it is smaller.
 * @param quiet the figure is not an answer yet, such as the week's budget.
 */
data class TileSummary(
    val figure: UiText,
    val detail: UiText? = null,
    val pill: TilePill? = null,
    val hero: Boolean = false,
    val quiet: Boolean = false,
    val detailTone: Tone = Tone.QUIET,
) {
    /** The detail's colour; on the cobalt tile it is always the soft sky blue. */
    fun detailColor(featured: Boolean): Color = when {
        featured -> Ocean.SkySoft
        detailTone == Tone.ROSE -> Ocean.Rose
        detailTone == Tone.EMERALD -> Ocean.Emerald
        detailTone == Tone.SKY -> Ocean.Sky
        else -> Ocean.Mist
    }
}

private val NeedsInput = TilePill(uiText(R.string.needs_input), Tone.QUIET)
private val NotPossible = TilePill(uiText(R.string.not_possible), Tone.ROSE)
private val Dash = UiText.Raw("–")

fun tileSummary(calculator: Calculator, state: CalculatorsUiState): TileSummary = when (calculator) {
    Calculator.TARGET_AVERAGE -> targetAverageTile(state)
    Calculator.WHAT_IF -> whatIfTile(state)
    Calculator.WEEK_SPLIT -> weekSplitTile(state)
    Calculator.TRAINING -> trainingTile(state)
    Calculator.DIET_BREAK -> dietBreakTile(state)
    Calculator.REVERSE_DIET -> reverseDietTile(state)
}

private fun targetAverageTile(state: CalculatorsUiState): TileSummary = when (val answer = state.targetAverage) {
    null -> TileSummary(Dash, pill = NeedsInput, hero = true, quiet = true)
    is TargetAverage.PerDay -> {
        val left = state.input(CalcInput.TARGET_DAYS_LEFT).number ?: 0
        TileSummary(
            UiText.Raw(answer.kcal.toString()),
            uiText(R.string.tile_per_day_left, uiPlural(R.plurals.days, left)),
            hero = true,
        )
    }
    is TargetAverage.AlreadyOver -> TileSummary(
        UiText.Raw(answer.endAverage.toString()),
        uiText(R.string.tile_above_target, answer.overBy),
        pill = TilePill(uiText(R.string.already_over), Tone.ROSE),
        hero = true,
    )
}

private fun whatIfTile(state: CalculatorsUiState): TileSummary {
    val average = state.whatIf ?: return TileSummary(Dash, pill = NeedsInput, hero = true, quiet = true)
    val difference = state.app.target?.let { average - it }
    return TileSummary(
        UiText.Raw(average.toString()),
        when {
            difference == null -> uiText(R.string.kcal_per_day_short)
            difference > 0 -> uiText(R.string.tile_above_target, difference)
            difference < 0 -> uiText(R.string.tile_below_target, -difference)
            else -> uiText(R.string.on_the_target)
        },
        hero = true,
        detailTone = when {
            difference == null -> Tone.QUIET
            difference > 0 -> Tone.ROSE
            difference < 0 -> Tone.SKY
            else -> Tone.EMERALD
        },
    )
}

/** The week's budget at the average typed, while the calculator has no answer yet. */
private fun budget(average: Int?, pill: TilePill): TileSummary =
    TileSummary(average?.let { UiText.Raw(weekTotal(it).toString()) } ?: Dash, uiText(R.string.week_budget), pill, quiet = true)

private fun weekSplitTile(state: CalculatorsUiState): TileSummary {
    val average = state.input(CalcInput.SPLIT_AVERAGE).number
    val split = state.weekSplit
    return when {
        split != null -> TileSummary(
            UiText.Raw(split.toString()),
            uiText(if (state.fixedPart == FixedPart.WEEKDAYS) R.string.per_weekend_day else R.string.per_weekday),
        )
        state.complete(Calculator.WEEK_SPLIT) -> budget(average, NotPossible)
        else -> budget(average, NeedsInput)
    }
}

private fun trainingTile(state: CalculatorsUiState): TileSummary {
    val split = state.training
    return when {
        split != null -> TileSummary(
            uiText(R.string.rest_and_training, split.restKcal, split.trainingKcal),
            uiText(R.string.rest_slash_training),
        )
        state.complete(Calculator.TRAINING) -> budget(state.input(CalcInput.TRAINING_AVERAGE).number, NotPossible)
        else -> budget(state.input(CalcInput.TRAINING_AVERAGE).number, NeedsInput)
    }
}

private fun dietBreakTile(state: CalculatorsUiState): TileSummary {
    val plan = state.dietBreak ?: return TileSummary(Dash, pill = NeedsInput, quiet = true)
    val date = UiText.Raw(Formats.date(plan.breakStart))
    return when (plan.phase) {
        DietPhase.NOT_STARTED -> TileSummary(uiText(R.string.not_started), date, TilePill(uiText(R.string.not_started), Tone.QUIET))
        DietPhase.DIETING -> TileSummary(
            uiText(R.string.week_of_weeks_short, plan.week, plan.weeks),
            date,
            TilePill(uiPlural(R.plurals.in_weeks_short, plan.weeksToBreak), Tone.SKY),
        )
        DietPhase.BREAK_DUE -> TileSummary(
            uiText(R.string.week_of_weeks_short, plan.week, plan.weeks),
            date,
            TilePill(uiText(if (state.onBreak) R.string.on_break else R.string.break_due), Tone.EMERALD),
        )
        DietPhase.BREAK_PASSED -> TileSummary(
            uiText(R.string.week_of_weeks_short, plan.week, plan.weeks),
            date,
            TilePill(uiText(R.string.break_passed), Tone.QUIET),
        )
    }
}

private fun reverseDietTile(state: CalculatorsUiState): TileSummary = when (val reverse = state.reverseDiet) {
    is ReverseDietState.Running -> {
        val now = reverse.current?.let { reverse.schedule.steps[it].kcal } ?: reverse.plan.fromKcal
        TileSummary(
            uiText(R.string.from_to, now, reverse.plan.toKcal),
            uiPlural(R.plurals.step_every, reverse.plan.everyWeeks, reverse.plan.stepKcal, reverse.plan.everyWeeks),
            TilePill(uiText(R.string.running), Tone.EMERALD),
        )
    }
    is ReverseDietState.Finished -> TileSummary(
        UiText.Raw(reverse.plan.toKcal.toString()),
        UiText.Raw(Formats.date(reverse.schedule.last.date)),
        TilePill(uiText(R.string.finished), Tone.QUIET),
    )
    is ReverseDietState.Planning -> {
        val plan = reverse.plan
        val schedule = reverse.schedule
        when {
            plan == null || schedule == null -> TileSummary(Dash, pill = NeedsInput, quiet = true)
            schedule is ReverseSchedule.Steps -> TileSummary(
                uiText(R.string.from_to, plan.fromKcal, plan.toKcal),
                uiPlural(R.plurals.step_every, plan.everyWeeks, plan.stepKcal, plan.everyWeeks),
                TilePill(uiPlural(R.plurals.steps_count, schedule.steps.size), Tone.EMERALD),
            )
            else -> TileSummary(
                uiText(R.string.from_to, plan.fromKcal, plan.toKcal),
                pill = NotPossible,
                quiet = true,
            )
        }
    }
}
