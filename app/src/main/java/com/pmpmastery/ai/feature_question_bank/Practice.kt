package com.pmpmastery.ai.feature_question_bank

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.app.Run
import com.pmpmastery.ai.core.database.CaseRow
import com.pmpmastery.ai.core.database.MistakeRecord
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.engine.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Starts a set of practice questions from anywhere in the app. */
class Launcher(private val a: AppContainer) {
    suspend fun start(title: String, ids: List<String>, planKind: String = "", planRef: String = ""): Boolean { if (ids.isEmpty()) return false; a.saveRun(Run(title, ids, 0, planKind, planRef)); return true }
    suspend fun start(title: String, p: Pick, planKind: String = "", planRef: String = "") = start(title, a.questions.pick(p), planKind, planRef)
}

data class PracticeState(val done: List<String> = emptyList(), val run: Run? = null, val loading: Boolean = true, val q: Question? = null, val case: CaseRow? = null, val response: String? = null, val shown: Boolean = false, val correct: Boolean? = null, val right: Int = 0, val answered: Int = 0, val finished: Boolean = false, val mark: MistakeRecord? = null, val seed: Long = 0, val missed: List<String> = emptyList(), val confident: Boolean? = null, val changes: Int = 0, val why: MistakeType? = null)
class PracticeVm(private val a: AppContainer) : ViewModel() {
    val state = MutableStateFlow(PracticeState()); private var from = 0L
    init { viewModelScope.launch { val r = a.loadRun(); state.update { it.copy(run = r, seed = System.nanoTime()) }; if (r == null || r.position >= r.ids.size) state.update { it.copy(loading = false) } else open(r.position) } }
    private suspend fun open(i: Int) { val r = state.value.run!!; val q = a.questions.get(r.ids[i]); if (q == null) { if (i + 1 < r.ids.size) { state.update { it.copy(run = r.copy(position = i + 1)) }; open(i + 1) } else finish(); return }
        val n = r.copy(position = i); a.saveRun(n); val m = a.db.practice().mistake(q.id); val c = a.questions.case(q.caseId); from = System.currentTimeMillis(); state.update { it.copy(run = n, loading = false, q = q, case = c, response = null, shown = false, correct = null, mark = m, confident = null, changes = 0, why = null) } }
    fun change(r: String?) = state.update { it.copy(response = r, changes = it.changes + if (it.response != null && it.response != r && it.q?.format == Format.SINGLE) 1 else 0) }
    fun sure(v: Boolean?) = state.update { it.copy(confident = v) }
    fun why(t: MistakeType) { val q = state.value.q ?: return; viewModelScope.launch { a.db.practice().classify(q.id, t.name); state.update { it.copy(why = t) } } }
    fun check() { val s = state.value; val q = s.q ?: return; if (s.shown || !Scoring.answered(q, s.response)) return; val ms = (System.currentTimeMillis() - from).coerceIn(1000, 600_000)
        viewModelScope.launch { val ok = a.questions.record(q, s.response, ms, null, confident = s.confident, changes = s.changes); val m = a.db.practice().mistake(q.id); state.update { it.copy(why = if (ok) null else Intelligence.suggest(q, ms, s.changes, s.confident), done = it.done + q.id, shown = true, correct = ok, right = it.right + if (ok) 1 else 0, answered = it.answered + 1, mark = m, missed = if (ok) it.missed else it.missed + q.id) }; if (a.settings.get("instant") == "0") next() } }
    fun skip() { val q = state.value.q ?: return; viewModelScope.launch { a.questions.record(q, null, 0, null); next() } }
    fun next() { val r = state.value.run ?: return; viewModelScope.launch { if (r.position + 1 < r.ids.size) open(r.position + 1) else finish() } }
    private suspend fun finish() { val r = state.value.run; if (r != null && r.planKind.isNotBlank()) runCatching { a.study.finished(StudyKind.valueOf(r.planKind), r.planRef) }; a.saveRun(null); state.update { it.copy(finished = true, loading = false) } }
    fun mark(b: Boolean? = null, d: Boolean? = null) { val q = state.value.q ?: return; viewModelScope.launch { a.questions.mark(q.id, b, d); state.update { it.copy(mark = a.db.practice().mistake(q.id)) } } }
    fun again(then: () -> Unit) { val ids = state.value.missed; viewModelScope.launch { if (Launcher(a).start("Questions you missed", ids)) then() } }
}
@Composable fun PracticeRunScreen() { val v = vm { PracticeVm(it) }; val s by v.state.state(PracticeState()); val nav = LocalNav.current; val app = LocalApp.current; val prefs by app.settings.flow.state(com.pmpmastery.ai.core.data.Prefs())
    TimeTracker("PRACTICE")
    val q = s.q; val r = s.run
    if (s.finished) { Screen("Set finished") { item { Panel(gap = 14.dp) { Text("${s.right} of ${s.answered} correct", style = MaterialTheme.typography.headlineMedium); PathBar(if (s.answered == 0) 0f else s.right.toFloat() / s.answered); Muted(when { s.answered == 0 -> "You skipped every question. They are saved under Skipped in the mistake centre."; s.missed.isEmpty() -> "Every answer was right. These questions will come back later, at longer gaps."; else -> "The ${plural(s.missed.size, "question")} you missed will come back tomorrow." })
            if (!prefs.instant) s.done.forEachIndexed { i, id -> Item("Question ${i + 1}: ${if (id in s.missed) "not correct" else "correct"}", "See the answer and explanation") { nav.go("question/$id") } }
            if (s.missed.isNotEmpty()) Primary("Try the missed questions again", Modifier.fillMaxWidth()) { v.again { nav.swap("practice/run") } }; Second("Done", Modifier.fillMaxWidth()) { nav.back() } } } }; return }
    if (!s.loading && (q == null || r == null)) { Screen("Practice") { item { Empty("No questions to continue", "Choose a new set to begin.", "Choose questions") { nav.swap("practice") } } }; return }
    Screen(r?.title ?: "Practice", bottom = { if (q != null) Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 3.dp) { Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 10.dp), Arrangement.spacedBy(10.dp)) {
        if (!s.shown) { Second("Skip", Modifier.testTag("skip")) { v.skip() }; Primary(if (prefs.instant) "Check answer" else "Submit answer", Modifier.weight(1f).testTag("check"), Scoring.answered(q, s.response)) { v.check() } } else Primary(if (r!!.position + 1 < r.ids.size) "Next question" else "Finish", Modifier.weight(1f).testTag("next")) { v.next() } } } }) {
        if (q == null || r == null) { item { Waiting() }; return@Screen }
        item(key = "p") { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Muted("Question ${r.position + 1} of ${r.ids.size}", style = MaterialTheme.typography.labelLarge); Muted(if (s.answered > 0 && prefs.instant) "${s.right} of ${s.answered} right" else q.difficulty.label, style = MaterialTheme.typography.labelLarge) }; PathBar((r.position + if (s.shown) 1 else 0).toFloat() / r.ids.size) } }
        item(key = "q${q.id}") { QuestionView(q, s.response, s.seed, prefs.shuffle, s.shown, s.case) { v.change(it) } }
        if (!s.shown) item(key = "c") { Picks("How sure are you? (optional)", listOf(true, false), setOfNotNull(s.confident), { if (it) "Sure" else "Not sure" }) { v.sure(if (s.confident == it) null else it) } }
        if (s.shown) { item(key = "r") { Notice(if (s.correct == true) "Correct" else "Not correct" + if (q.format != Format.SINGLE && Scoring.partial(q, s.response) > 0) ": you had ${pct(Scoring.partial(q, s.response))} of it. All parts must be right." else "", if (s.correct == true) ink.goodSoft else ink.badSoft, if (s.correct == true) R.drawable.i_check else R.drawable.i_x) }
            if (s.correct == false) item(key = "w") { Panel(gap = 8.dp) { Picks("Why did you miss it? The app has guessed; change it if wrong.", MistakeType.entries, setOfNotNull(s.why), { it.label }) { v.why(it) }; s.why?.let { Muted(it.advice, style = MaterialTheme.typography.bodySmall) } } }
            item(key = "e") { Explanation(q, s.mark?.bookmarked == true, s.mark?.difficult == true, { v.mark(b = s.mark?.bookmarked != true) }, { v.mark(d = s.mark?.difficult != true) }, { nav.go("lesson/${q.task}") }, { nav.go("tutor?q=" + android.net.Uri.encode("Explain " + q.concept.lowercase())) }) } }
    }
}
/** Adds study time while a screen is open and in front. */
@Composable fun TimeTracker(kind: String) { val app = LocalApp.current; val life = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(kind, life) { var t = 0L; fun stop() { if (t > 0) { val d = (System.currentTimeMillis() - t).coerceAtMost(3 * 3600_000L); t = 0; app.scope.launch { app.study.addTime(kind, d) } } }
        val o = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) t = System.currentTimeMillis() else if (e == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) stop() }; life.lifecycle.addObserver(o); onDispose { stop(); life.lifecycle.removeObserver(o) } } }

