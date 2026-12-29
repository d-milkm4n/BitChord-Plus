package com.music.bitchord.ui.player

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.R
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.canvas.CanvasRepository
import com.music.bitchord.data.canvas.CanvasSource
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.player.ThinSlider
import com.music.bitchord.ui.replay.ShareAction
import com.music.bitchord.ui.replay.cacheForSharing
import com.music.bitchord.ui.replay.sendIntent
import com.music.bitchord.ui.screens.SegmentedControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Fork v12.5.1 : sharing to stories, Spotify-style, reached from the
 * player's existing Share button — no extra row in the ⋯ menu. The card is
 * rendered once at story size (1080×1920): the cover blurred behind, a white
 * card with the cover, title and artist, and optionally the BitChord + mark.
 * The preview is that exact bitmap, so what is seen is what is sent.
 *
 * The main button says simply «Compartir» (the fork's wording) and hands the
 * picture to Instagram Stories; «Más» opens the ordinary chooser with the
 * picture and the song link, which is where the old Share behaviour lives on.
 */
@Composable
internal fun StoryShareSheet(
    song: Song,
    onDismiss: () -> Unit,
    /**
     * Album mode (fork v1.0.0 88, «puedes hacer esto tambien en el
     * menu de compartir album? con el titulo del album»): [song]
     * carries the album's title, artist and cover, the background
     * clip is the album's animated artwork, and «Más» shares the
     * album link in [shareUrl] instead of a track link.
     */
    album: Boolean = false,
    shareUrl: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showLogo by AppSettings.storyCardLogo.collectAsStateWithLifecycle()
    val canvasBg by AppSettings.storyCardCanvasBg.collectAsStateWithLifecycle()
    val cardScale by AppSettings.storyCardScale.collectAsStateWithLifecycle()
    val key = song.videoId.ifBlank { "album|${song.title}|${song.artist}" }
    var render by remember(key, showLogo, canvasBg, cardScale) { mutableStateOf<StoryRender?>(null) }
    var failed by remember(key) { mutableStateOf(false) }
    var busy by remember(key) { mutableStateOf(false) }
    var progress by remember(key) { mutableStateOf(0) }

    LaunchedEffect(key, showLogo, canvasBg, cardScale) {
        render = null
        failed = false
        render = runCatching { renderStoryCard(context, song, showLogo, canvasBg, cardScale, album) }
            .onFailure { failed = true }
            .getOrNull()
    }

    // Fork v12.3.1 : with the canvas background the story is
    // exported as a video — the clip moving under the card — or
    // Instagram shows a frozen frame. The cover gradient stays a
    // picture, and a canvas that will not export falls back to the
    // picture too, so Compartir never dead-ends.
    fun launchShare(toInstagram: Boolean) {
        val current = render ?: return
        if (busy) return
        busy = true
        progress = 0
        scope.launch {
            try {
                // Fork v12.3.4 : «se cierra la app cuando doy
                // compartir cancion con canvas/portada animada». The
                // export could throw (Apple's HLS straight into
                // Transformer) and nothing here caught it, so the
                // sheet's coroutine took the app down. A failed export
                // now falls back to the still picture, always.
                val video = if (canvasBg && current.clipUrls.isNotEmpty()) {
                    runCatching {
                        exportStoryVideo(context, current.clipUrls, current.overlay) {
                            progress = it
                        }
                    }.onFailure {
                        if (it is kotlinx.coroutines.CancellationException) throw it
                    }.getOrNull()
                } else {
                    null
                }
                val uri: android.net.Uri?
                val mime: String
                if (video != null) {
                    uri = runCatching {
                        FileProvider.getUriForFile(
                            context, "${context.packageName}.fileprovider", video,
                        )
                    }.getOrNull()
                    mime = "video/mp4"
                } else {
                    uri = cacheForSharing(context, current.preview, STORY_FILE_NAME)
                    mime = "image/png"
                }
                if (uri == null) return@launch
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = android.content.ClipData.newRawUri("", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (!toInstagram) {
                        val link = shareUrl ?: song.videoId.takeIf { it.isNotBlank() }
                            ?.let { "https://music.youtube.com/watch?v=$it" }
                        if (link != null) putExtra(Intent.EXTRA_TEXT, link)
                    }
                }
                if (toInstagram) {
                    runCatching {
                        context.grantUriPermission(
                            INSTAGRAM_PACKAGE, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                    send.setPackage(INSTAGRAM_PACKAGE)
                    val chosen = if (send.resolveActivity(context.packageManager) != null) {
                        send
                    } else {
                        send.setPackage(null)
                        Intent.createChooser(send, context.getString(R.string.story_share_title))
                    }
                    runCatching { context.startActivity(chosen) }
                        .onFailure {
                            send.setPackage(null)
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        send, context.getString(R.string.story_share_title),
                                    ),
                                )
                            }
                        }
                } else {
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(
                                send, context.getString(R.string.story_share_title),
                            ),
                        )
                    }
                }
                onDismiss()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Compartir must never close the app (fork, v12.3.3):
                // whatever went wrong, the sheet simply stays put.
                com.music.bitchord.data.DebugLog.w("StoryShareSheet", "share failed", e)
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.story_share_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.W800,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )

        // Tall enough to judge the card, short enough that the toggle and
        // both buttons stay on screen with it.
        val previewHeight = (LocalConfiguration.current.screenHeightDp * 0.46f).dp
        Box(
            Modifier
                .height(previewHeight)
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val image = render?.preview
            val currentRender = render
            when {
                // Fork v12.3.2: the preview moves like it will on
                // Instagram — the Canvas/animated clip looping under
                // the exact overlay the export lays over it.
                currentRender != null && canvasBg && currentRender.clipUrls.isNotEmpty() -> Box(
                    Modifier.fillMaxWidth().aspectRatio(9f / 16f),
                ) {
                    // Paused while the export runs: the preview decoder
                    // and the export's decoder/encoder should not fight
                    // over the Pixel's codec instances (fork, v12.3.4).
                    StoryClipPreview(currentRender.clipUrls.first(), playing = !busy)
                    Image(
                        bitmap = currentRender.overlay.asImageBitmap(),
                        contentDescription = stringResource(R.string.story_share_title),
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f),
                    )
                }
                image != null -> Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = stringResource(R.string.story_share_title),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(),
                )
                failed -> Text(
                    text = stringResource(R.string.couldnt_draw_picture),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp),
                )
                else -> CircularProgressIndicator()
            }
        }

        Spacer(Modifier.height(16.dp))

        // Fork v12.5.3 : choose the card background — a canvas frame
        // or the cover gradient. Same segmented control as Compartir la
        // letra, so the two sheets read as one family.
        SegmentedControl(
            options = listOf(
                stringResource(R.string.story_share_bg_gradient),
                stringResource(R.string.story_share_bg_canvas),
            ),
            selectedIndex = if (canvasBg) 1 else 0,
            onSelect = { AppSettings.setStoryCardCanvasBg(it == 1) },
        )

        Spacer(Modifier.height(12.dp))

        // Fork v12.3.1 : card size slider, pinch-style — the
        // white card and the BitChord + logo scale together, keeping
        // their proportions, preview live. Same ThinSlider family as
        // the rest of the app.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.story_share_card_size),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(cardScale * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ThinSlider(
                value = (cardScale - MIN_CARD_SCALE) / (MAX_CARD_SCALE - MIN_CARD_SCALE),
                onValueChange = {
                    AppSettings.setStoryCardScale(
                        MIN_CARD_SCALE + it * (MAX_CARD_SCALE - MIN_CARD_SCALE),
                    )
                },
                idleHeight = 6.dp,
                activeHeight = 10.dp,
                activeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.26f),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.story_share_show_logo),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IosSwitch(
                checked = showLogo,
                onCheckedChange = { AppSettings.setStoryCardLogo(it) },
            )
        }

        Spacer(Modifier.height(12.dp))

        val ready = render != null && !busy
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShareAction(
                label = stringResource(R.string.more),
                icon = Icons.Rounded.IosShare,
                accent = false,
                enabled = ready,
                modifier = Modifier.weight(1f),
            ) { launchShare(toInstagram = false) }
            ShareAction(
                // Fork: the button says «Compartir», with the same generic
                // share icon as Compartir la letra — no Instagram glyph.
                // Fork v12.5.3: ACTION_SEND aimed at Instagram (the
                // ADD_TO_STORY intent is silently rejected without a
                // registered source_application); Historia is one tap
                // inside its share flow, chooser if it is not there.
                label = stringResource(R.string.share),
                icon = Icons.Rounded.IosShare,
                accent = true,
                enabled = ready,
                modifier = Modifier.weight(1f),
            ) { launchShare(toInstagram = true) }
        }

        if (busy) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.story_share_preparing_video, progress),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

