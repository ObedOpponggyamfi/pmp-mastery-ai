package com.pmpmastery.engine

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ExtrasTest {
    @Test fun aYearOnImportNeedsASource() {
        val head = "id,task,approach,difficulty,stem,option_a,option_b,option_c,correct,why_a,why_b,why_c,explanation,source,year,publication"
        var n = 0
        fun row(y: String, p: String) = "X-${++n},R10,predictive,beginner,Which response moves a risk to another party?,Transfer,Accept,Avoid,a,It moves,It stays,It removes,Transfer moves the effect to another party.,Own notes,$y,$p"
        val r = Importer.fromSheet(Importer.csv("$head\n${row("2014", "")}\n${row("2014", "Course notes")}\n${row("", "")}\n${row("1999", "Notes")}"))
        assertFalse(r[0].ok); assertTrue("${r[1].issues}", r[1].ok); assertEquals("2014", r[1].meta["year"]); assertTrue(r[2].ok); assertFalse(r[3].ok)
        assertEquals(Era.E2010, Era.ofYear(2015)); assertEquals(Era.E2016, Era.ofYear(2016)); assertEquals(Era.E2021, Era.ofYear(2025)); assertEquals(Era.E2026, Era.ofYear(2026))
    }

    @Test fun toolkitDocumentsRoundTripAndExport() {
        assertEquals(14, Toolkit.all.size); assertEquals(14, Toolkit.all.map { it.id }.toSet().size)
        Toolkit.all.forEach { t -> t.starter.forEach { assertEquals(t.id, t.columns.size, it.size) } }
        val t = Toolkit.template("risks")!!; val d = Doc(mapOf("Project name" to "Haul road <A&B>"), listOf(listOf("=HYPERLINK(1)", "Rain, heavy")))
        assertEquals(d, Toolkit.read(Toolkit.write(d)))
        val csv = Toolkit.csv(t, d); assertTrue(csv.contains("'=HYPERLINK(1)")); assertTrue(csv.contains("\"Rain, heavy\""))
        val text = BookText.docx(Toolkit.docx(t, "My register", d).inputStream()).joinToString("\n") { it.text }
        assertTrue(text, text.contains("Haul road <A&B>")); assertTrue(text.contains("My register"))
    }

    @Test fun everyCurrentQuestionHasATopic() {
        Blueprint2026.tasks.forEach { t -> Approach.entries.forEach { assertTrue(Archive.topic(t.code, it) in Archive.TOPICS) } }
    }

    @Test fun periodAndLabContentIsSound() {
        val dir = File(System.getenv("CONTENT_DIR") ?: "../app/src/main/assets/content")
        val h = Json.parse(File(dir, "history.json").readText()).obj()
        val qs = h["questions"].arr().map { Codec.fromMap(it.obj()) }
        assertTrue(qs.isNotEmpty()); qs.forEach { q -> assertTrue("${q.id} ${Validator.check(q)}", Validator.check(q).none { it.level == Issue.Level.ERROR }); assertFalse(q.status.human) }
        assertEquals(qs.map { it.id }.toSet(), h["provenance"].arr().map { it.obj().s("questionId") }.toSet())
        val longest = qs.count { q -> val c = q.options.first { it.correct }.text.length; q.options.all { it.correct || it.text.length < c } }
        assertTrue("right answer is the longest in $longest of ${qs.size}", longest * 2 <= qs.size)
        val labs = Json.parse(File(dir, "labs.json").readText()).obj()
        assertEquals(5, labs["labs"].arr().size); assertTrue(labs["trainer"].arr().size >= 12)
        val tasks = labs["nodes"].arr().flatMap { it.obj()["tasks"].arr() }
        assertTrue(tasks.all { Blueprint2026.task("$it") != null })
    }
}
