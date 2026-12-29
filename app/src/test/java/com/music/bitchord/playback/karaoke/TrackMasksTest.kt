package com.music.bitchord.playback.karaoke

import com.music.bitchord.playback.karaoke.TrackMasks.Companion.EDGE_SECONDS
import com.music.bitchord.playback.karaoke.TrackMasks.Companion.STEP_SECONDS
import com.music.bitchord.playback.karaoke.TrackMasks.Window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackMasksTest {
    private val bins = StemSeparator.BINS

    /** A full segment's frames: a window runs ~7.85 s, a little past the next one's start. */
    private val frames = 338

    private fun cells() = ByteArray(StemSeparator.STEMS * StemSeparator.CHANNELS * bins * frames)

    /** A window whose every share holds [value], tagging which window answered. */
    private fun window(index: Int, value: Int = index + 1, start: Double = index * STEP_SECONDS) =
        Window(start, StemSeparator.Stems(cells().also { it.fill(value.toByte()) }, frames))

    private fun answer(masks: TrackMasks, seconds: Double, rate: Int = 44_100): Int? {
        val into = FloatArray(StemSeparator.STEMS * bins)
        if (!masks.sharesAt((seconds * rate).toLong(), rate, 0, into)) return null
        return (into[0] * 255 + 0.5f).toInt()
    }

    @Test
    fun `works out the window the playhead is in and the ten after, and nothing past the end`() {
        val asked = mutableListOf<Int>()
        val masks = TrackMasks { index -> asked += index; if (index < 3) TrackMasks.Result.Ready(window(index)) else TrackMasks.Result.PastEnd }
        repeat(6) { masks.step() }
        assertEquals(listOf(0, 1, 2, 3), asked)
        masks.playheadAt(25.0)
        repeat(4) { masks.step() }
        assertEquals(listOf(0, 1, 2, 3), asked)
        assertTrue(masks.ended)
    }

    @Test
    fun `reports the unbroken buffer ahead of the playhead`() {
        val masks = TrackMasks { index -> TrackMasks.Result.Ready(window(index)) }
        assertEquals(0.0, masks.bufferedAheadSeconds, 1e-9)
        repeat(3) { masks.step() }
        // Windows 0-2 cover 0 to 2 * STEP + ~7.85 s.
        assertEquals(2 * STEP_SECONDS + frames / TrackMasks.MODEL_FPS, masks.bufferedAheadSeconds, 1e-6)
        masks.playheadAt(10.0)
        assertEquals(2 * STEP_SECONDS + frames / TrackMasks.MODEL_FPS - 10.0, masks.bufferedAheadSeconds, 1e-6)
        // A seek past everything computed leaves no buffer, and the next step
        // starts at the seek point's own window rather than skipping ahead.
        masks.playheadAt(100.0)
        assertEquals(0.0, masks.bufferedAheadSeconds, 1e-9)
        masks.step()
        assertTrue(masks.bufferedAheadSeconds > 0.0)
    }

    @Test
    fun `reads a window's middle and hands over a moment into the overlap`() {
        val masks = TrackMasks { index -> TrackMasks.Result.Ready(window(index)) }
        repeat(3) { masks.step() }
        assertEquals(1, answer(masks, 5.0))
        assertEquals(1, answer(masks, STEP_SECONDS + EDGE_SECONDS - 0.1))
        assertEquals(2, answer(masks, STEP_SECONDS + EDGE_SECONDS + 0.1))
    }

    @Test
    fun `lets go of windows behind the playhead`() {
        val masks = TrackMasks { index -> TrackMasks.Result.Ready(window(index)) }
        repeat(3) { masks.step() }
        masks.playheadAt(45.0)
        repeat(3) { masks.step() }
        assertEquals(null, answer(masks, 5.0))
        assertEquals(7, answer(masks, 45.0))
    }

    @Test
    fun `waits for audio not on disk yet, and gives up on a model that fails`() {
        var cached = false
        val masks = TrackMasks { index ->
            if (!cached) TrackMasks.Result.NotYet else TrackMasks.Result.Ready(window(index))
        }
        masks.step()
        assertFalse(masks.ready)
        cached = true
        masks.step()
        assertTrue(masks.ready)

        val broken = TrackMasks { TrackMasks.Result.Failed }
        broken.step()
        assertTrue(broken.failed)
    }

    @Test
    fun `stem pcm crossfades across the window overlap with no jump`() {
        // Fork v5: window 0's stems are all +0.5, window 1's all -0.5. Across the
        // ~0.5 s overlap the served value must glide from one to the other, pass
        // through ~0 in the middle, and never step by more than a crossfade
        // increment between neighbouring output frames.
        fun pcmWindow(index: Int, value: Short): Window {
            val samples = StemSeparator.SEGMENT_SAMPLES
            val pcm = ShortArray(samples * StemPcm.STRIDE) { value }
            return Window(index * STEP_SECONDS, pcm = pcm, pcmSamples = samples)
        }
        val masks = TrackMasks { index ->
            TrackMasks.Result.Ready(pcmWindow(index, if (index == 0) 16_384 else -16_384))
        }
        repeat(2) { masks.step() }
        val rate = 44_100
        val start = ((STEP_SECONDS - 0.1) * rate).toLong()
        val count = (0.7 * rate).toInt()
        val into = FloatArray(count * StemPcm.STRIDE)
        val valid = BooleanArray(count)
        masks.stemsBlock(start, rate, count, into, valid)
        assertTrue(valid.all { it })
        val first = into[0]
        val last = into[(count - 1) * StemPcm.STRIDE]
        assertTrue(first > 0.49f, "before overlap $first")
        assertTrue(last < -0.49f, "after overlap $last")
        var worstStep = 0f
        var sawMiddle = false
        for (i in 1 until count) {
            val step = kotlin.math.abs(into[i * StemPcm.STRIDE] - into[(i - 1) * StemPcm.STRIDE])
            worstStep = maxOf(worstStep, step)
            if (kotlin.math.abs(into[i * StemPcm.STRIDE]) < 0.01f) sawMiddle = true
        }
        assertTrue(sawMiddle, "crossfade never passed through zero")
        assertTrue(worstStep < 0.001f, "discontinuity $worstStep")
        // A frame no window covers is marked invalid for the caller's fallback.
        val farInto = FloatArray(StemPcm.STRIDE)
        val farValid = BooleanArray(1)
        masks.stemsBlock(10_000L * rate, rate, 1, farInto, farValid)
        assertFalse(farValid[0])
    }

    @Test
    fun `pcm only windows report buffer and measured speed without shares`() {
        // Fork v6: stem windows store no shares. Buffer accounting must run off
        // the PCM length, sharesAt must decline, and the session speed the hold
        // sizes itself from must appear once a window lands.
        val samples = StemSeparator.SEGMENT_SAMPLES
        val masks = TrackMasks { index ->
            TrackMasks.Result.Ready(
                Window(index * STEP_SECONDS, pcm = ShortArray(samples * StemPcm.STRIDE), pcmSamples = samples),
            )
        }
        assertEquals(null, masks.measuredSpeed)
        repeat(3) { masks.step() }
        assertEquals(2 * STEP_SECONDS + samples / TrackMasks.MODEL_RATE, masks.bufferedAheadSeconds, 1e-6)
        assertEquals(null, answer(masks, 5.0))
        val speed = masks.measuredSpeed
        assertTrue(speed != null && speed > 0.0, "measured speed $speed")
    }

    @Test
    fun `follows a window's real start and maps bins across sample rates`() {
        // The decoder landed 0.5 s early; frame 0 is at 0.5 s of track time. Stem 0, channel 0.
        val cells = cells().also { m ->
            for (b in 0 until bins) m[b * frames + 0] = (b % 200).toByte()
        }
        val masks = TrackMasks { TrackMasks.Result.Ready(Window(0.5, StemSeparator.Stems(cells, frames))) }
        masks.step()
        val into = FloatArray(StemSeparator.STEMS * bins)
        assertTrue(masks.sharesAt(24_000, 48_000, 0, into))
        // Sink bin 1000 at 48 kHz is model bin round(1000 * 48000 / 44100) = 1088.
        assertEquals(1088 % 200 / 255f, into[1000], 1e-6f)
    }

    @Test
    fun `cached windows do not inflate the measured speed`() {
        // Fork v7: a window off the stem cache costs no inference; counting it
        // as preparation speed would shrink the hold target and re-pause the
        // first song that is not cached.
        val samples = StemSeparator.SEGMENT_SAMPLES
        val masks = TrackMasks { index ->
            TrackMasks.Result.Ready(
                Window(index * STEP_SECONDS, pcm = ShortArray(samples * StemPcm.STRIDE), pcmSamples = samples),
                fromCache = true,
            )
        }
        repeat(3) { masks.step() }
        assertEquals(null, masks.measuredSpeed)
        assertEquals(null, masks.planningSpeed)
        assertTrue(masks.bufferedAheadSeconds > 20.0)
    }
}
