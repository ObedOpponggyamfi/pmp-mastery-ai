# PMP Mastery AI

An offline Android study app for the PMP exam, built on PMI's 2026 Examination Content Outline.
Kotlin, Jetpack Compose, Material 3, Room, MVVM. No internet permission, no accounts, no paid AI.

| Folder | What it holds |
|---|---|
| `engine/` | Pure Kotlin with no Android code: scoring, question selection, spaced repetition, readiness, formulas, critical path, tutor, validation, import and planner |
| `app/` | The Android app. `core/` data and design, `feature_*` screens, `content_engine/` question bank tools, `ai_engine/` tutor and optional on-device model |
| `content/` | Lessons, notes, flashcards and questions as plain text. `python3 content/build.py` turns them into the app's JSON |
| `samples/` | Example CSV, Excel and JSON question files |
| `docs/` | User guide, architecture, question format, test report, content progress |

## Web version
`docs/web/` is a plain HTML and JavaScript version for iPhone and other browsers. `docs/` is the tester page and is published with GitHub Pages.
After changing the questions, the lessons or the web app's files, run `python3 tools/web_build.py`.

## Build
Open in Android Studio, or run `./gradlew :app:assembleDebug`. The APK is `app/build/outputs/apk/debug/app-debug.apk`.
GitHub Actions builds and tests every push. Results go to the `ci-build` and `ci-emulator` branches.

`tools/engine.sh` compiles and tests the engine alone, with only Java and Gradle installed.

## Signing
The app on the tester page is signed with a private release key that is not in this repository. Its certificate SHA-256 is

`532826442e3451cea879934b7bf4e8518fe86dac66e5414b2d31aa2bedfc5ace`

To release an update, raise `versionCode`, build, then run `tools/sign_release.sh` with the private key and put the result in `docs/`. Updates only install over the earlier app when they use the same key.

`app/debug-signing.p12` is a **test** key with a public password, for development builds only, including the ones on the `ci-build` branch. Never give volunteers an app signed with it.

PMP, PMI and PMBOK are marks of the Project Management Institute, Inc. This app is independent and is not endorsed by PMI.
