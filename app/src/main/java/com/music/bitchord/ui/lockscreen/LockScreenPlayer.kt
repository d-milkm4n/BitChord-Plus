package com.music.bitchord.ui.lockscreen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast

import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.music.bitchord.ui.player.lockScreenCoverRequest
import com.music.bitchord.ui.player.lockScreenRendition
import androidx.compose.ui.geometry.Size
import kotlin.math.ceil
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.graphics.asComposePath
import android.graphics.Typeface
import android.graphics.RectF
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithCache
import com.music.bitchord.ui.player.lockScreenTrackSwipe
import com.music.bitchord.ui.player.rememberLockScreenTrackSwipe
import com.music.bitchord.ui.player.LockScreenTrackSwipe
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.painter.Painter
import kotlin.math.roundToInt
import com.music.bitchord.ui.player.vibrantChrome
import com.music.bitchord.ui.player.VibrantChromeInk
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.music.bitchord.ui.player.LockScreenLyrics
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.EmbeddedLyrics
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.material3.MaterialTheme
import com.music.bitchord.ui.player.additiveChrome
import com.music.bitchord.ui.player.LockScreenNowPlaying
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import com.music.bitchord.ui.theme.stableStatusBarInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import coil3.compose.AsyncImage
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFFlashlightOffFill
import com.composables.sfsymbols.monochrome.SFFlashlightOnFill
import com.music.bitchord.R
import com.music.bitchord.auth.SignedIn
import com.music.bitchord.data.LikeState
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.canvas.CanvasSource
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.usesDeviceLikes
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LockScreenClockMode
import com.music.bitchord.data.settings.LockScreenStyle
import com.music.bitchord.data.model.LockShortcut
import com.music.bitchord.ui.theme.rememberArtworkPalette
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import com.music.bitchord.playback.QueueShuffle
import com.music.bitchord.playback.SleepTimer
import com.music.bitchord.playback.toggleShuffle
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.player.LockKaraokeButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.music.bitchord.playback.ACTION_TOGGLE_FAVORITE
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.graphics.FADE_CURVE_STOPS
import com.music.bitchord.ui.graphics.smootherStep
import com.music.bitchord.ui.player.CanvasArtworkPlayer
import com.music.bitchord.ui.player.CanvasContentMode
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.lockLiquidGlass
import com.music.bitchord.ui.player.FullArtworkBlurBackdrop
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.ui.player.rememberCanvasArtwork
import com.music.bitchord.ui.player.rememberFullArtworkBlurImage
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeEffectScope
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeSource
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** How much of the sleeve's height melts into the blurred cover below it — the main player's hero fade. */
private const val ART_FADE_FRACTION = 0.42f

/** How much of the sleeve's height melts into the blurred cover above it. */
private const val ART_TOP_FADE_FRACTION = 0.2f

/**
 * Where the sleeve's centre sits: halfway between the top of the screen and
 * the top of the card, so it fills the space above the player rather than the
 * screen as a whole. [cardTop] is 0 until the card has been laid out, and the
 * sleeve then sits on the screen's centre line.
 */
private fun artTop(cardTop: Dp, screen: Dp, art: Dp): Dp {
    val centre = if (cardTop > 0.dp) cardTop / 2 else screen / 2
    return (centre - art / 2).coerceIn(0.dp, (screen - art).coerceAtLeast(0.dp))
}

/** The lyrics' inset from the screen's sides, as in the main player's column. */
private val LYRICS_SIDE_PADDING = 26.dp

/** How far the lyrics take to dissolve, under the status bar and into the card. */
private val LYRICS_FADE_TOP = 120.dp
private val LYRICS_FADE_BOTTOM = 80.dp

/** How often a playing motion cover hands a frame to the backdrop, so its colour follows the clip. */
private const val LIVE_BACKDROP_REFRESH_MS = 100L

/** The longest edge of those frames: nothing finer survives the blur. */
private const val LIVE_BACKDROP_CAPTURE_PX = 64

/** The share of a lift the swipe has to cover before letting go unlocks. */
private val UNLOCK_DISTANCE = 110.dp

/** A flick upward this fast unlocks however short it was, in dp per second. */
private const val UNLOCK_FLING_DP_S = 900f

private val CardShape = RoundedCornerShape(30.dp)

/** Fork v11.2: Material You card, a much rounder squircle. */
private val MaterialCardShape = RoundedCornerShape(38.dp)

/**
 * Material 3 Expressive tonal icon-button shape for the bottom
 * shortcuts: a squircle, clearly not the Liquid Glass disc.
 */
private val MaterialShortcutShape = RoundedCornerShape(16.dp)

/**
 * The lock screen player: a clock over the full-bleed sleeve, the media card
 * near the foot of the screen, the flashlight and camera either side below it
 * and a home indicator to swipe up from.
 *
 * The sleeve is the main player's: a still cover full-width from the top edge,
 * melting into its own pre-blurred copy below and blurred again under the
 * status bar and clock; a motion cover the same, in the portrait rendition
 * where the provider has one; a Spotify Canvas across the whole screen, the
 * blur then at both ends.
 */
@Composable
internal fun LockScreenPlayer(
    /** Bumps each time an unlock that was asked for is called off. */
    unlockCancels: Int,
    onUnlock: () -> Unit,
    /** The flashlight and camera buttons are wanted at all. */
    quickActions: Boolean,
    torchAvailable: Boolean,
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenExternal: (android.content.Intent) -> Unit,
) {
    val clockMode by AppSettings.lockScreenClockMode.collectAsStateWithLifecycle()
    val lockStyle by AppSettings.lockScreenStyle.collectAsStateWithLifecycle()
    val materialYou = lockStyle == LockScreenStyle.MATERIAL_YOU
    val keepAwakeLyrics by AppSettings.lockScreenKeepAwakeLyrics.collectAsStateWithLifecycle()
    val controller = rememberMediaController()
    val player = rememberPlayerState(controller)
    val song = player.song

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val lift = remember { Animatable(0f) }
    val unlockPx = with(density) { UNLOCK_DISTANCE.toPx() }
    var unlocking by remember { mutableStateOf(false) }
    // The card's top edge, in the sleeve's own coordinates: the sleeve centres
    // in the space above it.
    var cardTop by remember { mutableStateOf(0.dp) }
    // Kept for the rest of the session, so lyrics opened on one lock are
    // still up on the next.
    var lyricsOpen by remember { mutableStateOf(LockScreenController.lyricsOpen) }
    val toggleLyrics = {
        lyricsOpen = !lyricsOpen
        LockScreenController.lyricsOpen = lyricsOpen
        // Fork v9: lyrics up is when Karaoke becomes likely; warm the stem
        // model now so the mic doesn't pay the session opening.
        if (lyricsOpen) AppSettings.karaokePrewarmRequests.value++
    }
    // Fork v9: screen stays on only while the lyrics are actually up.
    val lockView = LocalView.current
    DisposableEffect(keepAwakeLyrics, lyricsOpen, lockView) {
        lockView.keepScreenOn = keepAwakeLyrics && lyricsOpen
        onDispose { lockView.keepScreenOn = false }
    }

    // An unlock called off (Cancel on the PIN pad): settle back into place.
    LaunchedEffect(unlockCancels) {
        if (unlockCancels == 0) return@LaunchedEffect
        unlocking = false
        lift.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 380f))
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(unlockPx) {
                // Anywhere on the screen, as long as the drag is mostly upward
                // and nothing under it (the scrubber) has taken it first.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (unlocking) return@awaitEachGesture
                    val velocity = VelocityTracker()
                    velocity.addPosition(down.uptimeMillis, down.position)
                    var dx = 0f
                    var dy = 0f
                    var claimed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!claimed && change.isConsumed) return@awaitEachGesture
                        val delta = change.positionChangeIgnoreConsumed()
                        dx += delta.x
                        dy += delta.y
                        velocity.addPosition(change.uptimeMillis, change.position)
                        if (!claimed && -dy > touchSlop && abs(dy) > abs(dx) * 1.2f) claimed = true
                        if (claimed) {
                            change.consume()
                            scope.launch { lift.snapTo(dy.coerceAtMost(0f)) }
                        }
                    }
                    if (!claimed) return@awaitEachGesture
                    val flingUp = -velocity.calculateVelocity().y / density.density > UNLOCK_FLING_DP_S
                    if (-lift.value >= unlockPx || flingUp) {
                        unlocking = true
                        scope.launch { lift.animateTo(-size.height * 0.22f, tween(220, easing = FastOutSlowInEasing)) }
                        onUnlock()
                    } else {
                        scope.launch { lift.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 420f)) }
                    }
                }
            },
    ) {
        val width = maxWidth
        val height = maxHeight
        val heightPx = constraints.maxHeight.toFloat()
        val liftShare = { (-lift.value / (heightPx * 0.35f)).coerceIn(0f, 1f) }

        // Fork v9: the backdrop never moves. Lifting the whole screen used
        // to slide the canvas up and bare the black window behind it in the
        // bottom third mid-gesture; now only the card and its icons rise
        // over the still, full-bleed canvas (see LockScreenChrome).
        Box(Modifier.fillMaxSize()) {
            if (song != null) {
                val swipe = rememberLockScreenTrackSwipe(song)
                val liveSong = rememberUpdatedState(song)
                Box(
                    Modifier
                        .fillMaxSize()
                        .lockScreenTrackSwipe(
                            swipe = swipe,
                            song = song,
                            queue = player.queue,
                            queueIndex = player.queueIndex,
                            hasPrevious = player.hasPrevious,
                            hasNext = player.hasNext,
                            currentSong = { liveSong.value },
                            onPrevious = { controller?.seekToPreviousMediaItem() },
                            onNext = { controller?.seekToNextMediaItem() },
                        ),
                ) {
                    LockScreenSleeve(
                        song = song,
                        isPlaying = player.isPlaying,
                        width = width,
                        height = height,
                        clockMode = clockMode,
                        lyricsOpen = lyricsOpen,
                        cardTop = cardTop,
                    ) { haze, spotify ->
                        LockScreenChrome(
                            materialYou = materialYou,
                            queue = player.queue,
                            queueIndex = player.queueIndex,
                            repeatMode = player.repeatMode,
                            song = song,
                            controller = controller,
                            isPlaying = player.isPlaying,
                            isLoading = player.isLoading,
                            position = player.position,
                            durationMs = player.durationMs,
                            hasNext = player.hasNext,
                            lyricsOpen = lyricsOpen,
                            onToggleLyrics = toggleLyrics,
                            haze = haze,
                            spotify = spotify,
                            clockMode = clockMode,
                            quickActions = quickActions,
                            torchAvailable = torchAvailable,
                            torchOn = torchOn,
                            onToggleTorch = onToggleTorch,
                            onOpenApp = onOpenApp,
                            onOpenExternal = onOpenExternal,
                            onCardTop = { cardTop = it },
                            swipe = swipe,
                            unlockLift = { lift.value },
                            unlockShare = liftShare,
                        )
                    }
                }
            } else {
                if (clockMode != LockScreenClockMode.HIDDEN) LockScreenClock(clockMode == LockScreenClockMode.LARGE, haze = null, Modifier.align(Alignment.TopCenter).padding(top = clockTop()), materialYou = materialYou)
            }
        }

        // Fork v11: the gesture bar is gone before the fingerprint /
        // face prompt appears. It used to fade linearly with the lift
        // share, but the unlock animation only lifts to ~63% of that
        // share, so a third-visible bar sat behind the fingerprint
        // circle. Now it is fully out by 55% of the lift — before the
        // prompt — and stays out while unlocking; if the gesture is
        // cancelled the lift settles back and the bar fades in with it.
        // Draw-phase only: no layout moves, both lock styles.
        val unlockFade by animateFloatAsState(
            targetValue = if (unlocking) 0f else 1f,
            animationSpec = tween(150),
            label = "homeIndicatorUnlockFade",
        )
        HomeIndicator(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .graphicsLayer {
                    translationY = lift.value
                    alpha = minOf(
                        (1f - liftShare() / 0.55f).coerceIn(0f, 1f),
                        unlockFade,
                    )
                },
        )
    }
}

