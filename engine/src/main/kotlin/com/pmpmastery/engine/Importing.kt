package com.pmpmastery.engine

import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

data class Sheet(val header: List<String>, val rows: List<List<String>>)
data class RowResult(val row: Int, val question: Question?, val issues: List<Issue>, val duplicateOf: String? = null, val meta: Map<String, String> = emptyMap()) { val ok get() = question != null && issues.none { it.level == Issue.Level.ERROR } && duplicateOf == null }

object Importer {
    /** Column names for CSV and Excel files, with other names that are accepted. */
    val FIELDS: LinkedHashMap<String, List<String>> = linkedMapOf(
        "id" to listOf("question id", "qid"), "task" to listOf("exam task", "eco task", "task code"), "secondary" to listOf("secondary tasks"), "approach" to listOf("methodology", "method"), "difficulty" to listOf("level"), "format" to listOf("type", "question type"),
        "category" to listOf(), "environment" to listOf("industry", "sector"), "stem" to listOf("question", "question text", "text"),
        *('a'..'f').flatMap { c -> listOf("option_$c" to listOf("$c", "option $c", "answer $c"), "why_$c" to listOf("why $c", "rationale $c", "reason $c"), "match_$c" to listOf("match $c", "pair $c")) }.toTypedArray(),
        "correct" to listOf("answer", "correct answer", "key"), "tolerance" to listOf(), "explanation" to listOf("rationale", "explain"), "example" to listOf("practical example"), "concept" to listOf("principle"), "objective" to listOf(), "source" to listOf("reference"), "blueprint" to listOf("outline", "exam version"),
        // Only for material you are allowed to use that comes from an earlier period.
        "year" to listOf("exam year"), "publication" to listOf("source details"), "source_url" to listOf("url", "link", "sourceurl"), "source_type" to listOf("classification", "sourcetype"))
    private val META = listOf("year", "publication", "source_url", "source_type")
    private fun meta(g: (String) -> String) = META.mapNotNull { k -> g(k).trim().takeIf { it.isNotEmpty() }?.let { k to it } }.toMap()
    private fun dated(r: RowResult, m: Map<String, String>): RowResult {
        val y = m["year"]?.toDoubleOrNull()?.toInt()
        val bad = when { m["year"] == null -> null; y == null || y !in 2010..2100 -> "year must be 2010 or later"; m["publication"] == null && m["source_url"] == null -> "a year needs a publication or source URL"; else -> null }
        return r.copy(meta = m, issues = if (bad == null) r.issues else r.issues + Issue(Issue.Level.ERROR, bad))
    }
    fun guess(header: List<String>): Map<String, Int> { val h = header.map { it.trim().lowercase().replace('_', ' ') }; return FIELDS.mapNotNull { (f, alt) -> (listOf(f.replace('_', ' ')) + alt).firstNotNullOfOrNull { n -> h.indexOf(n).takeIf { it >= 0 } }?.let { f to it } }.toMap() }

    fun fromSheet(s: Sheet, map: Map<String, Int> = guess(s.header)): List<RowResult> = s.rows.mapIndexedNotNull { i, r -> if (r.all { it.isBlank() }) null else { val g: (String) -> String = { f -> map[f]?.let { r.getOrNull(it) }?.trim().orEmpty() }; dated(row(i + 2) { fromRow(g) }, meta(g)) } }
    private fun fromRow(g: (String) -> String): Question {
        val fmt = enumOf<Format>(g("format").ifBlank { "SINGLE" }) ?: throw IllegalArgumentException("format is not recognised (\"${g("format")}\")")
        val right = g("correct").lowercase().split(',', ';', ' ', '|').map { it.trim() }.filter { it.isNotEmpty() }
        var opts = ('a'..'f').filter { g("option_$it").isNotBlank() }.map { c -> mapOf("key" to "$c", "text" to g("option_$c"), "why" to g("why_$c"), "match" to g("match_$c"), "correct" to ("$c" in right)) }
        if (fmt == Format.ORDERING && right.size == opts.size) opts = right.mapNotNull { k -> opts.firstOrNull { it["key"] == k } }
        val m = HashMap<String, Any?>(); listOf("id", "task", "secondary", "approach", "difficulty", "category", "environment", "stem", "explanation", "example", "concept", "objective", "source", "blueprint", "tolerance").forEach { if (g(it).isNotBlank()) m[it] = g(it) }
        m["format"] = fmt.name; m["options"] = opts; if (fmt == Format.NUMERIC) m["answer"] = g("correct")
        return Codec.fromMap(m)
    }
    private fun row(n: Int, f: () -> Question): RowResult = try { val q = f().copy(status = Status.DRAFT); RowResult(n, q, Validator.check(q)) } catch (e: IllegalArgumentException) { RowResult(n, null, listOf(Issue(Issue.Level.ERROR, e.message ?: "Unreadable row"))) }

