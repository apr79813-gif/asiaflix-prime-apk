# AsiaFlix Prime — Native Android APK v10 (v2.7.1224.1730)

## New in v10 (Custom Cinematic Notification Chime + Notification Volume Control + Smooth Video)
1. **Custom Cinematic OTT Notification Chime (`res/raw/asiaflix_chime.wav`):** Built-in studio harmonic bell chime assigned to fresh channel `asiaflix_releases_v2`.
2. **True Notification Volume Control (NOT Media Volume):** Configured with `AudioAttributes.USAGE_NOTIFICATION` & `STREAM_NOTIFICATION` so phone Notification volume slider & Silent/Vibrate mode control notification sound (never mixed with video media volume). Added `AsiaFlixNative.playNativeNotificationChime()` bridge for in-app alerts too.
3. **Original Colorful App Logo:** Notification tray displays the original colorful AsiaFlix Prime `ic_launcher` logo + episode poster (`BigPictureStyle`), paired with Android's required monochrome Play emblem in the top status bar with `#E50914` accent.
4. **Hardware-Accelerated Smooth Video:** Explicit `View.LAYER_TYPE_HARDWARE` on WebView for butter-smooth playback.
5. **All v9/v8/v7 Upgrades Included:** Anti-Popunder Shield, Permanent Login Persistence, Hardware Device ID (`ANDROID_ID`), 10-screenshot + 10-min recording quota, seamless 144dp `#040409` splash, TeraBox/FileNext app-only launcher.
6. **Version:** `versionCode = 2705`, `versionName = "2.7.1224.1730"`.
