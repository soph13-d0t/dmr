# drm

A small, modern download manager for Android.

## Features
- Resumable downloads (HTTP `Range`) validated with `If-Range` / `ETag` / `Last-Modified`; state lives in Room, so downloads survive app restarts
- Up to 3 parallel downloads, the rest queue
- Pause / resume / retry / cancel / delete
- Resumes downloads that were interrupted when the app last closed (on by default; toggle in Settings)
- Automatically retries downloads interrupted by a network drop when connectivity returns
- Live speed and ETA per download and in the notification (smoothed with an exponential moving average)
- Foreground service with an aggregate progress notification
- Share a link from any app into the manager
- Search downloads by file name or URL and filter by active, paused, completed, or failed status
- Built-in browser: browse the web inside the app and tap a link to download it; the address bar accepts a URL or a search term
- Handle `http`/`https` links: pick drm in the link "Open with" chooser to open the Add dialog prefilled
- Warns and asks for confirmation before downloading over plain HTTP
- Uses the server's file name from `Content-Disposition` when you don't type one (including RFC 5987 `filename*`), otherwise infers the extension from `Content-Type`; a name you type is kept
- Choose the download folder (gear icon): any folder via the system picker, or the default
- Light, dark (follows the system), or AMOLED (pure black) theme, selected from the gear dialog
- Finished files are published to the chosen folder (Storage Access Framework) or, on Android 10+, to the public Downloads collection via MediaStore; files left in app storage open through `FileProvider`

## Stack
Kotlin · Jetpack Compose (Material 3) · Room (KSP) · OkHttp · Coroutines

## Build
Requires JDK 17 and the Android SDK (API 35). Min SDK is 26. Easiest: open the folder in Android Studio and run.

Command line (there is no checked-in Gradle wrapper; generate one once):

```bash
gradle wrapper --gradle-version 8.14.9
./gradlew assembleDebug
```

Run the unit tests (pure JVM, no device needed):

```bash
./gradlew test
```

CI builds a debug APK on every push and pull request (`.github/workflows/build.yml`). Pushing a `v*` tag — or running that workflow manually — builds a signed release APK and attaches it to a GitHub release (`.github/workflows/release.yml`).

Release signing is configured with these repository secrets:

- `RELEASE_KEYSTORE_BASE64` — base64-encoded release keystore
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

Generate a release keystore once, back it up, and never commit it:

```bash
keytool -genkeypair -v -keystore release.keystore -alias drm \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.keystore
```

For local release builds, put `storeFile`, `storePassword`, `keyAlias`, and `keyPassword` in a `keystore.properties` file at the repository root (also ignored by git).

## Layout
```
app/src/main/java/com/s0ph13/drm/
  App.kt                        Application: DB (with migrations), engine, notification channel
  data/                         Room entity, DAO, database + migrations, settings (download folder)
  download/DownloadEngine.kt    Download logic (resume, validators, queue, pause, publishing)
  download/DownloadService.kt   Foreground service + aggregate notification
  download/ContentDisposition.kt HTTP file-name parsing (RFC 6266 / RFC 5987)
  download/ContentType.kt       Extension inference from `Content-Type`
  download/SpeedTracker.kt      Smoothed speed, ETA and duration formatting
  ui/                           Compose screen, ViewModel, MainActivity
  ui/DrmApp.kt                  Root: bottom navigation between downloads and the browser
  ui/BrowserScreen.kt           In-app WebView browser; page downloads feed the queue
  ui/Theme.kt                   Light, dark and AMOLED color schemes
app/src/test/java/com/s0ph13/drm/download/
  ContentDispositionTest.kt     Unit tests for header parsing
  ContentTypeTest.kt            Unit tests for content-type parsing
```

## roadmap
- Ideas: Wi-Fi-only option, segmented (multi-connection) downloads.
