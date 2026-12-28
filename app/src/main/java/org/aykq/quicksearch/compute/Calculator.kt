package org.aykq.quicksearch.compute

import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.max

sealed class CalcResult {
    data class Success(val value: Double, val reading: String) : CalcResult()

    data class Error(val message: String, val incomplete: Boolean) : CalcResult()
}

object Calculator {

    fun evaluate(expression: String, style: NumberStyle): CalcResult = try {
        val tokens = tokenize(expression, style)
        val rpn = toRpn(tokens)
        CalcResult.Success(evalRpn(rpn), reading(tokens, style))
    } catch (e: ArithmeticException) {
        CalcResult.Error("Undefined (division by zero)", incomplete = false)
    } catch (e: IllegalArgumentException) {
        CalcResult.Error("Invalid expression", incomplete = true)
    }

    private sealed class Token {
        data class Num(val value: Double) : Token()
        data class Op(val symbol: Char) : Token()
        object Negate : Token()
        object LParen : Token()
        object RParen : Token()
    }

    private fun tokenize(input: String, style: NumberStyle): List<Token> {
        val tokens = mutableListOf<Token>()
        val s = input.replace(" ", "")
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                isNumberChar(c) -> {
                    val start = i
                    while (i < s.length && isNumberChar(s[i])) i++
                    tokens += Token.Num(number(s.substring(start, i), style))
                }
                c == '-' && isUnaryPosition(tokens) -> {
                    i++
                    if (i >= s.length || (s[i] != '(' && !isNumberChar(s[i]))) throw IllegalArgumentException()
                    tokens += Token.Negate
                }
                c in "+-*/%^" -> {
                    tokens += Token.Op(c)
                    i++
                }
                c == '(' -> {
                    tokens += Token.LParen
                    i++
                }
                c == ')' -> {
                    tokens += Token.RParen
                    i++
                }
                else -> throw IllegalArgumentException()
            }
        }
        if (tokens.isEmpty()) throw IllegalArgumentException()
        return tokens
    }

    private fun isNumberChar(c: Char) = c.isDigit() || c == '.' || c == ','

    private fun isUnaryPosition(tokens: List<Token>): Boolean {
        val last = tokens.lastOrNull() ?: return true
        return last is Token.Op || last == Token.LParen || last == Token.Negate
    }

    private fun reading(tokens: List<Token>, style: NumberStyle): String = tokens.joinToString("") { token ->
        when (token) {
            is Token.Num -> style.ungrouped(token.value)
            is Token.Op -> when (token.symbol) {
                '^' -> "^"
                '*' -> " × "
                '/' -> " ÷ "
                else -> " ${token.symbol} "
            }
            Token.Negate -> "-"
            Token.LParen -> "("
            Token.RParen -> ")"
        }
    }

    private fun number(text: String, style: NumberStyle): Double =
        finite(style.parse(text) ?: throw IllegalArgumentException())

    private fun finite(value: Double): Double =
        if (value.isFinite()) value else throw IllegalArgumentException()

    // Adds in decimal so 0.1+0.2-0.3 is 0; the residue cut must stay near machine precision.
    private fun sum(a: Double, b: Double): Double {
        val result = BigDecimal.valueOf(a).add(BigDecimal.valueOf(b)).toDouble()
        val fractional = a % 1.0 != 0.0 || b % 1.0 != 0.0
        return if (fractional && abs(result) <= max(abs(a), abs(b)) * 1e-15) 0.0 else result
    }

    private const val NEGATE_PRECEDENCE = 3

    private fun precedence(op: Char): Int = when (op) {
        '+', '-' -> 1
        '*', '/', '%' -> 2
        '^' -> 4
        else -> 0
    }

    private fun isRightAssociative(op: Char) = op == '^'

    private fun toRpn(tokens: List<Token>): List<Token> {
        val output = mutableListOf<Token>()
        val opStack = ArrayDeque<Token>()
        for (token in tokens) {
            when (token) {
                is Token.Num -> output += token
                is Token.Op -> {
                    while (opStack.isNotEmpty() && opStack.last() != Token.LParen) {
                        val top = (opStack.last() as? Token.Op)?.let { precedence(it.symbol) } ?: NEGATE_PRECEDENCE
                        val shouldPop = if (isRightAssociative(token.symbol)) {
                            top > precedence(token.symbol)
                        } else {
                            top >= precedence(token.symbol)
                        }
                        if (!shouldPop) break
                        output += opStack.removeLast()
                    }
                    opStack.addLast(token)
                }
                Token.LParen, Token.Negate -> opStack.addLast(token)
                Token.RParen -> {
                    while (opStack.isNotEmpty() && opStack.last() != Token.LParen) {
                        output += opStack.removeLast()
                    }
                    if (opStack.isEmpty()) throw IllegalArgumentException()
                    opStack.removeLast()
                }
            }
        }
        while (opStack.isNotEmpty()) {
            val top = opStack.removeLast()
            if (top == Token.LParen) throw IllegalArgumentException()
            output += top
        }
        return output
    }

    private fun evalRpn(rpn: List<Token>): Double {
        val stack = ArrayDeque<Double>()
        for (token in rpn) {
            when (token) {
                is Token.Num -> stack.addLast(token.value)
                Token.Negate -> {
                    if (stack.isEmpty()) throw IllegalArgumentException()
                    stack.addLast(-stack.removeLast())
                }
                is Token.Op -> {
                    if (stack.size < 2) throw IllegalArgumentException()
                    val b = stack.removeLast()
                    val a = stack.removeLast()
                    val result =
                        when (token.symbol) {
                            '+' -> sum(a, b)
                            '-' -> sum(a, -b)
                            '*' -> a * b
                            '/' -> if (b == 0.0) throw ArithmeticException() else a / b
                            '%' -> if (b == 0.0) throw ArithmeticException() else a % b
                            '^' -> Math.pow(a, b)
                            else -> throw IllegalArgumentException()
                        }
                    stack.addLast(finite(result))
                }
                else -> throw IllegalArgumentException()
            }
        }
        if (stack.size != 1) throw IllegalArgumentException()
        return stack.removeLast()
    }
}