    data class JsonFile(val rows: List<RowResult>, val cases: List<CaseStudy>)
    fun fromJson(text: String): JsonFile {
        val v = Json.parse(text); val m = v.obj(); val l = if (v is List<*>) v else m["questions"].arr()
        require(l.isNotEmpty()) { "No questions found. The file needs a list called \"questions\"." }
        return JsonFile(l.mapIndexed { i, x -> val o = x.obj(); dated(row(i + 1) { Codec.fromMap(o) }, meta { k -> o.s(k).ifBlank { if (k == "source_url") o.s("sourceUrl") else if (k == "source_type") o.s("sourceType") else "" } }) }, m["cases"].arr().map { c -> c.obj().let { CaseStudy(it.s("id"), it.s("title"), it.s("text")) } }.filter { it.id.isNotBlank() })
    }
    /** Marks rows that repeat each other or something already in the bank. */
    fun markDuplicates(rows: List<RowResult>, bank: List<Question>): List<RowResult> {
        val qs = rows.mapNotNull { it.question }; val d = Validator.duplicates(qs, bank).associate { it.b to it.a }; val have = bank.map { it.id }.toHashSet(); val seen = HashSet<String>()
        return rows.map { r -> val q = r.question ?: return@map r; val clash = q.id in have || !seen.add(q.id); if (clash) r.copy(duplicateOf = q.id) else d[q.id]?.let { r.copy(duplicateOf = it) } ?: r }
    }

    fun csv(text: String): Sheet {
        val rows = ArrayList<List<String>>(); var r = ArrayList<String>(); val b = StringBuilder(); var q = false; var i = 0; val t = text.removePrefix("\uFEFF")
        val sep = t.lineSequence().firstOrNull().orEmpty().let { if (it.count { c -> c == ';' } > it.count { c -> c == ',' }) ';' else ',' }
        while (i < t.length) { val c = t[i]
            if (q) { if (c == '"') { if (i + 1 < t.length && t[i + 1] == '"') { b.append('"'); i++ } else q = false } else b.append(c) }
            else when (c) { '"' -> q = true; sep -> { r.add(b.toString()); b.clear() }; '\r' -> {}; '\n' -> { r.add(b.toString()); b.clear(); rows.add(r); r = ArrayList() }; else -> b.append(c) }
            i++ }
        if (b.isNotEmpty() || r.isNotEmpty()) { r.add(b.toString()); rows.add(r) }
        require(rows.isNotEmpty()) { "The file is empty" }
        return Sheet(rows[0], rows.drop(1))
    }
    fun toCsv(qs: List<Question>): String {
        val cols = FIELDS.keys.toList(); fun esc(s: String) = if (s.any { it in ",\"\n\r;" }) "\"" + s.replace("\"", "\"\"") + "\"" else s
        return buildString { append(cols.joinToString(",")).append("\r\n"); qs.forEach { q -> append(cols.joinToString(",") { c -> esc(cell(q, c)) }).append("\r\n") } }
    }
    private fun cell(q: Question, c: String): String { val o = if (c.length > 2 && c[c.length - 2] == '_') q.options.getOrNull(c.last() - 'a') else null
        return when { c.startsWith("option_") -> o?.text; c.startsWith("why_") -> o?.why; c.startsWith("match_") -> o?.match
            c == "correct" -> if (q.format == Format.NUMERIC) Scoring.fmt(q.answer ?: 0.0) else if (q.format == Format.ORDERING) q.options.indices.joinToString(" ") { "${'a' + it}" } else q.options.withIndex().filter { it.value.correct }.joinToString(" ") { "${'a' + it.index}" }
            else -> Codec.toMap(q)[c].let { if (it is List<*>) it.joinToString(" ") else it?.toString() } }.orEmpty() }

