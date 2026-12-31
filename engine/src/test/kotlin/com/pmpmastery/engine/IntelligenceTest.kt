package com.pmpmastery.engine

import org.junit.Assert.*
import org.junit.Test

class IntelligenceTest {
    private val day = Spacing.DAY
    private fun at(id: String, correct: Boolean, d: Int, task: String = "P1", sure: Boolean? = null) = Attempt(id, task, Approach.AGILE, Difficulty.ADVANCED, correct, d * day, 60_000, sure, 0, Category.SITUATIONAL)

    @Test fun retentionIsMeasuredOnlyAfterARightAnswer() {
        val g = Intelligence.retention(listOf(at("a", true, 0), at("a", true, 1), at("a", false, 9), at("a", true, 40), at("b", false, 0), at("b", true, 2)))
        assertEquals(listOf(1, 3, 7, 14, 30), g.map { it.days })
        assertEquals(1, g[0].total); assertEquals(1, g[0].right)
        assertEquals(1, g[2].total); assertEquals(0, g[2].right)
        assertEquals(0, g[4].total)
    }

    @Test fun mistakeGuessesFollowTheEvidence() {
        fun q(stem: String, c: Category = Category.SITUATIONAL, ap: Approach = Approach.PREDICTIVE) = Question("x", "P1", approach = ap, difficulty = Difficulty.ADVANCED, format = Format.SINGLE, category = c, environment = Environment.GENERAL, stem = stem, options = listOf(Option("a", "one two three four five six seven eight nine ten", true), Option("b", "one two three four five six seven eight nine ten")))
        val long = "A project manager is leading a large programme with many suppliers and a sponsor who expects weekly reports on progress and cost."
        assertEquals(MistakeType.RUSHED, Intelligence.suggest(q(long), 2_000))
        assertEquals(MistakeType.FORMULA, Intelligence.suggest(q(long, Category.CALCULATION), 60_000))
        assertEquals(MistakeType.ROOT_CAUSE, Intelligence.suggest(q("The same defect keeps returning. What should happen?"), 60_000))
        assertEquals(MistakeType.PRIORITY, Intelligence.suggest(q("What should the project manager do first?"), 60_000))
        assertEquals(MistakeType.APPROACH, Intelligence.suggest(q("The team disagrees about the backlog.", ap = Approach.AGILE), 60_000))
        assertEquals(MistakeType.KNOWLEDGE, Intelligence.suggest(q("Which document records this?", Category.KNOWLEDGE), 60_000))
    }

    @Test fun adviceAsksForMoreEvidenceThenNamesWeakTopics() {
        assertEquals("exam", Intelligence.next(emptyList(), emptyList(), emptyMap(), 0, 0, 0).single().route)
        val a = (1..30).map { at("q$it", it > 24, 0, "P1") } + (1..30).map { at("r$it", true, 0, "R1") }
        val advice = Intelligence.next(a, emptyList(), mapOf(MistakeType.FORMULA to 9), 12, 4, day)
        assertEquals("mistakes", advice.first().route)
        assertTrue(advice.any { it.route == "lesson/P1" })
        assertTrue(advice.size <= 4)
    }

    @Test fun oddQuestionsAreFlaggedOnlyWithEnoughAnswers() {
        assertTrue(Intelligence.flags(List(4) { at("a", false, it) }).isEmpty())
        assertEquals("a", Intelligence.flags(List(5) { at("a", false, it, sure = true) }).single().questionId)
        assertNull(Intelligence.level(List(9) { at("a", true, it) }))
        assertEquals(100, Intelligence.level(List(10) { at("a", true, it) }))
    }
}
