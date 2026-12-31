#!/usr/bin/env python3
"""Turns the plain-text content files into the JSON the app loads. Run: python3 content/build.py
Always add new questions at the END of a file (or in a new questions_*.txt file), so existing question IDs never change."""
import glob, hashlib, json, os, random, re, sys
H = os.path.dirname(os.path.abspath(__file__)); O = os.path.join(H, '../app/src/main/assets/content'); os.makedirs(O, exist_ok=True)
AP = dict(P='PREDICTIVE', A='AGILE', H='HYBRID'); DI = dict(B='BEGINNER', I='INTERMEDIATE', V='ADVANCED', E='EXPERT')
CA = dict(K='KNOWLEDGE', A='APPLICATION', N='ANALYSIS', S='SITUATIONAL', C='CALCULATION', D='DATA')
DN = dict(P='People', R='Process', B='Business Environment'); KIND = dict(I='INTRO', K='EXPLAIN', P='PREDICTIVE', A='AGILE', H='HYBRID', X='EXAMPLE', W='TRAP', S='SUMMARY')
HEAD = dict(I='Introduction', K='The idea', P='In a predictive project', A='In an agile project', H='In a hybrid project', X='On a real project', W='Exam trap', S='Summary')
read = lambda f: open(os.path.join(H, f), encoding='utf8').read().split('\n')
def dump(n, v): json.dump(v, open(os.path.join(O, n), 'w', encoding='utf8'), ensure_ascii=False, separators=(',', ':'))

lessons = {}; cur = None
for l in read('lessons.txt'):
    if l.startswith('@'): cur = l[1:].strip(); lessons[cur] = []
    elif l and l[0] in KIND and l[1:2] == ' ': lessons[cur].append(dict(kind=KIND[l[0]], heading=HEAD[l[0]], body=l[2:].strip()))
dump('lessons.json', [dict(task=t, sections=s) for t, s in lessons.items()])

notes = []; RK = dict(G='GLOSSARY', C='COMPARE', D='GUIDE')
for l in read('reference.txt'):
    m = re.match(r'([GCD]) (.+?) \| (\w+) \| ?(.*)$', l)
    if m: notes.append(dict(id=m[1].lower() + ':' + re.sub(r'\W+', '-', m[2].lower()).strip('-'), kind=RK[m[1]], title=m[2], task=m[3], aliases=[a.strip() for a in m[4].split(',') if a.strip()], body=''))
    elif l.startswith('#'): pass
    elif notes: notes[-1]['body'] = (notes[-1]['body'] + '\n' + l).strip()
dump('reference.json', notes)

cards = []; n = {}
for l in read('flashcards.txt'):
    p = l.split('|')
    if l.startswith('#') or len(p) < 7: continue
    assert len(p) == 7, l
    n[p[1]] = n.get(p[1], 0) + 1; cards.append(dict(id=f'FC-{p[1]}-{n[p[1]]:02d}', topic=p[0], task=p[1], difficulty=DI[p[2]], front=p[3], back=p[4], explanation=p[5], example=p[6]))
dump('flashcards.json', cards)

qs = []; cases = []; num = {}
def finish(q):
    if not q: return
    o = q.pop('_o'); f = q['format']; corr = sum(x['correct'] for x in o)
    if f == 'SINGLE' and corr > 1: q['format'] = 'MULTI'
    if q['_e'] and q['_e']['kind'] == 'table' and 'Tap the row' in q['stem']: q['format'] = 'POINT'
    if q['format'] in ('SINGLE', 'MULTI', 'MATCHING'): random.Random(hashlib.md5(q['id'].encode()).hexdigest()).shuffle(o)
    for i, x in enumerate(o): x['key'] = 'abcdefgh'[i]
    q['options'] = [dict(key=x['key'], text=x['text'], correct=x['correct'], why=x['why'], **({'match': x['match']} if 'match' in x else {})) for x in o]
    e = q.pop('_e')
    if e: q['exhibit'] = e
    qs.append(q)
