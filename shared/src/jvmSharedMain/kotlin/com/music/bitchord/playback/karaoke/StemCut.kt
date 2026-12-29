package com.music.bitchord.playback.karaoke

import com.music.bitchord.playback.karaoke.StemSeparator.Companion.BASS
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.BINS
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.DRUMS
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.OTHER
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.STEMS
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.VOCALS
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow

/**
 * Fork v6 note: this masking cut is no longer a user-facing recipe. the user A/B'd it
 * against the reconstructed stem waveforms in v5 and the masks put noise in, so
 * the stem engine mixes real stems and this survives only as the invisible
 * vocals-only fallback for hardware that cannot run the stem model.
 *
 * Karaoke's mixer: sets drums, bass, other and vocals to their own levels in a stream of
 * interleaved PCM, frame by frame, from each stem's share of every bin ([StemSeparator]).
 * Each bin keeps `Σ level · share^p / Σ share^p` of itself (plus the bass shelf
 * below), so at every level 1 it keeps all of itself, and a stem at 0 takes away the
 * part of each bin the model gave it.
 *
 * A periodic Hann of [FFT] samples every [HOP], frame `f` centred on sample `f * HOP`, the
 * grid the shares are on. Resynthesis windows again and overlap-adds; four Hann² a
 * quarter-frame apart sum to exactly 1.5, which is divided out.
 *
 * Output is the input [LATENCY] samples later. Wherever the last four frames were all left
 * untouched (no shares yet, or every level at 1) the output is that delayed input itself
 * rather than its resynthesis, so Karaoke at 100% is the original audio bit for bit.
 *
 * Fork v3/v4: the shares are sharpened (raised to a power p) before weighting, so a
 * bin the model mostly gives to a cut stem leaks less through the minority shares it
 * gave the others, in both directions: cutting the bass, and keeping only the vocals
 * (music the model partly attributed to the voice). The v3 used p = 2 everywhere: a
 * minority share of 0.2 against 0.8 kept 0.059 of the bin instead of 0.20, and vocals
 * alone sounded good — but bass alone and other combinations sounded weird and
 * distorted, the squared mask chopping harmonics and leaving holes where the model
 * was unsure. So the v4 makes p adaptive: p = 1.3 + 0.7 · vocal dominance, where
 * dominance is the vocal level times one minus the highest other level (all on the
 * gliding applied levels, so p moves smoothly with the sliders). Vocals practically
 * alone keep p = 2 and the 0.059 leakage; every other combination — bass alone, a
 * drums+bass mix, classic karaoke with the vocals at 0 — gets p = 1.3 and 0.142
 * leakage on that same bin: still less than the unsharpened 0.20, without shredding
 * the stems that stay up. An even split still keeps half at any p, and every level
 * at 1 (or 0) is unchanged.
 * And because bass energy the model attributes to "other" or drums (harmonics, grave
 * synths, the kick's body) survives the bass slider entirely, lowering the bass also
 * pulls a low shelf down regardless of attribution: at bass 0 the shelf leaves 1% below
 * 120 Hz, easing smoothly to nothing at 350 Hz. Its strength is (1 - bass)², so it is
 * full only near the bottom of the slider and exactly nothing at bass 1. The price is
 * that the kick's low body goes with the bass; that is the trade the shelf makes.
 */
class StemCut(private val channels: Int = 2, sampleRate: Int = 44_100) {
    /** The sliders, in [StemSeparator]'s stem order: 1 as recorded, 0 gone. */
    val levels = FloatArray(STEMS) { 1f }

    /** The levels actually in use, gliding toward [levels] a frame at a time. */
    val applied = FloatArray(STEMS) { 1f }

    private var position = 0L
    private var filled = 0
    private var cutFrames = 0
    private val history = Array(channels) { FloatArray(FFT) }
    private val sum = Array(channels) { FloatArray(FFT) }
    private val ready = Array(channels) { FloatArray(HOP) }
    private val re = FloatArray(FFT)
    private val im = FloatArray(FFT)
    private val shares = FloatArray(STEMS * BINS)

    /** How much of each bin the bass shelf can take at full strength, by real bin frequency. */
    private val shelfDepth = FloatArray(BINS) { k ->
        val hz = k.toDouble() * sampleRate / FFT
        val x = ((hz - SHELF_FULL_HZ) / (SHELF_END_HZ - SHELF_FULL_HZ)).coerceIn(0.0, 1.0)
        val smooth = x * x * (3 - 2 * x)
        (SHELF_DEPTH * (1 - smooth)).toFloat()
    }

    /** Forgets everything; the next sample in is track sample [startSample] (after a seek). */
    fun reset(startSample: Long = 0) {
        position = startSample
        filled = 0
        cutFrames = 0
        levels.copyInto(applied)
        for (c in 0 until channels) {
            history[c].fill(0f)
            sum[c].fill(0f)
            ready[c].fill(0f)
        }
    }

