/*
 * The glass rendering itself is Kyant0/backdrop (Apache-2.0), vendored at
 * [com.music.bitchord.ui.components.backdrop] — see that package for the
 * upstream attribution. This file is the integration glue, adapted from
 * EchoMusicApp/Echo-Music's GlassEffectConfig/Modifier.liquidGlass
 * (GPL-3.0), cut down from Echo's full per-component/vibrancy-slider config
 * to the single on/off switch BitChord exposes in Settings. It is used by the
 * floating nav bar and, while enabled, the app-wide floating top controls.
 */
package com.music.bitchord.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.backdrop.Backdrop
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.drawBackdrop
import com.music.bitchord.ui.components.backdrop.effects.blur
import com.music.bitchord.ui.components.backdrop.effects.colorControls
import com.music.bitchord.ui.components.backdrop.effects.lens
import com.music.bitchord.ui.components.backdrop.highlight.Highlight
import com.music.bitchord.ui.components.backdrop.highlight.HighlightElement
import com.music.bitchord.ui.components.backdrop.internal.ShapeProvider
import com.music.bitchord.ui.components.backdrop.shadow.Shadow
import androidx.compose.ui.unit.dp

/** Whether the liquid glass nav bar is turned on — see [AppSettings.liquidGlass]. */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

/** Fork v11: global style; MATERIAL_YOU frosts instead of refracting. */
val LocalUiStyle = staticCompositionLocalOf {
    com.music.bitchord.data.settings.UiStyle.LIQUID_GLASS
}

/** The backdrop content (app UI) that a liquid glass surface samples from. */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop> { error("No AppBackdrop provided") }

/**
 * Where a [liquidGlass] surface composed under it also records the glass it
 * draws — the sampled, blurred and tinted backdrop, without its rim or shadow —
 * so a lens above it can refract that surface rather than the page behind it.
 * The tab bar's travelling selection pill is the one reader; see
 * [com.music.bitchord.ui.components.floatingtabbar.GlassSelectionPill].
 */
internal val LocalGlassExport = compositionLocalOf<LayerBackdrop?> { null }

/**
 * The backdrop blur pipeline requires [android.graphics.RenderEffect] on a
 * [android.graphics.RenderNode], available from Android 12 (API 31).
 */
fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.S

/** Apple-matched defaults (Echo's GlassEffectConfig()), fixed rather than user sliders. */
private const val VIBRANCY = 1f
private const val BLUR_RADIUS_DP = 8f
private const val LENS_HEIGHT = 0.5f
private const val LENS_AMOUNT = 0.5f
private const val LENS_MAX_DP = 48f
private const val SURFACE_OPACITY = 0.4f

/**
 * Resolution fraction the glass surface records and processes its backdrop at.
 *
 * Fork v11: 0.22, down from v9's 0.28 (and a third before that). It was
 * briefly raised to a half while
 * the sharp-text bug was being chased — wrongly, as it turned out: the cause
 * was a transparent backdrop, not the resample (see MainActivity's
 * `paintBackdrop`). At 0.22 the colour matrix, blur and lens shader run on
 * about 5% of full-resolution pixels (0.28 was 8%, a third 11%) across as
 * many as six surfaces at once in the middle of a fold; the 8dp frost hides
 * the upscale either way, and the fork's blur slider only ever adds more frost
 * on top. Testing showed the fold and Home scroll still stuttering on a slower
 * a mid-range phone at 120Hz, where a frame is 8.3ms: this is the cheapest
 * third of the glass pass back, with no change at rest beyond a softer
 * refraction band.
 */
private const val GLASS_RESOLUTION_SCALE = 0.22f

/**
 * High-quality glass recording scale (fork v12.3.20, nav bar; extended
 * to the floating top controls after it): half resolution, a quarter of
 * the pixels. Only for the surfaces he stares through all day — the nav
 * bar and the header's back/actions glass — where page text slides
 * underneath and the standing 0.22 scale pixelates it. Everything else
 * keeps the cheap scale, and the performance frost still wins over it.
 */
