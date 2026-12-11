package dev.nebojsadacevic.weightcaltracker.ui

import dev.nebojsadacevic.weightcaltracker.domain.FieldProblem
import dev.nebojsadacevic.weightcaltracker.domain.NumberField
import dev.nebojsadacevic.weightcaltracker.ui.keypad.ResultLine
import dev.nebojsadacevic.weightcaltracker.ui.keypad.resultLine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ResultLineTest {
    private fun weight(text: String) = resultLine(NumberField.WEIGHT, text)

    private fun calories(text: String) = resultLine(NumberField.CALORIES, text)

    @Test
    fun aPlainNumberShowsNothingUnlessItIsWrong() {
        assertEquals(ResultLine.None, weight(""))
        assertEquals(ResultLine.None, weight("95.4"))
        assertEquals(ResultLine.Error(FieldProblem.OutOfRange(NumberField.WEIGHT, 1, 500)), weight("600"))
    }

    @Test
    fun aCompleteCalculationShowsItsValueRoundedAsTheFieldRoundsIt() {
        assertEquals(ResultLine.Result(BigDecimal("1070")), calories("450+620"))
        assertEquals(ResultLine.Result(BigDecimal("31.7")), weight("95÷3"))
    }

    @Test
    fun aCalculationBeingTypedShowsItsFinishedPartWithoutAnError() {
        assertEquals(ResultLine.Unfinished(BigDecimal("450")), calories("450+"))
        assertEquals(ResultLine.Unfinished(BigDecimal("5")), calories("(2+3"))
    }

    @Test
    fun aCompleteCalculationOutOfRangeIsAnError() {
        assertEquals(ResultLine.Error(FieldProblem.Negative), calories("100−200"))
        assertEquals(ResultLine.Error(FieldProblem.OutOfRange(NumberField.WEIGHT, 1, 500)), weight("400+200"))
    }

    @Test
    fun aCalculationWithNothingFinishedYetIsAnError() {
        assertEquals(ResultLine.Error(FieldProblem.Incomplete), calories("("))
    }
}
