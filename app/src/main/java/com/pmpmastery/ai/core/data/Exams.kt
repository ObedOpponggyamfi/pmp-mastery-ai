package com.pmpmastery.ai.core.data

import androidx.room.withTransaction
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.engine.*

data class ExamSpec(val title: String, val pick: Pick, val minutes: Int, val breaks: Boolean = false)
data class ExamState(val session: ExamSession, val items: List<ExamQuestion>, val questions: Map<String, Question>, val cases: Map<String, CaseRow>) { val sections: Int get() = (items.maxOfOrNull { it.section } ?: 0) + 1 }
data class ExamReport(val session: ExamSession, val result: ExamResult, val rows: List<ExamReviewRow>, val domains: List<Slice>, val approaches: List<Slice>, val tasks: List<Slice>, val gaps: List<Slice>, val slowest: ExamReviewRow?, val fastest: ExamReviewRow?)

/** Every answer is written to the database the moment it changes, so closing the app, a dead battery or a restart loses nothing. */
class Exams(private val db: PmpDatabase, private val questions: Questions) {
    private val dao = db.exams(); val active = dao.watchActive(); val done = dao.watchDone(); val results = dao.watchResults()

    suspend fun start(s: ExamSpec): Long? {
        val refs = questions.refs(); val p = questions.complete(s.pick); val bp = db.outline().active(); val w = bp?.let { b -> db.outline().domainsOf(b.version).associate { it.code to it.weight } } ?: Blueprint2026.domains.associate { it.code to it.weight }
        val sel = Selector(); val pred = when { p.approaches.isEmpty() || p.approaches.size == 3 -> (bp?.predictivePercent ?: 40) / 100.0; Approach.PREDICTIVE in p.approaches -> 1.0; else -> 0.0 }
        val sec = (if (p.mode == Mode.EXAM) sel.exam(refs, p, if (s.breaks) 10 else if (p.count >= 60) p.count / 18 else 0, w, pred) else listOf(sel.practice(refs, p))).filter { it.isNotEmpty() }.let { if (s.breaks) it else listOf(it.flatten()) }
        if (sec.isEmpty() || sec[0].isEmpty()) return null
        return db.withTransaction { val n = sec.sumOf { it.size }; val now = System.currentTimeMillis()
            // A smaller bank gives a shorter exam, and the time shrinks with it.
            val limit = s.minutes * 60_000L * n / p.count.coerceAtLeast(1)
            val id = dao.session(ExamSession(title = s.title, total = n, limitMs = limit, startedAt = now, seed = now, blueprint = bp?.version ?: "2026", spec = "${p.count}")); var i = 0
            dao.questions(sec.flatMapIndexed { k, l -> l.map { ExamQuestion(id, i++, k, it) } }); id }
    }
    /** An exam made from chosen questions, in one section. */
    suspend fun startIds(title: String, ids: List<String>, minutes: Int): Long? {
        if (ids.isEmpty()) return null
        return db.withTransaction { val now = System.currentTimeMillis()
            val id = dao.session(ExamSession(title = title, total = ids.size, limitMs = minutes.coerceAtLeast(1) * 60_000L, startedAt = now, seed = now, blueprint = db.outline().active()?.version ?: "2026", spec = "${ids.size}"))
            dao.questions(ids.mapIndexed { i, q -> ExamQuestion(id, i, 0, q) }); id }
    }
    suspend fun load(id: Long): ExamState? { val s = dao.session(id) ?: return null; val i = dao.questionsOf(id); val q = questions.get(i.map { it.questionId }).associateBy { it.id }; return ExamState(s, i, q, q.values.mapNotNull { it.caseId }.distinct().mapNotNull { questions.case(it) }.associateBy { it.id }) }
    suspend fun save(q: ExamQuestion) = dao.update(q)
    suspend fun tick(id: Long, used: Long, pos: Int) = dao.tick(id, used, pos)
    suspend fun startBreak(s: ExamSession): ExamSession = db.withTransaction { val now = System.currentTimeMillis(); dao.startBreak(ExamBreak(sessionId = s.id, afterSection = s.section, startedAt = now, endedAt = null)); s.copy(section = s.section + 1, onBreakSince = now).also { dao.update(it) } }
    suspend fun endBreak(s: ExamSession): ExamSession = db.withTransaction { val now = System.currentTimeMillis(); dao.endBreak(s.id, now); s.copy(onBreakSince = null, breakMs = s.breakMs + now - (s.onBreakSince ?: now)).also { dao.update(it) } }
    suspend fun abandon(id: Long) = dao.delete(id)
    suspend fun submit(id: Long, used: Long): Boolean = db.withTransaction {
        val s = dao.session(id) ?: return@withTransaction false; if (s.state != "ACTIVE") return@withTransaction false
        val items = dao.questionsOf(id); val qs = questions.get(items.map { it.questionId }).associateBy { it.id }; val now = System.currentTimeMillis()
        val marked = items.map { it.copy(correct = qs[it.questionId]?.let { q -> Scoring.isCorrect(q, it.response) } ?: false) }; dao.updateAll(marked)
        marked.forEach { i -> qs[i.questionId]?.let { questions.record(it, i.response, i.ms, id, now, changes = i.changes) } }
        dao.update(s.copy(state = "DONE", submittedAt = now, usedMs = used, onBreakSince = null))
        dao.result(ExamResult(id, items.size, marked.count { it.correct == true }, marked.count { !it.response.isNullOrBlank() }, marked.count { it.flagged }, marked.count { it.changes > 0 }, used, s.limitMs, now))
        if (items.size >= 150) db.plans().autoDone(java.time.LocalDate.now().toEpochDay(), StudyKind.MOCK, "FULL", now); true
    }
    suspend fun report(id: Long): ExamReport? {
        val s = dao.session(id) ?: return null; val r = dao.result(id) ?: return null; val rows = dao.review(id)
        fun by(k: (ExamReviewRow) -> String) = rows.groupBy(k).map { (n, l) -> Slice(n, l.size, l.count { it.correct == true }, l.map { it.ms }.average().toLong()) }
        val t = by { it.task }.sortedBy { it.accuracy }; val timed = rows.filter { it.ms > 0 && !it.response.isNullOrBlank() }
        return ExamReport(s, r, rows, by { domainOf(it.task) }.sortedBy { "PRB".indexOf(it.key) }, by { it.approach.name }, t, t.filter { it.accuracy < 0.6 && it.correct < it.attempts }.take(6), timed.maxByOrNull { it.ms }, timed.minByOrNull { it.ms })
    }
    suspend fun mocks(): List<Mock> = dao.results().map { Mock(it.at, it.total, it.correct, it.answered, it.usedMs, it.limitMs) }
}
