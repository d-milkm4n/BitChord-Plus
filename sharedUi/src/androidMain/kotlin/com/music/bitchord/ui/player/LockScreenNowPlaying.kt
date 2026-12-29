package com.music.bitchord.ui.player

import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.model.artworkAt
import coil3.request.ImageRequest
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.music.bitchord.ui.haptics.rememberHaptics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.LockShortcut
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.close_lyrics
import com.music.bitchord.sharedui.resources.open_lyrics
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_player_next
import com.music.bitchord.sharedui.resources.ic_player_pause
import com.music.bitchord.sharedui.resources.ic_player_play
import com.music.bitchord.sharedui.resources.ic_player_previous
import com.music.bitchord.sharedui.resources.like
import com.music.bitchord.sharedui.resources.queue
import com.music.bitchord.sharedui.resources.queue_repeat
import com.music.bitchord.sharedui.resources.queue_shuffle
import com.music.bitchord.sharedui.resources.lock_flashlight
import com.music.bitchord.sharedui.resources.lock_now_playing
import com.music.bitchord.sharedui.resources.lock_open_custom_app
import com.music.bitchord.sharedui.resources.lock_open_app
import com.music.bitchord.sharedui.resources.lock_sleep_timer
import com.music.bitchord.sharedui.resources.pause
import com.music.bitchord.sharedui.resources.play
import com.music.bitchord.sharedui.resources.remove_from_liked
import com.music.bitchord.sharedui.resources.widget_next
import com.music.bitchord.sharedui.resources.widget_previous
import com.music.bitchord.ui.components.ExplicitBadge
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.haptics.Haptic
import java.util.Locale
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

/**
 * The lock screen card's contents, drawn with the main player's own parts so
 * the two read as one design: its title and artist marquee in its type, its
 * star, transport glyphs (press motion included) and output glyph, its
 * scrubber, and its blend — secondary ink colour-dodged into whatever is
 * behind, so the cover's colour comes through the glyphs and the times.
 *
 * Laid out as Apple's lock screen card: credits on top, the scrubber with the
 * times either side, then the star, the transport and the output in one row.
 */
