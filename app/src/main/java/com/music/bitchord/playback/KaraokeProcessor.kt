package com.music.bitchord.playback

import androidx.media3.common.C
import com.music.bitchord.playback.audio.AudioBlock
import com.music.bitchord.playback.karaoke.StemCut
import com.music.bitchord.playback.karaoke.StemPcm
import com.music.bitchord.playback.karaoke.StemSeparator
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One track's stems; see [com.music.bitchord.playback.karaoke.KaraokeMasks]. */
interface KaraokeMaskSource {
    /**
     * Fills [into] with each stem's share of every bin ([StemSeparator.STEMS] runs of
     * [StemSeparator.BINS]) for [channel] of the frame centred on [trackSample] of a
     * [sampleRate] stream, or returns false while that part isn't ready.
     */
    fun sharesAt(trackSample: Long, sampleRate: Int, channel: Int, into: FloatArray): Boolean

    /**
     * Fills [into] (`[frame][stem][channel]`, -1..1) with the reconstructed stem
     * waveforms for [frames] frames from [startTrackSample], marking in [valid]
     * the frames a computed window covers.
     */
    fun stemsBlock(
        startTrackSample: Long,
        sampleRate: Int,
        frames: Int,
        into: FloatArray,
        valid: BooleanArray,
    ) {
        valid.fill(false, 0, frames)
    }
}

/**
 * Karaoke's stage of the [com.music.bitchord.playback.audio.DspChain]: drums, bass, other
 * and vocals each set to their own level, first in the chain so the cut works on
 * the track as decoded.
 *
 * Fork v6 hears only the reconstructed stem waveforms mixed directly by the slider
 * levels. the user A/B'd them in v5 against both masking recipes (upstream's official
 * power shares and the fork's sharpened variant) on the same song: the real stems
 * were the only ones that isolated cleanly, the other two put noise in. So the mode
 * selector and the parallel masking cut are gone, which also frees the audio
 * thread's per-hop FFTs to compete less with stem inference during playback.
 * [StemCut] survives solely as the invisible [maskingFallback] for hardware that
 * cannot run the stem model (the vocals-only engine, which has no waveforms to
 * mix); on a slower phone it never runs.
 *
 * Output is the input [LATENCY] samples later, window or none, so a window arriving
 * or a slider moving never shifts the audio; the sink takes the same amount off the
 * position it reports, which keeps the lyrics on what is heard. Turning it on or
 * off moves the audio by that much once. Stereo only: a mono stream has no centre
 * to find. Every level at 1 is the delayed original bit for bit; every level at 0
 * with a computed window is silence.
 *
 * A frame no computed window covers (a seek into unprepared song, a buffer that
 * drained past the re-hold) fades to silence over ~256 samples and back when stems
 * return, rather than jumping to the uncut original: brief silence is the least
 * bad gap, and the buffer hold should keep it rare in normal use. The bass shelf
 * stays as a biquad low shelf on the mix: the bass stem is already gone at bass 0,
 * but the kick's low body lives in the drums stem and the user liked it going with the
 * bass; at bass 1 it is exactly nothing, so bass alone is untouched.
 *
 * Stems are looked up by track sample, from the track time the sink sets in [blockTrackUs]
 * before each block. A gapless change reaches this sink before the service hears of it, so
 * [onStreamBoundary] moves to the `upcoming` source until [setSources] catches up.
 */
class KaraokeProcessor {
    @Volatile var enabled = false

    /** The sliders, in [StemSeparator]'s stem order: 1 as recorded, 0 as much out as the stems find. */
    @Volatile var levels: FloatArray = FloatArray(StemSeparator.STEMS) { 1f }

    /**
     * True only on the vocals-only engine (hardware that cannot run the stem
     * model): the masking cut runs instead of the stem mix. Never a user choice.
     */
    @Volatile var maskingFallback = false

    /** Track time of the next block, in µs, or [C.TIME_UNSET] when the sink can't say. */
    var blockTrackUs = C.TIME_UNSET

    @Volatile private var current: KaraokeMaskSource? = null
    @Volatile private var upcoming: KaraokeMaskSource? = null
    @Volatile private var pastBoundary = false

    private var sampleRate = 0
    private var channels = 0
    private var cut: StemCut? = null
    private var stageActive = false
    private var fed = 0L
    private var trackOffset = 0L
    private var scratch = FloatArray(0)