@Composable
private fun clockTop(): Dp =
    stableStatusBarInsets().asPaddingValues().calculateTopPadding() + 42.dp

/**
 * The artwork layers, recorded for the blurs drawn over them, with [chrome]
 * laid on top. [chrome] is told whether a full-screen Spotify Canvas is showing.
 */
@Composable
private fun LockScreenSleeve(
    song: Song,
    isPlaying: Boolean,
    width: Dp,
    height: Dp,
    clockMode: LockScreenClockMode,
    /** Lyrics are up: the whole sleeve goes behind a blur for them to sit on. */
    lyricsOpen: Boolean,
    cardTop: Dp,
    chrome: @Composable (haze: HazeState, spotify: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haze = remember { HazeState() }
    val remoteArt = PlayerPlatform.host.rememberRemoteArtworkUrl(song)
    val artworkUrl = remoteArt.artworkAt(PLAYER_ART_PX)
    val blur = rememberFullArtworkBlurImage(remoteArt, PLAYER_ART_PX)
    val tallArtwork by AppSettings.lockScreenTallArtwork.collectAsStateWithLifecycle()
    val edgeBlur by AppSettings.lockEdgeBlur.collectAsStateWithLifecycle()
    val animatedArtwork by AppSettings.lockScreenAnimatedArtwork.collectAsStateWithLifecycle()
    val canvas = rememberCanvasArtwork(song).takeIf { animatedArtwork }
    // The rendition the main player picks at this width, so the clip it has
    // already cached is the one played here rather than a second download.
    val clip = remember(canvas, width) { canvas?.lockScreenRendition(width) }
    val spotify = clip?.source == CanvasSource.SPOTIFY
    var clipAspect by remember(clip?.url) { mutableFloatStateOf(0f) }
    var clipRendered by remember(clip?.url) { mutableStateOf(false) }
    val clipShowing = clip != null && clipRendered
    val stillAlpha by animateFloatAsState(if (clipShowing) 0f else 1f, tween(450), label = "lockStill")

    val stillHeight = if (tallArtwork) width * 4f / 3f else width
    val clipPortrait = clipAspect > 0f && clipAspect < 1f
    val clipHeight = when {
        spotify -> height
        clipPortrait -> minOf(width / clipAspect, height * 0.8f)
        else -> width
    }
    val stillTop = artTop(cardTop, height, stillHeight)
    val clipTop = artTop(cardTop, height, clipHeight)
    // Frames off the playing clip, for a backdrop that follows its colour as
    // the main player's does. Not for a Canvas: it is the backdrop itself.
    var liveFrame by remember(clip?.url) { mutableStateOf<ImageBitmap?>(null) }
    val followClip = clip != null && !spotify
    val backdropFrame = liveFrame.takeIf { followClip && clipShowing }
    val statusTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
    // Behind the status bar and the clock, and a little past it.
    val topBlurHeight = statusTop + when (clockMode) {
        LockScreenClockMode.LARGE -> 168.dp
        LockScreenClockMode.COMPACT -> 96.dp
        LockScreenClockMode.HIDDEN -> 24.dp
    }

    // Fork v12.1: record the sleeve so the card's Liquid Glass can
    // refract it exactly like the nav bar refracts the page.
    val sleeveBackdrop = com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().hazeSource(haze)
                .then(Modifier.layerBackdrop(sleeveBackdrop)),
        ) {
            SleeveBackdrop(blur, backdropFrame, Modifier.fillMaxSize())
            if (stillAlpha > 0f && artworkUrl != null) {
                AsyncImage(
                    // The player's own request: its decode, not a second one.
                    model = lockScreenCoverRequest(context, remoteArt).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .offset(y = stillTop)
                        .fillMaxWidth()
                        .height(stillHeight)
                        .graphicsLayer {
                            alpha = stillAlpha
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .edgeFade(top = ART_TOP_FADE_FRACTION, bottom = ART_FADE_FRACTION),
                )
            }
            if (clip != null) {
                // Same footprint as the still: full width, centred, the clip's own
                // height. A Spotify Canvas is the whole screen instead.
                val clipBox = if (spotify) Modifier.fillMaxSize() else Modifier
                    .offset(y = clipTop)
                    .fillMaxWidth()
                    .height(clipHeight)
                CanvasArtworkPlayer(
                    canvas = clip,
                    isPlaying = isPlaying,
                    contentMode = CanvasContentMode.CROP,
                    onAspectRatioChanged = { clipAspect = it },
                    portraitRevealBounds = with(density) { IntSize(width.roundToPx(), height.roundToPx()) },
                    onRenderedChanged = { clipRendered = it },
                    frameCapturePx = if (followClip) LIVE_BACKDROP_CAPTURE_PX else 0,
                    refreshFrameEveryMs = LIVE_BACKDROP_REFRESH_MS.takeIf { followClip && isPlaying },
                    onFrameCaptured = { if (followClip) liveFrame = it },
                    bottomFade = if (spotify) 0f else ART_FADE_FRACTION * (width / clipHeight).coerceAtMost(1f),
                    modifier = clipBox,
                )
                // The clip's top edge: a video surface won't take a fade from a
                // layer round it, so the blurred cover is drawn back over it
                // instead, solid above the clip and dissolving down into it.
                if (!spotify && clipShowing) {
                    val clipTopPx = with(density) { clipTop.toPx() }
                    val fadePx = with(density) { (clipHeight * ART_TOP_FADE_FRACTION).toPx() }
                    SleeveBackdrop(
                        blur,
                        backdropFrame,
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = Array(FADE_CURVE_STOPS + 1) { i ->
                                            val t = i / FADE_CURVE_STOPS.toFloat()
                                            t to Color.Black.copy(alpha = 1f - smootherStep(t))
                                        },
                                        startY = clipTopPx,
                                        endY = clipTopPx + fadePx,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                    )
                }
            }
        }

        // The blur under the status bar and the clock: the sleeve's top edge
        // goes soft rather than ending at the glass. The user can switch the
        // bokeh edge bands off (Settings > Lock screen glass).
        if (edgeBlur) Box(
            Modifier
                .fillMaxWidth()
                .height(topBlurHeight)
                .lockGlass(haze, edgeBlurStyle) {
                    mask = Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent)
                }
                .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.32f), 1f to Color.Transparent)),
        )

        // A Canvas has no blurred cover under its foot to melt into, so the
        // card and the buttons get a blurred, dimmed band of their own.
        if (edgeBlur && spotify && clipShowing) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(height * 0.42f)
                    .lockGlass(haze, edgeBlurStyle) {
                        mask = Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black, 1f to Color.Black)
                    }
                    .background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.38f))),
            )
        }

        // The lyrics state: everything behind the card blurred and dimmed, as
        // the main player's lyrics sit on its blurred cover.
        val lyricsBlur by animateFloatAsState(
            targetValue = if (lyricsOpen) 1f else 0f,
            animationSpec = tween(if (lyricsOpen) 380 else 280, easing = FastOutSlowInEasing),
            label = "lockLyricsBlur",
        )
        if (lyricsBlur > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = lyricsBlur }
                    .lockGlass(haze, lyricsBlurStyle)
                    .background(Color.Black.copy(alpha = 0.22f)),
            )
        }

        androidx.compose.runtime.CompositionLocalProvider(
            com.music.bitchord.ui.components.LocalAppBackdrop provides sleeveBackdrop,
        ) {
            chrome(haze, spotify && clipShowing)
        }
    }
}

