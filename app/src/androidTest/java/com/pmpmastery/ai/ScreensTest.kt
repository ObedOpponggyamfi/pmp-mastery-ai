package com.pmpmastery.ai

import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pmpmastery.ai.app.MainActivity
import com.pmpmastery.ai.app.PmpApp
import com.pmpmastery.ai.app.Run
import com.pmpmastery.engine.*
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/** Walks through the real app as a learner would. The tests run in name order and share one database, like days of use. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ScreensTest {
    @get:Rule val r = createAndroidComposeRule<MainActivity>()
    private val app get() = (r.activity.application as PmpApp).container
    private fun has(m: SemanticsMatcher, t: Long = 20_000) = r.waitUntil(t) { r.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
    private fun text(s: String, sub: Boolean = true, t: Long = 20_000) = has(hasText(s, sub), t)
    private fun see(s: String) { r.onNodeWithTag("list").performScrollToNode(hasText(s, true)); r.onAllNodes(hasText(s, true)).onFirst().assertIsDisplayed() }
    private fun click(s: String, sub: Boolean = false) { runCatching { r.onNodeWithTag("list").performScrollToNode(hasText(s, sub)) }; r.onAllNodes(hasText(s, sub) and hasClickAction()).onFirst().performClick() }
    private fun tag(s: String) { runCatching { r.onNodeWithTag("list").performScrollToNode(hasTestTag(s)) }; r.onNodeWithTag(s).performClick() }
    /** Waits until the list can reach a tag, including rows that are not on screen yet. */
    private fun to(s: String) = r.waitUntil(20_000) { runCatching { r.onNodeWithTag("list").performScrollToNode(hasTestTag(s)) }.isSuccess }
    private fun back() = r.onNodeWithContentDescription("Back").performClick()
    private fun menu(s: String) { r.onNodeWithContentDescription("Open menu").performClick(); r.waitForIdle(); r.onNodeWithTag("menu-$s").performScrollTo().performClick() }
    @Before fun ready() { r.waitUntil(90_000) { app.ready.value == "" }; r.waitForIdle() }

    @Test fun a_planAndDashboard() { text("Today"); Shots.take("01-first-day"); tag("makeplan"); text("When is your exam?"); Shots.take("02-plan-setup"); click("60 days"); tag("build"); text("days to go"); Shots.take("03-plan"); back(); text("Full plan"); Shots.take("04-home-with-plan") }

    @Test fun b_practiceEveryFormat() { val all = runBlocking { app.questions.allQuestions() }; val pick = Format.entries.map { f -> all.first { it.format == f && it.caseId == null } } + all.first { it.exhibit?.kind == "line" } + all.first { it.exhibit?.kind == "bars" }
        runBlocking { app.saveRun(Run("Every format", pick.map { it.id })) }; r.onNodeWithTag("tab-practice").performClick(); text("Continue where you stopped"); Shots.take("05-practice"); click("Continue where you stopped"); has(hasTestTag("check"))
        pick.forEachIndexed { i, q -> text(q.stem.take(40)); when (q.format) {
            Format.SINGLE, Format.POINT -> tag("option-${q.options.first { it.correct }.key}"); Format.MULTI -> q.options.filter { it.correct }.forEach { tag("option-${it.key}") }; Format.NUMERIC -> { tag("number"); r.onNodeWithTag("number").performTextInput(Scoring.fmt(q.answer!!)); androidx.test.espresso.Espresso.closeSoftKeyboard() }
            Format.MATCHING -> q.options.forEach { o -> tag("match-${o.key}"); r.waitForIdle(); r.onAllNodes(hasText(o.match!!) and hasAnyAncestor(isPopup())).onFirst().performClick(); r.waitForIdle() }
            Format.ORDERING -> repeat(12) { val now = q.options.map { it.key }.sortedBy { k -> r.onNodeWithTag("order-$k").fetchSemanticsNode().boundsInRoot.top }; val j = now.indices.firstOrNull { now[it] != q.options[it].key }; if (j != null) { tag("up-${q.options[j].key}"); r.waitForIdle() } } }
            r.waitForIdle(); Shots.take("06-${i + 1}-${q.format.name.lowercase()}${q.exhibit?.let { "-" + it.kind } ?: ""}"); r.onNodeWithTag("check").assertIsEnabled().performClick(); has(hasTestTag("next")); see("Correct"); if (i in listOf(0, 1, 2)) Shots.take("07-${i + 1}-reviewed"); r.onNodeWithTag("next").performClick() }
        text("${pick.size} of ${pick.size} correct"); Shots.take("08-set-finished"); assertEquals(pick.size, runBlocking { app.questions.attempts().size }) }

    @Test fun c_examWithBreaksAndRestart() { r.onNodeWithTag("tab-exam").performClick(); text("Start full exam"); Shots.take("09-exam-home"); tag("full"); click("Start"); text("Question 1 of 180"); Shots.take("10-exam-question"); val id = runBlocking { app.exams.active.first()!!.id }
        repeat(5) { i -> val x = runBlocking { app.exams.load(id)!! }; val q = x.questions[x.items[i].questionId]!!; if (q.format == Format.SINGLE) tag("option-${q.options.first { o -> o.correct }.key}") else if (q.format == Format.NUMERIC) { tag("number"); r.onNodeWithTag("number").performTextInput("1"); androidx.test.espresso.Espresso.closeSoftKeyboard() }; if (i == 2) r.onNodeWithTag("flag").performClick(); r.onNodeWithTag("next").performClick(); text("Question ${i + 2} of 180") }
        r.onNodeWithTag("grid").performClick(); text("All questions in this section"); Shots.take("11-exam-grid"); r.waitUntil(8000) { runBlocking { app.exams.load(id)!!.items.count { it.response != null } == 5 } }
        r.activityRule.scenario.recreate(); r.waitForIdle(); text("of 180"); val x = runBlocking { app.exams.load(id)!! }; assertEquals("answers survive a restart of the screen", 5, x.items.count { it.response != null }); assertTrue(x.items[2].flagged)
        if (r.onAllNodes(hasText("All questions in this section")).fetchSemanticsNodes().isEmpty()) r.onNodeWithTag("grid").performClick(); r.onNodeWithTag("submit").performClick(); text("End this section?"); click("End section and take a break"); text("The exam clock is stopped"); Shots.take("12-break"); r.onNodeWithTag("endbreak").performClick(); text("Question 41 of 180"); r.onNodeWithText("Previous").assertIsNotEnabled()
        r.onNodeWithTag("grid").performClick(); r.onNodeWithTag("submit").performClick(); click("End section and take a break"); has(hasTestTag("endbreak")); r.onNodeWithTag("endbreak").performClick(); text("Question 111 of 180"); r.onNodeWithTag("grid").performClick(); r.onNodeWithTag("submit").performClick(); text("Submit the exam?"); r.onAllNodes(hasText("Submit") and hasClickAction()).onLast().performClick(); text("Exam result", t = 40_000); text("Unanswered"); Shots.take("13-result"); see("Time and changes"); Shots.take("14-result-more"); assertEquals(180, runBlocking { app.exams.report(id)!!.result.total }) }

    @Test fun d_learnAndLesson() { r.onNodeWithTag("tab-learn").performClick(); text("lessons finished"); Shots.take("15-learn"); click("Manage conflicts", true); text("You will learn to"); Shots.take("16-lesson"); see("Exam traps"); Shots.take("17-lesson-end"); tag("finish"); has(hasText("Mark as not finished")); back() }

    @Test fun e_tutor() { r.onNodeWithTag("tab-tutor").performClick(); text("Offline."); Shots.take("18-tutor"); for ((q, a) in listOf("What is CPI if EV is 180,000 and AC is 225,000?" to "CPI = 0.8", "What is the difference between a risk and an issue?" to "already happened", "What is the capital of France?" to "won't guess", "Give me five difficult questions about procurement" to "Start 5 questions")) { r.onNodeWithTag("ask").performTextInput(q); r.onNodeWithTag("send").performClick(); text(a) }; androidx.test.espresso.Espresso.closeSoftKeyboard(); Shots.take("19-tutor-answers"); click("Start 5 questions"); text("Question 1 of 5"); back() }

    @Test fun f_analyticsAndLibrary() { runBlocking { val c = r.activity; val f = File(c.cacheDir, "sample.pdf"); androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.assets.open("sample.pdf").use { i -> f.outputStream().use { i.copyTo(it) } }; app.library.add(listOf(Uri.fromFile(f))); while (app.db.library().all().any { it.state == "READING" }) delay(100) }
        menu("analytics"); text("accuracy"); Shots.take("20-analytics"); click("Readiness"); text("not a PMI score"); Shots.take("21-readiness"); click("Topics"); text("Work on these"); click("Time"); text("This week"); Shots.take("22-time")
        menu("library"); text("My books"); Shots.take("23-library"); click("sample", true); text("1 of 5"); has(hasContentDescription("Page 1")); Shots.take("24-reader"); r.onNodeWithText("Show text").performClick(); text("Ventilation"); back(); r.onNodeWithContentDescription("Search").performClick(); r.onNodeWithTag("search").performTextInput("valve"); text("In your books"); androidx.test.espresso.Espresso.closeSoftKeyboard(); Shots.take("25-search"); back()
        click("Decision guides"); text("Find in this list"); see("When to escalate"); Shots.take("26-guides"); back(); click("Exam outline 2026"); text("170 scored"); Shots.take("27-outline"); back(); click("Further reading on the web"); see("Coursya"); back() }

    @Test fun g_revisionAndFormulas() {
        menu("mistakes"); text("Skipped"); click("Skipped", true); Shots.take("28-mistakes"); back(); menu("cards"); text("Daily revision"); Shots.take("29-cards"); tag("daily"); has(hasTestTag("flip")); Shots.take("30-card"); r.onNodeWithTag("flip").performClick(); has(hasTestTag("knew")); Shots.take("31-card-back"); r.onNodeWithTag("knew").performClick(); text("Card 2 of"); back(); back()
        menu("formulas"); text("Critical path tool"); Shots.take("32-formulas"); click("Critical path tool"); text("16 days"); Shots.take("33-cpm"); back(); click("Cost Performance Index"); text("CPI = 0.8"); Shots.take("34-formula"); see("Common mistakes"); tag("drill"); has(hasTestTag("check")); Shots.take("35-drill"); back(); back(); back()
        menu("scenarios"); text("Choose a setting"); Shots.take("36-scenarios"); click("Mining"); has(hasTestTag("options")); Shots.take("37-scenario"); r.onNodeWithTag("options").performClick(); has(hasTestTag("reveal")); back(); back() }

    @Test fun h_questionBankManager() {
        menu("content"); text("of 10,000 questions"); Shots.take("38-content"); click("Quality report"); text("questions checked", t = 60_000); Shots.take("39-quality"); back(); click("Browse, edit and approve"); has(hasText("PMA-", true)); r.onAllNodes(hasText("PMA-", true) and hasClickAction()).onFirst().performClick(); text("Revision "); see("Automatic checks"); Shots.take("40-edit"); back(); back(); click("Generate a new question"); text("This needs the optional model"); back() }

    @Test fun i_settingsAndDarkMode() {
        menu("settings"); text("Offline and AI status"); Shots.take("41-settings"); click("Offline and AI status"); text("This app has no internet access"); Shots.take("42-ai-status"); back(); click("Dark"); r.waitForIdle(); back(); Shots.take("43-home-dark"); r.onNodeWithTag("tab-practice").performClick(); text("Quick 10"); Shots.take("44-practice-dark"); runBlocking { app.settings.set("theme", "SYSTEM") } }

    @Test fun j_archiveAndConceptMap() {
        menu("history"); text("2010–2015"); text("does not release past exam papers"); Shots.take("45-archive"); tag("search-archive"); text("Year-by-year practice"); click("2010–2015"); text("12 questions"); Shots.take("46-archive-list")
        r.onNodeWithTag("list").performScrollToNode(hasText("2010–2015 ·", true)); r.onAllNodes(hasText("2010–2015 ·", true) and hasClickAction()).onFirst().performClick(); to("reveal"); tag("reveal"); see("Then and now"); Shots.take("47-archive-item"); back(); tag("practise"); text("Question 1 of 12"); back(); back()
        menu("concepts"); text("A line means"); Shots.take("48-concept-map"); tag("concept-" + com.pmpmastery.ai.feature_concepts.conceptMap(r.activity).nodes.first().id); text("Practise related questions"); Shots.take("49-concept"); tag("practise"); text("Question 1 of"); back(); back() }

    @Test fun k_labsAndTrainers() {
        menu("labs"); text("Decisions"); Shots.take("50-labs"); click("First, next or best", true); to("choice-0"); tag("choice-0"); to("next"); Shots.take("51-trainer"); back()
        click("Agile", true); to("choice-0"); tag("choice-0"); to("next"); Shots.take("52-simulation"); tag("next"); text("Step 2 of"); back()
        click("Formula memory", true); to("choice-0"); tag("choice-0"); to("next"); Shots.take("53-formula-memory"); back()
        click("Timed drills", true); click("10 questions in 12 minutes", true); text("Question 1 of 10"); Shots.take("54-drill") }

    @Test fun l_toolkit() {
        menu("toolkit"); text("Start a new one"); Shots.take("55-toolkit"); click("Risk register", true); to("add"); tag("add"); r.waitForIdle()
        r.onNodeWithTag("list").performScrollToNode(hasTestTag("title")); r.onNodeWithTag("title").performTextClearance(); r.onNodeWithTag("title").performTextInput("Pit risks"); androidx.test.espresso.Espresso.closeSoftKeyboard(); tag("save"); r.waitUntil(8000) { runBlocking { app.db.toolkit().watch().first().any { it.title == "Pit risks" } } }; see("Saved."); Shots.take("56-toolkit-doc"); back(); text("My documents"); see("Pit risks") }

    @Test fun m_answersHeldUntilTheEnd() {
        val ids = runBlocking { app.questions.allQuestions() }.filter { it.format == Format.SINGLE && it.caseId == null }.take(2)
        runBlocking { app.settings.set("instant", false); app.saveRun(Run("Held back", ids.map { it.id })) }; r.onNodeWithTag("tab-practice").performClick(); text("Continue where you stopped"); click("Continue where you stopped"); text("Submit answer")
        ids.forEach { q -> text(q.stem.take(40)); tag("option-${q.options.first { it.correct }.key}"); r.onNodeWithTag("check").performClick(); r.waitForIdle() }
        text("2 of 2 correct"); see("See the answer and explanation"); Shots.take("57-held-back"); runBlocking { app.settings.set("instant", true) } }
}
