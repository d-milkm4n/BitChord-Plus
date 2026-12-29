package com.music.bitchord.playback.karaoke

import android.content.Context
import android.media.MediaDataSource
import android.net.Uri
import android.os.Process
import android.util.Log
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.smart.AudioDecoder
import com.music.bitchord.playback.smart.AutomixModels
import com.music.bitchord.playback.smart.LocalAudioSource
import com.music.bitchord.playback.smart.MelSpectrogram
import com.music.bitchord.playback.smart.VocalSpectrogram
import com.music.bitchord.playback.smart.VocalTracker
import com.music.bitchord.playback.karaoke.TrackMasks.Result
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap

/**
 * [TrackMasks] for the playing track and the next one, their stems worked out on one
 * background thread while Karaoke is on: by the stem separator, or on a phone too slow
 * for it by open-unmix's vocal mask ([KaraokeDevice.engine], [vocalStems]).
 *
 * Read from the very copy the player is reading: the cached rendition its URI resolves to,
 * or the local file. Automix may measure a lighter sibling rendition, but a mask is only any
 * use lined up sample for sample with the audio it is applied to, and another encode (let
 * alone another cut) is not that. Only bytes already on disk are read; a window the player
 * hasn't downloaded yet waits for it.
 */
class KaraokeMasks(context: Context) {
    data class Item(val id: String, val uri: Uri, val durationSeconds: Double)

    private val resolver = context.applicationContext.contentResolver

    /** Fork v7: stems from earlier sessions, so repeats skip inference. */
    val stemCache = StemCache(context)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val separator = StemSeparator(
        modelPath = { AutomixModels.path(AutomixModels.STEMS) },
        threads = { KaraokeDevice.stemThreads },
    )
    // One thread: a whole 22 s window ran in ~0.3 s on it, so a 7.8 s one is nothing.
    private val vocals = VocalTracker(
        modelPath = { AutomixModels.path(AutomixModels.VOCALS) },
        inferenceThreads = { 1 },
    )
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private var order: List<Pair<String, TrackMasks>> = emptyList()
    private var job: Job? = null

    /**
     * Fork v9: decode+resample of the next window, overlapped with this
     * window's inference. Decode used to sit serially in front of every
     * separation on the one inference thread; preparing window k+1 on its
     * own thread while k separates takes that slice out of the wait and
     * lifts the measured preparation speed the buffer hold plans on.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val decodeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val prepared = ConcurrentHashMap<String, Deferred<Prepared>>()
    private val notYetAt = ConcurrentHashMap<String, Long>()

    /** Bumped whenever the session should stay warm; see [stop]. */
    @Volatile private var warmGeneration = 0

    private sealed interface Prepared {
        class Done(val result: Result) : Prepared
        class Pcm(
            val left: FloatArray,
            val right: FloatArray,
            val realStart: Double,
            val samples: Int,
        ) : Prepared
    }

    /** True while Karaoke's model is still downloading. */
    @Volatile var awaitingModel = false
        private set