@Composable
fun LockScreenNowPlaying(
    song: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    positionMs: () -> Long,
    durationMs: Long,
    liked: Boolean,
    canLike: Boolean,
    hasNext: Boolean,
    onToggleLike: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    /** The lyrics are up over the blurred screen above the card. */
    lyricsOpen: Boolean,
    onToggleLyrics: () -> Unit,
    /** The sideways skip, whose slide the credits follow; see [lockScreenTrackSwipe]. */
    swipe: LockScreenTrackSwipe,
    modifier: Modifier = Modifier,
    /** Fork v9: Material You frosted card instead of liquid glass. */
    materialYou: Boolean = false,
    /** Fork v9: the two customisable slots either side of the transport. */
    leftShortcut: LockShortcut = LockShortcut.LIKE,
    rightShortcut: LockShortcut = LockShortcut.LYRICS,
    /** Fork v9: the standing karaoke mic beside the right slot (v8 layout). */
    showKaraokeMic: Boolean = true,
    shuffleOn: Boolean = false,
    /** Player.REPEAT_MODE_* for the repeat slot's lit state. */
    repeatMode: Int = 0,
    sleepTimerOn: Boolean = false,
    /** Fork v9: every slot action except KARAOKE, which renders its own mic. */
    onShortcut: (LockShortcut) -> Unit = {},
    /** Fork v11: torch state, so a FLASHLIGHT slot shows on/off. */
    torchOn: Boolean = false,
    leftAppPackage: String = "",
    rightAppPackage: String = "",
    onOpenCustomApp: (String) -> Unit = {},
) {
    // Fork v8: the card content's measured height, so the karaoke panel can
    // float clear above the card's top edge (see LockTransport). Measured,
    // not assumed: a larger font scale grows the credits and the scrubber.
    var contentHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    CompositionLocalProvider(LocalPlayerChrome provides true) {
        Column(
            modifier.fillMaxWidth().onSizeChanged {
                contentHeight = with(density) { it.height.toDp() }
            },
        ) {
            SlidingSongInfo(
                song = song,
                transition = swipe.transition,
                modifier = Modifier.fillMaxWidth().additiveChrome(true),
            ) { infoSong -> LockCredits(infoSong, materialYou) }
            Spacer(Modifier.height(if (materialYou) 12.dp else 10.dp))
            LockScrubber(positionMs = positionMs, durationMs = durationMs, onSeek = onSeek, materialYou = materialYou, isPlaying = isPlaying)
            // The wavy bar keeps clear air before the transport row.
            Spacer(Modifier.height(if (materialYou) 8.dp else 4.dp))
            LockTransport(
                isPlaying = isPlaying,
                isLoading = isLoading,
                liked = liked,
                canLike = canLike,
                hasNext = hasNext,
                onToggleLike = onToggleLike,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                lyricsOpen = lyricsOpen,
                onToggleLyrics = onToggleLyrics,
                materialYou = materialYou,
                leftShortcut = leftShortcut,
                rightShortcut = rightShortcut,
                showKaraokeMic = showKaraokeMic,
                shuffleOn = shuffleOn,
                repeatMode = repeatMode,
                sleepTimerOn = sleepTimerOn,
                onShortcut = onShortcut,
                torchOn = torchOn,
                leftAppPackage = leftAppPackage,
                rightAppPackage = rightAppPackage,
                onOpenCustomApp = onOpenCustomApp,
                karaokePanelLift = if (contentHeight > 0.dp) {
                    // Mic top sits contentHeight-29dp below the card's top
                    // edge (16dp card padding, 56dp transport row, 34dp disc
                    // centred in it); the panel's own gap above the mic is
                    // ~10dp, so this lands its foot 12dp above the card.
                    (contentHeight - 27.dp).coerceAtLeast(0.dp)
                } else {
                    120.dp
                },
            )
        }
    }
}

/**
 * Title over artist, centred as the lock screen card sets them, crawling when
 * too long as the main player's credits do: a line that fits wraps its text
 * and sits in the middle, one that doesn't fills the width and scrolls.
 */
@Composable
private fun LockCredits(song: Song, materialYou: Boolean = false) {
    var titleOverflowing by remember(song.videoId) { mutableStateOf(false) }
    // Fork v11: in Material You the artist line takes the song
    // palette's accent (the lock chrome wraps this card in a scheme
    // derived from the artwork); liquid glass keeps its chrome white.
    val artistColor = if (materialYou) MaterialTheme.colorScheme.primary else chromeWhite(0.55f)
    // The blend is on the sliding box round both blocks: a layer per block
    // would add each onto the other mid-slide rather than onto the cover.
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MarqueeText(
            text = song.title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = if (materialYou) 22.sp else LOCK_CREDIT_SIZE,
                fontWeight = if (materialYou) FontWeight.W700 else null,
            ),
            color = Color.White,
            leading = if (song.isExplicit == true) {
                { ExplicitBadge(color = artistColor) }
            } else {
                null
            },
            onOverflowChange = { titleOverflowing = it },
        )
        MarqueeText(
            text = song.artist,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.W500, fontSize = if (materialYou) 18.sp else LOCK_CREDIT_SIZE),
            color = artistColor,
            startDelayMillis = if (titleOverflowing) MARQUEE_ARTIST_STAGGER_MS else 0L,
        )
    }
}

/** A step under the main player's 20sp: the card is narrower than the player's column. */
private val LOCK_CREDIT_SIZE = 18.sp

