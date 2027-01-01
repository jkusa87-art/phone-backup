'use strict';
/* Kontakty, wiadomości, połączenia i nagrania głosowe z kopii iPhone’a, którą robi na komputerze program Apple
   (Urządzenia Apple albo iTunes). Czytamy tylko pliki tej kopii; niczego w niej nie zmieniamy. Kopię szyfrowaną
   otwiera hasło właściciela, które zostaje w pamięci programu tylko na czas odczytu. */
const fs = require('fs'), path = require('path'), crypto = require('crypto'), os = require('os');
const K = require('./kopia.js');
const APPLE = 978307200000; // 2001-01-01

/* ---------- plist ---------- */
function bplist(b) {
  if (b.toString('latin1', 0, 8) !== 'bplist00') throw new Error('plist');
  const t = b.length - 32, os1 = b[t + 6], rs = b[t + 7], n = Number(b.readBigUInt64BE(t + 8)), top = Number(b.readBigUInt64BE(t + 16)), tab = Number(b.readBigUInt64BE(t + 24));
  if (!os1 || os1 > 8 || !rs || rs > 8 || n > b.length || tab + n * os1 > b.length) throw new Error('plist');
  const num = (p, l) => { let v = 0; for (let i = 0; i < l; i++) v = v * 256 + b[p + i]; return v; }, memo = new Map();
  const get = (i, deep) => {
    if (i >= n || deep > 60) throw new Error('plist'); if (memo.has(i)) return memo.get(i);
    let p = num(tab + i * os1, os1); const m = b[p++], hi = m >> 4; let lo = m & 15; const len = () => { if (lo === 15) { const l = 1 << (b[p++] & 15); lo = num(p, l); p += l; } if (lo > b.length) throw new Error('plist'); return lo; };
    let v = null;
    if (m === 8) v = false; else if (m === 9) v = true; else if (hi === 1) v = num(p, 1 << lo); else if (hi === 2) v = lo === 2 ? b.readFloatBE(p) : b.readDoubleBE(p); else if (hi === 3) v = new Date(APPLE + b.readDoubleBE(p) * 1000);
    else if (hi === 4) { const l = len(); v = b.subarray(p, p + l); } else if (hi === 5) { const l = len(); v = b.toString('latin1', p, p + l); } else if (hi === 6) { const l = len(); v = Buffer.from(b.subarray(p, p + l * 2)).swap16().toString('utf16le'); }
    else if (hi === 8) v = { uid: num(p, lo + 1) };
    else if (hi === 10 || hi === 12) { const l = len(); v = []; memo.set(i, v); for (let k = 0; k < l; k++) v.push(get(num(p + k * rs, rs), deep + 1)); }
    else if (hi === 13) { const l = len(); v = {}; memo.set(i, v); for (let k = 0; k < l; k++) v[String(get(num(p + k * rs, rs), deep + 1))] = get(num(p + (l + k) * rs, rs), deep + 1); }
    memo.set(i, v); return v;
  };
  return get(top, 0);
}
const unxml = (s) => s.replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&#(\d+);/g, (m, n) => String.fromCodePoint(+n)).replace(/&amp;/g, '&');
const xmlKey = (s, k) => { const m = new RegExp('<key>' + k + '</key>\\s*<(string|date)>([^<]*)<').exec(s); return m ? unxml(m[2]) : ''; };

