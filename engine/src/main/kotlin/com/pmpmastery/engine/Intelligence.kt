package com.pmpmastery.engine

import kotlin.math.roundToInt

enum class MistakeType(val label: String, val advice: String) {
    KNOWLEDGE("Knowledge gap", "Read the lesson again, then retry in a few days."),
    MISREAD("Misread the question", "Underline in your head what is asked, and any 'except', 'first' or 'not'."),
    PRIORITY("Wrong priority", "Practise the First, next or best trainer."),
    APPROACH("Wrong project approach", "Decide whether the project is predictive, agile or hybrid before you read the options."),
    ROOT_CAUSE("Missed the root problem", "Ask why the situation happened before choosing an action."),
    FORMULA("Formula applied wrongly", "Drill the formula in the Formula lab."),
    RUSHED("Rushed or ran short of time", "Slow down on long situations and use timed drills to find your pace.")
}

data class Insight(val text: String, val route: String)
data class Gap(val days: Int, val right: Int, val total: Int)
data class Flag(val questionId: String, val attempts: Int, val correct: Int, val reason: String)

object Intelligence {
    /** Seconds a careful first reading usually takes: about four words a second, never under eight. */
    fun readingSeconds(q: Question): Int = ((q.stem + " " + q.options.joinToString(" ") { it.text }).split(Regex("\\s+")).size / 4).coerceAtLeast(8)

    /** A first guess at why an answer was wrong. The learner can change it; it is never more than a guess. */
    fun suggest(q: Question, ms: Long, changes: Int = 0, confident: Boolean? = null): MistakeType {
        val s = q.stem.lowercase()
        return when {
            ms in 1 until readingSeconds(q) * 500L -> MistakeType.RUSHED
            q.category == Category.CALCULATION || q.format == Format.NUMERIC -> MistakeType.FORMULA
            Regex("\\b(except|not|least)\\b").containsMatchIn(s.substringAfterLast(". ")) && confident == true -> MistakeType.MISREAD
            Regex("\\b(again|repeatedly|keeps?|recurring|continues to|several times)\\b").containsMatchIn(s) -> MistakeType.ROOT_CAUSE
            Regex("\\b(first|next|best|most)\\b").containsMatchIn(s) -> MistakeType.PRIORITY
            q.category == Category.SITUATIONAL && q.approach != Approach.PREDICTIVE -> MistakeType.APPROACH
            else -> MistakeType.KNOWLEDGE
        }
    }

    /** Whether a right answer is still right when the question comes back about 1, 3, 7, 14 and 30 days later. */
    fun retention(a: List<Attempt>): List<Gap> {
        val edges = listOf(1, 3, 7, 14, 30); val right = IntArray(5); val total = IntArray(5)
        for (l in a.groupBy { it.questionId }.values) { val s = l.sortedBy { it.at }
            for (i in 1 until s.size) { if (!s[i - 1].correct) continue; val d = (s[i].at - s[i - 1].at) / Spacing.DAY; val b = edges.indexOfLast { d >= it }; if (b < 0) continue; total[b]++; if (s[i].correct) right[b]++ } }
        return edges.indices.map { Gap(edges[it], right[it], total[it]) }
    }

    /** Questions whose results look odd for this one learner. This is a prompt to reread them, not a psychometric calibration. */
    fun flags(a: List<Attempt>, min: Int = 5): List<Flag> = a.groupBy { it.questionId }.mapNotNull { (id, l) ->
        if (l.size < min) return@mapNotNull null
        val right = l.count { it.correct }; val share = right.toDouble() / l.size; val sureWrong = l.count { !it.correct && it.confident == true }
        val reason = when {
            sureWrong >= 3 -> "Answered wrongly while sure $sureWrong times. Check the wording and the key."
            share <= 0.2 -> "Almost always missed. It may be too hard or unclear."
            share >= 0.95 && l.size >= 8 -> "Almost always right. It may be too easy."
            l.count { it.changes >= 2 } * 2 >= l.size -> "The answer is often changed. The options may be unclear."
            else -> null
        }
        reason?.let { Flag(id, l.size, right, it) }
    }

    /** Accuracy by domain or approach, or null where there are too few answers to say anything. */
    fun level(a: List<Attempt>, min: Int = 10): Int? = if (a.size < min) null else (a.count { it.correct } * 100.0 / a.size).roundToInt()

    /** Change in accuracy, in points, between the latest [n] answers and the [n] before them. */
    fun trend(a: List<Attempt>, n: Int = 40): Int? { val s = a.sortedByDescending { it.at }; if (s.size < n * 2) return null
        fun acc(l: List<Attempt>) = l.count { it.correct } * 100.0 / l.size
        return (acc(s.take(n)) - acc(s.subList(n, n * 2))).roundToInt() }

    fun hardScenarios(a: List<Attempt>) = a.filter { (it.category == Category.SITUATIONAL || it.category == Category.CASE_STUDY) && (it.difficulty == Difficulty.ADVANCED || it.difficulty == Difficulty.EXPERT) }

    /** What to do next, most useful first. [due] is reviews waiting, [repeated] is questions missed twice or more. */
    fun next(a: List<Attempt>, mocks: List<Mock>, types: Map<MistakeType, Int>, due: Int, repeated: Int, now: Long): List<Insight> {
        val out = mutableListOf<Insight>()
        if (a.size < 20) return listOf(Insight("Answer at least 20 questions so the app can see where you stand. A quick assessment does this.", "exam"))
        if (due >= 5) out += Insight("$due questions are due for review. Do these first, while you still half remember them.", "mistakes")
        val domains = DOMAIN_NAMES.keys.map { d -> d to level(a.filter { domainOf(it.task) == d }) }
        val weakest = domains.filter { it.second != null }.minByOrNull { it.second!! }
        val weak = Analytics.weakTasks(a, now)
        val t = trend(a)
        if (weak.isNotEmpty()) { val names = weak.take(2).mapNotNull { Blueprint2026.task(it.first.key)?.title?.lowercase() }
            val lead = if (t != null && t >= 5) "Your recent results are up $t points, but " else ""
            out += Insight("${lead}${if (lead.isEmpty()) "Your" else "your"} results on \"${names.joinToString("\" and \"")}\" are still weak. Study ${if (names.size == 1) "that lesson" else "those lessons"} before another full mock exam.", "lesson/${weak.first().first.key}") }
        if (weakest != null && weakest.second!! < 65) out += Insight("${DOMAIN_NAMES[weakest.first]} is your weakest domain at ${weakest.second}%. Take a short exam on it.", "exam")
        domains.filter { it.second == null }.forEach { out += Insight("There are too few answers in ${DOMAIN_NAMES[it.first]} to judge it. Practise a set from that domain.", "practice") }
        if (repeated >= 3) out += Insight("$repeated questions have been missed more than once. Work through them in the mistake centre.", "mistakes")
        types.entries.filter { it.value >= 4 }.maxByOrNull { it.value }?.let { (k, v) -> out += Insight("\"${k.label}\" is your most common mistake ($v times). ${k.advice}", when (k) { MistakeType.FORMULA -> "formulas"; MistakeType.PRIORITY -> "labs/first-next-best"; MistakeType.RUSHED -> "labs/drills"; else -> "mistakes" }) }
        if (mocks.none { it.total >= 150 } && a.size >= 100 && weak.size <= 3) out += Insight("You have enough practice behind you to sit a full mock exam. It shows your pace over four hours.", "exam")
        if (out.isEmpty()) out += Insight("Nothing stands out as weak. Keep up daily review and take a full mock exam every week or two.", "exam")
        return out.take(4)
    }
}
