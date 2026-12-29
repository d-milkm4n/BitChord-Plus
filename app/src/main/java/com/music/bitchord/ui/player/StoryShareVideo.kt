package com.music.bitchord.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.Http
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request

/**
 * Fork v12.3.1 : «si se activa la opcion de canvas de spotify, que
 * deberia ser la predeterminada se ha de exportar como video, sino en
 * instagram se ve un fotograma parado».
 *
 * The story as an MP4: the song's canvas clip moving full-bleed at
 * 1080×1920, the story overlay (dim, white card, small mark) laid over
 * every frame — the same overlay the preview picture is composed from,
 * so what the user sees is what moves. Silent: a story gets its music from
 * Instagram's own sticker, and the canvas carries no audio worth having.
 *
 * The clip loops until the story runs at least [MIN_LENGTH_MS], so a
 * three-second canvas does not flash past; one loop already longer than
 * that plays once. Returns null when nothing could be exported, and the
 * sheet falls back to the still picture.
 *
 * Fork v12.3.4 (fork, probando la 12.3.3): «se cierra la app cuando doy
 * compartir cancion con canvas/portada animada». Two things were wrong.
 * The clip went to Transformer as a remote URL, and Apple's animated
 * artwork is an HLS playlist, which Transformer cannot transcode — the
 * failure surfaced as a throw out of `start()` (or the composition
 * build), and nothing in the share path caught it, so the uncaught
 * exception in the sheet's coroutine took the whole app down. Now the
 * clip is downloaded first — Spotify's plain MP4 as-is, Apple's HLS
 * joined init + segments into one local fragmented MP4, the same trick
 * the widget uses for its frames — and Transformer only ever sees a
 * local file. And nothing here throws any more: every failure returns
 * null and the sheet shares the still picture instead of dying.
 *
 * Fork v12.3.5 (fork, probando la 12.3.4): «las portadas animadas de
 * apple music no se ven en insta. se ven asi» — the card on a plain
 * dark background, i.e. the still-picture fallback: the Apple export
 * was failing (or timing out) and nothing said so. The variant picked
 * was the widest one up to 1080 whatever its codec — Apple's master
 * playlists carry HEVC and Dolby Vision renditions alongside AVC, and
 * a rendition the Pixel will not decode, or a 1080-wide half-minute
 * clip transcoding past the timeout, both end in the same silent
 * fallback. Now variants are tried in a safer order (AVC first, no
 * wider than 720 — the background sits dimmed behind the card and
 * Instagram re-encodes it anyway, exactly as Spotify's own 720-wide
 * canvas does), each failure moves on to the next variant and then
 * the next clip the sheet hands over, the clip is trimmed to a
 * story's worth of seconds before transcoding, and an export that
 * comes out black is treated as the failure it is instead of being
 * shared.
 *
 * Fork v12.3.6 (fork, probando la 12.3.5): «compartir en instagram
 * con portada de apple music animada sigue dando el mismo
 * resultado». It did, and now the reason is known for certain,
 * from Apple's own playlist: a rendition is ONE MP4 file served
 * by byte ranges — `#EXT-X-MAP:URI="….mp4",BYTERANGE="896@0"`,
 * then every segment a `#EXT-X-BYTERANGE` slice of that same
 * file — and [downloadHls] refused byte-ranged playlists outright,
 * so every Apple rendition failed before a byte was downloaded
 * and the still picture shared instead, every time. Byte ranges
 * are downloaded now: when init and segments are slices of one
 * file (Apple's shape) that file is fetched whole, exactly the
 * init + segments joined; otherwise each range is fetched with a
 * Range request and appended in order.
 */
@androidx.annotation.OptIn(UnstableApi::class)
internal suspend fun exportStoryVideo(
    context: Context,
    clipUrls: List<String>,
    overlay: Bitmap,
    onProgress: ((Int) -> Unit)? = null,
): File? {
    val folder = File(context.cacheDir, SHARE_FOLDER).apply { mkdirs() }
    val out = File(folder, VIDEO_FILE_NAME)
    for (url in clipUrls) {
        val exported = try {
            exportOne(context, url, overlay, out, onProgress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "story video export failed for $url", e)
            false
        }
        if (exported && out.length() > 0L && usableVideo(out)) return out
    }
    return null
}

