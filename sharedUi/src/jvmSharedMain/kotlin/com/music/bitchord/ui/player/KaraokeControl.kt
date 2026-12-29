package com.music.bitchord.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicExternalOn
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.karaoke_device_too_slow
import com.music.bitchord.sharedui.resources.karaoke_failed
import com.music.bitchord.sharedui.resources.karaoke_not_on_output
import com.music.bitchord.sharedui.resources.karaoke_panel_close
import com.music.bitchord.sharedui.resources.karaoke_preparing
import com.music.bitchord.sharedui.resources.karaoke_start
import com.music.bitchord.sharedui.resources.karaoke_stem_bass
import com.music.bitchord.sharedui.resources.karaoke_stem_drums
import com.music.bitchord.sharedui.resources.karaoke_stem_other
import com.music.bitchord.sharedui.resources.karaoke_stem_vocals
import com.music.bitchord.sharedui.resources.karaoke_stop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The lyrics view's buttons, one side at a time. With Karaoke off in Settings it is the
 * layout from before Karaoke: romanization on the left, translation on the right. With it
 * on, the two that change how the words read share the left and the mic has the right.
 */
@Composable
internal fun LyricsToggles(
    translation: LyricsTranslationUi,
    lyrics: List<LyricLine>?,
    karaoke: Boolean,
    left: Boolean,
    enabled: Boolean = true,
    onKaraokeTouch: () -> Unit = {},
    /** Fork v7: opens the lyrics source picker (globe, or its long-press). */
    onOpenLyricsSources: () -> Unit = {},
) {
    val globeSources by PlayerSettings.globeOpensLyricsSources.collectAsStateWithLifecycle()
    val hasLyrics = enabled && !lyrics.isNullOrEmpty()
    val translate = @Composable {
        TranslationToggleButton(
            state = translation.translationState,
            showingTranslation = translation.showingTranslation,
            enabled = hasLyrics,
            onClick = translation.toggleTranslation,
        )
    }
    when {
        left -> Row(verticalAlignment = Alignment.Top) {
            RomanizationToggleButton(
                state = translation.romanizationState,
                showingRomanization = translation.showingRomanization,
                enabled = hasLyrics,
                onClick = if (globeSources) onOpenLyricsSources else translation.toggleRomanization,
                onLongClick = if (globeSources) null else onOpenLyricsSources,
                sourceMode = globeSources,
            )
            if (karaoke) {
                Spacer(Modifier.width(8.dp))
                translate()
            }
        }
        karaoke -> KaraokeControl(enabled = enabled, onTouch = onKaraokeTouch)
        else -> translate()
    }
}

/**
 * Karaoke's mic. Tapping it turns Karaoke on and off; while it is on, a column of four
 * discs (vocals, drums, bass, instruments) stands over it on the right, each with its own
 * slider to its left, and tapping a disc mutes that part or brings it back. On a phone
 * that finds the vocals alone the column is just the vocals' disc. Offered for
 * every song, timed lyrics or not: the split comes from the audio. What stops it cutting
 * (this output, a song it couldn't read, a phone too slow for it) is said over the column. [onTouch] hears every tap and slide, so the controls around it
 * don't time out while it is being set.
 */
