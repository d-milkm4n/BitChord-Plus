package com.music.bitchord.data.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The badge filter, with MAYHEM as the standing example and the
 * rule general: the three real videos badge, the official audios
 * beside them do not, and the same shapes hold for other artists.
 */
class OfficialVideoVerdictTest {

    @Test
    fun mayhemRealVideosBadge() {
        assertTrue(officialVideoVerdict("Lady Gaga - Disease (Official Music Video)", "LadyGagaVEVO"))
        assertTrue(officialVideoVerdict("Lady Gaga - Abracadabra (Official Music Video)", "LadyGagaVEVO"))
        assertTrue(
            officialVideoVerdict(
                "Lady Gaga, Bruno Mars - Die With A Smile (Official Music Video)",
                "LadyGagaVEVO",
            ),
        )
    }

    @Test
    fun mayhemOfficialAudiosDoNot() {
        for (title in listOf(
            "Garden Of Eden", "Perfect Celebrity", "Vanish Into You",
            "Killah", "Zombieboy", "LoveDrug", "How Bad Do U Want Me",
            "Don't Call Tonight", "Shadow Of A Man", "The Beast",
            "Blade Of Grass",
        )) {
            assertFalse(
                officialVideoVerdict("Lady Gaga - $title (Official Audio)", "LadyGagaVEVO"),
                title,
            )
        }
        // The lyric video beside the real one is not a badge either.
        assertFalse(officialVideoVerdict("Lady Gaga - Disease (Official Lyric Video)", "LadyGagaVEVO"))
        assertFalse(officialVideoVerdict("Lady Gaga - Disease (Official Audio)", "LadyGagaVEVO"))
    }

    @Test
    fun otherArtistsSameShapes() {
        assertTrue(officialVideoVerdict("Ariana Grande - Dangerous Woman (Official Video)", "ArianaGrandeVevo"))
        assertFalse(officialVideoVerdict("Ariana Grande - Moonlight (Official Audio)", "ArianaGrandeVevo"))
        assertTrue(officialVideoVerdict("Beyoncé - Formation (Official Video)", "Beyoncé"))
        assertFalse(officialVideoVerdict("Beyoncé - TEXAS HOLD 'EM (Official Audio)", "Beyoncé"))
        assertTrue(officialVideoVerdict("Rosalía - La Fama (Videoclip Oficial)", "RosaliaVEVO"))
        assertFalse(officialVideoVerdict("Rosalía - Saoko (Official Audio)", "RosaliaVEVO"))
        // K-pop states it as MV, often on a label channel.
        assertTrue(officialVideoVerdict("BTS (방탄소년단) 'Dynamite' Official MV", "HYBE LABELS"))
        assertTrue(officialVideoVerdict("IVE 아이브 'REBEL HEART' MV", "STARSHIP"))
        // Neutral title on a VEVO channel; live packaging vetoed.
        assertTrue(officialVideoVerdict("Kendrick Lamar - Not Like Us", "KendrickLamarVEVO"))
        assertFalse(officialVideoVerdict("Lady Gaga - Abracadabra (Saturday Night Live/2025)", "LadyGagaVEVO"))
        assertFalse(officialVideoVerdict("Lady Gaga - Abracadabra (Rehearsal Video)", "LadyGagaVEVO"))
        // Art tracks and plain own-channel audio never badge.
        assertFalse(officialVideoVerdict("Garden Of Eden", "Lady Gaga - Topic"))
        assertFalse(officialVideoVerdict("Some Artist - Some Song", "Some Artist"))
        assertFalse(officialVideoVerdict("Some Artist - Some Song (Audio)", "Some Artist"))
        assertFalse(officialVideoVerdict("Some Artist - Some Song (Official Visualizer)", "Some Artist"))
        // Neutral titles outside VEVO: the artist's own or their
        // label's channel, typed OMV, is a real video; the same
        // upload not typed OMV, or on a stranger's channel, is not
        // vouched for.
        assertTrue(
            officialVideoVerdict(
                "Billie Eilish - bad guy", "Billie Eilish", "Billie Eilish",
                isOfficialMusicVideo = true,
            ),
        )
        assertFalse(
            officialVideoVerdict(
                "Billie Eilish - bad guy", "Billie Eilish", "Billie Eilish",
                isOfficialMusicVideo = false,
            ),
        )
        assertTrue(
            officialVideoVerdict(
                "IVE 아이브 'REBEL HEART'", "STARSHIP", "IVE",
                isOfficialMusicVideo = true,
            ),
        )
        assertFalse(
            officialVideoVerdict(
                "Billie Eilish - bad guy (Official Audio)", "Billie Eilish",
                "Billie Eilish", isOfficialMusicVideo = true,
            ),
        )
        // Packaging that is not the music video, however official.
        assertFalse(officialVideoVerdict("IVE 'REBEL HEART' Dance Practice", "STARSHIP"))
        assertFalse(officialVideoVerdict("BTS 'Dynamite' (Official Audio)", "HYBE LABELS"))
        // Channel authority: own, label and VEVO yes; fan no.
        assertTrue(isOfficialVideoChannel("Billie Eilish", "Billie Eilish"))
        assertTrue(isOfficialVideoChannel("HYBE LABELS", "BTS"))
        assertTrue(isOfficialVideoChannel("LadyGagaVEVO", "Lady Gaga"))
        assertFalse(isOfficialVideoChannel("Random Fan Uploads", "Lady Gaga"))
        assertFalse(isOfficialVideoChannel("Lady Gaga - Topic", "Lady Gaga"))
    }

    @Test
    fun plainTitledOmvDoesNotBadgeItself() {
        // The cleaned row YouTube Music shows for both the real
        // video and the official audio: neither badges on sight,
        // both are judged on the raw title instead.
        assertFalse(isSelfBadgingOfficialVideo(true, true, "Disease"))
        assertFalse(isSelfBadgingOfficialVideo(true, true, "Garden Of Eden"))
        assertTrue(isSelfBadgingOfficialVideo(true, true, "Disease (Official Music Video)"))
        assertFalse(isSelfBadgingOfficialVideo(false, false, "Disease (Official Music Video)"))
    }
}
