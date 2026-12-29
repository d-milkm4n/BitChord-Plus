package com.music.bitchord.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.AppleCatalogue
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasRepository
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads

/** The shared pages' settings and downloads, answered from the phone's own stores. */
object AndroidAppUiHost : AppUiHost {
    override val swipeToPlayNext = AppSettings.swipeToPlayNext
    override val pinnedPlaylists = AppSettings.pinnedPlaylists
    override val librarySort = AppSettings.librarySort

    @Composable
    override fun downloadedIds(): Set<String> {
        val saved by Downloads.saved.collectAsStateWithLifecycle()
        return saved.keys
    }

    override suspend fun releaseMotion(album: String, artist: String): CanvasArtwork? {
        if (!AppSettings.animatedCanvas.value || album.isBlank() || artist.isBlank()) return null
        return CanvasRepository.canvasForAlbum(album, artist)
    }

    /**
     * The clip the artist page plays, off the same proven Apple lookup — so
     * opening the artist from the card costs nothing more, and a card never
     * moves with somebody else's face. The YouTube page it is proved against is
     * fetched only when that lookup hasn't settled already.
     */
    override suspend fun artistMotion(browseId: String, artistName: String): CanvasArtwork? {
        if (!AppSettings.animatedCanvas.value || AppSettings.disableArtistVideo.value) return null
        val art = AppleArtistArtRepository.artFor(browseId, artistName) {
            YtMusicRepository.artistLanding(browseId).getOrNull()?.let(AppleCatalogue::titlesOf).orEmpty()
        }
        return art?.videoUrl?.takeUnless { AppSettings.disableArtistVideo.value }?.let { CanvasArtwork(url = it) }
    }

    override suspend fun hasOfficialVideo(
        videoId: String,
        isVideo: Boolean,
        title: String,
        artist: String,
    ): Boolean {
        if (videoId.isBlank() || AppSettings.hideVideoBadge.value) return false
        // A video row whose title did not already say official
        // (music) video is judged on its raw YouTube title: OMV
        // typing alone also covers the official audio, which is
        // not a badge. A catalogue row asks whether a video exists
        // for it at all.
        if (isVideo) {
            return YtMusicRepository.hasOfficialVideoUpload(videoId, title, artist)
        }
        // No gate here any more: the repository shares one resolution
        // per track across every asker and holds the concurrency
        // limit itself, so rows and page prefetches no longer stack
        // separate queues — or duplicate each other's requests.
        return YtMusicRepository.hasOfficialVideo(videoId, title, artist)
    }

    override fun cachedOfficialVideo(videoId: String): Boolean? =
        if (AppSettings.hideVideoBadge.value) {
            null
        } else {
            YtMusicRepository.cachedOfficialVideo(videoId)
        }
}
