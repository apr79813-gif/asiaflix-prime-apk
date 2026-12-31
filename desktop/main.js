const { app, BrowserWindow, Menu, shell, ipcMain } = require('electron');
const path = require('path');
const os = require('os');
const { execSync } = require('child_process');

const PORTAL_URL = 'https://asiaflixprime.pages.dev/';

function detectVirtualMachine() {
  try {
    const cpuModel = (os.cpus() || []).map((c) => c.model || '').join(' ').toLowerCase();
    if (/qemu|vmware|virtualbox|vbox|kvm|xen|bochs|parallels/i.test(cpuModel)) {
      return true;
    }
    if (process.platform === 'win32') {
      const out = execSync('wmic computersystem get manufacturer,model', {
        timeout: 1500,
        stdio: ['ignore', 'pipe', 'ignore'],
      }).toString().toLowerCase();
      if (/vmware|virtualbox|qemu|kvm|xen|parallels|bochs|innotek/i.test(out)) {
        return true;
      }
    } else if (process.platform === 'darwin') {
      const out = execSync('sysctl -n machdep.cpu.features hw.model', {
        timeout: 1500,
        stdio: ['ignore', 'pipe', 'ignore'],
      }).toString().toLowerCase();
      if (/vmm|vmware|virtualbox|parallels|qemu/i.test(out)) {
        return true;
      }
    }
  } catch {
    // Ignore hardware probe errors safely
  }
  return false;
}

const IS_VM = detectVirtualMachine();

function createWindow() {
  Menu.setApplicationMenu(null);

  const win = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 960,
    minHeight: 600,
    title: 'AsiaFlix Prime',
    backgroundColor: '#07070C',
    icon: path.join(__dirname, 'build', process.platform === 'win32' ? 'icon.ico' : 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      devTools: false, // Completely disables Chrome DevTools / Inspect
      sandbox: true,
    },
  });

  // OS-Level Screen Capture Blackout (Windows SetWindowDisplayAffinity & macOS NSWindowSharingNone)
  // Makes OBS, Bandicam, Snipping Tool, Game Bar, QuickTime & Discord Screen Share record PURE BLACK!
  win.setContentProtection(true);

  if (IS_VM) {
    win.loadURL(
      'data:text/html;charset=utf-8,' +
        encodeURIComponent(`<!doctype html><html><body style="margin:0;background:#07070C;color:#fff;font-family:system-ui;display:flex;align-items:center;justify-content:center;height:100vh;text-align:center;padding:32px;"><div><h2 style="color:#ff1e56;">Security Shield Active</h2><p style="color:#ccc;max-width:460px;">AsiaFlix Prime cannot run inside Virtual Machines (VMware / VirtualBox / QEMU / Parallels). Please install directly on your main Windows or macOS computer.</p></div></body></html>`)
    );
    return;
  }

  const baseUA = win.webContents.getUserAgent();
  win.webContents.setUserAgent(`${baseUA} AsiaFlixNativeDesktop/2.8`);

  // Block DevTools, View-Source, Save-Page, and Right-Click Inspect
  win.webContents.on('before-input-event', (event, input) => {
    const key = (input.key || '').toLowerCase();
    const mod = input.control || input.meta;
    if (
      key === 'f12' ||
      (mod && input.shift && ['i', 'j', 'c'].includes(key)) ||
      (mod && ['u', 's', 'p'].includes(key))
    ) {
      event.preventDefault();
    }
  });
  win.webContents.on('context-menu', (e) => e.preventDefault());

  // Open Telegram / FileNext / TeraBox / Store links externally
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://asiaflixprime.pages.dev')) {
      return { action: 'allow' };
    }
    if (/^(https?|tg):\/\//i.test(url)) {
      shell.openExternal(url).catch(() => {});
    }
    return { action: 'deny' };
  });

  win.webContents.on('will-navigate', (event, url) => {
    if (!url.startsWith('https://asiaflixprime.pages.dev')) {
      event.preventDefault();
      if (/^(https?|tg):\/\//i.test(url)) {
        shell.openExternal(url).catch(() => {});
      }
    }
  });

  win.webContents.on('did-finish-load', () => {
    win.webContents.executeJavaScript(`
      window.__ASIAFLIX_NATIVE_DESKTOP__ = true;
      window.__ASIAFLIX_VIRTUAL_ENV__ = false;
    `).catch(() => {});
  });

  win.loadURL(PORTAL_URL);
}

ipcMain.on('afp:is-virtual-env', (event) => {
  event.returnValue = IS_VM;
});

ipcMain.on('afp:open-external', (_event, url) => {
  if (/^(https?|tg):\/\//i.test(url)) {
    shell.openExternal(url).catch(() => {});
  }
});

app.whenReady().then(() => {
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
