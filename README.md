# AsiaFlix Prime — Native Android APK v5 (v2.7.1223.1954)

## What's New in v5
- **Synced to Latest Live Version (v2.7.1223.1954):** Starts directly on the current `v2.7.x` live version series (`versionCode = 2700`) instead of `v1.0.0`, so users update forward on future deploys (24h skip grace -> mandatory after 24h).
- **100% Frameless Full-Screen App (NO URL Bar):** Pure `NoActionBar` native Android `WebView` (`supportActionBar?.hide()`), zero Chrome address bar inside the app! (A dark Custom Tab popup appears *only* for 2 seconds during Google Sign-In because Google requires it.)
- **Strict App-Only TeraBox & FileNext Launcher:** Opens links strictly inside official installed **TeraBox (`com.dubox.drive`)** or **FileNext (`in.filenext.app`)**, or redirects straight to Play Store.
- **Full Security:** `FLAG_SECURE` black screen on screenshot/screen recording, USB DevTools disabled, raw `.mp4`/`.m3u8`/proxy download block, All-Device Android 6.0–15+ (`minSdk = 23`, v1 + v2 signed).
- **JS Bridge Synced with `(25).zip`:** Supports `openExternalApp`, `openExternalDownload`, `openInTeraBoxApp`, `openInFileNextApp`, `openPlayStoreApp`, `openGoogleAuth`, `enterLandscape`, `exitLandscape`, and `getApkVersion`.

## Build `.apk` on GitHub (No Android Studio Needed)
1. Upload/push all extracted files (including `.github/` folder) to your public GitHub repo (`asiaflix-prime-apk`).
2. Open **Actions** tab -> wait ~2 minutes for **Build AsiaFlix Prime APK** to finish green -> download `AsiaFlixPrime-APK` artifact and unzip `AsiaFlixPrime.apk`.
3. Create a GitHub **Release** tagged `v2.7.1223.1954`, attach `AsiaFlixPrime.apk`, and click **Publish release**.
4. Direct download link: `https://github.com/YOUR-USERNAME/asiaflix-prime-apk/releases/latest/download/AsiaFlixPrime.apk`
