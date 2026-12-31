package com.pmpmastery.ai.core.data

import android.content.Context
import androidx.room.withTransaction
import com.pmpmastery.ai.core.database.*
import com.pmpmastery.engine.*

/** Loads the built-in content on first start and after an update. It never overwrites a question the learner has edited or approved. */
class Seeder(private val c: Context, private val db: PmpDatabase, private val questions: Questions, private val settings: Settings) {
    private fun read(n: String) = Json.parse(c.assets.open("content/$n").bufferedReader().use { it.readText() })
    suspend fun run() {
        val v = read("version.json").obj().s("version"); if (settings.get("content") == v) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            val o = db.outline()
            if (o.active() == null) {
                o.blueprint(ExamBlueprint(Blueprint2026.VERSION, "PMP Examination Content Outline 2026", "2025", "July 2026", true, Blueprint2026.QUESTIONS, Blueprint2026.SCORED, Blueprint2026.MINUTES, Blueprint2026.BREAK_MINUTES, 40, "Case or scenario, graphic-based, single response, multiple response, matching, enhanced matching, point and click, pull-down list", Blueprint2026.URL, now))
                o.domains(Blueprint2026.domains.map { ExamDomain("2026:${it.code}", "2026", it.code, it.name, it.weight) })
                o.tasks(Blueprint2026.domains.flatMap { d -> d.tasks.mapIndexed { i, t -> ExamTask(t.code, "2026:${d.code}", i + 1, t.title) } })
                o.objectives(Blueprint2026.tasks.flatMap { t -> t.enablers.mapIndexed { i, e -> LearningObjective("${t.code}-${i + 1}", t.code, i + 1, e) } })
            }
            val ls = read("lessons.json").arr().map { it.obj() }
            db.content().lessons(ls.map { l -> val words = l["sections"].arr().sumOf { it.obj().s("body").split(' ').size }; Lesson(l.s("task"), Blueprint2026.task(l.s("task"))!!.title, (words / 130 + 4)) })
            db.content().sections(ls.flatMap { l -> l["sections"].arr().mapIndexed { i, s -> val x = s.obj(); LessonSection("${l.s("task")}-$i", l.s("task"), i, x.s("kind"), x.s("heading"), x.s("body")) } })
            db.content().notes(read("reference.json").arr().map { val x = it.obj(); ReferenceNote(x.s("id"), x.s("kind"), x.s("title"), x.s("body"), x["aliases"].arr().joinToString("|"), x.s("task")) })
            db.content().cards(read("flashcards.json").arr().map { val x = it.obj(); Flashcard(x.s("id"), x.s("task"), x.s("topic"), Difficulty.valueOf(x.s("difficulty")), x.s("front"), x.s("back"), x.s("explanation"), x.s("example")) })
            val f = read("questions.json").obj(); val have = db.questions().all().associate { it.q.id to it.q }
            val qs = f["questions"].arr().map { Codec.fromMap(it.obj()) }.filter { q -> have[q.id].let { it == null || (it.revision == 1 && it.status == Status.AI_REVIEWED && it.hash != Validator.hash(q)) } }
            if (qs.isNotEmpty()) questions.save(f.s("name"), qs, f["cases"].arr().map { val x = it.obj(); CaseRow(x.s("id"), x.s("title"), x.s("text")) }, builtIn = true)
            val h = read("history.json").obj(); val topics = h["provenance"].arr().map { it.obj() }
            val old = h["questions"].arr().map { Codec.fromMap(it.obj()) }.filter { q -> have[q.id].let { it == null || (it.revision == 1 && it.status == Status.AI_REVIEWED && it.hash != Validator.hash(q)) } }
            if (old.isNotEmpty()) questions.save("Period practice", old, builtIn = true)
            db.history().provenance(topics.map { Provenance(it.s("questionId"), it.s("era"), null, "Original, written in the style of the period", it.s("topic"), "", it.s("context"), it.s("today"), it.s("relevance"), it.s("modern")) })
        }
        settings.set("content", v)
    }
}
