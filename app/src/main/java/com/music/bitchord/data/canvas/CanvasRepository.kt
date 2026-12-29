package com.music.bitchord.data.canvas

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.canvas.normalizeForMatch
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Finds the looping video that belongs behind a track's or a release's cover
 * art — Spotify's Canvas, Apple's motion artwork.
 *
 * Four sources, asked in turn until one answers. They cover genuinely
 * different ground rather than being four routes to the same catalogue:
 * Apple has the most, Tidal has square covers on a lot of what Apple misses,
 * the community index is the only one that reaches back catalogue, and
 * Spotify has the original Canvas but needs the listener's own session
 * cookie to reach (see [SpotifyCanvas]) and is a free no-op without one.
 * Spotify goes last by default even once it's set up: it's the heaviest of the
 * four to reach (an offscreen WebView, not just a request) and the other three
 * between them already cover most of what it would have answered. The Spotify
 * integration setting can deliberately put it first when its original Canvas
 * is more important to the listener than that lookup cost.
 *
 * Every one of them is a public endpoint belonging to someone else, reached
 * without an account, and all of them will confidently answer a search with
 * the wrong record. So the shape of this is: ask, then re-check the answer
 * against what was asked for ([CanvasArtwork.matches]), and treat any failure
 * — network, parse, mismatch — as simply no canvas. The still art is always
 * underneath, so nothing here can break the player or the album page.
 *
 * Results are cached, misses included: nothing having a canvas is the common
 * case, and without negative caching every revisit would pay for three
 * lookups again to learn the same thing.
 */
object CanvasRepository {

    private const val TAG = "CanvasRepository"
    private const val CACHE_SIZE = 64

    /**
     * A settled answer for one track or release.
     *
     * [withAlbum] records whether the album name was known when this was
     * worked out. It is the one thing that can turn a miss into a hit later:
     * the album is what makes the catalogue searches land, and on the player
     * it resolves a beat after the track starts. A miss reached without it is
     * therefore provisional; everything else is final.
     */
    private class Entry(val artwork: CanvasArtwork?, val withAlbum: Boolean, val atMs: Long = System.currentTimeMillis())

