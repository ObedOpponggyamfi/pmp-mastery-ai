package com.pmpmastery.ai.core.data

import androidx.room.withTransaction
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.engine.*

fun QuestionFull.toEngine() = Question(q.id, q.task, q.secondary.split(',').filter { it.isNotBlank() }, q.approach, q.difficulty, q.format, q.category, q.environment, q.stem, options.sortedBy { it.position }.map { Option(it.key, it.text, it.correct, it.why, it.match) }, q.answer, q.tolerance, q.explanation, q.example, q.concept, q.objective, q.source, q.blueprint, q.status, q.revision, q.caseId, q.exhibit?.let { Codec.exhibit(Json.parse(it)) })
fun Question.toRow(batch: Long?, at: Long) = QuestionRow(id, task, domain, secondary.joinToString(","), crossDomain, approach, difficulty, format, category, environment, stem, answer, tolerance, explanation, example, concept, objective, source, blueprint, status, revision, caseId, exhibit?.let { Json.write(Codec.exhibitMap(it)) }, Validator.hash(this), batch, at)
fun Question.toOptions() = options.mapIndexed { i, o -> AnswerOption(id, o.key, i, o.text, o.correct, o.why, o.match) }

data class Tracker(val target: Int, val created: Int, val validated: Int, val approved: Int, val rejected: Int, val allocation: List<Triple<String, Int, Int>>, val difficulty: Map<String, Int>, val approach: Map<String, Int>, val format: Map<String, Int>, val tasks: Map<String, Int>)
data class Quality(val checked: Int, val exact: List<Validator.Dup>, val near: List<Validator.Dup>, val issues: Map<String, List<Issue>>)

class Questions(private val db: PmpDatabase, private val settings: Settings) {
    private val dao = db.questions(); private val practice = db.practice()
    companion object { const val TARGET = 10_000; val PLAN = listOf("P" to 3000, "R" to 4000, "B" to 2000, "X" to 1000) }

    suspend fun refs(): List<QRef> = dao.refs(db.outline().active()?.version ?: Blueprint2026.VERSION).let { l -> val old = db.history().all().filter { it.era != "E2026" }.map { it.questionId }.toSet(); l.filter { it.id !in old } }.map { r -> QRef(r.id, r.task, r.approach, r.difficulty, r.format, r.environment, r.caseId, r.attempts ?: 0, r.wrong ?: 0, r.lastCorrect, r.lastAt ?: 0, r.dueAt ?: 0, r.status, r.category, r.bookmarked == true, r.difficult == true) }
    suspend fun complete(p: Pick): Pick = p.copy(approvedOnly = p.approvedOnly || settings.get("expertOnly") == "1", weakTasks = if (p.mode == Mode.WEAK && p.weakTasks.isEmpty()) Analytics.weakness(attempts(), System.currentTimeMillis()) else p.weakTasks)
    suspend fun pick(p: Pick): List<String> = Selector().practice(refs(), complete(p))
    suspend fun available(p: Pick): Int { val q = complete(p); val s = Selector(); return refs().count { s.matches(it, q) } }
    suspend fun get(id: String): Question? = dao.get(id)?.toEngine()
    suspend fun get(ids: List<String>): List<Question> { val m = ids.chunked(400).flatMap { dao.get(it) }.associate { it.q.id to it.toEngine() }; return ids.mapNotNull { m[it] } }
    suspend fun case(id: String?): CaseRow? = id?.let { dao.caseStudy(it) }
    suspend fun attempts(): List<Attempt> = practice.attempts().map { Attempt(it.questionId, it.task, it.approach, it.difficulty, it.correct, it.at, it.ms, it.confident, it.changes, it.category) }

    /** Stores one answer and moves the question's next review. Everything the learner's history needs comes from here. */
    suspend fun record(q: Question, response: String?, ms: Long, session: Long?, now: Long = System.currentTimeMillis(), confident: Boolean? = null, changes: Int = 0): Boolean = db.withTransaction {
        val ok = Scoring.isCorrect(q, response); val m = practice.mistake(q.id) ?: MistakeRecord(q.id)
        if (response.isNullOrBlank()) { practice.mistake(m.copy(skipped = true)); return@withTransaction false }
        practice.record(PerformanceRecord(questionId = q.id, sessionId = session, response = response, correct = ok, ms = ms, at = now, confident = confident, changes = changes, mistakeType = if (ok) null else Intelligence.suggest(q, ms, changes, confident).name))
        val r = Spacing.next(Review(m.streak, m.ease, m.intervalDays, m.dueAt, m.attempts, m.wrong), ok, now, unsure = confident == false)
        practice.mistake(m.copy(attempts = r.attempts, wrong = r.wrong, streak = r.streak, ease = r.ease, intervalDays = r.intervalDays, dueAt = r.dueAt, lastAt = now, lastResponse = response, lastCorrect = ok, skipped = false)); ok
    }
    suspend fun mark(id: String, bookmarked: Boolean? = null, difficult: Boolean? = null) = db.withTransaction { val m = practice.mistake(id) ?: MistakeRecord(id); practice.mistake(m.copy(bookmarked = bookmarked ?: m.bookmarked, difficult = difficult ?: m.difficult)) }
    /** Moves the review of these questions to today. */
    suspend fun dueNow(ids: List<String>) = db.withTransaction { ids.chunked(400).forEach { c -> practice.saveMistakes(practice.mistakes(c).map { it.copy(dueAt = System.currentTimeMillis()) }) } }

