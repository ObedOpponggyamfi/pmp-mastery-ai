package com.pmpmastery.ai.feature_history

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.core.database.HistoryAnswer
import com.pmpmastery.ai.core.database.Provenance
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.*
import com.pmpmastery.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One question seen as part of the archive. Questions without provenance are the app's own, written for the current outline. */
data class Entry2(val q: Question, val p: Provenance?) {
    val era get() = p?.let { runCatching { Era.valueOf(it.era) }.getOrNull() } ?: Era.E2026
    val topic get() = if (p?.kind == PERIOD) p.publication else Archive.topic(q.task, q.approach)
    val year get() = p?.year
    val kind get() = p?.kind ?: "Original, written for this app"
}
/** Kind used by the built-in period questions; their topic is kept in the publication column. */
const val PERIOD = "Original, written in the style of the period"

data class Archived(val items: List<Entry2>, val answers: Map<String, List<HistoryAnswer>>)

private suspend fun load(app: AppContainer): Archived = withContext(Dispatchers.Default) {
    val prov = app.db.history().all().associateBy { it.questionId }
    val items = app.questions.allQuestions().filter { it.status != Status.RETIRED && (it.status != Status.DRAFT) }.map { Entry2(it, prov[it.id]) }
    // Answers to current questions are counted too, so the 2026 period has its own record.
    val old = app.db.history().answers().groupBy { it.questionId }
    val now = app.questions.attempts().groupBy { it.questionId }.mapValues { (id, l) -> l.map { HistoryAnswer(id, it.correct, it.at, it.ms) } }
    Archived(items, now + old)
}

private fun score(a: Archived, l: List<Entry2>): Pair<Int, Int> { val x = l.flatMap { a.answers[it.q.id].orEmpty() }; return x.count { it.correct } to x.size }

@Composable fun HistoryScreen() {
    val app = LocalApp.current; val nav = LocalNav.current
    var a by remember { mutableStateOf<Archived?>(null) }
    LaunchedEffect(Unit) { a = load(app) }
    Screen("Question archive", root = true) {
        val x = a; if (x == null) { item { Waiting() }; return@Screen }
        item { Notice("PMI does not release past exam papers. These are original practice questions grouped by exam period. A year and source appear only on material you import with those details.") }
        item { Primary("Search and filter", Modifier.fillMaxWidth().testTag("search-archive"), icon = R.drawable.i_search) { nav.go("history/list?era=") } }
        Era.entries.forEach { e -> item { val l = x.items.filter { it.era == e }; val (right, n) = score(x, l)
            Panel(onClick = { nav.go("history/list?era=${e.name}") }) {
                Text(e.years, style = MaterialTheme.typography.titleLarge); Text(e.title, style = MaterialTheme.typography.titleSmall); Muted(e.summary); Muted(e.shape, style = MaterialTheme.typography.bodySmall)
                Muted("${plural(l.size, "question")}" + if (n == 0) ". Not practised yet." else ". You were right $right of $n times.", style = MaterialTheme.typography.labelLarge) } } }
        val groups = listOf<Pair<String, (Entry2) -> String?>>("By topic" to { it.topic }, "By year" to { it.year?.toString() }, "By source" to { it.kind })
        groups.forEach { (title, key) ->
            val rows = x.items.groupBy(key).filterKeys { it != null }.map { (k, l) -> Triple(k!!, score(x, l), l.size) }.filter { it.second.second > 0 }.sortedBy { it.first }
            if (rows.isNotEmpty()) item { Panel(gap = 10.dp) { Text(title, style = MaterialTheme.typography.titleMedium); rows.forEach { (k, s, _) -> HBar(k, s.first.toDouble() / s.second, "${s.first} of ${s.second}") } } }
        }
    }
}

