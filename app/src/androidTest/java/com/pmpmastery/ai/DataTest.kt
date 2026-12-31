package com.pmpmastery.ai

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pmpmastery.ai.app.AppContainer
import com.pmpmastery.ai.content_engine.ImportWork
import com.pmpmastery.ai.core.data.*
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.engine.*
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataTest {
    private val c: Context = InstrumentationRegistry.getInstrumentation().targetContext; private val assets = InstrumentationRegistry.getInstrumentation().context.assets
    private fun fresh(n: String): AppContainer { c.deleteDatabase(n); return open(n) }
    private fun open(n: String): AppContainer = AppContainer(c, n).also { a -> a.start(); runBlocking { withTimeout(90_000) { while (a.ready.value == null) delay(50) } }; assertEquals("", a.ready.value) }
    private fun log(s: String) = println("RESULT $s")
    private fun copy(n: String): Uri { val f = File(c.cacheDir, n); assets.open(n).use { i -> f.outputStream().use { i.copyTo(it) } }; return Uri.fromFile(f) }

    @Test fun contentIsCompleteAndRepeatStartChangesNothing() = runBlocking { val t = SystemClock.elapsedRealtime(); val a = fresh("t1.db"); log("first start with content: ${SystemClock.elapsedRealtime() - t} ms"); val q = a.db.questions(); val n = q.count(); assertTrue(n >= 248); assertEquals(26, a.db.outline().watchTasks().first().size); assertEquals(26, a.db.content().watchLessons().first().size); assertTrue(a.db.content().cards().size >= 95)
        val all = a.questions.allQuestions(); assertTrue(all.all { Validator.ok(it) }); assertEquals("period questions are loaded", 34, a.db.history().all().size); assertEquals("and are not counted towards the bank", n + 34, all.size); assertTrue(all.none { it.status.human }); all.forEach { assertTrue(it.id, Scoring.isCorrect(it, Scoring.correctResponse(it))) }
        val x = all.first(); a.questions.edit(x.copy(stem = x.stem + " (my edit)")); a.settings.set("content", "old"); a.db.close(); val b = open("t1.db"); assertEquals(n, b.db.questions().count()); val y = b.questions.get(x.id)!!; assertTrue("an edit survives an update", y.stem.endsWith("(my edit)")); assertEquals(2, y.revision); assertEquals(Status.DRAFT, y.status); assertEquals(1, b.db.questions().versions(x.id).size); assertTrue("drafts stay out of practice", b.questions.refs().none { it.id == x.id }); b.db.close() }

    @Test fun answersBuildHistoryMistakesAndReviews() = runBlocking { val a = fresh("t2.db"); val ids = a.questions.pick(Pick(12)); assertEquals(12, ids.toSet().size); val qs = a.questions.get(ids); val now = System.currentTimeMillis()
        qs.forEachIndexed { i, q -> val ok = a.questions.record(q, if (i % 3 == 0) "zz" else Scoring.correctResponse(q), 60_000, null, now); assertEquals(i % 3 != 0, ok) }; a.questions.record(qs[0], null, 0, null)
        val d = a.db.practice(); assertEquals(4, d.bank("INCORRECT", now).size); assertEquals(1, d.bank("SKIPPED", now).size); assertEquals(0, d.bank("DUE", now).size); assertEquals(4, d.bank("DUE", now + 25 * 3600_000).size); a.questions.record(qs[0], "zz", 5_000, null, now); assertEquals(1, d.bank("REPEATED", now).size)
        a.questions.mark(ids[1], bookmarked = true); assertEquals(ids[1], d.bank("BOOKMARKED", now).single().questionId); assertEquals(13, a.questions.attempts().size); assertTrue(a.questions.pick(Pick(100, Mode.INCORRECT)).toSet() == setOf(ids[0], ids[3], ids[6], ids[9])); assertTrue(a.questions.pick(Pick(50, Mode.NEW)).none { it in ids })
        val s = a.study.snapshot(); assertEquals(8.0 / 13, s.accuracy, 1e-9); assertFalse(s.readiness!!.enough); a.db.close() }

    @Test fun fullExamSurvivesBeingClosed() = runBlocking { var a = fresh("t3.db"); val id = a.exams.start(ExamSpec("Full mock exam", Pick(180, Mode.EXAM), 240, true))!!; var x = a.exams.load(id)!!; assertEquals(180, x.items.size); assertEquals(3, x.sections); assertEquals(240 * 60_000L, x.session.limitMs); assertEquals(180, x.items.map { it.questionId }.toSet().size)
        val d = x.items.groupingBy { domainOf(x.questions[it.questionId]!!.task) }.eachCount(); assertEquals(59, d["P"]); assertEquals(74, d["R"]); assertEquals(47, d["B"]); assertTrue("cases come first", x.items.filter { it.section == 0 }.all { x.questions[it.questionId]!!.caseId != null })
        x.items.take(50).forEachIndexed { i, q -> a.exams.save(q.copy(response = if (i % 2 == 0) Scoring.correctResponse(x.questions[q.questionId]!!) else "zz", flagged = i < 5, changes = if (i < 3) 1 else 0, ms = 70_000)) }; a.exams.tick(id, 3_500_000, 49)
        a.db.close(); a = open("t3.db"); val act = a.exams.active.first()!!; assertEquals(id, act.id); x = a.exams.load(id)!!; assertEquals(50, x.items.count { it.response != null }); assertEquals(5, x.items.count { it.flagged }); assertEquals(3_500_000, x.session.usedMs); assertEquals(49, x.session.position)
        val b = a.exams.startBreak(x.session); assertEquals(1, b.section); assertNotNull(b.onBreakSince); a.db.close(); a = open("t3.db"); x = a.exams.load(id)!!; assertNotNull("a break survives too", x.session.onBreakSince); a.exams.endBreak(x.session)
        assertTrue(a.exams.submit(id, 9_000_000)); assertFalse("cannot be marked twice", a.exams.submit(id, 9_000_000)); val r = a.exams.report(id)!!; assertEquals(25, r.result.correct); assertEquals(50, r.result.answered); assertEquals(5, r.result.flagged); assertEquals(3, r.result.changed); assertEquals(180, r.domains.sumOf { it.attempts }); assertEquals(50, a.questions.attempts().size); assertNull(a.exams.active.first()); assertEquals(130, a.db.practice().bank("SKIPPED", 0).size); a.db.close() }

    @Test fun planAdaptsToProgress() = runBlocking { val a = fresh("t4.db"); val t = LocalDate.now(); a.study.create(PlanSetup(t, t.plusDays(60), 60, DayOfWeek.entries.toSet())); val p = a.study.dao.current()!!; val i = a.study.dao.items(p.id); assertEquals(26, i.count { it.kind == StudyKind.LESSON }); val first = i.first { it.kind == StudyKind.LESSON }
        a.db.content().progress(StudyProgress(first.ref, 0, 1, 1)); a.study.finished(StudyKind.LESSON, first.ref); assertNotNull(a.study.dao.items(p.id).first { it.id == first.id }.doneAt); assertTrue(a.study.adapt()); val n = a.study.dao.items(p.id); assertEquals("finished lessons drop out", 25, n.count { it.kind == StudyKind.LESSON && it.doneAt == null }); assertTrue(n.any { it.id == first.id }); a.db.close() }

    @Test fun importsCheckEveryRow() = runBlocking { val a = fresh("t5.db"); val w = ImportWork(a)
        for (n in listOf("questions-sample.csv", "questions-sample.xlsx")) { val l = w.read(n, assets.open(n).readBytes()); assertEquals(n, 4, l.rows.size); assertEquals("$n ${l.rows.flatMap { it.issues }}", 3, l.rows.count { it.ok }); assertTrue(l.rows[3].issues[0].message.contains("task")) }
        val l = w.read("x", assets.open("questions-sample.csv").readBytes()); assertEquals(3, w.save(l)); assertEquals("repeats are caught", 0, w.read("x", assets.open("questions-sample.xlsx").readBytes()).rows.count { it.ok }); assertEquals(1, w.save(w.read("j", assets.open("questions-sample.json").readBytes())))
        assertEquals(Status.DRAFT, a.questions.get("SAMPLE-1")!!.status); a.questions.setStatus(listOf("SAMPLE-1"), Status.APPROVED, "You"); assertEquals(1, a.questions.tracker().approved); assertEquals(5.0, a.questions.get("SAMPLE-2")!!.answer!!, 0.0); val b = a.db.questions().batches().first { it.name == "x" }; assertTrue(a.questions.rollback(b.id)); assertNull(a.questions.get("SAMPLE-1")); assertNotNull(a.questions.get("SAMPLE-J1")); a.db.close() }

    @Test fun booksAreReadAndSearched() = runBlocking { val a = fresh("t6.db"); a.library.dir.listFiles()?.forEach { it.delete() }; assertEquals(emptyList<String>(), a.library.add(listOf("sample.pdf", "sample.epub", "sample.docx").map { copy(it) })); withTimeout(60_000) { while (a.db.library().all().any { it.state == "READING" }) delay(100) }
        val d = a.db.library().all().associateBy { it.type }; assertEquals("${d["pdf"]}", 5, d["pdf"]!!.pages); assertEquals("READY", d["pdf"]!!.state); val h = a.library.search("zephyrine valve"); assertEquals(1, h.size); assertEquals(1, h[0].page); assertTrue(a.library.search("marmalade").single().documentId == d["epub"]!!.id); assertTrue(a.library.search("periwinkle conv").single().documentId == d["docx"]!!.id); assertEquals(1, a.library.add(listOf(copy("questions-sample.xlsx"))).size); a.library.delete(d["pdf"]!!); assertTrue(a.library.search("zephyrine").isEmpty()); a.db.close() }

    @Test fun backupComesBack() = runBlocking { c.deleteDatabase("t7.db"); val a = AppContainer(c); a.start(); withTimeout(90_000) { while (a.ready.value == null) delay(50) }; a.settings.set("probe", "before"); val f = File(c.cacheDir, "b.zip"); f.createNewFile(); a.backup.save(Uri.fromFile(f)); assertTrue(f.length() > 50_000); assertNull(a.backup.check(Uri.fromFile(f))); File(c.cacheDir, "bad.zip").writeText("nonsense"); assertNotNull(a.backup.check(Uri.fromFile(File(c.cacheDir, "bad.zip")))); File(c.filesDir, "restore.db").delete()
        a.settings.set("probe", "after"); val raw = File(c.cacheDir, "u.db"); java.util.zip.ZipInputStream(f.inputStream()).use { z -> while (true) { val e = z.nextEntry ?: break; if (e.name == "data.db") raw.outputStream().use { z.copyTo(it) } } }; raw.copyTo(c.getDatabasePath("t7.db"), true); val b = open("t7.db"); assertEquals("before", b.settings.get("probe")); a.settings.set("probe", ""); b.db.close(); a.db.close() }

    @Test fun twentyThousandQuestionsStayQuick() = runBlocking { val a = fresh("t8.db"); val base = a.questions.allQuestions().filter { it.caseId == null }; val r = java.util.Random(4); val words = "ore pump crane permit sprint sponsor vendor budget valve shaft clinic portal bridge tunnel report design survey audit panel cable".split(' ')
        val many = (0 until 20_000 - a.db.questions().count()).map { i -> val q = base[i % base.size]; q.copy(id = "SPEED-$i", stem = (0 until 40).joinToString(" ") { words[r.nextInt(words.size)] + r.nextInt(400) }) }; var t = SystemClock.elapsedRealtime(); a.questions.save("speed", many); log("saving ${many.size} questions: ${SystemClock.elapsedRealtime() - t} ms"); assertEquals(20_000, a.db.questions().count())
        val now = System.currentTimeMillis(); many.take(20_000 - 300).chunked(2000).forEach { l -> a.db.practice().records(l.map { PerformanceRecord(questionId = it.id, sessionId = null, response = "a", correct = r.nextInt(3) > 0, ms = 60_000, at = now - r.nextInt(90) * 86_400_000L) }) }
        suspend fun time(n: String, limit: Long, f: suspend () -> Any?) { f(); var s = SystemClock.elapsedRealtime(); f(); f(); val e = (SystemClock.elapsedRealtime() - s) / 2; log("$n with 20,000 questions: $e ms"); assertTrue("$n took $e ms", e < limit) }
        time("choosing 20 practice questions", 3000) { a.questions.pick(Pick(20)) }; time("searching text", 1500) { a.db.questions().search("crane12", null, null, 60, 0) }; time("building a full exam", 8000) { a.exams.start(ExamSpec("x", Pick(180, Mode.EXAM), 240, true)) }; time("dashboard results from 19,700 answers", 4000) { a.study.snapshot() }; time("opening one question", 200) { a.questions.get("SPEED-9000") }
        t = SystemClock.elapsedRealtime(); val d = Validator.duplicates(a.questions.allQuestions()); log("duplicate check of 20,000 questions: ${SystemClock.elapsedRealtime() - t} ms, ${d.size} pairs"); a.db.close(); c.deleteDatabase("t8.db"); Unit }

    @Test fun theAppCannotUseTheInternet() { val p = c.packageManager.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions!!.toList(); assertFalse("android.permission.INTERNET" in p); assertFalse("android.permission.ACCESS_NETWORK_STATE" in p); try { java.net.Socket().use { it.connect(java.net.InetSocketAddress("8.8.8.8", 443), 2000) }; fail("a connection was possible") } catch (e: java.io.IOException) { log("network blocked: ${e.message}") } catch (e: SecurityException) { log("network blocked: ${e.message}") } }
}
