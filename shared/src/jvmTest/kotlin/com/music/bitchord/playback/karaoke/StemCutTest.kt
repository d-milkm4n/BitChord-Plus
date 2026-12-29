package com.music.bitchord.playback.karaoke

import com.music.bitchord.playback.karaoke.StemCut.Companion.LATENCY
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.BASS
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.BINS
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.DRUMS
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.OTHER
import com.music.bitchord.playback.karaoke.StemSeparator.Companion.VOCALS
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StemCutTest {
    private val rate = 44_100.0

    /** Interleaved stereo: a low tone and a high one, the channels a little apart. */
    private fun signal(frames: Int) = FloatArray(frames * 2) { i ->
        val t = i / 2
        val c = i % 2
        (0.5 * sin(2 * PI * 220 * t / rate) + 0.3 * sin(2 * PI * 3_000 * t / rate + c)).toFloat()
    }

    private fun run(cut: StemCut, input: FloatArray, chunk: Int = 4_410, shares: (Long, Int, FloatArray) -> Boolean): FloatArray {
        val out = FloatArray(input.size)
        var at = 0
        while (at < input.size / 2) {
            val n = minOf(chunk, input.size / 2 - at)
            val outChunk = FloatArray(n * 2)
            cut.process(input.copyOfRange(at * 2, (at + n) * 2), n, outChunk, shares)
            outChunk.copyInto(out, at * 2)
            at += n
        }
        return out
    }

    private fun delayedError(input: FloatArray, out: FloatArray): Double {
        var worst = 0.0
        for (i in LATENCY * 2 until out.size) worst = maxOf(worst, abs((out[i] - input[i - LATENCY * 2]).toDouble()))
        return worst
    }

    private fun rms(values: FloatArray, from: Int): Double =
        sqrt((from until values.size).sumOf { values[it].toDouble() * values[it] } / (values.size - from))

    /** Interleaved stereo single tone, same in both channels. */
    private fun tone(frames: Int, hz: Double, amplitude: Double = 0.5) = FloatArray(frames * 2) { i ->
        (amplitude * sin(2 * PI * hz * (i / 2) / rate)).toFloat()
    }

    /** The model calls every bin "other": bass energy it failed to recognise as bass. */
    private val allOther: (Long, Int, FloatArray) -> Boolean = { _, _, into ->
        into.fill(0f)
        for (k in 0 until BINS) into[OTHER * BINS + k] = 1f
        true
    }

    /** Everything below ~750 Hz is drums, everything above vocals. */
    private val lowDrumsHighVocals: (Long, Int, FloatArray) -> Boolean = { _, _, into ->
        into.fill(0f)
        for (k in 0 until BINS) into[(if (k < 70) DRUMS else VOCALS) * BINS + k] = 1f
        true
    }

    @Test
    fun `every level at one passes the input through exactly, a fixed latency later`() {
        val input = signal(LATENCY * 4)
        val out = run(StemCut(), input, shares = lowDrumsHighVocals)
        assertEquals(0.0, delayedError(input, out))
    }

    @Test
    fun `no shares pass the input through exactly whatever the levels`() {
        val input = signal(LATENCY * 4)
        val out = run(StemCut().apply { levels.fill(0f) }, input) { _, _, _ -> false }
        assertEquals(0.0, delayedError(input, out))
    }

    @Test
    fun `shares split evenly resynthesise the input when the levels average one`() {
        val input = signal(LATENCY * 6)
        val cut = StemCut().apply {
            levels[DRUMS] = 0.5f; levels[BASS] = 1.5f; levels[OTHER] = 1f; levels[VOCALS] = 1f
        }
        val out = run(cut, input, chunk = 37) { _, _, into -> into.fill(0.25f); true }
        var worst = 0.0
        for (i in LATENCY * 2 * 3 until out.size) worst = maxOf(worst, abs((out[i] - input[i - LATENCY * 2]).toDouble()))
        assertTrue(worst < 1e-4, "error $worst")
    }

    @Test
    fun `a stem at zero takes its bins out and leaves the others`() {
        val input = signal(LATENCY * 6)
        val out = run(StemCut().apply { levels[DRUMS] = 0f }, input, shares = lowDrumsHighVocals)
        val from = LATENCY * 2 * 3
        val high = FloatArray(out.size) { i ->
            val t = i / 2 - LATENCY
            (0.3 * sin(2 * PI * 3_000 * t / rate + i % 2)).toFloat()
        }
        val residual = FloatArray(out.size) { out[it] - high[it] }
        assertTrue(rms(residual, from) < 0.01 * rms(high, from), "residual ${rms(residual, from)}")
    }

    @Test
    fun `every stem at zero is silence once the levels have settled`() {
        val input = signal(LATENCY * 6)
        val out = run(StemCut().apply { levels.fill(0f) }, input, shares = lowDrumsHighVocals)
        assertTrue(rms(out, LATENCY * 2 * 3) < 1e-5)
    }

    @Test
    fun `bass at zero cuts the low end even when the model calls it other`() {
        // 60 Hz the model attributes entirely to "other", plus a high tone that must stay.
        val frames = LATENCY * 6
        val input = FloatArray(frames * 2) { i ->
            val t = i / 2
            (0.5 * sin(2 * PI * 60 * t / rate) + 0.3 * sin(2 * PI * 3_000 * t / rate)).toFloat()
        }
        val out = run(StemCut().apply { levels[BASS] = 0f }, input, shares = allOther)
        val from = LATENCY * 2 * 3
        val high = FloatArray(out.size) { i ->
            (0.3 * sin(2 * PI * 3_000 * (i / 2 - LATENCY) / rate)).toFloat()
        }
        val residual = FloatArray(out.size) { out[it] - high[it] }
        // Shelf leaves 1% at 60 Hz; allow for FFT leakage around the tone.
        assertTrue(rms(residual, from) < 0.05 * rms(high, from), "residual ${rms(residual, from)}")
        assertTrue(abs(rms(out, from) / rms(high, from) - 1.0) < 0.05, "high tone changed")
    }

    @Test
    fun `bass at half only partly pulls the low shelf down`() {
        val input = tone(LATENCY * 6, 60.0)
        val out = run(StemCut().apply { levels[BASS] = 0.5f }, input, shares = allOther)
        val from = LATENCY * 2 * 3
        // Shelf strength (1 - 0.5)^2 = 0.25 at full depth 0.99: gain ~0.75 at 60 Hz.
        val ratio = rms(out, from) / rms(input, from)
        assertTrue(ratio in 0.6..0.9, "ratio $ratio")
    }

    @Test
    fun `sharpened shares leak less through the minority stem`() {
        // A 1 kHz tone (above the shelf) in bins the model splits 80% bass / 20% other.
        val input = tone(LATENCY * 6, 1_000.0)
        val mixed: (Long, Int, FloatArray) -> Boolean = { _, _, into ->
            into.fill(0f)
            for (k in 0 until BINS) {
                into[BASS * BINS + k] = 0.8f
                into[OTHER * BINS + k] = 0.2f
            }
            true
        }
        val out = run(StemCut().apply { levels[BASS] = 0f }, input, shares = mixed)
        val from = LATENCY * 2 * 3
        // Vocals are not alone here, so the gentle base exponent applies:
        // unsharpened keep would be 0.20; share^1.3 gives ≈ 0.142.
        val ratio = rms(out, from) / rms(input, from)
        assertTrue(ratio in 0.10..0.18, "ratio $ratio")
    }

    @Test
    fun `vocals alone leak little music the model partly gave to the voice`() {
        // A music bin the model splits 20% vocals / 80% other, only the vocals slider up.
        val input = tone(LATENCY * 6, 1_000.0)
        val mixed: (Long, Int, FloatArray) -> Boolean = { _, _, into ->
            into.fill(0f)
            for (k in 0 until BINS) {
                into[VOCALS * BINS + k] = 0.2f
                into[OTHER * BINS + k] = 0.8f
            }
            true
        }
        val cut = StemCut().apply { levels.fill(0f); levels[VOCALS] = 1f }
        val out = run(cut, input, shares = mixed)
        val from = LATENCY * 2 * 3
        // Vocals practically alone keep the full exponent: unsharpened keep would be
        // 0.20 of the music; share² gives ≈ 0.059, as in the v3.
        val ratio = rms(out, from) / rms(input, from)
        assertTrue(ratio in 0.03..0.10, "ratio $ratio")
    }

    @Test
    fun `bass alone is sharpened gently, not squared`() {
        // A bass bin the model splits 20% bass / 80% other, only the bass slider up.
        // The v3's share² kept ≈ 0.059 of it and sounded distorted; the gentle base
        // exponent keeps ≈ 0.142, much closer to the unsharpened 0.20.
        val input = tone(LATENCY * 6, 1_000.0)
        val mixed: (Long, Int, FloatArray) -> Boolean = { _, _, into ->
            into.fill(0f)
            for (k in 0 until BINS) {
                into[BASS * BINS + k] = 0.2f
                into[OTHER * BINS + k] = 0.8f
            }
            true
        }
        val cut = StemCut().apply { levels.fill(0f); levels[BASS] = 1f }
        val out = run(cut, input, shares = mixed)
        val from = LATENCY * 2 * 3
        val ratio = rms(out, from) / rms(input, from)
        assertTrue(ratio in 0.10..0.18, "ratio $ratio")
    }

    @Test
    fun `a combination without solo vocals uses the gentle exponent`() {
        // Drums+bass up, vocals and other at zero: no vocal dominance, base exponent.
        val input = tone(LATENCY * 6, 1_000.0)
        val mixed: (Long, Int, FloatArray) -> Boolean = { _, _, into ->
            into.fill(0f)
            for (k in 0 until BINS) {
                into[BASS * BINS + k] = 0.2f
                into[OTHER * BINS + k] = 0.8f
            }
            true
        }
        val cut = StemCut().apply { levels[VOCALS] = 0f; levels[OTHER] = 0f }
        val out = run(cut, input, shares = mixed)
        val from = LATENCY * 2 * 3
        val ratio = rms(out, from) / rms(input, from)
        assertTrue(ratio in 0.10..0.18, "ratio $ratio")
    }

    @Test
    fun `cutting the vocals leaks little voice the model partly gave to other`() {
        // The symmetric case: a voice bin split 80% vocals / 20% other, vocals at zero.
        val input = tone(LATENCY * 6, 1_000.0)
        val mixed: (Long, Int, FloatArray) -> Boolean = { _, _, into ->
            into.fill(0f)
            for (k in 0 until BINS) {
                into[VOCALS * BINS + k] = 0.8f
                into[OTHER * BINS + k] = 0.2f
            }
            true
        }
        val out = run(StemCut().apply { levels[VOCALS] = 0f }, input, shares = mixed)
        val from = LATENCY * 2 * 3
        // Classic karaoke (vocals cut, the rest up) is not vocals-alone, so the
        // gentle base exponent applies: keep ≈ 0.142 instead of the v3's 0.059,
        // trading a little more voice leakage for a backing that is not shredded.
        val ratio = rms(out, from) / rms(input, from)
        assertTrue(ratio in 0.10..0.18, "ratio $ratio")
    }

    @Test
    fun `asks for each frame by the track sample it is centred on`() {
        val centres = mutableListOf<Long>()
        val cut = StemCut().apply { levels[VOCALS] = 0f; reset(startSample = 44_100) }
        run(cut, signal(StemCut.HOP * 3)) { centre, channel, _ -> if (channel == 0) centres += centre; false }
        val hop = StemCut.HOP
        assertEquals(listOf(44_100L + hop - 2_048, 44_100L + 2 * hop - 2_048, 44_100L + 3 * hop - 2_048), centres)
    }
}
