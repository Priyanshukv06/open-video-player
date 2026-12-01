<img src="docs/project/logo-512.png" alt="Open Video Player logo" width="96" />

# Open Video Player

A free, open-source video player for Android. No ads, no tracking, no account.

**Status:** early development. The first release (v0.1) and everything after it are planned in the [build plan](docs/project/BUILD_PLAN.md).

## Features

- **Plays almost everything:** MP4, MKV, WebM, MOV, AVI, TS, FLV and more, in 4K and HDR, with hardware decoding and an FFmpeg software decoder for files the phone can't decode.
- **Two engines:** Media3 for everyday files and mpv for the rest (WMV, RMVB, Theora and other old formats). The app moves a file to mpv by itself when Media3 can't play it, and you can pick the engine for any file.
- **Subtitles done right:** SRT, ASS/SSA, WebVTT, TTML, PGS, VobSub and DVB, plus SAMI, MicroDVD and MPL2 on mpv, where two subtitle tracks can show at once. Broken encodings (Hindi, Arabic, Cyrillic) are repaired automatically, lines shown at the same time stack cleanly, and you can change size, colour, outline and background while the video plays. Delay and speed controls fix out-of-sync files. Swipe a subtitle to jump to the next or previous line, pinch it to resize it, and drag it to move it. With an OpenSubtitles API key the app also searches subtitles online.
- **Audio:** audio delay remembered per file and per Bluetooth device, a 10-band equalizer with presets, bass boost, night audio that evens out loud and quiet parts, volume boost to 200%, quick mute, and Dolby and DTS passthrough to a TV or receiver. Music and other audio files open with their cover and keep playing in the background.
- **Gestures:** swipe for brightness, volume and seeking, double-tap to skip, hold for 2x speed, pinch to zoom.
- **Picture:** brightness, contrast, saturation, hue and gamma, frame-by-frame stepping, screenshots, bookmarks, and trimming a part of a file into a new video or an M4A.
- **Library:** folders, search, thumbnails, history, playlists, a private vault locked with a PIN or fingerprint, and an optional lock for the whole app.
- **Network:** play videos from SMB, FTP, SFTP and WebDAV shares and DLNA media servers, or open HTTP, HLS, DASH and RTSP streams.
- **Cast:** send a video to a DLNA TV or a Chromecast without Google's Cast SDK.
- **YouTube links:** paste a link into Network Stream, or share it from the YouTube app, and it plays here.
- **Sleep timer, A-B repeat** (remembered per file), **night mode** that dims below the lowest brightness, and a **kids lock** that blocks touches and can pin the screen.
- **Upscaling:** Anime4K and AMD FSR shaders on the mpv engine.
- **Multitasking:** picture-in-picture, a popup window that floats over other apps, and background playback.
- **Your control bar:** choose which buttons sit under the seek bar and in what order.
- **Android TV** and keyboard/D-pad support, with refresh-rate matching for films.

Coming next: online subtitle search, equalizer, popup player and casting.

## Download

Get the APK for your phone from [Releases](https://github.com/Priyanshukv06/open-video-player/releases): `arm64-v8a` for almost every phone from the last few years, `universal` if unsure.

Releases are signed with this certificate (SHA-256):
`49:47:04:73:E2:74:F4:AB:75:16:59:78:D6:AE:0F:13:00:7B:53:32:7D:BE:5C:7B:35:11:9B:FD:08:A3:98:25`

## Building

Needs JDK 17 and the Android SDK (compile SDK 37).

```
./gradlew assembleDebug
```

APKs are written to `app/build/outputs/apk/`.

## Support the project

Open Video Player is free and has no ads. If it's useful to you, you can support its development:

- UPI: `priyanshukv06@ptaxis`
- [PayPal](https://www.paypal.com/donate/?business=priyanshukv06%40gmail.com&currency_code=USD)

## License

GPL-3.0. See [LICENSE](LICENSE).

<sub>Open Video Player started as a fork of [Next Player](https://github.com/anilbeesetti/nextplayer) and uses open-source libraries including AndroidX Media3, mpv, FFmpeg and libass, and the Anime4K and AMD FSR shaders. Their licences are listed in the app under Settings, About, Libraries.</sub>
