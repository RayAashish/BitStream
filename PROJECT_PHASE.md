# BitStream — PROJECT_PHASE.md

> **Read this file first before inspecting source files on any future session or update.**

## 1. Current Status & Active Milestone
- **v1.0.0** — Completed (`6efbf0a`)
- **v1.1.0** — Completed (`47855c2`)
- **v1.2.0** — Completed (`96ad8e8`)
- **v1.3.0** — Completed (`930d1a9`)
- **v1.4.0** — Completed (`17cb459`)
- **v1.5.0** — Completed (`814ad0f`)
- **v1.6.0** (`mpv-android #991` surface size/orientation/redraw black-screen & sideways crop fix, `wasPlayingBeforePause` resume fix, unified auto-play next video queue, `All Files Access` 3D prompt on rename/delete + Settings status row, Buy Me a Coffee UPI & PayPal QRs in Settings) — Built & Verified (publishing release)

## 2. File Map & Key Entry Points
- Build / Config / Branding:
  - `app/build.gradle.kts` (`versionName = "1.6.0"`, `versionCode = 16000`), `app/proguard-rules.pro`
  - `branding/bitstream-icon.svg`, `app/src/main/res/drawable/ic_launcher_{background,foreground,monochrome}.xml` (solid `#FFFFFF` + orange-coral pixel B+Play)
  - `app/src/main/java/app/veyra/player/VeyraApp.kt` (off-main `ensureDefaultsMigrated()` + `YouTubeStreamExtractor.warmup()`)
  - `app/src/main/java/app/veyra/player/di/AppModule.kt` (11-arg `LibraryViewModel` + `SportsRepository` + tighter OkHttp 10s/15s timeouts)
- Core Playback Engine:
  - `app/src/main/java/app/veyra/player/engine/EngineTypes.kt`
  - `app/src/main/java/app/veyra/player/engine/VeyraPlayerEngine.kt` (strict `sessionGeneration` teardown, `attachedNativeSurface` identity guard preventing `render.cpp` `GlobalRef` leak/detach race, 500ms surface attach wait, `vo=gpu` + `vid=auto` re-assert, low-latency FFmpeg/mpv cache & reconnect options)
  - `app/src/main/java/app/veyra/player/engine/PlaybackService.kt`
- Data, Prefs & APIs:
  - `app/src/main/java/app/veyra/player/data/model/MediaModels.kt` (`MediaItemType.SPORT`, `SportFilter`, `LiveMatchScore`, `SportStreamItem`)
  - `app/src/main/java/app/veyra/player/data/prefs/UserPreferencesRepository.kt` (`folderGridView`, `themeMode`, `showSportsTab`; `SCHEMA_VERSION = 13000` resets `backgroundAudioEnabled`, `showChannelsTab`, `showRadioTab`, `showSportsTab` to `false` once)
  - `app/src/main/java/app/veyra/player/data/sports/SportsRepository.kt` (public ESPN JSON scoreboards: `eng.1`, `uefa.champions`, `esp.1`, `nba`, `cricket/8676` + `iptv-org` `categories/sports.m3u` + custom stream adder)
  - `app/src/main/java/app/veyra/player/data/youtube/YouTubeStreamExtractor.kt` (added `warmup()`, HLS-first + Piped fallback)
  - `app/src/main/java/app/veyra/player/data/iptv/{M3uParser,ChannelsRepository}.kt`, `data/radio/RadioRepository.kt`, `data/media/{AudioLanguageResolver,FileManagerHelper,MediaLibraryRepository}.kt`
