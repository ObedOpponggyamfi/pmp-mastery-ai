package com.pmpmastery.ai.feature_concepts

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.ai.feature_question_bank.Launcher
import com.pmpmastery.engine.*
import kotlinx.coroutines.launch

data class Concept(val id: String, val title: String, val tasks: List<String>, val col: Int, val row: Int, val about: String)
data class ConceptMap(val nodes: List<Concept>, val links: List<Pair<String, String>>)

fun conceptMap(c: Context): ConceptMap {
    val m = Json.parse(c.assets.open("content/labs.json").bufferedReader().use { it.readText() }).obj()
    return ConceptMap(m["nodes"].arr().map { val x = it.obj(); Concept(x.s("id"), x.s("title"), x["tasks"].arr().map { t -> "$t" }, x.n("col")!!.toInt(), x.n("row")!!.toInt(), x.s("about")) },
        m["links"].arr().map { val l = it.arr(); "${l[0]}" to "${l[1]}" })
}

@Composable fun ConceptMapScreen() {
    val nav = LocalNav.current; val context = LocalContext.current
    val map = remember { conceptMap(context) }
    Screen("Concept map", root = true) {
        item { Muted("A line means one area shapes another. Tap a box to study it and practise it.") }
        item {
            val rows = map.nodes.maxOf { it.row } + 1
            val rowHeight = 92.dp; val box = 60.dp; val line = ink.line
            BoxWithConstraints(Modifier.fillMaxWidth().height(rowHeight * rows)) {
                val column = maxWidth / 3
                Canvas(Modifier.matchParentSize()) {
                    fun centre(n: Concept) = Offset((column * n.col + column / 2).toPx(), (rowHeight * n.row + box / 2).toPx())
                    val by = map.nodes.associateBy { it.id }
                    map.links.forEach { (a, b) -> drawLine(line, centre(by.getValue(a)), centre(by.getValue(b)), 2.dp.toPx()) }
                }
                map.nodes.forEach { n ->
                    val colour = domainColor(n.tasks.first())
                    Box(Modifier.offset(column * n.col + 4.dp, rowHeight * n.row).size(column - 8.dp, box).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(2.dp, colour, MaterialTheme.shapes.small).clickable { nav.go("concept/${n.id}") }.testTag("concept-${n.id}").padding(4.dp), Alignment.Center) {
                        Text(n.title, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, maxLines = 3)
                    }
                }
            }
        }
    }
}

@Composable fun ConceptScreen(id: String) {
    val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope(); val context = LocalContext.current
    val map = remember { conceptMap(context) }
    val n = map.nodes.firstOrNull { it.id == id }
    if (n == null) { Screen("Concept") { item { Empty("Concept not found", "Go back and choose another.") } }; return }
    val by = map.nodes.associateBy { it.id }
    Screen(n.title) {
        item { Panel(color = ink.goldSoft, border = false) { Text(n.about, style = MaterialTheme.typography.bodyLarge) } }
        item { Primary("Practise related questions", Modifier.fillMaxWidth().testTag("practise"), icon = R.drawable.i_play) { scope.launch { if (Launcher(app).start(n.title, Pick(10, tasks = n.tasks.toSet()))) nav.go("practice/run") } } }
        item { Head("Study it") }
        item { Panel(gap = 2.dp) { n.tasks.forEachIndexed { i, t -> if (i > 0) Line(); Item(Blueprint2026.task(t)!!.title, "Lesson", R.drawable.i_book_open) { nav.go("lesson/$t") } } } }
        listOf("Shapes" to map.links.filter { it.first == id }.map { it.second }, "Shaped by" to map.links.filter { it.second == id }.map { it.first }).forEach { (title, ids) ->
            if (ids.isNotEmpty()) { item { Head(title) }; item { Panel(gap = 2.dp) { ids.forEachIndexed { i, c -> if (i > 0) Line(); Item(by.getValue(c).title) { nav.go("concept/$c") } } } } }
        }
    }
}
