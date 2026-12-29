package com.music.bitchord.playback.karaoke

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import com.music.bitchord.BuildConfig
import com.music.bitchord.playback.smart.AutomixModels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How this phone runs Karaoke. The stem separator ([StemSeparator]) works a 7.8 s segment
 * of a song ahead of the playhead in ~0.85 GB and has to stay ahead of playback: a fast
 * phone does that with room to spare, a slower one can't keep up, and one with little
 * memory would have the app killed under it. Every other phone gets [Engine.Vocals]
 * instead: Automix's open-unmix vocal model, which finds only the voice but runs a
 * segment in a few hundred milliseconds on any phone, and is usually on disk already.
 *
 * Two steps. A phone short of memory or cores never tries the stems ([mayRun]), before
 * its user downloads a model it can't use. Any other phone is timed on its first full
 * windows ([record]): first on [THREADS] threads, and if that falls short, once more on
 * [MORE_THREADS] (worth it where the work spreads over more big cores, as on a Snapdragon
 * 888 or 8 Gen 1; on a Galaxy S25 two were already as fast as four). One that prepares song
 * faster than [MIN_SPEED] times real time keeps the stems on the faster thread count; a
 * slower one has its stem model deleted and moves to [Engine.Vocals]. The verdict is kept
 * until the app is updated, since a new version may run the model faster.
 */
object KaraokeDevice {
    enum class Verdict { Unknown, Capable, TooSlow }

    /** What Karaoke runs on: the four stems, or the vocals alone. */
    enum class Engine { Stems, Vocals }

    private val _verdict = MutableStateFlow(Verdict.Unknown)
    val verdict: StateFlow<Verdict> = _verdict.asStateFlow()

    private val _engine = MutableStateFlow(Engine.Vocals)
    val engine: StateFlow<Engine> = _engine.asStateFlow()

    /** [engine] is [Engine.Vocals], for the player's sliders and Settings' line. */
    private val _vocalsOnly = MutableStateFlow(true)
    val vocalsOnly: StateFlow<Boolean> = _vocalsOnly.asStateFlow()

    /** One check this phone failed for the stems, with what it measured, for Settings to say. */
    sealed interface Shortfall {
        /** Android counts it a low-memory device ([ActivityManager.isLowRamDevice]). */
        data object LowRamDevice : Shortfall
        /** The memory it reports, short of [MIN_MEMORY_BYTES]. */
        data class Memory(val bytes: Long) : Shortfall
        /** Its cores, short of [MIN_CORES]. */
        data class Cores(val count: Int) : Shortfall
        /** It runs 32-bit apps only. */
        data object Not64Bit : Shortfall
        /**
         * Timed too slow: its best [speed] (times real time, null when an older version timed
         * it and kept no figure) on [threads] threads, short of [MIN_SPEED].
         */
        data class TooSlow(val speed: Double?, val threads: Int) : Shortfall
    }

    /** Why this phone runs Karaoke on the vocals alone; empty while it runs the stems. */
    private val _shortfalls = MutableStateFlow<List<Shortfall>>(emptyList())
    val shortfalls: StateFlow<List<Shortfall>> = _shortfalls.asStateFlow()

    /** What [install] found wanting in the hardware; empty is [mayRun]. */
    private var hardware: List<Shortfall> = emptyList()

    /** The best speed timed so far and its threads, for [Shortfall.TooSlow]. */
    private var bestSpeed: Double? = null
    private var bestThreads = THREADS

    /**
     * Fork v6: the last measured preparation speed (song seconds per real second),
     * kept across app versions so the buffer hold can size its first target from
     * this phone's real pace before any window of the new version has landed.
     * Updated (smoothed) on every timed window; null until one ever has.
     */
    @Volatile var speedEstimate: Double? = null
        private set

    /** [MIN_SPEED], for Settings to quote. */
    const val REQUIRED_SPEED = 0.0 // Fork v2: no speed gate; playback is held to build a buffer instead (PlaybackService).
    /** The memory the stems need, as a phone's spec sheet would put it. */
    const val REQUIRED_MEMORY_GB = 8
    /** [MIN_CORES], for Settings to quote. */
    const val REQUIRED_CORES = 8

    /** Karaoke can't run here at all: the analysis library the vocal model needs is missing. */
    private val _unsupported = MutableStateFlow(false)
    val unsupported: StateFlow<Boolean> = _unsupported.asStateFlow()

    /** Whether this phone may try the stems at all; settles at [install], false until then. */
    @Volatile var mayRun = false
        private set

    /** The threads the stem separator runs on; auto-tuned per device since fork v7. */
    @Volatile var stemThreads = THREADS
        private set

    /**
     * Fork v7: measured preparation speed per thread count on this phone, so
     * the separator can settle on the count this Tensor actually likes instead
     * of a guess. a slower phone measured 0.87x on 2 threads and below 1x on 4 in
     * different moments; only same-device timings over real windows settle it.
     */
    private val threadSpeeds = mutableMapOf<Int, Double>()
    private val threadSamples = mutableMapOf<Int, Int>()