@Composable
internal fun KaraokeControl(
    enabled: Boolean = true,
    onTouch: () -> Unit = {},
    /**
     * Fork v8, lock screen only: how far above the mic the stem panel floats,
     * so it stands clear over the playback card instead of across it, and how
     * far right its discs shift to line up with the card's right edge.
     * [lockPanel] also gives the panel its frosted backing and a close disc
     * that folds it away without turning Karaoke off (the mic unfolds it).
     */
    panelLift: Dp = 0.dp,
    panelRightShift: Dp = 0.dp,
    lockPanel: Boolean = false,
) {
    val settings = PlayerSettings
    val on by settings.karaokeEnabled.collectAsStateWithLifecycle()
    val status by settings.karaokeStatus.collectAsStateWithLifecycle()
    val unsupported by settings.karaokeUnsupported.collectAsStateWithLifecycle()
    val chrome = LocalPlayerChrome.current
    // Fork v11.1, lock screen: the panel starts folded. Fork: opening
    // or tapping the lyrics must not throw the karaoke menu open; only
    // the mic button unfolds it. The floating button enters composition
    // when the lyrics open, so a false default auto-opened the panel
    // whenever Karaoke was already on.
    var panelFolded by remember { mutableStateOf(lockPanel) }
    // Fork v11: when the popup folded because a tap landed outside it.
    // The mic is outside its own popup, so tapping the mic to fold fires
    // onDismissRequest and then the mic's click; without this guard the
    // click read the just-folded state and acted again (Fork: the mic
    // would not close the panel, only the × did).
    var lastOutsideFoldMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(on) { if (!on && !lockPanel) panelFolded = false }
    // Why a tap on a phone too slow for it did nothing, said for a few seconds.
    var explaining by remember { mutableStateOf(false) }
    LaunchedEffect(explaining) {
        if (explaining) {
            delay(EXPLAIN_MS)
            explaining = false
        }
    }

    val preparing = on && status == KaraokeStatus.Preparing
    // Fork v11.2: folding the panel while Karaoke is still loading
    // cancels it — the user closed the menu during the buffer wait and
    // the song stayed paused for stems he no longer wanted. Turning
    // it off releases the hold and the music resumes at once; what
    // was already computed stays in the stem cache for next time.
    // Once it is singing, folding only folds, as before.
    fun foldPanel() {
        panelFolded = true
        if (preparing) settings.setKaraokeEnabled(false)
    }
    val discAlpha by animateFloatAsState(if (on) 0.34f else 0.18f, label = "karaokeDisc")
    val tint = when {
        !enabled || unsupported -> chromeWhite(0.42f)
        on && status != KaraokeStatus.Singing && !preparing -> chromeWhite(0.42f)
        on -> Color.White.copy(alpha = if (chrome) CHROME_FULL_ALPHA else 1f)
        else -> chromeWhite(0.78f)
    }
    val description = when {
        !on -> stringResource(Res.string.karaoke_start)
        preparing -> stringResource(Res.string.karaoke_preparing)
        else -> stringResource(Res.string.karaoke_stop)
    }
    val note = when {
        unsupported -> stringResource(Res.string.karaoke_device_too_slow).takeIf { explaining }
        !on -> null
        status == KaraokeStatus.NotOnThisOutput -> stringResource(Res.string.karaoke_not_on_output)
        status == KaraokeStatus.Failed -> stringResource(Res.string.karaoke_failed)
        preparing -> stringResource(Res.string.karaoke_preparing)
        else -> null
    }
    Box(
        modifier = Modifier
            .size(DISC)
            .clip(CircleShape)
            .additiveChrome(chrome)
            .background(Color.White.copy(alpha = discAlpha))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    onTouch()
                    when {
                        unsupported -> explaining = true
                        // The tap that just folded the panel from outside
                        // the popup: already handled, do not act twice.
                        lockPanel &&
                            System.currentTimeMillis() - lastOutsideFoldMs < 350L -> Unit
                        // Fork v11.1, lock screen sequence: the mic is
                        // purely the panel switch — off -> on with
                        // panel; folded and on -> unfold; panel up ->
                        // fold it (Karaoke keeps singing). The × and
                        // tapping the lyrics fold it too, and neither
                        // reopens it. Main player unchanged.
                        lockPanel && on -> if (panelFolded) panelFolded = false else foldPanel()
                        lockPanel && !on -> {
                            panelFolded = false
                            settings.setKaraokeEnabled(true)
                        }
                        else -> settings.setKaraokeEnabled(!on)
                    }
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (preparing) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = tint, strokeWidth = 1.7.dp)
        } else {
            // Fork: the mic with the cable, same icon as the rest
            // of the app (host-supplied SF symbol).
            Icon(
                PlayerPlatform.host.karaokeIcon ?: Icons.Rounded.MicExternalOn,
                contentDescription = null, tint = tint, modifier = Modifier.size(19.dp),
            )
        }
        // In a popup rather than laid out: the column stands over the lyrics, outside the
        // mic's own slot, and has to take touches there.
        val shown = remember { MutableTransitionState(false) }
        shown.targetState = enabled && !panelFolded && (on || note != null)
        if (shown.currentState || shown.targetState) {
            val density = LocalDensity.current
            val liftPx = with(density) { panelLift.roundToPx() }
            val shiftPx = with(density) { panelRightShift.roundToPx() }
            Popup(
                popupPositionProvider = remember(liftPx, shiftPx) { AboveAnchor(liftPx, shiftPx) },
                onDismissRequest = {
                        if (lockPanel) {
                            foldPanel()
                            lastOutsideFoldMs = System.currentTimeMillis()
                        }
                    },
                properties = PopupProperties(
                    focusable = false,
                    clippingEnabled = false,
                    dismissOnClickOutside = lockPanel,
                    dismissOnBackPress = false,
                ),
            ) {
                AnimatedVisibility(
                    visibleState = shown,
                    enter = fadeIn() + slideInVertically { it / 5 },
                    exit = fadeOut() + slideOutVertically { it / 5 },
                ) {
                    StemColumn(
                        stems = on && !unsupported,
                        note = note,
                        onTouch = onTouch,
                        frosted = lockPanel,
                        onClose = if (lockPanel) ({ foldPanel() }) else null,
                    )
                }
            }
        }
    }
}

