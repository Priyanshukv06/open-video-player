# Design

Based on [RESEARCH.md](RESEARCH.md).

## 1. Goal

An ad-free, tracker-free video player for Android 7.0 and newer (phones, tablets, Android TV, ChromeOS) that:

- plays every video and audio format, with full subtitle support;
- has every useful feature of MX Player and XPlayer (matrix in section 5);
- is open source on GitHub under GPL-3.0.

## 2. Approach: start from Next Player, add mpv

Next Player already covers about half of the target list, on the stack we'd pick anyway (Kotlin, Compose, Material 3, Media3, Koin, Room, DataStore, Coil 3). It has 517 Kotlin files (2.7 MB of source) and is actively maintained. Building on it saves weeks of work.

1. Create a standalone repo [`Priyanshukv06/open-video-player`](https://github.com/Priyanshukv06/open-video-player) from Next Player's code with its git history, and keep Next Player as an `upstream` remote to cherry-pick fixes. Don't use GitHub's Fork button: forks are left out of GitHub search by default, and commits in a fork don't count on your profile.
2. Rename the app (name, applicationId, icon), keep GPL-3.0, and credit Next Player and every other source in the README.
3. Add the mpv engine, ported from mpvEx and mpv-android, behind an engine interface.
4. Add the missing MX and XPlayer features, reusing code from VLC, Just Player and mpvKt where it exists.

Alternative: start from an empty repo with the same architecture. Every line would be yours, but it costs weeks of extra work (and AI tokens) to rebuild what Next Player already has.

## 3. Architecture

### Modules

Next Player's layout, plus the modules marked NEW:

```
app                   entry point, navigation, DI
core/model            data classes (Video, Folder, Track, PlaybackState...)
core/common, core/ui  utilities, theme, shared Compose components
core/database         Room: media index, per-file state, history, playlists, bookmarks, vault index
core/datastore        settings
core/data, domain     repositories, use cases
core/media            MediaStore scanning, thumbnails, media info
engine/api        NEW engine contract and capability flags
engine/media3     NEW ExoPlayer + NextLib (moved out of feature/player)
engine/mpv        NEW libmpv wrapped as a Media3 Player
feature/player        player screen, gestures, controls, PlayerService
feature/videopicker   library screens
feature/network       SMB, FTP, SFTP, WebDAV (UPnP later)
feature/playlist, feature/settings
feature/subtitles NEW online search, charset fix, styling
feature/vault     NEW private folder
feature/tools     NEW trim, extract audio
```

### Playback flow

```
Compose UI --MediaController--> PlayerService (MediaSessionService)
                                       |
                                 EngineSelector
                          +------------+------------+
                     Media3Engine               MpvEngine
                 ExoPlayer + NextLib     libmpv via SimpleBasePlayer
                          +------ SurfaceView ------+
```

Both engines expose Media3's `Player` interface; mpv does it through `SimpleBasePlayer`, Media3's base class for custom players. The notification, lock-screen controls, headset buttons, PiP actions and the whole player UI then work the same for both engines.

Features that `Player` doesn't cover go through one extra interface, sent to the service as custom session commands:

```kotlin
interface EngineExtensions {
    val capabilities: Set<Capability>       // DUAL_SUBTITLES, SHADERS, FRAME_BACK_STEP, HDR_OUTPUT...
    var subtitleDelayMs: Long
    var audioDelayMs: Long
    fun setAbLoop(startMs: Long?, endMs: Long?)
    fun setDecoderMode(mode: DecoderMode)    // HW, HW_PLUS, SW
    fun setVideoAdjust(adjust: VideoAdjust)  // brightness, contrast, saturation, gamma
    fun setAudioFx(fx: AudioFx)              // EQ bands, bass, boost, night audio
    fun selectSecondarySubtitle(trackId: String?)
    fun frameStep(forward: Boolean)
    suspend fun screenshot(): Bitmap?
}
```

The UI hides any option the active engine lacks, based on `capabilities`.

### Which engine plays a file

1. The user's choice for this file, if they set one (remembered).
2. A type Media3 can't handle (WMV/ASF, RM/RMVB, Theora, VC-1, standalone .sup or .sub/.idx subtitles) goes straight to mpv.
3. Everything else starts on Media3. If Media3 fails with an unsupported container or codec error, or reports the selected audio or video track as unsupported (silent audio, black picture), the file reopens in mpv at the same position with a "Switched to universal engine" message.
4. A global setting overrides this: Auto (default), always Media3, always mpv.

### Decoder modes (the MX-style HW / HW+ / SW button)

| Mode | Media3 engine | mpv engine |
|---|---|---|
| HW | device decoder (MediaCodec) | `hwdec=mediacodec`: zero-copy, lowest battery use |
| HW+ | same as HW | `hwdec=mediacodec-copy`: hardware decoding that still allows filters, shaders and screenshots |
| SW | NextLib FFmpeg decoder | `hwdec=no`: any codec, more battery use |

NextLib's `DecoderManager` switches Media3 decoders without recreating the player. Next Player already uses it.

## 4. Design details

### Per-file state

A Room table keyed by file URI stores position, engine, decoder mode, audio and subtitle tracks, external subtitle and audio files, delays, speed, aspect/zoom/pan, A-B points and last-played time. It is restored when the file opens (resume setting: always, ask, never). History and "continue watching" read the same table.

### Subtitles

- **Sources:** embedded tracks; matching files next to the video (`movie.srt`, `movie.en.srt`, a `Subs/` folder); file picker; online search.
- **Online:** OpenSubtitles.com REST API, searching by file hash first, then by name. The app's API key comes from a CI secret or `local.properties` and never enters the repo. The free quota is 5 downloads a day; users can sign in with their own free account for 20. Downloads are cached.
- **Encoding fix:** detect the charset with `android.icu.text.CharsetDetector` (built into Android 7+) and convert to UTF-8 before loading. This fixes garbled Hindi, Arabic and Cyrillic subtitles.
- **Rendering:** ASS/SSA, PGS, VobSub and DVB go through libass and FFmpeg (NextLib on Media3, built in on mpv). Formats Media3 can't read (SAMI, MicroDVD, MPL2, SubViewer, standalone .sup and .sub/.idx) switch the file to mpv.
- **Style:** font (including the user's own fonts), size, colour, outline, shadow, background box, position, and an option to override ASS styles.
- **Timing:** delay in 50 or 100 ms steps, speed factor, "sync to this line", jump to the previous or next line (MX gesture).
- **Dual subtitles:** mpv only (`secondary-sid`); Media3 shows one text track at a time.

### Audio

- Track switching and external audio files; audio delay, with a remembered offset per Bluetooth device.
- Boost to 200%: `LoudnessEnhancer` on Media3, `volume-max=200` on mpv.
- Equalizer, bass boost and presets: Android's `Equalizer` and `BassBoost` on the Media3 audio session; lavfi `equalizer` and `bass` filters on mpv.
- Night audio evens out quiet dialogue and loud scenes with dynamic range compression: mpv's `acompressor` filter, a custom `AudioProcessor` on Media3.
- Stereo downmix, AC-3/E-AC-3/DTS passthrough to a TV or AV receiver, pause when headphones are unplugged.

### Video

- Aspect modes (fit, fill, stretch, crop, 16:9, 4:3, original), pinch zoom and pan, rotate and flip, orientation lock.
- Night mode for watching in the dark: dims below the system's lowest brightness, with an optional warm tint (a screen overlay, so it works on both engines).
- HDR10, HLG and Dolby Vision through Media3 on capable screens; Dolby Vision profile 7 fallback, tunneling and frame-rate matching on TV (all three from Just Player).
- Brightness, contrast, saturation and gamma (mpv properties; Media3 video effects). Deinterlacing and Anime4K/FSR upscaling shaders on mpv, in HW+ or SW mode.
- Screenshot (mpv command; `PixelCopy` on Media3) and frame step (mpv, both directions).

### Library and storage access

- Find videos through MediaStore (`READ_MEDIA_VIDEO` on Android 13+, `READ_EXTERNAL_STORAGE` before that) and refresh when files change. Handle Android 14's "selected videos only" grant.
- Optional "All files access" (`MANAGE_EXTERNAL_STORAGE`), off by default, to auto-load subtitle files and show folders MediaStore skips. We ship only on GitHub and F-Droid, so it can be offered freely.
- Views: folders, tree, all videos; list or grid; sort, filter, search; continue watching with progress bars; "new" badge; favourites; playlists.
- Thumbnails through Coil, with NextLib's FFmpeg retriever as fallback for formats Android can't decode.
- File actions: rename, delete, share, info (NextLib media info), move to vault.

### Network and casting

- **Streams:** HTTP(S), HLS, DASH and RTSP on Media3; RTMP and anything else on mpv. "Open URL" dialog and share-to-play.
- **Shares:** SMB 2/3, SFTP, FTP and WebDAV come from Next Player. Passwords are encrypted with an Android Keystore key.
- **Bridge for mpv:** mpv can't use the app's Kotlin SMB/SFTP/FTP/WebDAV clients or their saved logins, so the app runs a local HTTP server (127.0.0.1, random port, per-session token, range requests) that streams from the share, and mpv opens the local URL. Casting reuses the server on the LAN address.
- **UPnP/DLNA:** a small client of our own (SSDP discovery, SOAP Browse and AVTransport), because jUPnP's CDDL licence clashes with GPL.
- **Chromecast:** the open Cast V2 client (`chromecast-java-api-v2`) with Google's Default Media Receiver, streaming from the bridge. Only files the Chromecast plays natively (mostly H.264/HEVC/VP9 with AAC, MP3 or Opus in MP4 or WebM); no transcoding in v1.

### Background, PiP, popup

- Background play through Media3's `MediaSessionService` (foreground service type `mediaPlayback`) with notification and lock-screen controls.
- PiP enters automatically on Home (Android 12+), with play/pause/seek actions and the video's aspect ratio.
- Popup window: an overlay service (`SYSTEM_ALERT_WINDOW`) that can be dragged and resized. VLC's `PopupManager` is the reference.
- Split screen and freeform windows: resizable activity.

### Locks and privacy

- Touch lock hides the controls behind one unlock button. Kids lock blocks every touch and can turn on Android screen pinning (`startLockTask()`) so a child can't leave the app.
- Private vault: already in Next Player (files hidden from the gallery, PIN and fingerprint unlock).
- Optional app lock on launch, reusing the vault PIN.

### Opening from other apps

VIEW intents for video and audio files and stream links, with MX Player-compatible extras (start position, subtitles, title, returned position). Next Player already implements this, so apps that offer "open in MX Player" work with ours.

## 5. Feature matrix

"MX / XP" says whether the MX Player or XPlayer Play listing mentions the feature (\* = long-standing MX feature that the listing doesn't name). "Build from" names the project whose code or approach we reuse; "new" means we write it. Phase "base" means Next Player already has it; numbers are milestones in [BUILD_PLAN.md](BUILD_PLAN.md).

| Feature | MX / XP | Build from | Phase |
|---|---|---|---|
| **Playback** | | | |
| Common formats (MP4, MKV, WebM, MOV, TS, FLV, AVI), 4K | MX, XP | Next Player (Media3 + NextLib) | base |
| Legacy formats (WMV, RMVB, Theora, VC-1, MPEG-2) | XP | mpvEx (libmpv) | 2 |
| HW / HW+ / SW decoder switch | MX\* | Next Player (Media3), mpvEx (mpv) | base, 2 |
| HDR10, HLG, Dolby Vision (profile 7 fallback from Just Player in 5) | | Media3, Just Player | base, 5 |
| Network streams (HTTP, HLS, DASH, RTSP; RTMP needs mpv) | | Next Player, mpv | base, 2 |
| Resume per file, with tracks, delays and zoom | | Next Player, extended in 1.2 | base, 1 |
| Speed 0.25x to 8x | MX, XP | Next Player | base |
| A-B repeat (loop and shuffle are in base) | | VLC (A-B), Next Player (loop) | 1 |
| Sleep timer | | mpvKt, VLC | 1 |
| Chapters (base), bookmarks | | Next Player, VLC | base, 3 |
| Screenshot, frame step | | mpv | 3 |
| **Controls** | | | |
| Swipe for brightness, volume, seek | MX, XP | Next Player | base |
| Double-tap seek with custom step, hold for 2x | | Next Player | base |
| Pinch zoom and pan, aspect modes, rotation lock | MX, XP | Next Player | base |
| Touch lock | XP | Next Player | base |
| Kids lock | MX\* | new | 1 |
| Subtitle gestures (line jump, move, resize) | MX | new | 3 |
| Customisable control bar | MX | mpvEx (custom buttons) | 4 |
| **Subtitles** | | | |
| Embedded and external, auto-load matching files | MX, XP | Next Player | base |
| Full ASS/SSA, PGS, VobSub, DVB | MX | NextLib, mpv | base |
| SAMI, MicroDVD, MPL2, SubViewer, TXT | MX | mpv | 2 |
| Delay, speed, styling | MX | Next Player, NextLib | base |
| Charset auto-fix | | Next Player | base |
| Online search and download | MX\*, XP | VLC (OpenSubtitles client) | 3 |
| Dual subtitles | | mpv-android | 2 |
| **Audio** | | | |
| Track switch, external audio file | | Next Player, mpvEx | base, 2 |
| Audio delay, Bluetooth A/V sync | MX | Just Player, mpv | 1, 3 |
| Volume boost | | Next Player | base |
| Equalizer, bass boost, presets | MX, XP | VLC (presets) | 3 |
| Night mode (extra dimming, warm tint), quick mute | MX, XP | new | 1 |
| Night audio (range compression) | | new | 3 |
| AC-3/DTS passthrough to TV or receiver | | Media3 | 3 |
| Audio files in a simple audio player | MX, XP | new | 4 |
| **Multitasking** | | | |
| Background play with notification | XP | Next Player | base |
| Picture-in-picture | MX | Next Player | base |
| Popup window | MX, XP | VLC | 4 |
| Split screen | XP | Android | base |
| **Library and files** | | | |
| Find all videos (phone + SD card), folder/tree/list views, search, sort | XP | Next Player | base |
| Thumbnails for every format | | Next Player | base |
| History, continue watching, playlists | | Next Player | base |
| Rename, delete, share, media info | XP | Next Player, NextLib | base |
| Private vault (PIN or fingerprint) | XP | Next Player | base |
| Trim video, extract audio (M4A) | MX | Media3 Transformer | 5 |
| **Network and TV** | | | |
| SMB, FTP, SFTP, WebDAV | MX (SMB) | Next Player | base |
| UPnP/DLNA browsing | | new | 5 |
| Cast to TV (Chromecast, DLNA) | XP | chromecast-java-api-v2, new | 5 |
| Android TV, ChromeOS, keyboard and D-pad | | Next Player, Just Player | base, 5 |
| Open from other apps (MX-compatible intents) | | Next Player | base |
| **Look** | | | |
| Material You, dark/AMOLED themes, translations | MX (custom UI) | Next Player (Weblate) | base |

Left out on purpose: website video downloader (XPlayer), OTT and micro-dramas (MX), MX Share, voice search, ads, trackers.

## 6. Stack, testing, publishing

| Area | Choice |
|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3 with dynamic colour |
| Playback | Media3 1.11.x, NextLib, libmpv AAR `io.github.marlboro-advance:mpv-android` (the build mpvEx's code expects; Findroid's `dev.jdtech.mpv:libmpv` as backup) |
| Data and DI | Room, DataStore, Koin, coroutines and Flow |
| Images and network | Coil 3, OkHttp, smbj, sshj, sardine-android |
| Video tools | Media3 Transformer (FFmpegKit is retired) |
| SDK levels | minSdk 24 (Android 7.0), targetSdk = latest stable |
| APKs | one per ABI (arm64-v8a, armeabi-v7a, x86_64, x86) plus a universal one; estimated 25 to 35 MB per ABI, to be measured in phase 0 |

**Testing**

- A sample set made with FFmpeg on your PC: H.264 8/10-bit, HEVC 8/10-bit, VP9, AV1, MPEG-2, MPEG-4 ASP, WMV, RealVideo, Theora; AAC, AC-3, E-AC-3, DTS, TrueHD, Opus, FLAC; MP4, MKV, AVI, WMV, RMVB, TS, FLV, WebM, OGV, MOV, 3GP; SRT in UTF-8 and Windows-1251/1256, ASS with fonts, VobSub, VTT. Formats FFmpeg can't write (PGS, VC-1, RealVideo 4 as used in RMVB) come from downloaded samples.
- An instrumentation test opens each file on both engines and checks the first frame, audio, subtitles and seeking. It runs on your emulator and in GitHub Actions.
- Hardware decoding and HDR need a real phone, because emulators decode in software.

**Publishing**

- Repo `github.com/Priyanshukv06/open-video-player`, GPL-3.0, with a README (features, screenshots, downloads, credits), CONTRIBUTING and issue templates.
- GitHub Actions: every push and PR builds, lints and runs unit tests; a `v*` tag builds signed APKs and attaches them to a GitHub Release. The signing keystore lives in repository secrets, as in mpvEx.
- Channels, in order: GitHub Releases (Obtainium works with them), IzzyOnDroid, F-Droid (stricter, may require building the native libraries from source). No Play Store for now.
- Translations through Weblate's free hosting for open-source projects.

## 7. Roadmap

The task-by-task plan, with its dependency graph, is in [BUILD_PLAN.md](BUILD_PLAN.md). Milestones: M0 setup, M1 daily driver (v0.1), M2 universal engine (v0.2), M3 subtitles and audio (v0.3), M4 multitasking (v1.0 and F-Droid), M5 extras.

## 8. Risks

| Risk | Mitigation |
|---|---|
| The two engines behave differently | Small engine contract, capability flags, the same sample set tested on both |
| The libmpv AAR is someone else's build | Pin the version; keep mpv-android's build scripts so we can rebuild it ourselves |
| Native libraries without 16 KB page alignment (Play requires it for apps targeting Android 15+) | Check in phase 0; rebuild if needed |
| Our code drifts away from Next Player | Put new work in new modules; cherry-pick upstream fixes regularly |
| OpenSubtitles quota (5 or 20 a day) | Cache downloads; users sign in with their own account |
| Licence mistakes | GPL-3.0 everywhere, original headers kept, licences screen, no closed-source SDKs |

## 9. Decisions

Tracked in the decisions table of [BUILD_PLAN.md](BUILD_PLAN.md).