/**
 * The blurred cover the sleeve melts into, or, while a motion cover plays, the
 * clip's latest [frame] blown up and blurred over it, so the colour above and
 * below the clip moves with it as the main player's backdrop does.
 */
@Composable
private fun SleeveBackdrop(blur: ImageBitmap?, frame: ImageBitmap?, modifier: Modifier = Modifier) {
    Box(modifier) {
        FullArtworkBlurBackdrop(blur, Modifier.fillMaxSize())
        val frameAlpha by animateFloatAsState(if (frame != null) 1f else 0f, tween(450), label = "lockLiveBackdrop")
        var shown by remember { mutableStateOf<ImageBitmap?>(null) }
        if (frame != null) shown = frame
        val bitmap = shown
        if (bitmap != null && frameAlpha > 0f) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = frameAlpha
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val radius = LIVE_BACKDROP_BLUR.toPx()
                            renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                        }
                        clip = true
                    },
            ) {
                // Cropped to fill, as the still blur is.
                val scale = maxOf(size.width / bitmap.width, size.height / bitmap.height)
                val w = bitmap.width * scale
                val h = bitmap.height * scale
                drawImage(
                    image = bitmap,
                    dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    filterQuality = FilterQuality.Low,
                )
                drawRect(Color.Black.copy(alpha = 0.3f))
            }
        }
    }
}

private val LIVE_BACKDROP_BLUR = 48.dp

private val lyricsBlurStyle = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = emptyList(),
    blurRadius = 56.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.Black.copy(alpha = 0.55f)),
)

/**
 * A blur of the sleeve under this element. Every area of [haze] is drawn,
 * whatever its z-index, and the real blur is asked for outright on a phone
 * that can draw one: left to its defaults, Haze settled for the flat
 * fallback tint here.
 */
@OptIn(ExperimentalHazeApi::class)
private fun Modifier.lockGlass(
    haze: HazeState,
    style: HazeStyle,
    block: (HazeEffectScope.() -> Unit)? = null,
): Modifier = optimizedHazeEffect(haze, style) {
    canDrawArea = { true }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blurEnabled = true
    block?.invoke(this)
}

private val edgeBlurStyle = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = emptyList(),
    blurRadius = 36.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.Black.copy(alpha = 0.25f)),
)

/**
 * Fork v11.2: Liquid Glass on the lock screen is the fork's to tune, with
 * its own transparency/blur sliders in Settings > Lock screen,
 * separate from the app glass. Defaults are the v11.1 look.
 */
@Composable
private fun cardGlassStyle(): HazeStyle {
    val opacity by AppSettings.lockGlassOpacity.collectAsStateWithLifecycle()
    val blur by AppSettings.lockGlassBlurDp.collectAsStateWithLifecycle()
    return HazeStyle(
        backgroundColor = Color.Transparent,
        tints = listOf(HazeTint(Color.White.copy(alpha = opacity * 0.25f))),
        blurRadius = blur.dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(Color(0xFF3A3A3C).copy(alpha = 0.45f + opacity * 0.65f)),
    )
}

/**
 * Fork v9: the Material You card — same frosted blur, tinted with the
 * system's dynamic surface container instead of white glass. The lock
 * activity runs the dynamic dark scheme in this style, so these roles are
 * the phone's own palette.
 */
@Composable
private fun materialCardGlassStyle(): HazeStyle {
    // Fork v12.5.3 : the lock screen's own Material You sliders,
    // equal in presence to the Liquid Glass ones — opacity, tint (the
    // song's colour here: this scheme is built from the sleeve) and
    // tonal contrast (the surface-container level). The frost stays
    // fixed; tone is what moves, not blur.
    val opacity by AppSettings.lockMaterialOpacity.collectAsStateWithLifecycle()
    val tint by AppSettings.lockMaterialTint.collectAsStateWithLifecycle()
    val tone by AppSettings.lockMaterialTone.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val container = when {
        tone < 0.25f -> scheme.surfaceContainerLowest
        tone < 0.5f -> scheme.surfaceContainerLow
        tone < 0.75f -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerHighest
    }
    return HazeStyle(
        backgroundColor = Color.Transparent,
        tints = listOf(
            HazeTint(container.copy(alpha = opacity * 0.55f)),
            HazeTint(scheme.primary.copy(alpha = tint * 0.55f)),
        ),
        blurRadius = 34.dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(container.copy(alpha = opacity)),
    )
}

@Composable
private fun buttonGlassStyle(): HazeStyle {
    val opacity by AppSettings.lockGlassOpacity.collectAsStateWithLifecycle()
    val blur by AppSettings.lockGlassBlurDp.collectAsStateWithLifecycle()
    return HazeStyle(
        backgroundColor = Color.Transparent,
        tints = listOf(HazeTint(Color.Black.copy(alpha = opacity * 0.40f))),
        blurRadius = (blur * 0.8f).dp,
        noiseFactor = 0f,
        fallbackTint = HazeTint(Color.Black.copy(alpha = 0.20f + opacity * 0.45f)),
    )
}

/**
 * The content's [top] and [bottom] shares dissolve on a smootherstep, into
 * whatever is under it. Needs an offscreen layer under it.
 */
private fun Modifier.edgeFade(top: Float, bottom: Float): Modifier = drawWithContent {
    drawContent()
    val stops = Array(FADE_CURVE_STOPS + 1) { i ->
        val t = i / FADE_CURVE_STOPS.toFloat()
        t to Color.Black.copy(alpha = 1f - smootherStep(t))
    }
    drawRect(
        brush = Brush.verticalGradient(colorStops = stops, startY = size.height * (1f - bottom), endY = size.height),
        blendMode = BlendMode.DstIn,
    )
    drawRect(
        brush = Brush.verticalGradient(colorStops = stops, startY = size.height * top, endY = 0f),
        blendMode = BlendMode.DstIn,
    )
}

