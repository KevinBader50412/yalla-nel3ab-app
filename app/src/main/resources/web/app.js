/* Yalla Nel3ab, browser app.
   Talks to the Java server's JSON API (/api/...). Every rule (full sides, levels,
   referee venues, deadlines...) is enforced by MySQL triggers; this file only shows
   the data and sends the user's choices. Nothing user-typed is ever put in innerHTML. */
'use strict';

// ---------------------------------------------------------------- tiny DOM helper
const $ = (s, root = document) => root.querySelector(s);
function h(tag, attrs, ...kids) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v == null || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k.startsWith('on') && typeof v === 'function') el.addEventListener(k.slice(2), v);
    else if (k === 'value') el.value = v;
    else if (v === true) el.setAttribute(k, '');
    else el.setAttribute(k, v);
  }
  for (const c of kids.flat(Infinity)) {
    if (c == null || c === false) continue;
    el.append(c instanceof Node ? c : String(c));
  }
  return el;
}

const ICONS = {
  home: '<path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  calendar: '<rect x="3" y="4.5" width="18" height="16.5" rx="2"/><path d="M3 9.5h18M8 3v3M16 3v3"/>',
  users: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c.6-3.6 3.2-5.5 6.5-5.5s5.9 1.9 6.5 5.5"/><path d="M16 4.6a3.5 3.5 0 0 1 0 6.8M18 14.8c2 .7 3.2 2.4 3.5 5.2"/>',
  trophy: '<path d="M7 4h10v5a5 5 0 0 1-10 0z"/><path d="M7 6H4v1a3 3 0 0 0 3 3M17 6h3v1a3 3 0 0 1-3 3M12 14v3M8 21h8M9 17h6v4H9z"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c.8-4.2 4-6.5 8-6.5s7.2 2.3 8 6.5"/>',
  building: '<path d="M4 21V5a1 1 0 0 1 1-1h9a1 1 0 0 1 1 1v16M15 9h4a1 1 0 0 1 1 1v11M2 21h20M8 8h3M8 12h3M8 16h3"/>',
  flag: '<path d="M5 21V4M5 4h11l-2 4 2 4H5"/>',
  chart: '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2"/>',
  terminal: '<rect x="2.5" y="4" width="19" height="16" rx="2"/><path d="m7 9 3 3-3 3M13 15h4"/>',
  logout: '<path d="M15 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4M10 16l-4-4 4-4M6 12h10"/>',
  alert: '<path d="M12 3 2 20h20z"/><path d="M12 10v4M12 17h.01"/>',
  check: '<path d="m5 12.5 4.5 4.5L19 7"/>',
  x: '<path d="M6 6l12 12M18 6 6 18"/>',
  more: '<circle cx="5" cy="12" r="1.3"/><circle cx="12" cy="12" r="1.3"/><circle cx="19" cy="12" r="1.3"/>',
  pin: '<path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z"/><circle cx="12" cy="9.5" r="2.5"/>',
  grid: '<rect x="4" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.5"/><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.5"/><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.5"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
};
function icon(name, size = 20) {
  const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  s.setAttribute('viewBox', '0 0 24 24');
  s.setAttribute('width', size); s.setAttribute('height', size);
  s.setAttribute('fill', 'none'); s.setAttribute('stroke', 'currentColor');
  s.setAttribute('stroke-width', '2'); s.setAttribute('stroke-linecap', 'round'); s.setAttribute('stroke-linejoin', 'round');
  s.setAttribute('aria-hidden', 'true');
  s.innerHTML = ICONS[name] || '';           // fixed strings above, never data
  return s;
}

// ---------------------------------------------------------------- formatting
const LOCALE = 'en-GB';
const fDay = new Intl.DateTimeFormat(LOCALE, { weekday: 'short', day: 'numeric', month: 'short' });
const fDate = new Intl.DateTimeFormat(LOCALE, { day: 'numeric', month: 'short', year: 'numeric' });
const fTime = new Intl.DateTimeFormat(LOCALE, { hour: '2-digit', minute: '2-digit' });
const fMonth = new Intl.DateTimeFormat(LOCALE, { month: 'short' });
const fNum = new Intl.NumberFormat(LOCALE, { maximumFractionDigits: 2 });
const plural = new Intl.PluralRules('en');
const isoDT = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/;
const isoD = /^\d{4}-\d{2}-\d{2}$/;
const toDate = v => new Date(isoD.test(v) ? v + 'T00:00' : v);
const count = (n, one, many = one + 's') => `${fNum.format(n)} ${plural.select(n) === 'one' ? one : many}`;
const money = n => '$' + fNum.format(n);
const isMoneyCol = c => /fee|price/i.test(c);
function fmtWhen(v) { const d = toDate(v); return `${fDay.format(d)}, ${fTime.format(d)}`; }
function fmt(v, col = '') {
  if (v == null || v === '') return '';
  if (typeof v === 'boolean') return v ? 'Yes' : 'No';
  if (typeof v === 'number') return isMoneyCol(col) ? money(v) : fNum.format(v);
  if (typeof v === 'string' && isoDT.test(v)) return fmtWhen(v);
  if (typeof v === 'string' && isoD.test(v)) return fDate.format(toDate(v));
  return String(v);
}
const firstName = n => (n || '').trim().split(/\s+/)[0] || n;
function initials(name) {
  const skip = /^(jr|sr|ii|iii|iv)\.?$/i;
  const words = (name || '').trim().split(/\s+/).filter(w => !skip.test(w));
  const seg = s => (window.Intl && Intl.Segmenter ? [...new Intl.Segmenter().segment(s)][0]?.segment : s[0]) || '';
  if (!words.length) return '?';
  return (seg(words[0]) + (words.length > 1 ? seg(words[words.length - 1]) : '')).toUpperCase();
}
function todayISO(offsetDays = 0) {
  const d = new Date(); d.setDate(d.getDate() + offsetDays);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

// ---------------------------------------------------------------- state & API
const store = {
  get(k) { try { return JSON.parse(localStorage.getItem(k)); } catch { return null; } },
  set(k, v) { try { v == null ? localStorage.removeItem(k) : localStorage.setItem(k, JSON.stringify(v)); } catch { /* private mode */ } },
};
const state = {
  user: store.get('yn.user'),        // {id, name}
  admin: store.get('yn.admin') === true,
  find: store.get('yn.find') || { sport: null, city: '', from: '', free: false, level: false },
  cache: {},
};

async function api(path, { body, method } = {}) {
  const opts = { method: method || (body ? 'POST' : 'GET'), headers: {} };
  if (state.user) opts.headers['X-User'] = state.user.id;
  if (body) {
    const p = new URLSearchParams();
    for (const [k, v] of Object.entries(body)) {
      if (v == null || v === '' || v === false) continue;
      if (Array.isArray(v)) v.forEach(x => p.append(k, x)); else p.append(k, v);
    }
    opts.body = p;
  }
  let res;
  try { res = await fetch(path, opts); }
  catch { throw new Error('Cannot reach the Yalla Nel3ab server. Is it still running?'); }
  const data = await res.json().catch(() => ({ error: 'The server sent an unexpected answer.' }));
  if (!res.ok) throw new Error(friendly((data.error || 'Something went wrong.').replace(/\s{2,}/g, ' ')));
  return data;
}
const post = (path, body = {}) => api(path, { body, method: 'POST' });
/** Database rule messages, said the way a player would want to hear them, with the next step. */
const NEXT_STEP = {
  C12: 'Check your level for this sport in Profile.',
  C9: 'Try the other side, or join the waiting list.',
  C18: 'This side is for one team. Join the other side, or join that team first.',
  C2: 'Pick another time or another field.',
};
function friendly(msg) {
  const m = /\(rule (C\d+)\)\s*$/.exec(msg);
  const text = msg.replace(/\s*\(rule C\d+\)\s*$/, '');
  return m && NEXT_STEP[m[1]] ? `${text} ${NEXT_STEP[m[1]]}` : text;
}
const qs = o => {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(o)) if (v != null && v !== '' && v !== false) p.append(k, v);
  const s = p.toString();
  return s ? '?' + s : '';
};
async function cached(key, path) {
  if (!state.cache[key]) state.cache[key] = api(path).catch(e => { delete state.cache[key]; throw e; });
  return state.cache[key];
}
const sports = () => cached('sports', '/api/sports');
const levels = () => cached('levels', '/api/levels');
const cities = () => cached('cities', '/api/cities');

// ---------------------------------------------------------------- UI pieces
function toast(message, isError = false) {
  const t = h('div', { class: 'toast' + (isError ? ' err' : ''), role: isError ? 'alert' : null },
    icon(isError ? 'alert' : 'check', 18), h('span', {}, message));
  $('#toasts').append(t);
  setTimeout(() => { t.classList.add('leaving'); setTimeout(() => t.remove(), 220); }, isError ? 6500 : 3200);
}

/** Runs an action, shows the result, refreshes the page. */
async function act(fn, okMessage, button) {
  if (button) button.disabled = true;
  try {
    const r = await fn();
    if (okMessage) toast(typeof okMessage === 'function' ? okMessage(r) : okMessage);
    await refresh();
    return r;
  } catch (e) { toast(e.message, true); }
  finally { if (button) button.disabled = false; }
}