/* ---------- lista kopii na komputerze ---------- */
const roots = () => { const a = []; if (process.env.APPDATA) a.push(path.join(process.env.APPDATA, 'Apple Computer', 'MobileSync', 'Backup')); a.push(path.join(os.homedir(), 'Apple', 'MobileSync', 'Backup'), path.join(os.homedir(), 'Library', 'Application Support', 'MobileSync', 'Backup')); return a; };
function info(dir) {
  try {
    if (!fs.existsSync(path.join(dir, 'Manifest.db')) || !fs.existsSync(path.join(dir, 'Manifest.plist'))) return null;
    const x = fs.existsSync(path.join(dir, 'Info.plist')) ? fs.readFileSync(path.join(dir, 'Info.plist'), 'utf8') : '', m = bplist(fs.readFileSync(path.join(dir, 'Manifest.plist')));
    const l = m.Lockdown || {}, date = m.Date instanceof Date ? m.Date.getTime() : Date.parse(xmlKey(x, 'Last Backup Date')) || fs.statSync(path.join(dir, 'Manifest.plist')).mtimeMs;
    return { dir, name: xmlKey(x, 'Device Name') || l.DeviceName || 'iPhone', model: xmlKey(x, 'Product Name') || l.ProductType || '', ios: xmlKey(x, 'Product Version') || l.ProductVersion || '', date, locked: !!m.IsEncrypted };
  } catch (e) { return null; }
}
function list(extra) {
  const out = [], seen = new Set(), add = (d) => { const i = seen.has(d) ? null : info(d); if (i) { seen.add(d); out.push(i); } };
  for (const r of roots().concat(extra || [])) { add(r); let l; try { l = fs.readdirSync(r); } catch (e) { continue; } for (const n of l.slice(0, 200)) add(path.join(r, n)); }
  return out.sort((a, b) => b.date - a.date);
}

/* ---------- kopia szyfrowana hasłem ---------- */
const ecb = (key, block) => { const d = crypto.createDecipheriv('aes-256-ecb', key, null); d.setAutoPadding(false); return Buffer.concat([d.update(block), d.final()]); };
function unwrap(kek, w) { // RFC 3394
  const n = w.length / 8 - 1; let a = Buffer.from(w.subarray(0, 8)); const r = []; for (let i = 1; i <= n; i++) r.push(Buffer.from(w.subarray(i * 8, i * 8 + 8)));
  for (let j = 5; j >= 0; j--) for (let i = n; i >= 1; i--) { const x = Buffer.from(a); x.writeUInt32BE((x.readUInt32BE(4) ^ (n * j + i)) >>> 0, 4); const b = ecb(kek, Buffer.concat([x, r[i - 1]])); a = b.subarray(0, 8); r[i - 1] = b.subarray(8); }
  return a.equals(Buffer.alloc(8, 0xa6)) ? Buffer.concat(r) : null;
}
function keys(bag, password) {
  const a = {}, cls = []; let cur = null, p = 0;
  while (p + 8 <= bag.length) { const t = bag.toString('latin1', p, p + 4), l = bag.readUInt32BE(p + 4), v = bag.subarray(p + 8, p + 8 + l); p += 8 + l; if (t === 'UUID' && a.UUID) { cur = {}; cls.push(cur); } if (cur) cur[t] = v; else a[t] = v; }
  const u = (b) => b.readUInt32BE(0); if (!a.SALT || !a.ITER) throw new Error('keybag');
  let k = Buffer.from(password, 'utf8'); if (a.DPSL && a.DPIC) k = crypto.pbkdf2Sync(k, a.DPSL, u(a.DPIC), 32, 'sha256'); k = crypto.pbkdf2Sync(k, a.SALT, u(a.ITER), 32, 'sha1');
  const out = new Map(); for (const c of cls) if (c.WPKY && c.WRAP && u(c.WRAP) & 2) { const x = unwrap(k, c.WPKY); if (!x) throw new Error('password'); out.set(u(c.CLAS), x); }
  if (!out.size) throw new Error('password'); return out;
}
const fileKey = (map, blob) => { const c = map.get(blob.readUInt32LE(0)); return c ? unwrap(c, blob.subarray(4, 44)) : null; };

