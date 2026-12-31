package com.pmpmastery.ai.feature_analytics

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.data.Snapshot
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_dashboard.StudyBars
import com.pmpmastery.ai.feature_question_bank.Launcher
import com.pmpmastery.engine.*
import com.pmpmastery.engine.Analytics as A
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@Composable fun AnalyticsScreen() { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); var x by remember { mutableStateOf<Snapshot?>(null) }; var tab by remember { mutableStateOf("Overview") }; LaunchedEffect(Unit) { x = app.study.snapshot() }
    val s = x; Screen("Analytics", root = true) { if (s == null) { item { Waiting() }; return@Screen }
        item { @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Overview", "Readiness", "Topics", "Time").forEach { Chip(it, tab == it) { tab = it } } } }
        if (s.attempts.isEmpty() && tab != "Readiness") { item { Empty("Nothing to show yet", "Your results appear here after you answer questions.", "Start with 10 questions") { scope.launch { if (Launcher(app).start("Quick 10", Pick(10))) nav.go("practice/run") } } }; return@Screen }
        val a = s.attempts; val zone = ZoneId.systemDefault()
        fun d(t: Long) = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
        when (tab) {
            "Overview" -> {
                item { Panel(gap = 10.dp) { val ok = a.count { it.correct }; Text("${pct(s.accuracy)} accuracy", style = MaterialTheme.typography.headlineSmall); listOf("Questions answered" to "${a.size}", "Correct" to "$ok", "Incorrect" to "${a.size - ok}", "Average time" to clock(a.map { it.ms }.average().toLong()), "Different questions seen" to "${s.seen} of ${s.bank}", "Missed more than once" to "${a.filter { !it.correct }.groupBy { it.questionId }.count { it.value.size > 1 }}").forEach { (n, v) -> Row { Muted(n, Modifier.weight(1f)); Text(v, style = MaterialTheme.typography.titleSmall) } } } }
                item { Panel { Text("Accuracy over time", style = MaterialTheme.typography.titleMedium); val byDay = a.groupBy { d(it.at) }.toSortedMap(); val g = if (byDay.size <= 10) byDay.map { (k, l) -> k to l } else a.groupBy { d(it.at).let { x -> x.minusDays(x.dayOfWeek.value - 1L) } }.toSortedMap().map { (k, l) -> k to l }.takeLast(12); if (g.size < 2) Muted("This chart needs answers from at least two days.") else { Lines(g.map { it.first.format(DateTimeFormatter.ofPattern("d MMM")) }, listOf(Triple("Accuracy", g.map { p -> 100.0 * p.second.count { it.correct } / p.second.size }, MaterialTheme.colorScheme.primary)), "%", max = 100.0); val f = g.first().second; val l = g.last().second; val c = l.count { it.correct }.toDouble() / l.size - f.count { it.correct }.toDouble() / f.size; Muted(if (kotlin.math.abs(c) < 0.03) "About the same as when you began." else "${if (c > 0) "Up" else "Down"} ${Math.round(kotlin.math.abs(c) * 100)} points since ${g.first().first.format(DateTimeFormatter.ofPattern("d MMM"))}.") } } }
                item { Panel(gap = 12.dp) { Text("By domain", style = MaterialTheme.typography.titleMedium); val m = A.by(a) { domainOf(it.task) }.associateBy { it.key }; DOMAIN_NAMES.forEach { (k, n) -> val q = m[k]; HBar(n, q?.accuracy ?: 0.0, q?.let { "${pct(it.accuracy)} of ${it.attempts}" } ?: "None yet", domainColor(k)) } } }
                item { Panel(gap = 12.dp) { Text("By approach", style = MaterialTheme.typography.titleMedium); val m = A.by(a) { it.approach.name }.associateBy { it.key }; Approach.entries.forEach { k -> val q = m[k.name]; HBar(k.label, q?.accuracy ?: 0.0, q?.let { "${pct(it.accuracy)} of ${it.attempts}" } ?: "None yet") }; Line(); Text("By difficulty", style = MaterialTheme.typography.titleMedium); val z = A.by(a) { it.difficulty.name }.associateBy { it.key }; Difficulty.entries.forEach { k -> val q = z[k.name]; HBar(k.label, q?.accuracy ?: 0.0, q?.let { "${pct(it.accuracy)} of ${it.attempts}" } ?: "None yet") } } }
                if (s.mocks.isNotEmpty()) item { Panel { Text("Exams", style = MaterialTheme.typography.titleMedium); val m = s.mocks.takeLast(8); Bars(m.map { d(it.at).format(DateTimeFormatter.ofPattern("d/M")) }, listOf(Triple("Correct", m.map { 100.0 * it.correct / it.total }, MaterialTheme.colorScheme.primary)), "%", showValues = true); Muted("${plural(s.mocks.size, "exam")} finished. The last eight are shown.", style = MaterialTheme.typography.bodySmall) } }
            }
            "Readiness" -> s.readiness?.let { r ->
                item { Panel(gap = 10.dp) { Box(Modifier.fillMaxWidth(), Alignment.Center) { Gauge(r.index / 100.0, "prepared", Modifier.fillMaxWidth(0.72f)) }; Text(r.evidence); Notice(A.LIMITS) } }
                item { Panel(gap = 14.dp) { Text("What it is made of", style = MaterialTheme.typography.titleMedium); Muted("Each bar is a part score, not a percentage of answers. For accuracy and mock exams, 40% correct or less scores 0 and 80% or more scores full marks.", style = MaterialTheme.typography.bodySmall); r.parts.forEach { p -> Column { HBar("${p.name} (${p.weight}%)", p.score, pct(p.score)); Muted(p.note, style = MaterialTheme.typography.bodySmall) } } } }
                if (s.history.size > 1) item { Panel { Text("Over time", style = MaterialTheme.typography.titleMedium); val h = s.history.takeLast(20); Lines(h.map { LocalDate.ofEpochDay(it.day).format(DateTimeFormatter.ofPattern("d MMM")) }, listOf(Triple("Readiness", h.map { it.index.toDouble() }, ink.gold)), "", max = 100.0) } }
            }
            "Topics" -> {
                val weak = A.weakTasks(a, s.now); val strong = A.strongTasks(a, s.now); val m = A.by(a) { it.task }.associateBy { it.key }
                item { Panel(gap = 6.dp) { Text("Work on these", style = MaterialTheme.typography.titleMedium); if (weak.isEmpty()) Muted("No clear weak topic yet. A topic needs at least four answers to be judged.") else { weak.take(6).forEach { (q, _) -> Item(Blueprint2026.task(q.key)!!.title, "${q.correct} of ${q.attempts} correct", R.drawable.i_target, ink.bad) { nav.go("lesson/${q.key}") } }; Primary("Practise weak topics", Modifier.fillMaxWidth()) { scope.launch { if (Launcher(app).start("Weak topics", Pick(20, tasks = weak.take(6).map { it.first.key }.toSet()))) nav.go("practice/run") } } } } }
                item { Panel(gap = 6.dp) { Text("Your strengths", style = MaterialTheme.typography.titleMedium); if (strong.isEmpty()) Muted("Topics appear here after at least five answers with high accuracy.") else strong.take(5).forEach { q -> Item(Blueprint2026.task(q.key)!!.title, "${q.correct} of ${q.attempts} correct", R.drawable.i_check, ink.good) { nav.go("lesson/${q.key}") } } } }
                DOMAIN_NAMES.forEach { (k, n) -> item { Panel(gap = 12.dp) { Text(n, style = MaterialTheme.typography.titleMedium); Blueprint2026.tasks.filter { domainOf(it.code) == k }.forEach { t -> val q = m[t.code]; HBar(t.title, q?.accuracy ?: 0.0, q?.let { "${it.correct}/${it.attempts}" } ?: "–", domainColor(k)) } } } }
            }
            else -> {
                item { Panel { Text("This week", style = MaterialTheme.typography.titleMedium); StudyBars(s.time, app.study.today()); Muted("${span(s.time.sumOf { it.ms })} in the last 28 days.") } }
                item { Panel(gap = 6.dp) { Text("Pace", style = MaterialTheme.typography.titleMedium); val avg = a.takeLast(100).map { it.ms }.average().toLong(); Text("You take ${clock(avg)} for each question on average."); Muted("The real exam allows about 1:20 for each question.") ; val (k, n) = A.retention(a); Line(); Text("Knowledge kept", style = MaterialTheme.typography.titleMedium); Muted(if (n == 0) "This is measured when you meet a question again after three days or more." else "You were still right on $k of $n questions that you met again after three days or more.") } }
                val slow = A.slow(a).distinctBy { it.questionId }.take(8); if (slow.isNotEmpty()) item { Panel(gap = 2.dp) { Text("Questions that took you longest", style = MaterialTheme.typography.titleMedium); slow.forEach { q -> Item(Blueprint2026.task(q.task)!!.title, "${clock(q.ms)}, ${if (q.correct) "correct" else "not correct"}", R.drawable.i_clock) { nav.go("question/${q.questionId}") } } } }
            }
        }
    }
}
