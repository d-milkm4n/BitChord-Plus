package com.music.bitchord.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.PowerManager
import android.view.KeyEvent
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LockScreenStyle
import com.music.bitchord.playback.PlayerDeepLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * The 4×1 widget: a capsule with the cover in a circle, the track, and Like /
 * previous / play / next / Shuffle.
 *
 * Its own provider rather than a third size of [MediaWidget]: a different
 * shape with a different picture. It reads the same [MediaWidgetSnapshot],
 * shares the same [MediaWidgetActions], and draws two bitmaps through
 * [MediaWidgetArt] — the round cover, and the capsule's body, which is the cover
 * itself (or a Canvas frame) filling the capsule at its exact size, frosted
 * by the glass blur slider.
 */
class MediaWidgetPill : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        renderAsync(context, ids)
    }

    /** A resize changes the capsule's width, and its body is drawn to size. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle?,
    ) {
        renderAsync(context, intArrayOf(id))
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        for (id in ids) {
            lastBody.remove(id)
            tickerJobs.remove(id)?.cancel()
        }
    }

    private fun renderAsync(context: Context, ids: IntArray) {
        // Same first-frame guarantee as MediaWidget.renderAsync:
        // on Android 17+, a capsule this process has never
        // rendered gets a bitmap-free but wired frame at once,
        // so a queued/killed async render cannot leave it dead.
        if (android.os.Build.VERSION.SDK_INT >= 37) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val snapshot = MediaWidgetSnapshot.load(context)
                for (id in ids) {
                    if (lastBody[id] == null) {
                        manager.push(id, views(context, snapshot, null, null))
                    }
                }
            }
        }
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                render(app, ids)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep whatever the capsule already shows.
            } finally {
                runCatching { pending.finish() }
            }
        }
    }

    companion object {

        /** Redraws every placed 4×1 widget. Called from [MediaWidget.refresh]. */
        internal fun refresh(context: Context) {
            val app = context.applicationContext
            // Fork v12.3.15: same rule as the big widgets — a pass
            // is never cancelled by the next refresh (that starved
            // Canvas resolution and left stale glyphs); a refresh
            // during a pass marks it dirty and it runs once more.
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
                        val ids = runCatching {
                            manager.getAppWidgetIds(
                                ComponentName(app, MediaWidgetPill::class.java),
                            )
                        }.getOrNull()
                        if (ids == null || ids.isEmpty()) break
                        try {
                            render(app, ids)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // Keep the last frame; next refresh retries.
                        }
                    } while (renderDirty.get())
                } finally {
                    renderRunning.set(false)
                    if (renderDirty.get()) refresh(app)
                }
            }
        }

        /**
         * Pushes the controls at once when either picture still has to be drawn,
         * for the same reason [MediaWidget] does: a tap should be answered in a
         * frame, not after a cover fetch. The disc is one size and shared; the
         * body is per instance, because each can be a different width.
         */
        private suspend fun render(context: Context, ids: IntArray) {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val snapshot = MediaWidgetSnapshot.load(context)
            val key = snapshot.artworkUrl
            val resources = context.resources
            val discPx = resources.getDimensionPixelSize(R.dimen.widget_pill_art)
            val heightPx = resources.getDimensionPixelSize(R.dimen.widget_pill_height)
            // The glass blur slider frosts the capsule's cover background;
            // Material You has no blur, so its cover stays sharp.
            val blurDp = if (AppSettings.widgetStyle.value == LockScreenStyle.MATERIAL_YOU) 0f
                else AppSettings.widgetGlassBlurDp.value
            for (id in ids) {
              try {
                tickerJobs.remove(id)?.cancel()
                val widthPx = widthPx(context, manager, id)
                val cachedDisc = key?.let { MediaWidgetArt.peekCircle(it, discPx) }
                val cachedBody = key?.let { MediaWidgetArt.peekPill(it, widthPx, heightPx, blurDp) }
                if (cachedDisc == null || cachedBody == null) {
                    // With what this widget last drew, not with nothing: a
                    // RemoteViews replaces the whole tree. See MediaWidget.render.
                    manager.push(
                        id,
                        views(
                            context, snapshot, cachedDisc ?: lastDisc,
                            cachedBody ?: lastBody[id],
                            preStyledBody = cachedBody == null && id in lastBodyStyled,
                        ),
                    ) { views(context, snapshot, null, null) }
                }
                val drawn = withTimeoutOrNull(RENDER_TIMEOUT_MS) {
                    val disc = cachedDisc ?: key?.let {
                        MediaWidgetArt.circle(context, snapshot.artworkUrl, discPx, it)
                    }
                    disc to (cachedBody ?: MediaWidgetArt.pill(
                        context, snapshot.artworkUrl, widthPx, heightPx, key, blurDp = blurDp,
                    ))
                } ?: continue
                val (disc, body) = drawn
                // A track with no cover, or one that failed, shows the
                // placeholder disc rather than the previous track's picture.
                lastDisc = disc
                lastBody[id] = body
                lastBodyStyled.remove(id)
                // Fresh transport after the wait (see MediaWidget).
                val afterCover = MediaWidgetSnapshot.load(context)
                    .takeIf { it.mediaId == snapshot.mediaId } ?: snapshot
                manager.push(id, views(context, afterCover, disc, body)) {
                    views(context, afterCover, null, null)
                }
                // Fork v12.3.8: the small widget like the sample, cover
                // background — and when Canvas / animated artwork is on,
                // that clip as the background, cycling like the wide and
                // tall widgets, falling back to the cover above. The cover
                // is already up, so a slow clip lookup never blanks it.
                val bgWanted = snapshot.hasTrack && AppSettings.widgetPillCoverBg.value &&
                    (AppSettings.widgetCanvasBg.value || AppSettings.widgetAnimatedArtBg.value)
                if (!bgWanted) continue
                // Same clip budget as the big widgets (v12.3.16):
                // 8 s gave up on clips the big widgets then landed.
                val frames = withTimeoutOrNull(20_000L) {
                    MediaWidget.canvasFrames(context, snapshot)
                }.orEmpty()
                if (frames.isEmpty()) continue
                val frameBody = MediaWidgetArt.pill(
                    context, snapshot.artworkUrl, widthPx, heightPx, null,
                    frame = frames.first(), blurDp = blurDp,
                )
                lastBody[id] = frameBody
                lastBodyStyled.remove(id)
                val afterClip = MediaWidgetSnapshot.load(context)
                    .takeIf { it.mediaId == snapshot.mediaId } ?: snapshot
                manager.push(id, views(context, afterClip, disc, frameBody)) {
                    views(context, afterClip, null, null)
                }
                if (frames.size > 1) {
                    startTicker(context, manager, id, afterClip, widthPx, heightPx, blurDp, frames)
                }
              } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
              } catch (_: Exception) {
                // This capsule keeps its last frame; the rest
                // still get theirs.
              }
            }
        }

        /** Cycles Canvas / animated-artwork frames in the capsule, like [MediaWidget]'s ticker. */
        private fun startTicker(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            snapshot: MediaWidgetSnapshot,
            widthPx: Int,
            heightPx: Int,
            blurDp: Float,
            frames: List<Bitmap>,
        ) {
            tickerJobs.remove(id)?.cancel()
            tickerJobs[id] = scope.launch {
                // Fork v12.3.8: Canvas more fluid and faster, not a frame
                // a second. 32 frames cycling at 225 ms, each styled once
                // at half resolution and cached for the next loop, so a
                // tick is a parcel, not a re-render.
                val cacheKey = "${snapshot.mediaId}|$widthPx|$blurDp"
                val styledCache = styledCacheByTrack.getOrPut(cacheKey) {
                    arrayOfNulls(frames.size)
                }.takeIf { it.size == frames.size } ?: arrayOfNulls<Bitmap>(frames.size)
                    .also { styledCacheByTrack[cacheKey] = it }
                val startedAt = android.os.SystemClock.elapsedRealtime()
                var lastPlaying: Boolean? = null
                var partialsSinceFull = 0
                val power = context.getSystemService(PowerManager::class.java)
                while (isActive) {
                    delay(100L)
                    // Screen off: nobody sees the capsule, and ten
                    // bitmap pushes a second only build backlog.
                    if (power != null && !power.isInteractive) continue
                    val now = MediaWidgetSnapshot.load(context)
                    if (!now.hasTrack || now.mediaId != snapshot.mediaId) break
                    val index = (((android.os.SystemClock.elapsedRealtime() - startedAt) / 100L)
                        % frames.size).toInt()
                    val body = styledCache[index] ?: styledBody(
                        MediaWidgetArt.pill(
                            context, now.artworkUrl,
                            (widthPx / 2).coerceAtLeast(1),
                            (heightPx / 2).coerceAtLeast(1),
                            null, frame = frames[index], blurDp = blurDp,
                        ),
                    ).also { styledCache[index] = it }
                    lastBody[id] = body
                    lastBodyStyled.add(id)
                    // Android 17 partial-merge ceiling: every 30
                    // ticks one full frame replaces the cached
                    // tree instead (see MediaWidget.startTicker).
                    // Same body bitmap, already styled.
                    if (android.os.Build.VERSION.SDK_INT >= 37 &&
                        ++partialsSinceFull >= PARTIALS_BEFORE_FULL_RESET
                    ) {
                        partialsSinceFull = 0
                        lastPlaying = now.isPlaying
                        if (!manager.push(
                                id,
                                views(
                                    context, now, lastDisc, body,
                                    preStyledBody = true,
                                ),
                            ) { views(context, now, null, null) }
                        ) break
                        continue
                    }
                    // Partial tick (fork v12.3.9): only the body and
                    // the play/pause glyph cross, not the whole tree.
                    val partial = RemoteViews(context.packageName, R.layout.widget_media_pill)
                    partial.setImageViewBitmap(R.id.widget_pill_bg, body)
                    partial.setImageAlpha(R.id.widget_pill_bg, bodyAlpha())
                    // Only when it flips: repainting the glyph every
                    // tick is the glitch the user saw.
                    if (now.isPlaying != lastPlaying) {
                        partial.setImageViewResource(
                            R.id.widget_toggle,
                            if (now.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                        )
                        lastPlaying = now.isPlaying
                    }
                    // Fork v1.0.0 (88): same rule as the big
                    // widgets — the tick flipped the glyph without
                    // rewiring its click, so the first tap after a
                    // flip sent the previous command and did
                    // nothing. Command crosses with every tick.
                    partial.setOnClickPendingIntent(
                        R.id.widget_toggle,
                        MediaWidgetActions.transportPendingIntent(
                            context,
                            if (now.isPlaying) {
                                KeyEvent.KEYCODE_MEDIA_PAUSE
                            } else {
                                KeyEvent.KEYCODE_MEDIA_PLAY
                            },
                        ),
                    )
                    if (runCatching {
                            manager.partiallyUpdateAppWidget(id, partial)
                        }.isFailure
                    ) {
                        // Host rejecting frames: leave a wired
                        // bitmap-free capsule and stop ticking.
                        manager.push(id, views(context, now, null, null))
                        break
                    }
                }
            }
        }

        /**
         * The capsule's width in pixels: the widget's width for the orientation
         * in force, as [MediaWidget.measure] reads it. The capsule is
         * match_parent, so it is exactly this wide and the body bitmap lands
         * 1:1 — its round ends stay round rather than being stretched.
         */
        private fun widthPx(context: Context, manager: AppWidgetManager, id: Int): Int {
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val landscape =
                context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            // Generous envelope around the declared 180dp-to-
            // full-width range; real sizes pass through (see
            // MediaWidget.measure).
            val widthDp = (options?.getInt(
                if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            )?.takeIf { it > 0 } ?: FALLBACK_WIDTH_DP).coerceIn(120, 600)
            return (widthDp * context.resources.displayMetrics.density).roundToInt().coerceIn(1, MAX_WIDTH_PX)
        }

        private fun views(
            context: Context,
            snapshot: MediaWidgetSnapshot,
            disc: Bitmap?,
            body: Bitmap?,
            preStyledBody: Boolean = false,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_media_pill)
            disc?.let { views.setImageViewBitmap(R.id.widget_art, it) }
            body?.let {
                // Fork: «si muevo los sliders de los widgets quiero
                // que tambien se vea afectado la transparencia,
                // opacidad y esas cosas de la caja de este widget
                // (el mas pequeño) que no cambia nada». The capsule
                // body takes the same style + sliders as the wide
                // and tall widgets: wash baked in, solidity as the
                // image alpha, text and buttons left opaque.
                views.setImageViewBitmap(
                    R.id.widget_pill_bg,
                    if (preStyledBody) it else styledBody(it),
                )
                views.setImageAlpha(R.id.widget_pill_bg, bodyAlpha())
                // The translucent stand-in capsule would show through the
                // body's own transparency and darken it unevenly.
                views.setInt(R.id.widget_pill_bg, "setBackgroundResource", 0)
            }

            views.setTextViewText(
                R.id.widget_title,
                when {
                    !snapshot.hasTrack -> context.getString(R.string.widget_nothing_played)
                    snapshot.artist.isBlank() -> snapshot.title
                    else -> "${snapshot.title} - ${snapshot.artist}"
                },
            )

            views.setImageViewResource(
                R.id.widget_toggle,
                if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )
            views.setContentDescription(
                R.id.widget_toggle,
                context.getString(if (snapshot.isPlaying) R.string.widget_pause else R.string.widget_play),
            )
            // Hidden rather than greyed, like the player's: the spacers either
            // side of the transport share the room out evenly without it.
            views.setViewVisibility(
                R.id.widget_like,
                if (snapshot.canLike && AppSettings.widgetShowLike.value) View.VISIBLE else View.GONE,
            )
            views.setViewVisibility(
                R.id.widget_shuffle,
                if (AppSettings.widgetShowShuffle.value) View.VISIBLE else View.GONE,
            )
            views.setImageViewResource(
                R.id.widget_like,
                if (snapshot.isLiked) R.drawable.ic_widget_star_filled else R.drawable.ic_widget_star,
            )
            views.setContentDescription(
                R.id.widget_like,
                context.getString(if (snapshot.isLiked) R.string.remove_from_liked else R.string.like),
            )
            // Fork: like and shuffle icon only — no round button,
            // no outline. Shuffle reads by its strength.
            views.setInt(R.id.widget_like, "setBackgroundResource", android.R.color.transparent)
            views.setInt(R.id.widget_shuffle, "setBackgroundResource", android.R.color.transparent)
            views.setImageAlpha(
                R.id.widget_shuffle,
                if (snapshot.shuffleEnabled) ALPHA_ENABLED else 150,
            )
            views.setContentDescription(
                R.id.widget_shuffle,
                context.getString(if (snapshot.shuffleEnabled) R.string.shuffle_on else R.string.shuffle_off),
            )

            val open = openPlayer(context)
            views.setOnClickPendingIntent(R.id.widget_pill, open)

            if (snapshot.hasTrack) {
                views.setImageAlpha(R.id.widget_toggle, ALPHA_ENABLED)
                views.setImageAlpha(R.id.widget_like, ALPHA_ENABLED)
                views.setImageAlpha(
                    R.id.widget_previous,
                    if (snapshot.hasPrevious) ALPHA_ENABLED else ALPHA_DISABLED,
                )
                views.setImageAlpha(
                    R.id.widget_next,
                    if (snapshot.hasNext) ALPHA_ENABLED else ALPHA_DISABLED,
                )
                // Transport is explicit end states straight to the
                // session (v12.3.15, see MediaWidgetActions); only
                // Like and Shuffle go through the receiver.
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
                // Nothing to control yet; every button opens the app instead.
                // See MediaWidget.views.
                for (button in ACTIONS) {
                    views.setImageAlpha(button, ALPHA_DISABLED)
                    views.setOnClickPendingIntent(button, open)
                }
            }
            return views
        }

        /** The capsule's solidity from the active style's opacity slider. */
        private fun bodyAlpha(): Int {
            val opacity = if (AppSettings.widgetStyle.value == LockScreenStyle.MATERIAL_YOU) {
                AppSettings.widgetMaterialOpacity.value
            } else {
                AppSettings.widgetGlassOpacity.value
            }
            return (120 + opacity * 135).roundToInt().coerceIn(0, 255)
        }

        /**
         * The capsule body with the widget style baked over it, the
         * same recipe [MediaWidget] lays on its panel: Material You
         * a tonal wash from opacity/tint/tone, Liquid Glass a
         * frosted white wash from transparency and blur.
         */
        private fun styledBody(body: Bitmap): Bitmap {
            val copy = body.copy(Bitmap.Config.ARGB_8888, true) ?: return body
            val canvas = android.graphics.Canvas(copy)
            // Fork v12.3.16: «si esta desactivada que solo muestre
            // el efecto glass del contenedor, sin fondo. que se
            // vea el fondo de pantalla». Clear the cover away and
            // keep only the wash, tint and glass rim over the
            // wallpaper. The song accent below still reads the
            // original body, so the tint keeps working.
            if (!AppSettings.widgetPillCoverBg.value) {
                canvas.drawColor(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.PorterDuff.Mode.CLEAR,
                )
            }
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            if (AppSettings.widgetStyle.value == LockScreenStyle.MATERIAL_YOU) {
                val opacity = AppSettings.widgetMaterialOpacity.value
                val tint = AppSettings.widgetMaterialTint.value
                val tone = AppSettings.widgetMaterialTone.value
                val base = (34 + tone * 96).roundToInt()
                paint.color = android.graphics.Color.argb(
                    ((0.25f + 0.55f * opacity) * 255).roundToInt().coerceIn(0, 255),
                    (base * (1f - tint * 0.25f)).roundToInt(),
                    (base * 0.82f).roundToInt(),
                    (base * (1.1f + tint * 0.45f)).roundToInt().coerceAtMost(255),
                )
            } else {
                val opacity = AppSettings.widgetGlassOpacity.value
                val blurDp = AppSettings.widgetGlassBlurDp.value
                // Fork v12.3.8: the blur slider must be felt — it added
                // at most 0.06 of wash. Anchored at the factory 8dp (the
                // approved look); 0 clears, 24 frosts hard, over the real
                // cover blur in MediaWidgetArt.pill.
                // Cover off (v12.3.17) the wash is the only frost
                // over the wallpaper, so it starts a little stronger;
                // the sliders still move it the same way.
                val coverOffBoost = if (AppSettings.widgetPillCoverBg.value) 0f else 0.08f
                paint.color = android.graphics.Color.argb(
                    ((opacity * 0.35f + (blurDp - 8f) / 24f * 0.50f + coverOffBoost) * 255)
                        .roundToInt().coerceIn(0, 255),
                    255, 255, 255,
                )
            }
            // Fork v12.3.7: «hay un doble borde (doble box) en el
            // widget de liquid glass pequeño, corrigelo y deja solo
            // el borde mas redondeado». The wash was a full rectangle
            // laid over the capsule bitmap, so its square corners
            // read as a second, less-rounded box around the capsule.
            // Clip to the capsule itself: one border, the roundest.
            val capsule = android.graphics.Path().apply {
                addRoundRect(
                    android.graphics.RectF(0f, 0f, copy.width.toFloat(), copy.height.toFloat()),
                    copy.height / 2f, copy.height / 2f,
                    android.graphics.Path.Direction.CW,
                )
            }
            canvas.clipPath(capsule)
            canvas.drawRect(
                0f, 0f, copy.width.toFloat(), copy.height.toFloat(), paint,
            )
            // Fork v12.3.9: «tintar el widget pequeño con el color de la
            // cancion como la pildora de la barra de navegacion» — the
            // mini player pill lays the artwork accent over the whole
            // capsule; same here, accent read off the cover body
            // itself (saturation-weighted, so a grey sleeve tints grey
            // and a red one tints red). v12.3.18: strength from the
            // Liquid Glass tint slider (the old switch's fixed 0.38
            // is where a migrated setting starts); Material You
            // keeps its own tint slider instead.
            val pillTint = AppSettings.widgetPillSongTint.value
            if (pillTint > 0f &&
                AppSettings.widgetStyle.value != LockScreenStyle.MATERIAL_YOU
            ) {
                val accent = songAccent(body)
                if (accent != null) {
                    paint.color = android.graphics.Color.argb(
                        (pillTint * 255).roundToInt().coerceIn(0, 255),
                        android.graphics.Color.red(accent),
                        android.graphics.Color.green(accent),
                        android.graphics.Color.blue(accent),
                    )
                    canvas.drawRect(
                        0f, 0f, copy.width.toFloat(), copy.height.toFloat(), paint,
                    )
                }
            }
            // Fork v12.3.8: the same Liquid Glass as the nav bar / lock
            // player — edge refraction, corner dispersion and the rim
            // highlight, baked over the cover background (RemoteViews
            // cannot sample a backdrop). Liquid Glass only.
            if (AppSettings.widgetStyle.value != LockScreenStyle.MATERIAL_YOU) {
                // Fork v12.3.17: cover background off, the lens had
                // only the faint wash to bend and the capsule read
                // as bare wallpaper — «solo se ve el fondo sin mas».
                // A widget cannot refract the launcher's wallpaper
                // (see MediaWidgetArt.glassRimOnly for why baking it
                // is not viable either), so the curved edge carries
                // the glass: refraction band, aberration fringe and
                // specular rim over a transparent centre.
                val lensed = if (!AppSettings.widgetPillCoverBg.value) {
                    MediaWidgetArt.glassRimOnly(
                        copy,
                        cornerRadiusPx = copy.height / 2f,
                        pxPerDp = copy.height / 78f,
                    )
                } else {
                    MediaWidgetArt.liquidLens(
                        copy,
                        cornerRadiusPx = copy.height / 2f,
                        pxPerDp = copy.height / 78f,
                    )
                }
                return MediaWidgetArt.glassBorder(
                    lensed, copy.height / 2f, copy.height / 78f,
                )
            }
            return copy
        }

        /** Saturation-weighted average colour of the cover body. */
        private fun songAccent(body: Bitmap): Int? {
            val stepX = maxOf(1, body.width / 48)
            val stepY = maxOf(1, body.height / 24)
            var rSum = 0.0; var gSum = 0.0; var bSum = 0.0; var wSum = 0.0
            var y = stepY / 2
            while (y < body.height) {
                var x = stepX / 2
                while (x < body.width) {
                    val c = body.getPixel(x, y)
                    if (android.graphics.Color.alpha(c) > 200) {
                        val r = android.graphics.Color.red(c)
                        val g = android.graphics.Color.green(c)
                        val b = android.graphics.Color.blue(c)
                        val max = maxOf(r, g, b)
                        val min = minOf(r, g, b)
                        val saturation = if (max == 0) 0f else (max - min).toFloat() / max
                        val weight = 0.15 + saturation * saturation * 2.0
                        rSum += r * weight; gSum += g * weight; bSum += b * weight
                        wSum += weight
                    }
                    x += stepX
                }
                y += stepY
            }
            if (wSum == 0.0) return null
            return android.graphics.Color.rgb(
                (rSum / wSum).roundToInt().coerceIn(0, 255),
                (gSum / wSum).roundToInt().coerceIn(0, 255),
                (bSum / wSum).roundToInt().coerceIn(0, 255),
            )
        }

        private fun RemoteViews.setImageAlpha(viewId: Int, alpha: Int) =
            setInt(viewId, "setImageAlpha", alpha)

        /** Same intent as [MediaWidget]'s, and why it has no action is explained there. */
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
         * False when the host rejected the frame; [fallback] is
         * then tried once — the bitmap-free capsule, same text
         * and buttons (see MediaWidget.push).
         */
        private fun AppWidgetManager.push(
            id: Int,
            views: RemoteViews,
            fallback: (() -> RemoteViews)? = null,
        ): Boolean {
            if (runCatching { updateAppWidget(id, views) }.isSuccess) return true
            if (fallback != null) {
                runCatching { updateAppWidget(id, fallback()) }
            }
            return false
        }

        /** Every button, for the nothing-played branch that sends them all to the app. */
        private val ACTIONS = listOf(
            R.id.widget_like,
            R.id.widget_previous,
            R.id.widget_toggle,
            R.id.widget_next,
            R.id.widget_shuffle,
        )

        /** Shared with the big widgets: two lanes of bitmap work, never the whole pool. */
        private val scope get() = MediaWidget.scope

        /** The disc all instances currently show. @see render */
        @Volatile
        private var lastDisc: Bitmap? = null

        /** The body each instance currently shows. @see render */
        private val lastBody = ConcurrentHashMap<Int, Bitmap>()

        /** Ids whose last body is already styled (Canvas cycle cache). */
        private val lastBodyStyled = ConcurrentHashMap.newKeySet<Int>()

        /** Canvas frame cyclers, by widget id. */
        private val tickerJobs = ConcurrentHashMap<Int, Job>()

        /** Styled Canvas bodies by track, across ticker restarts. */
        private val styledCacheByTrack =
            ConcurrentHashMap<String, Array<Bitmap?>>()

        private val renderRunning = AtomicBoolean(false)
        private val renderDirty = AtomicBoolean(false)

        /** Four cells by the launcher's 70n − 30 arithmetic, for a host that hasn't said. */
        private const val FALLBACK_WIDTH_DP = 250

        /** Bounds the bitmap parcelled to the host on a tablet-wide instance. */
        private const val MAX_WIDTH_PX = 1_600

        private const val RENDER_TIMEOUT_MS = 8_000L

        /** Partial ticks before one full frame on Android 17+. */
        private const val PARTIALS_BEFORE_FULL_RESET = 30

        private const val ALPHA_ENABLED = 255
        private const val ALPHA_DISABLED = 90

        private const val REQUEST_OPEN_PLAYER = 0
    }
}
