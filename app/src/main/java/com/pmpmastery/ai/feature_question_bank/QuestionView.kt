package com.pmpmastery.ai.feature_question_bank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.database.CaseRow
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.engine.*

/** Shows any question format. With [review] on it also shows what was right and why. */
@Composable
fun QuestionView(q: Question, response: String?, seed: Long, shuffle: Boolean, review: Boolean, case: CaseRow? = null, onChange: (String?) -> Unit) {
    val order = remember(q.id, seed, shuffle) { Scoring.displayOrder(q, seed, shuffle) }; val by = remember(q) { q.options.associateBy { it.key } }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        if (case != null) CasePanel(case)
        Reading(q.stem)
        q.exhibit?.let { if (q.format != Format.POINT) ExhibitView(it) }
        when (q.format) {
            Format.SINGLE -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { order.forEachIndexed { i, k -> val o = by[k]!!; OptionRow('A' + i, o, response == k, review, false, Modifier.selectable(response == k, !review, Role.RadioButton) { onChange(k) }) } }
            Format.MULTI -> { val on = response?.let { Scoring.keys(it) }.orEmpty(); val n = q.options.count { it.correct }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Muted("Choose $n answers. ${on.size} chosen.", style = MaterialTheme.typography.labelLarge)
                    order.forEachIndexed { i, k -> OptionRow('A' + i, by[k]!!, k in on, review, true, Modifier.toggleable(k in on, !review && (k in on || on.size < n), Role.Checkbox) { c -> val s = if (c) on + k else on - k; onChange(s.sorted().joinToString(",").ifBlank { null }) }) } } }
            Format.POINT -> TapTable(q, response, review, onChange)
            Format.MATCHING -> MatchRows(q, order, response, review, onChange)
            Format.ORDERING -> OrderRows(q, response?.let { Scoring.keys(it) } ?: order, response != null, review) { onChange(it.joinToString(",")) }
            Format.NUMERIC -> { var t by remember(q.id) { mutableStateOf(response.orEmpty()) }; Entry(t, { t = it; onChange(it.trim().ifBlank { null }) }, "Your answer", Modifier.widthIn(max = 260.dp).testTag("number"), number = true, error = if (!review && t.isNotBlank() && Scoring.number(t) == null) "Type a number" else null) }
        }
    }
}
@Composable fun CasePanel(c: CaseRow) { var open by remember(c.id) { mutableStateOf(true) }
    Panel(color = MaterialTheme.colorScheme.secondaryContainer, border = false) { Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Case study", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer); Text(c.title, style = MaterialTheme.typography.titleMedium) }; Ico(if (open) R.drawable.i_chevron_up else R.drawable.i_chevron_down, if (open) "Hide the case" else "Show the case") }
        if (open) Text(c.text, style = readingStyle.copy(fontSize = readingStyle.fontSize * 0.94f, lineHeight = readingStyle.lineHeight * 0.94f)) } }

