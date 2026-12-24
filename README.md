# AsiaFlix Prime — Native Android APK v8 (v2.7.1224.1240)

## Critical Audience Fixes in v8
1. **Strict Anti-Popunder & Ad-Redirect Shield:** Removed open `https://` external redirect fallback and enforced `isForMainFrame && hasGesture()` + strict host whitelist so malicious ad popunders (e.g. fake VPN / browser sites) can NEVER auto-open Chrome!
2. **Permanent Login Session Persistence:** Added `CookieManager.flush()` on pause/stop/load plus native Android `SharedPreferences` profile backup (`savePersistentProfile` / `getPersistentProfile` / `clearPersistentProfile`) so users NEVER get asked to login again every time they reopen the app.
3. **All v7 Upgrades Included:** Persistent Hardware Device ID (`ANDROID_ID`), cloud-synced 10-screenshot + 10-min recording device quota, seamless 144dp `#040409` splash, clean manifest, TeraBox/FileNext app-only launcher.
4. **Version:** `versionCode = 2703`, `versionName = "2.7.1224.1240"`.