    // Real-stems mix state: the original delayed by the fixed latency, the
    // gliding levels, the gap fade and the bass shelf's biquad history.
    private val delay = FloatArray(LATENCY * 2)
    private val applied = FloatArray(StemSeparator.STEMS) { 1f }
    private var gapGain = 1f
    private var lastL = 0f
    private var lastR = 0f
    // Biquad low-shelf state per channel: x[n-1], x[n-2], y[n-1], y[n-2].
    private val shelfState = Array(2) { FloatArray(4) }
    private var shelfCoeffs = FloatArray(5)
    private var shelfStrengthCached = -1f
    private var stemScratch = FloatArray(0)
    private var stemValid = BooleanArray(0)

    /** Whether the last block went through the cut (false on a mono stream, or one the chain never sees). */
    @Volatile var running = false
        private set

    /** How far behind the input the output runs; 0 while not cutting. */
    val latencyUs: Long
        get() = if (stageActive && sampleRate > 0) LATENCY * 1_000_000L / sampleRate else 0L

    /** The playing track's masks and the next one's. Called on every track change. */
    fun setSources(current: KaraokeMaskSource?, upcoming: KaraokeMaskSource?) {
        this.current = current
        this.upcoming = upcoming
        pastBoundary = false
    }

    fun configure(sampleRate: Int, channelCount: Int) {
        this.sampleRate = sampleRate
        channels = channelCount
        cut = null
        stageActive = false
        resetMixState()
    }

    private fun resetMixState() {
        delay.fill(0f)
        shelfState.forEach { it.fill(0f) }
        shelfStrengthCached = -1f
        levels.copyInto(applied)
        gapGain = 1f
        lastL = 0f
        lastR = 0f
    }

    fun process(block: AudioBlock) {
        val frames = block.frameCount
        if (!enabled || channels != 2 || sampleRate <= 0 || frames == 0) {
            cut = null
            stageActive = false
            running = false
            return
        }
        if (!stageActive) {
            stageActive = true
            fed = 0
            resetMixState()
        }
        running = true
        // Rounded: block times are whole µs, and truncating would jitter the mapping by a sample.
        if (blockTrackUs != C.TIME_UNSET) trackOffset = (blockTrackUs * sampleRate + 500_000L) / 1_000_000L - fed
        if (scratch.size < frames * 2) scratch = FloatArray(frames * 2)
        block.samples.copyInto(scratch, 0, 0, frames * 2)
        val source = if (pastBoundary) upcoming else current
        val offset = trackOffset
        if (maskingFallback) {
            processMasking(block, frames, source, offset)
        } else {
            mixRealStems(block, frames, source, offset)
        }
        fed += frames
    }

    /**
     * The vocals-only fallback: the masking cut with the fork's sharpening, exactly
     * as v5 heard it on that engine. The delay line is still fed so the fixed
     * latency means the same thing if the engine ever changes mid-session.
     */
    private fun processMasking(
        block: AudioBlock,
        frames: Int,
        source: KaraokeMaskSource?,
        offset: Long,
    ) {
        val active = cut ?: StemCut(sampleRate = sampleRate).also { cut = it }
        levels.copyInto(active.levels)
        active.process(scratch, frames, block.samples) { centre, channel, into ->
            val sample = centre + offset
            source != null && sample >= 0 && source.sharesAt(sample, sampleRate, channel, into)
        }
        for (i in 0 until frames) {
            val ring = ((fed + i) % LATENCY).toInt() * 2
            delay[ring] = scratch[i * 2]
            delay[ring + 1] = scratch[i * 2 + 1]
        }
    }