@Composable private fun OptionRow(letter: Char, o: Option, on: Boolean, review: Boolean, square: Boolean, click: Modifier) {
    val s = MaterialTheme.shapes.medium; val right = review && o.correct; val wrong = review && on && !o.correct
    val bg = when { right -> ink.goodSoft; wrong -> ink.badSoft; on -> MaterialTheme.colorScheme.primaryContainer; else -> MaterialTheme.colorScheme.surfaceContainerLowest }
    val edge = when { right -> ink.good; wrong -> ink.bad; on -> MaterialTheme.colorScheme.primary; else -> ink.line }
    Column(Modifier.fillMaxWidth().clip(s).background(bg).border(if (on || right) 1.5.dp else 1.dp, edge, s).then(click).padding(12.dp).testTag("option-${o.key}"), Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Letter("$letter", if (right) ink.good else if (wrong) ink.bad else if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest, if (right || wrong) (if (ink.dark) Color(0xFF11152A) else Color.White) else if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, square)
            Text(o.text, Modifier.weight(1f).padding(top = 3.dp), style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize * LocalReading.current))
        }
        if (review) { val head = when { o.correct && on -> "Correct, and you chose it. "; o.correct -> "Correct answer. "; on -> "Your answer. "; else -> "" }
            if (head.isNotEmpty() || o.why.isNotBlank()) Text(rich((if (head.isEmpty()) "" else "**$head**") + o.why), Modifier.padding(start = 40.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
@Composable private fun MatchRows(q: Question, order: List<String>, response: String?, review: Boolean, onChange: (String?) -> Unit) {
    val got = response?.let { Scoring.pairs(it) }.orEmpty(); val by = q.options.associateBy { it.key }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Muted("Choose the match for each item.", style = MaterialTheme.typography.labelLarge)
        q.options.forEach { o -> var open by remember { mutableStateOf(false) }; val sel = got[o.key]?.let { by[it] }; val ok = sel?.match == o.match
            Panel(gap = 6.dp, pad = 12.dp) { Text(o.text, style = MaterialTheme.typography.bodyLarge)
                Box { val s = MaterialTheme.shapes.small; Row(Modifier.fillMaxWidth().clip(s).background(if (review) (if (ok) ink.goodSoft else ink.badSoft) else MaterialTheme.colorScheme.surfaceContainerHigh).clickable(!review) { open = true }.padding(12.dp).testTag("match-${o.key}"), verticalAlignment = Alignment.CenterVertically) { Text(sel?.match ?: "Choose", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); if (!review) Ico(R.drawable.i_chevron_down, size = 18.dp) }
                    DropdownMenu(open, { open = false }) { order.map { by[it]!! }.distinctBy { it.match }.forEach { r -> DropdownMenuItem({ Text(r.match.orEmpty(), Modifier.widthIn(max = 280.dp)) }, { open = false; val m = got + (o.key to r.key); onChange(m.entries.joinToString(";") { "${it.key}=${it.value}" }) }, trailingIcon = if (got.values.any { by[it]?.match == r.match }) { { Ico(R.drawable.i_check, "Used", 16.dp) } } else null) } } }
                if (review && !ok) Text(rich("**Correct:** ${o.match}"), style = MaterialTheme.typography.bodyMedium) } } }
}
@Composable private fun OrderRows(q: Question, keys: List<String>, touched: Boolean, review: Boolean, set: (List<String>) -> Unit) {
    val by = q.options.associateBy { it.key }; val now by rememberUpdatedState(keys); val put by rememberUpdatedState(set); var drag by remember { mutableStateOf<String?>(null) }; var dy by remember { mutableFloatStateOf(0f) }; val h = remember { mutableStateMapOf<String, Int>() }; val gap = 8.dp
    fun move(k: String, d: Int) { val i = now.indexOf(k); val j = i + d; if (j in now.indices) put(now.toMutableList().apply { add(j, removeAt(i)) }) }
    Column(verticalArrangement = Arrangement.spacedBy(gap)) { Muted(if (review) "The order you gave" else if (touched) "Drag by the handle, or use the arrows." else "Drag by the handle, or use the arrows. Your first move counts as an answer.", style = MaterialTheme.typography.labelLarge)
        keys.forEachIndexed { i, k -> key(k) { val o = by[k]!!; val ok = q.options.getOrNull(i)?.key == k; val s = MaterialTheme.shapes.medium; val on = drag == k
            Row(Modifier.fillMaxWidth().zIndex(if (on) 1f else 0f).graphicsLayer { translationY = if (on) dy else 0f; shadowElevation = if (on) 12f else 0f }.onSizeChanged { h[k] = it.height }.clip(s).background(if (review) (if (ok) ink.goodSoft else ink.badSoft) else if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest).border(1.dp, ink.line, s).padding(start = 12.dp, top = 4.dp, bottom = 4.dp).testTag("order-$k"), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Letter("${i + 1}", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface); Text(o.text, Modifier.weight(1f).padding(vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
                if (!review) { Column { IconButton({ move(k, -1) }, Modifier.size(40.dp, 34.dp).testTag("up-$k"), enabled = i > 0) { Ico(R.drawable.i_chevron_up, "Move up", 18.dp) }; IconButton({ move(k, 1) }, Modifier.size(40.dp, 34.dp), enabled = i < keys.lastIndex) { Ico(R.drawable.i_chevron_down, "Move down", 18.dp) } }
                    Box(Modifier.size(40.dp, 56.dp).pointerInput(k) { detectDragGestures({ drag = k; dy = 0f }, { drag = null; dy = 0f }, { drag = null; dy = 0f }) { c, d -> c.consume(); dy += d.y; val i0 = now.indexOf(k); val g = gap.toPx()
                        if (dy > 0 && i0 < now.lastIndex) { val n = (h[now[i0 + 1]] ?: 0) + g; if (dy > n / 2) { move(k, 1); dy -= n } } else if (dy < 0 && i0 > 0) { val n = (h[now[i0 - 1]] ?: 0) + g; if (-dy > n / 2) { move(k, -1); dy += n } } } }, Alignment.Center) { Ico(R.drawable.i_grip_vertical, "Drag to move", tint = MaterialTheme.colorScheme.outline) } } else Spacer(Modifier.width(4.dp))
            } } }
        if (review) { Text("Correct order", style = MaterialTheme.typography.titleSmall); q.options.forEachIndexed { i, o -> Text("${i + 1}. ${o.text}", style = MaterialTheme.typography.bodyMedium) } } }
}
@Composable private fun TapTable(q: Question, response: String?, review: Boolean, onChange: (String?) -> Unit) { val e = q.exhibit ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Muted(if (review) "The table" else "Tap a row to answer.", style = MaterialTheme.typography.labelLarge)
        ExhibitTable(e) { i -> val o = q.options[i]; val on = response == o.key; val bg = when { review && o.correct -> ink.goodSoft; review && on -> ink.badSoft; on -> MaterialTheme.colorScheme.primaryContainer; else -> Color.Transparent }; Modifier.background(bg).selectable(on, !review, Role.RadioButton) { onChange(o.key) }.testTag("option-${o.key}") }
        if (review) q.options.forEach { o -> Text(rich("**${o.text}:** ${o.why}"), style = MaterialTheme.typography.bodyMedium, color = if (o.correct) ink.good else MaterialTheme.colorScheme.onSurfaceVariant) } }
}
@Composable fun ExhibitView(e: Exhibit) { val c = listOf(MaterialTheme.colorScheme.primary, ink.gold, ink.people, ink.business)
    Panel { if (e.title.isNotBlank()) Text(e.title, style = MaterialTheme.typography.titleSmall); if (e.kind == "table") ExhibitTable(e) else { val s = e.rows.mapIndexed { i, r -> Triple(r[0], r.drop(1).map { it.replace(",", "").toDoubleOrNull() ?: 0.0 }, if (r[0].contains("limit", true)) ink.bad else if (r[0] == "Target") ink.good else c[i % c.size]) }; val flat = s.flatMap { it.second }; if (e.kind == "bars") Bars(e.columns, s, showValues = true) else Lines(e.columns, s, zero = (flat.minOrNull() ?: 0.0) < 0.7 * (flat.maxOrNull() ?: 1.0)) } }
}
@Composable fun ExhibitTable(e: Exhibit, row: @Composable (Int) -> Modifier = { Modifier }) {
    val cell = if (e.columns.size > 4) 92.dp else 86.dp; val first = 132.dp; val s = MaterialTheme.shapes.small
    BoxWithConstraints(Modifier.fillMaxWidth().clip(s).border(1.dp, ink.line, s)) { val total = first + cell * (e.columns.size - 1); val fit = total <= maxWidth
        Column(if (fit) Modifier.fillMaxWidth() else Modifier.horizontalScroll(rememberScrollState())) {
            @Composable fun line(v: List<String>, m: Modifier, bold: Boolean) = Row((if (fit) Modifier.fillMaxWidth() else Modifier.width(total)).then(m).heightIn(min = 44.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { v.forEachIndexed { i, t -> Text(t, (if (fit) Modifier.weight(if (i == 0) 1.5f else 1f) else Modifier.width(if (i == 0) first else cell)).padding(horizontal = 8.dp), style = if (bold) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (i == 0 || bold) FontWeight.SemiBold else null) } }
            line(e.columns, Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), true); e.rows.forEachIndexed { i, r -> HorizontalDivider(color = ink.line); line(r, row(i), false) } } }
}

/** Everything that follows an answer: the reasoning, an example, and where to go next. */
@Composable fun Explanation(q: Question, bookmarked: Boolean, difficult: Boolean, onBookmark: () -> Unit, onDifficult: () -> Unit, onLesson: () -> Unit, onAsk: () -> Unit) = Panel(gap = 12.dp) {
    if (q.format == Format.NUMERIC) Text(rich("**Answer:** ${Formulas.f(q.answer ?: 0.0)}"), style = MaterialTheme.typography.bodyLarge)
    Text("Why", style = MaterialTheme.typography.titleMedium); Text(q.explanation, style = MaterialTheme.typography.bodyLarge)
    if (q.example.isNotBlank()) { Text("On a real project", style = MaterialTheme.typography.titleSmall); Text(q.example, style = MaterialTheme.typography.bodyMedium) }
    Line(); Muted(listOf(q.concept, "${DOMAIN_NAMES[q.domain]}, Task ${q.task.drop(1)}: ${Blueprint2026.task(q.task)?.title}", "${q.approach.label} · ${q.difficulty.label} · ${q.environment.label}").filter { it.isNotBlank() }.joinToString("\n"), style = MaterialTheme.typography.bodySmall)
    Muted("${q.source} ${if (q.status.human) q.status.label + "." else if (q.status == Status.AI_REVIEWED) "Written and checked by AI. Not yet reviewed by a PMP expert." else "Draft. Not reviewed."}", style = MaterialTheme.typography.bodySmall)
    @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip(if (bookmarked) "Bookmarked" else "Bookmark", bookmarked, onBookmark); Chip("Difficult for me", difficult, onDifficult); Chip("Open the lesson", false, onLesson); Chip("Ask the tutor", false, onAsk) }
}
