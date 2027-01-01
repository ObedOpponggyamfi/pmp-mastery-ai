# Question bank progress

**602 of 10,000 questions exist.** The current goal is 5,000 more than the first 248; 354 of those are written.

All are original, written by AI and passed through the app's automatic checks. **None has been reviewed or approved by a PMP expert**, so all carry the status "AI reviewed".

| Bank | Planned | Written |
|---|---:|---:|
| People | 3,000 | 184 |
| Process | 4,000 | 234 |
| Business Environment | 2,000 | 184 |

## Adding the next batch
1. Write `content/questions_batchNN.txt` in the same layout as the existing files (about 100 to 200 questions). IDs follow file order, so add at the end and never reorder. The concept map and labs live in `content/concepts.txt` and `content/labs.txt`.
2. Run `python3 content/build.py`, then `tools/engine.sh`. The tests reject validation errors, near-duplicates, and answers that can be guessed from their length.
3. Commit. CI builds an APK with the new questions; installing it over the old one keeps the learner's history.
4. A person with PMP knowledge reads each question and approves it in Question bank manager.

A batch can also be imported on the phone from JSON, CSV or Excel. Imports arrive as drafts.
