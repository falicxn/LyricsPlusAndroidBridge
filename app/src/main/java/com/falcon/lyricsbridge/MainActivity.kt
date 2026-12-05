package com.falcon.lyricsbridge

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.view.Gravity
import android.view.View

class MainActivity : Activity() {
    private val bg = Color.rgb(12, 16, 28)
    private val panel = Color.rgb(24, 31, 49)
    private val accent = Color.rgb(123, 97, 255)
    private val muted = Color.rgb(166, 176, 199)
    private lateinit var statusText: TextView
    private lateinit var accessText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(28))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply { addView(page) }

        val brand = TextView(this).apply {
            text = "LP"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(accent, 18)
        }
        page.addView(brand, LinearLayout.LayoutParams(dp(58), dp(58)))

        page.addView(label("LYRICSPLUS", 12f, accent, true).withTop(22))
        page.addView(label("Android Bridge", 30f, Color.WHITE, true).withTop(3))
        page.addView(label("Spotify → Minecraft, synced locally.", 15f, muted, false).withTop(7))

        val statusCard = card()
        statusCard.addView(label("BRIDGE STATUS", 11f, muted, true))
        statusText = label("Checking status…", 19f, Color.WHITE, true).withTop(9)
        statusCard.addView(statusText)
        statusCard.addView(label("Keep this service running while you play.", 13f, muted, false).withTop(6))
        page.addView(statusCard.withTop(26))

        val accessCard = card()
        accessCard.addView(label("PERMISSIONS", 11f, muted, true))
        accessText = label("Notification access: checking…", 15f, Color.WHITE, true).withTop(10)
        accessCard.addView(accessText)
        val accessButton = actionButton("Configure notification access", accent) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        accessCard.addView(accessButton.withTop(14))
        page.addView(accessCard.withTop(14))

        val start = actionButton("Start bridge", accent) { startKeepAlive() }
        page.addView(start.withTop(18))
        val stop = actionButton("Stop background service", Color.rgb(55, 65, 86)) {
            stopService(Intent(this, BridgeKeepAliveService::class.java))
            updateStatus()
        }
        page.addView(stop.withTop(10))

        val instructions = card()
        instructions.addView(label("HOW TO USE", 11f, accent, true))
        instructions.addView(label("1. Grant Notification Access above.\n2. Tap Start bridge.\n3. Play a song in Spotify.\n4. Launch Minecraft in Zalith with LyricsPlus Local Bridge enabled.", 14f, Color.WHITE, false).withTop(10))
        page.addView(instructions.withTop(22))

        page.addView(label("Only playback metadata is sent to the local LyricsPlus bridge. No audio is recorded or uploaded.", 12f, muted, false).withTop(18))
        setContentView(scroll)
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) updateStatus()
    }

    private fun updateStatus() {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        if (::accessText.isInitialized) {
            accessText.text = if (enabled) "Notification access: enabled" else "Notification access: not enabled"
            accessText.setTextColor(if (enabled) Color.rgb(104, 220, 160) else Color.rgb(255, 190, 100))
        }
        if (::statusText.isInitialized) {
            val running = try {
                @Suppress("DEPRECATION")
                (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager)
                    .getRunningServices(Int.MAX_VALUE)
                    .any { it.service.className == BridgeKeepAliveService::class.java.name }
            } catch (_: Exception) { false }
            statusText.text = if (running) "● Running" else "○ Stopped"
            statusText.setTextColor(if (running) Color.rgb(104, 220, 160) else Color.rgb(255, 190, 100))
        }
    }

    private fun startKeepAlive() {
        val intent = Intent(this, BridgeKeepAliveService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) startForegroundService(intent)
        else startService(intent)
        window.decorView.postDelayed({ updateStatus() }, 400)
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(17), dp(17), dp(17))
        background = rounded(panel, 18)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setLineSpacing(dp(4).toFloat(), 1f)
    }

    private fun actionButton(value: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = value
        textSize = 14f
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = rounded(color, 14)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun View.withTop(value: Int): View {
        val params = LinearLayout.LayoutParams(
            if (this.layoutParams?.width == dp(58)) dp(58) else LinearLayout.LayoutParams.MATCH_PARENT,
            if (this.layoutParams?.height == dp(58)) dp(58) else LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.topMargin = dp(value)
        layoutParams = params
        return this
    }
}
