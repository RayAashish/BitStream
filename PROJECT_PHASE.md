# BitStream — PROJECT_PHASE.md

> **Read this file first before inspecting source files on any future session or update.**

## 1. Current Status & Active Milestone
- **v1.0.0** — Completed (`6efbf0a`)
- **v1.1.0** — Completed (`47855c2`)
- **v1.2.0** — Completed (`96ad8e8`)
- **v1.3.0** — Completed (`930d1a9`)
- **v1.4.0** — Completed (`17cb459`)
- **v1.5.0** — Completed (`814ad0f`)
- **v1.6.0** (`mpv-android #991` surface size/orientation/redraw black-screen & sideways crop fix, `wasPlayingBeforePause` resume fix, unified auto-play next video queue, `All Files Access` 3D prompt on rename/delete + Settings status row, Buy Me a Coffee UPI & PayPal QRs in Settings) — Completed & Released
- **v1.6.1** (Fix black screen via `vo=gpu-next` default + auto fallback to `gpu` + `force-window=no` before attach + synchronous 2s `detachSurface()` latch + shader cache/`fonts.conf` + local 4K demux/cache tuning; prevent `HW → HW+ → SW` auto-fallback cascade & Room DB poisoning via `decoderModeManual` v3→v4 migration; fix teardown `pause`/`eof-reached` races & non-finishing `onStop()` session wipe; add `BitStreamMpv` Logcat logging + UI renderer toggle) — Pushed (`4ec1800`, tag `v1.6.1`)

## 2. File Map & Key Entry Points
- Build / Config / Branding:
  - `app/build.gradle.kts` (`versionName = "1.6.1"`, `versionCode = 16100`), `app/proguard-rules.pro`
  - `branding/bitstream-icon.svg`, `app/src/main/res/drawable/ic_launcher_{background,foreground,monochrome}.xml` (solid `#FFFFFF` + orange-coral pixel B+Play)
  - `app/src/main/java/app/veyra/player/VeyraApp.kt` (off-main `ensureDefaultsMigrated()` + `YouTubeStreamExtractor.warmup()`)
  - `app/src/main/java/app/veyra/player/di/AppModule.kt` (11-arg `LibraryViewModel` + `SportsRepository` + tighter OkHttp 10s/15s timeouts + `MIGRATION_3_4`)
- Core Playback Engine:
  - `app/src/main/java/app/veyra/player/engine/EngineTypes.kt` (`DecoderMode`, `VideoOutputMode` defaulting to `GPU_NEXT`)
  - `app/src/main/java/app/veyra/player/engine/VeyraPlayerEngine.kt` (strict `sessionGeneration` + `loadedFileGen` + `transitioningSession` teardown guards, bounded 2s `detachSurface()` latch, `force-window=no` before attach, `vo=gpu-next` default with `gpu` fallback, shader cache/`fonts.conf`, `ao=audiotrack,opensles`, guarded 3.5s-cooldown non-persistent `HW → HW+ → SW` fallback, `BitStreamMpv` Logcat logging)
  - `app/src/main/java/app/veyra/player/engine/PlaybackService.kt`
- Data, Prefs & APIs:
  - `app/src/main/java/app/veyra/player/data/db/{Entities,VeyraDatabase}.kt` (Room v4, `decoderModeManual` column via `MIGRATION_3_4`)
  - `app/src/main/java/app/veyra/player/data/model/MediaModels.kt` (`MediaItemType.SPORT`, `SportFilter`, `LiveMatchScore`, `SportStreamItem`)
  - `app/src/main/java/app/veyra/player/data/prefs/UserPreferencesRepository.kt` (`videoOutputMode`, `folderGridView`, `themeMode`, `showSportsTab`; `SCHEMA_VERSION = 13000` resets `backgroundAudioEnabled`, `showChannelsTab`, `showRadioTab`, `showSportsTab` to `false` once)
  - `app/src/main/java/app/veyra/player/data/sports/SportsRepository.kt` (public ESPN JSON scoreboards: `eng.1`, `uefa.champions`, `esp.1`, `nba`, `cricket/8676` + `iptv-org` `categories/sports.m3u` + custom stream adder)
  - `app/src/main/java/app/veyra/player/data/youtube/YouTubeStreamExtractor.kt` (added `warmup()`, HLS-first + Piped fallback)
  - `app/src/main/java/app/veyra/player/data/iptv/{M3uParser,ChannelsRepository}.kt`, `data/radio/RadioRepository.kt`, `data/media/{AudioLanguageResolver,FileManagerHelper,MediaLibraryRepository}.kt`
