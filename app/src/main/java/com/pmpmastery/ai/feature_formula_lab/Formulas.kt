package com.pmpmastery.ai.feature_formula_lab

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.QuestionView
import com.pmpmastery.ai.feature_question_bank.TimeTracker
import com.pmpmastery.engine.*
import com.pmpmastery.engine.Formulas as F
import kotlinx.coroutines.launch

@Composable fun FormulasScreen() { val nav = LocalNav.current; Screen("Formula lab") {
    item { Panel(gap = 2.dp) { Item("Mixed drill", "New numbers every time", R.drawable.i_play) { nav.go("formulas/drill") }; Line(); Item("Critical path tool", "Enter activities and see ES, EF, LS, LF and float", R.drawable.i_trending_up) { nav.go("formulas/cpm") } } }
    F.all.groupBy { it.group }.forEach { (g, l) -> item { Head(g) }; item { Panel(gap = 2.dp) { l.forEachIndexed { i, f -> if (i > 0) Line(); Item(f.name, f.formula) { nav.go("formula/${f.id}") } } } } } } }
@Composable fun FormulaScreen(id: String) { val f = F.all.firstOrNull { it.id == id }; val nav = LocalNav.current; TimeTracker("FORMULA"); if (f == null) { Screen("Formula") { item { Empty("Formula not found", "Go back and choose another.") } }; return }
    val v = remember { mutableStateMapOf<String, String>().apply { f.fields.forEach { put(it.key, F.f(it.example).replace(",", "")) } } }; val got = f.run(f.fields.mapNotNull { x -> Scoring.number(v[x.key].orEmpty())?.let { x.key to it } }.toMap())
    Screen(f.name) { item { Panel(color = ink.goldSoft, border = false) { Text(f.formula, style = MaterialTheme.typography.headlineSmall); Text(f.explain, style = MaterialTheme.typography.bodyLarge) } }
        item { Panel { Text("What the letters mean", style = MaterialTheme.typography.titleMedium); f.vars.forEach { Text(rich("**${it.first}:** ${it.second}"), style = MaterialTheme.typography.bodyMedium) } } }
        item { Panel(gap = 10.dp) { Text("Calculator", style = MaterialTheme.typography.titleMedium); f.fields.forEach { x -> Entry(v[x.key].orEmpty(), { v[x.key] = it }, x.label, number = true, error = v[x.key]?.takeIf { it.isNotBlank() && Scoring.number(it) == null }?.let { "Type a number" }) }
            got.fold({ c -> Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small).padding(12.dp), Arrangement.spacedBy(4.dp)) { c.steps.forEachIndexed { i, s -> Text(s, style = MaterialTheme.typography.bodyLarge, fontWeight = if (i == c.steps.lastIndex) FontWeight.SemiBold else null) }; Spacer(Modifier.height(4.dp)); Text(c.meaning, style = MaterialTheme.typography.bodyMedium) } }, { Notice(it.message ?: "Check the numbers") }) } }
        item { Panel { Text("Worked example", style = MaterialTheme.typography.titleMedium); Muted(f.fields.joinToString(", ") { "${it.label}: ${F.f(it.example)}" }); f.worked.steps.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }; Text(f.worked.meaning) } }
        item { Panel { Text("How to read it", style = MaterialTheme.typography.titleMedium); Text(f.interpret) } }
        item { Panel(color = ink.warnSoft, border = false) { Text("Common mistakes", style = MaterialTheme.typography.titleMedium); f.mistakes.forEach { Text("• $it") } } }
        item { Primary("Practise this formula", Modifier.fillMaxWidth().testTag("drill")) { nav.go("formulas/drill?id=${f.id}") } } } }
