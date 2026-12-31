package com.pmpmastery.engine

import kotlin.math.ln

enum class Kind(val label: String) { LESSON("Lesson"), GLOSSARY("Glossary"), COMPARE("Comparison"), GUIDE("Decision guide"), FORMULA("Formula lab"), FLASHCARD("Flashcard"), QUESTION("Question explanation"), BOOK("Your library") }
data class Passage(val id: String, val kind: Kind, val title: String, val text: String, val task: String? = null, val aliases: List<String> = emptyList())
data class Hit(val passage: Passage, val score: Double)

object Words {
    private val stop = ("a an the of to in on for and or is are was were be been being has have had with that this these those by at from as it its their there his her they he she we you your i me my our will would should could can may might must what which who whom when where why how do does did done not no than then so if into about between both each some any all also more most other such only very just please explain tell describe define definition meaning mean means give show help understand know need want example difference differences different compare versus vs").split(' ').toHashSet()
    private val same = mapOf("pm" to "project manager", "evm" to "earned value management", "ev" to "earned value", "cpm" to "critical path method", "wbs" to "work breakdown structure", "ccb" to "change control board", "pmo" to "project management office", "dod" to "definition done", "mvp" to "minimum viable product", "wip" to "work progress", "opa" to "organisational process assets", "eef" to "enterprise environmental factors", "raci" to "raci responsibility assignment", "emv" to "expected monetary value", "coq" to "cost quality", "sow" to "statement work", "nfr" to "nonfunctional requirement", "esg" to "sustainability", "ai" to "artificial intelligence", "vendor" to "supplier", "seller" to "supplier", "contractor" to "supplier contractor", "blocker" to "impediment", "iteration" to "sprint iteration", "organizational" to "organisational", "organization" to "organisation")
    fun stem(w: String): String { var x = w.replace("iz", "is"); for (e in listOf("ations", "ation", "ments", "ment", "ings", "ing", "ies", "ers", "er", "ed", "es", "s")) if (x.length - e.length >= 4 && x.endsWith(e)) { x = x.dropLast(e.length); break }; return x.trimEnd('e', 'y') }
    fun raw(s: String): List<String> = s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim().split(' ').filter { it.isNotEmpty() }
    fun terms(s: String): List<String> = raw(s).flatMap { (same[it] ?: it).split(' ') }.filter { it !in stop && (it.length > 1) }.map { stem(it) }
}

/** Ranked text search (BM25) with titles and aliases counted three times. */
class Index(val passages: List<Passage>) {
    private val tf: List<Map<String, Int>>; private val len: IntArray; private val df = HashMap<String, Int>(); private val avg: Double; private val post = HashMap<String, MutableList<Int>>()
    init {
        tf = passages.map { p -> val t = Words.terms(p.title); (t + t + t + p.aliases.flatMap { a -> Words.terms(a).let { it + it } } + Words.terms(p.text)).groupingBy { it }.eachCount() }
        len = IntArray(tf.size) { tf[it].values.sum() }; avg = if (len.isEmpty()) 1.0 else len.average().coerceAtLeast(1.0)
        tf.forEachIndexed { i, m -> m.keys.forEach { df.merge(it, 1, Int::plus); post.getOrPut(it) { ArrayList() }.add(i) } }
    }
    fun idf(t: String) = ln(1 + (passages.size - (df[t] ?: 0) + 0.5) / ((df[t] ?: 0) + 0.5))
    fun search(q: String, n: Int = 6, kinds: Set<Kind>? = null): List<Hit> {
        val s = HashMap<Int, Double>()
        for (t in Words.terms(q).distinct()) post[t]?.forEach { i -> val f = tf[i][t]!!.toDouble(); s.merge(i, idf(t) * f * 2.2 / (f + 1.2 * (0.35 + 0.65 * len[i] / avg)), Double::plus) }
        return s.entries.asSequence().filter { kinds == null || passages[it.key].kind in kinds }.map { Hit(passages[it.key], it.value) }.sortedByDescending { it.score }.take(n).toList()
    }
    /** How much of the question's meaningful wording the passage covers, 0 to 1. Used to decide when to admit not knowing. */
    fun coverage(q: String, p: Passage): Double { val t = Words.terms(q).distinct(); if (t.isEmpty()) return 0.0; val i = passages.indexOf(p); if (i < 0) return 0.0; val w = t.sumOf { idf(it) }; return t.filter { it in tf[i] }.sumOf { idf(it) } / w }
    /** Share of the words that appear anywhere in the notes. A question full of unknown words is outside the subject. */
    fun known(q: String): Double { val t = Words.terms(q).distinct(); return if (t.isEmpty()) 0.0 else t.count { it in df }.toDouble() / t.size }
}

