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
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.music.bitchord.karaoke%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fd-milkm4n%2FBitChord-Plus%22%2C%22author%22%3A%22d-milkm4n%22%2C%22name%22%3A%22BitChord%20%2B%22%7D"><img src="https://img.shields.io/badge/Get_it_on-Obtainium-6A1B9A?style=for-the-badge" alt="Get it on Obtainium" /></a>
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

<p align="center">
  <img src="assets/announcement.svg" alt="BitChord + — Karaoke with real stems, on any phone" />
</p>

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
  Exact artist/album/song matches are ranked where you expect them,
  including a live top result while you type.
- Optional unified search: YouTube Music, your library and add-ons
  in one list, without duplicates.
- Optional Gemini AI Smart Search ("sad songs from the 2000s") using
  **your own free Gemini API key**, stored only on your phone.
  No key is bundled with the app, and Smart Search works fully
  without one.
- Minimal voice search, in the app's own Liquid Glass / Material You
  style.

### 🧊 Liquid Glass or Material You — your call
- One global style switch — Liquid Glass or Material You frosted,
  tinted — across the player, Settings and the navigation bar.
  Changing it also restyles the lock screen (which keeps its own
  dedicated setting if you want it different).
- Transparent menus, with equal sliders for both styles:
  transparency/blur for Liquid Glass, opacity/tint/tonal contrast
  for Material You — in Appearance, on the lock screen and for the
  widgets, with the classic look as the default and a reset button.
- Material You surfaces are frosted and tinted with dynamic colour
  from the song's artwork or canvas, and Settings switches become
  real Material You switches, colour and shape included.
- Expressive Material You lock screen: squircle card, animated wavy
  progress bar, tonal pill buttons and a frosted, translucent
  clock — all tinted by the song.

### 🎨 Explore, two ways
- Monochromatic category cards with cut-out artists in duotone
  (BitChord style), or vivid cards with tilted artwork
  (Spotify style). Switch in Settings.
- Mood symbols drawn in the original app's fine dashed-line style.

### 🔒 A lock screen you'll actually use
- Liquid Glass or Material You frosted styles, tinted by the song,
  with every lock-screen menu matching the player.
- Customizable shortcuts: flashlight, like, shuffle, karaoke,
  Cast/AirPlay, or any app you choose. Transmit opens the output
  menu straight from the lock screen, no unlocking.
- Animated canvas with strict title+artist matching — never the
  wrong song's video.

### 📱 Widgets (beta)
- Renewed home-screen widgets — slim, wide and tall (with the
  up-next queue) — in Liquid Glass or Material You, configured from
  their own Settings category with a live preview of all three
  sizes, using the song that's actually playing.
- Real Liquid Glass on the widgets and their buttons: edge
  refraction, fine chromatic aberration and a thin white border,
  only when Liquid Glass is on.
- Like and shuffle on every size; Spotify Canvas or Apple Music
  animated artwork as the background, animated smoothly; progress
  bar and play/pause always up to date.
- Song-colour tint slider for the slim widget, like the mini
  player pill — and a switch to drop its cover background entirely,
  leaving just the glass capsule over your wallpaper.

### 📸 Share to Stories
- One Share button: a clean card over the Spotify Canvas or the
  Apple Music animated cover, exported as real video so it actually
  moves in Instagram — or an artwork gradient as an image.
- The background follows your Canvas priority setting, the preview
  moves like the final story, and a pinch-style slider sizes the
  card and the BitChord + logo together.

### 🏠 Home and albums, tidier
- Tap any row title to open its full grid; hide podcasts (chip
  included) and navigation-bar labels with one switch each.
- Spotify-style video badge — only on songs with an **official**
  music video, never lyrics or audio videos — plus switches to
  hide the video and explicit badges.
- Popular-track marker next to an album's most-played tracks —
  Apple Music-style dot, star, or none; your choice in Settings.
- Apple Music animated covers in the album view, and a song-colour tint for the mini player.

### 🎬 Video, ambience and polish
- The player background becomes the video itself, blurred live and
  in sync; fullscreen by tapping or rotating, with the quality
  button and the "Best part" pill fading away until you tap again.
- Infinite autoplay queue and smoother AutoMix, with the mix point
  marked on the progress bar ("Mixing").
- Star or Spotify-style heart for "like", Cast or AirPlay icon,
  Spotify playlists in Home and search (opt-in) — your choice.
- App-icon picker with the fork's icons and all the original
  BitChord icons, named in your language.
- Optional Google Drive backup (app-private folder only) and
  one-tap import of downloads from the original BitChord.
- In-app update notice when a new BitChord + release is out.
- Full translations: every new string ships in all supported
  languages, not just English and Spanish.

*En resumen: karaoke con stems reales en cualquier móvil, búsqueda
inteligente, Liquid Glass o Material You con sliders iguales,
Explorar en dos estilos, bloqueo y widgets (beta) renovados,
historias con Canvas o portada animada en vídeo, distintivo solo
para vídeos oficiales, marcador de populares a elegir (punto,
estrella o ninguno)
y mucho pulido.*

## Install

1. Download the latest APK from
   [Releases](https://github.com/d-milkm4n/BitChord-Plus/releases),
   or add this repo to [Obtainium](https://github.com/ImranR98/Obtainium)
   with the button at the top.
2. Install it on your Android phone. BitChord + installs alongside
   the original BitChord — your original app and data stay untouched.
3. Updates install over previous BitChord + versions; no need to
   uninstall.

> Releases are signed with the fork's own key. Android may ask you to
> allow installs from your browser or file manager the first time.

## API keys

Gemini AI Smart Search uses **your own** free API key, entered in
Settings and stored only on your device; the repository and the APK
contain no keys. Last.fm scrobbling works as in the original
BitChord for people who already have a Last.fm API key — Last.fm no
longer issues keys to free accounts, so new users may not be able
to enable it. Nothing is sent anywhere except what the feature
itself needs (your phrase to Google, your scrobbles to Last.fm).

## Community

BitChord + is built by listening: feature requests, bug reports and
translation help are welcome in
[Issues](https://github.com/d-milkm4n/BitChord-Plus/issues).

<p align="center">
  <a href="https://d-milkm4n.github.io/BitChord-Plus/"><img src="https://img.shields.io/badge/Website-BitChord%20%2B-e62117?style=for-the-badge" alt="Website — BitChord +" /></a>
  <a href="https://github.com/d-milkm4n/BitChord-Plus"><img src="https://img.shields.io/badge/GitHub-BitChord%20%2B-181717?style=for-the-badge&logo=github&logoColor=white" alt="GitHub — BitChord +" /></a>
  <a href="https://discord.gg/reuPGdHFR"><img src="https://img.shields.io/badge/Discord-Join%20the%20server-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord — join the server" /></a>
  <a href="https://www.reddit.com/r/BitChordPlus"><img src="https://img.shields.io/badge/Reddit-r%2FBitChordPlus-FF4500?style=for-the-badge&logo=reddit&logoColor=white" alt="Reddit — r/BitChordPlus" /></a>
</p>

<p align="center">
  <em>Join the Discord or r/BitChordPlus on Reddit to chat, request
  features and report bugs.</em>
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
