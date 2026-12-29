package com.music.bitchord.widget

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.KeyEvent

/**
 * The Quick Settings tile: plays or pauses whatever BitChord last had queued,
 * streamed or local, without opening the app.
 *
 * A tap sends the explicit end state the tile shows — PLAY when paused,
 * PAUSE when playing — through the same media-button path as the widget
 * buttons (see [MediaWidgetActions]); never a toggle, so a late or
 * repeated tap cannot invert playback. The tile draws the widget's
 * snapshot and follows it while the panel is open: the service saves a
 * new one on every play, pause and track change.
 */
class PlaybackTile : TileService() {

    private val redraw = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> draw() }

    override fun onStartListening() {
        MediaWidgetSnapshot.prefs(this).registerOnSharedPreferenceChangeListener(redraw)
        draw()
    }

    override fun onStopListening() {
        MediaWidgetSnapshot.prefs(this).unregisterOnSharedPreferenceChangeListener(redraw)
    }

    override fun onClick() {
        val snapshot = MediaWidgetSnapshot.load(this)
        val keyCode = if (snapshot.isPlaying) {
            KeyEvent.KEYCODE_MEDIA_PAUSE
        } else {
            KeyEvent.KEYCODE_MEDIA_PLAY
        }
        runCatching {
            MediaWidgetActions.transportPendingIntent(this, keyCode).send()
        }
    }

    private fun draw() {
        val tile = qsTile ?: return
        val snapshot = MediaWidgetSnapshot.load(this)
        tile.state = if (snapshot.isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = snapshot.title.takeIf { snapshot.hasTrack }
        }
        tile.updateTile()
    }
}