@androidx.annotation.OptIn(UnstableApi::class)
private suspend fun exportOne(
    context: Context,
    url: String,
    overlay: Bitmap,
    out: File,
    onProgress: ((Int) -> Unit)?,
): Boolean {
    // One attempt per rendition: a plain MP4 (Spotify) has just the
    // one; Apple's HLS master offers several, and the first that
    // will not download or transcode must not sink the whole share
    // (fork, v12.3.4: Apple artwork arrived in Instagram as the
    // still picture).
    val attempts: List<suspend () -> File?> =
        if (url.contains(".m3u8", ignoreCase = true)) {
            hlsVariantUrls(url).take(MAX_VARIANT_ATTEMPTS).map { variant ->
                suspend { localizeHlsVariant(context, variant) }
            }
        } else {
            listOf(suspend { localizeClip(context, url) })
        }
    for (attempt in attempts) {
        val source = attempt() ?: continue
        try {
            if (transformClip(context, source, overlay, out, onProgress)) return true
        } finally {
            runCatching { source.delete() }
        }
    }
    return false
}

/** One local clip through Transformer, trimmed and looped to a story. */
@androidx.annotation.OptIn(UnstableApi::class)
private suspend fun transformClip(
    context: Context,
    source: File,
    overlay: Bitmap,
    out: File,
    onProgress: ((Int) -> Unit)?,
): Boolean {
    val lengthMs = probeLengthMs(source)
    // A story's worth and no more: Apple's artwork can run half a
    // minute, and transcoding all of it at 1080×1920 is how the
    // export used to die against its own timeout.
    val effectiveMs = lengthMs?.takeIf { it > 0 }?.coerceAtMost(MAX_LENGTH_MS)
    val repeats = if (effectiveMs != null) {
        ceil(MIN_LENGTH_MS / effectiveMs.toDouble()).toInt().coerceIn(1, MAX_REPEATS)
    } else {
        1
    }
    val mediaItem = MediaItem.Builder()
        .setUri(Uri.fromFile(source))
        .apply {
            if (lengthMs != null && lengthMs > MAX_LENGTH_MS) {
                setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setEndPositionMs(MAX_LENGTH_MS)
                        .build(),
                )
            }
        }
        .build()
    val item = EditedMediaItem.Builder(mediaItem)
        .setFrameRate(FRAME_RATE)
        .setRemoveAudio(true)
        .setEffects(
            Effects(
                emptyList(),
                listOf(
                    Presentation.createForWidthAndHeight(
                        WIDTH, HEIGHT, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP,
                    ),
                ),
            ),
        )
        .build()
    val sequence = EditedMediaItemSequence.Builder(List(repeats) { item }).build()
    val composition = Composition.Builder(listOf(sequence))
        .setEffects(Effects(emptyList(), listOf(OverlayEffect(listOf(StaticOverlay(overlay))))))
        .build()
    // A wedged export must not leave Compartir spinning forever:
    // past the timeout the next rendition (or the picture) takes over.
    return withTimeoutOrNull(EXPORT_TIMEOUT_MS) {
        transform(context, composition, out, onProgress)
    } ?: false
}

/**
 * The clip as a local file Transformer can actually read. Spotify
 * Canvas is a plain MP4 and downloads as-is. Null when the clip
 * cannot be fetched whole — the caller then tries the next URL, and
 * finally the still picture.
 */
private suspend fun localizeClip(context: Context, url: String): File? =
    withContext(Dispatchers.IO) {
        try {
            val folder = File(context.cacheDir, SHARE_FOLDER).apply { mkdirs() }
            val file = File(folder, SOURCE_FILE_NAME)
            val ok = downloadTo(url, file, append = false)
            file.takeIf { ok && it.length() > 0L }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "story clip download failed for $url", e)
            null
        }
    }

/**
 * One HLS variant as a local fragmented MP4: its init segment and
 * media segments joined in order (what the widget already does for
 * its frames, here with every segment). Null when the variant cannot
 * be fetched whole — the caller then tries the next variant.
 */
private suspend fun localizeHlsVariant(context: Context, variantUrl: String): File? =
    withContext(Dispatchers.IO) {
        try {
            val folder = File(context.cacheDir, SHARE_FOLDER).apply { mkdirs() }
            val file = File(folder, SOURCE_FILE_NAME)
            file.takeIf { downloadHls(variantUrl, file) && it.length() > 0L }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "story clip download failed for $variantUrl", e)
            null
        }
    }

/** Streams [url] into [file], refusing anything past the size cap. */
private fun downloadTo(url: String, file: File, append: Boolean): Boolean {
    Http.client.newCall(Request.Builder().url(url).build()).execute().use { response ->
        if (!response.isSuccessful) return false
        val body = response.body ?: return false
        if (!append && body.contentLength() > MAX_CLIP_BYTES) return false
        FileOutputStream(file, append).use { sink ->
            val input = body.byteStream()
            val buffer = ByteArray(64 * 1024)
            var total = if (append) file.length() else 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_CLIP_BYTES) return false
                sink.write(buffer, 0, read)
            }
        }
        return true
    }
}

