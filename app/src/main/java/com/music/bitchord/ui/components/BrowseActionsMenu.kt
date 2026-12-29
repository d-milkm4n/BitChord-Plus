package com.music.bitchord.ui.components

import com.music.bitchord.ui.icons.SfIcons
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.download.DownloadState
import com.music.bitchord.download.Downloads

/**
 * The album or playlist a long-press is acting on.
 *
 * Deliberately not one of the browse models: every surface in the app describes
 * a release with a different type — a [com.music.bitchord.data.model.ShelfItem]
 * on the home feed, a [com.music.bitchord.data.model.BrowseItem] in search, a
 * [com.music.bitchord.data.model.DetailPage] on the page itself, a plain album
 * name on the Local Music tab — and the menu needs the same five things from
 * all of them.
 */
data class BrowseTarget(
    /**
     * What to fetch the track list with, or null when there is nothing to
     * fetch: a Local Music album is a grouping of rows already on screen, not
     * a page anything can be asked for.
     */
    val browseId: String?,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
    val type: BrowseType = BrowseType.OTHER,
    /**
     * The tracks already in hand. Empty for a card whose page was never
     * opened — the queue actions then fetch the listing themselves, which is
     * why they are offered either way.
     */
    val songs: List<Song> = emptyList(),
    /**
     * Set when this is one of the account's own playlists, which is the only
     * case where renaming and deleting are things that can be done to it.
     *
     * Filled in where the menu is raised rather than by whatever built the
     * target: only the playlist's own page states who made it, so for a card
     * this has to be sent for and arrives after the menu is already up. Left
     * null by every caller, and null is also the honest answer while the
     * question is still out.
     */
    val playlist: UserPlaylist? = null,
    /**
     * False when the menu was opened from the page it would otherwise navigate
     * to — the release page's own overflow. Play, Shuffle and Open are already
     * on that page, so there they are left off the menu.
     */
    val fromCard: Boolean = true,
    /**
     * The id this release is recorded under in [com.music.bitchord.download.Downloads.collections],
     * when it was downloaded whole — set so [onDelete] in the caller can offer
     * "Delete download" alongside (or instead of) deleting the account's own
     * copy.
     *
     * Left for the caller to resolve rather than derived here: a card off the
     * Local Music screen has no browse id to derive it from at all (see
     * `albumEntries` in `LocalMusicScreen`), while a real page's id needs
     * `Downloads.recordIdOf` run on it first for a downloaded playlist. Both are
     * questions about the download record, not about what this menu is.
     */
    val downloadId: String? = null,
)

/**
 * Long-press menu for an album or playlist — the collection-level counterpart
 * to [SongActionsMenu], and like it only the rows: the frame is the host's,
 * [IosMenuPopover] off a ⋯ or [HeldContextMenu] under a held card.
 *
 * Every action is optional, and which ones a caller passes is how the same
 * menu serves a card on the home feed and the page that card opens. A card
 * has no other way to play its album without navigating to it, so it gets Play
 * and Shuffle; the page's own header already carries both, so there they are
 * null and the menu is the queue rows and the download.
 *
 * The queue rows are always offered. They are the reason this menu exists: a
 * release is exactly the kind of thing someone wants *after* what is playing
 * rather than instead of it, and until now the only way to queue one was to
 * open it and long-press its tracks one at a time.
 *
 * Deleting asks a second time, in place. A playlist is the only thing in this
 * app whose loss can't be undone by tapping the same row again, and a
 * mis-tapped card in a shelf is exactly how it would happen.
 */
