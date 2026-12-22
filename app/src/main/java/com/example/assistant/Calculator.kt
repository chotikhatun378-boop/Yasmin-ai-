package com.example.assistant

import kotlin.math.pow

/**
 * Safe recursive-descent math expression evaluator supporting +, -, *, /, %, ^, and parentheses.
 * Zero dynamic code loading or external eval engines.
 */
object Calculator {

    fun evaluate(expression: String): Result<Double> {
        val cleaned = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .replace(Regex("\\s+"), "")
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter an expression to calculate."))
        }
        return try {
            val parser = Parser(cleaned)
            val result = parser.parseExpression()
            if (parser.pos != cleaned.length) {
                throw IllegalArgumentException("Unexpected character '${cleaned[parser.pos]}'")
            }
            if (result.isNaN() || result.isInfinite()) {
                throw ArithmeticException("Result is undefined.")
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun format(value: Double): String {
        return if (value % 1.0 == 0.0 && value in -1e15..1e15) {
            value.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class Parser(private val s: String) {
        var pos = 0

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> return x
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> {
                        pos++
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException("Division by zero.")
                        x /= d
                    }
                    '%' -> { pos++; x %= parsePower() }
                    else -> return x
                }
            }
            return x
        }

        private fun parsePower(): Double {
            var x = parseFactor()
            if (pos < s.length && s[pos] == '^') {
                pos++
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos >= s.length) throw IllegalArgumentException("Incomplete expression.")
            return when (s[pos]) {
                '+' -> { pos++; parseFactor() }
                '-' -> { pos++; -parseFactor() }
                '(' -> {
                    pos++
                    val x = parseExpression()
                    if (pos >= s.length || s[pos] != ')') {
                        throw IllegalArgumentException("Missing closing parenthesis.")
                    }
                    pos++
                    x
                }
                else -> {
                    val start = pos
                    while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                    if (start == pos) {
                        throw IllegalArgumentException("Unexpected character '${s[pos]}'")
                    }
                    s.substring(start, pos).toDouble()
                }
            }
        }
    }
}
