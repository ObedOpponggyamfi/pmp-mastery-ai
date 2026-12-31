package com.pmpmastery.ai.core.database

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.ForeignKey.Companion.CASCADE
import androidx.room.ForeignKey.Companion.SET_NULL
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.pmpmastery.engine.*

// ---------- Learner and settings ----------
@Entity(tableName = "user_profile") data class UserProfile(@PrimaryKey val id: Int = 1, val name: String = "", val createdAt: Long = 0)
/** Every preference is one row, so new settings need no database change. */
@Entity(tableName = "user_setting") data class UserSetting(@PrimaryKey val key: String, val value: String)

// ---------- Exam outline (editable) ----------
@Entity(tableName = "exam_blueprint") data class ExamBlueprint(@PrimaryKey val version: String, val title: String, val publicationDate: String, val effectiveDate: String, val active: Boolean, val questions: Int, val scored: Int, val minutes: Int, val breakMinutes: Int, val predictivePercent: Int, val formats: String, val url: String, val updatedAt: Long)
@Entity(tableName = "exam_domain", foreignKeys = [ForeignKey(ExamBlueprint::class, ["version"], ["blueprint"], CASCADE)], indices = [Index("blueprint")])
data class ExamDomain(@PrimaryKey val id: String, val blueprint: String, val code: String, val name: String, val weight: Int)
@Entity(tableName = "exam_task", foreignKeys = [ForeignKey(ExamDomain::class, ["id"], ["domainId"], CASCADE)], indices = [Index("domainId")])
data class ExamTask(@PrimaryKey val code: String, val domainId: String, val number: Int, val title: String)
@Entity(tableName = "learning_objective", foreignKeys = [ForeignKey(ExamTask::class, ["code"], ["task"], CASCADE)], indices = [Index("task", "position")])
data class LearningObjective(@PrimaryKey val id: String, val task: String, val position: Int, val text: String)

// ---------- Learning content ----------
@Entity(tableName = "lesson", foreignKeys = [ForeignKey(ExamTask::class, ["code"], ["task"], CASCADE)])
data class Lesson(@PrimaryKey val task: String, val title: String, val minutes: Int)
@Entity(tableName = "lesson_section", foreignKeys = [ForeignKey(Lesson::class, ["task"], ["task"], CASCADE)], indices = [Index("task", "position")])
data class LessonSection(@PrimaryKey val id: String, val task: String, val position: Int, val kind: String, val heading: String, val body: String)
/** kind: GLOSSARY, COMPARE or GUIDE */
@Entity(tableName = "reference_note", indices = [Index("kind"), Index("task")])
data class ReferenceNote(@PrimaryKey val id: String, val kind: String, val title: String, val body: String, val aliases: String, val task: String?)

// ---------- Question bank ----------
@Entity(tableName = "case_study") data class CaseRow(@PrimaryKey val id: String, val title: String, val text: String)
@Entity(tableName = "question_batch") data class QuestionBatch(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long, val accepted: Int, val rejected: Int, val builtIn: Boolean = false, val rolledBack: Boolean = false)
@Entity(
    tableName = "question",
    foreignKeys = [ForeignKey(ExamTask::class, ["code"], ["task"]), ForeignKey(QuestionBatch::class, ["id"], ["batchId"], SET_NULL), ForeignKey(CaseRow::class, ["id"], ["caseId"])],
    indices = [Index("task", "status"), Index("domain", "approach", "difficulty"), Index("status"), Index("batchId"), Index("caseId"), Index("hash")],
)
data class QuestionRow(
    @PrimaryKey val id: String, val task: String, val domain: String, val secondary: String, val crossDomain: Boolean, val approach: Approach, val difficulty: Difficulty, val format: Format, val category: Category, val environment: Environment,
    val stem: String, val answer: Double?, val tolerance: Double, val explanation: String, val example: String, val concept: String, val objective: Int, val source: String, val blueprint: String, val status: Status, val revision: Int,
    val caseId: String?, val exhibit: String?, val hash: String, val batchId: Long?, val createdAt: Long,
)
@Entity(tableName = "answer_option", primaryKeys = ["questionId", "key"], foreignKeys = [ForeignKey(QuestionRow::class, ["id"], ["questionId"], CASCADE)])
data class AnswerOption(val questionId: String, val key: String, val position: Int, val text: String, val correct: Boolean, val why: String, val match: String?)
data class QuestionFull(@Embedded val q: QuestionRow, @Relation(parentColumn = "id", entityColumn = "questionId") val options: List<AnswerOption>)
@Entity(tableName = "question_version", primaryKeys = ["questionId", "revision"], foreignKeys = [ForeignKey(QuestionRow::class, ["id"], ["questionId"], CASCADE)])
data class QuestionVersion(val questionId: String, val revision: Int, val json: String, val savedAt: Long)
@Entity(tableName = "question_validation", foreignKeys = [ForeignKey(QuestionRow::class, ["id"], ["questionId"], CASCADE)], indices = [Index("questionId")])
data class QuestionValidation(@PrimaryKey(autoGenerate = true) val id: Long = 0, val questionId: String, val at: Long, val from: Status, val to: Status, val by: String, val note: String)

