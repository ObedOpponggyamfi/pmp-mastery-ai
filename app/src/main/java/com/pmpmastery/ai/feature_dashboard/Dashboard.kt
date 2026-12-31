package com.pmpmastery.ai.feature_dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.app.Run
import com.pmpmastery.ai.core.data.Snapshot
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_study_planner.openTask
import com.pmpmastery.engine.*
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class Home(val snap: Snapshot = Snapshot(), val run: Run? = null, val next: ExamTask? = null, val cardsDue: Int = 0, val loaded: Boolean = false)
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeVm(private val a: AppContainer) : ViewModel() {
    val state = MutableStateFlow(Home()); val profile = a.db.misc().watchProfile(); val plan = a.study.plan; val active = a.exams.active; val due = a.db.practice().watchDue(System.currentTimeMillis())
    val items = plan.flatMapLatest { p -> if (p == null) flowOf(emptyList()) else a.study.dao.watchItems(p.id) }
    fun refresh() { viewModelScope.launch { val s = a.study.snapshot(); val t = a.db.outline().watchTasks().first(); val pr = a.db.content().progress(); val open = pr.filter { it.completedAt == null }.maxByOrNull { it.openedAt }?.task; val now = System.currentTimeMillis()
        state.value = Home(s, a.loadRun(), t.firstOrNull { it.code == open } ?: t.firstOrNull { it.code !in s.done }, a.db.content().watchReviews().first().count { it.dueAt in 1..now }, true) } }
}
@Composable fun DashboardScreen() { val v = vm { HomeVm(it) }; val s by v.state.state(Home()); val nav = LocalNav.current; val app = LocalApp.current; val scope = rememberCoroutineScope(); val me by v.profile.state(null); val plan by v.plan.state(null); val items by v.items.state(emptyList()); val active by v.active.state(null); val due by v.due.state(0); LaunchedEffect(Unit) { v.refresh() }
    val today = LocalDate.now().toEpochDay(); val todo = items.filter { it.day == today && it.amount > 0 }; val snap = s.snap; val h = LocalTime.now().hour
    Screen("PMP Mastery AI", root = true, actions = { IconButton({ nav.go("search") }) { Ico(R.drawable.i_search, "Search the notes and books") } }) {
        item { Column(Modifier.padding(top = 4.dp)) { Text((if (h < 12) "Good morning" else if (h < 17) "Good afternoon" else "Good evening") + (me?.name?.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""), style = MaterialTheme.typography.headlineMedium); Muted(plan?.let { p -> val d = p.exam - today; if (d > 0) "${plural(d.toInt(), "day")} until your exam" else "Your exam date has passed. Update your study plan." } ?: "Set your exam date to get a daily plan.") } }
        active?.let { e -> item { Panel(onClick = { nav.go("exam/${e.id}") }, color = MaterialTheme.colorScheme.primary, border = false) { CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) { Text("Continue your exam", style = MaterialTheme.typography.titleMedium); Text("${e.title}: ${clock(e.limitMs - e.usedMs)} left. Your answers are saved.", style = MaterialTheme.typography.bodyMedium) } } } }
        // Today: what to do comes before how you are doing
        item { Panel(gap = 6.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Text("Today", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); if (plan != null) TextButton({ nav.go("planner") }) { Text("Full plan") } }
            if (plan == null) { Muted("A plan spreads the 26 topics, practice, revision and mock exams over the days you have."); Primary("Make a study plan", Modifier.fillMaxWidth().testTag("makeplan")) { nav.go("planner") } }
            else if (todo.isEmpty()) Muted("No study is planned for today.") else { PathBar(todo.count { it.doneAt != null }.toFloat() / todo.size); todo.forEach { t -> TaskRow(t, { d -> scope.launch { app.study.dao.done(t.id, if (d) System.currentTimeMillis() else null) } }) { scope.launch { openTask(app, nav, t) } } } }
            if (due + s.cardsDue > 0) { Line(); if (due > 0) Item("Today's revision", "${plural(due, "question")} you missed before", R.drawable.i_rotate_ccw) { nav.go("mistakes") }; if (s.cardsDue > 0) Item("Flashcards due", plural(s.cardsDue, "card"), R.drawable.i_layers) { nav.go("cards") } } } }
        if (snap.attempts.size >= 20) item { com.pmpmastery.ai.feature_analytics.NextSteps(snap.next.take(2)) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Tile("${snap.attempts.size}", "Questions answered", R.drawable.i_square_pen, ink.lilacSoft, Modifier.weight(1f)) { nav.top("practice") }; Tile(if (snap.attempts.isEmpty()) "–" else pct(snap.accuracy), "Overall accuracy", R.drawable.i_target, ink.goldSoft, Modifier.weight(1f)) { nav.go("analytics") } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Tile("${snap.done.size} of 26", "Lessons finished", R.drawable.i_book_open, ink.goodSoft, Modifier.weight(1f)) { nav.top("learn") }; val wk = snap.time.filter { it.day > today - 7 }.sumOf { it.ms }; Tile(span(wk), "Studied in 7 days", R.drawable.i_clock, ink.blueSoft, Modifier.weight(1f)) { nav.go("analytics") } } }
        s.next?.let { t -> item { Panel(onClick = { nav.go("lesson/${t.code}") }) { Muted("Continue learning", style = MaterialTheme.typography.labelLarge); Text(t.title, style = MaterialTheme.typography.titleLarge); Muted("${DOMAIN_NAMES[t.code.take(1)]}, Task ${t.number}") } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Primary("Practise", Modifier.weight(1f), icon = R.drawable.i_play) { nav.top("practice") }; Second("Mock exam", Modifier.weight(1f), icon = R.drawable.i_timer) { nav.top("exam") } } }
        item { Panel(onClick = { nav.go("analytics") }) { Text("Readiness guide", style = MaterialTheme.typography.titleMedium); val r = snap.readiness; Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) { Gauge((r?.index ?: 0) / 100.0, "prepared", Modifier.width(150.dp)); Column(Modifier.weight(1f)) { Muted(r?.evidence ?: "Answer some questions to begin."); } }; Muted("A study guide from your own practice. Not a PMI score or a prediction.", style = MaterialTheme.typography.bodySmall) } }
        item { Panel(gap = 12.dp) { Text("Domain performance", style = MaterialTheme.typography.titleMedium); val d = Analytics.by(snap.attempts) { domainOf(it.task) }.associateBy { it.key }; DOMAIN_NAMES.forEach { (k, n) -> val x = d[k]; HBar(n, x?.accuracy ?: 0.0, x?.let { "${pct(it.accuracy)} of ${it.attempts}" } ?: "No answers yet", domainColor(k)) } } }
        if (snap.time.isNotEmpty()) item { Panel { Text("Study time this week", style = MaterialTheme.typography.titleMedium); StudyBars(snap.time, today) } }
        item { Panel(onClick = { nav.top("tutor") }) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Ico(R.drawable.i_message_circle); Column(Modifier.weight(1f)) { Text("Ask the tutor", style = MaterialTheme.typography.titleMedium); Muted("Works offline, from the notes in this app.") } } } }
    }
}
@Composable fun StudyBars(t: List<LearningTime>, today: Long) { val days = (6 downTo 0).map { today - it }
    fun v(d: Long, k: Set<String>) = t.filter { it.day == d && it.kind in k }.sumOf { it.ms } / 60000.0
    Bars(days.map { LocalDate.ofEpochDay(it).dayOfWeek.name.take(3).lowercase().replaceFirstChar(Char::uppercase) }, listOf(Triple("Practice and exams", days.map { v(it, setOf("PRACTICE", "EXAM")) }, MaterialTheme.colorScheme.primary), Triple("Learning", days.map { v(it, setOf("LESSON", "CARDS", "TUTOR", "FORMULA", "SCENARIO", "READING")) }, ink.gold)), " min") }
@Composable private fun Tile(value: String, label: String, icon: Int, bg: Color, m: Modifier, go: () -> Unit) = Column(m.clip(MaterialTheme.shapes.medium).background(bg).clickable(onClick = go).padding(14.dp), Arrangement.spacedBy(6.dp)) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Ico(icon, size = 18.dp); Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1) }; Text(label, style = MaterialTheme.typography.bodyMedium) }
@Composable fun TaskRow(t: StudyScheduleItem, done: (Boolean) -> Unit, open: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(t.doneAt != null, done); Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(onClick = open).padding(vertical = 8.dp, horizontal = 4.dp)) { Text(t.label, style = MaterialTheme.typography.bodyLarge, color = if (t.doneAt != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface); Muted("${t.kind.label}, about ${t.minutes} min", style = MaterialTheme.typography.bodySmall) }; Ico(R.drawable.i_chevron_right, size = 18.dp, tint = MaterialTheme.colorScheme.outline) }