private const val HIGH_QUALITY_GLASS_RESOLUTION_SCALE = 0.5f

/**
 * The blur and resolution under [AppSettings.glassPerformance]. With no lens to
 * bend what is behind it, the frost alone has to break up a page's text, so it
 * is twice the radius — and that wider blur hides a smaller recording, which
 * takes the surface from about 11% of its pixels to about 6%.
 */
private const val FROST_BLUR_RADIUS_DP = 16f
private const val FROST_RESOLUTION_SCALE = 0.25f

/**
 * The hairline along a bar's edge, and what stands in for the glass rim
 * wherever the glass itself is not drawn.
 *
 * A surface filled with the theme's own `surface` colour has no edge of its own
 * against a dark page — it is the same near-black the page is. The glass gets
 * its edge from [Highlight], and this is that edge for everything that does not.
 */
internal val GLASS_EDGE_WIDTH = 0.5.dp
internal val GLASS_EDGE_COLOR = Color.White.copy(alpha = 0.10f)

/**
 * Icon and label colour for content sitting on a glass surface.
 *
 * Glass shows whatever is behind it rather than the theme's surface colour, so
 * the usual onSurface greys have nothing dependable to sit against. Pure black
 * or white off the theme's luminance is the only tint that holds against
 * arbitrary artwork, and it is what Echo's own glass nav bar uses.
 */
@Composable
fun glassContentColor(): Color {
    // Fork v9: with the system's Material You colours on, glass text/icons
    // take the dynamic onSurface — still near-white on dark glass and
    // near-black on light, so contrast over artwork holds, but tinted by
    // the system palette instead of pure white/black.
    val materialYou by AppSettings.materialYouColors.collectAsStateWithLifecycle()
    if (materialYou != com.music.bitchord.data.settings.MaterialYouColors.OFF) {
        return MaterialTheme.colorScheme.onSurface
    }
    return if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White
}

/**
 * Fork v9: the selected tab on glass. With Material You colours on it is the
 * dynamic primary (pastel on dark glass, saturated on light — both read
 * against the frosted bar); off, it is [glassContentColor] as before.
 */
@Composable
fun glassSelectedColor(): Color {
    val materialYou by AppSettings.materialYouColors.collectAsStateWithLifecycle()
    return if (materialYou != com.music.bitchord.data.settings.MaterialYouColors.OFF) {
        MaterialTheme.colorScheme.primary
    } else {
        glassContentColor()
    }
}

/**
 * Selected-tab indicator colour for a glass surface: white in both themes.
 *
 * In light theme that is the inverse of [glassContentColor], a bright lift
 * behind a dark glyph. In dark theme it is a faint white lift over the bar's
 * dark glass rather than a black scrim pressed into it — the selected tab is
 * raised out of the bar, as on iOS, not sunk.
 */
@Composable
fun glassIndicatorColor(): Color {
    // Fork v9: the selected pill takes the dynamic primary container under
    // Material You colours, translucent so the glass still shows through.
    val materialYou by AppSettings.materialYouColors.collectAsStateWithLifecycle()
    if (materialYou != com.music.bitchord.data.settings.MaterialYouColors.OFF) {
        return MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    }
    return if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color.White.copy(alpha = 0.5f)
    } else {
        Color.White.copy(alpha = DARK_INDICATOR_OPACITY)
    }
}


/**
 * Fork v12.5.3 : the Material You surface, tuned by his three
 * sliders — opacity, tint and tonal contrast. [tintColor] is the
 * colour that belongs where the surface sits: the song's in the
 * player, the system's (primary) in menus and bars. Tone picks the
 * surface-container level, Material 3's own way of separating
 * surfaces. No refraction and no blur: that is glass, this is tone.
 */
@Composable
fun materialYouSurface(tintColor: Color? = null): Color {
    val opacity by AppSettings.materialOpacity.collectAsStateWithLifecycle()
    val tint by AppSettings.materialTint.collectAsStateWithLifecycle()
    val tone by AppSettings.materialTone.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val container = when {
        tone < 0.25f -> scheme.surfaceContainerLowest
        tone < 0.5f -> scheme.surfaceContainerLow
        tone < 0.75f -> scheme.surfaceContainerHigh
        else -> scheme.surfaceContainerHighest
    }
    val wash = tintColor ?: scheme.primary
    return lerp(container, wash, tint * 0.55f).copy(alpha = opacity)
}

