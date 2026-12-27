<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/logo-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="assets/logo-light.svg" />
    <img src="assets/logo-light.svg" width="520" alt="BitChord +" />
  </picture>
</p>

<p align="center">
  <strong>BitChord, plus karaoke that actually works on your phone, a real
  Android Material You option — and a lot of community polish.</strong>
</p>

<p align="center">
  <em>BitChord, más un karaoke que de verdad funciona en tu móvil, la opción
  Material You de Android — y mucho pulido de la comunidad.</em>
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/d-milkm4n/BitChord-Plus"><img src="https://img.shields.io/badge/Get_it_on-Obtainium-6A1B9A?style=for-the-badge" alt="Get it on Obtainium" /></a>
</p>

<p align="center">
  <a href="https://github.com/d-milkm4n/BitChord-Plus/releases"><img src="https://img.shields.io/github/v/release/d-milkm4n/BitChord-Plus?style=flat-square&color=e62117" alt="Latest release" /></a>
  <a href="https://github.com/d-milkm4n/BitChord-Plus/releases"><img src="https://img.shields.io/github/downloads/d-milkm4n/BitChord-Plus/total?style=flat-square&color=e62117" alt="Downloads" /></a>
  <a href="https://github.com/d-milkm4n/BitChord-Plus/stargazers"><img src="https://img.shields.io/github/stars/d-milkm4n/BitChord-Plus?style=flat-square&color=e62117" alt="Stars" /></a>
  <img src="https://img.shields.io/badge/license-GPLv3-e62117?style=flat-square" alt="GPLv3" />
  <img src="https://img.shields.io/badge/Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
</p>

> **Unofficial fork.** BitChord + is a community fork of
> [BitChord](https://github.com/TeamBitChord/BitChord) by
> **TeamBitChord**. All credit for the original app goes to them.
> This fork is not affiliated with or endorsed by TeamBitChord.
> If you like BitChord +, go star the original too. ⭐
>
> *Fork no oficial de BitChord, de TeamBitChord. Todo el mérito de la
> app original es suyo.*

## Why this fork exists

BitChord's karaoke separates a song into real stems (vocals, drums,
bass, instruments) on-device. On slower phones the official app
falls back to vocals-only and hides the instruments. BitChord +
was born on a Pixel 8 Pro that measured 0.81× real time: instead of
giving up, it buffers smartly and lets you sing with the full band.

## What's added

### 🎤 Karaoke with real stems, on any phone
- Instruments are always available — no speed gate. A smart cushion
  buffers ahead so the song never stutters mid-performance.
- Real reconstructed stems (not frequency masks): vocals isolate
  cleanly, and soloing bass or drums actually sounds like bass or drums.
- Stems are cached on disk: replaying a song starts instantly.
- Cancel while loading and the music resumes immediately.
- Karaoke panel on the lock screen, floating over the lyrics.

### 🔎 Smart Search
- Search "The Weeknd" and the artist comes first, not twenty songs.
  Exact artist/album/song matches are ranked where you expect them.
- Optional unified search: YouTube Music, your library and add-ons
  in one list, without duplicates.
- Optional Gemini phrase search ("sad songs from the 2000s") using
  **your own free Gemini API key**, stored only on your phone.
  No key is bundled with the app, and Smart Search works fully
  without one.

### 🧊 Liquid Glass or Material You — your call
BitChord + also focuses on giving Android users a real **Material
You** option, next to the original Liquid Glass look:
- One global style switch — Liquid Glass or Material You frosted,
  tinted — across the player, Settings and the navigation bar.
  Changing it also restyles the lock screen (which keeps its own
  dedicated setting if you want it different).
- Material You surfaces are frosted and tinted with dynamic colour
  from the song's artwork or canvas, and the app can follow your
  system Material You colours.
- Expressive Material You lock screen: squircle card, wavy progress
  bar, tonal pill buttons, a play button that morphs when paused,
  and a frosted, translucent clock — all tinted by the song.

### 🎨 Explore, two ways
- Monochromatic category cards with cut-out artists in duotone
  (BitChord style), or vivid cards with tilted artwork
  (Spotify style). Switch in Settings.
- Mood symbols drawn in the original app's fine dashed-line style.

### 🔒 A lock screen you'll actually use
- Liquid Glass or Material You frosted styles, tinted by the song.
- Customizable shortcuts: flashlight, Now Playing, like, shuffle,
  karaoke, or any app you choose.