/** Elapsed, the bar, and what is left; dragged, it scrubs and seeks on letting go. */
@Composable
private fun LockScrubber(positionMs: () -> Long, durationMs: Long, onSeek: (Long) -> Unit, materialYou: Boolean = false, isPlaying: Boolean = false) {
    var scrub by remember { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(0L)
    val played = scrub?.let { (it * duration).toLong() } ?: positionMs().coerceIn(0L, duration)
    val fraction = scrub ?: if (duration > 0) played.toFloat() / duration else 0f
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp)
    val timeColor = brightRowInk()
    val ink = sliderInk()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = lockTime(played),
            style = timeStyle,
            color = timeColor,
            modifier = Modifier.widthIn(min = 36.dp).brightRowChrome(true),
        )
        ThinSlider(
            value = fraction.coerceIn(0f, 1f),
            onValueChange = { scrub = it },
            onValueChangeFinished = {
                scrub?.takeIf { duration > 0 }?.let { onSeek((it * duration).toLong()) }
                scrub = null
            },
            idleHeight = 6.dp,
            activeHeight = 11.dp,
            vibrant = ink != null,
            // Fork v11: Material You progress in the song's accent.
            activeColor = if (materialYou) MaterialTheme.colorScheme.primary
                else ink?.active ?: Color.White.copy(alpha = 0.92f),
            inactiveColor = if (materialYou) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.26f)
                else ink?.inactive ?: Color.White.copy(alpha = 0.26f),
            markerColor = if (materialYou) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                else ink?.marker ?: Color.White.copy(alpha = 0.5f),
            wavy = materialYou,
            // Fork v12.3.1: undulating while it advances (Material 3 Expressive).
            waveAnimated = materialYou && isPlaying,
            modifier = Modifier.weight(1f).padding(horizontal = if (materialYou) 12.dp else 8.dp),
        )
        Text(
            text = "-" + lockTime((duration - played).coerceAtLeast(0L)),
            style = timeStyle.copy(textAlign = TextAlign.End),
            color = timeColor,
            modifier = Modifier.widthIn(min = 40.dp).brightRowChrome(true),
        )
    }
}

private fun lockTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(Locale.ROOT, total / 60, total % 60)
}