/** Clock, card, flashlight and camera — everything drawn over the sleeve. */
@Composable
private fun LockScreenChrome(
    materialYou: Boolean,
    queue: List<Song>,
    queueIndex: Int,
    repeatMode: Int,
    song: Song,
    controller: MediaController?,
    isPlaying: Boolean,
    isLoading: Boolean,
    position: PlaybackPosition,
    durationMs: Long,
    hasNext: Boolean,
    lyricsOpen: Boolean,
    onToggleLyrics: () -> Unit,
    haze: HazeState,
    spotify: Boolean,
    clockMode: LockScreenClockMode,
    quickActions: Boolean,
    torchAvailable: Boolean,
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenExternal: (android.content.Intent) -> Unit,
    onCardTop: (Dp) -> Unit,
    swipe: LockScreenTrackSwipe,
    /** Unlock gesture: px the card/icons rise, and 0..1 share for fading. Read in draw phase. */
    unlockLift: () -> Float = { 0f },
    unlockShare: () -> Float = { 0f },
) {
    val density = LocalDensity.current
    val lockContext = LocalContext.current
    val lockSlotApps by AppSettings.lockSlotApps.collectAsStateWithLifecycle()
    // Fork v11: open another app / Now Playing from the lock screen.
    // Starting an activity over the keyguard makes Android ask for the
    // standard unlock first — that is the system behaviour, by design.
    fun openPackage(packageName: String) {
        if (packageName.isBlank()) return
        val intent = lockContext.packageManager.getLaunchIntentForPackage(packageName)
            ?: return
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        // Fork v12.5.3 : through the unlock route — starting
        // straight from here hid the app behind the keyguard and the
        // button looked dead.
        onOpenExternal(intent)
    }
    fun openNowPlaying() {
        // Pixel Now Playing / Google sound search, best route first.
        // Fork v12.5.3 : resolve before choosing (a dead class
        // name used to "succeed" into the keyguard), then open
        // through the unlock route like the BitChord button.
        val candidates = listOf(
            "com.google.android.apps.search.nowplaying" to
                "com.google.android.apps.search.nowplaying.NowPlayingActivity",
            "com.google.intelligence.sense" to
                "com.google.intelligence.sense.ambientmusic.AmbientMusicActivity",
            "com.google.android.googlequicksearchbox" to
                "com.google.android.apps.gsa.soundsearch.SoundSearchActivity",
        )
        for ((pkg, cls) in candidates) {
            val intent = android.content.Intent()
                .setClassName(pkg, cls)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(lockContext.packageManager) != null) {
                onOpenExternal(intent)
                return
            }
        }
        openPackage("com.google.android.googlequicksearchbox")
    }
    // Fork v9: customisable slots, overlays and their states.
    val leftShortcut by AppSettings.lockShortcutLeft.collectAsStateWithLifecycle()
    val rightShortcut by AppSettings.lockShortcutRight.collectAsStateWithLifecycle()
    val bottomLeftShortcut by AppSettings.lockShortcutBottomLeft.collectAsStateWithLifecycle()
    val bottomRightShortcut by AppSettings.lockShortcutBottomRight.collectAsStateWithLifecycle()
    val shuffleOn by QueueShuffle.enabled.collectAsStateWithLifecycle()
    val sleepDeadline by SleepTimer.deadline.collectAsStateWithLifecycle()
    val sleepAfterTrack by SleepTimer.afterTrack.collectAsStateWithLifecycle()
    val sleepTimerOn = sleepDeadline != null || sleepAfterTrack
    var queueOpen by remember { mutableStateOf(false) }
    var sleepOpen by remember { mutableStateOf(false) }
    var outputOpen by remember { mutableStateOf(false) }
    var castOpen by remember { mutableStateOf(false) }
    var pipelineOpen by remember { mutableStateOf(false) }
    var cardHeight by remember { mutableStateOf(0.dp) }
    // Fork v11: "Hide karaoke button" wins over everything on the lock
    // screen — the permanent mic and a karaoke slot alike (the slot
    // shows empty). Karaoke stays in the main player.
    val lockHideKaraoke by AppSettings.lockHideKaraoke.collectAsStateWithLifecycle()
    fun effective(action: LockShortcut) =
        if (lockHideKaraoke && action == LockShortcut.KARAOKE) LockShortcut.NONE else action
    val showKaraokeMic = !lockHideKaraoke && LockShortcut.KARAOKE !in listOf(
        leftShortcut, rightShortcut, bottomLeftShortcut, bottomRightShortcut,
    )
    val onShortcut: (LockShortcut) -> Unit = { action ->
        when (action) {
            LockShortcut.NONE, LockShortcut.KARAOKE -> Unit
            LockShortcut.LIKE -> controller?.sendCustomCommand(
                SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY), Bundle.EMPTY,
            )
            LockShortcut.SHUFFLE -> controller?.toggleShuffle()
            LockShortcut.REPEAT -> controller?.let {
                it.repeatMode = when (it.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }
            LockShortcut.LYRICS -> onToggleLyrics()
            LockShortcut.FLASHLIGHT -> if (torchAvailable) onToggleTorch()
            LockShortcut.OPEN_APP -> onOpenApp()
            LockShortcut.SLEEP_TIMER -> { sleepOpen = !sleepOpen; queueOpen = false }
            LockShortcut.QUEUE -> { queueOpen = !queueOpen; sleepOpen = false }
            LockShortcut.NOW_PLAYING -> openNowPlaying()
            LockShortcut.CUSTOM_APP -> Unit // slot-specific, see onOpenCustomApp
            // Fork: the audio-output menu opens right here over the
            // lock screen — no unlocking the app first.
            LockShortcut.CAST -> {
                outputOpen = !outputOpen
                queueOpen = false
                sleepOpen = false
            }
        }
    }
    // Fork v11: Material You colours come from the song, not just the
    // system. rememberArtworkPalette extracts off the main thread, caches
    // by artwork URL (128 entries) and crossfades between songs; until it
    // lands — or if extraction fails — it returns the theme's own dynamic
    // scheme, so the fallback is exactly the v9/v10 look. Dark palette
    // always: the sleeve/canvas behind is darkened either way, and its
    // roles are contrast-corrected for white text. Liquid Glass never
    // enters this branch.
    val lockSongTint by AppSettings.lockPillSongTint.collectAsStateWithLifecycle()
    val songPalette = if (materialYou || lockSongTint > 0f) {
        rememberArtworkPalette(song.thumbnailUrl, dark = true)
    } else {
        null
    }
    // Fork 1.0.0 (87): publish the sleeve accent for the Liquid
    // Glass «Tinte» slider, exactly like the widgets' pill tint.
    LaunchedEffect(songPalette?.accent, materialYou) {
        com.music.bitchord.ui.components.LockSongTint.accent.value =
            if (materialYou) null else songPalette?.accent
    }
    val baseScheme = MaterialTheme.colorScheme
    val lockScheme = if (songPalette != null) {
        baseScheme.copy(
            primary = songPalette.accent,
            onPrimary = songPalette.background,
            primaryContainer = songPalette.elevated,
            onPrimaryContainer = songPalette.onBackground,
            secondary = songPalette.onBackgroundVariant,
            onSecondary = songPalette.background,
            surfaceContainerHigh = songPalette.background,
            surfaceContainer = songPalette.wash,
            onSurface = songPalette.onBackground,
            onSurfaceVariant = songPalette.onBackgroundVariant,
            outlineVariant = songPalette.onBackgroundVariant,
        )
    } else {
        baseScheme
    }
    MaterialTheme(colorScheme = lockScheme) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .padding(bottom = 27.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Above the card: the clock over the artwork, or, with the lyrics
            // up, the lyrics in its place over the blurred screen.
            val statusTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !lyricsOpen && clockMode != LockScreenClockMode.HIDDEN,
                    enter = fadeIn(tween(320)),
                    exit = fadeOut(tween(200)),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    LockScreenClock(clockMode == LockScreenClockMode.LARGE, haze, Modifier.padding(top = clockTop()), materialYou = materialYou)
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = lyricsOpen,
                    enter = fadeIn(tween(320)),
                    exit = fadeOut(tween(200)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val lyrics = rememberLockScreenLyrics(song, durationMs)
                    LockScreenLyrics(
                        lines = lyrics.lines,
                        trackKey = song.videoId,
                        looking = !lyrics.checked,
                        position = position,
                        isPlaying = isPlaying,
                        onSeek = { controller?.seekTo(it) },
                        // Just past the top fade, so the sung line is never in it.
                        focusTop = LYRICS_FADE_TOP + 8.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = statusTop)
                            // Lines dissolve under the status bar and into the card.
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                // On a smootherstep each way, so the lines
                                // melt in rather than meet a visible edge.
                                val top = LYRICS_FADE_TOP.toPx().coerceAtMost(size.height / 2)
                                val bottom = LYRICS_FADE_BOTTOM.toPx().coerceAtMost(size.height / 2)
                                val stops = Array(FADE_CURVE_STOPS + 1) { i ->
                                    val t = i / FADE_CURVE_STOPS.toFloat()
                                    t to Color.Black.copy(alpha = smootherStep(t))
                                }
                                drawRect(
                                    Brush.verticalGradient(colorStops = stops, startY = 0f, endY = top),
                                    topLeft = Offset.Zero,
                                    size = Size(size.width, top),
                                    blendMode = BlendMode.DstIn,
                                )
                                drawRect(
                                    Brush.verticalGradient(colorStops = stops, startY = size.height, endY = size.height - bottom),
                                    topLeft = Offset(0f, size.height - bottom),
                                    size = Size(size.width, bottom),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            .padding(horizontal = LYRICS_SIDE_PADDING),
                    )
                }
            // Fork v11: the karaoke button floats over the lyrics,
            // right side, above the card — only while lyrics are open,
            // and only when no slot already is karaoke (no duplicates)
            // and the hide switch is off (showKaraokeMic carries both).
            androidx.compose.animation.AnimatedVisibility(
                visible = lyricsOpen && showKaraokeMic,
                enter = fadeIn(tween(260)) +
                    androidx.compose.animation.slideInVertically(tween(260)) { it / 3 },
                exit = fadeOut(tween(180)) +
                    androidx.compose.animation.slideOutVertically(tween(180)) { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 10.dp),
            ) {
                LockKaraokeButton(panelLift = 0.dp, panelRightShift = 0.dp)
            }
            // Fork v9: queue / sleep-timer panels float over the clock and
            // lyrics area, clear of the card, and fold away on a second tap
            // of their slot or their close disc.
            if (queueOpen || sleepOpen) {
                LockOverlayPanel(
                    materialYou = materialYou,
                    haze = haze,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            translationY = unlockLift()
                            alpha = 1f - unlockShare() * 0.6f
                        }
                        .padding(horizontal = 13.dp, vertical = 6.dp)
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                ) {
                    if (queueOpen) {
                        LockQueueList(
                            queue = queue,
                            queueIndex = queueIndex,
                            onPick = { index ->
                                controller?.seekTo(index, 0L)
                                controller?.play()
                                queueOpen = false
                            },
                            onClose = { queueOpen = false },
                        )
                    } else {
                        LockSleepPicker(materialYou = materialYou, onClose = { sleepOpen = false })
                    }
                }
            }
            }
            Spacer(Modifier.height(12.dp))
            MediaCard(
                song = song,
                controller = controller,
                isPlaying = isPlaying,
                isLoading = isLoading,
                positionMs = { position.positionMs },
                durationMs = durationMs,
                hasNext = hasNext,
                lyricsOpen = lyricsOpen,
                onToggleLyrics = onToggleLyrics,
                swipe = swipe,
                haze = haze,
                materialYou = materialYou,
                leftShortcut = effective(leftShortcut),
                rightShortcut = effective(rightShortcut),
                showKaraokeMic = showKaraokeMic,
                shuffleOn = shuffleOn,
                repeatMode = repeatMode,
                sleepTimerOn = sleepTimerOn,
                onShortcut = onShortcut,
                torchOn = torchOn,
                leftAppPackage = lockSlotApps.getOrElse(0) { "" },
                rightAppPackage = lockSlotApps.getOrElse(1) { "" },
                onOpenCustomApp = ::openPackage,
                modifier = Modifier
                    .graphicsLayer {
                        translationY = unlockLift()
                        val share = unlockShare()
                        alpha = 1f - share * 0.45f
                        val scale = 1f - share * 0.025f
                        scaleX = scale
                        scaleY = scale
                    }
                    .padding(horizontal = 13.dp)
                    .onSizeChanged { cardHeight = with(density) { it.height.toDp() } }
                    .onGloballyPositioned { onCardTop(with(density) { it.positionInParent().y.toDp() }) },
            )
            Spacer(Modifier.height(19.dp))
            // The card keeps its place either way, so the screen doesn't
            // change shape with the setting.
            if (!quickActions) Spacer(Modifier.height(QUICK_ACTION_SIZE)) else Row(
                Modifier
                    .graphicsLayer {
                        translationY = unlockLift()
                        alpha = 1f - unlockShare() * 0.6f
                    }
                    .fillMaxWidth().padding(horizontal = 49.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Fork v9: the two round buttons are customisable slots;
                // defaults are the v8 flashlight and BitChord buttons.
                BottomSlot(
                    action = effective(bottomLeftShortcut),
                    materialYou = materialYou,
                    haze = haze,
                    torchAvailable = torchAvailable,
                    torchOn = torchOn,
                    lyricsOpen = lyricsOpen,
                    shuffleOn = shuffleOn,
                    repeatMode = repeatMode,
                    sleepTimerOn = sleepTimerOn,
                    karaokePanelLift = cardHeight + 40.dp,
                    karaokePanelRightShift = 150.dp,
                    onShortcut = onShortcut,
                    appPackage = lockSlotApps.getOrElse(2) { "" },
                    onOpenCustomApp = ::openPackage,
                )
                BottomSlot(
                    action = effective(bottomRightShortcut),
                    materialYou = materialYou,
                    haze = haze,
                    torchAvailable = torchAvailable,
                    torchOn = torchOn,
                    lyricsOpen = lyricsOpen,
                    shuffleOn = shuffleOn,
                    repeatMode = repeatMode,
                    sleepTimerOn = sleepTimerOn,
                    karaokePanelLift = cardHeight + 40.dp,
                    karaokePanelRightShift = 38.dp,
                    onShortcut = onShortcut,
                    appPackage = lockSlotApps.getOrElse(3) { "" },
                    onOpenCustomApp = ::openPackage,
                )
            }
        }
        if (outputOpen) {
            com.music.bitchord.ui.player.AudioOutputSheet(
                hazeState = haze,
                accountName = null,
                onDismiss = { outputOpen = false },
                onOpenPipeline = { pipelineOpen = true },
                onOpenCast = { castOpen = true },
                // Fork: same colour and transparency as the lock player
                // card, in whichever style is active.
                surface = if (materialYou) {
                    Modifier.lockGlass(haze, materialCardGlassStyle())
                } else {
                    Modifier.lockLiquidGlass(
                        RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                    )
                },
            )
        }
        if (castOpen) {
            com.music.bitchord.ui.player.PlayerPlatform.host.CastDialog(
                hazeState = haze,
                onDismiss = { castOpen = false },
                // Fork: every lock shortcut menu wears the player
                // card's surface, sliders included.
                surface = if (materialYou) {
                    Modifier.lockGlass(haze, materialCardGlassStyle())
                } else {
                    Modifier.lockLiquidGlass(RoundedCornerShape(26.dp))
                },
            )
        }
        if (pipelineOpen) {
            com.music.bitchord.ui.player.PlayerPlatform.host.AudioPipelineDialog(
                hazeState = haze,
                isPlaying = isPlaying,
                onDismiss = { pipelineOpen = false },
                surface = if (materialYou) {
                    Modifier.lockGlass(haze, materialCardGlassStyle())
                } else {
                    Modifier.lockLiquidGlass(RoundedCornerShape(26.dp))
                },
            )
        }
    }
    }
}

