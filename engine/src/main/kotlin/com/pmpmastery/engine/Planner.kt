package com.pmpmastery.engine

import java.time.DayOfWeek
import java.time.LocalDate

enum class StudyKind(val label: String) { LESSON("Lesson"), QUESTIONS("Practice questions"), FLASHCARDS("Flashcards"), FORMULA("Formula practice"), DOMAIN_TEST("Domain assessment"), MOCK("Full mock exam"), REVISION("Revision") }
data class PlanItem(val kind: StudyKind, val ref: String, val label: String, val amount: Int, val minutes: Int)
data class PlanDay(val date: LocalDate, val phase: String, val items: List<PlanItem>)
data class PlanSetup(val start: LocalDate, val exam: LocalDate, val minutes: Int, val days: Set<DayOfWeek>, val level: Difficulty = Difficulty.BEGINNER, val weakest: String? = null, val prefers: StudyKind = StudyKind.QUESTIONS, val weeklyMinis: Int = 1)

object Planner {
    /** [weak] and [done] let the plan be rebuilt from real results: weak topics come back in revision and finished lessons drop out. */
    fun build(s: PlanSetup, weak: List<String> = emptyList(), done: Set<String> = emptySet(), mocksDone: Int = 0): List<PlanDay> {
        require(s.exam.isAfter(s.start)) { "The exam date must be after the start date" }; require(s.days.isNotEmpty()) { "Choose at least one study day" }; require(s.minutes >= 15) { "Allow at least 15 minutes a day" }
        val dates = generateSequence(s.start) { it.plusDays(1) }.takeWhile { it.isBefore(s.exam) }.filter { it.dayOfWeek in s.days }.toList()
        if (dates.isEmpty()) return emptyList()
        val lessons = Blueprint2026.tasks.map { it.code }.filter { it !in done }.let { l -> val order = listOf("R", "P", "B").sortedByDescending { if (it == s.weakest) 1 else 0 }; val q = order.associateWith { d -> ArrayDeque(l.filter { domainOf(it) == d }) }; val out = ArrayList<String>(); while (q.values.any { it.isNotEmpty() }) for (d in order) q[d]!!.removeFirstOrNull()?.let { out += it }; out }
        val n = dates.size; val learnDays = if (lessons.isEmpty()) 0 else (n * when (s.level) { Difficulty.BEGINNER -> 0.62; Difficulty.INTERMEDIATE -> 0.5; else -> 0.35 }).toInt().coerceAtLeast(1).coerceAtMost(n)
        val finalDays = (n * 0.15).toInt().coerceIn(if (n > 5) 2 else 0, 14)
        // Mock exams sit in the second half and never on the last study day.
        val wantMocks = ((n * s.minutes / 60) / 20).coerceIn(if (n >= 6) 1 else 0, 5).let { (it - mocksDone).coerceAtLeast(if (n >= 10) 1 else 0) }
        val from = (n * 0.45).toInt(); val mocks = (0 until wantMocks).map { i -> from + (n - 2 - from) * (i + 1) / wantMocks.coerceAtLeast(1) }.filter { it in 0..n - 2 }.toSet()
        val weakQ = ArrayDeque(weak.ifEmpty { Blueprint2026.tasks.map { it.code }.filter { s.weakest == null || domainOf(it) == s.weakest } })
        fun nextWeak() = weakQ.removeFirst().also { weakQ.addLast(it) }
        val doms = listOf("R", "P", "B"); var dt = 0; var li = 0; val weekly = 7 / s.weeklyMinis.coerceIn(1, 7)
        return dates.mapIndexed { i, date ->
            val phase = if (i < learnDays) "Learn" else if (i < n - finalDays) "Strengthen" else "Final review"; val items = ArrayList<PlanItem>(); var left = s.minutes
            fun add(k: StudyKind, ref: String, label: String, amount: Int, min: Int) { if (min > 0 && amount > 0) { items += PlanItem(k, ref, label, amount, min); left -= min } }
            fun title(c: String) = Blueprint2026.task(c)!!.title
            if (i in mocks) { add(StudyKind.MOCK, "FULL", "Full mock exam: 180 questions, 240 minutes", 180, 240); if (s.minutes < 240) items += PlanItem(StudyKind.REVISION, "NOTE", "Set aside a longer session today, or take the exam in parts: it saves your place", 0, 0); return@mapIndexed PlanDay(date, phase, items) }
            if (i == n - 1) { add(StudyKind.FLASHCARDS, "DUE", "Light flashcard review", 20, 15); add(StudyKind.REVISION, "FORMULAS", "Read the formula sheet once, then rest", 1, 15); return@mapIndexed PlanDay(date, "Final review", items) }
            if (phase == "Learn") { val until = if (learnDays == 0) 0 else ((i + 1) * lessons.size + learnDays - 1) / learnDays; while (li < until && li < lessons.size) { val c = lessons[li++]; add(StudyKind.LESSON, c, title(c), 1, 20); add(StudyKind.QUESTIONS, c, "Questions on: ${title(c)}", 8, 12) } }
            else { val c = nextWeak(); add(StudyKind.REVISION, c, "Revise: ${title(c)}", 1, 10); add(StudyKind.QUESTIONS, c, "Questions on: ${title(c)}", 10, 15) }
            if (i % weekly == weekly - 1 && left >= 20) { val d = doms[dt++ % 3]; add(StudyKind.DOMAIN_TEST, d, "${DOMAIN_NAMES[d]} assessment", 20, 27) }
            if (i % 4 == 2 && left >= 10) add(StudyKind.FORMULA, "MIX", "Formula drills", 6, 10)
            if (left >= 5) add(StudyKind.FLASHCARDS, "DUE", "Flashcards due today", if (s.prefers == StudyKind.FLASHCARDS) 25 else 15, if (s.prefers == StudyKind.FLASHCARDS) 15 else 8)
            if (left >= 10) { val q = (left / 1.4).toInt().coerceIn(5, 60); add(StudyKind.QUESTIONS, "MIXED", "Mixed questions, including past mistakes", q, (q * 1.4).toInt()) }
            PlanDay(date, phase, items)
        }
    }
}
