package com.music.bitchord.playback.karaoke

import com.music.bitchord.playback.KaraokeMaskSource
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * One track's stems, worked out a model segment at a time just ahead of where the sink is
 * asking, and let go of once it has passed them.
 *
 * Window `k` covers [STEP_SECONDS]` * k` for ~7.8 s (the model's fixed segment), so each
 * overlaps the next by ~0.5 s. The edges of a segment are the least trustworthy part of its
 * stems, so a frame reads the earlier window until [EDGE_SECONDS] into the overlap and the
 * later one after.
 *
 * A phone that falls behind (one heating up, or a seek) doesn't chase the playhead through
 * the window it is already in: it starts from the window the playhead will be in by the
 * time one is done, so the cut is back after one gap instead of trailing from then on.
 *
 * [step] does one unit of work (or none) and is driven by [KaraokeMasks] on its single
 * inference thread; [stemsBlock] and [sharesAt] are called from the audio thread.
 */
class TrackMasks(
    /** Windows kept ahead; the prewarmed next track gets fewer than the playing one. */
    @Volatile var lookaheadWindows: Int = LOOKAHEAD_WINDOWS,
    private val compute: (index: Int) -> Result,
) : KaraokeMaskSource {

    class Window(
        val startSeconds: Double,
        /**
         * Power shares, only on the vocals-only fallback engine (hardware that cannot
         * run the stem model). Fork v6's stem engine stores no shares at all.
         */
        val stems: StemSeparator.Stems? = null,
        /** The reconstructed stem waveforms ([StemPcm]), or null on the vocals-only engine. */
        val pcm: ShortArray? = null,
        val pcmSamples: Int = 0,
    ) {
        val endSeconds: Double
            get() = startSeconds + if (pcm != null) {
                pcmSamples / MODEL_RATE
            } else {
                (stems?.frames ?: 0) / MODEL_FPS
            }
        val pcmEndSeconds: Double get() = startSeconds + pcmSamples / MODEL_RATE
    }

    sealed interface Result {
        /** [fromCache] windows cost no inference and must not inflate the measured speed. */
        class Ready(val window: Window, val fromCache: Boolean = false) : Result
        /** The audio for it isn't on disk yet. */
        data object NotYet : Result
        data object PastEnd : Result
        data object Failed : Result
    }

    private val windows = ConcurrentHashMap<Int, Window>()
    @Volatile private var wantedSeconds = 0.0
    @Volatile private var lastIndex = Int.MAX_VALUE
    /** How long the last window took to work out, decode included. */
    @Volatile private var computeSeconds = 0.0

    /**
     * Fork v6: this session's measured preparation speed (song seconds per real
     * second, exponentially smoothed over computed windows), or null before the
     * first window lands. The buffer hold sizes its target from this instead of a
     * fixed quarter of the song, so a faster session waits less. Smoothing keeps
     * one slow window (a download stall, a thermal dip) from inflating the target,
     * and the hold's own safety margin covers the rest.
     */
    @Volatile var measuredSpeed: Double? = null
        private set

    /**
     * Fork v7: the speed the buffer hold should plan on — the pessimistic end
     * of recent windows rather than the smoothed mean. the user still saw re-holds
     * mid-session on the v6, whose 10% margin over the mean was eaten when a
     * later window ran slower than the early cool ones the mean remembered.
     * Planning on roughly the slowest quartile of the last few windows pays a
     * little more wait up front to not pause again mid-song.
     */
    @Volatile var planningSpeed: Double? = null
        private set

    private val recentSpeeds = ArrayDeque<Double>()

    @Volatile var failed = false
        private set

    /** Nothing more to compute: every window to the end of the track is done. */
    val ended: Boolean get() = neededIndices().none { it <= lastIndex && !windows.containsKey(it) }

    /** Where the player is, from the service, so windows are worked out ahead of it before the sink asks. */
    fun playheadAt(seconds: Double) {
        wantedSeconds = seconds
    }

    /** Whether the place the sink is at has its mask. */
    val ready: Boolean get() = windowFor(wantedSeconds) != null

    /**
     * Seconds of song from the playhead covered by an unbroken run of computed
     * windows; 0 while the playhead's own window isn't done. Fork v2 holds
     * playback until this is large enough for a slower-than-real-time phone.
     */
    val bufferedAheadSeconds: Double
        get() {
            if (!ready) return 0.0
            var k = floor(wantedSeconds / STEP_SECONDS).toInt()
            if (!windows.containsKey(k)) k -= 1
            if (!windows.containsKey(k)) return 0.0
            while (windows.containsKey(k + 1)) k += 1
            return (windows[k]!!.endSeconds - wantedSeconds).coerceAtLeast(0.0)
        }

    /** One window computed, or false when there was nothing to do (or nothing yet possible). */
    fun step(): Boolean {
        if (failed) return false
        val playing = indexAt(wantedSeconds)
        windows.keys.filter { it < playing }.forEach(windows::remove)
        val index = neededIndices().firstOrNull { it <= lastIndex && !windows.containsKey(it) } ?: return false
        val began = System.nanoTime()
        return when (val result = compute(index)) {
            is Result.Ready -> {
                windows[index] = result.window
                computeSeconds = (System.nanoTime() - began) / 1e9
                if (!result.fromCache && computeSeconds > 0) {
                    val speed = STEP_SECONDS / computeSeconds
                    val previous = measuredSpeed
                    measuredSpeed = if (previous == null) speed else previous * 0.6 + speed * 0.4
                    recentSpeeds.addLast(speed)
                    while (recentSpeeds.size > RECENT_SPEEDS) recentSpeeds.removeFirst()
                    val sorted = recentSpeeds.sorted()
                    val quartile = sorted[(sorted.size - 1) / 4]
                    planningSpeed = minOf(measuredSpeed ?: quartile, quartile)
                }
                true
            }
            Result.NotYet -> false
            Result.PastEnd -> { lastIndex = index - 1; false }
            Result.Failed -> { failed = true; false }
        }
    }

    override fun sharesAt(trackSample: Long, sampleRate: Int, channel: Int, into: FloatArray): Boolean {
        val seconds = trackSample.toDouble() / sampleRate
        wantedSeconds = seconds
        val window = windowFor(seconds) ?: return false
        // Stem-engine windows carry no shares since fork v6; only the vocals-only
        // fallback answers here.
        val stems = window.stems ?: return false
        val frame = ((seconds - window.startSeconds) * MODEL_FPS).roundToInt()
        if (frame !in 0 until stems.frames) return false
        // The cut's bins are at the stream's rate, the model's at 44.1 kHz: each takes the
        // model bin nearest its frequency.
        val scale = sampleRate / MODEL_RATE
        val bins = StemSeparator.BINS
        for (bin in 0 until bins) {
            val source = (bin * scale + 0.5).toInt().coerceAtMost(bins - 1)
            for (stem in 0 until StemSeparator.STEMS) {
                into[stem * bins + bin] = stems.share(stem, channel, source, frame) / 255f
            }
        }
        return true
    }

    /**
     * Fork v5: the reconstructed stem waveforms for [frames] output frames starting
     * at [startTrackSample] of a [sampleRate] stream. [into] is filled
     * `[frame][stem][channel]` in -1..1 and [valid] marks the frames a computed
     * window actually covers; uncovered frames are left for the caller to fall back
     * on. Where two windows overlap (~0.5 s) they are crossfaded with a smoothstep
     * across the whole overlap, so the join has no click and neither window's
     * least-trustworthy edge is ever heard alone. Positions between the model's
     * 44.1 kHz samples are linearly interpolated, which is also the resampling
     * when the stream runs at another rate.
     */
    override fun stemsBlock(
        startTrackSample: Long,
        sampleRate: Int,
        frames: Int,
        into: FloatArray,
        valid: BooleanArray,
    ) {
        for (i in 0 until frames) {
            valid[i] = false
            val seconds = (startTrackSample + i).toDouble() / sampleRate
            if (seconds < 0) continue
            wantedSeconds = seconds
            val k = floor(seconds / STEP_SECONDS).toInt()
            val own = windows[k]?.takeIf { it.pcm != null && seconds >= it.startSeconds && seconds < it.pcmEndSeconds }
            val earlier = windows[k - 1]?.takeIf {
                it.pcm != null && seconds >= it.startSeconds && seconds < it.pcmEndSeconds
            }
            val base = i * StemPcm.STRIDE
            when {
                own != null && earlier != null && own !== earlier -> {
                    val overlapStart = own.startSeconds
                    val overlapEnd = minOf(earlier.pcmEndSeconds, own.pcmEndSeconds)
                    val x = if (overlapEnd > overlapStart) {
                        ((seconds - overlapStart) / (overlapEnd - overlapStart)).coerceIn(0.0, 1.0)
                    } else 1.0
                    val w = (x * x * (3 - 2 * x)).toFloat()
                    for (j in 0 until StemPcm.STRIDE) {
                        into[base + j] = earlier.sampleAt(seconds, j) * (1f - w) + own.sampleAt(seconds, j) * w
                    }
                    valid[i] = true
                }
                own != null -> {
                    for (j in 0 until StemPcm.STRIDE) into[base + j] = own.sampleAt(seconds, j)
                    valid[i] = true
                }
                earlier != null -> {
                    for (j in 0 until StemPcm.STRIDE) into[base + j] = earlier.sampleAt(seconds, j)
                    valid[i] = true
                }
            }
        }
    }

    /** One `[stem][channel]` slot of this window's PCM at [seconds], interpolated. */
    private fun Window.sampleAt(seconds: Double, slot: Int): Float {
        val pcm = pcm ?: return 0f
        val pos = (seconds - startSeconds) * MODEL_RATE
        val index = floor(pos).toInt().coerceIn(0, (pcmSamples - 1).coerceAtLeast(0))
        val next = minOf(index + 1, (pcmSamples - 1).coerceAtLeast(0))
        val frac = (pos - index).toFloat().coerceIn(0f, 1f)
        val a = pcm[index * StemPcm.STRIDE + slot] / 32_767f
        val b = pcm[next * StemPcm.STRIDE + slot] / 32_767f
        return a + (b - a) * frac
    }

    /**
     * The window under the sink and the two after it, ~15 s of song in hand; or, with the
     * sink already past what is done, the three from where it will be once one more is.
     */
    private fun neededIndices(): IntRange {
        // Fork v2: always start at the playhead's own window, never skip ahead
        // of it. Playback is held while masks are missing, so the window under
        // the playhead is exactly the one that has to exist; skipping it (the
        // upstream chase-the-playhead behaviour) would leave a permanent gap.
        // Fork v6 stores only the reconstructed PCM per window (~5.5 MB), so
        // 11 windows are ~61 MB in hand — half the v5's shares-plus-PCM — and
        // still ~73 s of buffer at worst, past the 60 s hold ceiling, with the
        // previous window kept for the PCM crossfade. More windows would not
        // shorten the initial wait (the hold target is what gates resuming),
        // so the memory saving is taken instead.
        val first = indexAt(wantedSeconds)
        return first..first + (lookaheadWindows - 1).coerceAtLeast(0)
    }

    /** The window a frame at [seconds] reads, by index. */
    private fun indexAt(seconds: Double): Int = floor(seconds / STEP_SECONDS).toInt().let { k ->
        if (k > 0 && seconds - k * STEP_SECONDS < EDGE_SECONDS) k - 1 else k
    }

    private fun windowFor(seconds: Double): Window? {
        val k = floor(seconds / STEP_SECONDS).toInt()
        val own = windows[k]?.takeIf { seconds >= it.startSeconds && seconds < it.endSeconds }
        val earlier = windows[k - 1]?.takeIf { seconds >= it.startSeconds && seconds < it.endSeconds - EDGE_SECONDS }
        return if (own != null && (seconds - own.startSeconds >= EDGE_SECONDS || earlier == null)) own else earlier ?: own
    }

    companion object {
        const val STEP_SECONDS = 7.3
        const val LOOKAHEAD_WINDOWS = 11
        private const val RECENT_SPEEDS = 8
        const val EDGE_SECONDS = 0.25
        const val MODEL_RATE = StemSeparator.RATE
        const val MODEL_FPS = MODEL_RATE / StemSeparator.HOP
    }
}
