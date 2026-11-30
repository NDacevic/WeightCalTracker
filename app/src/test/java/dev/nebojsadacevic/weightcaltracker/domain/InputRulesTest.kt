package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class InputRulesTest {
    private fun ExpressionInput.typeAll(keys: String) = keys.fold(this) { input, key -> input.type(key) }

    @Test
    fun typingReplacesASelectedValue() {
        val input = ExpressionInput("95.3", selected = true).typeAll("96")
        assertEquals("96", input.text)
        assertEquals(2, input.cursor)
    }

    @Test
    fun operatorContinuesASelectedValue() {
        assertEquals("95.3+0.2", ExpressionInput("95.3", selected = true).typeAll("+0.2").text)
    }

    @Test
    fun appendsAfterAnExistingCalculation() {
        assertEquals("450+620+350", ExpressionInput("450+620").typeAll("+350").text)
    }

    @Test
    fun secondOperatorReplacesTheFirst() {
        assertEquals("4×2", ExpressionInput().typeAll("4+×2").text)
        assertEquals("", ExpressionInput().typeAll("+").text)
    }

    @Test
    fun typingAndDeletingAtTheCursor() {
        val input = ExpressionInput("40+5").moveCursor(1).type('1')
        assertEquals("410+5", input.text)
        assertEquals("40+5", input.backspace().text)
        assertEquals("", ExpressionInput("95", selected = true).backspace().text)
        assertEquals("95", ExpressionInput("95").moveCursor(0).backspace().text)
    }

    @Test
    fun lengthIsLimited() {
        val input = ExpressionInput().typeAll("1".repeat(Expression.MAX_LENGTH + 20))
        assertEquals(Expression.MAX_LENGTH, input.text.length)
    }

    @Test
    fun nudgeStepsTheValueAndKeepsItSelected() {
        val up = ExpressionInput("95.3", selected = true).nudge(BigDecimal("0.1"))
        assertEquals("95.4", up.text)
        assertTrue(up.selected)
        assertEquals("95.2", ExpressionInput("95.3").nudge(BigDecimal("-0.1")).text)
        assertEquals("100.0", ExpressionInput("99.9").nudge(BigDecimal("0.1")).text)
        assertEquals("", ExpressionInput().nudge(BigDecimal("0.1")).text)
    }

    @Test
    fun weightIsRoundedToOneDecimal() {
        assertEquals(FieldValue.Valid(954), NumberField.WEIGHT.parse("(95.3+95.4)/2"))
        assertEquals(FieldValue.Valid(953), NumberField.WEIGHT.parse("95.3"))
    }

    @Test
    fun caloriesAreRoundedToWholeNumbers() {
        assertEquals(FieldValue.Valid(334), NumberField.CALORIES.parse("1001/3"))
        assertEquals(FieldValue.Valid(0), NumberField.CALORIES.parse("0"))
    }

    @Test
    fun rejectsNegativeOutOfRangeAndUnfinished() {
        listOf("−5", "−0.2", "450+", "99999999×99999999").forEach {
            assertTrue(it, NumberField.CALORIES.parse(it) is FieldValue.Invalid)
        }
        assertTrue(NumberField.WEIGHT.parse("953") is FieldValue.Invalid)
        assertTrue(NumberField.WEIGHT.parse("0") is FieldValue.Invalid)
        assertTrue(NumberField.BODY_FAT.parse("120") is FieldValue.Invalid)
        assertEquals(FieldValue.Empty, NumberField.CALORIES.parse(""))
    }
}
