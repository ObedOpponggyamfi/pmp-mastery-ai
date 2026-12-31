package com.pmpmastery.engine

enum class Approach(val label: String) { PREDICTIVE("Predictive"), AGILE("Agile/adaptive"), HYBRID("Hybrid") }
enum class Difficulty(val label: String) { BEGINNER("Beginner"), INTERMEDIATE("Intermediate"), ADVANCED("Advanced"), EXPERT("Expert") }
enum class Format(val label: String) {
    SINGLE("Single answer"), MULTI("Multiple response"), MATCHING("Matching"), ORDERING("Drag to order"),
    NUMERIC("Type the answer"), POINT("Point and tap")
}
enum class Category(val label: String) {
    KNOWLEDGE("Knowledge"), APPLICATION("Application"), ANALYSIS("Analysis"), SITUATIONAL("Situational judgement"),
    CALCULATION("Calculation"), CASE_STUDY("Case study"), DATA("Data interpretation")
}
enum class Environment(val label: String) {
    MINING("Mining"), CONSTRUCTION("Construction"), ENGINEERING("Engineering"), IT("Information technology"), HEALTHCARE("Healthcare"),
    MANUFACTURING("Manufacturing"), FINANCE("Finance"), GOVERNMENT("Government"), GENERAL("General business")
}
enum class Status(val label: String) {
    DRAFT("Draft"), AI_REVIEWED("AI reviewed"), EXPERT_REVIEWED("Expert reviewed"), APPROVED("Approved"), PUBLISHED("Published"), RETIRED("Retired");
    /** Only a person can move a question to these. */
    val human get() = this == EXPERT_REVIEWED || this == APPROVED || this == PUBLISHED
}

inline fun <reified T : Enum<T>> enumOf(s: String): T? {
    val k = s.trim().uppercase().replace(Regex("[^A-Z]+"), "_").trim('_')
    return enumValues<T>().firstOrNull { it.name == k } ?: enumValues<T>().firstOrNull { k.length >= 3 && (it.name.startsWith(k) || k.startsWith(it.name)) }
}

/** [match] is the right-hand text of a matching pair. Ordering questions list their options in the correct order. */
data class Option(val key: String, val text: String, val correct: Boolean = false, val why: String = "", val match: String? = null)

data class Question(
    val id: String, val task: String, val secondary: List<String> = emptyList(), val approach: Approach, val difficulty: Difficulty,
    val format: Format, val category: Category, val environment: Environment, val stem: String, val options: List<Option>,
    val answer: Double? = null, val tolerance: Double = 0.0, val explanation: String = "", val example: String = "", val concept: String = "",
    val objective: Int = 0, val source: String = "", val blueprint: String = "2026", val status: Status = Status.DRAFT, val revision: Int = 1,
    val caseId: String? = null, val exhibit: Exhibit? = null,
) {
    val domain: String get() = domainOf(task)
    val crossDomain: Boolean get() = secondary.any { domainOf(it) != domain }
}

/** kind: "table" (columns, rows) or "line" / "bars" (columns are x labels, rows are a series name followed by its values). */
data class Exhibit(val kind: String, val title: String, val columns: List<String>, val rows: List<List<String>>)
data class CaseStudy(val id: String, val title: String, val text: String)

/** Task codes: P = People, R = Process, B = Business Environment, followed by the official task number. */
fun domainOf(task: String): String = task.take(1)
val DOMAIN_NAMES = linkedMapOf("P" to "People", "R" to "Process", "B" to "Business Environment")

object Codec {
    fun toMap(q: Question): Map<String, Any?> = linkedMapOf<String, Any?>(
        "id" to q.id, "task" to q.task, "secondary" to q.secondary, "approach" to q.approach.name, "difficulty" to q.difficulty.name, "format" to q.format.name,
        "category" to q.category.name, "environment" to q.environment.name, "stem" to q.stem,
        "options" to q.options.map { o -> linkedMapOf<String, Any?>("key" to o.key, "text" to o.text, "correct" to o.correct, "why" to o.why).also { if (o.match != null) it["match"] = o.match } },
        "explanation" to q.explanation, "example" to q.example, "concept" to q.concept, "objective" to q.objective, "source" to q.source,
        "blueprint" to q.blueprint, "status" to q.status.name, "revision" to q.revision,
    ).also { m ->
        q.answer?.let { m["answer"] = it; m["tolerance"] = q.tolerance }
        q.caseId?.let { m["caseId"] = it }
        q.exhibit?.let { m["exhibit"] = exhibitMap(it) }
    }
    fun exhibitMap(e: Exhibit) = linkedMapOf("kind" to e.kind, "title" to e.title, "columns" to e.columns, "rows" to e.rows)
    fun exhibit(v: Any?): Exhibit? = (v as? Map<*, *>)?.obj()?.let { m -> Exhibit(m.s("kind").ifBlank { "table" }, m.s("title"), m["columns"].arr().map { "$it" }, m["rows"].arr().map { r -> r.arr().map { c -> if (c is Double) mapOf("v" to c).s("v") else "$c" } }) }

    /** Reads one record. Throws IllegalArgumentException with a plain message naming the field that is wrong. */
    fun fromMap(m: Map<String, Any?>): Question {
        fun <T> need(v: T?, f: String): T = v ?: throw IllegalArgumentException("$f is missing or not recognised" + m.s(f).let { if (it.isBlank()) "" else " (\"${it.take(40)}\")" })
        val task = m.s("task").trim().uppercase(); need(if (Blueprint2026.task(task) != null) task else null, "task")
        val opts = m["options"].arr().mapIndexed { i, o -> val x = o.obj(); Option(x.s("key").ifBlank { ('a' + i).toString() }.lowercase(), x.s("text").trim(), x["correct"] == true || x.s("correct").lowercase() in setOf("true", "yes", "1"), x.s("why").trim(), x.s("match").trim().ifBlank { null }) }
        val fmt = need(enumOf<Format>(m.s("format").ifBlank { "SINGLE" }), "format")
        return Question(m.s("id").trim(), task, m["secondary"].let { v -> if (v is String) v.split(',', ';', ' ') else v.arr().map { "$it" } }.map { it.trim().uppercase() }.filter { Blueprint2026.task(it) != null && it != task },
            need(enumOf<Approach>(m.s("approach")), "approach"), need(enumOf<Difficulty>(m.s("difficulty")), "difficulty"), fmt,
            need(enumOf<Category>(m.s("category").ifBlank { "APPLICATION" }), "category"), need(enumOf<Environment>(m.s("environment").ifBlank { "GENERAL" }), "environment"),
            m.s("stem").trim(), opts, m.n("answer"), m.n("tolerance") ?: 0.0, m.s("explanation").trim(), m.s("example").trim(), m.s("concept").trim(), m.n("objective")?.toInt() ?: 0,
            m.s("source").trim(), m.s("blueprint").ifBlank { "2026" }, enumOf<Status>(m.s("status").ifBlank { "DRAFT" }) ?: Status.DRAFT, m.n("revision")?.toInt() ?: 1, m.s("caseId").ifBlank { null }, exhibit(m["exhibit"]))
    }
}