/** The selected tab's pill in dark theme, a step whiter than the bar. */
private const val DARK_INDICATOR_OPACITY = 0.14f

/**
 * A lightweight visual match for liquid glass over a stable background.
 *
 * This keeps the same translucent tint, directional highlight and hairline as
 * [liquidGlass], but intentionally performs no backdrop capture, blur, lens
 * refraction or shadow rendering. When Liquid Glass is disabled or unsupported,
 * [fallbackColor] preserves the control's existing filled appearance.
 */
@Composable
fun Modifier.lightweightLiquidGlass(
    shape: CornerBasedShape,
    fallbackColor: Color,
): Modifier {
    val materialYou = LocalUiStyle.current ==
        com.music.bitchord.data.settings.UiStyle.MATERIAL_YOU
    val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
    val glassOpacity by AppSettings.glassOpacity.collectAsStateWithLifecycle()
    val glassTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFFAFAFA)
    } else {
        Color(0xFF121212)
    }
    val shapeProvider = ShapeProvider { shape }

    return clip(shape)
        .background(
            color = when {
                materialYou -> materialYouSurface()
                useGlass -> glassTint.copy(alpha = glassOpacity)
                else -> fallbackColor
            },
            shape = shape,
        )
        .then(
            if (useGlass && !materialYou) {
                HighlightElement(
                    shapeProvider = shapeProvider,
                    highlight = { Highlight.Default },
                )
            } else {
                Modifier
            },
        )
        .then(
            // Fork v12.5.2 : no bevel anywhere in Material You.
            if (materialYou) Modifier
            else Modifier.border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape),
        )
}

/**
 * Just the rim of liquid glass — the directional [Highlight] that catches the
 * light along a glass edge — for a control that keeps its own fill.
 *
 * Over a flat, stable page the blur and lens of [liquidGlass] would sample a
 * single colour and change nothing a reader could see; the rim is the part
 * that reads as glass. No backdrop capture, so it costs a stroke. Nothing at
 * all while Liquid Glass is off or unsupported.
 */
@Composable
fun Modifier.liquidGlassRim(shape: CornerBasedShape): Modifier {
    if (LocalUiStyle.current == com.music.bitchord.data.settings.UiStyle.MATERIAL_YOU) {
        return this
    }
    if (!LocalLiquidGlassEnabled.current || !isGlassSupported()) return this
    val shapeProvider = remember(shape) { ShapeProvider { shape } }
    return then(
        HighlightElement(
            shapeProvider = shapeProvider,
            highlight = { Highlight.Default },
        ),
    )
}

/**
 * Renders this composable as a liquid glass surface sampling [LocalAppBackdrop]:
 * vibrancy, blur and lens refraction, then a theme-adaptive surface tint (light
 * glass on light theme, dark on dark). Returns the receiver unchanged on devices
 * without RenderEffect support — callers should still gate on [isGlassSupported]
 * to fall back to the regular Haze treatment there.
 *
 * Under "reduce dynamic blur" the surface is filled solid instead, which is what
 * that setting promises everywhere else in the app. It is checked here rather
 * than at each call site so there is one answer to it: [MainActivity] also stops
 * recording the backdrop layer when it is on, and a surface that still tried to
 * sample would be sampling a layer nothing is drawing into.
 *
 * Under [AppSettings.glassPerformance] the lens goes and the blur frosts instead,
 * for phones that can't spare the refraction shader. The vibrancy, tint, rim and
 * shadow are the same either way.
 *
 * [shape] is restricted to [CornerBasedShape] because the backdrop's lens effect
 * throws for any other shape type.
 */
