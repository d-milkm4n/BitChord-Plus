package com.music.bitchord

import com.music.bitchord.data.canvas.CanvasArtwork
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fork v9: a canvas is only accepted when title AND artist both match.
 * The case that forced this: "Cards" by Doja Cat (3:43) wearing Little
 * Mix's canvas while the byline still read as a placeholder.
 */
class CanvasMatchTest {

    private fun clip(title: String?, artist: String?, album: String? = null, durationMs: Long? = null) =
        CanvasArtwork(url = "https://example.invalid/clip.mp4", title = title, artist = artist, album = album, durationMs = durationMs)

    @Test
    fun `Cards by Little Mix is not Cards by Doja Cat`() {
        assertFalse(clip("Cards", "Little Mix").matches("Cards", "Doja Cat", null, 223_000))
    }

    @Test
    fun `Cards by Doja Cat matches, duration included`() {
        assertTrue(clip("Cards", "Doja Cat", durationMs = 223_000).matches("Cards", "Doja Cat", null, 223_000))
    }

    @Test
    fun `no credited artist never passes on title alone`() {
        assertFalse(clip("Cards", null).matches("Cards", "Doja Cat", null))
        assertFalse(clip("Cards", "").matches("Cards", "Doja Cat", null))
        assertFalse(clip(null, "Doja Cat").matches("Cards", "Doja Cat", null))
    }

    @Test
    fun `feat and version suffixes fold away, part numbers do not`() {
        assertTrue(clip("Song (feat. Guest)", "Artist").matches("Song", "Artist", null))
        assertTrue(clip("Song", "Artist").matches("Song (Radio Edit)", "Artist", null))
        assertTrue(clip("Song [Remastered 2024]", "Artist").matches("Song", "Artist", null))
        assertFalse(clip("Song (Part 2)", "Artist").matches("Song", "Artist", null))
    }

    @Test
    fun `accents and case fold, every wanted artist must be credited`() {
        assertTrue(clip("Crazy in Love", "Beyoncé").matches("CRAZY IN LOVE", "Beyonce", null))
        assertFalse(clip("Duet", "Artist One").matches("Duet", "Artist One, Artist Two", null))
        assertTrue(clip("Duet", "Artist One, Artist Two").matches("Duet", "Artist One", null))
    }

    @Test
    fun `album and duration reinforce when both sides know them`() {
        assertFalse(clip("Song", "Artist", album = "Other Album").matches("Song", "Artist", "Real Album"))
        assertTrue(clip("Song", "Artist", album = "Real Album (Deluxe)").matches("Song", "Artist", "Real Album"))
        assertFalse(clip("Song", "Artist", durationMs = 180_000).matches("Song", "Artist", null, 223_000))
        assertTrue(clip("Song", "Artist", durationMs = 221_000).matches("Song", "Artist", null, 223_000))
    }
}