@Composable fun HistoryListScreen(first: String) {
    val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope()
    var a by remember { mutableStateOf<Archived?>(null) }
    var era by remember { mutableStateOf(Era.entries.firstOrNull { it.name == first }) }
    var topic by remember { mutableStateOf<String?>(null) }
    var year by remember { mutableStateOf<Int?>(null) }
    var level by remember { mutableStateOf<Difficulty?>(null) }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { a = load(app) }
    Screen("Archive questions") {
        val x = a; if (x == null) { item { Waiting() }; return@Screen }
        val t = text.trim().lowercase()
        val found = x.items.filter { e -> (era == null || e.era == era) && (topic == null || e.topic == topic) && (year == null || e.year == year) && (level == null || e.q.difficulty == level) &&
            (t.isEmpty() || listOf(e.q.id, e.q.stem, e.q.concept, e.topic, e.q.source, e.era.years, e.kind, e.p?.publication.orEmpty()).any { t in it.lowercase() }) }
        item { com.pmpmastery.ai.core.ui.Entry(text, { text = it }, "Keyword, ID, topic, source or period") }
        item { Picks("Period", listOf<Era?>(null) + Era.entries, setOf(era), { it?.years ?: "All" }) { era = it; year = null } }
        item { Picks("Topic", listOf<String?>(null) + Archive.TOPICS, setOf(topic), { it ?: "All" }) { topic = it } }
        val years = x.items.filter { era == null || it.era == era }.mapNotNull { it.year }.distinct().sorted()
        if (years.isNotEmpty()) item { Picks("Year", listOf<Int?>(null) + years, setOf(year), { it?.toString() ?: "All" }) { year = it } }
        else item { Muted("Year-by-year practice appears after you import dated material in the Question bank manager.", style = MaterialTheme.typography.bodySmall) }
        item { Picks("Difficulty", listOf<Difficulty?>(null) + Difficulty.entries, setOf(level), { it?.label ?: "All" }) { level = it } }
        item { Panel(gap = 10.dp) {
            Text(plural(found.size, "question"), style = MaterialTheme.typography.titleMedium)
            val title = listOfNotNull(year?.toString() ?: era?.years, topic).joinToString(", ").ifBlank { "Archive" }
            Primary("Practise up to 20", Modifier.fillMaxWidth().testTag("practise"), found.isNotEmpty(), R.drawable.i_play) { scope.launch { if (Launcher(app).start("$title practice", found.map { it.q.id }.shuffled().take(20))) nav.go("practice/run") } }
            Second("Timed mock from these", Modifier.fillMaxWidth(), found.size >= 10, R.drawable.i_timer) { scope.launch { val ids = found.map { it.q.id }.shuffled().take(180); app.exams.startIds("$title mock", ids, ids.size * 80 / 60)?.let { nav.go("exam/$it") } } }
        } }
        items(minOf(found.size, 60), { found[it].q.id }) { i -> val e = found[i]; val seen = x.answers[e.q.id].orEmpty()
            Panel(onClick = { nav.go("history/q/${e.q.id}") }, pad = 12.dp, gap = 6.dp) { Text(e.q.stem, maxLines = 3); Muted("${e.year ?: e.era.years} · ${e.topic} · ${e.q.difficulty.label}" + if (seen.isEmpty()) "" else " · ${seen.count { it.correct }} of ${seen.size} right", style = MaterialTheme.typography.bodySmall) } }
        if (found.size > 60) item { Muted("Showing the first 60. Narrow the search to see the rest.") }
    }
}

@Composable private fun Fact(name: String, value: String) = Row { Muted(name, Modifier.width(120.dp)); Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium) }

@Composable fun HistoryItemScreen(id: String) {
    val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope()
    var e by remember { mutableStateOf<Entry2?>(null) }
    var show by remember { mutableStateOf(false) }
    var response by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id) { e = app.questions.get(id)?.let { Entry2(it, app.db.history().of(id)) } }
    Screen("Archive question") {
        val x = e; if (x == null) { item { Waiting() }; return@Screen }
        val q = x.q; val p = x.p
        item { QuestionView(q, if (show) Scoring.correctResponse(q) else response, 0, false, show) { response = it } }
        if (!show) item { Primary("Show the answer", Modifier.fillMaxWidth().testTag("reveal")) { show = true } }
        else {
            item { Panel { Text("Why", style = MaterialTheme.typography.titleMedium); Text(q.explanation); Muted("Concept: ${q.concept}") } }
            item { Panel(gap = 8.dp) { Text("About this question", style = MaterialTheme.typography.titleMedium)
                Fact("Year or period", x.year?.toString() ?: x.era.years)
                Fact("Classification", x.kind)
                Fact("Source", if (p != null && p.kind != PERIOD) p.publication.ifBlank { q.source } else q.source)
                Fact("Link or reference", p?.url?.ifBlank { null } ?: "None")
                Fact("Outline", if (p?.kind == PERIOD) "Era style; mapped to the 2026 outline" else q.blueprint)
                Fact("Format", q.format.label); Fact("Difficulty", q.difficulty.label); Fact("Status", q.status.label)
                Fact("Correct answer", q.options.filter { it.correct }.joinToString("; ") { it.text }) } }
            item { val task = Blueprint2026.task(q.task); Panel(gap = 10.dp) { Text("Then and now", style = MaterialTheme.typography.titleMedium)
                if (p != null && p.context.isNotBlank()) { Fact("In its period", p.context); Fact("Now", p.today); Fact("Relevance", p.relevance) }
                Fact("Current task", task?.title ?: q.task)
                task?.enablers?.getOrNull(q.objective - 1)?.let { Fact("Objective", it) }
                if (p != null && p.modern.isNotBlank()) { Line(); Text("The same idea as a 2026-style scenario", style = MaterialTheme.typography.titleSmall); Text(p.modern) }
                Second("Practise current questions on this task", Modifier.fillMaxWidth()) { scope.launch { if (Launcher(app).start(task?.title ?: "Practice", Pick(10, tasks = setOf(q.task)))) nav.go("practice/run") } } } }
        }
    }
}
