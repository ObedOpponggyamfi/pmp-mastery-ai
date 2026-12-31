package com.pmpmastery.engine

import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Review(val streak: Int = 0, val ease: Double = 2.3, val intervalDays: Double = 0.0, val dueAt: Long = 0, val attempts: Int = 0, val wrong: Int = 0)

/** Spaced repetition. Mistakes come back the next day, repeated mistakes stay close, and mastered items fade to at most 120 days, never to nothing. */
object Spacing {
    const val DAY = 86_400_000L; const val MAX_DAYS = 120.0
    fun next(r: Review, correct: Boolean, now: Long, unsure: Boolean = false): Review {
        if (!correct) return r.copy(streak = 0, ease = (r.ease - 0.2).coerceAtLeast(1.3), intervalDays = 1.0, dueAt = now + DAY, attempts = r.attempts + 1, wrong = r.wrong + 1)
        val ease = if (unsure) (r.ease - 0.1).coerceAtLeast(1.3) else (r.ease + 0.05).coerceAtMost(2.8)
        // Someone who has missed an item three times or more waits less between reviews.
        val drag = if (r.wrong >= 3) 0.6 else 1.0
        val d = (when (r.streak) { 0 -> if (r.wrong > 0) 2.0 else 4.0; 1 -> 7.0; else -> r.intervalDays * ease } * drag * if (unsure) 0.6 else 1.0).coerceIn(1.0, MAX_DAYS)
        return r.copy(streak = r.streak + 1, ease = ease, intervalDays = d, dueAt = now + (d * DAY).toLong(), attempts = r.attempts + 1)
    }
    fun mastered(r: Review) = r.streak >= 3 && r.intervalDays >= 14
}

data class Attempt(val questionId: String, val task: String, val approach: Approach, val difficulty: Difficulty, val correct: Boolean, val at: Long, val ms: Long,
    val confident: Boolean? = null, val changes: Int = 0, val category: Category = Category.APPLICATION)
data class Mock(val at: Long, val total: Int, val correct: Int, val answered: Int, val usedMs: Long, val limitMs: Long)
data class Slice(val key: String, val attempts: Int, val correct: Int, val avgMs: Long) { val accuracy get() = if (attempts == 0) 0.0 else correct.toDouble() / attempts }
data class Part(val name: String, val score: Double, val weight: Int, val note: String)
data class Readiness(val index: Int, val parts: List<Part>, val evidence: String, val enough: Boolean)

object Analytics {
    fun by(a: List<Attempt>, key: (Attempt) -> String): List<Slice> = a.groupBy(key).map { (k, l) -> Slice(k, l.size, l.count { it.correct }, l.map { it.ms }.average().toLong()) }.sortedBy { it.key }

    /**
     * Weakness from 0 (strong) to 1 (weak). Few answers pull the score toward the middle, so one bad answer does not brand a topic as weak.
     * Recent answers count more: each answer weighs half as much as one given 30 days later.
     */
    fun weakness(a: List<Attempt>, now: Long): Map<String, Double> = a.groupBy { it.task }.mapValues { (_, l) ->
        var w = 0.0; var c = 0.0
        for (x in l) { val k = Math.pow(0.5, (now - x.at).toDouble() / (30 * Spacing.DAY)); w += k; if (x.correct) c += k }
        1 - (c + 3 * 0.65) / (w + 3)
    }
    fun weakTasks(a: List<Attempt>, now: Long, min: Int = 4): List<Pair<Slice, Double>> { val w = weakness(a, now); return by(a) { it.task }.filter { it.attempts >= min && w[it.key]!! > 0.38 }.map { it to w[it.key]!! }.sortedByDescending { it.second } }
    fun strongTasks(a: List<Attempt>, now: Long, min: Int = 5): List<Slice> { val w = weakness(a, now); return by(a) { it.task }.filter { it.attempts >= min && w[it.key]!! < 0.25 }.sortedBy { w[it.key] } }
    /** Answers that took more than twice the usual time. */
    fun slow(a: List<Attempt>): List<Attempt> { val m = a.map { it.ms }.sorted().let { if (it.isEmpty()) return emptyList() else it[it.size / 2] }; return a.filter { it.ms > 2 * m && it.ms > 90_000 }.sortedByDescending { it.ms } }
    /** Of questions answered right and then met again at least three days later, the share still right. */
    fun retention(a: List<Attempt>): Pair<Int, Int> { var n = 0; var k = 0
        for (l in a.groupBy { it.questionId }.values) { val s = l.sortedBy { it.at }; for (i in 1 until s.size) if (s[i - 1].correct && s[i].at - s[i - 1].at >= 3 * Spacing.DAY) { n++; if (s[i].correct) k++ } }
        return k to n }

