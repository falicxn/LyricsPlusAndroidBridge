package com.falcon.lyricsbridge

import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.content.ComponentName
import android.os.SystemClock
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledFuture

class SpotifySessionListener : NotificationListenerService() {
    private val executor = Executors.newSingleThreadScheduledExecutor()
    @Volatile private var connected = false
    @Volatile private var latestPayload = JSONObject().put("title", "").toString()
    @Volatile private var receiver: ServerSocket? = null
    private var pollTask: ScheduledFuture<*>? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
        startReceiver()
        if (pollTask == null || pollTask?.isCancelled == true) {
            pollTask = executor.scheduleAtFixedRate({ publishCurrentTrack() }, 0, 250, TimeUnit.MILLISECONDS)
        }
    }

    override fun onListenerDisconnected() {
        connected = false
        pollTask?.cancel(false)
        pollTask = null
        closeReceiver()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        connected = false
        pollTask?.cancel(true)
        closeReceiver()
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun startReceiver() {
        if (receiver != null) return
        Thread({
            try {
                val socket = ServerSocket(8975, 16, java.net.InetAddress.getByName("127.0.0.1"))
                receiver = socket
                while (connected && !socket.isClosed) {
                    val client = socket.accept()
                    Thread({ handleRequest(client) }, "Kangetsu bridge HTTP").apply {
                        isDaemon = true
                        start()
                    }
                }
            } catch (_: Exception) {
                // The bridge can still serve LyricsPlus on 8974 if this local receiver is unavailable.
            } finally {
                closeReceiver()
            }
        }, "Kangetsu Android Bridge").apply {
            isDaemon = true
            start()
        }
    }

    private fun handleRequest(client: Socket) {
        try {
            client.soTimeout = 2000
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII))
            val request = reader.readLine().orEmpty()
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }
            val path = request.split(" ").getOrNull(1).orEmpty()
            val body = if (path.startsWith("/latest") || path.startsWith("/status")) {
                latestPayload
            } else {
                "{}"
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            val status = if (path.startsWith("/latest") || path.startsWith("/status")) "200 OK" else "404 Not Found"
            val output = client.getOutputStream()
            output.write(("HTTP/1.1 $status\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.US_ASCII))
            output.write(bytes)
            output.flush()
        } catch (_: Exception) {
        } finally {
            try { client.close() } catch (_: Exception) {}
        }
    }

    private fun closeReceiver() {
        try { receiver?.close() } catch (_: Exception) {}
        receiver = null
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
                val empty = JSONObject().put("title", "").toString()
                latestPayload = empty
                postToLyricsPlus(empty)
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
            val estimatedPosition = if (playing && state != null) basePosition + (elapsed * state.playbackSpeed).toLong() else basePosition
            val position = if (duration > 0L) estimatedPosition.coerceIn(0L, duration) else estimatedPosition

            val payload = JSONObject()
                .put("title", title)
                .put("artist", artist)
                .put("album", album)
                .put("durationMs", duration)
                .put("positionMs", position)
                .put("isPlaying", playing)
                .toString()
            latestPayload = payload
            postToLyricsPlus(payload)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private fun postToLyricsPlus(json: String) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL("http://127.0.0.1:8974/update").openConnection() as HttpURLConnection).apply {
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
            // LyricsPlus may not be running.
        } finally {
            connection?.disconnect()
        }
    }
}
