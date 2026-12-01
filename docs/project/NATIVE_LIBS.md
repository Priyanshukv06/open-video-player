# Native library report (task 0.8)

Checked 30 Nov 2026 with `tools/native/check_page_alignment.py` (16 KB page support) and by reading the FFmpeg version strings inside the libraries.

| Library | ABIs | 16 KB pages (64-bit) | Bundled FFmpeg | Licence |
|---|---|---|---|---|
| NextLib 1.11.1-0.19.0 (in our debug APK) | arm64-v8a, armeabi-v7a, x86, x86_64 | all libraries pass, stored uncompressed at 16 KB offsets | libavformat 63.1.101 | GPL-3.0 |
| `io.github.marlboro-advance:mpv-android` 1.0.0 (65.4 MB AAR) | same four | pass | libavcodec 63.14.100, libavformat 63.7.100 | LGPL-2.1+ |
| `dev.jdtech.mpv:libmpv` 1.1.0 (49.2 MB AAR) | same four | pass | libavformat 63.1.102 | GPL-3.0+ |

32-bit libraries (armeabi-v7a, x86) are 4 KB aligned in places, which is fine: the 16 KB rule only applies to 64-bit devices.

## FFmpeg is packaged twice

NextLib and both libmpv AARs each ship their own `libavcodec.so`, `libavformat.so`, `libavutil.so`, `libswresample.so` and `libswscale.so` under the same file names. One APK can hold only one copy of each, so adding mpv next to NextLib fails at packaging unless we choose one copy. All three use FFmpeg libraries with major version 63, so one shared copy may work for both engines, but that has to be proven on the sample set.

Options for task 2.1, in order of preference:

1. Build NextLib's and mpv's native code against one FFmpeg build. This is the clean fix, and F-Droid needs everything built from source anyway.
2. Ship one copy (the newer, mpv's) via a packaging `pickFirst` rule and run the full sample set on both engines.
3. Check whether FlowVid's reproducible Media3 FFmpeg and libmpv AARs already share one FFmpeg.

## Decision (1 Dec 2026, task 2.1)

Option 2, with the marlboro AAR: `app/build.gradle.kts` has `pickFirsts` for the five FFmpeg libraries, and the APK keeps mpv's copies (libavcodec 63.14.100, libavformat 63.7.100), which are newer and include far more decoders than NextLib's. NextLib links against the same major version, so it runs on them.

Checked on the vp-test emulator (API 37, x86_64) with the minified build: NextLib's FFmpeg VP9 and DTS decoders run on mpv's libraries, and mpv plays WMV, RealMedia and Theora (`MpvPlayerTest`). Check after every dependency update that the packaged `libavcodec.so` is mpv's (16,518,040 bytes on x86_64, 12,395,616 on arm64): pickFirst follows dependency order, so a reordering could pick NextLib's smaller build, and mpv would then fail to load.

APK cost: the arm64 APK grows by about 25 MB of native code. F-Droid still needs option 1.
