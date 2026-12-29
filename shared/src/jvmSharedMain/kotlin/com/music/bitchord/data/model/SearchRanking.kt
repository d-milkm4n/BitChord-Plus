package com.music.bitchord.data.model

import java.text.Normalizer
import java.util.Locale

/**
 * Fork Smart Search ranking for the featured ("destacado") result.
 *
 * The featured card is whatever the query most plainly names, so an exact
 * artist, album or song always leads and a playlist that merely starts
 * with the query never does. Searching "the weeknd" features The
 * Weeknd's profile, not "THE WEEKND SETLIST MALAYSIA": that playlist
 * only shares a prefix with the query, and a shared prefix is not an
 * exact match however the rows arrived (YouTube, the unified
 * library/addon merge, or the Spotify playlists prepended in the UI).
 *
 * Kept here, away from the composable, so the ranking can be read and
 * tested on its own. The committed search and the live typeahead
 * suggestions both rank through these functions, so the featured card
 * cannot change its mind between typing and pressing Enter.
 */

/** Normalised for matching: case, accents and a leading "the" never decide. */
fun normalizeSearchText(text: String): String {
    val stripped = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        // Letters of every script survive: folding a non-Latin name to
        // nothing would make every such name "match" every other.
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
    return stripped.removePrefix("the ").trim()
}

/**
 * Words that only say which edition of the same release a title is.
 * "GUTS (spilled)" and "After Hours Deluxe" are still the album that
 * was asked for; "The Weeknd Setlist Malaysia" is a different thing
 * that happens to start with the artist's name, and its extra words
 * are not in this set.
 */
private val EDITION_WORDS = setOf(
    "deluxe", "expanded", "edition", "remaster", "remastered",
    "anniversary", "explicit", "clean", "version", "bonus",
    "single", "ep", "spilled",
)

/** True when [longer] is [shorter] plus nothing but edition words. */
private fun isEditionOf(shorter: String, longer: String): Boolean {
    if (!longer.startsWith("$shorter ")) return false
    return longer.removePrefix("$shorter ").split(' ').all { it in EDITION_WORDS }
}

/** [candidate] with its parenthesised/bracketed asides removed. */
private fun withoutAsides(candidate: String): String =
    candidate.replace(Regex("\\([^)]*\\)|\\[[^\\]]*\\]"), " ")

/**
 * How well [candidate] answers [query]: 4 exact, 3 the same title in
 * another edition ("GUTS" vs "GUTS (spilled)", "Timeless" vs
 * "Timeless (feat. Playboi Carti)"), 2 starts with it, 1 contains it,
 * 0 no match. Only 3 and 4 may take the featured card; a 2 is a
 * prefix, and a prefix is how a stranger's playlist used to win.
 */
fun searchMatchQuality(query: String, candidate: String): Int {
    val q = normalizeSearchText(query)
    val c = normalizeSearchText(candidate)
    if (q.isEmpty() || c.isEmpty()) return 0
    return when {
        c == q -> 4
        normalizeSearchText(withoutAsides(candidate)) == q -> 3
        isEditionOf(q, c) || isEditionOf(c, q) -> 3
        c.startsWith("$q ") || q.startsWith("$c ") -> 2
        c.contains(q) -> 1
        else -> 0
    }
}

/** The songs in [rows], promoted card included, in arrival order. */
private fun songsOf(rows: List<SearchResult>): List<Song> = rows.mapNotNull {
    when (it) {
        is SearchResult.TopTrack -> it.song
        is SearchResult.Track -> it.song
        is SearchResult.Browse -> null
    }
}

/** Every name [song] is credited to, lead first. */
private fun creditedNames(song: Song): List<String> =
    song.artists.map { it.name }.ifEmpty {
        song.artist.split(',', '&').map { it.trim() }
    }

/**
 * True when the query names this song by artist and title together
 * ("the weeknd blinding lights"), in either order. The query has to
 * say more than the artist alone or the title alone, or an exact
 * artist search would be read as naming whichever of their songs
 * shares their name.
 */
private fun isArtistAndSongQuery(query: String, song: Song): Boolean {
    val q = normalizeSearchText(query)
    val title = normalizeSearchText(song.title)
    if (title.length < 3 || q == title) return false
    if (!" $q ".contains(" $title ")) return false
    return creditedNames(song).any { name ->
        val artist = normalizeSearchText(name)
        artist.length >= 2 && q != artist && " $q ".contains(" $artist ")
    }
}