data class BankState(val pick: Pick = Pick(20), val available: Int = 0, val total: Int = 0, val seen: Int = 0, val run: Run? = null)
class BankVm(private val a: AppContainer) : ViewModel() {
    val state = MutableStateFlow(BankState())
    init { refresh() }
    fun refresh() { viewModelScope.launch { val r = a.questions.refs(); state.update { it.copy(total = r.size, seen = r.count { q -> q.attempts > 0 }, run = a.loadRun(), available = a.questions.available(it.pick)) } } }
    fun set(p: Pick) { state.update { it.copy(pick = p) }; viewModelScope.launch { val n = a.questions.available(p); state.update { if (it.pick == p) it.copy(available = n) else it } } }
    fun start(title: String, p: Pick, then: (Boolean) -> Unit) { viewModelScope.launch { then(Launcher(a).start(title, p)) } }
}
fun <T> Set<T>.flip(x: T) = if (x in this) this - x else this + x
@Composable fun PracticeScreen() { val v = vm { BankVm(it) }; val s by v.state.state(BankState()); val nav = LocalNav.current; var more by remember { mutableStateOf(false) }; var none by remember { mutableStateOf(false) }; val p = s.pick
    LaunchedEffect(Unit) { v.refresh() }
    fun go(t: String, k: Pick) = v.start(t, k) { if (it) nav.go("practice/run") else none = true }
    if (none) Ask("No questions match", "Nothing in the bank fits this choice yet. Remove a filter, or answer more questions first.", "OK", "Close", onNo = { none = false }) { none = false }
    Screen("Practice", root = true) {
        s.run?.let { r -> if (r.position < r.ids.size) item { Panel(onClick = { nav.go("practice/run") }, color = MaterialTheme.colorScheme.primary, border = false) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) { Text("Continue where you stopped", style = MaterialTheme.typography.titleMedium); Text("${r.title}: question ${r.position + 1} of ${r.ids.size}", style = MaterialTheme.typography.bodyMedium) } } } }
        item { Panel(gap = 2.dp) { Item("Quick 10", "A mixed set with new questions first", R.drawable.i_play) { go("Quick 10", Pick(10)) }; Line(); Item("Work on weak topics", "Chosen from your own results", R.drawable.i_target) { go("Weak topics", Pick(15, Mode.WEAK)) }; Line(); Item("Random questions", "Anything from the bank", R.drawable.i_shuffle) { go("Random questions", Pick(20, Mode.RANDOM)) }; Line(); Item("Mistake centre", "Review, repeat and schedule what you missed", R.drawable.i_rotate_ccw) { nav.go("mistakes") }; Line(); Item("Scenarios and case studies", "Decide what to do on a real project", R.drawable.i_compass) { nav.go("scenarios") }; Line(); Item("Formula lab", "Calculator, worked examples and drills", R.drawable.i_calculator) { nav.go("formulas") } } }
        item { Head("Build your own set") }
        item { Panel(gap = 14.dp) {
            Picks("Domain", DOMAIN_NAMES.keys.toList(), p.domains, { DOMAIN_NAMES[it]!! }) { v.set(p.copy(domains = p.domains.flip(it))) }
            Picks("Difficulty", Difficulty.entries, p.difficulties, { it.label }) { v.set(p.copy(difficulties = p.difficulties.flip(it))) }
            Picks("Approach", Approach.entries, p.approaches, { it.label }) { v.set(p.copy(approaches = p.approaches.flip(it))) }
            if (more) { Picks("Industry", Environment.entries, p.environments, { it.label }) { v.set(p.copy(environments = p.environments.flip(it))) }; Picks("Question format", Format.entries, p.formats, { it.label }) { v.set(p.copy(formats = p.formats.flip(it))) }; Picks("Question type", Category.entries, p.categories, { it.label }) { v.set(p.copy(categories = p.categories.flip(it))) } }
            Picks("Which questions", listOf(Mode.MIXED, Mode.NEW, Mode.ANSWERED, Mode.INCORRECT, Mode.RANDOM), setOf(p.mode), { it.label }) { v.set(p.copy(mode = it)) }
            Picks("How many", listOf(5, 10, 20, 30, 50), setOf(p.count), { "$it" }) { v.set(p.copy(count = it)) }
            TextButton({ more = !more }) { Text(if (more) "Fewer filters" else "More filters: industry, format, type") }
            Primary(if (s.available == 0) "No matching questions" else "Start ${plural(minOf(p.count, s.available), "question")}", Modifier.fillMaxWidth().testTag("start"), s.available > 0) { go("Your set", p) }
            Muted("${s.available} questions match.", style = MaterialTheme.typography.bodySmall) } }
        item { Panel { Text("Question bank", style = MaterialTheme.typography.titleMedium); HBar("Seen so far", if (s.total == 0) 0.0 else s.seen.toDouble() / s.total, "${s.seen} of ${s.total}"); Muted("The target is 10,000 questions. ${"%,d".format(s.total)} are in the app today. You can add more by file.", style = MaterialTheme.typography.bodySmall); TextButton({ nav.go("content") }, contentPadding = PaddingValues(0.dp)) { Text("Manage the question bank") } } }
    }
}

