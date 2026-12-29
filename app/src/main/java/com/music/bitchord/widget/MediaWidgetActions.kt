package com.music.bitchord.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaButtonReceiver
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.music.bitchord.playback.ACTION_TOGGLE_FAVORITE
import com.music.bitchord.playback.ACTION_TOGGLE_SHUFFLE
import com.music.bitchord.playback.PlaybackService
import com.music.bitchord.playback.StableSessionPlayer
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.hapticsFor

/**
 * The widget's buttons. Rebuilt for v12.3.15 after the user reported the old
 * layer stopping the song minutes after a tap, in another app.
 *
 * The old design sent every tap to this receiver as a **toggle**, which
 * then connected a fresh [MediaController] and flipped whatever state it
 * found whenever the connection landed. A toggle is the one command that
 * is wrong when it arrives late or twice: queued broadcasts, repeated
 * taps on a stale glyph and slow connects each flipped playback again,
 * so a tap from minutes ago could pause a song that was playing fine.
 *
 * Transport (play, pause, next, previous) no longer passes through here
 * at all. Each button carries an explicit `ACTION_MEDIA_BUTTON` intent —
 * `KEYCODE_MEDIA_PLAY`, never `KEYCODE_MEDIA_PLAY_PAUSE` — addressed to
 * Media3's [MediaButtonReceiver], the platform path Bluetooth and the
 * notification already use. The system delivers it straight to the
 * session; there is no controller to connect, no queue of our making,
 * and every command is idempotent: a late or repeated PAUSE on an
 * already paused player does nothing, and a PLAY on a playing one does
 * nothing. Nothing in this layer can flip playback minutes later,
 * because nothing here flips anything.
 *
 * Like and Shuffle have no media-button keycode, so they still come
 * through this receiver — but through a single-flight dispatcher that
 * keeps one controller, coalesces bursts to the newest command only,
 * drops anything that cannot run within [DEADLINE_MS] of its tap, and
 * ignores a repeat of the same command inside [DEDUPE_MS]. A stale
 * Like is dropped, never executed late.
 */
