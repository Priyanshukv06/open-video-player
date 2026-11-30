<img src="docs/project/logo-512.png" alt="Open Video Player logo" width="96" />

# Open Video Player

A free, open-source video player for Android. No ads, no tracking, no account.

**Status:** early development. The first release (v0.1) and everything after it are planned in the [build plan](docs/project/BUILD_PLAN.md).

## Features

- **Plays almost everything:** MP4, MKV, WebM, MOV, AVI, TS, FLV and more, in 4K and HDR, with hardware decoding and an FFmpeg software decoder for files the phone can't decode.
- **Subtitles done right:** SRT, ASS/SSA, WebVTT, TTML, PGS, VobSub and DVB. Broken encodings (Hindi, Arabic, Cyrillic) are repaired automatically, lines shown at the same time stack cleanly, and you can change size, colour, outline and background while the video plays. Delay and speed controls fix out-of-sync files.
- **Gestures:** swipe for brightness, volume and seeking, double-tap to skip, hold for 2x speed, pinch to zoom.
- **Library:** folders, search, thumbnails, history, playlists, and a private vault locked with a PIN or fingerprint.
- **Network:** play videos from SMB, FTP, SFTP and WebDAV shares, or open HTTP, HLS, DASH and RTSP streams.
- **YouTube links:** paste a link into Network Stream, or share it from the YouTube app, and it plays here.
- **Sleep timer and A-B repeat.**
- **Multitasking:** picture-in-picture and background playback.
- **Android TV** and keyboard/D-pad support.

Coming next: a second playback engine for every remaining format (WMV, RMVB, Theora), equalizer, popup player and casting.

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

<sub>Open Video Player started as a fork of [Next Player](https://github.com/anilbeesetti/nextplayer) and uses open-source libraries including AndroidX Media3, FFmpeg and libass. Their licences are listed in the app under Settings, About, Libraries.</sub>
