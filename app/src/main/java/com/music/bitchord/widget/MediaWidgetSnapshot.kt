package com.music.bitchord.widget

import android.content.Context

/**
 * Everything a home-screen widget needs to know about playback.
 *
 * Persisted rather than read live, because a widget outlives the app. It is on
 * screen while the process is dead, after a reboot, and in the seconds before a
 * launcher's first update reaches us — none of which a
 * [MediaController][androidx.media3.session.MediaController] can serve, since
 * connecting one means starting [PlaybackService][com.music.bitchord.playback.PlaybackService]
 * just to find out what to draw. So the service writes here whenever the answer
 * changes ([publishWidgetState][com.music.bitchord.playback.PlaybackService]) and
 * the widget only ever reads a file.
 */
internal data class MediaWidgetSnapshot(
    val mediaId: String?,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    /**
     * Whether the transport should show a pause glyph.
     *
     * This tracks `player.playWhenReady`, **not** `player.isPlaying`. The
     * difference matters more here than almost anywhere else in the app: a
     * YouTube track has to be resolved through NewPipe before it can buffer, and
     * that can run for seconds, all of which `isPlaying` spends false. Keyed on
     * it, a widget would answer a tap by leaving the play glyph exactly where it
     * was — the one thing that makes a control feel broken. `playWhenReady`
     * flips the instant the command lands, which is also what the media
     * notification shows.
     */
    val isPlaying: Boolean,
    val hasPrevious: Boolean,
    val hasNext: Boolean,
    /** Whether the track is liked. Drawn by the 4×1 widget's star. */
    val isLiked: Boolean = false,
    /**
     * Whether Like is offered for this track at all — the player's own rule:
     * signed in, and not a local file or a download. The star is hidden, not
     * disabled, when it is false, as it is in the player.
     */
    val canLike: Boolean = false,
    /** Whether shuffle is on. Drawn by the 4×1 widget's Shuffle. */
    val shuffleEnabled: Boolean = false,
    /** Fork v12.3 : tall widget queue lines + progress. */
    val nextTitle: String = "",
    val nextArtist: String = "",
    val afterTitle: String = "",
    val afterArtist: String = "",
    val progress: Float = 0f,
    val album: String? = null,
    /** Fork v12.3.2: live progress — position at publish time,
     *  duration, and when it was published (elapsed realtime), so
     *  the widget can advance the bar itself between publishes. */
    val positionMs: Long = 0L,
    /** Fork v12.3.12: whether the position is really advancing
     *  (player.isPlaying), separate from the glyph flag above.
     *  Extrapolating on playWhenReady made the bar advance during
     *  resolving/buffering and jump backwards when audio started. */
    val advancing: Boolean = false,
    val durationMs: Long = 0L,
    val publishedAtMs: Long = 0L,
) {
    /** Whether there is a track to draw at all. */
    val hasTrack: Boolean get() = mediaId != null

    /** Progress right now, advancing while playing. */
    fun liveProgress(nowMs: Long = android.os.SystemClock.elapsedRealtime()): Float {
        if (durationMs <= 0L) return progress
        val pos = if (advancing && publishedAtMs > 0L) {
            positionMs + (nowMs - publishedAtMs).coerceAtLeast(0L)
        } else {
            positionMs
        }
        return (pos.toFloat() / durationMs).coerceIn(0f, 1f)
    }

    companion object {

        val EMPTY = MediaWidgetSnapshot(
            mediaId = null,
            title = "",
            artist = "",
            artworkUrl = null,
            isPlaying = false,
            hasPrevious = false,
            hasNext = false,
        )

        fun save(context: Context, snapshot: MediaWidgetSnapshot) {
            prefs(context).edit()
                .putString(KEY_MEDIA_ID, snapshot.mediaId)
                .putString(KEY_TITLE, snapshot.title)
                .putString(KEY_ARTIST, snapshot.artist)
                .putString(KEY_ARTWORK, snapshot.artworkUrl)
                .putBoolean(KEY_PLAYING, snapshot.isPlaying)
                .putBoolean(KEY_HAS_PREVIOUS, snapshot.hasPrevious)
                .putBoolean(KEY_HAS_NEXT, snapshot.hasNext)
                .putBoolean(KEY_LIKED, snapshot.isLiked)
                .putBoolean(KEY_CAN_LIKE, snapshot.canLike)
                .putBoolean(KEY_SHUFFLE, snapshot.shuffleEnabled)
                .putString(KEY_NEXT_TITLE, snapshot.nextTitle)
                .putString(KEY_NEXT_ARTIST, snapshot.nextArtist)
                .putString(KEY_AFTER_TITLE, snapshot.afterTitle)
                .putString(KEY_AFTER_ARTIST, snapshot.afterArtist)
                .putFloat(KEY_PROGRESS, snapshot.progress)
                .putLong(KEY_POSITION, snapshot.positionMs)
                .putBoolean(KEY_ADVANCING, snapshot.advancing)
                .putLong(KEY_DURATION, snapshot.durationMs)
                .putLong(KEY_PUBLISHED_AT, snapshot.publishedAtMs)
                .putString(KEY_ALBUM, snapshot.album)
                .apply()
        }

        /** The last state published by the live playback service. */
        fun load(context: Context): MediaWidgetSnapshot {
            val prefs = prefs(context)
            val mediaId = prefs.getString(KEY_MEDIA_ID, null)
            if (mediaId != null) {
                return MediaWidgetSnapshot(
                    mediaId = mediaId,
                    title = prefs.getString(KEY_TITLE, "").orEmpty(),
                    artist = prefs.getString(KEY_ARTIST, "").orEmpty(),
                    artworkUrl = prefs.getString(KEY_ARTWORK, null),
                    isPlaying = prefs.getBoolean(KEY_PLAYING, false),
                    hasPrevious = prefs.getBoolean(KEY_HAS_PREVIOUS, false),
                    hasNext = prefs.getBoolean(KEY_HAS_NEXT, false),
                    isLiked = prefs.getBoolean(KEY_LIKED, false),
                    canLike = prefs.getBoolean(KEY_CAN_LIKE, false),
                    shuffleEnabled = prefs.getBoolean(KEY_SHUFFLE, false),
                    nextTitle = prefs.getString(KEY_NEXT_TITLE, "").orEmpty(),
                    nextArtist = prefs.getString(KEY_NEXT_ARTIST, "").orEmpty(),
                    afterTitle = prefs.getString(KEY_AFTER_TITLE, "").orEmpty(),
                    afterArtist = prefs.getString(KEY_AFTER_ARTIST, "").orEmpty(),
                    progress = prefs.getFloat(KEY_PROGRESS, 0f),
                    positionMs = prefs.getLong(KEY_POSITION, 0L),
                    advancing = prefs.getBoolean(KEY_ADVANCING, false),
                    durationMs = prefs.getLong(KEY_DURATION, 0L),
                    publishedAtMs = prefs.getLong(KEY_PUBLISHED_AT, 0L),
                    album = prefs.getString(KEY_ALBUM, null),
                )
            }
            return EMPTY
        }

        /** Where the snapshot lives; the Quick Settings tile watches it for changes. */
        fun prefs(context: Context) =
            context.getSharedPreferences("bitchord_widget", Context.MODE_PRIVATE)

        private const val KEY_MEDIA_ID = "media_id"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_ARTWORK = "artwork"
        private const val KEY_PLAYING = "playing"
        private const val KEY_HAS_PREVIOUS = "has_previous"
        private const val KEY_HAS_NEXT = "has_next"
        private const val KEY_LIKED = "liked"
        private const val KEY_CAN_LIKE = "can_like"
        private const val KEY_SHUFFLE = "shuffle"
        private const val KEY_NEXT_TITLE = "next_title"
        private const val KEY_NEXT_ARTIST = "next_artist"
        private const val KEY_AFTER_TITLE = "after_title"
        private const val KEY_AFTER_ARTIST = "after_artist"
        private const val KEY_ALBUM = "album"
        private const val KEY_PROGRESS = "progress"
        private const val KEY_POSITION = "position_ms"
        private const val KEY_ADVANCING = "advancing"
        private const val KEY_DURATION = "duration_ms"
        private const val KEY_PUBLISHED_AT = "published_at_ms"
    }
}
