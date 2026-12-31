package com.pmpmastery.ai.feature_ai_tutor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.Launcher
import com.pmpmastery.ai.feature_question_bank.TimeTracker
import com.pmpmastery.engine.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TutorVm(private val a: AppContainer, first: String) : ViewModel() {
    private val chat = MutableStateFlow(0L); val messages = chat.flatMapLatest { if (it == 0L) flowOf(emptyList()) else a.db.misc().watchMessages(it) }; val busy = MutableStateFlow(false); val live = MutableStateFlow(""); private var topic = ""; private var sent = false
    init { viewModelScope.launch { val m = a.db.misc(); chat.value = m.lastConversation()?.id ?: m.conversation(AIConversation(title = "Tutor", updatedAt = System.currentTimeMillis())); topic = a.settings.get("tutorTopic").orEmpty(); if (first.isNotBlank() && !sent) { sent = true; ask(first) } } }
    private suspend fun say(mine: Boolean, t: String, r: Answer? = null, model: Boolean = false) = a.db.misc().message(AIMessage(conversationId = chat.value, mine = mine, text = t, sources = r?.sources?.joinToString("|") { "${it.kind.label}: ${it.title}" }.orEmpty(), sure = r?.sure?.name.orEmpty(), actions = r?.actions?.joinToString("|") { x -> when (x) { is Action.Lesson -> "L:${x.task}"; is Action.Formula -> "F:${x.id}"; is Action.Practice -> "P:${x.count}:${x.tasks.joinToString(",")}:${x.difficulty?.name.orEmpty()}:${x.topic}"; Action.Progress -> "S"; Action.Outline -> "O" } }.orEmpty(), byModel = model, at = System.currentTimeMillis()))
    fun ask(q: String) { if (q.isBlank() || busy.value) return; busy.value = true; viewModelScope.launch { try { say(true, q.trim()); var r = a.tutor.ask(q, topic)
        if (Action.Progress in r.actions && r.sources.isEmpty() && r.topic != "scoring") r = r.copy(text = progress())
        val b = if (a.settings.get("searchBooks") != "0" && r.sure != Sure.HIGH) a.tutor.books(q) else emptyList()
        if (a.settings.get("useModel") == "1" && a.model.file != null && r.actions.none { it is Action.Practice && r.sources.isEmpty() } && r.sources.isNotEmpty()) { val out = StringBuilder(); try { a.tutor.ask(q, r).collect { out.append(it); live.value = out.toString() }; say(false, out.toString().trim(), r, true) } catch (e: Exception) { say(false, r.text + "\n\n(The on-device model could not answer: ${e.message}. This answer is from the notes.)", r) } finally { live.value = "" } }
        else say(false, r.text + if (b.isEmpty()) "" else "\n\n**In your books**\n" + b.joinToString("\n") { "• ${it.title}, ${it.page + 1}: ${it.snippet.replace('\n', ' ')}" }, r)
        if (r.topic.isNotBlank()) { topic = r.topic; a.settings.set("tutorTopic", topic) }; a.db.misc().touch(chat.value, System.currentTimeMillis()) } finally { busy.value = false } } }
    private suspend fun progress(): String { val s = a.study.snapshot(); if (s.attempts.isEmpty()) return "You have not answered any questions yet. Start with ten mixed questions, and I can tell you where to focus."
        val w = Analytics.weakTasks(s.attempts, s.now); val next = Blueprint2026.tasks.firstOrNull { it.code !in s.done }
        return "You have answered ${plural(s.attempts.size, "question")} with ${pct(s.accuracy)} accuracy and finished ${s.done.size} of 26 lessons.\n\n" + (if (w.isEmpty()) "No topic stands out as weak yet." else "**Work on these first**\n" + w.take(3).joinToString("\n") { "• ${Blueprint2026.task(it.first.key)!!.title} (${it.first.correct} of ${it.first.attempts} right)" }) + (next?.let { "\n\n**Next lesson:** ${it.title}" } ?: "") + "\n\nYour readiness guide is at ${s.readiness?.index ?: 0} of 100. ${s.readiness?.evidence.orEmpty()}" }
    fun clear() { viewModelScope.launch { a.db.misc().clearChats(); topic = ""; a.settings.set("tutorTopic", ""); chat.value = a.db.misc().conversation(AIConversation(title = "Tutor", updatedAt = System.currentTimeMillis())) } }
}
private val IDEAS = listOf("Explain earned value management", "What is the difference between a risk and an issue?", "When should a project manager escalate a problem?", "How should I respond to stakeholder resistance?", "What is CPI if EV is 180,000 and AC is 225,000?", "Give me five difficult questions about procurement", "What should I study next?")
@Composable fun TutorScreen(q: String) { val v = vm("tutor$q") { TutorVm(it, q) }; val m by v.messages.state(emptyList()); val busy by v.busy.state(false); val live by v.live.state(""); val nav = LocalNav.current; val app = LocalApp.current; val scope = rememberCoroutineScope(); var t by remember { mutableStateOf("") }; val list = rememberLazyListState(); var clear by remember { mutableStateOf(false) }; TimeTracker("TUTOR"); val prefs by app.settings.flow.state(com.pmpmastery.ai.core.data.Prefs())
    LaunchedEffect(m.size, live.length / 80) { if (m.isNotEmpty()) list.animateScrollToItem(m.size + 1) }
    fun send() { v.ask(t); t = "" }
    if (clear) Ask("Clear this conversation?", "The messages will be deleted from this phone.", "Clear", danger = true, onNo = { clear = false }) { clear = false; v.clear() }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal), topBar = { Bar("Tutor", q.isBlank(), nav.back) { if (m.isNotEmpty()) IconButton({ clear = true }) { Ico(R.drawable.i_trash_2, "Clear the conversation") } } }) { p ->
        Column(Modifier.fillMaxSize().padding(p).imePadding()) {
            LazyColumn(Modifier.weight(1f).testTag("list"), list, PaddingValues(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Ico(R.drawable.i_wifi_off, size = 16.dp, tint = ink.gold); Muted(if (prefs.useModel && app.model.file != null) "Offline. Answers are worded by the model on this phone, from the notes." else "Offline. Answers come from the notes in this app.", style = MaterialTheme.typography.bodySmall) } }
                items(m, { it.id }) { x -> if (x.mine) Row(Modifier.fillMaxWidth(), Arrangement.End) { Text(x.text, Modifier.widthIn(max = 300.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.primary).padding(14.dp, 10.dp), color = MaterialTheme.colorScheme.onPrimary) } else Reply(x, nav, app, scope) }
                if (live.isNotBlank()) item { Panel { Text(rich(live), style = MaterialTheme.typography.bodyLarge) } } else if (busy) item { Waiting("Looking it up") }
                if (m.isEmpty()) items(IDEAS) { i -> Panel(onClick = { v.ask(i) }, pad = 14.dp) { Text(i, style = MaterialTheme.typography.bodyLarge) } }
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 10.dp).then(if (q.isNotBlank()) Modifier.navigationBarsPadding() else Modifier), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(t, { t = it }, Modifier.weight(1f).testTag("ask"), placeholder = { Text("Ask about any PMP topic") }, maxLines = 4, shape = MaterialTheme.shapes.medium, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() })); IconButton({ send() }, enabled = t.isNotBlank() && !busy, modifier = Modifier.testTag("send")) { Ico(R.drawable.i_send, "Send") } }
        } }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Reply(x: AIMessage, nav: Nav, app: AppContainer, scope: kotlinx.coroutines.CoroutineScope) = Panel(gap = 10.dp) { Text(rich(x.text), style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize * LocalReading.current))
    if (x.sources.isNotBlank()) { Line(); Muted("From: " + x.sources.split('|').joinToString("; ") + if (x.byModel) ". Worded by the model on this phone. Check important points in the lesson." else if (x.sure == "MEDIUM") ". This is the closest match I found." else ".", style = MaterialTheme.typography.bodySmall) }
    val acts = x.actions.split('|').filter { it.isNotBlank() }; if (acts.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { acts.forEach { s -> val p = s.split(':'); when (p[0]) {
        "L" -> Chip("Lesson: " + (Blueprint2026.task(p[1])?.title?.take(34) ?: ""), false) { nav.go("lesson/${p[1]}") }; "F" -> Chip("Open the calculator", false) { nav.go(if (p[1] == "cpm") "formulas/cpm" else "formula/${p[1]}") }; "S" -> Chip("See my results", false) { nav.go("analytics") }; "O" -> Chip("Exam outline", false) { nav.go("outline") }
        "P" -> Chip("Start ${p[1]} questions", false) { scope.launch { val k = Pick(p[1].toInt(), tasks = p[2].split(',').filter { it.isNotBlank() }.toSet(), difficulties = p[3].takeIf { it.isNotBlank() }?.let { setOf(Difficulty.valueOf(it)) } ?: emptySet()); val l = Launcher(app); val n = p.getOrNull(4).orEmpty().ifBlank { "Tutor questions" }.replaceFirstChar(Char::uppercase); if (l.start(n, k) || l.start(n, k.copy(difficulties = emptySet()))) nav.go("practice/run") } } } } } }