    private val cache = object : LinkedHashMap<String, Entry>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) =
            size > CACHE_SIZE
    }

    // Skipping through a queue fires a lookup per track. Serialising them
    // keeps three providers' worth of requests off the wire at once, and means
    // a track that was already resolved by the time its turn comes up is
    // answered from the cache instead of fetched again.
    private val lock = Mutex()

    /**
     * The canvas for [song], or null when there isn't one. Never throws.
     *
     * A local file with no catalogue identity (no [Song.videoId]) is answered
     * as a miss without a request — there is nothing to search on.  Downloaded
     * tracks carry a videoId and full metadata, so they get the same canvas
     * lookup as streaming ones; network guards live in the caller
     * ([NowPlayingScreen], which checks [AppSettings.canvasOverCellular]).
     */
    suspend fun canvasFor(song: Song): CanvasArtwork? {
        // Only skip when there is no catalogue identity to search on.
        if (song.videoId.isBlank() && (song.localUri != null || song.localPath != null)) return null

        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        // Fork v9: never search on a placeholder artist. While the real
        // credit is still loading the byline can read "Canción"/"Unknown
        // artist", and a title-only search is how the wrong artist's canvas
        // got in. Uncached, so the lookup runs again once the artist lands.
        if (title.isBlank() || artist.isBlank() || artist.isPlaceholderArtist()) return null

        // Keyed on the track alone. The album is deliberately not part of
        // this: it arrives after the player opens, and keying on it made the
        // late arrival look like a different question and run the whole chain
        // a second time. [reusable] decides when the earlier answer still
        // stands instead.
        val album = song.albumName
        val spotifyFirst = AppSettings.effectivePrioritizeSpotifyCanvas.value
        val spotifyDisabled = AppSettings.disableSpotifyCanvas.value
        // Keyed on song + normalised title + artist: a canvas settled under
        // one credit can never be served for another.
        val key = cacheKey(
            "song|${song.videoId}|${title.normalizeForMatch()}|${artist.normalizeForMatch()}",
            spotifyFirst, spotifyDisabled,
        )
        val wantDurationMs = song.durationMillis().takeIf { it > 0 }

        return resolve(key, album != null) {
            suspend fun chain(withAlbum: String?): CanvasArtwork? =
                if (spotifyFirst) {
                    firstHit(
                        { if (AppSettings.disableSpotifyCanvas.value) null else SpotifyCanvas.search(title, artist, withAlbum) },
                        { AppleMusicCanvas.search(title, artist, withAlbum) },
                        { TidalCanvas.search(title, artist, withAlbum) },
                        { CommunityCanvas.search(title, artist, withAlbum) },
                    ) { it.matches(title, artist, album, wantDurationMs) }
                } else {
                    firstHit(
                        { AppleMusicCanvas.search(title, artist, withAlbum) },
                        { TidalCanvas.search(title, artist, withAlbum) },
                        { CommunityCanvas.search(title, artist, withAlbum) },
                        { if (AppSettings.disableSpotifyCanvas.value) null else SpotifyCanvas.search(title, artist, withAlbum) },
                    ) { it.matches(title, artist, album, wantDurationMs) }
                }
            // The album usually helps the catalogue searches land, but a
            // localised or single-edition album name can also bury the hit;
            // one retry without it before settling for a miss.
            chain(album) ?: if (album != null) chain(null) else null
        }
    }

    /**
     * The animated covers the lyrics share can offer for [song], by source.
     *
     * Starts from the clip the player is already showing ([cached]) — that is
     * the one the listener has seen, and it was found with the album in hand,
     * which is what lets Apple's search land. Searching again here without it
     * was turning the player's own clip down. Whatever source the player's
     * clip didn't come from is then looked up on its own, Apple and Spotify
     * each, rather than first-hit-wins. A clip from Tidal or the community
     * index comes back under [CanvasSource.OTHER]. Each search is held to
     * [CanvasArtwork.matches].
     */
    suspend fun shareClipsFor(song: Song): Map<CanvasSource, CanvasArtwork> = coroutineScope {
        val playing = cached(song)
        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        if (title.isBlank() || artist.isBlank() || artist.isPlaceholderArtist()) {
            return@coroutineScope playing?.let { mapOf(it.source to it) }.orEmpty()
        }
        val album = song.albumName ?: playing?.album
        fun CanvasArtwork?.ok() = this?.takeIf { it.matches(title, artist, album) }
        val apple = async(Dispatchers.IO) {
            if (playing?.source == CanvasSource.APPLE) playing
            else runCatching { AppleMusicCanvas.search(title, artist, album) }.getOrNull().ok()
        }
        val spotify = async(Dispatchers.IO) {
            when {
                AppSettings.disableSpotifyCanvas.value -> null
                playing?.source == CanvasSource.SPOTIFY -> playing
                else -> runCatching { SpotifyCanvas.search(title, artist, album) }.getOrNull().ok()
            }
        }
        buildMap {
            if (playing?.source == CanvasSource.OTHER) put(CanvasSource.OTHER, playing)
            apple.await()?.let { put(CanvasSource.APPLE, it) }
            spotify.await()?.let { put(CanvasSource.SPOTIFY, it) }
        }
    }

    /**
     * A canvas already worked out for [song], without going near the network.
     *
     * Lets a caller paint what it knows before it starts waiting on anything —
     * reopening the player on a track resolved a minute ago should not go
     * through the settling delay again to arrive back at the same clip.
     */
    fun cached(song: Song): CanvasArtwork? {
        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        if (title.isBlank() || artist.isBlank() || artist.isPlaceholderArtist()) return null
        val key = cacheKey(
            base = "song|${song.videoId}|${title.normalizeForMatch()}|${artist.normalizeForMatch()}",
            spotifyFirst = AppSettings.effectivePrioritizeSpotifyCanvas.value,
            spotifyDisabled = AppSettings.disableSpotifyCanvas.value,
        )
        // Re-checked against the song as it stands now, not as it stood when
        // the entry settled: a credit that loaded late must not inherit a
        // canvas chosen without it.
        return synchronized(cache) { cache[key]?.artwork }
            ?.takeIf { it.matches(title, artist, song.albumName, song.durationMillis().takeIf { d -> d > 0 }) }
            ?.takeUnless { AppSettings.disableSpotifyCanvas.value && it.source == CanvasSource.SPOTIFY }
    }

    /** Byline placeholders shown while the real credit loads — not an artist. */
    private fun String.isPlaceholderArtist(): Boolean =
        normalizeForMatch() in PLACEHOLDER_ARTISTS

    private val PLACEHOLDER_ARTISTS = setOf(
        "unknown artist", "artista desconocido", "song", "cancion", "track",
        "audio", "unknown", "desconocido",
    )

    /**
     * The animated cover for a release, for the album page's header artwork.
     *
     * Apple Music motion artwork only — Fork: the album cover must never
     * play a Spotify Canvas (or any other source's clip); if Apple has no
     * animated cover for the release, the still artwork stands. The player,
     * lock screen, widget and Stories keep every source.
     *
     * A separate lookup rather than the first track's: Apple hangs motion
     * artwork off the album, so asking for it directly is both fewer
     * requests and a better match than picking a song and hoping it sits on
     * the right edition.
     */
    suspend fun canvasForAlbum(album: String, artist: String): CanvasArtwork? {
        val name = album.cleaned()
        val credit = artist.cleaned()
        if (name.isBlank() || credit.isBlank()) return null

        return resolve("album-apple|$name|$credit", withAlbum = true) {
            firstHit(
                { AppleMusicCanvas.searchAlbum(name, credit) },
            ) { it.matches(name, credit, name) }
        }
    }

    /**
     * Apple's animated cover reached through one track of the album, for
     * when the album lookup itself misses. Apple only, like
     * [canvasForAlbum] — never a Spotify Canvas on the album page.
     */
    suspend fun animatedCoverForAlbumTrack(song: Song, album: String): CanvasArtwork? {
        val title = song.title.cleaned()
        val artist = song.artist.cleaned()
        if (title.isBlank() || artist.isBlank() || artist.isPlaceholderArtist()) return null
        val name = album.cleaned().ifBlank { song.albumName }
        val wantDurationMs = song.durationMillis().takeIf { it > 0 }
        return resolve(
            "album-track-apple|${song.videoId}|${title.normalizeForMatch()}|${artist.normalizeForMatch()}",
            withAlbum = name != null,
        ) {
            firstHit(
                { AppleMusicCanvas.search(title, artist, name) },
            ) { it.matches(title, artist, name, wantDurationMs) }
        }
    }

    /** Provider settings are part of the question, not just the search order. */
    private fun cacheKey(base: String, spotifyFirst: Boolean, spotifyDisabled: Boolean): String =
        "$base|spotifyFirst=$spotifyFirst|spotifyDisabled=$spotifyDisabled"

    private suspend fun resolve(
        key: String,
        withAlbum: Boolean,
        lookUp: suspend () -> CanvasArtwork?,
    ): CanvasArtwork? = lock.withLock {
        synchronized(cache) {
            cache[key]?.let {
                if (it.reusable(withAlbum) &&
                    !(AppSettings.disableSpotifyCanvas.value && it.artwork?.source == CanvasSource.SPOTIFY)
                ) return@withLock it.artwork
            }
        }
        val found = withContext(Dispatchers.IO) { lookUp() }
        if (AppSettings.disableSpotifyCanvas.value && found?.source == CanvasSource.SPOTIFY) return@withLock null
        synchronized(cache) { cache[key] = Entry(found, withAlbum) }
        found
    }

    /**
     * Whether this answer can stand in for a lookup that now knows [withAlbum].
     *
     * A hit is a hit — the album could only have confirmed it. A miss stands
     * too, unless it was reached blind and there is now an album name to try,
     * which is the one case worth spending a second round of requests on.
     */
    private fun Entry.reusable(withAlbum: Boolean): Boolean =
        // A hit is final. A miss only stands for a while: it may have been
        // settled while a provider was down, a token was backing off, or
        // before the listener signed in to Spotify — caching it for the
        // whole session is how a Canvas that exists stays missing.
        artwork != null ||
            (System.currentTimeMillis() - atMs < MISS_TTL_MS && (this.withAlbum || !withAlbum))

    private const val MISS_TTL_MS = 5L * 60 * 1000

    /**
     * The first source that answers with something that survives [accept].
     *
     * Sources are passed unevaluated so each is only reached — and only paid
     * for — if the ones before it came up empty. One that throws is treated as
     * one that found nothing: none of these hosts are ours, and a missing
     * canvas is not worth surfacing as an error.
     */
    private suspend fun firstHit(
        vararg sources: suspend () -> CanvasArtwork?,
        accept: (CanvasArtwork) -> Boolean,
    ): CanvasArtwork? {
        for (source in sources) {
            val found = runCatching { source() }
                .onFailure { Log.d(TAG, "source failed: ${it.message}") }
                .getOrNull()
                ?: continue
            if (!accept(found)) {
                Log.d(TAG, "rejected '${found.title}' by '${found.artist}'")
                continue
            }
            return found
        }
        return null
    }

    /**
     * YouTube Music titles carry packaging the catalogue services never see —
     * "| Official Video", bracketed tags, "(Lyrical)". Searching with it finds
     * nothing and matching against it rejects everything, so it comes off
     * before either. Same treatment as the lyrics lookup gives it.
     */
    private fun String.cleaned(): String = replace(FEATURE_PAREN, " ")
        .replace(NOISE, " ")
        .substringBefore(" | ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .ifBlank { this }

    // "(con Flo Milli)" / "(com …)" / "(avec …)": YouTube Music localises
    // the feature credit; catalogue services never carry it in the title,
    // so searching or matching with it loses the Canvas.
    private val FEATURE_PAREN = Regex(
        """[\(\[]\s*(?:feat\.?|ft\.?|featuring|with|con|com|avec|mit|junto a)\b[^)\]]*[\)\]]""",
        RegexOption.IGNORE_CASE,
    )

    private val NOISE = Regex(
        """\((?:from|official|lyrical|video|audio)[^)]*\)|\[[^]]*]|""" +
            """\b(?:official (?:video|audio|music video)|lyrical|full song|4k video)\b""",
        RegexOption.IGNORE_CASE,
    )
}
