package com.pmpmastery.ai.feature_flashcards

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.TimeTracker
import com.pmpmastery.engine.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

fun mastered(r: FlashcardReview?) = r != null && Spacing.mastered(Review(r.streak, r.ease, r.intervalDays))
/** Decks: DUE, RANDOM, DIFFICULT, SAVED, UNMASTERED, MASTERED, TOPIC:x, DOMAIN:x, TASK:x */
suspend fun deck(a: AppContainer, d: String): List<Flashcard> { val c = a.db.content().cards(); val r = a.db.content().watchReviews().first().associateBy { it.cardId }; val now = System.currentTimeMillis(); val v = d.substringAfter(':', "")
    return when (d.substringBefore(':')) { "DUE" -> { val due = c.filter { x -> (r[x.id]?.dueAt ?: 0) in 1..now }.sortedBy { r[it.id]!!.dueAt }; (due + c.filter { it.id !in r || r[it.id]!!.attempts == 0 }.shuffled().take(maxOf(0, 15 - due.size))).take(30) }
        "DIFFICULT" -> c.filter { (r[it.id]?.wrong ?: 0) > 0 && !mastered(r[it.id]) }.sortedByDescending { r[it.id]!!.wrong }; "SAVED" -> c.filter { r[it.id]?.saved == true }; "UNMASTERED" -> c.filter { !mastered(r[it.id]) }.shuffled().take(30); "MASTERED" -> c.filter { mastered(r[it.id]) }
        "TOPIC" -> c.filter { it.topic == v }.shuffled(); "DOMAIN" -> c.filter { domainOf(it.task) == v }.shuffled().take(30); "TASK" -> c.filter { it.task == v }.ifEmpty { c.filter { domainOf(it.task) == domainOf(v) }.shuffled().take(10) }; else -> c.shuffled().take(20) } }
@Composable fun CardsScreen() { val app = LocalApp.current; val nav = LocalNav.current; val cards by remember { app.db.content().watchCards() }.state(emptyList()); val rs by remember { app.db.content().watchReviews() }.state(emptyList()); val r = rs.associateBy { it.cardId }; val now = remember { System.currentTimeMillis() }; val due = rs.count { it.dueAt in 1..now }; val m = cards.count { mastered(r[it.id]) }; var add by remember { mutableStateOf(false) }
    if (add) AddCard { add = false }
    Screen("Flashcards", actions = { IconButton({ add = true }) { Ico(R.drawable.i_plus, "Add your own card") } }) {
        item { Panel(gap = 12.dp) { Text("Daily revision", style = MaterialTheme.typography.titleLarge); Muted(if (due > 0) "${plural(due, "card")} due, with a few new ones." else "15 cards, new ones first."); Primary("Start", Modifier.fillMaxWidth().testTag("daily")) { nav.go("cards/run/DUE") }; HBar("Mastered", if (cards.isEmpty()) 0.0 else m.toDouble() / cards.size, "$m of ${cards.size}") } }
        item { Panel(gap = 2.dp) { Item("Random", "20 cards from everywhere", R.drawable.i_shuffle) { nav.go("cards/run/RANDOM") }; Line(); Item("Difficult", "Cards you have missed", R.drawable.i_circle_alert, trailing = "${cards.count { (r[it.id]?.wrong ?: 0) > 0 && !mastered(r[it.id]) }}") { nav.go("cards/run/DIFFICULT") }; Line(); Item("Saved", null, R.drawable.i_bookmark, trailing = "${rs.count { it.saved }}") { nav.go("cards/run/SAVED") }; Line(); Item("Not mastered", null, R.drawable.i_target, trailing = "${cards.size - m}") { nav.go("cards/run/UNMASTERED") }; Line(); Item("Mastered", null, R.drawable.i_check, trailing = "$m") { nav.go("cards/run/MASTERED") } } }
        item { Head("By domain") }; item { Panel(gap = 2.dp) { DOMAIN_NAMES.entries.forEachIndexed { i, (k, n) -> if (i > 0) Line(); Item(n, null, R.drawable.i_layers, domainColor(k), trailing = "${cards.count { domainOf(it.task) == k }}") { nav.go("cards/run/DOMAIN:$k") } } } }
        item { Head("By topic") }; item { Panel(gap = 2.dp) { cards.groupBy { it.topic }.entries.forEachIndexed { i, (t, l) -> if (i > 0) Line(); Item(t, null, trailing = "${l.size}") { nav.go("cards/run/TOPIC:$t") } } } }
    }
}
@Composable private fun AddCard(close: () -> Unit) { val app = LocalApp.current; val scope = rememberCoroutineScope(); var f by remember { mutableStateOf("") }; var b by remember { mutableStateOf("") }
    AlertDialog(close, { TextButton({ scope.launch { app.db.content().cards(listOf(Flashcard("MY-${System.currentTimeMillis()}", "R1", "My cards", Difficulty.INTERMEDIATE, f.trim(), b.trim(), "", "", true))); close() } }, enabled = f.isNotBlank() && b.isNotBlank()) { Text("Add card") } }, dismissButton = { TextButton(close) { Text("Cancel") } }, title = { Text("New card", style = MaterialTheme.typography.titleLarge) }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Entry(f, { f = it }, "Question or concept", lines = 2); Entry(b, { b = it }, "Answer", lines = 2) } }) }
