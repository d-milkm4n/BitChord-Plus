package com.music.bitchord.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.time.LocalDate
import java.util.Locale

/**
 * What Spotify's album footer states under the track list and YouTube Music
 * does not: the full release date (YouTube's header only ever says the year)
 * and the copyright / label line. Either may be absent; absent stays absent
 * rather than being filled in from a guess.
 */
data class AlbumReleaseInfo(
    val releaseDate: LocalDate?,
    val copyright: String?,
)

/**
 * Finds [AlbumReleaseInfo] in Apple's public iTunes catalogue — the same
 * unauthenticated search the artist-art lookup already uses. An album result
 * carries `releaseDate` and `copyright` beside its name, artist, year and
 * track count, and those last three are the proof it is this release and not
 * a same-titled one or another edition: title and artist must match (Apple's
 * " - Single" / " - EP" suffix folded away, as YouTube never writes it), and
 * where YouTube stated a year or the page lists a track count, Apple's must
 * agree. A candidate that fails any of that is skipped, and no candidate at
 * all means no footer date or copyright — the year YouTube did state still
 * shows on its own.
 *
 * Answers are cached per YouTube browse id for the process; a network failure
 * is not an answer and is not cached.
 */
object AlbumReleaseInfoRepository {

    private const val TAG = "AlbumReleaseInfo"
    private const val CACHE_SIZE = 64
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0 Safari/537.36"

    private class Entry(val info: AlbumReleaseInfo?)

    private val cache = object : LinkedHashMap<String, Entry>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) =
            size > CACHE_SIZE
    }

    /**
     * The release info for the album [browseId] billed as [title] by one of
     * [artists] — the header credit and the first track's artist, either of
     * which may be the form Apple bills — or null when Apple has no
     * provably-matching album. [year] is the year
     * YouTube's header stated and [trackCount] the rows on the page; either
     * being unknown (null / 0) simply drops that check. Never throws.
     */
    suspend fun infoFor(
        browseId: String,
        title: String,
        artists: List<String>,
        year: Int?,
        trackCount: Int,
    ): AlbumReleaseInfo? {
        val candidates = artists.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (title.isBlank() || candidates.isEmpty()) return null
        synchronized(cache) { cache[browseId] }?.let { return it.info }
        val entry = withContext(Dispatchers.IO) {
            runCatching { lookup(title, candidates, year, trackCount) }
                .onFailure { DebugLog.d(TAG, "lookup failed for $title: $it") }
                .getOrNull()
        } ?: return null
        synchronized(cache) { cache[browseId] = entry }
        return entry.info
    }

    /** Null is a failed request, not an answer; an [Entry] holding null is. */
    private fun lookup(title: String, artists: List<String>, year: Int?, trackCount: Int): Entry? {
        val term = URLEncoder.encode("${artists.first()} $title", "UTF-8")
        // The listener's own storefront first — a regional release may not be
        // in the US catalogue the search defaults to.
        val country = Locale.getDefault().country.uppercase(Locale.ROOT)
            .takeIf { it.length == 2 }?.let { "&country=$it" }.orEmpty()
        val request = Request.Builder()
            .url("https://itunes.apple.com/search?term=$term&media=music&entity=album&limit=25$country")
            .header("User-Agent", USER_AGENT)
            .build()
        val body = Http.transportClient.newCall(request).execute()
            .use { if (it.isSuccessful) it.body?.string() else null } ?: return null
        return Entry(parseAlbumReleaseInfo(body, title, artists, year, trackCount))
    }
}

/**
 * The matching album in an iTunes search response, or null. Split out of the
 * repository so the matching rules are testable without the network.
 */
internal fun parseAlbumReleaseInfo(
    body: String,
    title: String,
    artists: List<String>,
    year: Int?,
    trackCount: Int,
): AlbumReleaseInfo? {
    val results = runCatching {
        Json.parseToJsonElement(body).jsonObject["results"]?.jsonArray
    }.getOrNull() ?: return null
    val wantedTitle = AppleCatalogue.matchKey(title.withoutReleaseSuffix())
    val wantedArtists = artists.mapTo(HashSet()) { AppleCatalogue.matchKey(it) }
        .filter { it.isNotEmpty() }
    if (wantedTitle.isEmpty() || wantedArtists.isEmpty()) return null
    for (element in results) {
        val row = runCatching { element.jsonObject }.getOrNull() ?: continue
        val name = row.string("collectionName")?.takeIf { it.isNotBlank() } ?: continue
        if (AppleCatalogue.matchKey(name.withoutReleaseSuffix()) != wantedTitle) continue
        // The lead credit is enough: YouTube bills some albums to the lead
        // alone where Apple writes the full "A & B", and the reverse happens
        // too. Title, year and track count still have to agree below.
        val credited = AppleCatalogue.matchKey(row.string("artistName").orEmpty())
        val artistMatches = wantedArtists.any { wantedArtist ->
            credited == wantedArtist ||
                (wantedArtist.length >= 4 && credited.startsWith(wantedArtist)) ||
                (credited.length >= 4 && wantedArtist.startsWith(credited))
        }
        if (!artistMatches) continue
        val date = row.string("releaseDate")?.take(10)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (year != null && date != null && date.year != year) continue
        val appleTracks = row["trackCount"]?.jsonPrimitive?.intOrNull ?: 0
        if (trackCount > 0 && appleTracks > 0 && appleTracks != trackCount) continue
        val copyright = row.string("copyright")?.trim()?.takeIf { it.isNotBlank() }
        if (date == null && copyright == null) continue
        return AlbumReleaseInfo(releaseDate = date, copyright = copyright)
    }
    return null
}

private fun JsonObject.string(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull

/** Apple's "Title - Single" / "Title - EP" is YouTube's plain "Title". */
private fun String.withoutReleaseSuffix(): String =
    removeSuffix(" - Single").removeSuffix(" - EP")
        .removeSuffix(" - single").removeSuffix(" - ep")
