/* PMP Mastery AI, web version. Plain JavaScript with no libraries. Scoring, exam mix and review timing follow the Android app's engine. */
(function () {
'use strict';
const V = document.documentElement.dataset.v, DAY = 864e5, KEY = 'pmp-mastery-web';
const DOM = { P: 'People', R: 'Process', B: 'Business Environment' }, WEIGHT = { P: 33, R: 41, B: 26 };
const APP = { P: 'Predictive', A: 'Agile', H: 'Hybrid' }, DIF = { B: 'Beginner', I: 'Intermediate', A: 'Advanced', E: 'Expert' };
const NUMS = ['', 'one', 'two', 'three', 'four'];
const $ = s => document.querySelector(s), root = $('#app');
const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const pct = (a, b) => b ? Math.round(100 * a / b) + '%' : '–';
const num = n => n.toLocaleString('en-GB');
const many = (n, w) => num(n) + ' ' + w + (n === 1 ? '' : 's');
const dom = t => t[0];
const shuffle = a => { a = a.slice(); for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
const clock = ms => { const s = Math.max(0, Math.ceil(ms / 1000)), h = Math.floor(s / 3600), m = Math.floor(s % 3600 / 60), x = ('0' + s % 60).slice(-2); return h ? h + ':' + ('0' + m).slice(-2) + ':' + x : m + ':' + x; };
const when = t => new Date(t).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });

const ICON = {
  home: 'M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z', learn: 'M12 7v14M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3Z',
  practice: 'M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7M18.4 2.6a2.1 2.1 0 0 1 3 3L12.4 14.6 8 16l1.400-4.400Z', exam: 'M10 2h4M12 14l3-3M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0', progress: 'M3 3v16a2 2 0 0 0 2 2h16M18 17V9M13 17V5M8 17v-3',
  right: 'm9 18 6-6-6-6', back: 'M19 12H5M12 19l-7-7 7-7', close: 'M18 6 6 18M6 6l12 12', up: 'm18 15-6-6-6 6', down: 'm6 9 6 6 6-6', target: 'M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0M6 12a6 6 0 1 0 12 0a6 6 0 1 0-12 0M10 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
  retry: 'M3 12a9 9 0 1 0 9-9 9.800 9.800 0 0 0-6.700 2.700L3 8M3 3v5h5', save: 'm19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2Z', cards: 'm12.830 2.180a2 2 0 0 0-1.660 0L2.600 6.080a1 1 0 0 0 0 1.830l8.580 3.910a2 2 0 0 0 1.660 0l8.580-3.900a1 1 0 0 0 0-1.830ZM22 17.650l-9.170 4.160a2 2 0 0 1-1.660 0L2 17.650M22 12.650l-9.170 4.160a2 2 0 0 1-1.660 0L2 12.650',
  grid: 'M3 3h18v18H3ZM3 9h18M3 15h18M9 3v18M15 3v18', flag: 'M4 22V4a1 1 0 0 1 .4-.8A6 6 0 0 1 8 2c3 0 5 2 7.300 2A5 5 0 0 0 20 2.600V15a6 6 0 0 1-4 1c-3 0-5-2-8-2a6 6 0 0 0-4 1.500', check: 'M20 6 9 17l-5-5', mix: 'm18 14 4 4-4 4M18 2l4 4-4 4M2 18h2a4 4 0 0 0 3.300-1.700l5.400-8.600A4 4 0 0 1 16 6h6M2 6h2a4 4 0 0 1 3.600 2.200M22 18h-6a4 4 0 0 1-3.300-1.800'
};
const ic = n => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true"><path d="${ICON[n]}"/></svg>`;

/* ---------- saved progress ---------- */
const fresh = () => ({ v: 1, q: {}, log: [], saved: {}, cards: {}, les: {}, ses: null, exam: null, done: [] });
let S = fresh(), cannotSave = false;
const sane = d => d && typeof d === 'object' && d.v === 1 && ['q', 'saved', 'cards', 'les'].every(k => d[k] && typeof d[k] === 'object') && Array.isArray(d.log) && Array.isArray(d.done);
try { const d = JSON.parse(localStorage.getItem(KEY)); if (sane(d)) S = Object.assign(fresh(), d); } catch (e) { cannotSave = true; }
function save() { try { localStorage.setItem(KEY, JSON.stringify(S)); cannotSave = false; } catch (e) { cannotSave = true; } }

/* ---------- content ---------- */
let Q = [], byId = {}, CASES = {}, ST = null, failed = false;
function load() {
  failed = false;
  const get = f => fetch('data/' + f + '?v=' + V).then(r => { if (!r.ok) throw Error(r.status); return r.json(); });
  const a = get('study.json').then(d => { ST = d; render(); });
  const b = get('questions.json').then(d => { Q = d.questions; byId = {}; Q.forEach(q => { byId[q.id] = q; }); d.cases.forEach(c => { CASES[c.id] = c; }); tidy(); render(); });
  Promise.all([a, b]).catch(() => { failed = true; render(); });
}
/** Drops unfinished work that names a question which a newer bank no longer has. */
function tidy() { if (S.ses && !S.ses.ids.every(i => byId[i])) S.ses = null; if (S.exam && !S.exam.ids.every(i => byId[i])) S.exam = null; }

/* ---------- scoring ---------- */
const keys = r => String(r || '').split(',').filter(Boolean);
const pairs = r => { const o = {}; String(r || '').split(';').forEach(p => { const x = p.split('='); if (x[1]) o[x[0]] = x[1]; }); return o; };
const number = r => { const s = String(r == null ? '' : r).replace(/[,$%\s]/g, '').replace('−', '-'); return s !== '' && isFinite(s) ? Number(s) : null; };
const right = q => q.o.filter(o => o.y).map(o => o.k);
function answered(q, r) {
  if (!r) return false;
  if (q.f === 'MATCHING') return Object.keys(pairs(r)).length === q.o.length;
  if (q.f === 'MULTI') return keys(r).length === right(q).length;
  if (q.f === 'NUMERIC') return number(r) !== null;
  return true;
}
function correct(q, r) {
  if (!r) return false;
  if (q.f === 'MULTI') return keys(r).sort().join() === right(q).sort().join();
  if (q.f === 'ORDERING') return r === q.o.map(o => o.k).join();
  if (q.f === 'MATCHING') { const p = pairs(r); return q.o.every(o => { const c = q.o.find(x => x.k === p[o.k]); return c && c.m === o.m; }); }
  if (q.f === 'NUMERIC') { const v = number(r); return v !== null && Math.abs(v - q.n) <= q.tol + 1e-9; }
  return right(q)[0] === r;
}
function order(q) {
  const k = q.o.map(o => o.k);
  if (q.f === 'POINT' || k.length < 2) return k.join('');
  let o = shuffle(k);
  if (q.f === 'ORDERING') while (o.join() === k.join()) o = shuffle(k);
  return o.join('');
}

/* ---------- spaced review and choosing questions ---------- */
/** One record per question: [attempts, wrong, last answer right, last time, due, streak, days, ease] */
function record(q, ok) {
  const now = Date.now(), r = S.q[q.id] || [0, 0, 0, 0, 0, 0, 0, 2.3];
  r[0]++; r[2] = ok ? 1 : 0; r[3] = now;
  if (!ok) { r[1]++; r[5] = 0; r[7] = Math.max(1.3, r[7] - 0.2); r[6] = 1; }
  else { r[7] = Math.min(2.8, r[7] + 0.05); const d = (r[5] === 0 ? (r[1] ? 2 : 4) : r[5] === 1 ? 7 : r[6] * r[7]) * (r[1] >= 3 ? 0.6 : 1); r[6] = Math.round(Math.min(120, Math.max(1, d)) * 10) / 10; r[5]++; }
  r[7] = Math.round(r[7] * 100) / 100; r[4] = now + r[6] * DAY; S.q[q.id] = r;
  S.log.push([q.t, q.a, ok ? 1 : 0, now]); if (S.log.length > 4000) S.log = S.log.slice(-4000);
}
/** From 0 (strong) to 1 (weak). Few answers pull a topic toward the middle, and recent answers count more. */
function weakness() {
  const now = Date.now(), w = {};
  S.log.forEach(l => { const k = Math.pow(0.5, (now - l[3]) / (30 * DAY)), x = w[l[0]] = w[l[0]] || { w: 0, c: 0, n: 0, r: 0 }; x.w += k; x.n++; if (l[2]) { x.c += k; x.r++; } });
  Object.values(w).forEach(x => { x.score = 1 - (x.c + 1.95) / (x.w + 3); });
  return w;
}
const weakTasks = () => { const w = weakness(); return Object.keys(w).filter(t => w[t].n >= 4 && w[t].score > 0.38).sort((a, b) => w[b].score - w[a].score).map(t => ({ t, n: w[t].n, r: w[t].r })); };
function ranks(pool, weak) {
  const now = Date.now(), w = weak ? weakness() : {}, m = {};
  pool.forEach(q => {
    const r = S.q[q.id]; let s = Math.random();
    if (!r) s += 2; else { const age = (now - r[3]) / DAY; if (!r[2]) s += 1.2 + 0.3 * Math.min(4, r[1]); if (r[4] <= now) s += 0.8; if (age < 2) s -= 4; else if (age < 7) s -= 1; }
    if (weak && w[q.t]) s += 3 * w[q.t].score;
    m[q.id] = s;
  });
  return m;
}
function pick(pool, n, weak) {
  const m = ranks(pool, weak), l = pool.slice().sort((a, b) => m[b.id] - m[a.id]), out = [];
  // Case questions only make sense together, so a whole case comes along while there is room.
  for (const q of l) { if (out.length >= n) break; if (out.includes(q.id)) continue; if (!q.cs) out.push(q.id); else l.filter(x => x.cs === q.cs && !out.includes(x.id)).sort((a, b) => a.id < b.id ? -1 : 1).slice(0, n - out.length).forEach(x => out.push(x.id)); }
  return out;
}
function quota(total, w) {
  const sum = Object.values(w).reduce((a, b) => a + b, 0), raw = Object.keys(w).map(k => ({ k, v: total * w[k] / sum })), out = {};
  raw.forEach(x => { out[x.k] = Math.floor(x.v); });
  const left = total - Object.values(out).reduce((a, b) => a + b, 0);
  raw.sort((a, b) => b.v % 1 - a.v % 1).slice(0, left).forEach(x => { out[x.k]++; });
  return out;
}
/** Takes questions task by task, so one task cannot crowd out the others. */
function spread(c, n, m) {
  const g = {}; c.forEach(q => (g[q.t] = g[q.t] || []).push(q));
  const l = shuffle(Object.values(g)).map(x => x.sort((a, b) => m[b.id] - m[a.id])), out = [];
  while (out.length < n && l.some(x => x.length)) l.forEach(x => { if (out.length < n && x.length) out.push(x.shift()); });
  return out;
}
/** The exam mix: domain weights from the 2026 outline, about 40% predictive, and case studies first in a full exam. */
function examForm(n, cases, pool) {
  const m = ranks(pool), w = {}; Object.keys(WEIGHT).forEach(d => { if (pool.some(q => dom(q.t) === d)) w[d] = WEIGHT[d]; });
  const need = quota(n, w), first = [], used = new Set();
  if (cases) {
    const g = {}; pool.forEach(q => { if (q.cs) (g[q.cs] = g[q.cs] || []).push(q); });
    const avg = l => l.reduce((a, q) => a + m[q.id], 0) / l.length;
    Object.values(g).sort((a, b) => avg(b) - avg(a)).slice(0, cases).forEach(l => { const c = {}; l.forEach(q => { c[dom(q.t)] = (c[dom(q.t)] || 0) + 1; }); if (Object.keys(c).every(d => need[d] >= c[d])) { l.sort((a, b) => a.id < b.id ? -1 : 1).forEach(q => { first.push(q); used.add(q.id); need[dom(q.t)]--; }); } });
  }
  let left = Object.values(need).reduce((a, b) => a + b, 0), pred = Math.round(n * 0.4) - first.filter(q => q.a === 'P').length, rest = [];
  Object.keys(need).forEach(d => {
    const c = pool.filter(q => dom(q.t) === d && !used.has(q.id) && !q.cs), k = need[d], want = left ? Math.min(k, Math.max(0, Math.round(pred * k / left))) : 0;
    const a = spread(c.filter(q => q.a === 'P'), want, m); let got = a.concat(spread(c.filter(q => q.a !== 'P'), k - a.length, m));
    if (got.length < k) got = got.concat(spread(c.filter(q => !got.includes(q)), k - got.length, m));
    got.forEach(q => used.add(q.id)); rest = rest.concat(got); left -= k; pred -= got.filter(q => q.a === 'P').length;
  });
  rest = shuffle(rest);
  if (!cases) return { ids: rest.map(q => q.id), secs: [rest.length] };
  const half = Math.ceil(rest.length / 2);
  return { ids: first.concat(rest).map(q => q.id), secs: [first.length, half, rest.length - half].filter(Boolean) };
}

/* ---------- small pieces of page ---------- */
const row = (href, icon, t, sub, end) => `<a class="row" href="${href}" style="color:inherit;text-decoration:none">${ic(icon)}<span><b>${esc(t)}</b>${sub ? `<span class="sm mut">${esc(sub)}</span>` : ''}</span>${end ? `<b>${esc(end)}</b>` : ''}${ic('right')}</a>`;
const act = (a, v, icon, t, sub, off) => `<button class="row" data-a="${a}" data-v="${esc(v)}"${off ? ' disabled style="opacity:.5"' : ''}>${ic(icon)}<span><b>${esc(t)}</b>${sub ? `<span class="sm mut">${esc(sub)}</span>` : ''}</span>${ic('right')}</button>`;
const bar = (a, b, c) => `<div class="bar" aria-hidden="true"><i style="width:${b ? 100 * a / b : 0}%${c ? `;background:var(--${c})` : ''}"></i></div>`;
const kv = (k, a, b, c) => `<div class="kv"><span>${esc(k)}</span><b>${b ? a + ' of ' + b : 'None yet'}</b></div>${bar(a, b, c)}`;
const chips = (name, opts, cur) => `<div class="grp"><h3>${name[1]}</h3><div class="chips" role="group" aria-label="${name[1]}">${opts.map(o => `<button class="chip" data-a="f" data-v="${name[0]}:${o[0]}" aria-pressed="${cur === o[0]}">${o[1]}</button>`).join('')}</div></div>`;
const TABS = [['home', 'Home', 'home'], ['learn', 'Learn', 'learn'], ['practice', 'Practice', 'practice'], ['exam', 'Mock exam', 'exam'], ['progress', 'Progress', 'progress']];
function page(title, body, o) {
  o = o || {};
  return `<header class="top">${o.back ? `<a class="ic" href="${o.back}" aria-label="${o.close ? 'Leave' : 'Back'}" style="color:inherit">${ic(o.close ? 'close' : 'back')}</a>` : ''}<h1>${esc(title)}</h1>${o.extra || ''}</header><main tabindex="-1">${cannotSave ? '<p class="card gold sm">This browser isn\'t saving your progress. That usually means private browsing is on.</p>' : ''}${body}</main>` +
    (o.foot ? `<div class="foot"><div>${o.foot}</div></div>` : o.tab ? `<nav class="tabs" aria-label="Main"><div>${TABS.map(t => `<a href="#/${t[0]}"${o.tab === t[0] ? ' aria-current="page"' : ''}><span>${ic(t[2])}</span>${t[1]}</a>`).join('')}</div></nav>` : '');
}
const waiting = (title, tab) => page(title, failed ? '<div class="card"><h2>The app couldn\'t finish loading</h2><p>Check your internet connection, then try again. After the first full load it works without internet.</p><button class="btn p" data-a="reload">Try again</button></div>' : '<p class="mut" role="status">Getting the questions ready. The first time takes a little longer.</p>', { tab });

/* ---------- questions ---------- */
function exhibit(q, r, shown) {
  const e = q.ex; if (!e) return '';
  let h = '';
  if (e.kind === 'table') {
    const tap = q.f === 'POINT' && q.o.length === e.rows.length;
    h = `<div class="wrap"><table><thead><tr>${e.columns.map(c => `<th scope="col">${esc(c)}</th>`).join('')}</tr></thead><tbody>${e.rows.map((x, i) => {
      const o = tap && q.o[i], c = !o ? '' : shown ? (o.y ? 'ok' : r === o.k ? 'no' : '') : r === o.k ? 'on' : '';
      return `<tr class="${tap && !shown ? 'pick ' : ''}${c}"${tap && !shown ? ` data-a="ans" data-v="${o.k}"` : ''}>${x.map((t, j) => `<td>${tap && !shown && !j ? `<button data-a="ans" data-v="${o.k}" aria-pressed="${r === o.k}">${esc(t)}</button>` : esc(t)}</td>`).join('')}</tr>`;
    }).join('')}</tbody></table></div>`;
  } else {
    const W = 340, H = 190, L = 34, B = 24, T = 14, n = e.columns.length, vals = e.rows.map(x => x.slice(1).map(Number)), all = [].concat(...vals);
    let lo = e.kind === 'bars' ? 0 : Math.min(...all), hi = Math.max(...all); const pad = (hi - lo) * 0.1 || 1; hi += pad; if (lo !== 0) lo = Math.max(lo - pad, lo > 0 && lo < hi / 2 ? 0 : lo - pad);
    const y = v => T + (H - T - B) * (1 - (v - lo) / (hi - lo)), step = (W - L - 8) / n, x = i => L + step * (i + 0.5), col = ['--ink', '--bad', '--good', '--P'], skip = n > 7 ? 2 : 1;
    const ref = t => /limit|target/i.test(t), color = (t, i) => /limit/i.test(t) ? '--bad' : /target/i.test(t) ? '--good' : i ? col[i % 4 === 1 ? 3 : i % 4] : '--ink';
    const fmt = v => Math.round(v) === v ? v : v.toFixed(1);
    h = `<svg class="chart" viewBox="0 0 ${W} ${H}" role="img" aria-label="${esc(e.title + '. ' + e.rows.map(x => x[0] + ': ' + x.slice(1).map((v, i) => e.columns[i] + ' ' + v).join(', ')).join('. '))}">` +
      [Math.min(...all), Math.max(...all)].concat(e.kind === 'bars' ? [0] : []).map(v => `<line x1="${L}" x2="${W - 8}" y1="${y(v)}" y2="${y(v)}" stroke="var(--line)"/><text x="${L - 6}" y="${y(v) + 4}" text-anchor="end">${fmt(v)}</text>`).join('') +
      e.columns.map((c, i) => i % skip ? '' : `<text x="${x(i)}" y="${H - 7}" text-anchor="middle">${esc(c)}</text>`).join('') +
      (e.kind === 'bars' ? vals[0].map((v, i) => `<rect x="${x(i) - step * 0.32}" y="${y(v)}" width="${step * 0.64}" height="${y(0) - y(v)}" rx="3" fill="var(--P)"/><text x="${x(i)}" y="${y(v) - 4}" text-anchor="middle">${v}</text>`).join('')
        : vals.map((l, k) => `<polyline points="${l.map((v, i) => x(i) + ',' + y(v)).join(' ')}" fill="none" stroke="var(${color(e.rows[k][0], k)})" stroke-width="2.4"${ref(e.rows[k][0]) ? ' stroke-dasharray="5 4"' : ''}/>` + (ref(e.rows[k][0]) ? '' : l.map((v, i) => `<circle cx="${x(i)}" cy="${y(v)}" r="3" fill="var(${color(e.rows[k][0], k)})"/>`).join(''))).join('')) + '</svg>' +
      (e.rows.length > 1 ? `<div class="leg">${e.rows.map((x, k) => `<span><i style="background:var(${color(x[0], k)})"></i>${esc(x[0])}</span>`).join('')}</div>` : '');
  }
  return `<div class="card"><h3>${esc(e.title)}</h3>${h}</div>`;
}
let caseOpen = true;
function question(q, r, ord, shown) {
  const opt = k => q.o.find(o => o.k === k), c = q.cs && CASES[q.cs], list = ord.split('').map(opt);
  let h = (c ? `<details class="case"${caseOpen ? ' open' : ''}><summary>Case study: ${esc(c.title)}</summary><p>${esc(c.text)}</p></details>` : '') + `<p class="stem">${esc(q.s)}</p>` + exhibit(q, r, shown);
  const why = (o, mine) => `<span class="why">${o.y ? `<b>${mine ? 'Correct, and you chose it.' : 'Correct answer.'}</b> ` : mine ? '<b>You chose this.</b> ' : ''}${esc(o.w)}</span>`;
  if (q.f === 'SINGLE' || q.f === 'MULTI' || (q.f === 'POINT' && (shown || !q.ex || q.ex.kind !== 'table'))) {
    const on = keys(r);
    if (q.f === 'MULTI' && !shown) h += `<p class="sm mut">Choose ${NUMS[right(q).length]}. ${on.length} chosen.</p>`;
    h += `<div class="opts">${list.map((o, i) => { const m = on.includes(o.k); return shown ? `<div class="opt ${o.y ? 'ok' : m ? 'no' : ''}"><span class="key">${'ABCDEF'[i]}</span><span>${esc(o.t)}${why(o, m)}</span></div>` : `<button class="opt" data-a="${q.f === 'MULTI' ? 'tog' : 'ans'}" data-v="${o.k}" aria-pressed="${m}"><span class="key">${'ABCDEF'[i]}</span><span>${esc(o.t)}</span></button>`; }).join('')}</div>`;
  } else if (q.f === 'ORDERING') {
    const cur = r ? keys(r) : ord.split('');
    if (!shown) h += `<p class="sm mut">Use the arrows to move each step.</p><div class="opts">${cur.map((k, i) => `<div class="opt"><span class="key">${i + 1}</span><span>${esc(opt(k).t)}</span><div class="mv"><button data-a="mv" data-v="${k}:-1" aria-label="Move step ${i + 1} up"${i ? '' : ' disabled'}>${ic('up')}</button><button data-a="mv" data-v="${k}:1" aria-label="Move step ${i + 1} down"${i < cur.length - 1 ? '' : ' disabled'}>${ic('down')}</button></div></div>`).join('')}</div>`;
    else h += `<h3>The best order</h3><div class="opts">${q.o.map((o, i) => { const at = r ? keys(r).indexOf(o.k) : -1; return `<div class="opt ${at === i ? 'ok' : r ? 'no' : ''}"><span class="key">${i + 1}</span><span>${esc(o.t)}${at >= 0 && at !== i ? `<span class="why">You put this at ${at + 1}.</span>` : ''}</span></div>`; }).join('')}</div>`;
  } else if (q.f === 'MATCHING') {
    const p = pairs(r), seen = new Set(), ch = list.filter(o => !seen.has(o.m) && seen.add(o.m));
    h += `${shown ? '' : '<p class="sm mut">Choose the match for each item.</p>'}<div class="opts">${q.o.map((o, i) => { const got = p[o.k] && opt(p[o.k]); return shown ? `<div class="opt ${got && got.m === o.m ? 'ok' : r ? 'no' : ''}"><span>${esc(o.t)}<span class="why"><b>${esc(o.m)}</b>${got && got.m !== o.m ? '<br>You chose: ' + esc(got.m) : ''}</span></span></div>` : `<div class="card" style="gap:10px"><label for="m${i}">${esc(o.t)}</label><select id="m${i}" data-c="match" data-v="${o.k}"><option value="">Choose a match</option>${ch.map(x => `<option value="${x.k}"${got && got.m === x.m ? ' selected' : ''}>${esc(x.m)}</option>`).join('')}</select></div>`; }).join('')}</div>`;
  } else if (q.f === 'NUMERIC') {
    h += shown ? `<div class="card"><p>Correct answer: <b>${q.n}</b></p>${r ? `<p>Your answer: <b>${esc(r)}</b></p>` : ''}</div>` : `<div class="grp"><label for="n"><b>Your answer</b></label><input type="text" id="n" inputmode="decimal" autocomplete="off" data-i="num" value="${esc(r)}"></div>`;
  }
  return h;
}
function explain(q, r) {
  const ok = correct(q, r);
  return `<section class="card res ${ok ? 'ok' : 'no'}" id="res" tabindex="-1"><h2>${ok ? 'Correct' : r ? 'Not quite' : 'Not answered'}</h2><p>${esc(q.e)}</p>${q.x ? `<p><b>On a real project:</b> ${esc(q.x)}</p>` : ''}</section>
  <div class="card"><div class="btns"><button class="btn" data-a="keep" data-v="${q.id}" aria-pressed="${!!S.saved[q.id]}">${ic('save')}${S.saved[q.id] ? 'Saved' : 'Save'}</button><a class="btn" href="#/lesson/${q.t}" style="color:inherit;text-decoration:none">${ic('learn')}Read the lesson</a></div>
  <p class="sm mut">${esc(DOM[dom(q.t)])}, ${esc(ST ? ST.titles[q.t].toLowerCase() : q.t)}. ${APP[q.a]}. ${DIF[q.d]}.</p><p class="sm mut">Think the answer is wrong? Tell us this question number: <b>${q.id}</b></p></div>`;
}

/* ---------- screens ---------- */
const IOS = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const APPMODE = navigator.standalone === true || (window.matchMedia && matchMedia('(display-mode: standalone)').matches);
let filt = { d: '', a: '', l: '', n: '10' }, offline = false, grid = false, examAsk = null;
const V_ = {
  home() {
    const n = S.log.length, k = S.log.filter(l => l[2]).length, h = new Date().getHours(), les = Object.keys(S.les).length;
    return page('PMP Mastery AI', `<div><h1>Good ${h < 12 ? 'morning' : h < 18 ? 'afternoon' : 'evening'}</h1><p class="mut">Learn. Practise. Prepare. Succeed.</p></div>
    ${IOS && !APPMODE ? `<div class="card gold"><h3>Add it to your iPhone first</h3><p>In Safari, tap the Share button, then <b>Add to Home Screen</b>. It then opens like an app and works without internet.</p><p class="sm">Do this before you start. The Home Screen app keeps its own progress, and Safari can clear progress if you don't come back for 7 days.</p></div>` : ''}
    ${S.exam ? examCard() : ''}
    ${S.ses ? `<div class="card navy"><div><h2>Continue where you stopped</h2><p class="mut">${esc(S.ses.t)}, question ${S.ses.i + 1} of ${S.ses.ids.length}</p></div><a class="btn p" href="#/do" style="text-decoration:none">Continue</a></div>` : `<div class="card navy"><div><h2>Quick 10</h2><p class="mut">A mixed set, with new questions first.</p></div><button class="btn p" data-a="go" data-v="quick">Start</button></div>`}
    <div class="card stats"><div><b>${num(n)}</b><span class="sm mut">Answers</span></div><div><b>${pct(k, n)}</b><span class="sm mut">Right</span></div><div><b>${les} of 26</b><span class="sm mut">Lessons</span></div></div>
    <div class="card tight">${row('#/learn', 'learn', 'Lessons', 'One for each task in the 2026 exam outline')}${row('#/cards', 'cards', 'Flashcards', 'Short daily revision')}${row('#/exam', 'exam', 'Mock exam', 'Full, shorter and focused exams')}</div>
    <p class="sm mut">This is a test version. A PMP expert has not reviewed the questions yet. If something looks wrong, send a screenshot to the person who shared the link with you.${offline ? ' The app is saved on this device and works without internet.' : ''}</p>
    <p class="sm mut">Independent app, not affiliated with or endorsed by PMI.</p>`, { tab: 'home' });
  },
  learn() {
    if (!ST) return waiting('Learn', 'learn');
    const n = Object.keys(S.les).length;
    return page('Learn', `<div class="card"><h3>${n} of 26 lessons finished</h3>${bar(n, 26)}</div><div class="card tight">${row('#/cards', 'cards', 'Flashcards', ST.cards.length + ' cards')}</div>` + Object.keys(DOM).map(d => { const t = Object.keys(ST.titles).filter(x => x[0] === d); return `<section class="card tight"><div style="padding:12px 0 6px"><h2>${DOM[d]}</h2><p class="sm mut">${WEIGHT[d]}% of the exam. ${t.filter(x => S.les[x]).length} of ${t.length} finished.</p></div>${t.map((x, i) => row('#/lesson/' + x, S.les[x] ? 'check' : 'learn', (i + 1) + '. ' + ST.titles[x], S.les[x] ? 'Finished' : '')).join('')}</section>`; }).join(''), { tab: 'learn' });
  },
  lesson(t) {
    if (!ST) return waiting('Lesson', 'learn');
    if (!ST.lessons[t]) return V_.learn();
    const s = ST.lessons[t], of = k => s.filter(x => x[0] === k).map(x => `<p class="read">${esc(x[1])}</p>`).join(''), all = Object.keys(ST.titles), nx = all[all.indexOf(t) + 1];
    return page(DOM[t[0]], `<h1>${esc(ST.titles[t])}</h1>${of('INTRO')}<div class="card"><h3>You will learn to</h3><ul class="goals">${ST.goals[t].map(g => `<li>${esc(g)}</li>`).join('')}</ul></div>${of('EXPLAIN')}
    ${[['PREDICTIVE', 'In a predictive project'], ['AGILE', 'In an agile project'], ['HYBRID', 'In a hybrid project'], ['EXAMPLE', 'On a real project']].map(k => `<h2>${k[1]}</h2>${of(k[0])}`).join('')}
    <div class="card gold"><h2>Exam traps</h2>${of('TRAP')}</div><h2>Summary</h2>${of('SUMMARY')}
    <button class="btn p" data-a="go" data-v="task:${t}">Practise 10 questions on this</button><button class="btn" data-a="lesdone" data-v="${t}">${ic('check')}${S.les[t] ? 'Finished. Tap to undo' : 'Mark as finished'}</button>${nx ? `<a class="btn" href="#/lesson/${nx}" style="color:inherit;text-decoration:none">Next: ${esc(ST.titles[nx])}</a>` : ''}`, { back: '#/learn', tab: 'learn' });
  },
  cards() {
    if (!ST) return waiting('Flashcards', 'learn');
    const c = S.cards, miss = ST.cards.filter(x => c[x[0]] && !c[x[0]][0]).length, good = ST.cards.filter(x => c[x[0]] && c[x[0]][0] >= 3).length, topics = [...new Set(ST.cards.map(x => x[1]))].sort();
    return page('Flashcards', `<div class="card navy"><div><h2>Daily revision</h2><p class="mut">15 cards: the ones due today, then new ones.</p></div><button class="btn p" data-a="deck" data-v="daily">Start</button></div><div class="card">${kv('Mastered', good, ST.cards.length)}</div>
    <div class="card tight">${act('deck', 'missed', 'retry', 'Cards you missed', many(miss, 'card'), !miss)}</div><h2>By topic</h2><div class="card tight">${topics.map(t => act('deck', 't:' + t, 'cards', t, many(ST.cards.filter(x => x[1] === t).length, 'card'))).join('')}</div>`, { back: '#/learn', tab: 'learn' });
  },
  card() {
    if (!ST || !deck) return V_.cards();
    if (deck.i >= deck.ids.length) return page('Flashcards', `<div class="card center"><h1>${deck.ok} of ${deck.ids.length}</h1><p>${deck.ok === deck.ids.length ? 'You knew every card.' : 'The cards you missed come back tomorrow.'}</p><a class="btn p" href="#/cards" style="text-decoration:none">Done</a></div>`, { back: '#/cards' });
    const x = ST.cards.find(y => y[0] === deck.ids[deck.i]);
    return page('Flashcards', `<div class="kv sm mut"><span>Card ${deck.i + 1} of ${deck.ids.length}</span><span>${esc(x[1])}</span></div>${bar(deck.i, deck.ids.length)}` + (deck.show
      ? `<div class="card flip" id="res" tabindex="-1"><p class="sm mut">${esc(x[3])}</p><p class="big">${esc(x[4])}</p><p>${esc(x[5])}</p>${x[6] ? `<p class="sm mut">${esc(x[6])}</p>` : ''}</div>` : `<button class="card flip" data-a="flip"><span class="big">${esc(x[3])}</span><span class="sm mut">Think of the answer, then tap</span></button>`),
    { back: '#/cards', foot: deck.show ? '<div class="btns"><button class="btn" data-a="knew" data-v="0">Missed it</button><button class="btn p" data-a="knew" data-v="1">I knew it</button></div>' : '<button class="btn p" data-a="flip" style="width:100%">Show answer</button>' });
  },
  practice() {
    if (!Q.length) return waiting('Practice', 'practice');
    const miss = Q.filter(q => S.q[q.id] && !S.q[q.id][2]).length, kept = Object.keys(S.saved).filter(i => byId[i]).length, wk = weakTasks().length, pool = match().length;
    return page('Practice', `${S.ses ? `<div class="card gold"><div><h3>Continue where you stopped</h3><p>${esc(S.ses.t)}, question ${S.ses.i + 1} of ${S.ses.ids.length}</p></div><a class="btn p" href="#/do" style="text-decoration:none">Continue</a></div>` : ''}
    <div class="card tight">${act('go', 'quick', 'practice', 'Quick 10', 'A mixed set with new questions first')}${act('go', 'weak', 'target', 'Weak topics', wk ? 'From your own results: ' + many(wk, 'topic') : S.log.length < 20 ? 'Answer about 20 questions first' : 'No weak topics right now', !wk)}${act('go', 'missed', 'retry', 'Questions you missed', many(miss, 'question'), !miss)}${act('go', 'saved', 'save', 'Saved questions', many(kept, 'question'), !kept)}${act('go', 'formats', 'mix', 'Every question type', 'Matching, ordering, charts, calculations and more')}</div>
    <h2>Build your own set</h2><div class="card">${chips(['d', 'Domain'], [['', 'All']].concat(Object.entries(DOM)), filt.d)}${chips(['a', 'Approach'], [['', 'All']].concat(Object.entries(APP)), filt.a)}${chips(['l', 'Difficulty'], [['', 'All']].concat(Object.entries(DIF)), filt.l)}${chips(['n', 'How many'], ['5', '10', '20', '50'].map(x => [x, x]), filt.n)}
    <p class="sm mut" role="status">${many(pool, 'question')} to choose from</p><button class="btn p" data-a="go" data-v="own"${pool ? '' : ' disabled'}>Start</button></div>`, { tab: 'practice' });
  },
  do() {
    if (!Q.length) return waiting('Practice', 'practice');
    const s = S.ses; if (!s) return V_.practice();
    const q = byId[s.ids[s.i]], r = s.r[s.i] || '', shown = s.ok[s.i] != null, n = s.ok.filter(x => x != null).length, k = s.ok.filter(x => x === 1).length, last = s.i === s.ids.length - 1;
    return page(s.t, `<div class="kv sm mut"><span>Question ${s.i + 1} of ${s.ids.length}</span><span>${n ? k + ' of ' + n + ' right' : DIF[q.d]}</span></div>${bar(s.i + (shown ? 1 : 0), s.ids.length)}${question(q, r, s.ord[s.i], shown)}${shown ? explain(q, r) : ''}`,
      { back: '#/practice', foot: shown ? `<div class="btns"><b class="verdict ${s.ok[s.i] ? 'y' : 'n'}" aria-hidden="true">${ic(s.ok[s.i] ? 'check' : 'close')}${s.ok[s.i] ? 'Correct' : 'Not quite'}</b><button class="btn p" data-a="next">${last ? 'See how you did' : 'Next question'}</button></div>` : `<div class="btns"><button class="btn fit" data-a="next">Skip</button><button class="btn p" data-a="check" id="check"${answered(q, r) ? '' : ' disabled'}>Check answer</button></div>` });
  },
  finished() {
    const s = lastSet; if (!s) return V_.practice();
    const k = s.ok.filter(x => x === 1).length, n = s.ok.filter(x => x != null).length, miss = s.ids.filter((_, i) => s.ok[i] === 0);
    return page('Set finished', `<div class="card center"><h1>${k} of ${n} right</h1>${s.ids.length - n ? `<p class="mut">${many(s.ids.length - n, 'question')} skipped</p>` : ''}</div>${miss.length ? `<button class="btn p" data-a="again">Try the ${miss.length === 1 ? 'one' : miss.length} you missed</button>` : ''}<button class="btn${miss.length ? '' : ' p'}" data-a="go" data-v="quick">Quick 10</button><a class="btn" href="#/home" style="color:inherit;text-decoration:none">Home</a>`, { back: '#/practice', tab: 'practice' });
  },
  exam() {
    if (!Q.length) return waiting('Mock exam', 'exam');
    const off = !!S.exam;
    return page('Mock exam', `${S.exam ? examCard(true) : `<div class="card navy"><div><h2>Full mock exam</h2><p class="mut">The shape of the 2026 PMP exam: 180 questions, 240 minutes and two 10-minute breaks. People 33%, Process 41%, Business Environment 26%.</p></div><button class="btn p" data-a="ask" data-v="full">Start full exam</button></div>`}
    <h2>Shorter exams</h2>${off ? '<p class="sm mut">Finish or delete the exam in progress to start another.</p>' : ''}<div class="card tight">${Object.entries(EXAMS).filter(e => !e[1].f && e[0] !== 'full').map(e => act('ask', e[0], 'exam', e[1].t, `${e[1].n} questions, ${e[1].m} minutes`, off)).join('')}</div>
    <h2>Focused exams</h2><div class="card tight">${Object.entries(EXAMS).filter(e => e[1].f).map(e => act('ask', e[0], 'target', e[1].t, `${e[1].n} questions, ${e[1].m} minutes`, off)).join('')}</div>
    ${S.done.length ? `<h2>Finished exams</h2><div class="card tight">${S.done.map(d => row('#/result/' + d.at, 'progress', d.t, when(d.at), pct(d.k, d.n))).join('')}</div>` : ''}
    <p class="sm mut">These are practice exams made by this app. Results are not PMI scores.</p>`, { tab: 'exam' });
  },
  run() {
    if (!Q.length) return waiting('Mock exam', 'exam');
    const x = S.exam; if (!x) return V_.exam();
    const from = start(x), to = from + x.secs[x.s], lastSec = x.s === x.secs.length - 1;
    if (x.brk) return page('Break', `<div class="card center" style="padding:36px 20px"><h1 id="brk" style="font-size:46px">${clock(x.brk - Date.now())}</h1><p>The exam clock is stopped. The next section starts when the 10 minutes end, or when you are ready.</p><button class="btn p" data-a="section">Start the next section</button></div>`, { back: '#/exam', close: 1 });
    const t = `<span class="clock${left(x) < 3e5 ? ' low' : ''}" id="clock" aria-label="Time left">${clock(left(x))}</span>`;
    if (grid) {
      const un = []; for (let i = from; i < to; i++) if (!answered(byId[x.ids[i]], x.r[i])) un.push(i);
      return page(x.secs.length > 1 ? `Section ${x.s + 1} of ${x.secs.length}` : 'Your answers', `<p>${un.length ? many(un.length, 'question') + ' not answered yet.' : 'Every question is answered.'} A gold diamond means you marked it.</p><div class="grid">${Array.from({ length: to - from }, (_, j) => from + j).map(i => `<button data-a="jump" data-v="${i}" class="${answered(byId[x.ids[i]], x.r[i]) ? 'a' : ''}${x.m[i] ? ' m' : ''}${i === x.i ? ' cur' : ''}" aria-label="Question ${i + 1}${answered(byId[x.ids[i]], x.r[i]) ? ', answered' : ', not answered'}${x.m[i] ? ', marked' : ''}">${i + 1}</button>`).join('')}</div>`,
        { back: '#/exam', close: 1, extra: t, foot: `<div class="btns"><button class="btn" data-a="grid">Back to questions</button><button class="btn p" data-a="${lastSec ? 'finish' : 'break'}">${lastSec ? 'Finish exam' : 'Take break'}</button></div>` });
    }
    const q = byId[x.ids[x.i]];
    return page(`${x.i + 1} of ${x.ids.length}`, `${bar(x.i + 1, x.ids.length)}${question(q, x.r[x.i] || '', x.ord[x.i], false)}`,
      { back: '#/exam', close: 1, extra: t + `<button class="ic" data-a="grid" aria-label="All questions" style="margin:0 -10px 0 0">${ic('grid')}</button>`, foot: `<div class="btns"><button class="btn fit" data-a="step" data-v="-1"${x.i > from ? '' : ' disabled'}>Back</button><button class="btn" data-a="mark" aria-pressed="${!!x.m[x.i]}">${ic('flag')}${x.m[x.i] ? 'Marked' : 'Mark'}</button><button class="btn p" data-a="step" data-v="1">${x.i === to - 1 ? 'Review' : 'Next'}</button></div>` });
  },
  result(at) {
    const d = S.done.find(x => x.at === +at); if (!Q.length || !d) return Q.length ? V_.exam() : waiting('Result', 'exam');
    const by = (o, k, c) => Object.keys(o).filter(x => d[k][x]).map(x => kv(o[x], d[k][x][0], d[k][x][1], c ? x : '')).join('');
    return page('Exam result', `<div class="card"><div class="center" style="display:flex;flex-direction:column"><h1 style="font-size:46px">${pct(d.k, d.n)}</h1><p>${esc(d.t)}, ${when(d.at)}</p></div><div class="stats"><div><b>${d.k}</b><span class="sm mut">Correct</span></div><div><b>${d.a - d.k}</b><span class="sm mut">Incorrect</span></div><div><b>${d.n - d.a}</b><span class="sm mut">Unanswered</span></div></div><p class="sm mut">${d.over ? 'The time ran out. ' : ''}Time used: ${clock(d.used)}. This is your practice accuracy. It is not a PMI score, and PMI does not publish a pass mark. All parts must be right for a question to count.</p></div>
    <div class="card"><h2>By domain</h2>${by(DOM, 'dom', 1)}</div><div class="card"><h2>By approach</h2>${by(APP, 'app')}</div>
    ${d.ids && d.ids.every(i => byId[i]) ? `<h2>Review your answers</h2><div class="grid">${d.ids.map((id, i) => { const r = d.r[i], ok = correct(byId[id], r); return `<button data-a="see" data-v="${d.at}/${i}" style="background:var(--${ok ? 'goods' : r ? 'bads' : 'card'})" aria-label="Question ${i + 1}, ${ok ? 'correct' : r ? 'incorrect' : 'not answered'}">${i + 1}<br><span class="sm" aria-hidden="true">${ok ? '✓' : r ? '✕' : '–'}</span></button>`; }).join('')}</div>` : '<p class="sm mut">Only your five latest exams keep their questions for review.</p>'}`, { back: '#/exam', tab: 'exam' });
  },
  review(at, i) {
    const d = S.done.find(x => x.at === +at); i = +i; if (!Q.length || !d || !d.ids || !byId[d.ids[i]]) return V_.exam();
    const q = byId[d.ids[i]], r = d.r[i] || '';
    return page(`Question ${i + 1} of ${d.n}`, question(q, r, d.ord[i], true) + explain(q, r), { back: '#/result/' + at, foot: `<div class="btns"><button class="btn" data-a="see" data-v="${at}/${i - 1}"${i ? '' : ' disabled'}>Back</button><button class="btn p" data-a="see" data-v="${at}/${i + 1}"${i < d.n - 1 ? '' : ' disabled'}>Next</button></div>` });
  },
  progress() {
    if (!ST) return waiting('Progress', 'progress');
    const n = S.log.length, k = S.log.filter(l => l[2]).length, by = (o, f, c) => Object.keys(o).map(x => { const l = S.log.filter(y => f(y) === x); return kv(o[x], l.filter(y => y[2]).length, l.length, c ? x : ''); }).join(''), wk = weakTasks().slice(0, 5);
    return page('Progress', `<div class="card"><div class="stats"><div><b>${pct(k, n)}</b><span class="sm mut">Right</span></div><div><b>${num(n)}</b><span class="sm mut">Answers</span></div><div><b>${num(Object.keys(S.q).length)}</b><span class="sm mut">Different questions</span></div></div>${Q.length ? `<p class="sm mut">The bank has ${num(Q.length)} questions.</p>` : ''}<p class="sm mut">This is a study guide from your own practice. It does not predict your exam result.</p></div>
    <div class="card"><h2>By domain</h2>${by(DOM, l => l[0][0], 1)}</div><div class="card"><h2>By approach</h2>${by(APP, l => l[1])}</div>
    <h2>Topics to work on</h2>${wk.length ? `<div class="card tight">${wk.map(w => act('go', 'task:' + w.t, 'target', ST.titles[w.t], `${w.r} of ${w.n} right. Tap to practise`)).join('')}</div>` : `<p class="mut">${n < 20 ? 'Answer about 20 questions and your weak topics will show here.' : 'No weak topics right now.'}</p>`}
    <h2>Your data</h2><div class="card"><p class="sm mut">Your progress stays only on this device, in this browser. A backup lets you move it or get it back.</p><button class="btn" data-a="backup">Save a backup</button><button class="btn" data-a="restore">Restore a backup</button><input type="file" id="file" accept=".json,application/json" hidden><button class="btn bad" data-a="wipe">Delete all progress</button></div>`, { tab: 'progress' });
  }
};
function examCard(del) { const x = S.exam; return `<div class="card navy"><div><h2>Exam in progress</h2><p class="mut">${esc(x.t)}: ${clock(left(x))} left, question ${x.i + 1} of ${x.ids.length}</p></div><div class="btns"><a class="btn p" href="#/run" style="text-decoration:none">Continue</a>${del ? '<button class="btn fit" data-a="drop">Delete</button>' : ''}</div></div>`; }

/* ---------- practice sets ---------- */
let lastSet = null, deck = null;
const match = () => Q.filter(q => (!filt.d || dom(q.t) === filt.d) && (!filt.a || q.a === filt.a) && (!filt.l || q.d === filt.l));
function begin(t, ids) { if (!ids.length) return; S.ses = { t, ids, ord: ids.map(i => order(byId[i])), r: ids.map(() => ''), ok: ids.map(() => null), i: 0 }; save(); caseOpen = true; go('do'); }
function newSet(v) {
  if (!Q.length) { go('practice'); return; }
  if (v === 'quick') begin('Quick 10', pick(Q, 10));
  else if (v === 'weak') { const w = weakTasks().map(x => x.t); begin('Weak topics', pick(Q.filter(q => w.includes(q.t)), 10, true)); }
  else if (v === 'missed') begin('Questions you missed', shuffle(Q.filter(q => S.q[q.id] && !S.q[q.id][2])).slice(0, 20).map(q => q.id));
  else if (v === 'saved') begin('Saved questions', Object.keys(S.saved).filter(i => byId[i]).slice(0, 50));
  else if (v === 'formats') { const m = ranks(Q), best = f => Q.filter(f).sort((a, b) => m[b.id] - m[a.id])[0]; begin('Every question type', [q => q.f === 'SINGLE' && !q.ex && !q.cs, q => q.f === 'MULTI', q => q.f === 'MATCHING', q => q.f === 'ORDERING', q => q.f === 'NUMERIC' && !q.cs, q => q.f === 'POINT', q => q.ex && q.ex.kind === 'line', q => q.ex && q.ex.kind === 'bars'].map(best).filter(Boolean).map(q => q.id)); }
  else if (v === 'own') begin('Your own set', pick(match(), +filt.n));
  else if (v.startsWith('task:')) begin(ST.titles[v.slice(5)], pick(Q.filter(q => q.t === v.slice(5)), 10));
}

/* ---------- exams ---------- */
const EXAMS = { full: { t: 'Full mock exam', n: 180, m: 240, c: 10 }, half: { t: 'Half exam', n: 90, m: 120 }, short: { t: 'Short exam', n: 60, m: 80 }, prac: { t: 'Practice exam', n: 30, m: 40 }, quick: { t: 'Quick assessment', n: 10, m: 13 },
  P: { t: 'People', n: 20, m: 27, f: q => dom(q.t) === 'P' }, R: { t: 'Process', n: 20, m: 27, f: q => dom(q.t) === 'R' }, B: { t: 'Business Environment', n: 20, m: 27, f: q => dom(q.t) === 'B' },
  pre: { t: 'Predictive exam', n: 30, m: 40, f: q => q.a === 'P' }, agi: { t: 'Agile exam', n: 30, m: 40, f: q => q.a === 'A' }, hyb: { t: 'Hybrid exam', n: 30, m: 40, f: q => q.a === 'H' } };
const left = x => x.mins * 6e4 - x.used, start = x => x.secs.slice(0, x.s).reduce((a, b) => a + b, 0);
function startExam(k) { const e = EXAMS[k], f = examForm(e.n, e.c || 0, e.f ? Q.filter(e.f) : Q); S.exam = { t: e.t, mins: e.m, ids: f.ids, secs: f.secs, ord: f.ids.map(i => order(byId[i])), r: {}, m: {}, i: 0, s: 0, used: 0, brk: 0 }; grid = false; caseOpen = true; save(); go('run'); }
function endExam(over) {
  const x = S.exam, d = { at: Date.now(), t: x.t, n: x.ids.length, k: 0, a: 0, used: Math.min(x.used, x.mins * 6e4), over: over ? 1 : 0, dom: {}, app: {}, ids: x.ids, ord: x.ord, r: [] };
  x.ids.forEach((id, i) => {
    const q = byId[id], r = answered(q, x.r[i]) ? x.r[i] : '', ok = correct(q, r); d.r.push(r); if (r) { d.a++; record(q, ok); } if (ok) d.k++;
    [[d.dom, dom(q.t)], [d.app, q.a]].forEach(z => { const c = z[0][z[1]] = z[0][z[1]] || [0, 0]; c[1]++; if (ok) c[0]++; });
  });
  S.exam = null; S.done.unshift(d); S.done = S.done.slice(0, 40); S.done.slice(5).forEach(o => { delete o.ids; delete o.ord; delete o.r; }); grid = false; save(); location.replace('#/result/' + d.at); if (at() !== 'result') render();
}
function nextSection() { const x = S.exam; x.brk = 0; x.s++; x.i = start(x); grid = false; save(); render(true); }
let tickAt = 0, saves = 0;
setInterval(() => {
  const now = Date.now(), x = S.exam, gap = now - tickAt; tickAt = now;
  if (!x || at() !== 'run' || !Q.length || document.hidden) return;
  if (x.brk) { if (now >= x.brk) nextSection(); else { const b = $('#brk'); if (b) b.textContent = clock(x.brk - now); } return; }
  // If the phone was locked or the page was frozen, that time does not count.
  x.used += Math.min(gap, 2000);
  if (left(x) <= 0) { endExam(true); return; }
  const c = $('#clock'); if (c) { c.textContent = clock(left(x)); c.className = 'clock' + (left(x) < 3e5 ? ' low' : ''); }
  if (++saves % 5 === 0) save();
}, 1000);
window.addEventListener('pagehide', save); document.addEventListener('visibilitychange', () => { if (document.hidden) save(); });

/* ---------- asking before something that can't be undone ---------- */
function ask(title, text, yes, fn) {
  const d = document.createElement('dialog');
  if (!d.showModal) { if (confirm(title + '\n\n' + text)) fn(); return; }
  d.setAttribute('aria-labelledby', 'dt'); d.innerHTML = `<h2 id="dt">${esc(title)}</h2><p>${esc(text)}</p><div class="btns"><button class="btn" data-x="0">${yes ? 'Cancel' : 'Close'}</button>${yes ? `<button class="btn p" data-x="1">${esc(yes)}</button>` : ''}</div>`;
  d.addEventListener('click', e => { const b = e.target.closest('[data-x]'); if (b) { d.close(); if (b.dataset.x === '1') fn(); } }); d.addEventListener('close', () => d.remove());
  document.body.appendChild(d); d.showModal();
}

/* ---------- what each tap does ---------- */
const cur = () => at() === 'run' ? { q: byId[S.exam.ids[S.exam.i]], get: () => S.exam.r[S.exam.i] || '', set: v => { S.exam.r[S.exam.i] = v; }, ord: S.exam.ord[S.exam.i] } : { q: byId[S.ses.ids[S.ses.i]], get: () => S.ses.r[S.ses.i], set: v => { S.ses.r[S.ses.i] = v; }, ord: S.ses.ord[S.ses.i] };
const A = {
  reload: load, go: newSet, f(v) { const p = v.split(':'); filt[p[0]] = p[1]; render(); },
  ans(v) { cur().set(v); save(); render(); },
  tog(v) { const c = cur(), k = keys(c.get()); c.set((k.includes(v) ? k.filter(x => x !== v) : k.concat(v)).sort().join()); save(); render(); },
  mv(v) { const p = v.split(':'), c = cur(), k = c.get() ? keys(c.get()) : c.ord.split(''), i = k.indexOf(p[0]), j = i + +p[1]; if (j < 0 || j >= k.length) return; [k[i], k[j]] = [k[j], k[i]]; c.set(k.join()); save(); render(); },
  check() { const s = S.ses, q = byId[s.ids[s.i]], r = s.r[s.i]; if (!answered(q, r) || s.ok[s.i] != null) return; const ok = correct(q, r); s.ok[s.i] = ok ? 1 : 0; record(q, ok); save(); render(); const e = $('#res'); if (e) { e.focus({ preventScroll: true }); const b = e.getBoundingClientRect(); if (b.top > innerHeight - 160) ($('.opt.no') || $('.opt.ok') || e).scrollIntoView({ block: 'center' }); } },
  next() { const s = S.ses; caseOpen = true; if (s.i < s.ids.length - 1) { s.i++; save(); render(true); } else { lastSet = s; S.ses = null; save(); location.replace('#/finished'); } },
  again() { const s = lastSet; begin('Questions you missed', s.ids.filter((_, i) => s.ok[i] === 0)); },
  keep(v) { if (S.saved[v]) delete S.saved[v]; else S.saved[v] = 1; save(); render(); },
  lesdone(v) { if (S.les[v]) delete S.les[v]; else S.les[v] = 1; save(); render(); },
  deck(v) {
    const now = Date.now(), c = S.cards; let l = ST.cards;
    if (v === 'missed') l = shuffle(l.filter(x => c[x[0]] && !c[x[0]][0])); else if (v === 'daily') l = shuffle(l.filter(x => c[x[0]] && c[x[0]][1] <= now)).concat(shuffle(l.filter(x => !c[x[0]])), shuffle(l.filter(x => c[x[0]] && c[x[0]][1] > now))).slice(0, 15); else l = shuffle(l.filter(x => x[1] === v.slice(2)));
    deck = { ids: l.map(x => x[0]), i: 0, ok: 0, show: false }; go('card');
  },
  flip() { deck.show = true; render(); const e = $('#res'); if (e) e.focus({ preventScroll: true }); },
  knew(v) { const id = deck.ids[deck.i], c = S.cards[id] || [0, 0]; if (v === '1') { c[0]++; deck.ok++; } else c[0] = 0; c[1] = Date.now() + [1, 3, 7, 16, 35, 60][Math.min(5, c[0])] * DAY; S.cards[id] = c; deck.i++; deck.show = false; save(); render(true); },
  ask(v) { const e = EXAMS[v]; ask(e.t, `${e.n} questions in ${e.m} minutes.${e.c ? ' Two breaks of 10 minutes, which don\'t use exam time. You can\'t return to a section once its break starts.' : ''} Your answers are saved as you go. If you leave, the clock stops and you can continue later.`, 'Start', () => startExam(v)); },
  drop() { ask('Delete this exam?', 'Its answers will be deleted and it won\'t count in your results.', 'Delete', () => { S.exam = null; save(); render(); }); },
  grid() { grid = !grid; render(true); }, jump(v) { S.exam.i = +v; grid = false; caseOpen = true; save(); render(true); },
  step(v) { const x = S.exam, i = x.i + +v, a = start(x), b = a + x.secs[x.s]; if (i >= b) grid = true; else if (i >= a) { const same = byId[x.ids[i]].cs && byId[x.ids[i]].cs === byId[x.ids[x.i]].cs; if (!same) caseOpen = true; x.i = i; } save(); render(true); },
  mark() { const x = S.exam; if (x.m[x.i]) delete x.m[x.i]; else x.m[x.i] = 1; save(); render(); },
  break() { ask('Start your break?', 'You can\'t return to this section after the break starts.', 'Start break', () => { S.exam.brk = Date.now() + 6e5; save(); render(true); }); },
  section: nextSection,
  finish() { const x = S.exam, n = x.ids.filter((id, i) => !answered(byId[id], x.r[i])).length; ask('Finish the exam?', n ? many(n, 'question') + ' not answered. Unanswered questions count as incorrect.' : 'You have answered every question.', 'Finish', () => endExam(false)); },
  see(v) { location.replace('#/review/' + v); },
  backup() {
    const name = 'pmp-mastery-backup-' + new Date().toISOString().slice(0, 10) + '.json', f = new File([JSON.stringify(S)], name, { type: 'application/json' });
    if (IOS && navigator.canShare && navigator.canShare({ files: [f] })) { navigator.share({ files: [f] }).catch(() => {}); return; }
    const a = document.createElement('a'); a.href = URL.createObjectURL(f); a.download = name; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 6e4);
  },
  restore() { $('#file').click(); },
  wipe() { ask('Delete all progress?', 'Your answers, results, saved questions and lessons will be deleted from this device. This can\'t be undone.', 'Delete', () => { S = fresh(); lastSet = deck = null; save(); render(true); }); }
};
root.addEventListener('click', e => { const b = e.target.closest('[data-a]'); if (b && !b.disabled) A[b.dataset.a](b.dataset.v); });
root.addEventListener('toggle', e => { if (e.target.classList.contains('case')) caseOpen = e.target.open; }, true);
root.addEventListener('input', e => { if (e.target.dataset.i !== 'num') return; const c = cur(); c.set(e.target.value.trim()); save(); const b = $('#check'); if (b) b.disabled = !answered(c.q, c.get()); });
root.addEventListener('keydown', e => { if (e.key === 'Enter' && e.target.dataset.i === 'num') { e.target.blur(); if (at() === 'do') A.check(); } });
root.addEventListener('change', e => {
  if (e.target.dataset.c === 'match') { const c = cur(), p = pairs(c.get()); if (e.target.value) p[e.target.dataset.v] = e.target.value; else delete p[e.target.dataset.v]; c.set(Object.keys(p).sort().map(k => k + '=' + p[k]).join(';')); save(); render(); }
  if (e.target.id === 'file' && e.target.files[0]) e.target.files[0].text().then(t => { let d = null; try { d = JSON.parse(t); } catch (x) { /* handled below */ } if (!sane(d)) { ask('That file isn\'t a backup', 'Choose a file that this app saved. Your progress has not changed.'); return; } ask('Restore this backup?', 'It replaces the progress on this device.', 'Restore', () => { S = Object.assign(fresh(), d); if (Q.length) tidy(); save(); render(true); }); });
});

/* ---------- drawing ---------- */
const at = () => location.hash.slice(2).split('/')[0] || 'home';
const go = h => { if (location.hash === '#/' + h) render(true); else location.hash = '#/' + h; };
let shownHash = null;
function render(top) {
  const p = location.hash.slice(2).split('/'), f = Object.prototype.hasOwnProperty.call(V_, p[0]) ? V_[p[0]] : V_.home, moved = shownHash !== location.hash; shownHash = location.hash;
  const a = document.activeElement, keep = !top && !moved && a && a.dataset ? (a.id ? '#' + CSS.escape(a.id) : a.dataset.a ? `[data-a="${CSS.escape(a.dataset.a)}"]${a.dataset.v != null ? `[data-v="${CSS.escape(a.dataset.v)}"]` : ''}` : '') : '';
  root.innerHTML = f(p[1], p[2]); document.title = ($('.top h1') || {}).textContent + ' · PMP Mastery AI';
  if (top || moved) { scrollTo(0, 0); const m = $('main'); if (m) m.focus({ preventScroll: true }); } else if (keep) { const e = root.querySelector(keep + (keep[0] === '[' ? ':not(tr)' : '')); if (e) e.focus({ preventScroll: true }); }
}
window.addEventListener('hashchange', () => { grid = false; render(); });
render(); load();
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').then(() => navigator.serviceWorker.ready).then(() => { offline = true; if (at() === 'home') render(); }).catch(() => {});
if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(() => {});
})();
