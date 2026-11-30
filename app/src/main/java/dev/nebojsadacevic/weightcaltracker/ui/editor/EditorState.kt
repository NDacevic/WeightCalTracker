package dev.nebojsadacevic.weightcaltracker.ui.editor

import dev.nebojsadacevic.weightcaltracker.domain.CalorieDay
import dev.nebojsadacevic.weightcaltracker.domain.ExpressionInput
import dev.nebojsadacevic.weightcaltracker.domain.FieldValue
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.domain.WeighIn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The entry being added or edited. */
sealed interface EditorState {
    val date: LocalDate

    /** The field the keypad types into. */
    val activeField: NumberField

    val activeInput: ExpressionInput

    val canSave: Boolean

    val canDelete: Boolean

    fun withActiveInput(input: ExpressionInput): EditorState

    data class Weight(
        /** The weigh-in being edited, or null for a new one. */
        val original: WeighIn?,
        override val date: LocalDate,
        val time: LocalTime,
        val weight: ExpressionInput,
        /** Null until body fat is added. */
        val bodyFat: ExpressionInput? = null,
        override val activeField: NumberField = NumberField.WEIGHT,
        /** Null until a note is added. */
        val note: String? = null,
        /** Set while asking to confirm a weight far from this earlier one. */
        val confirmAgainst: WeighIn? = null,
        /** The saved weigh-ins, loaded for a new one to show what came before it. */
        val history: List<WeighIn> = emptyList(),
    ) : EditorState {
        val measuredAt: LocalDateTime get() = LocalDateTime.of(date, time)

        /** The latest saved weigh-in up to the chosen date and time. */
        val previous: WeighIn?
            get() = history.filter { it.measuredAt <= measuredAt }.maxByOrNull { it.measuredAt }

        override val activeInput: ExpressionInput
            get() = if (activeField == NumberField.BODY_FAT) bodyFat ?: ExpressionInput() else weight

        override val canSave: Boolean
            get() = NumberField.WEIGHT.parse(weight.text) is FieldValue.Valid &&
                (bodyFat == null || NumberField.BODY_FAT.parse(bodyFat.text) !is FieldValue.Invalid)

        override val canDelete: Boolean get() = original != null

        override fun withActiveInput(input: ExpressionInput): Weight =
            if (activeField == NumberField.BODY_FAT) copy(bodyFat = input) else copy(weight = input)
    }

    data class Calories(
        override val date: LocalDate,
        val input: ExpressionInput,
        /** What is already saved for [date]. */
        val existing: CalorieDay?,
        /** The day whose saved value [input] started from. */
        val loadedDate: LocalDate,
        /** Whether anything has been typed. */
        val touched: Boolean = false,
    ) : EditorState {
        override val activeField: NumberField get() = NumberField.CALORIES

        override val activeInput: ExpressionInput get() = input

        override val canSave: Boolean
            get() = NumberField.CALORIES.parse(input.text) is FieldValue.Valid

        override val canDelete: Boolean get() = existing != null

        /** True if saving would overwrite a value that was never shown in the field. */
        val replacesOtherValue: Boolean get() = existing != null && date != loadedDate

        override fun withActiveInput(input: ExpressionInput): Calories =
            copy(input = input, touched = touched || input.text != this.input.text)
    }
}
