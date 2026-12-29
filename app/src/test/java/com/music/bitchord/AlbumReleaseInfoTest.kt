package com.music.bitchord

import com.music.bitchord.data.parseAlbumReleaseInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * The album footer's date and copyright are borrowed from Apple's catalogue
 * only when the album there provably is this release: same title and artist,
 * and the year and track count YouTube stated must agree. Anything else is
 * no footer date at all rather than another edition's.
 */
class AlbumReleaseInfoTest {

    private fun body(vararg rows: String) =
        """{"resultCount":${rows.size},"results":[${rows.joinToString(",")}]}"""

    private fun album(
        name: String = "Fancy That",
        artist: String = "PinkPantheress",
        date: String = "2025-05-09T07:00:00Z",
        tracks: Int = 9,
        copyright: String = "℗ 2025 Warner Records UK",
    ) = """{"wrapperType":"collection","collectionName":"$name","artistName":"$artist",""" +
        """"releaseDate":"$date","trackCount":$tracks,"copyright":"$copyright"}"""

    @Test
    fun `the matching album gives its date and copyright`() {
        val info = parseAlbumReleaseInfo(body(album()), "Fancy That", listOf("PinkPantheress"), 2025, 9)
        assertEquals(LocalDate.of(2025, 5, 9), info?.releaseDate)
        assertEquals("℗ 2025 Warner Records UK", info?.copyright)
    }

    @Test
    fun `a same-titled album by someone else is skipped for the real one`() {
        val info = parseAlbumReleaseInfo(
            body(album(artist = "Someone Else"), album()),
            "Fancy That", listOf("PinkPantheress"), 2025, 9,
        )
        assertEquals(LocalDate.of(2025, 5, 9), info?.releaseDate)
    }

    @Test
    fun `another edition with more tracks does not lend its date`() {
        assertNull(
            parseAlbumReleaseInfo(
                body(album(name = "Fancy That", tracks = 14)),
                "Fancy That", listOf("PinkPantheress"), 2025, 9,
            ),
        )
    }

    @Test
    fun `a different year does not match`() {
        assertNull(
            parseAlbumReleaseInfo(
                body(album(date = "2023-05-09T07:00:00Z")),
                "Fancy That", listOf("PinkPantheress"), 2025, 9,
            ),
        )
    }

    @Test
    fun `apple's single and ep suffixes fold away`() {
        val info = parseAlbumReleaseInfo(
            body(album(name = "Illegal - Single", tracks = 1)),
            "Illegal", listOf("PinkPantheress"), 2025, 1,
        )
        assertEquals(LocalDate.of(2025, 5, 9), info?.releaseDate)
    }

    @Test
    fun `no copyright in the source stays absent`() {
        val info = parseAlbumReleaseInfo(
            body(album(copyright = "")),
            "Fancy That", listOf("PinkPantheress"), 2025, 9,
        )
        assertEquals(LocalDate.of(2025, 5, 9), info?.releaseDate)
        assertNull(info?.copyright)
    }
}