/* ---------- otwarta kopia ---------- */
function open(dir, password, tmp) {
  const { DatabaseSync } = require('node:sqlite'), man = bplist(fs.readFileSync(path.join(dir, 'Manifest.plist'))); let map = null, db = path.join(dir, 'Manifest.db');
  const temps = []; const temp = () => { const f = path.join(tmp, 'paker-iphone-' + process.pid + '-' + crypto.randomBytes(6).toString('hex')); temps.push(f); return f; };
  const pour = (src, dst, key, size) => { // kopiowanie, a przy kopii szyfrowanej odszyfrowanie po kawałku
    const i = fs.openSync(src, 'r'), o = fs.openSync(dst, 'w'); try { const buf = Buffer.alloc(4 << 20), d = key ? crypto.createDecipheriv('aes-256-cbc', key, Buffer.alloc(16)) : null; if (d) d.setAutoPadding(false); let n; while ((n = fs.readSync(i, buf, 0, buf.length, null)) > 0) { const c = Buffer.from(buf.subarray(0, d ? n - n % 16 : n)); fs.writeSync(o, d ? d.update(c) : c); } if (key && size >= 0) fs.ftruncateSync(o, size); } finally { fs.closeSync(i); fs.closeSync(o); }
  };
  if (man.IsEncrypted) { if (!password) throw new Error('password'); map = keys(man.BackupKeyBag, password); const k = fileKey(map, man.ManifestKey), f = temp(); if (!k) throw new Error('password'); pour(db, f, k, -1); db = f; }
  const m = new DatabaseSync(db, { readOnly: true }), one = m.prepare('SELECT fileID, relativePath, file FROM Files WHERE domain = ? AND relativePath = ? AND flags = 1'), like = m.prepare('SELECT fileID, relativePath, file FROM Files WHERE domain = ? AND relativePath LIKE ? AND flags = 1 ORDER BY relativePath');
  const meta = (r) => { try { const a = bplist(Buffer.from(r.file)), o = a.$objects, root = o[a.$top.root.uid], ek = root.EncryptionKey && o[root.EncryptionKey.uid]; return { size: root.Size, key: ek ? Buffer.from(ek['NS.data']) : null, time: root.LastModified }; } catch (e) { return { size: -1, key: null, time: 0 }; } };
  const save = (r, dst) => { const src = path.join(dir, r.fileID.slice(0, 2), r.fileID); if (!/^[0-9a-f]{40}$/i.test(r.fileID) || !fs.existsSync(src)) return false; const x = meta(r); let k = null; if (map) { if (!x.key) return false; k = fileKey(map, x.key); if (!k) return false; } pour(src, dst, k, x.size); if (x.time > 0) try { fs.utimesSync(dst, x.time, x.time); } catch (e) { /* data nieistotna */ } return true; };
  const base = (domain, rel) => { const r = one.get(domain, rel); if (!r) return null; const f = temp(); if (!save(r, f)) return null; try { const d = new DatabaseSync(f, { readOnly: true }); d.prepare('SELECT count(*) c FROM sqlite_master').get(); return d; } catch (e) { return null; } };
  return { find: (d, rel) => one.get(d, rel), files: (d, l) => like.all(d, l), save, base, close: () => { try { m.close(); } catch (e) { /* zamknięte */ } for (const f of temps) for (const s of ['', '-wal', '-shm', '-journal']) fs.rmSync(f + s, { force: true }); } };
}