    // ---- Content management ----
    suspend fun tracker(): Tracker { val s = dao.byStatus().associate { it.key to it.n }; fun n(vararg k: Status) = k.sumOf { s[it.name] ?: 0 }
        val a = dao.byAllocation().associate { it.key to it.n }
        return Tracker(TARGET, s.values.sum(), n(Status.AI_REVIEWED, Status.EXPERT_REVIEWED, Status.APPROVED, Status.PUBLISHED), n(Status.APPROVED, Status.PUBLISHED), n(Status.RETIRED), PLAN.map { (k, t) -> Triple(DOMAIN_NAMES[k] ?: "Mixed-domain", a[k] ?: 0, t) }, dao.byDifficulty().associate { Difficulty.valueOf(it.key).label to it.n }, dao.byApproach().associate { Approach.valueOf(it.key).label to it.n }, dao.byFormat().associate { Format.valueOf(it.key).label to it.n }, dao.byTask().associate { it.key to it.n }) }
    suspend fun allQuestions() = dao.all().map { it.toEngine() }
    suspend fun save(name: String, qs: List<Question>, cases: List<CaseRow> = emptyList(), rejected: Int = 0, builtIn: Boolean = false): Long = db.withTransaction {
        val now = System.currentTimeMillis(); val b = dao.batch(QuestionBatch(name = name, createdAt = now, accepted = qs.size, rejected = rejected, builtIn = builtIn)); dao.cases(cases)
        val known = dao.cases().map { it.id }.toSet()
        qs.chunked(400).forEach { c -> val x = c.map { if (it.caseId != null && it.caseId !in known) it.copy(caseId = null) else it }; dao.rows(x.map { it.toRow(b, now) }); dao.dropOptions(x.map { it.id }); dao.options(x.flatMap { it.toOptions() }) }; b
    }
    suspend fun setStatus(ids: List<String>, to: Status, by: String, note: String = "") = db.withTransaction { ids.chunked(400).forEach { c -> val now = System.currentTimeMillis(); val old = dao.get(c); dao.validation(old.map { QuestionValidation(questionId = it.q.id, at = now, from = it.q.status, to = to, by = by, note = note) }); dao.setStatus(c, to) } }
    /** Saves an edit as a new revision. An edited question goes back to draft, because its earlier approval was for other wording. */
    suspend fun edit(q: Question) = db.withTransaction { val old = dao.get(q.id) ?: return@withTransaction; dao.version(QuestionVersion(q.id, old.q.revision, Json.write(Codec.toMap(old.toEngine())), System.currentTimeMillis()))
        val n = q.copy(revision = old.q.revision + 1, status = Status.DRAFT); dao.rows(listOf(n.toRow(old.q.batchId, old.q.createdAt))); dao.dropOptions(listOf(q.id)); dao.options(n.toOptions()); dao.validation(listOf(QuestionValidation(questionId = q.id, at = System.currentTimeMillis(), from = old.q.status, to = Status.DRAFT, by = "You", note = "Edited: revision ${n.revision}"))) }
    /** Removes a batch, unless a finished or open exam uses it. Then its questions are retired so the exam can still be reviewed. */
    suspend fun rollback(b: Long): Boolean = db.withTransaction { val used = dao.usedInExams(b) > 0; if (used) dao.inBatch(b).map { it.q.id }.chunked(400).forEach { dao.setStatus(it, Status.RETIRED) } else dao.deleteBatch(b); dao.markRolledBack(b); !used }
    suspend fun quality(): Quality { val all = allQuestions().filter { it.status != Status.RETIRED }; val d = Validator.duplicates(all); return Quality(all.size, d.filter { it.exact }, d.filter { !it.exact }, all.associate { it.id to Validator.check(it) }.filterValues { it.isNotEmpty() }) }
}