@Composable fun CardRunScreen(d: String) { val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); var cards by remember { mutableStateOf<List<Flashcard>?>(null) }; var i by remember { mutableIntStateOf(0) }; var flip by remember { mutableStateOf(false) }; var known by remember { mutableIntStateOf(0) }; var saved by remember { mutableStateOf(false) }
    LaunchedEffect(d) { cards = deck(app, d) }; TimeTracker("CARDS"); val l = cards; val c = l?.getOrNull(i); LaunchedEffect(c?.id) { saved = c?.let { app.db.content().review(it.id)?.saved } == true }
    fun rate(ok: Boolean, unsure: Boolean = false) { val x = c ?: return; scope.launch { val o = app.db.content().review(x.id) ?: FlashcardReview(x.id); val now = System.currentTimeMillis(); val r = Spacing.next(Review(o.streak, o.ease, o.intervalDays, o.dueAt, o.attempts, o.wrong), ok, now, unsure); app.db.content().review(o.copy(attempts = r.attempts, wrong = r.wrong, streak = r.streak, ease = r.ease, intervalDays = r.intervalDays, dueAt = r.dueAt, lastAt = now)); if (ok) known++; flip = false; i++; if (i >= (l?.size ?: 0)) app.study.finished(StudyKind.FLASHCARDS, "DUE") } }
    Screen("Flashcards", actions = { if (c != null) IconButton({ scope.launch { val o = app.db.content().review(c.id) ?: FlashcardReview(c.id); app.db.content().review(o.copy(saved = !o.saved)); saved = !o.saved } }) { Ico(R.drawable.i_bookmark, if (saved) "Remove from saved" else "Save this card", tint = if (saved) ink.gold else LocalContentColor.current) } }) {
        if (l == null) { item { Waiting() }; return@Screen }; if (l.isEmpty()) { item { Empty("No cards here", "This deck fills up as you study.", "Back to flashcards") { nav.back() } }; return@Screen }
        if (c == null) { item { Panel(gap = 14.dp) { Text("$known of ${l.size} known", style = MaterialTheme.typography.headlineMedium); PathBar(known.toFloat() / l.size); Muted("Cards you missed come back tomorrow. The others return at longer gaps."); Primary("Done", Modifier.fillMaxWidth()) { nav.back() } } }; return@Screen }
        item { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Muted("Card ${i + 1} of ${l.size}", style = MaterialTheme.typography.labelLarge); Muted(c.topic, style = MaterialTheme.typography.labelLarge) }; PathBar(i.toFloat() / l.size) }
        item(key = c.id) { val a by animateFloatAsState(if (flip) 180f else 0f, label = "flip"); Panel(Modifier.heightIn(min = 300.dp).graphicsLayer { rotationY = a; cameraDistance = 14 * density }.testTag("card"), onClick = { flip = !flip }, pad = 24.dp) { Column(Modifier.fillMaxWidth().heightIn(min = 250.dp).graphicsLayer { if (a > 90f) rotationY = 180f }, Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { if (a <= 90f) { Text(c.front, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center); Muted("Think of the answer, then tap", style = MaterialTheme.typography.labelLarge) } else { Text(c.back, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center); if (c.explanation.isNotBlank()) Text(c.explanation, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center); if (c.example.isNotBlank()) Muted("Example: ${c.example}", align = TextAlign.Center) } } } }
        item { if (!flip) Primary("Show answer", Modifier.fillMaxWidth().testTag("flip")) { flip = true } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Second("Missed", Modifier.weight(1f)) { rate(false) }; Second("Unsure", Modifier.weight(1f)) { rate(true, true) }; Primary("Knew it", Modifier.weight(1f).testTag("knew")) { rate(true) } } } }
}
