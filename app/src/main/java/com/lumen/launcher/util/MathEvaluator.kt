package com.lumen.launcher.util

import java.text.DecimalFormat
import kotlin.math.abs

object MathEvaluator {

    data class MathResult(
        val expression: String,
        val formattedResult: String
    )

    fun tryEvaluate(rawInput: String): MathResult? {
        val cleaned = rawInput
            .trim()
            .replace('×', '*')
            .replace('÷', '/')
            .replace("=", "")
            .replace(",", "")
            .trim()

        if (cleaned.length < 3) return null
        val hasOperator = cleaned.any { it == '+' || it == '-' || it == '*' || it == '/' || it == '%' }
        if (!hasOperator) return null
        if (!cleaned.any { it.isDigit() }) return null
        // Avoid treating phone numbers like "+92 300-1234567" or "0300-1234567" as subtraction
        if (cleaned.startsWith("+") && !cleaned.contains("*") && !cleaned.contains("/") && !cleaned.contains("(")) {
            return null
        }
        val digitsAndDashesOnly = cleaned.all { it.isDigit() || it == '-' || it == ' ' || it == '+' }
        if (digitsAndDashesOnly && cleaned.contains('-')) {
            val parts = cleaned.split('-').filter { it.trim().isNotEmpty() }
            if (parts.size >= 2 && parts.any { it.trim().length >= 6 }) {
                return null
            }
        }
        // Only allow math characters
        if (!cleaned.all { it.isDigit() || it in "+-*/%.() " }) return null

        return try {
            val parser = Parser(cleaned.replace(" ", ""))
            val value = parser.parse()
            if (value.isNaN() || value.isInfinite()) return null
            val formatted = if (abs(value - value.toLong()) < 1e-9) {
                value.toLong().toString()
            } else {
                DecimalFormat("#.####").format(value)
            }
            MathResult(rawInput.trim(), formatted)
        } catch (_: Exception) {
            null
        }
    }

    private class Parser(private val str: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            pos++
            ch = if (pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < str.length) throw IllegalArgumentException("Unexpected char")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> {
                        val divisor = parseFactor()
                        if (abs(divisor) < 1e-12) throw ArithmeticException("Division by zero")
                        x /= divisor
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else {
                throw IllegalArgumentException("Unexpected char")
            }

            if (eat('%'.code)) {
                x /= 100.0
            }
            return x
        }
    }
}
