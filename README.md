# Maa Bhajan

Offline-first devotional Android audio player built with Kotlin, Jetpack Compose, and AndroidX Media3.

- **Offline-first:** Playback, search, favorites, sleep timer, and morning reminders never touch the internet.
- **Built-in downloading:** Only the `↓ Add` sheet uses the internet (reusing hardened extraction & `SecureHttp` / `UrlPolicy` from YT Music).
- **Mom-friendly UI:** One-tap Hindi/English (`हिं`/`EN`) toggle, `A+` font scaling, Repeat 1, 3s fade-out Sleep Timer, Morning Bhajan Bell, and big vector icons.
- **Easy migration:** Multi-file SAF importer (`Import audio from phone`) copies existing MP3/M4A files into app-private storage.
- **Verified updates:** SHA-256-verified GitHub Releases updater (`abhinav30031001/offline-player`).

## Build & Test
```bash
./gradlew testDebugUnitTest --no-daemon
./gradlew assembleDebug --no-daemon
```
For signed release builds via GitHub Actions, set secrets: `YT_KEYSTORE_BASE64`, `YT_KEYSTORE_PASSWORD`, `YT_KEY_ALIAS`, `YT_KEY_PASSWORD`, then push a `v*` tag.