/** Endless practice with new numbers. Drills are not part of the question bank and are not counted in it. */
@Composable fun DrillScreen(id: String?) { val app = LocalApp.current; val scope = rememberCoroutineScope(); val nav = LocalNav.current; val list = remember(id) { id?.let { x -> F.all.filter { it.id == x } }?.ifEmpty { null } ?: F.all }; var seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }; val f = remember(seed) { list[((seed ushr 8) % list.size).toInt().let { if (it < 0) it + list.size else it }] }; val q = remember(seed) { F.drill(f, seed) }; var r by remember(seed) { mutableStateOf<String?>(null) }; var show by remember(seed) { mutableStateOf(false) }; var n by rememberSaveable { mutableIntStateOf(0) }; var ok by rememberSaveable { mutableIntStateOf(0) }; TimeTracker("FORMULA")
    Screen("Formula drill", bottom = { Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 3.dp) { Box(Modifier.navigationBarsPadding().padding(16.dp, 10.dp)) { if (!show) Primary("Check answer", Modifier.fillMaxWidth().testTag("check"), r != null) { show = true; n++; if (Scoring.isCorrect(q, r)) ok++; if (n == 6) scope.launch { app.study.finished(StudyKind.FORMULA, "MIX") } } else Primary("Next drill", Modifier.fillMaxWidth()) { seed = System.nanoTime() } } } }) {
        item { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Muted(f.name, style = MaterialTheme.typography.labelLarge); Muted("$ok of $n right", style = MaterialTheme.typography.labelLarge) } }; item(key = seed) { QuestionView(q, r, seed, true, show) { r = it } }
        if (show) item { Panel { Text(f.formula, style = MaterialTheme.typography.titleMedium); Text(q.options.first { it.correct }.why); Text(q.explanation.substringAfter(". ")); TextButton({ nav.go("formula/${f.id}") }, contentPadding = PaddingValues(0.dp)) { Text("Open the full explanation") } } } } }
@Composable fun CpmScreen() { val nav = LocalNav.current; var rows by remember { mutableStateOf(listOf(Triple("A", "4", ""), Triple("B", "6", "A"), Triple("C", "3", "A"), Triple("D", "5", "B, C"), Triple("E", "9", "C"))) }; TimeTracker("FORMULA")
    val net = runCatching { Cpm.solve(rows.filter { it.first.isNotBlank() }.map { (n, d, a) -> Activity(n.trim(), Scoring.number(d) ?: throw IllegalArgumentException("Enter a duration for ${n.ifBlank { "each activity" }}"), a.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }) }) }
    fun set(i: Int, t: Triple<String, String, String>) { rows = rows.toMutableList().also { it[i] = t } }
    Screen("Critical path tool") { item { Panel(gap = 8.dp) { Text("Activities", style = MaterialTheme.typography.titleMedium); Muted("Name, duration, and what it follows. Separate several with commas.", style = MaterialTheme.typography.bodySmall)
        rows.forEachIndexed { i, t -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { Entry(t.first, { set(i, t.copy(first = it.take(8))) }, "Name", Modifier.weight(1f)); Entry(t.second, { set(i, t.copy(second = it)) }, "Days", Modifier.weight(1f), number = true); Entry(t.third, { set(i, t.copy(third = it)) }, "After", Modifier.weight(1.2f)); IconButton({ rows = rows.filterIndexed { j, _ -> j != i } }, Modifier.size(36.dp)) { Ico(R.drawable.i_x, "Remove ${t.first}", 18.dp) } } }
        Second("Add an activity", icon = R.drawable.i_plus) { rows = rows + Triple(('A' + rows.size).takeIf { it <= 'Z' }?.toString() ?: "", "1", "") } } }
        item { net.fold({ n -> Panel(gap = 12.dp) { Text("${F.f(n.duration)} days", style = MaterialTheme.typography.headlineSmall); Text((if (n.critical.size > 1) "Critical paths: " else "Critical path: ") + n.critical.joinToString("; ") { it.joinToString(" → ") }, style = MaterialTheme.typography.titleMedium); Column(Modifier.horizontalScroll(rememberScrollState())) { (listOf(listOf("Activity", "ES", "EF", "LS", "LF", "Total float", "Free float")) + n.nodes.map { x -> listOf(x.id) + listOf(x.es, x.ef, x.ls, x.lf, x.total, x.free).map { F.f(it) } }).forEachIndexed { i, r -> val crit = i > 0 && n.nodes[i - 1].total < 1e-9; Row(Modifier.background(if (i == 0) MaterialTheme.colorScheme.surfaceContainerHigh else if (crit) ink.goldSoft else MaterialTheme.colorScheme.surfaceContainerLowest).padding(vertical = 9.dp)) { r.forEachIndexed { j, c -> Text(c, Modifier.width(if (j == 0) 84.dp else if (j > 4) 82.dp else 48.dp).padding(horizontal = 6.dp), style = if (i == 0) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (crit) FontWeight.SemiBold else null) } } } }; Muted("Shaded rows are critical: they have no float. Day 0 is the start.", style = MaterialTheme.typography.bodySmall) } }, { Notice(it.message ?: "Check the activities") }) }
        item { Second("How the critical path works", Modifier.fillMaxWidth()) { nav.go("tutor?q=" + android.net.Uri.encode("Explain the critical path method")) } } } }
