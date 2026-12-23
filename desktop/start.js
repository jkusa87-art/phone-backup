/* Ekran startowy: wykryty telefon → co skopiować → kopia */
(function () {
  'use strict';
  const A = window.pakerTelefon, K = window.PakerKopia, L = window.PakerJezyki, $ = (s, r) => (r || document).querySelector(s);
  const saved = (() => { try { return JSON.parse(localStorage.getItem('paker-phone-lang') || '""'); } catch (e) { return localStorage.getItem('paker-phone-lang') || ''; } })();
  const lang = L.CODES.includes(saved) ? saved : L.CODES.find((c) => (navigator.language || 'en').toLowerCase().startsWith(c)) || 'en', T = (k, v) => { let s = (L.T[k] || [k])[L.CODES.indexOf(lang)] || L.T[k][1]; for (const n in v || {}) s = s.replace('{' + n + '}', v[n]); return s; };
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const size = (n) => { const u = ['B', 'KB', 'MB', 'GB', 'TB']; let i = 0; while (n >= 1024 && i < 4) { n /= 1024; i++; } return n.toLocaleString(lang, { maximumFractionDigits: n < 10 && i ? 1 : 0 }) + ' ' + u[i]; }, num = (n) => n.toLocaleString(lang);
  document.documentElement.lang = lang; document.title = T('name'); A.tekst(T('closeAsk'));
  const ICON = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" aria-hidden="true"><rect x="6.5" y="2.5" width="11" height="19" rx="2.5"/><path d="M10.5 18.5h3"/></svg>';
  $('#app').innerHTML = `<header><img src="icon.png" alt=""><div><h1>${T('name')}</h1><small>${T('tag')}</small></div><div class="sp"></div><select id="lang" hidden>${L.CODES.map((c) => `<option value="${c}"${c === lang ? ' selected' : ''}>${c}</option>`).join('')}</select></header><main id="main"></main>`;
  $('#lang').onchange = (e) => { localStorage.setItem('paker-phone-lang', JSON.stringify(e.target.value)); location.reload(); };
  const main = $('#main'); let view = 'home', phones = [], info = { mtp: false, dir: '' }, cur = null, sum = null, pick = new Set(), poll = 0;

  const full = () => `<section class="card"><div class="phone"><div class="sp"><b>${T('fullT')}</b><span class="mut">${T('fullD')}</span></div><a class="btn" id="bFull" href="index.html?lang=${lang === "pl" ? "pl" : "en"}">${T('open')}</a></div></section>`;
  function home() {
    view = 'home'; sum = null;
    main.innerHTML = `${info.mtp ? `<h2>${T('homeT')}</h2><div id="list"></div>` : ''}${full()}`;
    if (info.mtp) { list(); look(); }
  }
  function list() {
    const el = $('#list'); if (!el) return;
    const html = phones.length ? phones.map((d, i) => `<section class="card phone" style="margin-bottom:10px">${ICON}<div class="sp"><b>${esc(d.title)}</b><span class="mut">${d.roots > 0 ? T(d.apple ? 'appleD' : 'andD') : T(d.apple ? 'appleLock' : 'andLock')}</span></div><button class="btn pri" data-i="${i}"${d.roots > 0 ? '' : ' disabled'}>${T('choose')}</button></section>`).join('')
      : `<section class="card"><div class="wait"><span class="spin"></span><b>${T('wait')}</b></div><div class="steps" style="margin-top:14px"><div><b>Android</b><ol><li>${T('a1')}</li><li>${T('a2')}</li><li>${T('a3')}</li></ol></div><div><b>iPhone</b><ol><li>${T('i1')}</li><li>${T('i2')}</li><li>${T('i3')}</li></ol></div></div></section>`;
    if (el.dataset.h === html) return; el.dataset.h = html; el.innerHTML = html;
    for (const b of el.querySelectorAll('[data-i]')) b.onclick = () => scan(phones[+b.dataset.i]);
  }
  async function look() {
    clearTimeout(poll); if (view !== 'home') return;
    try { const l = await A.telefony(); if (l) phones = l; } catch (e) { /* następna próba za chwilę */ }
    if (view === 'home') { list(); poll = setTimeout(look, phones.length ? 5000 : 2500); }
  }
  async function scan(d) {
    view = 'scan'; cur = d; clearTimeout(poll);
    main.innerHTML = `<h2>${esc(d.title)}</h2><section class="card wait"><span class="spin"></span><div><b>${T('scanT')}</b><div class="mut" id="found" role="status">${T('keep')}</div></div></section><div><button class="btn" id="bStop">${T('stop')}</button></div>`;
    $('#bStop').onclick = () => A.stop();
    const r = await A.skan(d.id); if (view !== 'scan') return;
    if (!r || r.error) return fail(T('goneD'));
    if (!r.total) return fail(T(d.apple ? 'appleLock' : 'andLock'));
    sum = r.sum; pick = new Set(K.KINDS.filter((k) => sum[k].n && k !== 'other')); choose();
  }
  function choose() {
    view = 'choose';
    main.innerHTML = `<h2>${T('whatT')}</h2><div class="opts">${K.KINDS.map((k) => `<label class="opt ${sum[k].n ? '' : 'off'}"><input type="checkbox" data-k="${k}"${pick.has(k) ? ' checked' : ''}${sum[k].n ? '' : ' disabled'}><span><b>${T('k_' + k)}</b><small>${sum[k].n ? T('files', { n: num(sum[k].n) }) + ' · ' + size(sum[k].size) : T('none')}</small></span></label>`).join('')}</div>
      <p class="mut">${T(cur.apple ? 'appleNote' : 'andNote')}</p>
      <section class="card"><b>${T('where')}</b><div class="dest" style="margin-top:8px"><code id="dir">${esc(info.dir + '\\' + cur.title)}</code><button class="btn" id="bDir">${T('change')}</button></div><p class="mut" style="margin-top:8px">${T('again')}</p></section>
      <div class="row"><button class="btn pri" id="bGo"></button><button class="btn" id="bBack">${T('back')}</button></div>`;
    const upd = () => { const n = [...pick].reduce((a, k) => a + sum[k].n, 0), s = [...pick].reduce((a, k) => a + sum[k].size, 0); $('#bGo').textContent = T('copy') + (n ? ' · ' + size(s) : ''); $('#bGo').disabled = !n; for (const o of main.querySelectorAll('.opt')) o.classList.toggle('on', $('input', o).checked); };
    for (const c of main.querySelectorAll('[data-k]')) c.onchange = () => { c.checked ? pick.add(c.dataset.k) : pick.delete(c.dataset.k); upd(); }; upd();
    $('#bDir').onclick = async () => { info.dir = await A.folder() || info.dir; $('#dir').textContent = info.dir + '\\' + cur.title; }; $('#bBack').onclick = home; $('#bGo').onclick = copy;
  }
  async function copy() {
    view = 'copy'; const t0 = Date.now();
    main.innerHTML = `<h2>${T('copying')}</h2><section class="card"><div class="bar" role="progressbar" aria-valuemin="0" aria-valuemax="100"><i></i></div><p class="big" id="pc" style="margin-top:10px">0%</p><p class="mut" id="ps" role="status">${T('keep')}</p><p class="mut" id="pn"></p></section><div><button class="btn" id="bStop">${T('stop')}</button></div>`;
    $('#bStop').onclick = () => A.stop();
    onState = (m) => { if (m.total == null || !$('#pc')) return; const p = m.size ? Math.min(100, m.bytes / m.size * 100) : 0, sp = m.bytes / Math.max(1, (Date.now() - t0) / 1000), left = sp > 0 ? Math.round((m.size - m.bytes) / sp / 60) : 0; $('.bar i').style.width = p + '%'; $('.bar').setAttribute('aria-valuenow', Math.round(p)); $('#pc').textContent = Math.floor(p) + '%'; $('#ps').textContent = num(m.done) + ' / ' + num(m.total) + ' · ' + size(m.bytes) + ' / ' + size(m.size) + ' · ' + size(sp) + '/s' + (left > 0 ? ' · ' + T('left', { n: left }) : ''); $('#pn').textContent = m.name; };
    const names = {}; for (const k of K.KINDS) names[k] = T('k_' + k);
    const r = await A.kopiuj([...pick], names); onState = null; if (!r) return home();
    if (r.error === 'space') return fail(T('space', { a: size(r.need), b: size(r.free) }), choose);
    if (r.error === 'disk') return fail(T('disk'), choose);
    const good = !r.error && !r.badCount; view = 'end';
    main.innerHTML = `<h2 class="${good ? 'ok' : ''}">${r.error ? T('stopped') : T('done')}</h2><section class="card"><p class="big">${T('copied', { n: num(r.ok), s: size(r.bytes) })}</p>${r.skipped ? `<p class="mut">${T('skipped', { n: num(r.skipped) })}</p>` : ''}${r.badCount ? `<p class="bad">${T('failed', { n: num(r.badCount) })}</p>` : ''}${r.error ? `<p>${T('resume')}</p>` : ''}${r.badCount && cur.apple ? `<p class="mut">${T('appleTip')}</p>` : ''}<p class="mut" style="margin-top:8px">${esc(r.dir)}</p></section><div class="row"><button class="btn pri" id="bOpen">${T('openDir')}</button>${good ? '' : `<button class="btn" id="bAgain">${T('retry')}</button>`}<button class="btn" id="bBack">${T('back')}</button></div>`;
    $('#bOpen').onclick = () => A.otworz(); $('#bBack').onclick = home; if ($('#bAgain')) $('#bAgain').onclick = copy;
  }
  function fail(text, next) { view = 'end'; main.innerHTML = `<h2>${T('failT')}</h2><section class="card"><p>${esc(text)}</p></section><div class="row"><button class="btn pri" id="bBack">${T('back')}</button></div>`; $('#bBack').onclick = next || home; }
  let onState = null; A.stan((m) => { if (m.found != null && $('#found')) $('#found').textContent = T('files', { n: num(m.found) }); if (onState) onState(m); });
  A.info().then((i) => { info = i || info; home(); });
})();
