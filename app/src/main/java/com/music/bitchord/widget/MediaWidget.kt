package com.music.bitchord.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LockScreenStyle
import com.music.bitchord.data.canvas.AppleMusicCanvas
import com.music.bitchord.data.canvas.SpotifyCanvas
import com.music.bitchord.data.canvas.TidalCanvas
import com.music.bitchord.data.canvas.CommunityCanvas
import com.music.bitchord.data.Http
import okhttp3.Request
import java.io.File
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.music.bitchord.playback.PlayerDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * The home-screen widget: the cover of what's playing, with a transport across
 * the foot of it.
 *
 * Two providers, [MediaWidgetSquare] and [MediaWidgetWide], so the picker offers
 * a square one and a full-width one — but they are the same widget, and both can
 * be resized across the whole range. What they differ in is the size they arrive
 * at. Which of the two layouts a given instance draws is decided from its
 * *measured* width ([WIDE_LAYOUT_MIN_DP]), not from which provider it came from,
 * so a square dragged out to four cells sets its title beside the buttons and
 * picks up the artist, and a wide one squeezed back to two stacks the title over
 * them instead — rather than either being stuck with a layout its size doesn't
 * suit.
 *
 * Everything visual except the transport itself is one bitmap, drawn by
 * [MediaWidgetArt] — see there for why the blur has to work that way.
 */
abstract class MediaWidget : AppWidgetProvider() {

