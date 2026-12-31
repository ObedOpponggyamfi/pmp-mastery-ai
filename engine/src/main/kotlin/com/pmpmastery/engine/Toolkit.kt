package com.pmpmastery.engine

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A project document: single-line details, then a table. [starter] rows are filled in for checklists and breakdowns. */
data class Template(val id: String, val title: String, val about: String, val fields: List<String>, val columns: List<String>, val starter: List<List<String>> = emptyList())
data class Doc(val fields: Map<String, String> = emptyMap(), val rows: List<List<String>> = emptyList())

object Toolkit {
    private fun t(id: String, title: String, about: String, fields: String, columns: String, starter: List<String> = emptyList()) =
        Template(id, title, about, fields.split("|"), columns.split("|"), starter.map { it.split("|") })
    val all = listOf(
        t("charter", "Project charter", "Authorises the project and names its purpose, limits and leader.", "Project name|Sponsor|Project manager|Purpose|Objectives and success measures|High-level scope|Out of scope|Budget limit|Target date|Approval", "Key milestone|Target date"),
        t("stakeholders", "Stakeholder register", "Who is affected, what matters to them and how to engage them.", "Project name|Owner", "Name|Role|Interest|Influence|Current engagement|Wanted engagement|Action"),
        t("risks", "Risk register", "Uncertain events, their owners and responses.", "Project name|Owner|Scoring rule", "Risk|Cause|Effect|Probability|Impact|Owner|Response|Status"),
        t("issues", "Issue log", "Problems that are happening now.", "Project name|Owner", "Issue|Raised on|Priority|Owner|Action|Due|Status"),
        t("changes", "Change log", "Every change request and its decision.", "Project name|Approval limits", "No.|Request|Requested by|Impact|Decision|Decided by|Date"),
        t("comms", "Communications management plan", "Who needs what information, when and how.", "Project name|Owner|Where records are kept", "Audience|Information|Purpose|Frequency|Channel|Sender"),
        t("raci", "RACI matrix", "Who is Responsible, Accountable, Consulted and Informed. Give each activity one Accountable.", "Project name", "Activity|Responsible|Accountable|Consulted|Informed"),
        t("wbs", "Work breakdown structure", "The whole scope broken into deliverables small enough to estimate.", "Project name", "Code|Deliverable|Work package|Owner", listOf("1|Project||", "1.1|||", "1.2|||")),
        t("schedule", "Project schedule", "Activities, durations and what each one follows.", "Project name|Start date|Target finish", "Activity|Duration (days)|Follows|Start|Finish|Owner|% done"),
        t("budget", "Budget tracker", "Planned, earned and actual cost for each item.", "Project name|Currency|Contingency reserve|Management reserve", "Item|Planned|Earned|Actual|Note"),
        t("lessons", "Lessons-learned register", "What happened and what to do next time, recorded as you go.", "Project name", "Date|What happened|Effect|What to do next time|Owner"),
        t("closure", "Project closure checklist", "Confirms the work is accepted, handed over and recorded.", "Project name|Closed by|Closing date", "Check|Done|Note",
            listOf("Deliverables formally accepted", "Operations team trained and support agreed", "Contracts closed and payments settled", "Final report shared", "Benefit measures and owners agreed", "Lessons recorded", "Records archived", "Resources released", "Team thanked").map { "$it||" }),
        t("backlog", "Agile product backlog", "Ordered list of what the product needs.", "Product|Product owner|Definition of done", "Order|Item|Value|Size|Acceptance criteria|Status"),
        t("sprint", "Sprint planning worksheet", "The goal, capacity and chosen work for one sprint.", "Sprint|Sprint goal|Dates|Capacity|Recent velocity", "Item|Size|Tasks|Owner|Status"),
    )
    fun template(id: String) = all.firstOrNull { it.id == id }
    fun blank(t: Template) = Doc(emptyMap(), t.starter.ifEmpty { listOf(List(t.columns.size) { "" }) })

    fun write(d: Doc): String = Json.write(mapOf("fields" to d.fields, "rows" to d.rows))
    fun read(s: String): Doc { val m = Json.parse(s).obj(); return Doc(m["fields"].obj().mapValues { "${it.value ?: ""}" }, m["rows"].arr().map { r -> r.arr().map { "${it ?: ""}" } }) }

    fun csv(t: Template, d: Doc): String {
        // A leading quote stops a spreadsheet from running a cell as a formula.
        fun esc(s: String): String { val x = if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s; return if (x.any { it in ",\"\n\r;" }) "\"" + x.replace("\"", "\"\"") + "\"" else x }
        return buildString { t.fields.forEach { append(esc(it)).append(',').append(esc(d.fields[it].orEmpty())).append("\r\n") }; append("\r\n")
            append(t.columns.joinToString(",") { esc(it) }).append("\r\n"); d.rows.forEach { r -> append(t.columns.indices.joinToString(",") { esc(r.getOrElse(it) { "" }) }).append("\r\n") } }
    }

    /** A plain Word document: title, details, then the table. */
    fun docx(t: Template, title: String, d: Doc): ByteArray {
        fun x(s: String) = s.filter { it >= ' ' || it == '\n' || it == '\t' }.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        fun run(s: String, bold: Boolean = false, size: Int = 22) = "<w:r><w:rPr>${if (bold) "<w:b/>" else ""}<w:sz w:val=\"$size\"/></w:rPr>" + x(s).split("\n").joinToString("<w:br/>") { "<w:t xml:space=\"preserve\">$it</w:t>" } + "</w:r>"
        fun p(s: String, bold: Boolean = false, size: Int = 22) = "<w:p>${run(s, bold, size)}</w:p>"
        val width = 14400 / t.columns.size
        fun row(c: List<String>, head: Boolean) = "<w:tr>" + (if (head) "<w:trPr><w:tblHeader/></w:trPr>" else "") + c.joinToString("") { "<w:tc><w:tcPr><w:tcW w:w=\"$width\" w:type=\"dxa\"/></w:tcPr>${p(it, head, 18)}</w:tc>" } + "</w:tr>"
        val borders = listOf("top", "left", "bottom", "right", "insideH", "insideV").joinToString("") { "<w:$it w:val=\"single\" w:sz=\"4\" w:color=\"808080\"/>" }
        val body = p(title, true, 32) + p(t.title, false, 20) + t.fields.joinToString("") { "<w:p>${run("$it: ", true)}${run(d.fields[it].orEmpty())}</w:p>" } + p("") +
            "<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\"/><w:tblBorders>$borders</w:tblBorders></w:tblPr><w:tblGrid>" + "<w:gridCol w:w=\"$width\"/>".repeat(t.columns.size) + "</w:tblGrid>" +
            row(t.columns, true) + d.rows.joinToString("") { r -> row(t.columns.indices.map { r.getOrElse(it) { "" } }, false) } + "</w:tbl>"
        // Landscape A4, so wide registers fit.
        val doc = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>$body<w:p/><w:sectPr><w:pgSz w:w=\"16838\" w:h=\"11906\" w:orient=\"landscape\"/><w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\"/></w:sectPr></w:body></w:document>"
        val types = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>"
        val rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>"
        val out = ByteArrayOutputStream(); ZipOutputStream(out).use { z -> listOf("[Content_Types].xml" to types, "_rels/.rels" to rels, "word/document.xml" to doc).forEach { (n, s) -> z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }
}
