package com.multirun.bubble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder

class KeepAliveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        goForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        return START_STICKY
    }

    private fun goForeground() {
        try {
            val chId = "multirun_engine"
            if (Build.VERSION.SDK_INT >= 26) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.createNotificationChannel(NotificationChannel(chId, "Multi Run engine", NotificationManager.IMPORTANCE_MIN))
            }
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, chId) else Notification.Builder(this)
            val n = b.setContentTitle("Multi Run engine is running")
                .setContentText("Keeps your cloned apps fast")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .build()
            startForeground(4712, n)
        } catch (t: Throwable) {
        }
    }
}