    /** The reconstructed-stem mix, at the same fixed latency as the masking cut. */
    private fun mixRealStems(
        block: AudioBlock,
        frames: Int,
        source: KaraokeMaskSource?,
        offset: Long,
    ) {
        if (stemScratch.size < frames * StemPcm.STRIDE) {
            stemScratch = FloatArray(frames * StemPcm.STRIDE)
            stemValid = BooleanArray(frames)
        }
        if (source != null) {
            source.stemsBlock(fed + offset - LATENCY, sampleRate, frames, stemScratch, stemValid)
        } else {
            stemValid.fill(false, 0, frames)
        }
        for (i in 0 until frames) {
            // Glide the levels a sample at a time.
            for (s in 0 until StemSeparator.STEMS) {
                val step = levels[s] - applied[s]
                applied[s] = if (kotlin.math.abs(step) < 0.001f) levels[s] else applied[s] + step * GLIDE
            }
            val ring = ((fed + i) % LATENCY).toInt() * 2
            val delayedL = delay[ring]
            val delayedR = delay[ring + 1]
            delay[ring] = scratch[i * 2]
            delay[ring + 1] = scratch[i * 2 + 1]
            when {
                applied.all { it == 1f } -> {
                    gapGain = 1f
                    lastL = delayedL
                    lastR = delayedR
                    shelfTrack(0, delayedL, delayedL)
                    shelfTrack(1, delayedR, delayedR)
                    block.samples[i * 2] = delayedL
                    block.samples[i * 2 + 1] = delayedR
                }
                stemValid[i] -> {
                    val base = i * StemPcm.STRIDE
                    var l = 0f
                    var r = 0f
                    for (s in 0 until StemSeparator.STEMS) {
                        l += applied[s] * stemScratch[base + s * 2]
                        r += applied[s] * stemScratch[base + s * 2 + 1]
                    }
                    // Bass shelf on the mix (see the class doc): an RBJ low
                    // shelf at -40 dB at bass 0, bypassed exactly at bass 1.
                    val bassDown = (1f - applied[StemSeparator.BASS]).coerceIn(0f, 1f)
                    val strength = bassDown * bassDown
                    lastL = shelfApply(0, l, strength)
                    lastR = shelfApply(1, r, strength)
                    gapGain = minOf(1f, gapGain + GAP_STEP)
                    block.samples[i * 2] = lastL * gapGain
                    block.samples[i * 2 + 1] = lastR * gapGain
                }
                else -> {
                    // No computed window here: fade the last heard sample to
                    // silence over ~256 samples instead of jumping to the uncut
                    // original. The buffer hold re-pauses before this in normal
                    // use; this covers seeks and a drained buffer.
                    gapGain = maxOf(0f, gapGain - GAP_STEP)
                    block.samples[i * 2] = lastL * gapGain
                    block.samples[i * 2 + 1] = lastR * gapGain
                    shelfTrack(0, block.samples[i * 2], block.samples[i * 2])
                    shelfTrack(1, block.samples[i * 2 + 1], block.samples[i * 2 + 1])
                }
            }
        }
    }


    /** Feeds the shelf's history without filtering, so re-engaging it has no step. */
    private fun shelfTrack(channel: Int, input: Float, output: Float) {
        val st = shelfState[channel]
        st[1] = st[0]; st[0] = input
        st[3] = st[2]; st[2] = output
    }

    /** One sample through the bass shelf at [strength] 0..1. */
    private fun shelfApply(channel: Int, input: Float, strength: Float): Float {
        if (strength <= 0f) {
            shelfTrack(channel, input, input)
            return input
        }
        if (kotlin.math.abs(strength - shelfStrengthCached) > 0.001f) {
            shelfStrengthCached = strength
            // RBJ low shelf, corner 200 Hz, slope 1, gain -40 dB at full strength.
            val a = 10.0.pow(-40.0 * strength / 40.0)
            val w = 2.0 * Math.PI * SHELF_HZ / sampleRate
            val alpha = sin(w) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / SHELF_SLOPE - 1.0) + 2.0)
            val cw = cos(w)
            val sq = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1) + (a - 1) * cw + sq
            shelfCoeffs[0] = (a * ((a + 1) - (a - 1) * cw + sq) / a0).toFloat()
            shelfCoeffs[1] = (2.0 * a * ((a - 1) - (a + 1) * cw) / a0).toFloat()
            shelfCoeffs[2] = (a * ((a + 1) - (a - 1) * cw - sq) / a0).toFloat()
            shelfCoeffs[3] = (-2.0 * ((a - 1) + (a + 1) * cw) / a0).toFloat()
            shelfCoeffs[4] = (((a + 1) + (a - 1) * cw - sq) / a0).toFloat()
        }
        val st = shelfState[channel]
        val c = shelfCoeffs
        val output = c[0] * input + c[1] * st[0] + c[2] * st[1] - c[3] * st[2] - c[4] * st[3]
        shelfTrack(channel, input, output)
        return output
    }

    /** A new track has begun gaplessly on this sink. */
    fun onStreamBoundary() {
        pastBoundary = true
    }

    /** A seek or a skip: the audio starts again, and the service's current track is the one playing. */
    fun flush() {
        cut?.reset()
        fed = 0
        pastBoundary = false
        resetMixState()
    }

    fun reset() {
        cut = null
        stageActive = false
        running = false
        sampleRate = 0
        channels = 0
        resetMixState()
    }

    companion object {
        /** Samples between a sample going in and the same sample coming out. */
        const val LATENCY = StemCut.LATENCY

        /** Per-sample level glide, settling in roughly 512 samples like the cut's hop glide. */
        private const val GLIDE = 0.00195f

        /** Gap fade: silence and back over 256 samples (~5 ms), no click either way. */
        private const val GAP_STEP = 1f / 256f

        /** Bass shelf: RBJ low-shelf corner and slope. */
        private const val SHELF_HZ = 200.0
        private const val SHELF_SLOPE = 1.0
    }
}
