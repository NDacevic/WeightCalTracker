package dev.nebojsadacevic.weightcaltracker.domain

import java.math.BigDecimal
import java.math.MathContext

/**
 * Evaluates the arithmetic typed into number fields, such as `450+620*2`.
 *
 * Supports + − × ÷ (and their ASCII forms), parentheses and a leading sign.
 * Both `.` and `,` are decimal separators.
 */
object Expression {
    const val MAX_LENGTH = 100

    /** The operators as the keypad types and shows them. */
    const val OPERATORS = "+−×÷"

    /** The same operators in the same order, as the parser reads them. */
    private const val PARSED_OPERATORS = "+-*/"

    /** Returns the value of a complete expression, or null if it is unfinished or invalid. */
    fun evaluate(text: String): BigDecimal? {
        if (text.length > MAX_LENGTH * 2) return null
        return try {
            Parser(normalise(text)).parse()
        } catch (_: ArithmeticException) {
            null
        } catch (_: NumberFormatException) {
            null
        } catch (_: InvalidExpression) {
            null
        }
    }

    /** Value of the finished part of an expression that is still being typed. */
    fun preview(text: String): BigDecimal? {
        var finished = normalise(text).trimEnd { it in PARSED_OPERATORS || it == '(' || it == '.' }
        val open = finished.count { it == '(' } - finished.count { it == ')' }
        if (open > 0) finished += ")".repeat(open)
        return evaluate(finished)
    }

    /** True if [text] is a calculation rather than a single number. A leading minus counts. */
    fun isCalculation(text: String): Boolean =
        normalise(text).any { it in PARSED_OPERATORS || it == '(' }

    /** The text as the parser reads it: ASCII operators, `.` as the decimal separator, no spaces. */
    private fun normalise(text: String): String = buildString {
        for (c in text) {
            if (c.isWhitespace()) continue
            val operator = OPERATORS.indexOf(c)
            append(
                when {
                    operator >= 0 -> PARSED_OPERATORS[operator]
                    c == ',' -> '.'
                    else -> c
                }
            )
        }
    }

    private class InvalidExpression : Exception()

    private class Parser(private val text: String) {
        private var position = 0

        fun parse(): BigDecimal {
            val result = sum()
            if (position != text.length) throw InvalidExpression()
            return result
        }

        private fun sum(): BigDecimal {
            var result = product()
            while (true) {
                result = when {
                    accept('+') -> result.add(product(), MathContext.DECIMAL64)
                    accept('-') -> result.subtract(product(), MathContext.DECIMAL64)
                    else -> return result
                }
            }
        }

        private fun product(): BigDecimal {
            var result = factor()
            while (true) {
                result = when {
                    accept('*') -> result.multiply(factor(), MathContext.DECIMAL64)
                    accept('/') -> result.divide(factor(), MathContext.DECIMAL64)
                    else -> return result
                }
            }
        }

        private fun factor(): BigDecimal {
            if (accept('+')) return factor()
            if (accept('-')) return factor().negate()
            if (accept('(')) {
                val inner = sum()
                if (!accept(')')) throw InvalidExpression()
                return inner
            }
            return number()
        }

        private fun number(): BigDecimal {
            val start = position
            while (position < text.length && (text[position] in '0'..'9' || text[position] == '.')) {
                position++
            }
            if (start == position) throw InvalidExpression()
            return BigDecimal(text.substring(start, position))
        }

        private fun accept(expected: Char): Boolean {
            if (position >= text.length || text[position] != expected) return false
            position++
            return true
        }
    }
}
