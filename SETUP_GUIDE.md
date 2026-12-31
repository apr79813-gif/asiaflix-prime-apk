# AsiaFlix Prime — Multi-Platform Protected App Builder (Android + Windows + macOS + iOS)

Is ZIP mein tumhare saare platforms ke **Native Protected Apps** aur **1-Click GitHub Cloud Auto-Builders** ready hain — PC par Android Studio ya Xcode install karne ki koi zaroorat nahi hai.

## Kya-Kya Security Built-In Hai
- **Android APK (Android 7.0 se Android 16 / API 24–35):**
  - Native `FLAG_SECURE` (Screenshot & Screen Recording 100% black)
  - BlueStacks / LDPlayer / Nox / Emulator + VMOS / Parallel Space Cloner hard block
  - Chrome USB DevTools Inspect disabled
  - Direct FileNext (`in.filenext.app`) & TeraBox (`com.dubox.drive`) app launch + Play Store fallback
  - Fullscreen landscape video + `afp_play_lease` cookie support
- **Windows & macOS Desktop (`.exe` & `.dmg`):**
  - Native `setContentProtection(true)` (OBS, Bandicam, Snipping Tool, Game Bar, QuickTime, Discord Screen Share 100% BLACK)
  - F12 / Ctrl+Shift+I / Right-Click Inspect disabled
  - VMware / VirtualBox / QEMU / Parallels VM detection block
- **iOS (iPhone / iPad `.ipa`):**
  - Secure `UITextField` blackout layer (Screenshots & Screen Recordings capture solid black)
  - Live `UIScreen.main.isCaptured` + Screenshot detector bridged to `window.__ASIAFLIX_ON_IOS_CAPTURE__`
  - AirPlay & PiP disabled, Simulator blocked

---

## Bina Android Studio Ke 3 Minute Mein Apps Kaise Banayein

1. Is ZIP ko extract karo.
2. Apne GitHub repo (`apr79813-gif/asiaflix-bot` ya ek naya repo) mein ye 4 folders push kar do:
   - `.github/`
   - `android/`
   - `desktop/`
   - `ios/`
3. GitHub repo par upar **Actions** tab kholo:
   - **Android APK ke liye:** Left mein **`Build Protected Android APK (Android 7-16)`** click karo -> right mein **`Run workflow`** dabao.
     - 3 minute mein **`AsiaFlixPrime.apk`** build ho jayega (aur `apr79813-gif/asiaflix-bot` mein run karne par `https://asiaflixprime.pages.dev/download-apk` apne aap naye APK par update ho jayega!).
   - **Windows & Mac App ke liye:** **`Build Protected Desktop Apps (Windows & macOS)`** -> **`Run workflow`** dabao -> `AsiaFlixPrime-Windows-Setup.exe` aur `AsiaFlixPrime-macOS.dmg` ready mil jayenge.
   - **iOS App ke liye:** **`Build Protected iOS App (Unsigned IPA)`** -> **`Run workflow`** dabao -> `AsiaFlixPrime-iOS-Unsigned.ipa` ready mil jayega (install karne ke liye Apple Developer signing / TestFlight / AltStore / Sideloadly use hota hai).

### Important Tip (Permanent Android Signing Key)
First run mein workflow automatically signing key bana kar signed APK de dega. Agar chahte ho ki future mein users purana app uninstall kiye bina direct update install kar sakein, toh ek baar apna `.jks` keystore generate karke uska Base64 GitHub **Settings -> Secrets -> Actions** mein `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` naam se save kar lena.
