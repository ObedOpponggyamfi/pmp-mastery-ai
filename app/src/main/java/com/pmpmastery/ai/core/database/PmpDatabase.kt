package com.pmpmastery.ai.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy.Companion.IGNORE
import androidx.room.OnConflictStrategy.Companion.REPLACE
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pmpmastery.engine.*
import kotlinx.coroutines.flow.Flow

data class RefRow(val id: String, val task: String, val approach: Approach, val difficulty: Difficulty, val format: Format, val environment: Environment, val caseId: String?, val status: Status, val category: Category, val attempts: Int?, val wrong: Int?, val lastCorrect: Boolean?, val lastAt: Long?, val dueAt: Long?, val bookmarked: Boolean?, val difficult: Boolean?, val skipped: Boolean?)
data class AttemptRow(val questionId: String, val task: String, val approach: Approach, val difficulty: Difficulty, val correct: Boolean, val at: Long, val ms: Long, val confident: Boolean?, val changes: Int, val category: Category)
data class CountRow(val key: String, val n: Int)
data class BankItem(val id: String, val task: String, val stem: String, val status: Status, val difficulty: Difficulty, val format: Format)
data class PageHit(val documentId: Long, val title: String, val page: Int, val snippet: String)
data class ExamReviewRow(val position: Int, val questionId: String, val response: String?, val flagged: Boolean, val changes: Int, val ms: Long, val correct: Boolean?, val task: String, val approach: Approach, val difficulty: Difficulty)