/**
 * The clock, in the app's SF Pro: compact, the time and date on one line as
 * the lock screen shows them while music plays, or [large], the date over the
 * big time. Both blend into the artwork as the player's text does: the
 * compact time added on, so the cover tints it, its date dodged, so the
 * cover's colour comes back brighter; the large date added on, and the large
 * time glass over the sleeve's [haze] (see [GlassText]; plain white without one).
 *
 * The colon is the font's case form, centred on the figures as Apple sets a
 * clock, rather than the default one at lowercase height.
 */
@Composable
private fun LockScreenClock(
    large: Boolean,
    haze: HazeState?,
    modifier: Modifier = Modifier,
    materialYou: Boolean = false,
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            // To the turn of the next minute, so the clock changes when the minute does.
            delay((60 - now.second) * 1000L - now.nano / 1_000_000L + 50L)
        }
    }
    val locale = Locale.getDefault()
    val timeFormat = remember(locale) {
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm", locale)
    }
    val dateFormat = remember(locale, large) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale)
    }
    // Fork v9: Material You clock — the system face (Roboto Flex on a
    // Pixel), dynamic colours, no glass glyphs. Size and the
    // large/compact/hidden choice are the fork's, unchanged.
    val family = if (materialYou) {
        FontFamily.Default
    } else {
        MaterialTheme.typography.titleLarge.fontFamily
    }
    if (materialYou) {
        // Fork v11: frosted clock. The ink is translucent so the
        // canvas/portada shows through the figures, with a soft dark
        // shade behind to keep the hour legible on a pale sleeve.
        // Fork v11.2: the user asked for visible frosted transparency on
        // the clock too — tinted ink the canvas shows through, with a
        // stronger soft shade so the hour stays legible.
        val dateColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
        val timeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f)
        val frostShade = Shadow(
            color = Color.Black.copy(alpha = 0.45f),
            offset = Offset(0f, 2f),
            blurRadius = 14f,
        )
        if (large) {
            Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = now.format(dateFormat),
                    style = TextStyle(
                        fontFamily = family, fontSize = 22.sp,
                        fontWeight = FontWeight.W600, letterSpacing = 0.sp,
                        shadow = frostShade,
                    ),
                    color = dateColor,
                )
                Text(
                    text = now.format(timeFormat),
                    style = TextStyle(
                        fontFamily = family, fontSize = 104.sp, lineHeight = 104.sp,
                        fontWeight = FontWeight.W700, letterSpacing = (-2).sp,
                        shadow = frostShade,
                        lineHeightStyle = LineHeightStyle(
                            LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both,
                        ),
                    ),
                    color = timeColor,
                    modifier = Modifier.padding(top = LARGE_CLOCK_GAP),
                )
            }
        } else {
            Row(modifier, verticalAlignment = Alignment.Bottom) {
                Text(
                    text = now.format(timeFormat),
                    style = TextStyle(
                        fontFamily = family, fontSize = 25.sp,
                        fontWeight = FontWeight.W700, letterSpacing = (-0.2).sp,
                        shadow = frostShade,
                    ),
                    color = timeColor,
                )
                Spacer(Modifier.width(22.dp))
                Text(
                    text = now.format(dateFormat),
                    style = TextStyle(
                        fontFamily = family, fontSize = 25.sp,
                        fontWeight = FontWeight.W600, letterSpacing = (-0.2).sp,
                        shadow = frostShade,
                    ),
                    color = dateColor,
                )
            }
        }
        return
    }
    if (large) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = now.format(dateFormat),
                style = TextStyle(fontFamily = family, fontSize = 23.sp, fontWeight = FontWeight.W700, letterSpacing = 0.sp),
                color = Color.White.copy(alpha = 0.84f),
                modifier = Modifier.additiveChrome(true),
            )
            val timeStyle = TextStyle(
                fontFamily = family,
                fontSize = 104.sp,
                lineHeight = 104.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-2).sp,
                fontFeatureSettings = CLOCK_FEATURES,
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            )
            if (haze != null) {
                GlassText(now.format(timeFormat), timeStyle, haze, Modifier.padding(top = LARGE_CLOCK_GAP))
            } else {
                Text(now.format(timeFormat), style = timeStyle, color = Color.White)
            }
        }
        return
    }
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = now.format(timeFormat),
            style = TextStyle(
                fontFamily = family,
                fontSize = 25.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-0.2).sp,
                fontFeatureSettings = CLOCK_FEATURES,
            ),
            color = Color.White.copy(alpha = 0.86f),
            modifier = Modifier.additiveChrome(true),
        )
        Spacer(Modifier.width(22.dp))
        Text(
            text = now.format(dateFormat),
            style = TextStyle(fontFamily = family, fontSize = 25.sp, fontWeight = FontWeight.W700, letterSpacing = (-0.2).sp),
            color = VibrantChromeInk,
            modifier = Modifier.vibrantChrome(true),
        )
    }
}

