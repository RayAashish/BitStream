<div align="center">
  <img src="branding/bitstream-icon.svg" width="96" height="96" alt="BitStream Logo" />
  <h1>BitStream</h1>
  <p><strong>Video · Audio · Live TV · Radio — OLED hybrid Android media player powered by libmpv, FFmpeg, NewPipeExtractor, iptv-org &amp; Radio Browser.</strong></p>

  <p>
    <a href="https://github.com/RayAashish/BitStream/releases/download/v1.2.0/BitStream-v1.2.0-arm64-v8a.apk"><strong>Download APK (arm64-v8a · 28.7 MB)</strong></a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/BitStream/releases/download/v1.2.0/BitStream-v1.2.0-armeabi-v7a.apk">arm32 (26.5 MB)</a>
    &nbsp;·&nbsp;
    <a href="https://github.com/RayAashish/BitStream/releases/tag/v1.2.0">Release v1.2.0</a>
  </p>
</div>

---

## Direct Download (`v1.2.0`)

| Build | ABI | Size | Download |
| :--- | :--- | :--- | :--- |
| **Recommended** | `arm64-v8a` | 28.7 MB (`30,093,994` bytes) | [BitStream-v1.2.0-arm64-v8a.apk](https://github.com/RayAashish/BitStream/releases/download/v1.2.0/BitStream-v1.2.0-arm64-v8a.apk) |
| Legacy 32-bit | `armeabi-v7a` | 26.5 MB (`27,774,762` bytes) | [BitStream-v1.2.0-armeabi-v7a.apk](https://github.com/RayAashish/BitStream/releases/download/v1.2.0/BitStream-v1.2.0-armeabi-v7a.apk) |

- **Requirements**: Android 8.0+ (`minSdk 26`, `targetSdk 35`, 16 KB page-aligned native libraries)
- **Signing**: RSA-2048 SHA-256 (`95eb8d92380794cd403138925bf18a51d3b11c77619450565105a78db2c074bc`)

---

## What's New in `v1.2.0`
- **Strict Single-Session Audio Isolation**: Atomic `sessionGeneration` coordinator stops and releases the previous source before loading any new item—zero overlapping audio across Live TV, Radio, Video, Audio, and Streams. Backing out stops playback immediately when Background Audio is OFF (or on Live TV), and shows a **global persistent floating mini-player bar with a Close `✕` button** when Background Audio is ON.
- **Audio Track Tap → Full Player**: Tapping any audio track opens the full BitStream Player screen with artwork, seek bar, play/pause, and queue prev/next controls.
- **YouTube Playback Fix (HLS-First)**: Prioritizes adaptive `HLS` master playlists (`1080p60 H.264 + AAC`, zero `audio-add` race), adds matching Chrome `User-Agent` & `Referer` headers to `mpv`, URL normalization for shared text, `Piped` API fallback, and full R8 keep rules for Rhino / `javax.script`.
- **Player Polish & Inverted Logo**: Crisp solid-white (`#FFFFFF`) background with dark obsidian Pixel Play mark, aspect-ratio bar hidden by default (opens on `Fit` tap, auto-collapses on selection), extra portrait bottom elevation (`navigationBarsPadding() + 20dp`), and crossed-out icons for muted Audio & disabled Background Audio.
- **MX-Style Screen Orientation Controls**: `Auto rotation`, `Video orientation`, `Portrait`, `Landscape`, `Reverse portrait`, `Reverse landscape`, and `System default` (in Settings and Player overflow menu).
- **Editable Files/Folders + Recycle Bin**: Rename, Share (`FileProvider`), and Soft-Delete to `.bitstream_trash` with dedicated **Recycle Bin** screen (`Restore`, `Delete Permanently`, `Empty`).
- **Recently Played (Last 10)**: Dedicated `Recent` tab showing the exact last 10 played videos, audio tracks, streams, TV channels, and radio stations.
- **Auto Local Audio Language (VLC-Style)**: Picks matching audio tracks from device `TimeZone`/`Locale` (`Asia/Kolkata` → Hindi/Tamil/Telugu/etc., `Asia/Kathmandu` → Nepali/Hindi/English) with manual override in Settings.
- **Live Radio (`Radio` Tab + Toggle)**: Zero-API-key Radio Browser API directory (`All`, `India`, `Nepal`, `News`, `Music`, `Lo-fi`, `Sports`) with Room caching, Coil station logos, and `Show Radio tab` toggle in Settings.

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

Licensed under **GNU GPL-3.0-or-later** — see [LICENSE](LICENSE). Bundles `dev.jdtech.mpv:libmpv` (`mpv 0.41.0`, `FFmpeg 8.1`, `libplacebo 7.360.1`, `libass 0.17.4`, `dav1d 1.5.3`, `mbedtls 3.6.6`), `NewPipeExtractor v0.27.1`, `jcifs-ng 2.1.10`, and consumes public `iptv-org/iptv` & Radio Browser API directories.