/** Star, previous, play/pause, next and output — the main player's glyphs, card-sized. */
@Composable
private fun LockTransport(
    isPlaying: Boolean,
    isLoading: Boolean,
    liked: Boolean,
    canLike: Boolean,
    hasNext: Boolean,
    onToggleLike: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    lyricsOpen: Boolean,
    onToggleLyrics: () -> Unit,
    /** Fork v8: how far the karaoke panel floats above its mic, clear of the card. */
    karaokePanelLift: Dp,
    materialYou: Boolean = false,
    leftShortcut: LockShortcut = LockShortcut.LIKE,
    rightShortcut: LockShortcut = LockShortcut.LYRICS,
    showKaraokeMic: Boolean = true,
    shuffleOn: Boolean = false,
    repeatMode: Int = 0,
    sleepTimerOn: Boolean = false,
    onShortcut: (LockShortcut) -> Unit = {},
    torchOn: Boolean = false,
    leftAppPackage: String = "",
    rightAppPackage: String = "",
    onOpenCustomApp: (String) -> Unit = {},
) {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val previousMotion = rememberPlayerSkipMotion(active = true, reduceMotion = reduceAnimation)
    val nextMotion = rememberPlayerSkipMotion(active = true, reduceMotion = reduceAnimation)
    val playVector = vectorResource(Res.drawable.ic_player_play)
    val pauseVector = vectorResource(Res.drawable.ic_player_pause)
    val playPauseMotion = rememberExpandedPlayPauseMotion(
        isPlaying = isPlaying,
        active = !isLoading && playVector.root.size > 0 && pauseVector.root.size > 0,
        reduceMotion = reduceAnimation,
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LockSlot(
            action = leftShortcut,
            liked = liked,
            canLike = canLike,
            lyricsOpen = lyricsOpen,
            shuffleOn = shuffleOn,
            repeatMode = repeatMode,
            sleepTimerOn = sleepTimerOn,
            karaokePanelLift = karaokePanelLift,
            karaokePanelRightShift = (-46).dp,
            onShortcut = onShortcut,
            torchOn = torchOn,
            materialYou = materialYou,
            appPackage = leftAppPackage,
            onOpenCustomApp = onOpenCustomApp,
        )
        Box(
            Modifier.then(
                if (materialYou) Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                else Modifier,
            ),
            contentAlignment = Alignment.Center,
        ) {
        TransportGlyph(
            icon = Res.drawable.ic_player_previous,
            contentDescription = stringResource(Res.string.widget_previous),
            size = LOCK_SKIP_SIZE,
            touchSize = LOCK_TOUCH_SIZE,
            heightScale = PLAYER_SKIP_HEIGHT_SCALE,
            onClick = onPrevious,
            haptic = Haptic.SkipPrevious,
            skipMotion = previousMotion,
            skipPrevious = true,
        )
        }
        if (isLoading && !isPlaying) {
            Box(Modifier.size(LOCK_TOUCH_SIZE), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
            }
        } else if (materialYou) {
            // Expressive: big tonal play button, frosted tinted, its
            // shape morphing circle (playing) to squircle (paused).
            val corner by androidx.compose.animation.core.animateDpAsState(
                targetValue = if (isPlaying) 36.dp else 24.dp,
                label = "playShape",
            )
            Box(
                Modifier
                    .size(72.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(corner))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center,
            ) {
                TransportGlyph(
                    icon = if (isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play,
                    contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                    size = LOCK_PLAY_SIZE,
                    touchSize = 72.dp,
                    onClick = onPlayPause,
                    haptic = if (isPlaying) Haptic.Pause else Haptic.Resume,
                    playPauseMotion = playPauseMotion,
                )
            }
        } else {
            TransportGlyph(
                icon = if (isPlaying) Res.drawable.ic_player_pause else Res.drawable.ic_player_play,
                contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                size = LOCK_PLAY_SIZE,
                touchSize = LOCK_TOUCH_SIZE,
                onClick = onPlayPause,
                haptic = if (isPlaying) Haptic.Pause else Haptic.Resume,
                playPauseMotion = playPauseMotion,
            )
        }
        Box(
            Modifier.then(
                if (materialYou) Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                else Modifier,
            ),
            contentAlignment = Alignment.Center,
        ) {
        TransportGlyph(
            icon = Res.drawable.ic_player_next,
            contentDescription = stringResource(Res.string.widget_next),
            size = LOCK_SKIP_SIZE,
            touchSize = LOCK_TOUCH_SIZE,
            heightScale = PLAYER_SKIP_HEIGHT_SCALE,
            onClick = onNext,
            enabled = hasNext,
            haptic = Haptic.SkipNext,
            skipMotion = nextMotion,
        )
        }
        // Fork v7: karaoke beside lyrics, bottom-right of the card as the user
        // asked. The main player's own mic control: tap toggles karaoke
        // (buffer hold included), all without unlocking. Hidden when the
        // feature is off in Settings. Fork v8: while on, its stem panel
        // floats above the card at the right — discs lined up with the
        // card's right content edge (44dp lyrics glyph + 2dp gap past the
        // mic) — instead of across the title, artist and scrubber.
        Row(verticalAlignment = Alignment.CenterVertically) {
            val karaokeFeature by PlayerSettings.karaokeFeature.collectAsStateWithLifecycle()
            // Fork v9: the standing mic of the v8 layout, present unless a
            // slot itself is KARAOKE (then that slot is the mic, panel and
            // all) or the feature is off. The panel still floats above the
            // card at the right, discs lined up with its right content edge.
            // Fork v11: the standing mic moved out of the card — it
            // floats over the lyrics, right side, only while they are
            // open (host draws it). Nothing karaoke here without lyrics.
            if (karaokeFeature && showKaraokeMic) {
                // (kept for layout parity: no mic in the transport row)
            }
            LockSlot(
                action = rightShortcut,
                liked = liked,
                canLike = canLike,
                lyricsOpen = lyricsOpen,
                shuffleOn = shuffleOn,
                repeatMode = repeatMode,
                sleepTimerOn = sleepTimerOn,
                karaokePanelLift = karaokePanelLift,
                karaokePanelRightShift = 0.dp,
                onShortcut = onShortcut,
                torchOn = torchOn,
                materialYou = materialYou,
                appPackage = rightAppPackage,
                onOpenCustomApp = onOpenCustomApp,
            )
        }
    }
}

/**
 * The main player's sideways skip, for the lock screen: the credits slide with
 * the finger, the neighbouring track's sliding in behind them, and a drag past
 * the threshold settles the slide and changes the track.
 */
@Stable
class LockScreenTrackSwipe internal constructor(internal val transition: SongInfoTransition)

@Composable
fun rememberLockScreenTrackSwipe(song: Song): LockScreenTrackSwipe {
    val scope = rememberCoroutineScope()
    val swipe = remember(scope) { LockScreenTrackSwipe(SongInfoTransition(scope)) }
    SideEffect { swipe.transition.observe(song) }
    DisposableEffect(swipe) { onDispose { swipe.transition.clear() } }
    return swipe
}

/**
 * A sideways drag anywhere under this skips: left to the next track, right to
 * the one before, as on the main player. Anything under it that takes a
 * sideways drag first (the scrubber) keeps it.
 */
@Composable
fun Modifier.lockScreenTrackSwipe(
    swipe: LockScreenTrackSwipe,
    song: Song,
    queue: List<Song>,
    queueIndex: Int,
    hasPrevious: Boolean,
    hasNext: Boolean,
    currentSong: () -> Song?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier {
    val haptics = rememberHaptics()
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val begin by rememberUpdatedState {
        swipe.transition.beginDrag(
            song = song,
            next = songInfoNeighbour(queue, queueIndex, next = true, available = hasNext),
            previous = songInfoNeighbour(queue, queueIndex, next = false, available = hasPrevious),
        )
    }
    val release by rememberUpdatedState { total: Float ->
        when {
            total <= -threshold && hasNext -> {
                haptics.play(Haptic.SkipNext)
                swipe.transition.finishDrag(next = true, currentSong = currentSong, canSlide = { true }, action = onNext)
            }
            total >= threshold && hasPrevious -> {
                haptics.play(Haptic.SkipPrevious)
                swipe.transition.finishDrag(next = false, currentSong = currentSong, canSlide = { true }, action = onPrevious)
            }
            else -> swipe.transition.cancelDrag()
        }
    }
    return pointerInput(swipe) {
        var total = 0f
        var accepted = false
        detectHorizontalDragGestures(
            onDragStart = {
                total = 0f
                accepted = begin()
            },
            onDragCancel = { if (accepted) swipe.transition.cancelDrag() },
            onDragEnd = { if (accepted) release(total) },
            onHorizontalDrag = { change, delta ->
                if (!accepted) return@detectHorizontalDragGestures
                change.consume()
                total += delta
                swipe.transition.dragBy(total)
            },
        )
    }
}

/**
 * The clip the main player would play for [this] in a window [windowWidth]
 * wide — the tall rendition where it runs full-window — so the lock screen
 * asks for the same file and the canvas cache serves it, rather than a second
 * rendition coming over the network.
 */
fun CanvasArtwork.lockScreenRendition(windowWidth: Dp): CanvasArtwork =
    nowPlayingRendition(playerFillsWindow(windowWidth))

/**
 * The main player's own cover request for [artworkUrl]: the same URL, size and
 * memory-cache key, so the lock screen draws the decode the player already
 * holds instead of decoding — or fetching — it again.
 */
fun lockScreenCoverRequest(context: Context, artworkUrl: String?): ImageRequest.Builder =
    playerCoverRequest(context, artworkUrl.artworkAt(ART_PX))

/**
 * The main player's lyrics panel, for the lock screen: the same lines, sweep,
 * glow and spacing, following [position] through the listener's lyric offset,
 * and a tap on a line seeks to it. Nothing to reveal by tapping here, so the
 * panel is told its controls are already open.
 */
@Composable
fun LockScreenLyrics(
    lines: List<LyricLine>?,
    trackKey: String,
    /** The lookup for this track is still running. */
    looking: Boolean,
    position: PlaybackPosition,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    /** Where the sung line sits from the panel's top: below whatever fade is laid over it. */
    focusTop: Dp,
    modifier: Modifier = Modifier,
) {
    val playhead = rememberLyricPlayhead(position)
    val offsetMs by PlayerSettings.lyricsOffsetMs.collectAsStateWithLifecycle()
    LyricsPanel(
        lines = lines.orEmpty(),
        trackKey = trackKey,
        playhead = playhead,
        looking = looking,
        isPlaying = isPlaying && position.advancing,
        onSeekToLine = { onSeek(adjustedLyricsSeekTarget(it, offsetMs)) },
        controlsOpen = true,
        onRevealControls = {},
        onHideControls = {},
        focusTop = focusTop,
        modifier = modifier,
    )
}

/**
 * The transport at card size, in the main player's proportions: play/pause
 * 74dp beside 53dp skips there, so 1.4 times the skips here too. The skips
 * are also drawn a little flatter than wide, which a play glyph at their size
 * would never make up for.
 */
private val LOCK_SKIP_SIZE = 37.dp
private val LOCK_PLAY_SIZE = 52.dp
private val LOCK_TOUCH_SIZE = 56.dp

/**
 * Fork v9: one customisable lock slot in the transport row. KARAOKE renders
 * the mic itself, so its stem panel floats above the card exactly as the
 * standing mic's does; every other action is the host's to run. Glyphs are
 * the player's own, dodged into the cover, lit while their state is on.
 * FLASHLIGHT / OPEN_APP draw their real glyphs here too (Fork v11).
 */
@Composable
private fun LockSlot(
    action: LockShortcut,
    liked: Boolean,
    canLike: Boolean,
    lyricsOpen: Boolean,
    shuffleOn: Boolean,
    repeatMode: Int,
    sleepTimerOn: Boolean,
    karaokePanelLift: Dp,
    karaokePanelRightShift: Dp,
    onShortcut: (LockShortcut) -> Unit,
    torchOn: Boolean = false,
    materialYou: Boolean = false,
    appPackage: String = "",
    onOpenCustomApp: (String) -> Unit = {},
) {
    when (action) {
        LockShortcut.NONE -> Spacer(Modifier.size(34.dp))
        LockShortcut.KARAOKE -> {
            val karaokeFeature by PlayerSettings.karaokeFeature.collectAsStateWithLifecycle()
            // Fork v12.5.3 : a karaoke slot he placed himself
            // always paints its mic and works — lyrics open or not.
            // The v11 lyrics-only rule left his left slot an empty
            // spacer: no icon, dead tap.
            if (karaokeFeature) {
                KaraokeControl(
                    panelLift = karaokePanelLift,
                    panelRightShift = karaokePanelRightShift,
                    lockPanel = true,
                )
            } else {
                Spacer(Modifier.size(34.dp))
            }
        }
        LockShortcut.LIKE -> if (canLike) {
            BottomGlyph(
                icon = if (PlayerSettings.likeHeart.collectAsStateWithLifecycle().value) {
                    if (liked) BitChordIcons.HeartFilled else BitChordIcons.Heart
                } else if (liked) BitChordIcons.StarFilled else BitChordIcons.Star,
                contentDescription = stringResource(
                    if (liked) Res.string.remove_from_liked else Res.string.like,
                ),
                onClick = { onShortcut(action) },
                haptic = if (liked) Haptic.ToggleOff else Haptic.ToggleOn,
                iconSize = 25.dp,
                vibrant = true,
            )
        } else {
            Spacer(Modifier.size(34.dp))
        }
        LockShortcut.LYRICS -> BottomGlyph(
            icon = BitChordIcons.LyricsQuote,
            contentDescription = stringResource(
                if (lyricsOpen) Res.string.close_lyrics else Res.string.open_lyrics,
            ),
            onClick = { onShortcut(action) },
            highlighted = lyricsOpen,
            vibrant = true,
        )
        LockShortcut.SHUFFLE -> BottomGlyph(
            icon = BitChordIcons.Shuffle,
            contentDescription = stringResource(Res.string.queue_shuffle),
            onClick = { onShortcut(action) },
            highlighted = shuffleOn,
            vibrant = true,
        )
        LockShortcut.REPEAT -> BottomGlyph(
            icon = BitChordIcons.Repeat,
            contentDescription = stringResource(Res.string.queue_repeat),
            onClick = { onShortcut(action) },
            highlighted = repeatMode != 0,
            vibrant = true,
        )
        LockShortcut.QUEUE -> BottomGlyph(
            icon = BitChordIcons.Queue,
            contentDescription = stringResource(Res.string.queue),
            onClick = { onShortcut(action) },
            vibrant = true,
        )
        LockShortcut.SLEEP_TIMER -> BottomGlyph(
            icon = BitChordIcons.Clock,
            contentDescription = stringResource(Res.string.lock_sleep_timer),
            onClick = { onShortcut(action) },
            highlighted = sleepTimerOn,
            vibrant = true,
        )
        // Fork v11: real glyphs. A music note stood in here until the user
        // put the flashlight in this slot and got a note; the torch now
        // shows on/off, and open-app its own arrow-out-of-box.
        LockShortcut.FLASHLIGHT -> BottomGlyph(
            icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
            contentDescription = stringResource(Res.string.lock_flashlight),
            onClick = { onShortcut(action) },
            highlighted = torchOn,
            vibrant = true,
        )
        LockShortcut.NOW_PLAYING -> BottomGlyph(
            icon = Icons.Rounded.GraphicEq,
            contentDescription = stringResource(Res.string.lock_now_playing),
            onClick = { onShortcut(action) },
            vibrant = true,
        )
        // Fork v11.2: the chosen app as a one-tint glyph, like every
        // other slot beside the transport, in a glass disc (frosted
        // Material You container in that style). Gone app: empty slot.
        LockShortcut.CUSTOM_APP -> {
            val appIcon = rememberLockAppIcon(appPackage)
            if (appIcon != null) {
                val scheme = MaterialTheme.colorScheme
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (materialYou) scheme.primaryContainer.copy(alpha = 0.72f)
                            else Color.White.copy(alpha = 0.10f),
                        )
                        .border(
                            0.8.dp,
                            if (materialYou) scheme.outlineVariant.copy(alpha = 0.5f)
                            else Color.White.copy(alpha = 0.18f),
                            CircleShape,
                        )
                        .clickable { onOpenCustomApp(appPackage) },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = appIcon,
                        contentDescription = stringResource(Res.string.lock_open_custom_app),
                        colorFilter = ColorFilter.tint(
                            if (materialYou) scheme.onPrimaryContainer else VibrantChromeInk,
                        ),
                        modifier = Modifier
                            .size(26.dp)
                            .then(if (materialYou) Modifier else Modifier.vibrantChrome(true)),
                    )
                }
            } else {
                Spacer(Modifier.size(44.dp))
            }
        }
        LockShortcut.CAST -> BottomGlyph(
            icon = if (PlayerSettings.castIconGoogle.collectAsStateWithLifecycle().value) Icons.Rounded.Cast else BitChordIcons.AirPlay,
            contentDescription = "Cast",
            onClick = { onShortcut(action) },
            vibrant = true,
        )
        // Fork: the BitChord + logo monochrome at one tint in its
        // disc, like the custom-app slot — no arrow, no red logo.
        LockShortcut.OPEN_APP -> {
            val ownPackage = androidx.compose.ui.platform.LocalContext.current.packageName
            val logo = rememberLockAppIcon(ownPackage)
            if (logo != null) {
                val scheme = MaterialTheme.colorScheme
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (materialYou) scheme.primaryContainer.copy(alpha = 0.72f)
                            else Color.White.copy(alpha = 0.10f),
                        )
                        .border(
                            0.8.dp,
                            if (materialYou) scheme.outlineVariant.copy(alpha = 0.5f)
                            else Color.White.copy(alpha = 0.18f),
                            CircleShape,
                        )
                        .clickable { onShortcut(action) },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = logo,
                        contentDescription = stringResource(Res.string.lock_open_app),
                        colorFilter = ColorFilter.tint(
                            if (materialYou) scheme.onPrimaryContainer else VibrantChromeInk,
                        ),
                        modifier = Modifier
                            .size(26.dp)
                            .then(if (materialYou) Modifier else Modifier.vibrantChrome(true)),
                    )
                }
            } else {
                BottomGlyph(
                    icon = Icons.Rounded.OpenInNew,
                    contentDescription = stringResource(Res.string.lock_open_app),
                    onClick = { onShortcut(action) },
                    vibrant = true,
                )
            }
        }
    }
}

