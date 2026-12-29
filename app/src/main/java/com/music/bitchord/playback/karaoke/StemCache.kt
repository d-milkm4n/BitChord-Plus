package com.music.bitchord.playback.karaoke

import android.content.Context
import android.util.Log
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Fork v7: reconstructed stem windows kept on disk, so a song the user has already
 * karaoked once does not make him wait for the separator again.
 *
 * One directory per song under the app cache (Android may clear it under
 * storage pressure, and Settings offers a manual clear), one file per window.
 * The key names the song, the exact rendition the stems were separated from,
 * the duration and the stem model, so stems from another cut or quality are
 * never served against this one. Windows are stored losslessly: per-slot
 * delta coding with the low and high byte planes separated, then Deflate.
 * That keeps the v6 sound bit for bit — ADPCM would be smaller but adds its
 * own noise to stems the user already judged by ear — at roughly half to two
 * thirds of the raw int16 size. Writes are atomic (temp file + rename) and
 * every file carries a CRC of its PCM, so a torn or stale entry is a cache
 * miss, never bad audio. Total size is capped with LRU eviction by song.
 */
class StemCache(context: Context) {

    private val root = File(context.applicationContext.cacheDir, DIR)

    /** Stable directory name for one song rendition; see the class doc. */
    fun keyFor(songId: String, renditionKey: String, durationSeconds: Double, modelName: String): String =
        keyForMaterial(songId, renditionKey, durationSeconds, modelName)

    /** The cached window [index] for [key], or null on any miss or mismatch. */
    fun read(key: String, index: Int, expectedStartSeconds: Double): TrackMasks.Window? {
        val file = windowFile(key, index)
        if (!file.isFile) return null
        return runCatching {
            DataInputStream(file.inputStream().buffered()).use { input ->
                require(input.readInt() == MAGIC)
                require(input.readInt() == FORMAT)
                require(input.readInt() == index)
                val startSeconds = input.readDouble()
                // The stored start is the decoder's real start, which lands on
                // a sync frame near the requested one; anything far from it is
                // a different segmentation and must not be served.
                require(kotlin.math.abs(startSeconds - expectedStartSeconds) < 0.5)
                val pcmSamples = input.readInt()
                require(pcmSamples in 1..StemSeparator.SEGMENT_SAMPLES)
                val crc = input.readLong()
                val packed = input.readBytes()
                val pcm = decode(packed, pcmSamples)
                require(crcOf(pcm) == crc)
                touch(key)
                TrackMasks.Window(startSeconds, pcm = pcm, pcmSamples = pcmSamples)
            }
        }.onFailure {
            Log.w(TAG, "stem cache entry $key/$index unusable, dropping it", it)
            file.delete()
        }.getOrNull()
    }

    /** Fork v9: whether a window file exists, without decompressing it. */
    fun has(key: String, index: Int): Boolean = windowFile(key, index).isFile

