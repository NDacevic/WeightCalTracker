package dev.nebojsadacevic.weightcaltracker.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.Undo
import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.domain.tenthsToGrams
import dev.nebojsadacevic.weightcaltracker.domain.Expression
import dev.nebojsadacevic.weightcaltracker.domain.unusualChangeFrom
import dev.nebojsadacevic.weightcaltracker.ui.Formats
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** A confirmation shown after a change, with the means to reverse it. */
class UndoMessage(val text: String, val undo: Undo)

class EditorViewModel(
    private val repository: LogRepository,
    private val now: () -> LocalDateTime = LocalDateTime::now,
) : ViewModel() {
    private val mutableState = MutableStateFlow<EditorState?>(null)

    /** Null when no editor is open. */
    val state: StateFlow<EditorState?> = mutableState.asStateFlow()

    private val messageChannel = Channel<UndoMessage>(Channel.BUFFERED)
    val messages: Flow<UndoMessage> = messageChannel.receiveAsFlow()

    private var loading: Job? = null
    private var writing: Job? = null

    fun addWeight(date: LocalDate = now().toLocalDate()) {
        load {
            val time = now().toLocalTime().truncatedTo(ChronoUnit.MINUTES)
            EditorState.Weight(
                original = null,
                date = date,
                time = time,
                weight = ExpressionInput(),
                history = repository.allWeighIns(),
            )
        }
    }

    fun editWeight(weighIn: WeighIn) {
        loading?.cancel()
        mutableState.value = EditorState.Weight(
            original = weighIn,
            date = weighIn.measuredAt.toLocalDate(),
            time = weighIn.measuredAt.toLocalTime(),
            weight = ExpressionInput(
                text = weighIn.expression ?: Formats.kg(weighIn.grams),
                selected = weighIn.expression == null,
            ),
            bodyFat = weighIn.bodyFatTenths?.let {
                ExpressionInput(Formats.tenths(it), selected = true)
            },
            note = weighIn.note,
        )
    }

    fun addCalories(date: LocalDate = now().toLocalDate()) {
        load {
            EditorState.Calories(
                original = null,
                date = date,
                input = ExpressionInput(),
                history = repository.allCalorieEntries(),
            )
        }
    }

    /** A calculation opens with the cursor at its end, so that it can be added to. */
    fun editCalories(entry: CalorieEntry) {
        loading?.cancel()
        mutableState.value = EditorState.Calories(
            original = entry,
            date = entry.date,
            input = ExpressionInput(
                text = entry.expression,
                selected = !Expression.isCalculation(entry.expression),
            ),
            note = entry.note.orEmpty(),
        )
    }

    fun close() {
        loading?.cancel()
        mutableState.value = null
    }

    fun type(key: Char) = updateInput { it.type(key) }

    fun backspace() = updateInput { it.backspace() }

    fun clearInput() = updateInput { ExpressionInput() }

    fun moveCursor(field: NumberField, position: Int) {
        selectField(field)
        updateInput { it.moveCursor(position) }
    }

    fun selectField(field: NumberField) = updateWeight { it.copy(activeField = field) }

    fun addBodyFat() = updateWeight {
        it.copy(bodyFat = it.bodyFat ?: ExpressionInput(), activeField = NumberField.BODY_FAT)
    }

    fun removeBodyFat() = updateWeight {
        it.copy(bodyFat = null, activeField = NumberField.WEIGHT)
    }

    /** Null removes the note field of a weigh-in. */
    fun setNote(note: String?) = mutableState.update {
        when (it) {
            is EditorState.Weight -> it.copy(note = note)
            is EditorState.Calories -> it.copy(note = note.orEmpty())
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
                    UndoMessage("Weight deleted", repository.deleteWeighIn(original.id))
                }
                is EditorState.Calories -> {
                    val original = editor.original ?: return@write
                    UndoMessage(
                        "Calorie entry deleted",
                        repository.deleteCalorieEntry(original.id),
                    )
                }
            }
            finish(message)
        }
    }

    fun undo(message: UndoMessage) {
        viewModelScope.launch { message.undo() }
    }

    private suspend fun saveWeight(editor: EditorState.Weight, confirmed: Boolean) {
        val tenths = (NumberField.WEIGHT.parse(editor.weight.text) as FieldValue.Valid).steps
        val grams = tenthsToGrams(tenths)
        val originalId = editor.original?.id ?: 0
        if (!confirmed && grams != editor.original?.grams) {
            val reference = unusualChangeFrom(
                repository.allWeighIns(), grams, editor.measuredAt, originalId,
            )
            if (reference != null) {
                mutableState.value = editor.copy(confirmAgainst = reference)
                return
            }
        }
        val bodyFat = editor.bodyFat?.let { NumberField.BODY_FAT.parse(it.text) }
        val undo = repository.saveWeighIn(
            WeighIn(
                id = originalId,
                measuredAt = editor.measuredAt,
                grams = grams,
                expression = editor.weight.text.takeIf(Expression::isCalculation),
                bodyFatTenths = (bodyFat as? FieldValue.Valid)?.steps,
                note = editor.note?.trim()?.takeIf { it.isNotEmpty() },
            )
        )
        finish(UndoMessage("Saved ${Formats.kg(grams)} kg", undo))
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
            )
        )
        finish(UndoMessage("Saved $kcal kcal", undo))
    }

    private suspend fun finish(message: UndoMessage) {
        mutableState.value = null
        messageChannel.send(message)
    }

    private fun load(block: suspend () -> EditorState?) {
        loading?.cancel()
        loading = viewModelScope.launch { block()?.let { mutableState.value = it } }
    }

    /** Runs a database change, ignoring repeated taps while one is in progress. */
    private fun write(block: suspend () -> Unit) {
        if (writing?.isActive == true) return
        writing = viewModelScope.launch { block() }
    }

    private fun updateInput(change: (ExpressionInput) -> ExpressionInput) {
        mutableState.update { it?.withActiveInput(change(it.activeInput)) }
    }

    private fun updateWeight(change: (EditorState.Weight) -> EditorState.Weight) {
        mutableState.update { if (it is EditorState.Weight) change(it) else it }
    }
}