@Composable
fun BrowseActionsMenu(
    target: BrowseTarget,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onAddToPlaylists: (() -> Unit)? = null,
    /** Null where the menu was opened from the page it would navigate to. */
    onOpen: (() -> Unit)? = null,
    onDownloadAll: (() -> Unit)? = null,
    /**
     * Shares the release's own YouTube Music link — the album/playlist
     * counterpart to a track's own Share tile in [SongActionsMenu]. Null for
     * anything with no such link to share: an artist card, or a page built
     * from something other than a real browse id (a Local Music grouping).
     */
    onShare: (() -> Unit)? = null,
    /**
     * Set whenever [target] is a playlist, regardless of who owns it — pinning
     * doesn't touch the account, only what sits at the top of this device's
     * Library tab. Null everywhere else (albums, artists), where "pin" has
     * nothing to mean.
     */
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onRename: ((String) -> Unit)? = null,
    /**
     * Opens the reorder page for one of the account's own playlists — set
     * under the same rule as [onRename], since YouTube refuses to rearrange a
     * playlist the account only saved.
     */
    onReorder: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    /**
     * Removes the files this release was downloaded as, when it was downloaded
     * whole — see [BrowseTarget.downloadId]. Independent of [onDelete]: that one
     * deletes the playlist from the account, this one only ever touches what's
     * on the device, so both can be offered together for an owned playlist that
     * also happens to be downloaded.
     */
    onDeleteDownload: (() -> Unit)? = null,
    /**
     * Rename: a text field and its keyboard have no place on a menu floating
     * over the page, so the row hands the job to the host, which raises a
     * sheet holding only the form — this, composed again with [startRenaming].
     */
    onRenameInSheet: (() -> Unit)? = null,
    startRenaming: Boolean = false,
) {
    var renaming by remember { mutableStateOf(startRenaming) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var confirmingDeleteDownload by remember { mutableStateOf(false) }
    var showingAlbumInfo by remember { mutableStateOf(false) }
    if (showingAlbumInfo) AlbumInfoDialog(target) { showingAlbumInfo = false }

    val playlist = target.playlist
    if (renaming && playlist != null && onRename != null) {
        RenamePlaylistForm(
            playlist = playlist,
            onBack = { renaming = false },
            onRename = onRename,
            modifier = modifier,
        )
        return
    }

    CompositionLocalProvider(LocalActionRowStyle provides ActionRowStyle.Menu) {
        Column(
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (!target.fromCard) {
                onAddToPlaylists?.let {
                    ActionRow(
                        icon = SfIcons.AddToPlaylist,
                        label = stringResource(R.string.add_to_playlist),
                        onClick = it,
                    )
                }
            }
            onPlay?.let { ActionRow(SfIcons.Play, stringResource(R.string.play), onClick = it) }
            onShuffle?.let { ActionRow(SfIcons.Shuffle, stringResource(R.string.shuffle), onClick = it) }
            if (target.fromCard) {
                onAddToPlaylists?.let {
                    ActionRow(
                        icon = SfIcons.AddToPlaylist,
                        label = stringResource(R.string.add_to_playlist),
                        onClick = it,
                    )
                }
            }
            ActionRow(
                SfIcons.PlayNext,
                stringResource(R.string.play_next),
                onClick = onPlayNext,
            )
            ActionRow(
                SfIcons.PlayLast,
                stringResource(R.string.add_to_queue),
                onClick = onAddToQueue,
            )
            onDownloadAll?.let { download ->
                // Saying which of the three it is, rather than offering the same row
                // whatever the state — this is where a release is asked for now that
                // its page's header spends that spot on the search, and a menu that
                // can't say "already on the device" leaves the question open. The
                // tap is left live in every state: [Downloads.enqueue] leaves a
                // track that is saved, queued or running alone.
                val active by Downloads.active.collectAsStateWithLifecycle()
                val requested by Downloads.requested.collectAsStateWithLifecycle()
                val saved by Downloads.saved.collectAsStateWithLifecycle()
                // Only the tracks *this release* asked for — two releases can share
                // a track, and reading the whole queue would show this release
                // waiting on a download some other one started. Failed entries stay
                // in [Downloads.active] until dismissed, and a failure is not a wait.
                val waiting = target.browseId?.let { requested[it] }.orEmpty().any { id ->
                    when (active[id]) {
                        is DownloadState.Queued, is DownloadState.Running -> true
                        else -> false
                    }
                }
                // The same reading [DownloadedBadge] does per row: a release counts
                // as downloaded once every one of its tracks is in the saved set,
                // not from any record of the release itself. Empty for a card whose
                // page was never opened, which is not an answer either way.
                val ids = remember(target.songs) { target.songs.mapTo(HashSet()) { it.videoId } }
                val downloaded = !waiting && ids.isNotEmpty() && ids.all { it in saved }
                ActionRow(
                    icon = when {
                        waiting -> SfIcons.Clock
                        downloaded -> SfIcons.Downloaded
                        else -> SfIcons.Download
                    },
                    label = stringResource(R.string.download_all),
                    value = when {
                        waiting -> stringResource(R.string.downloading)
                        downloaded -> stringResource(R.string.downloaded)
                        else -> null
                    },
                    onClick = download,
                )
            }
            onOpen?.let {
                ActionRow(
                    SfIcons.Open,
                    target.type.localizedOpenLabel(),
                    onClick = it,
                )
            }
            onShare?.let {
                ActionRow(SfIcons.Share, stringResource(R.string.share), onClick = it)
            }
            if (target.type == BrowseType.ALBUM) {
                ActionRow(SfIcons.Info, stringResource(R.string.album_info)) {
                    showingAlbumInfo = true
                }
            }
            onTogglePin?.let {
                ActionRow(
                    SfIcons.Pin,
                    stringResource(if (isPinned) R.string.unpin else R.string.pin),
                    onClick = it,
                )
            }
            if (onRename != null) {
                ActionRow(SfIcons.Pencil, stringResource(R.string.rename)) {
                    if (onRenameInSheet != null) {
                        onRenameInSheet()
                    } else {
                        renaming = true
                    }
                }
            }
            onReorder?.let {
                ActionRow(SfIcons.Reorder, stringResource(R.string.reorder_songs), onClick = it)
            }
            if (onDelete != null) {
                if (confirmingDelete) {
                    ActionRow(
                        icon = SfIcons.Trash,
                        label = stringResource(R.string.delete_playlist_confirmation, target.title),
                        tint = MaterialTheme.colorScheme.error,
                        onClick = onDelete,
                    )
                } else {
                    ActionRow(SfIcons.Trash, stringResource(R.string.delete_playlist)) { confirmingDelete = true }
                }
            }
            if (onDeleteDownload != null) {
                if (confirmingDeleteDownload) {
                    ActionRow(
                        icon = SfIcons.Trash,
                        label = stringResource(R.string.delete_download_confirmation, target.title),
                        tint = MaterialTheme.colorScheme.error,
                        onClick = onDeleteDownload,
                    )
                } else {
                    ActionRow(SfIcons.Trash, stringResource(R.string.delete_download)) {
                        confirmingDeleteDownload = true
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseType.localizedOpenLabel(): String = when (this) {
    BrowseType.ALBUM -> stringResource(R.string.open_album)
    BrowseType.ARTIST -> stringResource(R.string.open_artist)
    BrowseType.PLAYLIST -> stringResource(R.string.open_playlist)
    BrowseType.OTHER -> stringResource(R.string.open)
}

/** Album info, exactly the song-info card's shape: title, hairlines, rows, Done. */
@androidx.compose.runtime.Composable
private fun AlbumInfoDialog(target: BrowseTarget, onDismiss: () -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val year = Regex("""\b(19|20)\d{2}\b""").find(target.subtitle)?.value
    val artist = albumArtistFromSubtitle(target.subtitle)
    val rows = listOfNotNull(
        artist.takeIf { it.isNotBlank() }?.let { "artist" to it },
        target.songs.size.takeIf { it > 0 }?.let { "tracks" to it.toString() },
        year?.let { "year" to it },
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .width(ALERT_WIDTH)
                .clip(RoundedCornerShape(ALERT_CORNER))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = (0.92f * (com.music.bitchord.data.settings.AppSettings.glassOpacity.collectAsStateWithLifecycle().value / 0.4f)).coerceIn(0.18f, 0.97f)))
                .border(0.5.dp, onSurface.copy(alpha = 0.18f), RoundedCornerShape(ALERT_CORNER)),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 19.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.album_info),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, fontWeight = FontWeight.W600),
                    color = onSurface, textAlign = TextAlign.Center,
                )
                Text(
                    text = target.title,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = onSurface, textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            AlertRule()
            rows.forEachIndexed { index, (kind, value) ->
                if (index > 0) AlertRule(Modifier.padding(start = 16.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        // «Artista», capital first like the other
                        // row labels: R.string.artist is lowercase
                        // for mid-sentence use elsewhere.
                        text = stringResource(
                            when (kind) {
                                "artist" -> R.string.artist
                                "tracks" -> R.string.songs
                                else -> R.string.song_info_release_date
                            },
                        ).replaceFirstChar { it.uppercase() },
                        color = onSurface.copy(alpha = 0.6f), fontSize = 15.sp,
                    )
                    Text(text = value, color = onSurface, fontSize = 15.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
            AlertRule()
            AlertAction(label = stringResource(R.string.done), emphasised = true, onClick = onDismiss)
        }
    }
}

/**
 * The artist alone out of a release subtitle, which arrives glued
 * («Álbum • Zara Larsson • 2025»): release type and year dropped,
 * the credit kept. Album info and the album story card both read it.
 */
internal fun albumArtistFromSubtitle(subtitle: String): String {
    val year = Regex("""\b(19|20)\d{2}\b""").find(subtitle)?.value
    return subtitle
        .split('•', '·')
        .map { it.trim() }
        .filter { part ->
            part.isNotBlank() && part != year &&
                part.lowercase() !in setOf(
                    "album", "álbum", "single", "sencillo", "ep",
                    "playlist", "lista de reproducción",
                )
        }
        .joinToString(", ")
}