    private var prefs: SharedPreferences? = null

    fun install(context: Context) {
        val manager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also { manager?.getMemoryInfo(it) }
        val cores = Runtime.getRuntime().availableProcessors()
        hardware = buildList {
            // No ActivityManager at all says nothing about the phone; it is turned away as
            // short of memory, since that is what couldn't be read.
            if (manager == null) add(Shortfall.Memory(0L))
            if (manager?.isLowRamDevice == true) add(Shortfall.LowRamDevice)
            if (manager != null && memory.totalMem < MIN_MEMORY_BYTES) add(Shortfall.Memory(memory.totalMem))
            if (cores < MIN_CORES) add(Shortfall.Cores(cores))
            if (Build.SUPPORTED_64_BIT_ABIS.isEmpty()) add(Shortfall.Not64Bit)
        }
        mayRun = hardware.isEmpty()
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).also { prefs = it }
        // A verdict reached under older rules is forgotten once, whatever the version code: a
        // phone turned away by them (before the second try on more threads, or with the
        // session's opening counted against it) is timed afresh, and only fails on these.
        if (stored.getInt(KEY_RULES, 0) < RULES) {
            stored.edit().clear().putInt(KEY_RULES, RULES).apply()
            Log.i(TAG, "verdict from older rules dropped: timing again")
        }
        // Timed again when the app or the model changes: either may run faster.
        val timedHere = stored.getInt(KEY_VERSION, -1) == BuildConfig.VERSION_CODE &&
            stored.getString(KEY_MODEL, null) == AutomixModels.STEMS.fileName
        _verdict.value = if (timedHere) {
            Verdict.entries.getOrNull(stored.getInt(KEY_VERDICT, 0)) ?: Verdict.Unknown
        } else {
            Verdict.Unknown
        }
        for (candidate in THREAD_CANDIDATES) {
            stored.getFloat(KEY_THREAD_SPEED + candidate, -1f).takeIf { it > 0f }?.let {
                threadSpeeds[candidate] = it.toDouble()
            }
            threadSamples[candidate] = stored.getInt(KEY_THREAD_SAMPLES + candidate, 0)
        }
        stemThreads = chooseThreads()
        bestSpeed = stored.getFloat(KEY_SPEED, -1f).takeIf { timedHere && it > 0f }?.toDouble()
        // The speed estimate deliberately survives version changes (fork v6): a new
        // build's first buffer target should still know this phone's pace. It is
        // only an estimate for sizing the wait, never a gate.
        speedEstimate = stored.getFloat(KEY_SPEED, -1f).takeIf { it > 0f }?.toDouble()
        bestThreads = if (timedHere) stored.getInt(KEY_SPEED_THREADS, THREADS) else THREADS
        settleEngine()
        Log.i(TAG, "memory ${memory.totalMem / 1_000_000} MB, ${Runtime.getRuntime().availableProcessors()} cores: " +
            "may run $mayRun, verdict ${_verdict.value} on $stemThreads threads, engine ${_engine.value}")
    }

    /**
     * A full stem window's timing: [audioSeconds] of song prepared in [millis] on [threads].
     * Settles the verdict the first time it can; returns it. [Verdict.Unknown] means
     * time the next window again, on [stemThreads] threads.
     */
    fun record(audioSeconds: Double, millis: Long, threads: Int): Verdict {
        val speed = audioSeconds * 1000.0 / millis.coerceAtLeast(1)
        // Fork v6: every timed window refreshes the speed estimate the buffer
        // hold sizes itself from, not just the first one that settled the verdict.
        val previousEstimate = speedEstimate
        // Fork v7: fall fast, rise slow. The estimate sizes the buffer hold,
        // and an optimistic estimate is what re-pauses a song mid-session.
        speedEstimate = when {
            previousEstimate == null -> speed
            speed < previousEstimate -> previousEstimate * 0.4 + speed * 0.6
            else -> previousEstimate * 0.8 + speed * 0.2
        }
        val previousThreadSpeed = threadSpeeds[threads]
        threadSpeeds[threads] =
            if (previousThreadSpeed == null) speed else previousThreadSpeed * 0.6 + speed * 0.4
        threadSamples[threads] = (threadSamples[threads] ?: 0) + 1
        prefs?.edit()
            ?.putFloat(KEY_THREAD_SPEED + threads, threadSpeeds[threads]!!.toFloat())
            ?.putInt(KEY_THREAD_SAMPLES + threads, threadSamples[threads]!!)
            ?.apply()
        if (_verdict.value != Verdict.Unknown) {
            prefs?.edit()
                ?.putFloat(KEY_SPEED, speedEstimate!!.toFloat())
                ?.putInt(KEY_SPEED_THREADS, threads)
                ?.apply()
            return _verdict.value
        }
        if (speed > (bestSpeed ?: 0.0)) {
            bestSpeed = speed
            bestThreads = threads
        }
        // Fork v2 (a mid-range phone, measured below 1x on 4 threads): the stems are forced
        // whatever the timing says. Slower than real time is handled by holding
        // playback until a large buffer of masks is ready, and re-holding if it
        // drains, rather than by dropping to the vocals-only engine.
        val verdict = Verdict.Capable
        Log.i(TAG, "separated ${"%.1f".format(audioSeconds)} s in $millis ms on $threads threads " +
            "(${"%.2f".format(speed)}x): $verdict")
        if (verdict == Verdict.Unknown) return verdict
        _verdict.value = verdict
        settleEngine()
        prefs?.edit()
            ?.putInt(KEY_VERDICT, verdict.ordinal)
            ?.putInt(KEY_THREADS, stemThreads)
            ?.putFloat(KEY_SPEED, (speedEstimate ?: bestSpeed ?: 0.0).toFloat())
            ?.putInt(KEY_SPEED_THREADS, bestThreads)
            ?.putInt(KEY_VERSION, BuildConfig.VERSION_CODE)
            ?.putString(KEY_MODEL, AutomixModels.STEMS.fileName)
            ?.apply()
        return verdict
    }

    /**
     * Fork v7: picks the thread count for the next karaoke track. Candidates
     * with too few measured windows are explored first (one track each, in an
     * order that starts from the known-good 4), then the fastest measured
     * count wins. Exploration rides on real songs the user was going to karaoke
     * anyway, so it adds no wait of its own; a slower candidate costs one
     * song a slightly longer hold and is then left alone. Android exposes no
     * CPU affinity to apps (no sched_setaffinity in android.system.Os), so
     * thread count plus priority is the lever there is for the Tensor's
     * big/mid/little mix.
     */
    @Synchronized
    fun chooseThreads(): Int {
        val unexplored = THREAD_CANDIDATES.firstOrNull { (threadSamples[it] ?: 0) < MIN_THREAD_SAMPLES }
        val chosen = unexplored
            ?: THREAD_CANDIDATES.maxByOrNull { threadSpeeds[it] ?: 0.0 }
            ?: THREADS
        if (chosen != stemThreads) {
            Log.i(TAG, "karaoke threads $stemThreads -> $chosen " +
                "(measured " + THREAD_CANDIDATES.joinToString {
                    "$it:" + (threadSpeeds[it]?.let { v -> "%.2fx".format(v) } ?: "?") +
                        "/${threadSamples[it] ?: 0}"
                } + ")")
        }
        stemThreads = chosen
        return chosen
    }

    /** The vocal model couldn't run here either (no analysis library): Karaoke is out of reach. */
    fun markUnsupported() {
        if (_unsupported.value) return
        Log.w(TAG, "the vocal model can't run here: Karaoke unsupported")
        _unsupported.value = true
    }

    private fun settleEngine() {
        val engine = if (mayRun) Engine.Stems else Engine.Vocals // Fork v2: stems forced, see record().
        _engine.value = engine
        _vocalsOnly.value = engine == Engine.Vocals
        _shortfalls.value = when {
            engine == Engine.Stems -> emptyList()
            hardware.isNotEmpty() -> hardware
            else -> listOf(Shortfall.TooSlow(bestSpeed, bestThreads))
        }
    }

    private const val TAG = "KaraokeDevice"
    private const val PREFS = "karaoke_device"
    private const val KEY_VERDICT = "verdict"
    private const val KEY_THREADS = "threads"
    private const val KEY_SPEED = "speed"
    private const val KEY_SPEED_THREADS = "speed_threads"
    private const val KEY_VERSION = "version"
    private const val KEY_MODEL = "model"
    private const val KEY_RULES = "rules"
    private const val KEY_THREAD_SPEED = "thread_speed_"
    private const val KEY_THREAD_SAMPLES = "thread_samples_"

    /** Thread counts worth trying on a big/mid/little SoC, known-good first. */
    private val THREAD_CANDIDATES = listOf(4, 3, 5, 2)

    /** Windows per candidate before its speed is trusted for the choice. */
    private const val MIN_THREAD_SAMPLES = 6

    /** The rules a stored verdict was reached by; raise it to have every phone timed again. */
    private const val RULES = 4

    /** An 8 GB phone reports a little under 8e9 bytes, what the system keeps for itself taken off. */
    private const val MIN_MEMORY_BYTES = 7_000_000_000L
    private const val MIN_CORES = 8

    /** On a Galaxy S25 one thread ran a segment at 1.8x real time, two at 3x, and four were no faster than two. */
    const val THREADS = 4
    const val MORE_THREADS = 4

    /**
     * How much faster than playback Karaoke has to prepare song on its first, cool window.
     * Minutes of it heat a phone up: a Galaxy S25 charging at the same time slowed to ~55%
     * of its first window's speed. A phone has to stay above 1x through that, so its first
     * window has to manage nearly twice playback.
     */
    private const val MIN_SPEED = REQUIRED_SPEED
}
