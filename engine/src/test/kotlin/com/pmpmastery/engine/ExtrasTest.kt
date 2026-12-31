package com.pmpmastery.engine

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ExtrasTest {
    @Test fun toolkitDocumentsRoundTripAndExport() {
        assertEquals(14, Toolkit.all.size); assertEquals(14, Toolkit.all.map { it.id }.toSet().size)
        Toolkit.all.forEach { t -> t.starter.forEach { assertEquals(t.id, t.columns.size, it.size) } }
        val t = Toolkit.template("risks")!!; val d = Doc(mapOf("Project name" to "Haul road <A&B>"), listOf(listOf("=HYPERLINK(1)", "Rain, heavy")))
        assertEquals(d, Toolkit.read(Toolkit.write(d)))
        val csv = Toolkit.csv(t, d); assertTrue(csv.contains("'=HYPERLINK(1)")); assertTrue(csv.contains("\"Rain, heavy\""))
        val text = BookText.docx(Toolkit.docx(t, "My register", d).inputStream()).joinToString("\n") { it.text }
        assertTrue(text, text.contains("Haul road <A&B>")); assertTrue(text.contains("My register"))
    }

    @Test fun labContentIsSound() {
        val dir = File(System.getenv("CONTENT_DIR") ?: "../app/src/main/assets/content")
        val labs = Json.parse(File(dir, "labs.json").readText()).obj()
        assertEquals(5, labs["labs"].arr().size); assertTrue(labs["trainer"].arr().size >= 12)
        val tasks = labs["nodes"].arr().flatMap { it.obj()["tasks"].arr() }
        assertTrue(tasks.all { Blueprint2026.task("$it") != null })
    }
}