function badge(text) {
  const t = String(text);
  const low = t.toLowerCase();
  const key = low.includes('waiting') ? 'waiting' : /side a$/.test(low) ? 'side-a' : /side b$/.test(low) ? 'side-b' : low.split(/[\s(]/)[0];
  return h('span', { class: 'badge b-' + key }, t.charAt(0).toUpperCase() + t.slice(1));
}
const BADGE_COLS = new Set(['Status', 'Payment', 'Direction', 'Role', 'My role']);

function emptyState({ title, text, action }) {
  return h('div', { class: 'empty' }, h('h3', {}, title), text ? h('p', {}, text) : null, action || null);
}

/** Any query result as a table. Columns starting with "_" are hidden ids. */
function table(rows, { pick, actions, empty, selected } = {}) {
  if (!rows || !rows.length) return emptyState(empty || { title: 'Nothing here yet' });
  const cols = Object.keys(rows[0]).filter(k => !k.startsWith('_'));
  const tbody = h('tbody');
  for (const r of rows) {
    const tr = h('tr', pick ? {
      class: 'pick', tabindex: 0, 'aria-selected': selected && selected(r) ? 'true' : null,
      onclick: e => { if (!e.target.closest('button,select')) pick(r); },
      onkeydown: e => { if (e.key === 'Enter' && e.target === tr) pick(r); },
    } : {});
    for (const c of cols) {
      const v = r[c];
      if (BADGE_COLS.has(c) && v) tr.append(h('td', { 'data-l': c }, h('div', { class: 'meta' }, String(v).split(', ').map(badge))));
      else if (typeof v === 'number') tr.append(h('td', { class: 'n', 'data-l': c }, fmt(v, c)));
      else if (typeof v === 'string' && (isoDT.test(v) || isoD.test(v))) tr.append(h('td', { class: 'd', 'data-l': c }, fmt(v, c)));
      else tr.append(h('td', { 'data-l': c, title: v && String(v).length > 36 ? String(v) : null }, fmt(v, c)));
    }
    if (actions) tr.append(h('td', { class: 'acts', 'data-l': '' }, h('div', { class: 'btn-row' }, actions(r))));
    tbody.append(tr);
  }
  return h('div', { class: 'table-wrap' }, h('div', { class: 'table-scroll' },
    h('table', { class: 'stackable' },
      h('thead', {}, h('tr', {}, cols.map(c => h('th', { scope: 'col', class: rows.some(r => typeof r[c] === 'number') ? 'n' : null }, c)),
        actions ? h('th', {}, h('span', { class: 'sr' }, 'Actions')) : null)),
      tbody)));
}

const field = (label, control, hint) => h('label', { class: 'field' }, h('span', {}, label), control, hint ? h('small', { class: 'muted small' }, hint) : null);
function select(name, options, { value, placeholder, required, onchange, id } = {}) {
  const s = h('select', { name, required, onchange, id });
  if (placeholder != null) s.append(h('option', { value: '' }, placeholder));
  for (const o of options) {
    const val = typeof o === 'object' ? o.id : o;
    const lab = typeof o === 'object' ? o.label : o;
    s.append(h('option', { value: val, selected: value != null && String(value) === String(val) }, lab));
  }
  return s;
}
const input = (name, attrs = {}) => h('input', { name, type: 'text', ...attrs });
const checkbox = (name, label, attrs = {}) => h('label', { class: 'check' }, h('input', { type: 'checkbox', name, value: attrs.value ?? 'true', checked: attrs.checked, onchange: attrs.onchange }), label);
const checks = (name, options, chosen = []) => h('div', { class: 'checks' },
  options.map(o => checkbox(name, o.label, { value: o.id, checked: chosen.includes(o.id) })));
const btn = (label, attrs = {}) => h('button', { type: 'button', class: 'btn', ...attrs }, label);

/**
 * Modal dialog (a bottom sheet on phones). Resolves with the onSubmit result,
 * or null when closed. Errors thrown by onSubmit stay inside the dialog.
 */
function dialog({ title, body, submit, danger, onSubmit, actions = [] }) {
  return new Promise(resolve => {
    const err = h('p', { class: 'status-line err', role: 'alert', hidden: true });
    const submitBtn = submit ? h('button', { class: 'btn ' + (danger ? 'btn-danger-fill' : 'btn-primary'), type: 'submit' }, submit) : null;
    const extra = actions.map(a => h('button', {
      type: 'button', class: 'btn ' + (a.kind || ''),
      onclick: async e => {
        const b = e.currentTarget;
        b.disabled = true; err.hidden = true;
        try { const r = await a.run(); if (r !== false) { close(true); if (a.ok) toast(a.ok); await refresh(); } else b.disabled = false; }
        catch (x) { err.textContent = x.message; err.hidden = false; b.disabled = false; err.scrollIntoView({ block: 'nearest' }); }
      },
    }, a.label));
    const form = h('form', { novalidate: true },
      h('div', { class: 'dlg-head' }, h('h2', { id: 'dlg-title' }, title),
        h('button', { class: 'btn btn-quiet btn-icon', type: 'button', 'aria-label': 'Close', onclick: () => close(null) }, icon('x', 20))),
      h('div', { class: 'dlg-body' }, body),
      (submitBtn || extra.length) ? null : err,
      (submitBtn || extra.length) ? h('div', { class: 'dlg-foot' }, err, extra, h('span', { class: 'spacer' }),
        h('button', { class: 'btn', type: 'button', onclick: () => close(null) }, submit ? 'Cancel' : 'Close'), submitBtn) : null);
    const dlg = h('dialog', { 'aria-labelledby': 'dlg-title' }, form);
    let done = false;
    function close(v) { if (done) return; done = true; dlg.close(); dlg.remove(); resolve(v); }
    form.addEventListener('submit', async e => {
      e.preventDefault();
      if (!onSubmit) return close(true);
      const bad = form.querySelector(':invalid');
      if (bad) { err.textContent = 'Please fill in ' + (bad.closest('.field')?.querySelector('span')?.textContent || 'every required field').toLowerCase() + '.'; err.hidden = false; bad.focus(); return; }
      submitBtn.disabled = true; err.hidden = true;
      try { const v = await onSubmit(new FormData(form), form); close(v === undefined ? true : v); }
      catch (x) { err.textContent = x.message; err.hidden = false; submitBtn.disabled = false; }
    });
    dlg.addEventListener('cancel', e => { e.preventDefault(); close(null); });
    dlg.addEventListener('click', e => { if (e.target === dlg) close(null); });
    document.body.append(dlg);
    dlg.showModal();
    const first = form.querySelector('.dlg-body input, .dlg-body select, .dlg-body textarea');
    if (first && matchMedia('(pointer: fine)').matches) first.focus();
  });
}
const confirmDialog = (title, text, label = 'Confirm', danger = true) =>
  dialog({ title, body: h('p', {}, text), submit: label, danger });

function tabs(items, current, onPick) {
  return h('div', { class: 'tabs', role: 'tablist' }, items.map(([key, label, n]) =>
    h('button', { type: 'button', role: 'tab', 'aria-selected': String(key === current), onclick: () => onPick(key) },
      label, n ? h('span', { class: 'count' }, fNum.format(n)) : null)));
}
function chips(items, current, onPick, label) {
  return h('div', { class: 'chips', role: 'group', 'aria-label': label }, items.map(o =>
    h('button', { type: 'button', class: 'chip', 'aria-pressed': String(String(o.id) === String(current)), onclick: () => onPick(o.id) }, o.label)));
}
const pageHead = (title, sub, ...right) => h('div', { class: 'page-head' },
  h('div', { class: 'grow' }, h('h1', {}, title), sub ? h('p', { class: 'sub' }, sub) : null), right);
const section = (title, right, ...content) => h('section', { class: 'section' },
  h('div', { class: 'section-head' }, h('h2', {}, title), h('span', { class: 'spacer' }), right), content);

// ---------------------------------------------------------------- game cards
function parsePlayers(s) {
  const m = /(\d+)\s*\/\s*(\d+)\s*vs\s*(\d+)\s*\/\s*(\d+)/.exec(s || '');
  return m ? { a: +m[1], b: +m[3], max: +m[2] } : { a: 0, b: 0, max: 0 };
}
function sideSheet(label, n, max, team) {
  const dots = Array.from({ length: max }, (_, i) => h('i', { class: 'dot' + (i < n ? ' on' : '') }));
  return h('div', { class: 'side-sheet ' + label.toLowerCase() },
    h('div', { class: 'lbl' }, h('span', {}, 'Side ' + label), h('b', {}, `${n}/${max}`)),
    h('div', { class: 'dots', role: 'img', 'aria-label': `Side ${label}: ${n} of ${max} places taken` }, dots),
    team ? h('div', { class: 'team', title: team }, team) : null);
}
const teamSheet = (n1, n2, max, t1, t2) => h('div', { class: 'sheet' }, sideSheet('A', n1, max, t1), h('span', { class: 'vs', 'aria-hidden': 'true' }, 'vs'), sideSheet('B', n2, max, t2));
const fLongDay = new Intl.DateTimeFormat(LOCALE, { weekday: 'long', day: 'numeric', month: 'long' });
function daysFromToday(v) {
  const d = toDate(String(v).slice(0, 10)), t = toDate(todayISO());
  return Math.round((d - t) / 864e5);
}
function relDay(v) {
  const n = daysFromToday(v);
  return n === 0 ? 'Today' : n === 1 ? 'Tomorrow' : n === -1 ? 'Yesterday' : null;
}
function gameState(r) {
  const d = toDate(r.When);
  const roles = r['My role'] ? String(r['My role']).split(', ') : [];
  const live = ['open', 'full', 'confirmed'].includes(r.Status) && d > new Date();
  return { d, roles, live, p: parsePlayers(r.Players), free: r['Free spots'] };
}
function gameButton(r, st, extra = '') {
  const label = st.roles.length ? 'You\u2019re in' : !st.live ? 'View' : r.Status === 'open' ? 'Join' : 'Waiting list';
  return btn(label, { class: 'btn ' + extra + (st.live && !st.roles.length && r.Status === 'open' ? ' btn-primary' : ''), onclick: () => openGame(r._id) });
}
function gameBadges(r, st) {
  return [
    r.Status !== 'open' || !st.live ? badge(r.Status) : null,
    r['Min level'] && r['Min level'] !== 'Any' ? h('span', { class: 'badge' }, r['Min level'] + ' or above') : null,
    st.roles.map(badge)];
}
/** One fixture: kick-off time, what and where, the two sides' places, the action. */
const SPORT_IMG = [[/padel/i, 'padel'], [/tennis/i, 'tennis'], [/basket/i, 'court'], [/volley/i, 'volleyball'], [/foot|futsal|soccer/i, 'ball']];
const sportImg = sport => '/img/' + ((SPORT_IMG.find(([re]) => re.test(sport || '')) || [, 'ball'])[1]) + '.jpg';
function gameRow(r) {
  const st = gameState(r);
  return h('li', { class: 'fx' },
    h('img', { class: 'fx-thumb', src: sportImg(r.Sport), alt: '', loading: 'lazy' }),
    h('time', { class: 'fx-time', datetime: r.When }, fTime.format(st.d)),
    h('div', { class: 'fx-what' },
      h('h3', { 'data-time': fTime.format(st.d) }, r.Sport),
      h('p', {}, `${r.Venue}, ${r.Field}, ${r.City}`),
      h('div', { class: 'meta' }, gameBadges(r, st))),
    teamSheet(st.p.a, st.p.b, st.p.max),
    h('div', { class: 'fx-act' },
      st.live && st.free > 0 && !st.roles.length ? h('span', { class: 'fx-left' }, count(st.free, 'place') + ' left') : null,
      gameButton(r, st)));
}
/** Games grouped by day, like a league's fixtures page. */
function fixtures(rows, empty) {
  if (!rows.length) return emptyState(empty);
  const days = new Map();
  for (const r of rows) {
    const k = String(r.When).slice(0, 10);
    if (!days.has(k)) days.set(k, []);
    days.get(k).push(r);
  }
  return h('div', { class: 'fixtures' }, [...days].map(([k, list]) => h('section', { class: 'day' },
    h('h2', { class: 'day-head' }, (relDay(k) ? relDay(k) + ', ' : '') + fLongDay.format(toDate(k))),
    h('ul', { class: 'fx-list' }, list.map(gameRow)))));
}
const gameGrid = fixtures;
const photoBand = (src, alt, pos = 'center') => h('figure', { class: 'photo-band' }, h('img', { src, alt, loading: 'lazy', style: `object-position:${pos}` }));
/** A page opener: the title set on a photograph. */
const pageHero = (img, title, sub, right, pos = 'center') => h('section', { class: 'page-hero', style: `background-image:url(${img});background-position:${pos}` },
  h('div', { class: 'page-hero-in' }, h('div', { class: 'grow' }, h('h1', {}, title), sub ? h('p', { class: 'sub' }, sub) : null), right || null));
/** Sport picker with a small photo per sport. */
function sportChips(sp, current, onPick) {
  return h('div', { class: 'sport-chips', role: 'group', 'aria-label': 'Sport' }, [{ id: '', label: 'All sports' }, ...sp].map(o =>
    h('button', { type: 'button', class: 'schip', 'aria-pressed': String(String(o.id) === String(current ?? '')), onclick: () => onPick(o.id) },
      o.id ? h('img', { src: sportImg(o.label), alt: '' }) : h('span', { class: 'schip-all', 'aria-hidden': 'true' }, icon('grid', 18)), h('span', {}, o.label))));
}
/** A big photo card for a game that starts soon. */
function gameCard(r) {
  const st = gameState(r);
  const taken = st.p.a + st.p.b, total = st.p.max * 2 || 1;
  return h('article', { class: 'gcard', onclick: e => { if (!e.target.closest('button')) openGame(r._id); } },
    h('div', { class: 'gcard-photo' }, h('img', { src: sportImg(r.Sport), alt: '', loading: 'lazy' }),
      h('div', { class: 'gcard-when' }, h('span', {}, relDay(r.When) || fDay.format(st.d)), h('time', { datetime: r.When }, fTime.format(st.d)))),
    h('div', { class: 'gcard-body' },
      h('h3', {}, r.Sport), h('p', {}, `${r.Venue}, ${r.City}`),
      h('div', { class: 'fill', role: 'img', 'aria-label': `${taken} of ${total} places taken` }, h('i', { style: `width:${Math.round(taken / total * 100)}%` })),
      h('div', { class: 'gcard-foot' },
        h('span', { class: st.free > 0 ? 'fx-left' : 'muted small' }, st.free > 0 ? count(st.free, 'place') + ' left' : 'Full'),
        gameButton(r, st, 'btn-sm'))));
}
/** A team as a photo card. */
function teamCard(r, actions = []) {
  return h('article', { class: 'team-card', tabindex: 0, onclick: e => { if (!e.target.closest('button')) openTeam(r._id, r.Team); },
      onkeydown: e => { if (e.key === 'Enter' && e.target === e.currentTarget) openTeam(r._id, r.Team); } },
    h('div', { class: 'team-photo' }, h('img', { src: sportImg(r.Sport), alt: '', loading: 'lazy' }), h('span', { class: 'team-sport' }, r.Sport)),
    h('div', { class: 'team-body' },
      h('div', { class: 'team-crest', 'aria-hidden': 'true' }, initials(r.Team)),
      h('h3', {}, r.Team),
      h('p', {}, `${r.Level}, ${count(r.Members, 'member')}`),
      h('div', { class: 'team-foot' },
        h('span', { class: 'team-cap' }, h('span', { class: 'avatar' }, initials(r.Captain)), h('span', {}, r.Captain, h('small', {}, 'Captain'))),
        r['My role'] ? badge(r['My role']) : null, actions)));
}
const PHOTO_CREDITS = [
  ['Five-a-side at dusk (next game)', 'Anton Borzenkov', 'Unsplash License', 'https://unsplash.com/photos/vgRJgkxg_0E'],
  ['Futsal pitch from above (sign-in)', 'Izuddin Helmi Adnan', 'Unsplash License', 'https://unsplash.com/photos/ndxwXAt0jpg'],
  ['Penalty kick (Find a game)', 'Omar Ramadan', 'Unsplash License', 'https://unsplash.com/photos/bhhhzjG0EXE'],
  ['Football', 'Ben Hershey', 'Unsplash License', 'https://unsplash.com/photos/6NhmiPpy6y4'],
  ['Basketball', 'John Arano', 'Unsplash License', 'https://unsplash.com/photos/w6RiOufazsY'],
  ['Padel', 'Tomasz Krawczyk', 'Unsplash License', 'https://unsplash.com/photos/M2x3A8Q4JbY'],
  ['Tennis', 'Naveen Ketterer', 'Unsplash License', 'https://unsplash.com/photos/mUl5Kmct9Mg'],
  ['Volleyball', 'Steven Abraham', 'Unsplash License', 'https://unsplash.com/photos/EDXhKsNQDRU'],
  ['Futsal arena (Tournaments)', 'CDAG', 'CC BY 2.0', 'https://commons.wikimedia.org/wiki/File:Futsal_at_Domo_Polideportivo,_Guatemala_City.jpg'],
];
function showCredits() {
  dialog({ title: 'Photo credits', body: [h('p', { class: 'muted' }, 'Photographs from Unsplash and Wikimedia Commons, used under their licences.'),
    h('ul', { class: 'credits-list' }, PHOTO_CREDITS.map(([what, by, lic, url]) => h('li', {}, `${what}: ${by}, ${lic}, `, h('a', { href: url, target: '_blank', rel: 'noopener' }, 'source'))))] });
}

/** Home's lead: the next game as a match ticket. */
function nextTicket(r) {
  const st = gameState(r);
  const n = daysFromToday(r.When);
  const when = n === 0 ? 'Today' : n === 1 ? 'Tomorrow' : `In ${n} days`;
  return h('section', { class: 'ticket', 'aria-labelledby': 'ticket-title' },
    h('div', { class: 'ticket-body' },
      h('p', { class: 'ticket-day' }, `${when}, ${fLongDay.format(st.d)}`),
      h('p', { class: 'ticket-time' }, h('time', { datetime: r.When }, fTime.format(st.d))),
      h('h2', { id: 'ticket-title' }, `${r.Sport} at ${r.Venue}`),
      h('p', { class: 'ticket-where' }, `${r.Field}, ${r.City}`),
      h('div', { class: 'ticket-row' },
        teamSheet(st.p.a, st.p.b, st.p.max),
        btn('View game', { class: 'btn btn-white', onclick: () => openGame(r._id) }))));
}

/** Line-up as the two sides, each in its colour. */
function lineupView(rows) {
  const side = lab => {
    const list = rows.filter(r => r.Side === lab);
    return h('div', { class: 'lineup-side ' + lab.toLowerCase() },
      h('h4', {}, `Side ${lab}` + (list[0] && list[0].Team && !/^Open|^Private/.test(list[0].Team) ? `, ${list[0].Team}` : '')),
      list.length ? list.map(r => h('div', { class: 'lineup-p' + (r.Status === 'waiting' ? ' wait' : '') },
        h('span', { class: 'pin', 'aria-hidden': 'true' }), h('span', {}, r.Player),
        h('small', {}, r.Status === 'waiting' ? 'Waiting list' : (r.Level && r.Level !== '-' ? r.Level : '')))) : h('p', { class: 'lineup-empty' }, 'No one yet'));
  };
  return h('div', { class: 'lineup' }, side('A'), side('B'));
}

/** A quiet list row: picture or initials, title, line under it, tags, actions. */
function rowItem({ img, initials: ini, title, sub, tags = [], actions = [], onclick }) {
  return h('li', { class: 'row' + (onclick ? ' row-link' : ''), onclick: onclick ? e => { if (!e.target.closest('button,a,select')) onclick(); } : null,
      tabindex: onclick ? 0 : null, onkeydown: onclick ? e => { if (e.key === 'Enter' && e.target === e.currentTarget) onclick(); } : null },
    img ? h('img', { class: 'row-img', src: img, alt: '', loading: 'lazy' }) : h('span', { class: 'avatar row-av', 'aria-hidden': 'true' }, ini || '?'),
    h('div', { class: 'row-main' }, h('h3', {}, title), sub ? h('p', {}, sub) : null, tags.filter(Boolean).length ? h('div', { class: 'meta' }, tags) : null),
    actions.filter(Boolean).length ? h('div', { class: 'row-act' }, actions) : null);
}
const rows = (items, empty) => items.length ? h('ul', { class: 'rows' }, items) : emptyState(empty);

/** The game sheet: details, line-up and every action the user may take. */
async function openGame(id) {
  let g, lineup, sideA, sideB, mine;
  try {
    [g, lineup, sideA, sideB, mine] = await Promise.all([
      api(`/api/games/${id}`), api(`/api/games/${id}/lineup`), api(`/api/games/${id}/side/A`),
      api(`/api/games/${id}/side/B`), state.user ? api('/api/games/mine') : []]);
  } catch (e) { return toast(e.message, true); }
  if (!g) return toast('This game no longer exists.', true);
  const roleRow = mine.find(x => x._id === id);
  const roles = roleRow && roleRow['My role'] ? roleRow['My role'] : '';
  const isPlayer = roles.includes('Player'), isFan = roles.includes('Spectator');
  const isOrganizer = state.user && g.organizer_id === state.user.id;
  const start = toDate(g.start_time), end = toDate(g.end_time);
  const minutes = Math.round((end - start) / 60000);
  const live = ['open', 'full', 'confirmed'].includes(g.status) && start > new Date();
  const sideTeam = s => s ? (s.team ? s.team + (s.open_to_public ? ' (others welcome)' : ' (team only)') : (s.open_to_public ? 'Open to everyone' : 'Private')) : '';
  const per = g.players_per_side;

  const actions = [];
  if (live && !isPlayer && !isOrganizer || live && isOrganizer && !isPlayer) {
    for (const [lab, n, s] of [['A', g.players_a, sideA], ['B', g.players_b, sideB]]) {
      const full = n >= per;
      if (s && !s.open_to_public && !s.team) continue;
      const left = per - n;
      actions.push({ label: full ? `Waiting list, side ${lab}` : `Join side ${lab} \u00b7 ${count(left, 'place')} left`, kind: full ? '' : (lab === 'A' ? 'btn-side-a' : 'btn-side-b'),
        run: () => post(`/api/games/${id}/join`, { side: lab, waiting: full }),
        ok: full ? `You're on the waiting list for side ${lab}.` : `You're in! See you on side ${lab}.` });
    }
  }
  if (live && isPlayer) actions.push({ label: 'Leave game', kind: 'btn-danger', run: async () => {
    if (!await confirmDialog('Leave this game?', 'Your spot goes to the first person on the waiting list, if there is one.', 'Leave game')) return false;
    const r = await post(`/api/games/${id}/leave`);
    toast(r.replacement ? `You left. ${r.replacement} took your spot.` : 'You left the game.');
  } });
  if (live && !isPlayer && !isOrganizer) actions.push(isFan
    ? { label: 'Stop watching', run: () => post(`/api/games/${id}/unwatch`), ok: 'You stopped watching this game.' }
    : { label: 'Watch', run: () => post(`/api/games/${id}/watch`), ok: 'You will follow this game as a spectator.' });
  if (live && isOrganizer) {
    if (g.status === 'open') actions.push({ label: 'Play anyway', run: () => post(`/api/games/${id}/confirm`), ok: 'Game confirmed with the players you have.' });
    if (g.status === 'open') actions.push({ label: 'Find a merge', run: async () => { await proposeMerge(id, minutes); return true; } });
    actions.push({ label: 'Cancel game', kind: 'btn-danger', run: () => cancelGame(id) });
  }

  const kv = [
    ['When', `${fmtWhen(g.start_time)} – ${fTime.format(end)}`],
    ['Where', `${g.venue}, ${g.field} (${g.city})`],
    ['Organizer', g.organizer],
    ['Minimum level', g.min_level || 'All levels'],
    ['Referee', g.referee || 'No referee'],
    ['Tournament', g.tournament || 'Friendly game'],
    ['Field price', money(g.price_per_hour) + ' per hour'],
    ['Fill by', fmtWhen(g.fill_deadline)],
  ];
  await dialog({
    title: `${g.sport} at ${g.venue}`,
    body: [
      h('div', { class: 'meta' }, badge(g.status), roles ? roles.split(', ').map(badge) : null),
      h('dl', { class: 'kv' }, kv.map(([k, v]) => [h('dt', {}, k), h('dd', {}, v)])),
      teamSheet(g.players_a, g.players_b, per, sideTeam(sideA), sideTeam(sideB)),
      h('h3', {}, 'Line-up'),
      lineupView(lineup),
    ],
    actions,
  });
}

async function cancelGame(id) {
  const ok = await dialog({
    title: 'Cancel this game?',
    body: [h('p', {}, 'Everyone in the game sees the reason. This cannot be undone.'),
      field('Reason', input('reason', { required: true, maxlength: 255, placeholder: 'e.g. Not enough players' }))],
    submit: 'Cancel game', danger: true,
    onSubmit: fd => post(`/api/games/${id}/cancel`, { reason: fd.get('reason') }),
  });
  if (ok) toast('The game was cancelled.');
  return ok ? true : false;
}

async function proposeMerge(id, minutes) {
  const rows = await api(`/api/games/${id}/merge-candidates`);
  let picked = null;
  const startInput = input('start', { type: 'datetime-local', required: true, step: 900 });
  const holder = h('div');
  const draw = () => holder.replaceChildren(table(rows, {
    pick: r => { picked = r; startInput.value = String(r.When).slice(0, 16); draw(); },
    selected: r => picked === r,
    empty: { title: 'No game to merge with', text: 'There is no other open game of the same sport and level around that time.' },
  }));
  draw();
  const ok = await dialog({
    title: 'Merge with another game',
    body: [h('p', { class: 'muted' }, 'Pick a game, then the time you both play. The other organizer has to accept.'),
      holder, h('div', { class: 'grid2' }, field('Start', startInput),
        field('Duration', select('minutes', [[60, '1 hour'], [90, '1 h 30'], [120, '2 hours']].map(([i, l]) => ({ id: i, label: l })), { value: minutes })))],
    submit: 'Send proposal',
    onSubmit: fd => {
      if (!picked) throw new Error('Pick the game you want to merge with.');
      return post(`/api/games/${id}/merge`, { other: picked._id, start: fd.get('start'), minutes: fd.get('minutes') });
    },
  });
  if (ok) toast('Proposal sent. You will see the answer in My games.');
}

// ---------------------------------------------------------------- pages: player
async function pageHome() {
  const [stats, upcoming, alerts, short, merges] = await Promise.all([
    api('/api/me/stats'), api('/api/games/mine'), api('/api/tournaments/alerts'), api('/api/games/short'), api('/api/merges')]);
  const received = merges.filter(m => m.Direction === 'Received' && m.Status === 'pending');
  const hour = new Date().getHours();
  const hello = hour < 12 ? 'Good morning' : hour < 18 ? 'Good afternoon' : 'Good evening';
  return [
    pageHead(`${hello}, ${firstName(state.user.name)}`, null),
    short.length || received.length ? h('div', { class: 'stack notices' },
      short.map(s => h('div', { class: 'banner' }, icon('alert'),
        h('p', { class: 'grow' }, h('b', {}, `Your ${s.sport} game on ${fmtWhen(s.start_time)} is still missing ${count(s.missing, 'player')}. `),
          'The fill deadline has passed: play anyway, merge with another game or cancel.'),
        btn('Decide', { onclick: () => openGame(s.game_id) }))),
      received.map(m => h('div', { class: 'banner' }, icon('users'),
        h('p', { class: 'grow' }, h('b', {}, 'Merge proposal: '), `${m['From game']} wants to join ${m['Into game']}.`),
        h('a', { class: 'btn', href: '#mine/merges' }, 'Answer')))) : null,
    upcoming.length ? nextTicket(upcoming[0]) : h('section', { class: 'ticket ticket-empty' },
      h('div', { class: 'ticket-body' }, h('h2', {}, 'No game planned'),
        h('p', { class: 'ticket-where' }, 'Join an open game near you, or book a field and invite people.'),
        h('div', { class: 'btn-row' }, h('a', { class: 'btn btn-primary', href: '#find' }, 'Find a game'), h('a', { class: 'btn btn-white', href: '#book' }, 'Book a field')))),
    h('div', { class: 'record', role: 'list', 'aria-label': 'Your record' },
      [[stats.played, 'game played', 'games played'], [stats.upcoming, 'coming up', 'coming up'],
        [stats.teams, 'team', 'teams'], [stats.alerts, 'tournament for you', 'tournaments for you']].map(([n, one, many]) =>
        h('div', { role: 'listitem' }, h('b', {}, fNum.format(n)), h('span', {}, plural.select(n) === 'one' ? one : many)))),
    upcoming.length > 1 ? section('After that', h('a', { class: 'btn btn-quiet', href: '#mine' }, 'All my games'), fixtures(upcoming.slice(1, 7))) : null,
    alerts.length ? section('Tournaments at your level', h('a', { class: 'btn btn-quiet', href: '#tournaments' }, 'All tournaments'),
      h('div', { class: 'cards' }, alerts.map(a => h('article', { class: 'tcard' },
        h('div', { class: 'meta' }, h('span', { class: 'badge b-open' }, a['Your level']), h('span', { class: 'badge' }, a.Sport)),
        h('h3', {}, a.Tournament),
        h('dl', { class: 'kv' }, h('dt', {}, 'Dates'), h('dd', {}, `${fDay.format(toDate(a.Starts))} – ${fDay.format(toDate(a.Ends))}`),
          h('dt', {}, 'Entry fee'), h('dd', {}, money(a['Entry fee'])), h('dt', {}, 'Teams'), h('dd', {}, a.Teams)),
        btn('See tournament', { onclick: () => openTournament(a._id) }))))) : null,
  ];
}

async function pageFind() {
  const [sp, cs] = await Promise.all([sports(), cities()]);
  const f = state.find;
  const results = h('div', { 'aria-live': 'polite' });
  const countLine = h('p', { class: 'count-line' });
  async function load() {
    try {
      store.set('yn.find', f);
      const [rows, mine] = await Promise.all([api('/api/games/search' + qs({ sport: f.sport, city: f.city, from: f.from, free: f.free, level: f.level })), api('/api/games/mine')]);
      const roles = new Map(mine.map(m => [m._id, m['My role']]));
      rows.forEach(r => { if (roles.get(r._id)) r['My role'] = roles.get(r._id); });
      countLine.textContent = count(rows.length, 'game') + ' found';
      const soon = rows.filter(r => { const st = gameState(r); return st.live && r.Status === 'open' && st.free > 0 && !st.roles.length; }).slice(0, 3);
      const rest = rows.filter(r => !soon.includes(r));
      const empty = { title: 'No games match', text: 'Try another sport or date, or book your own game.', action: h('a', { class: 'btn btn-primary', href: '#book' }, 'Book a field') };
      results.replaceChildren(...(soon.length ? [h('section', { class: 'soon' }, h('h2', {}, 'Starting soon'), h('div', { class: 'gcards' }, soon.map(gameCard))),
        rest.length ? h('section', { class: 'soon' }, h('h2', {}, 'More games'), gameGrid(rest)) : null].filter(Boolean) : [gameGrid(rows, empty)]));
    } catch (e) { results.replaceChildren(errorCard(e, load)); }
  }
  const chipRow = h('div');
  const drawChips = () => chipRow.replaceChildren(sportChips(sp, f.sport, id => { f.sport = id || null; drawChips(); load(); }));
  drawChips();
  await load();
  return [
    pageHero('/img/street-football.jpg', 'Find a game', 'Open games from today on. Join a side, or watch as a spectator.', null, 'center 40%'),
    h('div', { class: 'filters' }, chipRow,
      h('div', { class: 'filter-row' },
        field('City', select('city', cs, { placeholder: 'All cities', value: f.city, onchange: e => { f.city = e.target.value; load(); } })),
        field('From', input('from', { type: 'date', value: f.from, min: todayISO(), onchange: e => { f.from = e.target.value; load(); } })),
        checkbox('free', 'Free places only', { checked: f.free, onchange: e => { f.free = e.target.checked; load(); } }),
        checkbox('level', 'At my level', { checked: f.level, onchange: e => { f.level = e.target.checked; load(); } }))),
    countLine, results,
  ];
}

async function pageBook() {
  const [sp, lv] = await Promise.all([sports(), levels()]);
  const form = h('form', { class: 'stack', novalidate: true });
  const bar = h('div', { class: 'book-bar' });
  const summary = h('aside', { class: 'summary sticky', 'aria-live': 'polite' });
  const fieldSel = select('field', [], { placeholder: 'Choose a sport first', required: true });
  const refSel = select('referee', [], { placeholder: 'No referee' });
  const tourSel = select('tournament', [], { placeholder: 'Friendly game (no tournament)' });
  const teamA = select('teamA', [], { placeholder: 'No team, open to everyone' });
  const teamB = select('teamB', [], { placeholder: 'No team, open to everyone' });
  const openA = checkbox('teamAOpen', 'Let other players join my team\'s side');
  openA.hidden = true;
  const sportSel = select('sport', sp, { placeholder: 'Choose a sport', required: true });
  const date = input('date', { type: 'date', required: true, min: todayISO(), value: todayISO(1) });
  const time = input('time', { type: 'time', required: true, value: '19:00', step: 900 });
  const minutes = select('minutes', [[60, '1 hour'], [90, '1 h 30'], [120, '2 hours']].map(([i, l]) => ({ id: i, label: l })), { value: 90 });
  const players = input('players', { type: 'number', min: 1, max: 11, value: 5, required: true, inputmode: 'numeric' });
  const level = select('level', lv, { placeholder: 'All levels welcome' });
  const deadline = select('deadline', [2, 6, 12, 24, 48].map(n => ({ id: n, label: `${n} hours before` })), { value: 12 });
  const iPlay = checkbox('iPlay', 'I am playing in this game', { checked: true });

  const replace = (sel, opts, placeholder) => {
    sel.replaceChildren(h('option', { value: '' }, placeholder));
    opts.forEach(o => sel.append(h('option', { value: o.id }, o.label)));
  };
  sportSel.addEventListener('change', async () => {
    const s = sportSel.value;
    if (!s) { replace(fieldSel, [], 'Choose a sport first'); update(); return; }
    const [fields, mineT, allT] = await Promise.all([api('/api/fields?sport=' + s), api('/api/teams/mine-for?sport=' + s), api('/api/teams/for?sport=' + s)]);
    replace(fieldSel, fields, fields.length ? 'Choose a field' : 'No field offers this sport yet');
    replace(teamA, mineT, mineT.length ? 'No team, open to everyone' : 'You have no team in this sport');
    replace(teamB, allT, 'No team, open to everyone');
    replace(refSel, [], 'Choose a field first'); replace(tourSel, [], 'Friendly game (no tournament)');
    update();
  });
  fieldSel.addEventListener('change', async () => {
    const f = fieldSel.value, s = sportSel.value;
    if (!f) return update();
    const [refs, tours] = await Promise.all([api(`/api/referees?sport=${s}&field=${f}`), api(`/api/tournaments/using?sport=${s}&field=${f}`)]);
    replace(refSel, refs, refs.length ? 'No referee' : 'No referee works at this venue');
    replace(tourSel, tours, 'Friendly game (no tournament)');
    update();
  });
  teamA.addEventListener('change', () => { openA.hidden = !teamA.value; update(); });
  form.addEventListener('input', update);
  form.addEventListener('change', update);

  function priceFrom(label) { const m = /\$([\d,.]+)/.exec(label || ''); return m ? Number(m[1].replace(/,/g, '')) : 0; }
  function update() {
    const fieldLabel = fieldSel.selectedOptions[0]?.textContent || '';
    const hours = Number(minutes.value) / 60;
    const fieldCost = fieldSel.value ? priceFrom(fieldLabel) * hours : 0;
    const refCost = refSel.value ? priceFrom(refSel.selectedOptions[0].textContent) : 0;
    const total = fieldCost + refCost;
    const n = Math.max(1, Number(players.value) || 1) * 2;
    const venue = fieldSel.value ? fieldLabel.replace(/,\s*\$[\d,.]+\/h$/, '') : 'Not chosen yet';
    const when = date.value && time.value ? fmtWhen(`${date.value}T${time.value}`) : 'Not chosen yet';
    bar.replaceChildren(h('b', {}, fieldSel.value ? money(Math.round(total)) : ''), h('span', { class: 'small muted' }, fieldSel.value ? '' : 'Choose a field'),
      h('button', { class: 'btn btn-primary', type: 'submit', form: 'book-form' }, 'Book this field'));
    summary.replaceChildren(...[
      h('h2', {}, 'Your booking'),
      fieldSel.value ? h('div', {}, h('div', { class: 'price' }, money(Math.round(total))), h('p', { class: 'small' }, `About ${money(Math.round(total / n * 100) / 100)} each for ${count(n, 'player')}`)) : h('p', { class: 'small' }, 'Choose a sport and a field to see the price.'),
      [['Sport', sportSel.selectedOptions[0]?.value ? sportSel.selectedOptions[0].textContent : 'Not chosen yet'], ['Field', venue], ['When', when],
        ['Duration', minutes.selectedOptions[0].textContent], ['Players', `${players.value || '?'} vs ${players.value || '?'}`],
        ['Referee', refSel.value ? refSel.selectedOptions[0].textContent : 'None']].map(([k, v]) => h('div', { class: 'line' }, h('span', {}, k), h('span', {}, v))),
      h('button', { class: 'btn btn-primary btn-lg', type: 'submit', form: 'book-form' }, 'Book this field'),
      h('p', { class: 'small' }, 'If the sides are not full by the fill deadline, you choose to play anyway, merge or cancel.')].flat());
  }
  form.id = 'book-form';
  form.append(
    h('div', { class: 'form-group' }, h('h2', {}, 'Where and when'),
      h('div', { class: 'grid2' }, field('Sport', sportSel), field('Field', fieldSel)),
      h('div', { class: 'grid2' }, field('Date', date), field('Start time', time)),
      h('div', { class: 'grid2' }, field('Duration', minutes), field('Players per side', players))),
    h('details', { class: 'extras' }, h('summary', {}, 'Level, teams and referee'),
      h('div', { class: 'inner' },
        h('div', { class: 'grid2' }, field('Minimum level', level), field('Fill deadline', deadline, 'If sides are not full by then, you decide what to do.')),
        h('div', { class: 'grid2' }, field('Side A (yours)', teamA), field('Side B', teamB)),
        openA,
        h('div', { class: 'grid2' }, field('Referee', refSel), field('Tournament', tourSel)))),
    iPlay,
    h('p', { class: 'status-line err', role: 'alert', hidden: true, id: 'book-err' }));
  form.addEventListener('submit', async e => {
    e.preventDefault();
    const err = $('#book-err');
    const bad = form.querySelector(':invalid');
    if (bad) { err.textContent = 'Please choose ' + bad.closest('.field').querySelector('span').textContent.toLowerCase() + '.'; err.hidden = false; bad.focus(); return; }
    const fd = new FormData(form);
    const submitBtn = e.submitter || summary.querySelector('button[type=submit]');
    submitBtn.disabled = true; err.hidden = true;
    try {
      await post('/api/games', {
        sport: fd.get('sport'), field: fd.get('field'), start: `${fd.get('date')}T${fd.get('time')}`, minutes: fd.get('minutes'),
        players: fd.get('players'), level: fd.get('level'), deadline: fd.get('deadline'), referee: fd.get('referee'),
        tournament: fd.get('tournament'), teamA: fd.get('teamA'), teamAOpen: fd.get('teamAOpen'), teamB: fd.get('teamB'), iPlay: fd.get('iPlay'),
      });
      toast('Game booked. It is now open for players to join.');
      location.hash = '#mine';
    } catch (x) { err.textContent = x.message; err.hidden = false; submitBtn.disabled = false; err.scrollIntoView({ block: 'center' }); }
  });
  update();
  return [pageHead('Book a field', 'Pick a field and a time. Players can join as soon as it is booked.'), h('div', { class: 'two' }, form, summary), bar];
}

async function pageMine(sub = 'upcoming') {
  const [upcoming, past, merges] = await Promise.all([api('/api/games/mine'), api('/api/games/mine?past=true'), api('/api/merges')]);
  const pending = merges.filter(m => m.Direction === 'Received' && m.Status === 'pending').length;
  let body;
  if (sub === 'past') body = gameGrid(past, { title: 'No past games', text: 'Games you played, organized or watched show up here.' });
  else if (sub === 'merges') body = rows(merges.map(m => {
    const into = String(m['Into game']).replace(/^#\d+\s*/, ''), from = String(m['From game']).replace(/^#\d+\s*/, '');
    const received = m.Direction === 'Received';
    return rowItem({
      img: sportImg(from), title: received ? `Another game wants to join yours` : `You asked to join another game`,
      sub: `${from} \u2192 your game ${into}, new time ${fmtWhen(m['New time'])}. ${count(m['Players together'], 'player')} together.`,
      tags: [badge(m.Status)],
      actions: received && m.Status === 'pending' ? [
        btn('Accept', { class: 'btn btn-primary btn-sm', onclick: e => act(() => post('/api/merges/accept', { proposer: m._proposer, receiver: m._receiver }), 'Merged. The players moved into your game.', e.currentTarget) }),
        btn('Decline', { class: 'btn btn-sm', onclick: e => act(() => post('/api/merges/decline', { proposer: m._proposer, receiver: m._receiver }), 'Proposal declined.', e.currentTarget) })] : [],
    });
  }), { title: 'No merge proposals', text: 'When a game is short of players, its organizer can propose to merge it with another one.' });
  else if (!upcoming.length) body = emptyState({ title: 'Nothing coming up', text: 'Join an open game or book your own.', action: h('a', { class: 'btn btn-primary', href: '#find' }, 'Find a game') });
  else {
    const has = role => upcoming.filter(r => String(r['My role'] || '').includes(role)).length;
    body = [nextTicket(upcoming[0]),
      h('div', { class: 'record', role: 'list', 'aria-label': 'Your games' },
        [[has('Player'), 'playing'], [has('Organizer'), 'organizing'], [has('Spectator'), 'watching'], [past.length, past.length === 1 ? 'game played' : 'games played']].map(([n, l]) =>
          h('div', { role: 'listitem' }, h('b', {}, fNum.format(n)), h('span', {}, l)))),
      upcoming.length > 1 ? section('After that', null, gameGrid(upcoming.slice(1))) : null];
  }
  return [
    pageHead('My games', 'Games you play in, organize or watch.'),
    tabs([['upcoming', 'Coming up', upcoming.length], ['past', 'Past', past.length], ['merges', 'Merge requests', pending]], sub, k => { location.hash = '#mine/' + k; }),
    body,
  ];
}

async function pageTeams(sub = 'mine') {
  const sp = await sports();
  const mineRows = await api('/api/teams/mine');
  let body;
  if (sub === 'find') {
    const holder = h('div');
    const chipRow = h('div', { class: 'filters' });
    let sport = null;
    const load = async () => {
      chipRow.replaceChildren(sportChips(sp, sport, id => { sport = id || null; load(); }));
      const list = await api('/api/teams/other' + qs({ sport }));
      holder.replaceChildren(list.length ? h('div', { class: 'team-grid' }, list.map(r => teamCard(r,
        [btn('Join', { class: 'btn btn-primary btn-sm', onclick: e => act(() => post(`/api/teams/${r._id}/join`), `You joined ${r.Team}.`, e.currentTarget) })])))
        : emptyState({ title: 'No other teams', text: 'Start your own team and invite friends.' }));
    };
    await load();
    body = [chipRow, holder];
  } else {
    body = mineRows.length ? h('div', { class: 'team-grid' }, mineRows.map(r => teamCard(r)))
      : emptyState({ title: 'You are not in a team yet', text: 'Join one or create your own.', action: btn('Find a team', { class: 'btn btn-primary', onclick: () => { location.hash = '#teams/find'; } }) });
  }
  return [
    pageHero('/img/net.jpg', 'Teams', 'Play as a team, book games as a side and enter tournaments.', btn([icon('plus', 18), 'Create a team'], { class: 'btn btn-white', onclick: createTeam })),
    tabs([['mine', 'My teams', mineRows.length], ['find', 'Find a team']], sub, k => { location.hash = '#teams/' + k; }),
    body,
  ];
}

async function createTeam() {
  const [sp, lv] = await Promise.all([sports(), levels()]);
  const ok = await dialog({
    title: 'Create a team', submit: 'Create team',
    body: [field('Team name', input('name', { required: true, maxlength: 60, autocomplete: 'off' })),
      h('div', { class: 'grid2' }, field('Sport', select('sport', sp, { placeholder: 'Choose', required: true })), field('Level', select('level', lv, { placeholder: 'Choose', required: true }))),
      h('p', { class: 'muted small' }, 'You become the captain.')],
    onSubmit: fd => post('/api/teams', { name: fd.get('name'), sport: fd.get('sport'), level: fd.get('level') }),
  });
  if (ok) { toast('Team created. You are its captain.'); location.hash = '#teams/mine'; refresh(); }
}

async function openTeam(id, name) {
  const members = await api(`/api/teams/${id}/members`);
  const me = members.find(m => m._id === state.user.id);
  const captain = me && me.Role === 'captain';
  await dialog({
    title: name,
    body: [h('p', { class: 'muted' }, count(members.length, 'member')),
      rows(members.map(m => rowItem({ initials: initials(m.Member), title: m.Member,
        sub: [m['Level in this sport'] !== '-' ? m['Level in this sport'] : null, m.City].filter(Boolean).join(', '),
        tags: [m.Role === 'captain' ? badge('Captain') : null],
        actions: captain && m._id !== state.user.id ? [btn('Make captain', { class: 'btn btn-sm', onclick: async e => {
          const b = e.currentTarget;
          if (!await confirmDialog('Pass on the captaincy?', `${m.Member} becomes the captain and you become a member.`, 'Make captain', false)) return;
          await act(() => post(`/api/teams/${id}/captain`, { user: m._id }), `${m.Member} is now the captain.`, b);
          document.querySelector('dialog')?.remove();
        } })] : [] })), { title: 'No members' })],
    actions: me ? [{ label: 'Leave team', kind: 'btn-danger', run: async () => {
      if (!await confirmDialog(`Leave ${name}?`, captain ? 'You are the captain: pass the role on first if others are in the team.' : 'You can join again later.', 'Leave team')) return false;
      await post(`/api/teams/${id}/leave`);
    }, ok: 'You left the team.' }] : [{ label: 'Join team', kind: 'btn-primary', run: () => post(`/api/teams/${id}/join`), ok: `You joined ${name}.` }],
  });
}

async function pageTournaments() {
  const [all, alerts] = await Promise.all([api('/api/tournaments'), state.user ? api('/api/tournaments/alerts') : []]);
  const forMe = new Set(alerts.map(a => a._id));
  return [
    pageHead('Tournaments', 'Captains register their team. Fees are paid at the venue.'),
    photoBand('/img/arena.jpg', 'A futsal final in a full indoor arena', 'center 45%'),
    all.length ? h('div', { class: 'cards' }, all.map(t => h('article', { class: 'tcard tcard-photo' + (['finished', 'cancelled'].includes(t.Status) ? ' is-past' : ''), onclick: e => { if (!e.target.closest('button')) openTournament(t._id); } },
      h('img', { class: 'tcard-img', src: sportImg(t.Sport), alt: '', loading: 'lazy' }),
      h('div', { class: 'meta' }, badge(t.Status), h('span', { class: 'badge' }, t.Sport), forMe.has(t._id) ? h('span', { class: 'badge b-open' }, 'At your level') : null),
      h('h3', {}, t.Tournament),
      h('dl', { class: 'kv' },
        h('dt', {}, 'Dates'), h('dd', {}, `${fDay.format(toDate(t.Starts))} – ${fDay.format(toDate(t.Ends))}`),
        h('dt', {}, 'Levels'), h('dd', {}, t.Levels || 'All'),
        h('dt', {}, 'Entry fee'), h('dd', {}, money(t['Entry fee'])),
        h('dt', {}, 'Teams'), h('dd', {}, t.Teams)),
      btn('See details', { onclick: () => openTournament(t._id) })))) : emptyState({ title: 'No tournaments yet' }),
  ];
}

async function openTournament(id) {
  const [t, regs, games] = await Promise.all([api(`/api/tournaments/${id}`), api(`/api/tournaments/${id}/registrations`), api(`/api/tournaments/${id}/games`)]);
  const mineCap = state.user ? await api('/api/teams/captain-of?sport=' + t.sport_id) : [];
  const registered = new Set(regs.map(r => r._id));
  const canRegister = mineCap.filter(o => !registered.has(o.id));
  const canWithdraw = mineCap.filter(o => registered.has(o.id));
  const actions = [];
  if (t.status === 'open' && canRegister.length) actions.push({ label: 'Register my team', kind: 'btn-primary', run: async () => {
    const ok = await dialog({ title: 'Register a team', submit: 'Register',
      body: [field('Team', select('team', canRegister, { required: true, value: canRegister[0].id })), h('p', { class: 'muted small' }, `Entry fee ${money(t.entry_fee)}, paid at the venue.`)],
      onSubmit: fd => post(`/api/tournaments/${id}/register`, { team: fd.get('team') }) });
    if (ok) toast('Team registered. Payment is pending until the venue confirms it.');
    return ok ? true : false;
  } });
  for (const o of canWithdraw) actions.push({ label: `Withdraw ${o.label}`, kind: 'btn-danger', run: async () => {
    if (!await confirmDialog('Withdraw your team?', `${o.label} leaves ${t.name}.`, 'Withdraw')) return false;
    await post(`/api/tournaments/${id}/withdraw`, { team: o.id });
  }, ok: 'Your team was withdrawn.' });
  await dialog({
    title: t.name,
    body: [h('div', { class: 'meta' }, badge(t.status)),
      h('dl', { class: 'kv' }, h('dt', {}, 'Dates'), h('dd', {}, `${fDate.format(toDate(t.start_date))} – ${fDate.format(toDate(t.end_date))}`),
        h('dt', {}, 'Entry fee'), h('dd', {}, money(t.entry_fee)), h('dt', {}, 'Teams'), h('dd', {}, `${regs.length} / ${t.max_teams}`)),
      state.user && !mineCap.length && t.status === 'open' ? h('p', { class: 'muted small' }, 'Only a team captain in this sport can register a team.') : null,
      h('h3', {}, 'Registered teams'), rows(regs.map(r => rowItem({ initials: initials(r.Team), title: r.Team, sub: `${r.Level}, registered ${fDate.format(toDate(r.Registered))}`, tags: [badge(r.Payment)] })), { title: 'No team registered yet' }),
      h('h3', {}, 'Games'), table(games, { pick: g => openGame(g._id), empty: { title: 'No games scheduled yet' } })],
    actions,
  });
}

async function pageProfile() {
  const [me, profiles, sp, lv] = await Promise.all([api('/api/me'), api('/api/me/profiles'), sports(), levels()]);
  const form = h('form', { class: 'card stack', novalidate: true },
    h('h2', {}, 'Your details'),
    h('div', { class: 'grid2' }, field('Full name', input('name', { value: me.name, required: true, maxlength: 80, autocomplete: 'name' })),
      field('City', input('city', { value: me.city, required: true, maxlength: 60, autocomplete: 'address-level2' }))),
    h('div', { class: 'grid2' }, field('E-mail', input('email', { type: 'email', value: me.email, required: true, maxlength: 120, autocomplete: 'email' })),
      field('Phone', input('phone', { type: 'tel', value: me.phone, required: true, maxlength: 20, autocomplete: 'tel' }))),
    field('Birthdate', input('birthdate', { type: 'date', value: me.birthdate, required: true, max: todayISO() })),
    h('div', { class: 'btn-row' }, h('button', { class: 'btn btn-primary', type: 'submit' }, 'Save changes')));
  form.addEventListener('submit', async e => {
    e.preventDefault();
    const fd = Object.fromEntries(new FormData(form));
    await act(async () => { await post('/api/me', fd); state.user.name = fd.name; store.set('yn.user', state.user); }, 'Profile saved.', form.querySelector('[type=submit]'));
  });
  const add = h('form', { class: 'filter-row' },
    field('Sport', select('sport', sp, { placeholder: 'Choose', required: true })),
    field('Level', select('level', lv, { placeholder: 'Choose', required: true })),
    h('button', { class: 'btn', type: 'submit' }, 'Add or update'));
  add.addEventListener('submit', e => {
    e.preventDefault();
    const fd = new FormData(add);
    if (!fd.get('sport') || !fd.get('level')) return toast('Choose a sport and a level.', true);
    act(() => post('/api/me/profiles', { sport: fd.get('sport'), level: fd.get('level') }), 'Sport level saved.', add.querySelector('button'));
  });
  return [
    pageHead('Profile', 'Your level in each sport decides which games and tournaments you can join.'),
    h('div', { class: 'two' }, form,
      h('div', { class: 'stack' }, h('h2', {}, 'Sports and levels'),
        rows(profiles.map(p => rowItem({ img: sportImg(p.Sport), title: p.Sport, sub: `${p.Level}, since ${fDate.format(toDate(p.Since))}`,
          actions: [btn('Remove', { class: 'btn btn-sm btn-danger', onclick: async e => {
            const b = e.currentTarget;
            if (await confirmDialog(`Remove ${p.Sport}?`, 'You will not match games at a set level in this sport any more.', 'Remove')) act(() => post(`/api/me/profiles/${p._id}/delete`), 'Removed.', b);
          } })] })), { title: 'No sport yet', text: 'Add the sports you play.' }),
        add)),
  ];
}

// ---------------------------------------------------------------- pages: venue admin
async function pageVenues() {
  const venues = await api('/api/admin/venues');
  if (state.venue == null && venues.length) state.venue = venues[0]._id;
  const current = venues.find(v => v._id === state.venue);
  const fields = current ? await api(`/api/admin/venues/${current._id}/fields`) : [];
  return [
    pageHead('Venues and fields', 'Select a venue to manage its fields.', btn([icon('plus', 18), 'Add venue'], { class: 'btn btn-primary', onclick: () => editVenue() })),
    table(venues, { pick: v => { state.venue = v._id; refresh(); }, selected: v => v._id === state.venue,
      actions: v => [btn('Edit', { class: 'btn btn-sm', onclick: () => editVenue(v) }),
        btn('Delete', { class: 'btn btn-sm btn-danger', onclick: async e => {
          const b = e.currentTarget;
          if (await confirmDialog(`Delete ${v.Venue}?`, 'Only possible when it has no fields left.', 'Delete')) act(() => post(`/api/admin/venues/${v._id}/delete`), 'Venue deleted.', b);
        } })] }),
    current ? section(`Fields at ${current.Venue}`, btn([icon('plus', 18), 'Add field'], { class: 'btn', onclick: () => editField(current._id) }),
      table(fields, { empty: { title: 'No fields yet' },
        actions: f => [btn('Edit', { class: 'btn btn-sm', onclick: () => editField(current._id, f) }),
          btn('Delete', { class: 'btn btn-sm btn-danger', onclick: async e => {
            const b = e.currentTarget;
            if (await confirmDialog(`Delete ${f.Field}?`, 'Fields with games booked on them cannot be deleted.', 'Delete')) act(() => post(`/api/admin/fields/${f._id}/delete`), 'Field deleted.', b);
          } })] })) : null,
  ];
}
async function editVenue(v) {
  const ok = await dialog({ title: v ? 'Edit venue' : 'Add venue', submit: 'Save',
    body: [field('Name', input('name', { value: v?.Venue, required: true, maxlength: 100 })), field('Address', input('address', { value: v?.Address, required: true, maxlength: 200 })),
      field('City', input('city', { value: v?.City, required: true, maxlength: 60 }))],
    onSubmit: fd => post('/api/admin/venues', { id: v?._id, name: fd.get('name'), address: fd.get('address'), city: fd.get('city') }) });
  if (ok) { state.cache = {}; toast('Venue saved.'); refresh(); }
}
async function editField(venue, f) {
  const [sp, chosen] = await Promise.all([sports(), f ? api(`/api/admin/fields/${f._id}/sports`) : []]);
  const ok = await dialog({ title: f ? 'Edit field' : 'Add field', submit: 'Save',
    body: [field('Name', input('name', { value: f?.Field, required: true, maxlength: 60 })),
      h('div', { class: 'grid2' }, field('Surface', input('surface', { value: f?.Surface, required: true, maxlength: 40, placeholder: 'e.g. Artificial grass' })),
        field('Price per hour ($)', input('price', { type: 'number', min: 0, step: 1, value: f?.['Price / hour'], required: true, inputmode: 'decimal' }))),
      h('fieldset', { class: 'plain' }, h('legend', {}, 'Sports played here'), checks('sports', sp, chosen))],
    onSubmit: fd => post('/api/admin/fields', { id: f?._id, venue, name: fd.get('name'), surface: fd.get('surface'), price: fd.get('price'), sports: fd.getAll('sports') }) });
  if (ok) { toast('Field saved.'); refresh(); }
}

async function pageReferees() {
  const rows = await api('/api/admin/referees');
  return [
    pageHead('Referees', 'A referee can only be booked for a sport he is qualified for, at a venue he works for.', btn([icon('plus', 18), 'Add referee'], { class: 'btn btn-primary', onclick: () => editReferee() })),
    table(rows, { pick: r => editReferee(r._id), actions: r => [btn('Edit', { class: 'btn btn-sm', onclick: () => editReferee(r._id) }),
      btn('Delete', { class: 'btn btn-sm btn-danger', onclick: async e => {
        const b = e.currentTarget;
        if (await confirmDialog(`Delete ${r.Referee}?`, 'Referees assigned to games cannot be deleted.', 'Delete')) act(() => post(`/api/admin/referees/${r._id}/delete`), 'Referee deleted.', b);
      } })] }),
  ];
}
async function editReferee(id) {
  const [sp, vs, r] = await Promise.all([sports(), cached('venues', '/api/venues'), id ? api(`/api/admin/referees/${id}`) : { sports: [], venues: [] }]);
  const ok = await dialog({ title: id ? 'Edit referee' : 'Add referee', submit: 'Save',
    body: [h('div', { class: 'grid2' }, field('Name', input('name', { value: r.name, required: true, maxlength: 80 })), field('Phone', input('phone', { type: 'tel', value: r.phone, required: true, maxlength: 20 }))),
      h('div', { class: 'grid2' }, field('Certification', input('certification', { value: r.certification, required: true, maxlength: 60, placeholder: 'e.g. FIFA Level 2' })),
        field('Fee per game ($)', input('fee', { type: 'number', min: 0, step: 1, value: r.fee_per_game, required: true, inputmode: 'decimal' }))),
      h('fieldset', { class: 'plain' }, h('legend', {}, 'Qualified for'), checks('sports', sp, r.sports)),
      h('fieldset', { class: 'plain' }, h('legend', {}, 'Works at'), checks('venues', vs, r.venues))],
    onSubmit: fd => post('/api/admin/referees', { id, name: fd.get('name'), phone: fd.get('phone'), certification: fd.get('certification'), fee: fd.get('fee'), sports: fd.getAll('sports'), venues: fd.getAll('venues') }) });
  if (ok) { toast('Referee saved.'); refresh(); }
}

async function pageTournamentAdmin() {
  const rows = await api('/api/tournaments');
  const current = rows.find(t => t._id === state.tour) || null;
  const regs = current ? await api(`/api/tournaments/${current._id}/registrations`) : [];
  return [
    pageHead('Tournaments', 'Create tournaments, choose the levels they target and track payments.', btn([icon('plus', 18), 'New tournament'], { class: 'btn btn-primary', onclick: () => editTournament() })),
    table(rows, { pick: t => { state.tour = t._id; refresh(); }, selected: t => t._id === state.tour,
      actions: t => [btn('Edit', { class: 'btn btn-sm', onclick: () => editTournament(t._id) }),
        btn('Delete', { class: 'btn btn-sm btn-danger', onclick: async e => {
          const b = e.currentTarget;
          if (await confirmDialog(`Delete ${t.Tournament}?`, 'Its registrations are deleted too. Tournaments with games cannot be deleted.', 'Delete')) act(() => post(`/api/admin/tournaments/${t._id}/delete`), 'Tournament deleted.', b);
        } })] }),
    current ? section(`Payments for ${current.Tournament}`, null, table(regs, { empty: { title: 'No team registered yet' },
      actions: r => [select('pay', ['pending', 'paid', 'refunded'].map(s => ({ id: s, label: s[0].toUpperCase() + s.slice(1) })), { value: r.Payment,
        onchange: e => act(() => post(`/api/admin/tournaments/${current._id}/payment`, { team: r._id, status: e.target.value }), 'Payment updated.') })] })) :
      h('p', { class: 'muted section' }, 'Select a tournament to see its registrations and payments.'),
  ];
}
async function editTournament(id) {
  const [sp, lv, t, chosenL, chosenF] = await Promise.all([sports(), levels(),
    id ? api(`/api/tournaments/${id}`) : {}, id ? api(`/api/tournaments/${id}/levels`) : [], id ? api(`/api/tournaments/${id}/fields`) : []]);
  const fieldsBox = h('div', {}, h('p', { class: 'muted small' }, 'Choose a sport first.'));
  const loadFields = async s => {
    if (!s) return fieldsBox.replaceChildren(h('p', { class: 'muted small' }, 'Choose a sport first.'));
    const fs = await api('/api/fields?sport=' + s);
    fieldsBox.replaceChildren(fs.length ? checks('fields', fs, chosenF) : h('p', { class: 'muted small' }, 'No field offers this sport.'));
  };
  const sportSel = select('sport', sp, { placeholder: 'Choose', required: true, value: t.sport_id, onchange: e => loadFields(e.target.value) });
  if (t.sport_id) loadFields(t.sport_id);
  const ok = await dialog({ title: id ? 'Edit tournament' : 'New tournament', submit: 'Save',
    body: [field('Name', input('name', { value: t.name, required: true, maxlength: 100 })),
      h('div', { class: 'grid2' }, field('Sport', sportSel),
        field('Status', select('status', ['open', 'full', 'ongoing', 'finished', 'cancelled'].map(s => ({ id: s, label: s[0].toUpperCase() + s.slice(1) })), { value: t.status || 'open' }))),
      h('div', { class: 'grid2' }, field('Starts', input('start', { type: 'date', value: t.start_date, required: true })), field('Ends', input('end', { type: 'date', value: t.end_date, required: true }))),
      h('div', { class: 'grid2' }, field('Maximum teams', input('maxTeams', { type: 'number', min: 2, max: 128, value: t.max_teams ?? 8, required: true })),
        field('Entry fee ($)', input('fee', { type: 'number', min: 0, step: 1, value: t.entry_fee ?? 0, required: true }))),
      h('fieldset', { class: 'plain' }, h('legend', {}, 'Levels it targets'), checks('levels', lv, chosenL)),
      h('fieldset', { class: 'plain' }, h('legend', {}, 'Fields it uses'), fieldsBox)],
    onSubmit: fd => post('/api/admin/tournaments', { id, name: fd.get('name'), sport: fd.get('sport'), status: fd.get('status'), start: fd.get('start'), end: fd.get('end'),
      maxTeams: fd.get('maxTeams'), fee: fd.get('fee'), levels: fd.getAll('levels'), fields: fd.getAll('fields') }) });
  if (ok) { toast('Tournament saved.'); refresh(); }
}

async function pageReports() {
  const titles = await api('/api/admin/reports');
  state.report = state.report && titles.includes(state.report) ? state.report : titles[0];
  const rows = await api('/api/admin/report?title=' + encodeURIComponent(state.report));
  return [
    pageHead('Reports', 'Ready-made queries over the whole database.'),
    h('div', { class: 'filters' }, chips(titles.map(t => ({ id: t, label: t })), state.report, t => { state.report = t; refresh(); }, 'Report')),
    h('p', { class: 'muted small' }, count(rows.length, 'row')),
    table(rows, { empty: { title: 'This report is empty' } }),
  ];
}

async function pageConsole() {
  const area = h('textarea', { name: 'sql', spellcheck: 'false', 'aria-label': 'SQL statement', placeholder: 'SELECT * FROM v_game_overview;' });
  area.value = state.sql || 'SELECT sport, venue, start_time, status, players_a, players_b\n  FROM v_game_overview\n ORDER BY start_time;';
  const out = h('div', { class: 'console-out' });
  const status = h('p', { class: 'status-line', 'aria-live': 'polite' });
  const run = async () => {
    state.sql = area.value;
    status.className = 'status-line'; status.textContent = 'Running…';
    const t0 = performance.now();
    try {
      const rows = await post('/api/admin/sql', { sql: area.value });
      status.textContent = `${count(rows.length, 'row')} in ${Math.round(performance.now() - t0)} ms`;
      out.replaceChildren(table(rows, { empty: { title: 'No rows' } }));
    } catch (e) { status.className = 'status-line err'; status.textContent = e.message; out.replaceChildren(); }
  };
  area.addEventListener('keydown', e => { if ((e.metaKey || e.ctrlKey) && e.key === 'Enter') { e.preventDefault(); run(); } });
  return [
    pageHead('SQL console', 'Run any statement. Triggers still apply, so broken rules come back as messages.'),
    h('div', { class: 'card stack' }, area, h('div', { class: 'btn-row' }, btn('Run', { class: 'btn btn-primary', onclick: run }), h('span', { class: 'muted small' }, 'or press ⌘/Ctrl + Enter'), status)),
    out,
  ];
}

// ---------------------------------------------------------------- sign in
async function pageLogin(app) {
  const card = h('div', { class: 'login-card' }, h('div', { class: 'skeleton', style: 'height:220px' }));
  app.replaceChildren(h('main', { class: 'login', id: 'main' }, card));
  let users;
  try { users = await api('/api/users'); }
  catch (e) {
    card.replaceChildren(h('a', { class: 'logo', href: '#' }, logoMark(), h('span', {}, 'Yalla Nel3ab')),
      h('div', { class: 'banner' }, icon('alert'), h('p', {}, e.message)),
      h('p', { class: 'muted small' }, 'Check that MySQL is running and that db.properties has the right user and password, then try again.'),
      btn('Try again', { class: 'btn btn-primary', onclick: () => render() }));
    return;
  }
  const userSel = select('user', users.map(u => ({ id: u.id, label: u.label.replace(/\s+-\s+/, ', ') })), { placeholder: 'Choose your name', required: true });
  const form = h('form', { class: 'stack', novalidate: true },
    field('Who is playing?', userSel),
    h('button', { class: 'btn btn-primary btn-lg', type: 'submit' }, 'Sign in'));
  form.addEventListener('submit', e => {
    e.preventDefault();
    if (!userSel.value) { toast('Choose your name first.', true); userSel.focus(); return; }
    const label = userSel.selectedOptions[0].textContent;
    signIn({ id: Number(userSel.value), name: label.split(', ')[0] });
  });
  card.replaceChildren(
    h('a', { class: 'logo', href: '#' }, logoMark(), h('span', {}, 'Yalla Nel3ab')),
    h('p', {}, 'Find a game, fill your side and book a field in Lebanon.'),
    form,
    h('div', { class: 'login-links' },
      btn('New here? Create an account', { class: 'btn btn-quiet', onclick: signUp }),
      btn('Venue admin', { class: 'btn btn-quiet', onclick: () => { state.admin = true; store.set('yn.admin', true); location.hash = '#venues'; render(); } })),
    h('p', { class: 'credits' }, h('a', { href: '#', onclick: e => { e.preventDefault(); showCredits(); } }, 'Photo credits')));
}
function signIn(user) {
  state.user = user; state.admin = false;
  store.set('yn.user', user); store.set('yn.admin', null);
  location.hash = '#home'; render();
}
async function signUp() {
  const id = await dialog({ title: 'Create your account', submit: 'Create account',
    body: [field('Full name', input('name', { required: true, maxlength: 80, autocomplete: 'name' })),
      h('div', { class: 'grid2' }, field('E-mail', input('email', { type: 'email', required: true, maxlength: 120, autocomplete: 'email' })),
        field('Phone', input('phone', { type: 'tel', required: true, maxlength: 20, autocomplete: 'tel', placeholder: '+961 …' }))),
      h('div', { class: 'grid2' }, field('Birthdate', input('birthdate', { type: 'date', required: true, max: todayISO() })),
        field('City', input('city', { required: true, maxlength: 60, autocomplete: 'address-level2' })))],
    onSubmit: async fd => { const r = await post('/api/users', Object.fromEntries(fd)); return { id: r.id, name: fd.get('name') }; } });
  if (id) { toast('Welcome! Add your sports in your profile.'); signIn(id); }
}
function signOut() {
  state.user = null; state.admin = false; state.cache = {};
  store.set('yn.user', null); store.set('yn.admin', null);
  location.hash = ''; render();
}

// ---------------------------------------------------------------- shell & router
const PLAYER_NAV = [
  ['home', 'Home', 'home', pageHome], ['find', 'Find a game', 'search', pageFind], ['book', 'Book a field', 'plus', pageBook],
  ['mine', 'My games', 'calendar', pageMine], ['teams', 'Teams', 'users', pageTeams], ['tournaments', 'Tournaments', 'trophy', pageTournaments],
  ['profile', 'Profile', 'user', pageProfile],
];
const ADMIN_NAV = [
  ['venues', 'Venues', 'building', pageVenues], ['referees', 'Referees', 'flag', pageReferees], ['tadmin', 'Tournaments', 'trophy', pageTournamentAdmin],
  ['reports', 'Reports', 'chart', pageReports], ['sql', 'SQL console', 'terminal', pageConsole],
];
const TAB_SHORT = { home: 'Home', find: 'Find', book: 'Book', mine: 'My games', venues: 'Venues', referees: 'Referees', tadmin: 'Tourneys', reports: 'Reports', sql: 'SQL' };

let shellMode = null;
/** The mark: a ball split into the two sides' bib colours. */
function logoMark() {
  const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  s.setAttribute('viewBox', '0 0 32 32'); s.setAttribute('width', 26); s.setAttribute('height', 26); s.setAttribute('aria-hidden', 'true');
  s.innerHTML = '<circle cx="16" cy="16" r="14" fill="none" stroke="currentColor" stroke-width="2.4"/><path d="M2.9 21C8.6 22 11.3 17.7 14.4 14.6S20.8 10.4 29.6 12.3" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>';
  return s;
}
function buildShell(app, nav) {
  const who = state.admin ? 'Venue admin' : state.user.name;
  const home = state.admin ? '#venues' : '#home';
  const top = state.admin ? nav : nav.filter(n => ['find', 'mine', 'teams', 'tournaments'].includes(n[0]));
  const phoneTabs = state.admin ? nav : nav.slice(0, 4);
  app.replaceChildren(
    h('header', { class: 'masthead' }, h('div', { class: 'mast-in' },
      h('a', { class: 'logo', href: home, 'data-key': state.admin ? null : 'home' }, logoMark(), h('span', {}, 'Yalla Nel3ab')),
      h('nav', { class: 'topnav', 'aria-label': 'Main' }, top.map(([key, label]) => h('a', { href: '#' + key, 'data-key': key }, label))),
      h('div', { class: 'mast-end' },
        state.admin ? null : h('a', { class: 'btn btn-primary btn-sm mast-book', href: '#book', 'data-key': 'book' }, icon('plus', 18), 'Book a field'),
        h('a', { class: 'who-chip', href: state.admin ? '#venues' : '#profile', 'data-key': state.admin ? null : 'profile', title: who },
          h('span', { class: 'avatar' }, initials(who)), h('span', { class: 'who-name' }, state.admin ? 'Venue admin' : firstName(who))),
        h('button', { class: 'btn btn-sm mast-out', type: 'button', title: 'Sign out and choose another player', onclick: signOut }, icon('logout', 18), h('span', {}, 'Sign out'))))),
    h('main', { id: 'main', tabindex: '-1' }),
    h('nav', { class: 'tabbar', 'aria-label': 'Main' },
      phoneTabs.map(([key, , ic]) => h('a', { href: '#' + key, 'data-key': key }, icon(ic, 22), h('span', {}, TAB_SHORT[key] || key))),
      state.admin ? null : h('a', { href: '#more', 'data-key': 'more', onclick: e => { e.preventDefault(); moreSheet(); } }, icon('more', 22), h('span', {}, 'More'))));
}
function moreSheet() {
  const go = key => () => { document.querySelector('dialog')?.close(); document.querySelector('dialog')?.remove(); location.hash = '#' + key; };
  dialog({ title: 'More', body: h('div', { class: 'list' },
    PLAYER_NAV.slice(4).map(([key, label, ic]) => h('button', { type: 'button', class: 'list-item list-btn', onclick: go(key) }, h('span', { class: 'avatar' }, icon(ic, 18)), h('b', { class: 'grow' }, label))),
    h('button', { type: 'button', class: 'list-item list-btn', onclick: () => { document.querySelector('dialog')?.remove(); signOut(); } }, h('span', { class: 'avatar' }, icon('logout', 18)), h('b', { class: 'grow' }, 'Sign out'))) });
}

let renderToken = 0;
let userChecked = false;
async function render() {
  const app = $('#app');
  // #login (or #signin) always opens the sign-in screen.
  if (/^#(login|signin|signout)\b/.test(location.hash)) {
    state.user = null; state.admin = false; state.cache = {};
    store.set('yn.user', null); store.set('yn.admin', null);
    history.replaceState(null, '', location.pathname);
  }
  // A player remembered from an earlier session who is no longer in the database goes back to sign-in.
  if (state.user && !userChecked) {
    userChecked = true;
    try {
      const users = await api('/api/users');
      if (!users.some(u => Number(u.id) === Number(state.user.id))) { state.user = null; store.set('yn.user', null); }
    } catch { /* the page shows the database error itself */ }
  }
  if (!state.user && !state.admin) { shellMode = null; return pageLogin(app); }
  const nav = state.admin ? ADMIN_NAV : PLAYER_NAV;
  const mode = state.admin ? 'admin' : 'player:' + state.user.id;
  if (shellMode !== mode) { buildShell(app, nav); shellMode = mode; }
  const [key, sub] = (location.hash.slice(1) || nav[0][0]).split('/');
  const entry = nav.find(n => n[0] === key) || nav[0];
  for (const a of app.querySelectorAll('[data-key]')) {
    const on = a.dataset.key === entry[0] || (a.dataset.key === 'more' && ['teams', 'tournaments', 'profile'].includes(entry[0]));
    on ? a.setAttribute('aria-current', 'page') : a.removeAttribute('aria-current');
  }
  document.title = `${entry[1]} – Yalla Nel3ab`;
  const main = $('#main');
  const token = ++renderToken;
  const slow = setTimeout(() => { if (token === renderToken) main.replaceChildren(h('div', { class: 'skeleton', style: 'height:48px;width:40%;margin-bottom:22px' }), [1, 2, 3].map(() => h('div', { class: 'skeleton' }))); }, 150);
  try {
    const content = await entry[3](sub);
    if (token !== renderToken) return;
    main.replaceChildren(...[content].flat(Infinity).filter(Boolean));
  } catch (e) {
    if (token === renderToken) main.replaceChildren(errorCard(e, render));
  } finally { clearTimeout(slow); }
}
/** Re-renders the current page in place, keeping the scroll position. */
async function refresh() { const y = scrollY; await render(); scrollTo(0, y); }
function errorCard(e, retry) {
  return h('div', { class: 'banner' }, icon('alert'), h('p', { class: 'grow' }, e.message), btn('Try again', { onclick: retry }));
}

let lastKey = null;
window.addEventListener('hashchange', () => {
  const key = location.hash.slice(1).split('/')[0];
  render().then(() => { if (key !== lastKey) { scrollTo(0, 0); $('#main')?.focus({ preventScroll: true }); } lastKey = key; });
});
render();
