package dev.nebojsadacevic.weightcaltracker.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.R
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.Expression
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.MAX_NOTE_LENGTH
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.domain.allWeighIns
import dev.nebojsadacevic.weightcaltracker.domain.tenthsToGrams
import dev.nebojsadacevic.weightcaltracker.domain.unusualChangeFrom
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import dev.nebojsadacevic.weightcaltracker.ui.LogStore
import dev.nebojsadacevic.weightcaltracker.ui.Today
import dev.nebojsadacevic.weightcaltracker.ui.AppMessage
import dev.nebojsadacevic.weightcaltracker.ui.AppMessages
import dev.nebojsadacevic.weightcaltracker.ui.uiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import dev.nebojsadacevic.weightcaltracker.domain.Food
import dev.nebojsadacevic.weightcaltracker.domain.FoodCheck
import dev.nebojsadacevic.weightcaltracker.domain.appendTerm
import dev.nebojsadacevic.weightcaltracker.domain.foodFactor
import dev.nebojsadacevic.weightcaltracker.domain.on
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodForm
import dev.nebojsadacevic.weightcaltracker.ui.foods.FoodFormEditor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class EditorViewModel(
    private val repository: LogRepository,
    private val logStore: LogStore,
    private val today: Today,
    private val appMessages: AppMessages,
) : ViewModel() {
    private val mutableState = MutableStateFlow<EditorState?>(null)

    /** Null when no editor is open. */
    val state: StateFlow<EditorState?> = mutableState.asStateFlow()

    private var writing: Job? = null

    private val picker = MutableStateFlow<FoodPicker?>(null)

    /** The form of a food added from the picker. */
    val foodForm = FoodFormEditor()

    /** The food picker over the calorie editor; null while it is closed. */
    val pickerState: StateFlow<FoodPickerUiState?> =
        combine(picker, repository.foods, foodForm.form) { step, foods, form ->
            step?.let { foodPickerState(it, foods, form) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addWeight(date: LocalDate = today.date.value) {
        mutableState.value = EditorState.Weight(
            original = null,
            date = date,
            today = today.date.value,
            time = today.time().truncatedTo(ChronoUnit.MINUTES),
            weight = ExpressionInput(),
        )
    }

    fun editWeight(weighIn: WeighIn) {
        mutableState.value = EditorState.Weight(
            original = weighIn,
            date = weighIn.measuredAt.toLocalDate(),
            today = today.date.value,
            time = weighIn.measuredAt.toLocalTime(),
            weight = ExpressionInput(
                text = weighIn.expression ?: Formats.kg(weighIn.grams),
                selected = weighIn.expression == null,
            ),
            bodyFat = weighIn.bodyFatTenths?.let {
                ExpressionInput(Formats.tenths(it), selected = true)
            } ?: ExpressionInput(),
            note = weighIn.note.orEmpty(),
        )
    }

    /** A new entry on a day whose calories are all a guess is a guess too. */
    fun addCalories(date: LocalDate = today.date.value) {
        val days = logStore.days.value
        mutableState.value = EditorState.Calories(
            original = null,
            date = date,
            today = today.date.value,
            input = ExpressionInput(),
            guess = days?.on(date)?.allGuessed == true,
        )
        // Opened before the entries were read, such as from a shortcut: marked once they are.
        if (days == null) {
            viewModelScope.launch {
                if (logStore.current().on(date)?.allGuessed != true) return@launch
                mutableState.update { if (it is EditorState.Calories && it.isNew && it.date == date) it.copy(guess = true) else it }
            }
        }
    }

    /** A calculation opens with the cursor at its end, so that it can be added to. */
    fun editCalories(entry: CalorieEntry) {
        mutableState.value = EditorState.Calories(
            original = entry,
            date = entry.date,
            today = today.date.value,
            input = ExpressionInput(
                text = entry.expression,
                selected = !Expression.isCalculation(entry.expression),
            ),
            note = entry.note.orEmpty(),
            guess = entry.guess,
        )
    }

    /** Whether the calories being typed are a guess. */
    fun setGuess(guess: Boolean) = mutableState.update { (it as? EditorState.Calories)?.copy(guess = guess) ?: it }

    fun close() {
        closeFoods()
        mutableState.value = null
    }

    fun type(key: Char) = keypad({ it.type(key) }) { updateInput { it.type(key) } }

    fun backspace() = keypad({ it.backspace() }) { updateInput { it.backspace() } }

    fun clearInput() = keypad({ ExpressionInput() }) { updateInput { ExpressionInput() } }

    /** Opens the food picker over the calorie editor. */
    fun openFoods() {
        if (mutableState.value is EditorState.Calories) picker.value = FoodPicker.Choosing()
    }

    fun closeFoods() {
        picker.value = null
        foodForm.close()
    }

    fun searchFoods(query: String) = picker.update { (it as? FoodPicker.Choosing)?.copy(query = query) ?: it }

    /** Goes on to typing how much of [food]. */
    fun pickFood(food: Food) = picker.update { FoodPicker.Amount(food, query = it?.query.orEmpty()) }

    /** From the amount or a new food back to the list; from the list, closes the picker. */
    fun backFromFoods() {
        when (val step = picker.value) {
            null -> Unit
            is FoodPicker.Choosing -> closeFoods()
            else -> {
                foodForm.close()
                picker.value = FoodPicker.Choosing(step.query)
            }
        }
    }

    /** Opens the food form, named after what was searched for. */
    fun newFood() {
        val query = picker.value?.query.orEmpty()
        foodForm.open(FoodForm(name = query.trim()))
        picker.value = FoodPicker.NewFood(query)
    }

    /** Saves the new food and goes on to typing how much of it. */
    fun saveNewFood() {
        foodForm.submit() ?: return
        val food = (pickerState.value?.form?.check as? FoodCheck.Valid)?.food ?: return
        viewModelScope.launch {
            appMessages.attempt(uiText(R.string.change_not_saved)) {
                val id = repository.saveFood(food)
                foodForm.close()
                picker.value = FoodPicker.Amount(food.copy(id = id), query = "")
            }
        }
    }

    /**
     * Adds the amount of the picked food to the kcal field, after a + when something is there,
     * names the meal after it if it has no name yet, and closes the picker.
     */
    fun addFoodToEntry() {
        val step = picker.value as? FoodPicker.Amount ?: return
        val amount = foodAmount(step.amount.text) ?: return
        val factor = foodFactor(step.food, amount)
        // A whole portion, such as one item or 100 g of a food per 100 g, needs no ×1.
        val term = if (factor.compareTo(BigDecimal.ONE) == 0) "${step.food.kcal}" else "${step.food.kcal}×${Formats.decimal(factor)}"
        mutableState.update { editor ->
            if (editor !is EditorState.Calories) return@update editor
            editor.copy(
                input = ExpressionInput(appendTerm(editor.input.text, term)),
                note = editor.note.ifBlank { step.food.name },
            )
        }
        closeFoods()
        val usedAt = LocalDateTime.of(today.date.value, today.time())
        viewModelScope.launch { appMessages.attempt(uiText(R.string.change_not_saved)) { repository.markFoodUsed(step.food.id, usedAt) } }
    }

    /** Sends a key to the food picker's amount or new food when one is open, otherwise to the editor. */
    private fun keypad(amount: (ExpressionInput) -> ExpressionInput, editor: () -> Unit) {
        when (val step = picker.value) {
            is FoodPicker.Amount -> picker.value = step.copy(amount = amount(step.amount))
            is FoodPicker.NewFood -> foodForm.form.value?.let { foodForm.open(it.copy(kcal = amount(it.kcal))) }
            else -> editor()
        }
    }

    /**
     * The = key: a finished calculation becomes its result, rounded as the field keeps it.
     * Anything else is left as it is.
     */
    fun evaluate() {
        when (val step = picker.value) {
            is FoodPicker.Amount -> {
                picker.value = step.copy(amount = evaluated(step.amount, NumberField.FOOD_AMOUNT))
                return
            }
            is FoodPicker.NewFood -> return foodForm.evaluate()
            else -> Unit
        }
        val field = mutableState.value?.activeField ?: return
        updateInput { evaluated(it, field) }
    }

    /** A finished calculation turned into its result, rounded as [field] keeps it; anything else as it is. */
    private fun evaluated(input: ExpressionInput, field: NumberField): ExpressionInput {
        if (!Expression.isCalculation(input.text)) return input
        val value = Expression.evaluate(input.text) ?: return input
        return ExpressionInput(Formats.decimal(value.setScale(field.decimals, RoundingMode.HALF_UP)))
    }

    fun moveCursor(field: NumberField, position: Int) {
        selectField(field)
        updateInput { it.moveCursor(position) }
    }

    fun selectField(field: NumberField) = updateWeight { it.copy(activeField = field) }

    /** Empties the body fat, so that the weigh-in is saved without it. */
    fun clearBodyFat() = updateWeight {
        it.copy(bodyFat = ExpressionInput(), activeField = NumberField.WEIGHT)
    }

    /** The note of a weigh-in or the meal of a calorie entry. Text past [MAX_NOTE_LENGTH] is left out. */
    fun setNote(note: String) = mutableState.update {
        val kept = note.take(MAX_NOTE_LENGTH)
        when (it) {
            is EditorState.Weight -> it.copy(note = kept)
            is EditorState.Calories -> it.copy(note = kept)
            null -> null
        }
    }

    fun setTime(hour: Int, minute: Int) = updateWeight {
        it.copy(time = it.time.withHour(hour).withMinute(minute))
    }

    fun setDate(date: LocalDate) = mutableState.update {
        when (it) {
            is EditorState.Weight -> it.copy(date = date)
            is EditorState.Calories -> it.copy(date = date)
            null -> null
        }
    }

    fun dismissConfirmation() = updateWeight { it.copy(confirmAgainst = null) }

    /** @param confirmed save even if the weight looks unusual. */
    fun save(confirmed: Boolean = false) {
        val editor = mutableState.value ?: return
        if (!editor.canSave) return
        write {
            when (editor) {
                is EditorState.Weight -> saveWeight(editor, confirmed)
                is EditorState.Calories -> saveCalories(editor)
            }
        }
    }

    fun delete() {
        val editor = mutableState.value ?: return
        if (!editor.canDelete) return
        write {
            val message = when (editor) {
                is EditorState.Weight -> {
                    val original = editor.original ?: return@write
                    AppMessage(uiText(R.string.weight_deleted), repository.deleteWeighIn(original.id))
                }
                is EditorState.Calories -> {
                    val original = editor.original ?: return@write
                    AppMessage(
                        uiText(R.string.calorie_entry_deleted),
                        repository.deleteCalorieEntry(original.id),
                    )
                }
            }
            finish(message)
        }
    }

    private suspend fun saveWeight(editor: EditorState.Weight, confirmed: Boolean) {
        val tenths = (NumberField.WEIGHT.parse(editor.weight.text) as FieldValue.Valid).steps
        val grams = tenthsToGrams(tenths)
        val originalId = editor.original?.id ?: 0
        if (!confirmed && grams != editor.original?.grams) {
            val reference = unusualChangeFrom(
                logStore.current().allWeighIns(), grams, editor.measuredAt, originalId,
            )
            if (reference != null) {
                mutableState.value = editor.copy(confirmAgainst = reference)
                return
            }
        }
        val bodyFat = NumberField.BODY_FAT.parse(editor.bodyFat.text)
        val undo = repository.saveWeighIn(
            WeighIn(
                id = originalId,
                measuredAt = editor.measuredAt,
                grams = grams,
                expression = editor.weight.text.takeIf(Expression::isCalculation),
                bodyFatTenths = (bodyFat as? FieldValue.Valid)?.steps,
                note = editor.note.trim().takeIf { it.isNotEmpty() },
            )
        )
        finish(AppMessage(uiText(R.string.saved_kg, Formats.kg(grams)), undo))
    }

    private suspend fun saveCalories(editor: EditorState.Calories) {
        val kcal = (NumberField.CALORIES.parse(editor.input.text) as FieldValue.Valid).steps
        val undo = repository.saveCalorieEntry(
            CalorieEntry(
                id = editor.original?.id ?: 0,
                date = editor.date,
                kcal = kcal,
                expression = editor.input.text,
                note = editor.note.trim().takeIf { it.isNotEmpty() },
                guess = editor.guess,
            )
        )
        finish(AppMessage(uiText(R.string.saved_kcal, kcal), undo))
    }

    private suspend fun finish(message: AppMessage) {
        mutableState.value = null
        appMessages.send(message)
    }

    /**
     * Runs a database change, ignoring repeated taps while one is in progress. If it fails,
     * the editor stays open with what was typed, and a message says it was not saved.
     */
    private fun write(block: suspend () -> Unit) {
        if (writing?.isActive == true) return
        writing = viewModelScope.launch { appMessages.attempt(uiText(R.string.change_not_saved)) { block() } }
    }

    private fun updateInput(change: (ExpressionInput) -> ExpressionInput) {
        mutableState.update { it?.withActiveInput(change(it.activeInput)) }
    }

    private fun updateWeight(change: (EditorState.Weight) -> EditorState.Weight) {
        mutableState.update { if (it is EditorState.Weight) change(it) else it }
    }
}
