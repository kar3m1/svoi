const { contextBridge, ipcRenderer } = require('electron');
if (location.origin === 'https://kar3m1.github.io') contextBridge.exposeInMainWorld('SvoiDesk', { show: () => ipcRenderer.send('show') });
