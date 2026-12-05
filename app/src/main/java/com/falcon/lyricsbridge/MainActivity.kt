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
            text = "Grant Notification Access to let this app read Spotify's currently playing track and send its metadata to LyricsPlus on this device. No audio is recorded or uploaded."
            textSize = 16f
            setPadding(0, 24, 0, 24)
        }
        val button = Button(this).apply {
            text = "Grant Notification Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
        val note = TextView(this).apply {
            text = "After granting access, keep this app installed. Start Spotify, then launch Minecraft through Zalith. LyricsPlus must have its Bridge option enabled."
            textSize = 14f
            setPadding(0, 24, 0, 0)
        }
        layout.addView(title); layout.addView(info); layout.addView(button); layout.addView(note)
        setContentView(layout)
    }
}