private const val STORY_FILE_NAME = "story.png"
private const val MIN_CARD_SCALE = 0.55f
private const val MAX_CARD_SCALE = 1.12f
private const val INSTAGRAM_PACKAGE = "com.instagram.android"

/**
 * What one render produces: the preview picture (exactly what the
 * gradient share sends), the transparent overlay of dim + card + mark
 * (laid over the moving canvas in the video export), and the canvas
 * clip's URLs when there is one to move.
 */
/**
 * Fork v12.3.2: the story background clip, looping muted in the
 * preview exactly as Instagram will play it. TextureView so the
 * overlay card composites over it; released with the sheet.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun StoryClipPreview(url: String, playing: Boolean = true) {
    val context = LocalContext.current
    val player = remember(url) {
        androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            setMediaItem(androidx.media3.common.MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    LaunchedEffect(player, playing) { player.playWhenReady = playing }
    androidx.compose.runtime.DisposableEffect(player) {
        onDispose { runCatching { player.release() } }
    }
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
            android.view.TextureView(ctx).also { player.setVideoTextureView(it) }
        },
        modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f),
    )
}

private class StoryRender(
    val preview: Bitmap,
    val overlay: Bitmap,
    val clipUrls: List<String>,
)

/** The 1080×1920 story picture: blurred cover, white card, optional mark. */
private suspend fun renderStoryCard(context: Context, song: Song, showLogo: Boolean, canvasBg: Boolean, cardScale: Float = 1f, album: Boolean = false): StoryRender {
    // Fork v12.5.2 : the cover must be a software bitmap. Coil hands
    // back a hardware bitmap by default, and drawing one into this software
    // canvas (or scaling it) throws on the Pixel — the whole card failed
    // with «No se pudo crear la imagen». Every other pixel-reading path in
    // the app already asks for allowHardware(false); this one now does too.
    // A cover that still fails (network, decode, memory) falls back to the
    // placeholder card below instead of killing the preview.
    val cover = runCatching {
        song.artworkAt(1080)?.let { url ->
            val request = ImageRequest.Builder(context).data(url).size(1080)
                .allowHardware(false).build()
            (SingletonImageLoader.get(context).execute(request) as? SuccessResult)
                ?.image?.toBitmap()
                ?.takeIf { it.config != Bitmap.Config.HARDWARE }
        }
    }.getOrNull()
    // Fork v12.5.3 : background choice. Canvas = one frame of the
    // song's canvas clip (portrait rendition when there is one), full
    // bleed; no canvas (or a frame that will not decode) falls back to the
    // cover gradient, so the card never dead-ends.
    // Fork v12.3.2: «Canvas/portada animada» — whatever is
    // available goes in the background, Apple animated artwork
    // included. Canvas first only when his «priorizar Canvas»
    // setting is on; otherwise the animated cover leads, and any
    // other source (Tidal/community via canvasFor) fills in.
    // Every source stays in the list, in the fork's priority order: the
    // preview plays the first, and the export walks down the list
    // when a clip will not transcode instead of giving up on motion
    // altogether (v12.3.5 — Apple artwork reached Instagram as the
    // still picture because its export was the only attempt).
    val orderedClips = if (canvasBg && album) runCatching {
        // Fork v1.0.0 (89): «en compartir de album en vez de
        // canvas/portada animada quiero que haya el video de la
        // cabecera del artista». The artist's Apple header video
        // leads; the album title vouches for the artist match.
        // Only when the artist has no header video does the
        // album's animated artwork stand in, so the background
        // never dead-ends on the gradient for want of a clip.
        val headerVideo = AppleArtistArtRepository.artFor(
            "album-share|${song.artist}", song.artist,
        ) { listOf(song.title) }?.videoUrl
        listOfNotNull(
            headerVideo?.let {
                CanvasArtwork(url = it, title = song.title, artist = song.artist, source = CanvasSource.APPLE)
            } ?: CanvasRepository.canvasForAlbum(song.title, song.artist),
        )
    }.getOrDefault(emptyList()) else if (canvasBg) runCatching {
        val clips = CanvasRepository.shareClipsFor(song)
        val spotifyFirst = AppSettings.effectivePrioritizeSpotifyCanvas.value
        val order = if (spotifyFirst) {
            listOf(CanvasSource.SPOTIFY, CanvasSource.APPLE, CanvasSource.OTHER)
        } else {
            listOf(CanvasSource.APPLE, CanvasSource.SPOTIFY, CanvasSource.OTHER)
        }
        order.mapNotNull { clips[it] }
            .ifEmpty { listOfNotNull(CanvasRepository.canvasFor(song)) }
    }.getOrDefault(emptyList()) else emptyList()
    val clip = orderedClips.firstOrNull()
    val clipUrls = orderedClips.flatMap {
        listOfNotNull(it.portraitUrl, it.url, it.fallbackUrl)
    }.filter { u -> u.isNotBlank() }.distinct()
    val canvasFrame = if (canvasBg) runCatching {
        val url = clip?.portraitUrl ?: clip?.url
        url?.let {
            withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(it, HashMap())
                    retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }
    }.getOrNull() else null
    return withContext(Dispatchers.Default) {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // Background (the fork's choice): the canvas frame full-bleed, or
        // the cover itself blurred full-bleed — Dani: «degradados
        // compartir álbum/canción en historias como compartir letras:
        // portada difuminada». The lyrics share sits on the player's
        // blurred-cover backdrop, so this gradient is that same melted
        // sleeve, not the two-colour ramp sampled from it that it was.
        if (canvasFrame != null) {
            val scale = maxOf(
                width.toFloat() / canvasFrame.width,
                height.toFloat() / canvasFrame.height,
            )
            val dw = canvasFrame.width * scale
            val dh = canvasFrame.height * scale
            canvas.drawBitmap(
                canvasFrame, null,
                RectF((width - dw) / 2f, (height - dh) / 2f, (width + dw) / 2f, (height + dh) / 2f),
                paint,
            )
        } else if (!drawBlurredCover(canvas, cover, width, height, paint)) {
            // No cover to melt: the sampled ramp stands in, so the
            // card still sits on something of the song's colours.
            val (top, bottom) = coverGradientColours(cover)
            paint.shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(), top, bottom, Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
        }
        // Everything from the dim down is drawn on a transparent
        // overlay as well as the preview: the video export lays this
        // exact overlay over the moving canvas.
        val overlayBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val overlay = Canvas(overlayBitmap)
        // Dani: «reduce un poco la fuerza del degradado para que
        // se intuya mas que es la portada borrosa» — a lighter dim
        // over the melted cover, so the sleeve shows through.
        paint.color = AndroidColor.argb(40, 0, 0, 0)
        overlay.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        // The card, centred a little above middle, as Spotify lays it
        // out. Fork v12.3.1 : pinch-style size — card, type,
        // shadow and logo all scale by k together, proportions kept.
        val k = cardScale.coerceIn(MIN_CARD_SCALE, MAX_CARD_SCALE)
        val cardWidth = 840f * k
        val cardLeft = (width - cardWidth) / 2f
        val coverSize = cardWidth - 96f * k
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(18, 18, 20)
            textSize = 54f * k
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(96, 96, 104)
            textSize = 44f * k
            typeface = Typeface.DEFAULT
        }
        val titleLines = wrapText(song.title, titlePaint, coverSize, maxLines = 2)
        val textHeight = titleLines.size * 66f * k + 58f * k
        val cardHeight = 48f * k + coverSize + 40f * k + textHeight + 44f * k
        val cardTop = (height - cardHeight) / 2f - 90f
        val cardRect = RectF(cardLeft, cardTop, cardLeft + cardWidth, cardTop + cardHeight)

        // Fork v12.3.1: «la sombra de la tarjeta blanca no tan dura» —
        // blurred and lighter, spread wider under the card instead of
        // a hard offset copy of it.
        paint.color = AndroidColor.argb(56, 0, 0, 0)
        paint.maskFilter = BlurMaskFilter(42f * k, BlurMaskFilter.Blur.NORMAL)
        overlay.drawRoundRect(
            RectF(cardRect.left + 6f * k, cardRect.top + 26f * k, cardRect.right - 6f * k, cardRect.bottom + 26f * k),
            36f * k, 36f * k, paint,
        )
        paint.maskFilter = null
        paint.color = AndroidColor.WHITE
        overlay.drawRoundRect(cardRect, 36f * k, 36f * k, paint)

        val coverLeft = cardLeft + 48f * k
        val coverTop = cardTop + 48f * k
        val coverRect = RectF(coverLeft, coverTop, coverLeft + coverSize, coverTop + coverSize)
        val drewCover = cover != null && runCatching {
            val side = min(cover.width, cover.height)
            val src = Rect(
                (cover.width - side) / 2, (cover.height - side) / 2,
                (cover.width + side) / 2, (cover.height + side) / 2,
            )
            overlay.save()
            try {
                overlay.clipRect(coverRect)
                overlay.drawBitmap(cover, src, coverRect, paint)
            } finally {
                overlay.restore()
            }
        }.isSuccess
        if (!drewCover) {
            paint.color = AndroidColor.rgb(226, 226, 232)
            overlay.drawRoundRect(coverRect, 16f * k, 16f * k, paint)
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(150, 150, 160)
                textSize = 220f * k
                textAlign = Paint.Align.CENTER
            }
            overlay.drawText(
                "♪", coverRect.centerX(),
                coverRect.centerY() - (notePaint.descent() + notePaint.ascent()) / 2f,
                notePaint,
            )
        }

        var textY = coverTop + coverSize + 40f * k + 54f * k
        titleLines.forEach { line ->
            overlay.drawText(line, coverLeft, textY, titlePaint)
            textY += 66f * k
        }
        overlay.drawText(
            ellipsize(song.artist, artistPaint, coverSize),
            coverLeft, textY + 2f * k, artistPaint,
        )

        if (showLogo) {
            // the user approved this exact mark («exacto», then «sin
            // fondo»): white disc with waves and little + knocked
            // out, white wordmark at the GitHub spacing, red +.
            // Drawn from the approved transparent asset itself, not
            // re-drawn by hand.
            val logo = runCatching {
                android.graphics.BitmapFactory.decodeResource(
                    context.resources, R.drawable.logo_bitchord_plus,
                )
            }.getOrNull()
            if (logo != null) {
                // Fork v12.3.1: «muchisimo mas pequeño» (was 620).
                val logoWidth = 240f * k
                val logoHeight = logoWidth * logo.height / logo.width
                val logoLeft = (width - logoWidth) / 2f
                val logoTop = cardRect.bottom + 44f * k
                overlay.drawBitmap(
                    logo, null,
                    RectF(logoLeft, logoTop, logoLeft + logoWidth, logoTop + logoHeight),
                    paint,
                )
                logo.recycle()
            }
        }
        canvas.drawBitmap(overlayBitmap, 0f, 0f, paint)
        StoryRender(bitmap, overlayBitmap, clipUrls)
    }
}

