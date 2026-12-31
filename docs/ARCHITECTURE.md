# Architecture

**UI** (`feature_*`, Compose) → **ViewModel** (`StateFlow`) → **data** (`core/data`) → **Room** and the **engine**.
Screens never contain scoring, selection or tutor rules. Those live in `engine/`, which has no Android code and is tested on its own.
`AppContainer` builds and connects the parts (constructor injection by hand; no framework).

## Database (Room, version 2, 38 tables)
- **Outline:** exam_blueprint, exam_domain, exam_task, learning_objective
- **Content:** lesson, lesson_section, reference_note (glossary, comparisons, guides), flashcard
- **Bank:** question, answer_option, case_study, question_batch, question_version, question_validation
- **Exams:** exam_session, exam_question (also holds the response), exam_break, exam_result
- **History:** performance_record (one row for each answer), mistake_record (mistakes, bookmarks, review dates), learning_time, readiness_assessment
- **Personal:** user_profile, user_setting, study_plan, study_schedule, study_progress, flashcard_review, bookmark, personal_note
- **Tutor:** ai_conversation, ai_message, ai_question_generation
- **Library:** library_document, document_page and its full-text index
- **Archive and toolkit:** question_provenance, toolkit_document

Domain and topic performance are worked out from performance_record when needed, so they can never disagree with it.
Schemas are exported to `app/schemas`. There is no destructive fallback. `MIGRATION_1_2` is tested on a version 1 database; every later version needs its own `Migration`.

## Decisions
- **No internet permission.** The manifest removes it even if a library asks. CI fails if it comes back. This is why there is no cloud AI.
- **Answers are stored by option key**, so shuffling can never change what was right.
- **Exams write each answer at once.** The clock runs only while the exam is on screen.
- **Exam form:** case studies, break, independent questions, break, independent questions. Domains follow the outline's weights exactly when the bank allows.
- **The tutor** ranks the app's own notes (BM25) with rules for calculations, comparisons and situations. If the notes don't cover a question, it says so.
- **Optional model:** LiteRT-LM runs a `.litertlm` file that the learner adds. 64-bit phones only.

Period practice questions have IDs starting `PMH-`. They stay out of mock exams, ordinary practice and the count towards 10,000.

## Changing the outline
Weights, task titles and objectives can be edited in the app (Question bank manager → Edit the exam outline). Every question stores its outline version, and only questions for the active version are used.
A future outline with different task codes also needs a new entry in `engine/.../Blueprint.kt` and re-tagged questions.