@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    /** Drawn over the glass in place of the theme's default tint, when set. */
    surfaceTint: Color? = null,
    /**
     * Fork v12.3.20: «la transparencia pixela el contenido de
     * abajo... me gustaria si fuera de mas calidad». The nav bar
     * is the surface he stares through all day, text sliding
     * under it; at the standing 0.22 recording scale that text
     * pixelates. High quality records this surface at half
     * resolution instead — still a quarter of the pixels, and
     * only for the nav surfaces and the floating top controls
     * (back circle, actions pill — small enough that the sharper
     * recording is cheap), so the fold and Home scroll keep the
     * cheap scale everywhere else. The performance frost setting
     * still wins over it.
     */
    highQuality: Boolean = false,
    /**
     * A floor under the actual blur radius, for a surface whose text has to
     * stay readable even with the frost slider at zero. Zero (the default)
     * leaves every other glass surface exactly as the slider left it.
     */
    minBlurDp: Float = 0f,
): Modifier {
    if (!isGlassSupported()) return this
    // Fork v11: Material You global style — frosted Material 3 surface,
    // no backdrop sampling at all, so scroll and bar stay cheap. The
    // transparency slider still tunes how see-through it is.
    if (LocalUiStyle.current == com.music.bitchord.data.settings.UiStyle.MATERIAL_YOU) {
        // Fork v12.5.3 : his Material You sliders — opacity,
        // tint (the song's colour when [surfaceTint] carries it, the
        // system's otherwise) and tonal contrast. No bevel: tonal
        // surfaces separate by tone, not outline.
        return clip(shape)
            .background(materialYouSurface(surfaceTint), shape)
    }
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    if (reduceDynamicBlur) {
        return background(MaterialTheme.colorScheme.surface, shape)
            .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
    }
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val glassOpacity by AppSettings.glassOpacity.collectAsStateWithLifecycle()
    val glassBlurDp by AppSettings.glassBlurDp.collectAsStateWithLifecycle()
    val backdrop = LocalAppBackdrop.current
    val exportedBackdrop = LocalGlassExport.current
    val density = LocalDensity.current
    val resolutionScale = when {
        glassPerformance -> FROST_RESOLUTION_SCALE
        highQuality -> HIGH_QUALITY_GLASS_RESOLUTION_SCALE
        else -> GLASS_RESOLUTION_SCALE
    }
    // Fork v7: the fork's blur slider; performance frost stays twice the radius.
    // Fork v12.3.8: «el slider de difuminado de cristal no hace casi
    // nada» — mapped so it is felt across its range, anchored at the
    // factory 8dp so the approved default look does not move:
    // 0 -> 0, 4 -> 2.8, 8 -> 8, 16 -> 22.6, 24 -> 41.6.
    val mappedBlurDp = 8f * Math.pow((glassBlurDp / 8f).toDouble(), 1.5).toFloat()
    val blurRadiusDp = (if (glassPerformance) mappedBlurDp * 2f else mappedBlurDp)
        .coerceAtLeast(minBlurDp)
    val blurPx = with(density) { blurRadiusDp.dp.toPx() } * resolutionScale
    val lensHeightPx = with(density) { (LENS_HEIGHT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val lensAmountPx = with(density) { (LENS_AMOUNT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val themeTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFFAFAFA)
    } else {
        Color(0xFF121212)
    }
    val surfaceTintColor = surfaceTint ?: themeTint.copy(alpha = glassOpacity)

    // Fork v11: held lambdas. DrawBackdropElement compares its effects and
    // surface lambdas by identity, so fresh ones on every recomposition of
    // the bar (a song tick, a tab change) updated the node and invalidated
    // its draw cache even when nothing about the glass had moved. Keyed on
    // the values they close over, they now only change when the glass does.
    val effects = remember(blurPx, lensHeightPx, lensAmountPx, glassPerformance) {
        val block: com.music.bitchord.ui.components.backdrop.BackdropEffectScope.() -> Unit = {
            colorControls(saturation = 1f + 0.5f * VIBRANCY)
            blur(blurPx)
            if (!glassPerformance && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = true,
                    // Fork v9: no chromatic aberration on the standing
                    // surfaces (see git history); the travelling selection
                    // pill keeps it.
                    chromaticAberration = false,
                )
            }
        }
        block
    }
    val drawSurface = remember(surfaceTintColor) {
        val block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
            drawRect(color = surfaceTintColor, size = size)
        }
        block
    }
    val shapeBlock = remember(shape) { { shape } }
    return drawBackdrop(
        backdrop = backdrop,
        shape = shapeBlock,
        effects = effects,
        highlight = { Highlight.Default },
        shadow = { Shadow.Default },
        onDrawSurface = drawSurface,
        exportedBackdrop = exportedBackdrop,
        backdropScale = resolutionScale,
    )
}

