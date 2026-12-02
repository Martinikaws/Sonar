<p align="center">
  [LOGO] placeholder: replace with the Sonar logo
</p>

<h1 align="center">Sonar</h1>

<p align="center">
  Sonar is a fork of Square (https://github.com/Lelonio/Square) by Lelonio, GPL-3.0. Sonar adds YouTube Music as an audio source and a one-screen settings panel.
</p>

<p align="center">
  An unofficial Android music client for Spotify Premium and YouTube Music,
  built in Liquid Glass.
</p>

<p align="center">
  <a href="https://github.com/Martinikaws/Sonar/releases/latest"><img src="https://img.shields.io/github/v/release/Martinikaws/Sonar?label=release" alt="Latest release"></a>
  <a href="https://github.com/Martinikaws/Sonar/releases"><img src="https://img.shields.io/github/downloads/Martinikaws/Sonar/total" alt="Downloads"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84" alt="Android 8.0 or later">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/Martinikaws/Sonar" alt="Licence"></a>
</p>

<p align="center">
  <a href="#download"><b>Download</b></a> ·
  <a href="#features"><b>Features</b></a> ·
  <a href="#first-launch"><b>First launch</b></a> ·
  <a href="#faq"><b>FAQ</b></a> ·
  <a href="#help-and-feedback"><b>Telegram community</b></a> ·
  <a href="docs/DEVELOPMENT.md"><b>Building</b></a>
</p>

| Player | Lyrics | Effects |
| :---: | :---: | :---: |
| ![The player](docs/screenshots/player-2.png) | ![Synced lyrics](docs/screenshots/lyrics-2.png) | ![The effects panel](docs/screenshots/effects-2.png) |
| **Artist** | **Album** | **Glass settings** |
| ![An artist's page](docs/screenshots/artist-2.png) | ![An album](docs/screenshots/album-2.png) | ![The glass settings](docs/screenshots/glass-3.png) |

## Features

### Two sources, one app

- **Spotify or YouTube Music**, chosen at first launch and switchable in the
  settings. Home, search, the library and the player work the same on both.
- **Spotify**: your own account, with its playlists, library and Connect
  devices. Needs Premium.
- **YouTube Music**: the whole catalogue and the music videos, with no account
  needed. Sign in with Google to bring in your playlists, albums and followed
  artists.

### Player

- The cover or the song's looping canvas video behind the controls.
- Music videos: switch from the song to its video in place, without losing the
  queue or the position, and keep watching in picture-in-picture.
- Radio from any song, and autoplay of similar songs when the queue ends.
- Crossfade between songs, with an option to skip trailing silence.
- AutoMix analyzes beats in adjacent Spotify tracks and lets you edit and save
  transition plans with cues and overlap. Applying saved plans during playback
  and previewing transitions are still pending.
- Live internet radio with station search, favorites and recently played stations.
- Sleep timer: after 5 to 60 minutes or at the end of the song, fading out
  before it stops.

### Audio effects

- Speed and pitch, each on its own, plus reverb.
- Presets, so "slowed + reverb" is one tap on any song.
- Karaoke: turn the voice down.
- Streaming quality that follows the connection, or a fixed one.
- The player shows the audio format and bitrate when available.
- Battery and mobile data saver options, a player restart action, and optional
  15-second headset seek controls for podcasts.

### Lyrics

- Synced lyrics, word by word where they exist and line by line otherwise.
- Translation into your language, under the original lines.
- Genius lyrics and a link to the matching Genius page when available.
- Optional player haptics and a setting to keep the screen on during lyrics.

### Library and discovery

- Playlists, albums, artists and liked songs. Create, rename and delete
  playlists, add and remove songs, pin favourites, follow artists.
- A home page of shelves made for you, a **New** tab with releases and charts,
  and a **Radio** tab of stations, moods and genres.
- Search, with your recent searches kept (swipe one away to remove it).
- The music already on your phone, in a Local files shelf.
- On-device playlists, Spotify and YouTube Music playlist import by link,
  and manual ordering of pinned playlists.
- Hide songs or ban artists from queues and radio, and undo those choices in Settings.
- Spotify Home filters for music and podcasts, a shelf for new releases from
  followed artists, and a listening recap by month, year or all time.

### Devices and transfer

- Find and join nearby Jams on the same local network.
- Discover Cast and Sonos devices in the output picker and use matching Spotify
  Connect outputs.
- Transfer a YouTube Music sign-in between phones on the same Wi-Fi with Pass.
- Import supported settings, sessions, local playlists and matching account
  history from an encrypted Astral export.

### Offline

- Download playlists, albums and songs, from either source. A song kept by two
  playlists is downloaded once.
- Downloads over Wi-Fi only, and automatic downloads of your liked songs.
- Offline mode: play only what is on the phone.

### Spotify extras

- A **Connect** device: send playback to Sonar from any other device, and
  control your other devices from it.
- What your friends are listening to.
- Similar playlists at the end of each playlist.
- Song credits: performers, writers and producers.
- What you play is saved to your listening history, as it would be anywhere
  else you listen.
- Spotify links can open straight in Sonar.

### Android Auto

- Browse playlists, recently played and downloads, search by voice, like a song
  or start a radio from the car.

### Look and language

- Every control, the tab bar, the player, the sheets and the menus are made of
  one refracting glass. Blur, refraction and tint are adjustable, with a lighter
  mode for slower phones.
- Choose English or Italiano independently of the phone's language.
- Looks settings for cover colors, a custom accent, cover rotation and which
  player controls to show.
- Opt-in Apple Music animated artwork for matching releases and a wider
  layout for tablets and other large windows.

### Extensions and Modules

- Browse the extension catalog and manage checksum-verified packages from the
  catalog, a file or an HTTPS URL.
- Open Modules for BackMusic artwork and spectrum or waveform visualization
  on supported playback.

## Download

TODO: Sonar Orion Store listing not set up.

Or

Download the APK from the [latest release](https://github.com/Martinikaws/Sonar/releases/latest)
and install it. Sonar needs Android 8.0 or later.

Sonar updates itself: it checks for new releases and installs them from the
settings. It is not on the Play Store and cannot be; see the
[disclaimer](#disclaimer).

<details>
<summary><b>The first minutes after installing are slower</b></summary>

Android takes a while to optimise a freshly installed app, and until it does
the interface is noticeably slower. To do it straight away, open the app once
and give it a few seconds, then run this with the phone connected:

```bash
adb shell cmd package compile -m speed-profile -f app.sonar
```

Run before the app has been opened, the command finds nothing to compile.

</details>

## First launch

Sonar first asks where the music should come from. You can change it later in
the settings.

- **YouTube Music** plays straight away. Signing in with Google, from the
  settings, is optional.
- **Spotify** needs a Premium account and a few minutes of guided setup: you
  sign in, then register a free app of your own in Spotify's developer
  dashboard and paste its client ID. Search and a few other features go
  through Spotify's Web API, which limits requests per app, so with your own
  app the limit is yours alone. The setup walks you through every step.

## FAQ

**Sonar does not appear in Android Auto.**
Android Auto only lists apps installed from the Play Store. Turn on "Unknown
sources" in Android Auto's developer settings and Sonar shows up.

**Can I use a free Spotify account?**
No. A free account can sign in, but Spotify only streams to a client like this
one with Premium. YouTube Music works with no account at all.

**YouTube Music search works, but songs do not play.**
YouTube changes how its streams are served every so often. Update to the
latest release, which is usually where the fix is.

## Disclaimer

Sonar is not affiliated with, endorsed by or connected to Spotify or Google.
Both sources are used on terms they do not offer: Sonar re-implements
Spotify's protocol, which Spotify's Terms of Service forbid, and reads YouTube
Music through the private endpoints its own web client uses. It cannot be
published on the Play Store, and you use it at your own risk. There is no
warranty of any kind; see the licence.

## Help and feedback

- **Telegram community**: TODO: Sonar channel not set up.
- **Release announcements**: TODO: Sonar channel not set up.
- **Questions** (how something works, how to set it up): [Discussions, Q&A](https://github.com/Martinikaws/Sonar/discussions/categories/q-a)
- **Ideas and requests**: [Discussions, Ideas](https://github.com/Martinikaws/Sonar/discussions/categories/ideas)
- **Something broken**: [open an issue](https://github.com/Martinikaws/Sonar/issues/new/choose). If the app closed or froze, attach a report from Settings → About → Save a report.

The same two links are in the app, under Settings → About.

## Support

Sonar is free and has no ads. If it is useful to you, you can support its
development on TODO: Sonar support link not set up.

## Credits

| Project | Licence | How it is used |
| --- | --- | --- |
| [librespot](https://github.com/librespot-org/librespot) | MIT | The Spotify engine. `librespot-core`, `librespot-playback` and `librespot-connect` are vendored with local patches. |
| [Spotify Web Playback SDK](https://developer.spotify.com/documentation/web-playback-sdk) | Spotify Developer Terms | Playback for accounts Spotify refuses audio keys, through the listener's own developer app. |
| [Metrolist](https://github.com/mostafaalagamy/Metrolist) | GPL-3.0 | Its InnerTube client, vendored as [`innertube/`](innertube/), because it is published nowhere else. Powers the signed-in YouTube Music library. |
| [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) | GPL-3.0 | Anonymous YouTube Music search and stream URLs. |
| [lossless.wtf](https://lossless.wtf) | n/a | Synced lyrics timed to the word, asked first on both sources. |
| [LrcLib](https://lrclib.net) | n/a | Synced lyrics for the YouTube Music source, over its open API. |
| [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics) | AGPL-3.0 | The lyrics animation, ported to Compose by [@donutnotnut](https://github.com/donutnotnut) in [#50](https://github.com/Lelonio/Square/discussions/50). |
| [Bungee](https://github.com/kupix/bungee) | MPL-2.0 | Time stretching, fetched at build time. |
| [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | Apache-2.0 | The glass material; the catalog components are copied with their notice. |
| [Manrope](https://github.com/googlefonts/manrope) | [SIL OFL 1.1](app/src/main/assets/licenses/Manrope-OFL.txt) | Interface font for the Astral look. |
| [Lucide Icons](https://lucide.dev/license) | ISC / MIT | App icons. |
| [ebur128](https://github.com/sdroege/ebur128) | MIT | Loudness of local files, so they play at the level of the streamed tracks. |
| librespot-java | Apache-2.0 | The listening-event format, re-implemented from its `EventService` rather than copied. |
| [go-librespot](https://github.com/devgianlu/go-librespot) and [go-librespot-termux](https://github.com/SEKY443/go-librespot-termux) | GPL-3.0 | The remote sleep timer's command and state fields, the check on truncated audio keys, and how Spotify's DJ is resolved and voiced (the session service, `client-tts`, the narration metadata), re-implemented from their findings rather than copied. |

## Building from source

Requirements, build steps, signing, the architecture and notes on the code are
in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Licence

GPL-3.0-or-later. See [LICENSE](LICENSE).

The lyrics view,
[`LyricsView.kt`](app/src/main/java/app/sonar/ui/player/LyricsView.kt),
is ported from Spicy Lyrics and stays under AGPL-3.0, combined with the rest as
section 13 of both licences allows.

## Star History

<a href="https://www.star-history.com/?repos=Martinikaws%2FSonar&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=Martinikaws/Sonar&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=Martinikaws/Sonar&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=Martinikaws/Sonar&type=date&legend=top-left" />
 </picture>
</a>
