package com.pmpmastery.engine

data class Issue(val level: Level, val message: String) { enum class Level { ERROR, WARNING } }

/** The automatic checks. They catch faults in form and duplicates. They cannot judge whether the best answer is truly best: that needs a person. */
object Validator {
    fun check(q: Question): List<Issue> {
        val out = ArrayList<Issue>()
        fun e(m: String) = out.add(Issue(Issue.Level.ERROR, m))
        fun w(m: String) = out.add(Issue(Issue.Level.WARNING, m))
        if (q.id.isBlank()) e("Question ID is missing")
        if (q.stem.length < 15) e("Question text is missing or too short")
        if (Blueprint2026.task(q.task) == null) e("Task ${q.task} is not in the 2026 outline")
        val right = q.options.count { it.correct }
        when (q.format) {
            Format.SINGLE, Format.POINT -> { if (q.options.size < 3) e("Needs at least three options"); if (right != 1) e("Needs exactly one correct answer, found $right") }
            Format.MULTI -> { if (q.options.size < 4) e("Needs at least four options"); if (right < 2) e("Needs two or more correct answers"); if (right == q.options.size) e("Every option is marked correct"); if (!Regex("(two|three|2|3|all that)", RegexOption.IGNORE_CASE).containsMatchIn(q.stem)) w("The question does not say how many answers to choose") }
            Format.MATCHING -> { if (q.options.size < 3) e("Needs at least three pairs"); if (q.options.any { it.match.isNullOrBlank() }) e("A pair has no right-hand text") }
            Format.ORDERING -> if (q.options.size < 3) e("Needs at least three steps")
            Format.NUMERIC -> if (q.answer == null) e("The number answer is missing")
        }
        if (q.format == Format.POINT && (q.exhibit == null || q.exhibit.rows.size != q.options.size)) e("Point and tap needs a table with one row for each option")
        if (q.options.map { it.key }.toSet().size != q.options.size) e("Two options share a key")
        if (q.options.any { it.text.isBlank() }) e("An option is blank")
        if (q.options.map { it.text.trim().lowercase() }.let { it.toSet().size != it.size }) e("Two options have the same text")
        if (q.explanation.length < 30) e("Explanation is missing or too short")
        if (q.format == Format.SINGLE || q.format == Format.MULTI || q.format == Format.POINT) q.options.filter { !it.correct && it.why.isBlank() }.let { if (it.isNotEmpty()) e("No reason given for wrong option " + it.joinToString { o -> o.key.uppercase() }) }
        if (q.example.isBlank()) w("No practical example"); if (q.concept.isBlank()) w("No concept named"); if (q.source.isBlank()) e("No source or reference")
        if (q.blueprint != Blueprint2026.VERSION) w("Written for outline ${q.blueprint}, not ${Blueprint2026.VERSION}")
        if (q.options.any { Regex("\\b(all|none|both|neither) of (the above|these)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.text) }) w("Avoid \"all of the above\" options")
        if (q.format == Format.SINGLE && right == 1) { val c = q.options.first { it.correct }.text.length; val o = q.options.filter { !it.correct }.maxOf { it.text.length }; if (c > 40 && c > 1.5 * o) w("The correct answer is much longer than the others") }
        if (Regex("(PMBOK|\\bITTO)", RegexOption.IGNORE_CASE).containsMatchIn(q.stem)) w("Refers to a specific guide. Check that it is current")
        return out
    }
    fun ok(q: Question) = check(q).none { it.level == Issue.Level.ERROR }

    private val stop = "a an the of to in on for and or is are was were be been has have had with that this these those by at from as it its their his her they he she will would should could what which who when how do does did not project manager team".split(' ').toHashSet()
    fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
    /** Numbers are dropped, so changing only the figures still counts as a near-duplicate. */
    private fun grams(q: Question): Set<Int> { val t = norm(q.stem + " " + q.options.filter { it.correct || q.format == Format.ORDERING }.joinToString(" ") { it.text }).split(' ').filter { it.length > 1 && it !in stop && !it[0].isDigit() }; return if (t.size < 3) setOf(t.hashCode()) else (0..t.size - 2).map { (t[it] + " " + t[it + 1]).hashCode() }.toSet() }
    fun hash(q: Question): String = Integer.toHexString(norm(q.stem).hashCode()) + Integer.toHexString(norm(q.options.map { it.text }.sorted().joinToString(" ")).hashCode())

    data class Dup(val a: String, val b: String, val similarity: Double) { val exact get() = similarity >= 0.999 }
    /** Finds pairs that share most of their wording. An index of word pairs keeps this quick for 20,000 questions. Common word pairs are skipped as evidence. */
    fun duplicates(qs: List<Question>, against: List<Question> = emptyList(), threshold: Double = 0.5): List<Dup> {
        val all = against + qs; val g = all.map { grams(it) }; val idx = HashMap<Int, IntArray>(); val n = HashMap<Int, Int>()
        val out = ArrayList<Dup>(); val cap = maxOf(60, all.size / 100)
        for (i in all.indices) {
            val hits = HashMap<Int, Int>()
            if (i >= against.size) for (x in g[i]) { val c = n[x] ?: 0; if (c in 1..cap) { val l = idx[x]!!; for (j in 0 until c) hits.merge(l[j], 1, Int::plus) } }
            for ((j, h) in hits) if (h >= 3 || h >= g[i].size * threshold) { val inter = g[i].count { it in g[j] }; val s = inter.toDouble() / (g[i].size + g[j].size - inter); if (s >= threshold) out += Dup(all[j].id, all[i].id, s) }
            for (x in g[i]) { val c = n[x] ?: 0; if (c <= cap) { var l = idx[x] ?: IntArray(4); if (c >= l.size) l = l.copyOf(l.size * 2); l[c] = i; idx[x] = l; n[x] = c + 1 } }
        }
        return out.sortedByDescending { it.similarity }
    }
}
