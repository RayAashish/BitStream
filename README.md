<div align="center">
  <img src="branding/bitstream-icon.svg" width="96" height="96" alt="BitStream Logo" />
  <h1>BitStream</h1>
  <p><strong>Video · Audio · Live TV — OLED hybrid Android media player powered by libmpv, FFmpeg, NewPipeExtractor &amp; iptv-org.</strong></p>

  <p>
    <a href="https://github.com/RayAashish/BitStream/releases/download/v1.1.0/BitStream-v1.1.0-arm64-v8a.apk"><strong>Download APK (arm64-v8a · 28.7 MB)</strong></a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/BitStream/releases/download/v1.1.0/BitStream-v1.1.0-armeabi-v7a.apk">arm32 (26.4 MB)</a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/BitStream/releases/tag/v1.1.0">Release v1.1.0</a>
  </p>
</div>

---

## Direct Download (`v1.1.0`)

| Build | ABI | Size | Download |
| :--- | :--- | :--- | :--- |
| **Recommended** | `arm64-v8a` | 28.7 MB (`30,044,638` bytes) | [BitStream-v1.1.0-arm64-v8a.apk](https://github.com/RayAashish/BitStream/releases/download/v1.1.0/BitStream-v1.1.0-arm64-v8a.apk) |
| Legacy 32-bit | `armeabi-v7a` | 26.4 MB (`27,725,406` bytes) | [BitStream-v1.1.0-armeabi-v7a.apk](https://github.com/RayAashish/BitStream/releases/download/v1.1.0/BitStream-v1.1.0-armeabi-v7a.apk) |

- **Requirements**: Android 8.0+ (`minSdk 26`, `targetSdk 35`, 16 KB page-aligned native libraries)
- **Signing**: RSA-2048 SHA-256 (`95eb8d92380794cd403138925bf18a51d3b11c77619450565105a78db2c074bc`)

---

## What's New in `v1.1.0`
- **Rebrand & Pixel Play Identity**: Renamed from Veyra to **BitStream** with the Pixel Play adaptive vector icon, pure `#000000` OLED canvas, `#12151A` / `#161A20` hairline cards, and high-contrast solid white active pills matching the official mockups.
- **Full Audio Player (`Audio` Tab)**: `MediaStore.Audio` indexing (`.mp3`, `.m4a`, `.flac`, `.wav`, `.ogg`, `.opus`, `.aac`), `Play all` & `Shuffle`, sort by Recent/Name/Duration, persistent bottom mini-player bar, and foreground `MediaSession` controls (`Play/Pause/Prev/Next/Seek`) even with screen off.
- **Fixed YouTube Link Playback**: Integrated `NewPipeExtractor v0.27.1` to resolve `youtube.com/watch`, `youtu.be`, `shorts`, and `live` URLs into direct DASH/HLS streams (injecting separate DASH audio via mpv `audio-add`), with a `"Resolving stream…"` loading card and clear errors for age-restricted/geo-blocked/private links.
- **Free Live TV & Sports (`Channels` Tab)**: Powered by public zero-API-key `iptv-org/iptv` playlists (`Sports`, `News`, `Movies`, `Music`, `Entertainment`), fast M3U parser, Room cache, Coil channel logos, search, category pills, and custom M3U playlist URL support.
- **Library & Tab Toggles + Hidden Folder Scanner**: Settings toggles to show/hide **Audio** and **Channels** tabs (skipping indexing/fetching when off), plus MX Player-style **Scan hidden folders & `.nomedia`** (with optional Android 11+ All Files Access prompt).
- **Critical Back-Gesture Fix**: Dedicated `SettingsActivity` + nested `BackHandler` guards ensure system back swipes from Settings always return cleanly to **Home** or **Player** (never exiting the app).

---

## Core Features
- **Zero-copy `SurfaceView` + `libmpv`**: `vo=gpu`, `gpu-context=android`, `HW` (`mediacodec`), `HW+` (`mediacodec-copy`), `SW` (`FFmpeg 8.1` + `dav1d 1.5.3`) with auto `HW → HW+ → SW` fallback.
- **Floating Player Controls**: Top bar, quick action pills (`Audio` | `Subs` | `1.0×` | `PiP` | Headphones/BG), floating aspect-ratio bar (`Fit` | `Stretch` | `Fill` | `16:9` | `4:3`), and rounded seek/transport dock.
- **MX-Style Gestures** (`systemGestureExclusionRects` protected): Brightness (left), 0–200% softvol volume boost (right), fine scrub seek, double-tap seek, GPU pinch-to-zoom/pan, subtitle resize/reposition/line-jump (`sub-seek ±1`), long-press `2.0×` speed boost, and lock mode.
- **Subtitles & Streams**: `libass 0.17.4` ASS/SSA, dual subtitles (`secondary-sid`), external SAF loader, HTTP/HTTPS, HLS, DASH, RTSP, WebDAV, SMBv2/v3 (`jcifs-ng` loopback HTTP 206 proxy), YouTube, and IPTV.
- **Persistence**: Room v2 (`MIGRATION_1_2`) + DataStore Preferences.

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

Licensed under **GNU GPL-3.0-or-later** — see [LICENSE](LICENSE). Bundles `dev.jdtech.mpv:libmpv` (`mpv 0.41.0`, `FFmpeg 8.1`, `libplacebo 7.360.1`, `libass 0.17.4`, `dav1d 1.5.3`, `mbedtls 3.6.6`), `NewPipeExtractor v0.27.1`, `jcifs-ng 2.1.10`, and consumes public `iptv-org/iptv` M3U playlists.