// ---------- Assessments ----------
@Entity(tableName = "exam_session", indices = [Index("state"), Index("submittedAt")])
data class ExamSession(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val total: Int, val limitMs: Long, val usedMs: Long = 0, val section: Int = 0, val position: Int = 0, val onBreakSince: Long? = null, val breakMs: Long = 0, val state: String = "ACTIVE", val startedAt: Long, val submittedAt: Long? = null, val seed: Long, val blueprint: String, val spec: String)
@Entity(tableName = "exam_question", primaryKeys = ["sessionId", "position"], foreignKeys = [ForeignKey(ExamSession::class, ["id"], ["sessionId"], CASCADE), ForeignKey(QuestionRow::class, ["id"], ["questionId"])], indices = [Index("questionId")])
data class ExamQuestion(val sessionId: Long, val position: Int, val section: Int, val questionId: String, val response: String? = null, val flagged: Boolean = false, val changes: Int = 0, val ms: Long = 0, val correct: Boolean? = null)
@Entity(tableName = "exam_break", foreignKeys = [ForeignKey(ExamSession::class, ["id"], ["sessionId"], CASCADE)], indices = [Index("sessionId")])
data class ExamBreak(@PrimaryKey(autoGenerate = true) val id: Long = 0, val sessionId: Long, val afterSection: Int, val startedAt: Long, val endedAt: Long?)
@Entity(tableName = "exam_result", foreignKeys = [ForeignKey(ExamSession::class, ["id"], ["sessionId"], CASCADE)])
data class ExamResult(@PrimaryKey val sessionId: Long, val total: Int, val correct: Int, val answered: Int, val flagged: Int, val changed: Int, val usedMs: Long, val limitMs: Long, val at: Long)

// ---------- Practice history: one row for each answer ----------
@Entity(tableName = "performance_record", foreignKeys = [ForeignKey(QuestionRow::class, ["id"], ["questionId"], CASCADE)], indices = [Index("questionId", "at"), Index("at")])
data class PerformanceRecord(@PrimaryKey(autoGenerate = true) val id: Long = 0, val questionId: String, val sessionId: Long?, val response: String, val correct: Boolean, val ms: Long, val at: Long,
    val confident: Boolean? = null, @ColumnInfo(defaultValue = "0") val changes: Int = 0, val mistakeType: String? = null)

/** Where a period or imported question came from. Questions without a row are the app's own current questions. */
@Entity(tableName = "question_provenance", foreignKeys = [ForeignKey(QuestionRow::class, ["id"], ["questionId"], CASCADE)], indices = [Index("era")])
data class Provenance(@PrimaryKey val questionId: String, val era: String, val year: Int?, val kind: String, val publication: String, val url: String, val context: String, val today: String, val relevance: String, val modern: String)
@Entity(tableName = "toolkit_document", indices = [Index("kind")])
data class ToolkitDocument(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val title: String, val body: String, val createdAt: Long, val updatedAt: Long)
/** What the learner has done with one question: exposure, mistakes, bookmarks and when to see it again. */
@Entity(tableName = "mistake_record", foreignKeys = [ForeignKey(QuestionRow::class, ["id"], ["questionId"], CASCADE)], indices = [Index("dueAt"), Index("wrong")])
data class MistakeRecord(@PrimaryKey val questionId: String, val attempts: Int = 0, val wrong: Int = 0, val streak: Int = 0, val ease: Double = 2.3, val intervalDays: Double = 0.0, val dueAt: Long = 0, val lastAt: Long = 0, val lastResponse: String? = null, val lastCorrect: Boolean? = null, val bookmarked: Boolean = false, val difficult: Boolean = false, val skipped: Boolean = false)

