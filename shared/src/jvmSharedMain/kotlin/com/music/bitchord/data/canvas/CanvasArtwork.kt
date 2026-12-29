package com.music.bitchord.data.canvas

import java.text.Normalizer
import java.util.Locale

/**
 * Which provider a clip came from — read in one place, by
 * [CanvasArtworkPlayer][com.music.bitchord.ui.player.CanvasArtworkPlayer]'s
 * caller, to decide whether the backdrop should keep re-tinting itself off
 * the clip as it loops rather than settling on its first frame. See that
 * call site for why Spotify's Canvas gets the periodic re-tint and the other
 * three don't.
 */
enum class CanvasSource { SPOTIFY, APPLE, OTHER }

/**
 * A looping video that stands in for a track's cover art — what Spotify calls
 * a Canvas and Apple calls motion artwork.
 *
 * [url] is what the player mounts; [fallbackUrl] is tried once if that errors,
 * which is how the Apple provider hands over a second rendition of the same
 * clip when the preferred one won't decode. The three metadata fields are not
 * decoration: providers search by free text and will happily return the wrong
 * album's clip, so [matches] re-checks the answer against what's playing.
 */
data class CanvasArtwork(
    val url: String,
    val fallbackUrl: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val source: CanvasSource = CanvasSource.OTHER,
    /**
     * The same clip framed 3:4, when the provider has one. Only the phone
     * player takes it (it runs the clip under the whole screen); everywhere
     * else keeps the square [url].
     */
    val portraitUrl: String? = null,
    /** Track length when the provider states it; a match reinforcement, never required. */
    val durationMs: Long? = null,
) {
    /**
     * Whether this clip really belongs to the track we asked about.
     *
     * Title and artists must match exactly once punctuation, case and accents
     * are stripped — a near miss here is a different song by the same artist,
     * which is the one failure mode users notice. The album is only held to
     * that standard when both sides know it: BitChord resolves a track's album
     * asynchronously after the player opens, and a track queued from search
     * may never get one, so requiring it outright would mean no canvas at all
     * for most of a session.
     */
    fun matches(
        wantTitle: String,
        wantArtist: String,
        wantAlbum: String?,
        wantDurationMs: Long? = null,
    ): Boolean {
        // Fork v9: title AND artist must both be stated by the provider and
        // both match. A clip with no credited artist used to pass unchecked,
        // and a title alone is how "Cards" by Doja Cat ended up wearing
        // Little Mix's canvas. No metadata, no canvas — the still cover is
        // always underneath.
        if (title.isNullOrBlank() || artist.isNullOrBlank()) return false
        if (wantTitle.isBlank() || wantArtist.isBlank()) return false
        val gotTitle = title.normalizeTitleForMatch()
        val wantedTitle = wantTitle.normalizeTitleForMatch()
        // Spacing differs between services ("bloodonmyhands" vs
        // "blood on my hands"); same letters, same song.
        if (gotTitle != wantedTitle && gotTitle.replace(" ", "") != wantedTitle.replace(" ", "")) return false

        val titleArtists = splitArtists(wantArtist)
        val ourArtists = splitArtists(artist)
        if (titleArtists.isEmpty() || ourArtists.isEmpty()) return false
        // Fork v12.5.2 : one exact credited artist is identity enough
        // beside the exact title. Requiring every wanted credit killed valid
        // canvases where YouTube lists a feature the provider omits (and
        // vice versa); a same-titled song by someone else still fails,
        // because none of its credits match.
        if (!titleArtists.any { want -> ourArtists.any { it == want } }) return false

        // Album and duration are reinforcements, never vetoes on their own:
        // a single's canvas lives under the album on Apple/Spotify while
        // YouTube calls the release "<title> - Single" (Fork: BEAT UP
        // CHANEL$ by Slayyyter lost its canvas to exactly this), and track
        // lengths differ by intros/outros between services. Only when BOTH
        // disagree is it a different cut of a same-titled song.
        val albumDiffers = !album.isNullOrBlank() && !wantAlbum.isNullOrBlank() &&
            album.normalizeTitleForMatch() != wantAlbum.normalizeTitleForMatch()
        val durationDiffers = durationMs != null && durationMs > 0 &&
            wantDurationMs != null && wantDurationMs > 0 &&
            kotlin.math.abs(durationMs - wantDurationMs) > DURATION_TOLERANCE_MS
        if (albumDiffers && durationDiffers) return false

        return true
    }

    private companion object {
        const val DURATION_TOLERANCE_MS = 5_000L
    }
}

/**
 * Case, accents and punctuation all differ between YouTube Music, Apple and
 * Tidal for the same release — "Beyoncé - CRAZY IN LOVE (feat. JAY-Z)" against
 * "Beyonce Crazy in Love feat Jay Z". Fold all three away before comparing.
 */
fun String.normalizeForMatch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

/**
 * One credit string into its individual artists. Every service picks its own
 * separator — commas, ampersands, "feat.", a bare "x" between collaborators —
 * so comparing the joined strings would fail on formatting alone.
 */
fun splitArtists(raw: String): List<String> =
    raw.split(ARTIST_SEPARATORS)
        .map { it.normalizeForMatch() }
        .filter { it.isNotBlank() }

private val ARTIST_SEPARATORS = Regex(
    // Localised "with" too: YouTube Music in Spanish credits a feature as
    // "Tate McRae con Flo Milli", Portuguese "com", French "avec", German
    // "mit" — without these the whole credit is one unknown artist and
    // every provider match fails (bloodonmyhands lost its Canvas to this).
    "(?:\\s*,\\s*|\\s*&\\s*|\\s+×\\s+|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b|\\bcon\\b|\\bcom\\b|\\bavec\\b|\\bmit\\b|\\bjunto a\\b)",
    RegexOption.IGNORE_CASE,
)

/**
 * A title folded for matching: [normalizeForMatch] plus the packaging that
 * differs between services for the same recording — "feat./ft." credits and
 * parenthesised version suffixes ("(Radio Edit)", "[Remastered 2024]",
 * "(feat. X)"). Only known version words come off; "(Part 2)" stays, because
 * that is a different song.
 */
fun String.normalizeTitleForMatch(): String {
    var folded = lowercase(Locale.ROOT)
    // Parenthesised feature credits in any language come off whole:
    // "bloodonmyhands (con Flo Milli)" is "bloodonmyhands" on Spotify/Apple.
    folded = folded.replace(
        Regex("""[\(\[]\s*(?:feat\.?|ft\.?|featuring|with|con|com|avec|mit|junto a)\b[^)\]]*[\)\]]"""),
        " ",
    )
    folded = folded.replace(Regex("""\b(?:feat\.?|ft\.?|featuring)\b.*$"""), " ")
    folded = folded.replace(Regex("""[\(\[][^)\]]*[\)\]]""")) { match ->
        val inside = match.value
        if (VERSION_WORDS.any { inside.contains(it) }) " " else inside
    }
    folded = folded.replace(Regex("""\s+-\s+(?:.*\b(?:remix|edit|version|remaster(?:ed)?|live|acoustic|instrumental|sped up|slowed)\b.*)$"""), " ")
    return folded.normalizeForMatch()
}

private val VERSION_WORDS = listOf(
    "remix", "edit", "version", "remaster", "deluxe", "explicit", "clean",
    "radio", "single", "album", "live", "acoustic", "instrumental",
    "sped up", "slowed", "bonus", "expanded", "anniversary", "feat", "ft.",
    "featuring", "official", "video", "audio", "lyric", "visualizer",
)
