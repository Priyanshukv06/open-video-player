# F-Droid

Two routes, in this order:

1. **IzzyOnDroid.** It ships the APKs we publish on GitHub Releases, so the build stays as it is. Its listing text comes from `fastlane/metadata/android/en-US`. Priyanshu files the request at <https://gitlab.com/IzzyOnDroid/repo/-/issues>.
2. **F-Droid's main repository.** It builds everything from source, native code included. The draft recipe below is for a merge request to [fdroiddata](https://gitlab.com/fdroid/fdroiddata). It has not been run on F-Droid's build server yet.

## What F-Droid needs from the app

| Need | State |
|---|---|
| Free licence | GPL-3.0 app; NextLib is GPL-3.0, mpv-android is LGPL-2.1+, Anime4K and FSR shaders are MIT. |
| No proprietary libraries | None: no Google Play services, Firebase or Cast SDK. |
| No tracking | None. |
| Release tags | `v*` tags. `v0.2.0` is the first one to submit. |
| Native code from source | **Open.** NextLib's FFmpeg AAR and the mpv-android AAR come prebuilt from Maven Central. F-Droid must build both, against one FFmpeg (option 1 in [NATIVE_LIBS.md](NATIVE_LIBS.md)). |
| One APK per ABI | **Open.** All ABI splits share one version code. F-Droid needs a different code per ABI, for example `versionCode * 10 + abi`. |
| Non-free network services | YouTube links go through NewPipe Extractor, so the listing needs the `NonFreeNet` anti-feature. OpenSubtitles search is off in F-Droid builds, because they have no API key. |

## Draft `metadata/io.github.priyanshukv06.player.yml`

```yaml
Categories:
  - Multimedia
License: GPL-3.0-only
SourceCode: https://github.com/Priyanshukv06/open-video-player
IssueTracker: https://github.com/Priyanshukv06/open-video-player/issues
Changelog: https://github.com/Priyanshukv06/open-video-player/releases

AntiFeatures:
  NonFreeNet:
    en-US: Plays YouTube links through NewPipe Extractor.

RepoType: git
Repo: https://github.com/Priyanshukv06/open-video-player.git

Builds:
  - versionName: 0.2.0
    versionCode: 2
    commit: v0.2.0
    subdir: app
    sudo:
      - apt-get update
      - apt-get install -y meson ninja-build nasm autoconf automake libtool pkg-config
    srclibs:
      - nextlib@<tag matching 1.11.1-0.19.0>
      - mpv-android@<tag matching 1.0.0>
    ndk: r27c
    prebuild:
      # 1. Build FFmpeg 8 (libavcodec 63) once for the four ABIs.
      # 2. Build NextLib's media3ext and mpv-android against that FFmpeg.
      # 3. Publish both AARs to mavenLocal and add mavenLocal() first in settings.gradle.kts.
      - echo "fill in from the NextLib and mpv-android build scripts"
    scandelete:
      - '*.so'
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags ^v[0-9.]+$
CurrentVersion: 0.2.0
CurrentVersionCode: 2
```

## Source of the native libraries

| Library | Maven artifact | Source |
|---|---|---|
| NextLib (FFmpeg decoders for Media3) | `io.github.anilbeesetti:nextlib-media3ext:1.11.1-0.19.0` | <https://github.com/anilbeesetti/nextlib> |
| libmpv | `io.github.marlboro-advance:mpv-android:1.0.0` | <https://github.com/marlboro-advance/mpv-android> |

Both repositories carry their own build scripts. The work left is one script that builds FFmpeg once and points both at it, and the version-code scheme per ABI. After that the recipe can go to fdroiddata.
