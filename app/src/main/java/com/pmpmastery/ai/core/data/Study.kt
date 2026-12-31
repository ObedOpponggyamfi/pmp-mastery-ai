package com.pmpmastery.ai.core.data

import androidx.room.withTransaction
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.engine.*
import java.time.DayOfWeek
import java.time.LocalDate

data class Snapshot(val attempts: List<Attempt> = emptyList(), val mocks: List<Mock> = emptyList(), val readiness: Readiness? = null, val history: List<ReadinessAssessment> = emptyList(), val time: List<LearningTime> = emptyList(), val bank: Int = 0, val seen: Int = 0, val done: Set<String> = emptySet(), val now: Long = 0,
    val types: Map<MistakeType, Int> = emptyMap(), val due: Int = 0, val repeated: Int = 0, val skipped: Int = 0) {
    val next get() = Intelligence.next(attempts, mocks, types, due, repeated, now)
    val accuracy get() = if (attempts.isEmpty()) 0.0 else attempts.count { it.correct }.toDouble() / attempts.size
}
class Study(private val db: PmpDatabase, private val questions: Questions, private val exams: Exams) {
    private val plans = db.plans(); val plan = plans.watchPlan(); val dao get() = plans
    fun today() = LocalDate.now().toEpochDay()

    suspend fun snapshot(): Snapshot { val now = System.currentTimeMillis(); val a = questions.attempts(); val m = exams.mocks(); val r = Analytics.readiness(a, m, now); if (a.isNotEmpty()) db.practice().readiness(ReadinessAssessment(today(), r.index, r.enough))
        return Snapshot(a, m, r, db.practice().readiness(), db.practice().timeSince(today() - 27), db.questions().count(), a.map { it.questionId }.toSet().size, db.content().progress().filter { it.completedAt != null }.map { it.task }.toSet(), now,
            db.practice().mistakeTypes().mapNotNull { r -> enumOf<MistakeType>(r.key)?.let { it to r.n } }.toMap(), db.practice().dueCount(now), db.practice().repeatedCount(), db.practice().skippedCount()) }

    suspend fun addTime(kind: String, ms: Long) { if (ms <= 0) return; val d = today(); val p = db.practice(); p.time(LearningTime(d, kind, (p.time(d, kind)?.ms ?: 0) + ms)) }

    suspend fun create(s: PlanSetup) = db.withTransaction { plans.deactivate(); val id = plans.plan(StudyPlan(start = s.start.toEpochDay(), exam = s.exam.toEpochDay(), minutes = s.minutes, days = s.days.joinToString(",") { "${it.value}" }, level = s.level, weakest = s.weakest, prefers = s.prefers, weekly = s.weeklyMinis, active = true, updatedAt = System.currentTimeMillis())); fill(id, s) }
    private suspend fun fill(id: Long, s: PlanSetup) { val now = System.currentTimeMillis(); val weak = Analytics.weakTasks(questions.attempts(), now).map { it.first.key }; val done = db.content().progress().filter { it.completedAt != null }.map { it.task }.toSet()
        plans.items(Planner.build(s, weak, done, exams.mocks().count { it.total >= 150 }).flatMap { d -> d.items.mapIndexed { i, x -> StudyScheduleItem(planId = id, day = d.date.toEpochDay(), position = i, phase = d.phase, kind = x.kind, ref = x.ref, label = x.label, amount = x.amount, minutes = x.minutes) } }) }
    /** Rebuilds the days from today using what has really happened: finished lessons drop out and weak topics return for revision. Finished items stay as history. */
    suspend fun adapt(): Boolean = db.withTransaction { val p = plans.current() ?: return@withTransaction false; if (p.exam <= today()) return@withTransaction false
        plans.clearFrom(p.id, 0); val keep = plans.items(p.id).filter { it.day == today() }.map { it.kind to it.ref }.toSet(); fill(p.id, PlanSetup(LocalDate.now(), LocalDate.ofEpochDay(p.exam), p.minutes, p.days.split(',').map { DayOfWeek.of(it.toInt()) }.toSet(), p.level, p.weakest, p.prefers, p.weekly)); plans.update(p.copy(updatedAt = System.currentTimeMillis()))
        plans.items(p.id).filter { it.day == today() && it.doneAt == null && (it.kind to it.ref) in keep }.forEach { plans.done(it.id, System.currentTimeMillis()) }; true }
    suspend fun finished(k: StudyKind, ref: String) = plans.autoDone(today(), k, ref, System.currentTimeMillis())
}
