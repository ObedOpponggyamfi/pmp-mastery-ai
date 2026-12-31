package com.pmpmastery.ai.feature_toolkit

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.pmpmastery.ai.R
import com.pmpmastery.ai.core.database.ToolkitDocument
import com.pmpmastery.ai.core.ui.*
import com.pmpmastery.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val WORD = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

@Composable fun ToolkitScreen() {
    val app = LocalApp.current; val nav = LocalNav.current
    val saved by remember { app.db.toolkit().watch() }.state(emptyList())
    Screen("Project toolkit", root = true) {
        item { Muted("Working documents for your own projects. They stay on this phone and are included in backups.") }
        if (saved.isNotEmpty()) { item { Head("My documents") }; item { Panel(gap = 2.dp) { saved.forEachIndexed { i, d -> if (i > 0) Line(); Item(d.title, Toolkit.template(d.kind)?.title, R.drawable.i_file_text) { nav.go("toolkit/${d.kind}/${d.id}") } } } } }
        item { Head("Start a new one") }
        item { Panel(gap = 2.dp) { Toolkit.all.forEachIndexed { i, t -> if (i > 0) Line(); Item(t.title, t.about, R.drawable.i_plus, maxLines = 4) { nav.go("toolkit/${t.id}/0") } } } }
    }
}

@Composable fun ToolkitDocScreen(kind: String, start: Long) {
    val app = LocalApp.current; val nav = LocalNav.current; val scope = rememberCoroutineScope()
    val t = Toolkit.template(kind)
    if (t == null) { Screen("Document") { item { Empty("Document not found", "Go back and choose another.") } }; return }
    var id by rememberSaveable { mutableLongStateOf(start) }
    var title by remember { mutableStateOf(t.title) }
    var doc by remember { mutableStateOf<Doc?>(null) }
    var dirty by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var delete by remember { mutableStateOf(false) }
    val lock = remember { Mutex() }
    LaunchedEffect(Unit) { val x = if (id > 0) app.db.toolkit().get(id) else null; if (x != null) { title = x.title; doc = Toolkit.read(x.body) } else doc = Toolkit.blank(t) }

    suspend fun save() = lock.withLock {
        val d = doc ?: return@withLock
        if (!dirty) return@withLock
        dirty = false
        val now = System.currentTimeMillis(); val old = if (id > 0) app.db.toolkit().get(id) else null
        val row = app.db.toolkit().save(ToolkitDocument(if (old == null) 0 else id, kind, title.ifBlank { t.title }, Toolkit.write(d), old?.createdAt ?: now, now))
        if (old == null) id = row
    }
    // Leaving the screen saves, so typing is never lost.
    DisposableEffect(Unit) { onDispose { app.scope.launch { save() } } }
    fun change(d: Doc) { doc = d; dirty = true; message = null }
    fun export(u: Uri?, bytes: (Doc) -> ByteArray) {
        val d = doc ?: return
        if (u != null) scope.launch { message = try { save(); withContext(Dispatchers.IO) { app.context.contentResolver.openOutputStream(u, "wt")!!.use { it.write(bytes(d)) } }; "Exported." } catch (e: Exception) { "The file could not be written." } }
    }
    val word = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(WORD)) { u -> export(u) { Toolkit.docx(t, title, it) } }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { u -> export(u) { Toolkit.csv(t, it).toByteArray() } }
    if (delete) Ask("Delete this document?", "It cannot be brought back.", "Delete", danger = true, onNo = { delete = false }) { delete = false; scope.launch { dirty = false; if (id > 0) app.db.toolkit().delete(id); nav.back() } }

    Screen(t.title) {
        val d = doc; if (d == null) { item { Waiting() }; return@Screen }
        message?.let { item { Notice(it, ink.goodSoft, R.drawable.i_check) } }
        item { Muted(t.about) }
        item { Panel(gap = 8.dp) { com.pmpmastery.ai.core.ui.Entry(title, { title = it; dirty = true }, "Document name", Modifier.testTag("title"))
            t.fields.forEach { f -> com.pmpmastery.ai.core.ui.Entry(d.fields[f].orEmpty(), { v -> change(d.copy(fields = d.fields + (f to v))) }, f, lines = 1) } } }
        d.rows.forEachIndexed { r, row ->
            item(key = "row$r") { Panel(gap = 8.dp) {
                Text("Entry ${r + 1}", style = MaterialTheme.typography.titleSmall)
                t.columns.forEachIndexed { c, name -> com.pmpmastery.ai.core.ui.Entry(row.getOrElse(c) { "" }, { v -> change(d.copy(rows = d.rows.mapIndexed { i, x -> if (i != r) x else List(t.columns.size) { j -> if (j == c) v else x.getOrElse(j) { "" } } })) }, name, Modifier.testTag("cell-$r-$c")) }
                TextButton({ change(d.copy(rows = d.rows.filterIndexed { i, _ -> i != r })) }) { Text("Remove entry") }
            } }
        }
        item { Second("Add an entry", Modifier.fillMaxWidth().testTag("add"), icon = R.drawable.i_plus) { change(d.copy(rows = d.rows + listOf(List(t.columns.size) { "" }))) } }
        item { Primary("Save", Modifier.fillMaxWidth().testTag("save"), icon = R.drawable.i_check) { scope.launch { save(); message = "Saved." } } }
        val file = title.ifBlank { t.title }.replace(Regex("[^\\p{L}\\p{N} ._-]+"), " ").trim()
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Second("Export to Word", Modifier.weight(1f)) { word.launch("$file.docx") }; Second("Export to CSV", Modifier.weight(1f)) { csv.launch("$file.csv") } } }
        if (id > 0) item { TextButton({ delete = true }) { Text("Delete document", color = MaterialTheme.colorScheme.error) } }
    }
}
