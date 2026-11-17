package com.saif.alarmtimer

import com.saif.alarmtimer.util.MathChallenge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathChallengeTest {

    @Test
    fun answerAlwaysMatchesTheOperator() {
        repeat(500) { seed ->
            val question = MathChallenge.generate(Random(seed))
            val expected = when (question.operator) {
                '+' -> question.left + question.right
                '-' -> question.left - question.right
                '×' -> question.left * question.right
                else -> error("unsupported operator ${question.operator}")
            }
            assertEquals("seed=$seed", expected, question.answer)
        }
    }

    @Test
    fun operandsStayInRangeAndSubtractionNeverGoesNegative() {
        repeat(500) { seed ->
            val question = MathChallenge.generate(Random(seed))
            assertTrue(question.left in 2..9)
            assertTrue(question.right in 2..9)
            assertTrue(question.answer >= 0)
            assertTrue(question.operator in setOf('+', '-', '×'))
        }
    }

    @Test
    fun promptRendersWithoutLeadingSpaces() {
        val question = MathChallenge.generate(Random(7))
        assertEquals("${question.left} ${question.operator} ${question.right}", question.prompt)
    }
}
