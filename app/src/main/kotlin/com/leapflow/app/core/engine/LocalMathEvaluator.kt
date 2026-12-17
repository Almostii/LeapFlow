package com.leapflow.app.core.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * 有界高精度本地数学表达式求值器：
 * 借鉴自 AVMLOVER/Shortcuts (GPL-3.0) core/Calculator.kt，
 * 纯 Kotlin BigDecimal 递归下降解析，零 JS/eval 注入风险，支持四则、乘方、括号及常用函数。
 */
object LocalMathEvaluator {

    private val MC = MathContext.DECIMAL128
    private val NUMBER = Regex("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?")

    fun evaluate(expression: String): String {
        val trimmed = expression.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 2048) { "数学表达式为空或过长" }
        val value = Parser(trimmed).parse()
        return value.stripTrailingZeros().toPlainString()
    }

    private class Parser(private val source: String) {
        private var index = 0
        private var depth = 0

        fun parse(): BigDecimal = sum().also {
            skip()
            require(index == source.length) { "数学表达式语法有误（位置 ${index + 1}）" }
        }

        private fun skip() {
            while (index < source.length && source[index].isWhitespace()) index++
        }

        private fun take(char: Char): Boolean {
            skip()
            return if (index < source.length && source[index] == char) {
                index++
                true
            } else {
                false
            }
        }

        private fun bounded(value: BigDecimal): BigDecimal = value.round(MC)

        private fun sum(): BigDecimal {
            var result = product()
            while (true) {
                result = when {
                    take('+') -> bounded(result.add(product(), MC))
                    take('-') -> bounded(result.subtract(product(), MC))
                    else -> return result
                }
            }
        }

        private fun product(): BigDecimal {
            var result = unary()
            while (true) {
                result = when {
                    take('*') -> bounded(result.multiply(unary(), MC))
                    take('/') -> {
                        val divisor = unary()
                        require(divisor.signum() != 0) { "除数不能为 0" }
                        bounded(result.divide(divisor, MC))
                    }
                    take('%') -> {
                        val divisor = unary()
                        require(divisor.signum() != 0) { "取模除数不能为 0" }
                        bounded(result.remainder(divisor, MC))
                    }
                    else -> return result
                }
            }
        }

        private fun unary(): BigDecimal {
            require(++depth <= 96) { "表达式括号嵌套过深" }
            return try {
                when {
                    take('+') -> unary()
                    take('-') -> unary().negate()
                    else -> power()
                }
            } finally {
                depth--
            }
        }

        private fun power(): BigDecimal {
            val base = atom()
            if (!take('^')) return base
            val exponent = unary().intValueExact()
            require(exponent in -100..100) { "指数超出安全范围 (-100..100)" }
            val powVal = bounded(base.pow(abs(exponent), MC))
            return if (exponent >= 0) {
                powVal
            } else {
                require(powVal.signum() != 0) { "0 的负次幂无定义" }
                bounded(BigDecimal.ONE.divide(powVal, MC))
            }
        }

        private fun atom(): BigDecimal {
            skip()
            if (take('(')) {
                val res = sum()
                require(take(')')) { "缺少右括号 )" }
                return res
            }
            require(index < source.length) { "数学表达式不完整" }
            if (source[index].isLetter() || source[index] == '_') {
                val start = index++
                while (index < source.length && (source[index].isLetterOrDigit() || source[index] == '_')) {
                    index++
                }
                val name = source.substring(start, index).lowercase()
                if (!take('(')) {
                    return when (name) {
                        "pi" -> BigDecimal("3.141592653589793238462643383279503")
                        "e" -> BigDecimal("2.718281828459045235360287471352662")
                        else -> throw IllegalArgumentException("未知常量：$name")
                    }
                }
                val first = sum()
                val res = when (name) {
                    "abs" -> first.abs()
                    "round", "ceil", "floor" -> {
                        val digits = if (take(',')) sum().intValueExact() else 0
                        require(digits in -10..12) { "小数位数超出范围" }
                        val mode = when (name) {
                            "ceil" -> RoundingMode.CEILING
                            "floor" -> RoundingMode.FLOOR
                            else -> RoundingMode.HALF_UP
                        }
                        first.setScale(digits, mode)
                    }
                    "min", "max" -> {
                        require(take(',')) { "$name 需要两个参数" }
                        val second = sum()
                        if (name == "min") first.min(second) else first.max(second)
                    }
                    "pow" -> {
                        require(take(',')) { "pow 需要两个参数" }
                        val second = sum()
                        floating(first.toDouble().pow(second.toDouble()))
                    }
                    "sqrt" -> {
                        require(first.signum() >= 0) { "负数无法开平方根" }
                        floating(sqrt(first.toDouble()))
                    }
                    "cbrt" -> floating(cbrt(first.toDouble()))
                    "sin" -> floating(sin(first.toDouble() * PI / 180.0))
                    "cos" -> floating(cos(first.toDouble() * PI / 180.0))
                    "tan" -> {
                        val turns = first.toDouble() / 90.0
                        if (turns.isFinite() && turns == floor(turns) && (turns.toInt() % 2 != 0)) {
                            throw IllegalArgumentException("tan(${first}°) 无定义")
                        }
                        floating(tan(first.toDouble() * PI / 180.0))
                    }
                    "asin" -> floating(asin(first.toDouble()) * 180.0 / PI)
                    "acos" -> floating(acos(first.toDouble()) * 180.0 / PI)
                    "atan" -> floating(atan(first.toDouble()) * 180.0 / PI)
                    else -> throw IllegalArgumentException("不支持的函数：$name")
                }
                require(take(')')) { "函数 $name 缺少右括号 )" }
                return bounded(res)
            }
            val match = NUMBER.find(source, index)?.takeIf { it.range.first == index }
                ?: throw IllegalArgumentException("无法解析数字（位置 ${index + 1}）")
            index += match.value.length
            return bounded(BigDecimal(match.value))
        }

        private fun floating(number: Double): BigDecimal {
            require(number.isFinite()) { "计算结果溢出或无效" }
            return BigDecimal.valueOf(number).round(MathContext(15, RoundingMode.HALF_EVEN))
        }
    }
}
