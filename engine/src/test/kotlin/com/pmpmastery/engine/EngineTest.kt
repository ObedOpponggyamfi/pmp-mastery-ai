package com.pmpmastery.engine

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    private fun q(id: String, fmt: Format, opts: List<Option>, ans: Double? = null) = Question(id, "R5", approach = Approach.HYBRID, difficulty = Difficulty.ADVANCED, format = fmt, category = Category.APPLICATION, environment = Environment.MINING, stem = "A supplier for the $id crusher is late. Choose two?", options = opts, answer = ans, tolerance = 0.01, explanation = "Because the contract says how to handle a late delivery.", source = "x", example = "x", concept = "x")
    private fun o(k: String, c: Boolean = false, m: String? = null) = Option(k, "Option $k", c, "why $k", m)
    private fun bank(n: Int): List<QRef> { val t = Blueprint2026.tasks; val e = Environment.entries; return (0 until n).map { i -> QRef("q$i", t[i % 26].code, if (i % 5 < 2) Approach.PREDICTIVE else if (i % 5 < 4) Approach.AGILE else Approach.HYBRID, Difficulty.entries[i / 7 % 4], Format.SINGLE, e[i % 9]) } }

    @Test fun scoresEveryFormat() {
        val s = q("s", Format.SINGLE, listOf(o("a"), o("b", true), o("c"))); assertTrue(Scoring.isCorrect(s, "b")); assertFalse(Scoring.isCorrect(s, "a")); assertFalse(Scoring.isCorrect(s, null)); assertFalse(Scoring.isCorrect(s, ""))
        val m = q("m", Format.MULTI, listOf(o("a", true), o("b"), o("c", true), o("d"))); assertTrue(Scoring.isCorrect(m, "c,a")); assertFalse(Scoring.isCorrect(m, "a")); assertFalse(Scoring.isCorrect(m, "a,b,c")); assertEquals(0.5, Scoring.partial(m, "a"), 1e-9); assertFalse(Scoring.answered(m, "a"))
        val r = q("r", Format.ORDERING, listOf(o("a"), o("b"), o("c"))); assertTrue(Scoring.isCorrect(r, "a,b,c")); assertFalse(Scoring.isCorrect(r, "b,a,c"))
        val x = q("x", Format.MATCHING, listOf(o("a", m = "one"), o("b", m = "two"), o("c", m = "one"))); assertTrue(Scoring.isCorrect(x, "a=a;b=b;c=c")); assertTrue("same text on the right counts", Scoring.isCorrect(x, "a=c;b=b;c=a")); assertFalse(Scoring.isCorrect(x, "a=b;b=a;c=c"))
        val n = q("n", Format.NUMERIC, emptyList(), 0.8); assertTrue(Scoring.isCorrect(n, "0.80")); assertTrue(Scoring.isCorrect(n, " $0.805 ")); assertFalse(Scoring.isCorrect(n, "0.9")); assertFalse(Scoring.isCorrect(n, "abc"))
        listOf(s, m, r, x, n).forEach { assertTrue(it.id, Scoring.isCorrect(it, Scoring.correctResponse(it))) }
    }
    @Test fun shufflingKeepsTheAnswer() {
        val s = q("s", Format.SINGLE, listOf(o("a"), o("b", true), o("c"), o("d"))); val seen = HashSet<Int>()
        for (i in 0L..200) { val d = Scoring.displayOrder(s, i); assertEquals(setOf("a", "b", "c", "d"), d.toSet()); seen += d.indexOf("b"); assertEquals(d, Scoring.displayOrder(s, i)) }
        assertEquals(setOf(0, 1, 2, 3), seen)
        val r = q("r", Format.ORDERING, listOf(o("a"), o("b"), o("c"))); for (i in 0L..200) assertNotEquals(listOf("a", "b", "c"), Scoring.displayOrder(r, i))
    }
    @Test fun fullExamFollowsTheOutline() {
        assertEquals(mapOf("P" to 59, "R" to 74, "B" to 47), Selector.quota(180, mapOf("P" to 33, "R" to 41, "B" to 26)))
        val b = bank(10_000); val by = b.associateBy { it.id }
        val e = Selector(7).exam(b, Pick(180)); val ids = e.flatten(); assertEquals(180, ids.size); assertEquals("no repeats", 180, ids.toSet().size)
        val d = ids.groupingBy { domainOf(by[it]!!.task) }.eachCount(); assertEquals(59, d["P"]); assertEquals(74, d["R"]); assertEquals(47, d["B"])
        val pred = ids.count { by[it]!!.approach == Approach.PREDICTIVE }; assertTrue("predictive $pred", pred in 70..74)
        assertTrue("every task appears", ids.map { by[it]!!.task }.toSet().size == 26)
    }
    @Test fun caseSetsStayTogetherAndComeFirst() {
        val b = bank(600).toMutableList(); for (c in 0 until 12) for (k in 0 until 4) b += QRef("c$c-$k", listOf("P2", "R5", "B5", "R8")[k], Approach.HYBRID, Difficulty.ADVANCED, Format.SINGLE, Environment.MINING, caseId = "c$c")
        val e = Selector(3).exam(b, Pick(180)); assertEquals(3, e.size); assertEquals(40, e[0].size); assertTrue(e[0].all { it.startsWith("c") }); assertTrue(e[1].none { it.startsWith("c") && it != "" })
        e[0].chunked(4).forEach { assertEquals(1, it.map { x -> x.substringBefore('-') }.toSet().size) }; assertEquals(70, e[1].size); assertEquals(70, e[2].size)
    }
    @Test fun filtersAndExposure() {
        val now = 1_000_000_000_000L; val b = bank(500); val s = Selector(1, now)
        val f = s.practice(b, Pick(20, domains = setOf("B"), difficulties = setOf(Difficulty.EXPERT), approaches = setOf(Approach.AGILE))); val by = b.associateBy { it.id }
        assertTrue(f.isNotEmpty() && f.all { by[it]!!.let { x -> x.task[0] == 'B' && x.difficulty == Difficulty.EXPERT && x.approach == Approach.AGILE } })
        val seen = b.mapIndexed { i, x -> if (i < 400) x.copy(attempts = 1, lastCorrect = true, lastAt = now - 3600_000) else x }
        assertTrue("unseen first", s.practice(seen, Pick(50)).all { id -> id.drop(1).toInt() >= 400 }); assertEquals(100, s.practice(seen, Pick(500, Mode.NEW)).size); assertEquals(400, s.practice(seen, Pick(500, Mode.ANSWERED)).size)
        val miss = b.mapIndexed { i, x -> if (i % 10 == 0) x.copy(attempts = 2, wrong = 2, lastCorrect = false, lastAt = now - 9 * Spacing.DAY) else x }; assertEquals(50, s.practice(miss, Pick(500, Mode.INCORRECT)).size)
        assertTrue(s.practice(b.map { it.copy(status = Status.RETIRED) }, Pick(5)).isEmpty()); assertTrue(s.practice(b, Pick(5, approvedOnly = true)).isEmpty())
        val t = System.nanoTime(); val big = bank(20_000); repeat(5) { Selector(it.toLong()).exam(big, Pick(180)) }; assertTrue("20,000 questions", (System.nanoTime() - t) / 5e6 < 800)
    }
    @Test fun spacing() {
        var r = Review(); var t = 0L; r = Spacing.next(r, false, t); assertEquals(Spacing.DAY, r.dueAt); r = Spacing.next(r, false, t); r = Spacing.next(r, false, t); assertEquals(3, r.wrong)
        var easy = Review(); val gaps = ArrayList<Double>(); repeat(12) { easy = Spacing.next(easy, true, t); gaps += easy.intervalDays; r = Spacing.next(r, true, t); assertTrue("missed items return sooner", r.intervalDays <= easy.intervalDays) }
        assertEquals(gaps, gaps.sorted()); assertEquals("never disappears", 120.0, gaps.last(), 1e-9); assertTrue(Spacing.mastered(easy))
    }
    @Test fun earnedValueFigures() {
        fun v(id: String, vararg p: Pair<String, Double>) = Formulas.all.first { it.id == id }.run(p.toMap()).getOrThrow().value
        assertEquals(-45_000.0, v("cv", "ev" to 180e3, "ac" to 225e3), 1e-9); assertEquals(0.8, v("cpi", "ev" to 180e3, "ac" to 225e3), 1e-9); assertEquals(0.9, v("spi", "ev" to 180e3, "pv" to 200e3), 1e-9)
        assertEquals(625e3, v("eac", "bac" to 500e3, "cpi" to 0.8), 1e-6); assertEquals(545e3, v("eac2", "ac" to 225e3, "bac" to 500e3, "ev" to 180e3), 1e-9); assertEquals(320.0 / 275, v("tcpi", "bac" to 500e3, "ev" to 180e3, "ac" to 225e3), 1e-9)
        assertEquals(10.0, v("pert", "o" to 6.0, "m" to 9.0, "p" to 18.0), 1e-9); assertEquals(11.0, v("tri", "o" to 6.0, "m" to 9.0, "p" to 18.0), 1e-9); assertEquals(28.0, v("chan", "n" to 8.0), 1e-9); assertEquals(6.0, v("vel", "p" to 170.0, "v" to 32.0), 1e-9); assertEquals(100e3, v("pvm", "fv" to 121e3, "r" to 10.0, "n" to 2.0), 1e-6)
        assertTrue(Formulas.all.first { it.id == "cpi" }.run(mapOf("ev" to 1.0, "ac" to 0.0)).isFailure); assertTrue(Formulas.all.first { it.id == "cpi" }.run(mapOf("ev" to 1.0)).isFailure)
        for (f in Formulas.all) for (s in 0L..60) { val d = Formulas.drill(f, s); assertTrue(f.id + Validator.check(d), Validator.ok(d)); assertEquals(1, d.options.count { it.correct }) }
    }
    @Test fun criticalPath() {
        val n = Cpm.solve(listOf(Activity("A", 3.0, listOf()), Activity("B", 5.0, listOf("A")), Activity("C", 2.0, listOf("A")), Activity("D", 4.0, listOf("B", "C")), Activity("E", 1.0, listOf("C"))))
        assertEquals(12.0, n.duration, 1e-9); assertEquals(listOf(listOf("A", "B", "D")), n.critical); val c = n.nodes.first { it.id == "C" }; assertEquals(3.0, c.total, 1e-9); assertEquals(0.0, c.free, 1e-9); val e = n.nodes.first { it.id == "E" }; assertEquals(6.0, e.total, 1e-9); assertEquals(6.0, e.free, 1e-9)
        assertThrows(IllegalArgumentException::class.java) { Cpm.solve(listOf(Activity("A", 1.0, listOf("B")), Activity("B", 1.0, listOf("A")))) }
    }
    @Test fun readinessIsHonest() {
        val now = 2_000_000_000_000L; val none = Analytics.readiness(emptyList(), emptyList(), now); assertEquals(0, none.index); assertFalse(none.enough); assertEquals(100, none.parts.sumOf { it.weight })
        val t = Blueprint2026.tasks; val good = (0 until 400).map { Attempt("q${it % 300}", t[it % 26].code, Approach.AGILE, Difficulty.ADVANCED, it % 8 != 0, now - (400 - it) * Spacing.DAY / 8, 70_000) }
        val g = Analytics.readiness(good, listOf(Mock(now, 180, 150, 180, 1, 2)), now); assertTrue("${g.index}", g.index > 75 && g.enough); val bad = Analytics.readiness(good.map { it.copy(correct = it.at % 3 == 0L) }, emptyList(), now); assertTrue(bad.index < 45 && !bad.enough)
        val weak = good.map { if (it.task == "R5") it.copy(correct = false) else it }; assertEquals("R5", Analytics.weakTasks(weak, now).first().first.key); assertTrue(Analytics.weakTasks(listOf(good[1].copy(correct = false)), now).isEmpty())
    }
    @Test fun importsAndExports() {
        val s = q("s1", Format.SINGLE, listOf(o("a"), o("b", true), o("c"))); val m = q("m1", Format.MATCHING, listOf(o("a", m = "one"), o("b", m = "two, \"quoted\""), o("c", m = "three"))); val r = q("r1", Format.ORDERING, listOf(o("a"), o("b"), o("c"))); val n = q("n1", Format.NUMERIC, emptyList(), 0.8)
        val back = Importer.fromSheet(Importer.csv(Importer.toCsv(listOf(s, m, r, n)))); assertEquals(4, back.size); back.forEach { assertTrue("${it.issues}", it.ok) }
        assertEquals("b", back[0].question!!.options.first { it.correct }.key); assertEquals("two, \"quoted\"", back[1].question!!.options[1].match); assertEquals(0.8, back[3].question!!.answer!!, 1e-9)
        val js = Importer.fromJson(Json.write(mapOf("questions" to listOf(s.copy(status = Status.APPROVED), m).map { Codec.toMap(it) }))); assertTrue(js.rows.all { it.ok }); assertEquals("an import never arrives approved", Status.DRAFT, js.rows[0].question!!.status)
        val bad = Importer.fromSheet(Importer.csv("id,task,approach,difficulty,question,a,b,c,correct,explanation\nx,ZZ,agile,expert,Some question here?,1,2,3,a,no\ny,P1,agile,expert,Some question here?,1,2,3,,short")); assertTrue(bad.none { it.ok }); assertTrue(bad[0].issues[0].message.contains("task")); assertTrue(bad[1].issues.any { it.message.contains("exactly one correct") })
        val dup = Importer.markDuplicates(back, listOf(s)); assertEquals("s1", dup[0].duplicateOf)
        assertEquals(mapOf("a" to listOf(1.5, "é\n\"", null, true)), Json.parse(" {\"a\":[1.5,\"\\u00e9\\n\\\"\",null,true]} ")); assertThrows(IllegalArgumentException::class.java) { Json.parse("{\"a\":}") }
    }
    @Test fun nearDuplicates() {
        fun mk(id: String, stem: String) = q(id, Format.SINGLE, listOf(Option("a", "Raise a change request for review", true), o("b"), o("c"))).copy(stem = stem)
        val a = mk("1", "A drilling contractor reports that 40 holes were drilled outside the approved boundary. What should happen next on the programme?"); val b = mk("2", "A drilling contractor reports that 95 holes were drilled outside the approved boundary. What should happen next on the programme?"); val c = mk("3", "The hospital wants the new ward opened before winter although testing is incomplete. How is the request handled?")
        val d = Validator.duplicates(listOf(a, b, c)); assertEquals(1, d.size); assertEquals("1" to "2", d[0].a to d[0].b)
    }
    @Test fun planner() {
        val s = LocalDate.of(2027, 1, 4)
        for (len in listOf(30L, 60L, 90L, 120L)) for (min in listOf(30, 60, 120)) { val p = Planner.build(PlanSetup(s, s.plusDays(len), min, DayOfWeek.entries.toSet(), weakest = "B")); val l = p.flatMap { it.items }
            assertEquals("all lessons $len/$min", 26, l.filter { it.kind == StudyKind.LESSON }.map { it.ref }.toSet().size); assertTrue("mock $len/$min", l.any { it.kind == StudyKind.MOCK }); assertTrue(p.last().items.none { it.kind == StudyKind.MOCK }); assertTrue(p.all { it.items.isNotEmpty() && it.date.isBefore(s.plusDays(len)) }) }
        val adapted = Planner.build(PlanSetup(s, s.plusDays(40), 60, setOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY)), weak = listOf("R5"), done = Blueprint2026.tasks.map { it.code }.toSet()); assertTrue(adapted.flatMap { it.items }.none { it.kind == StudyKind.LESSON }); assertTrue(adapted.flatMap { it.items }.any { it.ref == "R5" }); assertTrue(adapted.all { it.date.dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY) })
    }
    @Test fun modelDraftsAreParsedAndChecked() {
        val out = "Q: A shutdown planner finds two crews booked for one crane on the same day. What should the project manager do first?\nA: Review the constraint with both crews\nB: Cancel one crew\n**C:** Escalate to the sponsor\nD: Hire a second crane\nCORRECT: A\nWHYA: It finds the facts.\nWHYB: Too early.\nWHYC: Within the team's power.\nWHYD: Costly before analysis.\nEXPLAIN: Look at the constraint before acting on it, then choose.\nCONCEPT: Resource conflict\nEXAMPLE: Two crews agree a split shift."
        val d = Drafts.parse(out, "g1", "R4", Difficulty.ADVANCED, Approach.PREDICTIVE, Environment.MINING); assertTrue("${Validator.check(d)}", Validator.ok(d)); assertEquals(Status.DRAFT, d.status); assertFalse(Validator.ok(Drafts.parse("Q: short\nCORRECT: B", "g2", "R4", Difficulty.ADVANCED, Approach.AGILE, Environment.IT)))
    }
}
