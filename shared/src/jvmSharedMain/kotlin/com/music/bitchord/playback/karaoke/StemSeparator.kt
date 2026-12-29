package com.music.bitchord.playback.karaoke

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.music.bitchord.playback.smart.AnalysisLog
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Karaoke's stem separator: SCNet (MIT, github.com/starrytong/SCNet), as exported by
 * demixr/scnet-executorch v0.1.2, splitting a 7.8 s segment into drums, bass, other and
 * vocals.
 *
 * The export keeps the STFT and its normalisation outside the model; this does them as the
 * official SCNet does: a rectangular-window, `normalized` STFT of [FFT] every [HOP], centred
 * (reflect-padded), the right edge padded to an odd number of hops, and the whole spectrum
 * shifted and scaled by its mean and standard deviation. The model returns each stem's
 * complex spectrum on the same frames.
 *
 * Fork v6 keeps only the reconstructed stem waveforms ([StemPcm]) from those spectra:
 * the user A/B'd them against power-share masking of the mixture (the upstream recipe, and
 * the fork's sharpened variant) on the same song and the real stems were the only ones
 * that isolated cleanly, so the shares are no longer worked out or stored on this
 * engine. [Stems] survives only as the vocals-only fallback's share grid (see
 * vocalStems), for hardware that cannot run this model at all.
 */
