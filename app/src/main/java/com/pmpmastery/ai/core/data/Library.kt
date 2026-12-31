package com.pmpmastery.ai.core.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.engine.BookText
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The learner's own books. Files are copied into the app's private storage on this phone and are never uploaded or shared. */
class Library(private val c: Context, private val db: PmpDatabase, private val scope: CoroutineScope) {
    private val dao = db.library(); val documents = dao.watch(); val busy = MutableStateFlow<String?>(null); val dir get() = File(c.filesDir, "library").apply { mkdirs() }
    private val lock = Mutex()
    fun file(d: LibraryDocument) = File(dir, d.file)

    /** Adds several files, one after another. Returns a message for each file that could not be added. */
    suspend fun add(uris: List<Uri>): List<String> = withContext(Dispatchers.IO) { uris.mapNotNull { u ->
        val (name, size) = c.contentResolver.query(u, null, null, null, null)?.use { q -> if (q.moveToFirst()) (q.getString(q.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) ?: "Document") to (q.getColumnIndex(OpenableColumns.SIZE).let { if (it >= 0 && !q.isNull(it)) q.getLong(it) else 0L }) else null } ?: ((u.lastPathSegment ?: "Document") to 0L)
        val type = name.substringAfterLast('.', "").lowercase()
        if (type !in setOf("pdf", "epub", "docx", "txt", "md")) return@mapNotNull "$name: this file type can't be read here. Use PDF, EPUB, Word or text."
        if (size > 0 && dir.usableSpace < size + 50_000_000) return@mapNotNull "$name: not enough free space"
        if (dao.all().any { it.bytes == size && size > 0 && it.type == type }) return@mapNotNull "$name: this looks like a file you already have"
        busy.value = "Copying $name"; val f = File(dir, "${System.nanoTime()}.$type")
        try { c.contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { i.copyTo(it) } } } catch (e: Exception) { f.delete(); return@mapNotNull "$name: could not be copied" }
        dao.add(LibraryDocument(title = title(name), type = type, file = f.name, pages = 0, searchable = 0, addedAt = System.currentTimeMillis(), bytes = f.length())); null
    }.also { busy.value = null; index() } }
    private fun title(n: String) = n.substringBeforeLast('.').replace(Regex("[_]+"), " ").replace(Regex("(?i)\\s*\\d*\\s*libgen[ .]?li\\s*"), "").replace(Regex("\\s+"), " ").trim(' ', '-').ifBlank { "Document" }

    /** Reads the text of any document that has not been read yet, in the background, so it can be searched. Continues after a restart. */
    fun index() { scope.launch(Dispatchers.IO) { lock.withLock { dao.all().filter { it.state == "READING" }.forEach { d ->
        busy.value = "Reading ${d.title}"; val f = file(d)
        try { db.withTransaction { db.openHelper.writableDatabase.execSQL("DELETE FROM document_page WHERE documentId = ${d.id}") }; var n = 0; var ok = 0; val buf = ArrayList<DocumentPage>()
            suspend fun put(h: String, t: String) { if (t.trim().length > 30) { ok++; buf += DocumentPage(documentId = d.id, page = n, heading = h, text = t.trim()) }; n++; if (buf.size >= 40) { dao.pages(buf.toList()); buf.clear() } }
            when (d.type) {
                "pdf" -> { PDFBoxResourceLoader.init(c); PDDocument.load(f, MemoryUsageSetting.setupMixed(24L shl 20, -1)).use { doc -> val s = PDFTextStripper(); s.sortByPosition = true; for (p in 1..doc.numberOfPages) { s.startPage = p; s.endPage = p; put("", runCatching { s.getText(doc) }.getOrDefault("")) } } }
                "epub" -> f.inputStream().use { BookText.epub(it) }.forEach { x -> BookText.split(x.text).forEach { put(x.title, it.text) } }
                "docx" -> f.inputStream().use { BookText.docx(it) }.forEach { put("", it.text) }
                else -> BookText.split(f.readText()).forEach { put("", it.text) }
            }
            if (buf.isNotEmpty()) dao.pages(buf.toList()); dao.indexed(d.id, n, ok, if (ok == 0) "SCANNED" else "READY")
        } catch (e: Throwable) { android.util.Log.w("pmpmastery", "Could not read ${d.type}", e); val pages = if (d.type == "pdf") runCatching { android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { p -> android.graphics.pdf.PdfRenderer(p).use { it.pageCount } } }.getOrDefault(0) else 0; dao.indexed(d.id, pages, 0, if (pages > 0) "SCANNED" else "FAILED") }
    }; busy.value = null } } }
    suspend fun search(q: String, n: Int = 30): List<PageHit> { val w = Regex("[\\p{L}\\p{N}]+").findAll(q).map { it.value }.filter { it.length > 1 }.toList(); if (w.isEmpty()) return emptyList(); return runCatching { dao.search(w.joinToString(" ") { "$it*" }, n) }.getOrDefault(emptyList()) }
    suspend fun delete(d: LibraryDocument) { dao.delete(d.id); file(d).delete() }
    suspend fun page(id: Long, p: Int) = dao.page(id, p); suspend fun get(id: Long) = dao.get(id); suspend fun at(id: Long, p: Int) = dao.at(id, p); suspend fun rename(d: LibraryDocument, t: String) = dao.update(d.copy(title = t))
}
