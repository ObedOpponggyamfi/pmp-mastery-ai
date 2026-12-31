package com.pmpmastery.ai.feature_exam

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.core.data.*
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.*
import com.pmpmastery.engine.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Composable fun ExamHomeScreen() { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val active by app.exams.active.state(null); val done by app.exams.done.state(emptyList()); val results by app.exams.results.state(emptyList()); val prefs by app.settings.flow.state(Prefs()); var ask by remember { mutableStateOf<ExamSpec?>(null) }; var none by remember { mutableStateOf(false) }; var drop by remember { mutableStateOf(false) }; var bank by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { bank = app.questions.refs().size }
    fun mins(n: Int) = Math.round(n * prefs.secondsPerQuestion / 60f).coerceAtLeast(1)
    fun spec(t: String, n: Int, p: Pick = Pick(n, Mode.EXAM)) = ExamSpec(t, p, mins(n))
    fun begin(s: ExamSpec) = scope.launch { val id = app.exams.start(s); if (id == null) none = true else nav.go("exam/$id") }
    ask?.let { s -> Ask(s.title, "${s.pick.count} questions in ${s.minutes} minutes.${if (s.breaks) " Two breaks of 10 minutes, which don't use exam time. You can't return to a section once its break starts." else ""}\n\nAnswers are saved as you go. If you leave, the clock stops and you can continue later.", "Start", onNo = { ask = null }) { ask = null; begin(s) } }
    if (none) Ask("No questions match", "The bank has no questions for this choice.", "OK", "Close", onNo = { none = false }) { none = false }
    if (drop) Ask("Leave this exam for good?", "Its answers will be deleted and it won't count in your results.", "Delete exam", danger = true, onNo = { drop = false }) { drop = false; active?.let { scope.launch { app.exams.abandon(it.id) } } }
    Screen("Mock exam", root = true) {
        active?.let { s -> item { Panel(color = MaterialTheme.colorScheme.primary, border = false) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) { Text("Exam in progress", style = MaterialTheme.typography.titleMedium); Text("${s.title}: ${clock(s.limitMs - s.usedMs)} left, question ${s.position + 1} of ${s.total}", style = MaterialTheme.typography.bodyMedium) }; Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { FilledTonalButton({ nav.go("exam/${s.id}") }, Modifier.testTag("resume")) { Text("Continue") }; TextButton({ drop = true }) { Text("Delete", color = MaterialTheme.colorScheme.onPrimary) } } } } }
        if (active == null) { item { Panel(gap = 12.dp) { Text("Full mock exam", style = MaterialTheme.typography.headlineSmall); Muted("The shape of the 2026 PMP exam: 180 questions, 240 minutes and two 10-minute breaks. People 33%, Process 41%, Business Environment 26%."); PathBar(0f, listOf(40f / 180, 110f / 180)); Muted("The diamonds are the breaks. The first comes after the case studies.", style = MaterialTheme.typography.bodySmall); if (bank in 1..359) Muted("The bank holds $bank questions, so your second full exam will repeat many of them.", style = MaterialTheme.typography.bodySmall); Primary("Start full exam", Modifier.fillMaxWidth().testTag("full")) { ask = ExamSpec("Full mock exam", Pick(180, Mode.EXAM), 240, true) } } }
            item { Head("Shorter exams") }
            item { Panel(gap = 2.dp) { listOf("Half exam" to 90, "Short exam" to 60, "Practice exam" to 30, "Quick assessment" to 10).forEachIndexed { i, (t, n) -> if (i > 0) Line(); Item(t, "$n questions, ${mins(n)} minutes", R.drawable.i_timer) { ask = spec(t, n) } } } }
            item { Head("Focused exams") }
            item { Panel(gap = 2.dp) {
                Item("By domain", "20 questions on one domain", R.drawable.i_layers) { nav.go("exam-custom/domain") }; Line(); Item("By difficulty", "30 questions at one level", R.drawable.i_trending_up) { nav.go("exam-custom/difficulty") }; Line()
                listOf("Predictive exam" to setOf(Approach.PREDICTIVE), "Agile exam" to setOf(Approach.AGILE), "Hybrid exam" to setOf(Approach.HYBRID), "Mixed-approach exam" to Approach.entries.toSet()).forEach { (t, a) -> Item(t, "30 questions, ${mins(30)} minutes", R.drawable.i_scale) { ask = spec(t, 30, Pick(30, Mode.EXAM, approaches = a)) }; Line() }
                Item("Custom exam", "Choose length, time and content", R.drawable.i_settings) { nav.go("exam-custom/custom") } } } }
        if (done.isNotEmpty()) { item { Head("Finished exams") }; item { Panel(gap = 2.dp) { done.take(30).forEachIndexed { i, s -> val r = results.firstOrNull { it.sessionId == s.id }; if (i > 0) Line(); Item(s.title, "${day(s.submittedAt ?: 0)} · ${plural(s.total, "question")}", R.drawable.i_file_text, trailing = r?.let { pct(it.correct.toDouble() / it.total) }) { nav.go("result/${s.id}") } } } } }
        item { Muted("These are practice exams made by this app. The section layout is a practice layout, and results are not PMI scores.", style = MaterialTheme.typography.bodySmall) }
    }
}
@Composable fun ExamCustomScreen(kind: String) { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val prefs by app.settings.flow.state(Prefs()); var p by remember { mutableStateOf(Pick(if (kind == "domain") 20 else 30, Mode.EXAM, domains = if (kind == "domain") setOf("P") else emptySet(), difficulties = if (kind == "difficulty") setOf(Difficulty.INTERMEDIATE) else emptySet())) }; var time by remember { mutableStateOf("") }; var breaks by remember { mutableStateOf(false) }; var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(p) { n = app.questions.available(p) }; val auto = Math.round(p.count * prefs.secondsPerQuestion / 60f).coerceAtLeast(1); val m = time.toIntOrNull()
    Screen(when (kind) { "domain" -> "Exam by domain"; "difficulty" -> "Exam by difficulty"; else -> "Custom exam" }) { item { Panel(gap = 14.dp) {
        if (kind == "domain") Picks("Domain", DOMAIN_NAMES.keys.toList(), p.domains, { DOMAIN_NAMES[it]!! }) { p = p.copy(domains = setOf(it)) } else if (kind == "custom") Picks("Domain", DOMAIN_NAMES.keys.toList(), p.domains, { DOMAIN_NAMES[it]!! }) { p = p.copy(domains = p.domains.flip(it)) }
        if (kind == "difficulty") Picks("Difficulty", Difficulty.entries, p.difficulties, { it.label }) { p = p.copy(difficulties = setOf(it)) } else if (kind == "custom") { Picks("Difficulty", Difficulty.entries, p.difficulties, { it.label }) { p = p.copy(difficulties = p.difficulties.flip(it)) }; Picks("Approach", Approach.entries, p.approaches, { it.label }) { p = p.copy(approaches = p.approaches.flip(it)) }; Picks("Industry", Environment.entries, p.environments, { it.label }) { p = p.copy(environments = p.environments.flip(it)) } }
        Picks("Questions", listOf(10, 20, 30, 60, 90, 120, 180), setOf(p.count), { "$it" }) { p = p.copy(count = it) }
        Entry(time, { time = it.filter(Char::isDigit).take(3) }, "Minutes (leave empty for $auto)", number = true); if (kind == "custom") Switchy("Include two breaks", "Splits the exam into three sections", breaks) { breaks = it }
        Muted(if (n >= p.count) "$n questions match." else if (n == 0) "No questions match." else "Only $n questions match, so the exam will have $n and less time.", style = MaterialTheme.typography.bodySmall)
        Primary("Start exam", Modifier.fillMaxWidth(), n > 0) { scope.launch { app.exams.start(ExamSpec(when (kind) { "domain" -> "${DOMAIN_NAMES[p.domains.first()]} exam"; "difficulty" -> "${p.difficulties.first().label} exam"; else -> "Custom exam" }, p, m?.takeIf { it > 0 } ?: auto, breaks))?.let { nav.swap("exam/$it") } } } } } }
}

