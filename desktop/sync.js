// Składa folder app/ z plików strony (katalog główny repozytorium) i ekranu startowego.
const fs = require('fs'), path = require('path'), up = path.join(__dirname, '..'), out = path.join(__dirname, 'app');
fs.rmSync(out, { recursive: true, force: true }); fs.mkdirSync(out, { recursive: true });
for (const f of ['index.html', 'privacy.html', 'paker-theme.js', 'paker-ads.js', 'icon.png', 'PhoneBackupByPaker.apk', 'helper-version.json']) fs.copyFileSync(path.join(up, f), path.join(out, f));
for (const d of ['assets', 'docs', 'jezyki']) fs.cpSync(path.join(up, d), path.join(out, d), { recursive: true });
for (const f of ['start.html', 'start.js', 'start.css', 'kopia.js', 'jezyki.js']) fs.copyFileSync(path.join(__dirname, f), path.join(out, f));
