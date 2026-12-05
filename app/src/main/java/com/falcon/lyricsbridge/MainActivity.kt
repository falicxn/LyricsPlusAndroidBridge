package com.falcon.lyricsbridge

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 36)
        }
        val title = TextView(this).apply {
            text = "LyricsPlus Android Bridge"
            textSize = 23f
        }
        val info = TextView(this).apply {
            text = "Reads Spotify playback metadata and sends it to LyricsPlus locally. No audio is recorded or uploaded."
            textSize = 16f
            setPadding(0, 24, 0, 24)
        }
        val startButton = Button(this).apply {
            text = "Start background bridge"
            setOnClickListener { startKeepAlive() }
        }
        val stopButton = Button(this).apply {
            text = "Stop background notification"
            setOnClickListener {
                stopService(Intent(this@MainActivity, BridgeKeepAliveService::class.java))
            }
        }
        val accessButton = Button(this).apply {
            text = "Grant Notification Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        val note = TextView(this).apply {
            text = "Start the background bridge, grant Notification Access, then play Spotify and launch Minecraft through Zalith. LyricsPlus Local Bridge must be enabled."
            textSize = 14f
            setPadding(0, 24, 0, 0)
        }

        layout.addView(title)
        layout.addView(info)
        layout.addView(startButton)
        layout.addView(stopButton)
        layout.addView(accessButton)
        layout.addView(note)
        setContentView(layout)

        startKeepAlive()
    }

    private fun startKeepAlive() {
        val intent = Intent(this, BridgeKeepAliveService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}
