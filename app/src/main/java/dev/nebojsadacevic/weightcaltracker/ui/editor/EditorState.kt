package dev.nebojsadacevic.weightcaltracker.ui.editor

import dev.nebojsadacevic.weightcaltracker.domain.CalorieEntry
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

    /** The app's today, for naming dates and for the latest date that can be picked. */
    val today: LocalDate

    /** The field the keypad types into. */
    val activeField: NumberField

    val activeInput: ExpressionInput

    val canSave: Boolean

    val canDelete: Boolean

    /** True when adding an entry, false when editing a saved one. */
    val isNew: Boolean

    fun withActiveInput(input: ExpressionInput): EditorState

    data class Weight(
        /** The weigh-in being edited, or null for a new one. */
        val original: WeighIn?,
        override val date: LocalDate,
        override val today: LocalDate,
        val time: LocalTime,
        val weight: ExpressionInput,
        /** Left empty, the weigh-in is saved without body fat. */
        val bodyFat: ExpressionInput = ExpressionInput(),
        override val activeField: NumberField = NumberField.WEIGHT,
        /** May be empty. */
        val note: String = "",
        /** Set while asking to confirm a weight far from this earlier one. */
        val confirmAgainst: WeighIn? = null,
    ) : EditorState {
        val measuredAt: LocalDateTime get() = LocalDateTime.of(date, time)

        override val activeInput: ExpressionInput
            get() = if (activeField == NumberField.BODY_FAT) bodyFat else weight

        // Worked out once for each change of the editor, rather than on every read.
        override val canSave: Boolean =
            NumberField.WEIGHT.parse(weight.text) is FieldValue.Valid &&
                NumberField.BODY_FAT.parse(bodyFat.text) !is FieldValue.Invalid

        override val isNew: Boolean get() = original == null

        override val canDelete: Boolean get() = !isNew

        override fun withActiveInput(input: ExpressionInput): Weight =
            if (activeField == NumberField.BODY_FAT) copy(bodyFat = input) else copy(weight = input)
    }

    data class Calories(
        /** The entry being edited, or null for a new one. */
        val original: CalorieEntry?,
        override val date: LocalDate,
        override val today: LocalDate,
        val input: ExpressionInput,
        /** Which meal it was. May be empty. */
        val note: String = "",
        /** The calories are a guess, left out of the averages and the estimated burn. */
        val guess: Boolean = false,
    ) : EditorState {
        override val activeField: NumberField get() = NumberField.CALORIES

        override val activeInput: ExpressionInput get() = input

        // Worked out once for each change of the editor, rather than on every read.
        override val canSave: Boolean = NumberField.CALORIES.parse(input.text) is FieldValue.Valid

        override val isNew: Boolean get() = original == null

        override val canDelete: Boolean get() = !isNew

        override fun withActiveInput(input: ExpressionInput): Calories = copy(input = input)
    }
}
