package com.pmpmastery.ai.feature_study_planner

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.core.data.ExamSpec
import com.pmpmastery.ai.core.database.StudyScheduleItem
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_dashboard.TaskRow
import com.pmpmastery.ai.feature_question_bank.Launcher
import com.pmpmastery.ai.feature_question_bank.flip
import com.pmpmastery.engine.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

/** Opens whatever a planned item asks for. */
suspend fun openTask(a: AppContainer, nav: Nav, t: StudyScheduleItem) { val l = Launcher(a); when (t.kind) {
    StudyKind.LESSON -> nav.go("lesson/${t.ref}")
    StudyKind.QUESTIONS -> if (l.start(t.label, if (t.ref == "MIXED") Pick(t.amount) else Pick(t.amount, tasks = setOf(t.ref)), "QUESTIONS", t.ref)) nav.go("practice/run")
    StudyKind.DOMAIN_TEST -> a.exams.start(ExamSpec("${DOMAIN_NAMES[t.ref]} assessment", Pick(t.amount, Mode.EXAM, domains = setOf(t.ref)), t.minutes))?.let { a.study.finished(StudyKind.DOMAIN_TEST, t.ref); nav.go("exam/$it") }
    StudyKind.MOCK -> nav.top("exam"); StudyKind.FLASHCARDS -> nav.go("cards/run/DUE"); StudyKind.FORMULA -> nav.go("formulas/drill")
    StudyKind.REVISION -> if (t.ref == "FORMULAS") nav.go("notes/FORMULA") else if (t.ref.length in 2..3) nav.go("lesson/${t.ref}") else nav.go("mistakes") } }