    /** Stores one computed window. Called off the inference thread. */
    fun write(key: String, index: Int, window: TrackMasks.Window) {
        val pcm = window.pcm ?: return
        runCatching {
            val dir = File(root, key).apply { mkdirs() }
            val tmp = File(dir, "w$index.tmp")
            DataOutputStream(tmp.outputStream().buffered()).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(FORMAT)
                out.writeInt(index)
                out.writeDouble(window.startSeconds)
                out.writeInt(window.pcmSamples)
                out.writeLong(crcOf(pcm))
                out.write(encode(pcm, window.pcmSamples))
            }
            val target = windowFile(key, index)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            touch(key)
        }.onFailure { Log.w(TAG, "stem cache write $key/$index failed", it) }
    }

    /** Evicts least-recently-used songs until the cache fits its cap. */
    @Synchronized
    fun prune(keepKey: String? = null) {
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return
        var total = dirs.sumOf { dirSize(it) }
        if (total <= MAX_BYTES) return
        val byAge = dirs.sortedBy { File(it, TOUCH).lastModified() }
        for (dir in byAge) {
            if (total <= MAX_BYTES) break
            if (dir.name == keepKey) continue
            val size = dirSize(dir)
            if (dir.deleteRecursively()) total -= size
        }
    }

    fun totalBytes(): Long =
        root.listFiles()?.filter { it.isDirectory }?.sumOf { dirSize(it) } ?: 0L

    fun songCount(): Int = root.listFiles()?.count { it.isDirectory } ?: 0

    fun clear() {
        root.deleteRecursively()
    }

    private fun windowFile(key: String, index: Int) = File(File(root, key), "w$index.bin")

    private fun touch(key: String) {
        runCatching {
            val marker = File(File(root, key).apply { mkdirs() }, TOUCH)
            if (!marker.exists()) marker.createNewFile()
            marker.setLastModified(System.currentTimeMillis())
        }
    }

    private fun dirSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    companion object {
        private const val TAG = "StemCache"
        private const val DIR = "karaoke-stems"
        private const val TOUCH = ".touch"
        private const val MAGIC = 0x42534331 // "BSC1"
        const val FORMAT = 1

        /** ~10 songs at the measured packed size; see informe-v7.md. */
        const val MAX_BYTES = 500L * 1024 * 1024

        internal fun keyForMaterial(
            songId: String,
            renditionKey: String,
            durationSeconds: Double,
            modelName: String,
        ): String {
            val material = "v$FORMAT|$songId|$renditionKey|${"%.1f".format(durationSeconds)}|$modelName"
            return MessageDigest.getInstance("SHA-256")
                .digest(material.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(32)
        }

        private fun crcOf(pcm: ShortArray): Long {
            val crc = CRC32()
            val bytes = ByteArray(8192)
            var at = 0
            while (at < pcm.size) {
                val take = minOf(bytes.size / 2, pcm.size - at)
                for (i in 0 until take) {
                    val v = pcm[at + i].toInt()
                    bytes[i * 2] = v.toByte()
                    bytes[i * 2 + 1] = (v shr 8).toByte()
                }
                crc.update(bytes, 0, take * 2)
                at += take
            }
            return crc.value
        }

        /**
         * Lossless packing: delta per [stem][channel] slot (mod 2^16, which
         * reconstructs exactly), low bytes plane then high bytes plane, Deflate
         * at the fastest level — the writer runs beside inference and must not
         * steal its CPU for a few percent of size.
         */
        internal fun encode(pcm: ShortArray, samples: Int): ByteArray {
            val stride = StemPcm.STRIDE
            val count = samples * stride
            val planes = ByteArray(count * 2)
            val previous = IntArray(stride)
            for (i in 0 until samples) {
                for (slot in 0 until stride) {
                    val at = i * stride + slot
                    val value = pcm[at].toInt()
                    val delta = value - previous[slot]
                    previous[slot] = value
                    planes[at] = delta.toByte()
                    planes[count + at] = (delta shr 8).toByte()
                }
            }
            val deflater = Deflater(Deflater.BEST_SPEED)
            deflater.setInput(planes)
            deflater.finish()
            val out = ByteArrayOutputStream(planes.size / 2)
            val chunk = ByteArray(64 * 1024)
            while (!deflater.finished()) {
                val n = deflater.deflate(chunk)
                if (n > 0) out.write(chunk, 0, n)
            }
            deflater.end()
            return out.toByteArray()
        }

        internal fun decode(packed: ByteArray, samples: Int): ShortArray {
            val stride = StemPcm.STRIDE
            val count = samples * stride
            val planes = ByteArray(count * 2)
            val inflater = Inflater()
            inflater.setInput(packed)
            var filled = 0
            while (filled < planes.size) {
                val n = inflater.inflate(planes, filled, planes.size - filled)
                require(n > 0) { "truncated stem cache entry" }
                filled += n
            }
            inflater.end()
            val pcm = ShortArray(count)
            val previous = IntArray(stride)
            for (i in 0 until samples) {
                for (slot in 0 until stride) {
                    val at = i * stride + slot
                    val delta = (planes[at].toInt() and 0xFF) or (planes[count + at].toInt() shl 8)
                    val value = (previous[slot] + delta).toShort().toInt()
                    previous[slot] = value
                    pcm[at] = value.toShort()
                }
            }
            return pcm
        }
    }
}