data class MistakeState(val kind: String = "INCORRECT", val rows: List<Pair<MistakeRecord, Question>> = emptyList(), val counts: Map<String, Int> = emptyMap(), val loading: Boolean = true)
val MISTAKE_KINDS = listOf("DUE" to "Due now", "INCORRECT" to "Incorrect", "REPEATED" to "Repeated", "DIFFICULT" to "Difficult", "BOOKMARKED" to "Bookmarked", "SKIPPED" to "Skipped")
class MistakesVm(private val a: AppContainer) : ViewModel() { val state = MutableStateFlow(MistakeState())
    fun load(k: String = state.value.kind) { viewModelScope.launch { val now = System.currentTimeMillis(); val d = a.db.practice(); val c = MISTAKE_KINDS.associate { it.first to d.bank(it.first, now).size }; val m = d.bank(k, now); val q = a.questions.get(m.map { it.questionId }).associateBy { it.id }; state.value = MistakeState(k, m.mapNotNull { r -> q[r.questionId]?.let { r to it } }, c, false) } }
    fun test(n: Int, then: () -> Unit) { viewModelScope.launch { val s = state.value; if (Launcher(a).start("${MISTAKE_KINDS.first { it.first == s.kind }.second} questions", s.rows.sortedByDescending { it.first.wrong }.take(n).map { it.first.questionId }, "REVISION", "MISTAKES")) then() } }
    fun today(then: () -> Unit) { viewModelScope.launch { a.questions.dueNow(state.value.rows.map { it.first.questionId }); load("DUE"); then() } }
}
@Composable fun MistakesScreen() { val v = vm { MistakesVm(it) }; val s by v.state.state(MistakeState()); val nav = LocalNav.current; var msg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { v.load() }
    Screen("Mistake centre") {
        item { @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MISTAKE_KINDS.forEach { (k, n) -> Chip("$n ${s.counts[k] ?: 0}", s.kind == k) { v.load(k); msg = null } } } }
        if (s.rows.isNotEmpty()) item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Primary("Test me on ${minOf(20, s.rows.size)}", Modifier.weight(1f), icon = R.drawable.i_play) { v.test(20) { nav.go("practice/run") } }; if (s.kind != "DUE" && s.kind != "SKIPPED") Second("Revise today", Modifier.weight(1f)) { v.today { msg = "Added to today's revision." } } } }
        msg?.let { item { Notice(it, ink.goodSoft, R.drawable.i_check) } }
        if (s.loading) item { Waiting() } else if (s.rows.isEmpty()) item { Empty(when (s.kind) { "DUE" -> "Nothing is due"; "BOOKMARKED" -> "No bookmarks yet"; "DIFFICULT" -> "Nothing marked as difficult"; "SKIPPED" -> "No skipped questions"; else -> "No mistakes here" }, when (s.kind) { "DUE" -> "Questions you miss come back the next day, then at longer gaps as you get them right."; "BOOKMARKED", "DIFFICULT" -> "After you answer a question, use the buttons under the explanation to save it."; else -> "Questions that you miss are kept here for you." }) }
        items(s.rows.size, { s.rows[it].second.id }) { i -> val (m, q) = s.rows[i]; Panel(onClick = { nav.go("question/${q.id}") }, gap = 6.dp) { Text(q.stem, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis); Muted("${DOMAIN_NAMES[q.domain]} · ${q.concept} · ${q.difficulty.label}", style = MaterialTheme.typography.bodySmall)
            if (m.attempts > 0) Muted("Missed ${m.wrong} of ${plural(m.attempts, "attempt")}. Last tried ${day(m.lastAt)}. " + if (m.dueAt <= System.currentTimeMillis()) "Due now." else "Next review ${day(m.dueAt)}.", style = MaterialTheme.typography.bodySmall) } } }
}
fun day(ms: Long): String { val d = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate(); val n = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), d); return when (n) { 0L -> "today"; 1L -> "tomorrow"; -1L -> "yesterday"; else -> d.format(java.time.format.DateTimeFormatter.ofPattern(if (d.year == java.time.LocalDate.now().year) "d MMM" else "d MMM yyyy")) } }

