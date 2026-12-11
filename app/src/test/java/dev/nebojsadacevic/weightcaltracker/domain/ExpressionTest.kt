package dev.nebojsadacevic.weightcaltracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ExpressionTest {
    private fun assertValue(expected: String, text: String) {
        val actual = Expression.evaluate(text)
        assertEquals("$text = $actual", 0, actual?.compareTo(BigDecimal(expected)))
    }

    @Test
    fun examplesFromThePlan() {
        assertValue("1370", "450+620+300")
        assertValue("455", "2*180+95")
        assertValue("425", "(600+250)/2")
    }

    @Test
    fun keypadSymbolsAndPrecedence() {
        assertValue("14", "2+3×4")
        assertValue("8", "10−4÷2")
        assertValue("5", "10−3−2")
        assertValue("2", "8÷2÷2")
        assertValue("21", "((1+2)×(3+4))")
    }

    @Test
    fun decimalsAndSigns() {
        assertValue("95.35", "(95.3+95.4)/2")
        assertValue("95.3", "95,3")
        assertValue("0.3", "0.1+0.2")
        assertValue("0.5", ".5")
        assertValue("5", "5.")
        assertValue("-5", "−5")
        assertValue("-10", "5×−2")
        assertValue("3", " 1 + 2 ")
    }

    @Test
    fun invalidOrUnfinishedHasNoValue() {
        listOf(
            "", " ", "+", "450+", "(1+2", "1+2)", "()", ".", "1..2", "1.2.3",
            "2(3)", "1/0", "1/(2−2)", "abc", "1 000+",
        ).forEach { assertNull(it, Expression.evaluate(it)) }
    }

    @Test
    fun previewUsesTheFinishedPart() {
        fun preview(text: String) = Expression.preview(text)?.toPlainString()
        assertEquals("450", preview("450+"))
        assertEquals("5", preview("(2+3"))
        assertEquals("5", preview("5+("))
        assertEquals("1070", preview("450+620×"))
        assertNull(preview("("))
        assertNull(preview(""))
    }

    @Test
    fun aCalculationHasAnOperatorOrParenthesisInEitherForm() {
        listOf("450+620", "2×3", "2*3", "6÷2", "6/2", "5−1", "5-1", "−5", "(5)").forEach {
            assertTrue(it, Expression.isCalculation(it))
        }
        listOf("95.4", "95,4", "", " 1070 ").forEach {
            assertFalse(it, Expression.isCalculation(it))
        }
    }
}
