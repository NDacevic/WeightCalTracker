package dev.nebojsadacevic.weightcaltracker.ui.calculators

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.components.Hairline
import dev.nebojsadacevic.weightcaltracker.ui.keypad.Keypad
import dev.nebojsadacevic.weightcaltracker.ui.keypad.SimpleKeypad
import dev.nebojsadacevic.weightcaltracker.ui.resolve
import dev.nebojsadacevic.weightcaltracker.ui.theme.Ocean
import dev.nebojsadacevic.weightcaltracker.ui.theme.OceanType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The open calculator, in a sheet over the launcher: its name, the answer, the inputs and,
 * while one is being typed into, the keypad. The answer stays above the inputs so that it is
 * in view while typing. Only the diet break, which takes a number of weeks, has the keypad
 * without operators.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorSheet(calculator: Calculator, state: CalculatorsUiState, viewModel: CalculatorsViewModel) {
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ModalBottomSheet(
        onDismissRequest = viewModel::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = shape,
        containerColor = Ocean.Surface,
        contentColor = Ocean.Ice,
        tonalElevation = 0.dp,
        scrimColor = Ocean.Abyss.copy(alpha = 0.75f),
        // The handle and the room for the navigation bar are inside the hairline below.
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        // The hairline goes round the content rather than the sheet: the sheet is moved into
        // place after it is drawn, so a border on it would not line up with what is seen.
        Column(
            Modifier
                .fillMaxWidth()
                .border(Hairline, shape)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .background(Ocean.Border, CircleShape),
            )
            Header(calculator, onReset = { viewModel.reset(calculator) }, onClose = viewModel::close)
            Answer(calculator, state)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Inputs(calculator, state, viewModel)
                Notes(missingNotes(calculator, state).map { it.resolve() })
                if (calculator == Calculator.REVERSE_DIET) ReverseDietBody(state, viewModel)
            }
            if (state.active != null) {
                if (calculator == Calculator.DIET_BREAK) {
                    SimpleKeypad(viewModel::type, viewModel::backspace, viewModel::clearInput)
                } else {
                    Keypad(viewModel::type, viewModel::backspace, viewModel::clearInput, viewModel::evaluate)
                }
            }
        }
    }
}

/** The icon and name on the left; App values (Stop/Clear for the diet break) and the × on the right. */
@Composable
private fun Header(calculator: Calculator, onReset: () -> Unit, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .size(32.dp)
                .background(Ocean.CyanSoft, RoundedCornerShape(12.dp))
                .border(Hairline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(calculator.icon), contentDescription = null, tint = calculator.iconColor, modifier = Modifier.size(18.dp))
        }
        Text(
            stringResource(calculator.title),
            style = OceanType.TitleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp),
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Surface(
            onClick = onReset,
            shape = CircleShape,
            color = Ocean.CyanSoft,
            contentColor = Ocean.Sky,
            modifier = Modifier.testTag(if (calculator == Calculator.DIET_BREAK) "clear diet break" else "app values"),
        ) {
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(painterResource(calculator.resetIcon), contentDescription = null, modifier = Modifier.size(14.dp))
                Text(stringResource(calculator.resetLabel), style = Micro)
            }
        }
        val description = stringResource(R.string.close_calculator)
        Surface(
            onClick = onClose,
            modifier = Modifier
                .size(32.dp)
                .semantics { contentDescription = description },
            shape = RoundedCornerShape(12.dp),
            color = Ocean.Elevated,
            contentColor = Ocean.Mist,
            border = Hairline,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** The calculator's inputs, two to a row, with its date inputs and choices. */
@Composable
private fun Inputs(calculator: Calculator, state: CalculatorsUiState, viewModel: CalculatorsViewModel) {
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val reverse = state.reverseDiet
    // A started reverse diet shows its own numbers, which cannot be changed.
    val locked = (reverse as? ReverseDietState.Running)?.plan ?: (reverse as? ReverseDietState.Finished)?.plan
    val inputs = CalcInput.entries.filter { it.calculator == calculator }.map { input ->
        locked?.values()?.get(input)?.let { InputState(input, ExpressionInput(it.toString()), InputSource.TYPED, FieldValue.Valid(it)) }
            ?: state.input(input)
    }

    if (calculator == Calculator.WEEK_SPLIT) FixedPartChoice(state.fixedPart, viewModel::setFixedPart)
    val cards = inputs.map<InputState, @Composable (Modifier) -> Unit> { input ->
        { modifier ->
            InputCard(
                input,
                state.fixedPart,
                active = state.active == input.input,
                onClick = if (locked == null) ({ viewModel.select(input.input) }) else null,
                modifier = modifier,
            )
        }
    }
    // The diet's start sits beside the break calories, so that the sheet stays short.
    val dietStart: (@Composable (Modifier) -> Unit)? = if (calculator != Calculator.DIET_BREAK) null else { modifier ->
        DateCard(
            stringResource(R.string.in_diet_start), state.dietStart.date, state.dietStart.source,
            onClick = { pickingDate = true }, tag = "diet start", modifier = modifier, short = true,
        )
    }
    TwoColumns(cards + listOfNotNull(dietStart)) { card, modifier -> card(modifier) }
    when (calculator) {
        Calculator.DIET_BREAK -> {
            if (pickingDate) {
                PickDate(state.dietStart.date ?: state.app.today, latest = null, onPick = viewModel::setDietStart) { pickingDate = false }
            }
            BreakToggles(state, viewModel)
        }
        Calculator.REVERSE_DIET -> {
            DateCard(
                stringResource(R.string.in_starting_on), locked?.start ?: state.reverseStart.date, state.reverseStart.source,
                onClick = if (locked == null) ({ pickingDate = true }) else null, tag = "reverse start",
            )
            if (pickingDate) {
                PickDate(state.reverseStart.date ?: state.app.today, latest = null, onPick = viewModel::setReverseStart) { pickingDate = false }
            }
        }
        else -> Unit
    }
}

/** A date picker; dates after [latest] cannot be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDate(initial: LocalDate, latest: LocalDate?, onPick: (LocalDate) -> Unit, onDone: () -> Unit) {
    // The date picker works in UTC.
    fun LocalDate.millis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = initial.millis(),
        selectableDates = remember(latest) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = latest == null || utcTimeMillis <= latest.millis()
            }
        },
    )
    DatePickerDialog(
        onDismissRequest = onDone,
        confirmButton = {
            TextButton(
                onClick = {
                    picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    onDone()
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(picker)
    }
}

/**
 * Whether the break's calories are the estimated burn, and whether they become the daily
 * target, side by side.
 */
@Composable
private fun BreakToggles(state: CalculatorsUiState, viewModel: CalculatorsViewModel) {
    val saved = state.app.dietBreak
    val burn = state.app.burnKcal
    val plan = state.dietBreak
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        ToggleCard(
            title = stringResource(R.string.use_estimated_burn),
            detail = if (burn != null) stringResource(R.string.break_burn_now, burn) else stringResource(R.string.break_burn_none),
            on = saved.useBurn,
            onChange = viewModel::setBreakUseBurn,
            modifier = Modifier.weight(1f).fillMaxHeight().testTag("break use burn"),
        )
        ToggleCard(
            title = stringResource(R.string.use_for_target),
            detail = plan?.let { stringResource(R.string.break_target_dates, Formats.shortDate(it.breakStart), Formats.shortDate(it.breakEnd)) }
                ?: stringResource(R.string.break_target_undated),
            on = saved.setsTarget,
            onChange = viewModel::setBreakSetsTarget,
            modifier = Modifier.weight(1f).fillMaxHeight().testTag("break sets target"),
        )
    }
}