@Dao interface OutlineDao {
    @Upsert suspend fun blueprint(x: ExamBlueprint); @Upsert suspend fun domains(x: List<ExamDomain>); @Upsert suspend fun tasks(x: List<ExamTask>); @Upsert suspend fun objectives(x: List<LearningObjective>)
    @Query("SELECT * FROM exam_blueprint ORDER BY version DESC") fun blueprints(): Flow<List<ExamBlueprint>>
    @Query("SELECT * FROM exam_blueprint WHERE active = 1 LIMIT 1") suspend fun active(): ExamBlueprint?
    @Query("SELECT * FROM exam_domain WHERE blueprint = :v ORDER BY CASE code WHEN 'P' THEN 0 WHEN 'R' THEN 1 ELSE 2 END") suspend fun domainsOf(v: String): List<ExamDomain>
    @Query("SELECT * FROM exam_domain WHERE blueprint = :v ORDER BY CASE code WHEN 'P' THEN 0 WHEN 'R' THEN 1 ELSE 2 END") fun watchDomains(v: String): Flow<List<ExamDomain>>
    @Query("SELECT t.* FROM exam_task t JOIN exam_domain d ON d.id = t.domainId ORDER BY CASE d.code WHEN 'P' THEN 0 WHEN 'R' THEN 1 ELSE 2 END, t.number") fun watchTasks(): Flow<List<ExamTask>>
    @Query("SELECT * FROM learning_objective ORDER BY task, position") fun watchObjectives(): Flow<List<LearningObjective>>
    @Query("SELECT * FROM learning_objective WHERE task = :t ORDER BY position") suspend fun objectivesOf(t: String): List<LearningObjective>
}
@Dao interface ContentDao {
    @Upsert suspend fun lessons(x: List<Lesson>); @Upsert suspend fun sections(x: List<LessonSection>); @Upsert suspend fun notes(x: List<ReferenceNote>); @Upsert suspend fun cards(x: List<Flashcard>)
    @Query("SELECT * FROM lesson") fun watchLessons(): Flow<List<Lesson>>
    @Query("SELECT * FROM lesson_section WHERE task = :t ORDER BY position") suspend fun sectionsOf(t: String): List<LessonSection>
    @Query("SELECT * FROM lesson_section ORDER BY task, position") suspend fun allSections(): List<LessonSection>
    @Query("SELECT * FROM reference_note ORDER BY title") suspend fun allNotes(): List<ReferenceNote>
    @Query("SELECT * FROM study_progress") fun watchProgress(): Flow<List<StudyProgress>>
    @Query("SELECT * FROM study_progress") suspend fun progress(): List<StudyProgress>
    @Upsert suspend fun progress(x: StudyProgress)
    @Query("SELECT * FROM flashcard ORDER BY topic, id") fun watchCards(): Flow<List<Flashcard>>
    @Query("SELECT * FROM flashcard") suspend fun cards(): List<Flashcard>
    @Query("SELECT * FROM flashcard_review") fun watchReviews(): Flow<List<FlashcardReview>>
    @Query("SELECT * FROM flashcard_review WHERE cardId = :id") suspend fun review(id: String): FlashcardReview?
    @Upsert suspend fun review(x: FlashcardReview)
}
@Dao interface QuestionDao {
    @Query("SELECT q.id, q.task, q.approach, q.difficulty, q.format, q.environment, q.caseId, q.status, q.category, m.attempts, m.wrong, m.lastCorrect, m.lastAt, m.dueAt, m.bookmarked, m.difficult, m.skipped FROM question q LEFT JOIN mistake_record m ON m.questionId = q.id WHERE q.status NOT IN ('RETIRED','DRAFT') AND q.blueprint = :v") suspend fun refs(v: String): List<RefRow>
    @Transaction @Query("SELECT * FROM question WHERE id = :id") suspend fun get(id: String): QuestionFull?
    @Transaction @Query("SELECT * FROM question WHERE id IN (:ids)") suspend fun get(ids: List<String>): List<QuestionFull>
    @Transaction @Query("SELECT * FROM question") suspend fun all(): List<QuestionFull>
    @Transaction @Query("SELECT * FROM question WHERE batchId = :b") suspend fun inBatch(b: Long): List<QuestionFull>
    @Query("SELECT id, task, stem, status, difficulty, format FROM question WHERE (:text = '' OR stem LIKE '%' || :text || '%' OR id LIKE :text || '%' OR concept LIKE '%' || :text || '%') AND (:status IS NULL OR status = :status) AND (:domain IS NULL OR domain = :domain) ORDER BY id LIMIT :limit OFFSET :offset") suspend fun search(text: String, status: Status?, domain: String?, limit: Int, offset: Int): List<BankItem>
    @Query("SELECT COUNT(*) FROM question WHERE status != 'RETIRED'") fun watchCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM question WHERE id NOT LIKE 'PMH-%'") suspend fun count(): Int
    @Query("SELECT status AS `key`, COUNT(*) AS n FROM question WHERE id NOT LIKE 'PMH-%' GROUP BY status") suspend fun byStatus(): List<CountRow>
    @Query("SELECT CASE WHEN crossDomain THEN 'X' ELSE domain END AS `key`, COUNT(*) AS n FROM question WHERE status != 'RETIRED' AND id NOT LIKE 'PMH-%' GROUP BY 1") suspend fun byAllocation(): List<CountRow>
    @Query("SELECT domain AS `key`, COUNT(*) AS n FROM question WHERE status != 'RETIRED' GROUP BY domain") suspend fun byDomain(): List<CountRow>
    @Query("SELECT difficulty AS `key`, COUNT(*) AS n FROM question WHERE status != 'RETIRED' AND id NOT LIKE 'PMH-%' GROUP BY difficulty") suspend fun byDifficulty(): List<CountRow>
    @Query("SELECT approach AS `key`, COUNT(*) AS n FROM question WHERE status != 'RETIRED' AND id NOT LIKE 'PMH-%' GROUP BY approach") suspend fun byApproach(): List<CountRow>
    @Query("SELECT format AS `key`, COUNT(*) AS n FROM question WHERE status != 'RETIRED' AND id NOT LIKE 'PMH-%' GROUP BY format") suspend fun byFormat(): List<CountRow>
    @Query("SELECT task AS `key`, COUNT(*) AS n FROM question WHERE status != 'RETIRED' AND id NOT LIKE 'PMH-%' GROUP BY task") suspend fun byTask(): List<CountRow>
    @Upsert suspend fun rows(x: List<QuestionRow>); @Insert(onConflict = REPLACE) suspend fun options(x: List<AnswerOption>); @Upsert suspend fun cases(x: List<CaseRow>)
    @Query("DELETE FROM answer_option WHERE questionId IN (:ids)") suspend fun dropOptions(ids: List<String>)
    @Query("SELECT * FROM case_study WHERE id = :id") suspend fun caseStudy(id: String): CaseRow?
    @Query("SELECT * FROM case_study ORDER BY id") suspend fun cases(): List<CaseRow>
    @Insert(onConflict = IGNORE) suspend fun version(x: QuestionVersion); @Query("SELECT * FROM question_version WHERE questionId = :id ORDER BY revision DESC") suspend fun versions(id: String): List<QuestionVersion>
    @Insert suspend fun validation(x: List<QuestionValidation>); @Query("SELECT * FROM question_validation WHERE questionId = :id ORDER BY at DESC") suspend fun validations(id: String): List<QuestionValidation>
    @Query("UPDATE question SET status = :s WHERE id IN (:ids)") suspend fun setStatus(ids: List<String>, s: Status)
    @Insert suspend fun batch(x: QuestionBatch): Long; @Query("SELECT * FROM question_batch ORDER BY id DESC") suspend fun batches(): List<QuestionBatch>
    @Query("UPDATE question_batch SET rolledBack = 1 WHERE id = :b") suspend fun markRolledBack(b: Long)
    @Query("SELECT COUNT(*) FROM exam_question e JOIN question q ON q.id = e.questionId WHERE q.batchId = :b") suspend fun usedInExams(b: Long): Int
    @Query("DELETE FROM question WHERE batchId = :b") suspend fun deleteBatch(b: Long)
    @Query("UPDATE question_batch SET accepted = :n WHERE id = :id") suspend fun batchAccepted(id: Long, n: Int)
}
@Dao interface PracticeDao {
    @Insert suspend fun record(x: PerformanceRecord); @Insert suspend fun records(x: List<PerformanceRecord>)
    @Query("SELECT p.questionId, q.task, q.approach, q.difficulty, p.correct, p.at, p.ms, p.confident, p.changes, q.category FROM performance_record p JOIN question q ON q.id = p.questionId WHERE p.questionId NOT IN (SELECT questionId FROM question_provenance WHERE era != 'E2026') ORDER BY p.at") suspend fun attempts(): List<AttemptRow>
    @Query("UPDATE performance_record SET mistakeType = :type WHERE id = (SELECT id FROM performance_record WHERE questionId = :q ORDER BY id DESC LIMIT 1)") suspend fun classify(q: String, type: String)
    @Query("SELECT mistakeType AS `key`, COUNT(*) AS n FROM performance_record WHERE correct = 0 AND mistakeType IS NOT NULL GROUP BY mistakeType") suspend fun mistakeTypes(): List<CountRow>
    @Query("SELECT COUNT(*) FROM performance_record") fun watchAttempts(): Flow<Int>
    @Query("SELECT COUNT(*) FROM mistake_record WHERE dueAt > 0 AND dueAt <= :now AND wrong > 0") suspend fun dueCount(now: Long): Int
    @Query("SELECT COUNT(*) FROM mistake_record WHERE wrong >= 2") suspend fun repeatedCount(): Int
    @Query("SELECT COUNT(*) FROM mistake_record WHERE skipped = 1") suspend fun skippedCount(): Int
    @Query("SELECT * FROM mistake_record WHERE questionId = :id") suspend fun mistake(id: String): MistakeRecord?
    @Query("SELECT * FROM mistake_record WHERE questionId = :id") fun watchMistake(id: String): Flow<MistakeRecord?>
    @Upsert suspend fun mistake(x: MistakeRecord); @Upsert suspend fun saveMistakes(x: List<MistakeRecord>)
    @Query("SELECT * FROM mistake_record WHERE questionId IN (:ids)") suspend fun mistakes(ids: List<String>): List<MistakeRecord>
    @Query("SELECT COUNT(*) FROM mistake_record WHERE dueAt > 0 AND dueAt <= :now AND wrong > 0") fun watchDue(now: Long): Flow<Int>
    @Query("SELECT m.* FROM mistake_record m WHERE CASE :kind WHEN 'INCORRECT' THEN m.wrong > 0 AND m.lastCorrect = 0 WHEN 'REPEATED' THEN m.wrong >= 2 WHEN 'DIFFICULT' THEN m.difficult = 1 WHEN 'BOOKMARKED' THEN m.bookmarked = 1 WHEN 'SKIPPED' THEN m.skipped = 1 WHEN 'DUE' THEN m.wrong > 0 AND m.dueAt <= :now ELSE m.wrong > 0 END ORDER BY m.wrong DESC, m.lastAt DESC") suspend fun bank(kind: String, now: Long): List<MistakeRecord>
    @Query("SELECT * FROM learning_time WHERE day = :d AND kind = :k") suspend fun time(d: Long, k: String): LearningTime?
    @Upsert suspend fun time(x: LearningTime); @Query("SELECT * FROM learning_time WHERE day >= :from ORDER BY day") suspend fun timeSince(from: Long): List<LearningTime>
    @Upsert suspend fun readiness(x: ReadinessAssessment); @Query("SELECT * FROM readiness_assessment ORDER BY day") suspend fun readiness(): List<ReadinessAssessment>
}
@Dao interface ExamDao {
    @Insert suspend fun session(x: ExamSession): Long; @Update suspend fun update(x: ExamSession); @Insert suspend fun questions(x: List<ExamQuestion>); @Update suspend fun update(x: ExamQuestion); @Update suspend fun updateAll(x: List<ExamQuestion>)
    @Query("SELECT * FROM exam_session WHERE id = :id") suspend fun session(id: Long): ExamSession?
    @Query("SELECT * FROM exam_session WHERE state = 'ACTIVE' ORDER BY id DESC LIMIT 1") fun watchActive(): Flow<ExamSession?>
    @Query("SELECT * FROM exam_question WHERE sessionId = :id ORDER BY position") suspend fun questionsOf(id: Long): List<ExamQuestion>
    @Query("UPDATE exam_session SET usedMs = :used, position = :pos WHERE id = :id AND state = 'ACTIVE'") suspend fun tick(id: Long, used: Long, pos: Int)
    @Insert suspend fun startBreak(x: ExamBreak); @Query("UPDATE exam_break SET endedAt = :at WHERE sessionId = :id AND endedAt IS NULL") suspend fun endBreak(id: Long, at: Long)
    @Upsert suspend fun result(x: ExamResult); @Query("SELECT * FROM exam_result ORDER BY at") suspend fun results(): List<ExamResult>; @Query("SELECT * FROM exam_result ORDER BY at DESC") fun watchResults(): Flow<List<ExamResult>>
    @Query("SELECT * FROM exam_result WHERE sessionId = :id") suspend fun result(id: Long): ExamResult?
    @Query("SELECT * FROM exam_session WHERE state = 'DONE' ORDER BY submittedAt DESC") fun watchDone(): Flow<List<ExamSession>>
    @Query("SELECT e.position, e.questionId, e.response, e.flagged, e.changes, e.ms, e.correct, q.task, q.approach, q.difficulty FROM exam_question e JOIN question q ON q.id = e.questionId WHERE e.sessionId = :id ORDER BY e.position") suspend fun review(id: Long): List<ExamReviewRow>
    @Query("DELETE FROM exam_session WHERE id = :id") suspend fun delete(id: Long)
}
@Dao interface PlanDao {
    @Insert suspend fun plan(x: StudyPlan): Long; @Update suspend fun update(x: StudyPlan); @Query("UPDATE study_plan SET active = 0") suspend fun deactivate()
    @Query("SELECT * FROM study_plan WHERE active = 1 ORDER BY id DESC LIMIT 1") fun watchPlan(): Flow<StudyPlan?>; @Query("SELECT * FROM study_plan WHERE active = 1 ORDER BY id DESC LIMIT 1") suspend fun current(): StudyPlan?
    @Insert suspend fun items(x: List<StudyScheduleItem>); @Query("SELECT * FROM study_schedule WHERE planId = :p ORDER BY day, position") fun watchItems(p: Long): Flow<List<StudyScheduleItem>>
    @Query("SELECT * FROM study_schedule WHERE planId = :p ORDER BY day, position") suspend fun items(p: Long): List<StudyScheduleItem>
    @Query("DELETE FROM study_schedule WHERE planId = :p AND day >= :from AND doneAt IS NULL") suspend fun clearFrom(p: Long, from: Long); @Query("UPDATE study_schedule SET doneAt = :at WHERE id = :id") suspend fun done(id: Long, at: Long?)
    @Query("UPDATE study_schedule SET doneAt = :at WHERE id = (SELECT s.id FROM study_schedule s JOIN study_plan p ON p.id = s.planId WHERE p.active = 1 AND s.day <= :day AND s.kind = :kind AND s.ref = :ref AND s.doneAt IS NULL ORDER BY s.day DESC LIMIT 1)") suspend fun autoDone(day: Long, kind: StudyKind, ref: String, at: Long)
}
@Dao interface MiscDao {
    @Upsert suspend fun setting(x: UserSetting); @Query("SELECT * FROM user_setting") fun watchSettings(): Flow<List<UserSetting>>; @Query("SELECT value FROM user_setting WHERE `key` = :k") suspend fun setting(k: String): String?
    @Upsert suspend fun profile(x: UserProfile); @Query("SELECT * FROM user_profile WHERE id = 1") fun watchProfile(): Flow<UserProfile?>
    @Query("SELECT * FROM bookmark ORDER BY at DESC") fun watchBookmarks(): Flow<List<Bookmark>>; @Upsert suspend fun bookmark(x: Bookmark); @Delete suspend fun unbookmark(x: Bookmark)
    @Query("SELECT * FROM personal_note ORDER BY updatedAt DESC") fun watchNotes(): Flow<List<PersonalNote>>; @Upsert suspend fun note(x: PersonalNote): Long; @Query("DELETE FROM personal_note WHERE id = :id") suspend fun deleteNote(id: Long)
    @Insert suspend fun conversation(x: AIConversation): Long; @Query("SELECT * FROM ai_conversation ORDER BY updatedAt DESC LIMIT 1") suspend fun lastConversation(): AIConversation?; @Query("UPDATE ai_conversation SET updatedAt = :at WHERE id = :id") suspend fun touch(id: Long, at: Long)
    @Insert suspend fun message(x: AIMessage): Long; @Query("SELECT * FROM ai_message WHERE conversationId = :c ORDER BY id") fun watchMessages(c: Long): Flow<List<AIMessage>>; @Query("DELETE FROM ai_conversation") suspend fun clearChats()
    @Insert suspend fun generation(x: AIQuestionGeneration)
}
@Dao interface LibraryDao {
    @Insert suspend fun add(x: LibraryDocument): Long; @Update suspend fun update(x: LibraryDocument); @Query("SELECT * FROM library_document ORDER BY title COLLATE NOCASE") fun watch(): Flow<List<LibraryDocument>>; @Query("SELECT * FROM library_document WHERE id = :id") suspend fun get(id: Long): LibraryDocument?; @Query("SELECT * FROM library_document") suspend fun all(): List<LibraryDocument>
    @Query("UPDATE library_document SET lastPage = :p WHERE id = :id") suspend fun at(id: Long, p: Int); @Query("DELETE FROM library_document WHERE id = :id") suspend fun delete(id: Long)
    @Query("UPDATE library_document SET pages = :pages, searchable = :searchable, state = :state WHERE id = :id") suspend fun indexed(id: Long, pages: Int, searchable: Int, state: String)
    @Insert suspend fun pages(x: List<DocumentPage>); @Query("SELECT * FROM document_page WHERE documentId = :d AND page = :p LIMIT 1") suspend fun page(d: Long, p: Int): DocumentPage?
    @Query("SELECT p.documentId, d.title, p.page, snippet(document_page_fts, '', '', '…', -1, 28) AS snippet FROM document_page_fts JOIN document_page p ON p.id = document_page_fts.rowid JOIN library_document d ON d.id = p.documentId WHERE document_page_fts MATCH :q LIMIT :n") suspend fun search(q: String, n: Int): List<PageHit>
}

