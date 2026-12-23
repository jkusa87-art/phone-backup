/* Kopia telefonu by Paker — zasady kopii bez debugowania: podział na rodzaje, nazwy na dysku, co pominąć */
(function (root, factory) { if (typeof module === 'object' && module.exports) module.exports = factory(); else root.PakerKopia = factory(); })(typeof self !== 'undefined' ? self : this, function () {
  'use strict';
  const KINDS = ['photos', 'videos', 'recordings', 'messengers', 'music', 'documents', 'downloads', 'backups', 'other'];
  const EXT = { photos: /\.(jpe?g|heic|heif|png|webp|gif|bmp|dng|raw|avif|aae)$/i, videos: /\.(mp4|mov|m4v|3gp|3g2|mkv|avi|webm|mts)$/i, sound: /\.(mp3|m4a|aac|wav|flac|ogg|opus|amr|wma|3ga|qta)$/i, documents: /\.(pdf|docx?|xlsx?|pptx?|odt|ods|odp|txt|rtf|csv|epub|mobi|md)$/i };
  const parts = (p) => String(p).split(/[\\/]+/).filter(Boolean);
  function kind(p) {
    const s = '/' + parts(p).slice(1).join('/').toLowerCase();
    if (/\/(android\/media\/(com\.whatsapp|org\.telegram|org\.thunderdog|com\.viber|com\.facebook|org\.thoughtcrime)|whatsapp|telegram|viber|signal)[^/]*\//.test(s)) return 'messengers';
    if (/\.(vcf|vcard)$/.test(s) || /\/(phone backup|phonebackup|kopie? telefonu|smsbackuprestore|smart ?switch|huawei\/backup|miui\/backup)[^/]*\//.test(s) || /\/(sms|calls|contacts)-?[^/]*\.(xml|json|zip)$/.test(s)) return 'backups';
    if (EXT.sound.test(s)) return /\/(recordings?|voice ?recorder|sound_?recorder|sounds|call|callrecord[^/]*|nagrania|phonerecord|recorder|rec)\//.test(s) || /\.(amr|3ga|qta)$/.test(s) ? 'recordings' : 'music';
    if (EXT.photos.test(s)) return 'photos';
    if (EXT.videos.test(s)) return 'videos';
    if (/\/(downloads?|pobrane)\//.test(s)) return 'downloads';
    if (EXT.documents.test(s)) return 'documents';
    return 'other';
  }
  const RES = /^(con|prn|aux|nul|com\d|lpt\d)(\..*)?$/i;
  function safe(n) { let s = String(n).normalize('NFC').replace(/[<>:"/\\|?*\u0000-\u001f]/g, '_').replace(/[. ]+$/, ''); if (RES.test(s)) s = '_' + s; if (s.length > 120) { const m = /(\.[A-Za-z0-9]{1,8})$/.exec(s); s = s.slice(0, 120 - (m ? m[1].length : 0)) + (m ? m[1] : ''); } return s || '_'; }
  /* wiersze ze skanu → pliki z rodzajem; „/” na początku ścieżki i nazwa pamięci odpadają, druga pamięć dostaje własny folder */
  function parse(text) {
    const roots = [], out = [];
    for (const line of String(text).split(/\r?\n/)) {
      const c = line.split('\t'); if (c.length < 3) continue; const p = parts(c[0]); if (p.length < 2) continue;
      if (!roots.includes(p[0])) roots.push(p[0]);
      out.push({ src: c[0], size: +c[1] || 0, time: +c[2] || 0, kind: kind(c[0]), rel: (roots.indexOf(p[0]) > 0 ? [p[0]] : []).concat(p.slice(1)).map(safe) });
    }
    return out;
  }
  function summary(files) { const r = {}; for (const k of KINDS) r[k] = { n: 0, size: 0 }; for (const f of files) { r[f.kind].n++; r[f.kind].size += f.size; } return r; }
  /* plan kopii: folder rodzaju + dotychczasowe foldery; pliki tej samej wielkości już są na dysku, więc je pomijamy */
  function plan(files, kinds, names, have) {
    const jobs = [], used = new Set(); let skipped = 0;
    for (const f of files) {
      if (!kinds.includes(f.kind)) continue;
      let rel = [names[f.kind]].concat(f.rel); const key = () => rel.join('/').toLowerCase();
      for (let i = 1; used.has(key()); i++) { const last = f.rel[f.rel.length - 1], m = /^(.*?)(\.[^.]*)?$/.exec(last); rel = [names[f.kind]].concat(f.rel.slice(0, -1), m[1] + ' (' + i + ')' + (m[2] || '')); }
      used.add(key());
      if (f.size > 0 && have(rel) === f.size) { skipped++; continue; }
      jobs.push({ src: f.src, rel, size: f.size, time: f.time });
    }
    return { jobs, skipped, size: jobs.reduce((a, j) => a + j.size, 0) };
  }
  const isApple = (d) => /apple|iphone|ipad/i.test((d.maker || '') + ' ' + (d.name || '') + ' ' + (d.model || ''));
  /* Windows pokazuje tu też pendrive’y i karty pamięci; to nie telefony */
  const isPhone = (d) => !/wpdbusenum|usbstor|disk&ven/i.test(d.id || '');
  const title = (d) => { const m = (d.model || d.name || '').trim(), k = (d.maker || '').trim(); return safe(m && k && !m.toLowerCase().startsWith(k.toLowerCase()) && !/apple/i.test(k) ? k[0].toUpperCase() + k.slice(1) + ' ' + m : m || k || 'Telefon'); };
  return { KINDS, kind, safe, parse, summary, plan, isApple, isPhone, title };
});
