package com.pmpmastery.engine

import java.util.Random

/** What the selector needs to know about a question. Small, so 20,000 of these fit comfortably in memory. */
data class QRef(
    val id: String, val task: String, val approach: Approach, val difficulty: Difficulty, val format: Format, val environment: Environment,
    val caseId: String? = null, val attempts: Int = 0, val wrong: Int = 0, val lastCorrect: Boolean? = null, val lastAt: Long = 0, val dueAt: Long = 0,
    val status: Status = Status.AI_REVIEWED, val category: Category = Category.APPLICATION, val saved: Boolean = false, val hard: Boolean = false,
)
enum class Mode(val label: String) { MIXED("Mixed revision"), NEW("New questions only"), ANSWERED("Previously answered"), INCORRECT("Incorrect questions"), RANDOM("Random questions"), WEAK("Weakest topics"), EXAM("Exam mix") }
data class Pick(
    val count: Int, val mode: Mode = Mode.MIXED, val domains: Set<String> = emptySet(), val tasks: Set<String> = emptySet(), val approaches: Set<Approach> = emptySet(),
    val difficulties: Set<Difficulty> = emptySet(), val environments: Set<Environment> = emptySet(), val formats: Set<Format> = emptySet(), val categories: Set<Category> = emptySet(),
    val approvedOnly: Boolean = false, val weakTasks: Map<String, Double> = emptyMap(),
)

class Selector(private val seed: Long = System.nanoTime(), private val now: Long = System.currentTimeMillis()) {
    private val rnd = Random(seed)
    private val day = 86_400_000L

    fun matches(q: QRef, p: Pick): Boolean = q.status != Status.RETIRED && (!p.approvedOnly || q.status == Status.APPROVED || q.status == Status.PUBLISHED) &&
        (p.domains.isEmpty() || domainOf(q.task) in p.domains) && (p.tasks.isEmpty() || q.task in p.tasks) && (p.approaches.isEmpty() || q.approach in p.approaches) &&
        (p.difficulties.isEmpty() || q.difficulty in p.difficulties) && (p.environments.isEmpty() || q.environment in p.environments) && (p.formats.isEmpty() || q.format in p.formats) &&
        (p.categories.isEmpty() || q.category in p.categories) && when (p.mode) {
            Mode.NEW -> q.attempts == 0; Mode.ANSWERED -> q.attempts > 0; Mode.INCORRECT -> q.wrong > 0 && q.lastCorrect == false; else -> true }

    /** Higher is picked first. Unseen and due questions lead; anything seen in the last two days waits. */
    fun priority(q: QRef, p: Pick): Double {
        var s = rnd.nextDouble()
        if (p.mode == Mode.RANDOM) return s
        val age = if (q.lastAt == 0L) 999.0 else (now - q.lastAt).toDouble() / day
        if (q.attempts == 0) s += 2.0
        if (q.lastCorrect == false) s += 1.2 + 0.3 * q.wrong.coerceAtMost(4)
        if (q.dueAt in 1..now) s += 0.8
        if (age < 2 && p.mode != Mode.INCORRECT) s -= 4.0 else if (age < 7) s -= 1.0
        if (p.mode == Mode.WEAK) s += 3.0 * (p.weakTasks[q.task] ?: 0.0)
        return s
    }

    /** Practice sets: filters, then priority. */
    fun practice(all: List<QRef>, p: Pick): List<String> {
        val pool = all.filter { matches(it, p) }.map { it to priority(it, p) }.sortedByDescending { it.second }.map { it.first }
        val out = LinkedHashSet<String>()
        if (p.mode == Mode.EXAM) return exam(all, p, cases = 0).flatten()
        // Case questions only make sense beside their case, so the rest of the set comes along when there is room.
        for (q in pool) { if (out.size >= p.count) break
            if (q.caseId == null) out.add(q.id) else if (q.id !in out) pool.filter { it.caseId == q.caseId && it.id !in out }.sortedBy { it.id }.take(p.count - out.size).forEach { out.add(it.id) } }
        return out.toList()
    }

