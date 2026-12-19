# Voice Control

Native Android app (Kotlin, Jetpack Compose) that controls the whole phone by voice.

- `VoiceListenerService` - foreground microphone service; Android `SpeechRecognizer` in a loop.
- `CommandParser` - spoken phrase -> `Command` (unit tested).
- `PhoneControlService` - AccessibilityService: Home/Back/Recents/notifications/lock/screenshot,
  scroll, swipe, pinch, tap by on-screen text, typing, launching apps.
- `PhoneActions` - volume, mute, flashlight, dialer, Wi-Fi panel, Bluetooth settings.

## Build

Open in Android Studio (it creates the Gradle wrapper), then Run. minSdk 28.

Every push to `main` builds the APK in GitHub Actions (`.github/workflows/android-apk.yml`) and puts it at
`voice-control.apk` in the repo root and in the run's artifacts. Add the secrets `ANDROID_KEYSTORE_BASE64` and
`ANDROID_KEYSTORE_PASSWORD` so every build is signed with the same key and updates install over the old one.

First run: allow the microphone, then turn on **Voice Control** under
Settings > Accessibility (Android requires this to be done by hand), then flip the switch.

## Limits

- Wi-Fi / Bluetooth / mobile data cannot be toggled by apps on modern Android; the app opens the panel.
- Calling opens the dialer with the number; you press call.
- The speech recognizer may beep between phrases on some phones.