for f in ['questions_people.txt', 'questions_process.txt', 'questions_business.txt', 'questions_cases.txt'] + sorted(os.path.basename(x) for x in glob.glob(H + '/questions_batch*.txt')):
    q = None; case_text = False
    for ln, l in enumerate(read(f), 1):
        if not l.strip(): case_text = False; continue
        if l.startswith('@case'):
            finish(q); q = None; m = re.match(r'@case (\w+) \| (.+)', l); cases.append(dict(id=m[1], title=m[2], text='')); case_text = True; continue
        if case_text and not l.startswith('#'): cases[-1]['text'] = (cases[-1]['text'] + '\n' + l).strip(); continue
        m = re.match(r'# ([PRB]\d+) ([PAH]) ([BIVE]) (\w+) ([KANSCD]) (\d)(.*)$', l)
        if m:
            finish(q); case_text = False; x = dict(re.findall(r'(\w+)=(\S+)', m[7])); t = m[1]; c = x.get('case')
            k = c or t; num[k] = num.get(k, 0) + 1
            q = dict(id=f'PMA-{c}-{num[k]}' if c else f'PMA-{t}-{num[k]:03d}', task=t, secondary=x['x'].split(',') if 'x' in x else [], approach=AP[m[2]], difficulty=DI[m[3]], format='SINGLE', category='CASE_STUDY' if c else CA[m[5]], environment=m[4].upper(),
                     stem='', objective=int(m[6]), blueprint='2026', status='AI_REVIEWED', revision=1, _o=[], _e=None)
            if c: q['caseId'] = c
            continue
        assert q is not None, (f, ln, l)
        a, b = l[0], l[2:]; w = lambda s: (s.split(' :: ') + [''])[:2]
        if a in '+-' and l[1] == ' ': t, y = w(b); assert y, (f, ln, l); q['_o'].append(dict(text=t.strip(), correct=a == '+', why=y.strip()))
        elif a == '>' : t, y = b.split(' => '); q['format'] = 'MATCHING'; q['_o'].append(dict(text=t, correct=True, why='', match=y))
        elif re.match(r'\d ', l): q['format'] = 'ORDERING'; q['_o'].append(dict(text=b, correct=True, why=''))
        elif a == '?': v, tol = b.split(' | '); q['format'] = 'NUMERIC'; q['answer'] = float(v); q['tolerance'] = float(tol)
        elif a == 'T' and l[1] == ' ': p = b.split('|'); q['_e'] = dict(kind=p[0], title=p[1], columns=p[2:], rows=[])
        elif a == 'R' and l[1] == ' ' and q['_e']: r = b.split('|'); q['_e']['rows'].append(r + [''] * (len(q['_e']['columns']) - len(r)) if q['_e']['kind'] == 'table' else r)
        elif a == '=': q['explanation'] = b.strip()
        elif a == '~': q['example'] = b.strip()
        elif a == '!': q['concept'] = b.strip()
        else: assert not q['_o'], (f, ln, l); q['stem'] = (q['stem'] + '\n' + l).strip()
    finish(q)
cur_qs, qs, num = qs, [], {}
# Period practice: same layout as other questions, plus c, t, r and m lines. Kept in its own file and tables.
q = None; prov = []
for ln, l in enumerate(read('history_questions.txt'), 1):
    if not l.strip() or l.startswith('# Original') or l.startswith('# Lines'): continue
    m = re.match(r'# ([PRB]\d+) ([PAH]) ([BIVE]) (\w+) ([KANSCD]) (\d) era=(E\d{4}) topic=(\w+)$', l)
    if m:
        finish(q); e = m[7]; num[e] = num.get(e, 0) + 1
        q = dict(id=f'PMH-{e[1:]}-{num[e]:03d}', task=m[1], secondary=[], approach=AP[m[2]], difficulty=DI[m[3]], format='SINGLE', category=CA[m[5]], environment=m[4].upper(), stem='', objective=int(m[6]), blueprint='2026', status='AI_REVIEWED', revision=1, _o=[], _e=None)
        prov.append(dict(questionId=q['id'], era=e, topic=m[8], context='', today='', relevance='', modern='')); continue
    a, b = l[0], l[2:]
    if a in '+-' and l[1] == ' ': t, y = b.split(' :: '); q['_o'].append(dict(text=t.strip(), correct=a == '+', why=y.strip()))
    elif a in 'ctrm' and l[1] == ' ' and q['_o']: prov[-1][dict(c='context', t='today', r='relevance', m='modern')[a]] = b.strip()
    elif a == '=': q['explanation'] = b.strip()
    elif a == '~': q['example'] = b.strip()
    elif a == '!': q['concept'] = b.strip()
    else: assert not q['_o'], (ln, l); q['stem'] = (q['stem'] + '\n' + l).strip()