    /** Masks for [current] and [next], current worked first; any other track's are let go. */
    @Synchronized
    fun follow(current: Item?, next: Item?): Pair<TrackMasks?, TrackMasks?> {
        val held = order.toMap()
        order = listOfNotNull(current, next).distinctBy { it.id }.mapIndexed { position, item ->
            val track = held[item.id] ?: TrackMasks { index -> window(item, index) }
            // The playing track keeps the full lookahead; the prewarmed next
            // one gets fewer windows so two tracks in hand stay near the v6
            // memory instead of doubling it.
            track.lookaheadWindows =
                if (position == 0) TrackMasks.LOOKAHEAD_WINDOWS else NEXT_LOOKAHEAD_WINDOWS
            item.id to track
        }
        if (job?.isActive != true) job = scope.launch {
            while (isActive) {
                val tracks = synchronized(this@KaraokeMasks) { order.map { it.second } }
                if (tracks.isEmpty()) break
                // Fork v4/v6: while a window is being worked out, run at urgent
                // audio priority instead of the IO pool's default, so the scheduler
                // favours this thread (and the ONNX pool it spawns) over background
                // work and is likelier to place it on a big core. v4 used display
                // urgency; the user reported no noticeable heating on the v5, so v6
                // pushes one step harder — the audio thread itself runs in this
                // class too, and stem preparation is the thing he is waiting on.
                // Restored after every step: the thread goes back to the shared IO
                // pool, and the boost is only for the seconds Karaoke is actually
                // preparing song. It shortens the buffer wait at best; it cannot
                // change how the stems sound. Watch heat on longer sessions.
                val worked = try {
                    runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
                    stepInPriorityOrder(tracks)
                } finally {
                    runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT) }
                }
                if (!worked) delay(IDLE_MS)
            }
        }
        // A live session keeps the model warm; drop prepared decodes for
        // tracks no longer followed.
        warmGeneration++
        val liveIds = order.map { it.first }.toSet()
        prepared.keys.removeIf { key -> liveIds.none { key.startsWith("$it|") } }
        val byId = order.toMap()
        return current?.let { byId[it.id] } to next?.let { byId[it.id] }
    }

    /**
     * Fork v9: open the stem session before it is asked for — lyrics
     * opening is the tell that Karaoke is likely. No-op on the vocals
     * engine or while the model is still downloading (that download is
     * only forced by actually turning Karaoke on).
     */
    fun prewarm() {
        if (KaraokeDevice.engine.value != KaraokeDevice.Engine.Stems) return
        if (!AutomixModels.isReady(AutomixModels.STEMS)) return
        warmGeneration++
        scope.launch { separator.warmUp() }
    }

    /**
     * Fork v7: the playing track always prepares first. The next track only
     * prewarms while the current one has a deep cushion (or is fully done),
     * so prewarming can never be what drains the buffer into a re-hold; the
     * one window already in flight when the cushion thins is absorbed by it.
     */
    private fun stepInPriorityOrder(tracks: List<TrackMasks>): Boolean {
        val current = tracks.firstOrNull() ?: return false
        if (current.step()) return true
        val next = tracks.getOrNull(1) ?: return false
        if (!current.ended && current.bufferedAheadSeconds < PREWARM_CUSHION_SECONDS) return false
        return next.step()
    }

    /**
     * Karaoke is off: stop working and let every mask go. Fork v9: the
     * model session stays warm for a few minutes instead of closing on
     * the spot — turning Karaoke back on for the next song used to pay
     * the session opening again inside the first window's wait. It
     * closes after [WARM_KEEP_MS] unless a new session or a prewarm
     * claims it first; the memory is the price, bounded and temporary.
     */
    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
        order = emptyList()
        prepared.clear()
        val generation = ++warmGeneration
        // On the same single thread, so after any segment still running.
        scope.launch {
            delay(WARM_KEEP_MS)
            if (generation == warmGeneration) {
                separator.close()
                vocals.release()
            }
        }
    }

    private fun window(item: Item, index: Int): Result {
        val start = index * TrackMasks.STEP_SECONDS
        if (item.durationSeconds > 0 && start >= item.durationSeconds) return Result.PastEnd
        val engine = KaraokeDevice.engine.value
        if (engine == KaraokeDevice.Engine.Vocals) {
            // Moved off the stems mid-song: their ~0.85 GB goes now, not at stop().
            separator.close()
            if (!VocalSpectrogram.available) {
                KaraokeDevice.markUnsupported()
                return Result.Failed
            }
        }
        val model = if (engine == KaraokeDevice.Engine.Stems) AutomixModels.STEMS else AutomixModels.VOCALS
        if (!AutomixModels.isReady(model)) {
            // Forced, so a recent failure doesn't hold it back.
            awaitingModel = true
            AutomixModels.downloadKaraoke()
            return Result.NotYet
        }
        awaitingModel = false
        // Fork v7: a window separated in an earlier session comes straight
        // off disk — no decode, no inference, no wait. The key pins the exact
        // rendition, so another cut or quality can never be served by mistake.
        val cacheKey = if (engine == KaraokeDevice.Engine.Stems) {
            stemCache.keyFor(item.id, renditionKeyOf(item.uri), item.durationSeconds, model.fileName)
        } else {
            null
        }
        if (cacheKey != null) {
            stemCache.read(cacheKey, index, start)?.let {
                return Result.Ready(it, fromCache = true)
            }
        }
        val began = System.currentTimeMillis()
        // Fork v9: this window's decode may already be done (prefetched
        // during the previous separation); waiting for it here is the
        // only part that still counts against the wait.
        val prep = takePrepared(item, index)
        val pcmPrep = when (prep) {
            is Prepared.Done -> return prep.result
            is Prepared.Pcm -> prep
        }
        val left = pcmPrep.left
        val right = pcmPrep.right
        val realStart = pcmPrep.realStart
        val samples = pcmPrep.samples
        // Overlap the next window's decode with this separation.
        if (engine == KaraokeDevice.Engine.Stems) prefetch(item, index + 1, cacheKey)
        val frames = (samples - 1) / StemSeparator.HOP + 1
        if (engine == KaraokeDevice.Engine.Vocals) {
            val mask = vocals.mask(
                if (samples == left.size) left else left.copyOf(samples),
                if (samples == right.size) right else right.copyOf(samples),
                TrackMasks.MODEL_RATE,
            )
                ?: return Result.Failed.also { Log.w(TAG, "No vocal mask for ${item.id} window $index") }
            return Result.Ready(TrackMasks.Window(realStart, vocalStems(mask, frames)))
        }
        val prepared = System.currentTimeMillis() - began
        val result = separator.separate(
            if (samples == left.size) left else left.copyOf(samples),
            if (samples == right.size) right else right.copyOf(samples),
        )
            ?: return Result.Failed.also { Log.w(TAG, "No stems for ${item.id} window $index") }
        // The first full windows decide whether this phone can keep up (KaraokeDevice): each
        // takes the playhead TrackMasks.STEP_SECONDS further, and costs its decode as well as
        // the model, but not the session's one-off opening. One that can't loses the stem
        // model and goes on with the vocals alone; this window's stems still play.
        if (samples >= StemSeparator.SEGMENT_SAMPLES * 0.9 &&
            KaraokeDevice.record(TrackMasks.STEP_SECONDS, prepared + result.millis, result.threads) ==
            KaraokeDevice.Verdict.TooSlow
        ) {
            separator.close()
            AutomixModels.deleteStems()
        }
        val window = TrackMasks.Window(realStart, pcm = result.pcm, pcmSamples = result.pcmSamples)
        if (cacheKey != null) {
            // Written beside inference, never on its thread: packing a window
            // must not delay the next one the user is waiting on.
            cacheScope.launch {
                stemCache.write(cacheKey, index, window)
                stemCache.prune(keepKey = cacheKey)
            }
        }
        return Result.Ready(window)
    }

    private fun preparedKey(item: Item, index: Int): String = "${item.id}|$index|${item.uri}"

    private fun takePrepared(item: Item, index: Int): Prepared {
        val key = preparedKey(item, index)
        val deferred = prepared.remove(key)
        val result = if (deferred != null) {
            runBlocking { deferred.await() }
        } else {
            prepare(item, index)
        }
        return result
    }

    /** Decode+resample one window; the part that can overlap inference. */
    private fun prepare(item: Item, index: Int): Prepared {
        // Audio not downloaded yet: don't re-decode the partial copy
        // several times a second while waiting for bytes.
        val key = preparedKey(item, index)
        val last = notYetAt[key] ?: 0L
        if (System.currentTimeMillis() - last < NOT_YET_BACKOFF_MS) {
            return Prepared.Done(Result.NotYet)
        }
        val start = index * TrackMasks.STEP_SECONDS
        val copy = copyOf(item.uri) ?: return Prepared.Done(Result.NotYet)
        val end = start + WINDOW_SECONDS
        val decoded = copy.open()?.use { AudioDecoder.decodeRegionStereo(it, start, end) }
            ?: return Prepared.Done(
                if (!copy.complete) Result.NotYet
                else if (index > 0) Result.PastEnd else Result.Failed,
            )
        val (pcm, realStart) = decoded
        val left = MelSpectrogram.resample(pcm.left, pcm.sampleRate, TrackMasks.MODEL_RATE)
            ?: return Prepared.Done(Result.Failed)
        val right = MelSpectrogram.resample(pcm.right, pcm.sampleRate, TrackMasks.MODEL_RATE)
            ?: return Prepared.Done(Result.Failed)
        val wanted = ((minOf(end, item.durationSeconds.takeIf { it > 0 } ?: end) - realStart) *
            TrackMasks.MODEL_RATE).toInt()
        // Short of what was asked for with more still to download: the rest isn't on disk yet.
        if (!copy.complete && left.size < wanted * 0.98) return Prepared.Done(Result.NotYet)
        val samples = minOf(left.size, StemSeparator.SEGMENT_SAMPLES)
        if (samples == 0) {
            return Prepared.Done(if (index > 0) Result.PastEnd else Result.Failed)
        }
        return Prepared.Pcm(left, right, realStart, samples)
    }

    /**
     * Fork v9: start window [index]'s decode now, beside the separation
     * about to run. A stem-cached window needs no decode, so it is not
     * prefetched; a NotYet result is dropped so the window retries when
     * its turn comes.
     */
    private fun prefetch(item: Item, index: Int, cacheKey: String?) {
        val start = index * TrackMasks.STEP_SECONDS
        if (item.durationSeconds > 0 && start >= item.durationSeconds) return
        val key = preparedKey(item, index)
        if (prepared.containsKey(key)) return
        if (cacheKey != null && stemCache.has(cacheKey, index)) return
        val deferred = decodeScope.async {
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
            try {
                prepare(item, index)
            } finally {
                runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT) }
            }
        }
        prepared[key] = deferred
        deferred.invokeOnCompletion {
            val done = runCatching { deferred.getCompletionExceptionOrNull() }.getOrNull()
            if (done != null) prepared.remove(key, deferred)
        }
    }

    /** Names the exact copy the player is reading, for the stem cache key. */
    private fun renditionKeyOf(uri: Uri): String =
        if (LocalAudioSource.isLocal(uri)) "local:$uri" else AudioCache.cacheKeyOf(uri)

    private class Copy(val complete: Boolean, val open: () -> MediaDataSource?)

    private fun copyOf(uri: Uri): Copy? {
        if (LocalAudioSource.isLocal(uri)) return Copy(complete = true) { LocalAudioSource.open(resolver, uri) }
        val key = AudioCache.cacheKeyOf(uri)
        val rendition = AudioCache.renditionsOf(uri).firstOrNull { it.key == key } ?: return null
        return Copy(rendition.isComplete) { AudioCache.renditionDataSource(uri, rendition) }
    }

    companion object {
        private const val TAG = "KaraokeMasks"
        private const val IDLE_MS = 250L
        private const val WINDOW_SECONDS = StemSeparator.SEGMENT_SECONDS

        /** Windows prewarmed for the next track (~44 s, ~33 MB of PCM). */
        private const val NEXT_LOOKAHEAD_WINDOWS = 6

        /** Current-track cushion required before the next track may prewarm. */
        private const val PREWARM_CUSHION_SECONDS = 40.0

        /** Fork v9: how long the stem session stays warm after Karaoke off. */
        private const val WARM_KEEP_MS = 180_000L
        private const val NOT_YET_BACKOFF_MS = 750L
    }
}