class StemSeparator(
    /** Where the model lives, resolved when a session is first needed. */
    private val modelPath: () -> String,
    /** How many threads a segment may use; a change reopens the session on the next [separate]. */
    private val threads: () -> Int,
) {
    /**
     * Each stem's share of every bin, 0 none of it to 255 all of it, `[stem][channel][bin][frame]`
     * over the segment's real frames.
     */
    class Stems(val values: ByteArray, val frames: Int) {
        fun share(stem: Int, channel: Int, bin: Int, frame: Int): Int =
            values[((stem * CHANNELS + channel) * BINS + bin) * frames + frame].toInt() and 0xFF
    }

    /**
     * The stems of one segment, how long working them out took and on how many threads
     * (for the device check). [pcm] is the reconstructed stem waveforms ([StemPcm],
     * [pcmSamples] long) — since fork v6 the only thing kept from the model's output.
     */
    class Result(
        val pcm: ShortArray,
        val pcmSamples: Int,
        val millis: Long,
        val threads: Int,
    )

    // Fork v7: reused per segment instead of allocating an ~11 MB direct
    // buffer and spectrum arrays every window. separate() runs on one
    // inference thread per instance; the lock keeps that honest.
    private val separateLock = Any()
    private var inputBuffer: ByteBuffer? = null
    private var spectrumArray: FloatArray? = null
    private var paddedArray: FloatArray? = null
    private var fftRe: FloatArray? = null
    private var fftIm: FloatArray? = null

    @Volatile private var session: OrtSession? = null
    @Volatile private var sessionThreads = 0
    private val lock = Any()

    private fun session(threads: Int): OrtSession? {
        session?.takeIf { sessionThreads == threads }?.let { return it }
        synchronized(lock) {
            session?.takeIf { sessionThreads == threads }?.let { return it }
            runCatching { session?.close() }
            session = null
            return runCatching {
                val path = File(modelPath()).absolutePath
                // Same fallback as the Automix trackers, for the same reduced Android runtime.
                runCatching { open(path, threads, OrtSession.SessionOptions.OptLevel.ALL_OPT) }
                    .recoverCatching {
                        AnalysisLog.warn("Stem model failed at ALL_OPT; retrying at BASIC_OPT", it)
                        open(path, threads, OrtSession.SessionOptions.OptLevel.BASIC_OPT)
                    }
                    .getOrThrow()
                    .also {
                        session = it
                        sessionThreads = threads
                    }
            }.onFailure { AnalysisLog.warn("Stem model unavailable", it) }.getOrNull()
        }
    }

    private fun open(path: String, threads: Int, level: OrtSession.SessionOptions.OptLevel): OrtSession {
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(threads)
            // Fork v7: one graph at a time; inter-op parallelism only adds
            // thread wake-ups on the Tensor's little cores.
            setInterOpNumThreads(1)
            setOptimizationLevel(level)
            // Without the arena a segment peaks at ~0.85 GB on a phone rather than ~1.6 GB,
            // for about a sixth more time.
            setCPUArenaAllocator(true)
            setMemoryPatternOptimization(true)
            // Past two threads some land on slower cores (a Snapdragon 888 has one X1, three
            // A78s and four A55s): handing work out in small blocks as threads free up, rather
            // than an equal share each up front, keeps the slowest from holding up the rest.
            // No slower where the cores are all alike (measured on a desktop at four threads).
            if (threads > 2) addConfigEntry("session.dynamic_block_base", "4")
        }
        return OrtEnvironment.getEnvironment().createSession(path, options)
    }

    /**
     * Fork v9: open the session (and size the reused buffers) ahead of the
     * first window. Session opening — model load plus ALL_OPT graph
     * optimisation — used to sit inside the first window's wait, serial
     * with its decode; warming it when lyrics open takes it off the tap.
     * No inference runs and the sound is untouched.
     */
    fun warmUp() {
        synchronized(separateLock) {
            session(threads()) ?: return
            val count = 4 * BINS * FRAMES
            if (inputBuffer == null) {
                inputBuffer = ByteBuffer.allocateDirect(count * Float.SIZE_BYTES)
                    .order(ByteOrder.nativeOrder())
            }
            if (spectrumArray == null) spectrumArray = FloatArray(count)
            if (paddedArray == null) paddedArray = FloatArray(PADDED_SAMPLES + FFT)
        }
    }

    /** Lets the model go, with the memory it holds. The next [separate] opens it again. */
    fun close() {
        synchronized(lock) {
            runCatching { session?.close() }
            session = null
            sessionThreads = 0
        }
    }

    /**
     * The stems of planar stereo at [RATE], at most [SEGMENT_SAMPLES] long (shorter is
     * zero-padded, as at a track's end), or null when the model can't run.
     */
    fun separate(left: FloatArray, right: FloatArray): Result? = synchronized(separateLock) {
        separateLocked(left, right)
    }

    private fun separateLocked(left: FloatArray, right: FloatArray): Result? {
        require(left.size == right.size && left.size in 1..SEGMENT_SAMPLES)
        val threads = threads()
        val active = session(threads) ?: return null
        val started = System.currentTimeMillis()
        return runCatching {
            val count = 4 * BINS * FRAMES
            val input = inputBuffer?.takeIf { it.capacity() >= count * Float.SIZE_BYTES }
                ?: ByteBuffer.allocateDirect(count * Float.SIZE_BYTES)
                    .order(ByteOrder.nativeOrder()).also { inputBuffer = it }
            input.clear()
            val spectrum = spectrumArray?.takeIf { it.size >= count }
                ?: FloatArray(count).also { spectrumArray = it }
            spectrumOf(left, 0, spectrum)
            spectrumOf(right, 1, spectrum)
            var sum = 0.0
            for (i in 0 until count) sum += spectrum[i]
            val mean = (sum / count).toFloat()
            var squares = 0.0
            for (i in 0 until count) {
                val d = spectrum[i] - mean
                squares += d * d
            }
            val std = sqrt(squares / (count - 1)).toFloat()
            val scale = 1f / (1e-5f + std)
            for (i in 0 until count) spectrum[i] = (spectrum[i] - mean) * scale
            input.asFloatBuffer().put(spectrum, 0, count)

            val shape = longArrayOf(1, 4, BINS.toLong(), FRAMES.toLong())
            OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), input.asFloatBuffer(), shape).use { tensor ->
                active.run(mapOf(active.inputNames.first() to tensor)).use { outputs ->
                    val out = (outputs.get(0) as OnnxTensor).floatBuffer
                    // Reconstruct the stem waveforms from the complex spectra. The
                    // input was normalised by 1 / (std + 1e-5), so that sum is the
                    // exact denormalising scale. Fork v6 no longer also derives the
                    // power shares masking used: that was ~5.5M bin-frame iterations
                    // and a ~5.5 MB array per window for a recipe the user discarded.
                    val pcm = StemPcm.reconstruct(out, mean, std + 1e-5f, left.size)
                    Result(pcm, left.size, System.currentTimeMillis() - started, threads).also {
                        AnalysisLog.warn("stems ${left.size} samples in ${it.millis}ms on $threads threads")
                    }
                }
            }
        }.onFailure { AnalysisLog.warn("Stem separation failed", it) }.getOrNull()
    }

    /** One channel's STFT into input channels `2c` (real) and `2c + 1` (imaginary). */
    private fun spectrumOf(samples: FloatArray, channel: Int, into: FloatArray) {
        // The segment zero-padded to PADDED_SAMPLES, then reflect-padded by FFT / 2 each side.
        val half = FFT / 2
        val padded = paddedArray?.takeIf { it.size >= PADDED_SAMPLES + FFT }
            ?: FloatArray(PADDED_SAMPLES + FFT).also { paddedArray = it }
        padded.fill(0f)
        fun at(i: Int) = if (i < samples.size) samples[i] else 0f
        for (i in 0 until PADDED_SAMPLES) padded[half + i] = at(i)
        for (i in 1..half) {
            padded[half - i] = at(i)
            padded[half + PADDED_SAMPLES - 1 + i] = at(PADDED_SAMPLES - 1 - i)
        }
        val re = fftRe?.takeIf { it.size >= FFT } ?: FloatArray(FFT).also { fftRe = it }
        val im = fftIm?.takeIf { it.size >= FFT } ?: FloatArray(FFT).also { fftIm = it }
        val norm = 1f / sqrt(FFT.toFloat())
        val realBase = (2 * channel) * BINS * FRAMES
        val imagBase = (2 * channel + 1) * BINS * FRAMES
        for (frame in 0 until FRAMES) {
            padded.copyInto(re, 0, frame * HOP, frame * HOP + FFT)
            im.fill(0f)
            KaraokeFft.transform(re, im, inverse = false)
            for (bin in 0 until BINS) {
                into[realBase + bin * FRAMES + frame] = re[bin] * norm
                into[imagBase + bin * FRAMES + frame] = im[bin] * norm
            }
        }
    }

    companion object {
        /** The model's sample rate and the segment it was exported for (~7.8 s). */
        const val RATE = 44_100.0
        const val SEGMENT_SAMPLES = 343_980
        const val SEGMENT_SECONDS = SEGMENT_SAMPLES / RATE

        const val FFT = KaraokeFft.SIZE
        const val HOP = 1024
        const val BINS = FFT / 2 + 1
        const val CHANNELS = 2

        /** SCNet's own right padding: up to a whole number of hops, and an odd one. */
        internal const val PADDED_SAMPLES = 345_088
        internal const val FRAMES = PADDED_SAMPLES / HOP + 1

        /** In the model's order. */
        const val STEMS = 4
        const val DRUMS = 0
        const val BASS = 1
        const val OTHER = 2
        const val VOCALS = 3
    }
}
