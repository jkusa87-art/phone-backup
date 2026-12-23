// Udawany telefon do prób okna bez sprzętu (PAKER_TELEFON=…/proba-telefon.cjs)
const fs = require('fs'), path = require('path'), [, , c, id, file] = process.argv, say = (...x) => console.log(x.join('\t')), wait = (ms) => new Promise((r) => setTimeout(r, ms));
(async () => {
  if (c === 'lista') { say('telefon', 'S1', 'Galaxy S23', 'samsung', 'SM-S911B', 1); say('telefon', 'A1', 'Apple iPhone', 'Apple Inc.', 'iPhone 15', 0); say('koniec'); }
  else if (c === 'skan') { const l = []; for (let i = 0; i < 40; i++) l.push(`\\Pamięć wewnętrzna\\DCIM\\Camera\\IMG_${i}.jpg\t${50000 + i}\t1700000000`); l.push('\\Pamięć wewnętrzna\\DCIM\\Camera\\film.mp4\t3000000\t1700000000', '\\Pamięć wewnętrzna\\Recordings\\Voice Recorder\\Notatka 1.m4a\t90000\t1700000000', '\\Pamięć wewnętrzna\\Download\\umowa.pdf\t20000\t1700000000', '\\Pamięć wewnętrzna\\zepsuty.txt\t10\t0'); say('plikow', 20); await wait(600); fs.writeFileSync(file, l.join('\n')); say('koniec', l.length); }
  else for (const [i, l] of fs.readFileSync(file, 'utf8').split('\n').entries()) { const [src, dst, size] = l.split('\t'); say('start', i); fs.mkdirSync(path.dirname(dst), { recursive: true }); await wait(60); if (/zepsuty/.test(src)) { say('blad', i, 'x'); continue; } fs.writeFileSync(dst, Buffer.alloc(+size, 1)); say('ok', i, size); }
})();
