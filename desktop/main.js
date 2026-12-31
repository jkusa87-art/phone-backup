'use strict';
/* Kopia telefonu by Paker (Windows, Linux). Ekran startowy: szybka kopia bez debugowania (telefon.exe, MTP) oraz pełna kopia Androida (ta sama strona co na pakersoft.com, WebUSB). */
const { app, BrowserWindow, ipcMain, Menu, shell, dialog, session, protocol, net } = require('electron');
require('./menu-pol.js'); // Wklej pod prawym przyciskiem
const idle = require('./zajete.js'); // przed pierwszym ipcMain.handle
const path = require('path'), fs = require('fs'), { spawn } = require('child_process'), { pathToFileURL } = require('url');
const saveDir = require('./paker-folder')('Kopia telefonu', 'Phone Backup', { get: () => { const c = cfg(), old = path.join(app.getPath('downloads'), 'Kopie telefonów'); return c.dir || (fs.existsSync(old) ? old : ''); }, set: (d) => { const c = cfg(); c.dir = d || saveDir.standard(); fs.writeFileSync(cfgFile(), JSON.stringify(c)); } }); // Pulpit/Paker/<nazwa>, do zmiany w ustawieniach
const { Worker } = require('worker_threads');
const K = require('./kopia.js'), IP = require('./iphone.js');
const HELPER = process.env.PAKER_TELEFON || path.join(app.isPackaged ? process.resourcesPath : __dirname, 'telefon.exe');
const canMtp = process.platform === 'win32' || !!process.env.PAKER_TELEFON, ORIGIN = 'app://telefon';
let win = null, job = null, scan = null, ipOut = '', ipExtra = [];
protocol.registerSchemesAsPrivileged([{ scheme: 'app', privileges: { standard: true, secure: true, supportFetchAPI: true, stream: true } }]);
Menu.setApplicationMenu(null);
const cfgFile = () => path.join(app.getPath('userData'), 'kopia.json');
const cfg = () => { try { return JSON.parse(fs.readFileSync(cfgFile(), 'utf8')); } catch (e) { return {}; } };
const base = () => saveDir.current(); // istniejący folder „Kopie telefonów” zostaje, żeby nie kopiować wszystkiego od nowa
const send = (m) => { if (win && !win.isDestroyed()) win.webContents.send('stan', m); };
const mine = (e) => win && e.sender === win.webContents && e.senderFrame === win.webContents.mainFrame && e.senderFrame.url.startsWith(ORIGIN + '/start.html');

function run(args, onLine) { // jeden pomocnik naraz: telefon obsługuje jedno połączenie
  return new Promise((res) => {
    const js = /\.c?js$/.test(HELPER), p = spawn(js ? process.execPath : HELPER, js ? [HELPER].concat(args) : args, { windowsHide: true, env: js ? Object.assign({}, process.env, { ELECTRON_RUN_AS_NODE: '1' }) : process.env });
    let buf = '', last = '';
    p.stdout.setEncoding('utf8'); p.stdout.on('data', (d) => { buf += d; let i; while ((i = buf.indexOf('\n')) >= 0) { const l = buf.slice(0, i).replace(/\r$/, ''); buf = buf.slice(i + 1); last = l; onLine(l.split('\t'), p); } });
    p.on('error', () => res({ ok: false, last: 'przerwane\tbrak programu telefon.exe' })); p.on('close', (c) => res({ ok: c === 0, last }));
    if (args[0] !== 'lista') job = p;
  }).finally(() => { if (args[0] !== 'lista') job = null; });
}
let listing = null;
const phones = () => listing || (listing = (async () => { const out = []; await run(['lista'], (c) => { if (c[0] === 'telefon') out.push({ id: c[1], name: c[2], maker: c[3], model: c[4], roots: +c[5] }); }); return out.filter(K.isPhone).map((d) => Object.assign(d, { title: K.title(d), apple: K.isApple(d) })); })().finally(() => { listing = null; }));

