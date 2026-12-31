package com.pmpmastery.ai.feature_academy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.Launcher
import com.pmpmastery.ai.feature_question_bank.TimeTracker
import com.pmpmastery.engine.*
import kotlinx.coroutines.launch

@Composable fun LearnScreen() { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val o = app.db.outline(); val doms by remember { o.watchDomains(Blueprint2026.VERSION) }.state(emptyList()); val tasks by remember { o.watchTasks() }.state(emptyList()); val pr by remember { app.db.content().watchProgress() }.state(emptyList()); var open by remember { mutableStateOf<String?>(null) }; val done = pr.filter { it.completedAt != null }.map { it.task }.toSet()
    Screen("Learn", root = true) {
        item { Panel(gap = 6.dp) { Text("${done.size} of ${tasks.size.coerceAtLeast(26)} lessons finished", style = MaterialTheme.typography.titleMedium); PathBar(done.size / 26f); Muted("One lesson for each task in PMI's 2026 exam outline.", style = MaterialTheme.typography.bodySmall) } }
        doms.forEach { d -> val l = tasks.filter { it.domainId == d.id }; val n = l.count { it.code in done }; item(key = d.id) { Panel(gap = 4.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(d.name, style = MaterialTheme.typography.titleLarge); Muted("${d.weight}% of the exam. $n of ${l.size} finished.", style = MaterialTheme.typography.bodySmall) }; TextButton({ open = if (open == d.id) null else d.id }) { Text("About") } }; if (open == d.id) Muted(when (d.code) { "P" -> "How you lead a team, bring stakeholders with you, and handle conflict, knowledge and communication."; "R" -> "How you plan and deliver: scope, schedule, money, quality, resources, procurement, value and closure."; else -> "How the project fits the organisation and the outside world: governance, compliance, change, risk and improvement." })
            l.forEach { t -> Line(); Item("${t.number}. ${t.title}", if (t.code in done) "Finished" else if (pr.any { it.task == t.code }) "Started" else null, if (t.code in done) R.drawable.i_check else R.drawable.i_book_open, if (t.code in done) ink.good else domainColor(t.code), maxLines = 3) { nav.go("lesson/${t.code}") } }
            Line(); Item("Test yourself on ${d.name}", "20 questions, no time limit", R.drawable.i_list_checks) { scope.launch { if (Launcher(app).start(d.name, Pick(20, domains = setOf(d.code)))) nav.go("practice/run") } } } } }
        item { Head("Revision tools") }; item { Panel(gap = 2.dp) { Item("Flashcards", "Terms, formulas and ideas", R.drawable.i_layers) { nav.go("cards") }; Line(); Item("Formula lab", "Calculator and drills", R.drawable.i_calculator) { nav.go("formulas") }; Line(); Item("Scenarios", "Practise decisions", R.drawable.i_compass) { nav.go("scenarios") }; Line(); Item("Study plan", "Your days until the exam", R.drawable.i_calendar_days) { nav.go("planner") } } }
    }
}
@Composable fun LessonScreen(code: String) { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val c = app.db.content(); var sec by remember { mutableStateOf<List<LessonSection>>(emptyList()) }; var obj by remember { mutableStateOf<List<LearningObjective>>(emptyList()) }; var terms by remember { mutableStateOf<List<ReferenceNote>>(emptyList()) }; val tasks by remember { app.db.outline().watchTasks() }.state(emptyList()); val pr by remember { c.watchProgress() }.state(emptyList()); val marks by remember { app.db.misc().watchBookmarks() }.state(emptyList()); var note by remember { mutableStateOf(false) }; var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(code) { sec = c.sectionsOf(code); obj = app.db.outline().objectivesOf(code); terms = c.allNotes().filter { it.task == code && it.kind == "GLOSSARY" }; n = app.questions.available(Pick(1, tasks = setOf(code))); val p = c.progress().firstOrNull { it.task == code }; c.progress(StudyProgress(code, 0, p?.completedAt, System.currentTimeMillis())) }
    TimeTracker("LESSON"); val t = tasks.firstOrNull { it.code == code }; val title = t?.title ?: ""; val done = pr.firstOrNull { it.task == code }?.completedAt != null; val saved = marks.any { it.kind == "LESSON" && it.ref == code }; val at = tasks.indexOfFirst { it.code == code }
    if (note) NoteDialog("LESSON", code, title) { note = false }
    Screen(DOMAIN_NAMES[domainOf(code)] ?: "Lesson", actions = { IconButton({ note = true }) { Ico(R.drawable.i_notebook_pen, "Write a note") }; IconButton({ scope.launch { val b = Bookmark("LESSON", code, title, System.currentTimeMillis()); if (saved) app.db.misc().unbookmark(marks.first { it.kind == "LESSON" && it.ref == code }) else app.db.misc().bookmark(b) } }) { Ico(R.drawable.i_bookmark, if (saved) "Remove bookmark" else "Bookmark this lesson", tint = if (saved) ink.gold else LocalContentColor.current) } }) {
        item { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Muted("Task ${t?.number ?: ""}", style = MaterialTheme.typography.labelLarge); Text(title, style = MaterialTheme.typography.headlineMedium) } }
        sec.filter { it.kind == "INTRO" }.forEach { s -> item(key = s.id) { Reading(s.body) } }
        if (obj.isNotEmpty()) item { Panel { Text("You will learn to", style = MaterialTheme.typography.titleSmall); obj.forEach { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Ico(R.drawable.i_check, size = 16.dp, tint = ink.gold, modifier = Modifier.padding(top = 3.dp)); Text(it.text, style = MaterialTheme.typography.bodyMedium) } } } }
        sec.filter { it.kind == "EXPLAIN" }.forEach { s -> item(key = s.id) { Reading(s.body) } }
        if (terms.isNotEmpty()) item { Panel { Text("Key terms", style = MaterialTheme.typography.titleMedium); terms.forEach { Text(rich("**${it.title}.** ${it.body}"), style = MaterialTheme.typography.bodyMedium) } } }
        item { Panel(gap = 14.dp) { Text("The same task, three approaches", style = MaterialTheme.typography.titleMedium); listOf("PREDICTIVE", "AGILE", "HYBRID").forEach { k -> sec.filter { it.kind == k }.forEach { s -> Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(Approach.valueOf(k).label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary); Text(s.body, style = MaterialTheme.typography.bodyMedium) } } } } }
        sec.filter { it.kind == "EXAMPLE" }.forEach { s -> item(key = s.id) { Panel(color = ink.blueSoft, border = false) { Text(s.heading, style = MaterialTheme.typography.titleMedium); Reading(s.body) } } }
        val traps = sec.filter { it.kind == "TRAP" }; if (traps.isNotEmpty()) item { Panel(color = ink.warnSoft, border = false) { Text("Exam traps", style = MaterialTheme.typography.titleMedium); traps.forEach { Text("• " + it.body, style = MaterialTheme.typography.bodyLarge) } } }
        sec.filter { it.kind == "SUMMARY" }.forEach { s -> item(key = s.id) { Panel(color = ink.goldSoft, border = false) { Text("Summary", style = MaterialTheme.typography.titleMedium); Reading(s.body) } } }
        item { Panel(gap = 2.dp) { Item("Revision questions", "$n in the bank on this task", R.drawable.i_square_pen) { scope.launch { if (Launcher(app).start(title, Pick(8, tasks = setOf(code)), "QUESTIONS", code)) nav.go("practice/run") } }; Line(); Item("Flashcards for this task", null, R.drawable.i_layers) { nav.go("cards/run/TASK:$code") }; Line(); Item("Ask the tutor about this", null, R.drawable.i_message_circle) { nav.go("tutor?q=" + android.net.Uri.encode(title)) } } }
        item { if (done) Second("Mark as not finished", Modifier.fillMaxWidth()) { scope.launch { c.progress(StudyProgress(code, 0, null, System.currentTimeMillis())) } } else Primary("Mark as finished", Modifier.fillMaxWidth().testTag("finish")) { scope.launch { c.progress(StudyProgress(code, 0, System.currentTimeMillis(), System.currentTimeMillis())); app.study.finished(StudyKind.LESSON, code) } } }
        tasks.getOrNull(at + 1)?.takeIf { at >= 0 }?.let { x -> item { Item("Next: ${x.title}", DOMAIN_NAMES[domainOf(x.code)]) { nav.swap("lesson/${x.code}") } } }
    }
}
@Composable fun NoteDialog(kind: String, ref: String, title: String, old: PersonalNote? = null, close: () -> Unit) { val app = LocalApp.current; val scope = rememberCoroutineScope(); var t by remember { mutableStateOf(old?.text.orEmpty()) }
    AlertDialog(close, { TextButton({ scope.launch { app.db.misc().note(PersonalNote(old?.id ?: 0, kind, ref, title, t.trim(), System.currentTimeMillis())); close() } }, enabled = t.isNotBlank()) { Text("Save note") } }, dismissButton = { TextButton(close) { Text("Cancel") } }, title = { Text(if (old == null) "New note" else "Edit note", style = MaterialTheme.typography.titleLarge) }, text = { Entry(t, { t = it }, title.ifBlank { "Your note" }, lines = 5) }) }