    /**
     * Exam form. Returns sections: the case-study section first, then the independent questions in two halves.
     * Domain numbers follow the outline's weights exactly where the bank allows; the 40/60 approach split is met as closely as possible.
     */
    fun exam(all: List<QRef>, p: Pick, cases: Int = 10, weights: Map<String, Int> = Blueprint2026.domains.associate { it.code to it.weight }, predictive: Double = Blueprint2026.PREDICTIVE_SHARE): List<List<String>> {
        val pool = all.filter { matches(it, p.copy(mode = Mode.EXAM)) }
        val pr = pool.associate { it.id to priority(it, p.copy(mode = Mode.EXAM)) }
        val doms = weights.filter { (d, _) -> pool.any { domainOf(it.task) == d } }
        if (doms.isEmpty()) return emptyList()
        val need = quota(p.count, doms).toMutableMap()
        val section1 = ArrayList<QRef>()
        if (cases > 0) {
            val sets = pool.filter { it.caseId != null }.groupBy { it.caseId!! }.values.sortedByDescending { s -> s.sumOf { pr[it.id]!! } / s.size }
            for (s in sets.take(cases)) {
                val d = s.groupingBy { domainOf(it.task) }.eachCount()
                if (d.all { (k, v) -> (need[k] ?: 0) >= v }) { section1 += s.sortedBy { it.id }; d.forEach { (k, v) -> need[k] = need[k]!! - v } }
            }
        }
        val used = section1.map { it.id }.toHashSet()
        val total = p.count; var predLeft = Math.round(total * predictive).toInt() - section1.count { it.approach == Approach.PREDICTIVE }
        val rest = ArrayList<QRef>()
        val order = need.entries.sortedBy { (d, n) -> pool.count { domainOf(it.task) == d } - n }
        var left = need.values.sum()
        for ((d, n) in order) {
            val cand = pool.filter { domainOf(it.task) == d && it.id !in used && it.caseId == null }
            val wantPred = if (left == 0) 0 else Math.round(predLeft.toDouble() * n / left).toInt().coerceIn(0, n)
            val a = spread(cand.filter { it.approach == Approach.PREDICTIVE }, wantPred, pr)
            val b = spread(cand.filter { it.approach != Approach.PREDICTIVE }, n - a.size, pr)
            val got = a + b
            val fill = if (got.size < n) spread(cand.filter { it !in got }, n - got.size, pr) else emptyList()
            (got + fill).also { rest += it; used += it.map { q -> q.id }; left -= n; predLeft -= it.count { q -> q.approach == Approach.PREDICTIVE } }
        }
        // If one domain runs short, fill from any domain. The results page shows the real mix.
        val short = p.count - section1.size - rest.size
        if (short > 0) rest += pool.filter { it.id !in used && it.caseId == null }.sortedByDescending { pr[it.id] }.take(short)
        rest.shuffle(rnd)
        val half = (rest.size + 1) / 2
        return listOf(section1.map { it.id }, rest.take(half).map { it.id }, rest.drop(half).map { it.id }).filter { it.isNotEmpty() }
    }

    /** Takes questions task by task so one task cannot crowd out the others. */
    private fun spread(c: List<QRef>, n: Int, pr: Map<String, Double>): List<QRef> {
        if (n <= 0) return emptyList()
        val q = c.groupBy { it.task }.values.map { l -> ArrayDeque(l.sortedByDescending { pr[it.id] }) }.shuffled(rnd)
        val out = ArrayList<QRef>()
        while (out.size < n && q.any { it.isNotEmpty() }) for (x in q) if (out.size < n && x.isNotEmpty()) out += x.removeFirst()
        return out
    }

    companion object {
        /** Largest-remainder rounding, so the parts always add up to the total. */
        fun quota(total: Int, w: Map<String, Int>): Map<String, Int> {
            val sum = w.values.sum().toDouble(); val raw = w.mapValues { total * it.value / sum }
            val out = raw.mapValues { it.value.toInt() }.toMutableMap()
            raw.entries.sortedByDescending { it.value - it.value.toInt() }.take(total - out.values.sum()).forEach { out[it.key] = out[it.key]!! + 1 }
            return out
        }
    }
}