data class RunState(val x: ExamState? = null, val pos: Int = 0, val used: Long = 0, val grid: Boolean = false, val review: Boolean = false, val gone: Boolean = false, val submitted: Boolean = false, val breakLeft: Long = 0)
class ExamVm(private val a: AppContainer, private val id: Long) : ViewModel() {
    val state = MutableStateFlow(RunState()); private var last = 0L; private var active = false; private var enter = 0L
    init { viewModelScope.launch { val x = a.exams.load(id); if (x == null || x.session.state != "ACTIVE") state.update { it.copy(gone = x == null, submitted = x != null) } else { val first = x.items.indexOfFirst { it.section == x.session.section }; state.value = RunState(x, maxOf(x.session.position, first).coerceIn(x.items.indices), x.session.usedMs); loop() } } }
    private suspend fun loop() { var n = 0; while (true) { delay(500); val s = state.value; val x = s.x ?: return; if (s.submitted) return; val now = android.os.SystemClock.elapsedRealtime()
        if (x.session.onBreakSince != null) { last = 0; val left = Blueprint2026.BREAK_MINUTES * 60_000L - (System.currentTimeMillis() - x.session.onBreakSince); state.update { it.copy(breakLeft = left.coerceAtLeast(0)) }; if (left <= 0 && active) endBreak() }
        else if (active) { if (last > 0) { val u = s.used + (now - last); state.update { it.copy(used = u) }; if (u >= x.session.limitMs) { submit(); return } ; if (++n % 6 == 0) a.exams.tick(id, u, s.pos) }; last = now } else last = 0 } }
    /** The clock runs only while the exam is on the screen. */
    fun visible(on: Boolean) { if (!on) { leave(); val s = state.value; if (s.x != null && !s.submitted) a.scope.launch { a.exams.tick(id, s.used, s.pos) } } else enter = android.os.SystemClock.elapsedRealtime(); active = on; last = 0 }
    private fun put(i: Int, f: (ExamQuestion) -> ExamQuestion) { val x = state.value.x ?: return; val q = f(x.items[i]); if (q == x.items[i]) return; state.update { it.copy(x = x.copy(items = x.items.toMutableList().also { l -> l[i] = q })) }; a.scope.launch { a.exams.save(q) } }
    fun answer(r: String?) { val i = state.value.pos; put(i) { it.copy(response = r, changes = it.changes + if (it.response != null && r != null && it.response != r && ordinary(it)) 1 else 0) } }
    /** Building up an answer with several parts is not a change of mind. */
    private fun ordinary(q: ExamQuestion) = state.value.x?.questions?.get(q.questionId)?.format?.let { it == Format.SINGLE || it == Format.POINT } ?: false
    fun flag() = put(state.value.pos) { it.copy(flagged = !it.flagged) }
    private fun leave() { val t = android.os.SystemClock.elapsedRealtime(); val d = if (enter > 0) t - enter else 0; enter = t; if (d > 0 && state.value.x?.session?.onBreakSince == null) put(state.value.pos) { it.copy(ms = it.ms + d) } }
    fun open(i: Int) { val x = state.value.x ?: return; if (i !in x.items.indices || x.items[i].section != x.session.section) return; leave(); state.update { it.copy(pos = i, grid = false, review = false) }; a.scope.launch { a.exams.tick(id, state.value.used, i) } }
    fun next() { val s = state.value; val x = s.x ?: return; if (s.pos + 1 < x.items.size && x.items[s.pos + 1].section == x.session.section) open(s.pos + 1) else { leave(); state.update { it.copy(review = true) } } }
    fun grid(on: Boolean) = state.update { it.copy(grid = on) }; fun review(on: Boolean) = state.update { it.copy(review = on, grid = false) }
    fun startBreak() { val x = state.value.x ?: return; viewModelScope.launch { leave(); a.exams.tick(id, state.value.used, state.value.pos); val s = a.exams.startBreak(x.session.copy(usedMs = state.value.used)); val first = x.items.indexOfFirst { it.section == s.section }; state.update { it.copy(x = it.x!!.copy(session = s), pos = first, review = false, grid = false, breakLeft = Blueprint2026.BREAK_MINUTES * 60_000L) } } }
    fun endBreak() { val x = state.value.x ?: return; if (x.session.onBreakSince == null) return; viewModelScope.launch { val s = a.exams.endBreak(x.session.copy(usedMs = state.value.used, position = state.value.pos)); enter = android.os.SystemClock.elapsedRealtime(); last = 0; state.update { it.copy(x = it.x!!.copy(session = s)) } } }
    fun submit() { if (state.value.submitted) return; leave(); state.update { it.copy(submitted = true) }; a.scope.launch { val x = state.value.x ?: return@launch; x.items.forEach { a.exams.save(it) }; a.exams.submit(id, minOf(state.value.used, x.session.limitMs)); saved.value = true } }
    val saved = MutableStateFlow(false)
}
@Composable fun ExamRunScreen(id: Long) { val v = vm("exam$id") { ExamVm(it, id) }; val s by v.state.state(RunState()); val saved by v.saved.state(false); val nav = LocalNav.current; val app = LocalApp.current; val prefs by app.settings.flow.state(Prefs()); var leave by remember { mutableStateOf(false) }; var sure by remember { mutableStateOf(false) }
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current; DisposableEffect(life) { val o = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) v.visible(true) else if (e == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) v.visible(false) }; life.lifecycle.addObserver(o); onDispose { v.visible(false); life.lifecycle.removeObserver(o) } }
    // Exam-day view: the phone's bars are hidden while the paper is open. A swipe from the edge brings them back.
    val view = androidx.compose.ui.platform.LocalView.current; DisposableEffect(view) { var c = view.context; while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        val bars = (c as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        bars?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; bars?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars()); onDispose { bars?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) } }
    TimeTracker("EXAM"); LaunchedEffect(saved, s.submitted, s.x) { if (saved || (s.submitted && s.x == null)) nav.swap("result/$id") }
    BackHandler { if (s.grid) v.grid(false) else if (s.review) v.review(false) else leave = true }
    if (leave) Ask("Pause this exam?", "Your answers are saved and the clock stops. You can continue from the Mock exam screen.", "Pause and leave", "Keep going", onNo = { leave = false }) { leave = false; nav.back() }
    val x = s.x
    if (x == null || s.submitted) { Box(Modifier.fillMaxSize(), Alignment.Center) { if (s.gone) Empty("Exam not found", "It may have been deleted.", "Back") { nav.back() } else Waiting(if (s.submitted) "Marking your exam" else "Loading") }; return }
    if (x.session.onBreakSince != null) { BreakScreen(s, v); return }
    val sec = x.items.withIndex().filter { it.value.section == x.session.section }; val un = sec.count { x.questions[it.value.questionId]?.let { q -> !Scoring.answered(q, it.value.response) } ?: false }; val lastSec = x.session.section == x.sections - 1
    if (sure) Ask(if (lastSec) "Submit the exam?" else "End this section?", (if (un > 0) "${plural(un, "question")} in this section ${if (un == 1) "has" else "have"} no complete answer. " else "") + if (lastSec) "You can't change answers after you submit." else "You can't come back to this section after the break starts.", if (lastSec) "Submit" else "End section and take a break", "Go back", onNo = { sure = false }) { sure = false; if (lastSec) v.submit() else v.startBreak() }
    val left = x.session.limitMs - s.used
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal), topBar = { Column(Modifier.background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { IconButton({ leave = true }) { Ico(R.drawable.i_x, "Pause and leave") }; Column(Modifier.weight(1f)) { Text("Question ${s.pos + 1} of ${x.items.size}", style = MaterialTheme.typography.titleMedium); if (x.sections > 1) Muted("Section ${x.session.section + 1} of ${x.sections}", style = MaterialTheme.typography.labelMedium) }
            Row(Modifier.clip(MaterialTheme.shapes.small).background(if (left < 10 * 60_000 && left < x.session.limitMs / 4) ink.badSoft else MaterialTheme.colorScheme.surfaceContainerHighest).padding(10.dp, 7.dp).semantics { contentDescription = "Time left ${clock(left)}" }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { Ico(R.drawable.i_timer, size = 16.dp); Text(clock(left), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")) }
            IconButton({ v.grid(!s.grid) }, Modifier.testTag("grid")) { Ico(R.drawable.i_grid_3x3, "All questions") } }
        PathBar((s.pos + 1f) / x.items.size, (1 until x.sections).map { k -> x.items.count { it.section < k }.toFloat() / x.items.size }) } },
        bottomBar = { Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 3.dp) { Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp, 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            if (s.grid || s.review) { Second("Back to questions", Modifier.weight(1f)) { v.review(false); v.grid(false) }; Primary(if (lastSec) "Submit exam" else "Take break", Modifier.weight(1f).testTag("submit"), icon = if (lastSec) null else R.drawable.i_coffee) { sure = true } }
            else { Second("Previous", enabled = sec.first().index < s.pos) { v.open(s.pos - 1) }; val f = x.items[s.pos].flagged; FilterChip(f, { v.flag() }, { Text(if (f) "Marked" else "Mark") }, Modifier.weight(1f).testTag("flag"), leadingIcon = { Ico(R.drawable.i_flag, size = 16.dp) }, shape = MaterialTheme.shapes.small, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ink.warnSoft, selectedLabelColor = ink.warn, selectedLeadingIconColor = ink.warn)); Primary(if (s.pos == sec.last().index) "Review" else "Next", Modifier.testTag("next")) { v.next() } } } } }) { p ->
        if (s.grid || s.review) Grid(Modifier.padding(p), s, x, un) { v.open(it) }
        else { val it0 = x.items[s.pos]; val q = x.questions[it0.questionId]; key(s.pos) { LazyColumn(Modifier.fillMaxSize().padding(p).imePadding().testTag("list"), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp)) { item { if (q == null) Notice("This question is no longer in the bank. It will count as not answered.") else QuestionView(q, it0.response, x.session.seed, prefs.shuffle, false, q.caseId?.let { c -> x.cases[c] }) { r -> v.answer(r) } } } } }
    }
}
@Composable private fun Grid(m: Modifier, s: RunState, x: ExamState, un: Int, open: (Int) -> Unit) = Column(m.fillMaxSize().padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp)) {
    val sec = x.items.withIndex().filter { it.value.section == x.session.section }; val fl = sec.count { it.value.flagged }
    Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(4.dp)) { Text(if (s.review) "Review this section" else "All questions in this section", style = MaterialTheme.typography.titleLarge); Muted("${sec.size - un} answered, $un not answered, $fl marked. Tap a number to open it.") }
    Key(listOf("Answered" to MaterialTheme.colorScheme.primary, "Not answered" to MaterialTheme.colorScheme.outlineVariant, "Marked" to ink.gold))
    LazyVerticalGrid(GridCells.Adaptive(52.dp), Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(sec) { (i, q) -> val a = x.questions[q.questionId]?.let { Scoring.answered(it, q.response) } ?: false; val sh = MaterialTheme.shapes.small
        Box(Modifier.height(48.dp).clip(sh).background(if (a) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest).border(if (q.flagged) 2.5.dp else 1.dp, if (q.flagged) ink.gold else ink.line, sh).clickable { open(i) }.semantics { contentDescription = "Question ${i + 1}, ${if (a) "answered" else "not answered"}${if (q.flagged) ", marked" else ""}" }, Alignment.Center) { Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = if (a) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) } } }
}
@Composable private fun BreakScreen(s: RunState, v: ExamVm) = Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
    Ico(R.drawable.i_coffee, size = 36.dp, tint = ink.gold); Text("Break", style = MaterialTheme.typography.headlineMedium); Text(clock(s.breakLeft), style = MaterialTheme.typography.displaySmall); Muted("The exam clock is stopped. The next section starts when the 10 minutes end, or when you are ready.", align = TextAlign.Center); Primary("Start the next section", Modifier.testTag("endbreak")) { v.endBreak() } }