function createWindow() {
  win = new BrowserWindow({ width: 1180, height: 820, minWidth: 720, minHeight: 560, backgroundColor: '#0f1420', icon: path.join(__dirname, 'icon.png'), title: 'Phone Backup by Paker', webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: true } });
  win.loadURL(ORIGIN + '/start.html');
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https:\/\//.test(url)) shell.openExternal(url).catch(() => {}); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e, url) => { if (!url.startsWith(ORIGIN + '/')) { e.preventDefault(); if (/^https:\/\//.test(url)) shell.openExternal(url).catch(() => {}); } });
  win.on('close', (e) => { if (job && dialog.showMessageBoxSync(win, { type: 'question', buttons: ['OK', '✕'], defaultId: 1, cancelId: 1, message: 'Phone Backup by Paker', detail: cfg().stopText || 'A copy is running. Stop it and close?' }) !== 0) e.preventDefault(); });
  win.on('closed', () => { win = null; if (job) job.kill(); });
}
if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus(); } });
  app.whenReady().then(() => {
    const root = path.join(__dirname, 'app');
    protocol.handle('app', (r) => { const u = new URL(r.url), f = path.normalize(path.join(root, decodeURIComponent(u.pathname))); return u.host === 'telefon' && f.startsWith(root + path.sep) && fs.existsSync(f) ? net.fetch(pathToFileURL(f).href) : new Response('', { status: 404 }); });
    const ses = session.defaultSession, own = (o) => String(o || '').startsWith(ORIGIN), ALLOW = new Set(['fileSystem', 'usb', 'screen-wake-lock', 'clipboard-sanitized-write']);
    ses.setPermissionRequestHandler((wc, p, cb, d) => cb(ALLOW.has(p) && own(d.requestingUrl || wc.getURL())));
    ses.setPermissionCheckHandler((wc, p, o) => ALLOW.has(p) && own(o));
    /* folder wskazany przez użytkownika w oknie systemowym; bez tej odpowiedzi wybór Pobranych wisi bez końca */
    ses.on('file-system-access-restricted', (e, d, cb) => cb(own(d.origin) ? 'allow' : 'deny'));
    ses.setDevicePermissionHandler((d) => d.deviceType === 'usb' && own(d.origin));
    /* pełna kopia: telefon z włączonym debugowaniem USB; przy kilku pytamy, który */
    ses.on('select-usb-device', async (e, d, cb) => {
      e.preventDefault(); const l = d.deviceList || []; if (l.length < 2) return cb(l[0] ? l[0].deviceId : undefined);
      const names = l.map((x) => [x.manufacturerName, x.productName].filter(Boolean).join(' ') || x.serialNumber || 'Android'), r = await dialog.showMessageBox(win, { type: 'question', buttons: names.concat('✕'), cancelId: names.length, message: 'USB' });
      cb(l[r.response] ? l[r.response].deviceId : undefined);
    });
    createWindow();
    // pełna kopia (USB) działa w samej stronie, więc o nią pytamy okno; wpisanego hasła do kopii iPhone’a nie zapisujemy
    const script = "(typeof busy !== 'undefined' && busy) || (typeof scanning !== 'undefined' && scanning) || [...document.querySelectorAll('input[type=password]')].some((i) => i.value) ? false : {}";
    const work = require('./praca.js')({ app, window: () => win, idle, may: () => !job, script }); work.restore(); // aktualizacja otwartego programu
    require('./wznowienie.js')(app, work.save);
  });
  app.on('window-all-closed', () => app.quit());

  ipcMain.handle('info', (e) => (mine(e) ? { mtp: canMtp, dir: base() } : null));
  ipcMain.handle('telefony', (e) => (mine(e) && canMtp && !job ? phones() : null));
  ipcMain.handle('folder', async (e) => { if (!mine(e)) return null; const r = await dialog.showOpenDialog(win, { properties: ['openDirectory', 'createDirectory'], defaultPath: base() }); if (!r.canceled && r.filePaths[0]) fs.writeFileSync(cfgFile(), JSON.stringify(Object.assign(cfg(), { dir: r.filePaths[0] }))); return base(); });
  ipcMain.handle('tekst', (e, t) => { if (mine(e) && typeof t === 'string') fs.writeFileSync(cfgFile(), JSON.stringify(Object.assign(cfg(), { stopText: t.slice(0, 300) }))); });
  ipcMain.handle('stop', (e) => { if (mine(e) && job) { job.stopped = true; job.kill(); } });
  ipcMain.handle('skan', async (e, id) => {
    if (!mine(e) || job || typeof id !== 'string') return null; scan = null; ipOut = '';
    if (listing) await listing.catch(() => {});
    const d = (await phones()).find((x) => x.id === id), out = path.join(app.getPath('temp'), 'paker-skan-' + process.pid + '.txt'); if (!d) return { error: 'gone' };
    const r = await run(['skan', id, out], (c) => { if (c[0] === 'plikow') send({ found: +c[1] }); });
    let text = ''; try { text = fs.readFileSync(out, 'utf8'); fs.rmSync(out, { force: true }); } catch (x) { /* skan się nie udał */ }
    if (!r.ok) return { error: 'gone' };
    scan = { device: d, files: K.parse(text) }; return { sum: K.summary(scan.files), total: scan.files.length };
  });
  ipcMain.handle('kopiuj', async (e, kinds, names) => {
    if (!mine(e) || job || !scan || !Array.isArray(kinds)) return null;
    const dir = path.join(base(), scan.device.title), metaFile = path.join(dir, 'kopia.json'); let meta = {};
    try { meta = JSON.parse(fs.readFileSync(metaFile, 'utf8')); } catch (x) { /* pierwsza kopia tego telefonu */ }
    const dirs = {}; for (const k of K.KINDS) dirs[k] = K.safe((meta.dirs && meta.dirs[k]) || (names && names[k]) || k); // stałe nazwy folderów, także po zmianie języka
    const p = K.plan(scan.files, kinds.filter((k) => K.KINDS.includes(k)), dirs, (rel) => { try { return fs.statSync(path.join(dir, ...rel)).size; } catch (x) { return -1; } });
    const res = { ok: 0, bytes: 0, skipped: p.skipped, bad: [], dir, total: p.jobs.length, size: p.size };
    try { fs.mkdirSync(dir, { recursive: true }); fs.writeFileSync(metaFile, JSON.stringify({ app: 'phone-backup-mtp', device: { name: scan.device.title, apple: scan.device.apple }, dirs, updated: new Date().toISOString() })); } catch (x) { return Object.assign(res, { error: 'disk' }); }
    if (!p.jobs.length) return res;
    try { const s = fs.statfsSync(dir); if (s.bavail * s.bsize < p.size * 1.02) return Object.assign(res, { error: 'space', need: p.size, free: s.bavail * s.bsize }); } catch (x) { /* nieznane wolne miejsce */ }
    const plan = path.join(app.getPath('temp'), 'paker-plan-' + process.pid + '.txt'); fs.writeFileSync(plan, p.jobs.map((j) => [j.src, path.join(dir, ...j.rel), j.size, j.time].join('\t')).join('\n'));
    let cur = -1, stopped = false; const tell = () => { let part = 0; if (cur >= 0) try { part = fs.statSync(path.join(dir, ...p.jobs[cur].rel) + '.part').size; } catch (x) { /* plik jeszcze nie powstał */ } send({ done: res.ok + res.bad.length, total: p.jobs.length, bytes: res.bytes + part, size: p.size, name: cur >= 0 ? p.jobs[cur].rel.slice(-1)[0] : '' }); }, tick = setInterval(tell, 500);
    const r = await run(['kopiuj', scan.device.id, plan], (c, proc) => { if (c[0] === 'start') cur = +c[1]; else if (c[0] === 'ok') { res.ok++; res.bytes += +c[2] || 0; } else if (c[0] === 'blad') res.bad.push(p.jobs[+c[1]].rel.join('/')); stopped = !!proc.stopped; });
    clearInterval(tick); tell(); fs.rmSync(plan, { force: true });
    if (cur >= 0) fs.rmSync(path.join(dir, ...p.jobs[cur].rel) + '.part', { force: true });
    if (!r.ok) res.error = res.ok + res.bad.length >= p.jobs.length ? undefined : 'stop';
    if (res.bad.length) { try { fs.writeFileSync(path.join(dir, 'nieskopiowane.txt'), '\ufeff' + res.bad.join('\r\n')); } catch (x) { /* lista jest też na ekranie */ } }
    res.badCount = res.bad.length; res.bad = res.bad.slice(0, 5); void stopped; return res;
  });
  /* iPhone: kopia zrobiona programem Apple; odczyt w osobnym wątku */
  ipcMain.handle('ip-lista', (e) => (mine(e) ? IP.list(ipExtra) : []));
  ipcMain.handle('ip-folder', async (e) => { if (!mine(e)) return null; const r = await dialog.showOpenDialog(win, { properties: ['openDirectory'] }); if (r.canceled || !r.filePaths[0]) return null; ipExtra = [r.filePaths[0]].concat(ipExtra).slice(0, 5); return IP.list(ipExtra); });
  ipcMain.handle('ip-zapisz', (e, o) => {
    if (!mine(e) || job || !o || typeof o !== 'object') return null; const b = IP.list(ipExtra).find((x) => x.dir === o.dir); if (!b) return { error: 'read' };
    const names = {}; for (const k of ['contacts', 'messages', 'calls', 'memos', 'person', 'phone', 'company', 'note', 'date', 'kind', 'time', 'outgoing', 'incoming', 'missed']) names[k] = String((o.names && o.names[k]) || k).slice(0, 80);
    const out = path.join(base(), K.safe(b.name + ' ' + new Date(b.date).toISOString().slice(0, 10))), data = { dir: b.dir, password: String(o.password || ''), tmp: app.getPath('temp'), out, what: (Array.isArray(o.what) ? o.what : []).filter((k) => ['contacts', 'messages', 'calls', 'memos'].includes(k)), names, lang: /^[a-z]{2}$/.test(o.lang) ? o.lang : 'en' };
    return new Promise((res) => {
      const w = new Worker(path.join(__dirname, 'iphone.js').replace('app.asar' + path.sep, 'app.asar.unpacked' + path.sep), { workerData: { paker: 'iphone', job: data } }); let end = null; job = { kill: () => w.terminate() };
      w.on('message', (m) => { if (m.tell) send(m.tell); else end = m; }); w.on('error', (x) => { end = end || { error: 'read', detail: x.message }; });
      w.on('exit', () => { job = null; try { for (const f of fs.readdirSync(data.tmp)) if (f.startsWith('paker-iphone-' + process.pid + '-')) fs.rmSync(path.join(data.tmp, f), { force: true }); } catch (x) { /* nic nie zostało */ } if (end && end.done) ipOut = out; res(end ? end.done || { error: end.error } : { error: 'read' }); });
    });
  });
  ipcMain.handle('otworz', (e) => { if (mine(e)) { const d = ipOut || (scan ? path.join(base(), scan.device.title) : base()); shell.openPath(fs.existsSync(d) ? d : app.getPath('downloads')).catch(() => {}); } });
}
