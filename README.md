<img src="docs/project/logo-512.png" alt="Open Video Player logo" width="96" />

# Open Video Player

A free, open-source video player for Android. No ads, no tracking.

**Status:** early development, no release yet. The first release (v0.1) and everything after it are planned in the [build plan](docs/project/BUILD_PLAN.md).

## What it is

Open Video Player is built on [Next Player](https://github.com/anilbeesetti/nextplayer) by Anil Kumar Beesetti, which already provides:

- Media3 (ExoPlayer) playback with FFmpeg software decoders (NextLib) and a hardware/software decoder switch
- Styled ASS/SSA, PGS, VobSub and DVB subtitles, with subtitle delay, styling and encoding repair
- A media library with folders, search, thumbnails, history and playlists
- SMB, FTP, SFTP and WebDAV network shares
- Picture-in-picture, background play, gesture controls, a private vault and Android TV support

Planned on top (details in the [design](docs/project/DESIGN.md) and [research](docs/project/RESEARCH.md)):

- A second playback engine based on mpv, so files Media3 can't open (WMV, RMVB, Theora and more) play too
- Dual subtitles, online subtitle search, equalizer, A-B repeat, sleep timer, popup window, kids lock and casting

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

## Credits

- [Next Player](https://github.com/anilbeesetti/nextplayer) and [NextLib](https://github.com/anilbeesetti/nextlib) (GPL-3.0), the base of this app
- [AndroidX Media3](https://github.com/androidx/media) (Apache-2.0), [FFmpeg](https://ffmpeg.org) and [libass](https://github.com/libass/libass)
- Planned: [mpv-android](https://github.com/mpv-android/mpv-android) (MIT) and [mpvEx](https://github.com/marlboro-advance/mpvEx) (Apache-2.0) for the mpv engine, with [VLC for Android](https://github.com/videolan/vlc-android) and [Just Player](https://github.com/moneytoo/Player) as references

## License

GPL-3.0, the same as Next Player. See [LICENSE](LICENSE).