/**
 * Fork v9: the karaoke mic for a round lock button under the card, panel
 * floating above the card ([panelLift] measured by the host). Public
 * wrapper round the player's own control.
 */
@Composable
fun LockKaraokeButton(panelLift: Dp, panelRightShift: Dp = 0.dp) {
    val karaokeFeature by PlayerSettings.karaokeFeature.collectAsStateWithLifecycle()
    if (karaokeFeature) {
        KaraokeControl(
            panelLift = panelLift,
            panelRightShift = panelRightShift,
            lockPanel = true,
        )
    }
}

/**
 * Fork v11.2: an installed app's icon as a one-tint mask (white ink,
 * alpha from the glyph), or null if the app is gone. The adaptive
 * icon's monochrome layer — the themed-icon glyph — is the source
 * when the app ships one; otherwise the foreground/full icon's
 * luminance becomes the ink, so the mark still reads at one tint
 * beside the transport glyphs.
 */
@Composable
private fun rememberLockAppIcon(
    packageName: String,
): androidx.compose.ui.graphics.ImageBitmap? {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember(packageName) {
        if (packageName.isBlank()) {
            null
        } else {
            runCatching {
                val icon = context.packageManager.getApplicationIcon(packageName)
                val adaptive = icon as? android.graphics.drawable.AdaptiveIconDrawable
                val monochrome = if (android.os.Build.VERSION.SDK_INT >= 33) {
                    adaptive?.monochrome
                } else {
                    null
                }
                val source = monochrome ?: adaptive?.foreground ?: icon
                val size = 192
                val raw = android.graphics.Bitmap.createBitmap(
                    size, size, android.graphics.Bitmap.Config.ARGB_8888,
                )
                val canvas = android.graphics.Canvas(raw)
                if (adaptive != null && source !== icon) {
                    // Adaptive layers are drawn on a 108dp canvas with a
                    // 72dp safe zone; scale so the safe zone fills us.
                    val scale = size / 72f
                    canvas.scale(scale, scale)
                    canvas.translate(-18f, -18f)
                    source.setBounds(0, 0, 108, 108)
                } else {
                    source.setBounds(0, 0, size, size)
                }
                source.draw(canvas)
                val pixels = IntArray(size * size)
                raw.getPixels(pixels, 0, size, 0, 0, size, size)
                for (i in pixels.indices) {
                    val px = pixels[i]
                    val a = android.graphics.Color.alpha(px)
                    val ink = if (monochrome != null) {
                        a
                    } else {
                        // No themed glyph: luminance is the ink, so
                        // light marks on the icon stay readable.
                        val lum = (0.299f * android.graphics.Color.red(px) +
                            0.587f * android.graphics.Color.green(px) +
                            0.114f * android.graphics.Color.blue(px)) / 255f
                        (a * (0.25f + 0.75f * lum)).toInt().coerceIn(0, 255)
                    }
                    pixels[i] = android.graphics.Color.argb(ink, 255, 255, 255)
                }
                val mask = android.graphics.Bitmap.createBitmap(
                    size, size, android.graphics.Bitmap.Config.ARGB_8888,
                )
                mask.setPixels(pixels, 0, size, 0, 0, size, size)
                mask.asImageBitmap()
            }.getOrNull()
        }
    }
}

