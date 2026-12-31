package com.pmpmastery.ai.ai_engine

import com.pmpmastery.ai.core.data.*
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.fold
import kotlinx.coroutines.withContext

/** The offline tutor: built-in notes first, then the learner's own books, and the optional on-device model only when it is switched on. */
class TutorService(private val db: PmpDatabase, private val questions: Questions, private val library: Library, val model: LocalModel) {
    private var tutor: Tutor? = null
    suspend fun engine(): Tutor = tutor ?: withContext(Dispatchers.Default) {
        val s = db.content().allSections().groupBy { it.task }; val n = db.content().allNotes()
        Tutor(n.map { Passage(it.id, Kind.valueOf(it.kind), it.title, it.body, it.task, it.aliases.split('|').filter { a -> a.isNotBlank() }) } + Tutor.formulaPassages() + s.map { (t, l) -> Passage("l:$t", Kind.LESSON, Blueprint2026.task(t)?.title ?: t, l.filter { it.kind in setOf("INTRO", "EXPLAIN", "SUMMARY") }.joinToString("\n\n") { it.body }, t) }).also { tutor = it }
    }
    suspend fun ask(q: String, previous: String): Answer = engine().let { t -> withContext(Dispatchers.Default) { t.ask(q, previous) } }
    suspend fun books(q: String): List<PageHit> = library.search(Words.raw(q).filter { it.length > 3 }.take(4).joinToString(" "), 3)
    suspend fun ask(q: String, notes: Answer): Flow<String> { val p = notes.sources.ifEmpty { engine().index.search(q, 3).map { it.passage } }; return model.reply("You are a careful project management tutor for the PMP exam.", Drafts.tutorPrompt(q, p)) }

    /** GENERATE_NEW_PMP_QUESTION: writes a draft with the on-device model, checks it, and compares it with the bank. Nothing is added to the bank here. */
    suspend fun generateNewPmpQuestion(task: String, topic: String, difficulty: Difficulty, approach: Approach, environment: Environment): Pair<Question?, List<Issue>> {
        val t = Blueprint2026.task(task)!!; val notes = engine().index.search("${t.title} $topic", 2).map { it.passage }; val id = "GEN-$task-${System.currentTimeMillis()}"
        val out = model.reply("You write original, fair practice questions for project managers.", Drafts.questionPrompt(t, topic, difficulty, approach, environment, notes)).fold(StringBuilder()) { b, s -> b.append(s) }.toString()
        val r = runCatching { Drafts.parse(out, id, task, difficulty, approach, environment) }; val q = r.getOrNull()
        val issues = if (q == null) listOf(Issue(Issue.Level.ERROR, r.exceptionOrNull()?.message ?: "The reply could not be read")) else Validator.check(q) + Validator.duplicates(listOf(q), questions.allQuestions()).map { Issue(Issue.Level.ERROR, "Too similar to ${it.a}") }
        db.misc().generation(AIQuestionGeneration(at = System.currentTimeMillis(), request = "$task|$topic|$difficulty|$approach|$environment", output = out.take(4000), questionId = q?.id, issues = issues.joinToString("; ") { it.message })); return q to issues
    }
}
