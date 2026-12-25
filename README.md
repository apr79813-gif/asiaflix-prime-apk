# AsiaFlix Prime — Native Android APK v12 (v2.7.1225.1200)

## New in v12 (Seamless In-Place Update Over v10/v11 — Play Protect Clean!)
1. **Native Picture-in-Picture (PiP) Support:** Watch dramas/anime in floating 16:9 mini-window while multitasking (`supportsPictureInPicture="true"` + `enterPictureInPicture()` bridge).
2. **Native Gaming & Player Haptic Feedback:** Subtle tactile buzz via `AsiaFlixNative.triggerHaptic(ms)` for the new Arcade Gaming Arena and player controls.
3. **Native Android Share Sheet & Notification Settings Shortcut:** `shareNative(title, text, url)` and `openNotificationSettings()`.
4. **All v11 + v10 Upgrades Included:** Zero tiny-desktop flash (`loadWithOverviewMode = false`, `textZoom = 100`), zero restart on ad/external app return (`onSaveInstanceState` / `restoreState` + `onNewIntent` guard), custom cinematic chime (`asiaflix_chime.wav`) on Notification volume stream, original colorful app logo notifications, anti-popunder host whitelist, permanent login persistence, hardware Device ID quota, hardware-accelerated video.
5. **Minimal Clean Permissions:** Zero risky permissions — stays Play Protect clean.
6. **Version:** `versionCode = 2707`, `versionName = "2.7.1225.1200"`.