/** From the foot of the large clock's date to the top of its figures. */
private val LARGE_CLOCK_GAP = 10.dp

/** The case colon, centred on the figures. */
private const val CLOCK_FEATURES = "case"

/**
 * [text] in liquid glass, as the iOS 26 lock screen draws its clock: each
 * glyph a pane of the sleeve behind it, blurred and frosted, with light
 * caught just inside its edges — brightest along the top — over a soft shade
 * that keeps its shape on a pale cover.
 *
 * The glyphs are a clip, as the card's rounded rectangle is: the blur is the
 * card's own, drawn in a layer clipped to the outline of the text. Sized to
 * the ink, not the line, so whatever sits above or below is spaced from the
 * figures themselves rather than from the font's ascent.
 */
@Composable
private fun GlassText(text: String, style: TextStyle, haze: HazeState, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val fonts = LocalFontFamilyResolver.current
    val typeface = remember(style.fontFamily, style.fontWeight, fonts) {
        fonts.resolve(style.fontFamily, style.fontWeight ?: FontWeight.Normal).value as? Typeface
    }
    // The glyphs' own outlines, shaped as the text is (spacing, the case
    // colon), moved to the ink's top-left corner.
    val glyphs = remember(text, style, typeface, density) {
        val fontSizePx = with(density) { style.fontSize.toPx() }
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = fontSizePx
            if (style.letterSpacing.isSp && style.fontSize.isSp) letterSpacing = style.letterSpacing.value / style.fontSize.value
            fontFeatureSettings = style.fontFeatureSettings
        }
        val outline = android.graphics.Path()
        paint.getTextPath(text, 0, text.length, 0f, 0f, outline)
        val ink = RectF()
        outline.computeBounds(ink, true)
        outline.offset(-ink.left, -ink.top)
        GlassGlyphs(
            outline.asComposePath(),
            IntSize(ceil(ink.width()).toInt().coerceAtLeast(1), ceil(ink.height()).toInt().coerceAtLeast(1)),
        )
    }
    val shape = remember(glyphs) { GenericShape { _, _ -> addPath(glyphs.path) } }
    val size = with(density) { DpSize(glyphs.size.width.toDp(), glyphs.size.height.toDp()) }
    Box(modifier.size(size)) {
        // The shade: only its spill past the glyphs shows, the pane covers the rest.
        Canvas(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationY = 2.dp.toPx()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val radius = 10.dp.toPx()
                        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
                    }
                },
        ) { drawPath(glyphs.path, Color.Black.copy(alpha = 0.18f)) }
        // The pane: the sleeve behind the glyphs, blurred and frosted.
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .lockGlass(haze, clockGlassStyle),
        )
        // The light inside the edges: a soft outline, blurred and kept to its
        // inner half by the same clip, added on so it takes the colour under it.
        Box(
            Modifier
                .matchParentSize()
                .additiveChrome(true)
                .clip(shape),
        ) {
            Canvas(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val radius = 3.dp.toPx()
                            renderEffect = BlurEffect(radius, radius, TileMode.Decal)
                        }
                    },
            ) {
                drawPath(
                    glyphs.path,
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.45f),
                        0.5f to Color.White.copy(alpha = 0.1f),
                        1f to Color.White.copy(alpha = 0.26f),
                    ),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
    }
}

/** A line of glyphs as an outline, moved up to its ink's top, and the box round it. */
private class GlassGlyphs(val path: Path, val size: IntSize)

private val clockGlassStyle = HazeStyle(
    backgroundColor = Color.Transparent,
    tints = listOf(HazeTint(Color.White.copy(alpha = 0.38f))),
    blurRadius = 14.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(Color.White.copy(alpha = 0.6f)),
)

/** The glass card, holding the main player's own credits, scrubber and transport. */
@Composable
private fun MediaCard(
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
    song: Song,
    controller: MediaController?,
    isPlaying: Boolean,
    isLoading: Boolean,
    positionMs: () -> Long,
    durationMs: Long,
    hasNext: Boolean,
    lyricsOpen: Boolean,
    onToggleLyrics: () -> Unit,
    swipe: LockScreenTrackSwipe,
    haze: HazeState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val signedIn by remember(context) { SignedIn.state(context) }.collectAsStateWithLifecycle()
    val likeOverrides by LikeState.overrides.collectAsStateWithLifecycle()
    val offlineLiked by OfflinePlaylists.liked.collectAsStateWithLifecycle()
    val deviceLikes = song.usesDeviceLikes(signedIn)
    val liked = if (deviceLikes) song.localUri?.let { it in offlineLiked } == true
        else likeOverrides[song.videoId] == LikeStatus.LIKE

    androidx.compose.runtime.CompositionLocalProvider(
        com.music.bitchord.ui.components.LocalHideExplicitBadge provides
            com.music.bitchord.data.settings.AppSettings.hideExplicitBadge.collectAsStateWithLifecycle().value,
    ) {
    LockScreenNowPlaying(
        song = song,
        isPlaying = isPlaying,
        isLoading = isLoading,
        positionMs = positionMs,
        durationMs = durationMs,
        liked = liked,
        canLike = signedIn || song.usesDeviceLikes(signedIn = false),
        hasNext = hasNext,
        onToggleLike = {
            controller?.sendCustomCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY), Bundle.EMPTY)
        },
        // At the head of the queue it still restarts the track.
        onPrevious = { controller?.seekToPrevious() },
        onPlayPause = {
            controller?.let {
                if (it.isPlaying) {
                    it.pause()
                } else {
                    if (it.playbackState == Player.STATE_ENDED) it.seekTo(0L)
                    if (it.playbackState == Player.STATE_IDLE) it.prepare()
                    it.play()
                }
            }
        },
        onNext = { controller?.seekToNextMediaItem() },
        onSeek = { controller?.seekTo(it) },
        lyricsOpen = lyricsOpen,
        onToggleLyrics = onToggleLyrics,
        swipe = swipe,
        materialYou = materialYou,
        leftShortcut = leftShortcut,
        leftAppPackage = leftAppPackage,
        rightAppPackage = rightAppPackage,
        onOpenCustomApp = onOpenCustomApp,
        rightShortcut = rightShortcut,
        showKaraokeMic = showKaraokeMic,
        shuffleOn = shuffleOn,
        repeatMode = repeatMode,
        sleepTimerOn = sleepTimerOn,
        onShortcut = onShortcut,
        torchOn = torchOn,
        modifier = modifier
            .clip(if (materialYou) MaterialCardShape else CardShape)
            .then(
                if (materialYou) Modifier.lockGlass(haze, materialCardGlassStyle())
                else Modifier.lockLiquidGlass(CardShape),
            )
            // Fork v12.5.2 : no bevel on the Material You card.
            // Material 3 Expressive separates tonal surfaces by tone, not
            // by a white outline; the rim belongs to Liquid Glass alone.
            .then(
                if (materialYou) Modifier
                else Modifier.border(
                    0.8.dp,
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.12f)),
                    ),
                    CardShape,
                ),
            )
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp),
    )
    }
}

