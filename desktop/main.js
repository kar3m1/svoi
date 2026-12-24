const { app, BrowserWindow, Tray, Menu, shell, ipcMain, session, nativeImage } = require('electron');
const path = require('path');
const HOME = 'https://kar3m1.github.io/svoi/';
const ours = u => { try { const x = new URL(u); return x.origin === 'https://kar3m1.github.io' && x.pathname.startsWith('/svoi/'); } catch { return false; } };
let win, tray, quitting = false, retry;

app.setAppUserModelId('io.github.kar3m1.svoi');
// Свёрнутое приложение должно быстро восстанавливать связь
app.commandLine.appendSwitch('disable-features', 'IntensiveWakeUpThrottling');

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', show);
  app.on('before-quit', () => { quitting = true; });
  app.on('window-all-closed', () => {});
  app.whenReady().then(start);
}

function show() {
  if (!win) return;
  if (win.isMinimized()) win.restore();
  win.show();
  win.focus();
}

function start() {
  Menu.setApplicationMenu(null);
  const ok = new Set(['media', 'notifications', 'clipboard-sanitized-write', 'fullscreen', 'persistent-storage', 'background-sync']);
  session.defaultSession.setPermissionRequestHandler((wc, p, cb, d) => cb(ours(d.requestingUrl || wc.getURL()) && ok.has(p) && !(d.mediaTypes || []).includes('video')));
  session.defaultSession.setPermissionCheckHandler((wc, p, origin) => ok.has(p) && new URL(origin || 'about:blank').origin === new URL(HOME).origin);

  win = new BrowserWindow({
    width: 1100, height: 760, minWidth: 380, minHeight: 520, show: false, title: 'Свои',
    backgroundColor: '#4a1238', icon: path.join(__dirname, 'icon.png'), autoHideMenuBar: true,
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true, nodeIntegration: false, spellcheck: false },
  });
  if (!process.argv.includes('--hidden')) win.once('ready-to-show', () => win.show());
  win.on('close', e => { if (!quitting) { e.preventDefault(); win.hide(); } });
  win.on('session-end', () => { quitting = true; });

  const wc = win.webContents;
  const outside = u => { if (/^https?:\/\//.test(u)) shell.openExternal(u); };
  wc.setWindowOpenHandler(({ url }) => { outside(url); return { action: 'deny' }; });
  wc.on('will-navigate', (e, url) => { if (!ours(url)) { e.preventDefault(); outside(url); } });
  wc.on('did-fail-load', (e, code, d, url, main) => {
    if (!main || code === -3) return;
    win.loadFile('offline.html');
    clearTimeout(retry);
    retry = setTimeout(() => win.loadURL(HOME), 15000);
  });
  wc.on('render-process-gone', () => win.loadURL(HOME));
  wc.on('context-menu', (e, p) => {
    const m = [];
    if (p.isEditable) m.push({ role: 'cut', label: 'Вырезать' });
    if (p.isEditable || p.selectionText) m.push({ role: 'copy', label: 'Копировать' });
    if (p.isEditable) m.push({ role: 'paste', label: 'Вставить' }, { role: 'selectAll', label: 'Выделить всё' });
    if (m.length) Menu.buildFromTemplate(m).popup();
  });
  win.loadURL(HOME);
  ipcMain.on('show', show);

  tray = new Tray(nativeImage.createFromPath(path.join(__dirname, 'tray.png')).resize({ width: 32, height: 32 }));
  tray.setToolTip('Свои');
  tray.on('click', show);
  const args = ['--hidden'];
  const menu = () => tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Открыть', click: show },
    { label: 'Запускать вместе с Windows', type: 'checkbox', checked: app.getLoginItemSettings({ args }).openAtLogin, click: i => { app.setLoginItemSettings({ openAtLogin: i.checked, args }); menu(); } },
    { type: 'separator' },
    { label: 'Выйти', click: () => { quitting = true; app.quit(); } },
  ]));
  menu();

  if (app.isPackaged) {
    const { autoUpdater } = require('electron-updater');
    autoUpdater.on('error', () => {});
    const check = () => autoUpdater.checkForUpdates().catch(() => {});
    check();
    setInterval(check, 6 * 3600 * 1000);
  }
}
