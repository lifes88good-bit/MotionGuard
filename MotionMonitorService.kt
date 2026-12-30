package com.motionguard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import kotlin.math.sqrt

class MotionMonitorService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var baseline = 9.81f
    private var lastEventMs = 0L
    private val threshold = 0.45f // Experimental starting point; calibrate on the actual phone/cabinet.
    private val cooldownMs = 1800L

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Monitoring accelerometer"))
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
        } else {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val total = sqrt(x * x + y * y + z * z)
        baseline = baseline * 0.94f + total * 0.06f
        val vibration = abs(total - baseline)
        val now = System.currentTimeMillis()
        val detected = vibration >= threshold && now - lastEventMs >= cooldownMs
        if (detected) lastEventMs = now

        sendBroadcast(Intent(ACTION_UPDATE).setPackage(packageName).apply {
            putExtra("x", x)
            putExtra("y", y)
            putExtra("z", z)
            putExtra("vibration", vibration)
            putExtra("detected", detected)
        })
        if (detected) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, buildNotification("Possible vibration detected"))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onDestroy() { sensorManager.unregisterListener(this); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Motion monitoring", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("MotionGuard")
            .setContentText(message)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    companion object {
        const val ACTION_UPDATE = "com.motionguard.SENSOR_UPDATE"
        private const val CHANNEL_ID = "motionguard_monitor"
        private const val NOTIFICATION_ID = 41
    }
}