@Dao interface HistoryDao {
    @Upsert suspend fun provenance(x: List<Provenance>)
    @Query("SELECT * FROM question_provenance") suspend fun all(): List<Provenance>
    @Query("SELECT * FROM question_provenance WHERE questionId = :id") suspend fun of(id: String): Provenance?
    @Query("SELECT p.questionId, p.correct, p.at, p.ms FROM performance_record p JOIN question_provenance v ON v.questionId = p.questionId ORDER BY p.at") suspend fun answers(): List<HistoryAnswer>
}
data class HistoryAnswer(val questionId: String, val correct: Boolean, val at: Long, val ms: Long)
@Dao interface ToolkitDao {
    @Query("SELECT * FROM toolkit_document ORDER BY updatedAt DESC") fun watch(): Flow<List<ToolkitDocument>>
    @Query("SELECT * FROM toolkit_document WHERE id = :id") suspend fun get(id: Long): ToolkitDocument?
    @Upsert suspend fun save(x: ToolkitDocument): Long
    @Query("DELETE FROM toolkit_document WHERE id = :id") suspend fun delete(id: Long)
}

@Database(
    version = PmpDatabase.VERSION, exportSchema = true,
    entities = [UserProfile::class, UserSetting::class, ExamBlueprint::class, ExamDomain::class, ExamTask::class, LearningObjective::class, Lesson::class, LessonSection::class, ReferenceNote::class, CaseRow::class, QuestionBatch::class, QuestionRow::class, AnswerOption::class,
        QuestionVersion::class, QuestionValidation::class, ExamSession::class, ExamQuestion::class, ExamBreak::class, ExamResult::class, PerformanceRecord::class, MistakeRecord::class, Flashcard::class, FlashcardReview::class, Bookmark::class, PersonalNote::class, StudyPlan::class,
        StudyScheduleItem::class, StudyProgress::class, LearningTime::class, ReadinessAssessment::class, AIConversation::class, AIMessage::class, AIQuestionGeneration::class, LibraryDocument::class, DocumentPage::class, DocumentPageFts::class, Provenance::class, ToolkitDocument::class],
)
abstract class PmpDatabase : RoomDatabase() {
    abstract fun outline(): OutlineDao; abstract fun content(): ContentDao; abstract fun questions(): QuestionDao; abstract fun practice(): PracticeDao; abstract fun exams(): ExamDao
    abstract fun history(): HistoryDao; abstract fun toolkit(): ToolkitDao; abstract fun plans(): PlanDao; abstract fun misc(): MiscDao; abstract fun library(): LibraryDao
    companion object {
        const val VERSION = 2; const val FILE = "pmp-mastery.db"
        /** There is no destructive fallback on purpose: a missing migration must fail in testing and never wipe a learner's history. Add Migration objects here. */
        fun open(c: Context, name: String = FILE): PmpDatabase = Room.databaseBuilder(c, PmpDatabase::class.java, name).addMigrations(MIGRATION_1_2).build()
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE performance_record ADD COLUMN confident INTEGER")
                db.execSQL("ALTER TABLE performance_record ADD COLUMN changes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE performance_record ADD COLUMN mistakeType TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS `question_provenance` (`questionId` TEXT NOT NULL, `era` TEXT NOT NULL, `year` INTEGER, `kind` TEXT NOT NULL, `publication` TEXT NOT NULL, `url` TEXT NOT NULL, `context` TEXT NOT NULL, `today` TEXT NOT NULL, `relevance` TEXT NOT NULL, `modern` TEXT NOT NULL, PRIMARY KEY(`questionId`), FOREIGN KEY(`questionId`) REFERENCES `question`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_question_provenance_era` ON `question_provenance` (`era`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `toolkit_document` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_toolkit_document_kind` ON `toolkit_document` (`kind`)")
            }
        }
    }
}
