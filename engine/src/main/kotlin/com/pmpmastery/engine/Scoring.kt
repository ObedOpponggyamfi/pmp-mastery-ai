package com.pmpmastery.engine

/**
 * Responses are stored as short text so an answer survives anything:
 * SINGLE/POINT "b" · MULTI "a,c" · ORDERING "c,a,b" · MATCHING "a=c;b=a" (left key = key of the chosen right side) · NUMERIC "0.91"
 */
object Scoring {
    const val PRACTICE_RULE = "All parts must be right for a question to count as correct. This is this app's practice rule. PMI does not publish its scoring method."

    fun correctResponse(q: Question): String = when (q.format) {
        Format.SINGLE, Format.POINT, Format.MULTI -> q.options.filter { it.correct }.map { it.key }.sorted().joinToString(",")
        Format.ORDERING -> q.options.joinToString(",") { it.key }
        Format.MATCHING -> q.options.joinToString(";") { "${it.key}=${it.key}" }
        Format.NUMERIC -> fmt(q.answer ?: 0.0)
    }
    fun answered(q: Question, r: String?): Boolean = !r.isNullOrBlank() && when (q.format) {
        Format.MATCHING -> pairs(r).size == q.options.size
        Format.MULTI -> keys(r).size == q.options.count { it.correct }
        Format.NUMERIC -> number(r) != null
        else -> true
    }
    fun isCorrect(q: Question, r: String?): Boolean {
        if (r.isNullOrBlank()) return false
        return when (q.format) {
            Format.SINGLE, Format.POINT -> q.options.any { it.correct && it.key == r.trim() }
            Format.MULTI -> keys(r).toSet() == q.options.filter { it.correct }.map { it.key }.toSet()
            Format.ORDERING -> keys(r) == q.options.map { it.key }
            // Two rows may share the same right-hand text, so compare the text and not the key.
            Format.MATCHING -> pairs(r).let { p -> q.options.all { o -> p[o.key]?.let { k -> q.options.firstOrNull { it.key == k }?.match } == o.match } }
            Format.NUMERIC -> number(r)?.let { v -> q.answer != null && Math.abs(v - q.answer) <= q.tolerance + 1e-9 } ?: false
        }
    }
    /** Share of the parts that were right, for feedback only. */
    fun partial(q: Question, r: String?): Double = when {
        r.isNullOrBlank() -> 0.0
        q.format == Format.MATCHING -> pairs(r).let { p -> q.options.count { o -> q.options.firstOrNull { it.key == p[o.key] }?.match == o.match }.toDouble() / q.options.size }
        q.format == Format.MULTI -> { val c = q.options.filter { it.correct }.map { it.key }.toSet(); val k = keys(r); ((k.count { it in c } - k.count { it !in c }).coerceAtLeast(0)).toDouble() / c.size }
        else -> if (isCorrect(q, r)) 1.0 else 0.0
    }
    fun keys(r: String) = r.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    fun pairs(r: String): Map<String, String> = r.split(';').mapNotNull { p -> p.split('=').takeIf { it.size == 2 && it[1].isNotBlank() }?.let { it[0].trim() to it[1].trim() } }.toMap()
    fun number(r: String): Double? = r.replace(",", "").replace("$", "").replace("%", "").replace("−", "-").trim().toDoubleOrNull()
    fun fmt(v: Double): String = if (Math.abs(v - Math.rint(v)) < 1e-9) Math.rint(v).toLong().toString() else java.math.BigDecimal(v).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    /** Neighbouring seeds give java.util.Random similar first numbers, which would favour some answer positions. This scrambles them. */
    fun mix(x: Long): Long { var z = x + -0x61c8864680b583ebL; z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L; z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L; return z xor (z ushr 31) }

    /** The order in which options are shown. It never changes what an option means, because answers are stored by key. */
    fun displayOrder(q: Question, seed: Long, shuffle: Boolean = true): List<String> {
        val k = q.options.map { it.key }
        if (q.format == Format.POINT) return k
        if (!shuffle && q.format != Format.ORDERING && q.format != Format.MATCHING) return k
        val rnd = java.util.Random(mix(seed xor (q.id.hashCode().toLong() shl 21)))
        var out = k.shuffled(rnd)
        // An ordering question must never open already solved.
        if (q.format == Format.ORDERING && k.size > 1) while (out == k) out = k.shuffled(rnd)
        return out
    }
}
