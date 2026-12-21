# BitStream — PROJECT_PHASE.md

> **Read this file first before inspecting source files on any future session or update.**

## 1. Current Status & Active Milestone
- **v1.0.0** — Completed (`6efbf0a`)
- **v1.1.0** — Completed (`47855c2`)
- **v1.2.0** (Audio isolation, full-player audio tap, YouTube HLS-first + Piped fallback, inverted white logo, hidden aspect bar + portrait lift, muted/BG crossed icons, MX orientation modes, File Manager + Recycle Bin, Recently Played 10, VLC auto audio language, Live Radio tab) — Built & Verified, Publishing Release

## 2. File Map & Key Entry Points
- Build / Config / Branding:
  - `app/build.gradle.kts` (`versionName = "1.2.0"`, `versionCode = 12000`), `app/proguard-rules.pro` (full `org.mozilla.**` & `javax.script.**` keeps)
  - `app/src/main/AndroidManifest.xml` (`FileProvider`, `RecycleBinActivity`, `WRITE_EXTERNAL_STORAGE` ≤29), `app/src/main/res/xml/file_paths.xml`
  - `branding/bitstream-icon.svg`, `app/src/main/res/drawable/ic_launcher_{background,foreground}.xml` (inverted `#FFFFFF` bg + `#0B0E14`→slate Pixel Play mark)
- Core Playback Engine:
  - `app/src/main/java/app/veyra/player/engine/EngineTypes.kt` (`isMuted`, `mediaType`, `artworkUrl`, `QueueEntry`)
  - `app/src/main/java/app/veyra/player/engine/VeyraPlayerEngine.kt` (`sessionGeneration` isolation lock, forced `stop` before load, per-source `user-agent`/`referrer`, auto audio language, recent-10 logging)
  - `app/src/main/java/app/veyra/player/engine/PlaybackService.kt` (foreground `MediaSession` service)
- Data, Helpers & APIs:
  - `app/src/main/java/app/veyra/player/data/model/MediaModels.kt` (`ScreenOrientationMode`, `RadioFilter`, `MediaItemType`)
  - `app/src/main/java/app/veyra/player/data/db/{Entities,Daos,VeyraDatabase}.kt` (Room v3, `MIGRATION_2_3` adds `radio_stations`, `recycle_bin`, `playback_records.{mediaType,subtitle,isLive}`, `LIMIT 10`)
  - `app/src/main/java/app/veyra/player/data/prefs/UserPreferencesRepository.kt` (`showRadioTab`, `playerOrientationMode`, `preferredAudioLanguage`)
  - `app/src/main/java/app/veyra/player/data/media/AudioLanguageResolver.kt` (TimeZone/Locale → ISO-639 auto audio selector)
  - `app/src/main/java/app/veyra/player/data/media/FileManagerHelper.kt` (Rename, `FileProvider` Share, soft-delete to `.bitstream_trash`, Restore, Delete Permanently, Empty)
  - `app/src/main/java/app/veyra/player/data/radio/RadioRepository.kt` (Radio Browser API `de1`/`nl1`/`fr1` mirrors + Room cache)
  - `app/src/main/java/app/veyra/player/data/youtube/YouTubeStreamExtractor.kt` (URL normalizer, HLS-first `NewPipeExtractor v0.27.1` → muxed → DASH ≤1080p → Piped fallback)
  - `app/src/main/java/app/veyra/player/data/iptv/{M3uParser,ChannelsRepository}.kt`
- UI & Navigation:
  - `app/src/main/java/app/veyra/player/ui/components/VeyraLogo.kt` (inverted white Pixel Play mark)
  - `app/src/main/java/app/veyra/player/ui/library/{LibraryViewModel,LibraryScreen,AudioTab,ChannelsTab,RadioTab}.kt` (7 dynamic pill tabs, global `FloatingMiniPlayerBar` with `✕` close, long-press/overflow Rename/Share/Trash, `Recent` last-10 tab)
  - `app/src/main/java/app/veyra/player/ui/trash/RecycleBinActivity.kt` (back-gesture safe Restore/Delete/Empty)
  - `app/src/main/java/app/veyra/player/ui/settings/{SettingsActivity,SettingsScreen}.kt` (Orientation modal, Audio Language modal, `Show Radio tab`, Recycle Bin link)
  - `app/src/main/java/app/veyra/player/ui/player/{PlayerActivity,PlayerSheets,PlayerGestureOverlay}.kt` (strict back isolation, aspect bar hidden by default + auto-collapse, portrait bottom lift, muted/crossed-out Headphones icons, orientation modes, artwork audio player, Mute button)

## 3. Architecture Decisions & Tradeoffs
- YouTube fix root cause: `v1.1.0` prioritized 4K/VP9 `videoOnly` + async `audio-add` and didn't pass Chrome `User-Agent`/`Referer` into `mpv`, while live diagnostics showed `NewPipeExtractor v0.27.1` returns HTTP 200 adaptive `HLS` master playlists (`1920x1080p60 avc1 + mp4a`) directly. Switching to HLS-first + matching headers + Piped fallback + full Rhino keeps resolves playback reliably.
- Single global `VeyraPlayerEngine` with `sessionGeneration` atomic counter prevents overlapping audio & stale async callbacks; `onBack`/`onDestroy` strictly stop Live TV or when Background Audio is OFF.
- Same `applicationId = "app.veyra.player"` & RSA-2048 cert (`95eb8d92...`) with `MIGRATION_1_2` & `MIGRATION_2_3` for seamless in-place upgrades.

## 4. Known Issues / Next Actionable Task
- Minor Compose deprecation warning: `LocalClipboardManager` in `LibraryScreen.kt`.
- No connected ADB device/emulator attached in this session for physical screenshot capture.
- Next ideas: audio equalizer/FX, EPG guide, chapter markers, A–B loop.

## 5. Latest Build & Release Info
- **Version**: `v1.2.0` (`versionCode = 12000`)
- **APKs**:
  - `BitStream-v1.2.0-arm64-v8a.apk`: `30,093,994` bytes (28.7 MB)
  - `BitStream-v1.2.0-armeabi-v7a.apk`: `27,774,762` bytes (26.5 MB)
- **Repository**: https://github.com/RayAashish/BitStream
- **Direct Download**: https://github.com/RayAashish/BitStream/releases/download/v1.2.0/BitStream-v1.2.0-arm64-v8a.apk
- **Release Commit**: pending push
