package com.pmpmastery.engine

import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Checks the real content that ships in the app. */
class ContentTest {
    private val dir = File(System.getenv("CONTENT_DIR") ?: "../app/src/main/assets/content")
    private fun load(n: String) = Json.parse(File(dir, n).readText())
    private val file = load("questions.json").obj(); private val qs = file["questions"].arr().map { Codec.fromMap(it.obj()) }
    private val notes = load("reference.json").arr().map { it.obj() }; private val lessons = load("lessons.json").arr().map { it.obj() }
    private fun passages() = notes.map { Passage(it.s("id"), Kind.valueOf(it.s("kind")), it.s("title"), it.s("body"), it.s("task"), it["aliases"].arr().map { a -> "$a" }) } + Tutor.formulaPassages() +
        lessons.map { l -> val t = l.s("task"); Passage("l:$t", Kind.LESSON, Blueprint2026.task(t)!!.title, l["sections"].arr().map { it.obj() }.filter { it.s("kind") in setOf("INTRO", "EXPLAIN", "SUMMARY") }.joinToString("\n\n") { it.s("body") }, t) }

    @Test fun questionsPassEveryCheck() {
        val bad = qs.associate { it.id to Validator.check(it) }.filterValues { it.isNotEmpty() }; bad.forEach { println("${it.key}: ${it.value.joinToString { x -> x.level.name + " " + x.message }}") }
        assertTrue(bad.values.flatten().none { it.level == Issue.Level.ERROR }); assertEquals("unique ids", qs.size, qs.map { it.id }.toSet().size)
        val d = Validator.duplicates(qs); d.forEach { println("similar: ${it.a} ${it.b} ${it.similarity}") }; assertTrue(d.isEmpty())
        assertTrue("nothing AI-written may arrive as human-approved", qs.none { it.status.human }); assertTrue(qs.all { it.objective in 1..Blueprint2026.task(it.task)!!.enablers.size })
        val cases = file["cases"].arr().map { it.obj().s("id") }.toSet(); assertTrue(qs.mapNotNull { it.caseId }.all { it in cases })
        for (q in qs) assertTrue(q.id, Scoring.isCorrect(q, Scoring.correctResponse(q)))
        qs.filter { it.exhibit != null }.forEach { q -> assertTrue(q.id, q.exhibit!!.rows.all { it.size == q.exhibit!!.columns.size + if (q.exhibit!!.kind == "table") 0 else 1 }) }
        qs.filter { it.format == Format.POINT }.forEach { q -> assertEquals(q.id, q.exhibit!!.rows.map { it[0] }, q.options.map { it.text }) }
    }
    @Test fun report() {
        fun <K> c(f: (Question) -> K) = qs.groupingBy(f).eachCount().entries.sortedBy { "${it.key}" }.joinToString { "${it.key} ${it.value}" }
        println("QUESTIONS ${qs.size}\ndomain ${c { it.domain }}\napproach ${c { it.approach }}\ndifficulty ${c { it.difficulty }}\nformat ${c { it.format }}\ncategory ${c { it.category }}\nenvironment ${c { it.environment }}\ntask ${c { it.task }}\ncross-domain ${qs.count { it.crossDomain }}")
        val s = qs.filter { it.format == Format.SINGLE && it.options.first { o -> o.correct }.text.length > 25 }; val longest = s.count { q -> q.options.maxByOrNull { it.text.length }!!.correct }; println("correct answer is the longest in $longest of ${s.size} worded questions (${100 * longest / s.size}%), chance is 25%"); for (rank in 0..3) assertTrue("length must not give the answer away", s.count { q -> q.options.sortedByDescending { it.text.length }.indexOfFirst { it.correct } == rank } * 100 / s.size <= 50)
    }
    @Test fun aFullExamCanBeBuilt() {
        val refs = qs.map { QRef(it.id, it.task, it.approach, it.difficulty, it.format, it.environment, it.caseId, status = it.status) }; val by = refs.associateBy { it.id }
        for (seed in 1L..20) { val e = Selector(seed).exam(refs, Pick(180)); val ids = e.flatten(); assertEquals(180, ids.toSet().size); val d = ids.groupingBy { domainOf(by[it]!!.task) }.eachCount(); assertEquals("$d", mapOf("P" to 59, "R" to 74, "B" to 47), d.toSortedMap(compareBy { "PRB".indexOf(it) }).toMap())
            val p = ids.count { by[it]!!.approach == Approach.PREDICTIVE }; assertTrue("predictive $p", p in 68..76); if (seed == 1L) println("exam sections ${e.map { it.size }}, predictive $p") }
    }
    @Test fun tutorAnswers() {
        val t = Tutor(passages())
        fun a(q: String, prev: String = "") = t.ask(q, prev)
        fun has(q: String, vararg w: String) { val r = a(q); for (x in w) assertTrue("\"$q\" should mention \"$x\" but gave [${r.sure}] ${r.sources.map { it.title }}: ${r.text.take(300)}", r.text.contains(x, true)) }
        has("Explain earned value management.", "scale"); has("What is the difference between a risk and an issue?", "already happened"); has("When should a project manager escalate a problem?", "authority"); has("Explain the critical path method.", "longest", "Forward pass")
        has("How should a project manager respond to stakeholder resistance?", "listen"); has("Explain the difference between predictive and hybrid delivery.", "Hybrid", "milestones")
        a("Give me five difficult questions about procurement.").let { r -> val p = r.actions.filterIsInstance<Action.Practice>().single(); assertEquals(5, p.count); assertEquals(Difficulty.ADVANCED, p.difficulty); assertEquals("R5", p.tasks.first()) }
        a("give me 10 questions on risk").let { r -> assertTrue("B5" in r.actions.filterIsInstance<Action.Practice>().single().tasks) }
        has("What is CPI if EV is 180,000 and AC is 225,000?", "0.8"); has("how many channels for 12 people", "66"); has("EAC when BAC = 500k and CPI = 0.8", "625,000")
        has("difference between crashing and fast tracking", "money", "risk"); has("what is a servant leader", "obstacles"); has("levelling vs smoothing", "end date"); has("What is the passing score for the PMP?", "does not publish"); has("how many questions are on the exam", "180", "240")
        has("what should I do if a supplier is late", "contract"); has("a team member keeps missing sprint commitments, what should I do", "retrospective"); has("what is a WBS", "deliverables"); has("explain the definition of done", "checklist"); has("two engineers are arguing, how do I handle the conflict", "ground rules")
        has("how do I bring sustainability into a project", "energy"); has("can I use AI on my project", "confidential"); has("my project is over budget what do I do", "EAC"); has("difference between contingency reserve and management reserve", "known"); has("what if a new regulation comes in", "assess")
        for (q in listOf("what is the capital of France", "who won the football match", "recommend a good restaurant", "asdf qwer zxcv")) assertEquals("$q -> ${a(q).text.take(80)}", Sure.LOW, a(q).sure)
        assertTrue(a("why?", "critical path").text.contains("path")); assertTrue(a("am I ready?").actions.contains(Action.Progress)); assertEquals(Sure.HIGH, a("").sure)
    }
}
