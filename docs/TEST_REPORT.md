# Test report (31 December 2026, commit 92c3941)

## Results
| Where | Tests | Result |
|---|---:|---|
| Engine and content (JVM) | 23 | passed |
| Data layer and database upgrade on an Android 14 emulator, airplane mode | 10 | passed |
| Screen walk-through on the same emulator | 13 | passed |

The build succeeds. The APK has no internet permission.

## What they cover
- Scoring of every question format, domain quotas, shuffling, spaced repetition, readiness, formulas, critical path, planner
- Question checks, near-duplicates, CSV, Excel and JSON import
- A full 180-question exam that survives the screen being restarted, with both breaks
- Practice in every format, a lesson, the tutor (including refusing an out-of-scope question)
- Upgrading a version 1 database without losing answers
- Concept map, labs, trainers, the toolkit, and answers held until a set ends
- Adding and searching books, backup and restore, dark mode, no internet access

## Speed with 20,000 questions (emulator, measured on commit ea70a8f)
| Action | Time |
|---|---:|
| Build a full exam | 452 ms |
| Choose 20 questions | 488 ms |
| Dashboard from 19,700 answers | 369 ms |
| Text search | 16 ms |
| Open one question | 1 ms |
| Save 19,752 questions | 21 s |
| Duplicate check over the bank | 41 s (limit lowered since; not re-measured) |

## Not tested
- A real phone (only the emulator)
- The optional on-device model with a real model file
- PDF text extraction on large real books inside the app (EPUB and Word books were read correctly with the same reader code on a computer)
- Reminder notifications arriving at the set time
- Review of question content by a PMP expert

## Stripped build
The delivered APK is the release build with unused code removed (about 16.6 MB, was 35.7 MB). `tools/smoke.py` (CI job `smoke`, commit message contains `[smoke]`) installs it over the debug build on an emulator and checks: the study plan is kept, a practice question is marked, the 180-question exam starts, lessons and tutor work, and a PDF is added, read and opened. Not covered: a real phone, the optional on-device AI model, password-protected PDFs, and the other screens.