/** Greedy word wrap, the last line ellipsised rather than overflowing. */
private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return listOf("")
    val lines = mutableListOf<String>()
    var current = ""
    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
            current = candidate
        } else {
            lines += current
            current = word
            if (lines.size == maxLines) break
        }
    }
    if (lines.size < maxLines && current.isNotEmpty()) lines += current
    if (lines.size == maxLines) {
        val joined = lines.joinToString(" ")
        if (joined.length < text.trim().length) {
            lines[maxLines - 1] = ellipsize(lines[maxLines - 1] + "…", paint, maxWidth)
        }
    }
    return lines.map { ellipsize(it, paint, maxWidth) }
}

private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var cut = text
    while (cut.isNotEmpty() && paint.measureText("$cut…") > maxWidth) {
        cut = cut.dropLast(1)
    }
    return cut.trimEnd() + "…"
}

/**
 * The cover blurred full-bleed, the lyrics share's backdrop: centre-cropped
 * to the frame, shrunk to a thumbnail and drawn back up with filtering, so
 * the sleeve melts into its own colours with no hard detail left to fight
 * the card. False when there is no cover to melt.
 */
private fun drawBlurredCover(
    canvas: Canvas,
    cover: Bitmap?,
    width: Int,
    height: Int,
    paint: Paint,
): Boolean {
    cover ?: return false
    return runCatching {
        val aspect = width.toFloat() / height
        val cropW = min(cover.width, (cover.height * aspect).roundToInt()).coerceAtLeast(1)
        val cropH = min(cover.height, (cropW / aspect).roundToInt()).coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(
            cover,
            (cover.width - cropW) / 2,
            (cover.height - cropH) / 2,
            cropW,
            cropH,
        )
        // Dani, on vc91's 36×64 melt: «que sea mas difuminado, se ve
        // pixelado el fondo». Shrinking alone is not a blur: each of
        // those 36×64 pixels came back up as a visible ~30 px block.
        // So the crop comes down only to 108×192 and is then blurred
        // for real — three wide box passes, a Gaussian in all but
        // name — before it is drawn back up. The source the upscale
        // reads is already smooth, so no block grid survives, and
        // the sleeve's shapes melt further than vc91's did.
        val shrunk = Bitmap.createScaledBitmap(cropped, 108, 192, true)
        // Radius 16, not 28: still a real blur (no pixel blocks),
        // but the sleeve's shapes stay hinted instead of melting
        // into a plain gradient.
        val melted = boxBlurred(shrunk, radius = 16, passes = 3)
        if (shrunk !== cropped && shrunk !== melted) shrunk.recycle()
        canvas.drawBitmap(
            melted, null,
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            paint,
        )
        if (melted !== cropped) melted.recycle()
        if (cropped !== cover) cropped.recycle()
        true
    }.getOrDefault(false)
}