/** One question with its answer, from the mistake bank or a bookmark. */
@Composable fun QuestionScreen(id: String) { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); var q by remember { mutableStateOf<Question?>(null) }; var c by remember { mutableStateOf<CaseRow?>(null) }; val m by remember(id) { app.db.practice().watchMistake(id) }.state(null)
    LaunchedEffect(id) { q = app.questions.get(id); c = app.questions.case(q?.caseId) }
    Screen("Question") { val x = q; if (x == null) item { Waiting() } else { item { Tag(id) }; m?.let { r -> if (r.attempts > 0) item { Muted("Tried ${plural(r.attempts, "time")}, missed ${plural(r.wrong, "time")}. Shown below: your last answer.") } }; item { QuestionView(x, m?.lastResponse, 1, false, true, c) {} }
        item { Explanation(x, m?.bookmarked == true, m?.difficult == true, { scope.launch { app.questions.mark(id, m?.bookmarked != true) } }, { scope.launch { app.questions.mark(id, difficult = m?.difficult != true) } }, { nav.go("lesson/${x.task}") }, { nav.go("tutor?q=" + android.net.Uri.encode("Explain " + x.concept.lowercase())) }) }
        item { Primary("Practise this question", Modifier.fillMaxWidth()) { scope.launch { Launcher(app).start("One question", listOf(id)); nav.go("practice/run") } } } } }
}
