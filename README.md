# drm

drm is a small, modern download manager for Android.

## Screenshots

| Browser | Downloads |
|:---:|:---:|
| [<img src="docs/screenshots/browser.png" width="320" alt="Browser">](docs/screenshots/browser.png) | [<img src="docs/screenshots/downloads.png" width="320" alt="Downloads">](docs/screenshots/downloads.png) |

## Features

- Resumable, queued downloads (up to 3 parallel, optional multi-connection) with pause/resume/retry, auto-resume after restarts and network drops
- Live speed/ETA and an aggregate foreground-service notification
- Built-in multi-tab browser with ad/popup blocking, incognito tabs, bookmarks, history, and media sniffing
- Website Grabber for bulk-downloading links, images, video, and audio from a page
- Share links into the app or open `http(s)` links via the system chooser; downloads reuse browser cookies
- Search and filter downloads; choose the download folder; pick from light, dark, AMOLED, Ocean, Forest, Sunset, or Android 12+ dynamic wallpaper colors

## Stack

Kotlin · Jetpack Compose (Material 3) · Room (KSP) · OkHttp · Coroutines

## Build

Requires JDK 17 and Android SDK 35 (min SDK 26). You can open the project in Android Studio, or build from the command line:

```bash
gradle wrapper --gradle-version 8.14.9
./gradlew assembleDebug   # build
./gradlew test            # unit tests
```

CI builds a debug APK on every push; `v*` tags produce a signed release (see [`.github/workflows/`](.github/workflows/)). Release signing and keystore setup: [docs/RELEASING.md](docs/RELEASING.md).