private val QUICK_ACTION_SIZE = 52.dp

/** A round glass button in the bottom corners — the flashlight and the camera. */
@Composable
private fun QuickAction(
    icon: Painter,
    iconSize: DpSize,
    contentDescription: String,
    active: Boolean,
    haze: HazeState,
    onClick: () -> Unit,
    materialYou: Boolean = false,
) {
    // Fork v9: Material You round buttons — dynamic primary container,
    // primary when lit, with the matching on-colours for the glyph.
    val scheme = MaterialTheme.colorScheme
    val shape = if (materialYou) MaterialShortcutShape else CircleShape
    Box(
        Modifier
            .size(QUICK_ACTION_SIZE)
            .clip(shape)
            .then(
                when {
                    // Material 3 tonal icon button: opaque tonal
                    // container, no glass, no border — unmistakably
                    // Material You next to the Liquid Glass disc.
                    materialYou && active -> Modifier.background(scheme.primary)
                    materialYou -> Modifier.background(scheme.primaryContainer)
                    active -> Modifier.background(Color.White)
                    else -> Modifier.lockGlass(haze, buttonGlassStyle())
                },
            )
            .then(
                if (materialYou) Modifier else Modifier.border(
                    0.8.dp,
                    Color.White.copy(alpha = if (active) 0f else 0.18f),
                    shape,
                ),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(
                    color = if (materialYou) scheme.onPrimaryContainer
                    else if (active) Color.Black else Color.White,
                ),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Dodged into the glass as the card's glyphs are, so the cover's
        // colour comes through. Lit, the torch is solid black on white.
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            tint = when {
                materialYou && active -> scheme.onPrimary
                materialYou -> scheme.onPrimaryContainer
                active -> Color.Black
                else -> VibrantChromeInk
            },
            modifier = Modifier.size(iconSize)
                .vibrantChrome(!active && !materialYou),
        )
    }
}

/** The bar at the foot of the screen that says "swipe up from here". */
@Composable
private fun HomeIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(140.dp)
            .height(5.dp)
            .clip(CircleShape)
            .background(Color.White),
    )
}


/** The lyrics for [song], and whether the lookup for it has finished. */
private class LockLyrics(val lines: List<LyricLine>?, val checked: Boolean)

/**
 * The playing track's lyrics, found the way the player finds them: the file's
 * own when it is on the device and they are synced, otherwise the lookup the
 * playback service already ran for this track — waited on rather than asked
 * again — or, failing that, a fresh one over the listener's sources.
 */
@Composable
private fun rememberLockScreenLyrics(song: Song, durationMs: Long): LockLyrics {
    val context = LocalContext.current
    var result by remember(song.videoId) { mutableStateOf(LockLyrics(null, false)) }
    LaunchedEffect(song.videoId, durationMs > 0L) {
        if (!AppSettings.syncedLyrics.value || AppSettings.lyricsSources.value.isEmpty()) {
            result = LockLyrics(null, true)
            return@LaunchedEffect
        }
        val embedded = withContext(Dispatchers.IO) {
            song.localUri?.let { EmbeddedLyrics.forUri(context, it) }
        }
        if (embedded != null && EmbeddedLyrics.isSynced(embedded)) {
            result = LockLyrics(embedded, true)
            return@LaunchedEffect
        }
        if (embedded != null) result = LockLyrics(embedded, false)
        // The length is what a database match is made on; it lands a beat
        // after the track, and this runs again when it does.
        if (durationMs <= 0L) return@LaunchedEffect
        val found = withContext(Dispatchers.IO) {
            LyricsRepository.recent(song.videoId)?.let { pending -> runCatching { pending.await() }.getOrNull() }
                ?: runCatching {
                    LyricsRepository.lyrics(
                        videoId = song.videoId,
                        title = song.title,
                        artist = song.artist,
                        durationMs = durationMs,
                        album = song.albumName,
                        sources = AppSettings.lyricsSources.value,
                        order = AppSettings.lyricsSourceOrder.value,
                        prioritizeSyllableSync = AppSettings.prioritizeSyllableSync.value,
                    )
                }.getOrNull()
        }
        val lines = found?.lines?.takeIf { embedded == null || EmbeddedLyrics.isSynced(it) } ?: embedded ?: found?.lines
        result = LockLyrics(lines, true)
    }
    return result
}

/**
 * Fork v9: one round slot under the card. Defaults reproduce the v8 pair
 * (flashlight left, BitChord right); any catalogue action can sit here,
 * KARAOKE with its panel floating above the card.
 */