    /** Reads the first worksheet of an .xlsx file. */
    fun xlsx(input: InputStream): Sheet {
        val parts = zip(input) { it == "xl/sharedStrings.xml" || it.startsWith("xl/worksheets/sheet") }
        val shared = ArrayList<String>()
        parts["xl/sharedStrings.xml"]?.let { sax(it, object : DefaultHandler() { val b = StringBuilder(); var on = false
            override fun startElement(u: String?, l: String?, q: String, a: Attributes?) { val n = q.substringAfter(':'); if (n == "si") b.clear(); if (n == "t") on = true }
            override fun endElement(u: String?, l: String?, q: String) { val n = q.substringAfter(':'); if (n == "t") on = false; if (n == "si") shared.add(b.toString()) }
            override fun characters(c: CharArray, s: Int, l: Int) { if (on) b.append(c, s, l) } }) }
        val sheet = parts.entries.filter { it.key.startsWith("xl/worksheets/") }.minByOrNull { it.key.filter(Char::isDigit).toIntOrNull() ?: 0 }?.value ?: throw IllegalArgumentException("This is not an Excel .xlsx file")
        val rows = ArrayList<List<String>>()
        sax(sheet, object : DefaultHandler() { var row = ArrayList<String>(); val b = StringBuilder(); var type = ""; var col = 0; var on = false
            override fun startElement(u: String?, l: String?, q: String, a: Attributes) { when (q.substringAfter(':')) { "row" -> row = ArrayList(); "c" -> { type = a.getValue("t").orEmpty(); b.clear(); col = a.getValue("r")?.takeWhile { it.isLetter() }?.fold(0) { x, c -> x * 26 + (c.uppercaseChar() - 'A' + 1) }?.minus(1) ?: row.size }; "v", "t" -> on = true } }
            override fun endElement(u: String?, l: String?, q: String) { when (q.substringAfter(':')) { "v", "t" -> on = false; "c" -> { while (row.size < col) row.add(""); val s = b.toString(); row.add(if (type == "s") shared.getOrElse(s.trim().toIntOrNull() ?: -1) { "" } else if (type.isEmpty() || type == "n") s.toDoubleOrNull()?.let { Scoring.fmt(it) } ?: s else s) }; "row" -> rows.add(row) } }
            override fun characters(c: CharArray, s: Int, l: Int) { if (on) b.append(c, s, l) } })
        require(rows.isNotEmpty()) { "The worksheet is empty" }
        return Sheet(rows[0], rows.drop(1))
    }
    internal fun zip(input: InputStream, max: Long = 80_000_000, want: (String) -> Boolean): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>(); var total = 0L
        ZipInputStream(input).use { z -> while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory && want(e.name)) { val b = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384); while (true) { val n = z.read(buf); if (n < 0) break; total += n; require(total < max) { "The file is too large to read" }; b.write(buf, 0, n) }; out[e.name] = b.toByteArray() } } }
        return out
    }
    internal fun sax(b: ByteArray, h: DefaultHandler) {
        val f = SAXParserFactory.newInstance(); runCatching { f.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        // Entities are never fetched from outside the file.
        val p = f.newSAXParser().xmlReader; p.contentHandler = h; p.errorHandler = h; p.setEntityResolver { _, _ -> InputSource(java.io.StringReader("")) }; p.parse(InputSource(b.inputStream()))
    }
}

/** Reads the user's own EPUB, Word and text files so they can be searched on the phone. PDF text is read by the Android layer. */
object BookText {
    data class Page(val title: String, val text: String)
    fun epub(input: InputStream): List<Page> {
        val z = Importer.zip(input, 300_000_000) { n -> n.endsWith(".opf") || Regex("\\.(x?html?|htm)$", RegexOption.IGNORE_CASE).containsMatchIn(n) }
        val opf = z.entries.firstOrNull { it.key.endsWith(".opf") } ?: throw IllegalArgumentException("This EPUB has no contents file")
        val x = String(opf.value); val dir = opf.key.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        fun attr(t: String, a: String) = Regex("\\b$a\\s*=\\s*[\"']([^\"']*)").find(t)?.groupValues?.get(1)
        val items = Regex("<(?:\\w+:)?item\\b[^>]*>").findAll(x).mapNotNull { m -> attr(m.value, "id")?.let { it to attr(m.value, "href").orEmpty() } }.toMap()
        val files = Regex("<(?:\\w+:)?itemref\\b[^>]*>").findAll(x).mapNotNull { items[attr(it.value, "idref")] }.map { java.net.URLDecoder.decode((dir + it).replace("+", "%2B"), "UTF-8") }.toList()
        return files.mapNotNull { f -> z[f]?.let { String(it) } }.map { html(it) }.filter { it.text.length > 20 }.also { require(it.isNotEmpty()) { "No readable text in this EPUB. It may be protected." } }
    }
    fun html(h: String): Page {
        val body = h.replace(Regex("(?is)<(script|style|head)\\b.*?</\\1>"), " ")
        val title = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>").find(body)?.groupValues?.get(1)?.let { plain(it) }.orEmpty().replace('\n', ' ')
        return Page(title.take(90), plain(body.replace(Regex("(?i)</(p|div|li|h\\d|tr|blockquote)>|<br\\s*/?>"), "\n")))
    }
    private fun plain(s: String): String = s.replace(Regex("(?s)<[^>]+>"), "").replace(Regex("&#x([0-9a-fA-F]+);")) { String(Character.toChars(it.groupValues[1].toInt(16))) }.replace(Regex("&#(\\d+);")) { String(Character.toChars(it.groupValues[1].toInt())) }
        .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&").replace(Regex("[ \\t\\u00A0]+"), " ").replace(Regex("\\s*\\n\\s*"), "\n").trim()
    fun docx(input: InputStream): List<Page> {
        val d = Importer.zip(input) { it == "word/document.xml" }["word/document.xml"] ?: throw IllegalArgumentException("This is not a Word .docx file")
        return split(plain(String(d).replace(Regex("</w:p>|<w:br/>"), "\n").replace("<w:tab/>", " ")))
    }
    /** Cuts long text into page-sized pieces at line ends. */
    fun split(t: String, size: Int = 2500): List<Page> { val out = ArrayList<Page>(); val b = StringBuilder(); for (l in t.lines()) { if (b.length + l.length > size && b.isNotEmpty()) { out += Page("", b.toString().trim()); b.clear() }; b.append(l).append('\n') }; if (b.isNotBlank()) out += Page("", b.toString().trim()); return out }
}
