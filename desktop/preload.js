const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('AsiaFlixNative', {
  isVirtualEnvironment: () => ipcRenderer.sendSync('afp:is-virtual-env'),
  openExternalApp: (url) => ipcRenderer.send('afp:open-external', String(url || '')),
  openPackageOrStore: (_pkg, targetUrl, storeUrl) =>
    ipcRenderer.send('afp:open-external', String(targetUrl || storeUrl || '')),
});
