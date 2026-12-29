package com.music.bitchord.playback.karaoke

import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Fork v5's stem reconstruction: fed spectra that are known fractions of a
 * mixture's own spectrum, the reconstructed waveforms must be those fractions
 * of the mixture, sample-aligned, and must sum back to it. That pins the
 * denormalisation, the sqrt(FFT) unscaling, the coverage division and the
 * reflect-pad crop all at once.
 */
class StemPcmTest {
    private val rate = 44_100.0
    private val samples = StemSeparator.SEGMENT_SAMPLES

    private fun channel(c: Int) = FloatArray(samples) { t ->
        (0.45 * sin(2 * PI * (60 + 40 * c) * t / rate) +
            0.3 * sin(2 * PI * 440 * t / rate + c) +
            0.15 * sin(2 * PI * 3_100 * t / rate)).toFloat()
    }

    /** The forward transform exactly as StemSeparator does it, one channel. */
    private fun spectrumOf(signal: FloatArray): Array<FloatArray> {
        val fft = StemSeparator.FFT
        val half = fft / 2
        val paddedSamples = StemSeparator.PADDED_SAMPLES
        val padded = FloatArray(paddedSamples + fft)
        fun at(i: Int) = if (i < signal.size) signal[i] else 0f
        for (i in 0 until paddedSamples) padded[half + i] = at(i)
        for (i in 1..half) {
            padded[half - i] = at(i)
            padded[half + paddedSamples - 1 + i] = at(paddedSamples - 1 - i)
        }
        val re = FloatArray(fft)
        val im = FloatArray(fft)
        val norm = 1f / sqrt(fft.toFloat())
        val out = Array(2) { FloatArray(StemSeparator.BINS * StemSeparator.FRAMES) }
        for (frame in 0 until StemSeparator.FRAMES) {
            padded.copyInto(re, 0, frame * StemSeparator.HOP, frame * StemSeparator.HOP + fft)
            im.fill(0f)
            KaraokeFft.transform(re, im, inverse = false)
            for (bin in 0 until StemSeparator.BINS) {
                out[0][bin * StemSeparator.FRAMES + frame] = re[bin] * norm
                out[1][bin * StemSeparator.FRAMES + frame] = im[bin] * norm
            }
        }
        return out
    }

    @Test
    fun `reconstructed stems are the mixture fractions they were given and sum back to it`() {
        val signals = arrayOf(channel(0), channel(1))
        val spectra = arrayOf(spectrumOf(signals[0]), spectrumOf(signals[1]))
        // Mean/std over every real and imaginary entry, as the separator computes.
        var sum = 0.0
        var count = 0
        for (c in 0..1) for (part in 0..1) for (v in spectra[c][part]) {
            sum += v
            count++
        }
        val mean = (sum / count).toFloat()
        var squares = 0.0
        for (c in 0..1) for (part in 0..1) for (v in spectra[c][part]) {
            val d = v - mean
            squares += d * d
        }
        val scale = sqrt(squares / (count - 1)).toFloat() + 1e-5f

        // Each stem is given a known fraction of the mixture spectrum, stored in
        // the model's normalised space so denormalising returns that fraction.
        val fractions = floatArrayOf(0.4f, 0.3f, 0.2f, 0.1f)
        val bins = StemSeparator.BINS
        val frames = StemSeparator.FRAMES
        val out = FloatBuffer.allocate(StemSeparator.STEMS * 4 * bins * frames)
        for (stem in 0 until StemSeparator.STEMS) {
            for (c in 0..1) {
                for (part in 0..1) {
                    val base = (stem * 4 + 2 * c + part) * bins * frames
                    for (i in 0 until bins * frames) {
                        out.put(base + i, (fractions[stem] * spectra[c][part][i] - mean) / scale)
                    }
                }
            }
        }

        val pcm = StemPcm.reconstruct(out, mean, scale, samples)
        var worstFraction = 0.0
        var worstSum = 0.0
        var worstAt = -1
        for (i in 0 until samples) {
            for (c in 0..1) {
                var total = 0.0
                for (stem in 0 until StemSeparator.STEMS) {
                    val value = pcm[i * StemPcm.STRIDE + stem * 2 + c] / 32_767.0
                    total += value
                    val err = abs(value - fractions[stem] * signals[c][i])
                    if (err > worstFraction) {
                        worstFraction = err
                        worstAt = i
                    }
                }
                worstSum = maxOf(worstSum, abs(total - signals[c][i]))
            }
        }
        // int16 quantisation alone is ~1.5e-5; allow float FFT noise on top.
        assertTrue(worstFraction < 2e-4, "fraction error $worstFraction at sample $worstAt")
        assertTrue(worstSum < 2e-4, "sum error $worstSum")
    }
}
