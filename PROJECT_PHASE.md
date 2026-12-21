# BitStream — PROJECT_PHASE.md

> **Read this file first before inspecting source files on any future session or update.**

## 1. Current Status & Active Milestone
- **v1.0.0 (Veyra Initial Release)** — Completed (`6efbf0a`)
- **v1.1.0 (BitStream Rebrand, OLED White UI, Audio, YouTube Extractor, IPTV Channels, Hidden Scanner, Back-Gesture Fix)** — Built & Verified, Publishing Release

## 2. File Map & Key Entry Points
- Build / Config / Branding:
  - `settings.gradle.kts` (JitPack added), `gradle/libs.versions.toml`, `app/build.gradle.kts` (`versionName = "1.1.0"`, `versionCode = 11000`, coreLibraryDesugaring), `app/proguard-rules.pro`
  - `branding/bitstream-icon.svg`, `app/src/main/res/drawable/ic_launcher_{background,foreground,monochrome}.xml`, `ic_stat_veyra.xml` (Pixel Play mark)
- Core Playback Engine:
  - `app/src/main/java/app/veyra/player/engine/EngineTypes.kt` — `DecoderMode`, `AspectMode`, `QueueEntry`, `PlayerState` (audio queue + resolving + live)
  - `app/src/main/java/app/veyra/player/engine/VeyraPlayerEngine.kt` — `libmpv` wrapper, YouTube intercept + `audio-add` DASH audio mux, audio queue auto-advance, HW/HW+/SW + fallback, 200% boost
  - `app/src/main/java/app/veyra/player/engine/SmbProxyServer.kt` — localhost HTTP 206 range proxy for `smb://`
  - `app/src/main/java/app/veyra/player/engine/PlaybackService.kt` — foreground `mediaPlayback` service + `MediaSession` (`Play/Pause/Prev/Next/Seek/Stop`)
- Data, Extractors & IPTV:
  - `app/src/main/java/app/veyra/player/data/model/MediaModels.kt` — `VideoItem`, `AudioItem`, `MediaFolder`, `AudioSortOrder`, `StreamProtocol`, `ChannelCategory`
  - `app/src/main/java/app/veyra/player/data/db/{Entities,Daos,VeyraDatabase}.kt` — Room v2 (`MIGRATION_1_2` adds `channels` & `custom_playlists`)
  - `app/src/main/java/app/veyra/player/data/prefs/UserPreferencesRepository.kt` — adds `showAudioTab`, `showChannelsTab`, `scanHiddenFolders`, `audioSortOrder`
  - `app/src/main/java/app/veyra/player/data/media/MediaLibraryRepository.kt` — `MediaStore.Video` + `MediaStore.Audio` + hidden/`.nomedia` filesystem walker
  - `app/src/main/java/app/veyra/player/data/youtube/YouTubeStreamExtractor.kt` — `NewPipeExtractor v0.27.1` + `OkHttpNewPipeDownloader`
  - `app/src/main/java/app/veyra/player/data/iptv/{M3uParser,ChannelsRepository}.kt` — `iptv-org` category playlists + custom M3U support + Room cache
  - `app/src/main/java/app/veyra/player/di/AppModule.kt`
- UI & Navigation:
  - `app/src/main/java/app/veyra/player/ui/theme/VeyraTheme.kt` — pure `#000000` OLED, `#12151A` / `#161A20` cards, crisp `#FFFFFF` active accents
  - `app/src/main/java/app/veyra/player/ui/components/VeyraLogo.kt` — `BitStreamLogoMark` Pixel Play canvas
  - `app/src/main/java/app/veyra/player/ui/MainActivity.kt` — launches `SettingsActivity`, requests `READ_MEDIA_VIDEO` + `READ_MEDIA_AUDIO` + `POST_NOTIFICATIONS`
  - `app/src/main/java/app/veyra/player/ui/library/{LibraryViewModel,LibraryScreen,AudioTab,ChannelsTab}.kt` — 5 dynamic pill tabs, Continue Watching card, video+audio folder counts/badges, Audio mini-player, Coil IPTV logos, nested `BackHandler`
  - `app/src/main/java/app/veyra/player/ui/settings/{SettingsActivity,SettingsScreen}.kt` — dedicated activity fixing system back-gesture exit bug, matching `setting.png`, includes Library & Tabs toggles + All Files Access prompt
  - `app/src/main/java/app/veyra/player/ui/player/{PlayerActivity,PlayerGestureOverlay,PlayerSheets}.kt` — floating top bar, quick pills, floating aspect-ratio card bar, rounded transport dock, `"Resolving stream…"` card, Settings menu item

## 3. Architecture Decisions & Tradeoffs
- Kept `applicationId = "app.veyra.player"` & keystore so v1.0.0 users upgrade in-place with Room DB intact (`MIGRATION_1_2`). All user-facing branding is **BitStream**.
- Chose `NewPipeExtractor v0.27.1` (pure Java 17) over `v0.27.2` (requires Kotlin 2.5 metadata incompatible with Kotlin 2.2.20). Live-verified against `Big Buck Bunny 60fps 4K` (`aqz-KE-bpKQ`): extracted 18 video-only streams (up to 2160p), 5 audio streams, and HLS manifest.
- Dedicated `SettingsActivity` guarantees Android predictive/edge back swipes pop cleanly back to whichever caller opened Settings (`MainActivity` or `PlayerActivity`).
- `desugar_jdk_libs_nio:2.1.5` enabled for `NewPipeExtractor` Java 11+ stdlib safety on API 26+.
- `minSdk = 26`, `compileSdk = 36`, `targetSdk = 35`, R8 + resource shrinking, `zipalign -c -P 16` verified.

## 4. Known Issues / Next Actionable Task
- Minor Compose deprecation warning: `LocalClipboardManager` in `LibraryScreen.kt` (can migrate to `LocalClipboard`).
- No connected ADB device/emulator available in this headless session for physical UI/gesture screenshots.
- Future enhancements: EPG program guide for Channels, equalizer/audio FX sheet, chapter markers, and A–B loop.

## 5. Latest Build & Release Info
- **Version**: `v1.1.0` (`versionCode = 11000`)
- **APKs**:
  - `BitStream-v1.1.0-arm64-v8a.apk`: `30,044,638` bytes (28.7 MB)
  - `BitStream-v1.1.0-armeabi-v7a.apk`: `27,725,406` bytes (26.4 MB)
- **Repository**: https://github.com/RayAashish/BitStream
- **Direct Download**: https://github.com/RayAashish/BitStream/releases/download/v1.1.0/BitStream-v1.1.0-arm64-v8a.apk
- **Release Commit**: pending push
