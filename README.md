<div align="center">
  <img src="branding/veyra-icon.svg" width="96" height="96" alt="Veyra Logo" />
  <h1>VEYRA</h1>
  <p><strong>Next-gen hybrid Android media player fusing MX Player Pro ergonomics with VLC/libmpv universal decoding.</strong></p>

  <p>
    <a href="https://github.com/RayAashish/veyra/releases/download/v1.0.0/Veyra-v1.0.0-arm64-v8a.apk"><strong>Download APK (arm64-v8a · 27.3 MB)</strong></a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/veyra/releases/download/v1.0.0/Veyra-v1.0.0-armeabi-v7a.apk">arm32 (25.1 MB)</a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/veyra/releases/tag/v1.0.0">Release v1.0.0</a>
  </p>
</div>

---

## Direct Download

| Build | ABI | Size | Download |
| :--- | :--- | :--- | :--- |
| **Recommended** | `arm64-v8a` | 27.3 MB (`28,602,211` bytes) | [Veyra-v1.0.0-arm64-v8a.apk](https://github.com/RayAashish/veyra/releases/download/v1.0.0/Veyra-v1.0.0-arm64-v8a.apk) |
| Legacy 32-bit | `armeabi-v7a` | 25.1 MB (`26,282,979` bytes) | [Veyra-v1.0.0-armeabi-v7a.apk](https://github.com/RayAashish/veyra/releases/download/v1.0.0/Veyra-v1.0.0-armeabi-v7a.apk) |

- **Requirements**: Android 8.0+ (`minSdk 26`, `targetSdk 35`, 16 KB page-aligned native libraries)
- **Signing**: RSA-2048 SHA-256 (`95eb8d92380794cd403138925bf18a51d3b11c77619450565105a78db2c074bc`)

---

## Features

### Decoding Power (`libmpv` + `FFmpeg` + `libass` + `dav1d`)
- **Zero-copy SurfaceView rendering** (`vo=gpu`, `gpu-context=android`) — never `TextureView` — for fluid 4K/8K, HDR10 (`libplacebo` tone-mapping), and 60fps+ playback.
- **Instant HW / HW+ / SW Decoder Toggle**:
  - `HW`: `mediacodec` zero-copy straight to surface.
  - `HW+`: `mediacodec-copy` hardware decode into system memory for full filter & `libass` compatibility.
  - `SW`: Multi-threaded `FFmpeg 8.1` + `dav1d 1.5.3` software decoding.
- **Automatic Fallback**: Recovers gracefully (`HW → HW+ → SW`) if MediaCodec rejects a codec or profile.
- **Universal Containers & Codecs**: MKV, MP4, AVI, FLV, RMVB, WebM, TS, M2TS, MOV, WMV; AC3, E-AC3, DTS, TrueHD, FLAC, Opus, Vorbis, AAC, ALAC; AV1 (`dav1d`), HEVC, H.264, VP9.
- **Styled & Dual Subtitles**: Full `libass 0.17.4` ASS/SSA styling, SRT, VTT, PGS, VobSub, simultaneous dual subtitles (`secondary-sid`), external subtitle loading via SAF, sync delay, scale, and vertical positioning.
- **Network Streams**: HTTP/HTTPS, HLS (`.m3u8`), DASH (`.mpd`), RTSP, RTMP, WebDAV (`dav://`/`davs://`), and **SMBv2/v3** (`smb://` via localhost-only HTTP 206 range-seeking `jcifs-ng` proxy).
- **Audio Controls**: Playback speed `0.25×–4.0×` with pitch correction (`audio-pitch-correction=yes`), audio track switching, sync delay, and **software volume boost up to 200%**.

### MX-Style Fluid UX & Gestures
- **Pure OLED Dark Identity**: `#000000` canvas, `#38E1FF` electric cyan accent, `#FFB84D` HDR/boost indicators, tabular numerals (`tnum`) to eliminate timer jitter.
- **Multi-Touch Gestures** (with explicit `systemGestureExclusionRects` so edge swipes never conflict with system back gestures):
  - **Left vertical swipe**: Brightness (`0%–100%`) with vertical HUD meter.
  - **Right vertical swipe**: Volume (`0%–200%`, turning amber above 100%).
  - **Horizontal swipe**: Fine scrubbing seek with time-delta preview.
  - **Double-tap left / center / right**: `-step` / Play-Pause / `+step` (customizable 5s/10s/15s/30s).
  - **Pinch-to-zoom & pan**: GPU-side video scaling (`0.5×–4.0×`) keeping subtitles razor-sharp.
  - **Subtitle zone gestures (bottom 26%)**: Pinch to resize, drag vertically to reposition, horizontal swipe to jump previous/next subtitle line (`sub-seek ±1`).
  - **Long-press**: Temporary `2.0×` speed boost.
- **Lock Mode**: Blocks accidental touches with a single floating Unlock pill.
- **Aspect Ratio Toggle**: `Fit`, `Crop`, `Stretch`, `16:9`, `4:3`, `21:9`, `100%`.
- **Picture-in-Picture (PiP)**: Aspect-aware `Rational` window with rewind, play/pause, and forward `RemoteAction`s (auto-enter on Android 12+).
- **Background Audio Service**: Foreground `mediaPlayback` service with `MediaSession`, `AudioFocus` (pauses on calls/loss), and headphone-disconnect auto-pause.

### Folder Library & Persistence
- Folder-based & All Videos views (List + 2-column Grid toggle), search, sort orders, pull-to-refresh (`MediaStore` + `WorkManager`).
- Async LRU thumbnails, duration badges, resolution tags (`8K`, `4K`, `2K`, `1080p`, `720p`), `NEW` indicators, and hairline cyan resume bars.
- **Room Database**: Millisecond resume positions, watch history, per-video decoder mode, track selections, audio/subtitle delays, subtitle scale/pos, speed, aspect ratio, zoom, and pan.
- **DataStore Preferences**: Global defaults for decoder, fallback, seek step, volume boost, background audio, subtitles, brightness memory, and OLED mode.

---

## Architecture

| Layer | Stack |
| :--- | :--- |
| UI & Navigation | Kotlin `2.2.20` · Jetpack Compose · Material 3 (`1.3.1`) · Edge-to-edge |
| Video Output | `AndroidView` → `SurfaceView` (zero-copy) + `systemGestureExclusionRects` |
| Native Engine | `dev.jdtech.mpv:libmpv:1.0.0` (`mpv 0.41.0`, `FFmpeg 8.1`, `libplacebo 7.360.1`, `libass 0.17.4`, `dav1d 1.5.3`, `mbedtls 3.6.6`) |
| SMB Proxy | `jcifs-ng 2.1.10` localhost `127.0.0.1` HTTP/1.1 206 Partial Content loopback server |
| Persistence | Room `2.8.5` (KSP `2.2.20-2.0.4`) + DataStore Preferences `1.1.2` |
| Indexing & DI | Coroutines/Flow `1.10.2` · WorkManager `2.10.0` · Koin `4.1.1` |

---

## Build Instructions

Prerequisites: JDK 17/21, Android SDK (`android-36`, `build-tools 36.1.0`).

```bash
git clone https://github.com/RayAashish/veyra.git
cd veyra

# Optional: configure release signing via keystore.properties (gitignored)
# storeFile=signing/veyra-release.jks
# storePassword=...
# keyAlias=veyra
# keyPassword=...

./gradlew assembleRelease
```

Output APKs are written to `app/build/outputs/apk/release/`:
- `app-arm64-v8a-release.apk`
- `app-armeabi-v7a-release.apk`

---

## License

Veyra is licensed under the **GNU General Public License v3.0 or later (GPL-3.0-or-later)** — see [LICENSE](LICENSE). This is required due to bundled GPL-3.0 `FFmpeg` and `libmpv` native binaries provided via [`dev.jdtech.mpv:libmpv`](https://github.com/jarnedemeulemeester/libmpv-android).
