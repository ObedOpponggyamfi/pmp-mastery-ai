package com.pmpmastery.ai.feature_scenarios

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.database.CaseRow
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.*
import com.pmpmastery.engine.*
import kotlinx.coroutines.launch

@Composable fun ScenariosScreen() { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); var cases by remember { mutableStateOf<List<CaseRow>>(emptyList()) }; var refs by remember { mutableStateOf<List<QRef>>(emptyList()) }; LaunchedEffect(Unit) { cases = app.db.questions().cases(); refs = app.questions.refs() }
    val sit = refs.filter { it.category == Category.SITUATIONAL && it.caseId == null }
    Screen("Scenarios") { item { Muted("Read a situation, decide what you would do, then compare your thinking with the reasoning. You can write your own answer before you see the options.") }
        item { Head("Choose a setting") }; item { Panel(gap = 2.dp) { Item("Any setting", null, R.drawable.i_shuffle, trailing = "${sit.size}") { nav.go("scenario/ANY") }; Environment.entries.forEach { e -> Line(); Item(e.label, null, if (e == Environment.MINING) R.drawable.i_pickaxe else null, trailing = "${sit.count { it.environment == e }}") { nav.go("scenario/${e.name}") } } } }
        item { Head("Case studies") }; item { Panel(gap = 2.dp) { cases.forEachIndexed { i, c -> val l = refs.filter { it.caseId == c.id }; if (i > 0) Line(); Item(c.title, "${plural(l.size, "question")}, ${l.count { it.attempts > 0 }} answered", R.drawable.i_file_text) { scope.launch { if (Launcher(app).start(c.title, l.map { it.id }.sorted())) nav.go("practice/run") } } } } } } }
@Composable fun ScenarioScreen(env: String) { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val prefs by app.settings.flow.state(com.pmpmastery.ai.core.data.Prefs()); var q by remember { mutableStateOf<Question?>(null) }; var step by remember { mutableIntStateOf(0) }; var mine by remember { mutableStateOf("") }; var r by remember { mutableStateOf<String?>(null) }; var seen by remember { mutableStateOf(emptySet<String>()) }; var none by remember { mutableStateOf(false) }; var t0 by remember { mutableLongStateOf(0) }; var follow by remember { mutableStateOf(false) }; TimeTracker("SCENARIO")
    suspend fun load(task: String?) { val all = app.questions.refs().filter { it.category == Category.SITUATIONAL && it.caseId == null && it.id !in seen }; val e = all.filter { env == "ANY" || it.environment.name == env }; val s = Selector(); follow = false
        val c = (if (task != null) all.filter { it.task == task }.also { follow = it.isNotEmpty() } else emptyList()).ifEmpty { e }.maxByOrNull { s.priority(it, Pick(1)) }; if (c == null) { none = true; q = null; return }; q = app.questions.get(c.id); seen = seen + c.id; step = 0; mine = ""; r = null; t0 = System.currentTimeMillis() }
    LaunchedEffect(env) { load(null) }; val x = q
    Screen(if (env == "ANY") "Scenario" else enumOf<Environment>(env)?.label ?: "Scenario", bottom = { if (x != null) Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 3.dp) { Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 10.dp), Arrangement.spacedBy(10.dp)) { when (step) { 0 -> Primary(if (mine.isBlank()) "Show me the options" else "Compare with the options", Modifier.weight(1f).testTag("options")) { step = 1 }; 1 -> Primary("Show the best answer", Modifier.weight(1f).testTag("reveal"), Scoring.answered(x, r)) { step = 2; val ms = System.currentTimeMillis() - t0; scope.launch { app.questions.record(x, r, ms.coerceAtMost(600_000), null) } }; else -> { Second("New scenario", Modifier.weight(1f)) { scope.launch { load(null) } }; Primary("Follow-up", Modifier.weight(1f)) { scope.launch { load(x.task) } } } } } } }) {
        if (none && x == null) { item { Empty("You have seen every scenario here", "Choose another setting, or come back later to see them again.", "Back") { nav.back() } }; return@Screen }; if (x == null) { item { Waiting() }; return@Screen }
        if (follow) item { Tag("Follow-up on the same exam task", ink.goldSoft) }
        if (step == 0) { item(key = "s") { Reading(x.stem) }; item(key = "m") { Entry(mine, { mine = it }, "What would you do, and why? (optional)", lines = 5) }; item { Muted("Your text stays on this screen only.", style = MaterialTheme.typography.bodySmall) } }
        else { item(key = "o${x.id}") { QuestionView(x, r, t0, prefs.shuffle, step == 2) { r = it } }; if (mine.isNotBlank()) item { Panel(color = ink.blueSoft, border = false) { Text("What you wrote", style = MaterialTheme.typography.titleSmall); Text(mine); if (step == 2) Muted("Compare: did you find the cause first, involve the right people and stay within your authority?") } }
            if (step == 2) item { Panel(gap = 10.dp) { Text("The reasoning", style = MaterialTheme.typography.titleMedium); Text(x.explanation, style = MaterialTheme.typography.bodyLarge); Text(rich("**On a real project:** ${x.example}")); Line(); Muted("Exam task: ${Blueprint2026.task(x.task)?.title}"); TextButton({ nav.go("lesson/${x.task}") }, contentPadding = PaddingValues(0.dp)) { Text("Open the lesson") } } } } } }