    const val LIMITS = "This is a study guide made by this app from your own practice. It is not a PMI score, a pass mark or a prediction. PMI does not publish its passing standard."

    fun readiness(a: List<Attempt>, mocks: List<Mock>, now: Long): Readiness {
        val recent = a.sortedByDescending { it.at }.take(200)
        val acc = if (recent.isEmpty()) 0.0 else recent.count { it.correct }.toDouble() / recent.size
        fun scale(x: Double, lo: Double, hi: Double) = ((x - lo) / (hi - lo)).coerceIn(0.0, 1.0)
        val covered = a.groupBy { it.task }.count { it.value.size >= 5 }
        val chunks = recent.chunked(20).filter { it.size >= 10 }.map { c -> c.count { it.correct }.toDouble() / c.size }
        val sd = if (chunks.size < 2) 1.0 else chunks.average().let { m -> sqrt(chunks.sumOf { (it - m) * (it - m) } / chunks.size) }
        val full = mocks.filter { it.total >= 150 }.sortedByDescending { it.at }.take(3)
        val mock = if (full.isEmpty()) 0.0 else full.map { it.correct.toDouble() / it.total }.average()
        val time = if (full.isNotEmpty()) full.map { m -> (m.answered.toDouble() / m.total).coerceAtMost(1.0) }.average() else if (recent.isEmpty()) 0.0 else scale(-recent.map { it.ms }.average(), -160_000.0, -80_000.0) * 0.6
        val (k, n) = retention(a); val weak = weakTasks(a, now).size
        val parts = listOf(
            Part("Recent accuracy", scale(acc, 0.4, 0.8), 25, if (recent.isEmpty()) "No answers yet" else "${(acc * 100).roundToInt()}% of your last ${recent.size} answers"),
            Part("Full mock exams", scale(mock, 0.4, 0.8), 25, if (full.isEmpty()) "No full mock exam yet" else "${(mock * 100).roundToInt()}% average over ${full.size}"),
            Part("Outline coverage", covered / Blueprint2026.tasks.size.toDouble(), 15, "$covered of ${Blueprint2026.tasks.size} tasks with 5 or more answers"),
            Part("Consistency", if (chunks.size < 2) 0.0 else scale(-sd, -0.2, -0.05), 10, if (chunks.size < 2) "Needs at least 40 answers" else "Results vary by about ${(sd * 100).roundToInt()} points"),
            Part("Time management", time, 10, if (full.isEmpty()) "Judged fully after a full mock exam" else "${(time * 100).roundToInt()}% of mock questions answered in time"),
            Part("Knowledge retention", if (n < 10) 0.0 else scale(k.toDouble() / n, 0.5, 0.9), 10, if (n < 10) "Needs 10 repeated questions" else "$k of $n still right after three days or more"),
            Part("Weak topics cleared", if (a.size < 50) 0.0 else (1 - weak / 8.0).coerceIn(0.0, 1.0), 5, if (a.size < 50) "Needs at least 50 answers" else if (weak == 0) "None outstanding" else "$weak still weak"),
        )
        val enough = a.size >= 150 && full.isNotEmpty()
        return Readiness(parts.sumOf { it.score * it.weight }.roundToInt(), parts, if (enough) "Based on ${a.size} answers and ${full.size} full mock ${if (full.size == 1) "exam" else "exams"}." else "Early estimate. It needs 150 answers and one full mock exam to mean much.", enough)
    }
}