// ---------- Personal learning ----------
@Entity(tableName = "flashcard", indices = [Index("task"), Index("topic")]) data class Flashcard(@PrimaryKey val id: String, val task: String, val topic: String, val difficulty: Difficulty, val front: String, val back: String, val explanation: String, val example: String, val own: Boolean = false)
@Entity(tableName = "flashcard_review", foreignKeys = [ForeignKey(Flashcard::class, ["id"], ["cardId"], CASCADE)], indices = [Index("dueAt")])
data class FlashcardReview(@PrimaryKey val cardId: String, val attempts: Int = 0, val wrong: Int = 0, val streak: Int = 0, val ease: Double = 2.3, val intervalDays: Double = 0.0, val dueAt: Long = 0, val lastAt: Long = 0, val saved: Boolean = false)
@Entity(tableName = "bookmark", primaryKeys = ["kind", "ref"]) data class Bookmark(val kind: String, val ref: String, val title: String, val at: Long)
@Entity(tableName = "personal_note", indices = [Index("kind", "ref")]) data class PersonalNote(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val ref: String, val title: String, val text: String, val updatedAt: Long)
@Entity(tableName = "study_plan") data class StudyPlan(@PrimaryKey(autoGenerate = true) val id: Long = 0, val start: Long, val exam: Long, val minutes: Int, val days: String, val level: Difficulty, val weakest: String?, val prefers: StudyKind, val weekly: Int, val active: Boolean, val updatedAt: Long)
@Entity(tableName = "study_schedule", foreignKeys = [ForeignKey(StudyPlan::class, ["id"], ["planId"], CASCADE)], indices = [Index("planId", "day")])
data class StudyScheduleItem(@PrimaryKey(autoGenerate = true) val id: Long = 0, val planId: Long, val day: Long, val position: Int, val phase: String, val kind: StudyKind, val ref: String, val label: String, val amount: Int, val minutes: Int, val doneAt: Long? = null)
@Entity(tableName = "study_progress", foreignKeys = [ForeignKey(Lesson::class, ["task"], ["task"], CASCADE)]) data class StudyProgress(@PrimaryKey val task: String, val section: Int, val completedAt: Long?, val openedAt: Long)
@Entity(tableName = "learning_time", primaryKeys = ["day", "kind"]) data class LearningTime(val day: Long, val kind: String, val ms: Long)
@Entity(tableName = "readiness_assessment") data class ReadinessAssessment(@PrimaryKey val day: Long, val index: Int, val enough: Boolean)

// ---------- Tutor ----------
@Entity(tableName = "ai_conversation") data class AIConversation(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val updatedAt: Long)
@Entity(tableName = "ai_message", foreignKeys = [ForeignKey(AIConversation::class, ["id"], ["conversationId"], CASCADE)], indices = [Index("conversationId")])
data class AIMessage(@PrimaryKey(autoGenerate = true) val id: Long = 0, val conversationId: Long, val mine: Boolean, val text: String, val sources: String, val sure: String, val actions: String, val byModel: Boolean, val at: Long)
@Entity(tableName = "ai_question_generation") data class AIQuestionGeneration(@PrimaryKey(autoGenerate = true) val id: Long = 0, val at: Long, val request: String, val output: String, val questionId: String?, val issues: String)

// ---------- The learner's own books and documents ----------
@Entity(tableName = "library_document") data class LibraryDocument(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val type: String, val file: String, val pages: Int, val searchable: Int, val lastPage: Int = 0, val addedAt: Long, val bytes: Long, val state: String = "READING")
@Entity(tableName = "document_page", foreignKeys = [ForeignKey(LibraryDocument::class, ["id"], ["documentId"], CASCADE)], indices = [Index("documentId", "page")])
data class DocumentPage(@PrimaryKey(autoGenerate = true) val id: Long = 0, val documentId: Long, val page: Int, val heading: String, val text: String)
@Fts4(contentEntity = DocumentPage::class) @Entity(tableName = "document_page_fts") data class DocumentPageFts(@ColumnInfo(name = "heading") val heading: String, @ColumnInfo(name = "text") val text: String)