enum class Sure(val label: String) { HIGH("Matched directly in the study notes"), MEDIUM("Closest match in the study notes"), LOW("Not covered well in the study notes") }
sealed class Action {
    data class Lesson(val task: String) : Action(); data class Formula(val id: String) : Action()
    data class Practice(val count: Int, val tasks: List<String>, val difficulty: Difficulty?, val topic: String) : Action()
    object Progress : Action(); object Outline : Action()
}
data class Answer(val text: String, val sources: List<Passage>, val sure: Sure, val actions: List<Action> = emptyList(), val topic: String = "")

/** The rules-based tutor. Every sentence comes from the app's own notes or a calculation, so it cannot invent PMI rules. */
class Tutor(passages: List<Passage>) {
    val index = Index(passages)
    private val names = passages.filter { it.kind == Kind.GLOSSARY || it.kind == Kind.FORMULA }.flatMap { p -> (p.aliases + p.title).map { Words.raw(it).joinToString(" ") to p } }.sortedByDescending { it.first.length }
    private val numbers = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "fifteen" to 15, "twenty" to 20)

    fun ask(question: String, previous: String = ""): Answer {
        val q = question.trim(); val low = " " + Words.raw(q).joinToString(" ") + " "
        if (Words.raw(q).isEmpty()) return Answer("Ask me about any PMP topic, a formula or a situation on a project.", emptyList(), Sure.HIGH)
        calculate(q)?.let { return it }
        if (Regex("\\b(give|ask|test|quiz|practice|practise|generate|create)\\b").containsMatchIn(low) && Regex("\\b(question|questions|quiz|test|me on)\\b").containsMatchIn(low)) return practice(low)
        if (Regex("\\b(am i ready|my (progress|weak|score|results|accuracy)|what should i (study|revise|do) (next|today|now)|where am i weak|how am i doing)").containsMatchIn(low)) return Answer("Here is where you stand, from your own answers.", emptyList(), Sure.HIGH, listOf(Action.Progress))
        if (Regex("\\b(pass(ing)? (mark|score|rate)|how (is|are) .*scored|cut ?off)").containsMatchIn(low)) return Answer("PMI does not publish a passing score or its scoring method. Anyone quoting a fixed percentage is guessing. Use this app's readiness guide to judge your preparation, not to predict a result.", emptyList(), Sure.HIGH, listOf(Action.Progress), "scoring")
        if (Regex("\\bexam\\b").containsMatchIn(low) && Regex("\\b(how many|how long|format|structure|break|breaks|weight|domains?|duration|minutes)\\b").containsMatchIn(low)) return Answer("The 2026 PMP exam has 180 questions in 240 minutes: 170 are scored and 10 are unscored trial questions that look the same as the rest. There are two 10-minute breaks, and you cannot go back to a section once its break starts.\n\nPeople is 33%, Process 41% and Business Environment 26%. About 40% of the content is predictive. The other 60% is agile and hybrid together.", emptyList(), Sure.HIGH, listOf(Action.Outline), "exam")
        compare(low)?.let { return it }
        // Short follow-ups such as "why?" or "tell me more" are about the last topic.
        val body = if (Words.terms(q).isEmpty() && previous.isNotBlank()) previous else q
        if (Words.terms(body).isEmpty()) named(low)?.let { return define(it, it.title) }
        if (Words.terms(body).isEmpty()) return Answer("Tell me the topic and I will explain it. For example: critical path, servant leadership or procurement.", emptyList(), Sure.LOW)
        val situational = Regex("\\b(should|when|respond|handle|deal|react|do first|best way|how do i|how does a|what if)\\b").containsMatchIn(low)
        if (!situational) named(low)?.let { return define(it, body) }
        val hits = index.search(body, 8, setOf(Kind.LESSON, Kind.GUIDE, Kind.GLOSSARY, Kind.COMPARE, Kind.FORMULA)).let { h -> if (situational) h.sortedByDescending { it.score * if (it.passage.kind == Kind.GUIDE) 1.5 else 1.0 } else h }
        val best = hits.firstOrNull() ?: return unknown(body)
        val c = index.coverage(body, best.passage)
        if (c < 0.34 || (c < 0.6 && best.score < 9 && index.known(body) < 0.99)) named(low)?.let { return define(it, body) } ?: return unknown(body)
        val extra = hits.drop(1).filter { it.score > best.score * 0.6 && it.passage.kind != best.passage.kind }.take(1)
        return Answer(render(best.passage) + extra.joinToString("") { "\n\n**Related: ${it.passage.title}**\n" + render(it.passage) }, listOf(best.passage) + extra.map { it.passage }, if (c > 0.65) Sure.HIGH else Sure.MEDIUM, actions(best.passage), best.passage.title)
    }
    private fun unknown(q: String): Answer { val near = index.search(q, 3, setOf(Kind.LESSON, Kind.GUIDE)).map { it.passage }
        return Answer("I can't answer that confidently from the study notes in this app, and I won't guess." + (if (near.isEmpty()) " Try naming the topic another way, or check PMI's official outline." else " These topics are the closest:\n" + near.joinToString("\n") { "• " + it.title }), near, Sure.LOW, near.mapNotNull { it.task }.distinct().take(2).map { Action.Lesson(it) } + Action.Outline) }
    private fun named(low: String): Passage? = names.firstOrNull { it.first.length > 1 && low.contains(" ${it.first} ") || it.first.length > 5 && low.contains(" ${it.first}s ") }?.second
    private fun define(p: Passage, q: String): Answer {
        val more = index.search((q + " " + p.title).ifBlank { p.title }, 5, setOf(Kind.LESSON, Kind.GUIDE)).firstOrNull { index.coverage(p.title, it.passage) > 0.6 }?.passage
        return Answer("**${p.title}**\n" + render(p) + (more?.let { "\n\n**${it.title}**\n" + render(it) } ?: ""), listOfNotNull(p, more), Sure.HIGH, actions(p) + (more?.let { actions(it) } ?: emptyList()), p.title).let { it.copy(actions = it.actions.distinct()) }
    }
    private fun render(p: Passage) = p.text
    private fun actions(p: Passage): List<Action> = listOfNotNull(if (p.kind == Kind.FORMULA) Action.Formula(p.id.removePrefix("f:")) else null, p.task?.let { Action.Lesson(it) }, p.task?.let { Action.Practice(5, listOf(it), null, p.title) })

    private fun share(l: List<String>, t: Set<String>): Double = if (l.isEmpty()) 0.0 else l.count { it in t }.toDouble() / l.size
    private fun compare(low: String): Answer? {
        val m = Regex("difference between (.+?) and (.+)|compare (.+?) (?:and|with|to) (.+)|(.+?) (?:vs|versus) (.+)").find(low.trim()) ?: return null
        val (x, y) = m.groupValues.drop(1).filter { it.isNotBlank() }.let { if (it.size < 2) return null else it[0] to it[1] }
        val tx = Words.terms(x); val ty = Words.terms(y)
        index.passages.filter { it.kind == Kind.COMPARE }.maxByOrNull { p -> val t = Words.terms(p.title + " " + p.aliases.joinToString(" ")).toSet(); minOf(share(tx, t), share(ty, t)) }?.let { p ->
            val t = Words.terms(p.title + " " + p.aliases.joinToString(" ")).toSet(); if (tx.any { it in t } && ty.any { it in t } && (tx + ty).count { it in t } >= (tx + ty).size * 0.6) return Answer("**${p.title}**\n" + p.text, listOf(p), Sure.HIGH, actions(p), p.title) }
        val a = named(" $x ") ?: index.search(x, 1, setOf(Kind.GLOSSARY)).firstOrNull { index.coverage(x, it.passage) > 0.6 }?.passage; val b = named(" $y ") ?: index.search(y, 1, setOf(Kind.GLOSSARY)).firstOrNull { index.coverage(y, it.passage) > 0.6 }?.passage
        if (a == null || b == null || a == b) return null
        return Answer("**${a.title}**\n${a.text}\n\n**${b.title}**\n${b.text}", listOf(a, b), Sure.MEDIUM, listOfNotNull(a.task, b.task).distinct().map { Action.Lesson(it) }, a.title + " " + b.title)
    }
    private fun practice(low: String): Answer {
        val w = low.trim().split(' '); val n = (w.firstNotNullOfOrNull { it.toIntOrNull() } ?: w.firstNotNullOfOrNull { numbers[it] } ?: 5).coerceIn(1, 60)
        val d = when { Regex("\\b(expert|hardest|very difficult)\\b").containsMatchIn(low) -> Difficulty.EXPERT; Regex("\\b(difficult|hard|advanced|tough|challenging)\\b").containsMatchIn(low) -> Difficulty.ADVANCED; Regex("\\b(easy|beginner|simple|basic)\\b").containsMatchIn(low) -> Difficulty.BEGINNER; Regex("\\b(medium|intermediate)\\b").containsMatchIn(low) -> Difficulty.INTERMEDIATE; else -> null }
        val topic = w.filter { x -> x.toIntOrNull() == null && x !in numbers && x !in "give me ask test quiz practice practise generate create some more new original pmp question questions about on for of the a difficult hard hardest advanced expert easy simple basic beginner medium intermediate tough challenging very please exam".split(' ') }.joinToString(" ")
        val dom = DOMAIN_NAMES.entries.firstOrNull { topic == it.value.lowercase() || topic == it.value.lowercase() + " domain" }
        val tasks = when { topic.isBlank() -> emptyList(); dom != null -> Blueprint2026.tasks.filter { domainOf(it.code) == dom.key }.map { it.code }
            else -> index.search(topic, 12, setOf(Kind.LESSON, Kind.GLOSSARY, Kind.GUIDE)).let { h -> val top = h.firstOrNull()?.score ?: 0.0; h.filter { it.score > top * 0.55 }.mapNotNull { it.passage.task }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(2).map { it.key } } }
        if (topic.isNotBlank() && tasks.isEmpty()) return Answer("I couldn't match \"$topic\" to a topic in the outline. Try a word such as procurement, risk, schedule or conflict.", emptyList(), Sure.LOW)
        return Answer("Ready: $n ${d?.label?.lowercase()?.plus(" ") ?: ""}${if (n == 1) "question" else "questions"}" + (if (topic.isBlank()) " across the whole outline." else " on $topic."), emptyList(), Sure.HIGH, listOf(Action.Practice(n, tasks, d, topic)), topic)
    }
    /** "CPI if EV is 180000 and AC is 225000" */
    fun calculate(q: String): Answer? {
        val t = q.lowercase().replace(Regex("(?<=\\d),(?=\\d{3})"), "").replace("$", "")
        val v = HashMap<String, Double>()
        val keys = mapOf("ev" to "ev|earned value", "ac" to "ac|actual cost", "pv" to "pv|planned value", "bac" to "bac|budget at completion", "eac" to "eac|estimate at completion", "cpi" to "cpi|cost performance index", "o" to "o|optimistic", "m" to "m|most likely", "p" to "p|pessimistic|probability", "ls" to "ls|late start", "es" to "es|early start", "i" to "impact")
        for ((k, r) in keys) Regex("(?<![a-z])(?:$r)\\s*(?:is|=|of|:|was|equals)?\\s*(-?\\d+(?:\\.\\d+)?)\\s*(k|m|%)?(?![a-z0-9])").find(t)?.let { v[k] = it.groupValues[1].toDouble() * when (it.groupValues[2]) { "k" -> 1e3; "m" -> 1e6; else -> 1.0 } }
        Regex("(\\d+)\\s*(?:people|members|stakeholders|persons)").find(t)?.let { v["n"] = it.groupValues[1].toDouble() }
        if (v.isEmpty()) return null
        val want = listOf("tcpi" to "tcpi|to.complete", "cpi" to "cpi|cost performance", "spi" to "spi|schedule performance", "cv" to "cv|cost variance", "sv" to "sv|schedule variance", "vac" to "vac|variance at completion", "etc" to "etc|estimate to complete", "eac" to "eac|estimate at completion", "pert" to "pert|beta|three.point", "tri" to "triangular", "float" to "float|slack", "emv" to "emv|expected monetary", "chan" to "channels?").filter { Regex("(?<![a-z])(?:${it.second})(?![a-z])").containsMatchIn(t) }.map { it.first }
        val fm = want.firstNotNullOfOrNull { id -> Formulas.all.firstOrNull { it.id == id && it.fields.all { f -> f.key in v } } } ?: return null
        val c = fm.run(v).getOrElse { return Answer(it.message ?: "I can't work that out from those numbers.", emptyList(), Sure.HIGH, listOf(Action.Formula(fm.id))) }
        return Answer("**${fm.name}**\n" + c.steps.joinToString("\n") + "\n\n${c.meaning}\n\n${fm.interpret}", emptyList(), Sure.HIGH, listOf(Action.Formula(fm.id), Action.Lesson(fm.task)), fm.name)
    }

    companion object { fun formulaPassages() = Formulas.all.map { f -> Passage("f:${f.id}", Kind.FORMULA, f.name, "${f.formula}\n\n${f.explain}\n${f.vars.joinToString("\n") { "• ${it.first}: ${it.second}" }}\n\nExample: ${f.worked.steps.joinToString("  →  ")}\n\n${f.interpret}\n\nWatch out: ${f.mistakes.joinToString(" ")}", f.task, when (f.id) { "cpi", "spi", "cv", "sv", "ev", "pv", "eac", "etc", "vac", "tcpi", "emv", "roi", "bcr", "pert" -> listOf(f.id); "float" -> listOf("float", "slack"); "chan" -> listOf("channels"); "vel" -> listOf("velocity forecast"); "little" -> listOf("little's law"); else -> emptyList() }) } +
        Passage("f:cpm", Kind.FORMULA, "Critical path method", "The critical path is the longest chain of dependent activities. It sets the shortest time in which the project can finish.\n\n1. Forward pass: early finish = early start + duration. Where paths meet, take the latest early finish.\n2. Backward pass: late start = late finish − duration. Where paths split, take the earliest late start.\n3. Float = late start − early start. Activities with zero float are normally critical.\n\nA delay on the critical path delays the project. A project can have more than one critical path, and each extra one adds risk. To shorten the schedule, act on critical activities first.", "R8", listOf("critical path", "cpm", "critical path method")) }
}