    /**
     * The width to assume when the host hasn't said. Launchers are supposed to
     * put a size in the options bundle before the first update and most do, but
     * not all, and a widget that guessed wrong renders its artwork at the wrong
     * aspect ratio until something moves it. This provider's own target size is
     * the best available guess.
     */
    protected abstract val fallbackWidthDp: Int

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        renderAsync(context, ids)
    }

    /** Fires on every resize, which is a re-render: the bitmap is size-specific. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle?,
    ) {
        renderAsync(context, intArrayOf(id))
    }

    /** A widget that has been dragged off the home screen has no last cover. */
    override fun onDeleted(context: Context, ids: IntArray) {
        for (id in ids) {
            lastArt.remove(id)
            lastArtTrack.remove(id)
            tickerJobs.remove(id)?.cancel()
        }
    }

    override fun onDisabled(context: Context) {
        MediaWidgetArt.clear()
        lastArt.clear()
        lastArtTrack.clear()
        tickerJobs.values.forEach { it.cancel() }
        tickerJobs.clear()
    }

    /**
     * Renders off the broadcast thread, holding the broadcast open while it runs.
     *
     * [goAsync] is what makes that legal — artwork may have to come off disk or
     * out of the network, and returning from `onUpdate` first would let the
     * process be killed mid-render. The deadline is well inside the window a
     * broadcast gets; past it the widget keeps whatever it last drew, which is
     * a better outcome than an ANR.
     */
    private fun renderAsync(context: Context, ids: IntArray) {
        // Fork: a widget this process has never rendered is still
        // showing its initialLayout — blank title, buttons with no
        // PendingIntents — until the async render below lands. If
        // that render is queued behind Canvas work, times out of
        // the broadcast window, or the process is killed first,
        // the widget stays dead-looking. On Android 17+ (where a
        // stricter host made this visible on a Pixel 10 while a
        // Pixel 8 Pro on the older release was fine) push a
        // bitmap-free but fully wired frame synchronously first;
        // the real render replaces it moments later. Widgets
        // already rendered in this process are untouched, so a
        // resize never flashes the placeholder.
        if (android.os.Build.VERSION.SDK_INT >= 37) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val snapshot = MediaWidgetSnapshot.load(context)
                for (id in ids) {
                    if (lastArt[id] == null) {
                        val size = measure(context, manager, id, fallbackWidthDp)
                        manager.push(
                            id,
                            views(context, snapshot, size, null, lightweight = true),
                        )
                    }
                }
            }
        }
        val pending = goAsync()
        val app = context.applicationContext
        val fallback = fallbackWidthDp
        scope.launch {
            try {
                render(app, ids, fallback, SystemClock.elapsedRealtime() + BROADCAST_BUDGET_MS)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // A failed render keeps whatever the widget already
                // shows; it must not take the process (and every
                // other widget) down with it.
            } finally {
                runCatching { pending.finish() }
            }
        }
    }

    companion object {

        /**
         * The measured width at which the track is worth setting beside the
         * transport rather than above it.
         *
         * The wide layout spends 158dp on chrome — 14dp of leading padding, three
         * 44dp buttons, 4dp trailing, 8dp between text and buttons — so below
         * roughly 230dp the title is a stub, and the compact layout, which gives
         * that width back to the title by putting it on its own line, reads
         * better.
         *
         * Set at the midpoint between a three-cell span (180dp) and a four-cell
         * one (250dp) rather than at either end. Cells are not really 70dp on
         * every launcher, and the midpoint is the value that tolerates the most
         * variance in both directions before a four-cell widget falls to compact
         * or a three-cell one is promoted to a layout it has no room for.
         */
        const val WIDE_LAYOUT_MIN_DP = 215

        /**
         * Redraws every placed widget of any kind, the 4×1 included.
         *
         * Called by
         * [PlaybackService][com.music.bitchord.playback.PlaybackService] whenever
         * what the widget shows has changed — which is on every play, pause and
         * track change, so it does nothing on the calling thread beyond handing
         * off. Even asking the system which widgets exist is a binder round trip,
         * and that thread is the one ExoPlayer runs on.
         */
        fun refresh(context: Context) {
            val app = context.applicationContext
            MediaWidgetPill.refresh(app)
            // Fork v12.3.15: refreshes used to cancel the render in
            // flight. A publish burst (play, pause, track change,
            // like) could cancel every pass before its Canvas clip
            // resolved, so the background never arrived, and each
            // cancelled pass left the glyph to whoever landed next.
            // Now a pass is never cancelled: a refresh during a pass
            // marks it dirty and the loop runs once more with the
            // newest snapshot. The transport itself does not wait
            // for any of that — the fast push below repaints glyph
            // and progress over the art already on screen at once.
            fastPush(app)
            if (!renderRunning.compareAndSet(false, true)) {
                renderDirty.set(true)
                return
            }
            scope.launch {
                try {
                    do {
                        renderDirty.set(false)
                        val manager = runCatching {
                            AppWidgetManager.getInstance(app)
                        }.getOrNull() ?: break
                        for ((provider, fallbackWidthDp) in PROVIDERS) {
                            val ids = runCatching {
                                manager.getAppWidgetIds(ComponentName(app, provider))
                            }.getOrNull()
                            if (ids == null || ids.isEmpty()) continue
                            try {
                                render(app, ids, fallbackWidthDp, deadline = null)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // One provider's failure must not
                                // starve the other, or kill the loop.
                            }
                        }
                    } while (renderDirty.get())
                } finally {
                    renderRunning.set(false)
                    // A refresh that landed between the last dirty
                    // check and clearing the flag still gets its pass.
                    if (renderDirty.get()) refresh(app)
                }
            }
        }

        /**
         * Glyph, progress and buttons over the art already showing,
         * without waiting for a cover fetch or a Canvas clip. This is
         * what answers a play/pause tap: the service publishes the
         * new state, this pushes it in one binder call per widget,
         * and the full render catches up behind it. Widgets with no
         * art yet are left to the full render.
         */
        private fun fastPush(context: Context) {
            // Own lane: the glyph must never queue behind Canvas frame
            // baking on the render scope — that was the play/pause icon
            // lag, and a stale glyph sends the wrong explicit command,
            // so the tap looked stuck until a second one.
            fastScope.launch {
                val manager = runCatching {
                    AppWidgetManager.getInstance(context)
                }.getOrNull() ?: return@launch
                val snapshot = MediaWidgetSnapshot.load(context)
                for ((provider, fallbackWidthDp) in PROVIDERS) {
                    val ids = runCatching {
                        manager.getAppWidgetIds(ComponentName(context, provider))
                    }.getOrNull() ?: continue
                    for (id in ids) {
                        // Fork v12.3.16: the pill showed the new
                        // track while the big widget still showed
                        // the previous one. fastPush used to skip
                        // widgets whose art belonged to the old
                        // track, so title/artist waited for the
                        // whole render (cover + clip) behind
                        // whatever was queued. Push the new
                        // snapshot now over the art on screen —
                        // title, artist and transport correct at
                        // once, cover/Canvas catch up behind it,
                        // exactly like the pill.
                        runCatching {
                            val size = measure(context, manager, id, fallbackWidthDp)
                            pushCurrent(context, manager, id, snapshot, size, lastArt[id])
                        }
                    }
                }
            }
        }

        /**
         * Redraws [ids], each within its own [RENDER_TIMEOUT_MS].
         *
         * Per widget rather than across all of them, because these renders are
         * mostly network waits and one slow cover used to spend the whole budget
         * — leaving every widget after it in the list unrendered. [deadline], for
         * the [goAsync] path only, caps the total: the broadcast has a window it
         * must finish inside, and a per-widget timeout can outrun it.
         */
        private suspend fun render(
            context: Context,
            ids: IntArray,
            fallbackWidthDp: Int,
            deadline: Long?,
        ) {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val snapshot = MediaWidgetSnapshot.load(context)
            // Keyed on the artwork rather than the track: two tracks off one
            // album are one picture, so moving through an album redraws nothing.
            val bgMode = (if (AppSettings.widgetCanvasBg.value) "canvas" else "") +
                (if (AppSettings.widgetAnimatedArtBg.value) "+apple" else "")
            val frostKey = if (AppSettings.widgetStyle.value == LockScreenStyle.MATERIAL_YOU) ""
                else "|frost=${AppSettings.widgetGlassBlurDp.value.roundToInt()}"
            val key = if (bgMode.isNotEmpty() && snapshot.hasTrack) {
                "bg|$bgMode|${snapshot.mediaId}|${snapshot.title}|${snapshot.artist}$frostKey"
            } else {
                (snapshot.artworkUrl ?: KEY_NO_ARTWORK) + frostKey
            }
            for (id in ids) {
                val budget = when (deadline) {
                    null -> RENDER_TIMEOUT_MS
                    else -> minOf(RENDER_TIMEOUT_MS, deadline - SystemClock.elapsedRealtime())
                }
                // Out of time. The widgets left keep what they are already
                // showing, which is the same thing they would keep if their
                // render had timed out.
                if (budget <= 0L) return
                try {
                    render(context, manager, id, snapshot, key, fallbackWidthDp, deadline)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // This instance keeps its last frame; the rest
                    // of the placed widgets still get theirs.
                }
            }
        }

        private fun materialYouNow(): Boolean =
            AppSettings.widgetStyle.value == LockScreenStyle.MATERIAL_YOU

        /** The glass blur slider, or the factory 8 under Material You (no blur there). */
        internal fun frostDp(): Float =
            if (AppSettings.widgetStyle.value == LockScreenStyle.MATERIAL_YOU) 8f
            else AppSettings.widgetGlassBlurDp.value

        private suspend fun render(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            snapshot: MediaWidgetSnapshot,
            key: String,
            fallbackWidthDp: Int,
            deadline: Long?,
        ) {
            val size = measure(context, manager, id, fallbackWidthDp)
            val cached = MediaWidgetArt.peek(key, size.widthPx, size.heightPx, size.bandPx)
            if (cached == null) {
                // The picture still has to be drawn, and that can mean a network
                // fetch. Push the transport now so a tap is answered in a frame;
                // the artwork catches up below.
                //
                // With the cover this widget last drew, not with nothing. A
                // RemoteViews replaces the whole tree, so leaving widget_art
                // unset does not leave it alone — it clears it, and the layout's
                // placeholder background shows through. That is only correct if
                // the render below then succeeds; when it fails, or times out, or
                // never gets a turn, the wipe is all that happens and the widget
                // sits on a gradient until something else refreshes it. Holding
                // the old cover for the fraction of a second the new one takes is
                // the smaller wrong: it is briefly the wrong picture rather than
                // durably no picture.
                // Fork v12.3.14: the v12.3.13 interim *partial* push
                // broke the widgets he had approved — buttons dead,
                // no state change, no glass discs. Back to the full
                // push of v12.3.11/12.3.12, exactly as approved.
                pushCurrent(context, manager, id, snapshot, size, lastArt[id])
            }
            // Fork v12.3.9: «los widgets grandes no cargan como
            // deberian y van con retraso, muchas veces el canvas ni
            // carga, en el pequeño en cambio si». The pill painted its
            // cover first and resolved the clip afterwards under its
            // own timeout; the big widgets resolved the clip (search,
            // download, 32-frame extraction) BEFORE painting anything,
            // inside the same 8 s budget — a slow clip timed the whole
            // render out, nothing was pushed, no ticker started, and
            // the next refresh retried the same expensive path. Now
            // the big widgets do what the pill does: cover up first,
            // clip after, each under its own timeout, so a slow or
            // missing Canvas never blanks or delays the widget.
            val bgWanted = key.startsWith("bg|")
            // Fork v12.3.20: «los widgets grandes tardan mucho mas
            // en coger el canvas, el pequeño se actualiza rapido y
            // el grande puede pasarse toda la cancion y no cargar
            // el canvas». The big widget only asked for the clip
            // after its full-size cover had rendered, then gave
            // the shared resolution 20 s from that late start and
            // never asked again. The pill asks early and lands
            // it. So: start (or join) the same shared resolution
            // now, in parallel with the cover — single-flight in
            // canvasFrames, so this is the pill's work reused,
            // not a second search — and below, wait for it
            // without abandoning it.
            val clipDeferred = if (bgWanted) {
                scope.async { canvasFrames(context, snapshot) }
            } else {
                null
            }
            val cover = cached ?: withTimeoutOrNull(RENDER_TIMEOUT_MS) {
                MediaWidgetArt.render(
                    context = context,
                    artworkUrl = snapshot.artworkUrl,
                    frame = null,
                    widthPx = size.widthPx,
                    heightPx = size.heightPx,
                    bandPx = size.bandPx,
                    key = key,
                    cornerRadiusPx = size.cornerRadiusPx,
                    frostDp = frostDp(),
                )
            }
            // Fork v12.3.11: «el boton play y pausa se sigue
            // glitcheando, y va al reves». The pushes below used the
            // snapshot captured before the cover/clip waits, so a
            // render that started before a tap landed after it and
            // repainted the old glyph over the new state. Re-read
            // the snapshot after every wait; same track, fresh
            // transport.
            val afterCover = freshSnapshot(context, snapshot)
            if (cover != null) {
                lastArt[id] = cover
                lastArtTrack[id] = snapshot.mediaId
                pushCurrent(context, manager, id, afterCover, size, cover)
            }
            if (!bgWanted) {
                if (afterCover.hasTrack && afterCover.isPlaying) {
                    startTicker(context, manager, id, afterCover, size, emptyList())
                } else {
                    tickerJobs.remove(id)?.cancel()
                }
                return
            }
            // A broadcast render that has already spent its window
            // keeps the cover; the next refresh resolves the clip.
            if (deadline != null && SystemClock.elapsedRealtime() > deadline) return
            // Fork v12.3.16: resolving the clip inline blocked the
            // render loop for up to CLIP_TIMEOUT_MS per widget, so
            // a track change queued behind the previous track's
            // Canvas search and the big widget showed the old song
            // long after the pill had moved on. The cover is
            // already pushed; the clip now resolves beside the
            // loop and pushes itself when it lands, only if this
            // track is still the one playing.
            if (afterCover.hasTrack && afterCover.isPlaying) {
                startTicker(context, manager, id, afterCover, size, emptyList())
            }
            scope.launch {
              try {
                // No 20 s abandonment (v12.3.20): the resolution is
                // shared and cached, and this launch is background
                // work with a track check after it. Giving up was
                // how a slow clip meant no Canvas for the whole
                // song on the big widgets while the pill, asking
                // earlier, showed it.
                val frames = runCatching { clipDeferred?.await() }
                    .getOrNull().orEmpty()
                val now = MediaWidgetSnapshot.load(context)
                if (!now.hasTrack || now.mediaId != snapshot.mediaId) {
                    return@launch
                }
                val frame = frames.firstOrNull()
                if (frame == null) {
                    if (now.isPlaying) {
                        startTicker(context, manager, id, now, size, emptyList())
                    } else {
                        tickerJobs.remove(id)?.cancel()
                    }
                    return@launch
                }
                val art = MediaWidgetArt.render(
                    context = context,
                    artworkUrl = snapshot.artworkUrl,
                    frame = frame,
                    widthPx = size.widthPx,
                    heightPx = size.heightPx,
                    bandPx = size.bandPx,
                    key = null,
                    cornerRadiusPx = size.cornerRadiusPx,
                    frostDp = frostDp(),
                )
                val afterClip = MediaWidgetSnapshot.load(context)
                if (!afterClip.hasTrack || afterClip.mediaId != snapshot.mediaId) {
                    return@launch
                }
                lastArt[id] = art
                lastArtTrack[id] = snapshot.mediaId
                pushCurrent(context, manager, id, afterClip, size, art)
                if (afterClip.isPlaying || frames.size > 1) {
                    startTicker(context, manager, id, afterClip, size, frames)
                } else {
                    tickerJobs.remove(id)?.cancel()
                }
              } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
              } catch (_: Exception) {
                // The cover already pushed stands; a clip that
                // fails on this device must not kill the process.
              }
            }
        }

        /**
         * The snapshot as it stands now, for pushes that land after a
         * wait: same track, fresh play/pause (see render). A track
         * change mid-render keeps the captured snapshot — the refresh
         * for the new track is already queued behind this one.
         */
        /**
         * Fork v12.3.12: bake with the freshest transport and check
         * again after baking. A render that started before a tap
         * used to land after it and repaint the old glyph/progress
         * over the new state («va al reves»); a track change
         * mid-render discards the push, its refresh is queued.
         */
        private fun pushCurrent(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            captured: MediaWidgetSnapshot,
            size: WidgetSize,
            art: Bitmap?,
        ) {
            var snap = MediaWidgetSnapshot.load(context)
                .takeIf { it.mediaId == captured.mediaId } ?: return
            fun send(views: RemoteViews) {
                if (!manager.push(id, views)) {
                    // The host rejected the full frame — bitmap
                    // memory ceiling, parcel size, a stricter
                    // launcher. A bitmap-free frame with the same
                    // text and buttons beats a widget frozen on
                    // whatever it last managed to show.
                    runCatching {
                        manager.updateAppWidget(
                            id,
                            views(context, snap, size, null, lightweight = true),
                        )
                    }
                }
            }
            repeat(2) {
                val baked = views(context, snap, size, art)
                val latest = MediaWidgetSnapshot.load(context)
                if (latest.mediaId != captured.mediaId) return
                if (latest.isPlaying == snap.isPlaying &&
                    latest.publishedAtMs == snap.publishedAtMs
                ) {
                    send(baked)
                    return
                }
                snap = latest
            }
            send(views(context, snap, size, art))
        }

        private fun freshSnapshot(
            context: Context,
            captured: MediaWidgetSnapshot,
        ): MediaWidgetSnapshot =
            MediaWidgetSnapshot.load(context)
                .takeIf { it.mediaId == captured.mediaId } ?: captured

        // ---- views ----

        /**
         * [lightweight] builds the same frame with no bitmaps at
         * all — placeholder gradient, glyph resources instead of
         * baked discs, identical text and PendingIntents. It is
         * the frame of last resort: pushed before the first real
         * render on Android 17+, and retried when a host rejects
         * the full frame. It never replaces a frame that landed.
         */
        private fun views(
            context: Context,
            snapshot: MediaWidgetSnapshot,
            size: WidgetSize,
            art: Bitmap?,
            styledOverride: Bitmap? = null,
            lightweight: Boolean = false,
        ): RemoteViews {
            val layout =
                if (size.wide) R.layout.widget_media_wide else R.layout.widget_media_compact
            val views = RemoteViews(context.packageName, layout)
            // Fork v12.3 : widget style + its sliders. Glass
            // lightens with a rim; Material You lays a tonal wash
            // whose strength is opacity/tint/tone. Baked into a copy
            // of the art bitmap, RemoteViews having no backdrop.
            val materialYou = AppSettings.widgetStyle.value == LockScreenStyle.MATERIAL_YOU
            val styled = if (lightweight) null else
                styledOverride ?: art?.let { cachedStyledArt(it, materialYou, size, snapshot) }
            styled?.let { views.setImageViewBitmap(R.id.widget_art, it) }
            val showQueue = AppSettings.widgetShowQueue.value &&
                size.heightDp >= 175 && snapshot.nextTitle.isNotBlank()
            val roomy = size.wide || size.heightDp >= 175
            val showLike = roomy && snapshot.canLike && AppSettings.widgetShowLike.value
            val showShuffle = roomy && AppSettings.widgetShowShuffle.value
            // Fork: buttons baked from the sliders — glass fill follows
            // transparency, with reflection + chromatic rim; Material
            // You follows opacity/tint/tone. The lightweight frame
            // keeps the layouts' own ripple background and glyphs,
            // and skips the reflection calls entirely.
            if (!lightweight) {
                for (id in listOf(R.id.widget_previous, R.id.widget_next, R.id.widget_toggle, R.id.widget_like, R.id.widget_shuffle)) {
                    views.setInt(id, "setBackgroundResource", android.R.color.transparent)
                    views.setInt(id, "setColorFilter", 0)
                }
            }
            // Fork v12.3.8: the big widgets' buttons are Liquid Glass too —
            // each disc refracts the artwork beneath it (see bakedButton).
            // Centres from the layouts: wide buttons sit at the band's right
            // end, compact ones in weighted thirds; the stack under the band
            // is progress, then queue, then extras.
            val belowBandDp = 6f + (if (showQueue) 52f else 0f) +
                (if (showLike || showShuffle) 48f else 0f)
            val buttonDp = if (size.wide) 44f else 40f
            val centreYDp = size.heightDp - belowBandDp -
                (if (size.wide) 30f else 24f)
            val centresXD = if (size.wide) {
                val next = size.widthDp - 4f - buttonDp / 2f
                listOf(next - 2 * buttonDp, next - buttonDp, next)
            } else {
                listOf(size.widthDp / 6f, size.widthDp / 2f, size.widthDp * 5f / 6f)
            }
            fun glassDisc(iconRes: Int, centreXD: Float): Bitmap = bakedButton(
                context, iconRes, materialYou,
                art = styled, size = size,
                centreXD = centreXD, centreYDp = centreYDp, buttonDp = buttonDp,
                cacheKey = "${snapshot.mediaId}|${size.widthDp}x${size.heightDp}",
            )
            if (lightweight) {
                // Glyph resources at the baked discs' optical size:
                // the layouts pad them 0dp because the disc bitmap
                // carries its own inset.
                val pad = (((buttonDp - 22f) / 2f).coerceAtLeast(0f) * context.resources.displayMetrics.density).roundToInt()
                fun glyph(viewId: Int, iconRes: Int) {
                    views.setImageViewResource(viewId, iconRes)
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        views.setViewPadding(viewId, pad, pad, pad, pad)
                    }
                }
                glyph(R.id.widget_previous, R.drawable.ic_widget_previous)
                glyph(R.id.widget_next, R.drawable.ic_widget_next)
                glyph(
                    R.id.widget_toggle,
                    if (snapshot.isPlaying) R.drawable.ic_widget_pause
                    else R.drawable.ic_widget_play,
                )
            } else {
                // Fork v1.0.0 (89): «botones enanos» — the lightweight
                // frame pads the glyphs in (setViewPadding), and a
                // partial merge keeps that padding under the baked
                // discs, shrinking them until a resize forced a full
                // update. Discs carry their own inset: padding zero.
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    for (id in TRANSPORT) views.setViewPadding(id, 0, 0, 0, 0)
                }
                views.setImageViewBitmap(
                    R.id.widget_previous,
                    glassDisc(R.drawable.ic_widget_previous, centresXD[0]),
                )
                views.setImageViewBitmap(
                    R.id.widget_next,
                    glassDisc(R.drawable.ic_widget_next, centresXD[2]),
                )
                views.setImageViewBitmap(
                    R.id.widget_toggle,
                    if (materialYou) {
                        bakedButton(
                            context,
                            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                            materialYou,
                            playFilled = true,
                            darkGlyph = true,
                        )
                    } else {
                        glassDisc(
                            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                            centresXD[1],
                        )
                    },
                )
            }
            // Fork v12.3.2: progress bar advancing for real —
            // live position from the snapshot, refreshed every
            // second by the ticker while playing.
            views.setProgressBar(
                R.id.widget_progress, 1000,
                (snapshot.liveProgress() * 1000).roundToInt(), false,
            )
            // Tall widget: queue lines under the transport.
            views.setViewVisibility(
                R.id.widget_queue, if (showQueue) View.VISIBLE else View.GONE,
            )
            if (showQueue) {
                views.setTextViewText(
                    R.id.widget_next_up,
                    context.getString(
                        R.string.widget_next_up,
                        listOf(snapshot.nextTitle, snapshot.nextArtist)
                            .filter { it.isNotBlank() }.joinToString(" — "),
                    ),
                )
                views.setTextViewText(
                    R.id.widget_after,
                    if (snapshot.afterTitle.isBlank()) {
                        ""
                    } else {
                        context.getString(
                            R.string.widget_after,
                            listOf(snapshot.afterTitle, snapshot.afterArtist)
                                .filter { it.isNotBlank() }.joinToString(" — "),
                        )
                    },
                )
            }
            // Fork v12.3.1: like + shuffle on tall widgets, working —
            // same session commands the 4x1 pill sends. Shown per the
            // Widget settings toggles, which used to do nothing here.
            // Fork: wide and tall widgets too, not only the 4x1 pill.
            views.setViewVisibility(
                R.id.widget_extras,
                if (showLike || showShuffle) View.VISIBLE else View.GONE,
            )
            views.setViewVisibility(
                R.id.widget_like, if (showLike) View.VISIBLE else View.GONE,
            )
            views.setViewVisibility(
                R.id.widget_shuffle, if (showShuffle) View.VISIBLE else View.GONE,
            )
            // Fork: like and shuffle with no round button — icon
            // only, no disc, no outline.
            if (lightweight) {
                views.setImageViewResource(
                    R.id.widget_like,
                    if (snapshot.isLiked) R.drawable.ic_widget_star_filled
                    else R.drawable.ic_widget_star,
                )
                views.setImageViewResource(
                    R.id.widget_shuffle, R.drawable.ic_widget_shuffle,
                )
                views.setImageAlpha(
                    R.id.widget_shuffle,
                    if (snapshot.shuffleEnabled) ALPHA_ENABLED else 150,
                )
            } else {
                views.setImageViewBitmap(
                    R.id.widget_like,
                    bakedButton(
                        context,
                        if (snapshot.isLiked) R.drawable.ic_widget_star_filled
                        else R.drawable.ic_widget_star,
                        materialYou,
                        iconOnly = true,
                    ),
                )
                views.setImageViewBitmap(
                    R.id.widget_shuffle,
                    bakedButton(
                        context,
                        R.drawable.ic_widget_shuffle,
                        materialYou,
                        toggleOn = snapshot.shuffleEnabled,
                        iconOnly = true,
                    ),
                )
            }
            views.setContentDescription(
                R.id.widget_shuffle,
                context.getString(
                    if (snapshot.shuffleEnabled) R.string.shuffle_on
                    else R.string.shuffle_off,
                ),
            )

            // Both layouts carry the title; only the wide one has room for the
            // artist beneath it.
            views.setTextViewText(
                R.id.widget_title,
                if (snapshot.hasTrack) {
                    snapshot.title
                } else {
                    context.getString(R.string.widget_nothing_played)
                },
            )
            if (size.wide) {
                views.setTextViewText(R.id.widget_artist, snapshot.artist)
                views.setViewVisibility(
                    R.id.widget_artist,
                    if (snapshot.artist.isBlank()) View.GONE else View.VISIBLE,
                )
            }

            views.setContentDescription(
                R.id.widget_toggle,
                context.getString(
                    if (snapshot.isPlaying) R.string.widget_pause else R.string.widget_play,
                ),
            )

            // On the root, not on widget_art: the root is the last view offered a
            // touch, so this catches every pixel that isn't a button — including
            // the empty space either side of them in the band, which is over the
            // artwork and should behave like it.
            val open = openPlayer(context)
            views.setOnClickPendingIntent(R.id.widget_root, open)

            if (snapshot.hasTrack) {
                views.setImageAlpha(R.id.widget_toggle, ALPHA_ENABLED)
                // Dimmed at the ends of the queue, matching what the media
                // notification does with the same commands unavailable.
                views.setImageAlpha(
                    R.id.widget_previous,
                    if (snapshot.hasPrevious) ALPHA_ENABLED else ALPHA_DISABLED,
                )
                views.setImageAlpha(
                    R.id.widget_next,
                    if (snapshot.hasNext) ALPHA_ENABLED else ALPHA_DISABLED,
                )
                // Explicit end states, never a toggle (v12.3.15):
                // the button that shows pause sends PAUSE, the one
                // that shows play sends PLAY, straight to the
                // session through MediaButtonReceiver.
                views.setOnClickPendingIntent(
                    R.id.widget_toggle,
                    MediaWidgetActions.transportPendingIntent(
                        context,
                        if (snapshot.isPlaying) {
                            KeyEvent.KEYCODE_MEDIA_PAUSE
                        } else {
                            KeyEvent.KEYCODE_MEDIA_PLAY
                        },
                    ),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_previous,
                    MediaWidgetActions.transportPendingIntent(
                        context, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                    ),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_next,
                    MediaWidgetActions.transportPendingIntent(
                        context, KeyEvent.KEYCODE_MEDIA_NEXT,
                    ),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_like,
                    MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_LIKE),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_shuffle,
                    MediaWidgetActions.pendingIntent(context, MediaWidgetActions.ACTION_SHUFFLE),
                )
            } else {
                // Nothing has ever played, so there is nothing to control. Dim the
                // transport and send every button to the app: a control that opens
                // the library is more use than one that does nothing at all.
                for (button in TRANSPORT) {
                    views.setImageAlpha(button, ALPHA_DISABLED)
                    views.setOnClickPendingIntent(button, open)
                }
            }
            return views
        }

        /**
         * `setImageAlpha` has no dedicated `RemoteViews` helper, but `ImageView`
         * marks it remotable, so it can be reached by name.
         */
        /**
         * Fork: Spotify Canvas / Apple animated artwork as the widget
         * background. A widget cannot play video (RemoteViews has no
         * surface), so a frame of the clip is baked in as the cover.
         * Spotify first when its switch is on, then Apple; a miss or a
         * mismatch falls back to the still cover.
         */
        private suspend fun canvasClipUrls(snapshot: MediaWidgetSnapshot): List<String> {
            if (!snapshot.hasTrack) return emptyList()
            val wantCanvas = AppSettings.widgetCanvasBg.value
            val wantApple = AppSettings.widgetAnimatedArtBg.value
            if (!wantCanvas && !wantApple) return emptyList()
            // Fork v12.3.16: «ningun canvas se muestra». The widget
            // only ever asked Spotify (which needs the listener's
            // sp_dc cookie and is a free no-op without one) and,
            // behind its own switch, Apple — while the player, lock
            // screen and Stories ask Apple, Tidal, the community
            // index and Spotify. A track whose Canvas the player
            // shows happily could therefore never show in the
            // widget. Either background switch now enables the
            // same chain the player uses; the switch that is on
            // only decides which source leads.
            val title = snapshot.title
                .replace(Regex("\\s*[\\(\\[].*?[\\)\\]]"), " ")
                .replace(Regex("\\s+"), " ").trim()
                .ifBlank { snapshot.title }
            val artist = snapshot.artist.trim()
            val album = snapshot.album
            val spotify = suspend {
                if (AppSettings.disableSpotifyCanvas.value) null
                else SpotifyCanvas.search(title, artist, album)
            }
            val apple = suspend { AppleMusicCanvas.search(title, artist, album) }
            val tidal = suspend { TidalCanvas.search(title, artist, album) }
            val community = suspend { CommunityCanvas.search(title, artist, album) }
            val order = if (wantCanvas) {
                listOf(spotify, apple, tidal, community)
            } else {
                listOf(apple, tidal, community, spotify)
            }
            return withContext(Dispatchers.IO) {
                for (search in order) {
                    val clip = runCatching { search() }.getOrNull()
                        ?.takeIf {
                            it.matches(
                                title, artist, album,
                                snapshot.durationMs.takeIf { d -> d > 0 },
                            )
                        }
                    if (clip != null) {
                        // Fork v12.3.17: Apple animated artwork
                        // still never showed in the widgets. Every
                        // rendition the source offers is a candidate
                        // now — tall, square and the alternate — so
                        // one unreadable clip cannot veto the rest,
                        // the same reserve Stories keeps.
                        return@withContext listOfNotNull(
                            clip.portraitUrl, clip.url, clip.fallbackUrl,
                        ).distinct()
                    }
                }
                emptyList()
            }
        }

        /**
         * The clip's frames, ready to cycle: resolved, downloaded once
         * and extracted locally. Empty when no background is wanted,
         * none exists, or extraction failed — a failure is not
         * cached, so the next refresh tries again.
         */
        internal suspend fun canvasFrames(
            context: Context,
            snapshot: MediaWidgetSnapshot,
        ): List<Bitmap> {
            val cacheKey = "${snapshot.mediaId}|${snapshot.title}|${snapshot.artist}" +
                "|canvas=${AppSettings.widgetCanvasBg.value}" +
                "|apple=${AppSettings.widgetAnimatedArtBg.value}"
            framesCache[cacheKey]?.let { return it }
            val missedAt = framesMissCache[cacheKey]
            if (missedAt != null &&
                SystemClock.elapsedRealtime() - missedAt < CANVAS_MISS_TTL_MS
            ) {
                return emptyList()
            }
            // Fork v12.3.16: the resolution runs as its own deferred
            // in the widget scope, shared by every widget kind. A
            // caller timing out (the pill gave up at 8 s) used to
            // cancel the shared resolution mid-download/extraction
            // while it held the mutex, so the big widgets queued
            // behind a corpse and re-ran the whole thing — Canvas
            // never landed. Now a timeout only stops that caller
            // waiting; the work finishes once and is cached.
            val deferred = synchronized(framesInFlight) {
                framesInFlight[cacheKey] ?: scope.async {
                    try {
                        val (frames, trueMiss) =
                            resolveCanvasFrames(context, snapshot, cacheKey)
                        if (frames.isEmpty() && trueMiss) {
                            // Only a settled "no Canvas exists" is
                            // remembered. A download/extraction
                            // failure is not a miss: caching it (as
                            // v12.3.15 did) poisoned the track for
                            // five minutes at a time.
                            if (framesMissCache.size > 16) framesMissCache.clear()
                            framesMissCache[cacheKey] =
                                SystemClock.elapsedRealtime()
                        }
                        frames
                    } finally {
                        synchronized(framesInFlight) {
                            framesInFlight.remove(cacheKey)
                        }
                    }
                }.also { framesInFlight[cacheKey] = it }
            }
            return deferred.await()
        }

        /** Frames plus whether empty means "no Canvas exists". */
        private suspend fun resolveCanvasFrames(
            context: Context,
            snapshot: MediaWidgetSnapshot,
            cacheKey: String,
        ): Pair<List<Bitmap>, Boolean> {
            val clipUrls = canvasClipUrls(snapshot)
            if (clipUrls.isEmpty()) return emptyList<Bitmap>() to true
            // Fork v12.3.17: try every candidate rendition and,
            // inside an Apple HLS, every ordered variant (AVC
            // first, as Stories learned in v12.3.5) until one
            // actually yields frames. The widget used to take the
            // smallest-bandwidth variant sight unseen — often
            // HEVC/Dolby Vision the retriever cannot read — and
            // give up on the whole clip, so Apple animated
            // artwork never showed while Canvas (plain MP4) did.
            var best: List<Bitmap> = emptyList()
            for (clipUrl in clipUrls) {
                for (file in downloadClip(context, clipUrl)) {
                    // A retriever that hangs on this device's codec
                    // stack must not hold a render lane (of two)
                    // forever; the cover is already up either way.
                    var frames = withTimeoutOrNull(EXTRACT_TIMEOUT_MS) {
                        extractFrames(file)
                    }.orEmpty()
                    // Fork v12.3.18: «las portadas animadas siguen sin
                    // funcionar, no se mueven, solo cargan como imagen
                    // estatica» — and «no cambies nada de canvas que
                    // ahora va genial». Spotify Canvas is a plain MP4
                    // and the retriever reads it fine (many distinct
                    // frames, untouched below). Apple's clip is a
                    // fragmented MP4 joined from HLS slices:
                    // MediaMetadataRetriever only sees the first
                    // fragment, so every seek returns that same first
                    // frame, de-duplication leaves one frame, and one
                    // frame was accepted as the background — a still.
                    // A candidate must now yield several distinct
                    // frames; when it doesn't, the file is remuxed
                    // (samples copied, no re-encode) into a regular
                    // MP4 the retriever can seek, and extracted again.
                    if (frames.size < MIN_ANIMATED_FRAMES) {
                        val remuxed = withTimeoutOrNull(EXTRACT_TIMEOUT_MS) {
                            remuxToRegularMp4(file)
                        }
                        if (remuxed != null) {
                            val retry = withTimeoutOrNull(EXTRACT_TIMEOUT_MS) {
                                extractFrames(remuxed)
                            }.orEmpty()
                            runCatching { remuxed.delete() }
                            if (retry.size > frames.size) frames = retry
                        }
                    }
                    if (frames.size >= MIN_ANIMATED_FRAMES) {
                        if (framesCache.size > 4) framesCache.clear()
                        framesCache[cacheKey] = frames
                        return frames to false
                    }
                    if (frames.size > best.size) best = frames
                    // Not accepted: drop the cached file too, so a
                    // bad join from an older build is re-downloaded
                    // next time instead of poisoning the track.
                    runCatching { file.delete() }
                }
            }
            // Nothing animated enough: the still cover beats a
            // one-frame "animation", and empty is not a true miss,
            // so the next refresh tries again.
            return best.takeIf { it.size >= MIN_ANIMATED_FRAMES }
                ?.also {
                    if (framesCache.size > 4) framesCache.clear()
                    framesCache[cacheKey] = it
                }?.let { it to false }
                ?: (emptyList<Bitmap>() to false)
        }

        /**
         * The clip as local files to try, best first. Spotify
         * Canvas is a plain MP4: one file. Apple's animated
         * artwork is HLS, which neither MediaMetadataRetriever
         * nor a plain download can read — so each ordered
         * variant's init segment and first media segments are
         * joined into one fragmented MP4, which the retriever
         * reads happily. Fork v12.3.17: variants are ordered as
         * Stories orders them (AVC first, Dolby Vision last,
         * width capped) and up to four are offered, because the
         * smallest-bandwidth variant this used to take alone is
         * often a codec the retriever returns zero frames for.
         */
        private suspend fun downloadClip(context: Context, url: String): List<File> =
            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "widget-clips").apply { mkdirs() }
                val sources = if (url.contains(".m3u8")) {
                    hlsVariantUrls(url).take(4)
                } else {
                    listOf(url)
                }
                sources.mapNotNull { source ->
                    runCatching {
                        val file = File(
                            dir, "${source.hashCode().toUInt().toString(16)}.mp4",
                        )
                        if (file.length() > 0L) return@runCatching file
                        val bytes = if (url.contains(".m3u8")) {
                            hlsBytes(source)
                        } else {
                            fetchBytes(source, MAX_CLIP_BYTES)
                        } ?: return@runCatching null
                        val tmp = File(dir, file.name + ".part")
                        tmp.writeBytes(bytes)
                        if (!tmp.renameTo(file)) {
                            tmp.delete()
                            return@runCatching null
                        }
                        // Keep the cache small: a handful of clips.
                        dir.listFiles()?.sortedBy { it.lastModified() }
                            ?.dropLast(8)?.forEach { it.delete() }
                        file
                    }.getOrNull()
                }
            }

        /**
         * HLS variants ordered for the retriever, exactly as
         * Stories orders them (v12.3.5): AVC first, then HEVC,
         * Dolby Vision last; width closest to but not over 720;
         * then bandwidth. A media playlist is its own only
         * variant.
         */
        private fun hlsVariantUrls(playlistUrl: String): List<String> {
            val text = fetchText(playlistUrl) ?: return emptyList()
            if (!text.contains("#EXT-X-STREAM-INF")) return listOf(playlistUrl)
            data class Variant(
                val url: String, val width: Int,
                val bandwidth: Long, val codecRank: Int,
            )
            val lines = text.lines()
            val variants = mutableListOf<Variant>()
            for (i in lines.indices) {
                val line = lines[i]
                if (!line.startsWith("#EXT-X-STREAM-INF")) continue
                val variant = lines.getOrNull(i + 1)?.trim()
                    ?.takeIf { it.isNotEmpty() && !it.startsWith("#") } ?: continue
                val width = Regex("RESOLUTION=(\\d+)x\\d+").find(line)
                    ?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val bandwidth = Regex("BANDWIDTH=(\\d+)").find(line)
                    ?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val codecs = Regex("CODECS=\"([^\"]+)\"").find(line)
                    ?.groupValues?.get(1)?.lowercase().orEmpty()
                val codecRank = when {
                    "avc1" in codecs -> 0
                    "hvc1" in codecs || "hev1" in codecs -> 1
                    "dvh1" in codecs || "dvhe" in codecs -> 3
                    else -> 2
                }
                variants += Variant(
                    resolveUrl(playlistUrl, variant), width, bandwidth, codecRank,
                )
            }
            fun widthPenalty(width: Int): Int = when {
                width in 1..720 -> 720 - width
                width > 720 -> 10_000 + (width - 720)
                else -> 5_000
            }
            return variants
                .sortedWith(
                    compareBy<Variant> { it.codecRank }
                        .thenBy { widthPenalty(it.width) }
                        .thenByDescending { it.bandwidth },
                )
                .map { it.url }
                .distinct()
        }

        private fun fetchText(url: String): String? = runCatching {
            Http.client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()

        private fun fetchBytes(url: String, maxBytes: Long): ByteArray? = runCatching {
            Http.client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                if (body.contentLength() > maxBytes) return@use null
                body.bytes().takeIf { it.size <= maxBytes }
            }
        }.getOrNull()

        /**
         * Init + first segments of the smallest HLS variant, joined.
         * Fork v12.3.16: Apple's renditions are one MP4 sliced by
         * `#EXT-X-BYTERANGE` (the shape Stories learned in
         * v12.3.5); this joiner ignored the ranges, fetched the
         * whole file once per segment and concatenated copies —
         * a file no retriever can read, so every Apple clip
         * extracted zero frames and the widget kept the cover.
         * Byte ranges are honoured now, exactly as in Stories.
         */
        private fun hlsBytes(playlistUrl: String): ByteArray? {
            // One media playlist, already chosen by hlsVariantUrls.
            // (This used to pick the smallest-bandwidth variant of
            // the master itself, codec-blind — v12.3.17.)
            val url = playlistUrl
            val text = fetchText(url) ?: return null
            if (text.contains("#EXT-X-STREAM-INF")) return null
            if (text.lines().any {
                    it.startsWith("#EXT-X-KEY") && !it.contains("METHOD=NONE")
                }
            ) {
                return null
            }
            data class Slice(val uri: String, val offset: Long?, val length: Long?)
            val slices = mutableListOf<Slice>()
            var pendingRange: Pair<Long, Long?>? = null
            val nextOffsetByUri = mutableMapOf<String, Long>()
            fun addSlice(uri: String, range: Pair<Long, Long?>?) {
                if (range == null) {
                    slices += Slice(uri, null, null)
                } else {
                    val offset = range.second ?: nextOffsetByUri[uri] ?: 0L
                    slices += Slice(uri, offset, range.first)
                    nextOffsetByUri[uri] = offset + range.first
                }
            }
            for (raw in text.lines()) {
                val line = raw.trim()
                when {
                    line.startsWith("#EXT-X-MAP:") -> {
                        val uri = Regex("URI=\"([^\"]+)\"").find(line)
                            ?.groupValues?.get(1) ?: return null
                        val range = Regex("BYTERANGE=\"(\\d+)(?:@(\\d+))?\"")
                            .find(line)
                            ?.let {
                                it.groupValues[1].toLong() to
                                    it.groupValues[2].toLongOrNull()
                            }
                        addSlice(resolveUrl(url, uri), range)
                    }
                    line.startsWith("#EXT-X-BYTERANGE:") -> {
                        val match = Regex("#EXT-X-BYTERANGE:(\\d+)(?:@(\\d+))?")
                            .find(line) ?: return null
                        pendingRange = match.groupValues[1].toLong() to
                            match.groupValues[2].toLongOrNull()
                    }
                    line.isNotEmpty() && !line.startsWith("#") -> {
                        addSlice(resolveUrl(url, line), pendingRange)
                        pendingRange = null
                    }
                }
                if (slices.size >= 13) break
            }
            if (slices.isEmpty()) return null
            // Apple's shape: every slice of one file — the whole
            // file already is init + segments joined.
            val onlyUri = slices.map { it.uri }.distinct().singleOrNull()
            if (onlyUri != null && slices.any { it.offset != null }) {
                return fetchBytes(onlyUri, MAX_CLIP_BYTES)
            }
            val out = java.io.ByteArrayOutputStream()
            for (slice in slices) {
                if (out.size() > MAX_CLIP_BYTES) break
                val bytes = if (slice.offset != null && slice.length != null) {
                    fetchRange(slice.uri, slice.offset, slice.length)
                } else {
                    fetchBytes(slice.uri, MAX_CLIP_BYTES)
                } ?: return null
                out.write(bytes)
            }
            return out.toByteArray().takeIf { it.isNotEmpty() }
        }

        /** One byte range; a 200 means Range was ignored — refuse. */
        private fun fetchRange(url: String, offset: Long, length: Long): ByteArray? =
            runCatching {
                val request = Request.Builder().url(url)
                    .header("Range", "bytes=$offset-${offset + length - 1}")
                    .build()
                Http.client.newCall(request).execute().use { response ->
                    if (response.code != 206) null
                    else response.body?.bytes()?.takeIf { it.size <= length }
                }
            }.getOrNull()

        private fun resolveUrl(base: String, ref: String): String =
            runCatching { URI(base).resolve(ref).toString() }.getOrDefault(ref)

        /**
         * Up to thirty-two frames across the clip, downscaled for the
         * widget — enough of them, close enough together, that
         * cycling them reads as the clip moving rather than a
         * slideshow of stills (Fork: «no un fotograma»).
         */
        private suspend fun extractFrames(file: File): List<Bitmap> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val retriever = android.media.MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(file.absolutePath)
                        val durationMs = retriever.extractMetadata(
                            android.media.MediaMetadataRetriever.METADATA_KEY_DURATION,
                        )?.toLongOrNull() ?: 0L
                        // Fork v12.3.8: more frames, closer together, so
                        // the cycle reads as motion rather than a slideshow.
                        // Fork v12.3.16: 64 full-size OPTION_CLOSEST
                        // decodes (v12.3.12) outran the clip timeout
                        // on a slower phone, so extraction was cancelled
                        // and no Canvas ever landed. 32 frames,
                        // decoded already scaled to widget size,
                        // land in a fraction of that; the ticker
                        // still cycles at ~10 fps.
                        val stepMs = if (durationMs > 0L) {
                            (durationMs / 32).coerceIn(125L, 250L)
                        } else {
                            160L
                        }
                        // Fork v12.3.12: OPTION_CLOSEST_SYNC returns
                        // only keyframes — 3-4 distinct frames in a
                        // whole clip, the rest duplicates cycling at
                        // ~1 fps visible. OPTION_CLOSEST decodes the
                        // real frame; duplicates are dropped below.
                        // Fork v12.3.13 tried to fix a near-black
                        // Canvas by dropping near-black frames; on his
                        // phone that emptied the clip and the widget
                        // fell back to the still cover («el canvas no
                        // se muestra, solo la portada»). v12.3.14 keeps
                        // only the safe half: a near-black precise
                        // frame may be swapped for a brighter keyframe,
                        // but no frame is ever dropped for darkness and
                        // the clip is never emptied.
                        fun meanLuma(frame: Bitmap): Float {
                            val stepX = (frame.width / 16).coerceAtLeast(1)
                            val stepY = (frame.height / 16).coerceAtLeast(1)
                            var sum = 0f
                            var count = 0
                            var y = stepY / 2
                            while (y < frame.height) {
                                var x = stepX / 2
                                while (x < frame.width) {
                                    val c = frame.getPixel(x, y)
                                    sum += 0.2126f * ((c shr 16) and 0xFF) +
                                        0.7152f * ((c shr 8) and 0xFF) +
                                        0.0722f * (c and 0xFF)
                                    count++
                                    x += stepX
                                }
                                y += stepY
                            }
                            return if (count == 0) 0f else sum / count
                        }
                        fun scaled(frame: Bitmap): Bitmap =
                            if (frame.width <= 360) {
                                frame
                            } else {
                                val out = Bitmap.createScaledBitmap(
                                    frame, 360, frame.height * 360 / frame.width, true,
                                )
                                if (out !== frame) frame.recycle()
                                out
                            }
                        val raw = (0 until 32).mapNotNull { i ->
                            val timeUs = i * stepMs * 1_000L
                            var frame = if (
                                android.os.Build.VERSION.SDK_INT >= 27
                            ) {
                                retriever.getScaledFrameAtTime(
                                    timeUs,
                                    android.media.MediaMetadataRetriever.OPTION_CLOSEST,
                                    360, 640,
                                )
                            } else {
                                retriever.getFrameAtTime(
                                    timeUs,
                                    android.media.MediaMetadataRetriever.OPTION_CLOSEST,
                                )
                            }
                            if (frame == null || meanLuma(frame) < MIN_FRAME_LUMA) {
                                val keyframe = retriever.getFrameAtTime(
                                    timeUs,
                                    android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                                )
                                if (keyframe != null &&
                                    (frame == null || meanLuma(keyframe) > meanLuma(frame))
                                ) {
                                    frame?.recycle()
                                    frame = keyframe
                                } else {
                                    keyframe?.recycle()
                                }
                            }
                            frame?.let { scaled(it) }
                        }
                        raw.filterIndexed { i, frame ->
                            i == 0 || !frame.sameAs(raw[i - 1])
                        }
                    } finally {
                        retriever.release()
                    }
                }.getOrDefault(emptyList())
            }

        /**
         * The same clip as a regular (non-fragmented) MP4: video
         * samples copied verbatim with their timestamps, no
         * re-encode. MediaExtractor reads Apple's fragmented MP4
         * happily even where MediaMetadataRetriever cannot seek it
         * (v12.3.18, see resolveCanvasFrames). Null on any failure;
         * the caller keeps whatever frames it already had.
         */
        private suspend fun remuxToRegularMp4(source: File): File? =
            withContext(Dispatchers.IO) {
                runCatching {
                    val extractor = android.media.MediaExtractor()
                    var muxer: android.media.MediaMuxer? = null
                    val out = File(
                        source.parentFile,
                        source.nameWithoutExtension + "-remux.mp4",
                    )
                    try {
                        extractor.setDataSource(source.absolutePath)
                        val track = (0 until extractor.trackCount).firstOrNull {
                            extractor.getTrackFormat(it)
                                .getString(android.media.MediaFormat.KEY_MIME)
                                ?.startsWith("video/") == true
                        } ?: return@runCatching null
                        extractor.selectTrack(track)
                        val format = extractor.getTrackFormat(track)
                        runCatching { out.delete() }
                        muxer = android.media.MediaMuxer(
                            out.absolutePath,
                            android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                        )
                        val outTrack = muxer.addTrack(format)
                        muxer.start()
                        val buffer = java.nio.ByteBuffer.allocate(1024 * 1024)
                        val info = android.media.MediaCodec.BufferInfo()
                        var samples = 0
                        while (samples < 2_000) {
                            buffer.clear()
                            val size = extractor.readSampleData(buffer, 0)
                            if (size < 0) break
                            info.offset = 0
                            info.size = size
                            info.presentationTimeUs = extractor.sampleTime
                                .coerceAtLeast(0L)
                            info.flags = if (
                                extractor.sampleFlags and
                                android.media.MediaExtractor.SAMPLE_FLAG_SYNC != 0
                            ) {
                                android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                            } else {
                                0
                            }
                            muxer.writeSampleData(outTrack, buffer, info)
                            samples++
                            if (!extractor.advance()) break
                        }
                        if (samples == 0) return@runCatching null
                        out.takeIf { it.length() > 0L }
                    } finally {
                        runCatching { muxer?.stop() }
                        runCatching { muxer?.release() }
                        extractor.release()
                    }
                }.getOrNull()
            }

        /**
         * One ticker: the progress bar advancing while playing and,
         * when the background is a Canvas / animated cover, its
         * frames cycling like a GIF (RemoteViews cannot play video)
         * — the user wants it animated, not one frame, so the cycling
         * continues on pause too. A single push carries both, so
         * they never fight. Stops on track change, or on pause when
         * there is no animated background; the next refresh
         * restarts it.
         */
        private fun startTicker(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            snapshot: MediaWidgetSnapshot,
            size: WidgetSize,
            frames: List<Bitmap>,
        ) {
            tickerJobs.remove(id)?.cancel()
            tickerJobs[id] = scope.launch {
                // Fork v12.3.8: Canvas more fluid and faster, not a frame
                // a second. 32 frames at 225 ms; each styled once at half
                // resolution and cached for the next loop, so a tick is a
                // parcel, not a re-render with lens and discs.
                // Fork v12.3.12: styled frames cached across ticker
                // restarts (every play/pause used to re-style the
                // whole clip, saturating the pool the buttons need),
                // frame index from the clock so a slow tick skips
                // frames instead of slowing the clip, 100 ms ticks
                // (~10 fps, the viable ceiling for bitmap widgets)
                // and 250 ms progress-only ticks (4 Hz).
                val cacheKey = "${snapshot.mediaId}|${size.widthPx}x${size.heightPx}" +
                    "|${materialYouNow()}|${AppSettings.widgetGlassOpacity.value}" +
                    "|${AppSettings.widgetGlassBlurDp.value}" +
                    "|${AppSettings.widgetMaterialOpacity.value}" +
                    "|${AppSettings.widgetMaterialTint.value}" +
                    "|${AppSettings.widgetMaterialTone.value}"
                val styledCache = styledFramesCache.getOrPut(cacheKey) {
                    arrayOfNulls(frames.size)
                }.takeIf { it.size == frames.size } ?: arrayOfNulls<Bitmap>(frames.size)
                    .also { styledFramesCache[cacheKey] = it }
                val startedAt = SystemClock.elapsedRealtime()
                var lastPlaying: Boolean? = null
                var partialsSinceFull = 0
                val power = context.getSystemService(PowerManager::class.java)
                // Android 17 merges partial updates into the
                // system_server copy of the widget without
                // evicting earlier image actions, and enforces a
                // per-widget bitmap ceiling (6 x screen pixels)
                // over the result. Ten bitmap partials a second
                // walk straight into that ceiling — sooner on a
                // smaller-screen phone. So on Android 17+ every
                // PARTIALS_BEFORE_FULL_RESET ticks go out as one
                // full frame instead, which replaces the cached
                // tree wholesale. Same picture, same discs (baked
                // from the very frame being shown); below 17 the
                // ticker is byte-for-byte what it was.
                fun pushTick(now: MediaWidgetSnapshot, styledFrame: Bitmap?): Boolean {
                    val resetDue = android.os.Build.VERSION.SDK_INT >= 37 &&
                        ++partialsSinceFull >= PARTIALS_BEFORE_FULL_RESET
                    val landed = if (resetDue) {
                        partialsSinceFull = 0
                        manager.push(
                            id,
                            views(
                                context, now, size, lastArt[id],
                                styledOverride = styledFrame,
                            ),
                        )
                    } else {
                        manager.partialPush(
                            id,
                            tickerViews(
                                context, id, now, size, styledFrame,
                                now.isPlaying != lastPlaying,
                            ),
                        )
                    }
                    if (!landed) {
                        // The host is rejecting frames; leave one
                        // bitmap-free frame standing and stop
                        // ticking at it ten times a second. The
                        // next play/pause/track refresh retries.
                        runCatching {
                            manager.updateAppWidget(
                                id,
                                views(context, now, size, null, lightweight = true),
                            )
                        }
                    }
                    return landed
                }
                while (isActive) {
                    delay(if (frames.size > 1) 100L else 250L)
                    // Nobody can see a widget with the screen off.
                    // Pushing bitmaps into the launcher ten times a
                    // second anyway only builds the backlog that made
                    // buttons feel dead; the next tick after wake
                    // repaints from the live snapshot.
                    if (power != null && !power.isInteractive) continue
                    var now = MediaWidgetSnapshot.load(context)
                    if (!now.hasTrack || now.mediaId != snapshot.mediaId) break
                    if (!now.isPlaying && frames.size <= 1) {
                        // Final correction before stopping, so a stale
                        // glyph/progress never survives the pause.
                        manager.partialPush(
                            id, tickerViews(context, id, now, size, null, true),
                        )
                        break
                    }
                    if (frames.size > 1) {
                        val index = (((SystemClock.elapsedRealtime() - startedAt) / 100L)
                            % frames.size).toInt()
                        val styled = styledCache[index] ?: run {
                            val art = MediaWidgetArt.render(
                                context = context,
                                artworkUrl = now.artworkUrl,
                                frame = frames[index],
                                widthPx = (size.widthPx / 2).coerceAtLeast(1),
                                heightPx = (size.heightPx / 2).coerceAtLeast(1),
                                bandPx = (size.bandPx / 2).coerceAtLeast(1),
                                key = null,
                                cornerRadiusPx = size.cornerRadiusPx / 2f,
                                frostDp = frostDp(),
                            )
                            styledArt(art, materialYouNow(), size, now)
                        }.also { styledCache[index] = it }
                        now = MediaWidgetSnapshot.load(context)
                            .takeIf { it.mediaId == snapshot.mediaId } ?: break
                        if (!pushTick(now, styled)) break
                    } else {
                        if (!pushTick(now, null)) break
                    }
                    lastPlaying = now.isPlaying
                }
            }
        }

        /**
         * Fork: widget buttons must react to the sliders. Baked per
         * update: Liquid Glass fill follows the transparency slider
         * with the same hairline rim as the in-app glass buttons —
         * no artificial reflections; Material You fill
         * follows opacity/tint/tone. The glyph is composited in, as
         * RemoteViews cannot set a background bitmap.
         */
        private fun bakedButton(
            context: Context,
            iconRes: Int,
            materialYou: Boolean,
            playFilled: Boolean = false,
            toggleOn: Boolean = false,
            darkGlyph: Boolean = false,
            iconOnly: Boolean = false,
            art: Bitmap? = null,
            size: WidgetSize? = null,
            centreXD: Float = 0f,
            centreYDp: Float = 0f,
            buttonDp: Float = 44f,
            cacheKey: String? = null,
        ): Bitmap {
            // Glass discs are baked once per track/style, not per Canvas
            // tick: the artwork under them is the blurred panel, which a
            // moving Canvas barely changes.
            // Fork v12.3.14: a glass disc baked before the artwork
            // arrived has nothing to refract; caching it poisoned
            // the track's buttons with the flat fallback disc
            // («ya no tienen efecto liquid glass los botones»).
            // Fork v12.3.20: the cache key named the track, not the
            // artwork the disc was baked from. A disc baked during
            // the fast push — over the previous track's cover, or a
            // placeholder — was cached under the new track and
            // stayed: «solo el primer boton de los 3 tiene la
            // transparencia correcta». Keying on the art itself
            // means a disc is only ever reused over the exact
            // picture it refracts, and a Canvas frame's discs are
            // cached per frame, so they move with the clip.
            val fullCacheKey = cacheKey?.takeIf {
                materialYou || iconOnly || art != null
            }?.let {
                "$it|${art?.let { a -> System.identityHashCode(a) } ?: 0}" +
                    "|$iconRes|$materialYou|$playFilled|$darkGlyph|$iconOnly|$toggleOn" +
                    "|$centreXD|$centreYDp|$buttonDp" +
                    "|${AppSettings.widgetGlassOpacity.value}|${AppSettings.widgetGlassBlurDp.value}" +
                    "|${AppSettings.widgetMaterialOpacity.value}|${AppSettings.widgetMaterialTint.value}" +
                    "|${AppSettings.widgetMaterialTone.value}"
            }
            fullCacheKey?.let { buttonCache[it] }?.takeIf { !it.isRecycled }
                ?.let { return it }
            // 144px still oversamples a 44dp button on the fork's
            // Pixel; per-frame discs (32 frames x 3) stay light.
            val px = 144
            var bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            var canvas = android.graphics.Canvas(bmp)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            val c = px / 2f
            val r = px / 2f - 3f
            if (iconOnly) {
                // Fork: no disc, no outline — just the glyph. A
                // toggle reads by its strength: full white when on,
                // dimmed when off (like keeps filled/outline star).
            } else if (materialYou) {
                val opacity = AppSettings.widgetMaterialOpacity.value
                val tint = AppSettings.widgetMaterialTint.value
                val tone = AppSettings.widgetMaterialTone.value
                val base = if (playFilled) 245 else (70 + tone * 110 + tint * 40).roundToInt()
                paint.color = android.graphics.Color.argb(
                    ((0.35f + 0.65f * opacity) * 255).roundToInt().coerceIn(0, 255),
                    base, base, (base + 12).coerceAtMost(255),
                )
                canvas.drawCircle(c, c, r, paint)
            } else {
                val opacity = AppSettings.widgetGlassOpacity.value
                val blur = AppSettings.widgetGlassBlurDp.value
                if (art != null && size != null) {
                    // Fork v12.3.8: a real glass disc, not a painted one.
                    // The artwork under the button is cropped with a 24dp
                    // margin all round (the refraction amount), washed by
                    // the sliders, then run through the same lens as the
                    // lock player's buttons: edge refraction, corner
                    // dispersion, rim highlight. Liquid Glass only.
                    val pxPerDp = px / buttonDp
                    val margin = (24f * pxPerDp).roundToInt()
                    val canvasPx = px + 2 * margin
                    val wide = Bitmap.createBitmap(canvasPx, canvasPx, Bitmap.Config.ARGB_8888)
                    val wideCanvas = android.graphics.Canvas(wide)
                    val artPxPerDp = art.width / size.widthDp.coerceAtLeast(1).toFloat()
                    val srcHalf = (buttonDp / 2f + 24f) * artPxPerDp
                    val srcCx = centreXD * artPxPerDp
                    val srcCy = centreYDp * artPxPerDp
                    wideCanvas.drawBitmap(
                        art,
                        android.graphics.Rect(
                            (srcCx - srcHalf).roundToInt(), (srcCy - srcHalf).roundToInt(),
                            (srcCx + srcHalf).roundToInt(), (srcCy + srcHalf).roundToInt(),
                        ),
                        android.graphics.RectF(
                            0f, 0f, canvasPx.toFloat(), canvasPx.toFloat(),
                        ),
                        android.graphics.Paint().apply { isFilterBitmap = true },
                    )
                    paint.color = android.graphics.Color.argb(
                        ((opacity + (blur - 8f) / 24f * 0.30f) * 255)
                            .roundToInt().coerceIn(0, 255), 255, 255, 255,
                    )
                    wideCanvas.drawCircle(
                        canvasPx / 2f, canvasPx / 2f, px / 2f, paint,
                    )
                    val lensed = MediaWidgetArt.liquidLens(
                        wide,
                        cornerRadiusPx = px / 2f,
                        pxPerDp = pxPerDp,
                        shapeInsetPx = margin.toFloat(),
                    )
                    wide.recycle()
                    bmp = Bitmap.createBitmap(lensed, margin, margin, px, px)
                    lensed.recycle()
                    canvas = android.graphics.Canvas(bmp)
                    // Fork v12.3.17: «revisa la transparencia de los
                    // botones sobre el canvas, se oscurecen y pierden
                    // la transparencia». The disc was an opaque crop
                    // of the styled cover, cached per track; over a
                    // moving Canvas it sat on top as a dark solid
                    // disc of cover colours. Scaling its alpha lets
                    // whatever is beneath show through: over the
                    // cover that is the same artwork the disc was
                    // cropped from, so it looks as approved; over
                    // Canvas the clip tints the glass instead of
                    // being hidden by it. Glyph drawn after, opaque.
                    paint.shader = null
                    paint.style = android.graphics.Paint.Style.FILL
                    paint.color = android.graphics.Color.argb(158, 0, 0, 0)
                    paint.xfermode = android.graphics.PorterDuffXfermode(
                        android.graphics.PorterDuff.Mode.DST_IN,
                    )
                    canvas.drawRect(0f, 0f, px.toFloat(), px.toFloat(), paint)
                    paint.xfermode = null
                } else {
                    // No artwork to refract yet: translucent fill following
                    // the slider and one hairline rim, as before.
                    paint.color = android.graphics.Color.argb(
                        ((opacity + (blur - 8f) / 24f * 0.30f) * 255)
                            .roundToInt().coerceIn(0, 255), 255, 255, 255,
                    )
                    canvas.drawCircle(c, c, r, paint)
                    paint.style = android.graphics.Paint.Style.STROKE
                    paint.strokeWidth = 1.6f
                    paint.color = android.graphics.Color.argb(120, 255, 255, 255)
                    canvas.drawCircle(c, c, r - 1f, paint)
                    paint.style = android.graphics.Paint.Style.FILL
                }
            }
            if (toggleOn && !iconOnly) {
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = 3f
                paint.color = android.graphics.Color.argb(220, 255, 255, 255)
                canvas.drawCircle(c, c, r - 3f, paint)
            }
            // Glyph, inset like the layout padding it replaces.
            val icon = androidx.core.content.ContextCompat.getDrawable(context, iconRes)?.mutate()
            if (icon != null) {
                icon.setTint(
                    when {
                        darkGlyph -> android.graphics.Color.rgb(32, 24, 44)
                        iconOnly && !toggleOn &&
                            iconRes == R.drawable.ic_widget_shuffle ->
                            android.graphics.Color.argb(150, 255, 255, 255)
                        else -> android.graphics.Color.WHITE
                    },
                )
                val inset = (px * 0.225f).roundToInt()
                icon.setBounds(inset, inset, px - inset, px - inset)
                icon.draw(canvas)
            }
            fullCacheKey?.let {
                if (buttonCache.size > 192) buttonCache.clear()
                buttonCache[it] = bmp
            }
            return bmp
        }

        /**
         * [styledArt] memoised. Styling is a full-bitmap copy plus
         * the liquid lens; doing it on every refresh push saturated
         * the CPU the buttons and the session need, which is part
         * of how taps ended up queued behind widget work. The key
         * covers everything the recipe reads: the art itself, the
         * style, every slider, the size and the queue panel.
         */
        private fun cachedStyledArt(
            art: Bitmap,
            materialYou: Boolean,
            size: WidgetSize,
            snapshot: MediaWidgetSnapshot,
        ): Bitmap {
            val key = "${System.identityHashCode(art)}|${art.width}x${art.height}" +
                "|$materialYou|${size.widthDp}x${size.heightDp}|${size.wide}" +
                "|${snapshot.nextTitle.isNotBlank()}" +
                "|${AppSettings.widgetGlassOpacity.value}|${AppSettings.widgetGlassBlurDp.value}" +
                "|${AppSettings.widgetMaterialOpacity.value}|${AppSettings.widgetMaterialTint.value}" +
                "|${AppSettings.widgetMaterialTone.value}" +
                "|${AppSettings.widgetShowQueue.value}|${AppSettings.widgetShowLike.value}" +
                "|${AppSettings.widgetShowShuffle.value}"
            styledArtCache[key]?.takeIf { !it.isRecycled }?.let { return it }
            val styled = styledArt(art, materialYou, size, snapshot)
            if (styledArtCache.size > 8) styledArtCache.clear()
            styledArtCache[key] = styled
            return styled
        }

        private fun styledArt(
            art: Bitmap,
            materialYou: Boolean,
            size: WidgetSize,
            snapshot: MediaWidgetSnapshot,
        ): Bitmap {
            val copy = art.copy(Bitmap.Config.ARGB_8888, true) ?: return art
            val canvas = android.graphics.Canvas(copy)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            // The bottom panel (band + progress + queue when shown):
            // where the style actually lives. Fork v12.3.1: no double
            // border — the launcher clips the corners, so no rim is
            // drawn inside them; the panel is one surface.
            val showQueue = AppSettings.widgetShowQueue.value &&
                size.heightDp >= 175 && snapshot.nextTitle.isNotBlank()
            val panelDp = (if (size.wide) 60 else 66) + 6 + (if (showQueue) 58 else 0) +
                if ((size.wide || size.heightDp >= 175) &&
                    (AppSettings.widgetShowLike.value || AppSettings.widgetShowShuffle.value)
                ) 48 else 0
            val panelPx = copy.height * panelDp / size.heightDp.coerceAtLeast(1)
            val panelTop = (copy.height - panelPx).coerceAtLeast(0)
            // Fork v12.3.1: the painted panel fits the widget's real
            // edge exactly — full-bleed, square top, no inset rim or
            // highlight line. Anything smaller reads as a double bevel
            // inside the launcher's own clip.
            if (materialYou) {
                val opacity = AppSettings.widgetMaterialOpacity.value
                val tint = AppSettings.widgetMaterialTint.value
                val tone = AppSettings.widgetMaterialTone.value
                // Tonal container panel: opacity is its solidity,
                // tint pulls it toward the song wash, tone its
                // lightness. Rounded top corners, no border — the
                // Material You way.
                val base = (34 + tone * 96).roundToInt()
                val rC = (base * (1f - tint * 0.25f)).roundToInt()
                val gC = (base * 0.82f).roundToInt()
                val bC = (base * (1.1f + tint * 0.45f)).roundToInt().coerceAtMost(255)
                val fullAlpha = ((0.55f + opacity * 0.45f) * 255).roundToInt().coerceIn(0, 255)
                // Fork v12.3.2: no ugly dark square under the cover.
                // The tonal panel fades in from well above its top
                // edge, so the background is one continuous surface
                // from artwork to controls, Material You style.
                val fadeTop = (panelTop - copy.height * 0.22f).coerceAtLeast(0f)
                paint.shader = android.graphics.LinearGradient(
                    0f, fadeTop, 0f, copy.height.toFloat(),
                    intArrayOf(
                        android.graphics.Color.argb(0, rC, gC, bC),
                        android.graphics.Color.argb(fullAlpha / 2, rC, gC, bC),
                        android.graphics.Color.argb(fullAlpha, rC, gC, bC),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    android.graphics.Shader.TileMode.CLAMP,
                )
                canvas.drawRect(
                    0f, fadeTop, copy.width.toFloat(),
                    copy.height.toFloat(), paint,
                )
                paint.shader = null
            } else {
                val opacity = AppSettings.widgetGlassOpacity.value
                val blurDp = AppSettings.widgetGlassBlurDp.value
                // Liquid Glass panel over the baked blur: frosted
                // translucent wash (opacity slider), a soft top
                // highlight where light catches the edge, and the
                // frost slider deepening the wash. No rim stroke.
                // Fork v12.3.8: «el slider de difuminado de cristal no
                // hace casi nada» — it added at most 0.06 of white wash.
                // Anchored at the factory 8dp so the default look is the
                // one he approved; 0dp clears the panel, 24dp frosts it
                // hard, on top of the band blur itself (frostDp).
                val washAlpha = ((opacity * 0.42f + (blurDp - 8f) / 24f * 0.50f) * 255)
                    .roundToInt().coerceIn(0, 255)
                // Fork v12.3.2: fade in from above the panel edge —
                // starting the wash exactly at panelTop drew the
                // hard horizontal line he saw on the tall widget.
                val fadeTop = (panelTop - copy.height * 0.20f).coerceAtLeast(0f)
                paint.shader = android.graphics.LinearGradient(
                    0f, fadeTop, 0f, copy.height.toFloat(),
                    intArrayOf(
                        android.graphics.Color.argb(0, 255, 255, 255),
                        android.graphics.Color.argb(washAlpha, 255, 255, 255),
                        android.graphics.Color.argb(washAlpha / 3, 10, 10, 16),
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    android.graphics.Shader.TileMode.CLAMP,
                )
                canvas.drawRect(
                    0f, fadeTop, copy.width.toFloat(),
                    copy.height.toFloat(), paint,
                )
                paint.shader = null
                // Fork v12.3.8: Liquid Glass edge on the widget itself —
                // refraction, corner dispersion and rim highlight baked
                // over the cover/Canvas, same lens as the lock player.
                // Liquid Glass only; Material You keeps its tonal panel.
                val pxPerDp = copy.height / size.heightDp.coerceAtLeast(1).toFloat()
                // The Canvas cycle styles at half resolution; the corner
                // radius scales with the bitmap, not the widget.
                val radiusPx = size.cornerRadiusPx *
                    (copy.height.toFloat() / size.heightPx.coerceAtLeast(1))
                val lensed = MediaWidgetArt.liquidLens(
                    copy,
                    cornerRadiusPx = radiusPx,
                    pxPerDp = pxPerDp,
                )
                // Thin white Liquid Glass border, inside the edge.
                return MediaWidgetArt.glassBorder(lensed, radiusPx, pxPerDp)
            }
            return copy
        }

        private fun RemoteViews.setImageAlpha(viewId: Int, alpha: Int) =
            setInt(viewId, "setImageAlpha", alpha)

        /**
         * Opens the app on the full player.
         *
         * No action and no launcher category on purpose. `MainActivity` is
         * `singleTask`, and an `ACTION_MAIN`/`CATEGORY_LAUNCHER` intent aimed at
         * the root of an existing task can be treated as a launcher tap and
         * satisfied by bringing the task forward — without `onNewIntent`, which
         * is the half of the relay that runs whenever the app was already alive.
         * An explicit component with no action always delivers.
         */
        private fun openPlayer(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(PlayerDeepLink.EXTRA_OPEN_PLAYER, true)
            return PendingIntent.getActivity(
                context,
                REQUEST_OPEN_PLAYER,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        /**
         * A host that has gone away, or one that rejects the bitmap, is not worth
         * taking the process down for — and this runs from a broadcast, where an
         * escaping exception is a crash. False when the host
         * rejected the frame, so the caller can fall back to the
         * lightweight frame instead of freezing silently.
         */
        private fun AppWidgetManager.push(id: Int, views: RemoteViews): Boolean =
            runCatching { updateAppWidget(id, views) }.isSuccess

        /**
         * Ticker ticks as partial updates (fork v12.3.9): only the
         * progress, the play/pause glyph and, when cycling, the
         * background frame cross to the launcher — not the whole
         * RemoteViews with every button bitmap re-parcelled four
         * times a second, which is what made the big widgets lag
         * and left the play/pause glyph stuck behind the song.
         */
        private fun AppWidgetManager.partialPush(id: Int, views: RemoteViews): Boolean =
            runCatching { partiallyUpdateAppWidget(id, views) }.isSuccess

        private fun tickerViews(
            context: Context,
            widgetId: Int,
            snapshot: MediaWidgetSnapshot,
            size: WidgetSize,
            styledFrame: Bitmap?,
            toggleChanged: Boolean,
        ): RemoteViews {
            val layout =
                if (size.wide) R.layout.widget_media_wide else R.layout.widget_media_compact
            val views = RemoteViews(context.packageName, layout)
            styledFrame?.let { views.setImageViewBitmap(R.id.widget_art, it) }
            views.setProgressBar(
                R.id.widget_progress, 1000,
                (snapshot.liveProgress() * 1000).roundToInt(), false,
            )
            // Fork v1.0.0 (88): the tick repaints the play/pause
            // glyph but never rewired its click, so after a tap
            // the glyph could flip while the PendingIntent still
            // sent the previous command — tapping the play glyph
            // sent PAUSE, nothing happened, and only the second
            // tap (after a full push rewired it) worked. Glyph
            // and command now always cross together.
            if (snapshot.hasTrack) {
                views.setOnClickPendingIntent(
                    R.id.widget_toggle,
                    MediaWidgetActions.transportPendingIntent(
                        context,
                        if (snapshot.isPlaying) {
                            KeyEvent.KEYCODE_MEDIA_PAUSE
                        } else {
                            KeyEvent.KEYCODE_MEDIA_PLAY
                        },
                    ),
                )
            }
            val materialYou = materialYouNow()
            val showQueue = AppSettings.widgetShowQueue.value &&
                size.heightDp >= 175 && snapshot.nextTitle.isNotBlank()
            val roomy = size.wide || size.heightDp >= 175
            val showExtras = (roomy && snapshot.canLike && AppSettings.widgetShowLike.value) ||
                (roomy && AppSettings.widgetShowShuffle.value)
            val belowBandDp = 6f + (if (showQueue) 52f else 0f) +
                (if (showExtras) 48f else 0f)
            val buttonDp = if (size.wide) 44f else 40f
            val centreYDp = size.heightDp - belowBandDp -
                (if (size.wide) 30f else 24f)
            val centresXD = if (size.wide) {
                val next = size.widthDp - 4f - buttonDp / 2f
                listOf(next - 2 * buttonDp, next - buttonDp, next)
            } else {
                listOf(size.widthDp / 6f, size.widthDp / 2f, size.widthDp * 5f / 6f)
            }
            val centreXD = centresXD[1]
            // Fork v12.3.20: «en los canvas los botones solo se
            // quedan mostrando la transparencia del primer
            // fotograma, no reaccionan a tiempo real» and «los
            // botones se han quedado con la transparencia de la
            // cancion anterior». The discs were baked once per
            // track from the cover and never moved again. Now
            // every Canvas tick bakes all three discs from the
            // very frame being pushed — cached per frame in
            // bakedButton, so a looping clip reuses them — and
            // the glass refracts what is actually beneath it,
            // ten times a second, all three alike. Material You
            // discs carry no artwork, so they only repaint on a
            // play/pause change, below.
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                for (id in TRANSPORT) views.setViewPadding(id, 0, 0, 0, 0)
            }
            if (styledFrame != null && !materialYou) {
                fun frameDisc(iconRes: Int, centreX: Float) = bakedButton(
                    context, iconRes, materialYou,
                    art = styledFrame, size = size,
                    centreXD = centreX, centreYDp = centreYDp,
                    buttonDp = buttonDp,
                    cacheKey = "${snapshot.mediaId}|${size.widthDp}x${size.heightDp}",
                )
                views.setImageViewBitmap(
                    R.id.widget_previous,
                    frameDisc(R.drawable.ic_widget_previous, centresXD[0]),
                )
                views.setImageViewBitmap(
                    R.id.widget_toggle,
                    frameDisc(
                        if (snapshot.isPlaying) R.drawable.ic_widget_pause
                        else R.drawable.ic_widget_play,
                        centresXD[1],
                    ),
                )
                views.setImageViewBitmap(
                    R.id.widget_next,
                    frameDisc(R.drawable.ic_widget_next, centresXD[2]),
                )
                views.setContentDescription(
                    R.id.widget_toggle,
                    context.getString(
                        if (snapshot.isPlaying) R.string.widget_pause
                        else R.string.widget_play,
                    ),
                )
            } else if (toggleChanged) {
                views.setImageViewBitmap(
                    R.id.widget_toggle,
                    if (materialYou) {
                        bakedButton(
                            context,
                            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                            materialYou,
                            playFilled = true,
                            darkGlyph = true,
                        )
                    } else {
                        // Fork v12.3.15, the solid green button: the
                        // ticker used to bake this disc from a
                        // half-resolution Canvas frame (or a stale
                        // global one from another track), sampling
                        // the wrong region at the wrong scale, and
                        // cached the result under the same key as
                        // the real disc. The disc is now baked only
                        // from this widget's full-resolution art for
                        // this track — the same bitmap views() uses —
                        // so it is the same glass, never a solid
                        // colour. With no such art yet, the flat
                        // translucent fallback is drawn and, per
                        // bakedButton, not cached.
                        bakedButton(
                            context,
                            if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                            materialYou,
                            art = lastArt[widgetId]
                                ?.takeIf { lastArtTrack[widgetId] == snapshot.mediaId }
                                ?.let { cachedStyledArt(it, materialYou, size, snapshot) },
                            size = size,
                            centreXD = centreXD, centreYDp = centreYDp, buttonDp = buttonDp,
                            cacheKey = "${snapshot.mediaId}|${size.widthDp}x${size.heightDp}",
                        )
                    },
                )
                views.setContentDescription(
                    R.id.widget_toggle,
                    context.getString(
                        if (snapshot.isPlaying) R.string.widget_pause else R.string.widget_play,
                    ),
                )
            }
            return views
        }

        // ---- measuring ----

        private class WidgetSize(
            val wide: Boolean,
            val widthDp: Int,
            val heightDp: Int,
            val widthPx: Int,
            val heightPx: Int,
            val bandPx: Int,
            val cornerRadiusPx: Float,
        )

        /**
         * The size to draw this instance at, in bitmap pixels.
         *
         * The options bundle reports a range, not a size: the smallest the host
         * will make the widget in one orientation and the largest in the other.
         * Portrait wants min-width and max-height, landscape the reverse. Read
         * for the orientation in force now, so what is drawn matches what is on
         * screen — a widget rendered for the wrong orientation is stretched by
         * `fitXY`, and a vertical stretch is the one that shows, because it slides
         * the baked blur out of line with the band drawn over it.
         */
        private fun measure(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            fallbackWidthDp: Int,
        ): WidgetSize {
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val landscape =
                context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            // Clamped to a generous envelope around every size
            // these providers declare (110-288dp wide, up to
            // 340dp tall): a host that reports its whole screen,
            // or a resize range instead of the placed size, would
            // otherwise bake a bitmap at a nonsense aspect with
            // the band and button centres computed off-screen.
            // Real reported sizes pass through unchanged.
            val widthDp = (options?.getInt(
                if (landscape) {
                    AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                } else {
                    AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
                },
            )?.takeIf { it > 0 } ?: fallbackWidthDp).coerceIn(90, 480)
            val heightDp = (options?.getInt(
                if (landscape) {
                    AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                } else {
                    AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                },
            )?.takeIf { it > 0 } ?: FALLBACK_HEIGHT_DP).coerceIn(40, 480)

            val wide = widthDp >= WIDE_LAYOUT_MIN_DP
            val resources = context.resources
            val density = resources.displayMetrics.density
            val rawWidth = widthDp * density
            val rawHeight = heightDp * density
            // Every widget update parcels this bitmap to the host, which keeps it
            // for as long as the widget is on screen. Bounded so a tablet-sized
            // instance can't hand over something absurd; at phone sizes it never
            // binds.
            val longest = maxOf(rawWidth, rawHeight)
            val scale = if (longest > MAX_BITMAP_PX) MAX_BITMAP_PX / longest else 1f
            // Fork v1.0.0 (89): «cuando añades los botones de
            // estrella y aleatorio, la mitad de la imagen del
            // widget se pixela». The band sizes the artwork blur
            // (region = 2x band, sigmas proportional to it), so
            // adding the queue/extras rows to it stretched and
            // strengthened the blur over half the picture. The
            // band is the transport strip alone, as before; the
            // panel wash in styledArt still covers queue/extras.
            val band = resources.getDimensionPixelSize(
                if (wide) R.dimen.widget_band_wide else R.dimen.widget_band_compact,
            )
            return WidgetSize(
                wide = wide,
                widthDp = widthDp,
                heightDp = heightDp,
                widthPx = (rawWidth * scale).roundToInt().coerceAtLeast(1),
                heightPx = (rawHeight * scale).roundToInt().coerceAtLeast(1),
                // Scaled by the same factor as the bitmap, or the blurred region
                // would stop lining up with the band laid over it.
                bandPx = (band * scale).roundToInt().coerceAtLeast(1),
                cornerRadiusPx = resources.getDimension(R.dimen.widget_corner_radius) * scale,
            )
        }

        // ---- constants ----

        private val PROVIDERS = listOf(
            MediaWidgetSquare::class.java to SQUARE_WIDTH_DP,
            MediaWidgetWide::class.java to WIDE_WIDTH_DP,
        )

        private val TRANSPORT =
            intArrayOf(R.id.widget_previous, R.id.widget_toggle, R.id.widget_next)

        /**
         * Renders run on a process-wide scope rather than one tied to a receiver:
         * a provider instance lives only for the duration of one `onReceive`, and
         * [refresh] is not called from a receiver at all.
         *
         * Parallelism is capped at two (v12.3.15): styling Canvas
         * frames and baking glass discs is heavy bitmap work, and on
         * the unbounded Default pool three widgets doing it at once
         * starved the main thread and the session — taps queued
         * behind widget pixels. Two lanes keep the widgets moving
         * without ever owning the phone. The pill shares this scope
         * for the same reason.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        internal val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.Default.limitedParallelism(2),
        )

        @OptIn(ExperimentalCoroutinesApi::class)
        private val fastScope = CoroutineScope(
            SupervisorJob() + Dispatchers.Default.limitedParallelism(1),
        )

        /** A full render pass is running; refreshes mark it dirty instead of cancelling. */
        private val renderRunning = AtomicBoolean(false)
        private val renderDirty = AtomicBoolean(false)

        /** How long any one widget's artwork may take before it is given up on. */
        private const val RENDER_TIMEOUT_MS = 8_000L

        /** Clip search + download + extraction, after the cover is up. */
        private const val CLIP_TIMEOUT_MS = 20_000L

        /** One file's frame extraction / remux, however slow the codec stack. */
        private const val EXTRACT_TIMEOUT_MS = 20_000L

        /**
         * Partial ticker ticks before one full frame replaces the
         * cached tree on Android 17+ (see startTicker): 3 s of
         * Canvas, 7.5 s of progress-only.
         */
        private const val PARTIALS_BEFORE_FULL_RESET = 30

        /**
         * How long all of a broadcast's widgets together may take. Comfortably
         * inside the window a broadcast is allowed to stay open, which
         * [RENDER_TIMEOUT_MS] on its own no longer promises now that it is spent
         * per widget rather than across them.
         */
        private const val BROADCAST_BUDGET_MS = 8_000L

        /**
         * The cover each widget is currently showing.
         *
         * Kept so a render that fails has something truthful to fall back on —
         * see the push in [render]. Held strongly, which is the same thing the
         * launcher is already doing with these bitmaps for as long as the widget
         * is on screen, and dropped when the widget is.
         */
        private val lastArt = ConcurrentHashMap<Int, Bitmap>()

        /** Which track each widget's [lastArt] belongs to; art is never reused across tracks. */
        private val lastArtTrack = ConcurrentHashMap<Int, String?>()

        /** Styled art by recipe key; see cachedStyledArt. */
        private val styledArtCache = ConcurrentHashMap<String, Bitmap>()

        /** When a Canvas lookup last missed, by track; see canvasFrames. */
        private val framesMissCache = ConcurrentHashMap<String, Long>()

        /** How long a Canvas miss is remembered before searching again. */
        private const val CANVAS_MISS_TTL_MS = 5 * 60_000L

        /** Baked glass discs by artwork/style; Canvas discs are per frame. */
        private val buttonCache = ConcurrentHashMap<String, Bitmap>()

        /** Progress + background-frame tickers, by widget id. */
        private val tickerJobs = ConcurrentHashMap<Int, Job>()

        /** Styled Canvas frames by track/size/style, across ticker restarts. */
        private val styledFramesCache =
            ConcurrentHashMap<String, Array<Bitmap?>>()

        /** Extracted Canvas / Apple frames by track, ready to cycle. */
        private val framesCache = ConcurrentHashMap<String, List<Bitmap>>()

        /** Shared clip resolutions in flight, by track; see canvasFrames. */
        private val framesInFlight =
            mutableMapOf<String, Deferred<List<Bitmap>>>()

        /** A widget background clip is a few seconds; cap the download. */
        private const val MAX_CLIP_BYTES = 16L * 1024 * 1024

        /**
         * Mean luma (0-255) under which a Canvas frame counts as the
         * near-black a precise seek sometimes returns, not as a real
         * dark scene — those still read well above this.
         */
        private const val MIN_FRAME_LUMA = 10f

        /**
         * Distinct frames a background clip must yield to count as
         * animated (v12.3.18). One frame is a still picture, however
         * it was extracted; Canvas yields far more than this.
         */
        private const val MIN_ANIMATED_FRAMES = 4

        private const val MAX_BITMAP_PX = 1_200f

        private const val ALPHA_ENABLED = 255
        private const val ALPHA_DISABLED = 90

        /** What the placeholder composite is remembered under. */
        private const val KEY_NO_ARTWORK = "no-artwork"

        private const val REQUEST_OPEN_PLAYER = 0
    }
}

/** Grid spans, by the launcher's own arithmetic: a span of n cells is 70n − 30 dp. */
private const val SQUARE_WIDTH_DP = 110

private const val WIDE_WIDTH_DP = 250

private const val FALLBACK_HEIGHT_DP = 110

/** The 2×2 entry in the picker. See `res/xml/widget_media_square.xml`. */
class MediaWidgetSquare : MediaWidget() {
    override val fallbackWidthDp = SQUARE_WIDTH_DP
}

/** The 4×2 entry in the picker. See `res/xml/widget_media_wide.xml`. */
class MediaWidgetWide : MediaWidget() {
    override val fallbackWidthDp = WIDE_WIDTH_DP
}
