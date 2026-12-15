# drm

A small, modern download manager for Android.

## Screenshots

| Browser | Downloads |
|:---:|:---:|
| <img src="docs/screenshots/browser.png" width="320" alt="Browser with quick-access sidebar"> | <img src="docs/screenshots/downloads.png" width="320" alt="Downloads screen"> |

## Features
- Resumable downloads (HTTP `Range`) validated with `If-Range` / `ETag` / `Last-Modified`; state lives in Room, so downloads survive app restarts
- Up to 32 parallel downloads, the rest queue; large files can use optional up to 32-connection range downloads when the server supports it
- DASH (`.mpd`) downloads: best video and audio representations are downloaded in parallel, then muxed into one MP4 when the device supports it
- Site extractors for YouTube progressive formats and generic Open Graph / `<video>` pages, with an optional user-script injector
- Ad-block filter lists can be downloaded and updated from Settings, with the built-in list used as a fallback
- Import a text file of URLs from the Downloads screen; export the current queue the same way
- Optional pause on low battery or low free storage, alongside the existing Wi-Fi-only gate
- Pause / resume / retry / cancel / delete
- Resumes downloads that were interrupted when the app last closed (on by default; toggle in Settings)
- Automatically retries downloads interrupted by a network drop when connectivity returns
- Live speed and ETA per download and in the notification (smoothed with an exponential moving average)
- Foreground service with an aggregate progress notification
- Share a link from any app into the manager
- Search downloads by file name or URL and filter by active, paused, completed, or failed status
- Built-in browser: browse the web inside the app and tap a link to download it; the address bar accepts a URL or a search term
- Quick-access sidebar with configurable actions for navigation, find-in-page, desktop mode, Website Grabber, sharing, and downloads
- Website Grabber collects links, images, video, audio, and static files from the current page, with type filters and select-all
- Ad blocking and popup blocking are on by default and can be disabled in Browser settings
- Multiple browser tabs with a tab switcher; each tab keeps its own history and scroll position when you switch tabs or go to Downloads
- Incognito tabs skip history and bookmark writes; cookies and cache are shared with normal tabs
- Media sniffing: the browser detects video/audio/HLS resources on a page and offers them in a download sheet from a floating badge
- Long-press a link or image for Download link / Download image, Open in new tab, Copy link, or Share link
- Browser menu: New incognito tab, Bookmarks, History, Find in page, Desktop site, Browser settings, Home, Open in external browser, Share link, and Copy link
- Bookmarks and history are stored in Room and can be opened, deleted, or cleared from their browser sheets
- Desktop-site mode switches the WebView user agent and reloads the page
- Links that open a new window (`target="_blank"`, `window.open`) stay in the browser, so their downloads still reach the queue
- `intent://`, `mailto:`, `tel:` and other app links open the matching app, with the browser fallback URL honored when none is installed
- Downloads reuse the browser's cookies, so files behind a login download successfully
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
  data/                         Room entities, DAOs, database + migrations, settings
  data/Bookmark.kt              Browser bookmark entity
  data/HistoryEntry.kt          Browser history entity
  data/BookmarkDao.kt           Bookmark queries
  data/HistoryDao.kt            History queries
  download/DownloadEngine.kt    Download logic (resume, validators, segmented ranges, queue, pause, publishing)
  download/DownloadService.kt   Foreground service + aggregate notification
  download/WebViewCookieJar.kt  Shares the in-app browser's cookies with downloads
  download/ContentDisposition.kt HTTP file-name parsing (RFC 6266 / RFC 5987)
  download/ContentType.kt       Extension inference from `Content-Type`
  download/SpeedTracker.kt      Smoothed speed, ETA and duration formatting
  ui/                           Compose screen, ViewModel, MainActivity
  ui/DrmApp.kt                  Root: switches between downloads, browser, and settings
  ui/SettingsScreen.kt          Full-screen theme, download location, and download options
  ui/BrowserScreen.kt           Multi-tab WebView browser, sidebar, media sniffing, grabber, privacy, bookmarks/history, find-in-page, desktop mode
  ui/BrowserUrls.kt             Address-bar URL/search normalization
  ui/Theme.kt                   Light, dark and AMOLED color schemes
app/src/test/java/com/s0ph13/drm/
  download/ContentDispositionTest.kt  Unit tests for header parsing
  download/ContentTypeTest.kt         Unit tests for content-type parsing
  download/DownloadSegmentsTest.kt    Unit tests for range splitting
  ui/BrowserUrlsTest.kt               Unit tests for address-bar parsing
  ui/BrowserMediaTest.kt              Unit tests for media detection
  ui/BrowserAdBlockTest.kt            Unit tests for ad-block host matching
```

## roadmap
- Ideas: Wi-Fi-only option.