@Composable fun ResultScreen(id: Long) { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); var r by remember { mutableStateOf<ExamReport?>(null) }; var filter by remember { mutableStateOf("Incorrect") }; var stems by remember { mutableStateOf<Map<String, String>>(emptyMap()) }; var wait by remember { mutableStateOf(true) }
    LaunchedEffect(id) { r = app.exams.report(id); wait = false; r?.let { x -> stems = app.questions.get(x.rows.map { it.questionId }).associate { it.id to it.stem } } }
    val x = r; Screen("Exam result") { if (x == null) { item { if (wait) Waiting() else Empty("No result", "This exam has no saved result.") }; return@Screen }
        val res = x.result; val acc = res.correct.toDouble() / res.total; val un = res.total - res.answered
        item { Panel(gap = 10.dp) { Text(x.session.title, style = MaterialTheme.typography.titleMedium); Box(Modifier.fillMaxWidth(), Alignment.Center) { Gauge(acc, "correct", Modifier.fillMaxWidth(0.72f)) }; Row(Modifier.fillMaxWidth()) { listOf("Correct" to res.correct, "Incorrect" to res.answered - res.correct, "Unanswered" to un).forEach { (n, c) -> Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text("$c", style = MaterialTheme.typography.headlineSmall); Muted(n, style = MaterialTheme.typography.labelMedium) } } }; Muted("This is your practice accuracy. It is not a PMI score, and PMI does not publish a pass mark. " + Scoring.PRACTICE_RULE.substringBefore(" This is"), style = MaterialTheme.typography.bodySmall) } }
        item { Panel(gap = 12.dp) { Text("By domain", style = MaterialTheme.typography.titleMedium); x.domains.forEach { d -> HBar(DOMAIN_NAMES[d.key]!!, d.accuracy, "${d.correct} of ${d.attempts}", domainColor(d.key)) }; Line(); Text("By approach", style = MaterialTheme.typography.titleMedium); x.approaches.forEach { d -> HBar(Approach.valueOf(d.key).label, d.accuracy, "${d.correct} of ${d.attempts}") } } }
        item { Panel(gap = 6.dp) { Text("Time and changes", style = MaterialTheme.typography.titleMedium); val avg = if (res.answered == 0) 0L else x.rows.sumOf { it.ms } / res.total
            listOf("Time used" to "${span(res.usedMs)} of ${span(res.limitMs)}", "Average for each question" to clock(avg), "Longest" to (x.slowest?.let { "${clock(it.ms)} (question ${it.position + 1})" } ?: "None"), "Fastest answer" to (x.fastest?.let { "${clock(it.ms)} (question ${it.position + 1})" } ?: "None"), "Marked for review" to "${res.flagged}", "Answers changed" to "${res.changed}").forEach { (a, b) -> Row(Modifier.fillMaxWidth()) { Muted(a, Modifier.weight(1f)); Text(b, style = MaterialTheme.typography.titleSmall) } } } }
        if (x.gaps.isNotEmpty()) { item { Head("Revise these next") }; item { Panel(gap = 2.dp) { x.gaps.forEachIndexed { i, g -> if (i > 0) Line(); Item(Blueprint2026.task(g.key)!!.title, "${g.correct} of ${g.attempts} correct", R.drawable.i_book_open, domainColor(g.key)) { nav.go("lesson/${g.key}") } } } }
            item { Primary("Practise these topics", Modifier.fillMaxWidth()) { scope.launch { if (Launcher(app).start("After your exam", Pick(20, Mode.MIXED, tasks = x.gaps.map { it.key }.toSet()))) nav.go("practice/run") } } } }
        item { Head("Go through the questions") }
        item { @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Incorrect", "Unanswered", "Marked", "All").forEach { Chip(it, filter == it) { filter = it } } } }
        val rows = x.rows.filter { when (filter) { "Incorrect" -> it.correct != true && !it.response.isNullOrBlank(); "Unanswered" -> it.response.isNullOrBlank(); "Marked" -> it.flagged; else -> true } }
        if (rows.isEmpty()) item { Muted("None in this exam.") }
        items(rows.size, { rows[it].position }) { i -> val q = rows[i]; Panel(onClick = { nav.go("exam-question/$id/${q.position}") }, pad = 12.dp) { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Letter("${q.position + 1}", if (q.correct == true) ink.goodSoft else ink.badSoft, if (q.correct == true) ink.good else ink.bad); Text(stems[q.questionId] ?: "", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } } }
    }
}
@Composable fun ExamQuestionScreen(id: Long, start: Int) { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val prefs by app.settings.flow.state(Prefs()); var x by remember { mutableStateOf<ExamState?>(null) }; var i by remember { mutableIntStateOf(start) }; LaunchedEffect(id) { x = app.exams.load(id) }
    val s = x; val e = s?.items?.getOrNull(i); val q = e?.let { s.questions[it.questionId] }; val m by remember(q?.id) { app.db.practice().watchMistake(q?.id ?: "") }.state(null)
    Screen("Question ${i + 1}", bottom = { if (s != null) Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 3.dp) { Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 10.dp), Arrangement.spacedBy(10.dp)) { Second("Previous", Modifier.weight(1f), i > 0) { i-- }; Primary("Next", Modifier.weight(1f), i < s.items.lastIndex) { i++ } } } }) { if (s == null || e == null) item { Waiting() } else if (q == null) item { Notice("This question is no longer in the bank.") } else { item(key = "s$i") { Notice(if (e.correct == true) "Correct" else if (e.response.isNullOrBlank()) "Not answered" else "Not correct", if (e.correct == true) ink.goodSoft else ink.badSoft, if (e.correct == true) R.drawable.i_check else R.drawable.i_x) }
        item(key = "q$i") { QuestionView(q, e.response, s.session.seed, prefs.shuffle, true, q.caseId?.let { c -> s.cases[c] }) {} }
        item(key = "x$i") { Explanation(q, m?.bookmarked == true, m?.difficult == true, { scope.launch { app.questions.mark(q.id, m?.bookmarked != true) } }, { scope.launch { app.questions.mark(q.id, difficult = m?.difficult != true) } }, { nav.go("lesson/${q.task}") }, { nav.go("tutor?q=" + android.net.Uri.encode("Explain " + q.concept.lowercase())) }) } } }
}
