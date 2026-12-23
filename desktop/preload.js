const { contextBridge, ipcRenderer: r } = require('electron');
const top = location.href.startsWith('app://telefon/');
if (top) contextBridge.exposeInMainWorld('pakerTelefon', { info: () => r.invoke('info'), telefony: () => r.invoke('telefony'), folder: () => r.invoke('folder'), skan: (id) => r.invoke('skan', id), kopiuj: (k, n) => r.invoke('kopiuj', k, n), stop: () => r.invoke('stop'), otworz: () => r.invoke('otworz'), tekst: (t) => r.invoke('tekst', t), stan: (cb) => { r.on('stan', (e, m) => cb(m)); } });