/**
 * [source] blurred by [passes] separable box passes of [radius] px,
 * edges clamped. Three box passes read as a Gaussian, and at
 * thumbnail size the naive window costs nothing worth measuring.
 * Returns [source] itself only if the pixels cannot be read.
 */
private fun boxBlurred(source: Bitmap, radius: Int, passes: Int): Bitmap {
    val w = source.width
    val h = source.height
    if (w <= 1 || h <= 1 || radius <= 0 || passes <= 0) return source
    val pixels = IntArray(w * h)
    val scratch = IntArray(w * h)
    return runCatching {
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        repeat(passes) {
            // Horizontal: pixels -> scratch.
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var r = 0; var g = 0; var b = 0
                    for (k in -radius..radius) {
                        val px = pixels[row + (x + k).coerceIn(0, w - 1)]
                        r += AndroidColor.red(px)
                        g += AndroidColor.green(px)
                        b += AndroidColor.blue(px)
                    }
                    val n = radius * 2 + 1
                    scratch[row + x] = AndroidColor.rgb(r / n, g / n, b / n)
                }
            }
            // Vertical: scratch -> pixels.
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var r = 0; var g = 0; var b = 0
                    for (k in -radius..radius) {
                        val px = scratch[(y + k).coerceIn(0, h - 1) * w + x]
                        r += AndroidColor.red(px)
                        g += AndroidColor.green(px)
                        b += AndroidColor.blue(px)
                    }
                    val n = radius * 2 + 1
                    pixels[y * w + x] = AndroidColor.rgb(r / n, g / n, b / n)
                }
            }
        }
        Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }.getOrDefault(source)
}

/** Top and bottom colours of the cover, darkened enough to sit behind a card. */
private fun coverGradientColours(cover: Bitmap?): Pair<Int, Int> {
    if (cover == null) {
        return AndroidColor.rgb(58, 58, 64) to AndroidColor.rgb(18, 18, 22)
    }
    val small = runCatching { Bitmap.createScaledBitmap(cover, 8, 8, true) }.getOrNull()
        ?: return AndroidColor.rgb(58, 58, 64) to AndroidColor.rgb(18, 18, 22)
    fun rowColour(row: Int): Int {
        var r = 0; var g = 0; var b = 0
        for (x in 0 until 8) {
            val px = small.getPixel(x, row)
            r += AndroidColor.red(px); g += AndroidColor.green(px); b += AndroidColor.blue(px)
        }
        // Deepen: a gradient at sleeve brightness fights the white card.
        fun deepen(v: Int) = (v / 8 * 0.72f).roundToInt().coerceIn(0, 255)
        return AndroidColor.rgb(deepen(r), deepen(g), deepen(b))
    }
    return rowColour(1) to rowColour(6)
}
