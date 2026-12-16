# YT Max — Personal Native Android YouTube Client

YT Max is a personal-use, ad-free native Android YouTube client built with **Kotlin**, **Jetpack Compose + Material 3**, **Hilt**, **Media3**, **Room**, **DataStore**, **WorkManager**, and **NewPipeExtractor** (no official YouTube Data API or API keys).

## Architecture Overview

- **Clean Architecture + MVVM** (`data` / `domain` / `ui` + `player` + `di`):
  - **Extraction & Networking**: `NewPipeExtractor v0.27.1` backed by a custom `OkHttpExtractorDownloader` (retry, timeouts, cookie jar, user-agent).
  - **Playback**: `Media3 ExoPlayer` + foreground `PlaybackService` (`MediaSessionService`, `mediaPlayback` foreground service type, audio focus, becoming-noisy, lock-screen controls, Picture-in-Picture).
  - **Smart Playback Cache**: `SimpleCache` with a live-configurable `DynamicLruCacheEvictor` (`500 MB`, `1 GB`, `2 GB`, `5 GB`, `Unlimited`), `StableYtMaxCacheKeyFactory` keyed by `videoId + itag + streamType`, optional `CacheWriter` full-video prefetcher, Room metadata cache for offline replay, and one-tap **Keep as Download** promotion.
  - **Downloads & DASH Muxing**: WorkManager `DownloadWorker` (`dataSync` foreground service type) with configurable concurrency, Wi-Fi-only gating, pause/resume/retry, SAF folder export, and **`MediaMuxer`** for DASH separate video + audio streams.
    - *Why `MediaMuxer` instead of `Media3 Transformer`?* `MediaMuxer` performs zero-reencode container remuxing directly on `Dispatchers.IO` inside `CoroutineWorker` without requiring GL context or Main Looper callbacks, making background DASH muxing significantly faster, lighter on battery, and bit-exact.
  - **Community APIs**: Privacy-friendly SHA-256 prefix SponsorBlock (8 categories, per-category actions, seekbar overlay, Undo snackbar), Return YouTube Dislike, and optional DeArrow clean titles/thumbnails.
  - **Library & Playlists**: Local Room playlists, folders, 4-thumbnail mosaic or custom Photo Picker covers, Watch Later, smart playlists, multi-select bulk actions, swipe-to-remove with Undo, remote YouTube playlist import/sync, M3U/CSV export, and JSON backup/restore (with NewPipe subscription JSON compatibility).

## Building Locally

1. Ensure JDK 17+ and Android SDK 36 are installed.
2. Build debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
3. Build signed release APK using either **`keystore.properties`** or environment variables:
   - **Option A (`keystore.properties`)**:
     1. Generate a keystore (if you do not already have one):
        ```bash
        keytool -genkeypair -v -keystore my-upload-key.jks -alias upload \
          -keyalg RSA -keysize 2048 -validity 10000
        ```
     2. Copy `keystore.properties.example` to `keystore.properties` (git-ignored) and set `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.
   - **Option B (Environment Variables / CI)**:
     Set `KEYSTORE_PATH`, `STORE_PASSWORD` (or `KEYSTORE_PASSWORD`), `KEY_ALIAS` (defaults to `upload`), and `KEY_PASSWORD`.
   - Run:
     ```bash
     ./gradlew assembleRelease
     ```
   - If neither `keystore.properties` nor env vars are configured locally, release builds safely fall back to `debug.keystore` when present.

## GitHub Actions Automated Release Builds

The workflow at `.github/workflows/release.yml` automatically builds a minified, `arm64-v8a` signed release APK on `v*` tags or manual dispatch (and attaches it to GitHub Releases on `v*` tags). Configure these Repository Secrets in GitHub:
- `KEYSTORE_BASE64`: Base64-encoded `.jks` keystore (`base64 -w0 my-upload-key.jks`)
- `STORE_PASSWORD` (or `KEYSTORE_PASSWORD`): Keystore password
- `KEY_PASSWORD`: Key password
- `KEY_ALIAS`: Optional key alias (defaults to `upload`)

## Updating NewPipeExtractor

When YouTube changes its stream extraction format, update the single version entry in `gradle/libs.versions.toml`:
```toml
newpipeExtractor = "v0.27.1" # bump to latest tag from TeamNewPipe/NewPipeExtractor
```
Then rebuild the app.