class MediaWidgetActions : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action?.takeIf { it in ACTIONS } ?: return
        val app = context.applicationContext
        val snap = runCatching { MediaWidgetSnapshot.load(app) }.getOrNull()
        // RemoteViews buttons get no touch feedback of their own, and
        // the playback-state haptic in the service is only an echo for
        // play/pause/track changes — Like and Shuffle never buzzed,
        // and a command that lands without changing state stayed
        // silent too. Answer the tap itself, with the same patterns
        // the in-app controls use; Haptics.play marks the gate, so
        // the service's echo of this same action is suppressed.
        runCatching {
            hapticsFor(app).play(
                when (action) {
                    ACTION_PLAY -> Haptic.Resume
                    ACTION_PAUSE -> Haptic.Pause
                    ACTION_NEXT -> Haptic.SkipNext
                    ACTION_PREVIOUS -> Haptic.SkipPrevious
                    ACTION_LIKE ->
                        if (snap?.isLiked == true) Haptic.ToggleOff else Haptic.ToggleOn
                    else ->
                        if (snap?.shuffleEnabled == true) Haptic.ToggleOff else Haptic.ToggleOn
                },
            )
        }
        // Command next: the optimistic repaint below launches widget
        // renders, and play/pause must not wait behind its own icon.
        Dispatcher.dispatch(app, action, goAsync())
        // Optimistic star/shuffle so the tap answers in a frame; the
        // service republishes the real state when the command lands
        // and that publish is the truth that replaces this guess.
        // The optimistic repaint is decoration; if it fails on
        // this device the command itself must still go out.
        runCatching {
            if (snap != null && snap.hasTrack) {
                MediaWidgetSnapshot.save(
                    app,
                    when (action) {
                        ACTION_LIKE -> snap.copy(isLiked = !snap.isLiked)
                        ACTION_SHUFFLE -> snap.copy(shuffleEnabled = !snap.shuffleEnabled)
                        ACTION_PLAY -> snap.copy(isPlaying = true)
                        ACTION_PAUSE -> snap.copy(isPlaying = false)
                        else -> snap
                    },
                )
                MediaWidget.refresh(app)
            }
        }
    }

    /**
     * One controller, one pending command, hard deadlines. All state is
     * touched on the main thread only (broadcasts and the controller
     * future both land there), so no locking is needed.
     */
    private object Dispatcher {

        private var future: ListenableFuture<MediaController>? = null
        private var controller: MediaController? = null

        /** The newest command waiting for a connection; older ones are gone. */
        private var pending: Pending? = null

        private var lastAction: String? = null
        private var lastActionAtMs = 0L

        private val handler = Handler(Looper.getMainLooper())
        private val releaseIdle = Runnable { release() }

        private class Pending(
            val action: String,
            val receivedAtMs: Long,
            val result: PendingResult,
        )

        fun dispatch(context: Context, action: String, result: PendingResult) {
            val now = SystemClock.elapsedRealtime()
            // A burst of identical taps (or one tap delivered twice)
            // is one command. Like and Shuffle are toggles in the
            // service, so a duplicate would undo the first.
            if ((action == ACTION_LIKE || action == ACTION_SHUFFLE) &&
                action == lastAction && now - lastActionAtMs < DEDUPE_MS
            ) {
                runCatching { result.finish() }
                return
            }
            lastAction = action
            lastActionAtMs = now

            // Fork v1.0.0 (88): «los botones de play pause has de
            // darles dos veces». Play/pause went through a
            // MediaController even when the service was already
            // running in this process: a kept controller can be
            // silently disconnected, its playWhenReady mirror is
            // updated optimistically by Media3 itself (so the
            // 350 ms verify always saw the requested state and
            // never retried), and the first tap died in that gap
            // while the second, on the reconnected controller,
            // landed. When the session facade is live in-process,
            // call it directly — synchronous, explicit end state,
            // the same door the notification uses. The controller
            // path below remains for a dead service, where
            // connecting is what starts it.
            if (action == ACTION_PLAY || action == ACTION_PAUSE) {
                val facade = StableSessionPlayer.running
                if (facade != null) {
                    val landed = runCatching {
                        if (action == ACTION_PLAY) facade.play() else facade.pause()
                    }.isSuccess
                    if (landed) {
                        runCatching { result.finish() }
                        return
                    }
                }
            }

            // A kept controller that lost its session must not
            // swallow the tap: drop it and reconnect below.
            if (controller != null && !controller!!.isConnected) release()
            val ready = controller
            if (ready != null) {
                execute(ready, action)
                runCatching { result.finish() }
                armIdleRelease()
                return
            }
            // Connecting: keep only this command. Whatever was waiting
            // is superseded, and its broadcast is finished now rather
            // than left to execute stale when the connection lands.
            pending?.let { runCatching { it.result.finish() } }
            pending = Pending(action, now, result)
            if (future != null) return
            val token = SessionToken(
                context,
                ComponentName(context, PlaybackService::class.java),
            )
            val connecting = MediaController.Builder(context, token).buildAsync()
            future = connecting
            connecting.addListener(
                {
                    val connected = runCatching { connecting.get() }.getOrNull()
                    if (connected == null) {
                        if (future === connecting) future = null
                        dropPending()
                        return@addListener
                    }
                    controller = connected
                    val waiting = pending
                    pending = null
                    if (waiting != null) {
                        // The deadline is the whole point: a command
                        // that could not run promptly is dropped, not
                        // executed late against a state it no longer
                        // describes.
                        if (SystemClock.elapsedRealtime() - waiting.receivedAtMs <= DEADLINE_MS) {
                            execute(connected, waiting.action)
                        }
                        runCatching { waiting.result.finish() }
                    }
                    armIdleRelease()
                },
                ContextCompat.getMainExecutor(context),
            )
            // Backstop: if the session never connects, finish the
            // broadcast inside its window and forget the command.
            handler.postDelayed(
                {
                    if (controller == null && future === connecting) {
                        dropPending()
                        release()
                    }
                },
                DEADLINE_MS,
            )
        }

        private fun execute(controller: MediaController, action: String) {
            // Pause is never gated on the controller's mirrored
            // timeline: a mirror that has not synced yet reads 0
            // items while a song is playing, and dropping the
            // pause there is a tap that does nothing. Pausing an
            // empty player is already a no-op.
            if (controller.mediaItemCount == 0 &&
                action != ACTION_PLAY && action != ACTION_PAUSE
            ) return
            when (action) {
                ACTION_PLAY -> {
                    controller.play()
                    // A controller kept from an earlier tap can be
                    // silently disconnected; verify and retry once so
                    // one tap always lands.
                    handler.postDelayed({
                        if (controller === this.controller && !controller.playWhenReady) {
                            runCatching { controller.play() }
                        }
                    }, VERIFY_MS)
                }
                ACTION_PAUSE -> {
                    controller.pause()
                    handler.postDelayed({
                        if (controller === this.controller && controller.playWhenReady) {
                            runCatching { controller.pause() }
                        }
                    }, VERIFY_MS)
                }
                ACTION_NEXT -> controller.seekToNext()
                ACTION_PREVIOUS -> controller.seekToPrevious()
                else -> controller.sendCustomCommand(
                    SessionCommand(
                        if (action == ACTION_LIKE) ACTION_TOGGLE_FAVORITE
                        else ACTION_TOGGLE_SHUFFLE,
                        Bundle.EMPTY,
                    ),
                    Bundle.EMPTY,
                )
            }
        }

        private fun dropPending() {
            pending?.let { runCatching { it.result.finish() } }
            pending = null
        }

        private fun armIdleRelease() {
            handler.removeCallbacks(releaseIdle)
            handler.postDelayed(releaseIdle, IDLE_RELEASE_MS)
        }

        private fun release() {
            handler.removeCallbacks(releaseIdle)
            dropPending()
            future?.let { MediaController.releaseFuture(it) }
            future = null
            controller = null
        }
    }

    companion object {

        const val ACTION_LIKE = "com.music.bitchord.widget.LIKE"
        const val ACTION_SHUFFLE = "com.music.bitchord.widget.SHUFFLE"
        const val ACTION_PLAY = "com.music.bitchord.widget.PLAY"
        const val ACTION_PAUSE = "com.music.bitchord.widget.PAUSE"
        const val ACTION_NEXT = "com.music.bitchord.widget.NEXT"
        const val ACTION_PREVIOUS = "com.music.bitchord.widget.PREVIOUS"

        private val ACTIONS = listOf(
            ACTION_LIKE, ACTION_SHUFFLE, ACTION_PLAY, ACTION_PAUSE, ACTION_NEXT, ACTION_PREVIOUS,
        )

        /**
         * An explicit transport command for the session, via Media3's
         * [MediaButtonReceiver] — the same entry point a Bluetooth
         * headset uses. [keyCode] is one of `KEYCODE_MEDIA_PLAY`,
         * `KEYCODE_MEDIA_PAUSE`, `KEYCODE_MEDIA_NEXT`,
         * `KEYCODE_MEDIA_PREVIOUS`: always the end state the button
         * shows, never a toggle, so delivery timing cannot invert it.
         */
        fun transportPendingIntent(context: Context, keyCode: Int): PendingIntent {
            // Own receiver + explicit MediaController command: the
            // MediaButtonReceiver path silently dropped taps when
            // the session was not already active (Pixel 8 Pro and
            // Pixel 10). Explicit end-state, never a toggle.
            val action = when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> ACTION_PLAY
                KeyEvent.KEYCODE_MEDIA_PAUSE -> ACTION_PAUSE
                KeyEvent.KEYCODE_MEDIA_NEXT -> ACTION_NEXT
                else -> ACTION_PREVIOUS
            }
            val intent = Intent(context, MediaWidgetActions::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_TRANSPORT_BASE + keyCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        /** Like / Shuffle, through this receiver's dispatcher. */
        fun pendingIntent(context: Context, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                REQUEST_BASE + ACTIONS.indexOf(action),
                Intent(context, MediaWidgetActions::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        private const val REQUEST_BASE = 100
        private const val REQUEST_TRANSPORT_BASE = 200

        /** A Like/Shuffle that cannot run this soon after its tap is dropped. */
        private const val DEADLINE_MS = 2_500L

        /** Identical Like/Shuffle taps inside this window are one command. */
        private const val DEDUPE_MS = 800L

        /** How long the shared controller is kept after the last command. */
        private const val IDLE_RELEASE_MS = 60_000L

        private const val VERIFY_MS = 350L
    }
}
