package com.music.bitchord.ui.screens

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Fork v11: Apple-style Explore cards, approved by the user. Each category
 * is one solid colour, a representative artist cut out on the right in
 * duotone of that colour, label bottom-left.
 *
 * No artist photo is packaged in the repo or APK: the host app loads
 * the artist's official photo remotely on the device, removes the
 * background there, caches the cut-out on disk and hands it over
 * through [LocalExploreCutout]. Here live only the category list,
 * colours and artist names. Moods carry a symbol instead of a photo.
 */
data class ExploreArtSpec(
    val color: Color,
    /** Artist whose remote photo is cut out; null for mood symbols. */
    val artist: String?,
    /** Mood symbol key, drawn when [artist] is null. */
    val symbol: String? = null,
)

/** Host-provided cut-out loader: artist name -> cut-out, or null. */
val LocalExploreCutout = staticCompositionLocalOf<suspend (String) -> ImageBitmap?> {
    { null }
}

/** Host-provided square full-colour photo loader (Spotify style). */
val LocalExplorePhoto = staticCompositionLocalOf<suspend (String) -> ImageBitmap?> {
    { null }
}

/** Fork v11.5: Spotify-style Explore cards instead of BitChord duotone. */
val LocalExploreSpotify = staticCompositionLocalOf { false }

private fun spec(hex: Long, artist: String) = ExploreArtSpec(Color(hex), artist)
private fun mood(hex: Long, symbol: String) = ExploreArtSpec(Color(hex), null, symbol)

/** Keyword (normalised title contains) -> art. Order matters. */
private val EXPLORE_ART: List<Pair<List<String>, ExploreArtSpec>> = listOf(
    // Moods
    listOf("calma", "chill", "relax", "tranquil") to mood(0xFF7FB3D5, "water"),
    listOf("concentra", "focus", "estudio", "trabajo", "work") to mood(0xFF8E9AAF, "target"),
    listOf("dormir", "sleep", "sueno") to mood(0xFF5B5BD6, "moon"),
    listOf("ejercicio", "workout", "fitness", "entren") to mood(0xFFE67E22, "dumbbell"),
    listOf("energia", "energy", "energiz", "motiv") to mood(0xFFF1C40F, "bolt"),
    listOf("fiesta", "party") to mood(0xFF9B59B6, "sparkles"),
    listOf("gaming", "juego", "videojuego") to mood(0xFF16A085, "gamepad"),
    listOf("romance", "amor", "love", "romantic") to mood(0xFFE75480, "heart"),
    listOf("sentirse bien", "feel good", "bienestar", "wellbeing", "feliz") to mood(0xFF58D68D, "sun"),
    listOf("transporte", "commut", "viaje", "travel", "conduc") to mood(0xFF3498DB, "train"),
    listOf("triste", "sad", "melancol") to mood(0xFF5D6D7E, "sad"),
    listOf("otono", "autumn", "fall", " otono") to mood(0xFFB3541E, "leaf"),
    listOf("primavera", "spring") to mood(0xFF58A65C, "leaf"),
    listOf("verano", "summer") to mood(0xFFF39C12, "sun"),
    listOf("invierno", "winter", "navidad", "christmas") to mood(0xFF5D8AA8, "snow"),
    // Genres
    listOf("african", "afro") to spec(0xFFE67E22, "Tems"),
    listOf("arab", "arabe") to spec(0xFFC19A3D, "Amr Diab"),
    listOf("blues") to spec(0xFF2E5987, "B.B. King"),
    listOf("bollywood", "india") to spec(0xFFD6336C, "Shreya Ghoshal"),
    listOf("brasil", "brazil", "samba", "bossa") to spec(0xFF27AE60, "Ivete Sangalo"),
    listOf("cristian", "gospel", "christian") to spec(0xFF7D6608, "Kirk Franklin"),
    listOf("clasica", "classical", "classic") to spec(0xFF6C3483, "Lang Lang"),
    listOf("country", "americana") to spec(0xFFA0522D, "Dolly Parton"),
    listOf("dance", "electron", "edm", "house", "techno") to spec(0xFF00A8A8, "David Guetta"),
    listOf("decada", "decade", "80s", "90s", "70s", "60s", "anos") to spec(0xFFB03A2E, "Michael Jackson"),
    listOf("familia", "family", "infantil", "kids", "ninos") to mood(0xFFF39C12, "family"),
    listOf("folk", "acustic", "acoustic") to spec(0xFF7E5109, "Joni Mitchell"),
    listOf("hip-hop", "hip hop", "rap") to spec(0xFF212F3D, "Kendrick Lamar"),
    listOf("indie", "alternativ") to spec(0xFF1ABC9C, "The 1975"),
    listOf("j-pop", "jpop", "japones", "japanese") to spec(0xFFFF6B9D, "YOASOBI"),
    listOf("jazz") to spec(0xFF154360, "Miles Davis"),
    listOf("k-pop", "kpop", "corean", "korean") to spec(0xFFAF7AC5, "Jung Kook"),
    listOf("latin", "latina", "regueton", "reggaeton", "salsa") to spec(0xFFE74C3C, "Shakira"),
    listOf("mandopop", "cantopop", "chino", "chinese") to spec(0xFFC0392B, "Jay Chou"),
    listOf("metal") to spec(0xFF2C3E50, "Ozzy Osbourne"),
    listOf("opm", "filipin", "pinoy") to spec(0xFF2980B9, "Sarah Geronimo"),
    listOf("pop") to spec(0xFFE91E63, "Taylor Swift"),
    listOf("r&b", "soul", "rnb") to spec(0xFF8E44AD, "The Weeknd"),
    listOf("reggae", "carib") to spec(0xFF229954, "Bob Marley"),
    listOf("rock") to spec(0xFF922B21, "Queen"),
    listOf("cantautor", "singer-songwriter", "productor", "producer") to spec(0xFFD4AC0D, "Ed Sheeran"),
    listOf("banda sonora", "soundtrack", "musical", "cine", "film") to spec(0xFF4A235A, "Lin-Manuel Miranda"),
)

private fun normalise(title: String): String {
    val lowered = title.lowercase()
    val sb = StringBuilder(lowered.length)
    for (c in lowered) {
        sb.append(
            when (c) {
                'á', 'à', 'ä', 'â' -> 'a'
                'é', 'è', 'ë', 'ê' -> 'e'
                'í', 'ì', 'ï', 'î' -> 'i'
                'ó', 'ò', 'ö', 'ô' -> 'o'
                'ú', 'ù', 'ü', 'û' -> 'u'
                'ñ' -> 'n'
                else -> c
            },
        )
    }
    return sb.toString()
}

/** The approved art for a category title, or null to keep the fallback. */
fun exploreArtFor(title: String): ExploreArtSpec? {
    val normalised = normalise(title)
    return EXPLORE_ART.firstOrNull { (keys, _) ->
        keys.any { it in normalised }
    }?.second
}
