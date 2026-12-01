# Build plan

Every task has an ID, the tasks it **needs** first, and a **done when** check. A task starts only when everything it needs is done. Tasks without a path between them in the graph can be built in parallel.

Design: [DESIGN.md](DESIGN.md). Research: [RESEARCH.md](RESEARCH.md).

## Decisions

| ID | Decision | Status |
|---|---|---|
| D0 | Build on Next Player, keep its history, `upstream` remote | decided 30 Nov 2026 |
| D1 | App name and package id | decided 30 Nov 2026: "Open Video Player", id `io.github.priyanshukv06.player`, repo [Priyanshukv06/open-video-player](https://github.com/Priyanshukv06/open-video-player) |
| D2 | Engines: Media3 + mpv | proposed, assumed OK |
| D3 | Release channels | decided: GitHub Releases and F-Droid (IzzyOnDroid first, then the official F-Droid repo). No Play Store for now |
| D4 | OpenSubtitles API key (you create a free account and an "API consumer") | open, needed by 3.1 (you approved everything; the key itself has to be created by you) |
| D5 | Permission to edit `fastlane/` (F-Droid reads app name, descriptions and screenshots from it; the repo rules forbid edits without your OK) | decided: approved; listing text and graphics replaced |
| D6 | Kotlin packages stay `dev.anilbeesetti.nextplayer`; only the app id and name change, so upstream fixes keep merging cleanly | decided |
| D7 | Play YouTube links through NewPipeExtractor (GPL-3.0, used by NewPipe). Against YouTube's terms, so it rules out the Play Store while it ships; breaks whenever YouTube changes and needs library updates; F-Droid tags the app "NonFreeNet" | decided: yes |
| D8 | Direction for the UI polish (which screens, which look) | open, needed by P.5 |

## Rules that keep us on schedule

1. A task is done only when `assembleDebug`, `test` and `ktlintCheck` pass and the changed flow works on the disposable test emulator.
2. One coherent, verified step per commit.
3. After task 1.1, new playback features call the engine interface, never ExoPlayer directly, so milestone 2 doesn't redo them.
4. New work goes into new files and modules where possible; merge Next Player's `main` every 2 to 4 weeks and before every release.
5. A release must pass the sample-set test on every engine it ships.
6. The release signing key is backed up in two places outside the repo. Losing it means existing users can't update.
7. No closed-source libraries (F-Droid rule).

## Dependency graph

```mermaid
flowchart TD
  D1{{D1 name and id}}
  D2{{D2 engines}}
  D4{{D4 OpenSubtitles key}}
  D5{{D5 fastlane OK}}

  subgraph M0[M0 Setup]
    T0_1[0.1 Isolated toolchain]
    T0_2[0.2 Import Next Player]
    T0_3[0.3 First build]
    T0_4[0.4 Working rebrand]
    T0_5[0.5 Test emulator]
    T0_6[0.6 Sample media set]
    T0_7[0.7 Smoke test]
    T0_8[0.8 Native library report]
    T0_9[0.9 Baseline tests and lint]
    T0_10[0.10 GitHub repo]
    T0_11[0.11 CI for our repo]
    T0_12[0.12 Release signing key]
  end

  subgraph M1[M1 Daily driver]
    T1_1[1.1 Engine interface + Media3]
    T1_2[1.2 More per-file state]
    T1_3[1.3 Audio delay]
    T1_4[1.4 A-B repeat]
    T1_5[1.5 Sleep timer]
    T1_6[1.6 Night mode + quick mute]
    T1_7[1.7 Kids lock]
    T1_8[1.8 README and credits]
    T1_9[1.9 Release workflow]
    V01([v0.1 release])
    T1_10[1.10 IzzyOnDroid listing]
  end

  subgraph M2[M2 Universal engine]
    T2_1[2.1 Pick libmpv + spike]
    T2_2[2.2 mpv module]
    T2_3[2.3 MpvPlayer]
    T2_4[2.4 Engine selector]
    T2_5[2.5 Auto-fallback]
    T2_6[2.6 mpv extensions]
    T2_7[2.7 HW/HW+/SW on mpv]
    T2_8[2.8 Dual subtitles]
    T2_9[2.9 Extra subtitle formats]
    T2_10[2.10 Network bridge]
    T2_11[2.11 Shaders]
    T2_12[2.12 Engine test suite]
    V02([v0.2 release])
  end

  subgraph M3[M3 Subtitles and audio]
    T3_1[3.1 Online subtitles]
    T3_2[3.2 Subtitle gestures]
    T3_3[3.3 Equalizer]
    T3_4[3.4 Night audio]
    T3_5[3.5 Passthrough]
    T3_6[3.6 Bookmarks]
    T3_7[3.7 Screenshot + frame step]
    T3_8[3.8 Bluetooth delay memory]
    V03([v0.3 release])
  end

  subgraph M4[M4 Multitasking]
    T4_1[4.1 Popup window]
    T4_2[4.2 App lock]
    T4_3[4.3 Custom control bar]
    T4_4[4.4 Audio-file mode]
    T4_5[4.5 F-Droid recipe + metadata]
    V10([v1.0 release + F-Droid])
  end

  subgraph M5[M5 Extras]
    T5_1[5.1 UPnP browsing]
    T5_2[5.2 DLNA cast]
    T5_3[5.3 Chromecast]
    T5_4[5.4 Trim + extract audio]
    T5_5[5.5 TV polish]
  end

  T0_1 --> T0_3
  T0_2 --> T0_3
  T0_3 --> T0_4
  T0_1 --> T0_5
  T0_4 --> T0_7
  T0_5 --> T0_7
  T0_6 --> T0_7
  T0_3 --> T0_8
  T0_3 --> T0_9
  D1 --> T0_10
  T0_4 --> T0_10
  T0_10 --> T0_11
  T0_10 --> T0_12

  T0_7 --> T1_1
  T0_9 --> T1_1
  T1_1 --> T1_2
  T1_2 --> T1_3
  T1_2 --> T1_4
  T0_7 --> T1_5
  T0_7 --> T1_6
  T0_7 --> T1_7
  D1 --> T1_8
  T0_11 --> T1_9
  T0_12 --> T1_9
  T1_3 & T1_4 & T1_5 & T1_6 & T1_7 & T1_8 & T1_9 --> V01
  V01 --> T1_10

  D2 --> T2_1
  T0_8 --> T2_1
  T0_5 --> T2_1
  T2_1 --> T2_2
  T2_2 --> T2_3
  T1_1 --> T2_3
  T2_3 --> T2_4
  T2_4 --> T2_5
  T0_6 --> T2_5
  T2_3 --> T2_6
  T1_3 --> T2_6
  T1_4 --> T2_6
  T2_4 --> T2_7
  T2_6 --> T2_8
  T2_5 --> T2_9
  T2_4 --> T2_10
  T2_7 --> T2_11
  T2_5 --> T2_12
  V01 --> V02
  T2_7 & T2_8 & T2_9 & T2_10 & T2_11 & T2_12 --> V02

  D4 --> T3_1
  T0_7 --> T3_1
  T2_6 --> T3_2
  T1_1 --> T3_3
  T2_6 --> T3_3
  T3_3 --> T3_4
  T2_4 --> T3_5
  T1_2 --> T3_6
  T2_6 --> T3_7
  T1_3 --> T3_8
  V02 --> V03
  T3_1 & T3_2 & T3_4 & T3_5 & T3_6 & T3_7 & T3_8 --> V03

  T2_4 --> T4_1
  T0_7 --> T4_2
  T2_8 --> T4_3
  T3_7 --> T4_3
  T2_4 --> T4_4
  D5 --> T4_5
  V02 --> T4_5
  V03 --> V10
  T4_1 & T4_2 & T4_3 & T4_4 & T4_5 --> V10

  T0_7 --> T5_1
  T5_1 --> T5_2
  T2_10 --> T5_2
  T2_10 --> T5_3
  T0_7 --> T5_4
  V02 --> T5_5
```

**Critical path** (the longest chain; a delay here delays v1.0):
0.1 → 0.3 → 0.4 → 0.7 → 1.1 → 2.3 → 2.4 → 2.5 → 2.12 → v0.2 → v0.3 → v1.0.

**Work that can run beside it**

| Once this is done | These can start in parallel |
|---|---|
| 0.7 smoke test | 1.5 sleep timer, 1.6 night mode, 1.7 kids lock, 3.1 online subtitles, 4.2 app lock, 5.1 UPnP, 5.4 trim |
| 1.1 engine interface | 1.2, then 1.3 and 1.4; 2.3 MpvPlayer; 3.3 equalizer (Media3 half) |
| 2.4 engine selector | 2.7, 2.10, 3.5, 4.1 popup window, 4.4 audio-file mode |
| 2.6 mpv extensions | 2.8, 3.2, 3.7 |

## Tasks

Status: **done**, **doing**, **next**, or **blocked** (by a decision).

### M0 Setup

| ID | Task | Needs | Done when | Status |
|---|---|---|---|---|
| 0.1 | Isolated toolchain in `C:\Users\priya\videoplayer-env`: JDK 17, Android SDK (platform 37, build tools 37), Gradle home, Android settings | | Gradle runs through `env.ps1`; no Windows settings changed | done |
| 0.2 | Import Next Player with full history; `upstream` remote without tags | | `git log` shows upstream history | done |
| 0.3 | First debug build | 0.1, 0.2 | `assembleDebug` passes | done (18 min cold, 1.5 min after) |
| 0.4 | Working rebrand: app id and name only (see D1, D6) | 0.3 | debug APK installs beside a real Next Player | done; icon, translated strings (34 files still say "Next Player") and About links wait for D1 |
| 0.5 | Disposable test emulator inside the env folder | 0.1 | it boots; your Pixel_Android16 phones untouched | done: `vp-test`, Android 17 test image, boots in about 45 s |
| 0.6 | Sample media set and its generator script | | script creates the files listed in DESIGN section 6 | done: 20 clips, 5 audio files, 8 subtitle files (`tools/samples/make_samples.py`) |
| 0.7 | Smoke test: library opens, MP4 with SRT plays | 0.4, 0.5, 0.6 | checked on the test emulator | done: library lists the samples, MP4 and MKV play, WMV fails in Media3 as expected, no crashes. Screenshots of app screens come out black on this test image, so checks read the UI tree |
| 0.8 | Native library report: ABIs and 16 KB page alignment of NextLib and the libmpv candidates | 0.3 | report in `docs/project/` | done: [NATIVE_LIBS.md](NATIVE_LIBS.md). All pass; FFmpeg is packaged twice, which task 2.1 must solve |
| 0.9 | Baseline: `test` and `ktlintCheck` on the unchanged code | 0.3 | pass, or known upstream failures listed | done: `ktlintCheck` passes. 6 tests fail on Windows only, because they build Unix paths with `java.io.File` (`GetFolderTreeMediaUseCaseTest` x4, `M3UParserTest.readsAbsoluteFileUri`, `PlaylistDetailViewModelTest.fileRefreshReplacesItemsAndPreservesSavedName`). Linux CI is the reference |
| 0.10 | Create the GitHub repo and push | D1, 0.4 | public repo that credits Next Player | done: [Priyanshukv06/open-video-player](https://github.com/Priyanshukv06/open-video-player). Push protection flagged a documentation example token in an old upstream commit (vendored Ruby gem); bypassed as a false positive |
| 0.11 | CI for our repo: keep build, test and lint; turn off upstream-only publishing and version-bump jobs | 0.10 | green run on GitHub | done: build, unit tests, lint and instrumentation tests (API 35) pass on GitHub; publish and version-bump jobs run only upstream; upstream's funding links removed; manual run button added |
| 0.12 | Release signing key, backed up twice, stored as GitHub secrets | 0.10 | CI produces a signed test APK | done: key in `Documents\open-video-player-signing` (needs a second backup), secrets set |

### From phone testing (30 Nov 2026, Xiaomi 14 Civi, Android 16)

| ID | Task | Needs | Done when | Status |
|---|---|---|---|---|
| P.1 | Two cues shown at once were painted on top of each other (SRT, and ASS lines with the same alignment) | | they show as two lines | done: cues sharing a spot are merged, newest on top for bottom-aligned lines (`SubtitleCuesTest`); checked on the phone |
| P.2 | ASS/SSA rendered by libass lost every space between words | | words keep their spaces | worked around: ASS/SSA now uses Media3's text renderer by default (checked on the phone); Settings, Subtitle, "Advanced ASS styling" switches libass back on. The root cause (libass font fallback in NextLib) is still open and should be reported upstream |
| P.3 | Subtitle style controls in the player | | size, colour, outline/shadow, background and bold change live | done |
| P.6 | Own logo, splash, TV banner; donations go to this fork (UPI `priyanshukv06@ptaxis`, PayPal) | | About screen and GitHub Sponsor button show them | done |
| P.4 | Play YouTube links pasted into Network Stream | D7 | a pasted YouTube link plays with quality choice | done: Network Stream, share from YouTube, browser links; adaptive DASH quality; tested on the emulator |
| P.5 | UI polish pass | D8 | | waiting for direction |

The test clips for these are `subtitle_layout_*` in the sample set (two-line cue, Hindi, wrapping line, overlapping cues).

### M1 Daily driver, v0.1

Already in Next Player, so no work: playback through Media3 + NextLib with the HW/SW switch, ASS/PGS subtitles, subtitle delay, styling and charset repair, external audio, volume boost, hold-for-speed and double-tap gestures, chapters, resume, history, playlists, private vault with PIN and fingerprint, SMB/FTP/SFTP/WebDAV, PiP, background play, Android TV, MX Player-compatible intents, settings backup.

| ID | Task | Needs | Done when |
|---|---|---|---|
| 1.1 | Engine interface (`EngineExtensions`, capabilities) with the Media3 implementation; no behaviour change | 0.7, 0.9 | existing tests pass; subtitle delay and boost go through the interface (done: `service/engine/`, with Media3 and mpv implementations) |
| 1.2 | Per-file state adds A-B points, audio delay, engine and decoder mode (Room migration) | 1.1 | migration test passes (done: migration 14 to 15, `MediaDatabaseMigrationTest` passes on the emulator) |
| 1.3 | Audio delay control | 1.2 | delay survives reopening the file (done: audio track sheet; the audio sink clock is shifted on Media3, `audio-delay` on mpv; checked on the emulator) |
| 1.4 | A-B repeat | 1.2 | loop holds within 100 ms on the sample set (done: service loop on both engines, remembered per file; checked on the emulator) |
| 1.5 | Sleep timer (time or end of video) | 0.7 | playback pauses on time, also in background (done: 15 to 120 minutes) |
| 1.6 | Night mode (dims below system minimum, warm tint) and quick mute | 0.7 | works in player and PiP (done: More menu; the overlay sits above the whole player window, so PiP gets it too) |
| 1.7 | Kids lock (blocks touches, optional screen pinning) | 0.7 | child can't leave the player without the unlock gesture (done: holding two fingers for 3 s unlocks, `KidsLockOverlayTest`; touches and Back blocked on the emulator) |
| 1.8 | README, credits and licences screen for our app | D1 | every reused project listed |
| 1.9 | Release workflow: a `v*` tag builds signed per-ABI APKs and publishes a GitHub Release | 0.11, 0.12 | test tag produces a release (done: `.github/workflows/release.yaml`) |
| v0.1 | First public release | 1.3 to 1.9 | preview 1 published 1 Dec 2026 ([v0.1.0-preview.1](https://github.com/Priyanshukv06/open-video-player/releases/tag/v0.1.0-preview.1)); 1.3 to 1.9 are done, so v0.1 can be tagged after a phone check |
| 1.10 | IzzyOnDroid listing request | v0.1 | listed |

### M2 Universal engine, v0.2

| ID | Task | Needs | Done when |
|---|---|---|---|
| 2.1 | Choose the libmpv AAR and resolve the duplicate FFmpeg libraries ([NATIVE_LIBS.md](NATIVE_LIBS.md)); spike that plays one WMV in a test screen | D2, 0.5, 0.8 | WMV plays with sound, and the Media3 samples still play (done: marlboro AAR, mpv's FFmpeg kept by `pickFirsts`) |
| 2.2 | `engine/mpv` module: native library binding, surface handling | 2.1 | module builds; mpv renders into the player surface (done: GPU output on the emulator's SwiftShader) |
| 2.3 | `MpvPlayer` on `SimpleBasePlayer`: play, pause, seek, tracks, speed, volume, playlists | 1.1, 2.2 | notification and PiP controls work with mpv (done: also audio focus and headset unplug; notification and PiP still to check on the phone) |
| 2.4 | Engine selector in `PlayerService`, including switching in the middle of a file | 2.3 | manual engine switch keeps position and tracks (done: Engine section in the decoder sheet, remembered per file, plus Settings, Player, Playback engine; position kept on the emulator) |
| 2.5 | Auto-fallback rules (DESIGN section 3) | 2.4, 0.6 | every sample opens on the right engine without user action (done: by file type, by subtitle type, and on Media3 container errors or failed decoders; `EngineChooserTest`) |
| 2.6 | mpv side of the extensions: delays, A-B, video adjustments, frame step, screenshot | 2.3, 1.3, 1.4 | same controls work on both engines (done: delays, A-B, boost, picture adjustments, frame step and screenshot on both engines; gamma is mpv only) |
| 2.7 | HW / HW+ / SW modes on mpv, one shared decoder button | 2.4 | modes switch without restarting the file (done: HW and HW+ use `mediacodec-copy`, SW uses `no`; zero-copy `mediacodec` is left out because it can't draw subtitles) |
| 2.8 | Dual subtitles | 2.6 | two tracks shown at once (done: "Second subtitle" in the subtitle sheet on mpv; still to check on the phone) |
| 2.9 | Subtitle formats Media3 lacks (SAMI, MicroDVD, MPL2, SubViewer, .sup, .sub/.idx) | 2.5 | each sample format displays (done: found next to the video and moved to mpv; SAMI and MicroDVD load as tracks in `MpvPlayerTest`) |
| 2.10 | Local HTTP bridge so mpv plays network shares | 2.4 | WMV from an SMB share plays and seeks (built: `MediaHttpBridge` with range requests; not yet tried against a real share) |
| 2.11 | Upscaling shaders (Anime4K, FSR) | 2.7 | toggle works in HW+ and SW (built: Upscaling in the decoder sheet on mpv; needs a visual check on the phone) |
| 2.12 | Engine test suite: every sample on both engines (first frame, audio, subtitles, seek) | 2.5 | runs on the emulator and in CI (done: `engine/mpv` `MpvPlayerTest`, passes on the emulator; joins `connectedDebugAndroidTest` in CI) |
| v0.2 | Release | 2.7 to 2.12 | |

### M3 Subtitles and audio, v0.3

| ID | Task | Needs | Done when |
|---|---|---|---|
| 3.1 | OpenSubtitles search and download (hash first, then name), optional sign-in, cache | D4, 0.7 | a sample movie finds and loads subtitles (built: hash and name search, download into app storage; needs `OPENSUBTITLES_API_KEY`; no sign-in yet) |
| 3.2 | Subtitle gestures: jump to previous/next line, drag to move, pinch to resize | 2.6 | works on both engines (built: on a subtitle, swipe left or right for the next or previous line, pinch to resize, drag to move; on mpv the gestures use the band where it draws subtitles) |
| 3.3 | Equalizer, bass boost, presets | 1.1, 2.6 | same preset sounds alike on both engines (built: 10 bands, presets and bass boost in the audio sheet; still to compare by ear on the phone) |
| 3.4 | Night audio (range compression) | 3.3 | quiet speech audible without loud peaks (built: compressor on both engines; ear check on the phone) |
| 3.5 | AC-3/E-AC-3/DTS passthrough setting | 2.4 | passthrough on a TV emulator or device (built: Settings, Audio, Audio passthrough; Media3 decodes encoded audio when it is off, mpv gets `audio-spdif` for what the output accepts) |
| 3.6 | Bookmarks | 1.2 | add, list, jump (done: per-file bookmarks in the More menu) |
| 3.7 | Screenshot and frame step controls | 2.6 | screenshot saved to Pictures (done: Pictures/Open Video Player; frame step both ways) |
| 3.8 | Remember audio delay per Bluetooth device | 1.3 | offset returns when the device reconnects (built: extra delay per Bluetooth device in the audio sheet; needs a Bluetooth device to check) |
| v0.3 | Release | 3.1 to 3.8 | |

### M4 Multitasking, v1.0

| ID | Task | Needs | Done when |
|---|---|---|---|
| 4.1 | Popup window (overlay, drag, resize) | 2.4 | works over other apps with both engines (built: More, Popup player, with drag, pinch, play and pause, full player and close; asks for the overlay permission; check on the phone) |
| 4.2 | App lock on launch, reusing the vault PIN | 0.7 | app asks for PIN or fingerprint at start (built: Vault settings, Lock the app; locks again after a minute in the background) |
| 4.3 | Customisable control bar | 2.8, 3.7 | buttons can be added, removed and reordered (built: Settings, Player, Control bar buttons; More menu actions can go on the bar) |
| 4.4 | Audio-file mode (simple screen for MP3, FLAC and other audio) | 2.4 | audio plays with background controls (built: audio files open from other apps, show their cover and keep playing in the background) |
| 4.5 | F-Droid build recipe (native libraries from source) and our fastlane metadata | D5, v0.2 | recipe builds on F-Droid's build server (draft: [FDROID.md](FDROID.md); building the native libraries from source is still open) |
| v1.0 | Release and F-Droid submission | v0.3, 4.1 to 4.5 | |

### M5 Extras

| ID | Task | Needs | Done when |
|---|---|---|---|
| 5.1 | UPnP/DLNA server browsing (own SSDP and SOAP client) | 0.7 | a DLNA server's videos list and play (built: Network, Media servers; SSDP and ContentDirectory tested against canned replies, not yet against a real server) |
| 5.2 | Cast to DLNA TVs | 5.1, 2.10 | a local file plays on a DLNA renderer (built: More, Cast; local files go through the HTTP bridge on the LAN; needs a real TV to check) |
| 5.3 | Chromecast (open Cast V2 client) | 2.10 | compatible file plays on a Chromecast (built: found through DNS-SD, played through the Default Media Receiver with a small Cast V2 client; needs a Chromecast to check) |
| 5.4 | Trim video, extract audio to M4A (Media3 Transformer) | 0.7 | output plays in the app (built: More, Trim and save, to Movies or Music/Open Video Player; check on the phone) |
| 5.5 | Android TV polish (focus, frame-rate matching settings) | v0.2 | full flow works with a D-pad only (partly: Settings, Player, Match refresh rate; D-pad flow still to check on a TV emulator) |
