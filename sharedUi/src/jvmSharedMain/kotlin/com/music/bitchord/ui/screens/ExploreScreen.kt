package com.music.bitchord.ui.screens

import com.music.bitchord.sharedui.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.music.bitchord.ui.icons.BitChordIcons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.feedSkeleton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: UiState<List<MoodGenreSection>>,
    listState: LazyListState,
    onCategoryClick: (MoodGenre) -> Unit,
    onRetry: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /** The big "Explore" heading; the desktop's pages carry none. */
    showTitle: Boolean = true,
) {
    PullToRefresh(
        refreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val columns = moodColumns(maxWidth)
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (showTitle) {
                    item {
                        Text(
                            text = stringResource(Res.string.explore),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            // 14dp under the title, the same gap Library leaves
                            // above its first card (8dp title + 6dp Replay row).
                            modifier = Modifier.padding(
                                start = PAGE_GUTTER,
                                end = PAGE_GUTTER,
                                top = 8.dp,
                                bottom = 14.dp,
                            ),
                        )
                    }
                }
                when (state) {
                    UiState.Loading -> item { ExploreSkeletonRows(columns) }
                    is UiState.Error -> item {
                        MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
                    }
                    is UiState.Success -> {
                        // Moods and genres read as one grid; the server's
                        // grouping only decides the order.
                        val rows = state.data.flatMap(MoodGenreSection::items)
                            .distinctBy { it.title.trim().lowercase() }
                            .distinctBy { it.browseId to it.params }
                            .chunked(columns)
                        items(rows, key = { row -> row.first().let { "${it.browseId}|${it.params}" } }) { row ->
                            MoodGenreRow(row = row, columns = columns, onCategoryClick = onCategoryClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodGenreRow(
    row: List<MoodGenre>,
    columns: Int,
    onCategoryClick: (MoodGenre) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MOOD_SPACING),
        modifier = Modifier
            .padding(horizontal = PAGE_GUTTER)
            .padding(bottom = MOOD_SPACING),
    ) {
        row.forEach { item ->
            MoodGenreCard(
                item = item,
                onClick = { onCategoryClick(item) },
                modifier = Modifier.weight(1f),
            )
        }
        // Short rows keep their cards the size of a full row's.
        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun MoodGenreCard(
    item: MoodGenre,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MoodGenreSleeve(
        item = item,
        modifier = modifier
            .aspectRatio(MOOD_CARD_ASPECT)
            .clip(MOOD_CARD_SHAPE)
            .clickable(onClick = onClick),
    )
}

/**
 * Fork v11, Apple Music style as the user approved it: one solid colour
 * per category, the representative artist cut out on the right in
 * duotone of that colour, label bottom-left. The photo is loaded
 * remotely on the device and cut out there (see [LocalExploreCutout]);
 * nothing is packaged. While it loads — or if it fails — the card is
 * the solid colour with its label: never a video still, never baked
 * text, never the old gradient-with-note. Moods carry a big symbol.
 */
@Composable
fun MoodGenreSleeve(
    item: MoodGenre,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    val spec = remember(item.title) { exploreArtFor(item.title) }
    val base = spec?.color
        ?: item.stripeColor?.let { Color(it.toInt()) }
        ?: fallbackMoodColor(item.title)
    val spotifyStyle = LocalExploreSpotify.current
    val cutoutLoader = LocalExploreCutout.current
    val photoLoader = LocalExplorePhoto.current
    var cutout by remember(item.title, spotifyStyle) {
        androidx.compose.runtime.mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    androidx.compose.runtime.LaunchedEffect(spec?.artist, spotifyStyle) {
        val artist = spec?.artist ?: return@LaunchedEffect
        // Retry once and fall back to the other loader: a genre card
        // must never sit empty because one photo fetch hiccuped.
        // Fork v12.5.2 : no background cut-out — it came out
        // dirty on almost every artist. The full photo is duotoned
        // and faded into the card colour instead (see below), which
        // never depends on a perfect edge.
        cutout = runCatching { photoLoader(artist) }.getOrNull()
        if (cutout == null) {
            kotlinx.coroutines.delay(1_500)
            cutout = runCatching { photoLoader(artist) }.getOrNull()
        }
    }
    if (spotifyStyle) {
        // Fork v11.5 Spotify style, the fork's mockup: vivid solid colour,
        // bold label top-left, square full-colour photo tilted ~25°
        // and cropped by the bottom-right corner. Photo failure (or a
        // mood) leaves colour + label / big symbol.
        Box(modifier = modifier.background(base)) {
            val bitmap = cutout
            if (bitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .fillMaxHeight(0.78f)
                        .aspectRatio(1f)
                        .rotate(25f)
                        .clip(RoundedCornerShape(6.dp)),
                )
            } else if (spec?.symbol != null) {
                MoodLineSymbol(
                    key = spec.symbol,
                    base = base,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                text = item.title,
                style = titleStyle,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .fillMaxWidth(0.72f),
            )
        }
        return
    }
    Box(modifier = modifier.background(base)) {
        val bitmap = cutout
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alignment = Alignment.BottomEnd,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                    remember(base) { duotoneMatrix(base) },
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.66f)
                    .graphicsLayer { compositingStrategy =
                        androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.38f to Color.Black,
                                1f to Color.Black,
                            ),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    },
            )
        } else if (spec?.symbol != null) {
            // Symbols exactly as approved on the concept sheets:
            // full-card canvas in the sheets' 640x400 space.
            MoodLineSymbol(
                key = spec.symbol,
                base = base,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = item.title,
            style = titleStyle.copy(
                shadow = Shadow(Color.Black.copy(alpha = .30f), offset = Offset(0f, 1f), blurRadius = 6f),
            ),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .fillMaxWidth(0.62f),
        )
    }
}

/** Luminance mapped between a deep shade and a bright tint of [base]. */
private fun duotoneMatrix(base: Color): androidx.compose.ui.graphics.ColorMatrix {
    val shadow = lerp(base, Color.Black, 0.34f)
    val highlight = lerp(base, Color.White, 0.22f)
    val dr = highlight.red - shadow.red
    val dg = highlight.green - shadow.green
    val db = highlight.blue - shadow.blue
    return androidx.compose.ui.graphics.ColorMatrix(
        floatArrayOf(
            dr * 0.2126f, dr * 0.7152f, dr * 0.0722f, 0f, shadow.red * 255f,
            dg * 0.2126f, dg * 0.7152f, dg * 0.0722f, 0f, shadow.green * 255f,
            db * 0.2126f, db * 0.7152f, db * 0.0722f, 0f, shadow.blue * 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
}

/**
 * Mood symbols: EXACTLY the geometry the user approved on the concept
 * sheets (explorar-completo-v12-1, hoja-iconos-explorar-v4,
 * hoja-corazon-rayo, hoja-rayo-v2), transferred 1:1 from the sheet
 * scripts in explorar-candidatas/ — same 640x400 card space, same
 * coordinates, stroke widths, dash lengths and pale line colours
 * (base mixed toward white 0.78 / 0.45). No reinterpretation: the
 * canvas covers the whole card, scaled by height and right-aligned,
 * so shape, relative size, position and cropping match the sheets.
 */
@Composable
private fun MoodLineSymbol(key: String, base: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.height / 400f
        val ox = size.width - 640f * s
        fun x(v: Float) = ox + v * s
        fun y(v: Float) = v * s
        val line = lerp(base, Color.White, 0.78f)
        val soft = lerp(base, Color.White, 0.45f)
        fun stroke(w: Float = 7f, dash: Float = 0f, gap: Float = 0f) = Stroke(
            width = w * s,
            // The sheets draw dashed strokes with round dash ends and
            // solid strokes with flat ends (PIL ImageDraw).
            cap = if (dash > 0f) StrokeCap.Round else StrokeCap.Butt,
            join = StrokeJoin.Round,
            pathEffect = if (dash > 0f) {
                PathEffect.dashPathEffect(floatArrayOf(dash * s, gap * s))
            } else {
                null
            },
        )
        fun draw(
            color: Color = line,
            w: Float = 7f,
            dash: Float = 0f,
            gap: Float = 0f,
            block: Path.() -> Unit,
        ) = drawPath(Path().apply(block), color, style = stroke(w, dash, gap))
        fun Path.m(px: Float, py: Float) = moveTo(x(px), y(py))
        fun Path.l(px: Float, py: Float) = lineTo(x(px), y(py))
        fun Path.c(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) =
            cubicTo(x(x1), y(y1), x(x2), y(y2), x(x3), y(y3))
        fun poly(
            pts: List<Pair<Float, Float>>,
            color: Color = line,
            w: Float = 7f,
            dash: Float = 0f,
            gap: Float = 0f,
        ) = draw(color, w, dash, gap) {
            pts.forEachIndexed { i, (px, py) -> if (i == 0) m(px, py) else l(px, py) }
        }
        fun seg(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = line) =
            poly(listOf(x1 to y1, x2 to y2), color)
        fun circle(
            cx: Float, cy: Float, r: Float,
            color: Color = line, dash: Float = 0f, gap: Float = 0f,
        ) {
            if (dash > 0f) {
                draw(color, dash = dash, gap = gap) {
                    addArc(Rect(x(cx - r), y(cy - r), x(cx + r), y(cy + r)), 0f, 360f)
                }
            } else {
                drawCircle(color, r * s, Offset(x(cx), y(cy)), style = stroke())
            }
        }
        fun rrect(x1: Float, y1: Float, x2: Float, y2: Float, rad: Float, color: Color = line) =
            drawRoundRect(
                color, Offset(x(x1), y(y1)), Size((x2 - x1) * s, (y2 - y1) * s),
                CornerRadius(rad * s), style = stroke(),
            )
        // sparkle_pts() from iconos-v4.py
        fun sparkle(cx: Float, cy: Float, r: Float, waist: Float): List<Pair<Float, Float>> {
            val pts = (0 until 8).map { i ->
                val ang = i * PI.toFloat() / 4f
                val rad = if (i % 2 == 0) r else r * waist
                (cx + rad * cos(ang)) to (cy + rad * sin(ang))
            }
            val out = mutableListOf<Pair<Float, Float>>()
            for (i in pts.indices) {
                val p0 = pts[i]
                val p1 = pts[(i + 1) % pts.size]
                out += p0
                out += ((p0.first + p1.first) / 2f) to ((p0.second + p1.second) / 2f)
            }
            out += out.first()
            return out
        }
        // crescent_pts() from iconos-v4.py
        fun crescent(
            cx: Float, cy: Float, r: Float, off: Float, innerR: Float, rot: Float,
        ): List<Pair<Float, Float>> {
            val a = (r * r - innerR * innerR + off * off) / (2f * off)
            val h = sqrt(maxOf(r * r - a * a, 0f))
            val top = (cx + a) to (cy - h)
            val bot = (cx + a) to (cy + h)
            val aTop = atan2(top.second - cy, top.first - cx)
            val aBot = atan2(bot.second - cy, bot.first - cx)
            val outer = (0..160).map { i ->
                val ang = aTop + ((aBot - 2f * PI.toFloat()) - aTop) * i / 160f
                (cx + r * cos(ang)) to (cy + r * sin(ang))
            }
            val icx = cx + off
            val iaBot = atan2(bot.second - cy, bot.first - icx)
            val iaTop = atan2(top.second - cy, top.first - icx)
            val inner = (1..160).map { i ->
                val ang = iaBot + ((iaTop + 2f * PI.toFloat()) - iaBot) * i / 160f
                (icx + innerR * cos(ang)) to (cy + innerR * sin(ang))
            }
            val cr = cos(rot)
            val sr = sin(rot)
            return (outer + inner).map { (px, py) ->
                (cx + (px - cx) * cr - (py - cy) * sr) to
                    (cy + (px - cx) * sr + (py - cy) * cr)
            }
        }
        // heart_pts_smooth() from iconos-corazon-rayo.py: closed
        // Catmull-Rom, mirrored half, dash starts at the bottom tip.
        fun heartSmooth(cx: Float, cy: Float, w: Float, h: Float): List<Pair<Float, Float>> {
            val right = listOf(
                0.00f to -0.50f, 0.26f to -0.76f, 0.60f to -0.92f, 0.90f to -0.74f,
                1.00f to -0.36f, 0.89f to 0.04f, 0.60f to 0.44f, 0.30f to 0.76f,
                0.12f to 0.92f, 0.00f to 1.00f,
            )
            val left = right.subList(1, right.size - 1).reversed().map { (-it.first) to it.second }
            val ctrl = (right + left).map { (cx + it.first * w) to (cy + it.second * h) }
            val pts = mutableListOf<Pair<Float, Float>>()
            val n = ctrl.size
            for (i in 0 until n) {
                val p0 = ctrl[(i - 1 + n) % n]
                val p1 = ctrl[i]
                val p2 = ctrl[(i + 1) % n]
                val p3 = ctrl[(i + 2) % n]
                for (j in 0 until 24) {
                    val t = j / 24f
                    val t2 = t * t
                    val t3 = t2 * t
                    fun comp(k: (Pair<Float, Float>) -> Float) = 0.5f * (
                        2f * k(p1) + (-k(p0) + k(p2)) * t +
                            (2f * k(p0) - 5f * k(p1) + 4f * k(p2) - k(p3)) * t2 +
                            (-k(p0) + 3f * k(p1) - 3f * k(p2) + k(p3)) * t3
                        )
                    pts += comp { it.first } to comp { it.second }
                }
            }
            val start = pts.indices.maxByOrNull { pts[it].second } ?: 0
            val rotated = pts.subList(start, pts.size) + pts.subList(0, start)
            return rotated + rotated.first()
        }
        // heart_pts() from iconos-v3.py (Familia)
        fun heartParam(cx: Float, cy: Float, sc: Float): List<Pair<Float, Float>> =
            (0..120).map { i ->
                val t = i / 120f * 2f * PI.toFloat()
                val hx = 16f * sin(t) * sin(t) * sin(t)
                val hy = 13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)
                (cx + hx * sc) to (cy - hy * sc)
            }

        when (key) {
            // s_calma (maqueta aprobada)
            "water" -> {
                draw {
                    m(472f, 38f)
                    c(472f, 38f, 368f, 205f, 368f, 292f)
                    c(368f, 362f, 415f, 398f, 472f, 398f)
                    c(529f, 398f, 576f, 362f, 576f, 292f)
                    c(576f, 205f, 472f, 38f, 472f, 38f)
                }
                drawArc(
                    soft, 100f, 90f, false, Offset(x(402f), y(252f)),
                    Size(110f * s, 120f * s), style = stroke(),
                )
            }
            // s_target2 (maqueta aprobada)
            "target" -> {
                circle(480f, 195f, 188f)
                circle(480f, 195f, 130f, soft, dash = 26f, gap = 19f)
                circle(480f, 195f, 74f)
                drawCircle(line, 17f * s, Offset(x(480f), y(195f)))
            }
            // Dormir: hoja v4 opción 3, luna gordita
            "moon" -> poly(
                crescent(458f, 200f, 172f, 68f, 142f, -38f * PI.toFloat() / 180f),
                w = 9f, dash = 34f, gap = 22f,
            )
            // s_ejercicio (maqueta aprobada)
            "dumbbell" -> {
                seg(368f, 78f, 368f, 322f)
                seg(408f, 118f, 408f, 282f, soft)
                seg(408f, 200f, 548f, 200f)
                seg(548f, 118f, 548f, 282f, soft)
                seg(588f, 78f, 588f, 322f)
            }
            // Energía: hoja-rayo-grande, el 1 — the user, 12.5.3:
            // «el 1, nos plantamos. ponlo tal cual».
            // bolt(cx=520, cy=170, h=560), amarillo F1C40F.
            "bolt" -> {
                val cx = 520f
                val cy = 170f
                val h = 560f
                val w = h * 0.58f
                val pts = listOf(
                    (cx + w * 0.18f) to (cy - h / 2f),
                    (cx - w / 2f) to (cy + h * 0.08f),
                    (cx - w * 0.05f) to (cy + h * 0.08f),
                    (cx - w * 0.22f) to (cy + h / 2f),
                    (cx + w / 2f) to (cy - h * 0.10f),
                    (cx + w * 0.02f) to (cy - h * 0.10f),
                )
                poly(pts + pts.first())
            }
            // Fiesta: hoja v4 opción 3, destellos anchos
            "sparkles" -> {
                poly(sparkle(430f, 215f, 175f, 0.22f), dash = 24f, gap = 17f)
                poly(sparkle(588f, 105f, 82f, 0.22f))
            }
            // s_gaming (maqueta aprobada), solo más grande — the user,
            // 12.5.3: «como el que hay pero mas grande, no cambies
            // nada». Same shape/colour, scaled x1.35 about its centre.
            "gamepad" -> {
                rrect(267f, 88f, 693f, 322f, 117f)
                seg(369f, 160f, 369f, 250f)
                seg(325f, 205f, 414f, 205f)
                circle(550f, 174f, 20f)
                circle(604f, 228f, 20f, soft)
            }
            // Romance: hoja-corazon-rayo opción 2, sin costura
            "heart" -> poly(
                // the user chose heart 1 (wide, cropped, dashed, concept
                // shape) but bigger.
                heartSmooth(522f, 198f, 252f, 206f), dash = 28f, gap = 19f,
            )
            // s_sol (maqueta aprobada)
            "sun" -> {
                circle(478f, 200f, 104f, dash = 26f, gap = 19f)
                circle(478f, 200f, 72f)
                for (i in 0 until 8) {
                    val a = i * PI.toFloat() / 4f + 0.2f
                    seg(
                        478f + 132f * cos(a), 200f + 132f * sin(a),
                        478f + 178f * cos(a), 200f + 178f * sin(a), soft,
                    )
                }
            }
            // s_transporte (maqueta aprobada)
            "train" -> {
                rrect(392f, 42f, 592f, 302f, 58f)
                seg(392f, 212f, 592f, 212f, soft)
                circle(448f, 258f, 15f)
                circle(536f, 258f, 15f)
                poly(listOf(428f to 330f, 392f to 398f), soft, dash = 20f, gap = 15f)
                poly(listOf(556f to 330f, 592f to 398f), soft, dash = 20f, gap = 15f)
            }
            // Triste refinado, opción 1 de hoja-triste-refinado
            // (fork v12.3.1: «pues uno. aplicalo»). Geometry 1:1 from
            // triste-refinado.py: cloud(560,132,1.36) dashed 34/21,
            // closed outline with no kinks — the base links into the
            // left side — colour 5D6D7E (ExploreArt). Drops
            // continuous, tilted left (-0.22): big (460,318,168),
            // small (550,270,72) touching the cloud.
            "sad" -> {
                fun bez(
                    p0: Pair<Float, Float>, p1: Pair<Float, Float>,
                    p2: Pair<Float, Float>, p3: Pair<Float, Float>,
                ): List<Pair<Float, Float>> = (0..60).map { i ->
                    val t = i / 60f
                    val u = 1f - t
                    (u * u * u * p0.first + 3f * u * u * t * p1.first +
                        3f * u * t * t * p2.first + t * t * t * p3.first) to
                        (u * u * u * p0.second + 3f * u * u * t * p1.second +
                            3f * u * t * t * p2.second + t * t * t * p3.second)
                }
                fun P(px: Float, py: Float) = (560f + px * 1.36f) to (132f + py * 1.36f)
                val cloudPts = listOf(
                    bez(P(-150f, 62f), P(-185f, 62f), P(-205f, 18f), P(-172f, -22f)),
                    bez(P(-172f, -22f), P(-148f, -60f), P(-98f, -70f), P(-62f, -52f)),
                    bez(P(-62f, -52f), P(-40f, -108f), P(38f, -128f), P(88f, -88f)),
                    bez(P(88f, -88f), P(148f, -78f), P(188f, -26f), P(174f, 24f)),
                    bez(P(174f, 24f), P(164f, 58f), P(130f, 66f), P(95f, 62f)),
                    listOf(P(95f, 62f), P(-150f, 62f)),
                ).flatten()
                poly(cloudPts + cloudPts.first(), dash = 34f, gap = 21f)
                fun drop(cx: Float, cy: Float, h: Float) {
                    val pts = (0..180).map { i ->
                        val a = i / 180f * 2f * PI.toFloat()
                        val r = Math.pow(
                            kotlin.math.abs(sin(a / 2f)).toDouble(), 0.75,
                        ).toFloat()
                        val yy = cy - h / 2f + (1f - cos(a)) / 2f * h * 0.94f
                        (cx + sin(a) * h * 0.30f * r +
                            (yy - (cy - h / 2f)) * -0.22f) to yy
                    }
                    poly(pts + pts.first())
                }
                drop(460f, 318f, 168f)
                drop(550f, 270f, 72f)
            }
            // s_familia (maqueta aprobada)
            "family" -> {
                poly(heartParam(480f, 195f, 11.5f), dash = 30f, gap = 21f)
                poly(listOf(395f to 205f, 480f to 130f, 565f to 205f))
                poly(
                    listOf(420f to 185f, 420f to 300f, 540f to 300f, 540f to 185f), soft,
                )
                rrect(455f, 235f, 505f, 300f, 6f)
            }
            // s_otono (maqueta aprobada)
            "leaf" -> {
                draw(dash = 28f, gap = 20f) {
                    m(408f, 368f)
                    c(392f, 205f, 478f, 72f, 622f, 30f)
                    c(618f, 190f, 540f, 330f, 408f, 368f)
                }
                draw(soft) {
                    m(408f, 368f)
                    c(478f, 268f, 552f, 140f, 622f, 30f)
                }
                for (t in listOf(0.3f, 0.5f, 0.7f)) {
                    val px = 408f + (622f - 408f) * t
                    val py = 368f + (30f - 368f) * t
                    seg(px, py, px - 52f, py - 6f, soft)
                    seg(px, py, px + 10f, py + 52f, soft)
                }
                draw {
                    m(408f, 368f)
                    c(382f, 392f, 362f, 402f, 338f, 408f)
                }
            }
            // Invierno: no estaba en la maqueta; copo en el mismo
            // lenguaje y espacio de tarjeta.
            "snow" -> {
                for (i in 0 until 3) {
                    val a = i * PI.toFloat() / 3f
                    seg(
                        480f - 140f * cos(a), 200f - 140f * sin(a),
                        480f + 140f * cos(a), 200f + 140f * sin(a),
                    )
                }
                circle(480f, 200f, 52f, soft, dash = 26f, gap = 19f)
            }
            else -> {
                circle(432f, 302f, 48f)
                poly(listOf(480f to 302f, 480f to 96f))
                draw {
                    m(480f, 96f)
                    c(512f, 118f, 544f, 118f, 570f, 96f)
                }
            }
        }
    }
}

/**
 * Fork v9: one of three quiet line motifs over the gradient, picked by
 * [seed] so a category always wears the same art. Drawn, not loaded:
 * a handful of stroked paths per card and nothing per frame.
 */
@Composable
private fun MoodMotif(seed: Int, tone: MoodTone, modifier: Modifier = Modifier) {
    val line = Color.White.copy(alpha = 0.20f)
    val deep = tone.shadow.copy(alpha = 0.35f)
    Canvas(modifier) {
        when (seed % 3) {
            0 -> {
                // Waves drifting up from the foot of the card.
                for (row in 0..3) {
                    val baseY = size.height * (0.52f + row * 0.16f)
                    val amp = size.height * 0.055f
                    val phase = (seed % 7) * 0.6f + row * 0.9f
                    val path = Path()
                    var x = -size.width * 0.05f
                    path.moveTo(x, baseY)
                    while (x <= size.width * 1.05f) {
                        val t = x / size.width
                        path.lineTo(
                            x,
                            baseY + sin(t * PI.toFloat() * 2.2f + phase) * amp,
                        )
                        x += size.width / 28f
                    }
                    drawPath(
                        path,
                        color = if (row % 2 == 0) line else deep,
                        style = Stroke(width = size.height * 0.016f),
                    )
                }
            }
            1 -> {
                // Concentric arcs from the bottom-left corner.
                val centre = Offset(size.width * 0.08f, size.height * 1.05f)
                for (ring in 1..4) {
                    drawCircle(
                        color = if (ring % 2 == 0) deep else line,
                        radius = size.height * 0.34f * ring,
                        center = centre,
                        style = Stroke(width = size.height * 0.016f),
                    )
                }
            }
            else -> {
                // Diagonal beams falling from the top edge.
                for (beam in 0..3) {
                    val topX = size.width * (0.18f + beam * 0.24f)
                    val path = Path().apply {
                        moveTo(topX, -size.height * 0.05f)
                        lineTo(topX + size.width * 0.10f, -size.height * 0.05f)
                        lineTo(topX - size.width * 0.16f, size.height * 1.05f)
                        lineTo(topX - size.width * 0.26f, size.height * 1.05f)
                        close()
                    }
                    drawPath(path, color = if (beam % 2 == 0) line.copy(alpha = 0.10f) else deep.copy(alpha = 0.16f))
                }
            }
        }
    }
}

private class MoodTone(val stripe: Color, val shadow: Color, val highlight: Color)

private fun moodTone(item: MoodGenre): MoodTone {
    val base = item.stripeColor?.let { Color(it.toInt()) } ?: fallbackMoodColor(item.title)
    return MoodTone(
        stripe = lerp(base, Color.Black, .08f),
        shadow = lerp(base, Color.Black, .55f),
        highlight = lerp(base, Color.White, .30f),
    )
}

/** For a button that came without YouTube's colour: muted, never neon. */
private fun fallbackMoodColor(title: String): Color = when ((title.hashCode() and Int.MAX_VALUE) % 8) {
    0 -> Color(0xFFCC6A55)
    1 -> Color(0xFFC07A92)
    2 -> Color(0xFF9C8AC0)
    3 -> Color(0xFF8090C8)
    4 -> Color(0xFFD0A060)
    5 -> Color(0xFF6A88B0)
    6 -> Color(0xFF7AAED0)
    else -> Color(0xFF86B890)
}

/** Gap between mood cards, in both directions. */
private val MOOD_SPACING = 12.dp

private val MOOD_CARD_SHAPE = RoundedCornerShape(18.dp)

/** Width over height; a two-column phone row lands at about 100dp tall. */
const val MOOD_CARD_ASPECT = 1.72f

/**
 * The narrowest a mood card is let get before the row drops a column.
 *
 * Pitched so every phone still gets its two (the widest, 448dp, has room for
 * 1.8 of these), while a tablet or a window lays out as many as fit rather
 * than two cards each half a screen wide.
 */
private val MOOD_MIN_CARD_WIDTH = 220.dp

private const val MOOD_MAX_COLUMNS = 6

private fun moodColumns(available: Dp): Int {
    val row = available - PAGE_GUTTER * 2
    return ((row + MOOD_SPACING) / (MOOD_MIN_CARD_WIDTH + MOOD_SPACING)).toInt().coerceIn(2, MOOD_MAX_COLUMNS)
}

@Composable
private fun ExploreSkeletonRows(columns: Int) {
    Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
        repeat(6) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MOOD_SPACING),
                modifier = Modifier.padding(bottom = MOOD_SPACING),
            ) {
                repeat(columns) {
                    ShimmerBox(Modifier.weight(1f).aspectRatio(MOOD_CARD_ASPECT), MOOD_CARD_SHAPE)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodGenrePlaylistsScreen(
    title: String,
    state: UiState<List<HomeShelf>>,
    listState: LazyListState,
    onItemClick: (ShelfItem) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Text(
                text = title,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
            )
        }
        when (state) {
            UiState.Loading -> feedSkeleton()
            is UiState.Error -> item {
                MessageState(state.message, actionLabel = stringResource(Res.string.retry), onAction = onRetry)
            }
            is UiState.Success -> items(state.data, key = { it.title }) { shelf ->
                Shelf(shelf = shelf, onItemClick = onItemClick)
            }
        }
    }
}