- Theme & UI:
  - `app/src/main/java/app/veyra/player/ui/theme/VeyraTheme.kt` (`AppThemeMode`, `BitStreamPalette`, `DarkBitStreamPalette`, `LightBitStreamPalette`, `LocalBitStreamPalette`, observable `VeyraColors` + `ON_RESUME` palette re-apply for `forceDark` Player exits)
  - `app/src/main/java/app/veyra/player/ui/components/{VeyraLogo,BitStream3D}.kt` (orange-coral pixel B+Play; reusable 3D sculpted dropdown menus, dialogs, pill buttons & cards)
  - `app/src/main/res/drawable-nodpi/{qr_upi_phonepe,qr_paypal}.jpg` (Buy Me a Coffee QR support assets in Settings)
  - `app/src/main/java/app/veyra/player/data/media/FileManagerHelper.kt` (added `shareMultipleFiles` via `ACTION_SEND_MULTIPLE` + `moveMultipleToRecycleBin`)
  - `app/src/main/java/app/veyra/player/ui/library/{LibraryViewModel,LibraryScreen,AudioTab,SportsTab,ChannelsTab,RadioTab}.kt` (8 dynamic tabs, `SortMenuPill` sorting both video & audio inside folders, responsive adaptive grid/row inside folders & on main Folders page, `#FF9933` bars, swipe-down-to-stop / swipe-up-to-open / swipe-skip `FloatingMiniPlayerBar`)
  - `app/src/main/java/app/veyra/player/ui/MainActivity.kt`, `ui/settings/{SettingsActivity,SettingsScreen}.kt`, `ui/trash/RecycleBinActivity.kt` (dynamic `SystemBarStyle`, Theme selector, `Show Live Sports tab`)
  - `app/src/main/java/app/veyra/player/ui/player/{PlayerActivity,PlayerGestureOverlay,PlayerSheets}.kt` (`holder.surface` detach, `navigatingToSettings` guard, `onStop()` hard stop for live TV/Sports & BG-off, custom slim `#FF9933` `BitStreamSeekBar`, 3D `TransportButton3D` / `PrimaryPlayButton3D` / `TactilePill3D` / `FitTogglePill`, top-band swipe-down minimize + two-finger tap play/pause)

## 3. Architecture Decisions & Tradeoffs
- Root cause #4 (lingering sound): `v1.2.0` defaulted `backgroundAudioEnabled = true` and lacked hard `onStop()` teardown; fixed via `SCHEMA_VERSION = 13000` defaults OFF, `keep-open=no`, pause/mute/stop/playlist-clear + `PlaybackService.stop()` + `onStop()` hard stop.
- Root cause #5 (black screen with audio): `libmpv-android v1.0.0` `render.cpp` overwrites `NewGlobalRef(surface)` without releasing prior ref, and stale `surfaceDestroyed()` could detach a newer Activity's surface while `loadMedia()` started before `surfaceCreated()`. Fixed via `attachedNativeSurface` tracking, `holder.surface` identity check on detach, and 500ms attach wait.
- Sports hub uses only free, legal, public, zero-API-key feeds (ESPN JSON scoreboards + `iptv-org` sports M3U + user-added stream URLs); note cricket scoreboard requires league ID (`cricket/8676/scoreboard`).
- Same `applicationId = "app.veyra.player"` & RSA-2048 signing cert (`95eb8d92...`) for seamless in-place upgrades over `v1.0.0–v1.2.0`.

## 4. Known Issues / Next Actionable Task
- Non-fatal deprecation warning: `LocalClipboardManager` in `LibraryScreen.kt` (can migrate to `LocalClipboard`).
- No ADB device/emulator available in this build environment for physical UI/gesture verification.
- Next ideas: audio equalizer/FX, EPG guide, chapter markers, A–B loop.

## 5. Latest Build & Release Info
- **Version**: `v1.6.0` (`versionCode = 16000`)
- **APKs**:
  - `BitStream-v1.6.0-arm64-v8a.apk`: `30,511,993` bytes (29.1 MB)
  - `BitStream-v1.6.0-armeabi-v7a.apk`: `28,192,761` bytes (26.9 MB)
- **Repository**: https://github.com/RayAashish/BitStream
- **Direct Download**: https://github.com/RayAashish/BitStream/releases/download/v1.6.0/BitStream-v1.6.0-arm64-v8a.apk
- **Release Commit**: _updating after push_