private fun fetchText(url: String): String? = runCatching {
    Http.client.newCall(Request.Builder().url(url).build()).execute().use { response ->
        if (!response.isSuccessful) null else response.body?.string()
    }
}.getOrNull()

/**
 * The HLS master's variants, best first for a story export; a plain
 * media playlist is its own only variant. Fetched on IO — the caller
 * is the share coroutine.
 */
private suspend fun hlsVariantUrls(playlistUrl: String): List<String> =
    withContext(Dispatchers.IO) {
        val text = fetchText(playlistUrl) ?: return@withContext emptyList()
        if (!text.contains("#EXT-X-STREAM-INF")) {
            listOf(playlistUrl)
        } else {
            orderedVariants(text).map { resolveUrl(playlistUrl, it) }
        }
    }

/**
 * An unencrypted fMP4 HLS media playlist joined into [file]: init
 * segment + every media segment in order. Encrypted playlists are
 * refused rather than joined wrong.
 *
 * Byte ranges are Apple's shape and must not be refused (fork,
 * v12.3.5: Apple artwork still reached Instagram as the still
 * picture): the rendition is one MP4 whose first bytes are the
 * init segment (`#EXT-X-MAP:URI="….mp4",BYTERANGE="896@0"`) and
 * whose media segments are further `#EXT-X-BYTERANGE` slices of
 * the same file. When every slice names that one file, fetching
 * it whole is exactly init + segments joined; any other
 * byte-ranged playlist is fetched slice by slice with Range
 * requests, appended in playlist order.
 */
private fun downloadHls(playlistUrl: String, file: File): Boolean {
    val url = playlistUrl
    val text = fetchText(url) ?: return false
    if (!text.startsWith("#EXTM3U")) return false
    val encrypted = text.lines().any { line ->
        line.startsWith("#EXT-X-KEY") && !line.contains("METHOD=NONE")
    }
    if (encrypted) return false

    // Init first, then each segment with the byte range (if any)
    // declared for it: #EXT-X-BYTERANGE applies to the segment URI
    // on the next non-tag line, and a range without an offset
    // continues where the previous slice of that URI ended.
    data class Slice(val uri: String, val offset: Long?, val length: Long?)
    val slices = mutableListOf<Slice>()
    var pendingRange: Pair<Long, Long?>? = null // length to offset
    val nextOffsetByUri = mutableMapOf<String, Long>()
    fun addSlice(uri: String, range: Pair<Long, Long?>?) {
        if (range == null) {
            slices += Slice(uri, null, null)
        } else {
            val offset = range.second ?: nextOffsetByUri[uri] ?: 0L
            slices += Slice(uri, offset, range.first)
            nextOffsetByUri[uri] = offset + range.first
        }
    }
    for (raw in text.lines()) {
        val line = raw.trim()
        when {
            line.startsWith("#EXT-X-MAP:") -> {
                val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                    ?: return false
                val range = Regex("BYTERANGE=\"(\\d+)(?:@(\\d+))?\"").find(line)
                    ?.let { it.groupValues[1].toLong() to it.groupValues[2].toLongOrNull() }
                addSlice(resolveUrl(url, uri), range)
            }
            line.startsWith("#EXT-X-BYTERANGE:") -> {
                val match = Regex("#EXT-X-BYTERANGE:(\\d+)(?:@(\\d+))?").find(line)
                    ?: return false
                pendingRange =
                    match.groupValues[1].toLong() to match.groupValues[2].toLongOrNull()
            }
            line.isNotEmpty() && !line.startsWith("#") -> {
                addSlice(resolveUrl(url, line), pendingRange)
                pendingRange = null
            }
        }
    }
    if (slices.isEmpty() || slices.size > MAX_SEGMENTS + 1) return false
    runCatching { file.delete() }

    // Apple's shape: every slice of one file — the whole file is
    // the joined clip, one request instead of a dozen ranges.
    val onlyUri = slices.map { it.uri }.distinct().singleOrNull()
    if (onlyUri != null && slices.any { it.offset != null }) {
        return downloadTo(onlyUri, file, append = false) && file.length() > 0L
    }
    for (slice in slices) {
        val ok = if (slice.offset != null && slice.length != null) {
            downloadRangeTo(slice.uri, file, slice.offset, slice.length)
        } else {
            downloadTo(slice.uri, file, append = true)
        }
        if (!ok) return false
    }
    return file.length() > 0L
}