/**
 * The browse result that deserves the featured card, or null when a
 * song should lead (or nothing has earned the card).
 *
 * In order: an exact/near-exact artist; then, by quality, an exact
 * song (or the song an artist+title query names) over an exact album
 * over a near-exact song over a near-exact album; and only then a
 * playlist whose whole title is exactly what was typed. A playlist
 * is never featured for starting with or containing the query, so no
 * foreign playlist can outrank the artist, album or song the query
 * actually names. Ties keep arrival order, which is the backend's
 * own ranking.
 */
/** The artist credited in an album subtitle («Album • Ariana Grande • 2016»). */
private fun albumArtistOf(item: BrowseItem): String = item.subtitle
    .split('•', '·')
    .map { it.trim() }
    .firstOrNull { part ->
        part.isNotBlank() &&
            !Regex("""\b(19|20)\d{2}\b""").containsMatchIn(part) &&
            normalizeSearchText(part) !in setOf(
                "album", "single", "sencillo", "ep", "playlist",
            )
    }
    .orEmpty()

fun smartTopBrowseResult(rows: List<SearchResult>, query: String): SearchResult.Browse? {
    val q = normalizeSearchText(query)
    if (q.isEmpty()) return null
    val browse = rows.filterIsInstance<SearchResult.Browse>()
    fun best(type: BrowseType): Pair<SearchResult.Browse, Int>? = browse
        .withIndex()
        .filter { it.value.item.type == type }
        .map { it.index to (it.value to searchMatchQuality(query, it.value.item.title)) }
        .sortedWith(
            compareByDescending<Pair<Int, Pair<SearchResult.Browse, Int>>> { it.second.second }
                .thenBy { it.first },
        )
        .firstOrNull()?.second

    val songs = songsOf(rows)
    val songQuality = songs.maxOfOrNull { searchMatchQuality(query, it.title) } ?: 0
    val exactSong = songs.firstOrNull { searchMatchQuality(query, it.title) == 4 }
    val album = best(BrowseType.ALBUM)
    val albumArtist = album?.let { albumArtistOf(it.first.item) }.orEmpty()

    best(BrowseType.ARTIST)?.takeIf { it.second >= 3 }?.let { artist ->
        // Fork v1.0.0 (88): «dangerous woman» featured a random
        // account that happens to carry that name — every channel
        // is typed ARTIST, profiles included — over Ariana's album
        // and its title track, both exact. An exact name alone no
        // longer pre-empts an exact album plus its exact title
        // track by somebody else, nor does a profile («Profile •
        // @handle») pre-empt an exact album or song. A self-titled
        // album still belongs to its artist: searching the artist
        // features the artist.
        val subtitle = artist.first.item.subtitle.lowercase(Locale.ROOT)
        val profileLike = "@" in subtitle ||
            listOf("profile", "perfil", "profil", "profilo").any { it in subtitle }
        val exactAlbumAndSong = album?.second == 4 && songQuality == 4 &&
            normalizeSearchText(albumArtist) != q
        val profileOverExact = profileLike &&
            (album?.second == 4 || songQuality == 4)
        if (!exactAlbumAndSong && !profileOverExact) return artist.first
    }
    if (songs.any { isArtistAndSongQuery(query, it) }) return null
    // The album and its title track share the exact name: the
    // release is what the query names («dangerous woman» is
    // Ariana's album), so the album takes the card.
    if (album != null && album.second == 4 && exactSong != null &&
        creditedNames(exactSong).any {
            normalizeSearchText(it) == normalizeSearchText(albumArtist)
        }
    ) {
        return album.first
    }
    if (songQuality == 4) return null
    if (album != null && album.second == 4) return album.first
    if (songQuality == 3) return null
    if (album != null && album.second == 3) return album.first
    return best(BrowseType.PLAYLIST)?.takeIf { it.second == 4 }?.first
}

/**
 * The song that deserves the featured card when no browse result took
 * it: an exact title first, then the song an artist+title query
 * names, then a near-exact title, and only then YouTube's own
 * promoted top track. Null when the rows hold no song at all.
 */
fun smartTopSongResult(rows: List<SearchResult>, query: String): Song? {
    val songs = songsOf(rows)
    songs.firstOrNull { searchMatchQuality(query, it.title) == 4 }?.let { return it }
    songs.firstOrNull { isArtistAndSongQuery(query, it) }?.let { return it }
    songs.firstOrNull { searchMatchQuality(query, it.title) == 3 }?.let { return it }
    return rows.filterIsInstance<SearchResult.TopTrack>().firstOrNull()?.song
}
