package com.pmpmastery.ai.feature_labs

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.data.ExamSpec
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.engine.*
import kotlinx.coroutines.launch
import kotlin.random.Random

data class Choice2(val score: Int, val effects: Map<String, Int>, val text: String, val feedback: String)
data class Step(val situation: String, val choices: List<Choice2>)
data class Lab(val id: String, val title: String, val group: String, val about: String, val steps: List<Step>)
data class Drill(val kind: String, val situation: String, val options: List<Triple<String, Boolean, String>>)

private fun content(c: Context) = Json.parse(c.assets.open("content/labs.json").bufferedReader().use { it.readText() }).obj()
private fun labs(c: Context) = content(c)["labs"].arr().map { l -> val x = l.obj(); Lab(x.s("id"), x.s("title"), x.s("group"), x.s("about"), x["steps"].arr().map { s -> val y = s.obj()
    Step(y.s("situation"), y["choices"].arr().map { o -> val z = o.obj(); Choice2(z.n("score")!!.toInt(), z["effects"].obj().mapValues { (it.value as Number).toInt() }, z.s("text"), z.s("feedback")) }) }) }
private fun trainer(c: Context) = content(c)["trainer"].arr().map { d -> val x = d.obj(); Drill(x.s("kind"), x.s("situation"), x["options"].arr().map { o -> val y = o.obj(); Triple(y.s("text"), y["correct"] == true, y.s("why")) }) }
private val METERS = listOf("Schedule", "Cost", "Quality", "Team", "Trust")

@Composable fun LabsScreen() {
    val nav = LocalNav.current; val context = LocalContext.current
    val all = remember { labs(context) }
    Screen("Labs and trainers", root = true) {
        item { Head("Decisions") }
        item { Panel(gap = 2.dp) { Item("First, next or best", "Tell the three apart", R.drawable.i_compass) { nav.go("labs/first-next-best") } } }
        all.groupBy { it.group }.forEach { (g, l) -> item { Head(g) }; item { Panel(gap = 2.dp) { l.forEachIndexed { i, x -> if (i > 0) Line(); Item(x.title, x.about, R.drawable.i_play, maxLines = 4) { nav.go("labs/${x.id}") } } } } }
        item { Head("Speed and recall") }
        item { Panel(gap = 2.dp) { Item("Formula memory", "Recall formulas and how to read them", R.drawable.i_calculator) { nav.go("labs/formula-memory") }; Line(); Item("Timed drills", "Short sets against the clock", R.drawable.i_timer) { nav.go("labs/drills") } } }
    }
}

@Composable fun LabScreen(id: String) = when (id) {
    "first-next-best" -> TrainerScreen()
    "formula-memory" -> FormulaMemoryScreen()
    "drills" -> DrillsScreen()
    else -> SimulationScreen(id)
}

@Composable private fun SimulationScreen(id: String) {
    val context = LocalContext.current; val nav = LocalNav.current
    val lab = remember(id) { labs(context).firstOrNull { it.id == id } }
    // One digit per answered step: the choice's place in the stored list.
    var picks by rememberSaveable { mutableStateOf("") }
    var step by rememberSaveable { mutableIntStateOf(0) }
    if (lab == null) { Screen("Lab") { item { Empty("Lab not found", "Go back and choose another.") } }; return }
    val chosen = picks.mapIndexed { i, c -> lab.steps[i].choices[c - '0'] }
    val meters = METERS.associateWith { m -> (60 + chosen.sumOf { it.effects[m] ?: 0 }).coerceIn(0, 100) }
    Screen(lab.title) {
        item { Panel(gap = 8.dp) { METERS.forEach { HBar(it, meters.getValue(it) / 100.0, "${meters.getValue(it)}") } } }
        if (step >= lab.steps.size) {
            val got = chosen.sumOf { it.score }; val max = lab.steps.size * 2
            item { Panel(gap = 10.dp) { Text("Finished: $got of $max points", style = MaterialTheme.typography.headlineSmall)
                Muted(if (got == max) "Every decision was the strongest one." else if (got * 3 >= max * 2) "Mostly sound. Review the steps where you took a weaker path." else "Work through it again and compare the feedback.")
                Primary("Try again", Modifier.fillMaxWidth()) { picks = ""; step = 0 }; Second("Done", Modifier.fillMaxWidth()) { nav.back() } } }
            return@Screen
        }
        val s = lab.steps[step]; val answered = picks.length > step
        item { Muted("Step ${step + 1} of ${lab.steps.size}", style = MaterialTheme.typography.labelLarge) }
        item { Text(s.situation, style = MaterialTheme.typography.titleMedium) }
        val order = s.choices.indices.shuffled(Random(Scoring.mix(("$id:$step").hashCode().toLong())))
        order.forEachIndexed { n, i -> val c = s.choices[i]; val mine = answered && picks[step] - '0' == i
            item(key = "c$step-$i") { Panel(onClick = if (answered) null else ({ picks += "$i" }), color = if (!answered) MaterialTheme.colorScheme.surfaceContainerLowest else if (c.score == 2) ink.goodSoft else if (mine) ink.badSoft else MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.testTag("choice-$n")) {
                Text(c.text); if (answered && (mine || c.score == 2)) Muted((if (mine) "Your choice. " else "Strongest choice. ") + c.feedback) } } }
        if (answered) item { Primary(if (step + 1 < lab.steps.size) "Next step" else "See result", Modifier.fillMaxWidth().testTag("next")) { step++ } }
    }
}

