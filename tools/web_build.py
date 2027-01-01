"""Prepares the PMP Mastery AI web version from the Android app's content.

Usage: python3 tools/web_build.py
Run it again after the question bank changes, or after any edit to the web app's files.
"""
import hashlib, json, pathlib, re, shutil

root = pathlib.Path(__file__).resolve().parent.parent
src = root / "app/src/main"
out = root / "docs/web"
content = src / "assets/content"
data = out / "data"
data.mkdir(parents=True, exist_ok=True)


def dump(name, value):
    (data / name).write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


bank = json.loads((content / "questions.json").read_text(encoding="utf-8"))
questions = []
for q in bank["questions"]:
    if q["status"] == "RETIRED":
        continue
    row = {"id": q["id"], "t": q["task"], "a": q["approach"][0], "d": q["difficulty"][0], "f": q["format"], "s": q["stem"],
           "e": q["explanation"], "x": q["example"], "c": q["concept"]}
    row["o"] = [{k: v for k, v in (("k", o["key"]), ("t", o["text"]), ("y", 1 if o["correct"] else 0), ("w", o.get("why")), ("m", o.get("match"))) if v} for o in q["options"]]
    if "answer" in q:
        row["n"], row["tol"] = q["answer"], q["tolerance"]
    if q.get("caseId"):
        row["cs"] = q["caseId"]
    if q.get("exhibit"):
        row["ex"] = q["exhibit"]
    questions.append(row)
dump("questions.json", {"questions": questions, "cases": bank["cases"]})

blueprint = (root / "engine/src/main/kotlin/com/pmpmastery/engine/Blueprint.kt").read_text(encoding="utf-8")
titles = dict(re.findall(r't\("([PRB]\d+)", "([^"]+)"', blueprint))
goals = {m[0]: re.findall(r'"([^"]+)"', m[1])[1:] for m in re.findall(r't\("([PRB]\d+)", ("(?:[^"]+)"(?:, "[^"]+")*)\)', blueprint)}
lessons = {l["task"]: [[s["kind"], s["body"]] for s in l["sections"]] for l in json.loads((content / "lessons.json").read_text(encoding="utf-8"))}
cards = [[c["id"], c["topic"], c["task"], c["front"], c["back"], c["explanation"], c["example"]] for c in json.loads((content / "flashcards.json").read_text(encoding="utf-8"))]
assert len(titles) == 26 and set(lessons) == set(titles) == set(goals), "outline and lessons do not match"
dump("study.json", {"titles": titles, "goals": goals, "lessons": lessons, "cards": cards})

fonts = out / "fonts"
fonts.mkdir(exist_ok=True)
for f in ("figtree_regular", "figtree_semibold", "serif_regular", "serif_semibold"):
    shutil.copy(src / f"res/font/{f}.ttf", fonts / f"{f}.ttf")

# One version for all files, so a phone never mixes an old file with a new one.
files = [out / n for n in ("app.css", "app.js", "data/questions.json", "data/study.json")]
digest = hashlib.sha256()
for f in files:
    digest.update(f.read_bytes())
digest.update(re.sub(rb"v=[0-9a-f]+|data-v=\"[0-9a-f]*\"", b"", (out / "index.html").read_bytes()))
version = digest.hexdigest()[:10]
page = (out / "index.html").read_text(encoding="utf-8")
page = re.sub(r"(app\.(?:css|js))\?v=\w*", rf"\1?v={version}", page)
page = re.sub(r'data-v="\w*"', f'data-v="{version}"', page)
(out / "index.html").write_text(page, encoding="utf-8")
worker = (out / "sw.js").read_text(encoding="utf-8")
(out / "sw.js").write_text(re.sub(r"const V = '\w*'", f"const V = '{version}'", worker), encoding="utf-8")
print(len(questions), "questions,", len(cards), "cards, version", version)