- Animated canvas with strict title+artist matching — never the
  wrong song's video.

### ✨ Polish everywhere
- Infinite autoplay queue, smoother AutoMix transitions.
- Star or Spotify-style heart for "like", your choice.
- Adjustable liquid-glass transparency and blur.
- Spotify playlists in Home and search (opt-in).
- Full translations: every new string ships in all supported
  languages, not just English and Spanish.

### 🪟 Widgets, Liquid Glass or Material You
- Renewed home-screen widgets in both styles, with their own
  Settings section: style, opacity/tint/contrast sliders and a
  live preview with the song that's actually playing.
- Wide and tall widgets get Like and Shuffle shortcuts too, not
  just the slim one.
- Optional Spotify Canvas or Apple Music animated cover as the
  widget background (Canvas first when it's enabled), with a
  progress bar that actually moves.

*Widgets renovados en Liquid Glass o Material You, con su propio
apartado en Ajustes, vista previa en vivo con tu canción actual,
Me gusta y Aleatorio también en los anchos y altos, y Canvas de
Spotify o portada animada de Apple Music de fondo.*

### 📸 Share to Stories, Spotify-style
- One Share button, a beautiful card with the cover, title and
  artist — and the Spotify Canvas exported as real video, not a
  frozen frame.
- Pinch-style slider to size the card and the BitChord + logo
  together, keeping proportions.

### 🎬 Video badges, like Spotify
- Songs with a video get Spotify's little video badge everywhere:
  Home, playlists and albums.
- Settings switches to hide the video badge and the explicit badge.

### 🎙️ Voice search
- A minimal voice-search button, fully integrated in search.

### 🫧 Sliders and switches that match your style
- Opacity, tint and tonal-contrast sliders for both Liquid Glass
  and Material You, in Appearance and on the lock screen.
- Pick Material You and the Settings switches become real
  Material You switches, colour and shape included.
- Cast or AirPlay icon, your choice; Transmit opens the output
  menu straight from the lock screen, no unlocking.
- Apple Music animated covers in the album view too, hide
  podcasts, hide navigation-bar labels, tint the mini player
  with the song's colour.

*Compartir en historias con Canvas en vídeo, distintivo de vídeo
como Spotify, búsqueda por voz, sliders e interruptores Material
You, Cast o AirPlay a elegir y portada animada en el álbum.*

## Install

1. Download the latest APK from
   [Releases](https://github.com/d-milkm4n/BitChord-Plus/releases).
2. Install it on your Android phone. BitChord + installs alongside
   the original BitChord — your original app and data stay untouched.
3. Updates install over previous BitChord + versions; no need to
   uninstall.

> Releases are signed with the fork's own key. Android may ask you to
> allow installs from your browser or file manager the first time.

## API keys

Some optional features (Gemini phrase search) use **your own** API
key, entered in Settings and stored encrypted on your device only.
Nothing is sent anywhere except the phrase you type, to Google.
The repository and the APK contain no keys.

## Community

BitChord + is built by listening: feature requests, bug reports and
translation help are welcome in
[Issues](https://github.com/d-milkm4n/BitChord-Plus/issues).

<p align="center">
  <a href="https://github.com/d-milkm4n/BitChord-Plus"><img src="https://img.shields.io/badge/GitHub-BitChord%20%2B-181717?style=for-the-badge&logo=github&logoColor=white" alt="GitHub — BitChord +" /></a>
  <a href="#community"><img src="https://img.shields.io/badge/Discord-coming%20soon-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord — coming soon" /></a>
  <a href="#community"><img src="https://img.shields.io/badge/Reddit-coming%20soon-FF4500?style=for-the-badge&logo=reddit&logoColor=white" alt="Reddit — coming soon" /></a>
</p>

<p align="center">
  <em>Discord and Reddit are on their way — próximamente. The badges
  above will link to the real server and subreddit as soon as they
  exist.</em>
</p>

## Credits & license

- Original app: [BitChord](https://github.com/TeamBitChord/BitChord)
  by TeamBitChord — a modern YouTube Music client with clean
  aesthetics inspired by Apple Music.
- BitChord + is a modified version, distributed under the same
  license: [GNU GPL v3](LICENSE). Source code for every release is
  in this repository.
- Artist artwork in Explore is loaded remotely on your device and
  composed locally; no artist photos are bundled in this repo or
  the APK.