/* ---------- treść ---------- */
const cols = (db, t) => new Set(db.prepare('SELECT name FROM pragma_table_info(?)').all(t).map((x) => x.name));
const norm = (s) => { s = String(s || '').trim().toLowerCase(); if (s.includes('@')) return s; const d = s.replace(/\D/g, ''); return d.length > 6 ? d.slice(-9) : d || s; };
function contacts(b) {
  const db = b.base('HomeDomain', 'Library/AddressBook/AddressBook.sqlitedb'); if (!db) return [];
  const c = cols(db, 'ABPerson'), pick = ['First', 'Middle', 'Last', 'Prefix', 'Suffix', 'Nickname', 'Organization', 'Department', 'JobTitle', 'Note', 'Birthday'].filter((x) => c.has(x)), P = new Map();
  for (const r of db.prepare('SELECT ROWID AS id, ' + pick.join(', ') + ' FROM ABPerson').all()) P.set(r.id, Object.assign({}, r, { phones: [], mails: [], urls: [], adrs: [] }));
  for (const v of db.prepare('SELECT m.UID AS uid, m.record_id AS id, m.property AS p, m.value AS value, l.value AS label FROM ABMultiValue m LEFT JOIN ABMultiValueLabel l ON l.ROWID = m.label').all()) {
    const x = P.get(v.id); if (!x) continue; const label = String(v.label || '').replace(/^_\$!<(.*)>!\$_$/, '$1');
    if (v.p === 3 && v.value) x.phones.push([label, String(v.value)]); else if (v.p === 4 && v.value) x.mails.push([label, String(v.value)]); else if (v.p === 22 && v.value) x.urls.push([label, String(v.value)]);
    else if (v.p === 5) { const a = {}; for (const e of db.prepare('SELECT k.value AS k, e.value AS v FROM ABMultiValueEntry e JOIN ABMultiValueEntryKey k ON k.ROWID = e.key WHERE e.parent_id = ?').all(v.uid)) a[e.k] = String(e.v || ''); x.adrs.push([label, a]); }
  }
  db.close(); const im = b.base('HomeDomain', 'Library/AddressBook/AddressBookImages.sqlitedb');
  if (im) { try { for (const r of im.prepare('SELECT record_id AS id, data FROM ABThumbnailImage WHERE data IS NOT NULL').all()) { const x = P.get(r.id), d = Buffer.from(r.data); if (x && d[0] === 0xff && d[1] === 0xd8 && d.length < 300000 && (!x.photo || d.length > x.photo.length)) x.photo = d; } } catch (e) { /* bez zdjęć */ } im.close(); }
  for (const x of P.values()) x.name = [x.Prefix, x.First, x.Middle, x.Last, x.Suffix].filter(Boolean).join(' ') || x.Nickname || x.Organization || (x.phones[0] || x.mails[0] || ['', ''])[1];
  return [...P.values()].filter((x) => x.name).sort((a, z) => a.name.localeCompare(z.name));
}
const vesc = (s) => String(s || '').replace(/\\/g, '\\\\').replace(/\r?\n/g, '\\n').replace(/([,;])/g, '\\$1');
const fold = (l) => { const b = Buffer.from(l, 'utf8'); if (b.length <= 75) return l; const o = []; let p = 0; while (p < b.length) { let e = Math.min(b.length, p + (p ? 74 : 75)); while (e < b.length && (b[e] & 0xc0) === 0x80) e--; o.push(b.toString('utf8', p, e)); p = e; } return o.join('\r\n '); };
const kindOf = (l) => ({ mobile: 'CELL', iphone: 'CELL', home: 'HOME', work: 'WORK', main: 'MAIN', homefax: 'HOME,FAX', workfax: 'WORK,FAX', pager: 'PAGER' }[String(l).toLowerCase()] || '');
function vcard(x) {
  const o = ['BEGIN:VCARD', 'VERSION:3.0', 'N:' + [x.Last, x.First, x.Middle, x.Prefix, x.Suffix].map(vesc).join(';'), 'FN:' + vesc(x.name)];
  if (x.Nickname) o.push('NICKNAME:' + vesc(x.Nickname)); if (x.Organization || x.Department) o.push('ORG:' + [x.Organization, x.Department].filter(Boolean).map(vesc).join(';')); if (x.JobTitle) o.push('TITLE:' + vesc(x.JobTitle));
  for (const [l, v] of x.phones) { const k = kindOf(l); o.push('TEL' + (k ? ';TYPE=' + k : '') + ':' + vesc(v)); } for (const [l, v] of x.mails) { const k = kindOf(l); o.push('EMAIL' + (/HOME|WORK/.test(k) ? ';TYPE=' + k : '') + ':' + vesc(v)); } for (const [, v] of x.urls) o.push('URL:' + vesc(v));
  for (const [l, a] of x.adrs) { const k = kindOf(l); o.push('ADR' + (/HOME|WORK/.test(k) ? ';TYPE=' + k : '') + ':;;' + [a.Street, a.City, a.State, a.ZIP, a.Country].map(vesc).join(';')); }
  if (x.Birthday != null && isFinite(+x.Birthday) && x.Birthday !== '') { const d = new Date(APPLE + +x.Birthday * 1000); if (!isNaN(d)) o.push('BDAY:' + d.toISOString().slice(0, 10)); }
  if (x.Note) o.push('NOTE:' + vesc(x.Note)); if (x.photo) o.push('PHOTO;ENCODING=b;TYPE=JPEG:' + x.photo.toString('base64')); o.push('END:VCARD'); return o.map(fold).join('\r\n') + '\r\n';
}
/* nowsze iOS trzymają treść w „attributedBody” (typedstream): długość i tekst zaraz po klasie NSString */
function body(b) {
  if (!b) return ''; b = Buffer.from(b); let i = b.indexOf('NSString', 0, 'latin1'); if (i < 0) return ''; i = b.indexOf(0x2b, i + 8); if (i < 0) return '';
  let p = i + 1, l = b[p++]; if (l === 0x81) { l = b.readUInt16LE(p); p += 2; } else if (l === 0x82) { l = b.readUInt32LE(p); p += 4; } return p + l <= b.length ? b.toString('utf8', p, p + l) : '';
}
function messages(b, who) {
  const db = b.base('HomeDomain', 'Library/SMS/sms.db'); if (!db) return [];
  const c = cols(db, 'message'), chats = new Map(), handles = new Map(db.prepare('SELECT ROWID AS id, id AS v FROM handle').all().map((h) => [h.id, h.v])), att = new Map();
  for (const r of db.prepare('SELECT ROWID AS id, chat_identifier AS ident, display_name AS name FROM chat').all()) chats.set(r.id, { id: r.id, ident: r.ident || '', name: r.name || '', people: new Set(), list: [] });
  try { for (const r of db.prepare('SELECT j.chat_id AS c, j.handle_id AS h FROM chat_handle_join j').all()) if (chats.has(r.c) && handles.has(r.h)) chats.get(r.c).people.add(handles.get(r.h)); } catch (e) { /* starszy iOS */ }
  for (const r of db.prepare('SELECT j.message_id AS m, a.filename AS f, a.mime_type AS t, a.transfer_name AS n FROM message_attachment_join j JOIN attachment a ON a.ROWID = j.attachment_id').all()) { if (!att.has(r.m)) att.set(r.m, []); att.get(r.m).push({ rel: String(r.f || '').replace(/^~\//, '').replace(/^\/var\/mobile\//, ''), mime: r.t || '', name: r.n || path.basename(String(r.f || '')) }); }
  const q = db.prepare(`SELECT m.ROWID AS id, j.chat_id AS chat, m.text AS text, ${c.has('attributedBody') ? 'CASE WHEN m.text IS NULL OR m.text = \'\' THEN m.attributedBody END' : 'NULL'} AS body, m.handle_id AS h, m.is_from_me AS me, m.service AS service, ${c.has('associated_message_type') ? 'm.associated_message_type' : '0'} AS assoc, ${c.has('item_type') ? 'm.item_type' : '0'} AS item, CASE WHEN m.date > 100000000000 THEN m.date / 1000000 ELSE m.date * 1000 END AS ms FROM message m JOIN chat_message_join j ON j.message_id = m.ROWID ORDER BY ms`);
  for (const r of q.iterate()) {
    const x = chats.get(r.chat); if (!x || (r.assoc >= 2000 && r.assoc < 4000) || r.item) continue; // reakcje i zdarzenia grupy to nie wiadomości
    const text = (r.text || body(r.body)).replace(/\ufffc|\ufffd/g, '').trim(), a = att.get(r.id) || []; if (!text && !a.length) continue;
    x.list.push({ t: APPLE + Number(r.ms), me: !!r.me, from: r.me ? '' : handles.get(r.h) || x.ident, text, att: a, sms: r.service !== 'iMessage' });
  }
  db.close(); const by = new Map(); // SMS i iMessage z tą samą osobą to jedna rozmowa
  for (const x of chats.values()) { if (!x.list.length) continue; const ppl = [...x.people], key = x.name || ppl.length > 1 ? 'g' + x.id : norm(ppl[0] || x.ident), o = by.get(key); if (o) { o.list = o.list.concat(x.list).sort((p, z) => p.t - z.t); continue; } x.title = x.name || (ppl.length ? ppl : [x.ident]).map(who).join(', '); x.group = ppl.length > 1; by.set(key, x); }
  return [...by.values()].sort((p, z) => z.list[z.list.length - 1].t - p.list[p.list.length - 1].t);
}
function calls(b) {
  const db = b.base('HomeDomain', 'Library/CallHistoryDB/CallHistory.storedata'); if (!db) return []; let l = [];
  try { l = db.prepare('SELECT CAST(ZADDRESS AS TEXT) AS n, ZDATE AS d, ZDURATION AS s, ZORIGINATED AS o, ZANSWERED AS a FROM ZCALLRECORD ORDER BY ZDATE DESC').all().map((r) => ({ num: r.n || '', t: APPLE + r.d * 1000, sec: Math.round(r.s || 0), out: !!r.o, ok: !!r.a })); } catch (e) { /* inny układ bazy */ } db.close(); return l;
}
function memos(b) {
  const f = b.files('AppDomainGroup-group.com.apple.VoiceMemos.shared', 'Recordings/%.m4a').concat(b.files('MediaDomain', 'Media/Recordings/%.m4a')), names = new Map(), db = b.base('AppDomainGroup-group.com.apple.VoiceMemos.shared', 'Recordings/CloudRecordings.db');
  if (db) { try { const c = cols(db, 'ZCLOUDRECORDING'), t = ['ZENCRYPTEDTITLE', 'ZCUSTOMLABEL'].filter((x) => c.has(x)); for (const r of db.prepare('SELECT ZPATH AS p, ' + (t.length ? 'COALESCE(' + t.concat("''").join(', ') + ')' : "''") + ' AS n FROM ZCLOUDRECORDING').all()) if (r.p && r.n) names.set(path.basename(r.p), r.n); } catch (e) { /* bez nazw */ } db.close(); }
  return f.map((r) => ({ row: r, name: names.get(path.basename(r.relativePath)) || '', file: path.basename(r.relativePath) }));
}

/* ---------- zapis ---------- */
const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const CSS = 'body{font:15px/1.4 system-ui,sans-serif;margin:0 auto;max-width:820px;padding:16px;background:#f6f7fa;color:#101828}h1{font-size:20px}a{color:#9a3412}.d{text-align:center;color:#4b5870;font-size:12px;margin:14px 0 6px}.m{max-width:75%;width:fit-content;margin:4px 0;padding:7px 11px;border-radius:14px;background:#fff;white-space:pre-wrap;overflow-wrap:anywhere}.me{margin-left:auto;background:#ffe8d6}.m small{display:block;color:#4b5870;font-size:11px}.m img,.m video{display:block;max-width:100%;max-height:420px;border-radius:8px}li{margin:8px 0}@media(prefers-color-scheme:dark){body{background:#0b101b;color:#f3f6fb}.m{background:#1f283a}.me{background:#5a3517}.m small,.d{color:#b3bfd3}a{color:#fdba74}}';
const page = (title, inner, lang) => `<!doctype html><html lang="${esc(lang)}"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src 'self' file: data:; media-src 'self' file:"><title>${esc(title)}</title><style>${CSS}</style><h1>${esc(title)}</h1>${inner}</html>`;
const csv = (rows) => '\ufeff' + rows.map((r) => r.map((c) => { let s = String(c == null ? '' : c); if (/^[=+\-@\t]/.test(s) && !/^\+?[\d ()-]+$/.test(s)) s = "'" + s; return /[;"\n\r]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s; }).join(';')).join('\r\n') + '\r\n';
function save(o, tell) { // o: {dir, password, tmp, out, what:[contacts,messages,calls,memos], names, lang}
  const b = open(o.dir, o.password, o.tmp), res = { contacts: 0, messages: 0, chats: 0, calls: 0, memos: 0, files: 0, missing: 0, out: o.out }, N = o.names, has = (k) => o.what.includes(k), date = (t) => new Date(t).toLocaleString(o.lang), used = new Set();
  const free = (dir, name) => { let n = K.safe(name), i = 1; const m = /^(.*?)(\.[^.]*)?$/.exec(n); while (used.has((dir + '/' + n).toLowerCase())) n = m[1] + ' (' + i++ + ')' + (m[2] || ''); used.add((dir + '/' + n).toLowerCase()); return n; };
  try {
    fs.mkdirSync(o.out, { recursive: true }); tell({ step: 'contacts' });
    const people = contacts(b), dirc = new Map(); for (const p of people) for (const [, v] of p.phones.concat(p.mails)) if (!dirc.has(norm(v))) dirc.set(norm(v), p.name); const who = (v) => dirc.get(norm(v)) || v;
    if (has('contacts') && people.length) { fs.writeFileSync(path.join(o.out, K.safe(N.contacts) + '.vcf'), people.map(vcard).join('')); fs.writeFileSync(path.join(o.out, K.safe(N.contacts) + '.csv'), csv([[N.person, N.phone, 'E-mail', N.company, N.note]].concat(people.map((p) => [p.name, p.phones.map((x) => x[1]).join(', '), p.mails.map((x) => x[1]).join(', '), p.Organization || '', p.Note || ''])))); res.contacts = people.length; }
    if (has('messages')) {
      tell({ step: 'messages' }); const list = messages(b, who), md = path.join(o.out, K.safe(N.messages)), idx = []; if (list.length) fs.mkdirSync(path.join(md, 'pliki'), { recursive: true });
      list.forEach((c, i) => {
        tell({ step: 'messages', done: i, total: list.length, name: c.title }); let day = ''; const h = [`<p><a href="index.html">← ${esc(N.messages)}</a></p>`];
        for (const m of c.list) {
          const d = new Date(m.t).toLocaleDateString(o.lang, { dateStyle: 'full' }); if (d !== day) { day = d; h.push(`<div class="d">${esc(d)}</div>`); } let a = '';
          for (const f of m.att) {
            const r = f.rel && b.find('MediaDomain', f.rel); let n = ''; if (r) { n = free('pliki', f.name || path.basename(f.rel)); try { if (!b.save(r, path.join(md, 'pliki', n))) n = ''; } catch (e) { if (e.code === 'ENOSPC') throw e; n = ''; } }
            if (!n) { res.missing++; a += `<div>📎 ${esc(f.name || '?')}</div>`; continue; } res.files++; const u = 'pliki/' + encodeURIComponent(n); a += /^image\/(jpeg|png|gif|webp)/.test(f.mime) ? `<a href="${u}"><img src="${u}" loading="lazy" alt="${esc(n)}"></a>` : /^video\//.test(f.mime) ? `<video src="${u}" controls preload="none"></video><a href="${u}">${esc(n)}</a>` : `<div>📎 <a href="${u}">${esc(n)}</a></div>`;
          }
          h.push(`<div class="m${m.me ? ' me' : ''}">${c.group && !m.me ? `<small>${esc(who(m.from))}</small>` : ''}${a}${esc(m.text)}<small>${esc(new Date(m.t).toLocaleTimeString(o.lang, { timeStyle: 'short' }))}${m.sms ? ' · SMS' : ''}</small></div>`); res.messages++;
        }
        const f = free('rozmowy', (c.title || 'rozmowa').slice(0, 60) + '.html'); fs.writeFileSync(path.join(md, f), page(c.title, h.join('\n'), o.lang)); idx.push(`<li><a href="${encodeURIComponent(f)}">${esc(c.title)}</a> · ${c.list.length} · ${esc(date(c.list[c.list.length - 1].t))}</li>`); res.chats++;
      });
      if (idx.length) fs.writeFileSync(path.join(md, 'index.html'), page(N.messages, '<ul>' + idx.join('') + '</ul>', o.lang));
    }
    if (has('calls')) { tell({ step: 'calls' }); const l = calls(b); if (l.length) fs.writeFileSync(path.join(o.out, K.safe(N.calls) + '.csv'), csv([[N.date, N.person, N.phone, N.kind, N.time]].concat(l.map((c) => [date(c.t), who(c.num), c.num, c.out ? N.outgoing : c.ok ? N.incoming : N.missed, Math.floor(c.sec / 60) + ':' + String(c.sec % 60).padStart(2, '0')])))); res.calls = l.length; }
    if (has('memos')) { const l = memos(b); if (l.length) fs.mkdirSync(path.join(o.out, K.safe(N.memos)), { recursive: true }); l.forEach((m, i) => { tell({ step: 'memos', done: i, total: l.length, name: m.name || m.file }); const base = m.file.replace(/\.m4a$/i, ''), n = free('memos', (m.name ? m.name + ' ' : '') + base + '.m4a'); if (b.save(m.row, path.join(o.out, K.safe(N.memos), n))) res.memos++; else res.missing++; }); }
    return res;
  } finally { b.close(); }
}
module.exports = { list, info, open, save, bplist, body, vcard, norm, unwrap, keys };

/* odczyt w osobnym wątku, żeby okno nie stało */
const w = require('worker_threads');
if (!w.isMainThread && w.workerData && w.workerData.paker === 'iphone') { try { const r = save(w.workerData.job, (m) => w.parentPort.postMessage({ tell: m })); w.parentPort.postMessage({ done: r }); } catch (e) { w.parentPort.postMessage({ error: e.message === 'password' ? 'password' : e.code === 'ENOSPC' ? 'space' : 'read', detail: String(e.message).slice(0, 200) }); } }