/** The four discs with their sliders (or the vocals' alone), and any note, right-aligned over the mic. */
@Composable
private fun StemColumn(
    stems: Boolean,
    note: String?,
    onTouch: () -> Unit,
    /** Lock screen: a frosted glass backing, so the sliders read over the lyrics. */
    frosted: Boolean = false,
    /** Lock screen: folds the panel away, Karaoke staying on. */
    onClose: (() -> Unit)? = null,
) {
    val settings = PlayerSettings
    val saved by settings.karaokeMix.collectAsStateWithLifecycle()
    val vocalsOnly by settings.karaokeVocalsOnly.collectAsStateWithLifecycle()
    val lockMaterialYou by settings.lockMaterialYou.collectAsStateWithLifecycle()
    val lockGlassOpacity by settings.lockGlassOpacity.collectAsStateWithLifecycle()
    val lockMaterialOpacity by settings.lockMaterialOpacity.collectAsStateWithLifecycle()
    val lockMaterialTint by settings.lockMaterialTint.collectAsStateWithLifecycle()
    val lockMaterialTone by settings.lockMaterialTone.collectAsStateWithLifecycle()
    val materialYou = frosted && lockMaterialYou
    val column = @Composable {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (note != null || onClose != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note != null) {
                        Text(
                            note,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(max = 240.dp),
                        )
                    }
                    if (onClose != null) {
                        if (note != null) Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onClose,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.karaoke_panel_close),
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
            if (stems) {
                for (stem in if (vocalsOnly) listOf(KaraokeStem.Vocals) else KaraokeStem.entries) {
                    StemRow(stem, saved[stem], materialYou) {
                        onTouch()
                        settings.setKaraokeLevel(stem, it)
                    }
                }
            }
        }
    }
    if (frosted && materialYou) {
        // Fork v12.5.3 : the lock karaoke panel in Material You,
        // by its rules — tonal container (the song's scheme here),
        // tint wash, no bevel, squircle corners — and tuned by the
        // lock screen's own Material You sliders, a la par with the
        // player card and the Transmitir menu.
        val scheme = MaterialTheme.colorScheme
        val container = when {
            lockMaterialTone < 0.25f -> scheme.surfaceContainerLowest
            lockMaterialTone < 0.5f -> scheme.surfaceContainerLow
            lockMaterialTone < 0.75f -> scheme.surfaceContainerHigh
            else -> scheme.surfaceContainerHighest
        }
        val backing = lerp(container, scheme.primary, lockMaterialTint * 0.55f)
            .copy(alpha = lockMaterialOpacity)
        Box(
            Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(backing)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) { column() }
    } else if (frosted) {
        // the fork's lock glass transparency slider, mapped so even its
        // clearest end keeps the white sliders legible over bright
        // lyrics. Same slider as the lock player card.
        val backingAlpha = (0.16f + 0.5f * lockGlassOpacity).coerceIn(0.18f, 0.56f)
        Box(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black.copy(alpha = backingAlpha))
                .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) { column() }
    } else {
        column()
    }
}

