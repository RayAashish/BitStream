# Veyra — PROJECT_PHASE.md

> **Read this file first before inspecting source files on any future session or update.**

## 1. Current Status & Active Milestone
- **Phase 1: Project Scaffold, Branding & PROJECT_PHASE.md** — Completed
- **Phase 2: Native Playback Engine & Decoder Pipeline** — Completed
- **Phase 3: Fluid MX-Style UI, Gestures & Library** — Completed
- **Phase 4: Performance Verification & Signed Release Build** — Completed
- **Phase 5: GitHub Repo Creation, Code Push & Release Publishing** — Completed

## 2. File Map & Key Entry Points
- Build / Config / Branding:
  - `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
  - `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`
  - `branding/veyra-icon.svg`, `app/src/main/res/drawable/ic_launcher_*.xml`, `ic_stat_veyra.xml`
- Core Playback Engine:
  - `app/src/main/java/app/veyra/player/engine/EngineTypes.kt` — `DecoderMode`, `AspectMode`, `TrackInfo`, `PlayerState`
  - `app/src/main/java/app/veyra/player/engine/VeyraPlayerEngine.kt` — single-thread `libmpv` wrapper, HW/HW+/SW + auto fallback, 200% boost, dual subs, `fd://` handling
  - `app/src/main/java/app/veyra/player/engine/SmbProxyServer.kt` — localhost HTTP 206 range proxy for `smb://` via `jcifs-ng`
  - `app/src/main/java/app/veyra/player/engine/PlaybackService.kt` — foreground `mediaPlayback` service, `MediaSession`, `AudioFocus`, noisy receiver
- Data, Media & DI:
  - `app/src/main/java/app/veyra/player/data/model/MediaModels.kt`
  - `app/src/main/java/app/veyra/player/data/db/{Entities,Daos,VeyraDatabase}.kt`
  - `app/src/main/java/app/veyra/player/data/prefs/UserPreferencesRepository.kt`
  - `app/src/main/java/app/veyra/player/data/media/{MediaLibraryRepository,ThumbnailLoader,LibraryScanWorker}.kt`
  - `app/src/main/java/app/veyra/player/di/AppModule.kt`, `app/src/main/java/app/veyra/player/VeyraApp.kt`
  - `app/src/main/java/app/veyra/player/util/Formatters.kt`
- UI & Gestures:
  - `app/src/main/java/app/veyra/player/ui/theme/VeyraTheme.kt`
  - `app/src/main/java/app/veyra/player/ui/components/VeyraLogo.kt`
  - `app/src/main/java/app/veyra/player/ui/MainActivity.kt`
  - `app/src/main/java/app/veyra/player/ui/library/{LibraryViewModel,LibraryScreen}.kt`
  - `app/src/main/java/app/veyra/player/ui/settings/SettingsScreen.kt`
  - `app/src/main/java/app/veyra/player/ui/player/PlayerActivity.kt` — `SurfaceView`, `systemGestureExclusionRects`, PiP, BG handoff, intent filters
  - `app/src/main/java/app/veyra/player/ui/player/PlayerGestureOverlay.kt` — brightness/volume/seek/pinch/subtitle gestures/long-press 2×
  - `app/src/main/java/app/veyra/player/ui/player/PlayerSheets.kt` — audio, dual subtitles, speed, decoder/aspect/stats sheets

## 3. Architecture Decisions & Tradeoffs
- **Brand**: **Veyra** (`app.veyra.player`), OLED `#000000`, cyan `#38E1FF`, amber `#FFB84D`, emerald `#2AE58B`, rose `#FF4D6A`.
- **Engine**: `dev.jdtech.mpv:libmpv:1.0.0` (`mpv 0.41.0`, `FFmpeg 8.1`, `libplacebo 7.360.1`, `libass 0.17.4`, `dav1d 1.5.3`, `mbedtls 3.6.6`). Targets `compileSdk 36` cleanly.
- **Rendering**: Dedicated `SurfaceView` via `AndroidView` with `vo=gpu`, `gpu-context=android`; `vo=null` on detach for seamless background audio.
- **Threading**: All native `libmpv` calls serialize onto a dedicated `VeyraMpvThread` single-thread dispatcher (zero main-thread blocking).
- **SDK / Build**: `minSdk = 26`, `compileSdk = 36`, `targetSdk = 35`, AGP `8.13.0`, Gradle `8.14.3`, Kotlin `2.2.20`, KSP `2.2.20-2.0.4`, Room `2.8.5`, DataStore `1.1.2`, Koin `4.1.1`, Compose `1.7.8`, Material3 `1.3.1`, R8 + resource shrinking enabled.
- **ABIs**: Split APKs for `arm64-v8a` and `armeabi-v7a`, 16 KB page-aligned (`zipalign -c -P 16` verified, `useLegacyPackaging = false`).
- **Signing**: Local RSA-2048 keystore in `signing/veyra-release.jks` + `keystore.properties` (both gitignored). Cert SHA-256: `95eb8d92380794cd403138925bf18a51d3b11c77619450565105a78db2c074bc`.
- **License**: GPL-3.0-or-later (`LICENSE`).

## 4. Known Issues / Next Actionable Task
- Minor Compose deprecation warning: `LocalClipboardManager` in `LibraryScreen.kt` (migrate to `LocalClipboard` when upgrading Compose).
- On-device runtime testing not yet executed in this headless session (no connected ADB device/emulator attached).
- Next feature ideas: chapter markers on seekbar, A–B loop, subtitle online search, and folder hide/PIN lock.

## 5. Latest Build & Release Info
- **Version**: `v1.0.0` (`versionCode = 10000`)
- **APKs**:
  - `Veyra-v1.0.0-arm64-v8a.apk`: `28,602,211` bytes (27.3 MB)
  - `Veyra-v1.0.0-armeabi-v7a.apk`: `26,282,979` bytes (25.1 MB)
- **Repository**: https://github.com/RayAashish/veyra
- **Direct Download**: https://github.com/RayAashish/veyra/releases/download/v1.0.0/Veyra-v1.0.0-arm64-v8a.apk
- **Commit**: `6efbf0a` (tag `v1.0.0`)