/**
 * One byte range of [url] appended to [file]. A server that
 * answers 200 instead of 206 ignored the Range header and sent
 * the whole file; appending that would corrupt the join, so it
 * only counts when the range asked for starts at zero and covers
 * everything it sent.
 */
private fun downloadRangeTo(url: String, file: File, offset: Long, length: Long): Boolean {
    val request = Request.Builder().url(url)
        .header("Range", "bytes=$offset-${offset + length - 1}")
        .build()
    Http.client.newCall(request).execute().use { response ->
        if (response.code != 206 && !(response.isSuccessful && offset == 0L)) {
            return false
        }
        val body = response.body ?: return false
        FileOutputStream(file, true).use { sink ->
            val input = body.byteStream()
            val buffer = ByteArray(64 * 1024)
            var remaining = length
            var total = file.length()
            while (remaining > 0L) {
                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (read < 0) break
                total += read
                if (total > MAX_CLIP_BYTES) return false
                sink.write(buffer, 0, read)
                remaining -= read
            }
            return remaining == 0L
        }
    }
}

/**
 * The master's variants in the order a story export should try them.
 *
 * Codec first: Apple's playlists carry HEVC and Dolby Vision
 * renditions next to AVC, and the widest of them — what this used to
 * pick, codec unseen — is exactly the one a phone may refuse to
 * decode, which is how the fork's Apple artwork reached Instagram as a
 * still picture (v12.3.4). AVC is what every decoder here speaks;
 * Dolby Vision goes last, not never.
 *
 * Width next, capped at [MAX_VARIANT_WIDTH]: the clip plays dimmed
 * behind the card and Instagram re-encodes the story anyway, so a
 * 720-wide rendition (Spotify Canvas's own size) is plenty, and it
 * downloads and transcodes in a fraction of the 1080-wide one's time.
 * Wider renditions stay in the list, narrowest first, as the
 * fallback when nothing smaller exists.
 */
private fun orderedVariants(master: String): List<String> {
    val lines = master.lines()
    data class Variant(val url: String, val width: Int, val bandwidth: Long, val codecRank: Int)
    val variants = mutableListOf<Variant>()
    for (i in lines.indices) {
        val line = lines[i]
        if (!line.startsWith("#EXT-X-STREAM-INF")) continue
        val url = lines.getOrNull(i + 1)?.trim()
            ?.takeIf { it.isNotEmpty() && !it.startsWith("#") } ?: continue
        val width = Regex("RESOLUTION=(\\d+)x\\d+").find(line)
            ?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val bandwidth = Regex("BANDWIDTH=(\\d+)").find(line)
            ?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val codecs = Regex("CODECS=\"([^\"]+)\"").find(line)
            ?.groupValues?.get(1)?.lowercase().orEmpty()
        val codecRank = when {
            "avc1" in codecs -> 0
            "hvc1" in codecs || "hev1" in codecs -> 1
            "dvh1" in codecs || "dvhe" in codecs -> 3
            else -> 2
        }
        variants += Variant(url, width, bandwidth, codecRank)
    }
    fun widthPenalty(width: Int): Int = when {
        width in 1..MAX_VARIANT_WIDTH -> MAX_VARIANT_WIDTH - width
        width > MAX_VARIANT_WIDTH -> 10_000 + (width - MAX_VARIANT_WIDTH)
        else -> 5_000
    }
    return variants
        .sortedWith(
            compareBy<Variant> { it.codecRank }
                .thenBy { widthPenalty(it.width) }
                .thenByDescending { it.bandwidth },
        )
        .map { it.url }
        .distinct()
}

private fun resolveUrl(base: String, ref: String): String =
    runCatching { URI(base).resolve(ref).toString() }.getOrDefault(ref)

/** The card over every frame, drawn once — it does not move, the canvas does. */
@androidx.annotation.OptIn(UnstableApi::class)
private class StaticOverlay(private val bitmap: Bitmap) : BitmapOverlay() {
    override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap
}

/** The clip's length, so the loop count can reach a story's worth of seconds. */
private suspend fun probeLengthMs(file: File): Long? = withContext(Dispatchers.IO) {
    runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()
}

/**
 * Whether an export is a story worth sharing: it has a duration and
 * its background is not black. A rendition the decoder half-accepted
 * can transcode into black frames under a perfectly drawn card —
 * shared, that is the fork's «se ven asi» all over again — so the edges
 * of a frame (background only; the card sits in the middle) are
 * sampled, and near-black edges fail the export and move the share
 * on to the next rendition or clip. Deliberately conservative: only
 * an essentially black background is refused, never a merely dark
 * sleeve.
 */
