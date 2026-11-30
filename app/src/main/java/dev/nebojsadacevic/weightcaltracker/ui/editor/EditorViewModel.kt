package dev.nebojsadacevic.weightcaltracker.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.nebojsadacevic.weightcaltracker.data.LogRepository
import dev.nebojsadacevic.weightcaltracker.data.Undo
import dev.nebojsadacevic.weightcaltracker.domain.CalorieDay
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import dev.nebojsadacevic.weightcaltracker.domain.nearestWeighIn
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
import java.math.BigDecimal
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
            val last = nearestWeighIn(repository.allWeighIns(), LocalDateTime.of(date, time))
            EditorState.Weight(
                original = null,
                date = date,
                time = time,
                weight = ExpressionInput(
                    text = last?.let { Formats.kg(it.grams) }.orEmpty(),
                    selected = last != null,
                ),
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

    /** Opens the day's calories with the cursor after what is already there. */
    fun editCalories(date: LocalDate = now().toLocalDate()) {
        load {
            val existing = repository.caloriesOn(date)
            EditorState.Calories(
                date = date,
                input = ExpressionInput(existing?.expression.orEmpty()),
                existing = existing,
                loadedDate = date,
            )
        }
    }

    fun close() {
        loading?.cancel()
        mutableState.value = null
    }

    fun type(key: Char) = updateInput { it.type(key) }

    fun backspace() = updateInput { it.backspace() }

    fun clearInput() = updateInput { ExpressionInput() }

    fun nudge(delta: BigDecimal) = updateInput { it.nudge(delta) }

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

    fun setNote(note: String?) = updateWeight { it.copy(note = note) }

    fun setTime(hour: Int, minute: Int) = updateWeight {
        it.copy(time = it.time.withHour(hour).withMinute(minute))
    }

    fun setDate(date: LocalDate) {
        when (val current = mutableState.value) {
            is EditorState.Weight -> mutableState.value = current.copy(date = date)
            is EditorState.Calories -> load {
                val existing = repository.caloriesOn(date)
                // Read again: typing may have happened while loading.
                val latest = mutableState.value as? EditorState.Calories ?: return@load null
                if (latest.touched) {
                    latest.copy(date = date, existing = existing)
                } else {
                    EditorState.Calories(
                        date = date,
                        input = ExpressionInput(existing?.expression.orEmpty()),
                        existing = existing,
                        loadedDate = date,
                    )
                }
            }
            null -> Unit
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
                is EditorState.Calories ->
                    UndoMessage("Calories deleted", repository.deleteCalories(editor.date))
            }
            finish(message)
        }
    }

    fun undo(message: UndoMessage) {
        viewModelScope.launch { message.undo() }
    }

    private suspend fun saveWeight(editor: EditorState.Weight, confirmed: Boolean) {
        val tenths = (NumberField.WEIGHT.parse(editor.weight.text) as FieldValue.Valid).steps
        val grams = tenths * 100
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
                expression = editor.weight.text.takeIf(Formats::isCalculation),
                bodyFatTenths = (bodyFat as? FieldValue.Valid)?.steps,
                note = editor.note?.trim()?.takeIf { it.isNotEmpty() },
            )
        )
        finish(UndoMessage("Saved ${Formats.kg(grams)} kg", undo))
    }

    private suspend fun saveCalories(editor: EditorState.Calories) {
        val kcal = (NumberField.CALORIES.parse(editor.input.text) as FieldValue.Valid).steps
        val undo = repository.saveCalories(CalorieDay(editor.date, kcal, editor.input.text))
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
