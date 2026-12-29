package com.music.bitchord.data.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The featured ("destacado") card of Smart Search: what the query
 * plainly names leads — exact artist, album or song — and a playlist
 * that merely starts with the query never does. The same ranking
 * feeds the committed search and the live typeahead suggestions, so
 * these rows stand for both.
 */
class SearchRankingTest {

    private fun browse(
        title: String,
        type: BrowseType,
        id: String = "b-$title",
        subtitle: String = "",
    ) = SearchResult.Browse(BrowseItem(id, title, subtitle, null, type))

    private fun track(title: String, artist: String, id: String = "v-$title") =
        SearchResult.Track(Song(id, title, artist, null))

    private fun topTrack(title: String, artist: String, id: String = "v-$title") =
        SearchResult.TopTrack(Song(id, title, artist, null))

    @Test
    fun exactArtistBeatsPlaylistThatStartsWithTheQuery() {
        // Dani's screenshot: "the weeknd" featured a stranger's
        // "THE WEEKND SETLIST MALAYSIA" playlist over the artist.
        val rows = listOf(
            browse("THE WEEKND SETLIST MALAYSIA", BrowseType.PLAYLIST),
            browse("The Weeknd JKT Setlist", BrowseType.PLAYLIST),
            browse("This Is The Weeknd", BrowseType.PLAYLIST),
            track("Less Than Zero", "The Weeknd"),
            browse("The Weeknd", BrowseType.ARTIST, id = "UCweeknd"),
        )
        assertEquals("UCweeknd", smartTopBrowseResult(rows, "the weeknd")?.item?.browseId)
    }

    @Test
    fun prefixPlaylistIsNeverFeaturedOnItsOwn() {
        val rows = listOf(
            browse("THE WEEKND SETLIST MALAYSIA", BrowseType.PLAYLIST),
            track("Less Than Zero", "The Weeknd"),
        )
        assertNull(smartTopBrowseResult(rows, "the weeknd"))
        assertNull(smartTopSongResult(rows, "the weeknd"))
    }

    @Test
    fun exactAlbumBeatsPrefixPlaylistAndArtistSongs() {
        val rows = listOf(
            browse("GUTS tour setlist", BrowseType.PLAYLIST),
            track("vampire", "Olivia Rodrigo"),
            browse("GUTS (spilled)", BrowseType.ALBUM, id = "MPREbguts"),
        )
        assertEquals("MPREbguts", smartTopBrowseResult(rows, "guts")?.item?.browseId)
    }

    @Test
    fun exactSongBeatsPrefixPlaylistAndAlbum() {
        val rows = listOf(
            browse("Blinding Lights workout mix", BrowseType.PLAYLIST),
            browse("After Hours", BrowseType.ALBUM),
            track("Blinding Lights", "The Weeknd"),
        )
        assertNull(smartTopBrowseResult(rows, "blinding lights"))
        assertEquals(
            "Blinding Lights",
            smartTopSongResult(rows, "blinding lights")?.title,
        )
    }

    @Test
    fun exactAlbumBeatsNearExactSong() {
        val rows = listOf(
            track("After Hours (Live)", "The Weeknd"),
            browse("After Hours", BrowseType.ALBUM, id = "MPREbafterhours"),
        )
        assertEquals(
            "MPREbafterhours",
            smartTopBrowseResult(rows, "after hours")?.item?.browseId,
        )
    }

    @Test
    fun artistPlusSongQueryFeaturesThatSong() {
        val rows = listOf(
            browse("The Weeknd", BrowseType.ARTIST, id = "UCweeknd"),
            topTrack("Less Than Zero", "The Weeknd"),
            track("Blinding Lights", "The Weeknd"),
        )
        assertNull(smartTopBrowseResult(rows, "the weeknd blinding lights"))
        assertEquals(
            "Blinding Lights",
            smartTopSongResult(rows, "the weeknd blinding lights")?.title,
        )
    }

    @Test
    fun exactArtistBeatsSelfTitledAlbumAndExactSong() {
        val rows = listOf(
            browse(
                "Metallica", BrowseType.ALBUM,
                subtitle = "Album • Metallica • 1991",
            ),
            track("Metallica", "Someone Else"),
            browse("Metallica", BrowseType.ARTIST, id = "UCmetallica"),
        )
        assertEquals("UCmetallica", smartTopBrowseResult(rows, "metallica")?.item?.browseId)
    }

    @Test
    fun exactAlbumBeatsRandomProfileWithTheSameName() {
        // Dani: «dangerous woman» featured a random account over
        // Ariana Grande's album of that name and its title track.
        val rows = listOf(
            browse(
                "Dangerous Woman", BrowseType.ARTIST, id = "UCrandom",
                subtitle = "Profile • @dangerouswoman",
            ),
            track("Dangerous Woman", "Ariana Grande"),
            browse(
                "Dangerous Woman", BrowseType.ALBUM, id = "MPREbdangerous",
                subtitle = "Album • Ariana Grande • 2016",
            ),
        )
        assertEquals(
            "MPREbdangerous",
            smartTopBrowseResult(rows, "dangerous woman")?.item?.browseId,
        )
    }

    @Test
    fun exactPlaylistOnlyWhenNothingBetterIsExact() {
        val playlist = browse("Chill Vibes", BrowseType.PLAYLIST, id = "VLchill")
        assertEquals(
            "VLchill",
            smartTopBrowseResult(listOf(playlist), "chill vibes")?.item?.browseId,
        )
        // The same title as an exact song: the song leads.
        val withSong = listOf(playlist, track("Chill Vibes", "An Artist"))
        assertNull(smartTopBrowseResult(withSong, "chill vibes"))
        assertEquals("Chill Vibes", smartTopSongResult(withSong, "chill vibes")?.title)
    }

    @Test
    fun matchQualitySeparatesExactFromPrefix() {
        assertEquals(4, searchMatchQuality("the weeknd", "The Weeknd"))
        assertEquals(3, searchMatchQuality("guts", "GUTS (spilled)"))
        assertEquals(3, searchMatchQuality("timeless", "Timeless (feat. Playboi Carti)"))
        // A shared prefix is not exact, however long it is.
        assertEquals(2, searchMatchQuality("the weeknd", "THE WEEKND SETLIST MALAYSIA"))
        assertEquals(1, searchMatchQuality("the weeknd", "This Is The Weeknd"))
        assertEquals(0, searchMatchQuality("the weeknd", "After Hours"))
    }
}
