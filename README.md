<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/logo-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="assets/logo-light.svg" />
    <img src="assets/logo-light.svg" width="520" alt="BitChord +" />
  </picture>
</p>

<p align="center">
  <strong>BitChord, plus karaoke that actually works on your phone — and a lot of community polish.</strong>
</p>

<p align="center">
  <em>BitChord, más un karaoke que de verdad funciona en tu móvil — y mucho pulido de la comunidad.</em>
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
Discord and Reddit links will appear here once they exist.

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
