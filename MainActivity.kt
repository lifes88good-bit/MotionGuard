package com.motionguard

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var axes: TextView
    private lateinit var events: TextView
    private var eventCount = 0

    private val updates = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != MotionMonitorService.ACTION_UPDATE) return
            val x = intent.getFloatExtra("x", 0f)
            val y = intent.getFloatExtra("y", 0f)
            val z = intent.getFloatExtra("z", 0f)
            val vibration = intent.getFloatExtra("vibration", 0f)
            axes.text = "X: %.3f m/s²\nY: %.3f m/s²\nZ: %.3f m/s²\nVibration signal: %.3f".format(x, y, z, vibration)
            if (intent.getBooleanExtra("detected", false)) {
                eventCount++
                events.text = "Possible vibration events this session: $eventCount\nLatest: ${java.text.DateFormat.getTimeInstance().format(java.util.Date())}"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply { textSize = 18f; text = "Status: stopped" }
        axes = TextView(this).apply { textSize = 17f; text = "Waiting for sensor data…" }
        events = TextView(this).apply { textSize = 16f; text = "No events yet" }

        val start = Button(this).apply {
            text = "Start monitoring"
            setOnClickListener {
                requestNotificationPermissionIfNeeded()
                val service = Intent(this@MainActivity, MotionMonitorService::class.java)
                ContextCompat.startForegroundService(this@MainActivity, service)
                status.text = "Status: starting — keep the phone stationary"
            }
        }
        val stop = Button(this).apply {
            text = "Stop monitoring"
            setOnClickListener {
                stopService(Intent(this@MainActivity, MotionMonitorService::class.java))
                status.text = "Status: stopped"
            }
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 42, 36, 36)
            addView(TextView(this@MainActivity).apply { text = "MOTIONGUARD"; textSize = 28f })
            addView(TextView(this@MainActivity).apply { text = "Camera-free vibration sensor prototype"; textSize = 14f })
            addView(status)
            addView(start)
            addView(stop)
            addView(TextView(this@MainActivity).apply { text = "LIVE ACCELEROMETER"; textSize = 13f })
            addView(axes)
            addView(TextView(this@MainActivity).apply { text = "EVENTS"; textSize = 13f })
            addView(events)
            addView(TextView(this@MainActivity).apply {
                text = "This first build tests local sensors only. It does not yet connect to Supabase or send alerts to your second phone. Footstep detection through a cabinet is experimental and may not work reliably."
                textSize = 13f
            })
        }
        setContentView(ScrollView(this).apply { addView(content) })

        val filter = IntentFilter(MotionMonitorService.ACTION_UPDATE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(updates, filter, RECEIVER_NOT_EXPORTED)
        else {
            @Suppress("DEPRECATION")
            registerReceiver(updates, filter)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(updates) }
        super.onDestroy()
    }
}