finish(q)
for q in qs:
    q['source'] = 'Original practice question written for this app in the style of its period. It is not a past PMI question.'
assert all(all(p.values()) for p in prov) and len(prov) == len(qs)
old_qs, qs = qs, cur_qs
for q in qs: q['source'] = f"Original question for this app. Reference: 2026 PMP Examination Content Outline, {DN[q['task'][0]]}, Task {q['task'][1:]}."
ver = hashlib.md5(json.dumps([lessons, notes, cards, qs, cases, old_qs, prov, read('labs.txt'), read('concepts.txt')], sort_keys=True).encode()).hexdigest()[:10]
dump('history.json', dict(questions=old_qs, provenance=prov))
dump('questions.json', dict(version=ver, name='Built-in questions, batch 1', questions=qs, cases=cases)); dump('version.json', dict(version=ver))
# Concept map and practice labs
nodes, links = [], []
for l in read('concepts.txt'):
    if not l or l.startswith('#'): continue
    if '|' in l:
        i, title, tasks, col, row, about = l.split('|'); nodes.append(dict(id=i, title=title, tasks=tasks.split(','), col=int(col), row=int(row), about=about))
    else: links.append(l.split('>'))
ids = {n['id'] for n in nodes}; assert all(a in ids and b in ids for a, b in links) and len({(n['col'], n['row']) for n in nodes}) == len(nodes)
labs, trainer = [], []; cur = None
for l in read('labs.txt'):
    if not l.strip() or l.startswith('# '): continue
    if l.startswith('@lab '):
        i, title, group, about = l[5:].split(' | '); cur = dict(id=i, title=title, group=group, about=about, steps=[]); labs.append(cur)
    elif l.startswith('@trainer '):
        kind, sit = l[9:].split(' | ', 1); cur = dict(kind=kind, situation=sit, options=[]); trainer.append(cur)
    elif l.startswith('@ '): cur['steps'].append(dict(situation=l[2:], choices=[]))
    elif l.startswith('* '):
        sc, eff, text, fb = l[2:].split(' | '); e = {}
        for x in eff.split():
            m = re.match(r'(\w+)([+-]\d+)$', x); assert m[1] in ('Schedule', 'Cost', 'Quality', 'Team', 'Trust'), x; e[m[1]] = int(m[2])
        cur['steps'][-1]['choices'].append(dict(score=int(sc), effects=e, text=text, feedback=fb))
    elif l[:2] in ('+ ', '- '): t, y = l[2:].split(' :: '); cur['options'].append(dict(text=t, correct=l[0] == '+', why=y))
    else: raise SystemExit('labs.txt: ' + l)
assert all(len(s['choices']) == 3 and sorted(c['score'] for c in s['choices']) == [0, 1, 2] for x in labs for s in x['steps'])
assert all(len(x['options']) == 4 and sum(o['correct'] for o in x['options']) == 1 for x in trainer)
dump('labs.json', dict(nodes=nodes, links=links, labs=labs, trainer=trainer))
print(f'{len(nodes)} concepts, {len(links)} links, {len(labs)} labs, {len(trainer)} trainer items')
print(f'{len(lessons)} lessons, {len(notes)} notes, {len(cards)} flashcards, {len(qs)} questions, {len(cases)} cases, {len(old_qs)} period questions, version {ver}')
