# ArchiveTune for Windows (unofficial desktop port, MVP)

A Windows desktop player for YouTube Music, built with **Compose Multiplatform Desktop** on top of the
original [ArchiveTune](https://github.com/rukamori/ArchiveTune) 16.1.0 code.

> **Status: uncompiled first draft.** It was written without being able to run Gradle (the authoring
> environment blocked Maven repositories). Expect to fix a few compile errors on first build.
> This is an unofficial fork; upstream states it does not support forks. Licensed **GPL-3.0** like the original.

## What is reused vs. new

| Part | Source |
|---|---|
| `core/` – InnerTube / YouTube Music API client, NewPipe signature handling | **Unchanged** from upstream (`rukamori/core`, pure JVM) |
| `lrclib/` – synced lyrics from lrclib.net | **Unchanged** from upstream (`rukamori/lyrics`) |
| `desktop/` – UI, queue, playback, library | **New** (Compose Desktop + VLC), replacing the Android app layer (Hilt, Media3, Room, Android Compose) |

## Features (MVP)

Search songs (with suggestions) · play with YouTube Music radio autoplay · queue (play next / add / remove) ·
shuffle / repeat · seek & volume · live synced lyrics (click a line to seek) · liked songs and history
(saved to `%APPDATA%\ArchiveTune\library.json`).

Not ported yet: sign-in/account library, albums/artists/home pages, downloads, equalizer, Discord/Last.fm,
Spotify import, backups, media keys/system tray.

## Build & run on Windows

Prerequisites: **JDK 21** (64-bit) and **64-bit VLC 3.x** (videolan.org), which does the audio decoding.

```bat
gradlew.bat :desktop:run
gradlew.bat :desktop:packageExe     :: installer in desktop\build\compose\binaries\
gradlew.bat :desktop:packageMsi
```

No local toolchain? Push this folder to a GitHub repo and run the **Build Windows installer** workflow
(`.github/workflows/windows.yml`); the installer appears as a build artifact.

## If the first build fails

* Plugin/version error mentioning Compose or Kotlin → in `gradle/libs.versions.toml`, set
  `compose-multiplatform` to the newest release supporting your Kotlin version (the Kotlin/Ktor/OkHttp
  versions are copied from upstream and should stay).
* `Unresolved reference` in `desktop/` → the upstream API may differ slightly from what was read;
  the calls are small (`YouTube.search`, `YouTube.player`, `NewPipeUtils`, `LrcLib.getLyrics`).
* "VLC was not found" banner → install 64-bit VLC (match the JVM's bitness).
* Some tracks fail to play → YouTube changes often; `StreamResolver.kt` tries several clients like the Android app.
  Upstream's `utils/YTPlayerUtils.kt` shows additional fallbacks (PoToken, auth) that can be ported.
