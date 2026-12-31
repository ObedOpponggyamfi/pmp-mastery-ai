# Question bank progress

**248 of 10,000 questions exist (2.5%).** The target is not met. The app, the import tools and the checks are built to hold far more, but the questions still have to be written and reviewed.

All 248 are original, written by AI and passed through the app's automatic checks. **None has been reviewed or approved by a PMP expert**, so all carry the status "AI reviewed".

Separately, the question archive has **34 original era-style questions** (2010–15: 12, 2016–20: 12, 2021–25: 10). They are not past exam questions, are not expert-reviewed and are not counted in the 248.

## Against the plan

| Bank | Planned | Written | Still needed |
|---|---:|---:|---:|
| People | 3,000 | 75 | 2,925 |
| Process | 4,000 | 97 | 3,903 |
| Business Environment | 2,000 | 76 | 1,924 |
| Mixed (tagged with a second domain: 7, counted above) | 1,000 | 7 | 993 |

A full mock exam uses 180 questions, so a second full mock repeats many of the first one's questions.

## What the 248 cover
- **Tasks:** all 26 outline tasks, 8 to 11 questions each
- **Difficulty:** beginner 22, intermediate 100, advanced 94, expert 32
- **Approach:** predictive 116, agile 66, hybrid 66
- **Format:** single answer 213, multiple response 9, matching 7, ordering 7, point and click 7, numeric 5
- **Cases:** 40 questions in 10 case studies
- **Settings:** IT 35, mining 33, general 32, construction 26, engineering 26, government 26, manufacturing 25, healthcare 24, finance 21

The formats other than single answer are thin and should grow first. The predictive share (47%) is above the exam's 40%.

## Adding the next batch
1. Write `content/questions_batchNN.txt` in the same layout as the existing files (about 100 to 200 questions). IDs follow file order, so add at the end and never reorder. Period questions live in `content/history_questions.txt`; the concept map and labs in `content/concepts.txt` and `content/labs.txt`.
2. Run `python3 content/build.py`, then `tools/engine.sh`. The tests reject validation errors, near-duplicates, and answers that can be guessed from their length.
3. Commit. CI builds an APK with the new questions; installing it over the old one keeps the learner's history.
4. A person with PMP knowledge reads each question and approves it in Question bank manager.

A batch can also be imported on the phone from JSON, CSV or Excel. Imports arrive as drafts.
