package com.music.bitchord.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Fork v11: Explore artist cut-outs, made on the device.
 *
 * No artist photo ships in the repo or APK. For each category artist
 * the app asks Apple's public iTunes search for the artist page, reads
 * its og:image (the official mzstatic portrait, the same source Top
 * Picks uses), downloads it here on the fork's phone, removes the
 * background, and caches the cut-out PNG in the app cache. Explore
 * then only draws cached bitmaps — no work while scrolling.
 *
 * Background removal is an edge flood-fill, not ML Kit: artist
 * portraits sit on a near-solid studio background, so flooding in from
 * the borders with a colour tolerance, then eroding the mask by two
 * pixels and feathering, gives a clean edge with no halo — and adds
 * zero megabytes to the APK and no model download. If the background
 * is not floodable (busy photo), the cut-out is refused and the card
 * stays solid colour with its label.
 */
object ExploreCutouts {

    private val memory = HashMap<String, ImageBitmap?>()
    private val mutex = Mutex()

    suspend fun cutout(context: Context, artist: String): ImageBitmap? =
        mutex.withLock {
            memory[artist]?.let { return it }
            val bitmap = withContext(Dispatchers.IO) {
                runCatching { load(context.applicationContext, artist) }.getOrNull()
            }
            if (bitmap != null) memory[artist] = bitmap
            bitmap
        }

    private val photoMemory = HashMap<String, ImageBitmap?>()

