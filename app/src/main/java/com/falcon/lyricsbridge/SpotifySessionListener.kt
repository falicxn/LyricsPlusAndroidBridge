package com.falcon.lyricsbridge

import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.content.ComponentName
import android.os.SystemClock
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledFuture

class SpotifySessionListener : NotificationListenerService() {
    private val executor = Executors.newSingleThreadScheduledExecutor()
    @Volatile private var connected = false
    private var pollTask: ScheduledFuture<*>? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        if (pollTask == null || pollTask?.isCancelled == true) {
            pollTask = executor.scheduleAtFixedRate({ publishCurrentTrack() }, 0, 250, TimeUnit.MILLISECONDS)
        }
    }

    override fun onListenerDisconnected() {
        connected = false
        pollTask?.cancel(false)
        pollTask = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        connected = false
        pollTask?.cancel(true)
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun publishCurrentTrack() {
        if (!connected) return
        try {
            val manager = getSystemService(MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
            val sessions = manager.getActiveSessions(ComponentName(this, SpotifySessionListener::class.java))
            val controller = sessions.firstOrNull {
                it.packageName == "com.spotify.music" &&
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: sessions.firstOrNull { it.packageName == "com.spotify.music" }

            if (controller == null) {
                send(JSONObject().put("title", "").toString())
                return
            }

            val metadata = controller.metadata
            val state = controller.playbackState
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
            val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
            val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L

            val basePosition = state?.position ?: 0L
            val elapsed = if (state != null && state.lastPositionUpdateTime > 0L) {
                (SystemClock.elapsedRealtime() - state.lastPositionUpdateTime).coerceAtLeast(0L)
            } else 0L
            val playing = state?.state == PlaybackState.STATE_PLAYING
            val estimatedPosition = if (playing && state != null) {
                basePosition + (elapsed * state.playbackSpeed).toLong()
            } else {
                basePosition
            }
            val position = if (duration > 0L) estimatedPosition.coerceIn(0L, duration) else estimatedPosition

            val payload = JSONObject()
                .put("title", title)
                .put("artist", artist)
                .put("album", album)
                .put("durationMs", duration)
                .put("positionMs", position)
                .put("isPlaying", playing)
            send(payload.toString())
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    // LyricsPlus listens on 8974. Kangetsu's modified receiver listens on 8975.
    // Each endpoint is attempted independently so one missing mod cannot block the other.
    private fun send(json: String) {
        postTo("http://127.0.0.1:8974/update", json)
        postTo("http://127.0.0.1:8975/update", json)
    }

    private fun postTo(endpoint: String, json: String) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 300
                readTimeout = 300
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(json) }
            val response = if (connection.responseCode < 400) connection.inputStream else connection.errorStream
            response?.close()
        } catch (_: Exception) {
            // Either mod may be absent; keep sending to the other endpoint.
        } finally {
            connection?.disconnect()
        }
    }
}