    /**
     * Processes [frames] interleaved frames from [input] into [output]. [sharesAt] fills one
     * channel's shares, [STEMS] runs of [BINS] each in 0..1, for the frame centred on a track
     * sample, or returns false when it has none for it yet; that frame then passes untouched.
     */
    fun process(
        input: FloatArray,
        frames: Int,
        output: FloatArray,
        sharesAt: (centreSample: Long, channel: Int, into: FloatArray) -> Boolean,
    ) {
        for (i in 0 until frames) {
            for (c in 0 until channels) {
                history[c][FFT - HOP + filled] = input[i * channels + c]
                output[i * channels + c] = ready[c][filled]
            }
            if (++filled == HOP) {
                filled = 0
                position += HOP
                frame(sharesAt)
            }
        }
    }

    private fun frame(sharesAt: (Long, Int, FloatArray) -> Boolean) {
        var untouched = true
        for (s in 0 until STEMS) {
            val step = levels[s] - applied[s]
            applied[s] = if (abs(step) < SETTLED) levels[s] else applied[s] + step * GLIDE
            if (applied[s] != 1f) untouched = false
        }
        val centre = position - FFT / 2
        val bassDown = (1f - applied[BASS]).coerceIn(0f, 1f)
        val shelf = bassDown * bassDown
        // Adaptive sharpening (fork v4, see the class doc): full p = 2 only while the
        // vocals are practically alone, the gentler base everywhere else.
        val loudestOther = maxOf(applied[DRUMS], applied[BASS], applied[OTHER]).coerceIn(0f, 1f)
        val vocalDominance = applied[VOCALS].coerceIn(0f, 1f) * (1f - loudestOther)
        val exponent = SHARPEN_BASE + (SHARPEN_VOCALS_ALONE - SHARPEN_BASE) * vocalDominance
        var cut = false
        for (c in 0 until channels) {
            val x = history[c]
            val acc = sum[c]
            if (!untouched && sharesAt(centre, c, shares)) {
                cut = true
                for (t in 0 until FFT) {
                    re[t] = x[t] * WINDOW[t]
                    im[t] = 0f
                }
                KaraokeFft.transform(re, im, inverse = false)
                for (k in 0 until BINS) {
                    var kept = 0f
                    var total = 0f
                    for (s in 0 until STEMS) {
                        val share = shares[s * BINS + k]
                        // Sharpened share (share^p): minority leakage weighs much less.
                        val weight = if (exponent == 2f) share * share else share.pow(exponent)
                        kept += applied[s] * weight
                        total += weight
                    }
                    var keep = if (total > 0f) kept / total else 1f
                    if (shelf > 0f) keep *= 1f - shelf * shelfDepth[k]
                    re[k] *= keep
                    im[k] *= keep
                }
                for (k in 1 until FFT / 2) {
                    re[FFT - k] = re[k]
                    im[FFT - k] = -im[k]
                }
                KaraokeFft.transform(re, im, inverse = true)
                for (t in 0 until FFT) acc[t] += re[t] * WINDOW[t] / OVERLAP
            } else {
                for (t in 0 until FFT) acc[t] += x[t] * WINDOW[t] * WINDOW[t] / OVERLAP
            }
        }
        if (cut) cutFrames = FFT / HOP
        for (c in 0 until channels) {
            // The block leaving now is covered by this frame and the three before it.
            (if (cutFrames > 0) sum[c] else history[c]).copyInto(ready[c], 0, 0, HOP)
            sum[c].copyInto(sum[c], 0, HOP, FFT)
            sum[c].fill(0f, FFT - HOP, FFT)
            history[c].copyInto(history[c], 0, HOP, FFT)
        }
        if (cutFrames > 0) cutFrames--
    }

    companion object {
        const val FFT = StemSeparator.FFT
        const val HOP = StemSeparator.HOP

        /** Samples between a sample going in and the same sample coming out. */
        const val LATENCY = FFT

        private const val OVERLAP = 1.5f
        private const val GLIDE = 0.5f
        private const val SETTLED = 0.01f

        /** Mask-sharpening exponent: gentle base, full only for vocals practically alone. */
        private const val SHARPEN_BASE = 1.3f
        private const val SHARPEN_VOCALS_ALONE = 2f

        /** Bass shelf: full depth at and below [SHELF_FULL_HZ], gone at [SHELF_END_HZ]. */
        private const val SHELF_FULL_HZ = 120.0
        private const val SHELF_END_HZ = 350.0
        private const val SHELF_DEPTH = 0.99

        private val WINDOW = FloatArray(FFT) { (0.5 - 0.5 * cos(2 * PI * it / FFT)).toFloat() }
    }
}