@Composable
private fun StemRow(stem: KaraokeStem, saved: Float, materialYou: Boolean = false, onChange: (Float) -> Unit) {
    var level by remember { mutableFloatStateOf(saved) }
    LaunchedEffect(saved) { level = saved }
    // A muted part's disc brings back the level it had, not full volume.
    var beforeMute by remember { mutableFloatStateOf(1f) }
    val label = stringResource(stem.label)
    val set = { value: Float ->
        level = value.coerceIn(0f, 1f)
        onChange(level)
    }
    val muted = level <= 0.001f
    Row(verticalAlignment = Alignment.CenterVertically) {
        ThinSlider(
            value = level,
            onValueChange = set,
            idleHeight = 6.dp,
            activeHeight = 10.dp,
            modifier = Modifier
                .width(SLIDER)
                .padding(end = 10.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = "${(level * 100).roundToInt()}%"
                    progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f)
                    setProgress { set(it); true }
                },
        )
        Box(
            modifier = Modifier
                .size(DISC)
                .clip(CircleShape)
                .background(
                    if (materialYou) {
                        // Material You: tonal disc, no white glass.
                        if (muted) MaterialTheme.colorScheme.surfaceContainerHighest
                        else MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.White.copy(alpha = if (muted) 0.12f else 0.26f)
                    },
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (muted) {
                            set(beforeMute.takeIf { it > 0.001f } ?: 1f)
                        } else {
                            beforeMute = level
                            set(0f)
                        }
                    },
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                stem.icon,
                contentDescription = null,
                tint = if (materialYou) {
                    if (muted) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    Color.White.copy(alpha = if (muted) 0.45f else 1f)
                },
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

private val KaraokeStem.label: StringResource
    get() = when (this) {
        KaraokeStem.Vocals -> Res.string.karaoke_stem_vocals
        KaraokeStem.Drums -> Res.string.karaoke_stem_drums
        KaraokeStem.Bass -> Res.string.karaoke_stem_bass
        KaraokeStem.Other -> Res.string.karaoke_stem_other
    }

private val KaraokeStem.icon: ImageVector
    get() = when (this) {
        KaraokeStem.Vocals -> Icons.Rounded.Mic
        KaraokeStem.Drums -> DrumIcon
        KaraokeStem.Bass -> BassIcon
        KaraokeStem.Other -> Icons.Rounded.Piano
    }

/** A snare drum with two sticks over it, drawn in line: Material has no drum. */
private val DrumIcon: ImageVector by lazy {
    lineIcon("KaraokeDrum") {
        // Sticks.
        moveTo(6f, 3f); lineTo(10.5f, 8.2f)
        moveTo(18f, 3f); lineTo(13.5f, 8.2f)
        // Top skin.
        moveTo(4f, 11f)
        arcTo(8f, 2.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20f, 11f)
        arcTo(8f, 2.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4f, 11f)
        // Shell and its lower rim.
        moveTo(4f, 11f); lineTo(4f, 17f)
        arcTo(8f, 2.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20f, 17f)
        lineTo(20f, 11f)
    }
}

/**
 * An electric bass: a small double-bump body with its two pickups cut out, a long neck and
 * a headstock with all four pegs on one side. Material has no instrument but the piano.
 */
private val BassIcon: ImageVector by lazy {
    ImageVector.Builder("KaraokeBass", 24.dp, 24.dp, 24f, 24f)
        .path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
            // The body: the outline of two overlapping bouts.
            moveTo(11.29f, 16.69f)
            arcTo(4.1f, 4.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7.51f, 12.91f)
            arcTo(2.8f, 2.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.29f, 16.69f)
            close()
            // The pickups, across the strings.
            moveTo(6.48f, 14.89f); lineTo(9.31f, 17.72f); lineTo(9.90f, 17.13f); lineTo(7.07f, 14.30f); close()
            moveTo(4.85f, 16.24f); lineTo(7.96f, 19.35f); lineTo(8.56f, 18.75f); lineTo(5.45f, 15.64f); close()
        }
        .path(stroke = SolidColor(Color.White), strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round) {
            moveTo(10f, 14.2f); lineTo(19f, 5.2f)
        }
        .path(stroke = SolidColor(Color.White), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round) {
            moveTo(18.9f, 5.3f); lineTo(21.3f, 2.9f)
        }
        .path(fill = SolidColor(Color.White)) {
            circle(20.24f, 6.44f, 0.5f)
            circle(20.86f, 5.82f, 0.5f)
            circle(21.48f, 5.2f, 0.5f)
            circle(22.1f, 4.58f, 0.5f)
        }
        .build()
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
    close()
}

private fun lineIcon(name: String, draw: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
        stroke = SolidColor(Color.White),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = draw,
    ).build()

/**
 * Right-aligned with the mic and standing on it; below it where there is no room
 * above. With a [liftPx] (the lock screen) the panel floats that much higher —
 * clear over the playback card — shifted [rightShiftPx] to the card's right
 * edge, and never drops below the anchor: on a short screen it clamps to the
 * top rather than covering the card again.
 */
private class AboveAnchor(
    private val liftPx: Int = 0,
    private val rightShiftPx: Int = 0,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val gap = (anchorBounds.height * 0.3f).roundToInt()
        val x = (anchorBounds.right + rightShiftPx - popupContentSize.width)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val above = anchorBounds.top - gap - liftPx - popupContentSize.height
        val y = when {
            above >= 0 -> above
            liftPx > 0 -> 0
            else -> anchorBounds.bottom + gap
        }
        return IntOffset(x, y)
    }
}

private val DISC = 34.dp
private val SLIDER = 132.dp
private const val EXPLAIN_MS = 4_000L