/**
 * Fork v12.1: the lock-screen player's Liquid Glass — the SAME full
 * effect as the nav bar (vibrancy, blur, lens refraction with
 * chromatic aberration, specular Highlight rim, shadow), sampling
 * the sleeve backdrop the lock screen records into [LocalAppBackdrop].
 * Fork: with the same sliders it must look like the same glass; the
 * old Haze blur-only card never did. Tuned by the lock sliders.
 */
/**
 * Fork 1.0.0 (87): the lock sleeve's accent, published by the lock
 * screen for the «Tinte» slider — exactly the widgets' pill tint,
 * the artwork colour laid over the glass at the slider's strength.
 */
object LockSongTint {
    val accent = kotlinx.coroutines.flow.MutableStateFlow<Color?>(null)
}

@Composable
fun Modifier.lockLiquidGlass(shape: CornerBasedShape): Modifier {
    val opacity by AppSettings.lockGlassOpacity.collectAsStateWithLifecycle()
    val blurDp by AppSettings.lockGlassBlurDp.collectAsStateWithLifecycle()
    val songTint by AppSettings.lockPillSongTint.collectAsStateWithLifecycle()
    val songAccent by LockSongTint.accent.collectAsStateWithLifecycle()
    if (!isGlassSupported() || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        var modifier = clip(shape).background(Color.White.copy(alpha = opacity * 0.25f), shape)
        if (songTint > 0f && songAccent != null) {
            modifier = modifier.background(songAccent!!.copy(alpha = songTint), shape)
        }
        return modifier.border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
    }
    val backdrop = LocalAppBackdrop.current
    val density = LocalDensity.current
    val blurPx = with(density) { blurDp.dp.toPx() } * GLASS_RESOLUTION_SCALE
    val lensHeightPx = with(density) { (LENS_HEIGHT * LENS_MAX_DP).dp.toPx() } * GLASS_RESOLUTION_SCALE
    val lensAmountPx = with(density) { (LENS_AMOUNT * LENS_MAX_DP).dp.toPx() } * GLASS_RESOLUTION_SCALE
    val tint = Color.White.copy(alpha = opacity * 0.25f)
    val effects = remember(blurPx, lensHeightPx, lensAmountPx) {
        val block: com.music.bitchord.ui.components.backdrop.BackdropEffectScope.() -> Unit = {
            colorControls(saturation = 1f + 0.5f * VIBRANCY)
            blur(blurPx)
            lens(
                refractionHeight = lensHeightPx,
                refractionAmount = lensAmountPx,
                depthEffect = true,
                chromaticAberration = true,
            )
        }
        block
    }
    val drawSurface = remember(tint, songTint, songAccent) {
        val block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
            drawRect(color = tint, size = size)
            if (songTint > 0f && songAccent != null) {
                drawRect(color = songAccent!!.copy(alpha = songTint), size = size)
            }
        }
        block
    }
    val shapeBlock = remember(shape) { { shape } }
    // Fork: at high transparency the default drop shadow showed as a
    // transparent layer under the card that did not match its size.
    // No shadow here, and clip to the shape, so the glass is exactly
    // the card's size and shape at any transparency.
    return clip(shape).drawBackdrop(
        backdrop = backdrop,
        shape = shapeBlock,
        effects = effects,
        highlight = { Highlight.Default },
        shadow = { null },
        onDrawSurface = drawSurface,
        backdropScale = GLASS_RESOLUTION_SCALE,
    )
}
