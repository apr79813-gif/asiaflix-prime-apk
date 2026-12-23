# AsiaFlix Prime — Native Android APK v7 (v2.7.1223.2235)

## What's New in v7
1. **Persistent Hardware Device ID (`getHardwareDeviceId`):** SHA-256 hashed `ANDROID_ID` (`afp_hw_...`) requires ZERO extra permissions and survives Clear App Data, account switches, and APK reinstalls.
2. **Cloud-Synced Device Capture Quota (`syncCaptureQuotaFromCloud`):** Syncs your device's **10 Screenshots + 10 Min Recording** quota with Supabase (`max(cloud, local)`) so clearing data or creating a new account on the same phone CANNOT reset the device quota.
3. **Supports Max 2 Accounts Per Device Per Day:** Passes `window.__ASIAFLIX_DEVICE_ID__` to the web app so daily signup limits (2 accounts/day/device) work seamlessly across both email signup and Google OAuth.
4. **Seamless Splash + Clean Manifest:** Keeps v6's exact `#040409` 144dp splash logo, zero URL bar, TeraBox/FileNext app-only launcher, and clean permissions.
5. **Version:** `versionCode = 2702`, `versionName = "2.7.1223.2235"`.
