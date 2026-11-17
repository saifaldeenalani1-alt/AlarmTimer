package com.saif.alarmtimer.util

import kotlin.random.Random

data class MathQuestion(
    val left: Int,
    val operator: Char,
    val right: Int
) {
    val answer: Int
        get() = when (operator) {
            '+' -> left + right
            '-' -> left - right
            '×' -> left * right
            else -> 0
        }

    val prompt: String
        get() = "$left $operator $right"
}

object MathChallenge {

    fun generate(random: Random = Random.Default): MathQuestion {
        val operator = listOf('+', '-', '×').random(random)
        val first = random.nextInt(2, 10)
        val second = random.nextInt(2, 10)
        return when (operator) {
            '-' -> if (first >= second) {
                MathQuestion(first, operator, second)
            } else {
                MathQuestion(second, operator, first)
            }
            else -> MathQuestion(first, operator, second)
        }
    }
}