@Composable
private fun BottomSlot(
    action: LockShortcut,
    materialYou: Boolean,
    haze: HazeState,
    torchAvailable: Boolean,
    torchOn: Boolean,
    lyricsOpen: Boolean,
    shuffleOn: Boolean,
    repeatMode: Int,
    sleepTimerOn: Boolean,
    karaokePanelLift: Dp,
    karaokePanelRightShift: Dp,
    onShortcut: (LockShortcut) -> Unit,
    appPackage: String = "",
    onOpenCustomApp: (String) -> Unit = {},
) {
    when (action) {
        LockShortcut.NONE -> Spacer(Modifier.size(QUICK_ACTION_SIZE))
        // Fork v12.5.3 : a placed karaoke slot always shows
        // and works, lyrics open or not.
        LockShortcut.KARAOKE -> Box(
            Modifier
                .size(QUICK_ACTION_SIZE)
                .clip(if (materialYou) MaterialShortcutShape else CircleShape)
                .then(
                    if (materialYou) Modifier.background(
                        MaterialTheme.colorScheme.primaryContainer,
                    ) else Modifier
                        .lockGlass(haze, buttonGlassStyle())
                        .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                ),
            contentAlignment = Alignment.Center,
        ) {
            LockKaraokeButton(
                panelLift = karaokePanelLift,
                panelRightShift = karaokePanelRightShift,
            )
        }
        LockShortcut.FLASHLIGHT -> if (torchAvailable) {
            QuickAction(
                iconSize = DpSize(22.dp, 22.dp),
                icon = rememberVectorPainter(
                    if (torchOn) SfSymbols.Monochrome.SFFlashlightOnFill
                    else SfSymbols.Monochrome.SFFlashlightOffFill,
                ),
                contentDescription = stringResource(R.string.lock_screen_flashlight),
                active = torchOn,
                haze = haze,
                onClick = { onShortcut(action) },
                materialYou = materialYou,
            )
        } else {
            Spacer(Modifier.size(QUICK_ACTION_SIZE))
        }
        LockShortcut.OPEN_APP -> {
            // Fork: BitChord + logo monochrome at one tint, like the
            // custom-app slot — no red colour logo, no arrow.
            val logoContext = LocalContext.current
            val logo = rememberAppIconMaskBitmap(logoContext.packageName)
            if (logo != null) {
                Box(
                    Modifier
                        .size(QUICK_ACTION_SIZE)
                        .clip(if (materialYou) MaterialShortcutShape else CircleShape)
                        .then(
                            if (materialYou) Modifier.background(
                                MaterialTheme.colorScheme.primaryContainer,
                            ) else Modifier
                                .lockGlass(haze, buttonGlassStyle())
                                .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                        )
                        .clickable { onShortcut(action) },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = logo,
                        contentDescription = stringResource(R.string.lock_screen_open_app),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                            if (materialYou) MaterialTheme.colorScheme.onPrimaryContainer
                            else Color.White,
                        ),
                        modifier = Modifier.size(30.dp),
                    )
                }
            } else {
                QuickAction(
                    icon = painterResource(R.drawable.ic_logo),
                    iconSize = DpSize(28.dp, 18.dp),
                    contentDescription = stringResource(R.string.lock_screen_open_app),
                    active = false,
                    haze = haze,
                    onClick = { onShortcut(action) },
                    materialYou = materialYou,
                )
            }
        }
        LockShortcut.CAST -> QuickAction(
            icon = rememberVectorPainter(if (AppSettings.castIconGoogle.collectAsStateWithLifecycle().value) Icons.Rounded.Cast else BitChordIcons.AirPlay),
            iconSize = DpSize(26.dp, 22.dp),
            contentDescription = stringResource(R.string.cast_dialog_title),
            active = false,
            haze = haze,
            onClick = { onShortcut(action) },
            materialYou = materialYou,
        )
        LockShortcut.NOW_PLAYING -> QuickAction(
            icon = rememberVectorPainter(BitChordIcons.MusicNote),
            iconSize = DpSize(24.dp, 24.dp),
            contentDescription = stringResource(R.string.lock_now_playing),
            active = false,
            haze = haze,
            onClick = { onShortcut(action) },
            materialYou = materialYou,
        )
        LockShortcut.CUSTOM_APP -> {
            // Fork v12.1: bottom slots wear the app icon at one tint,
            // like the side slots — never full colour.
            val appIcon = rememberAppIconMaskBitmap(appPackage)
            if (appIcon != null) {
                Box(
                    Modifier
                        .size(QUICK_ACTION_SIZE)
                        .clip(if (materialYou) MaterialShortcutShape else CircleShape)
                        .then(
                            if (materialYou) Modifier.background(
                                MaterialTheme.colorScheme.primaryContainer,
                            ) else Modifier
                                .lockGlass(haze, buttonGlassStyle())
                                .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                        )
                        .clickable { onOpenCustomApp(appPackage) },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = appIcon,
                        contentDescription = stringResource(R.string.lock_open_custom_app),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                            if (materialYou) MaterialTheme.colorScheme.onPrimaryContainer
                            else Color.White,
                        ),
                        modifier = Modifier.size(28.dp),
                    )
                }
            } else {
                Spacer(Modifier.size(QUICK_ACTION_SIZE))
            }
        }
        else -> {
            val icon = when (action) {
                LockShortcut.LIKE -> if (AppSettings.likeHeart.collectAsStateWithLifecycle().value) BitChordIcons.Heart else BitChordIcons.Star
                LockShortcut.SHUFFLE -> BitChordIcons.Shuffle
                LockShortcut.REPEAT -> BitChordIcons.Repeat
                LockShortcut.LYRICS -> BitChordIcons.LyricsQuote
                LockShortcut.QUEUE -> BitChordIcons.Queue
                else -> BitChordIcons.Clock
            }
            val label = stringResource(
                when (action) {
                    LockShortcut.LIKE -> R.string.like
                    LockShortcut.SHUFFLE -> R.string.shuffle
                    LockShortcut.REPEAT -> R.string.lock_shortcut_repeat
                    LockShortcut.LYRICS -> R.string.lock_shortcut_lyrics
                    LockShortcut.QUEUE -> R.string.queue
                    else -> R.string.sleep_timer
                },
            )
            val active = when (action) {
                LockShortcut.SHUFFLE -> shuffleOn
                LockShortcut.REPEAT -> repeatMode != Player.REPEAT_MODE_OFF
                LockShortcut.LYRICS -> lyricsOpen
                LockShortcut.SLEEP_TIMER -> sleepTimerOn
                else -> false
            }
            QuickAction(
                icon = rememberVectorPainter(icon),
                iconSize = DpSize(24.dp, 24.dp),
                contentDescription = label,
                active = active,
                haze = haze,
                onClick = { onShortcut(action) },
                materialYou = materialYou,
            )
        }
    }
}

/** Fork v9: frosted panel above the card for the queue and sleep timer. */
@Composable
private fun LockOverlayPanel(
    materialYou: Boolean,
    haze: HazeState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(26.dp))
            .then(
                if (materialYou) Modifier.lockGlass(haze, materialCardGlassStyle())
                else Modifier.lockLiquidGlass(RoundedCornerShape(26.dp)),
            )
            .then(
                // Fork v12.5.3 : timer/queue panels wear the
                // player card's exact surface — lock sliders included
                // — and Material You has no bevel, here either.
                if (materialYou) {
                    Modifier
                } else {
                    Modifier.border(
                        0.8.dp,
                        Color.White.copy(alpha = 0.18f),
                        RoundedCornerShape(26.dp),
                    )
                },
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) { content() }
}

@Composable
private fun LockPanelHeader(title: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "×",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onClose)
                .padding(horizontal = 10.dp, vertical = 2.dp),
        )
    }
}

/** Fork v9: the queue from the lock screen — tap a track to play it. */
@Composable
private fun LockQueueList(
    queue: List<Song>,
    queueIndex: Int,
    onPick: (Int) -> Unit,
    onClose: () -> Unit,
) {
    Column {
        LockPanelHeader(stringResource(R.string.queue), onClose)
        Spacer(Modifier.height(8.dp))
        val upcoming = queue.drop(queueIndex).take(40)
        LazyColumn(Modifier.heightIn(max = 320.dp)) {
            itemsIndexed(upcoming, key = { offset, song -> "${queueIndex + offset}-${song.videoId}" }) { offset, song ->
                val index = queueIndex + offset
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPick(index) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (offset == 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Fork v9: sleep timer from the lock screen, same presets as the player. */
@Composable
private fun LockSleepPicker(materialYou: Boolean, onClose: () -> Unit) {
    val chosen by SleepTimer.minutes.collectAsStateWithLifecycle()
    val afterTrack by SleepTimer.afterTrack.collectAsStateWithLifecycle()
    Column {
        LockPanelHeader(stringResource(R.string.sleep_timer), onClose)
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SleepTimer.PRESETS.forEach { minutes ->
                LockSleepChip(
                    label = stringResource(R.string.lock_sleep_minutes, minutes),
                    selected = chosen == minutes && !afterTrack,
                    materialYou = materialYou,
                    modifier = Modifier.weight(1f),
                ) {
                    SleepTimer.start(minutes)
                    onClose()
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LockSleepChip(
                label = stringResource(R.string.lock_sleep_end_of_track),
                selected = afterTrack,
                materialYou = materialYou,
                modifier = Modifier.weight(1f),
            ) {
                SleepTimer.startAfterTrack()
                onClose()
            }
            LockSleepChip(
                label = stringResource(R.string.lock_sleep_off),
                selected = chosen == null && !afterTrack,
                materialYou = materialYou,
                modifier = Modifier.weight(1f),
            ) {
                SleepTimer.cancel()
                onClose()
            }
        }
    }
}

@Composable
private fun LockSleepChip(
    label: String,
    selected: Boolean,
    materialYou: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.primary
                    // Material You: tonal chip, not white glass.
                    materialYou -> MaterialTheme.colorScheme.primaryContainer
                    else -> Color.White.copy(alpha = 0.14f)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                selected -> MaterialTheme.colorScheme.onPrimary
                materialYou -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> Color.White
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Fork v11: an installed app's icon as a bitmap, or null if gone. */
@Composable
internal fun rememberAppIconBitmap(
    packageName: String,
): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        if (packageName.isBlank()) {
            null
        } else {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val size = 144
                val bitmap = android.graphics.Bitmap.createBitmap(
                    size, size, android.graphics.Bitmap.Config.ARGB_8888,
                )
                val canvas = android.graphics.Canvas(bitmap)
                drawable.setBounds(0, 0, size, size)
                drawable.draw(canvas)
                bitmap.asImageBitmap()
            }.getOrNull()
        }
    }
}

/**
 * Fork v12.1: an app icon as a one-tint mask for the bottom lock
 * slots, same recipe as the side slots (monochrome adaptive layer
 * when shipped, luminance ink otherwise).
 */
@Composable
internal fun rememberAppIconMaskBitmap(
    packageName: String,
): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        if (packageName.isBlank()) {
            null
        } else {
            runCatching {
                val icon = context.packageManager.getApplicationIcon(packageName)
                val adaptive = icon as? android.graphics.drawable.AdaptiveIconDrawable
                val monochrome = if (Build.VERSION.SDK_INT >= 33) adaptive?.monochrome else null
                val source = monochrome ?: adaptive?.foreground ?: icon
                val size = 192
                val raw = android.graphics.Bitmap.createBitmap(
                    size, size, android.graphics.Bitmap.Config.ARGB_8888,
                )
                val canvas = android.graphics.Canvas(raw)
                if (adaptive != null && source !== icon) {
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