private suspend fun usableVideo(file: File): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION,
            )?.toLongOrNull() ?: return@runCatching false
            if (durationMs <= 0L) return@runCatching false
            val frame = retriever.getFrameAtTime(
                (durationMs / 2).coerceAtMost(500L) * 1_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            ) ?: return@runCatching false
            try {
                var brightest = 0
                for (fx in floatArrayOf(0.04f, 0.5f, 0.96f)) {
                    for (fy in floatArrayOf(0.03f, 0.12f, 0.88f, 0.97f)) {
                        val px = frame.getPixel(
                            (frame.width * fx).toInt().coerceIn(0, frame.width - 1),
                            (frame.height * fy).toInt().coerceIn(0, frame.height - 1),
                        )
                        val luma = maxOf(
                            android.graphics.Color.red(px),
                            android.graphics.Color.green(px),
                            android.graphics.Color.blue(px),
                        )
                        if (luma > brightest) brightest = luma
                    }
                }
                brightest > BLACK_EDGE_LUMA
            } finally {
                frame.recycle()
            }
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrDefault(false)
}

@androidx.annotation.OptIn(UnstableApi::class)
private suspend fun transform(
    context: Context,
    composition: Composition,
    out: File,
    onProgress: ((Int) -> Unit)?,
): Boolean = withContext(Dispatchers.Main) {
    suspendCancellableCoroutine { cont ->
        val progressHolder = ProgressHolder()
        val handler = Handler(Looper.getMainLooper())
        var lastProgress = -1
        var transformerRef: Transformer? = null
        fun finish(ok: Boolean) {
            handler.removeCallbacksAndMessages(null)
            if (cont.isActive) cont.resume(ok)
        }
        val progressRunnable = object : Runnable {
            override fun run() {
                if (!cont.isActive) return
                val tf = transformerRef
                if (tf != null) {
                    val p = runCatching {
                        if (tf.getProgress(progressHolder) ==
                            Transformer.PROGRESS_STATE_AVAILABLE
                        ) {
                            progressHolder.progress
                        } else {
                            -1
                        }
                    }.getOrDefault(-1)
                    if (p >= 0 && p != lastProgress) {
                        lastProgress = p
                        onProgress?.invoke(p)
                    }
                }
                handler.postDelayed(this, 100)
            }
        }
        // Building or starting the Transformer can throw outright
        // (unsupported input, no encoder) instead of reporting through
        // onError — that throw is what closed the app on the user. It is
        // a failed export here, never a crash.
        try {
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setEncoderFactory(
                    DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(
                            VideoEncoderSettings.Builder().setBitrate(VIDEO_BITRATE).build(),
                        )
                        .build(),
                )
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        onProgress?.invoke(100)
                        finish(true)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        Log.w(TAG, "story video export failed", exportException)
                        finish(false)
                    }
                })
                .build()
            transformerRef = transformer
            out.delete()
            transformer.start(composition, out.path)
            handler.post(progressRunnable)
            cont.invokeOnCancellation {
                handler.removeCallbacksAndMessages(null)
                Handler(Looper.getMainLooper()).post { runCatching { transformer.cancel() } }
            }
        } catch (e: Exception) {
            Log.w(TAG, "story video export could not start", e)
            finish(false)
        }
    }
}

private const val SHARE_FOLDER = "shared"
private const val VIDEO_FILE_NAME = "story.mp4"
private const val SOURCE_FILE_NAME = "story-source.mp4"
private const val TAG = "StoryShareVideo"
private const val WIDTH = 1080
private const val HEIGHT = 1920
private const val FRAME_RATE = 30

/** A story's worth: short canvases loop up to at least this. */
private const val MIN_LENGTH_MS = 10_000L
private const val MAX_REPEATS = 5

/** Longer clips are trimmed to this before transcoding. */
private const val MAX_LENGTH_MS = 15_000L

/**
 * Widest HLS rendition worth exporting: the background sits dimmed
 * behind the card, and 720 is Spotify Canvas's own width.
 */
private const val MAX_VARIANT_WIDTH = 720

/** Renditions to try per clip before moving on to the next clip. */
private const val MAX_VARIANT_ATTEMPTS = 4

/** Edge brightness at or below this reads as a black background. */
private const val BLACK_EDGE_LUMA = 10

/** Past this the export is wedged; the picture share takes over. */
private const val EXPORT_TIMEOUT_MS = 120_000L

/** Canvas clips are seconds long; anything near this is not one. */
private const val MAX_CLIP_BYTES = 80L * 1024 * 1024
private const val MAX_SEGMENTS = 200

/** Comfortably past what Instagram re-encodes a 1080p story to. */
private const val VIDEO_BITRATE = 10_000_000