/** Prompts and parsing for the optional on-device model. The model's questions are drafts and still have to pass [Validator]. */
object Drafts {
    fun tutorPrompt(q: String, notes: List<Passage>) = "Answer the learner's question using only the notes. If the notes do not cover it, say so. Never state a PMI rule, passing score or task name that is not in the notes. Use plain English and no more than 150 words.\n\nNotes:\n" + notes.joinToString("\n\n") { "[${it.title}] ${it.text.take(900)}" } + "\n\nQuestion: $q"
    fun questionPrompt(task: TaskDef, topic: String, d: Difficulty, a: Approach, env: Environment, notes: List<Passage>) = "Write one original PMP practice question. Do not copy any published question.\nTask: ${task.title}\nTopic: ${topic.ifBlank { task.enablers.first() }}\nDifficulty: ${d.label}\nApproach: ${a.label}\nIndustry: ${env.label}\nUse a realistic situation of 40 to 70 words that ends by asking what the project manager should do. Give four options of similar length with one clearly best answer.\n\nNotes:\n" + notes.joinToString("\n") { it.text.take(500) } + "\n\nReply in exactly this form:\nQ: <question>\nA: <option>\nB: <option>\nC: <option>\nD: <option>\nCORRECT: <letter>\nWHYA: <one sentence>\nWHYB: <one sentence>\nWHYC: <one sentence>\nWHYD: <one sentence>\nEXPLAIN: <two sentences>\nCONCEPT: <a few words>\nEXAMPLE: <one sentence>"
    fun parse(out: String, id: String, task: String, d: Difficulty, a: Approach, env: Environment): Question {
        val f = LinkedHashMap<String, StringBuilder>(); var cur: StringBuilder? = null
        for (l in out.lines()) { val m = Regex("^\\W*(Q|A|B|C|D|CORRECT|WHY ?[ABCD]|EXPLAIN|CONCEPT|EXAMPLE)\\W*[:.)]\\s*(.*)$").find(l.trim()); if (m != null) cur = f.getOrPut(m.groupValues[1].replace(" ", "")) { StringBuilder() }.append(m.groupValues[2]) else if (l.isNotBlank()) cur?.append(' ')?.append(l.trim()) }
        fun g(k: String) = f[k]?.toString()?.replace("**", "")?.trim().orEmpty()
        val right = g("CORRECT").uppercase().firstOrNull { it in 'A'..'D' } ?: throw IllegalArgumentException("The model did not name a correct answer")
        return Question(id, task, approach = a, difficulty = d, format = Format.SINGLE, category = Category.SITUATIONAL, environment = env, stem = g("Q"), options = ('A'..'D').map { Option(it.lowercase(), g("$it"), it == right, g("WHY$it")) }, explanation = g("EXPLAIN"), example = g("EXAMPLE"), concept = g("CONCEPT"), source = "Drafted on this phone by the optional AI model. Not reviewed", status = Status.DRAFT)
    }
}
