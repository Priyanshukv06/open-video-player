# Research: what already exists

Checked 30 Nov 2026. Stars and dates come from the GitHub API, library versions and sizes from Maven Central and Google Maven. App features are paraphrased from the Play Store listings.

## 1. The two apps we want to replace

**MX Player** (now Amazon MX Player, `com.mxtech.videoplayer.ad`), [Play listing](https://play.google.com/store/apps/details?id=com.mxtech.videoplayer.ad)

- Decoding: multi-core software decoding, HW and HW+ decoder modes\*, up to 8K.
- Gestures: volume, brightness, seek, speed, zoom and pan, jump by subtitle line, move and resize subtitles.
- Floating window and picture-in-picture; customisable UI and controls.
- Subtitles: SRT, SSA/ASS, VobSub (.sub/.idx), TXT, WebVTT, SAMI, MicroDVD, SubViewer 2.0, DVD/DVB, MPL2, Teletext; online subtitle search\*.
- Audio: equalizer, bass boost, Bluetooth A/V delay, music player.
- Also: night mode, kids lock\*, video cutter, MP3 converter, SMB (v2) network playback.
- Bloat we drop: OTT streaming, micro-dramas, ads, MX Share, voice search.

\* Long-standing MX features that the current listing doesn't name.

**XPlayer** ("Video Player All Format" by InShot, `video.player.videoplayer`), [Play listing](https://play.google.com/store/apps/details?id=video.player.videoplayer)

- Formats: MKV, MP4, M4V, AVI, MOV, 3GP, FLV, WMV, RMVB, TS; 4K; hardware acceleration.
- Private folder; Chromecast; subtitle downloader.
- Pop-up window, split screen, background play.
- Night mode, quick mute, speed 0.25x to 8x.
- Finds every video on the phone and SD card; manage and share files.
- Swipe controls, auto-rotate, aspect ratio, screen lock; equalizer and music playback.
- Bloat we drop: website video downloader, ads.

## 2. Open-source players

| Project | Engine | UI stack | Licence | Stars / last push | What we take |
|---|---|---|---|---|---|
| [Next Player](https://github.com/anilbeesetti/nextplayer) | Media3 + NextLib (FFmpeg) | Kotlin, Compose, Material 3, Koin, Room | GPL-3.0 | 4.8k / Nov 2026 | **Base app.** Module layout, library (folder/tree/file views, search, thumbnails, history, playlists), runtime HW/SW decoder switch, SMB/FTP/SFTP/WebDAV, PiP, background play, Android TV, MX Player-compatible intents |
| [NextLib](https://github.com/anilbeesetti/nextlib) | FFmpeg for Media3 | library | GPL-3.0 | 173 / Nov 2026 | Software decoders (H.264, HEVC, VP8, VP9, AV1 via dav1d; AC-3, E-AC-3, DTS, TrueHD and more), libass for ASS/SSA, PGS/VobSub/DVB subtitles, FFmpeg thumbnails and media info |
| [mpvEx](https://github.com/marlboro-advance/mpvEx) | libmpv | Compose, Material 3 Expressive, Koin, Room | Apache-2.0 | 2.8k / Oct 2026 | **mpv engine code.** HW/HW+/SW switch, Lua scripts and mpv config, external audio, MediaInfo screen, adjustable double-tap seek, signed per-ABI release workflow |
| [mpvKt](https://github.com/abdallahmehiz/mpvKt) | libmpv | Compose | Apache-2.0 | 1.3k / Nov 2026 | Sleep timer, speed presets, playback history, smooth PiP (mpvEx is a fork of it) |
| [mpv-android](https://github.com/mpv-android/mpv-android) | libmpv | Kotlin, Views | MIT | 3.7k / Nov 2026 | Reference JNI layer (`MPVLib`, `BaseMPVView`), native build scripts, dual subtitles |
| [Just Player](https://github.com/moneytoo/Player) | Media3 + FFmpeg audio | Kotlin, Views | Unlicense (public domain) | 2.8k / Nov 2026 | Bluetooth A/V sync, frame-rate matching and tunneling on TV, Dolby Vision profile 7 fallback, volume boost, touch lock, post-playback actions. Public domain, so we can copy freely |
| [VLC for Android](https://github.com/videolan/vlc-android) | libVLC | Kotlin, Views | GPL-2.0+ (libVLC LGPL-2.1) | 4.2k / Nov 2026 | Reference code: OpenSubtitles download with quota handling, popup player, A-B repeat, equalizer presets, sleep timer, bookmarks, Chromecast renderer |
| [Nova Video Player](https://github.com/nova-video-player/aos-AVP) | own FFmpeg engine | Java, Views | Apache-2.0 | 4.9k / Nov 2026 | Ideas: TMDb posters and metadata, Trakt sync, UPnP browsing |
| [Findroid](https://github.com/jarnedemeulemeester/findroid) | Media3 + mpv | Compose | GPL-3.0 | 4.3k / Nov 2026 | Shows one app offering both engines; publishes a libmpv AAR |
| [FlowVid](https://github.com/flow-vid) | Media3 + mpv | n/a | MIT build recipes | small, 2026 | Same dual-engine idea: Media3 for HDR and Dolby Vision, mpv for the rest, chosen automatically with a manual override |

## 3. Building blocks

| Library | Purpose | Licence | Version / size |
|---|---|---|---|
| [Media3 (ExoPlayer)](https://github.com/androidx/media) | main engine, MediaSession, PiP, Transformer | Apache-2.0 | 1.11.1 stable (1.12.0-rc01 out) |
| NextLib `io.github.anilbeesetti:nextlib-media3ext` | FFmpeg and libass for Media3 | GPL-3.0 | 1.11.1-0.19.0; AAR 23.7 MB (all ABIs) |
| libmpv `io.github.marlboro-advance:mpv-android` | mpv engine (used by mpvEx) | LGPL-2.1+ | 1.0.0; AAR 65.4 MB |
| libmpv `dev.jdtech.mpv:libmpv` | mpv engine (used by Findroid) | GPL-3.0+ | 1.1.0; AAR 49.2 MB |
| libVLC `org.videolan.android:libvlc-all` | VLC engine | LGPL-2.1 | 3.7.8 stable, 4.0.0-eap29; AAR 88.3 MB |
| smbj, sshj, sardine-android | SMB 2/3, SFTP, WebDAV (Next Player uses them) | Apache-2.0 | |
| [libass](https://github.com/libass/libass) | ASS/SSA rendering, inside NextLib and mpv | ISC | |
| [chromecast-java-api-v2](https://github.com/vitalidze/chromecast-java-api-v2) | open Chromecast protocol client | Apache-2.0 | last push Sep 2024 |
| OpenSubtitles.com REST API | subtitle search and download | free API key | 5 downloads a day without login, 20 with a free account ([source](https://opensubtitles.tawk.help/article/about-the-api)) |

Dead ends:

- **FFmpegKit**, which many apps used for converting, was retired in January 2025 and its binaries were pulled from Maven Central ([repo](https://github.com/arthenica/ffmpeg-kit)). We use Media3 Transformer for trimming and audio extraction.
- **jUPnP**, the usual Java UPnP/DLNA library, is CDDL-1.0 ([licence](https://github.com/jupnp/jupnp)), which can't be combined with GPL code. We write a small UPnP client.
- **Google Cast SDK** is closed source. It conflicts with the GPL code we borrow and keeps us off F-Droid. We use the open protocol client above.

## 4. Engines compared

| | Media3 + NextLib | libmpv | libVLC |
|---|---|---|---|
| Containers | MP4, MKV, WebM, MOV, TS, FLV, Ogg, AVI (partial). No WMV/ASF, RMVB, Theora | everything FFmpeg reads | everything |
| Codecs | device HW decoders, then FFmpeg for H.264, HEVC, VP8, VP9, AV1 | everything FFmpeg decodes | everything |
| Subtitles | libass ASS/SSA, PGS, VobSub, DVB, SRT, VTT, TTML; one track at a time | libass, all FFmpeg formats, two tracks at once | libass, most formats |
| HDR / Dolby Vision | strongest on Android (why FlowVid uses it for HDR) | weaker | HDR with tone mapping |
| Android integration | MediaSession, audio focus, PiP built in | we wrap it as a Media3 `Player` | same work as mpv |
| Extras | tunneling and frame-rate matching on TV | shaders (Anime4K, FSR), Lua scripts, A-B loop, frame step back | own SMB/FTP/NFS/UPnP, Chromecast without Google's SDK, DVD/Blu-ray menus |
| Size (AAR, 4 ABIs) | 23.7 MB | 49 to 65 MB | 88.3 MB |

**Verdict:** Media3 + NextLib as the default engine, for the best hardware decoding, HDR, battery life and Android integration. libmpv as a second "universal" engine for the files Media3 can't play, plus dual subtitles and shaders. VLC is left out: it's the biggest library, and its unique extras (Chromecast without Google, disc menus) don't justify a third engine. The engine interface keeps that option open.

## 5. Licence

Release under **GPL-3.0**, Next Player's licence. That lets us reuse code from every project above:

| Licence | Projects | OK in a GPL-3.0 app? |
|---|---|---|
| GPL-3.0 | Next Player, NextLib, Findroid | yes |
| GPL-2.0-or-later | VLC for Android app | yes, used as GPL-3.0 |
| LGPL-2.1+ | libmpv, libVLC, FFmpeg (LGPL builds) | yes |
| Apache-2.0 | Media3, mpvEx, mpvKt, Nova, smbj, sshj | yes (one-way) |
| MIT, ISC, Unlicense | mpv-android, libass, Just Player | yes |
| CDDL-1.0 | jUPnP | no |
| Closed source | Google Cast SDK, Firebase | no, not mixed with GPL code we don't own |

What GPL-3.0 asks of us: the source stays public under the same licence, copied files keep their original copyright headers, and the README plus an in-app licences screen credit every project and library.
