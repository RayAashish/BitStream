<div align="center">
  <img src="branding/bitstream-icon.svg" width="96" height="96" alt="BitStream Logo" />
  <h1>BitStream</h1>
  <p><strong>Video · Audio · Live Sports · Live TV · Radio — Dark OLED &amp; Light hybrid Android media player powered by libmpv, FFmpeg, NewPipeExtractor, ESPN public scoreboards, iptv-org &amp; Radio Browser.</strong></p>

  <p>
    <a href="https://github.com/RayAashish/BitStream/releases/download/v1.6.0/BitStream-v1.6.0-arm64-v8a.apk"><strong>Download APK (arm64-v8a · 29.1 MB)</strong></a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/BitStream/releases/download/v1.6.0/BitStream-v1.6.0-armeabi-v7a.apk">arm32 (26.9 MB)</a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/BitStream/releases/tag/v1.6.0">Release v1.6.0</a>
  </p>
</div>

---

## Direct Download (`v1.6.0`)

| Build | ABI | Size | Download |
| :--- | :--- | :--- | :--- |
| **Recommended** | `arm64-v8a` | 29.1 MB (`30,511,993` bytes) | [BitStream-v1.6.0-arm64-v8a.apk](https://github.com/RayAashish/BitStream/releases/download/v1.6.0/BitStream-v1.6.0-arm64-v8a.apk) |
| Legacy 32-bit | `armeabi-v7a` | 26.9 MB (`28,192,761` bytes) | [BitStream-v1.6.0-armeabi-v7a.apk](https://github.com/RayAashish/BitStream/releases/download/v1.6.0/BitStream-v1.6.0-armeabi-v7a.apk) |

- **Requirements**: Android 8.0+ (`minSdk 26`, `targetSdk 35`, 16 KB page-aligned native libraries)
- **Signing**: RSA-2048 SHA-256 (`95eb8d92380794cd403138925bf18a51d3b11c77619450565105a78db2c074bc`)

---

## What's New in `v1.6.0`
- **Black Screen, Sideways/Clipped Frame & Resume Fixes (`mpv-android #991`)**: Waits up to 1.5 s for valid `SurfaceView` dimensions before `loadfile`, pushes `android-surface-size` before `vo=gpu`, adds `addOnLayoutChangeListener` on `SurfaceView`, re-syncs viewport + aspect/zoom on `onSurfaceChanged` & `MPV_EVENT_VIDEO_RECONFIG` (with resize redraw seek), explicitly sets `video-rotate=0`, and restores `wasPlayingBeforePause` in `onResume()`.
- **Auto-Play Next Video**: Unified `playbackQueue` inside `VeyraPlayerEngine` for both videos and audio so finishing a video automatically advances to the next video in the folder/list (guarded against double-advance) and keeps `Prev`/`Next` in sync.
- **All Files Access Permission Prompt**: Every rename/delete action in the library now checks `FileManagerHelper.hasAllFilesAccess()` and opens a crisp 3D **Allow All Files Access** dialog straight to Android settings (`ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`), plus a live **All Files Access** row inside **Settings → Library & Tabs**.
- **Buy Me a Coffee ☕**: Added crisp white-framed **UPI / PhonePe** and **PayPal** QR support cards at the bottom of Settings (tap to enlarge into a full-width 3D scanner modal).

---

## Highlights from `v1.5.0`
- **Folder Multi-Select & Manipulation**: Long-press any folder (or tap **Select** in its 3D `⋮` menu) in both list and grid views to select one or multiple folders for **Share** (files inside), single-folder **Rename**, and bulk **Move to Recycle Bin** (moves media safely to `.bitstream_trash` and removes empty directories).
- **`NEW` Highlighting on Folders & Files**: Videos with no plays yet—and any folder containing even a single new video—display a crisp `NEW` badge and distinct background (`#FAC5B4` in Light Mode, greyish `#282E3A` in Dark Mode). Opening a video immediately marks it clicked in Room so both the file and its parent folder revert to normal theme styling as soon as no new videos remain.
- **Play/Pause Button Sync Fix**: Fixed a state-transition bug where `isPlaying` could stay out of sync if `mpv` did not emit a `pause` property-change event on file start; `loadResolvedMedia()`, `MPV_EVENT_FILE_LOADED`, `MPV_EVENT_PLAYBACK_RESTART`, `togglePlayPause()`, `pause()`, `resume()`, and `time-pos` now stay strictly synchronized with `mpv.getPropertyBoolean("pause")`.

---

## Highlights from `v1.4.0`
- **3D Sculpted Mini-Windows, Menus, Dialogs & Cards**: Upgraded sorting popups, video/audio/folder overflow menus, top bar Settings/Recycle Bin menu, Player overflow menu, Rename/Add/Delete/Orientation/Language/Empty Bin dialogs, and Settings cards to tactile beveled 3D (`BitStream3D.kt`) with gradient sheen, specular rims, bevel lips, drop shadows, and press-dip feedback in both Dark OLED and Light modes.
- **MX-Style Multi-Select**: Long-press any video or audio item (or tap **Select** in its 3D `⋮` menu) across **Folders**, **Videos**, and **Audio** to select multiple files with `#FF9933` checkmarks, top `N selected` / `All` bar, and bottom 3D action bar (**Share** via `ACTION_SEND_MULTIPLE`, **Watched/Unwatch**, single-item **Rename**, and bulk **Move to Recycle Bin**).
- **Full Light Mode in Player**: Player floating chrome (top bar, quick pills, headphones toggle, aspect ratio bar, seekbar/transport dock, 3D controls, overflow menu, sheets, orientation dialog, and gesture HUD) now follows Dark OLED / Light / System themes while preserving the cinema-black video canvas and keeping Dark Mode untouched.
- **Thumbnail Badge Contrast Fix**: Fixed Light Mode resolution (`720p`/`1080p`) and duration (`01:16`) badge text contrast on dark thumbnail scrims.

---

## Highlights from `v1.3.0`
- **Critical Audio Leak Fix**: Eliminated lingering background sound after exiting videos via `sessionGeneration` teardown (`pause`, `mute`, `stop`, `playlist-clear`, `PlaybackService.stop()`) and strict `onStop()` enforcement when Background Audio is OFF or on live TV/Sports broadcasts.
- **Critical Black-Screen Fix**: Tracked native `Surface` identity inside `VeyraPlayerEngine` so dying Activities never detach the active Activity's `SurfaceView` or overwrite `libmpv`'s `GlobalRef` surface pointer; video playback waits briefly for `SurfaceView` attachment before `loadfile` and reasserts `vo=gpu` + `vid=auto`.
- **Faster Live Streaming & Startup**: Low-latency FFmpeg/mpv cache tuning (`cache-pause-initial=no`, `probesize`, `analyzeduration`, `reconnect=1`, `stream-buffer-size=512KiB`), tighter OkHttp timeouts, and off-main-thread `YouTubeStreamExtractor.warmup()`.
- **Live Sports Tab (`Sports`)**: Legal, zero-API-key sports hub featuring **live ESPN public scoreboards** (Premier League, UCL, La Liga, NBA, International Cricket) + categorized `iptv-org` sports channels (`All`, `Cricket`, `Football`, `Basketball`, `Tennis`, `Motorsport`, `Combat`) + custom stream/M3U adder.
- **Safe Defaults OFF**: Background Audio, Live TV Channels, Live Radio, and Live Sports default to **OFF** on fresh installs and one-time upgrade (`SCHEMA_VERSION = 13000`); enable any of them in **Settings → Library & Tabs** / **Playback & Gestures**.
- **Light Mode + Dark OLED + System**: Full dynamic theme system with matching status/navigation bar contrast while keeping the cinema player pure dark.
- **New BitStream Logo**: Solid white rounded squircle with the orange-coral pixel **B + Play** mark across launcher adaptive icon, monochrome icon, and app bar.
- **Slim `#FF9933` Progress & Seek Bar**: Replaced the oversized Material3 vertical slider thumb with a sleek uniform `4dp` (`6dp` dragging) `#FF9933` seekbar with buffered segment and circular thumb, plus matching `#FF9933` progress bars across Continue Watching, video thumbnails, Recently Played, and the mini-player.
- **3D Tactile Transport Controls**: Sculpted gradient sheen, top specular highlight rim, bottom bevel lip, shadow depth, and spring press-dip on `Prev`, `-10s`, `Play/Pause`, `+10s`, `Next`, `Lock`, and `Fit` controls.
- **Folder Sorting & Grid/List Fixes**: Fixed sorting inside folders (both videos and audio via labeled `Sort` dropdown menu), fixed grid/list toggle inside folders using responsive adaptive columns, and added grid/list toggle on the main **Folders** page.
- **Advanced Swipe Gestures**:
  - **Mini-player**: Slide **down** to stop & remove/dismiss playback, slide **up** to open full player, swipe **left/right** to skip queued tracks.
  - **Player**: Swipe **down** from top band to minimize/exit, **two-finger quick tap** to play/pause, plus edge brightness/volume, horizontal scrub seek, pinch-to-zoom/pan, subtitle resize/move/line-jump, double-tap seek, and long-press `2.0×` boost.

---

## Build Instructions

```bash
git clone https://github.com/RayAashish/BitStream.git
cd BitStream
./gradlew assembleRelease
```

APKs are generated in `app/build/outputs/apk/release/`.

---

## License

Licensed under **GNU GPL-3.0-or-later** — see [LICENSE](LICENSE). Bundles `dev.jdtech.mpv:libmpv` (`mpv 0.41.0`, `FFmpeg 8.1`, `libplacebo 7.360.1`, `libass 0.17.4`, `dav1d 1.5.3`, `mbedtls 3.6.6`), `NewPipeExtractor v0.27.1`, `jcifs-ng 2.1.10`, and consumes public ESPN scoreboards, `iptv-org/iptv`, & Radio Browser API directories.
