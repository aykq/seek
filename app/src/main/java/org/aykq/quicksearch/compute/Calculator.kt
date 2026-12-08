package org.aykq.quicksearch.compute

sealed class CalcResult {
    data class Success(val value: Double) : CalcResult()

    data class Error(val message: String, val incomplete: Boolean) : CalcResult()
}

object Calculator {

    fun evaluate(expression: String): CalcResult = try {
        val tokens = tokenize(expression)
        val rpn = toRpn(tokens)
        CalcResult.Success(evalRpn(rpn))
    } catch (e: ArithmeticException) {
        CalcResult.Error("Undefined (division by zero)", incomplete = false)
    } catch (e: IllegalArgumentException) {
        CalcResult.Error("Invalid expression", incomplete = true)
    }

    private sealed class Token {
        data class Num(val value: Double) : Token()
        data class Op(val symbol: Char) : Token()
        object LParen : Token()
        object RParen : Token()
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        val s = input.replace(" ", "")
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    tokens += Token.Num(s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException())
                }
                c == '-' && (tokens.isEmpty() || tokens.last() is Token.Op || tokens.last() == Token.LParen) -> {
                    i++
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    if (start == i) throw IllegalArgumentException()
                    tokens += Token.Num(-(s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException()))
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

    private fun precedence(op: Char): Int = when (op) {
        '+', '-' -> 1
        '*', '/', '%' -> 2
        '^' -> 3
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
                    while (opStack.isNotEmpty() && opStack.last() is Token.Op) {
                        val top = (opStack.last() as Token.Op).symbol
                        val shouldPop = if (isRightAssociative(token.symbol)) {
                            precedence(top) > precedence(token.symbol)
                        } else {
                            precedence(top) >= precedence(token.symbol)
                        }
                        if (!shouldPop) break
                        output += opStack.removeLast()
                    }
                    opStack.addLast(token)
                }
                Token.LParen -> opStack.addLast(token)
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
                is Token.Op -> {
                    if (stack.size < 2) throw IllegalArgumentException()
                    val b = stack.removeLast()
                    val a = stack.removeLast()
                    stack.addLast(
                        when (token.symbol) {
                            '+' -> a + b
                            '-' -> a - b
                            '*' -> a * b
                            '/' -> if (b == 0.0) throw ArithmeticException() else a / b
                            '%' -> if (b == 0.0) throw ArithmeticException() else a % b
                            '^' -> Math.pow(a, b)
                            else -> throw IllegalArgumentException()
                        },
                    )
                }
                else -> throw IllegalArgumentException()
            }
        }
        if (stack.size != 1) throw IllegalArgumentException()
        return stack.removeLast()
    }
}