@Composable private fun TrainerScreen() {
    val context = LocalContext.current
    val all = remember { trainer(context) }
    var kind by rememberSaveable { mutableStateOf("ALL") }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var pick by rememberSaveable { mutableIntStateOf(-1) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }
    val list = remember(kind, seed) { all.filter { kind == "ALL" || it.kind == kind }.shuffled(Random(seed)) }
    fun restart() { at = 0; pick = -1; right = 0; seed = System.nanoTime() }
    Screen("First, next or best") {
        item { Picks("Practise", listOf("ALL", "FIRST", "NEXT", "BEST"), setOf(kind), { it.lowercase().replaceFirstChar(Char::uppercase) }) { kind = it; restart() } }
        item { Panel(color = ink.goldSoft, border = false) { Muted("First: what must happen before anything else, usually finding out. Next: the step that follows what has just happened. Best: the strongest of several reasonable moves.") } }
        if (at >= list.size) { item { Panel(gap = 10.dp) { Text("$right of ${list.size} correct", style = MaterialTheme.typography.headlineSmall); Primary("Go again", Modifier.fillMaxWidth()) { restart() } } }; return@Screen }
        val d = list[at]; val order = d.options.indices.shuffled(Random(seed + at))
        item { Muted("${at + 1} of ${list.size}", style = MaterialTheme.typography.labelLarge) }
        item { Text(d.situation, style = MaterialTheme.typography.titleMedium) }
        order.forEachIndexed { n, i -> val (text, correct, why) = d.options[i]
            item(key = "d$at-$i") { Panel(onClick = if (pick >= 0) null else ({ pick = i; if (correct) right++ }), color = if (pick < 0) MaterialTheme.colorScheme.surfaceContainerLowest else if (correct) ink.goodSoft else if (pick == i) ink.badSoft else MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.testTag("choice-$n")) {
                Text(text); if (pick >= 0) Muted(why) } } }
        if (pick >= 0) item { Primary("Next", Modifier.fillMaxWidth().testTag("next")) { at++; pick = -1 } }
    }
}

@Composable private fun FormulaMemoryScreen() {
    var seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }
    var pick by rememberSaveable { mutableIntStateOf(-1) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    var done by rememberSaveable { mutableIntStateOf(0) }
    val r = Random(seed); val all = Formulas.all
    val target = all[r.nextInt(all.size)]; val mode = r.nextInt(3)
    val value: (Formula) -> String = { f -> when (mode) { 0 -> f.formula; 1 -> f.name; else -> f.interpret } }
    val options = (listOf(target) + all.filter { value(it) != value(target) }.distinctBy(value).shuffled(r).take(3)).shuffled(r)
    Screen("Formula memory") {
        item { Muted(if (done == 0) "Pick the match. A new one follows each answer." else "$right of $done right so far.") }
        item { Panel(color = ink.goldSoft, border = false) { Muted(when (mode) { 0 -> "Which is the formula for"; 1 -> "Which measure is this"; else -> "How do you read the result of" }); Text(if (mode == 1) target.formula else target.name, style = MaterialTheme.typography.headlineSmall) } }
        options.forEachIndexed { i, f -> item(key = "f$seed-$i") { val correct = f == target
            Panel(onClick = if (pick >= 0) null else ({ pick = i; done++; if (correct) right++ }), color = if (pick < 0) MaterialTheme.colorScheme.surfaceContainerLowest else if (correct) ink.goodSoft else if (pick == i) ink.badSoft else MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.testTag("choice-$i")) { Text(value(f)) } } }
        if (pick >= 0) { item { Muted("${target.name}: ${target.formula}. ${target.explain}") }; item { Primary("Next", Modifier.fillMaxWidth().testTag("next")) { pick = -1; seed = System.nanoTime() } } }
    }
}

@Composable private fun DrillsScreen() {
    val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope()
    var none by remember { mutableStateOf(false) }
    Screen("Timed drills") {
        item { Muted("Answers show only after you submit. The full exam allows about 80 seconds a question.") }
        if (none) item { Notice("No questions are available for a drill. Check the expert-approved setting.") }
        listOf(Triple(10, 12, "About 72 seconds a question"), Triple(20, 22, "About 66 seconds a question"), Triple(30, 30, "60 seconds a question")).forEach { (n, minutes, note) ->
            item { Panel(gap = 2.dp) { Item("$n questions in $minutes minutes", note, R.drawable.i_timer) { scope.launch { val id = app.exams.start(ExamSpec("Timed drill: $n questions", Pick(n, Mode.EXAM), minutes)); if (id == null) none = true else nav.go("exam/$id") } } } } }
    }
}
