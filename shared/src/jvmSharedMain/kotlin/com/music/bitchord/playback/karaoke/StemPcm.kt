package com.music.bitchord.playback.karaoke

import java.nio.FloatBuffer
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Fork v5: the stem waveforms themselves, reconstructed from the complex spectra
 * [StemSeparator]'s model returns, instead of only keeping each stem's share of
 * every bin's power and filtering the mixture with it (upstream's masking, which
 * keeps the mixture's phase and so lets the voice leak into a bass-only mix
 * wherever they share a bin).
 *
 * The reconstruction is the exact inverse of the forward transform in
 * [StemSeparator]: rectangular window, `normalized` STFT (each bin scaled by
 * 1/sqrt(FFT)), centred by reflect-padding half a frame each side, the segment
 * right-padded to [StemSeparator.PADDED_SAMPLES]. Each frame is inverse
 * transformed, scaled back by sqrt(FFT), overlap-added and divided by the frame
 * coverage at that sample (4 in the interior, 3 at the segment edges), then the
 * reflect padding is cropped away. Fed the mixture's own spectrum this returns
 * the mixture sample for sample (verified in StemPcmTest and in an independent
 * simulation), and the four stems sum back to it, so sample `i` of a stem is
 * sample `i` of the segment: no alignment offset to compensate.
 *
 * Samples are stored as int16, `[sample][stem][channel]`, so one window's four
 * stereo stems cost about the same memory as its power shares (~5.5 MB).
 */
object StemPcm {
    /** Shorts per sample frame: every stem, both channels. */
    const val STRIDE = StemSeparator.STEMS * StemSeparator.CHANNELS

    /**
     * Reconstructs [samples] of every stem from the model's normalised output
     * [out], laid out `[stem][re/im per channel][bin][frame]` as the model
     * returns it. [mean] and [scale] undo the input normalisation exactly as
     * [StemSeparator] applied it: a stored entry `v` was `(v - mean) / scale`,
     * with `scale = std + 1e-5`, so denormalising is `v * scale + mean` per
     * real/imaginary component.
     */
    fun reconstruct(out: FloatBuffer, mean: Float, scale: Float, samples: Int): ShortArray {
        val pcm = ShortArray(samples * STRIDE)
        // Fork v7: scratch buffers are reused per thread instead of allocated
        // per window (the OLA buffer alone is ~1.4 MB of churn a window).
        val scratch = SCRATCH.get()
        val ola = scratch.ola
        val re = scratch.re
        val im = scratch.im
        val bins = StemSeparator.BINS
        val frames = StemSeparator.FRAMES
        val half = StemSeparator.FFT / 2
        val unnorm = sqrt(StemSeparator.FFT.toFloat())
        for (stem in 0 until StemSeparator.STEMS) {
            for (channel in 0 until StemSeparator.CHANNELS) {
                ola.fill(0f)
                val realBase = (stem * 4 + 2 * channel) * bins * frames
                val imagBase = (stem * 4 + 2 * channel + 1) * bins * frames
                for (frame in 0 until frames) {
                    for (bin in 0 until bins) {
                        re[bin] = (out.get(realBase + bin * frames + frame) * scale + mean) * unnorm
                        im[bin] = (out.get(imagBase + bin * frames + frame) * scale + mean) * unnorm
                    }
                    for (k in 1 until half) {
                        re[StemSeparator.FFT - k] = re[k]
                        im[StemSeparator.FFT - k] = -im[k]
                    }
                    KaraokeFft.transform(re, im, inverse = true)
                    val at = frame * StemSeparator.HOP
                    for (t in 0 until StemSeparator.FFT) ola[at + t] += re[t]
                }
                val offset = stem * StemSeparator.CHANNELS + channel
                for (i in 0 until samples) {
                    val value = ola[half + i] / COVERAGE[half + i]
                    pcm[i * STRIDE + offset] =
                        (value * 32_767f).roundToInt().coerceIn(-32_768, 32_767).toShort()
                }
            }
        }
        return pcm
    }

    private class Scratch {
        val ola = FloatArray(StemSeparator.PADDED_SAMPLES + StemSeparator.FFT)
        val re = FloatArray(StemSeparator.FFT)
        val im = FloatArray(StemSeparator.FFT)
    }

    private val SCRATCH = ThreadLocal.withInitial { Scratch() }

    /** How many rectangular frames cover each padded sample. */
    private val COVERAGE = FloatArray(StemSeparator.PADDED_SAMPLES + StemSeparator.FFT).also { cov ->
        for (frame in 0 until StemSeparator.FRAMES) {
            val at = frame * StemSeparator.HOP
            for (t in 0 until StemSeparator.FFT) cov[at + t] += 1f
        }
    }
}
