# Question format

## JSON
```json
{ "questions": [ { "id": "MY-1", "task": "R5", "secondary": ["B2"], "approach": "HYBRID", "difficulty": "ADVANCED", "format": "SINGLE",
  "category": "SITUATIONAL", "environment": "MINING", "stem": "...", "options": [ { "key": "a", "text": "...", "correct": true, "why": "..." } ],
  "explanation": "...", "example": "...", "concept": "...", "objective": 3, "source": "...", "blueprint": "2026", "caseId": "MYCASE" } ],
  "cases": [ { "id": "MYCASE", "title": "...", "text": "..." } ] }
```
| Field | Values |
|---|---|
| task | P1-P8 People, R1-R10 Process, B1-B8 Business Environment |
| approach | PREDICTIVE, AGILE, HYBRID |
| difficulty | BEGINNER, INTERMEDIATE, ADVANCED, EXPERT |
| format | SINGLE, MULTI, MATCHING (add `match` to each option), ORDERING (options in the right order), NUMERIC (`answer`, `tolerance`), POINT (one option for each table row) |
| category | KNOWLEDGE, APPLICATION, ANALYSIS, SITUATIONAL, CALCULATION, CASE_STUDY, DATA |
| environment | MINING, CONSTRUCTION, ENGINEERING, IT, HEALTHCARE, MANUFACTURING, FINANCE, GOVERNMENT, GENERAL |
| exhibit | `{ "kind": "table" / "line" / "bars", "title", "columns": [], "rows": [[]] }` |

## CSV and Excel
One row for each question, with the columns in `samples/questions-sample.csv`. `correct` holds the letters, such as `a` or `a c`.

Optional columns (or JSON fields) for dated material: `year` (2010 or later), `publication`, `source_url`, `source_type`. A year needs a publication or a link. Only add a year you can show from the source.

## Checks before saving
Missing text, wrong number of correct answers, unknown task, no explanation, no reason for a wrong option, no source, repeated IDs, and near-duplicates (numbers are ignored, so changing only figures is caught). Every import arrives as a **draft**.

## Writing in the text files
See the first lines of `content/build.py` and any `content/questions_*.txt`. Put new batches in `content/questions_batch02.txt` and so on, then run `python3 content/build.py`, then `tools/engine.sh`.