private val F = DateTimeFormatter.ofPattern("EEE d MMM")
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PlannerScreen() { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val plan by app.study.plan.state(null); val items by remember(plan?.id) { plan?.let { app.study.dao.watchItems(it.id) } ?: emptyFlow() }.state(emptyList()); var edit by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<String?>(null) }; val today = LocalDate.now().toEpochDay()
    val p = plan
    if (p == null || edit) { Setup(p?.let { LocalDate.ofEpochDay(it.exam) }, { if (edit) edit = false else nav.back() }) { s -> scope.launch { app.study.create(s); edit = false; msg = null } }; return }
    Screen("Study plan", actions = { IconButton({ edit = true }) { Ico(R.drawable.i_pencil, "Change the plan") } }) {
        val real = items.filter { it.amount > 0 }; val late = real.count { it.day < today && it.doneAt == null }; val wk = real.filter { it.day in today - LocalDate.now().dayOfWeek.value + 1..today - LocalDate.now().dayOfWeek.value + 7 }
        item { Panel(gap = 10.dp) { Text("${plural((p.exam - today).coerceAtLeast(0).toInt(), "day")} to go", style = MaterialTheme.typography.headlineSmall); val span = (p.exam - p.start).coerceAtLeast(1); PathBar(((today - p.start).toFloat() / span).coerceIn(0f, 1f), items.filter { it.kind == StudyKind.MOCK }.map { (it.day - p.start).toFloat() / span }); Muted("Exam on ${LocalDate.ofEpochDay(p.exam).format(DateTimeFormatter.ofPattern("d MMMM yyyy"))}. The diamonds are your mock exams.", style = MaterialTheme.typography.bodySmall); HBar("This week", if (wk.isEmpty()) 0.0 else wk.count { it.doneAt != null }.toDouble() / wk.size, "${wk.count { it.doneAt != null }} of ${wk.size}") } }
        item { Panel { Text(if (late > 0) "${plural(late, "task")} from earlier days ${if (late == 1) "is" else "are"} not done" else "Keep the plan honest", style = MaterialTheme.typography.titleMedium); Muted("Adjusting rebuilds the days from today, using your results. Finished lessons drop out and weak topics return for revision."); Second(if (p.exam <= today) "Set a new exam date" else "Adjust to my progress", Modifier.fillMaxWidth()) { if (p.exam <= today) edit = true else scope.launch { msg = if (app.study.adapt()) "Your plan has been adjusted from today." else "The plan could not be adjusted." } }; msg?.let { Notice(it, ink.goodSoft, R.drawable.i_check) } } }
        val days = items.filter { it.day >= today }.groupBy { it.day }.entries.take(21)
        days.forEach { (d, l) -> item(key = d) { Panel(gap = 4.dp) { Row { Text(when (d) { today -> "Today"; today + 1 -> "Tomorrow"; else -> LocalDate.ofEpochDay(d).format(F) }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); Tag(l.first().phase) }
            l.forEach { t -> if (t.amount == 0) Muted(t.label, style = MaterialTheme.typography.bodySmall) else TaskRow(t, { on -> scope.launch { app.study.dao.done(t.id, if (on) System.currentTimeMillis() else null) } }) { scope.launch { openTask(app, nav, t) } } } } } }
        item { Muted("The next 21 days are shown.", style = MaterialTheme.typography.bodySmall) }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Setup(old: LocalDate?, back: () -> Unit, save: (PlanSetup) -> Unit) { var exam by remember { mutableStateOf(old?.takeIf { it.isAfter(LocalDate.now()) } ?: LocalDate.now().plusDays(90)) }; var min by remember { mutableIntStateOf(60) }; var days by remember { mutableStateOf(DayOfWeek.entries.toSet() - DayOfWeek.SUNDAY) }; var level by remember { mutableStateOf(Difficulty.BEGINNER) }; var weak by remember { mutableStateOf<String?>(null) }; var pref by remember { mutableStateOf(StudyKind.QUESTIONS) }; var weekly by remember { mutableIntStateOf(1) }; var cal by remember { mutableStateOf(false) }
    val now = LocalDate.now()
    if (cal) { val st = rememberDatePickerState(exam.toEpochDay() * 86_400_000L, selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / 86_400_000L > now.toEpochDay() }); DatePickerDialog({ cal = false }, { TextButton({ st.selectedDateMillis?.let { exam = LocalDate.ofEpochDay(it / 86_400_000L) }; cal = false }) { Text("Set date") } }, dismissButton = { TextButton({ cal = false }) { Text("Cancel") } }) { DatePicker(st) } }
    Screen("Study plan", onBack = back) { item { Panel(gap = 16.dp) {
        Text("When is your exam?", style = MaterialTheme.typography.titleLarge); Second(exam.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy")), Modifier.fillMaxWidth(), icon = R.drawable.i_calendar_days) { cal = true }
        Picks("Or choose a length", listOf(30L, 60L, 90L, 120L), setOf(exam.toEpochDay() - now.toEpochDay()), { "$it days" }) { exam = now.plusDays(it) }
        Picks("Minutes a day", listOf(30, 45, 60, 90, 120, 180), setOf(min), { "$it" }) { min = it }
        Picks("Study days", DayOfWeek.entries, days, { it.name.take(3).lowercase().replaceFirstChar(Char::uppercase) }) { days = days.flip(it) }
        Picks("What you know now", listOf(Difficulty.BEGINNER, Difficulty.INTERMEDIATE, Difficulty.ADVANCED), setOf(level), { when (it) { Difficulty.BEGINNER -> "New to PMP"; Difficulty.INTERMEDIATE -> "Some knowledge"; else -> "Mostly revising" } }) { level = it }
        Picks("Weakest domain", listOf<String?>(null) + DOMAIN_NAMES.keys, setOf(weak), { it?.let { k -> DOMAIN_NAMES[k] } ?: "Not sure" }) { weak = it }
        Picks("You prefer", listOf(StudyKind.QUESTIONS, StudyKind.FLASHCARDS), setOf(pref), { it.label }) { pref = it }
        Picks("Domain tests each week", listOf(1, 2, 3), setOf(weekly), { "$it" }) { weekly = it }
        if (days.isEmpty()) Muted("Choose at least one study day."); Primary("Build my plan", Modifier.fillMaxWidth().testTag("build"), days.isNotEmpty()) { save(PlanSetup(now, exam, min, days, level, weak, pref, weekly)) } } } }
}