    /** Square full-colour artist photo for the Spotify Explore style. */
    suspend fun photo(context: Context, artist: String): ImageBitmap? {
            // Fork v12.5.2: loads run in parallel. The old global
            // mutex serialised 27 artists behind each other, so half
            // the genre cards sat empty for minutes (the fork's capture).
            synchronized(photoMemory) { photoMemory[artist] }?.let { return it }
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "explore-photos-v2").apply { mkdirs() }
                    val safe = artist.lowercase().replace(Regex("[^a-z0-9]+"), "-")
                    val file = File(dir, "$safe.jpg")
                    if (file.exists()) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else {
                        val photoUrl = artistPhotoUrl(artist) ?: return@runCatching null
                        val sized = photoUrl.replace(Regex("/\\d+x\\d+[^/]*$"), "/600x600bb.jpg")
                        val bytes = get(sized) ?: get(photoUrl) ?: return@runCatching null
                        runCatching { file.writeBytes(bytes) }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                }.getOrNull()
            }
            if (bitmap != null) synchronized(photoMemory) { photoMemory[artist] = bitmap }
            return bitmap
        }

    private fun cacheFile(context: Context, artist: String): File {
        val dir = File(context.cacheDir, "explore-cutouts-v3").apply { mkdirs() }
        val safe = artist.lowercase().replace(Regex("[^a-z0-9]+"), "-")
        return File(dir, "$safe.png")
    }

    private fun load(context: Context, artist: String): ImageBitmap? {
        val file = cacheFile(context, artist)
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { return it.asImageBitmap() }
        }
        val photoUrl = artistPhotoUrl(artist) ?: return null
        val sized = photoUrl.replace(Regex("/\\d+x\\d+[^/]*$"), "/900x900bb.jpg")
        val bytes = get(sized) ?: get(photoUrl) ?: return null
        val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val cut = removeBackground(source) ?: return null
        runCatching {
            file.outputStream().use { cut.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return cut.asImageBitmap()
    }

    /** iTunes search (exact name) -> artist page og:image. */
    private fun artistPhotoUrl(artist: String): String? {
        val query = URLEncoder.encode(artist, "UTF-8")
        val body = getText(
            "https://itunes.apple.com/search?term=$query&entity=musicArtist&limit=5",
        ) ?: return null
        val results = JSONObject(body).optJSONArray("results") ?: return null
        fun key(name: String) = name.lowercase().filter { it.isLetterOrDigit() }
        var page: String? = null
        var firstPage: String? = null
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val link = item.optString("artistLinkUrl").substringBefore('?')
            if (firstPage.isNullOrBlank() && link.isNotBlank()) firstPage = link
            if (key(item.optString("artistName")) == key(artist)) {
                page = link
                break
            }
        }
        // No exact page (Jung Kook, G.E.M. 邓紫棋…): the top hit for a
        // distinctive name is the artist; an empty card is worse.
        if (page.isNullOrBlank()) page = firstPage
        if (page.isNullOrBlank()) return null
        val head = getText(page, limit = 96 * 1024) ?: return null
        val match = Regex("""property="og:image"\s+content="([^"]+)"""").find(head)
            ?: return null
        val url = match.groupValues[1]
        val bucket = url.substringAfter("mzstatic.com/image/thumb/", "").substringBefore('/')
        return url.takeIf {
            bucket.startsWith("Features") || bucket.startsWith("AMCArtistImages") ||
                bucket.startsWith("Music") || bucket.contains("Artist")
        }
    }

    private fun getText(url: String, limit: Int = 512 * 1024): String? =
        get(url, limit)?.toString(Charsets.UTF_8)

    private fun get(url: String, limit: Int = 4 * 1024 * 1024): ByteArray? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/141.0 Safari/537.36",
            )
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { it.readNBytes(limit) }
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Flood-fill the background from the borders. Refuses (null) when
     * the flood eats too much or too little — a busy photo stays a
     * solid card rather than a dirty cut-out.
     */
    private fun removeBackground(source: Bitmap): Bitmap? {
        val width = source.width
        val height = source.height
        if (width < 80 || height < 80) return null
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        // Background reference: the corners' average colour.
        val corners = listOf(0, width - 1, (height - 1) * width, height * width - 1)
        val bgR = corners.sumOf { (pixels[it] shr 16) and 0xFF } / 4
        val bgG = corners.sumOf { (pixels[it] shr 8) and 0xFF } / 4
        val bgB = corners.sumOf { pixels[it] and 0xFF } / 4

        fun isBackground(pixel: Int): Boolean {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            // Fork v11.1: tighter tolerance. At 110 the flood ate into
            // light clothing/skin near the background colour (the fork's
            // Africana card: orange blocks through Wizkid).
            return abs(r - bgR) + abs(g - bgG) + abs(b - bgB) < 64
        }

        val background = BooleanArray(width * height)
        val stack = ArrayDeque<Int>()
        for (x in 0 until width) {
            stack.addLast(x)
            stack.addLast((height - 1) * width + x)
        }
        for (y in 0 until height) {
            stack.addLast(y * width)
            stack.addLast(y * width + width - 1)
        }
        while (stack.isNotEmpty()) {
            val index = stack.removeLast()
            if (background[index] || !isBackground(pixels[index])) continue
            background[index] = true
            val x = index % width
            val y = index / width
            if (x > 0) stack.addLast(index - 1)
            if (x < width - 1) stack.addLast(index + 1)
            if (y > 0) stack.addLast(index - width)
            if (y < height - 1) stack.addLast(index + width)
        }
        val backgroundShare = background.count { it }.toFloat() / background.size
        if (backgroundShare < 0.08f || backgroundShare > 0.92f) return null

        // Erode by two pixels (kills the halo), then feather one pixel.
        var mask = background
        repeat(2) {
            val eroded = mask.copyOf()
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val index = y * width + x
                    if (!mask[index] && (
                            (x > 0 && mask[index - 1]) ||
                                (x < width - 1 && mask[index + 1]) ||
                                (y > 0 && mask[index - width]) ||
                                (y < height - 1 && mask[index + width])
                            )
                    ) {
                        eroded[index] = true
                    }
                }
            }
            mask = eroded
        }
        val out = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val index = y * width + x
                out[index] = when {
                    mask[index] -> 0
                    (x > 0 && mask[index - 1]) || (x < width - 1 && mask[index + 1]) ||
                        (y > 0 && mask[index - width]) || (y < height - 1 && mask[index + width]) ->
                        (pixels[index] and 0x00FFFFFF) or (0x99 shl 24)
                    else -> pixels[index] or (0xFF shl 24)
                }
            }
        }
        // Crop to the subject so the card frames the artist, not the studio.
        var minX = width
        var maxX = 0
        var minY = height
        var maxY = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (!mask[y * width + x]) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX <= minX || maxY <= minY) return null
        val full = Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
        return Bitmap.createBitmap(full, minX, minY, maxX - minX + 1, maxY - minY + 1)
    }
}
