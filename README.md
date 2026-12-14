# POLY. — Music in Motion

A live-loop music production workstation (DAW) for Android built with Kotlin, Jetpack Compose, and a real-time DSP audio engine.

## Try the App (APK)

Every push to this repository automatically builds a ready-to-install Android APK via GitHub Actions:

1. **From GitHub Releases (easiest):** Check the **Releases** section on the right side of the repository and download `POLY.apk`.
2. **From GitHub Actions:** Open the **Actions** tab → select the latest **Build Android APK** run → download **POLY-android-apk** under **Artifacts**, unzip it, and install `POLY.apk` on your Android device (Android 7.0+, allow **Install unknown apps** when prompted).

> **Tip:** Pushing a git tag like `v1.0.0` automatically creates a public GitHub Release with `POLY.apk` attached.

## Build Locally

1. Clone the repository.
2. Restore the debug keystore in the project root (needed by Gradle's `debugConfig` signing):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
3. Build the APK or open the folder in Android Studio:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Notes on Offline vs. AI Features

- **Core DAW (100% offline):** Live-loop geometric pads, drum sequencer, synthesizer, melodic sample chopper, microphone loop recording, Orbit mode, Arrange timeline, Mix console, local Room projects, and WAV/MIDI export all run completely offline on-device.
- **POLY BRAIN (AI Assistant):** Uses Firebase AI Logic with Firebase App Check. In external/forked builds without a registered App Check token or custom `app/google-services.json`, POLY BRAIN calls will be rejected by App Check while all audio/DAW features continue working normally.