- Theme & UI:
  - `app/src/main/java/app/veyra/player/ui/theme/VeyraTheme.kt` (`AppThemeMode`, `BitStreamPalette`, `DarkBitStreamPalette`, `LightBitStreamPalette`, `LocalBitStreamPalette`, observable `VeyraColors` + `ON_RESUME` palette re-apply for `forceDark` Player exits)
  - `app/src/main/java/app/veyra/player/ui/components/{VeyraLogo,BitStream3D}.kt` (orange-coral pixel B+Play; reusable 3D sculpted dropdown menus, dialogs, pill buttons & cards)
  - `app/src/main/res/drawable-nodpi/{qr_upi_phonepe,qr_paypal}.jpg` (Buy Me a Coffee QR support assets in Settings)
  - `app/src/main/java/app/veyra/player/data/media/FileManagerHelper.kt` (added `shareMultipleFiles` via `ACTION_SEND_MULTIPLE` + `moveMultipleToRecycleBin`)
  - `app/src/main/java/app/veyra/player/ui/library/{LibraryViewModel,LibraryScreen,AudioTab,SportsTab,ChannelsTab,RadioTab}.kt` (8 dynamic tabs, `SortMenuPill` sorting both video & audio inside folders, responsive adaptive grid/row inside folders & on main Folders page, `#FF9933` bars, swipe-down-to-stop / swipe-up-to-open / swipe-skip `FloatingMiniPlayerBar`)
  - `app/src/main/java/app/veyra/player/ui/MainActivity.kt`, `ui/settings/{SettingsActivity,SettingsScreen}.kt`, `ui/trash/RecycleBinActivity.kt` (dynamic `SystemBarStyle`, Theme selector, `Show Live Sports tab`, `Video renderer` selector)
  - `app/src/main/java/app/veyra/player/ui/player/{PlayerActivity,PlayerGestureOverlay,PlayerSheets}.kt` (transparent Compose canvas behind `SurfaceView`, bounded layout listener, non-finishing `onStop()` pause without session wipe, live `GPU-Next` / `GPU` switch in overflow menu & `DecoderAndInfoSheet`)

## 3. Architecture Decisions & Tradeoffs
- Root cause #4 (lingering sound): `v1.2.0` defaulted `backgroundAudioEnabled = true` and lacked hard `onStop()` teardown; fixed via `SCHEMA_VERSION = 13000` defaults OFF, `keep-open=no`, pause/mute/stop/playlist-clear + `PlaybackService.stop()` + hard stop on exit/finish & live TV/Sports.
- Root cause #5 (black screen with audio & SW fallback): `libmpv-android v1.0.0` `render.cpp` overwrites `NewGlobalRef(surface)` without releasing prior ref, async `detachSurface()` raced window teardown, `force-window=yes` ran before `wid`, `vo=gpu` struggled with 4K 10-bit HDR HEVC, and `logMessage` cascaded `HW → HW+ → SW` and persisted `SW` in Room. Fixed in `v1.6.1`.
- Sports hub uses only free, legal, public, zero-API-key feeds (ESPN JSON scoreboards + `iptv-org` sports M3U + user-added stream URLs); note cricket scoreboard requires league ID (`cricket/8676/scoreboard`).
- Same `applicationId = "app.veyra.player"` & RSA-2048 signing cert (`95eb8d92...`) when built with `keystore.properties`; builds without `keystore.properties` fall back to debug signing (`7cab603a...`).

## 4. Known Issues / Next Actionable Task
- Non-fatal deprecation warning: `LocalClipboardManager` in `LibraryScreen.kt` (can migrate to `LocalClipboard`).
- No ADB device/emulator available in this build environment for physical UI/gesture verification.
- Next ideas: audio equalizer/FX, EPG guide, chapter markers, A–B loop.

## 5. Latest Build & Release Info
- **Version**: `v1.6.1` (`versionCode = 16100`)
- **APKs built locally (debug-signed without `keystore.properties`)**:
  - `BitStream-v1.6.1-arm64-v8a.apk`: `30,511,993` bytes (29.1 MB, `zipalign -c -P 16 4` OK)
  - `BitStream-v1.6.1-armeabi-v7a.apk`: `28,192,761` bytes (26.9 MB, `zipalign -c -P 16 4` OK)
  - `BitStream-v1.6.1-arm64-v8a-debug.apk`: `51,315,602` bytes (48.9 MB, side-by-side `app.veyra.player.debug`)
- **Repository**: https://github.com/RayAashish/BitStream
- **Release**: https://github.com/RayAashish/BitStream/releases/tag/v1.6.1
- **Release Commit**: `4ec1800` (tag `v1.6.1`)
